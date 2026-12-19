package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.theme.EnterIconStyle
import com.kingzcheung.xime.ui.theme.ShiftIconStyle
import com.kingzcheung.xime.ui.theme.SpaceGlyphStyle
import com.kingzcheung.xime.ui.theme.SpecialKeyLooks
import com.kingzcheung.xime.ui.theme.SpecialKeyShape

/**
 * 特殊键造型：整块特殊键（空格 / 回车 / 删除 / Shift / 语言、数字、符号功能键）按一套预设一起换：
 * 轮廓、空格图案、回车图标、Shift 图标同时生效，不是四个各自独立的选择。
 */
@Composable
internal fun SpecialKeyStylePicker(
    specialShape: SpecialKeyShape,
    spaceGlyph: SpaceGlyphStyle,
    enterIcon: EnterIconStyle,
    shiftIcon: ShiftIconStyle,
    onLook: (com.kingzcheung.xime.ui.theme.SpecialKeyLook) -> Unit,
) {
    val matched = SpecialKeyLooks.matching(specialShape, spaceGlyph, enterIcon, shiftIcon)
    val options = remember(matched) { SpecialKeyLooks.all.map { it.id } + if (matched == null) listOf("custom") else emptyList() }
    Column(Modifier.settingsSearchAnchor("特殊键造型").fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SettingsGroupTitle("特殊键造型")
        SettingsSegmented(options, matched?.id ?: "custom",
            { id -> SpecialKeyLooks.byId(id)?.title ?: "自定义" }, "special-key-look") { id ->
            SpecialKeyLooks.byId(id)?.let(onLook)
        }
        Text("轮廓、空格、回车、Shift 成套换。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
