package com.gorilla.gallery.ui.screens.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.core.content.FileProvider
import com.gorilla.gallery.BuildConfig
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.components.formatFileSize
import com.gorilla.gallery.ui.theme.DesignTokens
import com.gorilla.gallery.ui.theme.GlassDepth
import com.gorilla.gallery.ui.theme.LiquidGlassSurface
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.LocalLiquidGlassContentBackdrop
import com.gorilla.gallery.ui.theme.SheetShape
import com.gorilla.gallery.ui.theme.pressScale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private sealed interface UpdateSheetStage {
    data object Ready : UpdateSheetStage
    data class Downloading(val downloadedBytes: Long, val totalBytes: Long) : UpdateSheetStage
    data class ReadyToInstall(val apkFile: File) : UpdateSheetStage
    data class Failed(val message: String) : UpdateSheetStage
}

/**
 * In-app updater bottom sheet styled like [PhotoInfoSheet] using [ModalSheetScaffold].
 * Supports live APK download progress, cancel/retry, and launching the system package installer.
 */
@Composable
fun UpdateBottomSheet(
    version: String,
    downloadUrl: String,
    releaseNotes: String,
    expectedSizeBytes: Long,
    onOpenFallbackUrl: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val appColors = LocalAppColors.current
    val accentColor = LocalDynamicColors.current.accent
    val isApk = remember(downloadUrl) { downloadUrl.lowercase().endsWith(".apk") }

    var stage by remember { mutableStateOf<UpdateSheetStage>(UpdateSheetStage.Ready) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var pendingApkFile by remember { mutableStateOf<File?>(null) }

    val installUnknownLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        val file = pendingApkFile
        if (file != null && file.exists() && context.packageManager.canRequestPackageInstalls()) {
            launchApkInstaller(context, file)
        }
    }

    fun triggerInstall(apkFile: File) {
        if (!context.packageManager.canRequestPackageInstalls()) {
            pendingApkFile = apkFile
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
            installUnknownLauncher.launch(permIntent)
        } else {
            launchApkInstaller(context, apkFile)
        }
    }

    fun startDownload() {
        if (!isApk) {
            onOpenFallbackUrl(downloadUrl)
            onDismiss()
            return
        }
        downloadJob?.cancel()
        stage = UpdateSheetStage.Downloading(0L, expectedSizeBytes)
        downloadJob = scope.launch {
            val targetFile = File(context.cacheDir, "GorillaGallery-$version.apk")
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    if (targetFile.exists()) targetFile.delete()
                    val conn = (URL(downloadUrl).openConnection() as HttpURLConnection).apply {
                        instanceFollowRedirects = true
                        connectTimeout = 10_000
                        readTimeout = 20_000
                    }
                    conn.connect()
                    if (conn.responseCode !in 200..299) {
                        error("HTTP ${conn.responseCode}")
                    }
                    val total = conn.contentLengthLong.takeIf { it > 0 } ?: expectedSizeBytes
                    var downloaded = 0L
                    var lastReportMs = 0L
                    conn.inputStream.use { input ->
                        targetFile.outputStream().use { output ->
                            val buf = ByteArray(16 * 1024)
                            while (isActive) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastReportMs >= 80L) {
                                    lastReportMs = now
                                    val snapDownloaded = downloaded
                                    withContext(Dispatchers.Main) {
                                        stage = UpdateSheetStage.Downloading(snapDownloaded, total)
                                    }
                                }
                            }
                        }
                    }
                    if (!isActive) {
                        targetFile.delete()
                        null
                    } else {
                        targetFile
                    }
                }
            }
            result.onSuccess { file ->
                if (file != null) {
                    stage = UpdateSheetStage.ReadyToInstall(file)
                    triggerInstall(file)
                }
            }.onFailure { err ->
                targetFile.delete()
                if (err !is kotlinx.coroutines.CancellationException) {
                    stage = UpdateSheetStage.Failed(err.message ?: context.getString(R.string.update_download_failed))
                }
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose { downloadJob?.cancel() }
    }

    val contentBackdrop = LocalLiquidGlassContentBackdrop.current
    var showDialog by remember { mutableStateOf(true) }
    var isClosing by remember { mutableStateOf(false) }
    var sheetHeightPx by remember { mutableIntStateOf(0) }
    val slideProgress = remember { Animatable(0f) }
    val dragOffsetY = remember { Animatable(0f) }
    val animScope = rememberCoroutineScope()

    fun animateDismiss() {
        downloadJob?.cancel()
        if (!isClosing) {
            isClosing = true
        }
    }

    if (showDialog) {
        Dialog(
            onDismissRequest = ::animateDismiss,
            properties = DialogProperties(
                usePlatformDefaultWidth = false,
                decorFitsSystemWindows = false,
            ),
        ) {
            val dialogWindow = (LocalView.current.parent as? DialogWindowProvider)?.window
            SideEffect {
                dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
                dialogWindow?.setDimAmount(0f)
            }

            LaunchedEffect(Unit) {
                snapshotFlow { sheetHeightPx }.first { it > 0 }
                withFrameNanos {}
                if (!isClosing) {
                    slideProgress.animateTo(
                        targetValue = 1f,
                        animationSpec = tween(
                            durationMillis = 280,
                            easing = CubicBezierEasing(0.22f, 1f, 0.36f, 1f),
                        ),
                    )
                }
            }

            val extraBottomPadding = 6.dp
            val extraBottomPx = with(LocalDensity.current) { extraBottomPadding.toPx() }

            LaunchedEffect(isClosing) {
                if (isClosing) {
                    val h = (sheetHeightPx.toFloat() + extraBottomPx).coerceAtLeast(1f)
                    val currentOffset = ((1f - slideProgress.value) * h + dragOffsetY.value).coerceIn(0f, h)
                    val startProgress = (1f - currentOffset / h).coerceIn(0f, 1f)
                    dragOffsetY.snapTo(0f)
                    slideProgress.snapTo(startProgress)
                    slideProgress.animateTo(
                        targetValue = 0f,
                        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing),
                    )
                    showDialog = false
                    onDismiss()
                }
            }

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.BottomCenter,
            ) {
                // Scrim backdrop
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            val h = sheetHeightPx.toFloat().coerceAtLeast(1f)
                            val dragRatio = (dragOffsetY.value / h).coerceIn(0f, 1f)
                            val visibility = (slideProgress.value * (1f - dragRatio)).coerceIn(0f, 1f)
                            alpha = visibility
                        }
                        .background(Color.Black.copy(alpha = 0.55f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = ::animateDismiss,
                        ),
                )

                // Liquid-glass bottom sheet surface
                LiquidGlassSurface(
                    depth = GlassDepth.MID,
                    shape = SheetShape,
                    shadow = false,
                    surfaceColor = DesignTokens.BgSurface.copy(alpha = 0.92f),
                    tintAlphaOverride = 0.07f,
                    saturationOverride = 1.55f,
                    enableLens = false,
                    backdrop = contentBackdrop,
                    modifier = Modifier
                        .statusBarsPadding()
                        .fillMaxWidth()
                        .onSizeChanged { sheetHeightPx = it.height }
                        .graphicsLayer {
                            val h = sheetHeightPx.toFloat()
                            if (h <= 0f) {
                                alpha = 0f
                            } else {
                                alpha = 1f
                                translationY = ((1f - slideProgress.value) * (h + extraBottomPx) + dragOffsetY.value).coerceAtLeast(0f)
                            }
                        }
                        .layout { measurable, constraints ->
                            val placeable = measurable.measure(constraints)
                            layout(placeable.width, placeable.height - extraBottomPadding.roundToPx()) {
                                placeable.placeRelative(0, 0)
                            }
                        }
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null,
                            onClick = {},
                        ),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = extraBottomPadding)
                            .windowInsetsPadding(WindowInsets.navigationBars),
                    ) {
                        // Top drag handle + header — ONLY this zone drags/dismisses the sheet
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .draggable(
                                    orientation = Orientation.Vertical,
                                    enabled = !isClosing,
                                    state = rememberDraggableState { delta ->
                                        animScope.launch {
                                            dragOffsetY.snapTo((dragOffsetY.value + delta).coerceAtLeast(0f))
                                        }
                                    },
                                    onDragStopped = { velocity ->
                                        val threshold = sheetHeightPx * 0.25f
                                        if (dragOffsetY.value > threshold || velocity > 900f) {
                                            animateDismiss()
                                        } else {
                                            animScope.launch {
                                                dragOffsetY.animateTo(
                                                    targetValue = 0f,
                                                    animationSpec = spring(
                                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                                        stiffness = 420f,
                                                    ),
                                                )
                                            }
                                        }
                                    },
                                ),
                        ) {
                            // Centered drag handle
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterHorizontally)
                                    .padding(top = 8.dp)
                                    .size(width = 32.dp, height = 4.dp)
                                    .background(
                                        color = if (appColors.isDark) {
                                            DesignTokens.BgGlassStrong
                                        } else {
                                            Color.Black.copy(alpha = 0.28f)
                                        },
                                        shape = RoundedCornerShape(6.dp),
                                    ),
                            )

                            // 1. Header (matches PhotoInfoSheet header)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 20.dp, end = 20.dp, top = 14.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(12.dp))
                                        .border(1.dp, accentColor.copy(alpha = 0.30f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = when (stage) {
                                            is UpdateSheetStage.ReadyToInstall -> Icons.Rounded.CheckCircle
                                            is UpdateSheetStage.Failed -> Icons.Rounded.ErrorOutline
                                            else -> Icons.Rounded.SystemUpdate
                                        },
                                        contentDescription = null,
                                        tint = if (stage is UpdateSheetStage.Failed) Color(0xFFFF453A) else accentColor,
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.dialog_update_title),
                                        color = appColors.textPrimary,
                                        fontSize = 18.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(2.dp))
                                    val sizePart = if (expectedSizeBytes > 0L) " · ${formatFileSize(expectedSizeBytes)}" else ""
                                    Text(
                                        text = "v${BuildConfig.VERSION_NAME} → v$version$sizePart",
                                        color = appColors.textSecondary,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }

                        // Release notes / progress card + buttons (zero sheet-drag listener here)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f, fill = false)
                                .padding(horizontal = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
            // 2. Release notes / progress card (matches PhotoInfoSheet glass card)
            val cardBg = (if (appColors.isDark) Color.White else Color.Black).copy(alpha = 0.035f)
            val cardBorder = if (appColors.isDark) Color.White.copy(alpha = 0.10f) else Color.Black.copy(alpha = 0.08f)
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = cardBg,
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f, fill = false)
                    .border(1.dp, cardBorder, RoundedCornerShape(18.dp)),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (val currentStage = stage) {
                        UpdateSheetStage.Ready -> {
                            val notesText = releaseNotes.ifBlank {
                                stringResource(R.string.dialog_update_message, version)
                            }
                            Text(
                                text = notesText,
                                color = appColors.textPrimary.copy(alpha = 0.88f),
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 220.dp)
                                    .verticalScroll(rememberScrollState()),
                            )
                        }
                        is UpdateSheetStage.Downloading -> {
                            val hasTotal = currentStage.totalBytes > 0L
                            val progress = if (hasTotal) {
                                (currentStage.downloadedBytes.toFloat() / currentStage.totalBytes.toFloat()).coerceIn(0f, 1f)
                            } else 0f
                            val pctText = if (hasTotal) "${(progress * 100).toInt()}%" else ""
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = stringResource(R.string.action_download),
                                    color = appColors.textPrimary,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (hasTotal) {
                                        "${formatFileSize(currentStage.downloadedBytes)} / ${formatFileSize(currentStage.totalBytes)} ($pctText)"
                                    } else {
                                        formatFileSize(currentStage.downloadedBytes)
                                    },
                                    color = appColors.textSecondary,
                                    fontSize = 12.sp,
                                )
                            }
                            SquigglyProgressBar(
                                progress = if (hasTotal) progress else null,
                                color = accentColor,
                                trackColor = appColors.textPrimary.copy(alpha = 0.14f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(16.dp),
                            )
                        }
                        is UpdateSheetStage.ReadyToInstall -> {
                            Text(
                                text = "GorillaGallery-$version.apk (${formatFileSize(currentStage.apkFile.length())})",
                                color = appColors.textPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = stringResource(R.string.dialog_update_message, version),
                                color = appColors.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                        is UpdateSheetStage.Failed -> {
                            Text(
                                text = stringResource(R.string.update_status_failed),
                                color = Color(0xFFFF453A),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = currentStage.message,
                                color = appColors.textSecondary,
                                fontSize = 12.sp,
                            )
                        }
                    }
                }
            }

            // 3. Action pills (matches PhotoInfoSheet bottom pills)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                val secondaryInteraction = remember { MutableInteractionSource() }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .height(40.dp)
                        .pressScale(scale = 0.94f)
                        .background((if (appColors.isDark) Color.White else Color.Black).copy(alpha = 0.06f), RoundedCornerShape(20.dp))
                        .border(1.dp, cardBorder, RoundedCornerShape(20.dp))
                        .clip(RoundedCornerShape(20.dp))
                        .clickable(interactionSource = secondaryInteraction, indication = null) {
                            animateDismiss()
                        },
                ) {
                    Text(
                        text = if (stage is UpdateSheetStage.Downloading) {
                            stringResource(R.string.dialog_cancel)
                        } else {
                            stringResource(R.string.action_later)
                        },
                        color = appColors.textPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }

                if (stage !is UpdateSheetStage.Downloading) {
                    val primaryInteraction = remember { MutableInteractionSource() }
                    val primaryLabel = when (stage) {
                        is UpdateSheetStage.ReadyToInstall -> stringResource(R.string.action_install)
                        is UpdateSheetStage.Failed -> stringResource(R.string.action_retry)
                        else -> stringResource(R.string.action_download)
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                        modifier = Modifier
                            .weight(1f)
                            .height(40.dp)
                            .pressScale(scale = 0.94f)
                            .background(accentColor.copy(alpha = 0.14f), RoundedCornerShape(20.dp))
                            .border(1.dp, accentColor.copy(alpha = 0.35f), RoundedCornerShape(20.dp))
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(interactionSource = primaryInteraction, indication = null) {
                                when (val s = stage) {
                                    is UpdateSheetStage.ReadyToInstall -> triggerInstall(s.apkFile)
                                    else -> startDownload()
                                }
                            },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = primaryLabel,
                            color = accentColor,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SquigglyProgressBar(
    progress: Float?,
    color: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    val animatedProgress by animateFloatAsState(
        targetValue = (progress ?: 0f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 120, easing = FastOutSlowInEasing),
        label = "squigglyDownloadProgress",
    )
    var phaseFraction by remember { mutableFloatStateOf(0f) }
    var indeterminateOffset by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(Unit) {
        var lastMs = withFrameMillis { it }
        while (isActive) {
            withFrameMillis { nowMs ->
                val dt = ((nowMs - lastMs) / 1000f).coerceIn(0f, 0.05f)
                phaseFraction = (phaseFraction + dt * 1.15f) % 1f
                indeterminateOffset = (indeterminateOffset + dt * 0.65f) % 1f
                lastMs = nowMs
            }
        }
    }

    Canvas(modifier = modifier) {
        val totalWidth = size.width
        if (totalWidth <= 0f) return@Canvas
        val centerY = size.height / 2f
        val strokeWidth = 4.dp.toPx()
        val capRadius = strokeWidth / 2f
        val waveLength = 26.dp.toPx()
        val amplitude = 2.6.dp.toPx()
        val phasePx = phaseFraction * waveLength

        val activeStart: Float
        val activeEnd: Float
        if (progress != null) {
            activeStart = capRadius
            activeEnd = (capRadius + (totalWidth - strokeWidth) * animatedProgress)
                .coerceIn(capRadius, totalWidth - capRadius)
        } else {
            val segWidth = totalWidth * 0.36f
            val travel = totalWidth + segWidth
            val rawStart = -segWidth + travel * indeterminateOffset
            activeStart = rawStart.coerceIn(capRadius, totalWidth - capRadius)
            activeEnd = (rawStart + segWidth).coerceIn(capRadius, totalWidth - capRadius)
        }

        val gap = strokeWidth * 1.3f

        // Flat rounded inactive track
        if (progress != null) {
            val trackStart = if (animatedProgress > 0.01f) activeEnd + gap else capRadius
            val trackEnd = totalWidth - capRadius
            if (trackEnd > trackStart) {
                drawLine(
                    color = trackColor,
                    start = Offset(trackStart, centerY),
                    end = Offset(trackEnd, centerY),
                    strokeWidth = strokeWidth,
                    cap = StrokeCap.Round,
                )
            }
        } else {
            drawLine(
                color = trackColor,
                start = Offset(capRadius, centerY),
                end = Offset(totalWidth - capRadius, centerY),
                strokeWidth = strokeWidth,
                cap = StrokeCap.Round,
            )
        }

        // Animated squiggly active segment (cubic-bezier wave matching SquigglySlider)
        if (activeEnd > activeStart + 1f) {
            val path = Path()
            val halfWave = waveLength / 2f
            val waveStart = -phasePx - halfWave
            path.moveTo(waveStart, centerY)
            var currentX = waveStart
            var sign = 1f
            var currentAmp = amplitude * sign
            while (currentX < activeEnd + waveLength) {
                sign = -sign
                val nextX = currentX + halfWave
                val midX = currentX + halfWave / 2f
                val nextAmp = amplitude * sign
                path.cubicTo(
                    midX, centerY + currentAmp,
                    midX, centerY + nextAmp,
                    nextX, centerY + nextAmp,
                )
                currentAmp = nextAmp
                currentX = nextX
            }

            val clipPad = amplitude + strokeWidth
            clipRect(
                left = (activeStart - capRadius).coerceAtLeast(0f),
                top = centerY - clipPad,
                right = (activeEnd + capRadius).coerceAtMost(totalWidth),
                bottom = centerY + clipPad,
            ) {
                drawPath(
                    path = path,
                    color = color,
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
            }
        }
    }
}

private fun launchApkInstaller(context: Context, apkFile: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, "application/vnd.android.package-archive")
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    context.startActivity(intent)
}
