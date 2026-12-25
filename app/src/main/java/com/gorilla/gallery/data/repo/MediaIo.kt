package com.gorilla.gallery.data.repo

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import com.gorilla.gallery.data.model.MediaType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import kotlin.coroutines.resume

/** Shared byte-shuffling between content:// URIs, internal files and fresh MediaStore inserts. */
object MediaIo {

    /** Copy the full contents of [src] (a content:// or file:// uri) into [dest]. */
    fun copyUriToFile(resolver: ContentResolver, src: Uri, dest: File) {
        dest.parentFile?.mkdirs()
        resolver.openInputStream(src)?.use { input ->
            dest.outputStream().use { output -> input.copyTo(output) }
        } ?: error("Cannot open $src")
    }

    private val PRESERVED_EXIF_TAGS = arrayOf(
        androidx.exifinterface.media.ExifInterface.TAG_MAKE,
        androidx.exifinterface.media.ExifInterface.TAG_MODEL,
        androidx.exifinterface.media.ExifInterface.TAG_SOFTWARE,
        androidx.exifinterface.media.ExifInterface.TAG_F_NUMBER,
        androidx.exifinterface.media.ExifInterface.TAG_EXPOSURE_TIME,
        androidx.exifinterface.media.ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY,
        androidx.exifinterface.media.ExifInterface.TAG_FOCAL_LENGTH,
        androidx.exifinterface.media.ExifInterface.TAG_FOCAL_LENGTH_IN_35MM_FILM,
        androidx.exifinterface.media.ExifInterface.TAG_FLASH,
        androidx.exifinterface.media.ExifInterface.TAG_WHITE_BALANCE,
        androidx.exifinterface.media.ExifInterface.TAG_METERING_MODE,
        androidx.exifinterface.media.ExifInterface.TAG_LENS_MAKE,
        androidx.exifinterface.media.ExifInterface.TAG_LENS_MODEL,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_LATITUDE,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_LATITUDE_REF,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_LONGITUDE,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_LONGITUDE_REF,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_ALTITUDE,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_ALTITUDE_REF,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_TIMESTAMP,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_DATESTAMP,
        androidx.exifinterface.media.ExifInterface.TAG_GPS_PROCESSING_METHOD,
        androidx.exifinterface.media.ExifInterface.TAG_ARTIST,
        androidx.exifinterface.media.ExifInterface.TAG_COPYRIGHT,
        androidx.exifinterface.media.ExifInterface.TAG_USER_COMMENT,
        androidx.exifinterface.media.ExifInterface.TAG_IMAGE_DESCRIPTION,
        androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME,
        androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME_ORIGINAL,
        androidx.exifinterface.media.ExifInterface.TAG_OFFSET_TIME_DIGITIZED,
    )

    /**
     * Returns a timestamp 1 second newer than [originalDateMs] so a saved copy sits directly
     * in front of the original when sorted newest-first, without crossing into the next day.
     */
    fun copyDateTakenMs(originalDateMs: Long): Long {
        if (originalDateMs <= 0L) return System.currentTimeMillis()
        val zone = java.time.ZoneId.systemDefault()
        val origDay = java.time.Instant.ofEpochMilli(originalDateMs).atZone(zone).toLocalDate()
        val plusOneSec = originalDateMs + 1_000L
        val nextDay = java.time.Instant.ofEpochMilli(plusOneSec).atZone(zone).toLocalDate()
        return if (origDay == nextDay) plusOneSec else originalDateMs
    }

    /** Snapshot camera/GPS/descriptive EXIF tags from [srcUri] before overwriting or copying. */
    fun readPreservedExifTags(context: Context, srcUri: Uri): Map<String, String> =
        runCatching {
            val out = LinkedHashMap<String, String>()
            context.contentResolver.openInputStream(srcUri)?.use { stream ->
                val srcExif = androidx.exifinterface.media.ExifInterface(stream)
                for (tag in PRESERVED_EXIF_TAGS) {
                    val value = srcExif.getAttribute(tag)
                    if (!value.isNullOrEmpty()) {
                        out[tag] = value
                    }
                }
            }
            out
        }.getOrDefault(emptyMap())

