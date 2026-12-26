/*
 * 底部导航栏 · 夏夏的 AI 灵感开源动效库（xiaxia-motion/xiaxia-motion-library，MIT）
 *
 * 将 37-bottom-nav 的 10 款原生移植为 Compose：保留各款标志性的外形、统计色和动作逻辑
 * （伸缩标签 / 浮岛让位 / 弹线落点 / 磨砂透镜 / 翻面选中 / 环轨居中 / 抽屉书签 / 聚光追踪 / 双岛开合 / 墨滴相连），
 * 从原演示的 5 个入口适配到本应用「输入 / 外观 / 智能 / 系统」4 个入口。
 * 动效在 Canvas / graphicsLayer 绘制阶段读取 Animatable；文字图标仍走 Compose 可点击、读屏与主题。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
internal fun XiaxiaNavDock(
    styleId: String,
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    when (styleId) {
        "label" -> LabelNavDock(selected, onSelect, items, bottomInset, modifier, tokens.dark)
        "island" -> IslandNavDock(selected, onSelect, items, bottomInset, modifier)
        "spring" -> SpringNavDock(selected, onSelect, items, bottomInset, modifier)
        "lens" -> LensNavDock(selected, onSelect, items, bottomInset, modifier)
        "flip" -> FlipNavDock(selected, onSelect, items, bottomInset, modifier)
        "orbit" -> OrbitNavDock(selected, onSelect, items, bottomInset, modifier)
        "bookmark" -> BookmarkNavDock(selected, onSelect, items, bottomInset, modifier)
        "spotlight" -> SpotlightNavDock(selected, onSelect, items, bottomInset, modifier)
        "split" -> SplitNavDock(selected, onSelect, items, bottomInset, modifier)
        "ink" -> InkNavDock(selected, onSelect, items, bottomInset, modifier)
    }
}

// ───────────────────────────── shared motion / gesture ─────────────────────────────

@androidx.compose.runtime.Stable
private class NavMotion(
    initial: Float,
    val scope: CoroutineScope,
) {
    val anim = Animatable(initial)
    var drag by mutableStateOf<Float?>(null)
    val value: Float get() = drag ?: anim.value
}

@Composable
private fun rememberNavMotion(
    selected: Int,
    count: Int,
    draggable: Boolean,
    onSelect: (Int) -> Unit,
    spec: androidx.compose.animation.core.AnimationSpec<Float> = spring(dampingRatio = 0.78f, stiffness = 380f),
): Pair<NavMotion, Modifier> {
    val scope = rememberCoroutineScope()
    val state = remember(count) { NavMotion(selected.toFloat(), scope) }
    val onChange by rememberUpdatedState(onSelect)
    LaunchedEffect(selected, count) {
        if (state.drag == null) state.anim.animateTo(selected.coerceIn(0, count - 1).toFloat(), spec)
    }
    val gesture = if (!draggable) Modifier else Modifier.pointerInput(count, spec) {
        awaitEachGesture {
            val down = awaitFirstDown(requireUnconsumed = false)
            var dragging = false
            var finished = false
            try {
                while (true) {
                    val event = awaitPointerEvent()
                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                    if (!change.pressed) {
                        if (dragging) {
                            val start = state.value.coerceIn(0f, (count - 1).toFloat())
                            val target = start.roundToInt().coerceIn(0, count - 1)
                            state.drag = null
                            state.scope.launch(start = CoroutineStart.UNDISPATCHED) { state.anim.snapTo(start) }
                            state.scope.launch { state.anim.animateTo(target.toFloat(), spec) }
                            onChange(target)
                            finished = true
                            change.consume()
                        }
                        dragging = false
                        break
                    }
                    if (!dragging && abs(change.position.x - down.position.x) > viewConfiguration.touchSlop) {
                        dragging = true
                    }
                    if (dragging) {
                        val width = size.width.coerceAtLeast(1).toFloat()
                        state.drag = (change.position.x / width * count - 0.5f).coerceIn(0f, count - 1f)
                        change.consume()
                    }
                }
            } finally {
                if (dragging && !finished && state.drag != null) {
                    val start = state.value
                    state.drag = null
                    state.scope.launch(start = CoroutineStart.UNDISPATCHED) { state.anim.snapTo(start) }
                    state.scope.launch {
                        state.anim.animateTo(start.roundToInt().coerceIn(0, count - 1).toFloat(), spec)
                    }
                }
            }
        }
    }
    return state to gesture
}

@Composable
private fun DockFrame(
    height: Dp,
    bottomInset: Dp,
    modifier: Modifier,
    tag: String,
    content: @Composable BoxScope.() -> Unit,
) {
    Box(
        modifier = modifier.fillMaxWidth().padding(
            start = 16.dp,
            end = 16.dp,
            bottom = maxOf(bottomInset, 10.dp),
        ).height(height),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().fillMaxHeight().testTag("xiaxia-dock:$tag"),
            content = content,
        )
    }
}

private fun DrawScope.tabCenter(index: Int, count: Int, width: Float = size.width) =
    width * (index + 0.5f) / count

@Composable
private fun NavLabel(
    text: String,
    color: Color,
    selected: Boolean,
    modifier: Modifier = Modifier,
    fontSize: Int = 11,
) {
    Text(
        text = text,
        modifier = modifier,
        color = color,
        fontSize = fontSize.sp,
        lineHeight = (fontSize + 2).sp,
        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
        maxLines = 1,
        textAlign = TextAlign.Center,
    )
}

private fun Modifier.tabSelectable(selected: Boolean, index: Int, onSelect: (Int) -> Unit): Modifier =
    this.selectable(
        selected = selected,
        onClick = { onSelect(index) },
        role = Role.Tab,
    )

// ───────────────────────────── 01 伸缩标签 ─────────────────────────────

@Composable
private fun LabelNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier, dark: Boolean,
) {
    val n = items.size
    val motion = rememberNavMotion(selected, n, false, onSelect, spring(0.76f, 380f)).first
    val active = motion.value.roundToInt().coerceIn(0, n - 1)
    val baseA = if (dark) Color(0xFF24262C) else Color(0xFFFBFAF8)
    val baseB = if (dark) Color(0xFF17181D) else Color(0xFFF0EEEB)
    val idle = if (dark) Color(0xFFA8ACB8) else Color(0xFF525866)
    DockFrame(70.dp, bottomInset, modifier, "label") {
        Box(
            Modifier.fillMaxSize()
                .shadow(14.dp, RoundedCornerShape(32.dp), false, ambientColor = Color.Black.copy(0.12f), spotColor = Color.Black.copy(0.16f))
                .graphicsLayer { scaleX = 1f + 0.012f * motionDragPulse(motion); scaleY = scaleX }
                .drawBehind {
                    val r = CornerRadius(size.height * 0.5f)
                    drawRoundRect(Brush.verticalGradient(listOf(baseA, baseB)), cornerRadius = r)
                    drawRoundRect(Color.White.copy(alpha = if (dark) 0.12f else 0.76f), cornerRadius = r, style = Stroke(0.8.dp.toPx()))
                    val slot = size.width / n
                    val cx = (motion.value + 0.5f).coerceIn(0.5f, n - 0.5f) * slot
                    val w = slot * 1.08f
                    // 选中黑色标签展开，宽度随弹簧微呼吸；内部白色文字由下方 Row 提供。
                    drawRoundRect(Color.Black.copy(alpha = 0.16f), Offset(cx - w / 2f + 2.dp.toPx(), 9.dp.toPx()), Size(w, size.height - 12.dp.toPx()), CornerRadius(30.dp.toPx()))
                    drawRoundRect(
                        Brush.verticalGradient(listOf(Color(0xFF34373F), Color(0xFF14161B)), startY = 0f, endY = size.height),
                        Offset(cx - w / 2f, 5.dp.toPx()), Size(w, size.height - 10.dp.toPx()), CornerRadius(30.dp.toPx())
                    )
                    drawRoundRect(Color.White.copy(alpha = 0.15f), Offset(cx - w / 2f + 8.dp.toPx(), 6.3.dp.toPx()), Size(w - 16.dp.toPx(), 0.8.dp.toPx()), CornerRadius(1f))
                },
        ) {
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == active
                    Box(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(i == selected, i, onSelect),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (on) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                Icon(item.icon, null, tint = Color.White, modifier = Modifier.size(18.dp))
                                NavLabel(item.label, Color.White, true, fontSize = 11)
                            }
                        } else {
                            Icon(item.icon, null, tint = idle, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }
}

/** 真实手势中由 drag 状态提供轻压反馈；非拖动时 0。 */
private fun motionDragPulse(motion: NavMotion): Float = if (motion.drag != null) 1f else 0f

