package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyle

/**
 * 设置页里所有开关的统一入口：外观由当前风格决定
 * （见 [com.kingzcheung.xime.ui.settings.theme.SettingsStyle.Switch]）——
 * iOS 用绿色开关、Miuix 用蓝色胶囊、Material 用表达性开关，流光与素雅用 Backdrop 玻璃开关。
 *
 * [onCheckedChange] 为 null 表示只读开关；[colors] 只在风格没有自定义配色时生效。
 */
@Composable
internal fun Switch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    LocalSettingsStyle.current.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        enabled = enabled,
        colors = colors,
    )
}
