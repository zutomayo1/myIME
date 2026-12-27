/*
 * 底部导航栏 · 库外补充款式（交互型）
 *
 * 17 扇形展开（fan）—— 平时是底座胶囊里的一颗圆钮；点开四个入口沿弧线弹出，选中后收拢。
 *                       按住拖动时扇面随手指展开，指到的扇区实时高亮，松手选中。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.roundToInt
import kotlin.math.sin

private const val FAN_FAB_X = 0f
private const val FAN_FAB_Y = 96f
private const val FAN_REACH = 182f
private const val FAN_ARC_DEG = 64f

@Composable
internal fun FanNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    val n = items.size.coerceAtLeast(1)
    val sel = selected.coerceIn(0, n - 1)
    var open by remember { mutableStateOf(false) }
    var pressing by remember { mutableStateOf(false) }
    var moved by remember { mutableStateOf(false) }
    var downX by remember { mutableStateOf(0f) }
    var downY by remember { mutableStateOf(0f) }
    var hover by remember { mutableStateOf(-1) }
    val expand = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) {
        scope.launch { expand.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 320f)) }
    }

    fun fanPos(j: Int, t: Float): Offset {
        val ang = (-FAN_ARC_DEG + 2f * FAN_ARC_DEG * j / (n - 1).coerceAtLeast(1)) * PI.toFloat() / 180f
        val r = FAN_REACH * t
        return Offset(FAN_FAB_X + sin(ang) * r, FAN_FAB_Y - cos(ang) * r)
    }

    /** 指针对应的扇区：按相对圆钮的方向角取最近的一格；太靠近圆钮或超出弧线范围返回 -1。 */
    fun sectorAt(x: Float, y: Float): Int {
        val dx = x - FAN_FAB_X
        val dy = FAN_FAB_Y - y
        val d = hypot(dx, dy)
        if (d < 34f || d > FAN_REACH * 1.32f) return -1
        val deg = atan2(dx, dy) * 180f / PI.toFloat()
        if (abs(deg) > FAN_ARC_DEG + 16f) return -1
        val t = ((deg + FAN_ARC_DEG) / (2f * FAN_ARC_DEG)).coerceIn(0f, 1f)
        return (t * (n - 1)).roundToInt().coerceIn(0, n - 1)
    }

    fun select(j: Int) {
        if (j != sel) onSelect(j)
        open = false
        hover = -1
    }

    XiaxiaNavScaffold(
        designWidth = 410f,
        designHeight = 252f,
        yOffset = 32f,
        halfSpan = 1f,
        items = items,
        selected = sel,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        onCanvasGesture = { phase, x, y ->
            when (phase) {
                0 -> {
                    pressing = true
                    moved = false
                    downX = x
                    downY = y
                    if (open) hover = sectorAt(x, y)
                }
                1 -> {
                    if (pressing) {
                        if (abs(x - downX) > 9f || abs(y - downY) > 9f) moved = true
                        if (moved) {
                            if (!open) open = true
                            hover = sectorAt(x, y)
                        }
                    }
                }
                else -> {
                    if (pressing) {
                        pressing = false
                        if (moved) {
                            val h = sectorAt(x, y)
                            if (h >= 0) select(h) else { open = false; hover = -1 }
                        } else if (!open) {
                            if (hypot(x - FAN_FAB_X, y - FAN_FAB_Y) < 96f) open = true
                        } else {
                            val h = sectorAt(x, y)
                            if (h >= 0) select(h) else { open = false; hover = -1 }
                        }
                    }
                }
            }
        },
    ) { _, u, painters, _ ->
        val t = expand.value
        val plate = if (dark) Color(0xFF1B1E24) else Color(0xFFF1F4F9)
        val plateEdge = if (dark) Color(0xFF2E323A) else Color(0xFFDBE1EB)
        val fabBg = if (dark) Color(0xFFE8ECF5) else Color(0xFF243049)
        val fabInk = if (dark) Color(0xFF1B2230) else Color.White
        val itemBg = if (dark) Color(0xFF2A2E36) else Color.White
        val itemEdge = if (dark) Color(0xFF3A3F4A) else Color(0xFFD5DCE8)
        val ink = if (dark) Color(0xFFE8ECF5) else Color(0xFF243049)
        val idle = if (dark) Color(0xFF9AA1AE) else Color(0xFF6E7686)
        val k = t.coerceIn(0f, 1f)

        drawRoundRect(plate, Offset(-280f, FAN_FAB_Y - 56f), Size(560f, 112f), CornerRadius(56f))
        drawRoundRect(plateEdge, Offset(-280f, FAN_FAB_Y - 56f), Size(560f, 112f), CornerRadius(56f), style = Stroke(2f))

        if (t > 0.02f) {
            for (j in 0 until n) {
                val p = fanPos(j, t)
                val isSel = j == sel
                val isHot = open && j == hover
                val r = 46f * (0.5f + 0.5f * k) * (if (isHot) 1.16f else 1f)
                drawCircle(itemBg.copy(alpha = k), r, p)
                val edgeColor = if (isHot) ink else if (isSel) ink else itemEdge
                drawCircle(
                    color = edgeColor.copy(alpha = k),
                    radius = r,
                    center = p,
                    style = Stroke(if (isHot) 5f else if (isSel) 3.5f else 2f),
                )
                drawNavIcon(
                    painter = painters[j],
                    cx = p.x,
                    cy = p.y,
                    sizeDesign = (if (isHot) 58f else 50f),
                    color = if (isSel || isHot) ink else idle,
                    u = u,
                    alpha = k,
                )
            }
        }

        val press = if (pressing && !open) 0.94f else 1f
        drawCircle(fabBg.copy(alpha = 0.14f), 64f * press, Offset(FAN_FAB_X, FAN_FAB_Y + 5f))
        drawCircle(fabBg, 58f * press, Offset(FAN_FAB_X, FAN_FAB_Y))
        drawNavIcon(painters[sel], FAN_FAB_X, FAN_FAB_Y, 56f * press, fabInk, u)
    }
}