    /**
     * Write preserved EXIF tags and [targetDateMs] onto a freshly baked JPEG [dstFile].
     * Always forces ORIENTATION_NORMAL since baked pixels are already upright.
     */
    fun applyExifMetadata(
        dstFile: File,
        preservedTags: Map<String, String>,
        targetDateMs: Long?,
    ) {
        runCatching {
            val dstExif = androidx.exifinterface.media.ExifInterface(dstFile)
            for ((tag, value) in preservedTags) {
                dstExif.setAttribute(tag, value)
            }
            dstExif.setAttribute(
                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL.toString(),
            )
            if (targetDateMs != null && targetDateMs > 0L) {
                val sdf = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
                val dateStr = sdf.format(java.util.Date(targetDateMs))
                dstExif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL, dateStr)
                dstExif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_DIGITIZED, dateStr)
                dstExif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME, dateStr)
            }
            dstExif.saveAttributes()
        }
    }

    /** Patch MP4 mvhd/tkhd/mdhd creation & modification timestamps so Android MediaStore keeps [dateMs]. */
    fun stampMp4CreationDate(file: File, dateMs: Long): Boolean {
        if (dateMs <= 0L || !file.exists() || !file.canWrite()) return false
        return runCatching {
            java.io.RandomAccessFile(file, "rw").use { raf ->
                val epoch1904 = 2082844800L
                val mp4TimeSec = ((dateMs / 1000L) + epoch1904).coerceAtLeast(0L)
                val fileLength = raf.length()

                fun scanBoxes(endOffset: Long) {
                    while (raf.filePointer < endOffset) {
                        val boxPos = raf.filePointer
                        if (boxPos + 8 > endOffset) break
                        val sizeInt = raf.readInt()
                        val typeBytes = ByteArray(4)
                        raf.readFully(typeBytes)
                        val type = String(typeBytes, Charsets.US_ASCII)

                        val boxSize = when (sizeInt) {
                            1 -> if (boxPos + 16 <= endOffset) raf.readLong() else return
                            0 -> endOffset - boxPos
                            else -> sizeInt.toLong() and 0xFFFFFFFFL
                        }
                        if (boxSize < 8 || boxPos + boxSize > fileLength) break

                        if (type == "moov" || type == "trak" || type == "mdia") {
                            scanBoxes(boxPos + boxSize)
                        } else if (type == "mvhd" || type == "tkhd" || type == "mdhd") {
                            val headerSize = if (sizeInt == 1) 16 else 8
                            val dataPos = boxPos + headerSize
                            raf.seek(dataPos)
                            val version = raf.readByte().toInt()
                            raf.skipBytes(3)
                            if (version == 0) {
                                raf.writeInt(mp4TimeSec.toInt())
                                raf.writeInt(mp4TimeSec.toInt())
                            } else if (version == 1) {
                                raf.writeLong(mp4TimeSec)
                                raf.writeLong(mp4TimeSec)
                            }
                        }
                        raf.seek(boxPos + boxSize)
                    }
                }
                scanBoxes(fileLength)
                true
            }
        }.getOrDefault(false)
    }

    /**
     * Insert a brand-new media file the app owns (no consent intent needed) and stream
     * [source] file's bytes into it. Used by Trash-restore and Secure-folder move-out and
     * the editor's "save copy". Returns the new content uri.
     */
    fun insertFromFile(
        context: Context,
        source: File,
        displayName: String,
        mimeType: String,
        type: MediaType,
        relativePath: String,
        dateTakenMs: Long? = null,
        fallbackRelativePath: String? = null,
    ): Uri {
        val resolver = context.contentResolver
        val collection = if (type == MediaType.VIDEO) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        }
        val safePath = relativePath.ifBlank {
            if (type == MediaType.VIDEO) "Movies/" else "Pictures/"
        }.let { if (it.endsWith("/")) it else "$it/" }

        if (dateTakenMs != null && dateTakenMs > 0L) {
            if (type == MediaType.IMAGE) {
                try {
                    val exif = androidx.exifinterface.media.ExifInterface(source)
                    val sdf = java.text.SimpleDateFormat("yyyy:MM:dd HH:mm:ss", java.util.Locale.US)
                    val dateStr = sdf.format(java.util.Date(dateTakenMs))
                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_ORIGINAL, dateStr)
                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME_DIGITIZED, dateStr)
                    exif.setAttribute(androidx.exifinterface.media.ExifInterface.TAG_DATETIME, dateStr)
                    exif.saveAttributes()
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            } else if (type == MediaType.VIDEO) {
                stampMp4CreationDate(source, dateTakenMs)
            }
            // Set file system modified date as a fallback for the scanner
            source.setLastModified(dateTakenMs)
        }

        val values = ContentValues().apply {
            put(MediaStore.MediaColumns.DISPLAY_NAME, displayName)
            put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
            put(MediaStore.MediaColumns.RELATIVE_PATH, safePath)
            dateTakenMs?.takeIf { it > 0L }?.let {
                put(MediaStore.MediaColumns.DATE_TAKEN, it)
                put(MediaStore.MediaColumns.DATE_ADDED, it / 1000)
                put(MediaStore.MediaColumns.DATE_MODIFIED, it / 1000)
            }
            put(MediaStore.MediaColumns.IS_PENDING, 1)
        }
        var uri: Uri? = null
        try {
            uri = resolver.insert(collection, values)
        } catch (e: Exception) {
            e.printStackTrace()
        }
        if (uri == null) {
            // Fallback if the OS rejects or returns null for the original relative path (e.g. Download/ for images)
            val fallback = (fallbackRelativePath ?: if (type == MediaType.VIDEO) "Movies/Restored/" else "Pictures/Restored/")
                .let { if (it.endsWith("/")) it else "$it/" }
            values.put(MediaStore.MediaColumns.RELATIVE_PATH, fallback)
            try {
                uri = resolver.insert(collection, values)
            } catch (e2: Exception) {
                e2.printStackTrace()
            }
        }
        if (uri == null) error("MediaStore insert failed")

        try {
            resolver.openOutputStream(uri)?.use { out ->
                source.inputStream().use { it.copyTo(out) }
            } ?: error("Cannot open output for $uri")
            values.clear()
            values.put(MediaStore.MediaColumns.IS_PENDING, 0)
            dateTakenMs?.takeIf { it > 0L }?.let {
                values.put(MediaStore.MediaColumns.DATE_TAKEN, it)
                values.put(MediaStore.MediaColumns.DATE_ADDED, it / 1000)
                values.put(MediaStore.MediaColumns.DATE_MODIFIED, it / 1000)
            }
            resolver.update(uri, values, null, null)
            return uri
        } catch (e: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            throw e
        }
    }

    /** Trigger Android's MediaScanner on [absolutePath] and wait briefly for indexing to settle. */
    suspend fun rescanFile(context: Context, absolutePath: String?) {
        val path = absolutePath?.takeIf { it.isNotBlank() && File(it).exists() } ?: return
        withContext(Dispatchers.IO) {
            withTimeoutOrNull(1_500L) {
                suspendCancellableCoroutine { cont ->
                    runCatching {
                        MediaScannerConnection.scanFile(context.applicationContext, arrayOf(path), null) { _, _ ->
                            if (cont.isActive) cont.resume(Unit)
                        }
                    }.onFailure {
                        if (cont.isActive) cont.resume(Unit)
                    }
                }
            }
        }
    }

    fun extOf(mimeType: String, fallback: String = "jpg"): String =
        when (val sub = mimeType.substringAfterLast('/').lowercase()) {
            "jpeg" -> "jpg"
            "svg+xml" -> "svg"
            "", "*" -> fallback
            else -> sub
        }
}
