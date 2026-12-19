package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.theme.EnterIconStyle
import com.kingzcheung.xime.ui.theme.ShiftIconStyle
import com.kingzcheung.xime.ui.theme.SpaceGlyphStyle
import com.kingzcheung.xime.ui.theme.SpecialKeyShape

/** 特殊键（空格 / 回车 / 删除 / Shift / 语言、数字、符号功能键）自己的造型：轮廓、空格图案、回车和 Shift 图标。 */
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
) {
    Column(Modifier.settingsSearchAnchor("特殊键造型").fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupTitle("特殊键造型")
        Text("空格、回车、删除、Shift 以及语言 / 数字 / 符号功能键单独设；普通键不受影响。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SpecialKeyStyleRow("特殊键轮廓：${specialShape.title}", "跟随键帽时和普通键一样；也可以单独让特殊键用胶囊或圆角。",
            SpecialKeyShape.entries, specialShape, "special-shape", { it.title }, onSpecialShape)
        SpecialKeyStyleRow("空格图案：${spaceGlyph.title}", "空格中间的图案：默认 SpaceBar 图标、一条横线或猫爪。",
            SpaceGlyphStyle.entries, spaceGlyph, "special-space-glyph", { it.title }, onSpaceGlyph)
        SpecialKeyStyleRow("回车图标：${enterIcon.title}", "跟随动作时发送 / 搜索 / 完成各有图标；「回车符号」固定用回车箭头。",
            EnterIconStyle.entries, enterIcon, "special-enter-icon", { it.title }, onEnterIcon)
        SpecialKeyStyleRow("Shift 图标：${shiftIcon.title}", "文字样式：shift / Shift / SHIFT 分别对应小写、单次大写、大写锁定。",
            ShiftIconStyle.entries, shiftIcon, "special-shift-icon", { it.title }, onShiftIcon)
    }
}

@Composable
private fun <T> SpecialKeyStyleRow(
    title: String,
    hint: String,
    options: List<T>,
    selected: T,
    tag: String,
    label: (T) -> String,
    onSelect: (T) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge)
        Text(hint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        SettingsSegmented(options, selected, label, tag) { onSelect(it) }
    }
}
