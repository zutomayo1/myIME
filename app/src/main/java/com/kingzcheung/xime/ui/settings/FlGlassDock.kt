/* 设置中心底栏：Backdrop 静态玻璃 + 从 FlClash/prism_ui 原生移植的液态透镜动效。
 *
 * 移植自 chen08209/prism_ui pinned c661c8040033daac613f12e8bedae0f4d061e69f
 * lib/navigation_dock.dart（GPL-3.0，Zuto 同为 GPL-3.0）：
 * - _travelSpring（约 400 ms、bounce .15）驱动选中透镜在目的地之间滑行；
 * - 按住时透镜抬起（_liftSpring 250 ms），宽高各 +16dp，内部图标/文字放大至 116%；
 * - 透镜速度/制动折算为缓慢回弹的果冻形变（_jellyStretch .2 / _jellySquash .15 / _jellyAspect 1.4）；
 * - 拖动超过触摸阈值后透镜紧跟手指（_followSpring stiffness 1024 ratio .9），
 *   越过底栏边缘时按 _rubberBand 拉伸整条底栏，松手按目的地就近提交；
 * - 按下时底栏以 _pressSpring 膨胀，并从指尖点亮一圈在松手后扩散淡出的柔光。
 * 玻璃表面本身仍由 Kyant Backdrop 的 blur/colorControls/Highlight 绘制，不包含 Flutter 代码。
 *
 * fidelity 补齐（仍只在本文件内实现）：
 * - 甩动松手：按最近档位 + 指针速度 × 100ms 投影，最多再越一格且不越界；
 * - hover：_HoverHighlight/_hoverMagnet/_hoverParallax/_hoverSwell/_hoverSpring 的 Compose 版，
 *   触控笔与鼠标生效、触摸完全忽略，只移动透镜静止位置/高亮，不改 selected；
 * - 放大镜：rememberGraphicsLayer 捕获图标行，透镜外画原图、透镜内另画 1.16× 副本，
 *   后者以透镜胶囊路径裁剪，避免半透明叠影；无 lift 时直接绘制，零额外图层；
 * - 深度：透镜外沿的模糊投影，随 lift 增强，裁在透镜轮廓之外，不脏污玻璃内部。
 */
package com.kingzcheung.xime.ui.settings

import android.graphics.BlurMaskFilter
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toIntSize
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.google.android.material.color.utilities.Hct
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.runtime.withFrameNanos
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 底栏宽度未测量前（首帧）用于初始透镜定位。 */
private const val DOCK_FALLBACK_WIDTH = 360f

/** 松手后的速度投影时长（上游 _flingProjection = 100ms）。 */
private const val FLING_PROJECTION_SECONDS = 0.12f

/** hover 高亮最多向光标偏 20%；图标视差再乘 0.5（上游 _hoverMagnet/_hoverParallax）。 */
private const val HOVER_MAGNET = 0.2f
private const val HOVER_PARALLAX = 0.5f
private const val HOVER_SWELL = 0.4f
private const val HOVER_ALPHA = 0.08f

/** 拖动时每帧积分的跟手弹簧（由 60/120Hz 帧钟驱动，不随触摸事件批次跳动）。 */
// 跟手弹簧放软一点：珠子像有惯性地贴在指尖后面一点，配合果冻拉伸更有液态手感。
private const val DRAG_FOLLOW_STIFFNESS = 560f
private const val DRAG_FOLLOW_RATIO = 0.84f

/**
 * 用户实机反馈：FlClash 默认的 6.5dp / 3.6dp 三通道色散在 Zuto 的文字与图标上会呈现明显黄绿/青边。
 * 保留折射几何、霜化与受光，关闭底栏两块镜片的色散。
 */
private const val LENS_DISPERSION_DP = 0f
private const val LENS_CONTENT_DISPERSION_DP = 0f

/**
 * 抬起镜片在视觉上略偏上：向上增长的高光边与向下 8dp 的软阴影共同把重心抬高。
 * 仅在抬起过程中把光学轮廓的中心轻轻下沉，静止底片保持原位。
 */
private const val PRESSED_LENS_DROP_DP = 1.25f

/**
 * 静止选中项也呈现液态玻璃：保留 42% 的折射/受光/主色放大作为常驻液态基线，
 * 按下时从该基线连续升到 100%，不再显示一块纯色 secondary 底片。
 */
private const val REST_LIQUID_AMOUNT = 0.42f

/**
 * 上游 _hoverSpring(260ms, bounce .18)、_fadeSpring(200ms, bounce 0)、
 * _settleSpring(500ms, bounce .32) 换算成的质量 1 弹簧参数。
 */
private const val HOVER_STIFFNESS = 584f
private const val HOVER_RATIO = 0.82f
private const val HOVER_FADE_STIFFNESS = 987f
private const val HOVER_FADE_RATIO = 1f
private const val HOVER_SETTLE_STIFFNESS = 158f
private const val HOVER_SETTLE_RATIO = 0.68f

/** 透镜胶囊几何，底栏坐标（px）。投影、填充与图标副本裁剪共用同一份结果。 */
private data class DockLensGeometry(
    val left: Float,
    val top: Float,
    val width: Float,
    val height: Float,
)

/**
 * 与上游 _DockLayout.lensRect 同构：静止宽 = 格宽 + 1dp、高 44dp（2026-12 用户两次要求滑块小一点），抬起时宽高各 +10dp，
 * 速度/制动差转成果冻拉伸（宽 +24%、高 -20% 上限，按 _jellyAspect 1.4 收窄）。
 */
private fun dockLensGeometry(
    barWidth: Float,
    barHeight: Float,
    position: Float,
    target: Float,
    lift: Float,
    cellPx: Float,
    padPx: Float,
    density: Float,
    lastIndex: Int,
): DockLensGeometry {
    val jelly = ((target - position) * 0.30f).coerceIn(-0.16f, 0.24f)
    val growth = 5f * density * 2f * lift.coerceIn(0f, 1.2f)
    val restWidth = cellPx + 1f * density
    val baseHeight = 44f * density
    val width = (restWidth + growth) * (1f + jelly)
    val height = (baseHeight + growth) * (1f - jelly * 1.4f)
    val centerX = padPx + cellPx * (position.coerceIn(-0.25f, lastIndex + 0.25f) + 0.5f)
    val opticalDrop = PRESSED_LENS_DROP_DP * density * lift.coerceIn(0f, 1f)
    return DockLensGeometry(centerX - width / 2f, (barHeight - height) / 2f + opticalDrop, width, height)
}

/**
 * 半隐式欧拉积分的一阶弹簧，按 ≤1/120s 子步保证刚度为 987 时仍稳定。
 * 仅 hover 的连续指针追随使用；其余既有 Animatable 弹簧保持原样。
 */
private fun advanceDockSpring(
    value: Float,
    velocity: Float,
    target: Float,
    stiffness: Float,
    ratio: Float,
    dt: Float,
    out: FloatArray,
) {
    val damping = 2f * ratio * sqrt(stiffness)
    var x = value
    var v = velocity
    var remaining = dt
    while (remaining > 0f) {
        val step = minOf(remaining, 1f / 120f)
        v += (stiffness * (target - x) - damping * v) * step
        x += v * step
        remaining -= step
    }
    out[0] = x
    out[1] = v
}

/**
 * hover 的连续弹簧状态：只在绘制层读取，逐帧写入不触发整个底栏重组。
 * position 为夹在底栏内的目的地坐标；highlight 为高亮胶囊的倾斜位置。
 */
private class DockHover {
    var active by mutableStateOf(false)
    var cursorX by mutableFloatStateOf(0f)
    var position by mutableFloatStateOf(0f)
    var show by mutableFloatStateOf(0f)
    var highlight by mutableFloatStateOf(0f)
    var lean by mutableFloatStateOf(0f)
    var swell by mutableFloatStateOf(0f)
    var showVelocity = 0f
    var highlightVelocity = 0f
    var leanVelocity = 0f
    var swellVelocity = 0f
}

