/*
 * 底部导航栏 · 夏夏的 AI 灵感开源动效库（xiaxia-motion/xiaxia-motion-library，MIT）
 *
 * 本文件是 10 款底栏共用的“引擎 + 画布”层：
 *  · XiaxiaNavMotion —— 移植原库 travel() / step() / state()：连续槽位坐标 + 每槽权重，
 *    落点后按 PULSE_T 走余振，任何一次新位移都从当前可见位置接着走（不吸附到整数索引）。
 *  · 绘制辅助 —— 移植 navBase() / dropShadow() / focus()，并按原库的“设计单位”坐标作画。
 *  · XiaxiaNavScaffold —— 统一换算（16dp 边距、最宽 420dp、总高 104dp）、横向拖拽、
 *    无障碍点击层、可选标题。
 *  · XiaxiaNavDock —— styleId 到各款实现的分发。
 *
 * 各款几何分别落在 XiaxiaNavStylesA.kt（01-05）与 XiaxiaNavStylesB.kt（06-10）。
 * 画布内的坐标一律是原库的设计单位；脚手架负责把设计单位换算成像素（u = 像素/设计单位）。
 */
// 底部导航栏（夏夏动效库移植）
package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MonotonicFrameClock
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// ───────────────────────────── 数学辅助（原库 sat / mix / intv / sm / wave / bump / hot / cyclic / out） ─────────────────────────────

internal fun xsat(v: Float): Float = if (v < 0f) 0f else if (v > 1f) 1f else v

internal fun xmix(a: Float, b: Float, t: Float): Float = a + (b - a) * t

internal fun xintv(a: Float, b: Float, t: Float): Float = xsat((t - a) / (b - a))

internal fun xsm(a: Float, b: Float, t: Float): Float {
    val u = xintv(a, b, t)
    return u * u * (3f - 2f * u)
}

internal fun xwave(t: Float, w: Float, d: Float): Float =
    if (t < 0f) 0f else sin(w * t) * exp(-d * t)

internal fun xbump(t: Float, mid: Float, lo: Float, hi: Float): Float {
    val span = if (t < mid) lo else hi
    val k = (t - mid) / span
    return exp(-k * k)
}

internal fun xhot(z: Float, n: Float, eps: Float): Float = 1f - xsm(0f, eps, abs(z - n))

/** 环形最短带符号距离：把 v 折到 [-count/2, count/2)，与原库 mod(v+2.5,5)-2.5 同构。 */
internal fun xcyclic(v: Float, count: Int): Float {
    if (count <= 0) return 0f
    val c = count.toFloat()
    return ((v + c / 2f) % c + c) % c - c / 2f
}

internal fun xout(t: Float): Float {
    val k = 1f - xsat(t)
    return 1f - k * k * k
}

/**
 * Compose 的 Brush 只提供「Pair<Float, Color> 色标」与「List<Color> 纯色列表」两种构造。
 * 这里补上一串纯色的便捷写法：色标按位置均匀分布，与原库 canvas createLinearGradient
 * 传色数组的行为一致。
 */
/**
 * Compose 的 Brush 只提供「Pair<Float, Color> 色标」与「List<Color> 纯色列表」两种构造。
 * 这里补上一串纯色的便捷写法：色标按位置均匀分布，与原库 canvas createLinearGradient
 * 传色数组的行为一致。
 * 注意：Color 是 inline class，Kotlin 不允许用 vararg Color，因此按元数拆成固定重载。
 */
internal fun Brush.Companion.linearGradient(
    c0: Color, c1: Color,
    start: Offset = Offset.Unspecified, end: Offset = Offset.Unspecified,
    tileMode: TileMode = TileMode.Clamp,
): Brush = linearGradient(listOf(c0, c1), start = start, end = end, tileMode = tileMode)
internal fun Brush.Companion.linearGradient(
    c0: Color, c1: Color, c2: Color,
    start: Offset = Offset.Unspecified, end: Offset = Offset.Unspecified,
    tileMode: TileMode = TileMode.Clamp,
): Brush = linearGradient(listOf(c0, c1, c2), start = start, end = end, tileMode = tileMode)
internal fun Brush.Companion.linearGradient(
    c0: Color, c1: Color, c2: Color, c3: Color,
    start: Offset = Offset.Unspecified, end: Offset = Offset.Unspecified,
    tileMode: TileMode = TileMode.Clamp,
): Brush = linearGradient(listOf(c0, c1, c2, c3), start = start, end = end, tileMode = tileMode)
internal fun Brush.Companion.linearGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color,
    start: Offset = Offset.Unspecified, end: Offset = Offset.Unspecified,
    tileMode: TileMode = TileMode.Clamp,
): Brush = linearGradient(listOf(c0, c1, c2, c3, c4), start = start, end = end, tileMode = tileMode)