// ───────────────────────────── 02 浮岛让位 ─────────────────────────────

@Composable
private fun IslandNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val motion = rememberNavMotion(selected, n, false, onSelect, spring(0.72f, 320f)).first
    DockFrame(94.dp, bottomInset, modifier, "island") {
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 24.dp.toPx()
                val bottom = size.height - 4.dp.toPx()
                val r = CornerRadius(32.dp.toPx())
                val p = motion.value.coerceIn(0f, (n - 1).toFloat())
                val cx = tabCenterFloat(p, n)
                // 浮动圆下方的投影 + 底座凹口；底座本身仍是完整连续曲线胶囊。
                drawRoundRect(Color(0xFF030E0F).copy(alpha = 0.34f), Offset(0f, top + 5.dp.toPx()), Size(size.width, bottom - top), r)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF3A5956), Color(0xFF1A3335), Color(0xFF102426)), startY = top, endY = bottom),
                    Offset(0f, top), Size(size.width, bottom - top), r,
                )
                drawRoundRect(Color.White.copy(alpha = 0.32f), Offset(0f, top + 0.6.dp.toPx()), Size(size.width, bottom - top - 1.dp.toPx()), r, style = Stroke(0.9.dp.toPx()))
                // 凹槽：中心椭圆压暗 + 两肩柔光，让薄荷按钮看起来从底座里让出来。
                drawOval(Color(0xFF071C1D), Offset(cx - 34.dp.toPx(), top - 3.dp.toPx()), Size(68.dp.toPx(), 20.dp.toPx()))
                drawOval(Color(0xFF9EFFCF).copy(alpha = 0.09f), Offset(cx - 55.dp.toPx(), top - 4.dp.toPx()), Size(110.dp.toPx(), 32.dp.toPx()), style = Stroke(2.dp.toPx()))
                val cy = top + 7.dp.toPx()
                val orbR = 23.dp.toPx()
                drawCircle(Color(0xFF020B0B).copy(alpha = 0.44f), orbR + 4.dp.toPx(), Offset(cx, cy + 5.dp.toPx()))
                drawCircle(Color(0xFF6DFFBD).copy(alpha = 0.22f), orbR + 8.dp.toPx(), Offset(cx, cy))
                drawCircle(
                    Brush.linearGradient(listOf(Color(0xFFE2FFF1), Color(0xFF9EFFCF), Color(0xFF51C59E)), Offset(cx - orbR, cy - orbR), Offset(cx + orbR, cy + orbR)),
                    orbR, Offset(cx, cy),
                )
                drawCircle(Color(0xFFC1FEE6).copy(alpha = 0.9f), orbR, Offset(cx, cy), style = Stroke(1.2.dp.toPx()))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    Box(Modifier.weight(1f).fillMaxHeight().tabSelectable(on, i, onSelect)) {
                        if (on) {
                            Icon(
                                item.icon, null, tint = Color(0xFF0A342E),
                                modifier = Modifier.align(Alignment.Center).offset(y = (-15).dp).size(25.dp),
                            )
                        } else {
                            Icon(
                                item.icon, null, tint = Color(0xFFC4D5D1).copy(alpha = 0.86f),
                                modifier = Modifier.align(Alignment.Center).offset(y = 10.dp).size(22.dp),
                            )
                        }
                        NavLabel(
                            item.label,
                            if (on) Color(0xFF9EFFCF) else Color(0xFFC4D5D1).copy(alpha = 0.72f),
                            on,
                            Modifier.align(Alignment.BottomCenter).padding(bottom = 9.dp),
                            fontSize = 10,
                        )
                    }
                }
            }
        }
    }
}

private fun DrawScope.tabCenterFloat(p: Float, count: Int): Float =
    size.width * (p + 0.5f) / count

// ───────────────────────────── 03 弹线落点 ─────────────────────────────

