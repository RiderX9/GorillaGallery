package com.gorilla.gallery.ui.screens.settings

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import android.content.Intent
import androidx.compose.animation.togetherWith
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
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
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
    var surfaceOpacityBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var surfaceOpacityCorners by remember { mutableStateOf(com.gorilla.gallery.ui.components.GlassCardCorners(8f, 8f, 8f, 8f)) }
    var hideSurfaceOpacityCard by remember { mutableStateOf(false) }
    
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
                if (matchesSettingsQuery(searchLower, "theme appearance", themeItem.title, themeItem.subtitle, catAppearanceTitle)) {
                    add(themeItem)
                }
                if (matchesSettingsQuery(searchLower, "player slider style seekbar", playerSliderTitle)) {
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
                if (matchesSettingsQuery(searchLower, "liquid glass intensity", glassIntensityTitle)) {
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
                if (matchesSettingsQuery(searchLower, "surface opacity", surfaceOpacityTitle, surfaceOpacityDesc)) {
                    add(
                        GlassSettingsItem(
                            title = surfaceOpacityTitle,
                            subtitle = surfaceOpacityDesc,
                            icon = Icons.Rounded.Opacity,
                            hidden = hideSurfaceOpacityCard,
                            onBoundsChanged = { surfaceOpacityBounds = it },
                            onCornersChanged = { surfaceOpacityCorners = it },
                            onClick = { showSurfaceOpacityDialog = true }
                        )
                    )
                }
                if (matchesSettingsQuery(searchLower, "grid columns", gridColumnsTitle)) {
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
                if (matchesSettingsQuery(searchLower, "group photos by date granularity", groupByTitle)) {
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
                if (matchesSettingsQuery(searchLower, "bottom bar style navigation split full", bottomBarTitle)) {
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
                if (matchesSettingsQuery(searchLower, "animation speed transitions photo viewer opening closing", animSpeedTitle, animSpeedDesc)) {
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
                if (matchesSettingsQuery(searchLower, "high quality thumbnails", hqThumbnailsTitle, hqThumbnailsDesc)) {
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
                GeneralSection(app, settings, vm, searchLower, Modifier.padding(horizontal = 16.dp))
            }

            // --- Privacy Settings ---
            item {
                PrivacySection(app, settings, vm, searchLower, Modifier.padding(horizontal = 16.dp))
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
            var pendingOpacity by remember { mutableStateOf<Float?>(null) }
            val onOpacityDismissRequest: () -> Unit = {
                pendingOpacity?.let { vm.setSurfaceOpacity(it) }
                pendingOpacity = null
                hideSurfaceOpacityCard = false
                showSurfaceOpacityDialog = false
            }
            val opacityContent: @Composable (dismiss: (() -> Unit)?) -> Unit = { dismissDialog ->
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.width(300.dp).padding(28.dp)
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
                            onClick = { dismissDialog?.invoke() ?: onOpacityDismissRequest() }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        com.gorilla.gallery.ui.components.DialogPillButton(
                            text = stringResource(R.string.action_ok),
                            onClick = {
                                pendingOpacity = tempValue
                                dismissDialog?.invoke() ?: run {
                                    vm.setSurfaceOpacity(tempValue)
                                    hideSurfaceOpacityCard = false
                                    showSurfaceOpacityDialog = false
                                }
                            },
                            isPrimary = true
                        )
                    }
                }
            }
            val anchor = surfaceOpacityBounds
            if (anchor != null) {
                com.gorilla.gallery.ui.components.MorphingGlassDialog(
                    anchorBounds = anchor,
                    onDismissRequest = onOpacityDismissRequest,
                    startTopStartDp = surfaceOpacityCorners.topStartDp,
                    startTopEndDp = surfaceOpacityCorners.topEndDp,
                    startBottomEndDp = surfaceOpacityCorners.bottomEndDp,
                    startBottomStartDp = surfaceOpacityCorners.bottomStartDp,
                    endCornerDp = 28f,
                    pillContent = {
                        com.gorilla.gallery.ui.components.GlassSettingsItemContent(
                            com.gorilla.gallery.ui.components.GlassSettingsItem(
                                title = surfaceOpacityTitle,
                                subtitle = surfaceOpacityDesc,
                                icon = Icons.Rounded.Opacity,
                                onClick = {},
                            )
                        )
                    },
                    onPillHiddenChange = { hideSurfaceOpacityCard = it },
                ) { dismiss ->
                    opacityContent(dismiss)
                }
            } else {
                com.gorilla.gallery.ui.components.GlassCustomDialog(
                    onDismissRequest = onOpacityDismissRequest
                ) {
                    opacityContent(com.gorilla.gallery.ui.components.LocalAnimatedDialogDismiss.current)
                }
            }
        }
    }
}
@Composable
private fun GeneralSection(app: AppViewModel, settings: AppSettings, vm: SettingsViewModel, searchLower: String, modifier: Modifier = Modifier) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var showLanguageDialog by remember { mutableStateOf(false) }
    var showHiddenFoldersSheet by remember { mutableStateOf(false) }
    val excludedFolders by app.excludedFolders.collectAsStateWithLifecycle()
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
    val frostedTopHeaderTitle = stringResource(R.string.setting_frosted_top_header)
    val frostedTopHeaderDesc = stringResource(R.string.setting_frosted_top_header_desc)
    val hiddenFoldersTitle = stringResource(R.string.setting_hidden_folders)
    val hiddenFoldersDesc = when (excludedFolders.size) {
        0 -> stringResource(R.string.setting_hidden_folders_desc)
        1 -> stringResource(R.string.setting_hidden_folders_count_one)
        else -> stringResource(R.string.setting_hidden_folders_count_other, excludedFolders.size)
    }

    val items = buildList {
        if (matchesSettingsQuery(searchLower, "app language locale translation", appLanguageTitle, appLanguageDesc)) {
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
                            runCatching { context.startActivity(intent) }.onFailure { showLanguageDialog = true }
                        } else {
                            showLanguageDialog = true
                        }
                    }
                )
            )
        }
        if (matchesSettingsQuery(searchLower, "loop videos", loopVideosTitle, loopVideosDesc)) {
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
        if (matchesSettingsQuery(searchLower, "hide warnings skip confirmation toast messages", hideWarningsTitle, hideWarningsDesc)) {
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
                                        runCatching {
                                            context.startActivity(android.content.Intent(android.provider.Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, android.net.Uri.parse("package:${context.packageName}")))
                                        }
                                    }
                                }
                            }
                        )
                    }
                )
            )
        }
        if (matchesSettingsQuery(searchLower, "move to recycle bin default trash delete", recycleBinTitle, recycleBinDesc)) {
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

        if (matchesSettingsQuery(searchLower, "background mode picture in picture pip", pipTitle, pipDesc)) {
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

        if (matchesSettingsQuery(searchLower, "scroll bar fast scrollbar draggable aves", scrollbarTitle, scrollbarDesc)) {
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

        if (matchesSettingsQuery(searchLower, "auto hide bottom bar scroll", autohideTitle, autohideDesc)) {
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

        if (matchesSettingsQuery(searchLower, "album filter row photos videos all media hide show", albumFilterRowTitle, albumFilterRowDesc)) {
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

        if (matchesSettingsQuery(searchLower, "frosted top header blur bar gallery albums", frostedTopHeaderTitle, frostedTopHeaderDesc)) {
            add(
                GlassSettingsItem(
                    title = frostedTopHeaderTitle,
                    subtitle = frostedTopHeaderDesc,
                    icon = androidx.compose.material.icons.Icons.Rounded.BlurOn,
                    trailingContent = {
                        androidx.compose.material3.Switch(
                            checked = settings.frostedTopHeader,
                            onCheckedChange = { vm.setFrostedTopHeader(it) }
                        )
                    }
                )
            )
        }

        if (matchesSettingsQuery(searchLower, "hidden folders blacklist exclude hide unhide albums", hiddenFoldersTitle, hiddenFoldersDesc)) {
            add(
                GlassSettingsItem(
                    title = hiddenFoldersTitle,
                    subtitle = hiddenFoldersDesc,
                    icon = androidx.compose.material.icons.Icons.Rounded.VisibilityOff,
                    onClick = { showHiddenFoldersSheet = true }
                )
            )
        }
    }

    if (showHiddenFoldersSheet) {
        HiddenFoldersSheet(
            app = app,
            onDismiss = { showHiddenFoldersSheet = false },
        )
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
            val dismissDialog = com.gorilla.gallery.ui.components.LocalAnimatedDialogDismiss.current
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
                        val selectLanguage = {
                            prefs.edit().putString("selected_locale", code).apply()
                            showLanguageDialog = false
                            (context as? android.app.Activity)?.recreate()
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectLanguage() }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = currentLocale == code,
                                onClick = { selectLanguage() }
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
                        onClick = { dismissDialog?.invoke() ?: run { showLanguageDialog = false } }
                    )
                }
            }
        }
    }
}

