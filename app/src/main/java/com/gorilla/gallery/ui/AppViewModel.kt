package com.gorilla.gallery.ui

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import android.app.WallpaperManager
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.net.Uri
import androidx.core.content.FileProvider
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import coil.request.ImageRequest
import com.gorilla.gallery.AppContainer
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.data.repo.WriteResult
import com.gorilla.gallery.data.settings.AppSettings
import com.gorilla.gallery.data.settings.DateGranularity
import com.gorilla.gallery.data.work.ImageLabelingWorker
import com.gorilla.gallery.ui.theme.DynamicColors
import com.gorilla.gallery.ui.theme.paletteColorsFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/** A scoped-storage operation that needs the user's confirmation via a system dialog. */
sealed interface ConsentRequest {
    val sender: IntentSender
    data class Trash(override val sender: IntentSender, val mediaIds: List<Long>, val trashIds: List<String>) : ConsentRequest
    data class Delete(override val sender: IntentSender, val mediaIds: List<Long>) : ConsentRequest
    data class SecureIn(
        override val sender: IntentSender,
        val mediaIds: List<Long>,
        val secureIds: List<String>,
        val originalUris: List<Uri>,
    ) : ConsentRequest
    data class Overwrite(override val sender: IntentSender) : ConsentRequest
    /** A generic write grant (rename / move of non-owned media) re-running a held action. */
    data class Write(override val sender: IntentSender) : ConsentRequest
}

/**
 * Global app state + the single consent hub. Screens trigger media operations here; the
 * actual system consent dialogs are launched by [MainActivity], which reports the result
 * back through [onConsentResult]. Also owns the per-photo dynamic palette feeding the
 * reactive background and the ADAPTIVE accent.
 */
class AppViewModel(val container: AppContainer) : ViewModel() {

    private val settingsRepo = container.settingsRepository
    private val mediaRepo = container.mediaRepository
    private val favoritesRepo = container.favoritesRepository
    private val trashRepo = container.trashRepository
    private val secureRepo = container.secureFolderRepository
    private val editorRepo = container.photoEditorRepository

