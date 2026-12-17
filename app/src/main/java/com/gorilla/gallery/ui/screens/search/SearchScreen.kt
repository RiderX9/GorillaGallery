package com.gorilla.gallery.ui.screens.search

import androidx.compose.runtime.setValue

import androidx.compose.runtime.getValue

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Camera
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import com.gorilla.gallery.ui.theme.clearFocusOnOutsideTap
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.foundation.background
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.rotate
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Eco
import androidx.compose.material.icons.rounded.Pets
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.gorilla.gallery.R
import com.gorilla.gallery.data.model.MediaItem
import com.gorilla.gallery.ui.AppViewModel
import com.gorilla.gallery.ui.components.EmptyState
import com.gorilla.gallery.ui.components.MediaGrid
import com.gorilla.gallery.ui.components.MediaSection
import com.gorilla.gallery.ui.components.ScreenTitle
import com.gorilla.gallery.ui.theme.LocalAppColors
import com.gorilla.gallery.ui.theme.LocalDynamicColors
import com.gorilla.gallery.ui.theme.pressScale
import android.net.Uri

@Composable
fun SearchScreen(
    app: AppViewModel,
    contentPadding: PaddingValues,
    viewerOpen: Boolean = false,
    onOpenViewer: (List<MediaItem>, android.net.Uri, Rect?) -> Unit,
    autoFocus: Boolean = false,
    onOpenVideos: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenRaw: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    onOpenPersonDetail: (Int) -> Unit = {},
    onOpenSeeAllPeople: () -> Unit = {},
    onOpenNature: () -> Unit = {},
    onOpenPets: () -> Unit = {},
    vm: SearchViewModel = viewModel(factory = SearchViewModel.Factory),
) {
    val query by vm.query.collectAsStateWithLifecycle()
    val results by vm.results.collectAsStateWithLifecycle()
    val settings by app.settings.collectAsStateWithLifecycle()
    val focusedItem by app.focusedItem.collectAsStateWithLifecycle()
    val focusManager = LocalFocusManager.current
    val keyboardController = LocalSoftwareKeyboardController.current
    com.gorilla.gallery.ui.theme.ClearFocusOnImeCloseEffect(focusManager)
    var rootCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    var searchBarBounds by remember { mutableStateOf<Rect?>(null) }

    val density = androidx.compose.ui.platform.LocalDensity.current
    var headerHeight by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val headerHeightDp = with(density) { headerHeight.toDp() }
    
    var settledQuery by remember { mutableStateOf("") }
    androidx.compose.runtime.LaunchedEffect(query) {
        if (query.isBlank()) {
            settledQuery = ""
        } else {
            kotlinx.coroutines.delay(180)
            settledQuery = query
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .onGloballyPositioned { rootCoords = it }
            .clearFocusOnOutsideTap(
                searchBarBounds = { searchBarBounds },
                rootCoords = { rootCoords },
                focusManager = focusManager,
                keyboardController = keyboardController,
            )
    ) {
        Box(Modifier.fillMaxSize()) {
                when {
                query.isBlank() ->                 SearchCategories(
                    contentPadding = PaddingValues(
                        top = headerHeightDp,
                        bottom = contentPadding.calculateBottomPadding() + 32.dp
                    ),
                    vm = vm,
                    onOpenVideos = onOpenVideos,
                    onOpenFavorites = onOpenFavorites,
                    onOpenRaw = onOpenRaw,
                    onOpenDocuments = onOpenDocuments,
                    onOpenPersonDetail = onOpenPersonDetail,
                    onOpenSeeAllPeople = onOpenSeeAllPeople,
                    onOpenNature = onOpenNature,
                    onOpenPets = onOpenPets,
                )
                results.isEmpty() && settledQuery == query -> EmptyState(
                    title = stringResource(R.string.search_no_results_title),
                    subtitle = stringResource(R.string.search_no_results_message, query),
                    icon = Icons.Rounded.SearchOff,
                )
                results.isEmpty() -> Unit
                else -> MediaGrid(
                    viewerOpen = viewerOpen,
                    focusedItem = focusedItem,
                    sections = listOf(MediaSection("search", "", results)),
                    columns = settings.gridColumns,
                    selectionMode = false,
                    selectedIds = emptySet(),
                    highQualityThumbnails = settings.highQualityThumbnails,
                    onColumnsChange = { app.setGridColumns(it) },
                    onClick = { item, bounds ->
                        keyboardController?.hide()
                        onOpenViewer(results, item.uri, bounds)
                    },
                    onLongClick = {},
                    contentPadding = PaddingValues(
                        top = headerHeightDp,
                        bottom = contentPadding.calculateBottomPadding()
                    ),
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        
        Column(
            Modifier
                .fillMaxWidth()
                .background(com.gorilla.gallery.ui.theme.DesignTokens.BgBase)
                .onSizeChanged { headerHeight = it.height }
        ) {
            ScreenTitle(stringResource(R.string.search_title))
            SearchBar(
                query = query,
                onQueryChange = vm::setQuery,
                onClear = { vm.setQuery("") },
                autoFocus = autoFocus,
                onSearch = { 
                    vm.addRecentSearch(query)
                    keyboardController?.hide()
                },
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 4.dp)
                    .padding(bottom = 8.dp)
                    .onGloballyPositioned { searchBarBounds = it.boundsInWindow() },
            )
        }
    }
}

@Composable
private fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    autoFocus: Boolean,
    onSearch: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    val focusRequester = remember { FocusRequester() }

    androidx.compose.material3.OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.search_hint), color = LocalAppColors.current.textSecondary, fontSize = 14.5.sp) },
        leadingIcon = {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = stringResource(R.string.search_title),
                tint = if (query.isNotEmpty()) LocalDynamicColors.current.accent else LocalAppColors.current.textSecondary
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                androidx.compose.material3.IconButton(onClick = onClear) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_clear),
                        tint = LocalAppColors.current.textSecondary
                    )
                }
            }
        },
        shape = RoundedCornerShape(24.dp),
        modifier = modifier
            .fillMaxWidth()
            .focusRequester(focusRequester)
            .border(1.dp, LocalAppColors.current.borderGlass, RoundedCornerShape(24.dp)),
        colors = androidx.compose.material3.TextFieldDefaults.colors(
            focusedContainerColor = LocalAppColors.current.bgSurface.copy(alpha = 0.5f),
            unfocusedContainerColor = LocalAppColors.current.bgSurface.copy(alpha = 0.5f),
            focusedIndicatorColor = LocalDynamicColors.current.accent,
            unfocusedIndicatorColor = Color.Transparent
        ),
        singleLine = true,
        interactionSource = interaction,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSearch() })
    )
}

