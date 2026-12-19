package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.DockTabItem
import com.kingzcheung.xime.ui.settings.MaterialDock
import com.kingzcheung.xime.ui.settings.MaterialExpressiveSwitch

/**
 * Material 风格：柔和紫灰页底、浅色分段圆角卡片、表达性开关与底部导航栏。
 * 按外观 token 独立实现（参考 KernelSU-Style-UI-Kit 的 Material 视觉方向）。
 */
internal object MaterialPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFF8F6FB),
        onSurface = c(0xFF1A1B20),
        onSurfaceVariant = c(0xFF44464F),
        outline = c(0xFF74777F),
        outlineVariant = c(0xFFC7C5D0),
        primary = c(0xFF3F5B9E),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFD9E1FA),
        onPrimaryContainer = c(0xFF1A2F61),
        secondaryContainer = c(0xFFD9E2FF),
        onSecondaryContainer = c(0xFF3B548E),
        card = c(0xFFF0EEF7),
        cardBorder = c(0x00000000),
        field = c(0xFFE9E6F0),
        inset = c(0xFFE9E6F0),
        nav = c(0xFFEFEDF5),
        pageBackground = c(0xFFF8F6FB),
        error = c(0xFFBA1A1A),
        cardCorner = 16.dp,
        tileCorner = 12.dp,
        fieldCorner = 28.dp,
        navCorner = 0.dp,
        screenPadding = 16.dp,
        rowPadding = 16.dp,
        sectionTop = 16.dp,
        sectionBottom = 8.dp,
        pageTitleSize = 28f,
        pageSubtitleSize = 13f,
        sectionTitleSize = 13f,
        rowTitleSize = 16f,
        rowSubtitleSize = 13f,
        valueSize = 14f,
        pageTitleWeight = FontWeight.Medium,
        pageTitleLetterSpacing = 0f,
        glassSurfaces = false,
        iconTile = true,
        iconTileSize = 40.dp,
        iconSize = 22.dp,
        rowMinHeight = 60.dp,
        sectionSpacing = 12.dp,
        searchFieldTextSize = 16f,
        searchFieldMinHeight = 56.dp,
        sectionTitleColor = c(0xFF3F5B9E),
        plainIconTint = c(0xFF44464F),
        accentPalette = listOf(
            SettingsAccent(c(0xFFD9E1FA), c(0xFF1A3C8F)),
            SettingsAccent(c(0xFFEADDFF), c(0xFF4C3FA0)),
            SettingsAccent(c(0xFFC8E6FF), c(0xFF0B4A6B)),
            SettingsAccent(c(0xFFFFE0C2), c(0xFF7A3B00)),
        ),
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF131318),
        onSurface = c(0xFFE5E1E9),
        onSurfaceVariant = c(0xFFC5C4D0),
        outline = c(0xFF8F909A),
        outlineVariant = c(0xFF45464F),
        primary = c(0xFFAFC6FF),
        onPrimary = c(0xFF0E2A5C),
        primaryContainer = c(0xFF2B4377),
        onPrimaryContainer = c(0xFFD8E2FF),
        secondaryContainer = c(0xFF3D4A6B),
        onSecondaryContainer = c(0xFFD8E2FF),
        card = c(0xFF1F1F27),
        cardBorder = c(0x00000000),
        field = c(0xFF282731),
        inset = c(0xFF282731),
        nav = c(0xFF1C1C24),
        pageBackground = c(0xFF131318),
        error = c(0xFFFFB4AB),
        cardCorner = 16.dp,
        tileCorner = 12.dp,
        fieldCorner = 28.dp,
        navCorner = 0.dp,
        screenPadding = 16.dp,
        rowPadding = 16.dp,
        sectionTop = 16.dp,
        sectionBottom = 8.dp,
        pageTitleSize = 28f,
        pageSubtitleSize = 13f,
        sectionTitleSize = 13f,
        rowTitleSize = 16f,
        rowSubtitleSize = 13f,
        valueSize = 14f,
        pageTitleWeight = FontWeight.Medium,
        pageTitleLetterSpacing = 0f,
        glassSurfaces = false,
        iconTile = true,
        iconTileSize = 40.dp,
        iconSize = 22.dp,
        rowMinHeight = 60.dp,
        sectionSpacing = 12.dp,
        searchFieldTextSize = 16f,
        searchFieldMinHeight = 56.dp,
        sectionTitleColor = c(0xFFAFC6FF),
        plainIconTint = c(0xFFC4C3CF),
        accentPalette = listOf(
            SettingsAccent(c(0xFF2B4377), c(0xFFD8E2FF)),
            SettingsAccent(c(0xFF40305F), c(0xFFE3D6FF)),
            SettingsAccent(c(0xFF164A57), c(0xFFB6EAF5)),
            SettingsAccent(c(0xFF5E3113), c(0xFFFFD9C2)),
        ),
    )

    fun scheme(isDark: Boolean): ColorScheme {
        val t = if (isDark) dark else light
        val builder = if (isDark) darkColorScheme(
            primary = t.primary, onPrimary = t.onPrimary,
            primaryContainer = t.primaryContainer, onPrimaryContainer = t.onPrimaryContainer,
            secondaryContainer = t.secondaryContainer, onSecondaryContainer = t.onSecondaryContainer,
            surface = t.pageBackground, onSurface = t.onSurface,
            surfaceVariant = t.inset, onSurfaceVariant = t.onSurfaceVariant,
            outline = t.outline, outlineVariant = t.outlineVariant,
            surfaceContainerLowest = t.pageBackground, surfaceContainerLow = t.card,
            surfaceContainer = t.card, surfaceContainerHigh = t.field,
            surfaceContainerHighest = t.field, error = t.error,
        ) else lightColorScheme(
            primary = t.primary, onPrimary = t.onPrimary,
            primaryContainer = t.primaryContainer, onPrimaryContainer = t.onPrimaryContainer,
            secondaryContainer = t.secondaryContainer, onSecondaryContainer = t.onSecondaryContainer,
            surface = t.pageBackground, onSurface = t.onSurface,
            surfaceVariant = t.inset, onSurfaceVariant = t.onSurfaceVariant,
            outline = t.outline, outlineVariant = t.outlineVariant,
            surfaceContainerLowest = t.pageBackground, surfaceContainerLow = t.card,
            surfaceContainer = t.card, surfaceContainerHigh = t.field,
            surfaceContainerHighest = t.field, error = t.error,
        )
        return builder
    }
}

