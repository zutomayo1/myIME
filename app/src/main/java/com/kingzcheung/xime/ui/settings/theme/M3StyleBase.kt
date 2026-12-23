package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.ui.settings.DockTabItem
import com.kingzcheung.xime.ui.settings.FlGlassDock
import com.kingzcheung.xime.ui.settings.BackdropGlassKind
import com.kingzcheung.xime.ui.settings.backdropGlass

/**
 * Material 3 系设置风格的公共基类：表面绘制统一按语义层级用 token 画，
 * 子类只需要给色板/圆角 tokens 和 MaterialTheme 的 colorScheme。
 */
internal abstract class M3StyleBase : SettingsStyle {
    override fun colorScheme(dark: Boolean): ColorScheme =
        M3VibrantPalette.scheme(dark)

    @Composable
    override fun Dock(
        selected: Int,
        onSelect: (Int) -> Unit,
        items: List<DockTabItem>,
        bottomInset: Dp,
        modifier: Modifier,
    ) {
        FlGlassDock(selected, onSelect, items, bottomInset, modifier)
    }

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
                    modifier = modifier.then(
                        if (t.glassSurfaces) {
                            Modifier
                                .backdropGlass(fill = t.card, dark = t.dark, kind = BackdropGlassKind.Surface, corner = t.cardCorner)
                                .clip(shape)
                        } else {
                            Modifier.clip(shape).background(t.card)
                        }
                    ),
                    content = content,
                )
            }
            SettingsSurfaceLevel.Field -> Box(
                modifier = modifier
                    .backdropGlass(fill = t.field, dark = t.dark, kind = BackdropGlassKind.Capsule, corner = t.fieldCorner)
                    .clip(RoundedCornerShape(t.fieldCorner)),
                content = content,
            )
            SettingsSurfaceLevel.Inset -> Box(
                modifier = modifier
                    .backdropGlass(fill = t.inset, dark = t.dark, kind = BackdropGlassKind.Tile, corner = t.tileCorner)
                    .clip(RoundedCornerShape(t.tileCorner)),
                content = content,
            )
            SettingsSurfaceLevel.Nav -> {
                val shape = RoundedCornerShape(t.navCorner)
                Box(
                    modifier = modifier
                        .backdropGlass(fill = t.nav, dark = t.dark, kind = BackdropGlassKind.Surface, corner = t.navCorner)
                        .clip(shape),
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