internal fun Brush.Companion.verticalGradient(
    c0: Color, c1: Color,
    startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = verticalGradient(listOf(c0, c1), startY = startY, endY = endY, tileMode = tileMode)
internal fun Brush.Companion.verticalGradient(
    c0: Color, c1: Color, c2: Color,
    startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = verticalGradient(listOf(c0, c1, c2), startY = startY, endY = endY, tileMode = tileMode)
internal fun Brush.Companion.verticalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color,
    startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = verticalGradient(listOf(c0, c1, c2, c3), startY = startY, endY = endY, tileMode = tileMode)
internal fun Brush.Companion.verticalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color,
    startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = verticalGradient(listOf(c0, c1, c2, c3, c4), startY = startY, endY = endY, tileMode = tileMode)

internal fun Brush.Companion.radialGradient(
    c0: Color, c1: Color,
    center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = radialGradient(listOf(c0, c1), center = center, radius = radius, tileMode = tileMode)
internal fun Brush.Companion.radialGradient(
    c0: Color, c1: Color, c2: Color,
    center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = radialGradient(listOf(c0, c1, c2), center = center, radius = radius, tileMode = tileMode)
internal fun Brush.Companion.radialGradient(
    c0: Color, c1: Color, c2: Color, c3: Color,
    center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = radialGradient(listOf(c0, c1, c2, c3), center = center, radius = radius, tileMode = tileMode)
internal fun Brush.Companion.radialGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color,
    center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = radialGradient(listOf(c0, c1, c2, c3, c4), center = center, radius = radius, tileMode = tileMode)

internal fun Brush.Companion.horizontalGradient(
    c0: Color, c1: Color,
    startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = horizontalGradient(listOf(c0, c1), startX = startX, endX = endX, tileMode = tileMode)
internal fun Brush.Companion.horizontalGradient(
    c0: Color, c1: Color, c2: Color,
    startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = horizontalGradient(listOf(c0, c1, c2), startX = startX, endX = endX, tileMode = tileMode)
internal fun Brush.Companion.horizontalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color,
    startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = horizontalGradient(listOf(c0, c1, c2, c3), startX = startX, endX = endX, tileMode = tileMode)
internal fun Brush.Companion.horizontalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color,
    startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = horizontalGradient(listOf(c0, c1, c2, c3, c4), startX = startX, endX = endX, tileMode = tileMode)

internal fun Brush.Companion.linearGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color,
    start: Offset = Offset.Unspecified, end: Offset = Offset.Unspecified,
    tileMode: TileMode = TileMode.Clamp,
): Brush = linearGradient(listOf(c0, c1, c2, c3, c4, c5), start = start, end = end, tileMode = tileMode)

internal fun Brush.Companion.linearGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color, c6: Color,
    start: Offset = Offset.Unspecified, end: Offset = Offset.Unspecified,
    tileMode: TileMode = TileMode.Clamp,
): Brush = linearGradient(listOf(c0, c1, c2, c3, c4, c5, c6), start = start, end = end, tileMode = tileMode)

internal fun Brush.Companion.verticalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color,
    startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = verticalGradient(listOf(c0, c1, c2, c3, c4, c5), startY = startY, endY = endY, tileMode = tileMode)

internal fun Brush.Companion.verticalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color, c6: Color,
    startY: Float = 0f, endY: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = verticalGradient(listOf(c0, c1, c2, c3, c4, c5, c6), startY = startY, endY = endY, tileMode = tileMode)

internal fun Brush.Companion.radialGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color,
    center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = radialGradient(listOf(c0, c1, c2, c3, c4, c5), center = center, radius = radius, tileMode = tileMode)

internal fun Brush.Companion.radialGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color, c6: Color,
    center: Offset = Offset.Unspecified, radius: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = radialGradient(listOf(c0, c1, c2, c3, c4, c5, c6), center = center, radius = radius, tileMode = tileMode)

internal fun Brush.Companion.horizontalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color,
    startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = horizontalGradient(listOf(c0, c1, c2, c3, c4, c5), startX = startX, endX = endX, tileMode = tileMode)

internal fun Brush.Companion.horizontalGradient(
    c0: Color, c1: Color, c2: Color, c3: Color, c4: Color, c5: Color, c6: Color,
    startX: Float = 0f, endX: Float = Float.POSITIVE_INFINITY,
    tileMode: TileMode = TileMode.Clamp,
): Brush = horizontalGradient(listOf(c0, c1, c2, c3, c4, c5, c6), startX = startX, endX = endX, tileMode = tileMode)



/** 两色线性插值（原库 hue / blend）。 */
internal fun xBlendColors(a: Color, b: Color, t: Float): Color {
    val u = xsat(t)
    return Color(
        red = xmix(a.red, b.red, u),
        green = xmix(a.green, b.green, u),
        blue = xmix(a.blue, b.blue, u),
        alpha = xmix(a.alpha, b.alpha, u),
    )
}

/**
 * 原库 glow()：以 (cx,cy) 为心、半径 (rx,ry) 的柔光椭圆。
 * 四段径向渐变（100% / 53% / 13.5% / 0）与原库一致。
 */
internal fun DrawScope.xGlowEllipse(
    cx: Float,
    cy: Float,
    rx: Float,
    ry: Float,
    color: Color,
    alpha: Float,
    rotation: Float = 0f,
) {
    if (rx < 1f || ry < 1f || alpha < 0.002f) return
    // Compose 的 withTransform 按书写顺序作用到点上，与 Canvas 2D 相反，故这里先缩放后平移。
    withTransform({
        scale(rx, ry, Offset.Zero)
        rotate(rotation * 180f / PI.toFloat(), Offset.Zero)
        translate(cx, cy)
    }) {
        drawCircle(
            brush = Brush.radialGradient(
                color.copy(alpha = alpha),
                color.copy(alpha = alpha * 0.53f),
                color.copy(alpha = alpha * 0.135f),
                Color.Transparent,
                center = Offset.Zero,
                radius = 1f,
            ),
            radius = 1f,
            center = Offset.Zero,
        )
    }
}

// ───────────────────────────── 运动引擎 ─────────────────────────────

/**
 * 底栏的连续位移模型，移植自原库 travel() / step() / state()：
 *  · 目标位置是连续的“槽位坐标”（0..count-1），中途绝不做整数吸附；
 *  · 位移时长 = 0.194 + 0.032 * |目标-起点| 秒；原地重按 0.059 秒；拖拽预览 0.108 秒；
 *  · 每槽权重在位移期间由起始快照平滑走向“目标是 1，其余是 0”；
 *  · 落点后 h 以 PULSE_T 为单位推进，ring/hit 是落点余振与按压鼓包，1.45 个 PULSE_T 后归位。
 */
@Stable
internal class XiaxiaNavMotion(count: Int, selected: Int) {
    companion object {
        /** 原库脉冲时长（秒）：60/128。 */
        const val PULSE_T: Float = 60f / 128f
    }

    val count: Int = count.coerceAtLeast(1)
    private val lastIndex: Int = this.count - 1

    /** 正在前往的槽位索引（落点后即当前选中项）。 */
    var tapIdx: Int = selected.coerceIn(0, lastIndex)

    /** 本次位移离开的槽位索引（起始权重的最大值）。 */
    var firstIdx: Int = selected.coerceIn(0, lastIndex)

    /** 位移起点（连续槽位坐标）。 */
    var fromV: Float = selected.coerceIn(0, lastIndex).toFloat()

    /** 位移目标（连续槽位坐标）。 */
    var toV: Float = fromV

    /** 方向：+1 / -1。 */
    var dir: Int = 0

    /** 是否为原地重按（原地重按时没有中段鼓包）。 */
    var isRepeat: Boolean = false

    private var job: Job? = null
    private var weightsState by mutableStateOf(FloatArray(this.count) { if (it == tapIdx) 1f else 0f })
    private var rawA by mutableStateOf(1f)
    private var easedState by mutableStateOf(1f)
    private var clockH by mutableStateOf(3f)

    /** 位移原始进度 0..1。 */
    fun a(): Float = rawA

    /** 位移缓动进度 0..1（smoothstep）。 */
    fun u(): Float = easedState

    /** 当前连续槽位坐标。 */
    fun pos(): Float = fromV + (toV - fromV) * easedState

    /** 落点后的时间，单位为 PULSE_T。 */
    fun h(): Float = clockH

    /** 落点余振。 */
    fun ring(): Float = xwave(clockH, 13f, 5.6f)

    /** 落点按压鼓包。 */
    fun hit(): Float = xbump(clockH, 0f, 0.119f, 0.111f)

    /** 位移中段的鼓包（原地重按为 0）。 */
    fun flow(): Float = if (isRepeat) 0f else sin(PI.toFloat() * rawA)

    /** 带方向的鼓包。 */
    fun speed(): Float = dir * flow()

    /** 单槽权重 0..1。 */
    fun weight(j: Int): Float = if (j in 0 until count) weightsState[j] else 0f

    /** 余振只作用在被点中的那一槽。 */
    fun bounce(j: Int): Float = if (j == tapIdx) ring() else 0f

    /**
     * 开始一次位移。中途被打断时从当前可见位置继续，并保留此刻每槽的实际权重。
     */
    fun travel(scope: CoroutineScope, goalV: Float, goalIdx: Int, fast: Boolean) {
        val start = pos()
        val goal = goalV
        val target = goalIdx.coerceIn(0, lastIndex)
        val repeat = abs(goal - start) < 0.001f
        val length = when {
            repeat -> 0.059f
            fast -> 0.108f
            else -> 0.194f + 0.032f * abs(goal - start)
        }
        val snapshot = weightsState.copyOf()
        var bestIdx = 0
        var bestValue = -1f
        for (j in snapshot.indices) {
            if (snapshot[j] > bestValue) {
                bestValue = snapshot[j]
                bestIdx = j
            }
        }
        firstIdx = bestIdx
        fromV = start
        toV = goal
        dir = when {
            goal > start -> 1
            goal < start -> -1
            else -> 0
        }
        tapIdx = target
        isRepeat = repeat
        rawA = 0f
        easedState = 0f
        clockH = -length / PULSE_T
        job?.cancel()
        job = scope.launch {
            var elapsed = 0f
            var last = System.nanoTime()
            while (isActive) {
                val now = System.nanoTime()
                var dt = (now - last) / 1_000_000_000f
                last = now
                if (dt < 0f) dt = 0f
                if (dt > 0.064f) dt = 0.064f
                elapsed += dt
                val a = xsat(elapsed / length)
                val u = xsm(0f, 1f, a)
                rawA = a
                easedState = u
                weightsState = FloatArray(count) { j ->
                    xmix(snapshot[j], if (j == target) 1f else 0f, u)
                }
                val h = (elapsed - length) / PULSE_T
                clockH = h
                if (h > 1.45f) {
                    settle(target)
                    break
                }
                awaitTick()
            }
        }
    }

    private fun settle(idx: Int) {
        fromV = idx.toFloat()
        toV = idx.toFloat()
        dir = 0
        isRepeat = false
        rawA = 1f
        easedState = 1f
        clockH = 3f
        weightsState = FloatArray(count) { if (it == idx) 1f else 0f }
        firstIdx = idx
        tapIdx = idx
    }
}

/** 优先跟随帧时钟；没有帧时钟时退回 60Hz 定时器。 */
private suspend fun awaitTick() {
    val clock = kotlin.coroutines.coroutineContext[MonotonicFrameClock]
    if (clock != null) withFrameNanos { } else delay(16)
}

// ───────────────────────────── 绘制辅助 ─────────────────────────────

/**
 * 在设计坐标系里画一个矢量图标。
 * cx / cy / sizeDesign 都是设计单位；u 是“像素/设计单位”，内部换算成最终像素尺寸。
 * rotation 用弧度（与原库一致）。
 */
internal fun DrawScope.drawNavIcon(
    painter: Painter,
    cx: Float,
    cy: Float,
    sizeDesign: Float,
    color: Color,
    u: Float,
    alpha: Float = 1f,
    scaleXY: Float = 1f,
    rotation: Float = 0f,
) {
    if (alpha <= 0.001f || sizeDesign <= 0f) return
    val scope = this
    // 脚手架已经把画布换算进设计坐标系，所以这里的方框边长直接用设计单位，
    // 由画布变换负责换算成像素；矢量在方框内居中，因此把方框左上角挪到 (cx,cy) 的半格之前。
    withTransform({
        translate(cx - sizeDesign / 2f, cy - sizeDesign / 2f)
        scale(scaleXY, scaleXY, Offset(cx, cy))
        rotate(rotation * 180f / PI.toFloat(), Offset(cx, cy))
    }) {
        scope.paintIcon(painter, sizeDesign, alpha, color)
    }
}

/**
 * Painter.draw 是 Painter 里声明的 DrawScope 扩展，必须在 DrawScope 上下文里调用；
 * 放进变换块时外层 DrawScope 拿不到隐式接收者，所以包一层。
 */
private fun DrawScope.paintIcon(painter: Painter, size: Float, alpha: Float, color: Color) {
    // 与 Compose 自身 Image/Icon 的画法一致：在 with(painter) 块里调用 DrawScope.draw 成员扩展。
    with(painter) {
        draw(
            size = Size(size, size),
            alpha = alpha,
            colorFilter = ColorFilter.tint(color),
        )
    }
}

/**
 * 在设计坐标系里画一行字。x / y / fontDesign 都是设计单位；
 * center = true 时 x 是水平中心，false 时 x 是左边缘；y 始终是垂直中心。
 */
/**
 * 底栏是否在图里画文字（各入口名字、底部标题）。
 * 设置页顶部已有当前页的大标题，底栏再把名字压在屏幕最底下既拥挤又容易和手势条、
 * 列表内容打架；关掉后底栏只留图标与选中反馈。改成 true 可恢复各款文字。
 */
internal const val XIAXIA_NAV_SHOW_TEXT = false

internal fun DrawScope.drawNavText(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    fontDesign: Float,
    color: Color,
    u: Float,
    density: Density,
    weight: FontWeight = FontWeight.Medium,
    center: Boolean = true,
    alpha: Float = 1f,
) {
    if (!XIAXIA_NAV_SHOW_TEXT) return
    if (text.isEmpty() || alpha <= 0.001f || fontDesign <= 0f) return
    val sizePx = fontDesign * u
    val style = TextStyle(fontSize = with(density) { sizePx.toSp() }, fontWeight = weight)
    val layout = measurer.measure(AnnotatedString(text), style)
    // 排版结果是像素尺寸，画布此刻是设计坐标系：先把像素换算回设计单位定位，
    // 再在内部抵消画布的 u 缩放，文字才不会被缩成一团。
    val left = if (center) x - layout.size.width / u / 2f else x
    val top = y - layout.size.height / u / 2f
    withTransform({
        translate(left, top)
        scale(1f / u, 1f / u, Offset.Zero)
    }) {
        drawText(
            textLayoutResult = layout,
            color = color.copy(alpha = color.alpha * alpha),
            topLeft = Offset.Zero,
        )
    }
}

/** 圆角矩形路径（设计单位）。 */
internal fun navRoundRectPath(l: Float, t: Float, r: Float, b: Float, radius: Float): Path {
    val left = min(l, r)
    val right = max(l, r)
    val top = min(t, b)
    val bottom = max(t, b)
    val rad = radius.coerceAtMost(min(right - left, bottom - top) / 2f).coerceAtLeast(0f)
    return Path().apply { addRoundRect(RoundRect(left, top, right, bottom, rad, rad)) }
}

/**
 * 原库 navBase()：以原点为中心的圆角底板 + 竖向渐变 + 发丝渐变描边 + 下方柔和椭圆投影。
 * 尺寸都是设计单位。
 */
internal fun DrawScope.navBase(dw: Float, dh: Float, r: Float, dark: Boolean) {
    val l = -dw / 2f
    val t = -dh / 2f
    val rr = dw / 2f
    val bb = dh / 2f
    val top = if (dark) Color(0xFF131519) else Color(0xFFFFFFFF)
    val bottom = if (dark) Color(0xFF212328) else Color(0xFFF6F7F8)
    val shadowColor = if (dark) Color(0xFF020406) else Color(0xFF1F2F4D)
    val shadowAlpha = if (dark) 0.48f else 0.16f

    // 投影：原库 dropShadow() 的两段柔光。
    xGlowEllipse(0f, dh * 0.49f + 16f, dw * 0.62f, dh * 0.51f, shadowColor, shadowAlpha)
    xGlowEllipse(
        0f,
        dh * 0.49f + 13f,
        dw * 0.62f * 0.64f,
        dh * 0.51f * 0.36f,
        shadowColor,
        shadowAlpha * 0.61f,
    )

    // 原库 shade()：先铺一层带 alpha 的底色，再用一圈渐宽的描边做出柔边。
    val shadeColor = if (dark) Color(0xFF000000) else Color(0xFF1F3054)
    val shadeAlpha = if (dark) 0.282f else 0.102f
    withTransform({ translate(0f, 10f) }) {
        drawRoundRect(
            color = shadeColor.copy(alpha = shadeAlpha * 0.68f),
            topLeft = Offset(l, t),
            size = Size(dw, dh),
            cornerRadius = CornerRadius(r),
        )
        val steps = 18
        for (j in 0 until steps) {
            val u = (j + 0.5f) / steps
            val edge = 2.6f * u
            val weight = exp(-edge * edge * 0.5f)
            val alpha = min(1f, shadeAlpha * 1.27f * weight / steps)
            drawRoundRect(
                color = shadeColor.copy(alpha = alpha),
                topLeft = Offset(l, t),
                size = Size(dw, dh),
                cornerRadius = CornerRadius(r),
                style = Stroke(width = 19f * edge),
            )
        }
    }

    // 底板本体与发丝描边。
    drawRoundRect(
        brush = Brush.verticalGradient(top, bottom, startY = t, endY = bb),
        topLeft = Offset(l, t),
        size = Size(dw, dh),
        cornerRadius = CornerRadius(r),
    )
    val strokeTop = Color.White.copy(alpha = if (dark) 0.26f else 0.93f)
    val strokeBottom = (if (dark) Color.White else Color.Black).copy(alpha = 0.063f)
    drawRoundRect(
        brush = Brush.verticalGradient(strokeTop, strokeBottom, startY = t, endY = bb),
        topLeft = Offset(l, t),
        size = Size(dw, dh),
        cornerRadius = CornerRadius(r),
        style = Stroke(width = 2.7f),
    )
}

/** 原库 focus()：落点时的一圈柔光。h 是落点后的时间（单位 PULSE_T）。 */
internal fun DrawScope.navFocus(
    cx: Float,
    cy: Float,
    r: Float,
    h: Float,
    color: Color,
    amp: Float,
) {
    if (h < -0.19f || h > 0.517f) return
    val fade = xsm(-0.19f, -0.02f, h) * (1f - xsm(0.02f, 0.49f, h)) * amp
    if (fade <= 0.001f) return
    val u = xout(xintv(-0.032f, 0.57f, h))
    val radius = (0.63f + u * 0.81f) * r
    drawCircle(
        color = color.copy(alpha = 0.078f * (1f - u) * fade),
        radius = radius,
        center = Offset(cx, cy),
    )
    drawCircle(
        color = color.copy(alpha = 0.44f * (1f - u) * fade),
        radius = radius,
        center = Offset(cx, cy),
        style = Stroke(width = 4.5f - 2f * u),
    )
}

// ───────────────────────────── 脚手架 ─────────────────────────────

private fun defaultSlotCenters(count: Int, halfSpan: Float): FloatArray {
    if (count <= 1) return FloatArray(count) { 0f }
    val step = 2f * halfSpan / (count - 1)
    return FloatArray(count) { (it - (count - 1) / 2f) * step }
}

/**
 * 所有款式共用的画布：统一换算、拖拽手势、无障碍点击层与可选标题。
 *
 * @param designWidth 设计宽度（设计单位）
 * @param designHeight 设计高度（设计单位）
 * @param yOffset 图形竖向中心相对原点的偏移（设计单位）
 * @param halfSpan 中心到最外侧槽位的距离（设计单位）
 * @param slotCenters 覆盖默认槽位排布，返回每个槽位的 x（设计单位）
 * @param draw 绘制回调：坐标一律是设计单位
 */
@Composable
internal fun XiaxiaNavScaffold(
    designWidth: Float,
    designHeight: Float,
    yOffset: Float,
    halfSpan: Float,
    items: List<DockTabItem>,
    selected: Int,
    onSelect: (Int) -> Unit,
    bottomInset: Dp,
    draggable: Boolean,
    modifier: Modifier = Modifier,
    caption: Boolean = false,
    captionColor: Color = Color(0xFF8A909E),
    slotCenters: ((XiaxiaNavMotion) -> FloatArray)? = null,
    onCanvasTap: ((x: Float, y: Float) -> Boolean)? = null,
    onCanvasGesture: ((phase: Int, x: Float, y: Float) -> Unit)? = null,
    draw: DrawScope.(motion: XiaxiaNavMotion, u: Float, painters: List<Painter>, measurer: TextMeasurer) -> Unit,
) {
    if (items.isEmpty()) return
    val count = items.size
    val safeSelected = selected.coerceIn(0, count - 1)
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val motion = remember(count) { XiaxiaNavMotion(count, safeSelected) }
    val measurer = rememberTextMeasurer()
    val painters = items.map { rememberVectorPainter(it.icon) }
    val drawState = rememberUpdatedState(draw)
    // 容器实际宽度（个别外层约束与实际测量值不一致，按实测值换算比例才不会让底板溢出）。
    var measuredWidth by remember { mutableStateOf(0) }
    val slotCentersState = rememberUpdatedState(slotCenters)
    val halfSpanState = rememberUpdatedState(halfSpan)
    val onSelectState = rememberUpdatedState(onSelect)

    LaunchedEffect(safeSelected, count) {
        if (safeSelected != motion.tapIdx) {
            motion.travel(scope, safeSelected.toFloat(), safeSelected, false)
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(bottom = maxOf(bottomInset, 10.dp)),
        contentAlignment = Alignment.TopCenter,
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
            // 左右各留 16dp，但画布本身按整屏居中，设计原点才落在屏幕正中。
            val sideMarginPx = with(density) { 32.dp.toPx() }
            val constraintPx = with(density) { maxWidth.toPx() }
            val boxWidthPx = if (measuredWidth > 0) measuredWidth.toFloat() else constraintPx
            val available = min(boxWidthPx - sideMarginPx, with(density) { 420.dp.toPx() })
            val maxHeightPx = with(density) { 104.dp.toPx() }
            val u = min(available / designWidth, maxHeightPx / designHeight)
            val graphicWidth = designWidth * u
            val graphicHeight = designHeight * u
            // 额外的上下留白留给“浮出底板”的元素（例如 02 的浮岛按钮）。
            val boxHeight = graphicHeight + with(density) { 24.dp.toPx() }
            val centers = slotCentersState.value?.invoke(motion)
                ?: defaultSlotCenters(count, halfSpanState.value)

            fun slotAt(x: Float): Int {
                val cs = slotCentersState.value?.invoke(motion)
                    ?: defaultSlotCenters(count, halfSpanState.value)
                var best = 0
                var bestDistance = Float.MAX_VALUE
                for (j in cs.indices) {
                    val d = abs(boxWidthPx / 2f + cs[j] * u - x)
                    if (d < bestDistance) {
                        bestDistance = d
                        best = j
                    }
                }
                return best
            }

            val tapState = rememberUpdatedState(onCanvasTap)
            val gestureState = rememberUpdatedState(onCanvasGesture)
            // 自定义手势：phase 0=按下 1=移动 2=抬起，(x, y) 是设计坐标（原点在画布中心）。
            // 传入后不再装默认的点击层与按槽拖拽，由款式自己在画布坐标里处理命中与吸附。
            val gestureModifier = if (onCanvasGesture == null) {
                Modifier
            } else {
                Modifier.pointerInput(u, count) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val ox = size.width / 2f
                        val oy = size.height / 2f - yOffset * u
                        var lastX = (down.position.x - ox) / u
                        var lastY = (down.position.y - oy) / u
                        gestureState.value?.invoke(0, lastX, lastY)
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                gestureState.value?.invoke(2, lastX, lastY)
                                change.consume()
                                break
                            }
                            val nx = (change.position.x - ox) / u
                            val ny = (change.position.y - oy) / u
                            if (nx != lastX || ny != lastY) {
                                lastX = nx
                                lastY = ny
                                gestureState.value?.invoke(1, nx, ny)
                                change.consume()
                            }
                        }
                    }
                }
            }
            val tapModifier = if (onCanvasTap == null) {
                Modifier
            } else {
                Modifier.pointerInput(Unit) {
                    detectTapGestures { pos ->
                        val ox = size.width / 2f
                        val oy = size.height / 2f - yOffset * u
                        tapState.value?.invoke((pos.x - ox) / u, (pos.y - oy) / u)
                    }
                }
            }
            val dragModifier = if (!draggable) {
                Modifier
            } else {
                Modifier.pointerInput(count, u, graphicWidth) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        var dragging = false
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (dragging) onSelectState.value(slotAt(change.position.x))
                                change.consume()
                                break
                            }
                            if (!dragging &&
                                abs(change.position.x - down.position.x) > viewConfiguration.touchSlop
                            ) {
                                dragging = true
                                change.consume()
                            }
                            if (dragging) {
                                val idx = slotAt(change.position.x)
                                if (idx != motion.tapIdx) {
                                    motion.travel(scope, idx.toFloat(), idx, true)
                                }
                                change.consume()
                            }
                        }
                    }
                }
            }

            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(with(density) { boxHeight.toDp() })
                        .onSizeChanged { measuredWidth = it.width }
                        .then(gestureModifier)
                        .then(tapModifier)
                        .then(dragModifier),
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        withTransform({
                            // 先 translate 再 scale：画布操作是右乘，写在 scale 后面的平移会被 u 一起放大。
                            translate(size.width / 2f, size.height / 2f - yOffset * u)
                            scale(u, u, Offset.Zero)
                        }) {
                            drawState.value(this, motion, u, painters, measurer)
                        }
                    }
                    // 画布手势款式（磁吸珠、扇形展开）绕过默认点击层：补一层只有语义的透明节点，
                    // 读屏可按 Tab 聚焦、朗读入口名并点击；普通触摸不拦截，仍落到画布手势上。
                    if (onCanvasTap == null && onCanvasGesture != null) items.forEachIndexed { index, item ->
                        val slotStep = boxWidthPx / count
                        val slotW = min(slotStep * 0.9f, with(density) { 72.dp.toPx() })
                        val cx = slotStep * (index + 0.5f)
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((cx - slotW / 2f).roundToInt(), 0) }
                                .width(with(density) { slotW.toDp() })
                                .fillMaxHeight()
                                .semantics {
                                    role = Role.Tab
                                    contentDescription = item.label
                                    this@semantics.selected = index == safeSelected
                                    onClick(label = item.label) {
                                        onSelectState.value(index)
                                        true
                                    }
                                },
                        )
                    }
                    if (onCanvasTap == null && onCanvasGesture == null) items.forEachIndexed { index, item ->
                        val cx = boxWidthPx / 2f + centers[index] * u
                        val leftGap = if (index > 0) abs(centers[index] - centers[index - 1]) else 1e6f
                        val rightGap = if (index < count - 1) abs(centers[index + 1] - centers[index]) else 1e6f
                        val tapWidth = min(min(leftGap, rightGap) * u * 0.9f, with(density) { 64.dp.toPx() })
                        val interaction = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .offset { IntOffset((cx - tapWidth / 2f).roundToInt(), 0) }
                                .width(with(density) { tapWidth.toDp() })
                                .fillMaxHeight()
                                .selectable(
                                    selected = index == safeSelected,
                                    interactionSource = interaction,
                                    // 不要系统水波纹：底栏各款自己画按压反馈，透明点击层上的水波会变成一块黑框。
                                    indication = null,
                                    onClick = { onSelectState.value(index) },
                                    role = Role.Tab,
                                )
                                .semantics { contentDescription = item.label },
                        )
                    }
                }
                if (caption && XIAXIA_NAV_SHOW_TEXT) {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = items[safeSelected].label,
                        color = captionColor,
                        fontSize = 12.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

// ───────────────────────────── 分发 ─────────────────────────────

@Composable
internal fun XiaxiaNavDock(
    styleId: String,
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    when (styleId) {
        "label" -> LabelNavDock(selected, onSelect, items, bottomInset, modifier)
        "island" -> IslandNavDock(selected, onSelect, items, bottomInset, modifier)
        "spring" -> SpringNavDock(selected, onSelect, items, bottomInset, modifier)
        "lens" -> LensNavDock(selected, onSelect, items, bottomInset, modifier)
        "flip" -> FlipNavDock(selected, onSelect, items, bottomInset, modifier)
        "orbit" -> OrbitNavDock(selected, onSelect, items, bottomInset, modifier)
        "bookmark" -> BookmarkNavDock(selected, onSelect, items, bottomInset, modifier)
        "spotlight" -> SpotlightNavDock(selected, onSelect, items, bottomInset, modifier)
        "split" -> SplitNavDock(selected, onSelect, items, bottomInset, modifier)
        "ink" -> InkNavDock(selected, onSelect, items, bottomInset, modifier)
        "geo" -> GeoNavDock(selected, onSelect, items, bottomInset, modifier)
        "neumorph" -> NeumorphNavDock(selected, onSelect, items, bottomInset, modifier)
        "fan" -> FanNavDock(selected, onSelect, items, bottomInset, modifier)
        "bead" -> BeadNavDock(selected, onSelect, items, bottomInset, modifier)
    }
}
