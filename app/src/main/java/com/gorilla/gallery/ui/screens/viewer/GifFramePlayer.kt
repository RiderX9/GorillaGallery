package com.gorilla.gallery.ui.screens.viewer

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.bumptech.glide.gifdecoder.GifDecoder
import com.bumptech.glide.gifdecoder.GifHeaderParser
import com.bumptech.glide.gifdecoder.StandardGifDecoder
import com.kyant.backdrop.Backdrop
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import me.saket.telephoto.zoomable.ZoomableState
import java.io.File
import java.nio.ByteBuffer
import kotlin.math.roundToInt

private const val MAX_GIF_BYTES = 40 * 1024 * 1024 // 40 MB safety cap
private const val MAX_GIF_DIM_PX = 1920
private const val IN_FLIGHT_FRAME_BUFFER = 3

/**
 * Thread-safe bitmap pool for [StandardGifDecoder].
 *
 * [release] is intentionally a no-op so [StandardGifDecoder]'s internal previous-frame buffer
 * and bitmaps still being rendered by HWUI are never overwritten prematurely. Published frame
 * bitmaps are only returned via [returnFrameBitmap] after [IN_FLIGHT_FRAME_BUFFER] newer frames
 * have been published.
 */
private class GifBitmapPoolProvider : GifDecoder.BitmapProvider {
    private val lock = Any()
    private val freeBitmaps = ArrayDeque<Bitmap>(4)

    override fun obtain(width: Int, height: Int, config: Bitmap.Config): Bitmap {
        synchronized(lock) {
            val iter = freeBitmaps.iterator()
            while (iter.hasNext()) {
                val candidate = iter.next()
                if (!candidate.isRecycled &&
                    candidate.width == width &&
                    candidate.height == height &&
                    candidate.config == config
                ) {
                    iter.remove()
                    return candidate
                }
            }
        }
        return Bitmap.createBitmap(width, height, config)
    }

    override fun release(bitmap: Bitmap) {
        // Intentionally ignored — see class KDoc.
    }

    fun returnFrameBitmap(bitmap: Bitmap) {
        if (bitmap.isRecycled) return
        synchronized(lock) {
            if (freeBitmaps.size < 4) {
                freeBitmaps.addLast(bitmap)
            }
        }
    }

    fun clearPool() {
        synchronized(lock) {
            freeBitmaps.clear()
        }
    }

    override fun obtainByteArray(size: Int): ByteArray = ByteArray(size)

    override fun release(bytes: ByteArray) = Unit

    override fun obtainIntArray(size: Int): IntArray = IntArray(size)

    override fun release(array: IntArray) = Unit
}

@Stable
internal class GifFramePlayerState(
    val frameState: State<ImageBitmap?>,
    val frameTickState: State<Int>,
    val fallbackToCoilState: State<Boolean>,
    val decodedSizeState: State<IntSize?>,
) {
    val frame: ImageBitmap? get() = frameState.value
    val frameTick: Int get() = frameTickState.value
    val fallbackToCoil: Boolean get() = fallbackToCoilState.value
    val decodedSize: IntSize? get() = decodedSizeState.value
}

/**
 * Decodes a GIF off the main thread using [StandardGifDecoder] and publishes pure [ImageBitmap]
 * frames.
 *
 * Unlike Android's hardware [android.graphics.drawable.AnimatedImageDrawable], plain [ImageBitmap]
 * frames have no shared native HWUI animation functor, so the main viewer window and separate
 * liquid-glass [androidx.compose.material3.ModalBottomSheet] dialog windows can render the exact
 * same frame simultaneously in complete lockstep without racing over a single dirty flag.
 */