@Composable
private fun SpringNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val (motion, drag) = rememberNavMotion(selected, n, true, onSelect, spring(0.66f, 340f))
    val verm = Color(0xFFED4A2E)
    DockFrame(84.dp, bottomInset, modifier, "spring") {
        Box(Modifier.fillMaxSize().then(drag)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 10.dp.toPx()
                val h = size.height - 16.dp.toPx()
                val r = CornerRadius(26.dp.toPx())
                drawRoundRect(Color(0xFF6B3B2A).copy(alpha = 0.16f), Offset(0f, top + 5.dp.toPx()), Size(size.width, h), r)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFFFFAF4), Color(0xFFFFF8F2), Color(0xFFF3E4DA)), startY = top, endY = top + h),
                    Offset(0f, top), Size(size.width, h), r,
                )
                drawRoundRect(Color.White.copy(alpha = 0.88f), Offset(0f, top + 0.5.dp.toPx()), Size(size.width, h - 1.dp.toPx()), r, style = Stroke(1.dp.toPx()))
                val p = motion.value.coerceIn(0f, (n - 1).toFloat())
                val cx = tabCenterFloat(p, n)
                val slot = size.width / n
                val travel = (p - selected.coerceIn(0, n - 1)).coerceIn(-1f, 1f)
                val lift = sin(PI.toFloat() * abs(travel)).coerceAtLeast(0f) * 9.dp.toPx()
                // 余震：拖动靠近整数吸附点时线轻微下压。
                val settle = exp(-((abs(p - p.roundToInt()) / 0.18f).pow(2))) * 1.8.dp.toPx()
                val cordY = 18.dp.toPx() - lift + settle
                fun cord(x: Float): Float {
                    val d = (x - cx) / (slot * 0.66f)
                    return cordY + 2.9.dp.toPx() * exp(-(d * d)) * (1f - lift / (11.dp.toPx()))
                }
                val samples = 64
                val path = Path()
                for (i in 0..samples) {
                    val x = size.width * i / samples
                    if (i == 0) path.moveTo(x, cord(x)) else path.lineTo(x, cord(x))
                }
                drawPath(path, Color(0xFFE2B7A9).copy(alpha = 0.9f), style = Stroke(2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawPath(
                    path,
                    Brush.horizontalGradient(listOf(Color(0x00ED4A2E), Color(0xFFED4A2E).copy(alpha = 0.66f), verm, Color(0x00ED4A2E)), startX = 0f, endX = size.width),
                    style = Stroke(1.35.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
                drawCircle(Color(0xFFE2B7A9), 3.dp.toPx(), Offset(8.dp.toPx(), cordY + 1.dp.toPx()))
                drawCircle(Color(0xFFE2B7A9), 3.dp.toPx(), Offset(size.width - 8.dp.toPx(), cordY + 1.dp.toPx()))
                val by = cord(cx) - 3.2.dp.toPx()
                drawCircle(Color(0xFF9E2D1A).copy(alpha = 0.25f), 7.dp.toPx(), Offset(cx + 1.dp.toPx(), by + 2.5.dp.toPx()))
                drawCircle(verm, 5.6.dp.toPx() + settle * 0.35f, Offset(cx, by))
                drawCircle(Color(0xFFFFE6DC).copy(alpha = 0.82f), 5.6.dp.toPx() + settle * 0.35f, Offset(cx, by), style = Stroke(1.dp.toPx()))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == selected
                    Column(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(on, i, onSelect)
                            .graphicsLayer { translationY = if (on) (-5).dp.toPx() else 0f }
                            .padding(top = 17.dp, bottom = 5.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(item.icon, null, tint = if (on) verm else Color(0xFF2F2A28), modifier = Modifier.size(if (on) 24.dp else 22.dp))
                        NavLabel(
                            item.label,
                            if (on) verm else Color(0xFF806A60).copy(alpha = 0.78f),
                            on, fontSize = 10,
                        )
                    }
                }
            }
        }
    }
}

// ───────────────────────────── 04 磨砂透镜 ─────────────────────────────

@Composable
private fun LensNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val (motion, drag) = rememberNavMotion(selected, n, true, onSelect, spring(0.80f, 430f))
    val active = motion.value.roundToInt().coerceIn(0, n - 1)
    DockFrame(84.dp, bottomInset, modifier, "lens") {
        Box(Modifier.fillMaxSize().then(drag)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 5.dp.toPx(); val bottom = size.height - 7.dp.toPx()
                val r = CornerRadius(33.dp.toPx())
                // 冷蓝底栏 + 低饱和蓝紫环境光带，来自 37-nav-lens 的蓝晕。
                drawRoundRect(Color(0xFF010724).copy(alpha = 0.34f), Offset(0f, top + 4.dp.toPx()), Size(size.width, bottom - top), r)
                drawRoundRect(
                    Brush.linearGradient(listOf(Color(0xFF2C436D), Color(0xFF16294D), Color(0xFF0B1331)), Offset(0f, top), Offset(size.width, bottom)),
                    Offset(0f, top), Size(size.width, bottom - top), r,
                )
                drawCircle(Brush.radialGradient(listOf(Color(0xFF579EFF).copy(alpha = 0.24f), Color.Transparent), center = Offset(size.width * 0.22f, top + 6.dp.toPx()), radius = size.width * 0.56f), size.width * 0.56f, Offset(size.width * 0.22f, top + 6.dp.toPx()))
                drawCircle(Brush.radialGradient(listOf(Color(0xFF8977FB).copy(alpha = 0.22f), Color.Transparent), center = Offset(size.width * 0.78f, top + 28.dp.toPx()), radius = size.width * 0.38f), size.width * 0.38f, Offset(size.width * 0.78f, top + 28.dp.toPx()))
                drawRoundRect(
                    Brush.linearGradient(listOf(Color(0xFFEFFAFF).copy(alpha = 0.76f), Color(0xFF95A6E3).copy(alpha = 0.28f), Color(0xFFDFDDFF).copy(alpha = 0.38f), Color(0xFFCCEEFF).copy(alpha = 0.42f), Color.White.copy(alpha = 0.64f)), Offset(0f, top), Offset(size.width, bottom)),
                    Offset(0f, top + 0.5.dp.toPx()), Size(size.width, bottom - top - 1.dp.toPx()), r, style = Stroke(1.15.dp.toPx()),
                )
                drawRoundRect(Color.White.copy(alpha = 0.20f), Offset(5.dp.toPx(), top + 1.7.dp.toPx()), Size(size.width - 10.dp.toPx(), 1.dp.toPx()), CornerRadius(2f))
                // 磨砂折射透镜：蓝白径向渐变 + 柔和冷边，镜片随手指连续滑行。
                val p = motion.value.coerceIn(0f, (n - 1).toFloat())
                val cx = tabCenterFloat(p, n)
                val cy = 34.dp.toPx()
                val radius = 24.5.dp.toPx()
                drawCircle(Color(0xFF01092A).copy(alpha = 0.30f), radius + 1.5.dp.toPx(), Offset(cx + 1.5.dp.toPx(), cy + 3.dp.toPx()))
                drawCircle(
                    Brush.radialGradient(
                        colorStops = arrayOf(
                            0f to Color(0xFFF8FFFF), 0.34f to Color(0xFFD7EAFF), 0.68f to Color(0xFFA6C9FE),
                            0.90f to Color(0xFFB7C8FF), 1f to Color(0xFFEFFBFF),
                        ),
                        center = Offset(cx - radius * 0.30f, cy - radius * 0.32f), radius = radius * 1.55f,
                    ),
                    radius, Offset(cx, cy),
                )
                drawCircle(Color.White.copy(alpha = 0.92f), radius, Offset(cx, cy), style = Stroke(1.3.dp.toPx()))
                drawCircle(Color(0xFF6598FE).copy(alpha = 0.26f), radius + 1.5.dp.toPx(), Offset(cx, cy), style = Stroke(1.1.dp.toPx()))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == active
                    val inside = on
                    Column(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(i == selected, i, onSelect)
                            .padding(top = 17.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(
                            item.icon, null,
                            tint = if (inside) Color(0xFF142D58) else Color(0xFFEFF5FF).copy(alpha = 0.88f),
                            modifier = Modifier
                                .size(23.dp)
                                .graphicsLayer {
                                    if (inside) {
                                        scaleX = 1.30f; scaleY = 1.30f; translationY = (-9).dp.toPx()
                                    }
                                },
                        )
                        NavLabel(
                            item.label,
                            if (inside) Color(0xFF142D58) else Color(0xFFEFF5FF).copy(alpha = 0.72f),
                            inside, fontSize = 10,
                            modifier = if (inside) Modifier.graphicsLayer { translationY = (-9).dp.toPx() } else Modifier,
                        )
                    }
                }
            }
            // 透镜最上层只画高光弧，不遮住文字图标。
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val p = motion.value.coerceIn(0f, (n - 1).toFloat())
                val cx = tabCenterFloat(p, n)
                val cy = 34.dp.toPx()
                val radius = 24.5.dp.toPx()
                drawArc(Color.White.copy(alpha = 0.72f), 202f, 64f, false, Offset(cx - radius + 4.dp.toPx(), cy - radius + 4.dp.toPx()), Size((radius - 4.dp.toPx()) * 2f, (radius - 4.dp.toPx()) * 2f), style = Stroke(1.5.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(Color.White.copy(alpha = 0.78f), 1.5.dp.toPx(), Offset(cx - radius * 0.51f, cy - radius * 0.52f))
            }
        }
    }
}

