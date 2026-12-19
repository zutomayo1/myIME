package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.DockTabItem
import com.kingzcheung.xime.ui.settings.IosDock
import com.kingzcheung.xime.ui.settings.IosSwitch

/**
 * iOS 简约风格：iOS 分组设置页的观感——浅灰页底、纯白平面圆角卡片、细内缩分隔线、
 * 蓝色主色与绿色开关，以及独立的半透明感悬浮胶囊底栏。不叠玻璃材质、不加图标底板。
 */
internal object IosPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFF2F2F7),
        onSurface = c(0xFF000000),
        onSurfaceVariant = c(0xFF6C6C70),
        outline = c(0xFF8E8E93),
        outlineVariant = c(0xFFC6C6C8),
        primary = c(0xFF007AFF),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFD6E4FF),
        onPrimaryContainer = c(0xFF003A8C),
        secondaryContainer = c(0xFFE5F0FF),
        onSecondaryContainer = c(0xFF004493),
        card = c(0xFFFFFFFF),
        cardBorder = c(0x00000000),
        field = c(0xFFE9E9EE),
        inset = c(0xFFE9E9EE),
        nav = c(0xFFFFFFFF),
        pageBackground = c(0xFFF2F2F7),
        error = c(0xFFFF3B30),
        cardCorner = 12.dp,
        tileCorner = 8.dp,
        fieldCorner = 12.dp,
        navCorner = 31.dp,
        screenPadding = 16.dp,
        rowPadding = 16.dp,
        rowMinHeight = 60.dp,
        iconTileSize = 24.dp,
        iconSize = 22.dp,
        sectionTop = 18.dp,
        sectionBottom = 6.dp,
        pageTitleSize = 34f,
        pageSubtitleSize = 13f,
        sectionTitleSize = 13f,
        rowTitleSize = 17f,
        rowSubtitleSize = 13f,
        valueSize = 15f,
        headerTop = 18.dp,
        headerBottom = 6.dp,
        headerSubtitleTop = 6.dp,
        pageTitleWeight = FontWeight.Bold,
        pageTitleLetterSpacing = -0.8f,
        pageSubtitleWeight = FontWeight.Normal,
        sectionTitleWeight = FontWeight.Medium,
        sectionTitleLetterSpacing = 0.4f,
        rowTitleWeight = FontWeight.Normal,
        rowSubtitleWeight = FontWeight.Normal,
        valueWeight = FontWeight.Normal,
        glassSurfaces = false,
        iconTile = false,
        sectionSpacing = 18.dp,
        searchFieldTextSize = 16f,
        searchFieldMinHeight = 44.dp,
        sectionTitleColor = c(0xFF8E8E93),
        plainIconTint = c(0xFF007AFF),
        switchTint = c(0xFF34C759),
        trailingValueRows = true,
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF000000),
        onSurface = c(0xFFFFFFFF),
        onSurfaceVariant = c(0xFF98989F),
        outline = c(0xFF8E8E93),
        outlineVariant = c(0xFF38383A),
        primary = c(0xFF0A84FF),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFF0A2F5C),
        onPrimaryContainer = c(0xFFC7E0FF),
        secondaryContainer = c(0xFF1C3D66),
        onSecondaryContainer = c(0xFFD6E9FF),
        card = c(0xFF1C1C1E),
        cardBorder = c(0x00000000),
        field = c(0xFF2C2C2E),
        inset = c(0xFF2C2C2E),
        nav = c(0xFF1C1C1E),
        pageBackground = c(0xFF000000),
        error = c(0xFFFF453A),
        cardCorner = 12.dp,
        tileCorner = 8.dp,
        fieldCorner = 12.dp,
        navCorner = 31.dp,
        screenPadding = 16.dp,
        rowPadding = 16.dp,
        rowMinHeight = 60.dp,
        iconTileSize = 24.dp,
        iconSize = 22.dp,
        sectionTop = 18.dp,
        sectionBottom = 6.dp,
        pageTitleSize = 34f,
        pageSubtitleSize = 13f,
        sectionTitleSize = 13f,
        rowTitleSize = 17f,
        rowSubtitleSize = 13f,
        valueSize = 15f,
        headerTop = 18.dp,
        headerBottom = 6.dp,
        headerSubtitleTop = 6.dp,
        pageTitleWeight = FontWeight.Bold,
        pageTitleLetterSpacing = -0.8f,
        pageSubtitleWeight = FontWeight.Normal,
        sectionTitleWeight = FontWeight.Medium,
        sectionTitleLetterSpacing = 0.4f,
        rowTitleWeight = FontWeight.Normal,
        rowSubtitleWeight = FontWeight.Normal,
        valueWeight = FontWeight.Normal,
        glassSurfaces = false,
        iconTile = false,
        sectionSpacing = 18.dp,
        searchFieldTextSize = 16f,
        searchFieldMinHeight = 44.dp,
        sectionTitleColor = c(0xFF98989F),
        plainIconTint = c(0xFF0A84FF),
        switchTint = c(0xFF30D158),
        trailingValueRows = true,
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
            surfaceContainerHighest = t.inset, error = t.error,
        ) else lightColorScheme(
            primary = t.primary, onPrimary = t.onPrimary,
            primaryContainer = t.primaryContainer, onPrimaryContainer = t.onPrimaryContainer,
            secondaryContainer = t.secondaryContainer, onSecondaryContainer = t.onSecondaryContainer,
            surface = t.pageBackground, onSurface = t.onSurface,
            surfaceVariant = t.inset, onSurfaceVariant = t.onSurfaceVariant,
            outline = t.outline, outlineVariant = t.outlineVariant,
            surfaceContainerLowest = t.card, surfaceContainerLow = t.card,
            surfaceContainer = t.card, surfaceContainerHigh = t.field,
            surfaceContainerHighest = t.field, error = t.error,
        )
        return builder
    }
}

