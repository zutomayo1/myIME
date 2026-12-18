package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Material 3 素雅：和流光同一套 M3 色板，但去掉卡片描边、换成浅底色卡片与更小的圆角，
 * 整体更平、更安静。用来验证「只换 tokens 就是一套新风格」。
 */
internal object M3CalmPalette {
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
        secondaryContainer = c(0xFFD8E2FF),
        onSecondaryContainer = c(0xFF004396),
        card = c(0xFFF1F3FF),
        cardBorder = c(0x00000000),
        field = c(0xFFE5E8F5),
        inset = c(0xFFE5E8F5),
        nav = c(0xFFE5E8F5),
        pageBackground = c(0xFFFAF9FF),
        error = c(0xFFBA1A1A),
        cardCorner = 14.dp,
        tileCorner = 9.dp,
        fieldCorner = 14.dp,
        navCorner = 20.dp,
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
        secondaryContainer = c(0xFF004396),
        onSecondaryContainer = c(0xFFD8E2FF),
        card = c(0xFF181B25),
        cardBorder = c(0x00000000),
        field = c(0xFF262A33),
        inset = c(0xFF262A33),
        nav = c(0xFF1C1F29),
        pageBackground = c(0xFF0F131C),
        error = c(0xFFFFB4AB),
        cardCorner = 14.dp,
        tileCorner = 9.dp,
        fieldCorner = 14.dp,
        navCorner = 20.dp,
    )
}

internal class M3CalmStyle : M3StyleBase() {
    override val id = SettingsStyleId.M3_CALM

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) M3CalmPalette.dark else M3CalmPalette.light
}