@Composable
private fun Modifier.clickableNoRipple(onClick: () -> Unit): Modifier {
    val interaction = remember { MutableInteractionSource() }
    return this
        .pressScale(scale = 0.88f)
        .clickable(
            interactionSource = interaction,
            indication = null,
            onClick = onClick,
        )
}

@Composable
private fun SearchCategories(
    contentPadding: PaddingValues,
    vm: SearchViewModel,
    onOpenVideos: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenRaw: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
    onOpenPersonDetail: (Int) -> Unit = {},
    onOpenSeeAllPeople: () -> Unit = {},
    onOpenNature: () -> Unit = {},
    onOpenPets: () -> Unit = {},
) {
    val peopleCategories by vm.peopleCategories.collectAsStateWithLifecycle()
    val recentSearches by vm.recentSearches.collectAsStateWithLifecycle()

    androidx.compose.foundation.lazy.LazyColumn(
        contentPadding = contentPadding,
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (recentSearches.isNotEmpty()) {
            item {
                RecentSearchesRow(
                    searches = recentSearches,
                    onClear = { vm.clearRecentSearches() },
                    onRemove = { vm.removeRecentSearch(it) },
                    onClick = { vm.setQuery(it) }
                )
            }
        }

        item {
            CategorySection(
                eyebrow = stringResource(R.string.search_categories_eyebrow),
                title = stringResource(R.string.search_categories_title),
                showSeeAll = false
            ) {
                MediaTypesGrid(
                    onOpenVideos = onOpenVideos,
                    onOpenFavorites = onOpenFavorites,
                    onOpenRaw = onOpenRaw,
                    onOpenDocuments = onOpenDocuments,
                )
            }
        }

        item {
            CategorySection(
                eyebrow = stringResource(R.string.search_subjects_eyebrow),
                title = stringResource(R.string.search_subjects_title),
                showSeeAll = false
            ) {
                SubjectsGrid(
                    onOpenNature = onOpenNature,
                    onOpenPets = onOpenPets,
                )
            }
        }

    }
}

