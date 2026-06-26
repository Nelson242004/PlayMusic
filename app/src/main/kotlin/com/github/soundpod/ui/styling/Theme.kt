package com.github.soundpod.ui.styling

import android.os.Build
import android.graphics.Bitmap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.github.core.ui.BuiltInFontFamily.System
import com.github.core.ui.ColorMode
import com.github.core.ui.ColorSource
import com.github.core.ui.Darkness
import com.github.core.ui.LocalAppearance
import com.github.core.ui.appearance

private val PureBlackColorScheme = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,       // pure black
    onBackground = Color.White,
    surface = Color.Black,          // pure black
    onSurface = Color.White
)

private val OffsetWhiteColorScheme = lightColorScheme(
    primary = Color.Black,
    onPrimary = Color.White,
    background = Color(0xFFF6F6F8), // Off-white
    onBackground = Color.Black,
    surface = Color(0xFFF6F6F8),    // Off-white
    onSurface = Color.Black
)

private val MaterialDarkScheme = darkColorScheme(
    background = Color(0xFF121212), // Material dark background
    surface = Color(0xFF121212)
)

private val MaterialLightScheme = lightColorScheme(
    background = Color.White,
    surface = Color.White
)

@Composable
fun AppTheme(
    usePureBlack: Boolean = false,
    useMaterialNeutral: Boolean = false,
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    colorSource: ColorSource = ColorSource.Default,
    darkness: Darkness = if (usePureBlack) Darkness.AMOLED else Darkness.Normal,
    presetAccentColor: Color? = null,
    sampleBitmap: Bitmap? = null,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    val useMaterialYou = colorSource == ColorSource.MaterialYou || dynamicColor
    val baseColorScheme = when {
        useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        useMaterialNeutral && darkTheme -> MaterialDarkScheme
        useMaterialNeutral && !darkTheme -> MaterialLightScheme

        (usePureBlack || darkness != Darkness.Normal) && darkTheme -> PureBlackColorScheme

        darkTheme -> PureBlackColorScheme
        else -> OffsetWhiteColorScheme
    }

    val materialAccentColor = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        dynamicLightColorScheme(context).primary
    } else {
        null
    }

    val appearance = appearance(
        source = when {
            colorSource == ColorSource.MaterialYou && materialAccentColor == null -> ColorSource.Default
            else -> colorSource
        },
        mode = if (darkTheme) ColorMode.Dark else ColorMode.Light,
        darkness = darkness,
        materialAccentColor = materialAccentColor,
        sampleBitmap = sampleBitmap,
        presetAccentColor = presetAccentColor,
        fontFamily = System,
        applyFontPadding = true,
        thumbnailRoundness = 8.dp
    )

    val colorScheme = baseColorScheme.copy(
        primary = appearance.colorPalette.accent,
        onPrimary = appearance.colorPalette.onAccent,
        primaryContainer = appearance.colorPalette.accent.copy(alpha = if (darkTheme) 0.28f else 0.18f),
        onPrimaryContainer = appearance.colorPalette.text,
        secondary = appearance.colorPalette.accent,
        onSecondary = appearance.colorPalette.onAccent,
        background = appearance.colorPalette.background0,
        onBackground = appearance.colorPalette.text,
        surface = appearance.colorPalette.background0,
        onSurface = appearance.colorPalette.text,
        surfaceVariant = appearance.colorPalette.background2,
        onSurfaceVariant = appearance.colorPalette.textSecondary
    )

    CompositionLocalProvider(LocalAppearance provides appearance) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }

}
