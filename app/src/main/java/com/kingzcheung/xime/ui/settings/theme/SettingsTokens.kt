package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 设置中心里“面”的语义层级。组件只按层级取表面（见 [SettingsStyle.Surface]），
 * 不直接写颜色和圆角，整风格替换时才不用动组件和页面。
 */
enum class SettingsSurfaceLevel { Page, Card, Field, Inset, Nav, Overlay }

/** 分组配色：图标底板容器色 + 图形色。 */
data class SettingsAccent(val container: Color, val content: Color)

/**
 * 设置中心的语义化设计 token。换一套轻风格（颜色/形状/间距/字号/字重）= 换一整套 token；
 * 换重风格（液态玻璃等）= 再重写 [SettingsStyle.Surface] / [SettingsStyle.Root]，
 * 需要结构差异时还可以重写 [SettingsStyle.Header]、[SettingsStyle.Switch]、[SettingsStyle.Divider]、[SettingsStyle.Dock]。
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
    val sectionSpacing: Dp = 16.dp,
    /** 首页列表底部留白：给底部导航栏（以及 Material 的 FAB / 操作栏）让位。 */
    val homeBottomPadding: Dp = 124.dp,
    // 页头留白
    val headerTop: Dp = 14.dp,
    val headerBottom: Dp = 2.dp,
    val headerSubtitleTop: Dp = 4.dp,
    // 字号（sp）
    val pageTitleSize: Float = 32f,
    val pageSubtitleSize: Float = 13f,
    val sectionTitleSize: Float = 12.5f,
    val rowTitleSize: Float = 16f,
    val rowSubtitleSize: Float = 12.5f,
    val valueSize: Float = 14f,
    // 字重与字距：让风格在字体层级上也有真实差异
    val pageTitleWeight: FontWeight = FontWeight.Bold,
    val pageTitleLetterSpacing: Float = -0.4f,
    val pageSubtitleWeight: FontWeight = FontWeight.Normal,
    val sectionTitleWeight: FontWeight = FontWeight.Medium,
    val sectionTitleLetterSpacing: Float = 0.3f,
    val rowTitleWeight: FontWeight = FontWeight.Medium,
    val rowSubtitleWeight: FontWeight = FontWeight.Normal,
    val valueWeight: FontWeight = FontWeight.Medium,

    // 组件外观（默认沿用 Backdrop 玻璃套装，新风格按需覆盖）
    val glassSurfaces: Boolean = true,
    val iconTile: Boolean = true,
    val searchFieldTextSize: Float = 15f,
    val searchFieldMinHeight: Dp = 45.dp,
    val sectionTitleColor: Color = outline,
    val plainIconTint: Color = onSurface,
    /** 选择类开关的选中色；默认跟随主题色，iOS 风格单独设为绿色。 */
    val switchTint: Color = primary,
    /** 品牌主视觉的渐变色（品牌标识与页头底色）；为空时退回主色。 */
    val brandGradient: List<Color> = emptyList(),
    /** 各分组的图标底板配色；为空时统一用 secondaryContainer。 */
    val accentPalette: List<SettingsAccent> = emptyList(),
    /** 一行一值：有右侧状态值的行不再铺第二行说明，状态值直接跟在标题右边。 */
    val trailingValueRows: Boolean = false,
    /** 玻璃质感强度：1 = 流光，低于 1 反光更柔、亮边更淡（素雅）。 */
    val glassIntensity: Float = 1f,
)

val LocalSettingsTokens = staticCompositionLocalOf { M3VibrantPalette.light }