@Composable
internal fun rememberGifFramePlayer(
    context: Context,
    uri: Uri,
    refreshTrigger: Int,
    isPlaying: Boolean,
    onFramePublished: () -> Unit = {},
): GifFramePlayerState {
    val frameState = remember(uri, refreshTrigger) { mutableStateOf<ImageBitmap?>(null) }
    val frameTickState = remember(uri, refreshTrigger) { mutableIntStateOf(0) }
    val fallbackToCoilState = remember(uri, refreshTrigger) { mutableStateOf(false) }
    val decodedSizeState = remember(uri, refreshTrigger) { mutableStateOf<IntSize?>(null) }

    val lifecycleOwner = LocalLifecycleOwner.current
    var isResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val session = remember(uri, refreshTrigger) {
        object {
            val lock = Any()
            val provider = GifBitmapPoolProvider()
            val publishedQueue = ArrayDeque<Bitmap>(IN_FLIGHT_FRAME_BUFFER + 1)
            var decoder: StandardGifDecoder? = null
            var currentDelayMs: Long = 100L
            var released: Boolean = false
        }
    }
    var decoderReady by remember(uri, refreshTrigger) { mutableStateOf(false) }

    // Load & decode frame 0 once per URI/refreshTrigger.
    LaunchedEffect(uri, refreshTrigger) {
        val initResult = withContext(Dispatchers.IO) {
            runCatching {
                val bytes = readGifBytesCapped(context, uri, MAX_GIF_BYTES) ?: return@runCatching null
                val header = GifHeaderParser().setData(bytes).parseHeader()
                if (header.status != GifDecoder.STATUS_OK ||
                    header.numFrames <= 0 ||
                    header.width <= 0 ||
                    header.height <= 0
                ) {
                    return@runCatching null
                }
                var sampleSize = 1
                val maxDim = maxOf(header.width, header.height)
                while (maxDim / sampleSize > MAX_GIF_DIM_PX) {
                    sampleSize *= 2
                }
                val decoder = StandardGifDecoder(
                    session.provider,
                    header,
                    ByteBuffer.wrap(bytes),
                    sampleSize,
                )
                decoder.advance()
                val firstBmp = decoder.nextFrame ?: run {
                    decoder.clear()
                    return@runCatching null
                }
                val firstDelay = decoder.nextDelay.coerceAtLeast(16).toLong()
                Triple(decoder, firstBmp, firstDelay)
            }.getOrNull()
        }

        if (initResult == null) {
            fallbackToCoilState.value = true
            return@LaunchedEffect
        }

        val (decoder, firstBmp, firstDelay) = initResult
        var shouldRelease = false
        synchronized(session.lock) {
            if (session.released) {
                shouldRelease = true
            } else {
                session.decoder = decoder
                session.currentDelayMs = firstDelay
                session.publishedQueue.addLast(firstBmp)
            }
        }
        if (shouldRelease) {
            decoder.clear()
            return@LaunchedEffect
        }

        decodedSizeState.value = IntSize(decoder.width, decoder.height)
        frameState.value = firstBmp.asImageBitmap()
        frameTickState.intValue++
        onFramePublished()
        decoderReady = true
    }

    // Drift-corrected background frame decode loop while playing & resumed.
    LaunchedEffect(decoderReady, isPlaying, isResumed, uri, refreshTrigger) {
        if (!decoderReady || !isPlaying || !isResumed) return@LaunchedEffect
        val frameCount = synchronized(session.lock) { session.decoder?.frameCount ?: 0 }
        if (frameCount <= 1) return@LaunchedEffect

        var targetShowTime = SystemClock.uptimeMillis() + session.currentDelayMs
        while (isActive) {
            val decoded = withContext(Dispatchers.Default) {
                synchronized(session.lock) {
                    val dec = session.decoder
                    if (session.released || dec == null) return@withContext null
                    dec.advance()
                    val bmp = dec.nextFrame ?: return@withContext null
                    val nextDelay = dec.nextDelay.coerceAtLeast(16).toLong()
                    bmp to nextDelay
                }
            } ?: break

            val (nextBmp, nextDelay) = decoded
            val imageBitmap = nextBmp.asImageBitmap()

            val waitMs = targetShowTime - SystemClock.uptimeMillis()
            if (waitMs > 0L) {
                delay(waitMs)
            }

            withContext(Dispatchers.Main.immediate) {
                if (isActive && !session.released) {
                    frameState.value = imageBitmap
                    frameTickState.intValue++
                    onFramePublished()
                }
            }

            synchronized(session.lock) {
                if (!session.released) {
                    session.publishedQueue.addLast(nextBmp)
                    if (session.publishedQueue.size > IN_FLIGHT_FRAME_BUFFER) {
                        val old = session.publishedQueue.removeFirst()
                        session.provider.returnFrameBitmap(old)
                    }
                    session.currentDelayMs = nextDelay
                }
            }

            val now = SystemClock.uptimeMillis()
            targetShowTime = maxOf(targetShowTime + nextDelay, now)
        }
    }

    // Clean up decoder off the main thread when this page leaves composition.
    DisposableEffect(uri, refreshTrigger) {
        onDispose {
            CoroutineScope(Dispatchers.Default).launch {
                synchronized(session.lock) {
                    session.released = true
                    session.decoder?.clear()
                    session.decoder = null
                    session.publishedQueue.clear()
                    session.provider.clearPool()
                }
            }
        }
    }

    return remember(uri, refreshTrigger) {
        GifFramePlayerState(
            frameState = frameState,
            frameTickState = frameTickState,
            fallbackToCoilState = fallbackToCoilState,
            decodedSizeState = decodedSizeState,
        )
    }
}

