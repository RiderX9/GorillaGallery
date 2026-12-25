package com.gorilla.gallery.ui.screens.viewer

import androidx.compose.runtime.setValue
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.automirrored.rounded.ArrowForwardIos
import androidx.compose.material.icons.outlined.AspectRatio
import androidx.compose.material.icons.outlined.Camera
import androidx.compose.material.icons.outlined.CenterFocusStrong
import androidx.compose.material.icons.outlined.Iso
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.PhotoSizeSelectLarge
import androidx.compose.material.icons.outlined.Save
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.LensBlur
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.basicMarquee
import com.gorilla.gallery.ui.theme.LocalDynamicColors

import androidx.compose.runtime.getValue

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.compose.ui.res.stringResource
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.data.model.PhotoExif
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.LightweightGlassPanel
import com.gorilla.gallery.ui.components.ModalSheetScaffold
import com.gorilla.gallery.ui.components.formatFileSize
import com.gorilla.gallery.ui.components.formatResolution
import com.gorilla.gallery.ui.components.megapixels
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.pressScale
import androidx.compose.ui.Alignment
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.lifecycle.viewModelScope
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val dateFmt = DateTimeFormatter.ofPattern("MMM d, yyyy · h:mm a", Locale.getDefault())



@Composable
fun PhotoInfoSheet(app: AppViewModel, item: MediaItem, onDismiss: () -> Unit, onEditMetadata: () -> Unit) {
    var exifLoaded by remember(item.id) { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(item) {
        app.container.photoEditorRepository.readExif(item)
        exifLoaded = true
    }
    if (!exifLoaded) return

    ModalSheetScaffold(
        onDismiss = onDismiss,
        skipPartiallyExpanded = true,
        enableLens = false,
    ) {
        PhotoInfoSheetContent(
            app = app,
            item = item,
            onDismiss = onDismiss,
            onEditMetadata = onEditMetadata,
        )
    }
}

@Composable
fun PhotoInfoSheetContent(
    app: AppViewModel,
    item: MediaItem,
    onDismiss: () -> Unit,
    onEditMetadata: () -> Unit,
    preloadedExif: PhotoExif? = null,
) {
    val context = LocalContext.current
    var exifLoaded by remember(item.id, preloadedExif) { mutableStateOf(preloadedExif != null) }
    val exif by produceState(initialValue = preloadedExif ?: PhotoExif(), key1 = item, key2 = preloadedExif) {
        if (preloadedExif != null) {
            value = preloadedExif
            exifLoaded = true
        } else {
            value = app.container.photoEditorRepository.readExif(item)
            exifLoaded = true
        }
    }

    val svgDimensions by produceState<Pair<Int, Int>?>(null, item.id) {
        if (item.format == "SVG" && (item.width == 0 || item.height == 0)) {
            value = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(item.uri)?.use { s ->
                        val svg = com.caverock.androidsvg.SVG.getFromInputStream(s)
                        val docW = svg.documentWidth
                        val docH = svg.documentHeight
                        val vb = svg.documentViewBox
                        val w = if (docW > 0) docW.toInt() else vb?.width()?.toInt() ?: 0
                        val h = if (docH > 0) docH.toInt() else vb?.height()?.toInt() ?: 0
                        if (w > 0 && h > 0) Pair(w, h) else null
                    }
                }.getOrNull()
            }
        }
    }
    val actualWidth = svgDimensions?.first ?: item.width
    val actualHeight = svgDimensions?.second ?: item.height

    if (!exifLoaded) return

    val hasValidDate = item.dateTakenMs > 0L
    val dateZdt = if (hasValidDate) Instant.ofEpochMilli(item.dateTakenMs).atZone(ZoneId.systemDefault()) else null
    val dateStr = dateZdt?.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())) ?: "—"
    val timeStr = dateZdt?.format(DateTimeFormatter.ofPattern("h:mm a", Locale.getDefault())) ?: ""

        Column(
            Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            val textColorPrimary = LocalAppColors.current.textPrimary
            val textColorSecondary = LocalAppColors.current.textSecondary
            val accentColor = LocalDynamicColors.current.accent

            // 1. File Identity Header
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = item.displayName,
                        fontSize = 15.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColorPrimary,
                        maxLines = 1,
                        modifier = Modifier.basicMarquee(),
                        letterSpacing = (-0.2).sp
                    )
                    
                    val labels by produceState(emptyList<String>(), item.id) {
                        value = app.container.imageLabelRepository.getTags(item.uri.toString())
                    }
                    val consolidated = consolidateLabels(labels)
                    val subjectLabel = if (consolidated.isNotEmpty()) consolidated.first() else ""

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(top = 3.dp)
                    ) {
                        Text(dateStr, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = textColorSecondary.copy(alpha = 0.72f))
                        if (timeStr.isNotEmpty()) {
                            Box(Modifier.size(3.dp).clip(androidx.compose.foundation.shape.CircleShape).background(textColorSecondary.copy(alpha = 0.4f)))
                            Text(timeStr, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = textColorSecondary.copy(alpha = 0.72f))
                        }
                        if (item.isVideo && !exif.fps.isNullOrEmpty()) {
                            Box(Modifier.size(3.dp).clip(androidx.compose.foundation.shape.CircleShape).background(textColorSecondary.copy(alpha = 0.4f)))
                            Text(exif.fps!!, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = textColorSecondary.copy(alpha = 0.72f))
                        }
                        if (subjectLabel.isNotEmpty()) {
                            Box(Modifier.size(3.dp).clip(androidx.compose.foundation.shape.CircleShape).background(textColorSecondary.copy(alpha = 0.4f)))
                            Text(subjectLabel, fontSize = 11.5.sp, fontWeight = FontWeight.Medium, color = textColorSecondary.copy(alpha = 0.72f))
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(percent = 50))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(percent = 50))
                        .padding(horizontal = 10.dp, vertical = 3.dp)
                ) {
                    Text(
                        text = item.format.uppercase(),
                        color = accentColor,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 0.4.sp
                    )
                }
            }

            // 2. Interactive Location Card
            if (exif.locationName != null) {
                val locInteractionSource = remember { MutableInteractionSource() }
                LightweightGlassPanel(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressScale(scale = 0.94f)
                        .clickable(interactionSource = locInteractionSource, indication = null) {
                            val uri = "geo:${exif.latitude},${exif.longitude}?q=${exif.latitude},${exif.longitude}".toUri()
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 10.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(accentColor.copy(alpha = 0.15f), RoundedCornerShape(12.dp))
                                    .border(1.dp, accentColor.copy(alpha = 0.3f), RoundedCornerShape(12.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.Place, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = exif.locationName!!,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = textColorPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.exif_geotagged),
                                    fontSize = 10.5.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = textColorSecondary.copy(alpha = 0.7f),
                                    modifier = Modifier.padding(top = 2.dp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier
                                .background(accentColor.copy(alpha = 0.12f), RoundedCornerShape(12.dp))
                                .border(1.dp, accentColor.copy(alpha = 0.28f), RoundedCornerShape(12.dp))
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Text(stringResource(R.string.exif_open_maps), color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Icon(Icons.AutoMirrored.Rounded.ArrowForwardIos, contentDescription = null, tint = accentColor, modifier = Modifier.size(11.dp))
                        }
                    }
                }
            }

            // 3. Big Container Card: Image Profile
            LightweightGlassPanel(
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val profileTitle = if (item.isVideo) stringResource(R.string.exif_video_profile) else stringResource(R.string.exif_image_profile)
                        val profileBadge = if (item.format == "SVG") "Vector" else (exif.profileBadge ?: if (item.isVideo) "SDR" else "sRGB")
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.weight(1f).padding(end = 8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoCamera,
                                contentDescription = null,
                                tint = textColorSecondary.copy(alpha = 0.68f),
                                modifier = Modifier.size(13.dp),
                            )
                            Text(profileTitle, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textColorSecondary.copy(alpha = 0.68f), letterSpacing = 0.85.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        Box(
                            modifier = Modifier
                                .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(percent = 50))
                                .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(percent = 50))
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = profileBadge,
                                color = accentColor,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.3.sp
                            )
                        }
                    }

                    val dividerColor = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val dimensionsText = if (actualWidth > 0 && actualHeight > 0) "$actualWidth × $actualHeight" else "Scalable"
                        val megapixelsText = if (actualWidth > 0 && actualHeight > 0) megapixels(actualWidth, actualHeight) else "Vector"
                        MetricDividerItem(
                            icon = Icons.Outlined.AspectRatio,
                            tag = stringResource(R.string.exif_dimensions),
                            value = dimensionsText,
                            modifier = Modifier.weight(1.2f),
                        )
                        Box(Modifier.padding(vertical = 2.dp).width(1.dp).fillMaxHeight().background(dividerColor))
                        MetricDividerItem(
                            icon = Icons.Outlined.PhotoSizeSelectLarge,
                            tag = stringResource(R.string.exif_megapixels),
                            value = megapixelsText,
                            modifier = Modifier.weight(1f),
                        )
                        Box(Modifier.padding(vertical = 2.dp).width(1.dp).fillMaxHeight().background(dividerColor))
                        MetricDividerItem(
                            icon = Icons.Outlined.Save,
                            tag = stringResource(R.string.exif_filesize),
                            value = formatFileSize(item.sizeBytes),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 4. Big Container Card: Camera Optics
            if (exif.cameraModel != null || exif.aperture != null || exif.shutter != null || exif.iso != null || exif.focalLength != null) {
                LightweightGlassPanel(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Tune,
                                    contentDescription = null,
                                    tint = textColorSecondary.copy(alpha = 0.68f),
                                    modifier = Modifier.size(13.dp),
                                )
                                Text(stringResource(R.string.exif_camera_optics), fontSize = 10.sp, fontWeight = FontWeight.Bold, color = textColorSecondary.copy(alpha = 0.68f), letterSpacing = 0.85.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            if (exif.cameraModel != null) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Rounded.Smartphone, contentDescription = null, tint = accentColor, modifier = Modifier.size(11.5.dp))
                                    Text(exif.cameraModel!!, color = accentColor, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                        }

                        val opticsItems = buildList {
                            exif.aperture?.let { add(Triple(Icons.Outlined.Camera, stringResource(R.string.exif_aperture), it)) }
                            exif.shutter?.let { add(Triple(Icons.Outlined.Timer, stringResource(R.string.exif_shutter), it)) }
                            exif.iso?.let { add(Triple(Icons.Outlined.Iso, stringResource(R.string.exif_iso), it)) }
                            exif.focalLength?.let { add(Triple(Icons.Outlined.CenterFocusStrong, stringResource(R.string.exif_focal), it)) }
                        }
                        if (opticsItems.isNotEmpty()) {
                            val dividerColor = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.14f) else Color.Black.copy(alpha = 0.12f)
                            Row(
                                modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                opticsItems.forEachIndexed { index, (icon, label, valText) ->
                                    if (index > 0) {
                                        Box(Modifier.padding(vertical = 2.dp).width(1.dp).fillMaxHeight().background(dividerColor))
                                    }
                                    MetricDividerItem(
                                        icon = icon,
                                        tag = label,
                                        value = valText,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 4b. Directory Path Card (tap to copy)
            val directoryPath = remember(item.absolutePath, item.relativePath, item.uri) {
                val parent = item.absolutePath.takeIf { it.isNotBlank() }?.let { java.io.File(it).parent }
                when {
                    !parent.isNullOrBlank() -> parent
                    item.relativePath.isNotBlank() -> "/storage/emulated/0/${item.relativePath.trimEnd('/')}"
                    else -> item.uri.toString()
                }
            }
            val copiedDirMsg = stringResource(R.string.exif_directory_copied)
            val dirInteractionSource = remember { MutableInteractionSource() }
            val neutralBoxBg = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.08f) else Color.Black.copy(alpha = 0.05f)
            val neutralBoxBorder = if (LocalAppColors.current.isDark) Color.White.copy(alpha = 0.12f) else Color.Black.copy(alpha = 0.09f)
            LightweightGlassPanel(
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .pressScale(scale = 0.94f)
                    .clickable(interactionSource = dirInteractionSource, indication = null) {
                        val clipboard = context.getSystemService(android.content.Context.CLIPBOARD_SERVICE) as? android.content.ClipboardManager
                        clipboard?.setPrimaryClip(android.content.ClipData.newPlainText("Directory", directoryPath))
                        app.showSnackbar.tryEmit(copiedDirMsg)
                    }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 11.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .background(neutralBoxBg, RoundedCornerShape(10.dp))
                            .border(1.dp, neutralBoxBorder, RoundedCornerShape(10.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Rounded.Folder, contentDescription = null, tint = textColorPrimary.copy(alpha = 0.85f), modifier = Modifier.size(16.dp))
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.exif_directory).uppercase(),
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = textColorSecondary.copy(alpha = 0.68f),
                            letterSpacing = 0.7.sp,
                            maxLines = 1,
                        )
                        Text(
                            text = directoryPath,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = textColorPrimary,
                            maxLines = 1,
                            modifier = Modifier.basicMarquee().padding(top = 1.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(accentColor.copy(alpha = 0.14f), androidx.compose.foundation.shape.CircleShape)
                            .border(1.dp, accentColor.copy(alpha = 0.35f), androidx.compose.foundation.shape.CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }

            // 5. Bottom Action Button (Search with Google Lens)
            Row(
                modifier = Modifier.fillMaxWidth(),
            ) {
                val searchInteractionSource = remember { MutableInteractionSource() }

                // Search with Google Lens
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(44.dp)
                        .pressScale(scale = 0.96f)
                        .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(percent = 50))
                        .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(percent = 50))
                        .clip(RoundedCornerShape(percent = 50))
                        .clickable(interactionSource = searchInteractionSource, indication = null) {
                            onDismiss()
                            
                            val launchLens = { shareUri: android.net.Uri ->
                                android.util.Log.d("LensDebug", "Launching Lens with URI: $shareUri")
                                val lensIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "image/*"
                                    putExtra(Intent.EXTRA_STREAM, shareUri)
                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    setClassName(
                                        "com.google.android.googlequicksearchbox",
                                        "com.google.android.apps.search.lens.LensShareEntryPointActivity"
                                    )
                                }
                                try {
                                    context.startActivity(lensIntent)
                                    android.util.Log.d("LensDebug", "Primary Lens activity started.")
                                } catch (e: Exception) {
                                    android.util.Log.e("LensDebug", "Primary Lens intent failed", e)
                                    val fallbackIntent = Intent(Intent.ACTION_SEND).apply {
                                        type = "image/*"
                                        putExtra(Intent.EXTRA_STREAM, shareUri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        setPackage("com.google.android.googlequicksearchbox")
                                    }
                                    try {
                                        context.startActivity(fallbackIntent)
                                        android.util.Log.d("LensDebug", "Fallback Lens activity started.")
                                    } catch (e2: Exception) {
                                        android.util.Log.e("LensDebug", "Fallback Lens intent failed", e2)
                                    }
                                }
                            }

                            if (item.isVideo) {
                                android.util.Log.d("LensDebug", "Item is video, extracting frame...")
                                app.viewModelScope.launch(Dispatchers.IO) {
                                    try {
                                        val frame = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                                            app.videoTextureViews[item.id]?.bitmap
                                        }
                                        
                                        if (frame != null) {
                                            android.util.Log.d("LensDebug", "Frame extracted successfully: ${frame.width}x${frame.height}")
                                            context.cacheDir.listFiles { _, name -> name.startsWith("lens_video_thumb") }?.forEach { it.delete() }
                                            val cacheFile = java.io.File(context.cacheDir, "lens_video_thumb_${System.currentTimeMillis()}.jpg")
                                            cacheFile.outputStream().use { out ->
                                                frame.compress(android.graphics.Bitmap.CompressFormat.JPEG, 90, out)
                                            }
                                            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                cacheFile
                                            )
                                            withContext(Dispatchers.Main) {
                                                launchLens(contentUri)
                                            }
                                        } else {
                                            android.util.Log.e("LensDebug", "Extracted frame is NULL!")
                                        }
                                    } catch (e: Exception) {
                                        android.util.Log.e("LensDebug", "Exception extracting frame", e)
                                    }
                                }
                            } else if (item.isSvg) {
                                android.util.Log.d("LensDebug", "Item is SVG, rendering to bitmap...")
                                app.viewModelScope.launch(Dispatchers.IO) {
                                    try {
                                        val stream = runCatching { context.contentResolver.openInputStream(item.uri) }.getOrNull()
                                            ?: if (item.absolutePath.isNotEmpty() && java.io.File(item.absolutePath).exists()) {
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
                                            val targetDim = 1440f
                                            val scale = targetDim / maxDim
                                            val dstW = (srcW * scale).toInt().coerceAtLeast(1)
                                            val dstH = (srcH * scale).toInt().coerceAtLeast(1)

                                            if (vb == null && docW > 0 && docH > 0) {
                                                svg.setDocumentViewBox(0f, 0f, docW, docH)
                                            }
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
                                            val cacheFile = java.io.File(context.cacheDir, "lens_svg_thumb_${System.currentTimeMillis()}.jpg")
                                            cacheFile.outputStream().use { out ->
                                                bitmap.compress(android.graphics.Bitmap.CompressFormat.JPEG, 95, out)
                                            }
                                            val contentUri = androidx.core.content.FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                cacheFile
                                            )
                                            withContext(Dispatchers.Main) {
                                                launchLens(contentUri)
                                            }
                                        } else {
                                            android.util.Log.e("LensDebug", "Failed to render SVG bitmap")
                                        }
                                    } catch (e: Exception) {
                                        android.util.Log.e("LensDebug", "Exception rendering SVG for Lens", e)
                                    }
                                }
                            } else {
                                android.util.Log.d("LensDebug", "Item is photo, launching directly...")
                                val shareUri = if (item.uri.scheme == "file" || item.isSecured) {
                                    runCatching {
                                        item.uri.path?.let { path ->
                                            androidx.core.content.FileProvider.getUriForFile(
                                                context,
                                                "${context.packageName}.fileprovider",
                                                java.io.File(path)
                                            )
                                        }
                                    }.getOrNull() ?: item.uri
                                } else item.uri
                                launchLens(shareUri)
                            }
                        }
                ) {
                    Icon(
                        painter = painterResource(id = R.drawable.ic_google_lens),
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(7.dp))
                    Text(stringResource(R.string.action_google_lens), color = accentColor, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            Spacer(Modifier.height(16.dp))
        }
}

@Composable
private fun MetricDividerItem(
    icon: ImageVector,
    tag: String,
    value: String,
    modifier: Modifier = Modifier,
    iconTint: Color = LocalAppColors.current.textSecondary.copy(alpha = 0.78f),
) {
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(17.dp),
        )
        Text(
            text = value,
            style = TextStyle(
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = LocalAppColors.current.textPrimary,
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = tag,
            style = TextStyle(
                fontSize = 10.sp,
                fontWeight = FontWeight.Medium,
                color = LocalAppColors.current.textSecondary.copy(alpha = 0.68f),
                platformStyle = PlatformTextStyle(includeFontPadding = false),
            ),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}


private fun consolidateLabels(labels: List<String>): List<String> {
    val results = mutableSetOf<String>()
    
    // Convert to a set of words for fast and exact matching, splitting by space just in case a label is multiple words
    val words = labels.flatMap { it.lowercase().split(Regex("\\s+")) }.toSet()

    // Helper to check if any word in the given list is present
    fun hasAny(vararg terms: String): Boolean = terms.any { words.contains(it) }

    // Pets & Animals
    if (hasAny("cat", "kitten", "feline")) results.add("Cat")
    else if (hasAny("dog", "puppy", "canine")) results.add("Dog")
    else if (hasAny("bird", "parrot", "avian")) results.add("Bird")
    else if (hasAny("horse", "equine")) results.add("Horse")
    else if (hasAny("pet", "animal", "wildlife", "mammal", "reptile", "insect", "bug")) results.add("Animal")

    // People
    if (hasAny("person", "man", "woman", "boy", "girl", "face", "skin", "hair", "smile", "selfie", "portrait", "human", "people")) {
        results.add("Person")
    }

    // Food
    if (hasAny("food", "meal", "dessert", "fruit", "vegetable", "drink", "snack", "dish", "cuisine", "meat", "beverage")) {
        results.add("Food")
    }

    // Nature
    if (hasAny("nature", "landscape", "mountain", "water", "ocean", "beach", "sky", "tree", "plant", "flower", "forest", "outdoor", "grass", "petal", "leaf")) {
        results.add("Nature")
    }

    // Urban / Architecture
    if (hasAny("building", "architecture", "city", "street", "house", "urban", "bridge", "road")) {
        results.add("Architecture")
    }

    // Vehicles
    if (hasAny("vehicle", "car", "truck", "motorcycle", "bicycle", "airplane", "boat", "transport", "train", "bus")) {
        results.add("Vehicle")
    }

    // Electronics / Tech
    if (hasAny("electronics", "computer", "phone", "screen", "gadget", "device", "technology", "laptop", "tv")) {
        results.add("Electronics")
    }
    
    // Furniture / Indoor
    if (hasAny("furniture", "room", "indoor", "chair", "table", "bed", "couch", "desk", "sofa")) {
        results.add("Indoor")
    }

    if (results.isEmpty()) {
        results.addAll(labels.take(2).map { it.replaceFirstChar { c -> if (c.isLowerCase()) c.titlecase(java.util.Locale.getDefault()) else c.toString() } })
    }

    return results.toList()
}