/**
 * 轻量速度估计：最近 90ms 的指针样本求平均速度（px/s）。
 * 自己保存 uptimeMillis/位置，避免不同 Compose 版本 VelocityTracker 重载差异。
 */
private class DockVelocityTracker(private val capacity: Int = 8) {
    private val times = LongArray(capacity)
    private val xs = FloatArray(capacity)
    private var size = 0
    private var head = 0

    fun reset(timeMillis: Long, x: Float) {
        size = 0
        head = 0
        add(timeMillis, x)
    }

    fun add(timeMillis: Long, x: Float) {
        if (size > 0) {
            val last = (head - 1 + capacity) % capacity
            if (timeMillis <= times[last]) {
                xs[last] = x
                return
            }
        }
        times[head] = timeMillis
        xs[head] = x
        head = (head + 1) % capacity
        if (size < capacity) size++
    }

    fun velocityX(nowMillis: Long): Float {
        if (size < 2) return 0f
        val newest = (head - 1 + capacity) % capacity
        // 长按后松手不应把早已停止的拖动当成甩动。
        if (nowMillis - times[newest] > 50L) return 0f
        var oldest = newest
        for (offset in 1 until size) {
            val index = (newest - offset + capacity) % capacity
            if (times[newest] - times[index] > 90L) break
            oldest = index
        }
        val dt = times[newest] - times[oldest]
        if (dt <= 0L) return 0f
        return (xs[newest] - xs[oldest]) / dt * 1000f
    }
}