    val videoTextureViews = java.util.concurrent.ConcurrentHashMap<Long, android.view.TextureView>()
    var editorVideoFrame: android.graphics.Bitmap? = null
    var editorPhotoBitmap: android.graphics.Bitmap? = null
    var isViewerVideoReady by mutableStateOf(false)
    val settings: StateFlow<AppSettings> =
        settingsRepo.settings.stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())

    val excludedFolders: StateFlow<Set<String>> = mediaRepo.excludedFolders
    val allMediaItems: StateFlow<List<MediaItem>> = mediaRepo.allItems

    fun setFolderHidden(relativePath: String, hidden: Boolean) {
        mediaRepo.setFolderHidden(relativePath, hidden)
    }

    fun setGridColumns(count: Int) {
        viewModelScope.launch {
            settingsRepo.setGridColumns(count)
        }
    }

    var refreshTrigger by mutableStateOf(0)
        private set

    var isEditorReady by mutableStateOf(false)
    var lastSavedCopyUri by mutableStateOf<Uri?>(null)

    fun bumpRefresh() {
        refreshTrigger++
    }



    private val _resetToTop = MutableStateFlow(false)
    val resetToTop: StateFlow<Boolean> = _resetToTop.asStateFlow()

    fun setResetToTop(reset: Boolean) {
        _resetToTop.value = reset
    }

    private val _albumsExpanded = MutableStateFlow(false)
    val albumsExpanded: StateFlow<Boolean> = _albumsExpanded.asStateFlow()

    fun setAlbumsExpanded(expanded: Boolean) {
        _albumsExpanded.value = expanded
    }

    fun collapseAlbums() {
        _albumsExpanded.value = false
    }

    fun setGranularity(g: DateGranularity) {
        viewModelScope.launch { settingsRepo.setDateGranularity(g) }
        // "All" is the flat/ungrouped view and is the only grouping that jumps back to the top.
        if (g == DateGranularity.ALL) {
            setResetToTop(true)
        }
    }

    private val _dynamicColors = MutableStateFlow(DynamicColors())
    val dynamicColors: StateFlow<DynamicColors> = _dynamicColors.asStateFlow()

    /** "N new" toast from the silent incremental scan. */
    val mediaAdded: MutableSharedFlow<Int> = MutableSharedFlow(extraBufferCapacity = 4)
    val showSnackbar: MutableSharedFlow<String> = MutableSharedFlow(extraBufferCapacity = 4)
    private val _pendingConsent = MutableSharedFlow<ConsentRequest>(extraBufferCapacity = 4)
    val pendingConsent: MutableSharedFlow<ConsentRequest> = _pendingConsent

    /** Secure Folder unlocked state, mirrored from the repository. */
    val secureUnlocked: StateFlow<Boolean> = secureRepo.unlocked

    private var isDark: Boolean = true
    private var pendingOverwriteBitmap: Bitmap? = null

    init {
        viewModelScope.launch {
            mediaRepo.scanResults.collect { added ->
                mediaAdded.tryEmit(added)
                if (added > 0) {
                    val dm = container.context.resources.displayMetrics
                    val minDimPx = minOf(dm.widthPixels, dm.heightPixels)
                    val sizePx = ((minDimPx / 2) - 6).coerceAtLeast(1)
                    val targetSize = if (settings.value.highQualityThumbnails) sizePx * 2 else sizePx
                    val currentItems = mediaRepo.items.value
                    val toPrewarm = currentItems.take(added.coerceAtMost(48))
                    container.thumbnailRepository.prewarm(toPrewarm, targetSize, settings.value.highQualityThumbnails)
                }
            }
        }
        // Sweep expired trash on launch.
        viewModelScope.launch { runCatching { trashRepo.emptyExpired() } }
    }

    fun updateDarkTheme(dark: Boolean) { isDark = dark }

    // ---- Permission / scanning -----------------------------------------------

    private var permissionGranted = false
    private var initialScanRunning = false
    private var initialScanDone = false
    fun onPermissionResult(granted: Boolean) {
        if (!granted || initialScanRunning || initialScanDone) return
        permissionGranted = true
        initialScanRunning = true
        viewModelScope.launch {
            try {
                runCatching { com.gorilla.gallery.data.service.NewMediaJobService.scheduleJob(container.context) }
                val scanSucceeded = runCatching { mediaRepo.scan() }.isSuccess
                if (scanSucceeded) {
                    initialScanDone = true
                }
                runCatching { mediaRepo.startObserving() }
                runCatching { ImageLabelingWorker.enqueue(container.context) }
            } finally {
                initialScanRunning = false
            }
        }
    }

    /** Called from MainActivity.onStart with the time spent backgrounded. */
    fun onAppResumed(gapMs: Long) {
        secureRepo.onAppResumed(gapMs)
        // Catch media captured while we were backgrounded (e.g. in the camera app), which the
        // ContentObserver may have missed while our process was frozen. Only after the first scan
        // has run, so cold start doesn't scan twice; if the first scan failed, retry it.
        if (initialScanDone) {
            mediaRepo.refreshNow()
        } else if (permissionGranted) {
            onPermissionResult(true)
        }
    }

    // ---- Dynamic palette ------------------------------------------------------

    private val _focusedItem = MutableStateFlow<MediaItem?>(null)
    val focusedItem: StateFlow<MediaItem?> = _focusedItem.asStateFlow()
    private var paletteJob: kotlinx.coroutines.Job? = null
    private var lastPaletteUri: Uri? = null

    /** Extract the current photo's palette → drives the reactive background + ADAPTIVE accent. */
    fun onPhotoFocused(item: MediaItem, delayPaletteMs: Long = 520L) {
        _focusedItem.value = item
        if (settings.value.accent != com.gorilla.gallery.data.settings.AccentChoice.ADAPTIVE) return
        if (lastPaletteUri == item.uri && paletteJob?.isActive == true) return
        paletteJob?.cancel()
        lastPaletteUri = item.uri
        paletteJob = viewModelScope.launch(Dispatchers.IO) {
            if (delayPaletteMs > 0) {
                kotlinx.coroutines.delay(delayPaletteMs)
            }
            if (_focusedItem.value?.uri != item.uri) return@launch
            val accent = settings.value.accent.resolve(isDark, container.context)
            val bmp = loadBitmap(item.uri)
            if (_focusedItem.value?.uri != item.uri) return@launch
            _dynamicColors.value = paletteColorsFrom(bmp, accent)
        }
    }

    /** Reset to the default muted fallback (e.g. when leaving the viewer). */
    fun resetPalette() {
        paletteJob?.cancel()
        paletteJob = null
        lastPaletteUri = null
        if (settings.value.accent != com.gorilla.gallery.data.settings.AccentChoice.ADAPTIVE) return
        val defaultDynamic = DynamicColors(accent = settings.value.accent.resolve(isDark, container.context))
        if (_dynamicColors.value != defaultDynamic) {
            _dynamicColors.value = defaultDynamic
        }
    }

    private suspend fun loadBitmap(uri: Uri): Bitmap? = withContext(Dispatchers.IO) {
        runCatching {
            val req = ImageRequest.Builder(container.context)
                .data(uri)
                .allowHardware(false)
                .size(240)
                .build()
            val result = container.imageLoader.execute(req)
            (result.drawable as? BitmapDrawable)?.bitmap
        }.getOrNull()
    }

    // ---- Favorites ------------------------------------------------------------

    fun toggleFavorite(item: MediaItem) {
        viewModelScope.launch { favoritesRepo.toggle(item) }
    }

    fun favoriteSelection(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val allFavorited = items.all { it.isFavorite }
            var changedCount = 0
            for (item in items) {
                if (allFavorited || !item.isFavorite) {
                    favoritesRepo.toggle(item)
                    changedCount++
                }
            }
            if (changedCount > 0 && !settings.value.skipConfirmationsAndToasts) {
                val msg = if (allFavorited) {
                    if (changedCount == 1) container.context.getString(R.string.toast_removed_from_favorites_single)
                    else container.context.getString(R.string.toast_removed_from_favorites_multi, changedCount)
                } else {
                    if (changedCount == 1) container.context.getString(R.string.toast_added_to_favorites_single)
                    else container.context.getString(R.string.toast_added_to_favorites_multi, changedCount)
                }
                showSnackbar.tryEmit(msg)
            }
        }
    }

    // ---- Trash / Delete / Secure (consent-driven) -----------------------------

    private var pendingTrashCallback: ((Boolean) -> Unit)? = null

    fun moveToTrash(items: List<MediaItem>, onResult: ((Boolean) -> Unit)? = null) {
        if (items.isEmpty()) {
            onResult?.invoke(false)
            return
        }
        viewModelScope.launch {
            val useTrash = settings.value.moveToTrashByDefaultForDelete
            val canDirect = (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && android.os.Environment.isExternalStorageManager())
            val skipToasts = settings.value.skipConfirmationsAndToasts
            
            if (useTrash) {
                if (canDirect) {
                    onResult?.invoke(true)
                    trashRepo.directTrash(items)
                    if (!skipToasts) {
                        val msg = if (items.size == 1) {
                            container.context.getString(R.string.toast_moved_to_trash_single)
                        } else {
                            container.context.getString(R.string.toast_moved_to_trash_multi, items.size)
                        }
                        showSnackbar.tryEmit(msg)
                    }
                } else {
                    try {
                        val prep = trashRepo.prepareTrash(items)
                        pendingTrashCallback = onResult
                        _pendingConsent.tryEmit(ConsentRequest.Trash(prep.sender, prep.mediaIds, prep.trashIds))
                    } catch (e: Exception) {
                        e.printStackTrace()
                        // Never delete existing originals on disk when moving to Trash failed/rolled back.
                        val handled = cleanupMissingOnly(items)
                        onResult?.invoke(handled)
                    }
                }
            } else {
                if (canDirect) {
                    onResult?.invoke(true)
                    trashRepo.directDeleteForeverOriginals(items)
                    if (!skipToasts) {
                        val msg = if (items.size == 1) {
                            container.context.getString(R.string.toast_deleted_permanently_single)
                        } else {
                            container.context.getString(R.string.toast_deleted_permanently_multi, items.size)
                        }
                        showSnackbar.tryEmit(msg)
                    }
                } else {
                    try {
                        val prep = trashRepo.prepareDeleteForeverOriginals(items)
                        pendingTrashCallback = onResult
                        _pendingConsent.tryEmit(ConsentRequest.Trash(prep.sender, prep.mediaIds, prep.trashIds))
                    } catch (e: Exception) {
                        e.printStackTrace()
                        val handled = cleanupMissingOrFileUris(items)
                        onResult?.invoke(handled)
                    }
                }
            }
        }
    }

    /** Drop already-missing phantom MediaStore rows without touching any existing file on disk. */
    private suspend fun cleanupMissingOnly(items: List<MediaItem>): Boolean = withContext(Dispatchers.IO) {
        val droppedIds = ArrayList<Long>()
        for (item in items) {
            val isMissing = runCatching {
                container.context.contentResolver.openFileDescriptor(item.uri, "r")?.use { false } ?: true
            }.getOrDefault(true)
            if (isMissing) {
                runCatching { container.context.contentResolver.delete(item.uri, null, null) }
                droppedIds += item.id
            }
        }
        if (droppedIds.isNotEmpty()) {
            mediaRepo.dropCached(droppedIds)
            true
        } else {
            false
        }
    }

    private suspend fun cleanupMissingOrFileUris(items: List<MediaItem>): Boolean = withContext(Dispatchers.IO) {
        val droppedIds = ArrayList<Long>()
        for (item in items) {
            val isMissing = runCatching {
                container.context.contentResolver.openFileDescriptor(item.uri, "r")?.use { false } ?: true
            }.getOrDefault(true)
            val isFilesUri = item.uri.toString().contains("/file/")
            if (isMissing || isFilesUri) {
                val deletedRows = runCatching {
                    container.context.contentResolver.delete(item.uri, null, null)
                }.getOrDefault(0)
                val fileDeleted = if (item.absolutePath.isNotBlank()) {
                    runCatching { File(item.absolutePath).delete() }.getOrDefault(false)
                } else {
                    false
                }
                if (isMissing || deletedRows > 0 || fileDeleted) {
                    droppedIds += item.id
                }
            }
        }
        if (droppedIds.isNotEmpty()) {
            mediaRepo.dropCached(droppedIds)
            true
        } else {
            false
        }
    }

    fun moveToSecure(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val canDirect = (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R && android.os.Environment.isExternalStorageManager())
            val skipToasts = settings.value.skipConfirmationsAndToasts
            
            if (canDirect) {
                secureRepo.directMoveIn(items)
                if (!skipToasts) {
                    val msg = if (items.size == 1) {
                        container.context.getString(R.string.toast_moved_to_secure_single)
                    } else {
                        container.context.getString(R.string.toast_moved_to_secure_multi, items.size)
                    }
                    showSnackbar.tryEmit(msg)
                }
            } else {
                try {
                    val prep = secureRepo.prepareMoveIn(items)
                    _pendingConsent.tryEmit(
                        ConsentRequest.SecureIn(
                            sender = prep.sender,
                            mediaIds = prep.mediaIds,
                            secureIds = prep.secureIds,
                            originalUris = prep.originalUris,
                        )
                    )
                } catch (e: Exception) {
                    e.printStackTrace()
                    // Never delete existing originals on disk when moving to Secure Folder failed/rolled back.
                    cleanupMissingOnly(items)
                }
            }
        }
    }

    fun restoreFromTrash(trashId: String) {
        viewModelScope.launch {
            trashRepo.restore(trashId)
        }
    }

    fun emptyTrash() {
        viewModelScope.launch {
            trashRepo.emptyAll()
            showSnackbar.tryEmit(container.context.getString(R.string.trash_empty_title))
        }
    }

    fun moveOutOfSecure(item: MediaItem) {
        val id = item.secureId ?: return
        viewModelScope.launch {
            secureRepo.moveOut(id)
        }
    }
    
    // ---- Import ---------------------------------------------------------------
    
    fun importPhotos(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch(Dispatchers.IO) {
            val contentResolver = container.context.contentResolver
            val importTempDir = java.io.File(container.context.cacheDir, "import_temp").apply { mkdirs() }
            
            var importedCount = 0
            for (uri in uris) {
                var tempFile: java.io.File? = null
                try {
                    var displayName = "imported_${System.currentTimeMillis()}.jpg"
                    var originalDateMs: Long? = null
                    
                    contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                        if (cursor.moveToFirst()) {
                            val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                            if (nameIndex != -1) {
                                val name = cursor.getString(nameIndex)
                                if (!name.isNullOrEmpty()) displayName = name
                            }
                            
                            // Try to extract any date metadata the provider is willing to share
                            val dateTakenIdx = cursor.getColumnIndex("datetaken")
                            val dateModifiedIdx = cursor.getColumnIndex("date_modified")
                            
                            if (dateTakenIdx != -1 && !cursor.isNull(dateTakenIdx)) {
                                val dt = cursor.getLong(dateTakenIdx)
                                if (dt > 0) originalDateMs = dt
                            }
                            if (originalDateMs == null && dateModifiedIdx != -1 && !cursor.isNull(dateModifiedIdx)) {
                                val dm = cursor.getLong(dateModifiedIdx)
                                if (dm > 0) originalDateMs = dm * 1000L // date_modified is usually in seconds
                            }
                        }
                    }
                    val safeTempName = "${System.nanoTime()}_${displayName.substringAfterLast('/')}"
                    tempFile = java.io.File(importTempDir, safeTempName)
                    
                    contentResolver.openInputStream(uri)?.use { input ->
                        java.io.FileOutputStream(tempFile).use { output ->
                            input.copyTo(output)
                        }
                    } ?: continue
                    
                    // If we didn't get an original date from the cursor, try to extract it from the file itself
                    if (originalDateMs == null || originalDateMs == 0L) {
                        try {
                            val lowerName = displayName.lowercase(java.util.Locale.US)
                            if (lowerName.endsWith(".mp4") || lowerName.endsWith(".mkv") || lowerName.endsWith(".webm") || lowerName.endsWith(".avi")) {
                                val mmr = android.media.MediaMetadataRetriever()
                                try {
                                    mmr.setDataSource(tempFile.absolutePath)
                                    val dateStr = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DATE)
                                    if (dateStr != null) {
                                        val sdf = java.text.SimpleDateFormat("yyyyMMdd'T'HHmmss.SSS'Z'", java.util.Locale.US)
                                        sdf.timeZone = java.util.TimeZone.getTimeZone("UTC")
                                        originalDateMs = sdf.parse(dateStr)?.time
                                    }
                                } finally {
                                    mmr.release()
                                }
                            } else {
                                val exif = androidx.exifinterface.media.ExifInterface(tempFile.absolutePath)
                                val dateTime = exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL)
                                    ?: exif.getAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME)
                                if (dateTime != null) {
                                    val sdf = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
                                    originalDateMs = sdf.parse(dateTime)?.time
                                }
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }

                    val mimeType = contentResolver.getType(uri) ?: if (displayName.lowercase(java.util.Locale.US).let { it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".webm") || it.endsWith(".avi") }) "video/mp4" else "image/jpeg"
                    val isVideo = mimeType.startsWith("video/")
                    
                    // Atomically insert into MediaStore with correct dates so it never flashes at the top
                    com.gorilla.gallery.data.repo.MediaIo.insertFromFile(
                        context = container.context,
                        source = tempFile,
                        displayName = displayName,
                        mimeType = mimeType,
                        type = if (isVideo) com.gorilla.gallery.data.model.MediaType.VIDEO else com.gorilla.gallery.data.model.MediaType.IMAGE,
                        relativePath = if (isVideo) "Movies/GorillaGallery/" else "Pictures/GorillaGallery/",
                        dateTakenMs = originalDateMs
                    )
                    
                    importedCount++
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    tempFile?.delete()
                }
            }
            if (importedCount > 0) {
                mediaRepo.refreshNow()
            }
        }
    }

    fun deleteInternalItem(item: MediaItem) {
        deleteInternalItems(listOf(item))
    }

    fun deleteInternalItems(items: List<MediaItem>) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var deletedCount = 0
            for (item in items) {
                when {
                    item.trashId != null -> {
                        trashRepo.deleteForever(item.trashId)
                        deletedCount++
                    }
                    item.secureId != null -> {
                        secureRepo.deleteForever(item.secureId)
                        deletedCount++
                    }
                }
            }
            if (deletedCount > 0 && !settings.value.skipConfirmationsAndToasts) {
                val msg = if (deletedCount == 1) {
                    container.context.getString(R.string.toast_deleted_permanently_single)
                } else {
                    container.context.getString(R.string.toast_deleted_permanently_multi, deletedCount)
                }
                showSnackbar.tryEmit(msg)
            }
        }
    }

    // ---- Viewer file actions: rename / move / copy / wallpaper ----------------

    /** Held write retried after the user grants the system consent for non-owned media. */
    private var pendingWriteAction: (suspend () -> Unit)? = null

    /** Rename the file (extension preserved). Falls back to a consent grant when required. */
    fun rename(item: MediaItem, newBaseName: String) {
        if (newBaseName.isBlank()) return
        viewModelScope.launch(Dispatchers.IO) {
            val newName = mediaRepo.renamedDisplayName(item, newBaseName)
            performWrite(
                okMsg = container.context.getString(R.string.toast_album_renamed, newName),
                failMsg = container.context.getString(R.string.toast_rename_unsupported),
                op = { mediaRepo.tryRename(item.uri, newName) },
                onSuccess = { mediaRepo.updateCachedItemMetadata(item.id, newName, null) },
            )
        }
    }

    /** Update EXIF metadata and rename the file. Falls back to a consent grant when required. */
    fun editMetadata(item: MediaItem, newBaseName: String, newDateMs: Long?, newLat: Double?, newLng: Double?, onMetadataUpdated: suspend () -> Unit = {}) {
        if (newBaseName.isBlank()) return
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val newName = if (newBaseName != item.displayName.substringBeforeLast('.')) {
                mediaRepo.renamedDisplayName(item, newBaseName)
            } else item.displayName
            
            performWrite(
                okMsg = container.context.getString(R.string.toast_metadata_updated),
                failMsg = container.context.getString(R.string.toast_metadata_failed),
                op = { 
                    // rename if needed
                    var result: com.gorilla.gallery.data.repo.WriteResult = com.gorilla.gallery.data.repo.WriteResult.Ok
                    if (newName != item.displayName) {
                        result = mediaRepo.tryRename(item.uri, newName)
                    }
                    
                    // edit EXIF / video date
                    if (result is com.gorilla.gallery.data.repo.WriteResult.Ok && (newLat != null || newLng != null || newDateMs != null)) {
                        result = mediaRepo.tryEditExif(item.uri, newDateMs, newLat, newLng, item.absolutePath)
                    }
                    result
                },
                onSuccess = { 
                    if (newLat != null || newLng != null) {
                        container.photoEditorRepository.saveLocationOverride(item.id, newLat, newLng)
                    }
                    if (newName != item.displayName || newDateMs != null) {
                        mediaRepo.updateCachedItemMetadata(item.id, newName, newDateMs) 
                    }
                    onMetadataUpdated()
                },
            )
        }
    }

    /** Move the file into [targetRelativePath]. Falls back to a consent grant when required. */
    fun moveToAlbum(item: MediaItem, targetRelativePath: String) {
        val albumLabel = targetRelativePath.trimEnd('/').substringAfterLast('/').ifBlank { targetRelativePath }
        viewModelScope.launch(Dispatchers.IO) {
            performWrite(
                okMsg = container.context.getString(
                    com.gorilla.gallery.R.string.toast_album_moved_one,
                    albumLabel,
                ),
                failMsg = container.context.getString(R.string.toast_move_failed), 
                op = { mediaRepo.tryMoveBatch(listOf(item), targetRelativePath) },
                onSuccess = { mediaRepo.refreshItem(item.id) }
            )
        }
    }

    /** Move multiple files into [targetRelativePath]. Requests a single batch consent grant when required. */
    fun moveToAlbum(items: List<MediaItem>, targetRelativePath: String) {
        if (items.isEmpty()) return
        val albumLabel = targetRelativePath.trimEnd('/').substringAfterLast('/').ifBlank { targetRelativePath }
        viewModelScope.launch(Dispatchers.IO) {
            val okMsg = if (items.size == 1) {
                container.context.getString(
                    com.gorilla.gallery.R.string.toast_album_moved_one,
                    albumLabel,
                )
            } else {
                container.context.getString(
                    com.gorilla.gallery.R.string.toast_album_moved,
                    items.size,
                    albumLabel,
                )
            }
            performWrite(
                okMsg = okMsg,
                failMsg = container.context.getString(R.string.toast_move_failed),
                op = { mediaRepo.tryMoveBatch(items, targetRelativePath) },
                onSuccess = { items.forEach { mediaRepo.refreshItem(it.id) } },
            )
        }
    }

    /** Run a scoped write, surfacing a consent dialog and re-running on approval. */
    private suspend fun performWrite(
        okMsg: String,
        failMsg: String,
        op: () -> WriteResult,
        onSuccess: suspend () -> Unit = {},
    ) {
        when (val result = op()) {
            is WriteResult.Ok -> {
                onSuccess()
                showSnackbar.tryEmit(okMsg)
            }
            is WriteResult.NeedsConsent -> {
                pendingWriteAction = {
                    val retry = withContext(Dispatchers.IO) { op() }
                    if (retry is WriteResult.Ok) {
                        onSuccess()
                        showSnackbar.tryEmit(okMsg)
                    } else {
                        showSnackbar.tryEmit(failMsg)
                    }
                }
                _pendingConsent.tryEmit(ConsentRequest.Write(result.sender))
            }
            is WriteResult.Error -> {
                showSnackbar.tryEmit("$failMsg: ${result.message}")
            }
        }
    }

    /** Copy the media [Uri] to the system clipboard (rasterizing SVGs to PNG and wrapping file:// URIs via FileProvider). */
    fun copyToClipboard(item: MediaItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = container.context
            val clipUri: Uri? = runCatching {
                when {
                    item.isSvg -> {
                        val stream = runCatching { context.contentResolver.openInputStream(item.uri) }.getOrNull()
                            ?: item.absolutePath.takeIf { it.isNotEmpty() && File(it).exists() }?.let { File(it).inputStream() }
                        stream?.use { s ->
                            val svg = com.caverock.androidsvg.SVG.getFromInputStream(s)
                            val docW = svg.documentWidth
                            val docH = svg.documentHeight
                            val vb = svg.documentViewBox
                            val srcW = if (docW > 0) docW else vb?.width() ?: 1024f
                            val srcH = if (docH > 0) docH else vb?.height() ?: 1024f
                            val maxDim = maxOf(srcW, srcH).coerceAtLeast(1f)
                            val targetMax = maxDim.coerceIn(512f, 2048f)
                            val scale = targetMax / maxDim
                            val dstW = (srcW * scale).toInt().coerceAtLeast(1)
                            val dstH = (srcH * scale).toInt().coerceAtLeast(1)

                            if (vb == null && docW > 0 && docH > 0) {
                                svg.setDocumentViewBox(0f, 0f, docW, docH)
                            }
                            svg.setDocumentWidth("100%")
                            svg.setDocumentHeight("100%")

                            val bmp = android.graphics.Bitmap.createBitmap(
                                dstW,
                                dstH,
                                android.graphics.Bitmap.Config.ARGB_8888,
                            )
                            val canvas = android.graphics.Canvas(bmp)
                            canvas.drawColor(android.graphics.Color.WHITE)
                            svg.renderToCanvas(canvas)

                            val clipDir = File(context.cacheDir, "clipboard").apply { mkdirs() }
                            val pngFile = File(clipDir, "copy_${item.id}_${item.dateModifiedSec}.png")
                            pngFile.outputStream().use { out ->
                                bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, out)
                            }
                            bmp.recycle()
                            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pngFile)
                        }
                    }
                    item.uri.scheme == "file" -> {
                        val srcFile = item.uri.path?.let(::File)
                        if (srcFile != null && srcFile.exists()) {
                            runCatching {
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", srcFile)
                            }.getOrElse {
                                val clipDir = File(context.cacheDir, "clipboard").apply { mkdirs() }
                                val copyFile = File(clipDir, srcFile.name)
                                srcFile.inputStream().use { input ->
                                    copyFile.outputStream().use { output -> input.copyTo(output) }
                                }
                                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", copyFile)
                            }
                        } else null
                    }
                    else -> item.uri
                }
            }.getOrNull()

            kotlinx.coroutines.withContext(Dispatchers.Main) {
                if (clipUri != null) {
                    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    val clip = ClipData.newUri(context.contentResolver, item.displayName, clipUri)
                    clipboard?.setPrimaryClip(clip)
                    showSnackbar.tryEmit(context.getString(R.string.toast_copied_clipboard))
                } else {
                    showSnackbar.tryEmit(context.getString(R.string.toast_copy_failed))
                }
            }
        }
    }

    /** Hand the image to Android's native wallpaper picker. */
    fun setAsWallpaper(item: MediaItem) {
        viewModelScope.launch(Dispatchers.IO) {
            val context = container.context
            val ok = runCatching {
                val wallpaperDir = File(context.cacheDir, "wallpaper").apply { mkdirs() }
                val ext = item.displayName.substringAfterLast('.', "")
                    .ifBlank { if (item.mimeType.substringAfter('/').isNotBlank()) item.mimeType.substringAfter('/') else "jpg" }
                val photoFile = File(wallpaperDir, "wallpaper_${item.id}_${item.dateModifiedSec}.$ext")
                context.contentResolver.openInputStream(item.uri)?.use { input ->
                    photoFile.outputStream().use { output -> input.copyTo(output) }
                } ?: error("Cannot open ${item.uri}")
                val photoUri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    photoFile,
                )

                try {
                    val intent = WallpaperManager.getInstance(context)
                        .getCropAndSetWallpaperIntent(photoUri)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    context.startActivity(intent)
                } catch (e: IllegalArgumentException) {
                    val fallback = Intent(Intent.ACTION_ATTACH_DATA).apply {
                        setDataAndType(photoUri, "image/*")
                        putExtra("mimeType", "image/*")
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    context.startActivity(
                        Intent.createChooser(fallback, context.getString(R.string.opt_wallpaper_title))
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    )
                }
            }.isSuccess
            if (!ok) showSnackbar.tryEmit(context.getString(R.string.toast_wallpaper_failed))
        }
    }

    /** Distinct device folders for the viewer's "Move to…" picker. */
    val deviceFolders: StateFlow<List<Pair<String, String>>> =
        kotlinx.coroutines.flow.combine(mediaRepo.items, container.albumRepository.hiddenAlbumKeys) { items, deletedKeys ->
            mediaRepo.foldersFrom(items).filterNot { (_, relPath) ->
                relPath.trim().trimEnd('/').lowercase() in deletedKeys
            }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun unlockSecure() = secureRepo.unlock()
    fun lockSecure() = secureRepo.lock()
    fun verifyPin(pin: String): Boolean = settingsRepo.verifyPin(pin, settings.value)

    /** Editor overwrite path: hold the bitmap and request write consent. */
    fun requestOverwrite(uri: Uri, bitmap: Bitmap, onDone: ((Boolean) -> Unit)? = null) {
        val sender = try {
            editorRepo.createOverwriteRequest(uri)
        } catch (e: Exception) {
            showSnackbar.tryEmit(container.context.getString(R.string.toast_overwrite_failed, e.message ?: "unknown"))
            onDone?.invoke(false)
            return
        }
        pendingOverwriteBitmap = bitmap
        pendingOverwriteUri = uri
        pendingOverwriteCallback = onDone
        _pendingConsent.tryEmit(ConsentRequest.Overwrite(sender))
    }

    /** Request scoped-storage write consent for [uris] (e.g. overwriting a video on Android 11+). */
    fun requestWriteConsent(uris: List<Uri>, onResult: (Boolean) -> Unit) {
        val sender = runCatching { mediaRepo.createWriteRequest(uris) }.getOrNull()
        if (sender == null) {
            onResult(false)
            return
        }
        pendingWriteAction = null
        pendingWriteCallback = onResult
        _pendingConsent.tryEmit(ConsentRequest.Write(sender))
    }

    private var pendingOverwriteUri: Uri? = null
    private var pendingOverwriteCallback: ((Boolean) -> Unit)? = null
    private var pendingWriteCallback: ((Boolean) -> Unit)? = null

    /** Reported back by MainActivity after the system dialog resolves. */
    fun onConsentResult(request: ConsentRequest, approved: Boolean) {
        viewModelScope.launch {
            when (request) {
                is ConsentRequest.Trash -> {
                    val cb = pendingTrashCallback
                    pendingTrashCallback = null
                    try {
                        if (approved) {
                            trashRepo.onTrashConfirmed(request.mediaIds)
                            if (!settings.value.skipConfirmationsAndToasts) {
                                val count = request.mediaIds.size
                                val msg = if (request.trashIds.isEmpty()) {
                                    if (count == 1) container.context.getString(R.string.toast_deleted_permanently_single)
                                    else container.context.getString(R.string.toast_deleted_permanently_multi, count)
                                } else {
                                    if (count == 1) container.context.getString(R.string.toast_moved_to_trash_single)
                                    else container.context.getString(R.string.toast_moved_to_trash_multi, count)
                                }
                                showSnackbar.tryEmit(msg)
                            }
                        } else trashRepo.rollback(request.trashIds)
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        cb?.invoke(approved)
                    }
                }

                is ConsentRequest.Delete ->
                    runCatching {
                        if (approved) {
                            mediaRepo.dropCached(request.mediaIds)
                            if (!settings.value.skipConfirmationsAndToasts) {
                                val count = request.mediaIds.size
                                val msg = if (count == 1) container.context.getString(R.string.toast_deleted_permanently_single)
                                else container.context.getString(R.string.toast_deleted_permanently_multi, count)
                                showSnackbar.tryEmit(msg)
                            }
                        }
                    }

                is ConsentRequest.SecureIn ->
                    runCatching {
                        if (approved) {
                            secureRepo.onMoveInConfirmed(request.mediaIds, request.originalUris)
                            if (!settings.value.skipConfirmationsAndToasts) {
                                val count = request.mediaIds.size
                                val msg = if (count == 1) container.context.getString(R.string.toast_moved_to_secure_single)
                                else container.context.getString(R.string.toast_moved_to_secure_multi, count)
                                showSnackbar.tryEmit(msg)
                            }
                        } else secureRepo.rollback(request.secureIds)
                    }

                is ConsentRequest.Overwrite -> {
                    val uri = pendingOverwriteUri
                    val bmp = pendingOverwriteBitmap
                    val cb = pendingOverwriteCallback
                    var succeeded = false
                    try {
                        if (approved && uri != null && bmp != null) {
                            val currentItem = mediaRepo.allItems.value.firstOrNull { it.uri == uri }
                            val preservedDateMs = currentItem?.dateTakenMs
                            editorRepo.overwrite(uri, bmp, preservedDateMs, currentItem?.absolutePath)
                            val id = currentItem?.id ?: uri.lastPathSegment?.toLongOrNull()
                            if (id != null && preservedDateMs != null && preservedDateMs > 0L) {
                                container.mediaRepository.preserveDateTaken(id, preservedDateMs)
                            }
                            if (id != null) {
                                container.thumbnailRepository.putDirect(id, bmp, 0L)
                            }
                            if (currentItem != null) {
                                container.thumbnailRepository.putDirect(currentItem.id, bmp, currentItem.dateModifiedSec)
                            }
                            container.mediaRepository.scan()
                            refreshTrigger++
                            
                            val modified = System.currentTimeMillis() / 1000
                            val req1 = coil.request.ImageRequest.Builder(container.context)
                                .data(uri)
                                .setParameter("date_modified", modified)
                                .memoryCacheKey("${uri}_${modified}_${refreshTrigger}")
                                .diskCacheKey("${uri}_${modified}_${refreshTrigger}")
                                .build()
                            coil.Coil.imageLoader(container.context).execute(req1)

                            if (currentItem != null) {
                                val req2 = coil.request.ImageRequest.Builder(container.context)
                                    .data(uri)
                                    .setParameter("date_modified", currentItem.dateModifiedSec)
                                    .memoryCacheKey("${uri}_${currentItem.dateModifiedSec}_${refreshTrigger}")
                                    .diskCacheKey("${uri}_${currentItem.dateModifiedSec}_${refreshTrigger}")
                                    .build()
                                coil.Coil.imageLoader(container.context).execute(req2)
                            }
                            
                            kotlinx.coroutines.delay(150)
                            showSnackbar.tryEmit(container.context.getString(R.string.toast_photo_saved))
                            succeeded = true
                        }
                    } catch (e: Exception) {
                        showSnackbar.tryEmit(container.context.getString(R.string.toast_overwrite_failed, e.message ?: "unknown"))
                    } finally {
                        pendingOverwriteBitmap = null
                        pendingOverwriteUri = null
                        pendingOverwriteCallback = null
                        cb?.invoke(succeeded)
                    }
                }

                is ConsentRequest.Write -> {
                    val action = pendingWriteAction
                    val cb = pendingWriteCallback
                    pendingWriteAction = null
                    pendingWriteCallback = null
                    try {
                        if (approved) action?.invoke()
                    } catch (e: Exception) {
                        e.printStackTrace()
                    } finally {
                        cb?.invoke(approved)
                    }
                }
            }
        }
    }

    companion object {
        val Factory = viewModelFactory { container -> AppViewModel(container) }
    }
}
