package com.gorilla.gallery

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import com.gorilla.gallery.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricManager.Authenticators.DEVICE_CREDENTIAL
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.BiometricGateway
import com.gorilla.gallery.ui.ConsentRequest
import com.gorilla.gallery.ui.GalleryRoot
import com.gorilla.gallery.ui.LocalBiometricGateway
import com.gorilla.gallery.ui.theme.GorillaTheme
import com.gorilla.gallery.ui.theme.ThemeMode

class MainActivity : FragmentActivity(), BiometricGateway {

    private var backgroundedAt: Long = 0L
    private var activeAppViewModel: AppViewModel? = null
    private var incomingViewIntent by mutableStateOf<Intent?>(null)
    private var incomingViewSeq by mutableIntStateOf(0)

    override fun attachBaseContext(newBase: android.content.Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
            val prefs = newBase.getSharedPreferences("gorilla_locale_prefs", android.content.Context.MODE_PRIVATE)
            val langTag = prefs.getString("selected_locale", null)
            if (!langTag.isNullOrBlank()) {
                val locale = java.util.Locale.forLanguageTag(langTag)
                java.util.Locale.setDefault(locale)
                val config = android.content.res.Configuration(newBase.resources.configuration)
                config.setLocale(locale)
                super.attachBaseContext(newBase.createConfigurationContext(config))
                return
            }
        }
        super.attachBaseContext(newBase)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        if (intent.action == Intent.ACTION_VIEW && intent.data != null) {
            incomingViewIntent = intent
            incomingViewSeq += 1
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        (application as? GalleryApp)?.container?.secureFolderRepository?.lock()
    }

    override fun onStop() {
        backgroundedAt = System.currentTimeMillis()
        if (!isChangingConfigurations) {
            (application as? GalleryApp)?.container?.secureFolderRepository?.lock()
        }
        super.onStop()
    }

    override fun onStart() {
        super.onStart()
        if (backgroundedAt > 0L) {
            val gap = System.currentTimeMillis() - backgroundedAt
            activeAppViewModel?.onAppResumed(gap)
            backgroundedAt = 0L
        }
    }

    // ---- BiometricGateway -----------------------------------------------------

    private val allowed = BIOMETRIC_STRONG or DEVICE_CREDENTIAL

    override fun canAuthenticate(): Boolean =
        BiometricManager.from(this).canAuthenticate(allowed) == BiometricManager.BIOMETRIC_SUCCESS

