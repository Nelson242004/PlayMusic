package com.github.soundpod.ui.styling

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import com.github.core.ui.ColorSource
import com.github.core.ui.Darkness
import com.github.soundpod.enums.AccentColorSource
import com.github.soundpod.enums.AppThemeColor
import com.github.soundpod.enums.DarknessMode
import com.github.soundpod.enums.ThemePalettePreset
import com.github.soundpod.utils.accentColorSourceKey
import com.github.soundpod.utils.appTheme
import com.github.soundpod.utils.colorPalettePresetKey
import com.github.soundpod.utils.darknessModeKey
import com.github.soundpod.utils.rememberPreference
import com.github.soundpod.utils.useDynamicPlayerColorsKey

data class PlayMusicThemeSettings(
    val darkTheme: Boolean,
    val colorSource: ColorSource,
    val darkness: Darkness,
    val presetAccentColor: Color,
    val useDynamicArtworkColors: Boolean
)

@Composable
fun rememberPlayMusicThemeSettings(
    forceDarkTheme: Boolean? = null
): PlayMusicThemeSettings {
    val appTheme by rememberPreference(appTheme, AppThemeColor.System)
    val accentColorSource by rememberPreference(accentColorSourceKey, AccentColorSource.Default)
    val colorPalettePreset by rememberPreference(colorPalettePresetKey, ThemePalettePreset.PlayMusic)
    val darknessMode by rememberPreference(darknessModeKey, DarknessMode.Normal)
    val useDynamicPlayerColors by rememberPreference(useDynamicPlayerColorsKey, false)

    val darkTheme = forceDarkTheme ?: when (appTheme) {
        AppThemeColor.System -> isSystemInDarkTheme()
        AppThemeColor.Dark -> true
        AppThemeColor.Light -> false
    }

    val colorSource = if (useDynamicPlayerColors) {
        ColorSource.Dynamic
    } else {
        when (accentColorSource) {
            AccentColorSource.Default -> ColorSource.Default
            AccentColorSource.MaterialYou -> ColorSource.MaterialYou
            AccentColorSource.Dynamic -> ColorSource.Dynamic
            AccentColorSource.Preset -> ColorSource.Preset
        }
    }

    val darkness = when (darknessMode) {
        DarknessMode.Normal -> Darkness.Normal
        DarknessMode.AMOLED -> Darkness.AMOLED
        DarknessMode.PureBlack -> Darkness.PureBlack
    }

    return PlayMusicThemeSettings(
        darkTheme = darkTheme,
        colorSource = colorSource,
        darkness = darkness,
        presetAccentColor = colorPalettePreset.seedColor,
        useDynamicArtworkColors = accentColorSource == AccentColorSource.Dynamic || useDynamicPlayerColors
    )
}
