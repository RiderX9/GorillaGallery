package com.gorilla.gallery

import android.app.Application
import android.content.Context
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.ImageDecoderDecoder
import coil.decode.VideoFrameDecoder
import coil.memory.MemoryCache
import com.gorilla.gallery.data.db.AppDatabase
import com.gorilla.gallery.data.repo.AlbumRepository
import com.gorilla.gallery.data.repo.FaceIndexRepository
import com.gorilla.gallery.data.repo.FavoritesRepository
import com.gorilla.gallery.data.repo.ImageLabelRepository
import com.gorilla.gallery.data.repo.MediaStoreRepository
import com.gorilla.gallery.data.repo.ObjectIndexRepository
import com.gorilla.gallery.data.repo.PhotoEditorRepository
import com.gorilla.gallery.data.repo.SecureFolderRepository
import com.gorilla.gallery.data.repo.TextIndexRepository
import com.gorilla.gallery.data.repo.ThumbnailRepository
import com.gorilla.gallery.data.repo.TrashRepository
import com.gorilla.gallery.data.repo.VideoEditorRepository
import com.gorilla.gallery.data.settings.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.launch
import java.util.concurrent.Executors

/**
 * Application-scoped dependency container (manual DI — no Hilt for this size). Exposed
 * through [container] and consumed by ViewModel factories via CreationExtras.
 */
class GalleryApp : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    val itemBounds = androidx.compose.runtime.mutableStateMapOf<android.net.Uri, androidx.compose.ui.geometry.Rect>()
    val itemThumbnails = BoundedThumbnailCache(maxEntries = 120)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.gorilla.gallery.data.service.NewMediaJobService.scheduleJob(this)
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            runCatching {
                val current = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")
                val cutoffMs = System.currentTimeMillis() - 24L * 60L * 60L * 1000L
                cacheDir.listFiles { file ->
                    file.isFile && file.name.startsWith("GorillaGallery-") && file.name.endsWith(".apk")
                }?.forEach { apk ->
                    val ver = apk.name
                        .removePrefix("GorillaGallery-")
                        .removeSuffix(".apk")
                        .removePrefix("v")
                        .removePrefix("V")
                    val isOldOrInstalled = ver.isBlank() ||
                        !com.gorilla.gallery.utils.VersionUtils.isNewerVersion(current, ver) ||
                        apk.lastModified() < cutoffMs
                    if (isOldOrInstalled) {
                        apk.delete()
                    }
                }
            }
        }
    }

    override fun newImageLoader(): ImageLoader = container.imageLoader
}

class BoundedThumbnailCache(maxEntries: Int) {
    private val cache = android.util.LruCache<android.net.Uri, android.graphics.Bitmap>(maxEntries)

    operator fun get(uri: android.net.Uri): android.graphics.Bitmap? =
        cache.get(uri)?.takeUnless { it.isRecycled }

    operator fun set(uri: android.net.Uri, bitmap: android.graphics.Bitmap) {
        put(uri, bitmap)
    }

    fun put(uri: android.net.Uri, bitmap: android.graphics.Bitmap): android.graphics.Bitmap? {
        if (bitmap.isRecycled) return null
        return cache.put(uri, bitmap)
    }

    fun remove(uri: android.net.Uri): android.graphics.Bitmap? = cache.remove(uri)
}

class AppContainer(app: GalleryApp) {
    val context: Context = app.applicationContext
    private val database = AppDatabase.get(app)
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val imageDecodeDispatcher = Executors.newFixedThreadPool(2) { runnable ->
        Thread(runnable, "coil-low-priority-decode").apply {
            priority = Thread.MIN_PRIORITY
        }
    }.asCoroutineDispatcher()

    /** Single Coil loader that also renders video first-frames as thumbnails and decodes SVGs. */
    val imageLoader: ImageLoader = ImageLoader.Builder(context)
        .components {
            add(ImageDecoderDecoder.Factory())
            add(VideoFrameDecoder.Factory())
            add(WhiteBgSvgDecoderFactory())
        }
        .fetcherDispatcher(imageDecodeDispatcher)
        .decoderDispatcher(imageDecodeDispatcher)
        .memoryCache {
            MemoryCache.Builder(context)
                .maxSizePercent(0.30)
                .build()
        }
        .crossfade(true)
        .build()
        .also { coil.Coil.setImageLoader(it) }

    val settingsRepository = SettingsRepository(context)
    val mediaRepository = MediaStoreRepository(context, database)
    val albumRepository = AlbumRepository(context, mediaRepository)
    val imageLabelRepository = ImageLabelRepository(database)
    val faceIndexRepository = FaceIndexRepository(database, appScope)
    val objectIndexRepository = ObjectIndexRepository(database)
    val textIndexRepository = TextIndexRepository(database)
    val favoritesRepository = FavoritesRepository(database, mediaRepository)
    val trashRepository = TrashRepository(context, database, mediaRepository)
    val secureFolderRepository = SecureFolderRepository(context, database, mediaRepository)
    val photoEditorRepository = PhotoEditorRepository(context, mediaRepository)
    val videoEditorRepository = VideoEditorRepository(context, mediaRepository)
    val thumbnailRepository = ThumbnailRepository(context)
}

/**
 * Wraps Coil's [coil.decode.SvgDecoder.Factory] so decoded SVGs are composited onto a solid white
 * canvas, matching [ThumbnailRepository] thumbnails in the full-screen viewer.
 */
private class WhiteBgSvgDecoderFactory : coil.decode.Decoder.Factory {
    private val delegate = coil.decode.SvgDecoder.Factory()

    override fun create(
        result: coil.fetch.SourceResult,
        options: coil.request.Options,
        imageLoader: ImageLoader,
    ): coil.decode.Decoder? {
        val inner = delegate.create(result, options, imageLoader) ?: return null
        return coil.decode.Decoder {
            val decoded = inner.decode() ?: return@Decoder null
            val bmpDrawable = decoded.drawable as? android.graphics.drawable.BitmapDrawable
                ?: return@Decoder decoded
            val src = bmpDrawable.bitmap
            if (src.width <= 0 || src.height <= 0) return@Decoder decoded
            val out = android.graphics.Bitmap.createBitmap(
                src.width,
                src.height,
                android.graphics.Bitmap.Config.ARGB_8888,
            )
            val canvas = android.graphics.Canvas(out)
            canvas.drawColor(android.graphics.Color.WHITE)
            canvas.drawBitmap(src, 0f, 0f, null)
            src.recycle()
            coil.decode.DecodeResult(
                drawable = android.graphics.drawable.BitmapDrawable(options.context.resources, out),
                isSampled = decoded.isSampled,
            )
        }
    }
}
