package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Icon
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.DockTabItem
import com.kingzcheung.xime.ui.settings.LocalSettingsSearchAnchors
import com.kingzcheung.xime.ui.settings.MiuixDock
import com.kingzcheung.xime.ui.settings.MiuixSwitch
import com.kingzcheung.xime.ui.settings.color
import com.kingzcheung.xime.ui.settings.settingsSearchAnchor

/**
 * Miuix 风格：浅灰页底、纯白平面卡片、无分隔线、简洁纯色图标与蓝色主色，
 * 独立白色悬浮底栏。按外观 token 独立实现（参考 KernelSU-Style-UI-Kit 的视觉方向）。
 */
internal object MiuixPalette {
    private fun c(argb: Long): Color = Color(argb)

    val light = SettingsTokens(
        dark = false,
        surface = c(0xFFF5F5F7),
        onSurface = c(0xFF1A1A1C),
        onSurfaceVariant = c(0xFF7A7A80),
        outline = c(0xFF8E8E93),
        outlineVariant = c(0xFFE5E5EA),
        primary = c(0xFF3482FF),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFFE3EEFF),
        onPrimaryContainer = c(0xFF0A56C2),
        secondaryContainer = c(0xFFE9E9ED),
        onSecondaryContainer = c(0xFF1A1A1C),
        card = c(0xFFFFFFFF),
        cardBorder = c(0x00000000),
        field = c(0xFFEDEDF0),
        inset = c(0xFFEDEDF0),
        nav = c(0xFFFFFFFF),
        pageBackground = c(0xFFF5F5F7),
        error = c(0xFFBA1A1A),
        cardCorner = 20.dp,
        tileCorner = 10.dp,
        fieldCorner = 12.dp,
        navCorner = 31.dp,
        screenPadding = 12.dp,
        rowPadding = 16.dp,
        rowMinHeight = 66.dp,
        iconTileSize = 24.dp,
        iconSize = 24.dp,
        sectionTop = 16.dp,
        sectionBottom = 8.dp,
        pageTitleSize = 40f,
        pageSubtitleSize = 14f,
        pageTitleWeight = FontWeight.Bold,
        pageTitleLetterSpacing = -1f,
        sectionTitleSize = 13f,
        rowTitleSize = 17f,
        rowSubtitleSize = 14f,
        valueSize = 14f,
        glassSurfaces = false,
        iconTile = false,
        sectionSpacing = 16.dp,
        headerBottom = 8.dp,
        searchFieldTextSize = 16f,
    )

    val dark = SettingsTokens(
        dark = true,
        surface = c(0xFF111113),
        onSurface = c(0xFFF2F2F7),
        onSurfaceVariant = c(0xFF98989F),
        outline = c(0xFF8E8E93),
        outlineVariant = c(0xFF2C2C2E),
        primary = c(0xFF5B9BFF),
        onPrimary = c(0xFFFFFFFF),
        primaryContainer = c(0xFF1B3A66),
        onPrimaryContainer = c(0xFFD6E6FF),
        secondaryContainer = c(0xFF2C2C2E),
        onSecondaryContainer = c(0xFFF2F2F7),
        card = c(0xFF1C1C1E),
        cardBorder = c(0x00000000),
        field = c(0xFF2C2C2E),
        inset = c(0xFF2C2C2E),
        nav = c(0xFF1C1C1E),
        pageBackground = c(0xFF111113),
        error = c(0xFFFF6B6B),
        cardCorner = 20.dp,
        tileCorner = 10.dp,
        fieldCorner = 12.dp,
        navCorner = 31.dp,
        screenPadding = 12.dp,
        rowPadding = 16.dp,
        rowMinHeight = 66.dp,
        iconTileSize = 24.dp,
        iconSize = 24.dp,
        sectionTop = 16.dp,
        sectionBottom = 8.dp,
        pageTitleSize = 40f,
        pageSubtitleSize = 14f,
        pageTitleWeight = FontWeight.Bold,
        pageTitleLetterSpacing = -1f,
        sectionTitleSize = 13f,
        rowTitleSize = 17f,
        rowSubtitleSize = 14f,
        valueSize = 14f,
        glassSurfaces = false,
        iconTile = false,
        sectionSpacing = 16.dp,
        headerBottom = 8.dp,
        searchFieldTextSize = 16f,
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

internal class MiuixStyle : SettingsStyle {
    override val id = SettingsStyleId.MIUIX

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) MiuixPalette.dark else MiuixPalette.light

    override fun colorScheme(dark: Boolean): ColorScheme = MiuixPalette.scheme(dark)

    /** Miuix 超大标题页头：40sp 粗体，滚动时淡出交给顶部小标题。 */
    @Composable
    override fun ScrollHeader(listState: LazyListState, title: String, subtitle: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(120), label = "miuix-large-title")
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = tokens.headerTop, bottom = tokens.headerBottom),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.displaySmall.copy(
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

    /**
     * Miuix 两列卡片网格首页：每个分组标题下面是两列等宽白卡，图标在上、标题与说明在下，
     * 卡片自带轻投影；开关直接放在卡片右上角，状态值放在说明下方。页面只交数据。
     */
    @Composable
    override fun HomeSection(
        title: String,
        entries: List<SettingsHomeEntry>,
        modifier: Modifier,
        searchKey: String,
    ) {
        Column(
            modifier.fillMaxWidth().then(
                if (LocalSettingsSearchAnchors.current) Modifier.settingsSearchAnchor(searchKey) else Modifier
            ),
        ) {
            if (title.isNotEmpty()) SectionHeader(title)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                entries.chunked(2).forEach { rowEntries ->
                    Row(
                        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        rowEntries.forEach { entry ->
                            MiuixGridCard(entry, Modifier.weight(1f).fillMaxHeight())
                        }
                        if (rowEntries.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }
    }

    /** Miuix 顶部小标题条：白底 + 细线，滚动后出现。 */
    @Composable
    override fun HomeTopBar(listState: LazyListState, title: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(140), label = "miuix-top-bar")
        if (progress <= 0.02f) return
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.nav)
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
                    .height(56.dp)
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.CenterStart,
            ) {
                Text(
                    title,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    color = tokens.onSurface.copy(alpha = progress),
                    maxLines = 1,
                )
            }
        }
    }

    /** Miuix 靠留白与卡片分组，不画行间分隔线。 */
    @Composable
    override fun Divider(modifier: Modifier) {
        // Miuix 用留白分组，不画分隔线。
    }

    @Composable
    override fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier,
        enabled: Boolean,
        colors: androidx.compose.material3.SwitchColors?,
    ) {
        MiuixSwitch(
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
        MiuixDock(selected, onSelect, items, bottomInset, modifier)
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
        val elevation = when (level) {
            SettingsSurfaceLevel.Card, SettingsSurfaceLevel.Overlay -> Modifier.shadow(
                elevation = 4.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (t.dark) 0.30f else 0.06f),
                spotColor = Color.Black.copy(alpha = if (t.dark) 0.38f else 0.10f),
            )
            SettingsSurfaceLevel.Nav -> Modifier.shadow(
                elevation = 10.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (t.dark) 0.42f else 0.12f),
                spotColor = Color.Black.copy(alpha = if (t.dark) 0.52f else 0.18f),
            )
            else -> Modifier
        }
        Box(modifier.then(elevation).clip(shape).background(fill), content = content)
    }
}