// ───────────────────────────── 05 翻面选中 ─────────────────────────────

@Composable
private fun FlipNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val motion = rememberNavMotion(selected, n, false, onSelect, spring(0.76f, 390f)).first
    val pNow = motion.value
    DockFrame(84.dp, bottomInset, modifier, "flip") {
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val r = CornerRadius(25.dp.toPx())
                // 蜜蜡石外框 + 深色凹槽：瓷片在槽里对翻。
                drawRoundRect(Color(0xFF614A2B).copy(alpha = 0.24f), Offset(0f, 11.dp.toPx()), Size(size.width, 70.dp.toPx()), r)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFFBF6EA), Color(0xFFF1EBDF), Color(0xFFC9BCA3)), startY = 10.dp.toPx(), endY = 80.dp.toPx()),
                    Offset(0f, 9.dp.toPx()), Size(size.width, 71.dp.toPx()), r,
                )
                drawRoundRect(Color(0xFFF9F7F1), Offset(0.5.dp.toPx(), 9.5.dp.toPx()), Size(size.width - 1.dp.toPx(), 70.dp.toPx()), r, style = Stroke(1.dp.toPx()))
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF34312A), Color(0xFF201D18)), startY = 15.dp.toPx(), endY = 75.dp.toPx()),
                    Offset(5.dp.toPx(), 15.dp.toPx()), Size(size.width - 10.dp.toPx(), 59.dp.toPx()), CornerRadius(20.dp.toPx()),
                )
                drawRoundRect(Color(0xFF8D8273).copy(alpha = 0.5f), Offset(5.dp.toPx(), 15.dp.toPx()), Size(size.width - 10.dp.toPx(), 59.dp.toPx()), CornerRadius(20.dp.toPx()), style = Stroke(1.dp.toPx()))
            }
            Row(
                Modifier.fillMaxSize().padding(start = 8.dp, end = 8.dp, top = 18.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                items.forEachIndexed { i, item ->
                    val w = (1f - abs(i - pNow)).coerceIn(0f, 1f)
                    val sy = abs(cos(PI.toFloat() * w)).coerceAtLeast(0.035f)
                    val on = w > 0.5f
                    val tileShape = RoundedCornerShape(14.dp)
                    Box(
                        modifier = Modifier
                            .weight(1f).fillMaxHeight()
                            .graphicsLayer {
                                scaleY = sy
                                // 很轻的透视让瓷片上缘先翻过去。
                                rotationX = (w - 0.5f) * -7f
                                cameraDistance = 10f * density
                            }
                            .tabSelectable(i == selected, i, onSelect)
                            .drawBehind {
                                val radius = CornerRadius(14.dp.toPx())
                                val top = if (on) Color(0xFFFFE9A1) else Color(0xFFFFFDF6)
                                val bottom = if (on) Color(0xFFF2B940) else Color(0xFFE3DED3)
                                drawRoundRect(Brush.verticalGradient(listOf(top, bottom)), cornerRadius = radius)
                                drawRoundRect(
                                    if (on) Color(0xFFFFECA7) else Color.White,
                                    cornerRadius = radius, style = Stroke(if (on) 1.05.dp.toPx() else 0.8.dp.toPx()),
                                )
                                // 上下斜切瓷边，翻面时随 scaleY 一起压扁。
                                drawRoundRect(Color.White.copy(alpha = if (on) 0.46f else 0.62f), Offset(6.dp.toPx(), 1.5.dp.toPx()), Size(size.width - 12.dp.toPx(), 1.1.dp.toPx()), CornerRadius(1f))
                                drawRoundRect(Color(0xFF8B7A5F).copy(alpha = 0.22f), Offset(5.dp.toPx(), size.height - 3.dp.toPx()), Size(size.width - 10.dp.toPx(), 1.4.dp.toPx()), CornerRadius(1f))
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        if (on) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                Icon(item.icon, null, tint = Color(0xFF29271F), modifier = Modifier.size(22.dp))
                                NavLabel(item.label, Color(0xFF29271F), true, fontSize = 10)
                            }
                        } else {
                            Icon(item.icon, null, tint = Color(0xFF474540), modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── 06 环轨居中 ─────────────────────────────

private fun cyclicOffset(value: Float, count: Int): Float {
    val half = count / 2f
    var v = value % count
    if (v < -half) v += count
    if (v > half) v -= count
    return v
}

private fun smoothStep(edge0: Float, edge1: Float, x: Float): Float {
    if (edge0 == edge1) return if (x < edge0) 0f else 1f
    val t = ((x - edge0) / (edge1 - edge0)).coerceIn(0f, 1f)
    return t * t * (3f - 2f * t)
}

@Composable
private fun OrbitNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val motion = rememberNavMotion(selected, n, false, onSelect, spring(0.78f, 340f)).first
    val pRaw = motion.value
    val active = pRaw.coerceIn(0f, (n - 1).toFloat()).roundToInt().coerceIn(0, n - 1)
    DockFrame(98.dp, bottomInset, modifier, "orbit") {
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val r = CornerRadius(34.dp.toPx())
                drawRoundRect(Color.Black.copy(alpha = 0.28f), Offset(0f, 16.dp.toPx()), Size(size.width, 74.dp.toPx()), r)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFF302A3C), Color(0xFF2A2533), Color(0xFF110F1A)), startY = 11.dp.toPx(), endY = 86.dp.toPx()),
                    Offset(0f, 11.dp.toPx()), Size(size.width, 74.dp.toPx()), r,
                )
                drawRoundRect(Color(0xFFB29CD4).copy(alpha = 0.19f), Offset(0.5.dp.toPx(), 11.5.dp.toPx()), Size(size.width - 1.dp.toPx(), 73.dp.toPx()), r, style = Stroke(1.dp.toPx()))
                drawRoundRect(Color(0xFF101016), Offset(4.dp.toPx(), 15.dp.toPx()), Size(size.width - 8.dp.toPx(), 66.dp.toPx()), CornerRadius(30.dp.toPx()))
                drawRoundRect(
                    Brush.horizontalGradient(listOf(Color(0xFF101016), Color(0xFF23202D), Color(0xFF272431), Color(0xFF1E1C25), Color(0xFF101016)), startX = 4.dp.toPx(), endX = size.width - 4.dp.toPx()),
                    Offset(4.dp.toPx(), 15.dp.toPx()), Size(size.width - 8.dp.toPx(), 66.dp.toPx()), CornerRadius(30.dp.toPx()),
                    style = Stroke(1.1.dp.toPx()),
                )
                drawCircle(Brush.radialGradient(listOf(Color(0xFFAA86FF).copy(alpha = 0.19f), Color.Transparent), center = Offset(cx, 42.dp.toPx()), radius = 105.dp.toPx()), 105.dp.toPx(), Offset(cx, 42.dp.toPx()))
                // 选中的浅紫玻璃窗永远居中；两侧入口绕环轨滑过，进入窗内时改为深墨色。
                val winW = 77.dp.toPx()
                val winY = 17.dp.toPx()
                val winH = 54.dp.toPx()
                drawRoundRect(Color(0xFF05050B).copy(alpha = 0.42f), Offset(cx - winW / 2f, winY + 7.dp.toPx()), Size(winW, winH), CornerRadius(23.dp.toPx()))
                drawRoundRect(
                    Brush.linearGradient(listOf(Color(0xFFF4ECFF), Color(0xFFD9C7FF), Color(0xFFC3ACFC)), Offset(cx - winW / 2f, winY), Offset(cx + winW / 2f, winY + winH)),
                    Offset(cx - winW / 2f, winY), Size(winW, winH), CornerRadius(23.dp.toPx()),
                )
                drawRoundRect(Color.White.copy(alpha = 0.82f), Offset(cx - winW / 2f + .5.dp.toPx(), winY + .5.dp.toPx()), Size(winW - 1.dp.toPx(), winH - 1.dp.toPx()), CornerRadius(23.dp.toPx()), style = Stroke(1.05.dp.toPx()))
                drawRoundRect(Color.White.copy(alpha = 0.38f), Offset(cx - winW / 2f + 9.dp.toPx(), winY + 4.dp.toPx()), Size(winW - 18.dp.toPx(), 1.1.dp.toPx()), CornerRadius(1f))
                for (j in 0 until n) {
                    val on = j == active
                    val w = (if (on) 23.dp else 10.dp).toPx()
                    val x = cx + (j - (n - 1) / 2f) * 15.dp.toPx() - w / 2f
                    drawRoundRect(if (on) Color(0xFFD6C6FF) else Color(0xFF6F657E).copy(alpha = 0.72f), Offset(x, size.height - 9.dp.toPx()), Size(w, 3.6.dp.toPx()), CornerRadius(2.dp.toPx()))
                }
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val density = LocalDensity.current
                val totalWidth = constraints.maxWidth.toFloat()
                items.forEachIndexed { i, item ->
                    val a = cyclicOffset(i - pRaw, n)
                    val z = abs(a)
                    // 玻璃窗半宽约 38.5dp + 图标半径；54dp 间距让两侧邻项贴着窗外排开，不被窗体遮住。
                    val x = totalWidth * 0.5f + a * with(density) { 54.dp.toPx() }
                    val w = (1f - z).coerceAtLeast(0f)
                    val inside = z < 0.48f && w > 0.52f
                    val showLabel = z < 0.58f && inside
                    val iconTint = if (inside) Color(0xFF2D1D49) else Color(0xFFE0DCF2)
                    val iconSize = (24f - 2.2f * z.coerceAtMost(2f)).coerceAtLeast(18f).dp
                    val alpha = ((1f - smoothStep(1.86f, 2.48f, z)) * (1f - 0.15f * z.coerceAtMost(2f))).coerceIn(0f, 1f)
                    Box(
                        modifier = Modifier
                            .offset { androidx.compose.ui.unit.IntOffset((x - with(density) { 36.dp.toPx() }).roundToInt(), 0) }
                            .width(72.dp).fillMaxHeight()
                            .graphicsLayer { this.alpha = alpha }
                            .tabSelectable(i == selected, i, onSelect),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                            modifier = Modifier.padding(top = 3.dp, bottom = 6.dp),
                        ) {
                            Icon(item.icon, null, tint = iconTint, modifier = Modifier.size(iconSize))
                            if (showLabel) {
                                NavLabel(item.label, Color(0xFF2D1D49), true, fontSize = 10)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── 07 抽屉书签 ─────────────────────────────

@Composable
private fun BookmarkNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val motion = rememberNavMotion(selected, n, false, onSelect, spring(0.70f, 320f)).first
    val pNow = motion.value
    val colors = listOf(Color(0xFF9FCABA), Color(0xFFECC28F), Color(0xFF97B6EB), Color(0xFFED9A86), Color(0xFFC1AAE3))
    DockFrame(100.dp, bottomInset, modifier, "bookmark") {
        Box(Modifier.fillMaxSize()) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 18.dp.toPx()
                val bottom = size.height - 2.dp.toPx()
                val outerR = CornerRadius(25.dp.toPx())
                drawRoundRect(Color(0xFF222826).copy(alpha = 0.24f), Offset(0f, top + 4.dp.toPx()), Size(size.width, bottom - top), outerR)
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFF4F4EE), Color(0xFFF2F2EC), Color(0xFFDBDFD8)), startY = top, endY = bottom),
                    Offset(0f, top), Size(size.width, bottom - top), outerR,
                )
                drawRoundRect(Color(0xFFD7D9CE), Offset(.5.dp.toPx(), top + .5.dp.toPx()), Size(size.width - 1.dp.toPx(), bottom - top - 1.dp.toPx()), outerR, style = Stroke(1.1.dp.toPx()))
                // 深槽：书签在里面，只抽出选中那一张。
                drawRoundRect(Color(0xFF65675F), Offset(5.dp.toPx(), top + 4.dp.toPx()), Size(size.width - 10.dp.toPx(), bottom - top - 11.dp.toPx()), CornerRadius(20.dp.toPx()))
                drawRoundRect(Color(0xFF222826).copy(alpha = 0.30f), Offset(5.dp.toPx(), top + 3.dp.toPx()), Size(size.width - 10.dp.toPx(), 8.dp.toPx()), CornerRadius(4.dp.toPx()))
                val slot = size.width / n
                for (i in items.indices) {
                    val w = (1f - abs(i - pNow)).coerceIn(0f, 1f)
                    val rise = 22.dp.toPx() * w
                    val cx = slot * (i + .5f)
                    val cardW = slot - 8.dp.toPx()
                    val yTop = 29.dp.toPx() - rise
                    val col = colors[i % colors.size]
                    val r = CornerRadius(18.dp.toPx())
                    drawRoundRect(Color.Black.copy(alpha = 0.20f), Offset(cx - cardW / 2f + 1.5.dp.toPx(), yTop + 3.dp.toPx()), Size(cardW, bottom - yTop), r)
                    drawRoundRect(
                        Brush.verticalGradient(listOf(androidx.compose.ui.graphics.lerp(col, Color.White, 0.22f), col, androidx.compose.ui.graphics.lerp(col, Color.Black, 0.17f)), startY = yTop, endY = bottom),
                        Offset(cx - cardW / 2f, yTop), Size(cardW, bottom - yTop), r,
                    )
                    drawRoundRect(Color.White.copy(alpha = 0.72f), Offset(cx - cardW / 2f + .5.dp.toPx(), yTop + .5.dp.toPx()), Size(cardW - 1.dp.toPx(), bottom - yTop), r, style = Stroke(1.dp.toPx()))
                    // 书签顶部的穿孔提手。
                    drawOval(Color(0xFF222B34).copy(alpha = 0.24f), Offset(cx - 11.dp.toPx(), yTop + 5.5.dp.toPx()), Size(22.dp.toPx(), 4.dp.toPx()))
                }
                // 前景抽屉套：盖住书签下半部，只让选中的高书签露出图标与名字。
                val sleeveTop = 54.dp.toPx()
                drawRoundRect(Color(0xFF222826).copy(alpha = 0.20f), Offset(2.dp.toPx(), sleeveTop), Size(size.width - 4.dp.toPx(), bottom - sleeveTop), CornerRadius(21.dp.toPx()))
                drawRoundRect(
                    Brush.verticalGradient(listOf(Color(0xFFFCFCF7), Color(0xFFE9E9DE)), startY = sleeveTop, endY = bottom),
                    Offset(2.dp.toPx(), sleeveTop), Size(size.width - 4.dp.toPx(), bottom - sleeveTop - 1.dp.toPx()), CornerRadius(21.dp.toPx()),
                )
                drawRoundRect(Color(0xFFFFFEF7), Offset(2.5.dp.toPx(), sleeveTop + .5.dp.toPx()), Size(size.width - 5.dp.toPx(), bottom - sleeveTop - 2.dp.toPx()), CornerRadius(21.dp.toPx()), style = Stroke(1.dp.toPx()))
                val handleW = 52.dp.toPx(); val handleH = 6.dp.toPx()
                drawRoundRect(Color(0xFFB8BAB1), Offset(size.width / 2f - handleW / 2f, bottom - 12.dp.toPx()), Size(handleW, handleH), CornerRadius(3.dp.toPx()))
                drawRoundRect(Color(0xFF6B706A), Offset(size.width / 2f - handleW / 2f + 2.dp.toPx(), bottom - 11.dp.toPx()), Size(handleW - 4.dp.toPx(), handleH - 2.dp.toPx()), CornerRadius(2.dp.toPx()))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val w = (1f - abs(i - pNow)).coerceIn(0f, 1f)
                    val vis = ((w - 0.55f) / 0.45f).coerceIn(0f, 1f)
                    Box(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(i == selected, i, onSelect),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        if (vis > 0.001f) {
                            Column(
                                Modifier.padding(top = 5.dp).graphicsLayer { alpha = vis; translationY = (1f - vis) * 7.dp.toPx() },
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(item.icon, null, tint = Color(0xFF1F2929), modifier = Modifier.size(22.dp))
                                NavLabel(item.label, Color(0xFF1C292C), true, fontSize = 10)
                            }
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────────── 08 聚光追踪 ─────────────────────────────

@Composable
private fun SpotlightNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val (motion, drag) = rememberNavMotion(selected, n, true, onSelect, spring(0.78f, 380f))
    val active = motion.value.roundToInt().coerceIn(0, n - 1)
    DockFrame(82.dp, bottomInset, modifier, "spotlight") {
        Box(Modifier.fillMaxSize().then(drag)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 8.dp.toPx()
                val h = size.height - 10.dp.toPx()
                val r = CornerRadius(28.dp.toPx())
                drawRoundRect(Color(0xFF040406).copy(alpha = 0.42f), Offset(0f, top + 4.dp.toPx()), Size(size.width, h), r)
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFF22242C), Color(0xFF101116)), startY = top, endY = top + h), Offset(0f, top), Size(size.width, h), r)
                drawRoundRect(Color(0xFF4E5058).copy(alpha = 0.86f), Offset(0f, top + .4.dp.toPx()), Size(size.width, h - .8.dp.toPx()), r, style = Stroke(0.9.dp.toPx()))
                val p = motion.value.coerceIn(0f, (n - 1).toFloat())
                val x = tabCenterFloat(p, n)
                // 顶灯：光斑 + 下射梯形光束 + 落点柔光。
                drawCircle(Brush.radialGradient(listOf(Color(0xFFB7BAFF).copy(alpha = 0.52f), Color(0xFF8E9BFF).copy(alpha = 0.18f), Color.Transparent), center = Offset(x, top + 1.dp.toPx()), radius = 74.dp.toPx()), 74.dp.toPx(), Offset(x, top + 1.dp.toPx()))
                val beam = Path().apply {
                    moveTo(x - 15.dp.toPx(), top - 1.dp.toPx())
                    lineTo(x + 15.dp.toPx(), top - 1.dp.toPx())
                    lineTo(x + 37.dp.toPx(), top + h + 2.dp.toPx())
                    lineTo(x - 37.dp.toPx(), top + h + 2.dp.toPx())
                    close()
                }
                clipPath(beam) {
                    drawPath(beam, Brush.verticalGradient(listOf(Color(0xFFA5B6FF).copy(alpha = 0.52f), Color(0xFF96A4FF).copy(alpha = 0.24f), Color(0xFF919BFF).copy(alpha = 0.09f)), startY = top, endY = top + h))
                }
                drawCircle(Brush.radialGradient(listOf(Color(0xFF99B1FF).copy(alpha = 0.24f), Color.Transparent), center = Offset(x, top + 37.dp.toPx()), radius = 40.dp.toPx()), 40.dp.toPx(), Offset(x, top + 37.dp.toPx()))
                val barW = 46.dp.toPx()
                drawRoundRect(Brush.horizontalGradient(listOf(Color(0xFFE4ECFF), Color(0xFFC4CAFF), Color(0xFFE4ECFF))), Offset(x - barW / 2f, top - 4.dp.toPx()), Size(barW, 5.dp.toPx()), CornerRadius(2.5.dp.toPx()))
                drawRoundRect(Color(0xFFC4CAFF).copy(alpha = 0.66f), Offset(x - barW / 2f - 2.dp.toPx(), top - 3.5.dp.toPx()), Size(barW + 4.dp.toPx(), 6.dp.toPx()), CornerRadius(3.dp.toPx()), style = Stroke(1.3.dp.toPx()))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == active
                    Column(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(i == selected, i, onSelect).padding(top = 15.dp, bottom = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(item.icon, null, tint = if (on) Color(0xFFF0F3FF) else Color(0xFFA1A4B1).copy(alpha = 0.78f), modifier = Modifier.size(if (on) 24.dp else 23.dp))
                        NavLabel(item.label, if (on) Color(0xFFC4CAFF) else Color(0xFFA1A4B1).copy(alpha = 0.66f), on, fontSize = 10)
                    }
                }
            }
        }
    }
}

