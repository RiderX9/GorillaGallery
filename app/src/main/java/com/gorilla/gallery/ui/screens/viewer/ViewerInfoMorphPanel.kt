package com.gorilla.gallery.ui.screens.viewer

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import androidx.lifecycle.viewModelScope
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.data.model.PhotoExif
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.formatFileSize
import com.gorilla.gallery.ui.components.megapixels
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.pressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val morphDateFmt = DateTimeFormatter.ofPattern("MMMM d, yyyy · EEEE HH:mm", Locale.getDefault())

/**
 * Clean, card-free metadata body rendered inside the viewer's morphing bottom glass pill.
 */
@Composable
fun ViewerInfoMorphContent(
    app: AppViewModel,
    item: MediaItem,
    onDismiss: () -> Unit,
    preloadedExif: PhotoExif? = null,
    interactionsEnabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val appColors = LocalAppColors.current
    val accent = LocalDynamicColors.current.accent
    val titleColor = if (appColors.isDark) Color.White.copy(alpha = 0.96f) else appColors.textPrimary
    val valueColor = if (appColors.isDark) Color.White.copy(alpha = 0.80f) else appColors.textSecondary
    val pillBg = if (appColors.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.06f)
    val pillBorder = if (appColors.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.10f)
    val pillIconTint = if (appColors.isDark) Color.White.copy(alpha = 0.88f) else appColors.textPrimary.copy(alpha = 0.85f)
    val pillTextColor = if (appColors.isDark) Color.White.copy(alpha = 0.90f) else appColors.textPrimary

    val exif by produceState(initialValue = preloadedExif ?: PhotoExif(), key1 = item.id, key2 = preloadedExif) {
        value = preloadedExif ?: app.container.photoEditorRepository.readExif(item)
    }

    val cachedSvgDim = remember(item.id) {
        if (item.format == "SVG") {
            app.container.thumbnailRepository.svgDimensionsCache[item.id]?.let { it.width to it.height }
        } else null
    }
    val svgDimensions by produceState<Pair<Int, Int>?>(cachedSvgDim, item.id) {
        if (value == null && item.format == "SVG" && (item.width == 0 || item.height == 0)) {
            value = withContext(Dispatchers.IO) {
                app.container.thumbnailRepository.getSvgDimensions(item.id, item.uri)?.let { it.width to it.height }
            }
        }
    }
    val actualWidth = svgDimensions?.first ?: item.width
    val actualHeight = svgDimensions?.second ?: item.height

    val fullPath = remember(item.absolutePath, item.relativePath, item.displayName, item.uri) {
        when {
            item.absolutePath.isNotBlank() -> item.absolutePath
            item.relativePath.isNotBlank() -> "/storage/emulated/0/${item.relativePath.trimEnd('/')}/${item.displayName}"
            else -> item.uri.toString()
        }
    }
    val copiedMsg = stringResource(R.string.exif_directory_copied)

    val dateStr = remember(item.dateTakenMs) {
        if (item.dateTakenMs > 0L) {
            Instant.ofEpochMilli(item.dateTakenMs)
                .atZone(ZoneId.systemDefault())
                .format(morphDateFmt)
        } else {
            "—"
        }
    }

    val profileBadge = remember(item.format, item.isVideo, exif.profileBadge) {
        if (item.format == "SVG") "Vector" else (exif.profileBadge ?: if (item.isVideo) "SDR" else "sRGB")
    }

    val fileInfoLine = remember(actualWidth, actualHeight, item.sizeBytes, item.format, item.isVideo, exif.fps, profileBadge) {
        buildList {
            if (actualWidth > 0 && actualHeight > 0) {
                if (!item.isVideo) add(megapixels(actualWidth, actualHeight))
                add("$actualWidth × $actualHeight")
            } else if (item.format == "SVG") {
                add("Vector")
                add("Scalable")
            }
            if (item.isVideo && !exif.fps.isNullOrBlank()) {
                add(exif.fps!!)
            }
            add(formatFileSize(item.sizeBytes))
            if (item.format.isNotBlank()) add(item.format.uppercase())
            if (profileBadge.isNotBlank() && !profileBadge.equals(item.format, ignoreCase = true)) {
                add(profileBadge)
            }
        }.joinToString(" · ")
    }

    val pictureInfoLine = remember(exif) {
        buildList {
            exif.aperture?.takeIf { it.isNotBlank() }?.let { add(it) }
            exif.focalLength?.takeIf { it.isNotBlank() }?.let { add(it) }
            exif.iso?.takeIf { it.isNotBlank() }?.let { add(if (it.startsWith("ISO", ignoreCase = true)) it else "ISO$it") }
            exif.shutter?.takeIf { it.isNotBlank() }?.let { add(it) }
            exif.cameraModel?.takeIf { it.isNotBlank() }?.let { add(it) }
        }.joinToString(" · ")
    }

    val config = androidx.compose.ui.platform.LocalConfiguration.current
    val isLandscape = config.screenWidthDp > config.screenHeightDp
    Column(
        modifier = modifier
            .fillMaxWidth()
            .then(
                if (isLandscape) {
                    Modifier
                        .heightIn(max = (config.screenHeightDp * 0.68f).dp)
                        .then(
                            if (interactionsEnabled) {
                                Modifier.verticalScroll(rememberScrollState())
                            } else {
                                Modifier
                            }
                        )
                } else {
                    Modifier
                }
            )
            .padding(start = 22.dp, end = 22.dp, top = if (isLandscape) 16.dp else 22.dp, bottom = 10.dp),
        verticalArrangement = Arrangement.spacedBy(if (isLandscape) 12.dp else 16.dp),
    ) {
        // Path (display only — Copy path pill handles copying)
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Text(
                text = stringResource(R.string.info_path),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                letterSpacing = (-0.2).sp,
            )
            Text(
                text = fullPath,
                fontSize = 13.5.sp,
                lineHeight = 19.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Date
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = stringResource(R.string.info_date),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                letterSpacing = (-0.2).sp,
            )
            Text(
                text = dateStr,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // File info
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = stringResource(R.string.info_file_info),
                fontSize = 18.sp,
                fontWeight = FontWeight.Bold,
                color = titleColor,
                letterSpacing = (-0.2).sp,
            )
            Text(
                text = fileInfoLine,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = valueColor,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Picture info (only when EXIF data exists)
        if (pictureInfoLine.isNotEmpty()) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    text = stringResource(R.string.info_picture_info),
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = titleColor,
                    letterSpacing = (-0.2).sp,
                )
                Text(
                    text = pictureInfoLine,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = valueColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Location (tap to open in Maps, place name only — no raw coordinates)
        if (!exif.locationName.isNullOrBlank()) {
            val hasCoords = exif.latitude != null && exif.longitude != null
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .then(
                        if (hasCoords && interactionsEnabled) {
                            Modifier
                                .pressScale(scale = 0.94f)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null,
                                ) {
                                    val lat = exif.latitude
                                    val lng = exif.longitude
                                    if (lat != null && lng != null) {
                                        val uri = "geo:$lat,$lng?q=$lat,$lng".toUri()
                                        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                    }
                                }
                        } else {
                            Modifier
                        }
                    ),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.info_location),
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = titleColor,
                        letterSpacing = (-0.2).sp,
                    )
                    if (hasCoords) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = titleColor.copy(alpha = 0.72f),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
                Text(
                    text = exif.locationName!!,
                    fontSize = 13.5.sp,
                    fontWeight = FontWeight.Medium,
                    color = valueColor,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        // Subtle compact 2-pill action row: Copy path + Google Lens
        val directoryPath = remember(item.absolutePath, item.relativePath, item.uri) {
            val parent = item.absolutePath.takeIf { it.isNotBlank() }?.let { File(it).parent }
            when {
                !parent.isNullOrBlank() -> parent
                item.relativePath.isNotBlank() -> "/storage/emulated/0/${item.relativePath.trimEnd('/')}"
                else -> item.uri.toString()
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Copy path pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(if (interactionsEnabled) Modifier.pressScale(scale = 0.96f) else Modifier)
                    .background(pillBg, RoundedCornerShape(percent = 50))
                    .border(1.dp, pillBorder, RoundedCornerShape(percent = 50))
                    .clip(RoundedCornerShape(percent = 50))
                    .then(
                        if (interactionsEnabled) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                clipboard?.setPrimaryClip(ClipData.newPlainText("Directory", directoryPath))
                                app.showSnackbar.tryEmit(copiedMsg)
                            }
                        } else {
                            Modifier
                        }
                    ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = null,
                    tint = pillIconTint,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.info_copy_path),
                    color = pillTextColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            // Google Lens pill
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier
                    .weight(1f)
                    .height(36.dp)
                    .then(if (interactionsEnabled) Modifier.pressScale(scale = 0.96f) else Modifier)
                    .background(pillBg, RoundedCornerShape(percent = 50))
                    .border(1.dp, pillBorder, RoundedCornerShape(percent = 50))
                    .clip(RoundedCornerShape(percent = 50))
                    .then(
                        if (interactionsEnabled) {
                            Modifier.clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                            ) {
                                onDismiss()
                                launchGoogleLensForItem(context, app, item)
                            }
                        } else {
                            Modifier
                        }
                    ),
            ) {
                Icon(
                    painter = painterResource(id = R.drawable.ic_google_lens),
                    contentDescription = null,
                    tint = pillIconTint,
                    modifier = Modifier.size(14.dp),
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = stringResource(R.string.info_google_lens),
                    color = pillTextColor,
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

private fun launchGoogleLensForItem(
    context: Context,
    app: AppViewModel,
    item: MediaItem,
) {
    val launchLens = { shareUri: Uri ->
        val lensIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/*"
            putExtra(Intent.EXTRA_STREAM, shareUri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setClassName(
                "com.google.android.googlequicksearchbox",
                "com.google.android.apps.search.lens.LensShareEntryPointActivity",
            )
        }
        try {
            context.startActivity(lensIntent)
        } catch (e: Exception) {
            Log.e("LensDebug", "Primary Lens intent failed", e)
            val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                type = "image/*"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage("com.google.android.googlequicksearchbox")
            }
            runCatching { context.startActivity(fallbackIntent) }
        }
    }

    if (item.isVideo) {
        app.viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val frame = withContext(Dispatchers.Main) {
                    app.videoTextureViews[item.id]?.bitmap
                }
                if (frame != null) {
                    context.cacheDir.listFiles { _, name -> name.startsWith("lens_video_thumb") }?.forEach { it.delete() }
                    val cacheFile = File(context.cacheDir, "lens_video_thumb_${System.currentTimeMillis()}.jpg")
                    cacheFile.outputStream().use { out ->
                        frame.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                    }
                    val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
                    withContext(Dispatchers.Main) { launchLens(contentUri) }
                }
            }
        }
    } else if (item.isSvg) {
        app.viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                val stream = runCatching { context.contentResolver.openInputStream(item.uri) }.getOrNull()
                    ?: if (item.absolutePath.isNotEmpty() && File(item.absolutePath).exists()) {
                        runCatching { java.io.FileInputStream(item.absolutePath) }.getOrNull()
                    } else null
                val bitmap = stream?.use { s ->
                    val svg = com.caverock.androidsvg.SVG.getFromInputStream(s)
                    val docW = svg.documentWidth
                    val docH = svg.documentHeight
                    val vb = svg.documentViewBox
                    val srcW = if (docW > 0) docW else vb?.width() ?: 1024f
                    val srcH = if (docH > 0) docH else vb?.height() ?: 1024f
                    val maxDim = maxOf(srcW, srcH).coerceAtLeast(1f)
                    val scale = 1440f / maxDim
                    val dstW = (srcW * scale).toInt().coerceAtLeast(1)
                    val dstH = (srcH * scale).toInt().coerceAtLeast(1)
                    if (vb == null && docW > 0 && docH > 0) svg.setDocumentViewBox(0f, 0f, docW, docH)
                    svg.setDocumentWidth("100%")
                    svg.setDocumentHeight("100%")
                    val bmp = android.graphics.Bitmap.createBitmap(dstW, dstH, android.graphics.Bitmap.Config.ARGB_8888)
                    val canvas = android.graphics.Canvas(bmp)
                    canvas.drawColor(android.graphics.Color.WHITE)
                    svg.renderToCanvas(canvas)
                    bmp
                } ?: app.container.thumbnailRepository.getAnyCached(item.id, item.dateModifiedSec)
                if (bitmap != null) {
                    context.cacheDir.listFiles { _, name -> name.startsWith("lens_svg_thumb") }?.forEach { it.delete() }
                    val cacheFile = File(context.cacheDir, "lens_svg_thumb_${System.currentTimeMillis()}.jpg")
                    cacheFile.outputStream().use { out ->
                        bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, out)
                    }
                    val contentUri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", cacheFile)
                    withContext(Dispatchers.Main) { launchLens(contentUri) }
                }
            }
        }
    } else {
        val shareUri = if (item.uri.scheme == "file" || item.isSecured) {
            runCatching {
                item.uri.path?.let { path ->
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", File(path))
                }
            }.getOrNull() ?: item.uri
        } else item.uri
        launchLens(shareUri)
    }
}
