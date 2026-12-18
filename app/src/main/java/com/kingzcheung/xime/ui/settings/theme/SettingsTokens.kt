package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 设置中心里“面”的语义层级。组件只按层级取表面（见 [SettingsStyle.Surface]），
 * 不直接写颜色和圆角，整风格替换时才不用动组件和页面。
 */
enum class SettingsSurfaceLevel { Page, Card, Field, Inset, Nav, Overlay }

/**
 * 设置中心的语义化设计 token。换一套轻风格（颜色/形状/间距/字号）= 换一整套 token；
 * 换重风格（液态玻璃等）= 再重写 [SettingsStyle.Surface] / [SettingsStyle.Root]。
 */
data class SettingsTokens(
    val dark: Boolean,
    // 颜色
    val surface: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val primary: Color,
    val onPrimary: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val secondaryContainer: Color,
    val onSecondaryContainer: Color,
    val card: Color,
    val cardBorder: Color,
    val field: Color,
    val inset: Color,
    val nav: Color,
    val pageBackground: Color,
    val error: Color,
    // 形状
    val cardCorner: Dp = 20.dp,
    val tileCorner: Dp = 12.dp,
    val fieldCorner: Dp = 26.dp,
    val navCorner: Dp = 28.dp,
    // 间距
    val screenPadding: Dp = 16.dp,
    val rowPadding: Dp = 12.dp,
    val rowMinHeight: Dp = 64.dp,
    val iconTileSize: Dp = 40.dp,
    val iconSize: Dp = 21.dp,
    val sectionTop: Dp = 22.dp,
    val sectionBottom: Dp = 8.dp,
    // 字号（sp）
    val pageTitleSize: Float = 32f,
    val pageSubtitleSize: Float = 13f,
    val sectionTitleSize: Float = 12.5f,
    val rowTitleSize: Float = 16f,
    val rowSubtitleSize: Float = 12.5f,
    val valueSize: Float = 14f,
)

val LocalSettingsTokens = staticCompositionLocalOf { M3VibrantPalette.light }
