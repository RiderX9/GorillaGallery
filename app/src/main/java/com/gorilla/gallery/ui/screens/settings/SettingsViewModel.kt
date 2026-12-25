package com.gorilla.gallery.ui.screens.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.gorilla.gallery.AppContainer
import com.gorilla.gallery.data.settings.AccentChoice
import com.gorilla.gallery.data.settings.DateGranularity
import com.gorilla.gallery.ui.theme.ThemeMode
import com.gorilla.gallery.ui.viewModelFactory
import kotlinx.coroutines.launch

/** Thin write-through wrapper around SettingsRepository — every control writes immediately. */
class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.settingsRepository

    fun setThemeMode(v: ThemeMode) = viewModelScope.launch { repo.setThemeMode(v) }
    fun setAccent(v: AccentChoice) = viewModelScope.launch { repo.setAccent(v) }

    fun setAppIcon(v: com.gorilla.gallery.data.settings.AppIconChoice) = viewModelScope.launch {
        repo.setAppIcon(v)
        
        val pm = container.context.packageManager
        com.gorilla.gallery.data.settings.AppIconChoice.entries.forEach { choice ->
            val componentName = android.content.ComponentName(container.context, choice.aliasName)
            val state = if (choice == v) {
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
            } else {
                android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
            }
            try {
                pm.setComponentEnabledSetting(
                    componentName,
                    state,
                    android.content.pm.PackageManager.DONT_KILL_APP
                )
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    fun setBlurIntensity(v: com.gorilla.gallery.ui.theme.BlurIntensity) = viewModelScope.launch { repo.setBlurIntensity(v) }
    fun setLiquidGlassIntensity(v: com.gorilla.gallery.ui.theme.BlurIntensity) = viewModelScope.launch { repo.setLiquidGlassIntensity(v) }
    fun setSurfaceOpacity(v: Float) = viewModelScope.launch { repo.setSurfaceOpacity(v) }
    fun setGridColumns(v: Int) = viewModelScope.launch { repo.setGridColumns(v) }
    fun setDateGranularity(v: DateGranularity) = viewModelScope.launch { repo.setDateGranularity(v) }
    fun setBottomBarStyle(v: com.gorilla.gallery.data.settings.BottomBarStyle) = viewModelScope.launch { repo.setBottomBarStyle(v) }
    fun setHighQualityThumbnails(v: Boolean) = viewModelScope.launch { repo.setHighQualityThumbnails(v) }
    fun setPlayerSliderStyle(v: com.gorilla.gallery.data.settings.PlayerSliderStyle) = viewModelScope.launch { repo.setPlayerSliderStyle(v) }
    fun setAnimationSpeed(v: com.gorilla.gallery.data.settings.AnimationSpeed) = viewModelScope.launch { repo.setAnimationSpeed(v) }
    fun setLoopVideos(v: Boolean) = viewModelScope.launch { repo.setLoopVideos(v) }
    fun setSkipConfirmationsAndToasts(v: Boolean) = viewModelScope.launch { repo.setSkipConfirmationsAndToasts(v) }
    fun setEnablePipMode(v: Boolean) = viewModelScope.launch { repo.setEnablePipMode(v) }
    fun setMoveToTrashByDefaultForDelete(v: Boolean) = viewModelScope.launch { repo.setMoveToTrashByDefaultForDelete(v) }
    fun setShowScrollbar(v: Boolean) = viewModelScope.launch { repo.setShowScrollbar(v) }
    fun setAutoHideBottomBar(v: Boolean) = viewModelScope.launch { repo.setAutoHideBottomBar(v) }
    fun setShowAlbumFilterRow(v: Boolean) = viewModelScope.launch { repo.setShowAlbumFilterRow(v) }
    fun setFrostedTopHeader(v: Boolean) = viewModelScope.launch { repo.setFrostedTopHeader(v) }

    fun setSecureEnabled(v: Boolean) = viewModelScope.launch { repo.setSecureFolderEnabled(v) }
    fun setBiometricUnlock(v: Boolean) = viewModelScope.launch { repo.setBiometricUnlock(v) }
    fun setShowSecureInAlbums(v: Boolean) = viewModelScope.launch { repo.setShowSecureInAlbums(v) }
    fun setPin(pin: String) = viewModelScope.launch { repo.setPin(pin) }
    fun clearPin() = viewModelScope.launch { repo.clearPin() }

    companion object {
        val Factory = viewModelFactory { container -> SettingsViewModel(container) }
    }
}