@Composable
private fun CategorySection(
    eyebrow: String,
    title: String,
    showSeeAll: Boolean,
    seeAllText: String = "",
    onSeeAll: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val textColorPrimary = LocalAppColors.current.textPrimary
    val textColorSecondary = LocalAppColors.current.textSecondary
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom,
        ) {
            Column {
                Text(eyebrow, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = textColorSecondary)
                Text(title, fontSize = 18.5.sp, fontWeight = FontWeight.Bold, color = textColorPrimary)
            }
            if (showSeeAll) {
                Text(seeAllText, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = LocalDynamicColors.current.accent, modifier = Modifier.clickable { onSeeAll?.invoke() })
            }
        }
        content()
    }
}

@Composable
private fun MediaTypesGrid(
    onOpenVideos: () -> Unit = {},
    onOpenFavorites: () -> Unit = {},
    onOpenRaw: () -> Unit = {},
    onOpenDocuments: () -> Unit = {},
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        modifier = Modifier.padding(horizontal = 20.dp),
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MediaTypeTile(
                title = stringResource(R.string.album_videos),
                icon = Icons.Rounded.PlayArrow,
                iconColor = Color(0xFF38BDF8),
                iconBg = Color(0xFF38BDF8).copy(alpha = 0.14f),
            modifier = Modifier.weight(1f),
                onClick = onOpenVideos,
            )
            MediaTypeTile(
                title = stringResource(R.string.album_favorites),
                icon = Icons.Rounded.FavoriteBorder,
                iconColor = Color(0xFFFB7185),
                iconBg = Color(0xFFFB7185).copy(alpha = 0.14f),
            modifier = Modifier.weight(1f),
                onClick = onOpenFavorites,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            MediaTypeTile(
                title = stringResource(R.string.cat_raw_shots),
                icon = Icons.Rounded.Camera,
                iconColor = Color(0xFF34D399),
                iconBg = Color(0xFF34D399).copy(alpha = 0.14f),
            modifier = Modifier.weight(1f),
                onClick = onOpenRaw,
            )
            MediaTypeTile(
                title = stringResource(R.string.cat_documents),
                icon = Icons.Rounded.Description,
                iconColor = Color(0xFFF0ABFC),
                iconBg = Color(0xFFF0ABFC).copy(alpha = 0.14f),
            modifier = Modifier.weight(1f),
                onClick = onOpenDocuments,
            )
        }
    }
}

@Composable
private fun MediaTypeTile(title: String, icon: androidx.compose.ui.graphics.vector.ImageVector, iconColor: Color, iconBg: Color, modifier: Modifier = Modifier, onClick: () -> Unit = {}) {
    val appColors = LocalAppColors.current
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    
    Box(
        modifier = modifier
            .pressScale(0.94f)
            .height(52.dp)
            .clip(androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .background(appColors.bgSurface.copy(alpha = 0.85f))
            .border(1.dp, appColors.borderGlass, androidx.compose.foundation.shape.RoundedCornerShape(16.dp))
            .clickable(interactionSource = interactionSource, indication = null) { onClick() }
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(28.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(9.dp)).background(iconBg), contentAlignment = Alignment.Center) {
                Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(15.dp))
            }
            Spacer(Modifier.width(12.dp))
            Text(title, color = appColors.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
    }
}


