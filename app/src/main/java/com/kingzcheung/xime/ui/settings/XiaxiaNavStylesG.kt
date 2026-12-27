/*
 * 底部导航栏 · 库外补充款式（交互型）
 *
 * 20 磁吸珠（bead）—— 入口下方是一条轨道，轨道上有一颗珠子。
 *   拖动时珠子跟手滑行，靠近槽位会被吸住一下；松手按弹簧弹进最近的槽并荡一下；
 *   珠子在哪，哪个入口的名字和图标就亮起来，底下的高亮块也跟着珠子滑。
 *
 * 几何全部使用设计单位，脚手架负责缩放与居中；手势走脚手架的自定义通道（设计坐标）。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

private const val BD_STEP = 278f
private const val BD_HALF_SPAN = BD_STEP * 1.5f
private const val BD_DESIGN_W = 1100f
private const val BD_DESIGN_H = 250f
private const val BD_PLATE_H = 244f
private const val BD_ICON_Y = -22f
private const val BD_LABEL_Y = 6f
private const val BD_TRACK_Y = 70f
private const val BD_TRACK_H = 14f
private const val BD_BEAD_R = 23f

@Composable
internal fun BeadNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    val n = items.size.coerceAtLeast(1)
    val sel = selected.coerceIn(0, n - 1)
    val scope = rememberCoroutineScope()

    // 珠子位置用槽位坐标表示：整数=停在某个槽里，小数=在轨道上滑。
    var bead by remember { mutableStateOf(sel.toFloat()) }
    var pressing by remember { mutableStateOf(false) }
    var pressX by remember { mutableStateOf(0f) }
    var startBead by remember { mutableStateOf(0f) }
    var moved by remember { mutableStateOf(false) }
    var springJob by remember { mutableStateOf<Job?>(null) }
    val pulse = remember { Animatable(0f) }
    var pulseIndex by remember { mutableStateOf(sel) }

    fun slotOf(x: Float): Float = (x / BD_STEP + (n - 1) / 2f).coerceIn(0f, (n - 1).toFloat())

    fun nearest(p: Float): Int = p.roundToInt().coerceIn(0, n - 1)

    /** 磁吸：越靠近槽位被拉得越紧，最远拉回半格的 45%，手指放开后仍会弹回整数槽。 */
    fun magnetic(p: Float): Float {
        val q = p.coerceIn(0f, (n - 1).toFloat())
        val k = q.roundToInt().coerceIn(0, n - 1)
        val d = q - k
        return q - d * 0.45f * exp(-(d * d) / 0.10f)
    }

    suspend fun springTo(target: Float) {
        var pos = bead
        var vel = 0f
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.032f)
            last = now
            // 欠阻尼弹簧：到槽后会越过一点再荡回来，手感就是被磁铁吸住。
            val acc = (target - pos) * 520f - vel * 24f
            vel += acc * dt
            pos += vel * dt
            bead = pos.coerceIn(0f, (n - 1).toFloat())
            if (abs(target - pos) < 0.0015f && abs(vel) < 0.02f) {
                bead = target
                break
            }
        }
    }

    fun glideTo(target: Int, fireSelect: Boolean) {
        if (fireSelect && target != sel) onSelect(target)
        springJob?.cancel()
        springJob = scope.launch {
            springTo(target.toFloat())
            pulseIndex = target
            pulse.snapTo(0f)
            pulse.animateTo(1f, tween(520))
        }
    }

    // 外部改选中（例如设置页重新进入）时，让珠子滑过去。
    LaunchedEffect(sel, n) {
        if (!pressing && abs(bead - sel) > 0.02f) glideTo(sel, fireSelect = false)
    }

    XiaxiaNavScaffold(
        designWidth = BD_DESIGN_W,
        designHeight = BD_DESIGN_H,
        yOffset = 8f,
        halfSpan = BD_HALF_SPAN,
        items = items,
        selected = sel,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        onCanvasGesture = { phase, x, _ ->
            when (phase) {
                0 -> {
                    springJob?.cancel()
                    pressing = true
                    moved = false
                    pressX = x
                    startBead = bead
                }
                1 -> {
                    if (abs(x - pressX) > 6f) moved = true
                    if (moved) bead = magnetic(startBead + (x - pressX) / BD_STEP)
                }
                else -> {
                    if (pressing) {
                        pressing = false
                        val target = if (moved) nearest(bead) else nearest(slotOf(x))
                        glideTo(target, fireSelect = true)
                    }
                }
            }
        },
    ) { _, u, painters, measurer ->
        val plate = if (dark) Color(0xFF1A1C21) else Color(0xFFF1F4F9)
        val plateEdge = if (dark) Color(0xFF2C3038) else Color(0xFFDBE1EB)
        val track = if (dark) Color(0xFF2A2E36) else Color(0xFFDEE3EC)
        val socket = if (dark) Color(0xFF3D434F) else Color(0xFFC4CBD8)
        val accent = if (dark) Color(0xFF7FA6F8) else Color(0xFF2F5FD0)
        val idle = if (dark) Color(0xFF8E96A6) else Color(0xFF7C8493)
        val p = bead
        val mid = (n - 1) / 2f

        // 底板
        val plateLeft = -BD_DESIGN_W / 2f + 20f
        val plateTop = -BD_PLATE_H / 2f
        drawRoundRect(
            color = plate,
            topLeft = Offset(plateLeft, plateTop),
            size = Size(BD_DESIGN_W - 40f, BD_PLATE_H),
            cornerRadius = CornerRadius(44f),
        )
        drawRoundRect(
            color = plateEdge,
            topLeft = Offset(plateLeft, plateTop),
            size = Size(BD_DESIGN_W - 40f, BD_PLATE_H),
            cornerRadius = CornerRadius(44f),
            style = Stroke(width = 2f),
        )

        // 跟着珠子滑的高亮块
        val hiX = (p - mid) * BD_STEP
        drawRoundRect(
            color = accent.copy(alpha = if (dark) 0.16f else 0.11f),
            topLeft = Offset(hiX - 108f, -86f),
            size = Size(216f, 126f),
            cornerRadius = CornerRadius(38f),
        )

        // 轨道
        val trackHalf = BD_HALF_SPAN + 64f
        drawRoundRect(
            color = track,
            topLeft = Offset(-trackHalf, BD_TRACK_Y - BD_TRACK_H / 2f),
            size = Size(trackHalf * 2f, BD_TRACK_H),
            cornerRadius = CornerRadius(BD_TRACK_H / 2f),
        )

        // 槽位 + 图标 + 名字
        for (j in 0 until n) {
            val cx = (j - mid) * BD_STEP
            val w = 1f - xsat(abs(p - j) / 0.85f)
            val near = xhot(p, j.toFloat(), 0.6f)
            // 槽座：珠子靠得越近，槽口越亮
            drawCircle(
                color = xBlendColors(socket, accent, near),
                radius = 14f + 1f * near,
                center = Offset(cx, BD_TRACK_Y),
            )
            if (near > 0.02f) {
                drawCircle(
                    color = accent.copy(alpha = 0.5f * near),
                    radius = 14f + 10f * near,
                    center = Offset(cx, BD_TRACK_Y),
                    style = Stroke(width = 2.5f),
                )
            }
            val inkColor = xBlendColors(idle, accent, w)
            drawNavIcon(
                painter = painters[j],
                cx = cx,
                cy = BD_ICON_Y,
                sizeDesign = 70f + 8f * w,
                color = inkColor,
                u = u,
                scaleXY = 1f + 0.07f * w,
            )
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = cx,
                y = BD_LABEL_Y,
                fontDesign = 38f,
                color = inkColor,
                u = u,
                density = this,
                weight = if (w > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
            )
        }

        // 落槽余波
        val pv = pulse.value
        if (pv > 0f && pv < 1f) {
            val px = (pulseIndex - mid) * BD_STEP
            drawCircle(
                color = accent.copy(alpha = 0.5f * (1f - pv)),
                radius = 24f + 46f * pv,
                center = Offset(px, BD_TRACK_Y),
                style = Stroke(width = 3.5f - 2f * pv),
            )
        }

        // 珠子：底座 + 珠体 + 高光，按下时略微涨大
        val bx = (p - mid) * BD_STEP
        val br = BD_BEAD_R + if (pressing) 2.5f else 0f
        drawCircle(
            color = accent.copy(alpha = 0.18f),
            radius = br + 15f,
            center = Offset(bx, BD_TRACK_Y),
        )
        drawCircle(
            color = accent,
            radius = br,
            center = Offset(bx, BD_TRACK_Y),
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.5f),
            radius = br * 0.32f,
            center = Offset(bx - br * 0.32f, BD_TRACK_Y - br * 0.34f),
        )
    }
}
