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
import android.os.Build
import androidx.compose.animation.core.Animatable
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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.unit.toIntSize
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** 底栏宽度未测量前（首帧）用于初始透镜定位。 */
private const val DOCK_FALLBACK_WIDTH = 360f

/** 松手后的速度投影时长（上游 _flingProjection = 100ms）。 */
private const val FLING_PROJECTION_SECONDS = 0.1f

/** hover 高亮最多向光标偏 20%；图标视差再乘 0.5（上游 _hoverMagnet/_hoverParallax）。 */
private const val HOVER_MAGNET = 0.2f
private const val HOVER_PARALLAX = 0.5f
private const val HOVER_SWELL = 0.4f
private const val HOVER_ALPHA = 0.08f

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
 * 与上游 _DockLayout.lensRect 同构：静止宽 = 格宽 + 10dp，抬起时宽高各 +16dp，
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
    val jelly = ((target - position) * 0.24f).coerceIn(-0.15f, 0.20f)
    val growth = 8f * density * 2f * lift.coerceIn(0f, 1.2f)
    val restWidth = cellPx + 10f * density
    val baseHeight = 54f * density
    val width = (restWidth + growth) * (1f + jelly)
    val height = (baseHeight + growth) * (1f - jelly * 1.4f)
    val centerX = padPx + cellPx * (position.coerceIn(-0.25f, lastIndex + 0.25f) + 0.5f)
    return DockLensGeometry(centerX - width / 2f, (barHeight - height) / 2f, width, height)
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
    val currentOnSelect by rememberUpdatedState(onSelect)
    val currentSelected by rememberUpdatedState(safeSelected)
    var barWidth by remember { mutableIntStateOf(0) }
    var barHeight by remember { mutableIntStateOf(0) }
    val lens = remember { Animatable(safeSelected.toFloat()) }
    val lensTarget = remember { mutableStateOf(safeSelected.toFloat()) }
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

    fun padPx(): Float = with(density) { 4.dp.toPx() }
    fun innerWidthPx(): Float = if (barWidth > 0) barWidth.toFloat() else with(density) { DOCK_FALLBACK_WIDTH.dp.toPx() } - padPx() * 2f
    fun cellPx(): Float = innerWidthPx() / count
    fun centerOf(position: Float): Float = padPx() + cellPx() * (position + 0.5f)
    fun positionAt(x: Float): Float = (x - padPx() - cellPx() / 2f) / cellPx().coerceAtLeast(1f)
    fun indexAt(x: Float): Int = positionAt(x).roundToInt().coerceIn(0, lastIndex)

    fun moveLens(target: Float, spec: androidx.compose.animation.core.AnimationSpec<Float>) {
        lensTarget.value = target
        jobs[0]?.cancel()
        jobs[0] = scope.launch { lens.animateTo(target, spec) }
    }

    fun pressAt(x: Float) {
        val idx = indexAt(x)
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
                glow.animateTo(1f, FlGlassMotion.glowIn)
            } else {
                glow.snapTo(1f)
            }
        }
        jobs[3]?.cancel()
        jobs[3] = scope.launch { lift.animateTo(1f, if (motion) FlGlassMotion.lift else snapSpring()) }
    }

    fun dragTo(x: Float) {
        val raw = positionAt(x)
        val position = when {
            raw < 0f -> FlGlassMotion.rubberBand(raw, 0.35f)
            raw > lastIndex -> lastIndex + FlGlassMotion.rubberBand(raw - lastIndex, 0.35f)
            else -> raw
        }
        // 指针可能每帧都来：不能每帧 cancel/重启 Animatable（首帧无位移会饿死）。
        // 用一阶跟随逼近高刚度 _followSpring，保留少量滞后形成果冻拉伸，松手再交给旅行弹簧。
        val current = lens.value
        val next = current + (position - current) * (if (motion) 0.46f else 1f)
        lensTarget.value = position
        jobs[0]?.cancel()
        jobs[0] = scope.launch { lens.snapTo(next) }
        glowAt.value = Offset(x.coerceIn(0f, barWidth.coerceAtLeast(1).toFloat()), barHeight.coerceAtLeast(1) * 0.5f)
        val overshoot = x - x.coerceIn(0f, barWidth.coerceAtLeast(1).toFloat())
        val limit = minOf(barWidth.coerceAtLeast(1), barHeight.coerceAtLeast(1)) * (7f / 32f)
        val targetStretch = FlGlassMotion.rubberBand(overshoot, limit)
        val currentStretch = stretch.value
        val nextStretch = currentStretch + (targetStretch - currentStretch) * (if (motion) 0.5f else 1f)
        jobs[4]?.cancel()
        jobs[4] = scope.launch { stretch.snapTo(nextStretch) }
    }

    fun release(wasDragging: Boolean) {
        val targetIndex = if (wasDragging) indexAt(centerOf(lens.value)) else gesture.pressedIndex
        dragging = false
        gesture.dragging = false
        moveLens(targetIndex.toFloat(), if (motion) FlGlassMotion.travel else snapSpring())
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
            if (lift.value < 0.975f) lift.animateTo(1f, FlGlassMotion.lift)
            // FlClash：透镜完全抬起并滑到目的地后才放下，轻点也会先弹起来再落回。
            while (lift.value < 0.975f || abs(lens.value - lensTarget.value) > 0.04f) delay(16)
            lift.animateTo(0f, FlGlassMotion.lift)
        }
    }

    LaunchedEffect(safeSelected) {
        if (!dragging) {
            val target = safeSelected.toFloat()
            if (abs(lensTarget.value - target) > 0.001f || abs(lens.value - target) > 0.001f) {
                moveLens(target, if (motion) FlGlassMotion.travel else snapSpring())
            }
        }
    }

    // FlClash 式透镜的真实输入：整条静态玻璃底栏连同图标文字一起录进 barLayer，
    // 再让 AGSL RenderEffect 对这层像素做凸面位移、红蓝分光与受光/暗线。
    // API 33+ 可用时不再走 Kyant Backdrop.lens；API 32 或着色器编译失败仍保留旧路径。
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
    val useAgsLens = capturedLensBackdrop != null && liquidGlassHost != null
    // FlClash 的抬起镜片压在选中项上时，选中的图标/文字由第二块 LensContent 单独渲染；
    // Zuto 只有一块镜片，所以只有抬起且镜片已离开原选中项（开始滑行/甩向新项）时才切成
    // 真正的 AGSL 棱镜；按住不动或落回选中项时显示原有暖色选中底片，避免选中内容被分光或泛白。
    // 用 derivedStateOf 只在跨过阈值时改变绘制分支，不随弹簧每帧重组整个底栏。
    val lensRaised by remember(safeSelected) {
        derivedStateOf { lift.value > 0.02f && abs(lens.value - safeSelected) > 0.14f }
    }
    val liquidBarLayer = rememberGraphicsLayer()
    val liquidLensLayer = rememberGraphicsLayer()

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
                    val s = 1f + swell.value * FlGlassMotion.growthOf(sideDp)
                    val pull = stretch.value
                    scaleX = s * (1f + abs(pull) / width * 0.5f)
                    scaleY = s
                    translationX = pull
                }
                .pointerInput(count, motion) {
                    if (count <= 0) return@pointerInput
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val startX = down.position.x
                        pressAt(startX)
                        gesture.lastReportedIndex = gesture.pressedIndex
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) {
                                if (gesture.dragging) change.consume()
                                release(gesture.dragging)
                                break
                            }
                            val x = change.position.x
                            if (!gesture.dragging && abs(x - startX) > viewConfiguration.touchSlop) {
                                gesture.dragging = true
                                dragging = true
                            }
                            if (gesture.dragging) {
                                change.consume()
                                val hoverIndex = indexAt(x)
                                if (hoverIndex != gesture.lastReportedIndex) {
                                    gesture.lastReportedIndex = hoverIndex
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                                dragTo(x)
                            }
                        }
                    }
                }
                .drawWithContent {
                    drawContent()
                    val host = liquidGlassHost
                    if (useAgsLens && lensRaised && host != null) {
                        val fullW = barWidth.toFloat().takeIf { it > 0f } ?: with(density) { DOCK_FALLBACK_WIDTH.dp.toPx() }
                        val fullH = barHeight.toFloat().takeIf { it > 0f } ?: with(density) { 62.dp.toPx() }
                        val g = dockLensGeometry(
                            barWidth = fullW,
                            barHeight = fullH,
                            position = lens.value,
                            target = lensTarget.value,
                            lift = lift.value,
                            cellPx = cellPx(),
                            padPx = padPx(),
                            density = density.density,
                            lastIndex = lastIndex,
                        )
                        val bounds = Rect(g.left, g.top, g.left + g.width, g.top + g.height)
                        // FlClash 把选中项交给第二块 LensContent 着色器，不再让抬起的 GlassLens 对它分光/提亮。
                        // Zuto 只保留一块抬起的镜片：只要它的视野还压着选中项的图标/文字，就衰减色散和暗色提亮
                        // （几何剖面位移仍在）；完全越过选中项后恢复 FlClash 的完整 6.5dp 红蓝分离。
                        val selectedCenter = centerOf(safeSelected.toFloat())
                        val selectedHalfWidth = 18.dp.toPx()
                        val selectedOverlap = (
                            (minOf(g.left + g.width, selectedCenter + selectedHalfWidth) -
                                maxOf(g.left, selectedCenter - selectedHalfWidth)) /
                                (selectedHalfWidth * 2f)
                            ).coerceIn(0f, 1f)
                        val dispersionScale = 1f - 0.94f * selectedOverlap
                        val placement = host.compose(
                            lensLayer = liquidLensLayer,
                            barLayer = liquidBarLayer,
                            pageCapture = capturedLensPage,
                            barCoordinates = dockCoordinates,
                            bounds = bounds,
                            density = density.density,
                            dark = tokens.dark,
                            lift = lift.value,
                            dispersionScale = dispersionScale,
                            selectedOverlap = selectedOverlap,
                        )
                        if (placement != null) {
                            withTransform({ translate(placement.originX.toFloat(), placement.originY.toFloat()) }) {
                                drawLayer(liquidLensLayer)
                            }
                        }
                    }
                    val g = glow.value
                    if (g > 0.001f) {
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
            // AGSL 透镜要把“静态玻璃底栏 + 图标文字”作为同一张真实底图来弯。
            // 这一层只负责把子树录进 liquidBarLayer 再原样画出；低版本/无捕获时直接透传。
            Box(
                modifier = Modifier.matchParentSize().drawWithContent {
                    if (useAgsLens && lensRaised) {
                        try {
                            val source = this
                            liquidBarLayer.record(size.toIntSize()) { source.drawContent() }
                            drawLayer(liquidBarLayer)
                        } catch (_: Throwable) {
                            drawContent()
                        }
                    } else {
                        drawContent()
                    }
                }
            ) {
            // 1) Backdrop 玻璃底栏（静态材质）
            Box(
                modifier = Modifier.matchParentSize()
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
                val jelly = (diff * 0.24f).coerceIn(-0.15f, 0.20f)
                val growth = with(density) { 8.dp.toPx() } * 2f * lift.value.coerceIn(0f, 1.2f)
                val restWidth = cell + with(density) { 10.dp.toPx() }
                val baseHeight = with(density) { 54.dp.toPx() }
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
                val jelly = (diff * 0.24f).coerceIn(-0.15f, 0.20f)
                val growth = with(density) { 8.dp.toPx() } * 2f * lift.value.coerceIn(0f, 1.2f)
                val restWidth = cell + with(density) { 10.dp.toPx() }
                val baseHeight = with(density) { 54.dp.toPx() }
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
            if (capturedLensBackdrop != null && (!useAgsLens || !lensRaised)) {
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
                        val jelly = (diff * 0.24f).coerceIn(-0.15f, 0.20f)
                        val growth = 8.dp.toPx() * 2f * lift.value.coerceIn(0f, 1.2f)
                        val restWidth = cell + 10.dp.toPx()
                        val baseHeight = 54.dp.toPx()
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
            // 3) 图标 + 文字；透镜下的条目光学放大到 116%，对应 _lensMagnify。
            Row(
                modifier = Modifier.fillMaxSize().padding(4.dp),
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
                                val proximity = (1f - abs(lens.value - index)).coerceIn(0f, 1f)
                                val influence = proximity * lift.value.coerceIn(0f, 1.15f)
                                val s = 1f + 0.16f * influence
                                scaleX = s
                                scaleY = s
                                translationY = -1.dp.toPx() * influence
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
            } // end liquidBarLayer recording wrapper
        }
    }
}

private class DockGesture {
    var pressX = 0f
    var dragging = false
    var pressedIndex = 0
    var lastReportedIndex = 0
}