@Composable
private fun PrivacySection(app: AppViewModel, settings: AppSettings, vm: SettingsViewModel, searchLower: String, modifier: Modifier = Modifier) {
    var showSetPin by remember { mutableStateOf(false) }
    var changePinStep by remember { mutableStateOf<String?>(null) } // "verify" | "set" | null
    var changePinBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var changePinCorners by remember { mutableStateOf(com.gorilla.gallery.ui.components.GlassCardCorners(8f, 8f, 22f, 22f)) }
    var hideChangePinCard by remember { mutableStateOf(false) }
    var enablingAfterPin by remember { mutableStateOf(false) }
    val gateway = com.gorilla.gallery.ui.LocalBiometricGateway.current
    val secureFolderTitle = stringResource(R.string.setting_secure_folder)
    val secureFolderDesc = stringResource(R.string.setting_secure_folder_desc)
    val changePinTitle = stringResource(R.string.setting_change_pin)
    val biometricTitle = stringResource(R.string.setting_biometric)
    val biometricDesc = stringResource(R.string.setting_biometric_desc)
    val showInAlbumsTitle = stringResource(R.string.setting_show_in_albums)
    val showInAlbumsDesc = stringResource(R.string.setting_show_in_albums_desc)

    val privacyItems = buildList {
        if (matchesSettingsQuery(searchLower, "secure folder", secureFolderTitle, secureFolderDesc)) {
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
            if (matchesSettingsQuery(searchLower, "change secure folder pin password", changePinTitle)) {
                add(
                    GlassSettingsItem(
                        title = changePinTitle,
                        icon = Icons.Rounded.Password,
                        hidden = hideChangePinCard,
                        onBoundsChanged = { changePinBounds = it },
                        onCornersChanged = { changePinCorners = it },
                        onClick = {
                            if (settings.biometricUnlock && gateway?.canAuthenticate() == true) {
                                gateway.authenticate { ok -> if (ok) changePinStep = "set" }
                            } else if (settings.hasPin) {
                                changePinStep = "verify"
                            } else {
                                changePinStep = "set"
                            }
                        }
                    )
                )
            }
            if (matchesSettingsQuery(searchLower, "biometric unlock fingerprint face", biometricTitle, biometricDesc)) {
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
            if (matchesSettingsQuery(searchLower, "show in albums secure folder", showInAlbumsTitle, showInAlbumsDesc)) {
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

    changePinStep?.let { initialStep ->
        var step by remember(initialStep) { mutableStateOf(initialStep) }
        var currentPin by remember { mutableStateOf("") }
        var pinError by remember { mutableStateOf(false) }
        var newPin by remember { mutableStateOf("") }
        var confirmPin by remember { mutableStateOf("") }
        var pendingPin by remember { mutableStateOf<String?>(null) }
        val accentColor = com.gorilla.gallery.ui.theme.LocalDynamicColors.current.accent
        val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
        val onChangePinDismissRequest: () -> Unit = {
            val toSave = pendingPin
            pendingPin = null
            hideChangePinCard = false
            changePinStep = null
            if (toSave != null) vm.setPin(toSave)
        }
        val pinMorphContent: @Composable (dismiss: (() -> Unit)?) -> Unit = { dismissDialog ->
            androidx.compose.animation.AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(320)) { it / 3 } +
                        androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(240)))
                        .togetherWith(
                            androidx.compose.animation.slideOutHorizontally(androidx.compose.animation.core.tween(220)) { -it / 3 } +
                                androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(160))
                        )
                },
                label = "changePinStep",
            ) { currentStep ->
                if (currentStep == "verify") {
                    Column(Modifier.width(300.dp).padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = stringResource(R.string.setting_change_pin),
                            style = MaterialTheme.typography.titleMedium,
                            color = appColors.textPrimary
                        )
                        OutlinedTextField(
                            value = currentPin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) { currentPin = it; pinError = false } },
                            label = { Text(stringResource(R.string.pin_label)) },
                            singleLine = true,
                            isError = pinError,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword,
                                imeAction = androidx.compose.ui.text.input.ImeAction.Done,
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (pinError) {
                            Text(stringResource(R.string.pin_incorrect), color = androidx.compose.ui.graphics.Color(0xFFFF6B6B), style = MaterialTheme.typography.bodySmall)
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            com.gorilla.gallery.ui.components.DialogPillButton(
                                text = stringResource(R.string.dialog_cancel),
                                onClick = { dismissDialog?.invoke() ?: onChangePinDismissRequest() }
                            )
                            Spacer(Modifier.width(8.dp))
                            com.gorilla.gallery.ui.components.DialogPillButton(
                                text = stringResource(R.string.action_unlock),
                                isPrimary = true,
                                textColor = accentColor,
                                onClick = {
                                    if (app.verifyPin(currentPin)) {
                                        step = "set"
                                    } else {
                                        pinError = true
                                        currentPin = ""
                                    }
                                }
                            )
                        }
                    }
                } else {
                    val valid = newPin.length in 4..8 && newPin == confirmPin
                    Column(Modifier.width(300.dp).padding(24.dp)) {
                        Text(
                            text = stringResource(R.string.dialog_pin_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = appColors.textPrimary
                        )
                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) newPin = it },
                            label = { Text(stringResource(R.string.dialog_pin_hint)) },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
                        )
                        OutlinedTextField(
                            value = confirmPin,
                            onValueChange = { if (it.length <= 8 && it.all(Char::isDigit)) confirmPin = it },
                            label = { Text(stringResource(R.string.dialog_pin_confirm_hint)) },
                            singleLine = true,
                            visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword),
                            modifier = Modifier.fillMaxWidth().padding(top = 8.dp)
                        )
                        if (newPin.isNotEmpty() && confirmPin.isNotEmpty() && newPin != confirmPin) {
                            Text(
                                text = stringResource(R.string.error_pin_mismatch),
                                modifier = Modifier.padding(top = 6.dp),
                                color = androidx.compose.ui.graphics.Color.Red
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
                            horizontalArrangement = Arrangement.End
                        ) {
                            com.gorilla.gallery.ui.components.DialogPillButton(
                                text = stringResource(R.string.dialog_cancel),
                                onClick = { dismissDialog?.invoke() ?: onChangePinDismissRequest() }
                            )
                            Spacer(Modifier.width(8.dp))
                            com.gorilla.gallery.ui.components.DialogPillButton(
                                text = stringResource(R.string.action_save),
                                enabled = valid,
                                onClick = {
                                    pendingPin = newPin
                                    dismissDialog?.invoke() ?: onChangePinDismissRequest()
                                },
                                isPrimary = true,
                                textColor = accentColor
                            )
                        }
                    }
                }
            }
        }
        val anchor = changePinBounds
        if (anchor != null) {
            com.gorilla.gallery.ui.components.MorphingGlassDialog(
                anchorBounds = anchor,
                onDismissRequest = onChangePinDismissRequest,
                startTopStartDp = changePinCorners.topStartDp,
                startTopEndDp = changePinCorners.topEndDp,
                startBottomEndDp = changePinCorners.bottomEndDp,
                startBottomStartDp = changePinCorners.bottomStartDp,
                endCornerDp = 28f,
                pillContent = {
                    com.gorilla.gallery.ui.components.GlassSettingsItemContent(
                        com.gorilla.gallery.ui.components.GlassSettingsItem(
                            title = changePinTitle,
                            icon = Icons.Rounded.Password,
                            onClick = {},
                        )
                    )
                },
                onPillHiddenChange = { hideChangePinCard = it },
                enableStepResize = true,
            ) { dismiss ->
                pinMorphContent(dismiss)
            }
        } else {
            com.gorilla.gallery.ui.components.GlassCustomDialog(
                onDismissRequest = onChangePinDismissRequest
            ) {
                pinMorphContent(com.gorilla.gallery.ui.components.LocalAnimatedDialogDismiss.current)
            }
        }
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
    var licensesBounds by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var licensesCorners by remember { mutableStateOf(com.gorilla.gallery.ui.components.GlassCardCorners(8f, 8f, 8f, 8f)) }
    var hideLicensesCard by remember { mutableStateOf(false) }
    var isChecking by remember { mutableStateOf(false) }
    var showUpdateDialog by remember { mutableStateOf(false) }
    var updateVersion by remember { mutableStateOf("") }
    var updateUrl by remember { mutableStateOf("") }
    var updateNotes by remember { mutableStateOf("") }
    var updateSizeBytes by remember { mutableLongStateOf(0L) }
    val scope = rememberCoroutineScope()
    fun open(url: String) { runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, url.toUri())) } }
    val appName = stringResource(R.string.app_name)
    val aboutTagline = stringResource(R.string.about_tagline)
    val githubTitle = stringResource(R.string.about_github)
    val devTitle = stringResource(R.string.about_dev)
    val licensesTitle = stringResource(R.string.about_licenses)
    val updatesTitle = if (isChecking) stringResource(R.string.update_status_checking) else stringResource(R.string.about_updates)
    val updatesDesc = stringResource(R.string.about_updates_desc)

    val aboutItems = buildList {
        if (matchesSettingsQuery(searchLower, "gorilla gallery version", appName, aboutTagline)) {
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
        if (matchesSettingsQuery(searchLower, "github repository", githubTitle)) {
            add(
                GlassSettingsItem(
                    title = githubTitle,
                    icon = Icons.Rounded.Code,
                    onClick = { open("https://github.com/RiderX9/GorillaGallery") }
                )
            )
        }
        if (matchesSettingsQuery(searchLower, "developer", devTitle)) {
            add(
                GlassSettingsItem(
                    title = devTitle,
                    icon = Icons.Rounded.Person,
                    onClick = { open("https://riderx9.github.io/Developer/") }
                )
            )
        }
        if (matchesSettingsQuery(searchLower, "open source licenses", licensesTitle)) {
            add(
                GlassSettingsItem(
                    title = licensesTitle,
                    icon = Icons.Rounded.Info,
                    hidden = hideLicensesCard,
                    onBoundsChanged = { licensesBounds = it },
                    onCornersChanged = { licensesCorners = it },
                    onClick = { showLicenses = true }
                )
            )
        }
        if (matchesSettingsQuery(searchLower, "check for updates version", updatesTitle, updatesDesc)) {
            add(
                GlassSettingsItem(
                    title = updatesTitle,
                    subtitle = updatesDesc,
                    icon = Icons.Rounded.SystemUpdate,
                    onClick = {
                        if (isChecking) return@GlassSettingsItem
                        scope.launch {
                            isChecking = true
                            try {
                                when (val res = com.gorilla.gallery.utils.checkLatestGithubUpdate()) {
                                    is com.gorilla.gallery.utils.UpdateCheckResult.UpdateAvailable -> {
                                        updateVersion = res.release.version
                                        updateUrl = res.release.downloadUrl
                                        updateNotes = res.release.releaseNotes
                                        updateSizeBytes = res.release.sizeBytes
                                        showUpdateDialog = true
                                    }
                                    com.gorilla.gallery.utils.UpdateCheckResult.UpToDate -> {
                                        android.widget.Toast.makeText(context, context.getString(R.string.update_status_latest), android.widget.Toast.LENGTH_SHORT).show()
                                    }
                                    com.gorilla.gallery.utils.UpdateCheckResult.Failed -> {
                                        android.widget.Toast.makeText(context, context.getString(R.string.update_status_failed), android.widget.Toast.LENGTH_SHORT).show()
                                    }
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

    if (showLicenses) {
        GlassAlertDialog(
            onDismissRequest = { showLicenses = false },
            title = stringResource(R.string.dialog_licenses_title),
            text = "Jetpack Compose, Material 3 — Apache 2.0\n" +
                "AndroidX (Room, DataStore, Palette, Biometric, ExifInterface, Media3) — Apache 2.0\n" +
                "Coil — Apache 2.0\n" +
                "Accompanist — Apache 2.0",
            confirmLabel = stringResource(R.string.action_close),
            onConfirm = { showLicenses = false },
            anchorBounds = licensesBounds,
            startTopStartDp = licensesCorners.topStartDp,
            startTopEndDp = licensesCorners.topEndDp,
            startBottomEndDp = licensesCorners.bottomEndDp,
            startBottomStartDp = licensesCorners.bottomStartDp,
            pillContent = {
                com.gorilla.gallery.ui.components.GlassSettingsItemContent(
                    com.gorilla.gallery.ui.components.GlassSettingsItem(
                        title = licensesTitle,
                        icon = Icons.Rounded.Info,
                        onClick = {},
                    )
                )
            },
            onPillHiddenChange = { hideLicensesCard = it },
        )
    }

    if (showUpdateDialog) {
        UpdateBottomSheet(
            version = updateVersion,
            downloadUrl = updateUrl,
            releaseNotes = updateNotes,
            expectedSizeBytes = updateSizeBytes,
            onOpenFallbackUrl = ::open,
            onDismiss = { showUpdateDialog = false },
        )
    }
}

private fun matchesSettingsQuery(
    queryLower: String,
    keywords: String,
    vararg localizedTexts: String?,
): Boolean {
    val q = queryLower.trim()
    if (q.isEmpty()) return true
    if (keywords.lowercase().contains(q)) return true
    return localizedTexts.any { it?.lowercase()?.contains(q) == true }
}
