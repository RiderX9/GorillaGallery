package com.gorilla.gallery.data.settings

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.gorilla.gallery.R
import com.gorilla.gallery.ui.theme.BlurIntensity
import com.gorilla.gallery.ui.theme.ThemeMode

/** How photos are grouped into date sections on the timeline. */
enum class DateGranularity(val label: String, @StringRes val labelRes: Int) {
    ALL("All", R.string.group_all),
    DAY("Day", R.string.group_day),
    MONTH("Month", R.string.group_month),
    YEAR("Year", R.string.group_year)
}

/** Sort modes for the main 2x2 My Albums grid. */
enum class AlbumSortMode {
    DEFAULT,
    NAME,
    DATE_MODIFIED,
    FILE_SIZE,
}

/** Bottom navigation bar layout style in portrait mode. */
enum class BottomBarStyle(val label: String, @StringRes val labelRes: Int) {
    SPLIT("Split", R.string.bar_split),
    FULL("Full", R.string.bar_full)
}

/**
 * Selectable accent presets — identical set to GorillaMusic so the two apps share a
 * palette. ADAPTIVE pulls the dominant colour from the currently viewed photo.
 */
enum class AccentChoice(val color: Color, @StringRes val labelRes: Int) {
    ADAPTIVE(Color.White, R.string.accent_adaptive),
    MONOCHROME(Color.White, R.string.accent_monochrome),
    RED(Color(0xFFC62828), R.string.accent_red),
    CRIMSON(Color(0xFFEC5464), R.string.accent_crimson),
    ROSE(Color(0xFFD81B60), R.string.accent_rose),
    PURPLE(Color(0xFF8E24AA), R.string.accent_purple),
    DEEP_PURPLE(Color(0xFF5E35B1), R.string.accent_deep_purple),
    INDIGO(Color(0xFF3949AB), R.string.accent_indigo),
    BLUE(Color(0xFF1E88E5), R.string.accent_blue),
    CYAN(Color(0xFF00ACC1), R.string.accent_cyan),
    ELECTRIC_CYAN(Color(0xFF00E5FF), R.string.accent_electric_cyan),
    TEAL(Color(0xFF00897B), R.string.accent_teal),
    GREEN(Color(0xFF43A047), R.string.accent_green),
    LIGHT_GREEN(Color(0xFF7CB342), R.string.accent_light_green),
    LIME(Color(0xFFC0CA33), R.string.accent_lime),
    YELLOW(Color(0xFFFDD835), R.string.accent_yellow),
    AMBER(Color(0xFFFFB300), R.string.accent_amber),
    ORANGE(Color(0xFFFB8C00), R.string.accent_orange),
    DEEP_ORANGE(Color(0xFFF4511E), R.string.accent_deep_orange),
    BLUE_GREY(Color(0xFF546E7A), R.string.accent_blue_grey);

    @StringRes
    fun labelRes(): Int = labelRes

    fun resolve(isDark: Boolean, context: android.content.Context? = null): Color = when (this) {
        ADAPTIVE -> {
            if (context != null && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                if (isDark) {
                    androidx.compose.material3.dynamicDarkColorScheme(context).primary
                } else {
                    androidx.compose.material3.dynamicLightColorScheme(context).primary
                }
            } else {
                if (isDark) Color.White else Color.Black
            }
        }
        MONOCHROME -> if (isDark) Color.White else Color.Black
        else -> color
    }
}

enum class PlayerSliderStyle(val label: String, @StringRes val labelRes: Int) {
    DEFAULT("Default", R.string.slider_default),
    SLIM("Slim", R.string.slider_slim),
    SQUIGGLY("Squiggly", R.string.slider_squiggly)
}

enum class AppIconChoice(val aliasName: String, val label: String, @StringRes val labelRes: Int) {
    DEFAULT("com.gorilla.gallery.MainActivityDefault", "Default", R.string.icon_default),
    DARK("com.gorilla.gallery.MainActivityDark", "Dark", R.string.icon_dark),
    IOS_LIGHT("com.gorilla.gallery.MainActivityIosLight", "iOS Light", R.string.icon_ios_light),
    IOS_DARK("com.gorilla.gallery.MainActivityIosDark", "iOS Dark", R.string.icon_ios_dark)
}

enum class AnimationSpeed(val durationMs: Int, val zoomDurationMs: Int = 350, val label: String, @StringRes val labelRes: Int) {
    SLOW(350, 350, "Slow", R.string.speed_slow),
    DEFAULT(250, 350, "Default", R.string.speed_default),
    FAST(150, 350, "Fast", R.string.speed_fast),
}

/** All persisted settings as a single immutable snapshot. */
data class AppSettings(
    // Appearance
    val themeMode: ThemeMode = ThemeMode.AUTO,
    val accent: AccentChoice = AccentChoice.ADAPTIVE,
    val appIcon: AppIconChoice = AppIconChoice.DEFAULT,
    val blurIntensity: BlurIntensity = BlurIntensity.MEDIUM,
    val liquidGlassIntensity: BlurIntensity = BlurIntensity.MEDIUM,
    val surfaceOpacity: Float = 0.4f,
    val gridColumns: Int = 3,
    val dateGranularity: DateGranularity = DateGranularity.ALL,
    val bottomBarStyle: BottomBarStyle = BottomBarStyle.SPLIT,
    val highQualityThumbnails: Boolean = false,
    val playerSliderStyle: PlayerSliderStyle = PlayerSliderStyle.DEFAULT,
    val animationSpeed: AnimationSpeed = AnimationSpeed.DEFAULT,

    // General
    val loopVideos: Boolean = false,
    val skipConfirmationsAndToasts: Boolean = false,
    val enablePipMode: Boolean = false,
    val moveToTrashByDefaultForDelete: Boolean = true,
    val showScrollbar: Boolean = false,
    val autoHideBottomBar: Boolean = false,
    val showAlbumFilterRow: Boolean = false,
    val frostedTopHeader: Boolean = false,
    val albumSortMode: AlbumSortMode = AlbumSortMode.DEFAULT,
    val albumSortAscending: Boolean = false,
    val pinnedAlbumIds: Set<String> = emptySet(),

    // Privacy / Secure Folder
    val secureFolderEnabled: Boolean = false,
    val biometricUnlock: Boolean = true,
    val showSecureInAlbums: Boolean = true,
    val pinHash: String? = null,
    val pinSalt: String? = null,
) {
    val hasPin: Boolean get() = !pinHash.isNullOrBlank() && !pinSalt.isNullOrBlank()
}