    override fun authenticate(onResult: (Boolean) -> Unit) {
        if (!canAuthenticate()) { onResult(false); return }
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onResult(true)
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) = onResult(false)
            // onAuthenticationFailed = single mismatch; keep the prompt up, no callback.
        })
        // NOTE: with DEVICE_CREDENTIAL allowed we must NOT set a negative button (would crash).
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle(getString(R.string.biometric_unlock_title))
            .setSubtitle(getString(R.string.biometric_unlock_subtitle))
            .setAllowedAuthenticators(allowed)
            .build()
        prompt.authenticate(info)
    }

    private suspend fun resolveExternalMediaItem(viewIntent: Intent?): com.gorilla.gallery.data.model.MediaItem? =
        withContext(Dispatchers.IO) {
            if (viewIntent?.action != Intent.ACTION_VIEW) return@withContext null
            val uri = viewIntent.data ?: return@withContext null
            var mime = viewIntent.type ?: runCatching { contentResolver.getType(uri) }.getOrNull() ?: ""
            var width = 0
            var height = 0
            var durationMs = 0L
            var displayName = "External"
            var sizeBytes = 0L

            runCatching {
                contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                        if (nameIndex != -1) displayName = cursor.getString(nameIndex) ?: "External"
                        val sizeIndex = cursor.getColumnIndex(android.provider.OpenableColumns.SIZE)
                        if (sizeIndex != -1) sizeBytes = cursor.getLong(sizeIndex)
                    }
                }
            }

            if (mime.isEmpty() || mime == "*/*" || mime == "application/octet-stream") {
                if (displayName.endsWith(".svg", ignoreCase = true) || uri.lastPathSegment?.endsWith(".svg", ignoreCase = true) == true) {
                    mime = "image/svg+xml"
                }
            }

            val isSvg = mime == "image/svg+xml" || displayName.endsWith(".svg", ignoreCase = true)
            val isVideo = mime.startsWith("video/")

            if (isSvg) {
                mime = "image/svg+xml"
                runCatching {
                    contentResolver.openInputStream(uri)?.use { stream ->
                        val svg = com.caverock.androidsvg.SVG.getFromInputStream(stream)
                        val docW = svg.documentWidth
                        val docH = svg.documentHeight
                        val vb = svg.documentViewBox
                        val w = if (docW > 0) docW.toInt() else vb?.width()?.toInt() ?: 0
                        val h = if (docH > 0) docH.toInt() else vb?.height()?.toInt() ?: 0
                        if (w > 0 && h > 0) {
                            width = w
                            height = h
                        }
                    }
                }
            } else if (isVideo) {
                val retriever = android.media.MediaMetadataRetriever()
                try {
                    retriever.setDataSource(this@MainActivity, uri)
                    width = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
                    durationMs = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    val rotation = retriever.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
                    if (rotation == 90 || rotation == 270) {
                        val temp = width
                        width = height
                        height = temp
                    }
                } catch (_: Exception) {
                } finally {
                    runCatching { retriever.release() }
                }
            } else {
                runCatching {
                    val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    contentResolver.openInputStream(uri)?.use { stream ->
                        BitmapFactory.decodeStream(stream, null, opts)
                    }
                    width = opts.outWidth.coerceAtLeast(0)
                    height = opts.outHeight.coerceAtLeast(0)
                    if (width > 0 && height > 0) {
                        contentResolver.openInputStream(uri)?.use { stream ->
                            val exif = androidx.exifinterface.media.ExifInterface(stream)
                            val orientation = exif.getAttributeInt(
                                androidx.exifinterface.media.ExifInterface.TAG_ORIENTATION,
                                androidx.exifinterface.media.ExifInterface.ORIENTATION_NORMAL,
                            )
                            if (orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_90 ||
                                orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_ROTATE_270 ||
                                orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSPOSE ||
                                orientation == androidx.exifinterface.media.ExifInterface.ORIENTATION_TRANSVERSE
                            ) {
                                val temp = width
                                width = height
                                height = temp
                            }
                        }
                    }
                }
            }

            val nowMs = System.currentTimeMillis()
            com.gorilla.gallery.data.model.MediaItem(
                id = -1,
                uri = uri,
                type = if (isVideo) com.gorilla.gallery.data.model.MediaType.VIDEO else com.gorilla.gallery.data.model.MediaType.IMAGE,
                displayName = displayName,
                mimeType = mime,
                dateTakenMs = nowMs,
                dateAddedSec = nowMs / 1000,
                dateModifiedSec = nowMs / 1000,
                sizeBytes = sizeBytes,
                width = width,
                height = height,
                durationMs = durationMs,
                bucketId = 0,
                bucketName = "",
                relativePath = "",
                absolutePath = "",
                orientation = 0,
            )
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            window.colorMode = android.content.pm.ActivityInfo.COLOR_MODE_WIDE_COLOR_GAMUT
        }
        enableEdgeToEdge()
        if (intent?.action == Intent.ACTION_VIEW && intent?.data != null) {
            incomingViewIntent = intent
            incomingViewSeq += 1
        }
        setContent {
            val appViewModel: AppViewModel = viewModel(factory = AppViewModel.Factory)
            activeAppViewModel = appViewModel
            val settings by appViewModel.settings.collectAsStateWithLifecycle()
            val dynamic by appViewModel.dynamicColors.collectAsStateWithLifecycle()
            var externalItem by remember { mutableStateOf<com.gorilla.gallery.data.model.MediaItem?>(null) }

            LaunchedEffect(incomingViewIntent, incomingViewSeq) {
                val targetIntent = incomingViewIntent
                if (targetIntent != null) {
                    externalItem = resolveExternalMediaItem(targetIntent)
                }
            }

            // Launch system consent dialogs for trash / delete / secure / overwrite.
            var pending by remember { mutableStateOf<ConsentRequest?>(null) }
            val consentLauncher = rememberLauncherForActivityResult(
                ActivityResultContracts.StartIntentSenderForResult()
            ) { result ->
                pending?.let { appViewModel.onConsentResult(it, result.resultCode == RESULT_OK) }
                pending = null
            }
            LaunchedEffect(Unit) {
                appViewModel.pendingConsent.collect { req ->
                    pending = req
                    consentLauncher.launch(IntentSenderRequest.Builder(req.sender).build())
                }
            }

            val isDark = when (settings.themeMode) {
                ThemeMode.AUTO -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK, ThemeMode.AMOLED -> true
            }
            LaunchedEffect(isDark) {
                WindowCompat.getInsetsController(window, window.decorView).apply {
                    isAppearanceLightStatusBars = !isDark
                    isAppearanceLightNavigationBars = !isDark
                }
            }
            appViewModel.updateDarkTheme(isDark)

            val resolvedAccent = settings.accent.resolve(isDark, this@MainActivity)
            val resolvedDynamic = dynamic.copy(accent = resolvedAccent)

            GorillaTheme(
                themeMode = settings.themeMode,
                accent = resolvedAccent,
                blurIntensity = settings.blurIntensity,
                liquidGlassIntensity = settings.liquidGlassIntensity,
                surfaceOpacity = settings.surfaceOpacity,
                dynamicColors = resolvedDynamic,
                playerSliderStyle = settings.playerSliderStyle,
            ) {
                CompositionLocalProvider(
                    LocalBiometricGateway provides this@MainActivity,
                    com.gorilla.gallery.ui.theme.LocalAppSettings provides settings
                ) {
                    GalleryRoot(appViewModel, externalItem, onExternalClose = { finish() })
                }
            }
        }
    }
}