// ───────────────────────────── 09 双岛开合 ─────────────────────────────

@Composable
private fun SplitNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val (motion, drag) = rememberNavMotion(selected, n, true, onSelect, spring(0.72f, 340f))
    val active = motion.value.roundToInt().coerceIn(0, n - 1)
    DockFrame(94.dp, bottomInset, modifier, "split") {
        BoxWithConstraints(Modifier.fillMaxSize().then(drag)) {
            val width = constraints.maxWidth.toFloat()
            val density = LocalDensity.current
            val p = motion.value
            val cxPx = width * (p + 0.5f) / n
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 20.dp.toPx()
                val bottom = size.height - 4.dp.toPx()
                val orbR = 25.dp.toPx()
                val gap = 5.dp.toPx()
                val bankR = CornerRadius(30.dp.toPx())
                val leftEnd = cxPx - orbR - gap
                val rightStart = cxPx + orbR + gap
                if (leftEnd > 4.dp.toPx()) {
                    drawRoundRect(Color(0xFF5B7CB5).copy(alpha = 0.22f), Offset(0f, top + 4.dp.toPx()), Size(leftEnd, bottom - top), bankR)
                    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF2F7FF), Color(0xFFD1E0F6)), startY = top, endY = bottom), Offset(0f, top), Size(leftEnd, bottom - top), bankR)
                    drawRoundRect(Color.White.copy(alpha = 0.86f), Offset(.5.dp.toPx(), top + .5.dp.toPx()), Size(leftEnd - 1.dp.toPx(), bottom - top - 1.dp.toPx()), bankR, style = Stroke(1.dp.toPx()))
                }
                if (size.width - rightStart > 4.dp.toPx()) {
                    drawRoundRect(Color(0xFF5B7CB5).copy(alpha = 0.22f), Offset(rightStart, top + 4.dp.toPx()), Size(size.width - rightStart, bottom - top), bankR)
                    drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFF2F7FF), Color(0xFFD1E0F6)), startY = top, endY = bottom), Offset(rightStart, top), Size(size.width - rightStart, bottom - top), bankR)
                    drawRoundRect(Color.White.copy(alpha = 0.86f), Offset(rightStart + .5.dp.toPx(), top + .5.dp.toPx()), Size(size.width - rightStart - 1.dp.toPx(), bottom - top - 1.dp.toPx()), bankR, style = Stroke(1.dp.toPx()))
                }
                // 浮在主按钮下方的柔蓝晕影；两个底座随蓝色圆钮移动而真实开合。
                drawCircle(Brush.radialGradient(listOf(Color(0xFF5D9CFF).copy(alpha = 0.24f), Color.Transparent), center = Offset(cxPx, top + 7.dp.toPx()), radius = orbR * 1.75f), orbR * 1.75f, Offset(cxPx, top + 7.dp.toPx()))
                val cy = 31.dp.toPx()
                drawCircle(Color(0xFF244DA2).copy(alpha = 0.32f), orbR + 2.dp.toPx(), Offset(cxPx, cy + 7.dp.toPx()))
                drawCircle(
                    Brush.linearGradient(listOf(Color(0xFF6AA6FF), Color(0xFF2F6FE8), Color(0xFF235DE1), Color(0xFF2640B6)), Offset(cxPx - orbR, cy - orbR), Offset(cxPx + orbR, cy + orbR)),
                    orbR, Offset(cxPx, cy),
                )
                drawCircle(Color(0xFF5389FB), orbR, Offset(cxPx, cy), style = Stroke(1.25.dp.toPx()))
                drawArc(Color(0xFF9DC2FF).copy(alpha = 0.76f), 196f, 68f, false, Offset(cxPx - orbR + 4.2.dp.toPx(), cy - orbR + 4.2.dp.toPx()), Size((orbR - 4.2.dp.toPx()) * 2f, (orbR - 4.2.dp.toPx()) * 2f), style = Stroke(1.7.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(Color.White.copy(alpha = 0.46f), 1.7.dp.toPx(), Offset(cxPx - orbR * 0.44f, cy - orbR * 0.48f))
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == active
                    Box(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(i == selected, i, onSelect).padding(top = 25.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!on) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(item.icon, null, tint = Color(0xFF293757), modifier = Modifier.size(22.dp))
                                NavLabel(item.label, Color(0xFF293757).copy(alpha = 0.88f), false, fontSize = 10)
                            }
                        }
                    }
                }
            }
            // 蓝色圆钮的白色图标 + 名字；滑行中途略收窄，像绕竖轴翻过一道高光。
            val frac = abs(p - active)
            val sx = 0.58f + 0.42f * abs(cos(PI.toFloat() * frac.coerceIn(0f, 1f)))
            Box(
                modifier = Modifier
                    .offset { androidx.compose.ui.unit.IntOffset((cxPx - with(density) { 24.dp.toPx() }).roundToInt(), with(density) { 5.dp.toPx() }.roundToInt()) }
                    .size(width = 48.dp, height = 52.dp)
                    .graphicsLayer { scaleX = sx }
                    .tabSelectable(true, active, onSelect),
                contentAlignment = Alignment.Center,
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                    Icon(items[active].icon, null, tint = Color.White, modifier = Modifier.size(23.dp))
                    NavLabel(items[active].label, Color.White, true, fontSize = 10)
                }
            }
        }
    }
}

