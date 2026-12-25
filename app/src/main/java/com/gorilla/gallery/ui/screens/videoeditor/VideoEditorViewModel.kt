package com.gorilla.gallery.ui.screens.videoeditor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.ui.geometry.Rect
import com.gorilla.gallery.AppContainer
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.viewModelFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

class VideoEditorViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.videoEditorRepository

    private val _saving = MutableStateFlow(false)
    val saving: StateFlow<Boolean> = _saving.asStateFlow()

    private val _appliedCropRect = MutableStateFlow<Rect?>(null)
    val appliedCropRect: StateFlow<Rect?> = _appliedCropRect.asStateFlow()

    fun applyCrop(rect: Rect?) {
        _appliedCropRect.value = rect
    }

    fun saveCopy(
        app: AppViewModel,
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        muted: Boolean,
        replacementAudioUri: android.net.Uri?,
        audioStartMs: Long,
        cropRect: android.graphics.RectF?,
        filterPreset: com.gorilla.gallery.data.model.FilterPreset?,
        rotationDegrees: Int = 0,
        onDone: () -> Unit,
    ) {
        if (_saving.value) return
        viewModelScope.launch {
            _saving.value = true
            runCatching {
                repo.saveEditedCopy(
                    item = item,
                    startMs = startMs,
                    endMs = endMs,
                    removeAudio = muted || replacementAudioUri != null,
                    replacementAudioUri = replacementAudioUri,
                    audioStartMs = audioStartMs,
                    cropRect = cropRect,
                    filterPreset = filterPreset,
                    rotationDegrees = rotationDegrees,
                )
            }.onSuccess { savedUri ->
                app.lastSavedCopyUri = savedUri
                app.showSnackbar.tryEmit(container.context.getString(R.string.toast_video_saved))
                container.mediaRepository.scan()
                onDone()
            }.onFailure {
                app.showSnackbar.tryEmit(container.context.getString(R.string.toast_video_export_failed))
            }
            _saving.value = false
        }
    }

    fun overwrite(
        app: AppViewModel,
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        muted: Boolean,
        replacementAudioUri: android.net.Uri?,
        audioStartMs: Long,
        cropRect: android.graphics.RectF?,
        filterPreset: com.gorilla.gallery.data.model.FilterPreset?,
        rotationDegrees: Int = 0,
        onDone: () -> Unit,
    ) {
        if (_saving.value) return
        viewModelScope.launch {
            _saving.value = true
            val tmp = try {
                repo.exportToTempFile(
                    item = item,
                    startMs = startMs,
                    endMs = endMs,
                    removeAudio = muted || replacementAudioUri != null,
                    replacementAudioUri = replacementAudioUri,
                    audioStartMs = audioStartMs,
                    cropRect = cropRect,
                    filterPreset = filterPreset,
                    rotationDegrees = rotationDegrees,
                )
            } catch (e: Exception) {
                app.showSnackbar.tryEmit(container.context.getString(R.string.toast_video_export_failed))
                _saving.value = false
                return@launch
            }

            try {
                repo.overwriteFromTempFile(item, tmp)
                tmp.delete()
                finishOverwriteSuccess(app, item, onDone)
            } catch (sec: SecurityException) {
                // On Android 11+, overwriting a video created by another app (e.g. Camera) needs
                // a one-tap MediaStore write grant; keep tmp ready so we don't re-encode after approval.
                app.requestWriteConsent(listOf(item.uri)) { approved ->
                    if (!approved) {
                        tmp.delete()
                        _saving.value = false
                        return@requestWriteConsent
                    }
                    viewModelScope.launch {
                        try {
                            repo.overwriteFromTempFile(item, tmp)
                            tmp.delete()
                            finishOverwriteSuccess(app, item, onDone)
                        } catch (_: Exception) {
                            tmp.delete()
                            app.showSnackbar.tryEmit(container.context.getString(R.string.toast_video_export_failed))
                            _saving.value = false
                        }
                    }
                }
            } catch (_: Exception) {
                tmp.delete()
                app.showSnackbar.tryEmit(container.context.getString(R.string.toast_video_export_failed))
                _saving.value = false
            }
        }
    }

    private suspend fun finishOverwriteSuccess(
        app: AppViewModel,
        item: MediaItem,
        onDone: () -> Unit,
    ) {
        app.showSnackbar.tryEmit(container.context.getString(R.string.toast_video_overwritten))
        container.mediaRepository.preserveDateTaken(item.id, item.dateTakenMs)
        container.thumbnailRepository.evict(item.id)
        container.mediaRepository.scan()
        val newThumb = container.thumbnailRepository.load(
            uri = item.uri,
            mediaId = item.id,
            sizePx = 640,
            cacheVersion = item.dateModifiedSec,
            path = item.absolutePath,
        )
        if (newThumb != null) {
            container.thumbnailRepository.putDirect(item.id, newThumb, item.dateModifiedSec)
            container.thumbnailRepository.putDirect(item.id, newThumb, 0L)
            (container.context.applicationContext as? com.gorilla.gallery.GalleryApp)?.itemThumbnails?.put(item.uri, newThumb)
        } else {
            (container.context.applicationContext as? com.gorilla.gallery.GalleryApp)?.itemThumbnails?.remove(item.uri)
        }
        app.videoTextureViews.remove(item.id)
        app.editorVideoFrame = null
        app.isViewerVideoReady = false
        app.bumpRefresh()
        withTimeoutOrNull(2500) {
            androidx.compose.runtime.snapshotFlow { app.isViewerVideoReady }.first { it }
        }
        kotlinx.coroutines.delay(100)
        _saving.value = false
        onDone()
    }

    companion object {
        val Factory = viewModelFactory { container -> VideoEditorViewModel(container) }
    }
}
