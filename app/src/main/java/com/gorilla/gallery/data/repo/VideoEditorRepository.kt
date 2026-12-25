@file:android.annotation.SuppressLint("UnsafeOptInUsageError")
package com.gorilla.gallery.data.repo

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import java.io.File
import java.nio.ByteBuffer

class VideoEditorRepository(
    private val context: Context,
    private val mediaRepo: MediaStoreRepository? = null,
) {
    /**
     * Transcodes/clips/filters the video into a temporary MP4 file in [context.cacheDir].
     * Heavy metadata probing and LUT creation run on [Dispatchers.IO]; Media3 Transformer
     * starts and cancels safely on [Dispatchers.Main].
     */
    suspend fun exportToTempFile(
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        removeAudio: Boolean,
        replacementAudioUri: Uri?,
        audioStartMs: Long,
        cropRect: android.graphics.RectF?,
        filterPreset: com.gorilla.gallery.data.model.FilterPreset?,
        rotationDegrees: Int = 0,
    ): File {
        val durationMs = item.durationMs.coerceAtLeast(1L)
        val minSpanMs = minOf(500L, durationMs)
        val safeStartMs = startMs.coerceIn(0L, (durationMs - minSpanMs).coerceAtLeast(0L))
        val safeEndMs = endMs.coerceIn((safeStartMs + minSpanMs).coerceAtMost(durationMs), durationMs)
        val tmp = File(context.cacheDir, "video_edit_${System.currentTimeMillis()}.mp4")

        // Probe real intrinsic dimensions & build LUT off the main thread.
        val (bw, bh, lutEffect) = withContext(Dispatchers.IO) {
            var realWidth = item.width.takeIf { it > 0 } ?: 1920
            var realHeight = item.height.takeIf { it > 0 } ?: 1080
            var realRotation = item.orientation
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, item.uri)
                realWidth = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: realWidth
                realHeight = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: realHeight
                realRotation = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: realRotation
            } catch (_: Exception) {
                // Fall back to MediaStore dimensions if retriever fails.
            } finally {
                runCatching { retriever.release() }
            }

            val isPortrait = (realRotation + rotationDegrees) % 180 != 0
            val baseW = if (isPortrait) realHeight else realWidth
            val baseH = if (isPortrait) realWidth else realHeight

            val lut = if (filterPreset != null && filterPreset != com.gorilla.gallery.data.model.FilterPreset.ORIGINAL) {
                com.gorilla.gallery.data.model.VideoEffects.createFilterLut(filterPreset)
            } else {
                null
            }
            Triple(baseW.coerceAtLeast(2), baseH.coerceAtLeast(2), lut)
        }

        val mediaItem = androidx.media3.common.MediaItem.Builder()
            .setUri(item.uri)
            .setClippingConfiguration(
                androidx.media3.common.MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(safeStartMs)
                    .setEndPositionMs(safeEndMs)
                    .build()
            )
            .build()

        val effects = mutableListOf<androidx.media3.common.Effect>()

        if (rotationDegrees != 0) {
            effects.add(androidx.media3.effect.ScaleAndRotateTransformation.Builder().setRotationDegrees(rotationDegrees.toFloat()).build())
        }

        if (cropRect != null) {
            val left = cropRect.left * 2 - 1
            val right = cropRect.right * 2 - 1
            val top = -(cropRect.top * 2 - 1)
            val bottom = -(cropRect.bottom * 2 - 1)
            effects.add(androidx.media3.effect.Crop(left, right, bottom, top))
        }

        if (lutEffect != null) {
            effects.add(lutEffect)
        }

        // Fix the stretch bug: Force the encoder output dimensions to match the rotated frames.
        var finalW = if (cropRect != null) (bw * cropRect.width()).toInt() else bw
        var finalH = if (cropRect != null) (bh * cropRect.height()).toInt() else bh
        finalW = (finalW - (finalW % 2)).coerceAtLeast(2)
        finalH = (finalH - (finalH % 2)).coerceAtLeast(2)

        effects.add(androidx.media3.effect.Presentation.createForWidthAndHeight(finalW, finalH, androidx.media3.effect.Presentation.LAYOUT_SCALE_TO_FIT))

        val editedMediaItem = androidx.media3.transformer.EditedMediaItem.Builder(mediaItem)
            .setRemoveAudio(removeAudio)
            .setEffects(androidx.media3.transformer.Effects(emptyList(), effects))
            .build()

        val composition: androidx.media3.transformer.Composition = if (replacementAudioUri != null) {
            val audioMediaItem = androidx.media3.common.MediaItem.Builder()
                .setUri(replacementAudioUri)
                .setClippingConfiguration(
                    androidx.media3.common.MediaItem.ClippingConfiguration.Builder()
                        .setStartPositionMs(audioStartMs)
                        .build()
                )
                .build()
            val audioEditedItem = androidx.media3.transformer.EditedMediaItem.Builder(audioMediaItem)
                .setRemoveVideo(true)
                .build()

            val videoSeq = androidx.media3.transformer.EditedMediaItemSequence.Builder(editedMediaItem).build()
            val audioSeq = androidx.media3.transformer.EditedMediaItemSequence.Builder(audioEditedItem)
                .setIsLooping(true)
                .build()

            androidx.media3.transformer.Composition.Builder(listOf(videoSeq, audioSeq))
                .experimentalSetForceAudioTrack(true)
                .build()
        } else {
            androidx.media3.transformer.Composition.Builder(
                listOf(androidx.media3.transformer.EditedMediaItemSequence.Builder(editedMediaItem).build())
            ).build()
        }

        return withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val transformer = androidx.media3.transformer.Transformer.Builder(context)
                    .addListener(object : androidx.media3.transformer.Transformer.Listener {
                        override fun onCompleted(composition: androidx.media3.transformer.Composition, exportResult: androidx.media3.transformer.ExportResult) {
                            if (cont.isActive) {
                                cont.resume(tmp)
                            } else {
                                tmp.delete()
                            }
                        }

                        override fun onError(composition: androidx.media3.transformer.Composition, exportResult: androidx.media3.transformer.ExportResult, exportException: androidx.media3.transformer.ExportException) {
                            tmp.delete()
                            if (cont.isActive) {
                                cont.resumeWithException(exportException)
                            }
                        }
                    })
                    .build()

                transformer.start(composition, tmp.absolutePath)

                cont.invokeOnCancellation {
                    Handler(Looper.getMainLooper()).post {
                        runCatching { transformer.cancel() }
                        tmp.delete()
                    }
                }
            }
        }
    }

    /** Copies a transcoded temporary file over [item]'s original URI on [Dispatchers.IO], preserving original Date Taken. */
    suspend fun overwriteFromTempFile(item: MediaItem, tmp: File): Uri = withContext(Dispatchers.IO) {
        if (item.dateTakenMs > 0L) {
            MediaIo.stampMp4CreationDate(tmp, item.dateTakenMs)
        }
        context.contentResolver.openOutputStream(item.uri, "wt")?.use { out ->
            tmp.inputStream().use { input ->
                input.copyTo(out)
            }
        } ?: error("Cannot open ${item.uri} for overwrite")
        if (item.dateTakenMs > 0L) {
            runCatching {
                val values = android.content.ContentValues().apply {
                    put(android.provider.MediaStore.MediaColumns.DATE_TAKEN, item.dateTakenMs)
                }
                context.contentResolver.update(item.uri, values, null, null)
            }
        }
        MediaIo.rescanFile(context, item.absolutePath)
        item.uri
    }

    /** Inserts a transcoded temporary file into MediaStore right in front of [item] on [Dispatchers.IO]. */
    suspend fun insertCopyFromTempFile(item: MediaItem, tmp: File): Uri = withContext(Dispatchers.IO) {
        val base = item.displayName.substringBeforeLast('.').ifBlank { "video" }
        val name = "${base}_edited_${System.currentTimeMillis()}.mp4"
        val copyDateMs = MediaIo.copyDateTakenMs(item.dateTakenMs)
        val targetPath = item.relativePath
            .takeIf { it.isNotBlank() && !item.isSecured }
            ?: "Movies/GorillaGallery/"
        val inserted = MediaIo.insertFromFile(
            context = context,
            source = tmp,
            displayName = name,
            mimeType = "video/mp4",
            type = MediaType.VIDEO,
            relativePath = targetPath,
            dateTakenMs = copyDateMs,
            fallbackRelativePath = "Movies/GorillaGallery/",
        )
        if (targetPath.equals("Movies/GorillaGallery/", ignoreCase = true)) {
            mediaRepo?.setFolderHidden("Movies/GorillaGallery/", false)
        }
        inserted
    }

    suspend fun saveEditedCopy(
        item: MediaItem,
        startMs: Long,
        endMs: Long,
        removeAudio: Boolean,
        replacementAudioUri: Uri?,
        audioStartMs: Long,
        cropRect: android.graphics.RectF?,
        filterPreset: com.gorilla.gallery.data.model.FilterPreset?,
        rotationDegrees: Int = 0,
        overwrite: Boolean = false,
    ): Uri {
        val tmp = exportToTempFile(
            item = item,
            startMs = startMs,
            endMs = endMs,
            removeAudio = removeAudio,
            replacementAudioUri = replacementAudioUri,
            audioStartMs = audioStartMs,
            cropRect = cropRect,
            filterPreset = filterPreset,
            rotationDegrees = rotationDegrees,
        )
        return try {
            if (overwrite) {
                overwriteFromTempFile(item, tmp)
            } else {
                insertCopyFromTempFile(item, tmp)
            }
        } finally {
            tmp.delete()
        }
    }

    private fun muxTrimmedCopy(
        source: Uri,
        output: File,
        startUs: Long,
        endUs: Long,
        removeAudio: Boolean,
    ) {
        val resolver = context.contentResolver
        val retriever = MediaMetadataRetriever()
        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null
        var sourceFd: ParcelFileDescriptor? = null

        try {
            sourceFd = resolver.openFileDescriptor(source, "r") ?: error("Cannot open $source")
            extractor.setDataSource(sourceFd.fileDescriptor)
            retriever.setDataSource(sourceFd.fileDescriptor)

            muxer = MediaMuxer(output.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)
                ?.toIntOrNull()
                ?.takeIf { it != 0 }
                ?.let { muxer.setOrientationHint(it) }

            val muxerTrackByExtractorTrack = mutableMapOf<Int, Int>()
            for (trackIndex in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(trackIndex)
                val mime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                val isAudio = mime.startsWith("audio/")
                val isVideo = mime.startsWith("video/")
                if (!isVideo && !isAudio) continue
                if (removeAudio && isAudio) continue

                extractor.selectTrack(trackIndex)
                muxerTrackByExtractorTrack[trackIndex] = muxer.addTrack(format)
            }

            check(muxerTrackByExtractorTrack.isNotEmpty()) { "No editable tracks found" }
            muxer.start()

            val bufferSize = maxInputSize(extractor).coerceAtLeast(1 * 1024 * 1024)
            val buffer = ByteBuffer.allocateDirect(bufferSize)
            val info = MediaCodec.BufferInfo()

            val lastPtsByTrack = mutableMapOf<Int, Long>()
            var baseTimeUs = -1L

            extractor.seekTo(startUs, MediaExtractor.SEEK_TO_PREVIOUS_SYNC)
            while (true) {
                val sampleTrack = extractor.sampleTrackIndex
                if (sampleTrack < 0) break

                val sampleTimeUs = extractor.sampleTime
                if (sampleTimeUs < 0) break

                if (sampleTimeUs > endUs) {
                    extractor.unselectTrack(sampleTrack)
                    extractor.advance()
                    continue
                }

                val muxerTrack = muxerTrackByExtractorTrack[sampleTrack]
                if (muxerTrack == null) {
                    extractor.advance()
                    continue
                }

                if (baseTimeUs == -1L) {
                    baseTimeUs = sampleTimeUs
                }

                buffer.clear()
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) {
                    extractor.unselectTrack(sampleTrack)
                    extractor.advance()
                    continue
                }
                
                var pts = sampleTimeUs - baseTimeUs
                val lastPts = lastPtsByTrack.getOrDefault(sampleTrack, -1L)
                if (pts <= lastPts) {
                    pts = lastPts + 100 // ensure strictly increasing PTS per track
                }
                lastPtsByTrack[sampleTrack] = pts

                info.set(
                    0,
                    sampleSize,
                    pts,
                    if ((extractor.sampleFlags and MediaExtractor.SAMPLE_FLAG_SYNC) != 0) MediaCodec.BUFFER_FLAG_KEY_FRAME else 0,
                )
                muxer.writeSampleData(muxerTrack, buffer, info)
                extractor.advance()
            }
        } finally {
            runCatching { muxer?.stop() }
            runCatching { muxer?.release() }
            extractor.release()
            retriever.release()
            runCatching { sourceFd?.close() }
        }
    }

    private fun maxInputSize(extractor: MediaExtractor): Int {
        var maxSize = 0
        for (i in 0 until extractor.trackCount) {
            val format = extractor.getTrackFormat(i)
            if (format.containsKey(MediaFormat.KEY_MAX_INPUT_SIZE)) {
                maxSize = maxOf(maxSize, format.getInteger(MediaFormat.KEY_MAX_INPUT_SIZE))
            }
        }
        return maxSize
    }
}
