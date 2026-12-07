package com.gorilla.gallery.ui.screens.settings

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import com.gorilla.gallery.ui.theme.clearFocusOnOutsideTap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gorilla.gallery.BuildConfig
import com.gorilla.gallery.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import com.gorilla.gallery.data.settings.AppSettings
import com.gorilla.gallery.data.settings.DateGranularity
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.GlassAlertDialog
import com.gorilla.gallery.ui.components.GlassSegmentedControl
import com.gorilla.gallery.ui.components.ScreenTitle
import com.gorilla.gallery.ui.components.GlassSettingsGroup
import com.gorilla.gallery.ui.components.GlassSettingsItem
import com.gorilla.gallery.ui.theme.BlurIntensity
import com.gorilla.gallery.ui.theme.LocalAppColors

@Composable
fun SettingsScreen(
    app: AppViewModel,
    contentPadding: PaddingValues,
    vm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory),
) {
    val settings by app.settings.collectAsStateWithLifecycle()
    var searchQuery by remember { mutableStateOf("") }
    val searchLower = searchQuery.lowercase()
    var showSurfaceOpacityDialog by remember { mutableStateOf(false) }
    
    val context = LocalContext.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    val focusManager = androidx.compose.ui.platform.LocalFocusManager.current
    val keyboardController = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    com.gorilla.gallery.ui.theme.ClearFocusOnImeCloseEffect(focusManager)
    var rootCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var searchBarBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var headerHeight by remember { mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeight.toDp() }

    val themeItem = rememberThemeSettingsItem(settings = settings, vm = vm)
    val catAppearanceTitle = stringResource(R.string.settings_cat_appearance)
    val playerSliderTitle = stringResource(R.string.setting_player_slider)
    val playerSliderOptions = com.gorilla.gallery.data.settings.PlayerSliderStyle.entries.map { it to stringResource(it.labelRes) }
    val glassIntensityTitle = stringResource(R.string.setting_glass_intensity)
    val intensityLowLabel = stringResource(R.string.intensity_low)
    val intensityDefaultLabel = stringResource(R.string.intensity_default)
    val intensityHighLabel = stringResource(R.string.intensity_high)
    val surfaceOpacityTitle = stringResource(R.string.setting_surface_opacity)
    val surfaceOpacityDesc = stringResource(R.string.setting_surface_opacity_desc)
    val gridColumnsTitle = stringResource(R.string.setting_grid_columns)
    val groupByTitle = stringResource(R.string.setting_group_by)
    val groupByOptions = DateGranularity.entries.map { it to stringResource(it.labelRes) }
    val bottomBarTitle = stringResource(R.string.setting_bottom_bar)
    val bottomBarOptions = com.gorilla.gallery.data.settings.BottomBarStyle.entries.map { it to stringResource(it.labelRes) }
    val animSpeedTitle = stringResource(R.string.setting_animation_speed)
    val animSpeedDesc = stringResource(R.string.setting_animation_speed_desc)
    val animSpeedOptions = com.gorilla.gallery.data.settings.AnimationSpeed.entries.map { it to stringResource(it.labelRes) }
    val hqThumbnailsTitle = stringResource(R.string.setting_hq_thumbnails)
    val hqThumbnailsDesc = stringResource(R.string.setting_hq_thumbnails_desc)

    Box(
        Modifier
            .fillMaxSize()
            .background(LocalAppColors.current.bgBase)
            .onGloballyPositioned { rootCoords = it }
            .clearFocusOnOutsideTap(
                searchBarBounds = { searchBarBounds },
                rootCoords = { rootCoords },
                focusManager = focusManager,
                keyboardController = keyboardController,
            )
    ) {
        LazyColumn(
            contentPadding = PaddingValues(top = headerHeightDp, bottom = contentPadding.calculateBottomPadding() + 32.dp),
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // --- Appearance Settings ---
            val appearanceItems = buildList {
                if ("theme appearance".contains(searchLower)) {
                    add(themeItem)
                }
                if ("player slider style seekbar".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = playerSliderTitle,
                            icon = Icons.Rounded.LinearScale,
                            bottomContent = {
                                Box(Modifier.padding(top = 12.dp)) {
                                    com.gorilla.gallery.ui.components.GlassSegmentedControl(
                                        options = playerSliderOptions,
                                        selected = settings.playerSliderStyle,
                                        onSelect = { vm.setPlayerSliderStyle(it) }
                                    )
                                }
                            }
                        )
                    )
                }
                if ("liquid glass intensity".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = glassIntensityTitle,
                            icon = Icons.Rounded.BlurLinear,
                            bottomContent = {
                                Box(Modifier.padding(top = 12.dp)) {
                                    GlassSegmentedControl(
                                        options = listOf(BlurIntensity.LOW to intensityLowLabel, BlurIntensity.MEDIUM to intensityDefaultLabel, BlurIntensity.HIGH to intensityHighLabel),
                                        selected = settings.liquidGlassIntensity,
                                        onSelect = { vm.setLiquidGlassIntensity(it) }
                                    )
                                }
                            }
                        )
                    )
                }
                if ("surface opacity".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = surfaceOpacityTitle,
                            subtitle = surfaceOpacityDesc,
                            icon = Icons.Rounded.Opacity,
                            onClick = { showSurfaceOpacityDialog = true }
                        )
                    )
                }
                if ("grid columns".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = gridColumnsTitle,
                            icon = Icons.Rounded.GridView,
                            bottomContent = {
                                Box(Modifier.padding(top = 12.dp)) {
                                    GlassSegmentedControl(
                                        options = listOf(2 to "2", 3 to "3", 4 to "4", 5 to "5", 6 to "6"),
                                        selected = settings.gridColumns,
                                        onSelect = { vm.setGridColumns(it) }
                                    )
                                }
                            }
                        )
                    )
                }
                if ("group photos by date granularity".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = groupByTitle,
                            icon = Icons.Rounded.DateRange,
                            bottomContent = {
                                Box(Modifier.padding(top = 12.dp)) {
                                    GlassSegmentedControl(
                                        options = groupByOptions,
                                        selected = settings.dateGranularity,
                                        onSelect = { vm.setDateGranularity(it) }
                                    )
                                }
                            }
                        )
                    )
                }
                if ("bottom bar style navigation split full".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = bottomBarTitle,
                            icon = Icons.Rounded.ViewStream,
                            bottomContent = {
                                Box(Modifier.padding(top = 12.dp)) {
                                    GlassSegmentedControl(
                                        options = bottomBarOptions,
                                        selected = settings.bottomBarStyle,
                                        onSelect = { vm.setBottomBarStyle(it) }
                                    )
                                }
                            }
                        )
                    )
                }
                if ("animation speed transitions photo viewer opening closing".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = animSpeedTitle,
                            subtitle = animSpeedDesc,
                            icon = Icons.Rounded.Speed,
                            bottomContent = {
                                Box(Modifier.padding(top = 12.dp)) {
                                    com.gorilla.gallery.ui.components.GlassSegmentedControl(
                                        options = animSpeedOptions,
                                        selected = settings.animationSpeed,
                                        onSelect = { vm.setAnimationSpeed(it) }
                                    )
                                }
                            }
                        )
                    )
                }
                if ("high quality thumbnails".contains(searchLower)) {
                    add(
                        GlassSettingsItem(
                            title = hqThumbnailsTitle,
                            subtitle = hqThumbnailsDesc,
                            icon = Icons.Rounded.Image,
                            trailingContent = {
                                androidx.compose.material3.Switch(
                                    checked = settings.highQualityThumbnails,
                                    onCheckedChange = { vm.setHighQualityThumbnails(it) }
                                )
                            }
                        )
                    )
                }
            }

            if (appearanceItems.isNotEmpty()) {
                item {
                    GlassSettingsGroup(
                        title = catAppearanceTitle,
                        items = appearanceItems,
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }

            // --- General Settings ---
            item {
                GeneralSection(settings, vm, searchLower, Modifier.padding(horizontal = 16.dp))
            }

            // --- Privacy Settings ---
            item {
                PrivacySection(settings, vm, searchLower, Modifier.padding(horizontal = 16.dp))
            }
            
            // --- About Settings ---
            item {
                AboutSection(searchLower, Modifier.padding(horizontal = 16.dp))
            }
        }
        
        Column(
            Modifier
                .fillMaxWidth()
                .background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)
                .onSizeChanged { headerHeight = it.height }
        ) {
            ScreenTitle(stringResource(R.string.settings_title))
            
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.settings_search_hint)) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.nav_search)
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = stringResource(R.string.action_clear)
                            )
                        }
                    }
                },
                shape = RoundedCornerShape(24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .onGloballyPositioned { searchBarBounds = it.boundsInWindow() }
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 16.dp, top = 8.dp)
                    .border(1.dp, LocalAppColors.current.borderGlass, RoundedCornerShape(24.dp)),
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = LocalAppColors.current.bgSurface.copy(alpha = 0.5f),
                    unfocusedContainerColor = LocalAppColors.current.bgSurface.copy(alpha = 0.5f),
                    focusedIndicatorColor = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent,
                    unfocusedIndicatorColor = androidx.compose.ui.graphics.Color.Transparent
                )
            )
        }

        if (showSurfaceOpacityDialog) {
            var tempValue by remember { mutableFloatStateOf(settings.surfaceOpacity) }
            com.gorilla.gallery.ui.components.GlassCustomDialog(
                onDismissRequest = { showSurfaceOpacityDialog = false }
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(28.dp)
                ) {
                    Text(
                        text = stringResource(R.string.setting_surface_opacity),
                        style = MaterialTheme.typography.titleMedium,
                        color = com.gorilla.gallery.ui.theme.DesignTokens.TextPrimary,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = "%.2f".format(tempValue),
                        style = MaterialTheme.typography.bodyLarge,
                        color = com.gorilla.gallery.ui.theme.DesignTokens.TextPrimary,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    Slider(
                        value = tempValue,
                        onValueChange = { tempValue = it },
                        valueRange = 0f..1f,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Spacer(modifier = Modifier.height(24.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        com.gorilla.gallery.ui.components.DialogPillButton(
                            text = stringResource(R.string.action_reset),
                            onClick = { tempValue = 0.4f }
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        com.gorilla.gallery.ui.components.DialogPillButton(
                            text = stringResource(R.string.dialog_cancel),
                            onClick = { showSurfaceOpacityDialog = false }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        com.gorilla.gallery.ui.components.DialogPillButton(
                            text = stringResource(R.string.action_ok),
                            onClick = { vm.setSurfaceOpacity(tempValue); showSurfaceOpacityDialog = false },
                            isPrimary = true
                        )
                    }
                }
            }
        }
    }
}
@Composable
private fun GeneralSection(settings: AppSettings, vm: SettingsViewModel, searchLower: String, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    val appLanguageTitle = stringResource(R.string.setting_app_language_title)
    val appLanguageDesc = stringResource(R.string.setting_app_language_desc)
    val loopVideosTitle = stringResource(R.string.setting_loop_videos)
    val loopVideosDesc = stringResource(R.string.setting_loop_videos_desc)
    val hideWarningsTitle = stringResource(R.string.setting_hide_warnings)
    val hideWarningsDesc = stringResource(R.string.setting_hide_warnings_desc)
    val recycleBinTitle = stringResource(R.string.setting_recycle_bin)
    val recycleBinDesc = stringResource(R.string.setting_recycle_bin_desc)
    val pipTitle = stringResource(R.string.setting_pip)
    val pipDesc = stringResource(R.string.setting_pip_desc)
    val scrollbarTitle = stringResource(R.string.setting_scrollbar)
    val scrollbarDesc = stringResource(R.string.setting_scrollbar_desc)
    val autohideTitle = stringResource(R.string.setting_autohide_bar)
    val autohideDesc = stringResource(R.string.setting_autohide_bar_desc)
    val albumFilterRowTitle = stringResource(R.string.setting_album_filter_row)
    val albumFilterRowDesc = stringResource(R.string.setting_album_filter_row_desc)

    val items = buildList {
        if ("app language locale translation".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = appLanguageTitle,
                    subtitle = appLanguageDesc,
                    icon = Icons.Rounded.Language,
                    onClick = {
                        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                            val intent = Intent(android.provider.Settings.ACTION_APP_LOCALE_SETTINGS).apply {
                                data = android.net.Uri.fromParts("package", context.packageName, null)
                            }
                            context.startActivity(intent)
                        } else {
                            showLanguageDialog = true
                        }
                    }
                )
            )
        }
        if ("loop videos".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = loopVideosTitle,
                    subtitle = loopVideosDesc,
                    icon = Icons.Rounded.Loop,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.loopVideos,
                            onCheckedChange = { vm.setLoopVideos(it) }
                        )
                    }
                )
            )
        }
        if ("hide warnings skip confirmation toast messages".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = hideWarningsTitle,
                    subtitle = hideWarningsDesc,
                    icon = Icons.Rounded.NotificationsOff,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.skipConfirmationsAndToasts,
                            onCheckedChange = { 
                                vm.setSkipConfirmationsAndToasts(it)
                                if (it && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                                    if (!android.os.Environment.isExternalStorageManager()) {
                                        context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:${context.packageName}")))
                                    }
                                }
                            }
                        )
                    }
                )
            )
        }
        if ("move to recycle bin default trash delete".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = recycleBinTitle,
                    subtitle = recycleBinDesc,
                    icon = Icons.Rounded.Delete,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.moveToTrashByDefaultForDelete,
                            onCheckedChange = { vm.setMoveToTrashByDefaultForDelete(it) }
                        )
                    }
                )
            )
        }

        if ("background mode picture in picture pip".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = pipTitle,
                    subtitle = pipDesc,
                    icon = Icons.Rounded.PictureInPicture,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.enablePipMode,
                            onCheckedChange = { vm.setEnablePipMode(it) }
                        )
                    }
                )
            )
        }

        if ("scroll bar fast scrollbar draggable aves".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = scrollbarTitle,
                    subtitle = scrollbarDesc,
                    icon = Icons.Rounded.UnfoldMore,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.showScrollbar,
                            onCheckedChange = { vm.setShowScrollbar(it) }
                        )
                    }
                )
            )
        }

        if ("auto hide bottom bar scroll".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = autohideTitle,
                    subtitle = autohideDesc,
                    icon = Icons.Rounded.VerticalAlignBottom,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.autoHideBottomBar,
                            onCheckedChange = { vm.setAutoHideBottomBar(it) }
                        )
                    }
                )
            )
        }

        if ("album filter row photos videos all media hide show".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = albumFilterRowTitle,
                    subtitle = albumFilterRowDesc,
                    icon = Icons.Rounded.FilterList,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.showAlbumFilterRow,
                            onCheckedChange = { vm.setShowAlbumFilterRow(it) }
                        )
                    }
                )
            )
        }
    }

    if (items.isNotEmpty()) {
        GlassSettingsGroup(
            title = stringResource(R.string.settings_cat_general),
            items = items,
            modifier = modifier
        )
    }

    if (showLanguageDialog) {
        val prefs = remember { context.getSharedPreferences("gorilla_locale_prefs", android.content.Context.MODE_PRIVATE) }
        val currentLocale = remember { prefs.getString("selected_locale", "") ?: "" }
        val languageOptions = listOf(
            "" to stringResource(R.string.system_default_language),
            "en" to "English",
            "es" to "Español",
            "de" to "Deutsch",
            "it" to "Italiano",
            "ro" to "Română",
            "fr" to "Français",
            "pl" to "Polski",
            "ru" to "Русский",
            "pt" to "Português",
            "hi" to "हिन्दी",
            "zh-CN" to "简体中文",
            "fil" to "Filipino",
            "ja" to "日本語",
            "ar" to "العربية",
            "fa" to "فارسی",
            "tr" to "Türkçe"
        )
        com.gorilla.gallery.ui.components.GlassCustomDialog(
            onDismissRequest = { showLanguageDialog = false }
        ) {
            Column(modifier = Modifier.padding(24.dp)) {
                Text(
                    text = appLanguageTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = com.gorilla.gallery.ui.theme.DesignTokens.TextPrimary,
                    modifier = Modifier.padding(bottom = 12.dp)
                )
                LazyColumn(modifier = Modifier.heightIn(max = 360.dp)) {
                    items(languageOptions.size) { index ->
                        val (code, label) = languageOptions[index]
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentLocale == code,
                                onClick = {
                                    prefs.edit().putString("selected_locale", code).apply()
                                    showLanguageDialog = false
                                    (context as? android.app.Activity)?.recreate()
                                }
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = label,
                                color = com.gorilla.gallery.ui.theme.DesignTokens.TextPrimary,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
                    horizontalArrangement = Arrangement.End
                ) {
                    com.gorilla.gallery.ui.components.DialogPillButton(
                        text = stringResource(R.string.dialog_cancel),
                        onClick = { showLanguageDialog = false }
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacySection(settings: AppSettings, vm: SettingsViewModel, searchLower: String, modifier: Modifier = Modifier) {
    var showSetPin by remember { mutableStateOf(false) }
    var enablingAfterPin by remember { mutableStateOf(false) }
    val secureFolderTitle = stringResource(R.string.setting_secure_folder)
    val secureFolderDesc = stringResource(R.string.setting_secure_folder_desc)
    val changePinTitle = stringResource(R.string.setting_change_pin)
    val biometricTitle = stringResource(R.string.setting_biometric)
    val biometricDesc = stringResource(R.string.setting_biometric_desc)
    val showInAlbumsTitle = stringResource(R.string.setting_show_in_albums)
    val showInAlbumsDesc = stringResource(R.string.setting_show_in_albums_desc)

    val privacyItems = buildList {
        if ("secure folder".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = secureFolderTitle,
                    subtitle = secureFolderDesc,
                    icon = Icons.Rounded.Lock,
                    trailingContent = {
                        Switch(
                            checked = settings.secureFolderEnabled,
                            onCheckedChange = { on ->
                                if (on && !settings.hasPin) { enablingAfterPin = true; showSetPin = true }
                                else vm.setSecureEnabled(on)
                            }
                        )
                    }
                )
            )
        }
        if (settings.secureFolderEnabled) {
            if ("change secure folder pin password".contains(searchLower)) {
                add(
                    GlassSettingsItem(
                        title = changePinTitle,
                        icon = Icons.Rounded.Password,
                        onClick = { showSetPin = true }
                    )
                )
            }
            if ("biometric unlock fingerprint face".contains(searchLower)) {
                add(
                    GlassSettingsItem(
                        title = biometricTitle,
                        subtitle = biometricDesc,
                        icon = Icons.Rounded.Fingerprint,
                        trailingContent = {
                            Switch(
                                checked = settings.biometricUnlock,
                                onCheckedChange = { vm.setBiometricUnlock(it) }
                            )
                        }
                    )
                )
            }
            if ("show in albums secure folder".contains(searchLower)) {
                add(
                    GlassSettingsItem(
                        title = showInAlbumsTitle,
                        subtitle = showInAlbumsDesc,
                        icon = Icons.Rounded.Visibility,
                        trailingContent = {
                            Switch(
                                checked = settings.showSecureInAlbums,
                                onCheckedChange = { vm.setShowSecureInAlbums(it) }
                            )
                        }
                    )
                )
            }
        }
    }

    if (privacyItems.isNotEmpty()) {
        GlassSettingsGroup(
            title = stringResource(R.string.settings_cat_privacy),
            items = privacyItems,
            modifier = modifier
        )
    }

    if (showSetPin) {
        SetPinDialog(
            onConfirm = { pin ->
                vm.setPin(pin)
                if (enablingAfterPin) vm.setSecureEnabled(true)
                enablingAfterPin = false
                showSetPin = false
            },
            onDismiss = { enablingAfterPin = false; showSetPin = false },
        )
    }
}

@Composable
private fun AboutSection(searchLower: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var showLicenses by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateVersion by remember { mutableStateOf("") }
    var updateUrl by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun open(url: String) = context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri()))
    val appName = stringResource(R.string.app_name)
    val aboutTagline = stringResource(R.string.about_tagline)
    val githubTitle = stringResource(R.string.about_github)
    val devTitle = stringResource(R.string.about_dev)
    val licensesTitle = stringResource(R.string.about_licenses)
    val updatesTitle = if (isChecking) stringResource(R.string.update_status_checking) else stringResource(R.string.about_updates)
    val updatesDesc = stringResource(R.string.about_updates_desc)

    val aboutItems = buildList {
        if ("gorilla gallery version".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    customContent = {
                        val appColors = LocalAppColors.current
                        Column(Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp)) {
                            Text(appName, fontSize = 20.sp, fontWeight = FontWeight.Bold, color = appColors.textPrimary)
                            Text("V${com.gorilla.gallery.BuildConfig.VERSION_NAME} Build ${com.gorilla.gallery.BuildConfig.VERSION_CODE}", fontSize = 13.sp, color = appColors.textSecondary, modifier = Modifier.padding(top = 4.dp))
                            Text(aboutTagline, fontSize = 13.sp, color = appColors.textSecondary, modifier = Modifier.padding(top = 2.dp))
                        }
                    }
                )
            )
        }
        if ("github repository".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = githubTitle,
                    icon = Icons.Rounded.Code,
                    onClick = { open("https://github.com/RiderX9/GorillaGallery") }
                )
            )
        }
        if ("developer".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = devTitle,
                    icon = Icons.Rounded.Person,
                    onClick = { open("https://riderx9.github.io/Developer/") }
                )
            )
        }
        if ("open source licenses".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = licensesTitle,
                    icon = Icons.Rounded.Info,
                    onClick = { showLicenses = true }
                )
            )
        }
        if ("check for updates version".contains(searchLower)) {
            add(
                GlassSettingsItem(
                    title = updatesTitle,
                    subtitle = updatesDesc,
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = {
                        if (isChecking) return@GlassSettingsItem
                        scope.launch(Dispatchers.IO) {
                            isChecking = true
                            try {
                                val url = java.net.URL("https://api.github.com/repos/RiderX9/GorillaGallery/releases/latest")
                                val connection = url.openConnection() as java.net.HttpURLConnection
                                connection.requestMethod = "GET"
                                connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
                                if (connection.responseCode == 200) {
                                    val json = connection.inputStream.bufferedReader().readText()
                                    val obj = JSONObject(json)
                                    val tag = obj.getString("tag_name").removePrefix("v").removePrefix("V")
                                    val htmlUrl = obj.getString("html_url")
                                    val current = BuildConfig.VERSION_NAME.removePrefix("v").removePrefix("V")
                                    
                                    val supportedAbis = android.os.Build.SUPPORTED_ABIS
                                    var bestApkUrl = ""
                                    var fallbackApkUrl = ""
                                    
                                    val assets = obj.optJSONArray("assets")
                                    if (assets != null) {
                                        val apkAssets = mutableListOf<org.json.JSONObject>()
                                        for (i in 0 until assets.length()) {
                                            val asset = assets.getJSONObject(i)
                                            if (asset.getString("name").lowercase().endsWith(".apk")) {
                                                apkAssets.add(asset)
                                            }
                                        }
                                        
                                        if (apkAssets.isNotEmpty()) {
                                            fallbackApkUrl = apkAssets.first().getString("browser_download_url")
                                            for (asset in apkAssets) {
                                                if (asset.getString("name").lowercase().contains("universal")) {
                                                    fallbackApkUrl = asset.getString("browser_download_url")
                                                    break
                                                }
                                            }
                                            
                                            abiLoop@ for (abi in supportedAbis) {
                                                val abiLower = abi.lowercase()
                                                for (asset in apkAssets) {
                                                    val name = asset.getString("name").lowercase()
                                                    if (abiLower.contains("arm64") && name.contains("arm64")) {
                                                        bestApkUrl = asset.getString("browser_download_url")
                                                        break@abiLoop
                                                    }
                                                    if (abiLower.contains("v7a") && (name.contains("arm7") || name.contains("v7a") || name.contains("armeabi"))) {
                                                        bestApkUrl = asset.getString("browser_download_url")
                                                        break@abiLoop
                                                    }
                                                    if (abiLower.contains("x86_64") && (name.contains("x86_64") || name.contains("x86-64"))) {
                                                        bestApkUrl = asset.getString("browser_download_url")
                                                        break@abiLoop
                                                    }
                                                    if (abiLower == "x86" && name.contains("x86") && !name.contains("64")) {
                                                        bestApkUrl = asset.getString("browser_download_url")
                                                        break@abiLoop
                                                    }
                                                }
                                            }
                                        }
                                    }
                                    
                                    val finalUrl = if (bestApkUrl.isNotEmpty()) bestApkUrl else if (fallbackApkUrl.isNotEmpty()) fallbackApkUrl else htmlUrl

                                    if (com.gorilla.gallery.utils.VersionUtils.isNewerVersion(current, tag)) {
                                        updateVersion = tag
                                        updateUrl = finalUrl
                                        showUpdateDialog = true
                                    } else {
                                        withContext(Dispatchers.Main) {
                                            android.widget.Toast.makeText(context, context.getString(R.string.update_status_latest), android.widget.Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                } else {
                                    withContext(Dispatchers.Main) {
                                        android.widget.Toast.makeText(context, context.getString(R.string.update_status_failed), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                }
                            } catch (e: Exception) {
                                e.printStackTrace()
                                withContext(Dispatchers.Main) {
                                    android.widget.Toast.makeText(context, context.getString(R.string.update_status_failed), android.widget.Toast.LENGTH_SHORT).show()
                                }
                            } finally {
                                isChecking = false
                            }
                        }
                    }
                )
            )
        }
    }

    if (aboutItems.isNotEmpty()) {
        Column(modifier) {
            GlassSettingsGroup(
                title = stringResource(R.string.settings_cat_about),
                items = aboutItems
            )
        }
    }

    val performDownload = {
        if (updateUrl.endsWith(".apk")) {
            try {
                val request = android.app.DownloadManager.Request(android.net.Uri.parse(updateUrl))
                    .setTitle(context.getString(R.string.dialog_update_title))
                    .setDescription(context.getString(R.string.dialog_update_message, updateVersion))
                    .setNotificationVisibility(android.app.DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                    .setDestinationInExternalPublicDir(android.os.Environment.DIRECTORY_DOWNLOADS, "GorillaGallery-$updateVersion.apk")
                    .setMimeType("application/vnd.android.package-archive")
                val downloadManager = context.getSystemService(android.content.Context.DOWNLOAD_SERVICE) as android.app.DownloadManager
                downloadManager.enqueue(request)
                android.widget.Toast.makeText(context, context.getString(R.string.action_download), android.widget.Toast.LENGTH_LONG).show()
            } catch (e: Exception) {
                open(updateUrl)
            }
        } else {
            open(updateUrl)
        }
    }

    val notificationPermissionLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) {
        performDownload()
    }

    if (showLicenses) {
        GlassAlertDialog(
            onDismissRequest = { showLicenses = false },
            title = stringResource(R.string.dialog_licenses_title),
            text = "Jetpack Compose, Material 3 — Apache 2.0\n" +
                "AndroidX (Room, DataStore, Palette, Biometric, ExifInterface, Media3) — Apache 2.0\n" +
                "Coil — Apache 2.0\n" +
                "Accompanist — Apache 2.0",
            confirmLabel = stringResource(R.string.action_close),
            onConfirm = { showLicenses = false }
        )
    }

    if (showUpdateDialog) {
        GlassAlertDialog(
            onDismissRequest = { showUpdateDialog = false },
            title = stringResource(R.string.dialog_update_title),
            text = stringResource(R.string.dialog_update_message, updateVersion),
            confirmLabel = stringResource(R.string.action_download),
            onConfirm = {
                showUpdateDialog = false
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU &&
                    androidx.core.content.ContextCompat.checkSelfPermission(context, android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                } else {
                    performDownload()
                }
            },
            dismissLabel = stringResource(R.string.action_later),
            onDismiss = { showUpdateDialog = false },
            icon = Icons.Rounded.SystemUpdate
        )
    }
}
