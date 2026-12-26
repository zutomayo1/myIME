/*
 * 底部导航栏 · 库外补充款式（交互型）
 *
 * 17 扇形展开（fan）   —— 平时只有一个圆钮，点开四个入口沿弧线弹出，选中后收拢。
 * 18 叠卡（deck）      —— 四张卡片叠成一摞，点哪张哪张抽到最前。
 * 19 上拉抽屉（drawer）—— 底部小把手，点开抽屉上滑出四格，选完收回、把手显示当前项。
 *
 * 三款都在画布上直接点按（脚手架 onCanvasTap），不走默认的四等分点击层。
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

// ───────────────────────────── 17 扇形展开 ─────────────────────────────

private const val FAN_FAB_X = 0f
private const val FAN_FAB_Y = 96f
private const val FAN_REACH = 182f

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
    val expand = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) {
        scope.launch { expand.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.62f, stiffness = 320f)) }
    }
    fun fanPos(j: Int, t: Float): Offset {
        val ang = (-64f + 128f * j / (n - 1).coerceAtLeast(1)) * PI.toFloat() / 180f
        val r = FAN_REACH * t
        return Offset(FAN_FAB_X + sin(ang) * r, FAN_FAB_Y - cos(ang) * r)
    }
    XiaxiaNavScaffold(
        designWidth = 560f,
        designHeight = 340f,
        yOffset = 40f,
        halfSpan = 1f,
        items = items,
        selected = sel,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        caption = true,
        onCanvasTap = { x, y ->
            if (!open) {
                if (hypot(x - FAN_FAB_X, y - FAN_FAB_Y) < 92f) {
                    open = true
                    true
                } else false
            } else {
                var hit = -1
                for (j in 0 until n) {
                    val p = fanPos(j, expand.value.coerceAtLeast(0.35f))
                    if (hypot(x - p.x, y - p.y) < 52f) { hit = j; break }
                }
                if (hit >= 0) onSelect(hit)
                open = false
                true
            }
        },
    ) { _, u, painters, _ ->
        val t = expand.value
        val plate = if (dark) Color(0xFF1D2026) else Color(0xFFF4F2EE)
        val plateEdge = if (dark) Color(0xFF2E323A) else Color(0xFFE3E0D8)
        val fabBg = if (dark) Color(0xFFE8ECF5) else Color(0xFF243049)
        val fabInk = if (dark) Color(0xFF1B2230) else Color.White
        val itemBg = if (dark) Color(0xFF2A2E36) else Color.White
        val itemEdge = if (dark) Color(0xFF3A3F4A) else Color(0xFFDDDAD2)
        val ink = if (dark) Color(0xFFE8ECF5) else Color(0xFF243049)
        val idle = if (dark) Color(0xFF9AA1AE) else Color(0xFF6E7686)

        drawRoundRect(plate, Offset(-280f, FAN_FAB_Y - 56f), Size(560f, 112f), CornerRadius(56f))
        drawRoundRect(plateEdge, Offset(-280f, FAN_FAB_Y - 56f), Size(560f, 112f), CornerRadius(56f), style = Stroke(2f))

        if (t > 0.02f) {
            for (j in 0 until n) {
                val p = fanPos(j, t)
                val isSel = j == sel
                val r = 46f * (0.5f + 0.5f * t.coerceIn(0f, 1f))
                drawCircle(itemBg.copy(alpha = t.coerceIn(0f, 1f)), r, p)
                drawCircle((if (isSel) ink else itemEdge).copy(alpha = t.coerceIn(0f, 1f)), r, p, style = Stroke(if (isSel) 3.5f else 2f))
                drawNavIcon(painters[j], p.x, p.y, 50f, if (isSel) ink else idle, u, alpha = t.coerceIn(0f, 1f))
            }
        }

        drawCircle(fabBg.copy(alpha = 0.14f), 62f, Offset(FAN_FAB_X, FAN_FAB_Y + 5f))
        drawCircle(fabBg, 56f, Offset(FAN_FAB_X, FAN_FAB_Y))
        drawNavIcon(painters[sel], FAN_FAB_X, FAN_FAB_Y, 54f, fabInk, u)
    }
}

// ───────────────────────────── 18 叠卡 ─────────────────────────────

private const val DK_CARD_W = 290f
private const val DK_CARD_H = 122f
private const val DK_FRONT_CY = 46f
private const val DK_STEP = 26f

private fun deckDepth(j: Int, pos: Float, n: Int): Float = ((j - pos) % n + n) % n

@Composable
internal fun DeckNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    val n = items.size.coerceAtLeast(1)
    val sel = selected.coerceIn(0, n - 1)
    XiaxiaNavScaffold(
        designWidth = 520f,
        designHeight = 340f,
        yOffset = 20f,
        halfSpan = 1f,
        items = items,
        selected = sel,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        onCanvasTap = { x, y ->
            var hit = -1
            for (d in 0 until n) {
                val s = 1f - 0.06f * d
                val cy = DK_FRONT_CY - DK_STEP * d
                val hh = DK_CARD_H * s / 2f
                val hw = DK_CARD_W * s / 2f
                if (abs(x) <= hw && y >= cy - hh && y <= cy + hh) {
                    hit = (sel + d) % n
                    break
                }
            }
            if (hit >= 0) onSelect(hit)
            hit >= 0
        },
    ) { motion, u, painters, measurer ->
        val p = motion.pos()
        val order = (0 until n).sortedByDescending { deckDepth(it, p, n) }
        val frontFill = if (dark) Color(0xFF2C3850) else Color(0xFFE9EEF9)
        val frontEdge = if (dark) Color(0xFF3D4C6B) else Color(0xFFB9C6E2)
        val frontInk = if (dark) Color.White else Color(0xFF1D2A44)
        val backFill = if (dark) Color(0xFF22252B) else Color.White
        val backEdge = if (dark) Color(0xFF2E323A) else Color(0xFFE0DDD5)
        val backInk = if (dark) Color(0xFF8E96A6) else Color(0xFF8A909C)

        for (j in order) {
            val d = deckDepth(j, p, n)
            val s = 1f - 0.06f * d
            val cy = DK_FRONT_CY - DK_STEP * d
            val w = DK_CARD_W * s
            val h = DK_CARD_H * s
            val front = d < 0.5f
            val fill = if (front) frontFill else backFill
            val edge = if (front) frontEdge else backEdge
            val ink = if (front) frontInk else backInk
            val angle = (if (d.toInt() % 2 == 1) 1f else -1f) * d * 2.4f
            rotate(angle, pivot = Offset(0f, cy)) {
                drawRoundRect(fill, Offset(-w / 2f, cy - h / 2f), Size(w, h), CornerRadius(22f * s))
                drawRoundRect(edge, Offset(-w / 2f, cy - h / 2f), Size(w, h), CornerRadius(22f * s), style = Stroke(if (front) 2.5f else 2f))
                drawNavIcon(painters[j], -w * 0.24f, cy, 52f * s, ink, u)
                drawNavText(
                    measurer = measurer,
                    text = items[j].label,
                    x = -w * 0.06f,
                    y = cy,
                    fontDesign = 44f * s,
                    color = ink,
                    u = u,
                    density = this,
                    weight = if (front) FontWeight.SemiBold else FontWeight.Medium,
                    center = false,
                )
            }
        }
    }
}

// ───────────────────────────── 19 上拉抽屉 ─────────────────────────────

private const val DR_TAB_TOP = 56f
private const val DR_TAB_W = 340f
private const val DR_TAB_H = 88f
private const val DR_PANEL_CY = -34f
private const val DR_PANEL_W = 600f
private const val DR_PANEL_H = 140f
private const val DR_ITEM_GAP = 138f

@Composable
internal fun DrawerNavDock(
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
    val reveal = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(open) {
        scope.launch { reveal.animateTo(if (open) 1f else 0f, spring(dampingRatio = 0.74f, stiffness = 320f)) }
    }
    XiaxiaNavScaffold(
        designWidth = 640f,
        designHeight = 320f,
        yOffset = 16f,
        halfSpan = 1f,
        items = items,
        selected = sel,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        onCanvasTap = { x, y ->
            if (!open) {
                val inTab = abs(x) <= DR_TAB_W / 2f && y >= DR_TAB_TOP && y <= DR_TAB_TOP + DR_TAB_H
                if (inTab) { open = true; true } else false
            } else {
                var hit = -1
                for (j in 0 until n) {
                    val ix = (j - (n - 1) / 2f) * DR_ITEM_GAP
                    if (abs(x - ix) <= 62f && y >= DR_PANEL_CY - DR_PANEL_H / 2f && y <= DR_PANEL_CY + DR_PANEL_H / 2f) {
                        hit = j
                        break
                    }
                }
                if (hit >= 0) onSelect(hit)
                open = false
                true
            }
        },
    ) { _, u, painters, measurer ->
        val t = reveal.value.coerceIn(0f, 1f)
        val card = if (dark) Color(0xFF1D2026) else Color(0xFFF4F2EE)
        val edge = if (dark) Color(0xFF2E323A) else Color(0xFFE3E0D8)
        val ink = if (dark) Color(0xFFE8ECF5) else Color(0xFF243049)
        val idle = if (dark) Color(0xFF9AA1AE) else Color(0xFF6E7686)
        val tabBg = if (dark) Color(0xFFE8ECF5) else Color(0xFF243049)
        val tabInk = if (dark) Color(0xFF1B2230) else Color.White

        // 抽屉面板：从下方滑出
        if (t > 0.02f) {
            val py = DR_PANEL_CY + (1f - t) * 96f
            drawRoundRect(card.copy(alpha = t), Offset(-DR_PANEL_W / 2f, py - DR_PANEL_H / 2f), Size(DR_PANEL_W, DR_PANEL_H), CornerRadius(34f))
            drawRoundRect(edge.copy(alpha = t), Offset(-DR_PANEL_W / 2f, py - DR_PANEL_H / 2f), Size(DR_PANEL_W, DR_PANEL_H), CornerRadius(34f), style = Stroke(2f))
            for (j in 0 until n) {
                val ix = (j - (n - 1) / 2f) * DR_ITEM_GAP
                val c = if (j == sel) ink else idle
                drawNavIcon(painters[j], ix, py - 24f, 50f, c, u, alpha = t)
                drawNavText(
                    measurer = measurer,
                    text = items[j].label,
                    x = ix,
                    y = py + 30f,
                    fontDesign = 40f,
                    color = c,
                    u = u,
                    density = this,
                    weight = if (j == sel) FontWeight.SemiBold else FontWeight.Medium,
                    alpha = t,
                )
            }
        }

        // 把手：图标 + 当前名字 + 箭头
        drawRoundRect(tabBg.copy(alpha = 0.12f), Offset(-DR_TAB_W / 2f, DR_TAB_TOP + 5f), Size(DR_TAB_W, DR_TAB_H), CornerRadius(DR_TAB_H / 2f))
        drawRoundRect(tabBg, Offset(-DR_TAB_W / 2f, DR_TAB_TOP), Size(DR_TAB_W, DR_TAB_H), CornerRadius(DR_TAB_H / 2f))
        val cy = DR_TAB_TOP + DR_TAB_H / 2f
        drawNavIcon(painters[sel], -104f, cy, 46f, tabInk, u)
        drawNavText(
            measurer = measurer,
            text = items[sel].label,
            x = -66f,
            y = cy,
            fontDesign = 44f,
            color = tabInk,
            u = u,
            density = this,
            weight = FontWeight.SemiBold,
            center = false,
        )
        // 箭头：收着朝上，展开朝下
        val dir = (1f - 2f * t) * 7f
        val path = Path().apply {
            moveTo(116f, cy + dir)
            lineTo(128f, cy - dir)
            lineTo(140f, cy + dir)
        }
        drawPath(path, tabInk, style = Stroke(width = 3.6f, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
