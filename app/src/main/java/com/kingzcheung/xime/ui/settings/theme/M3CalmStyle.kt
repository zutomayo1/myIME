package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Material 3 素雅：和流光同一套 M3 色板（白卡、浅灰页底），但去掉卡片描边、换更小的圆角，
 * 整体更平、更安静。用来验证「只换 tokens 就是一套新风格」。
 */
internal object M3CalmPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFF4F4F9),
        onSurface = c(0xFF191C24),
        onSurfaceVariant = c(0xFF5C6170),
        outline = c(0xFF7C8090),
        outlineVariant = c(0xFFD9DCE7),
        primary = c(0xFF005AC4),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFD8E2FF),
        onPrimaryContainer = c(0xFF004396),
        secondaryContainer = c(0xFFE0E0FF),
        onSecondaryContainer = c(0xFF414465),
        card = c(0xFFFFFFFF),
        cardBorder = c(0x00000000),
        field = c(0xFFECEEF5),
        inset = c(0xFFECEEF5),
        nav = c(0xFFF7F8FC),
        pageBackground = c(0xFFF4F4F9),
        error = c(0xFFBA1A1A),
        cardCorner = 14.dp,
        tileCorner = 9.dp,
        fieldCorner = 14.dp,
        navCorner = 20.dp,
        glassSurfaces = false,
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF0E1118),
        onSurface = c(0xFFE6E8F0),
        onSurfaceVariant = c(0xFF9CA1B0),
        outline = c(0xFF7C8191),
        outlineVariant = c(0xFF2E323D),
        primary = c(0xFFAEC6FF),
        onPrimary = c(0xFF002E6B),
        primaryContainer = c(0xFF004396),
        onPrimaryContainer = c(0xFFD8E2FF),
        secondaryContainer = c(0xFF3E4260),
        onSecondaryContainer = c(0xFFDDE1FF),
        card = c(0xFF171A22),
        cardBorder = c(0x00000000),
        field = c(0xFF20242E),
        inset = c(0xFF20242E),
        nav = c(0xFF171A22),
        pageBackground = c(0xFF0E1118),
        error = c(0xFFFFB4AB),
        cardCorner = 14.dp,
        tileCorner = 9.dp,
        fieldCorner = 14.dp,
        navCorner = 20.dp,
        glassSurfaces = false,
    )
}

internal class M3CalmStyle : M3StyleBase() {
    override val id = SettingsStyleId.M3_CALM

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) M3CalmPalette.dark else M3CalmPalette.light
}
