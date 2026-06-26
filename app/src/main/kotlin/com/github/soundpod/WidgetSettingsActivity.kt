package com.github.soundpod

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.github.soundpod.ui.common.WidgetCustomizationScreen
import com.github.soundpod.ui.styling.AppTheme
import com.github.soundpod.ui.styling.rememberPlayMusicThemeSettings

class WidgetSettingsActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        setContent {
            val themeSettings = rememberPlayMusicThemeSettings(forceDarkTheme = true)
            AppTheme(
                darkTheme = true,
                usePureBlack = themeSettings.darkness != com.github.core.ui.Darkness.Normal,
                colorSource = themeSettings.colorSource,
                darkness = themeSettings.darkness,
                presetAccentColor = themeSettings.presetAccentColor
            ) {
                WidgetCustomizationScreen(
                    onNavigateBack = { finish() }
                )
            }
        }
    }
}
