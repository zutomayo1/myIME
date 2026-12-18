package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp

/**
 * Material 3 系设置风格的公共基类：表面绘制统一按语义层级用 token 画，
 * 子类只需要给色板/圆角 tokens 和 MaterialTheme 的 colorScheme。
 */
internal abstract class M3StyleBase : SettingsStyle {
    override fun colorScheme(dark: Boolean): ColorScheme =
        M3VibrantPalette.scheme(dark)

    @Composable
    override fun Surface(
        level: SettingsSurfaceLevel,
        modifier: Modifier,
        content: @Composable BoxScope.() -> Unit,
    ) {
        val t = LocalSettingsTokens.current
        when (level) {
            SettingsSurfaceLevel.Card, SettingsSurfaceLevel.Overlay -> {
                val shape = RoundedCornerShape(t.cardCorner)
                Box(
                    modifier = modifier.clip(shape).background(t.card)
                        .border(1.dp, t.cardBorder, shape),
                    content = content,
                )
            }
            SettingsSurfaceLevel.Field -> Box(
                modifier = modifier.clip(RoundedCornerShape(t.fieldCorner)).background(t.field),
                content = content,
            )
            SettingsSurfaceLevel.Inset -> Box(
                modifier = modifier.clip(RoundedCornerShape(t.tileCorner)).background(t.inset),
                content = content,
            )
            SettingsSurfaceLevel.Nav -> {
                val shape = RoundedCornerShape(t.navCorner)
                Box(
                    modifier = modifier.clip(shape).background(t.nav)
                        .border(1.dp, t.cardBorder, shape),
                    content = content,
                )
            }
            SettingsSurfaceLevel.Page -> Box(
                modifier = modifier.background(t.pageBackground),
                content = content,
            )
        }
    }
}
