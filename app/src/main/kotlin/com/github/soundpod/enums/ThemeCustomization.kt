package com.github.soundpod.enums

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.github.soundpod.R

enum class AccentColorSource(
    @get:StringRes val resourceId: Int
) {
    Default(R.string.color_source_playmusic),
    MaterialYou(R.string.material_you),
    Dynamic(R.string.color_source_cover),
    Preset(R.string.color_source_palette)
}

enum class DarknessMode(
    @get:StringRes val resourceId: Int
) {
    Normal(R.string.normal_darkness),
    AMOLED(R.string.amoled),
    PureBlack(R.string.pure_black)
}

enum class ThemePalettePreset(
    @get:StringRes val resourceId: Int,
    val seedColor: Color
) {
    PlayMusic(R.string.palette_playmusic, Color(0xFFF08A6E)),
    Ocean(R.string.palette_ocean, Color(0xFF2D9CDB)),
    Neon(R.string.palette_neon, Color(0xFFB8F000)),
    Rose(R.string.palette_rose, Color(0xFFE85D9E)),
    Green(R.string.palette_green, Color(0xFF2DBE7E)),
    Red(R.string.palette_red, Color(0xFFE05151)),
    Monochrome(R.string.palette_monochrome, Color(0xFF8A8A8A)),
    Midnight(R.string.palette_midnight, Color(0xFF6E7BFF))
}
