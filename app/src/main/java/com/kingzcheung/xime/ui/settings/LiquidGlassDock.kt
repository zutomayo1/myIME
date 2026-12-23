package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyle
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens

data class DockTabItem(val label: String, val icon: ImageVector)

/**
 * 设置中心底部导航栏入口：读取当前风格并交给 [SettingsStyle.Dock] 绘制，
 * 具体材质（Backdrop 玻璃 / Miuix / Material / iOS）由风格实现提供。
 * 保留路由行为、测试标签与无障碍语义。
 */
@Composable
internal fun LiquidGlassDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val safeSelected = selected.coerceIn(0, items.lastIndex)
    LocalSettingsStyle.current.Dock(
        selected = safeSelected,
        onSelect = onSelect,
        items = items,
        bottomInset = bottomInset,
        modifier = modifier,
    )
}

/** Backdrop 液态玻璃底栏（bar 62dp、左右 21dp、最大 360dp、图标 + 文字）。 */
@Composable
internal fun GlassDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val bottomMargin = maxOf(21.dp, bottomInset)
    val shape = RoundedCornerShape(31.dp)
    Box(
        modifier = modifier.fillMaxWidth().padding(start = 21.dp, end = 21.dp, bottom = bottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(62.dp)
                .backdropGlass(
                    fill = tokens.nav,
                    dark = tokens.dark,
                    kind = BackdropGlassKind.Capsule,
                    corner = 31.dp,
                    floating = true,
                    tintAlphaBoost = 1.08f,
                )
                .clip(shape)
                .padding(4.dp)
                .testTag("settings-dock"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val on = index == selected
                val color = if (on) tokens.primary else tokens.onSurfaceVariant
                val pill by animateColorAsState(
                    targetValue = if (on) tokens.primary.copy(alpha = if (tokens.dark) 0.24f else 0.12f) else Color.Transparent,
                    label = "backdrop-dock-selected",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(27.dp))
                        .background(pill)
                        .selectable(selected = on, onClick = { onSelect(index) }, role = Role.Tab),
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
}

/** Miuix 独立白色悬浮胶囊底栏：选中项带浅色胶囊背景，无玻璃重材质。 */
@Composable
internal fun MiuixDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val bottomMargin = maxOf(21.dp, bottomInset)
    val shape = RoundedCornerShape(31.dp)
    Box(
        modifier = modifier.fillMaxWidth().padding(start = 21.dp, end = 21.dp, bottom = bottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(62.dp)
                .shadow(
                    elevation = 6.dp,
                    shape = shape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = if (tokens.dark) 0.36f else 0.07f),
                    spotColor = Color.Black.copy(alpha = if (tokens.dark) 0.46f else 0.11f),
                )
                .clip(shape)
                .background(tokens.nav)
                .padding(4.dp)
                .testTag("settings-dock"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val on = index == selected
                val color = if (on) tokens.primary else tokens.onSurface
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(27.dp))
                        .background(if (on) tokens.secondaryContainer else Color.Transparent)
                        .selectable(selected = on, onClick = { onSelect(index) }, role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(1.dp))
                    Text(
                        item.label,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        color = color,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** iOS 简约底部导航栏：全宽半透明条 + 顶部细线，选中项用系统蓝，不画选中胶囊。 */
@Composable
internal fun IosDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    Column(modifier.fillMaxWidth()) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(0.5.dp)
                .background(tokens.outlineVariant.copy(alpha = 0.7f))
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(tokens.nav.copy(alpha = 0.97f))
                .padding(bottom = bottomInset)
                .height(54.dp)
                .testTag("settings-dock"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            items.forEachIndexed { index, item ->
                val on = index == selected
                val color = if (on) tokens.primary else tokens.onSurfaceVariant
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(12.dp))
                        .selectable(selected = on, onClick = { onSelect(index) }, role = Role.Tab),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.height(2.dp))
                    Text(
                        item.label,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = color,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/** Material 底部导航栏：全宽表面容器，选中图标位于浅色胶囊指示器内。 */
@Composable
internal fun MaterialDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .background(tokens.nav)
            .padding(bottom = bottomInset)
            .height(80.dp)
            .padding(horizontal = 8.dp)
            .testTag("settings-dock"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items.forEachIndexed { index, item ->
            val on = index == selected
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .selectable(selected = on, onClick = { onSelect(index) }, role = Role.Tab),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 64.dp, height = 32.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(if (on) tokens.secondaryContainer else Color.Transparent),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        item.icon,
                        contentDescription = null,
                        tint = if (on) tokens.onSecondaryContainer else tokens.onSurfaceVariant,
                        modifier = Modifier.size(24.dp),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    item.label,
                    fontSize = 12.sp,
                    lineHeight = 16.sp,
                    color = if (on) tokens.onSurface else tokens.onSurfaceVariant,
                    fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                )
            }
        }
    }
}