// ───────────────────────────── 10 墨滴相连 ─────────────────────────────

@Composable
private fun InkNavDock(
    selected: Int, onSelect: (Int) -> Unit, items: List<DockTabItem>,
    bottomInset: Dp, modifier: Modifier,
) {
    val n = items.size
    val (motion, drag) = rememberNavMotion(selected, n, true, onSelect, spring(0.78f, 340f))
    var anchor by remember { mutableStateOf(selected) }
    var target by remember { mutableStateOf(selected) }
    LaunchedEffect(selected) {
        if (selected != target) {
            anchor = target
            target = selected
        }
    }
    val active = motion.value.roundToInt().coerceIn(0, n - 1)
    DockFrame(78.dp, bottomInset, modifier, "ink") {
        Box(Modifier.fillMaxSize().then(drag)) {
            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                val top = 6.dp.toPx()
                val h = size.height - 12.dp.toPx()
                val r = CornerRadius(h * 0.5f)
                drawRoundRect(Color(0xFF948A78).copy(alpha = 0.20f), Offset(0f, top + 4.dp.toPx()), Size(size.width, h), r)
                drawRoundRect(Brush.verticalGradient(listOf(Color(0xFFFBFAF7), Color(0xFFFAF9F6), Color(0xFFECEAE6)), startY = top, endY = top + h), Offset(0f, top), Size(size.width, h), r)
                drawRoundRect(Color.White, Offset(.5.dp.toPx(), top + .5.dp.toPx()), Size(size.width - 1.dp.toPx(), h - 1.dp.toPx()), r, style = Stroke(1.1.dp.toPx()))
                val p = motion.value.coerceIn(0f, (n - 1).toFloat())
                val fromX = tabCenterFloat(anchor.toFloat(), n)
                val toX = tabCenterFloat(p, n)
                val lo = min(fromX, toX); val hi = max(fromX, toX)
                val dist = hi - lo
                val cy = size.height * 0.5f + 1.dp.toPx()
                val rad = 24.5.dp.toPx()
                val inkBrush = Brush.verticalGradient(listOf(Color(0xFF383A3E), Color(0xFF24262A), Color(0xFF0B0C0F)), startY = cy - rad, endY = cy + rad)
                if (dist < 1.5f) {
                    drawCircle(Color(0xFF2A241D).copy(alpha = 0.18f), rad, Offset(toX + .8.dp.toPx(), cy + 3.dp.toPx()))
                    drawCircle(inkBrush, rad, Offset(toX, cy))
                    drawCircle(Color.White.copy(alpha = 0.16f), rad, Offset(toX, cy), style = Stroke(0.9.dp.toPx()))
                } else {
                    // 两端圆头 + 中间随距离收窄的液桥，等效于原片墨滴的拉长与收圆。
                    val neck = 2f * rad * (0.20f + 0.80f * exp(-((dist / (rad * 3.4f)).pow(2))))
                    drawRoundRect(Color(0xFF2A241D).copy(alpha = 0.15f), Offset(lo, cy - neck / 2f + 3.dp.toPx()), Size(dist, neck), CornerRadius(neck / 2f))
                    drawRoundRect(inkBrush, Offset(lo, cy - neck / 2f), Size(dist, neck), CornerRadius(neck / 2f))
                    drawCircle(Color(0xFF2A241D).copy(alpha = 0.18f), rad * 0.93f, Offset(fromX + .8.dp.toPx(), cy + 3.dp.toPx()))
                    drawCircle(Brush.verticalGradient(listOf(Color(0xFF383A3E), Color(0xFF202226), Color(0xFF0B0C0F)), startY = cy - rad, endY = cy + rad), rad * if (fromX < toX) 0.90f else 0.98f, Offset(fromX, cy))
                    drawCircle(inkBrush, rad, Offset(toX, cy))
                    drawCircle(Color.White.copy(alpha = 0.16f), rad, Offset(toX, cy), style = Stroke(0.9.dp.toPx()))
                }
            }
            Row(Modifier.fillMaxSize()) {
                items.forEachIndexed { i, item ->
                    val on = i == active
                    Column(
                        Modifier.weight(1f).fillMaxHeight().tabSelectable(i == selected, i, onSelect).padding(top = 6.dp, bottom = 7.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        Icon(item.icon, null, tint = if (on) Color.White else Color(0xFF282A2E), modifier = Modifier.size(if (on) 23.dp else 22.dp))
                        NavLabel(item.label, if (on) Color.White else Color(0xFF282A2E).copy(alpha = 0.9f), on, fontSize = 10)
                    }
                }
            }
        }
    }
}
