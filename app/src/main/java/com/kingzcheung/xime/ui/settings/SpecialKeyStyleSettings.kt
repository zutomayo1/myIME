package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.theme.EnterIconStyle
import com.kingzcheung.xime.ui.theme.ShiftIconStyle
import com.kingzcheung.xime.ui.theme.SpaceGlyphStyle
import com.kingzcheung.xime.ui.theme.SpecialKeyShape

/** 特殊键造型：一个块里放四行（轮廓 / 空格 / 回车图标 / Shift 图标），块内不写说明，选项标题自己说明。 */
@Composable
internal fun SpecialKeyStylePicker(
    specialShape: SpecialKeyShape,
    spaceGlyph: SpaceGlyphStyle,
    enterIcon: EnterIconStyle,
    shiftIcon: ShiftIconStyle,
    onSpecialShape: (SpecialKeyShape) -> Unit,
    onSpaceGlyph: (SpaceGlyphStyle) -> Unit,
    onEnterIcon: (EnterIconStyle) -> Unit,
    onShiftIcon: (ShiftIconStyle) -> Unit,
    specialAccent: Boolean = false,
    onSpecialAccent: (Boolean) -> Unit = {},
) {
    SettingsSection(title = "特殊键造型") {
        Column(Modifier.settingsSearchAnchor("特殊键造型").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)) {
            SpecialKeyStyleRow("轮廓", SpecialKeyShape.entries, specialShape, "special-shape", { it.title }, onSpecialShape)
            SpecialKeyStyleRow("空格", SpaceGlyphStyle.entries, spaceGlyph, "special-space-glyph", { it.title }, onSpaceGlyph)
            SpecialKeyStyleRow("回车图标", EnterIconStyle.entries, enterIcon, "special-enter-icon", { it.title }, onEnterIcon)
            SpecialKeyStyleRow("Shift 图标", ShiftIconStyle.entries, shiftIcon, "special-shift-icon", { it.title }, onShiftIcon)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            SpecialKeyAccentSetting(specialAccent, onSpecialAccent)
        }
    }
}

@Composable
private fun <T> SpecialKeyStyleRow(
    title: String,
    options: List<T>,
    selected: T,
    tag: String,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.labelLarge)
        SettingsSegmented(options, selected, label, tag) { onSelect(it) }
    }
}
