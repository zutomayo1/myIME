package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text

/**
 * Material 3 素雅：和流光同一套 M3 色板（白卡、浅灰页底）、同一套玻璃但强度降到 0.45（更柔的反光与亮边），
 * 去掉卡片描边、换更小的圆角。页头折叠淡出 + 细线顶条，分组标题是左对齐小字加右延细线——
 * 是流光的安静版，但骨架和流光（胶囊标签 + 亮边玻璃）以及 iOS（居中导航 + 内缩发丝线）都能一眼分开。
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
        glassIntensity = 0.45f,
        trailingValueRows = true,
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
        glassIntensity = 0.45f,
        trailingValueRows = true,
    )
}

internal class M3CalmStyle : M3StyleBase() {
    override val id = SettingsStyleId.M3_CALM

    @Composable
    override fun tokens(dark: Boolean): SettingsTokens =
        if (dark) M3CalmPalette.dark else M3CalmPalette.light

    /** 素雅页头：标题随滚动淡出，顶部细条接手，保持安静不抢眼。 */
    @Composable
    override fun ScrollHeader(listState: LazyListState, title: String, subtitle: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(120), label = "calm-large-title")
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

    /** 素雅顶部条：页底色 + 细线 + 左对齐小标题。 */
    @Composable
    override fun HomeTopBar(listState: LazyListState, title: String) {
        val tokens = LocalSettingsTokens.current
        val collapse = remember(listState) {
            derivedStateOf {
                if (listState.firstVisibleItemIndex > 0) 1f
                else (listState.firstVisibleItemScrollOffset / 140f).coerceIn(0f, 1f)
            }
        }
        val progress by animateFloatAsState(collapse.value, tween(140), label = "calm-top-bar")
        if (progress <= 0.02f) return
        val statusBar = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.pageBackground)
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

    /** 素雅分组标题：左对齐灰字小标题 + 向右延伸的极细线，没有流光的胶囊底色，安静但不抢眼。 */
    @Composable
    override fun SectionHeader(title: String, modifier: Modifier) {
        val tokens = LocalSettingsTokens.current
        Row(
            modifier = modifier
                .fillMaxWidth()
                .padding(top = 10.dp, bottom = tokens.sectionBottom, start = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontSize = tokens.sectionTitleSize.sp,
                    fontWeight = tokens.sectionTitleWeight,
                    letterSpacing = tokens.sectionTitleLetterSpacing.sp,
                ),
                color = tokens.onSurfaceVariant,
                modifier = Modifier.semantics { heading() },
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 10.dp).weight(1f),
                thickness = 1.dp,
                color = tokens.outlineVariant.copy(alpha = 0.7f),
            )
        }
    }
}
