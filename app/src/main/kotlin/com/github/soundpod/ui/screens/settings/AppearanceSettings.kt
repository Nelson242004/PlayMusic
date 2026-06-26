package com.github.soundpod.ui.screens.settings

import android.os.Build
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.github.core.ui.LocalAppearance
import com.github.soundpod.R
import com.github.soundpod.enums.AccentColorSource
import com.github.soundpod.enums.AppThemeColor
import com.github.soundpod.enums.DarknessMode
import com.github.soundpod.enums.PlayerLayout
import com.github.soundpod.enums.ProgressBar
import com.github.soundpod.enums.ThemePalettePreset
import com.github.soundpod.ui.common.IconSource
import com.github.soundpod.ui.components.SettingsCard
import com.github.soundpod.ui.components.SwitchSetting
import com.github.soundpod.utils.accentColorSourceKey
import com.github.soundpod.utils.appTheme
import com.github.soundpod.utils.colorPalettePresetKey
import com.github.soundpod.utils.darknessModeKey
import com.github.soundpod.utils.playerlayout
import com.github.soundpod.utils.progressBarStyle
import com.github.soundpod.utils.rememberPreference
import com.github.soundpod.utils.useDynamicPlayerColorsKey

@Composable
fun AppearanceSettingsContent(
    onBackgroundClick: () -> Unit
) {
    var appThemeColor by rememberPreference(appTheme, AppThemeColor.System)
    var accentColorSource by rememberPreference(accentColorSourceKey, AccentColorSource.Default)
    var colorPalettePreset by rememberPreference(colorPalettePresetKey, ThemePalettePreset.PlayMusic)
    var darknessMode by rememberPreference(darknessModeKey, DarknessMode.Normal)
    var useDynamicPlayerColors by rememberPreference(useDynamicPlayerColorsKey, false)
    var progressBarStyle by rememberPreference(progressBarStyle, ProgressBar.Default )
    var playerlayout by rememberPreference(playerlayout, PlayerLayout.Default )

    SettingsGroup(
        title = stringResource(id = R.string.theme),
    ) {
        EnumValueSelectorSettingsEntry(
            title = stringResource(id = R.string.app_theme),
            selectedValue = appThemeColor,
            onValueSelected = { appThemeColor = it },
            icon = IconSource.Icon( painterResource(id = R.drawable.dark_mode)),
            valueText = { stringResource(it.resourceId) }
        )
    }

    SettingsGroup(
        title = stringResource(id = R.string.colors),
    ) {
        ThemePreviewCard()

        EnumValueSelectorSettingsEntry(
            title = stringResource(id = R.string.color_source),
            selectedValue = accentColorSource,
            onValueSelected = { accentColorSource = it },
            icon = IconSource.Vector(Icons.Outlined.ColorLens),
            valueText = { stringResource(it.resourceId) },
            trailingContent = {
                ColorDot(color = colorPalettePreset.seedColor)
            }
        )

        EnumValueSelectorSettingsEntry(
            title = stringResource(id = R.string.darkness),
            selectedValue = darknessMode,
            onValueSelected = { darknessMode = it },
            icon = IconSource.Icon(painterResource(id = R.drawable.dark_mode)),
            valueText = { stringResource(it.resourceId) }
        )

        SwitchSetting(
            icon = IconSource.Vector(Icons.Outlined.Palette),
            title = stringResource(R.string.dynamic_player_colors),
            description = stringResource(R.string.dynamic_player_colors_description),
            switchState = useDynamicPlayerColors,
            onSwitchChange = { useDynamicPlayerColors = it }
        )

        if (accentColorSource == AccentColorSource.Preset) {
            PalettePresetSelector(
                selectedPreset = colorPalettePreset,
                onPresetSelected = {
                    colorPalettePreset = it
                }
            )
        }
    }

    SettingsGroup(
        title = stringResource(id = R.string.player_style)
    ) {
        EnumValueSelectorSettingsEntry(
            title = stringResource(id = R.string.player_layout),
            selectedValue = playerlayout,
            onValueSelected = { playerlayout = it },
            icon = IconSource.Icon( painterResource(id = R.drawable.layout)),
            valueText = { stringResource(it.resourceId) }
        )
        EnumValueSelectorSettingsEntry(
            title = stringResource(id = R.string.progress_bar_style),
            selectedValue = progressBarStyle,
            onValueSelected = { progressBarStyle = it },
            icon = IconSource.Icon( painterResource(id = R.drawable.wave)),
            valueText = { stringResource(it.resourceId) }
        )
        SettingsColumn(
            icon = IconSource.Vector(Icons.Default.BlurOn),
            title = stringResource(id = R.string.background_style),
            description = stringResource(id = R.string.background_style_discription),
            onClick = onBackgroundClick,
        )
    }
}

@Composable
private fun ThemePreviewCard() {
    val (colorPalette) = LocalAppearance.current

    SettingsCard {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colorPalette.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    tint = colorPalette.onAccent
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.theme_preview),
                    style = MaterialTheme.typography.titleSmall,
                    color = colorPalette.text
                )
                Text(
                    text = stringResource(R.string.theme_preview_description),
                    style = MaterialTheme.typography.bodySmall,
                    color = colorPalette.textSecondary
                )
            }
        }
    }
}

@Composable
private fun PalettePresetSelector(
    selectedPreset: ThemePalettePreset,
    onPresetSelected: (ThemePalettePreset) -> Unit
) {
    val (colorPalette) = LocalAppearance.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = "${stringResource(R.string.palette)}: ${stringResource(selectedPreset.resourceId)}",
            style = MaterialTheme.typography.bodyLarge,
            color = colorPalette.text
        )

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            ThemePalettePreset.entries.forEach { preset ->
                PaletteChip(
                    preset = preset,
                    selected = selectedPreset == preset,
                    onClick = { onPresetSelected(preset) }
                )
            }
        }

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) {
            Text(
                text = stringResource(R.string.material_you_requires_android_12),
                style = MaterialTheme.typography.bodySmall,
                color = colorPalette.textDisabled
            )
        }
    }
}

@Composable
private fun PaletteChip(
    preset: ThemePalettePreset,
    selected: Boolean,
    onClick: () -> Unit
) {
    val (colorPalette) = LocalAppearance.current

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .border(
                width = 1.dp,
                color = if (selected) colorPalette.accent else colorPalette.textDisabled.copy(alpha = 0.3f),
                shape = RoundedCornerShape(999.dp)
            )
            .clickable(onClick = onClick)
            .padding(6.dp),
        contentAlignment = Alignment.Center
    ) {
        ColorDot(color = preset.seedColor, selected = selected)
    }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean = false) {
    Box(
        modifier = Modifier
            .size(if (selected) 26.dp else 20.dp)
            .clip(CircleShape)
            .background(color)
            .border(1.dp, Color.White.copy(alpha = 0.55f), CircleShape)
    )
}