internal class MaterialStyle : SettingsStyle {
    override val id = SettingsStyleId.MATERIAL

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) MaterialPalette.dark else MaterialPalette.light

    override fun colorScheme(dark: Boolean): ColorScheme = MaterialPalette.scheme(dark)

    /** Material 大标题页头：28sp Medium 左对齐，滚动时淡出交给顶部小标题。 */
    @Composable
    override fun ScrollHeader(listState: LazyListState, title: String, subtitle: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(120), label = "m3-large-title")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = tokens.headerTop, bottom = tokens.headerBottom),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge.copy(
                    fontSize = tokens.pageTitleSize.sp,
                    fontWeight = tokens.pageTitleWeight,
                    letterSpacing = tokens.pageTitleLetterSpacing.sp,
                ),
                color = tokens.onSurface,
                modifier = Modifier.alpha(1f - progress),
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(fontSize = tokens.pageSubtitleSize.sp),
                color = tokens.onSurfaceVariant,
                modifier = Modifier.alpha(1f - progress),
            )
        }
    }

    /** Material 顶部小标题条：色调底 + 左对齐 22sp 标题，滚动后出现。 */
    @Composable
    override fun HomeTopBar(listState: LazyListState, title: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(140), label = "m3-top-bar")
        if (progress <= 0.02f) return
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.card)
                .drawBehind {
                    drawLine(
                        color = tokens.outlineVariant.copy(alpha = 0.6f * progress),
                        start = Offset(0f, size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                },
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = statusBar)
                    .height(64.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    title,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                    color = tokens.onSurface.copy(alpha = progress),
                    maxLines = 1,
                )
            }
        }
    }

    /** Material 子页面顶栏：色调容器 + 22sp 标题（M3 顶栏质感）。 */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    override fun TopBar(
        title: @Composable () -> Unit,
        modifier: Modifier,
        navigationIcon: @Composable () -> Unit,
        actions: @Composable RowScope.() -> Unit,
        colors: TopAppBarColors,
        scrollBehavior: TopAppBarScrollBehavior?,
    ) {
        val tokens = LocalSettingsTokens.current
        Box(
            modifier = modifier
                .fillMaxWidth()
                .background(tokens.card),
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides LocalTextStyle.current.copy(
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Medium,
                ),
            ) {
                TopAppBar(
                    title = title,
                    navigationIcon = navigationIcon,
                    actions = { actions() },
                    colors = colors.copy(containerColor = Color.Transparent),
                    scrollBehavior = scrollBehavior,
                )
            }
        }
    }

    /** Material 分段卡片：用页底色在卡片中间切出 2dp 缝隙，两端留半圆缺口。 */
    @Composable
    override fun Divider(modifier: Modifier) {
        val tokens = LocalSettingsTokens.current
        Box(
            modifier
                .fillMaxWidth()
                .height(2.dp)
                .drawBehind {
                    val color = tokens.pageBackground
                    drawRect(color = color, size = size)
                    val radius = 4.dp.toPx()
                    val centerY = size.height / 2f
                    drawCircle(color = color, radius = radius, center = Offset(0f, centerY))
                    drawCircle(color = color, radius = radius, center = Offset(size.width, centerY))
                }
        )
    }

    @Composable
    override fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: androidx.compose.material3.SwitchColors?,
    ) {
        MaterialExpressiveSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange ?: {},
            enabled = enabled && onCheckedChange != null,
            modifier = modifier,
        )
    }

    @Composable
    override fun Dock(
        selected: Int,
        onSelect: (Int) -> Unit,
        items: List<DockTabItem>,
        bottomInset: Dp,
        modifier: Modifier,
    ) {
        MaterialDock(selected, onSelect, items, bottomInset, modifier)
    }

    @Composable
    override fun Surface(
        level: SettingsSurfaceLevel,
        modifier: Modifier,
        content: @Composable BoxScope.() -> Unit,
    ) {
        val t = LocalSettingsTokens.current
        if (level == SettingsSurfaceLevel.Page) {
            Box(modifier.background(t.pageBackground), content = content)
            return
        }
        val shape = when (level) {
            SettingsSurfaceLevel.Card, SettingsSurfaceLevel.Overlay -> RoundedCornerShape(t.cardCorner)
            SettingsSurfaceLevel.Field -> RoundedCornerShape(t.fieldCorner)
            SettingsSurfaceLevel.Inset -> RoundedCornerShape(t.tileCorner)
            SettingsSurfaceLevel.Nav -> RoundedCornerShape(t.navCorner)
            SettingsSurfaceLevel.Page -> RoundedCornerShape(0.dp)
        }
        val fill = when (level) {
            SettingsSurfaceLevel.Card, SettingsSurfaceLevel.Overlay -> t.card
            SettingsSurfaceLevel.Field -> t.field
            SettingsSurfaceLevel.Inset -> t.inset
            SettingsSurfaceLevel.Nav -> t.nav
            SettingsSurfaceLevel.Page -> t.pageBackground
        }
        Box(modifier.clip(shape).background(fill), content = content)
    }
}