internal class IosStyle : SettingsStyle {
    override val id = SettingsStyleId.IOS

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) IosPalette.dark else IosPalette.light

    override fun colorScheme(dark: Boolean): ColorScheme = IosPalette.scheme(dark)

    /** iOS 首页大标题：向上滚动时淡出，顶部导航条的小标题接手。 */
    @Composable
    override fun ScrollHeader(listState: LazyListState, title: String, subtitle: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(120), label = "ios-large-title")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = tokens.headerTop, bottom = tokens.headerBottom),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium.copy(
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

    /** iOS 导航条：滚动后从顶部淡入，居中小标题 + 细底边线。 */
    @Composable
    override fun HomeTopBar(listState: LazyListState, title: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(140), label = "ios-nav-bar")
        if (progress <= 0.02f) return
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.pageBackground.copy(alpha = 0.98f))
                .drawBehind {
                    drawLine(
                        color = tokens.outlineVariant.copy(alpha = 0.7f * progress),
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
                    .height(44.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    title,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = tokens.onSurface.copy(alpha = progress),
                    maxLines = 1,
                )
            }
        }
    }

    /** iOS 子页面顶栏：半透明导航条 + 蓝色返回 + 17sp 标题。 */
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
                .background(tokens.pageBackground.copy(alpha = 0.99f))
                .drawBehind {
                    drawLine(
                        color = tokens.outlineVariant.copy(alpha = 0.65f),
                        start = Offset(0f, size.height - 0.5f),
                        end = Offset(size.width, size.height - 0.5f),
                        strokeWidth = 1f,
                    )
                },
        ) {
            CompositionLocalProvider(
                LocalTextStyle provides LocalTextStyle.current.copy(
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                LocalContentColor provides tokens.onSurface,
            ) {
                TopAppBar(
                    title = title,
                    navigationIcon = {
                        CompositionLocalProvider(LocalContentColor provides tokens.primary) {
                            navigationIcon()
                        }
                    },
                    actions = { actions() },
                    colors = colors.copy(containerColor = Color.Transparent),
                    scrollBehavior = scrollBehavior,
                )
            }
        }
    }

    /** iOS 分组列表：0.5dp 发丝线，从图标后的文字起始位置（16 + 22 + 12 = 50dp）开始内缩。 */
    @Composable
    override fun Divider(modifier: Modifier) {
        val tokens = LocalSettingsTokens.current
        HorizontalDivider(
            modifier.padding(start = 50.dp),
            thickness = 0.5.dp,
            color = tokens.outlineVariant,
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
        IosSwitch(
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
        IosDock(selected, onSelect, items, bottomInset, modifier)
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
        val decorated = if (level == SettingsSurfaceLevel.Nav) {
            modifier
                .shadow(
                    elevation = 8.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (t.dark) 0.45f else 0.10f),
                    spotColor = Color.Black.copy(alpha = if (t.dark) 0.55f else 0.16f),
                )
                .clip(shape)
                .background(fill)
                .border(0.5.dp, t.outlineVariant.copy(alpha = if (t.dark) 0.55f else 0.9f), shape)
        } else {
            modifier.clip(shape).background(fill)
        }
        Box(decorated, content = content)
    }
}
