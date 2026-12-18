package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Material 3 Vibrant 色板：seed #2F7CF6，由 material-color-utilities 生成
 * （SchemeVibrant，light / dark 两套）。设置中心的默认风格。
 */
internal object M3VibrantPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFFAF9FF),
        onSurface = c(0xFF181B25),
        onSurfaceVariant = c(0xFF424754),
        outline = c(0xFF727785),
        outlineVariant = c(0xFFC2C6D6),
        primary = c(0xFF005AC4),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFD8E2FF),
        onPrimaryContainer = c(0xFF004396),
        secondaryContainer = c(0xFFE0E0FF),
        onSecondaryContainer = c(0xFF414465),
        card = c(0xFFFFFFFF),
        cardBorder = c(0x80C2C6D6),
        field = c(0xFFE5E8F5),
        inset = c(0xFFE5E8F5),
        nav = c(0xFFEBEDFB),
        pageBackground = c(0xFFFAF9FF),
        error = c(0xFFBA1A1A),
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF0F131C),
        onSurface = c(0xFFDFE2EF),
        onSurfaceVariant = c(0xFFC2C6D6),
        outline = c(0xFF8C909F),
        outlineVariant = c(0xFF424754),
        primary = c(0xFFAEC6FF),
        onPrimary = c(0xFF002E6B),
        primaryContainer = c(0xFF004396),
        onPrimaryContainer = c(0xFFD8E2FF),
        secondaryContainer = c(0xFF414465),
        onSecondaryContainer = c(0xFFE0E0FF),
        card = c(0xFF181B25),
        cardBorder = c(0xA6424754),
        field = c(0xFF262A33),
        inset = c(0xFF262A33),
        nav = c(0xFF1C1F29),
        pageBackground = c(0xFF0F131C),
        error = c(0xFFFFB4AB),
    )

    fun scheme(isDark: Boolean): ColorScheme = if (isDark) darkColorScheme(
        primary = dark.primary,
        onPrimary = dark.onPrimary,
        primaryContainer = dark.primaryContainer,
        onPrimaryContainer = dark.onPrimaryContainer,
        secondaryContainer = dark.secondaryContainer,
        onSecondaryContainer = dark.onSecondaryContainer,
        surface = dark.surface,
        onSurface = dark.onSurface,
        surfaceVariant = dark.inset,
        onSurfaceVariant = dark.onSurfaceVariant,
        outline = dark.outline,
        outlineVariant = dark.outlineVariant,
        surfaceContainerLowest = c(0xFF0A0E17),
        surfaceContainerLow = c(0xFF181B25),
        surfaceContainer = c(0xFF1C1F29),
        surfaceContainerHigh = c(0xFF262A33),
        surfaceContainerHighest = c(0xFF31353F),
        error = dark.error,
    ) else lightColorScheme(
        primary = light.primary,
        onPrimary = light.onPrimary,
        primaryContainer = light.primaryContainer,
        onPrimaryContainer = light.onPrimaryContainer,
        secondaryContainer = light.secondaryContainer,
        onSecondaryContainer = light.onSecondaryContainer,
        surface = light.surface,
        onSurface = light.onSurface,
        surfaceVariant = light.inset,
        onSurfaceVariant = light.onSurfaceVariant,
        outline = light.outline,
        outlineVariant = light.outlineVariant,
        surfaceContainerLowest = c(0xFFFFFFFF),
        surfaceContainerLow = c(0xFFF1F3FF),
        surfaceContainer = c(0xFFEBEDFB),
        surfaceContainerHigh = c(0xFFE5E8F5),
        surfaceContainerHighest = c(0xFFDFE2EF),
        error = light.error,
    )
}

internal class M3VibrantStyle : SettingsStyle {
    override val id = SettingsStyleId.M3_VIBRANT

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) M3VibrantPalette.dark else M3VibrantPalette.light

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

val LocalSettingsStyle = staticCompositionLocalOf<SettingsStyle> {
    SettingsStyles.byId(SettingsStyleId.M3_VIBRANT)
}

/** 设置中心入口：提供风格 tokens，并把 MaterialTheme 配色也换成该风格的色板（旧页面跟着新配色）。 */
@Composable
fun SettingsStyleHost(
    dark: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val style = SettingsStyles.byId(SettingsStyleId.M3_VIBRANT)
    val tokens = style.tokens(dark)
    CompositionLocalProvider(
        LocalSettingsTokens provides tokens,
        LocalSettingsStyle provides style,
    ) {
        MaterialTheme(colorScheme = M3VibrantPalette.scheme(dark)) {
            style.Root {
                Box(Modifier.fillMaxSize().background(tokens.pageBackground)) {
                    content()
                }
            }
        }
    }
}