/** 网格首页里的一张白卡：整卡可点（有跳转就跳转，否则点卡切开关）。 */
@Composable
private fun MiuixGridCard(entry: SettingsHomeEntry, modifier: Modifier = Modifier) {
    val tokens = LocalSettingsTokens.current
    val style = LocalSettingsStyle.current
    val shape = RoundedCornerShape(tokens.cardCorner)
    val toggle = entry.toggle
    val onCardClick: (() -> Unit)? = when {
        entry.onClick != null -> entry.onClick
        toggle != null -> { { toggle.onCheckedChange(!toggle.checked) } }
        else -> null
    }
    Column(
        modifier = modifier
            .shadow(
                elevation = 3.dp,
                shape = shape,
                clip = false,
                ambientColor = Color.Black.copy(alpha = if (tokens.dark) 0.30f else 0.05f),
                spotColor = Color.Black.copy(alpha = if (tokens.dark) 0.38f else 0.09f),
            )
            .clip(shape)
            .background(tokens.card)
            .then(
                if (onCardClick != null) Modifier.clickable(role = Role.Button, onClick = onCardClick) else Modifier
            )
            .padding(14.dp)
            .testTag("miuix-grid-card:${entry.searchKey}"),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = entry.icon,
                contentDescription = null,
                tint = tokens.plainIconTint,
                modifier = Modifier.size(26.dp),
            )
            Spacer(Modifier.weight(1f))
            when {
                toggle != null -> style.Switch(
                    checked = toggle.checked,
                    onCheckedChange = toggle.onCheckedChange,
                    enabled = true,
                )
                entry.showArrow -> Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = null,
                    tint = tokens.onSurfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(
            text = entry.title,
            style = MaterialTheme.typography.bodyLarge.copy(
                fontSize = 16.sp, fontWeight = FontWeight.SemiBold, lineBreak = LineBreak.Heading,
            ),
            color = tokens.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (entry.subtitle.isNotEmpty()) {
            Spacer(Modifier.height(3.dp))
            Text(
                text = entry.subtitle,
                // 中文/日文（CJK）文案用 Heading 均衡两行，避免「九键」「验证码复制」这类词被从中间拆开
                // （日文长词仍会按字符拆，靠把文案压到两行来规避）。英文用默认断行：Heading 会把本可两行的
                // 说明均衡成三行，还会在 hold / space 这种词组之间断行；英文本来只在空格处断词。
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = 13.sp,
                    lineHeight = 17.sp,
                    lineBreak = if (entry.subtitle.any { it.code >= 0x2E80 }) LineBreak.Heading else LineBreak.Simple,
                ),
                color = tokens.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (entry.status != null) {
            Spacer(Modifier.height(6.dp))
            Text(
                text = entry.status,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = entry.statusTone.color(),
                maxLines = 1,
            )
        }
    }
}