@Composable
private fun RecentSearchesRow(
    searches: List<String>,
    onClear: () -> Unit,
    onRemove: (String) -> Unit,
    onClick: (String) -> Unit
) {
    val appColors = LocalAppColors.current
    Column(Modifier.fillMaxWidth().padding(bottom = 0.dp)) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(stringResource(R.string.search_recent), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = appColors.textSecondary)
            Text(stringResource(R.string.action_clear), fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = LocalDynamicColors.current.accent, modifier = Modifier.clickable { onClear() })
        }
        Row(
            Modifier.fillMaxWidth().horizontalScroll(androidx.compose.foundation.rememberScrollState()).padding(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            searches.forEach { search ->
                androidx.compose.runtime.key(search) {
                    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
                    Row(
                        modifier = Modifier
                            .pressScale(0.94f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(appColors.bgSurface.copy(alpha = 0.65f))
                            .border(1.dp, appColors.borderGlass, RoundedCornerShape(18.dp))
                            .clickable(interactionSource = interactionSource, indication = null) { onClick(search) }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = null, tint = appColors.textSecondary, modifier = Modifier.size(13.dp))
                        Text(search, color = appColors.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(androidx.compose.foundation.shape.CircleShape)
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable { onRemove(search) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = null, tint = appColors.textSecondary, modifier = Modifier.size(10.dp))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SubjectsGrid(
    onOpenNature: () -> Unit,
    onOpenPets: () -> Unit
) {
    val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(appColors.bgSurface.copy(alpha = 0.65f))
            .border(1.dp, appColors.borderGlass, RoundedCornerShape(22.dp))
    ) {
        SubjectRowItem(
            title = stringResource(R.string.subject_nature_title),
            subtitle = stringResource(R.string.subject_nature_subtitle),
            icon = Icons.Rounded.Eco,
            iconColor = Color(0xFF34D399),
            iconBg = Color(0xFF34D399).copy(alpha = 0.14f),
            iconBorder = Color(0xFF34D399).copy(alpha = 0.28f),
            onClick = onOpenNature
        )

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 64.dp, end = 16.dp)
                .height(0.5.dp)
                .background(appColors.textSecondary.copy(alpha = 0.18f))
        )

        SubjectRowItem(
            title = stringResource(R.string.subject_pets_title),
            subtitle = stringResource(R.string.subject_pets_subtitle),
            icon = Icons.Rounded.Pets,
            iconColor = Color(0xFFFBBF24),
            iconBg = Color(0xFFFBBF24).copy(alpha = 0.14f),
            iconBorder = Color(0xFFFBBF24).copy(alpha = 0.28f),
            onClick = onOpenPets
        )
    }
}

@Composable
private fun SubjectRowItem(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    iconColor: Color,
    iconBg: Color,
    iconBorder: Color,
    onClick: () -> Unit
) {
    val appColors = com.gorilla.gallery.ui.theme.LocalAppColors.current
    val haptic = com.gorilla.gallery.ui.theme.rememberHaptic()
    val interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .pressScale(0.94f)
            .clickable(interactionSource = interactionSource, indication = null) { haptic(); onClick() }
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Box(
            modifier = Modifier
                .size(38.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(iconBg)
                .border(1.dp, iconBorder, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(icon, contentDescription = null, tint = iconColor, modifier = Modifier.size(18.dp))
        }
        
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(title, color = appColors.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.1).sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)

            }
            Text(subtitle, color = appColors.textSecondary, fontSize = 12.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
        }
        
        Icon(
            Icons.Rounded.ChevronRight,
            contentDescription = null,
            tint = appColors.textSecondary.copy(alpha = 0.5f),
            modifier = Modifier.size(14.dp)
        )
    }
}