private fun readGifBytesCapped(context: Context, uri: Uri, maxBytes: Int): ByteArray? {
    val stream = runCatching {
        if (uri.scheme == "file" && uri.path != null) {
            File(uri.path!!).inputStream()
        } else {
            context.contentResolver.openInputStream(uri)
        }
    }.getOrNull() ?: return null

    stream.use { input ->
        val out = java.io.ByteArrayOutputStream()
        val buf = ByteArray(16 * 1024)
        var total = 0
        while (true) {
            val read = input.read(buf)
            if (read <= 0) break
            total += read
            if (total > maxBytes) return null
            out.write(buf, 0, read)
        }
        return out.toByteArray()
    }
}

/**
 * Direct [Backdrop] for a playing GIF that draws the active [ImageBitmap] frame directly inside
 * any liquid-glass surface (including separate [androidx.compose.material3.ModalBottomSheet]
 * dialog windows).
 *
 * Reading [frameState] directly inside [drawBackdrop] automatically subscribes Compose's
 * `DrawBackdropNode` to GIF frame updates — no cross-window `LayerBackdrop` dependency, no
 * per-vsync busy loops, and exact frame-for-frame synchronization with the background GIF.
 */
internal fun createDirectGifBackdrop(
    frameState: State<ImageBitmap?>,
    fallbackPreviewProvider: () -> ImageBitmap?,
    containerCoordsProvider: () -> LayoutCoordinates?,
    zoomableState: ZoomableState,
): Backdrop = object : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val frame = frameState.value ?: fallbackPreviewProvider() ?: return
        val coords = coordinates ?: return
        val boxCoords = containerCoordsProvider() ?: return
        if (!coords.isAttached || !boxCoords.isAttached) return
        val boxSize = boxCoords.size
        if (boxSize.width <= 0 || boxSize.height <= 0) return

        withTransform({
            val offset = try {
                boxCoords.localPositionOf(coords)
            } catch (_: Exception) {
                coords.positionInWindow() - boxCoords.positionInWindow()
            }
            translate(-offset.x, -offset.y)
        }) {
            drawRect(
                color = Color.Black,
                size = Size(boxSize.width.toFloat(), boxSize.height.toFloat()),
            )

            val t = zoomableState.contentTransformation
            withTransform({
                if (t.isSpecified) {
                    translate(left = t.offset.x, top = t.offset.y)
                    val pivot = Offset(
                        boxSize.width * t.transformOrigin.pivotFractionX,
                        boxSize.height * t.transformOrigin.pivotFractionY,
                    )
                    if (t.rotationZ != 0f) {
                        rotate(degrees = t.rotationZ, pivot = pivot)
                    }
                    scale(scaleX = t.scale.scaleX, scaleY = t.scale.scaleY, pivot = pivot)
                }
            }) {
                val srcW = frame.width.toFloat()
                val srcH = frame.height.toFloat()
                if (srcW > 0f && srcH > 0f) {
                    val fitScale = minOf(boxSize.width / srcW, boxSize.height / srcH)
                    val dstW = (srcW * fitScale).roundToInt()
                    val dstH = (srcH * fitScale).roundToInt()
                    val dstX = ((boxSize.width - dstW) / 2f).roundToInt()
                    val dstY = ((boxSize.height - dstH) / 2f).roundToInt()
                    drawImage(
                        image = frame,
                        dstOffset = IntOffset(dstX, dstY),
                        dstSize = IntSize(dstW, dstH),
                        filterQuality = FilterQuality.Medium,
                    )
                }
            }
        }
    }
}
