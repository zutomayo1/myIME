package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.qyin.liquidglass.compose.GlassTabs

internal data class DockTabItem(val label: String, val icon: ImageVector)

/**
 * 设置中心底部导航栏：改用青音液态玻璃 2.0 的连续切换栏（GlassTabs）。
 * 保留原布局（bar 62dp、左右 21dp、最大 360dp、四项图标 + 文字）、配色与路由行为；
 * 玻璃晶莹反光、常驻显示，按压与拖动沿用青音标准手感（可中断、可折返）。
 */
@Composable
internal fun LiquidGlassDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val tokens = LocalSettingsTokens.current
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = maxOf(21.dp, bottomInset)
    val style = rememberQyinStyle(accent = tokens.primary, foreground = tokens.onSurface)
    val safeSelected = selected.coerceIn(0, items.lastIndex)
    val shape = RoundedCornerShape(31.dp)
    Box(
        modifier = modifier.fillMaxWidth().padding(start = 21.dp, end = 21.dp, bottom = bottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        GlassTabs(
            count = items.size,
            selected = safeSelected,
            onSelect = onSelect,
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(62.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (tokens.dark) 0.42f else 0.14f),
                    spotColor = Color.Black.copy(alpha = if (tokens.dark) 0.52f else 0.2f),
                )
                .testTag("settings-dock"),
            style = style,
            backdrop = rememberQyinBackdrop(tokens.pageBackground),
        ) { index ->
            val item = items[index]
            val on = index == safeSelected
            val color = if (on) tokens.primary else tokens.onSurfaceVariant
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
                Spacer(Modifier.height(1.dp))
                Text(
                    item.label,
                    fontSize = 10.sp,
                    lineHeight = 12.sp,
                    color = color,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