@Composable
internal fun FlGlassDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val count = items.size
    val lastIndex = count - 1
    val safeSelected = selected.coerceIn(0, lastIndex)
    val tokens = LocalSettingsTokens.current
    val colors = MaterialTheme.colorScheme
    val motion = rememberSettingsMotionEnabled()
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val bottomMargin = maxOf(21.dp, bottomInset)
    val shape = RoundedCornerShape(31.dp)
    // 用户最新手感：静止选中项也保持液态玻璃；原 FlClash `_Lens` 纯色底片不再绘制。
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(safeSelected)
    var barWidth by remember { mutableIntStateOf(0) }
    var barHeight by remember { mutableIntStateOf(0) }
    val lens = remember { Animatable(safeSelected.toFloat()) }
    val lensTarget = remember { mutableStateOf(safeSelected.toFloat()) }
    // 拖动期间的跟手目标与弹簧速度：单次帧循环平滑逼近；松手时把速度交给旅行弹簧。
    val dragTargetPosition = remember { mutableFloatStateOf(safeSelected.toFloat()) }
    val dragVelocity = remember { floatArrayOf(0f) }
    val dragTracker = remember { DockVelocityTracker(10) }
    // 运动起点：主透镜离开后，这里留下逐渐被吸收的尾滴，用真实轮廓并集与粘液颈连接。
    var gooOrigin by remember { mutableFloatStateOf(safeSelected.toFloat()) }
    val lift = remember { Animatable(0f) }
    val swell = remember { Animatable(0f) }
    val stretch = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    val spread = remember { Animatable(0f) }
    val glowAt = remember { mutableStateOf(Offset.Zero) }
    var dragging by remember { mutableStateOf(false) }
    val gesture = remember { DockGesture() }
    val jobs = remember { arrayOfNulls<Job>(5) }
    // FlClash 指针 hover：高亮胶囊 + 静止镜片向光标磁吸 20% + LensContent 副本视差。
    // 与触摸完全分开，触摸合成出来的 hover 事件在 handler 里按 PointerType.Touch 忽略。
    val hover = remember { DockHover() }
    val hoverShow = remember { Animatable(0f) }
    val hoverHighlight = remember { Animatable(safeSelected.toFloat()) }
    val hoverSwell = remember { Animatable(0f) }
    val hoverSpring = remember {
        spring<Float>(dampingRatio = HOVER_RATIO, stiffness = HOVER_STIFFNESS)
    }
    val hoverFadeSpring = remember {
        spring<Float>(dampingRatio = HOVER_FADE_RATIO, stiffness = HOVER_FADE_STIFFNESS)
    }
    val hoverSettleSpring = remember {
        spring<Float>(dampingRatio = HOVER_SETTLE_RATIO, stiffness = HOVER_SETTLE_STIFFNESS)
    }

    fun padPx(): Float = with(density) { 4.dp.toPx() }
    fun innerWidthPx(): Float = if (barWidth > 0) barWidth.toFloat() else with(density) { DOCK_FALLBACK_WIDTH.dp.toPx() } - padPx() * 2f
    fun cellPx(): Float = innerWidthPx() / count
    fun centerOf(position: Float): Float = padPx() + cellPx() * (position + 0.5f)
    fun positionAt(x: Float): Float = (x - padPx() - cellPx() / 2f) / cellPx().coerceAtLeast(1f)
    fun indexAt(x: Float): Int = positionAt(x).roundToInt().coerceIn(0, lastIndex)

    fun moveLens(
        target: Float,
        spec: androidx.compose.animation.core.AnimationSpec<Float>,
        initialVelocity: Float = 0f,
    ) {
        lensTarget.value = target
        jobs[0]?.cancel()
        jobs[0] = scope.launch {
            lens.animateTo(target, spec, initialVelocity = initialVelocity)
        }
    }

    // 拖动过程中只保留一个帧循环：每个 vsync 按真实 dt 积分 _followSpring，
    // 连续推进透镜位置与速度；不再对每个 PointerEvent 取消/重启动协程。
    fun startDragFollow() {
        jobs[0]?.cancel()
        dragVelocity[0] = 0f
        if (!motion) return
        jobs[0] = scope.launch {
            var last = withFrameNanos { it }
            val out = FloatArray(2)
            while (dragging) {
                val now = withFrameNanos { it }
                val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
                last = now
                if (dt > 0.0001f) {
                    advanceDockSpring(
                        value = lens.value,
                        velocity = dragVelocity[0],
                        target = dragTargetPosition.floatValue,
                        stiffness = DRAG_FOLLOW_STIFFNESS,
                        ratio = DRAG_FOLLOW_RATIO,
                        dt = dt,
                        out = out,
                    )
                    dragVelocity[0] = out[1]
                    lens.snapTo(out[0])
                }
            }
        }
    }

    fun pressAt(x: Float) {
        val idx = indexAt(x)
        hover.active = false
        hover.show = 0f
        scope.launch { hoverShow.animateTo(0f, hoverFadeSpring) }
        // 从 hover 磁吸态按下：把只偏了不到 1/4 格的静止镜片带回选中项；正在跨格飞行的不打断。
        if (!dragging && abs(lensTarget.value - safeSelected) < 0.25f && lensTarget.value != safeSelected.toFloat()) {
            moveLens(safeSelected.toFloat(), hoverSpring)
        }
        gesture.pressX = x
        gesture.dragging = false
        gesture.pressedIndex = idx
        dragging = false
        gooOrigin = lens.value
        glowAt.value = Offset(x, barHeight.coerceAtLeast(1) * 0.5f)
        // 按下只鼓起底栏、点亮指尖光；透镜仍停在当前选中项，避免按住另一项时
        // 过早出现“旧选中底片 + 新抬起透镜”的双高亮。松手提交或拖动时才移动透镜。
        jobs[1]?.cancel()
        jobs[1] = scope.launch { swell.animateTo(1f, if (motion) FlGlassMotion.press else snapSpring()) }
        jobs[2]?.cancel()
        jobs[2] = scope.launch {
            if (motion) {
                spread.snapTo(0f)
                glow.animateTo(1f, FlGlassMotion.dockGlowIn)
            } else {
                glow.snapTo(1f)
            }
        }
        jobs[3]?.cancel()
        jobs[3] = scope.launch { lift.animateTo(1f, if (motion) FlGlassMotion.dockLift else snapSpring()) }
    }

    fun dragTo(x: Float) {
        val raw = positionAt(x)
        val position = when {
            raw < 0f -> FlGlassMotion.rubberBand(raw, 0.35f)
            raw > lastIndex -> lastIndex + FlGlassMotion.rubberBand(raw - lastIndex, 0.35f)
            else -> raw
        }
        lensTarget.value = position
        dragTargetPosition.floatValue = position
        if (!motion) {
            jobs[0]?.cancel()
            dragVelocity[0] = 0f
            jobs[0] = scope.launch { lens.snapTo(position) }
        }
        glowAt.value = Offset(x.coerceIn(0f, barWidth.coerceAtLeast(1).toFloat()), barHeight.coerceAtLeast(1) * 0.5f)
        val overshoot = x - x.coerceIn(0f, barWidth.coerceAtLeast(1).toFloat())
        val limit = minOf(barWidth.coerceAtLeast(1), barHeight.coerceAtLeast(1)) * (7f / 32f)
        val targetStretch = FlGlassMotion.rubberBand(overshoot, limit)
        val currentStretch = stretch.value
        val nextStretch = currentStretch + (targetStretch - currentStretch) * (if (motion) 0.5f else 1f)
        jobs[4]?.cancel()
        jobs[4] = scope.launch { stretch.snapTo(nextStretch) }
    }

    fun release(wasDragging: Boolean, pointerVelocityX: Float = 0f) {
        val targetIndex = if (wasDragging) {
            // 上游 _fling：用松手前的横向速度投影 100ms，最多越到当前手指目的地的邻格。
            val pressed = gesture.pressedIndex
            val extent = cellPx().coerceAtLeast(1f)
            val lead = pointerVelocityX / extent * FLING_PROJECTION_SECONDS
            val projected = (lensTarget.value + lead).roundToInt()
                .coerceIn(pressed - 1, pressed + 1)
                .coerceIn(0, lastIndex)
            if (projected != pressed) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            projected
        } else {
            gesture.pressedIndex
        }
        val carryVelocity = if (wasDragging && motion) {
            val towardTarget = (targetIndex - lens.value) * dragVelocity[0]
            if (towardTarget > 0f) dragVelocity[0].coerceIn(-6f, 6f) else 0f
        } else {
            0f
        }
        dragging = false
        gesture.dragging = false
        moveLens(
            target = targetIndex.toFloat(),
            spec = if (motion) FlGlassMotion.dockTravel else snapSpring(),
            initialVelocity = carryVelocity,
        )
        if (targetIndex != currentSelected) currentOnSelect(targetIndex)
        jobs[1]?.cancel()
        jobs[1] = scope.launch { swell.animateTo(0f, if (motion) FlGlassMotion.press else snapSpring()) }
        jobs[4]?.cancel()
        jobs[4] = scope.launch { stretch.animateTo(0f, if (motion) FlGlassMotion.press else snapSpring()) }
        jobs[2]?.cancel()
        jobs[2] = scope.launch {
            if (motion) {
                launch { glow.animateTo(0f, FlGlassMotion.glowOut) }
                launch { spread.animateTo(1f, FlGlassMotion.glowOut) }
            } else {
                glow.snapTo(0f)
            }
        }
        jobs[3]?.cancel()
        jobs[3] = scope.launch {
            if (!motion) {
                lift.snapTo(0f)
                return@launch
            }
            if (lift.value < 0.975f) lift.animateTo(1f, FlGlassMotion.dockLift)
            // FlClash：透镜完全抬起并滑到目的地后才放下，轻点也会先弹起来再落回。
            // 跟帧同步等待：放下时机不随 16ms 定时器漂移，收尾更均匀。
            while (lift.value < 0.975f || abs(lens.value - lensTarget.value) > 0.04f) { withFrameNanos { } }
            lift.animateTo(0f, FlGlassMotion.dockLift)
        }
    }

    LaunchedEffect(safeSelected) {
        if (!dragging) {
            val target = safeSelected.toFloat()
            if (abs(lensTarget.value - target) > 0.001f || abs(lens.value - target) > 0.001f) {
                moveLens(target, if (motion) FlGlassMotion.dockTravel else snapSpring())
            }
        }
    }

    // 直接移植 FlClash 导航栏（API 33+）：
    //  0. 外栏 pill：sharp/28% + haze/72% (blur 15.6dp) 混合页面捕获，再走正深度 60dp 凹面镜片；
    //  1. GlassLens（负深度）：读取外栏玻璃，沿法线向外找景；
    //  2. LensContent（正深度 14dp）：读取透镜内 116% 主色副本，在透明字形层上再折一次。
    // 三块镜片各用独立 RuntimeShader，避免 uniform 互相覆盖。API 32 保留旧 Backdrop 路径。
    // API 32 或着色器编译失败仍保留旧 Backdrop 路径。
    val capturedLensBackdrop = LocalFlGlassDockBackdrop.current
    val capturedLensPage = LocalFlGlassDockCapture.current
    var dockCoordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val liquidGlassHost = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            FlLiquidGlassShaderHost().takeIf { it.available }
        } else {
            null
        }
    }
    val lensContentHost = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            FlLiquidGlassShaderHost().takeIf { it.available }
        } else {
            null
        }
    }
    val pillHost = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            FlLiquidGlassShaderHost().takeIf { it.available }
        } else {
            null
        }
    }
    val useAgsLens = capturedLensBackdrop != null && liquidGlassHost != null && lensContentHost != null
    val useAgsPill = useAgsLens && pillHost != null && capturedLensPage != null
    val staticGlassLayer = rememberGraphicsLayer()
    val pillSharpLayer = rememberGraphicsLayer()
    val pillBlurLayer = rememberGraphicsLayer()
    val pillInputLayer = rememberGraphicsLayer()
    val pillLensLayer = rememberGraphicsLayer()
    // 仅在本帧绘制阶段通信：父节点 drawBehind 是否已把 FlClash 外栏画进 staticGlassLayer。
    val outerPillState = remember { BooleanArray(1) }
    val normalItemsLayer = rememberGraphicsLayer()
    val tintedItemsLayer = rememberGraphicsLayer()
    val liquidLensLayer = rememberGraphicsLayer()
    val contentLensLayer = rememberGraphicsLayer()
    // LiquidGlassStyle.pill(colorScheme)：dark tint = surfaceContainer 提高 HCT tone 7 后 alpha .48；
    // light tint = 0x93F4F4F4（#F4F4F4, alpha 147/255）；saturation 1.925/2.1，rim .35/.6。
    val pillTint = remember(colors.surfaceContainer, tokens.dark) {
        if (tokens.dark) {
            val card = Hct.fromInt(colors.surfaceContainer.toArgb())
            Color(Hct.from(card.hue, card.chroma, (card.tone + 7.0).coerceAtMost(100.0)).toInt())
                .copy(alpha = 0.48f)
        } else {
            Color(0xFFF4F4F4).copy(alpha = 0x93 / 255f)
        }
    }
    // FlClash 的 LensContent 在暗色把副本再乘 1.33；Zuto 的浅色主色会直接削顶成白。
    // 不删掉这一步提亮，而是按同一系数预除主色，让完整光路处理后再还原成 Zuto 原主色。
    val lensPrimary = remember(tokens.primary) {
        if (tokens.dark) {
            Color(
                red = (tokens.primary.red / 1.33f).coerceIn(0f, 1f),
                green = (tokens.primary.green / 1.33f).coerceIn(0f, 1f),
                blue = (tokens.primary.blue / 1.33f).coerceIn(0f, 1f),
                alpha = tokens.primary.alpha,
            )
        } else {
            tokens.primary
        }
    }

    Box(
        modifier = modifier.fillMaxWidth().padding(start = 21.dp, end = 21.dp, bottom = bottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(62.dp)
                .onSizeChanged {
                    barWidth = it.width
                    barHeight = it.height
                }
                .onGloballyPositioned { dockCoordinates = it }
                .graphicsLayer {
                    val width = barWidth.coerceAtLeast(1).toFloat()
                    val height = barHeight.coerceAtLeast(1).toFloat()
                    val sideDp = maxOf(width, height) / density.density
                    // hover 让底栏慢慢鼓到按压量的 40%（_hoverSwell），按下时 swell 接管；
                    // 鼠标松开但指针仍在栏内时回落仍保持 40%，离开后回 0。
                    val swellAmount = maxOf(swell.value, hoverSwell.value)
                    val s = 1f + swellAmount * FlGlassMotion.growthOf(sideDp)
                    val pull = stretch.value
                    scaleX = s * (1f + abs(pull) / width * 0.5f)
                    scaleY = s
                    translationX = pull
                }
                .drawBehind {
                    // FlClash `_GlassLens` -> LensGlass(shadow: blur 5dp、offset (0, 8dp)、
                    // color shadow alpha light .055 / dark .055*3；只在抬起时按 seen(lift) 出现)。
                    // 阴影画在子树之前、镜片之外；随后不透明的 AGSL 镜片会盖住内部，只留下外投影。
                    if (useAgsLens) {
                        val fullW = barWidth.toFloat().takeIf { it > 0f }
                            ?: with(density) { DOCK_FALLBACK_WIDTH.dp.toPx() }
                        val fullH = barHeight.toFloat().takeIf { it > 0f }
                            ?: with(density) { 62.dp.toPx() }
                        val amount = liquidPresentationAmount(lift.value, REST_LIQUID_AMOUNT)
                        val g = dockLensGeometry(
                            barWidth = fullW,
                            barHeight = fullH,
                            position = lens.value,
                            target = lensTarget.value,
                            lift = amount,
                            cellPx = cellPx(),
                            padPx = padPx(),
                            density = density.density,
                            lastIndex = lastIndex,
                        )
                        val alpha = ((if (tokens.dark) 0.20f else 0.075f) * amount * 255f)
                            .roundToInt().coerceIn(0, 255)
                        if (alpha > 0) {
                            val radius = g.height / 2f
                            val y = 7.dp.toPx()
                            drawIntoCanvas { canvas ->
                                val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
                                paint.color = android.graphics.Color.argb(alpha, 0, 0, 0)
                                paint.maskFilter = BlurMaskFilter(6.dp.toPx(), BlurMaskFilter.Blur.NORMAL)
                                canvas.nativeCanvas.drawRoundRect(
                                    g.left, g.top + y, g.left + g.width, g.top + g.height + y,
                                    radius, radius, paint,
                                )
                            }
                        }
                    }
                }
                .pointerInput(count, motion) {
                    if (count <= 0) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        dragTracker.reset(down.uptimeMillis, startX)
                        pressAt(startX)
                        gesture.lastReportedIndex = gesture.pressedIndex
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            val x = change.position.x
                            dragTracker.add(change.uptimeMillis, x)
                            if (!change.pressed) {
                                val vx = dragTracker.velocityX(change.uptimeMillis)
                                if (gesture.dragging) change.consume()
                                release(gesture.dragging, vx)
                                break
                            }
                            if (!gesture.dragging && abs(x - startX) > viewConfiguration.touchSlop) {
                                gesture.dragging = true
                                dragging = true
                                startDragFollow()
                            }
                            if (gesture.dragging) {
                                change.consume()
                                val hoverIndex = indexAt(x)
                                if (hoverIndex != gesture.lastReportedIndex) {
                                    gesture.lastReportedIndex = hoverIndex
                                    gesture.pressedIndex = hoverIndex
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragTo(x)
                            }
                        }
                    }
                }
                .pointerInput(count, motion, safeSelected) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: continue
                            // Android 会给触摸合成 hover；FlClash 明确忽略触摸指针的 hover。
                            if (change.type == PointerType.Touch) continue
                            when (event.type) {
                                PointerEventType.Enter, PointerEventType.Move -> {
                                    if (change.pressed) continue
                                    val x = change.position.x
                                    hover.active = true
                                    hover.cursorX = x
                                    val raw = positionAt(x)
                                    hover.position = raw
                                    val index = indexAt(x)
                                    // 上游 _leanAt：index + (position - index) * _hoverMagnet。
                                    val leaned = index + (raw.coerceIn(0f, lastIndex.toFloat()) - index) * HOVER_MAGNET
                                    hover.highlight = leaned
                                    hover.show = 1f
                                    scope.launch { hoverShow.animateTo(1f, hoverFadeSpring) }
                                    scope.launch { hoverHighlight.animateTo(leaned, hoverSpring) }
                                    scope.launch { hoverSwell.animateTo(HOVER_SWELL, hoverSettleSpring) }
                                    // _leanLens：只有静止且光标落在当前选中项内，镜片才向指针磁吸。
                                    // 正在拖动/已经按下抬起时不动，避免抢走 press/drag 交给 lens 的所有权。
                                    if (!dragging && lift.value <= 0.02f) {
                                        val target = if (index == safeSelected) leaned else safeSelected.toFloat()
                                        if (abs(lensTarget.value - target) > 0.002f) {
                                            moveLens(target, hoverSpring)
                                        }
                                    }
                                }
                                PointerEventType.Exit -> {
                                    hover.active = false
                                    hover.show = 0f
                                    scope.launch { hoverShow.animateTo(0f, hoverFadeSpring) }
                                    scope.launch { hoverSwell.animateTo(0f, hoverSettleSpring) }
                                    if (!dragging && lift.value <= 0.02f &&
                                        lensTarget.value != safeSelected.toFloat()
                                    ) {
                                        moveLens(safeSelected.toFloat(), hoverSpring)
                                    }
                                }
                            }
                        }
                    }
                }
                .drawWithContent {
                    val host = liquidGlassHost
                    val contentHost = lensContentHost
                    outerPillState[0] = false
                    // ---- 0) FlClash LiquidGlassStyle.pill 外栏 ------------------------------------
                    // 输入 = 28% sharp + 72% haze(blur 15.6dp) 的页面捕获；再走正深度 60dp / bevel 20dp
                    // 的凹面折射、FlClash tint、rim/hairline。子节点已经先把旧 Backdrop 录进 staticGlassLayer
                    // 作为本帧失败兜底；成功时用最终 pill 替换它，GlassLens 也读取这个最终外栏。
                    if (useAgsPill) {
                        val pageLayer = capturedLensPage?.layer
                        val sourceCoordinates = capturedLensPage?.sourceCoordinates
                        val barCoordinates = dockCoordinates
                        val pageOffset = if (
                            capturedLensPage != null && !capturedLensPage.isRecording &&
                            pageLayer != null && pageLayer.size.width > 0 &&
                            sourceCoordinates?.isAttached == true && barCoordinates?.isAttached == true
                        ) {
                            runCatching { sourceCoordinates.localPositionOf(barCoordinates) }.getOrNull()
                        } else {
                            null
                        }
                        val outerHost = pillHost
                        if (pageLayer != null && pageOffset != null && outerHost != null &&
                            size.width > 1f && size.height > 1f
                        ) {
                            try {
                                val w = size.width.roundToInt()
                                val h = size.height.roundToInt()
                                val layerSize = IntSize(w, h)
                                val layerDensity = Density(density.density)
                                // sharp 层不透明先画；blur haze 层用 alpha .72 叠上去，最终正好 .28 sharp + .72 haze。
                                pillSharpLayer.renderEffect = null
                                pillSharpLayer.alpha = 1f
                                pillSharpLayer.record(layerDensity, LayoutDirection.Ltr, layerSize) {
                                    drawRect(tokens.pageBackground)
                                    withTransform({ translate(-pageOffset.x, -pageOffset.y) }) {
                                        drawLayer(pageLayer)
                                    }
                                }
                                pillBlurLayer.renderEffect = null
                                pillBlurLayer.alpha = 0.72f
                                // FlClash `_place`：haze 捕获缩到 sigma 还有 2 texel，但最多缩 8 倍；
                                // divisor = clamp(floor(hazeBlur*density/2),1,8)，softness=.5 从 sigma 中平方扣除。
                                val divisor = (15.6f * density.density / 2f).toInt().coerceIn(1, 8)
                                val hazeScale = 1f / divisor
                                val atlasW = ceil(size.width * hazeScale).toInt().coerceAtLeast(1)
                                val atlasH = ceil(size.height * hazeScale).toInt().coerceAtLeast(1)
                                val hazeFrost = 15.6f * density.density * hazeScale
                                val softness = if (divisor > 1) 0.5f else 0f
                                val hazeSigma = sqrt((hazeFrost * hazeFrost - softness * softness).coerceAtLeast(0f))
                                pillBlurLayer.record(layerDensity, LayoutDirection.Ltr, IntSize(atlasW, atlasH)) {
                                    drawRect(tokens.pageBackground)
                                    withTransform({
                                        scale(hazeScale, hazeScale, pivot = Offset.Zero)
                                        translate(-pageOffset.x, -pageOffset.y)
                                    }) {
                                        drawLayer(pageLayer)
                                    }
                                }
                                if (hazeSigma > 0.01f) {
                                    pillBlurLayer.renderEffect = RenderEffect.createBlurEffect(
                                        hazeSigma, hazeSigma, Shader.TileMode.CLAMP
                                    ).asComposeRenderEffect()
                                }
                                pillInputLayer.renderEffect = null
                                pillInputLayer.record(layerDensity, LayoutDirection.Ltr, layerSize) {
                                    drawLayer(pillSharpLayer)
                                    // 低分辨率 haze atlas 以双线性上采样回整条底栏；alpha .72 叠在不透明 sharp 上。
                                    withTransform({ scale(divisor.toFloat(), divisor.toFloat(), pivot = Offset.Zero) }) {
                                        drawLayer(pillBlurLayer)
                                    }
                                }
                                val outer = outerHost.compose(
                                    lensLayer = pillLensLayer,
                                    barLayer = pillInputLayer,
                                    bounds = Rect(0f, 0f, size.width, size.height),
                                    density = density.density,
                                    dark = tokens.dark,
                                    lift = 1f,
                                    refractionDp = 60f,
                                    bevelDp = 20f,
                                    dispersionDp = 0f,
                                    rimStrength = if (tokens.dark) 0.35f else 0.60f,
                                    rimWidthDp = 1.3f,
                                    hairlineShare = if (tokens.dark) 0f else 0.35f,
                                    endShade = 0f,
                                    darkBrightness = 1f,
                                    saturation = if (tokens.dark) 1.925f else 2.1f,
                                    rimBlurDp = 0f,
                                    tint = floatArrayOf(pillTint.red, pillTint.green, pillTint.blue, pillTint.alpha),
                                    tintContrast = if (tokens.dark) -0.4f else 0.4f,
                                    glow = floatArrayOf(
                                        glowAt.value.x,
                                        glowAt.value.y,
                                        0.06f * glow.value * glow.value,
                                        28f * density.density * (1f + 3f * spread.value),
                                        0.7f,
                                    ),
                                )
                                if (outer != null) {
                                    staticGlassLayer.renderEffect = null
                                    staticGlassLayer.record(layerDensity, LayoutDirection.Ltr, layerSize) {
                                        withTransform({ translate(outer.originX.toFloat(), outer.originY.toFloat()) }) {
                                            drawLayer(pillLensLayer)
                                        }
                                    }
                                    outerPillState[0] = true
                                }
                            } catch (_: Throwable) {
                                outerPillState[0] = false
                            }
                        }
                        // 成功时是最终 FlClash pill；失败时是子节点录制的旧 Backdrop 兜底。
                        drawLayer(staticGlassLayer)
                    }
                    // 外栏（或失败时的旧 Backdrop）已在子树之前画好；现在让 platter/hover/图标等叠上去。
                    drawContent()
                    if (useAgsLens && host != null && contentHost != null) {
                        val fullW = barWidth.toFloat().takeIf { it > 0f } ?: with(density) { DOCK_FALLBACK_WIDTH.dp.toPx() }
                        val fullH = barHeight.toFloat().takeIf { it > 0f } ?: with(density) { 62.dp.toPx() }
                        val amount = liquidPresentationAmount(lift.value, REST_LIQUID_AMOUNT)
                        val g = dockLensGeometry(
                            barWidth = fullW,
                            barHeight = fullH,
                            position = lens.value,
                            target = lensTarget.value,
                            lift = amount,
                            cellPx = cellPx(),
                            padPx = padPx(),
                            density = density.density,
                            lastIndex = lastIndex,
                        )
                        val bounds = Rect(g.left, g.top, g.left + g.width, g.top + g.height)
                        // FlClash `_GlassLens`：目的地站在镜片之上，它只弯底栏自身的玻璃。
                        // 正常图标先直接画在底栏上；GlassLens 读取底栏材质输入，不读取图标或字形。
                        if (!outerPillState[0]) drawLayer(staticGlassLayer)
                        drawLayer(normalItemsLayer)
                        // 外栏 AGSL 成功时，GlassLens 直接读取外栏的原始 sharp/haze 输入并自行染 tint/调饱和，
                        // 不再读取已经画好 rim/hairline 的最终外栏像素；否则外栏的上下描边会被二次折射成两条横线。
                        val cleanLensInput = useAgsPill && outerPillState[0]
                        val placement = host.compose(
                            lensLayer = liquidLensLayer,
                            barLayer = if (cleanLensInput) pillInputLayer else staticGlassLayer,
                            bounds = bounds,
                            density = density.density,
                            dark = tokens.dark,
                            lift = lift.value,
                            restAmount = REST_LIQUID_AMOUNT,
                            // 镜片打磨：略深凸面折射 + 更亮的边缘高光与发丝线，让滑块像一颗鼓起的玻璃胶囊。
                            refractionDp = -5.2f,
                            bevelDp = 6.2f,
                            rimStrength = if (tokens.dark) 0.42f else 0.80f,
                            hairlineShare = 0.48f,
                            endShade = 0.06f,
                            rimBlurDp = 1.9f,
                            dispersionDp = LENS_DISPERSION_DP,
                            saturation = if (cleanLensInput) {
                                if (tokens.dark) 1.925f else 2.1f
                            } else {
                                1f
                            },
                            tint = if (cleanLensInput) {
                                floatArrayOf(pillTint.red, pillTint.green, pillTint.blue, pillTint.alpha)
                            } else {
                                null
                            },
                            tintContrast = if (cleanLensInput) {
                                if (tokens.dark) -0.4f else 0.4f
                            } else {
                                0f
                            },
                        )
                        if (placement != null) {
                            withTransform({ translate(placement.originX.toFloat(), placement.originY.toFloat()) }) {
                                drawLayer(liquidLensLayer)
                                // 镜片打磨：内圈顶部柔光 + 底部淡内阴影 + 上缘高光弧，补足玻璃的鼓胀感。
                                val radius = g.height / 2f
                                val lensPath = Path().apply {
                                    addRoundRect(RoundRect(0f, 0f, g.width, g.height, CornerRadius(radius)))
                                }
                                clipPath(lensPath) {
                                    drawRect(
                                        brush = Brush.verticalGradient(
                                            listOf(
                                                Color.White.copy(alpha = if (tokens.dark) 0.20f else 0.30f),
                                                Color.White.copy(alpha = 0.05f),
                                                Color.Transparent,
                                                Color.Black.copy(alpha = if (tokens.dark) 0.10f else 0.045f),
                                            ),
                                            startY = 0f,
                                            endY = g.height.coerceAtLeast(1f),
                                        )
                                    )
                                }
                                val arcInset = 1.4.dp.toPx()
                                drawArc(
                                    brush = Brush.horizontalGradient(
                                        listOf(Color.White.copy(alpha = 0.58f), Color.White.copy(alpha = 0.10f))
                                    ),
                                    startAngle = 198f,
                                    sweepAngle = 144f,
                                    useCenter = false,
                                    topLeft = Offset(arcInset, arcInset),
                                    size = Size((g.width - arcInset * 2f).coerceAtLeast(0f), (g.height - arcInset * 2f).coerceAtLeast(0f)),
                                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round),
                                )
                            }
                        }
                        // 第二块镜片：只读透明底的 116% 主色字形层，正深度 14dp / bevel 11.2dp /
                        // 色散 3.6dp，dark brightness 1.33，rim=hairline=endShade=0（LiquidGlassStyle.lensContent）。
                        // 主色已按 1.33 预除；静止基线小于 1 时把传入的暗色系数反向补偿，
                        // 让 host 计算出的最终 brightness 恒为 1.33，选中字形在静止与按下都回到 Zuto 原主色。
                        val contentDarkBrightness = if (tokens.dark) {
                            1f + 0.33f / amount.coerceAtLeast(0.01f)
                        } else {
                            1f
                        }
                        val contentPlacement = contentHost.compose(
                            lensLayer = contentLensLayer,
                            barLayer = tintedItemsLayer,
                            bounds = bounds,
                            density = density.density,
                            dark = tokens.dark,
                            lift = lift.value,
                            restAmount = REST_LIQUID_AMOUNT,
                            refractionDp = 14f,
                            bevelDp = 11.2f,
                            dispersionDp = LENS_CONTENT_DISPERSION_DP,
                            rimStrength = 0f,
                            rimWidthDp = 1.1f,
                            hairlineShare = 0f,
                            endShade = 0f,
                            darkBrightness = contentDarkBrightness,
                            saturation = 1f,
                            rimBlurDp = 2.5f,
                            ground = floatArrayOf(tokens.nav.red, tokens.nav.green, tokens.nav.blue),
                        )
                        if (contentPlacement != null) {
                            withTransform({ translate(contentPlacement.originX.toFloat(), contentPlacement.originY.toFloat()) }) {
                                drawLayer(contentLensLayer)
                            }
                        }
                    }
                    val g = glow.value
                    // FlClash 的按压光已进入外栏 shader（uGlow）；只有旧降级外栏才继续用 Zuto 的叠加径向光。
                    if (g > 0.001f && !(useAgsPill && outerPillState[0])) {
                        val strength = 0.06f * g * g
                        val reach = 28.dp.toPx() * (1f + 3f * spread.value)
                        val clip = Path().apply {
                            addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(31.dp.toPx())))
                        }
                        clipPath(clip) {
                            drawRect(
                                brush = Brush.radialGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = strength.coerceIn(0f, 1f)),
                                        Color.White.copy(alpha = (strength * 0.30f).coerceIn(0f, 1f)),
                                        Color.Transparent,
                                    ),
                                    center = glowAt.value,
                                    radius = reach.coerceAtLeast(1f),
                                ),
                                blendMode = BlendMode.Plus,
                            )
                            if (g > 0.01f) {
                                drawRect(Color.White.copy(alpha = strength * 0.70f), blendMode = BlendMode.Plus)
                            }
                        }
                    }
                }
                .testTag("settings-dock"),
        ) {
            // 1) Backdrop 玻璃底栏（静态材质）
            Box(
                modifier = Modifier.matchParentSize()
                    .drawWithContent {
                        if (useAgsPill) {
                            // 父节点 drawBehind 已成功画完 FlClash pill 时，这里不能再画旧 Backdrop；
                            // 只有父节点本帧失败（例如页面捕获尚未附着）才画旧材质兜底。
                            if (!outerPillState[0]) {
                                val source = this
                                try {
                                    staticGlassLayer.renderEffect = null
                                    staticGlassLayer.record(size.toIntSize()) { source.drawContent() }
                                    drawLayer(staticGlassLayer)
                                } catch (_: Throwable) {
                                    source.drawContent()
                                }
                            }
                        } else if (useAgsLens) {
                            // 无原始页面捕获时：旧 Backdrop 录进 GlassLens 的输入兜底。
                            val source = this
                            staticGlassLayer.record(size.toIntSize()) { source.drawContent() }
                        } else {
                            drawContent()
                        }
                    }
                    .backdropGlass(
                    fill = tokens.nav,
                    dark = tokens.dark,
                    kind = BackdropGlassKind.Capsule,
                    corner = 31.dp,
                    floating = true,
                    tintAlphaBoost = 1.08f,
                    backdropOverride = LocalFlGlassDockBackdrop.current,
                )
            )
            // 2) 移动的液态透镜，位于玻璃底栏之上、图标文字之下。
            // 有真实捕获底图时，移动透镜不再用渐变假色：它同样读取首页捕获层，经过 blur + lens
            // 实际折射下方滚动内容；动态 Goo 轮廓由 clipPath 裁出。无捕获时退回暖中性渐变。
            fun movingLensRect(w: Float, h: Float): Rect {
                val cell = cellPx()
                val diff = lensTarget.value - lens.value
                val jelly = (diff * 0.30f).coerceIn(-0.16f, 0.24f)
                val growth = with(density) { 5.dp.toPx() } * 2f * lift.value.coerceIn(0f, 1.2f)
                val restWidth = cell + with(density) { 1.dp.toPx() }
                val baseHeight = with(density) { 44.dp.toPx() }
                val lensWidth = (restWidth + growth) * (1f + jelly)
                val lensHeight = (baseHeight + growth) * (1f - jelly * 1.4f)
                val cx = centerOf(lens.value.coerceIn(-0.25f, lastIndex + 0.25f))
                val left = cx - lensWidth / 2f
                val top = (h - lensHeight) / 2f
                return Rect(left, top, left + lensWidth, top + lensHeight)
            }
            fun movingLensOutline(w: Float, h: Float): Path {
                val cell = cellPx()
                val diff = lensTarget.value - lens.value
                val jelly = (diff * 0.30f).coerceIn(-0.16f, 0.24f)
                val growth = with(density) { 5.dp.toPx() } * 2f * lift.value.coerceIn(0f, 1.2f)
                val restWidth = cell + with(density) { 1.dp.toPx() }
                val baseHeight = with(density) { 44.dp.toPx() }
                val lensWidth = (restWidth + growth) * (1f + jelly)
                val lensHeight = (baseHeight + growth) * (1f - jelly * 1.4f)
                val cx = centerOf(lens.value.coerceIn(-0.25f, lastIndex + 0.25f))
                val left = cx - lensWidth / 2f
                val top = (h - lensHeight) / 2f
                val motionAmount = abs(diff).coerceIn(0f, 1f)
                val gooStrength = ((motionAmount - 0.06f) / 0.34f).coerceIn(0f, 1f)
                val mainRect = Rect(left, top, left + lensWidth, top + lensHeight)
                return if (gooStrength > 0.01f) {
                    val trailCx = centerOf(gooOrigin.coerceIn(0f, lastIndex.toFloat()))
                    val trailW = lensWidth * 0.34f * gooStrength
                    val trailH = lensHeight * 0.44f * gooStrength
                    val trailRect = Rect(
                        trailCx - trailW / 2f, h / 2f - trailH / 2f,
                        trailCx + trailW / 2f, h / 2f + trailH / 2f,
                    )
                    FlGooGeometry.outline(
                        listOf(FlGooBlob(trailRect), FlGooBlob(mainRect)).sortedBy { it.rect.center.x },
                        blend = cell * 0.42f * gooStrength,
                    )
                } else {
                    Path().apply { addRoundRect(RoundRect(mainRect, CornerRadius(lensHeight / 2f))) }
                }
            }
            // 静止选中项不再绘制 FlClash `_Lens` 纯色底片：由父节点常驻的 AGSL 液态镜片负责。
            // FlClash `_HoverHighlight`：悬停项上方的 onSurface 8% 胶囊，宽度取静止 lensAt，
            // 位置取 hover 弹簧的 `_leanAt`（向指针倾 20%）；透明度走独立 fade spring。
            // 在图标与抬起的透镜之下绘制，所以只作为玻璃下方的柔和高亮，不盖文字。
            Box(
                modifier = Modifier.matchParentSize().drawBehind {
                    val show = hoverShow.value.coerceIn(0f, 1f)
                    if (show > 0.001f) {
                        val width = cellPx() + 1.dp.toPx()
                        val center = centerOf(hoverHighlight.value)
                        drawRoundRect(
                            color = tokens.onSurface.copy(alpha = HOVER_ALPHA * show),
                            topLeft = Offset(center - width / 2f, 0f),
                            size = androidx.compose.ui.geometry.Size(width, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    }
                }
            )
            // 旧 Backdrop 透镜仅在没有 AGSL 的 API 32 / 初始化失败时保留为降级路径。
            if (capturedLensBackdrop != null && !useAgsLens) {
                // 关键：折射节点必须真正等于移动胶囊的布局边界，AGSL lens 的 SDF 才会贴合它的弧边。
                // 之前节点是整条底栏，移动胶囊只是裁出来的中央区域，离 lens 边界很远，所以几乎不弯。
                val fullW = barWidth.toFloat().takeIf { it > 0f } ?: with(density) { DOCK_FALLBACK_WIDTH.dp.toPx() }
                val fullH = barHeight.toFloat().takeIf { it > 0f } ?: with(density) { 62.dp.toPx() }
                val lensPx = movingLensRect(fullW, fullH)
                val lensOffsetX = with(density) { lensPx.left.toDp() }
                val lensOffsetY = with(density) { lensPx.top.toDp() }
                val lensWidthDp = with(density) { lensPx.width.toDp() }
                val lensHeightDp = with(density) { lensPx.height.toDp() }
                Box(
                    modifier = Modifier
                        .offset(x = lensOffsetX, y = lensOffsetY)
                        .size(width = lensWidthDp, height = lensHeightDp)
                        .drawWithContent {
                            val outline = Path().apply {
                                addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(size.height / 2f)))
                            }
                            drawContent()
                            // 暖白受光边，避免强调色把真实折射层染蓝。
                            val liftNow = lift.value.coerceIn(0f, 1f)
                            drawPath(
                                path = outline,
                                brush = Brush.linearGradient(
                                    colors = listOf(
                                        Color.White.copy(alpha = 0.82f),
                                        Color(0xFFFFF4E4).copy(alpha = 0.42f + 0.16f * liftNow),
                                        Color.White.copy(alpha = 0.30f),
                                    ),
                                    start = Offset.Zero,
                                    end = Offset(size.width, size.height),
                                ),
                                style = Stroke(width = 1.1.dp.toPx()),
                            )
                        }
                        .drawBackdrop(
                            backdrop = capturedLensBackdrop,
                            // 50% 圆角让 AGSL 看到真实胶囊弧面；节点本身也只占透镜的大小。
                            shape = { RoundedCornerShape(50) },
                            effects = {
                                colorControls(
                                    brightness = if (tokens.dark) 0.10f else 0.035f,
                                    contrast = 1.06f,
                                    saturation = 0.96f,
                                )
                                // 折射透镜保持清透：只轻微柔化，不做厚重磨砂。
                                blur(1.1.dp.toPx())
                                val liftNow = lift.value.coerceIn(0f, 1f)
                                // 弧边向内较大范围弯曲取样：放大/位移靠近边缘最强，中心保持通透。
                                val refractionHeight = (size.height * (0.34f + 0.10f * liftNow))
                                lens(
                                    refractionHeight = refractionHeight,
                                    refractionAmount = refractionHeight * 1.55f,
                                    depthEffect = true,
                                    chromaticAberration = false,
                                )
                            },
                            highlight = null,
                            shadow = null,
                            innerShadow = null,
                            onDrawSurface = {
                                val liftNow = lift.value.coerceIn(0f, 1f)
                                // 只保留很轻的暖色染色和顶部受光，让折射纹理能看见；不再靠厚奶油底显形。
                                drawRect(
                                    Color(0xFFFFF7EA).copy(
                                        alpha = if (tokens.dark) 0.095f + 0.025f * liftNow else 0.19f + 0.035f * liftNow,
                                    )
                                )
                                drawRect(
                                    tokens.primary.copy(
                                        alpha = if (tokens.dark) 0.075f + 0.025f * liftNow else 0.065f + 0.02f * liftNow,
                                    )
                                )
                                drawRect(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = if (tokens.dark) 0.12f + 0.04f * liftNow else 0.26f + 0.04f * liftNow),
                                            Color.White.copy(alpha = if (tokens.dark) 0.025f else 0.055f),
                                            Color.Transparent,
                                        ),
                                        startY = 0f,
                                        endY = size.height.coerceAtLeast(1f),
                                    )
                                )
                                // 动态镜面反射：跟着滑动方向/速度偏移、拉长、变亮，回弹时倒退收窄。
                                val diffNow = (lensTarget.value - lens.value).coerceIn(-1f, 1f)
                                drawFlGlassMovingReflection(
                                    dark = tokens.dark,
                                    // 清透折光为主，滑过高光更克制，避免白亮斑盖过弯曲内容。
                                    energy = 0.54f + 0.30f * liftNow + 0.12f * abs(diffNow),
                                    bounds = Rect(0f, 0f, size.width, size.height),
                                    motion = abs(diffNow),
                                    direction = diffNow,
                                )
                            },
                        ),
                )
            }
            if (capturedLensBackdrop != null && !useAgsLens) {
                // 拖尾仍是真实的 Goo 并集；主体由上面的独立折光节点绘制，这里仅给快速拖动的尾滴和颈部加清透材质。
                val motionNow = abs(lensTarget.value - lens.value).coerceIn(0f, 1f)
                val tailStrength = ((motionNow - 0.06f) / 0.34f).coerceIn(0f, 1f)
                if (tailStrength > 0.01f) {
                    Box(Modifier.matchParentSize().drawBehind {
                        val outline = movingLensOutline(size.width, size.height)
                        drawPath(
                            path = outline,
                            brush = Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.10f * tailStrength),
                                    Color(0xFFFFE1B8).copy(alpha = 0.12f * tailStrength),
                                ),
                                start = Offset.Zero,
                                end = Offset(size.width, size.height),
                            ),
                        )
                        drawPath(outline, color = Color.White.copy(alpha = 0.28f + 0.28f * tailStrength), style = Stroke(1.1.dp.toPx()))
                    })
                }
            }
            if (capturedLensBackdrop == null) {
            Box(
                modifier = Modifier.matchParentSize().drawBehind {
                        val w = size.width
                        val h = size.height
                        if (w <= 0f || count <= 0) return@drawBehind
                        val cell = cellPx()
                        val pad = padPx()
                        val diff = lensTarget.value - lens.value
                        val jelly = (diff * 0.30f).coerceIn(-0.16f, 0.24f)
                        val growth = 5.dp.toPx() * 2f * lift.value.coerceIn(0f, 1.2f)
                        val restWidth = cell + 1.dp.toPx()
                        val baseHeight = 44.dp.toPx()
                        val lensWidth = (restWidth + growth) * (1f + jelly)
                        val lensHeight = (baseHeight + growth) * (1f - jelly * 1.4f)
                        val cx = centerOf(lens.value.coerceIn(-0.25f, lastIndex + 0.25f))
                        val left = cx - lensWidth / 2f
                        val top = (h - lensHeight) / 2f
                        val liftNow = lift.value.coerceIn(0f, 1f)
                        val primary = tokens.primary
                        val fill = if (tokens.dark) {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.17f + 0.06f * liftNow),
                                    primary.copy(alpha = 0.24f + 0.05f * liftNow),
                                    Color.White.copy(alpha = 0.10f),
                                ),
                                start = Offset(left, top),
                                end = Offset(left + lensWidth, top + lensHeight),
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.78f + 0.10f * liftNow),
                                    primary.copy(alpha = 0.12f + 0.04f * liftNow),
                                    Color.White.copy(alpha = 0.50f),
                                ),
                                start = Offset(left, top),
                                end = Offset(left + lensWidth, top + lensHeight),
                            )
                        }
                        val radius = CornerRadius(lensHeight / 2f)
                        // 真 Goo 轮廓：主胶囊 + 起点尾滴。尾滴随运动差缩小；两者距离合适时
                        // FlGooGeometry 生成切线连续的粘液颈并做 Path 并集，而不是画两个叠在一起的圆。
                        val motionAmount = abs(diff).coerceIn(0f, 1f)
                        val gooStrength = ((motionAmount - 0.06f) / 0.34f).coerceIn(0f, 1f)
                        val mainRect = Rect(left, top, left + lensWidth, top + lensHeight)
                        val outline = if (gooStrength > 0.01f) {
                            val trailCx = centerOf(gooOrigin.coerceIn(0f, lastIndex.toFloat()))
                            val trailW = lensWidth * 0.34f * gooStrength
                            val trailH = lensHeight * 0.44f * gooStrength
                            val trailRect = Rect(
                                trailCx - trailW / 2f, h / 2f - trailH / 2f,
                                trailCx + trailW / 2f, h / 2f + trailH / 2f,
                            )
                            FlGooGeometry.outline(
                                listOf(FlGooBlob(trailRect), FlGooBlob(mainRect)).sortedBy { it.rect.center.x },
                                blend = cell * 0.42f * gooStrength,
                            )
                        } else {
                            Path().apply {
                                addRoundRect(RoundRect(mainRect, radius))
                            }
                        }
                        drawPath(outline, brush = fill)
                        val rim = if (tokens.dark) {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.78f),
                                    primary.copy(alpha = 0.42f + 0.2f * liftNow),
                                    Color.White.copy(alpha = 0.28f),
                                ),
                                start = Offset(left, top),
                                end = Offset(left + lensWidth, top + lensHeight),
                            )
                        } else {
                            Brush.linearGradient(
                                colors = listOf(
                                    Color.White,
                                    primary.copy(alpha = 0.42f + 0.15f * liftNow),
                                    Color.White.copy(alpha = 0.88f),
                                ),
                                start = Offset(left, top),
                                end = Offset(left + lensWidth, top + lensHeight),
                            )
                        }
                        drawPath(outline, brush = rim, style = Stroke(width = 1.1.dp.toPx()))
                        if (liftNow > 0.02f) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.16f * liftNow),
                                topLeft = Offset(left + 2.dp.toPx(), top + 1.4.dp.toPx()),
                                size = androidx.compose.ui.geometry.Size(lensWidth - 4.dp.toPx(), lensHeight * 0.42f),
                                cornerRadius = CornerRadius(lensHeight * 0.23f),
                            )
                        }
                        // 非捕获/低版本回退透镜也有同一条随滑动方向与速度变化的高光反射。
                        drawFlGlassMovingReflection(
                            dark = tokens.dark,
                            energy = 0.72f + 0.40f * liftNow + 0.16f * abs(diff),
                            bounds = mainRect,
                            motion = abs(diff).coerceIn(0f, 1f),
                            direction = diff.coerceIn(-1f, 1f),
                        )
                    }
            )
            }
            // 3) 正常图标 + 文字（原色，不放大）。AGSL 路径始终只录进 normalItemsLayer，
            // 父节点会把它裁到透镜外；透镜内的副本由下一层负责。非 AGSL 回退仍保留旧的 proximity 放大。
            Row(
                modifier = Modifier
                    .drawWithContent {
                        if (useAgsLens) {
                            val source = this
                            try {
                                normalItemsLayer.record(size.toIntSize()) { source.drawContent() }
                                // 始终由父节点在液态镜片之前统一叠回，避免静止与按下走两套排序。
                            } catch (_: Throwable) {
                                // 录制失败不黑屏：直接画原图标，父节点仍会画玻璃与透镜。
                                source.drawContent()
                            }
                        } else {
                            drawContent()
                        }
                    }
                    .fillMaxSize()
                    .padding(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    val on = index == safeSelected
                    val color = if (on) tokens.primary else tokens.onSurfaceVariant
                    val interaction = remember { MutableInteractionSource() }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                if (!useAgsLens) {
                                    val proximity = (1f - abs(lens.value - index)).coerceIn(0f, 1f)
                                    val influence = proximity * lift.value.coerceIn(0f, 1.15f)
                                    val s = 1f + 0.13f * influence
                                    scaleX = s
                                    scaleY = s
                                    translationY = -1.dp.toPx() * influence
                                } else {
                                    // 对应 FlClash `_LensTint(part: outside)` 的 rest 副本：不缩放、不位移。
                                    scaleX = 1f
                                    scaleY = 1f
                                    translationY = 0f
                                }
                            }
                            .clip(RoundedCornerShape(27.dp))
                            .selectable(
                                selected = on,
                                interactionSource = interaction,
                                indication = null,
                                enabled = true,
                                role = Role.Tab,
                                onClick = { currentOnSelect(index) },
                            ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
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
            // 4) FlClash `_LensTint(part: inside)`：每个目的地都以主色重新绘制，
            // 并绕各自格子中心放大 1 + 0.16*lift；只录进透明层，由 LensContent 正深度镜片读取/折射。
            Row(
                modifier = Modifier
                    .drawWithContent {
                        if (useAgsLens) {
                            val source = this
                            try {
                                tintedItemsLayer.record(size.toIntSize()) { source.drawContent() }
                            } catch (_: Throwable) {
                                // 副本层失败只会少一次着色，不影响正常图标与玻璃。
                            }
                        }
                    }
                    .fillMaxSize()
                    .padding(4.dp)
                    .clearAndSetSemantics {},
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEachIndexed { index, item ->
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .graphicsLayer {
                                val s = 1f + 0.13f * liquidPresentationAmount(lift.value, REST_LIQUID_AMOUNT)
                                scaleX = s
                                scaleY = s
                                // FlClash `_RenderLensTint._motion` 的 hover parallax：
                                // 光标落在该格半格内时，副本再向指针横移 offset * .2 * .5 格。
                                val offset = hover.position - index
                                val parallax = if (hover.active && abs(offset) <= 0.5f) {
                                    offset * HOVER_MAGNET * HOVER_PARALLAX
                                } else {
                                    0f
                                }
                                translationX = parallax * cellPx()
                            },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center,
                    ) {
                        Icon(item.icon, contentDescription = null, tint = lensPrimary, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.height(1.dp))
                        Text(
                            item.label,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            color = lensPrimary,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

private class DockGesture {
    var pressX = 0f
    var dragging = false
    var pressedIndex = 0
    var lastReportedIndex = 0
}
