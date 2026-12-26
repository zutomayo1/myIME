/* 设置中心液态滑条：外层保留 Backdrop 玻璃胶囊，内部自绘轨道与滑块。
 * 手指按下时外层胶囊鼓胀、轨道变粗，滑块胶囊（独立 Backdrop 玻璃层）抬起并带阴影；
 * 拖动时高光跟随滑块、轨道随跟随弹簧的滞后拉宽/压扁（果冻感），松手才 onCommit。
 * 保留水平拖动、点按定位、方向键/PageUp/PageDown、读屏 ProgressBarRangeInfo + SetProgress。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/** 把任意浮点值换算到 0..1，并保证空区间不除零。 */
private fun normOf(raw: Float, range: ClosedFloatingPointRange<Float>): Float {
    val span = (range.endInclusive - range.start).coerceAtLeast(1e-6f)
    return ((raw - range.start) / span).coerceIn(0f, 1f)
}

/** steps 为两端点之间的刻度数：Material3 语义里总区间数 = steps + 1。 */
private fun snapNorm(norm: Float, steps: Int): Float {
    val s = steps.coerceAtLeast(0)
    val n = norm.coerceIn(0f, 1f)
    if (s == 0) return n
    val intervals = s + 1
    return (n * intervals).roundToInt().toFloat() / intervals
}

private fun rawOf(norm: Float, range: ClosedFloatingPointRange<Float>): Float {
    val span = (range.endInclusive - range.start).coerceAtLeast(1e-6f)
    return (range.start + norm.coerceIn(0f, 1f) * span).coerceIn(range.start, range.endInclusive)
}

@Composable
internal fun FlGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val tokens = LocalSettingsTokens.current
    val colors = MaterialTheme.colorScheme
    val motion = rememberSettingsMotionEnabled()
    val scope = rememberCoroutineScope()
    val safeSteps = steps.coerceAtLeast(0)
    val valueState = rememberUpdatedState(value)
    val onChangeState = rememberUpdatedState(onValueChange)
    val onCommitState = rememberUpdatedState(onCommit)
    val shape = RoundedCornerShape(22.dp)
    val thumbShape = RoundedCornerShape(percent = 50)
    val accent = colors.primary

    fun displayNorm(raw: Float): Float = snapNorm(normOf(raw, valueRange), safeSteps)
    val visual = remember { Animatable(displayNorm(value)) }
    var targetNorm by remember { mutableFloatStateOf(displayNorm(value)) }
    var dragging by remember { mutableStateOf(false) }
    var pressing by remember { mutableStateOf(false) }
    var focused by remember { mutableStateOf(false) }
    val press = remember { Animatable(0f) }

    // 外部值（含松手后父组件写回）驱动回弹；拖拽中不抢位置。
    LaunchedEffect(value, valueRange, safeSteps, dragging, motion) {
        if (dragging) return@LaunchedEffect
        val target = displayNorm(value)
        targetNorm = target
        if (motion) visual.animateTo(target, FlGlassMotion.segment) else visual.snapTo(target)
    }
    LaunchedEffect(pressing, motion) {
        if (!motion) {
            press.snapTo(0f)
        } else if (pressing) {
            press.animateTo(1f, FlGlassMotion.lift)
        } else if (press.value > 0.001f) {
            press.animateTo(0f, FlGlassMotion.press)
        }
    }

    val pressNow = press.value.coerceIn(0f, 1f)
    val visualNow = visual.value
    val lag = (targetNorm - visualNow).coerceIn(-0.16f, 0.16f)
    val jelly = lag * 0.55f * (if (dragging) 1f else 0f)
    val stretch = abs(jelly)

    BoxWithConstraints(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                // 按压时玻璃胶囊底鼓起，纵向比横向更明显。
                scaleX = 1f + 0.022f * pressNow
                scaleY = 1f + 0.048f * pressNow
            }
            .backdropGlass(
                fill = tokens.field,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 22.dp,
                tintAlphaBoost = 0.88f,
            )
            .then(if (focused) Modifier.border(1.5.dp, accent, shape) else Modifier)
            .clip(shape)
            .semantics {
                if (!enabled) disabled()
                progressBarRangeInfo = ProgressBarRangeInfo(
                    current = rawOf(snapNorm(normOf(valueState.value, valueRange), safeSteps), valueRange),
                    range = valueRange,
                    steps = safeSteps,
                )
                setProgress { target ->
                    if (!enabled) {
                        false
                    } else {
                        val n = snapNorm(normOf(target, valueRange), safeSteps)
                        val raw = rawOf(n, valueRange)
                        targetNorm = n
                        scope.launch {
                            if (motion) visual.animateTo(n, FlGlassMotion.segment) else visual.snapTo(n)
                        }
                        onChangeState.value(raw)
                        onCommitState.value(raw)
                        true
                    }
                }
            }
            .onFocusChanged { focused = it.isFocused }
            .onKeyEvent { event ->
                if (!enabled) return@onKeyEvent false
                val handled = when (event.key) {
                    Key.DirectionLeft, Key.DirectionRight, Key.DirectionUp, Key.DirectionDown,
                    Key.PageUp, Key.PageDown -> true
                    else -> false
                }
                if (!handled) return@onKeyEvent false
                if (event.type == KeyEventType.KeyDown) {
                    val step = if (safeSteps > 0) 1f / (safeSteps + 1) else 1f / 20f
                    val current = displayNorm(valueState.value)
                    val next = when (event.key) {
                        Key.DirectionRight, Key.DirectionUp -> current + step
                        Key.DirectionLeft, Key.DirectionDown -> current - step
                        Key.PageUp -> current + step * 5f
                        Key.PageDown -> current - step * 5f
                        else -> current
                    }
                    val n = snapNorm(next, safeSteps)
                    val raw = rawOf(n, valueRange)
                    val changed = raw != valueState.value
                    targetNorm = n
                    scope.launch {
                        if (motion) visual.animateTo(n, FlGlassMotion.segment) else visual.snapTo(n)
                    }
                    if (changed) {
                        onChangeState.value(raw)
                        onCommitState.value(raw)
                    }
                }
                true
            }
            .focusable(enabled = enabled)
            .pointerInput(enabled, valueRange, safeSteps, motion) {
                if (!enabled) return@pointerInput
                val insetPx = 14.dp.toPx()
                val touchSlop = viewConfiguration.touchSlop
                fun normAt(x: Float): Float {
                    val usable = (size.width - insetPx * 2f).coerceAtLeast(1f)
                    return ((x - insetPx) / usable).coerceIn(0f, 1f)
                }
                fun applyTarget(n: Float, animate: Boolean) {
                    targetNorm = n
                    scope.launch {
                        if (animate && motion) visual.animateTo(n, FlGlassMotion.follow) else visual.snapTo(n)
                    }
                }
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    // pointerPressed 状态由手势自身维护；组件禁用时旧手势在下一次事件退出并回弹。
                    pressing = true
                    dragging = true
                    val startRaw = valueState.value
                    val startNorm = displayNorm(startRaw)
                    var rawValue = rawOf(startNorm, valueRange)
                    var dragStarted = false
                    var committed = false
                    var canceled = false
                    var tapUp = false
                    try {
                        // 等待水平拖动超过 touch slop，或普通点按抬起；竖向滑动让给外层滚动。
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id }
                            if (change == null) {
                                canceled = true
                                break
                            }
                            if (!change.pressed) {
                                if (change.isConsumed) canceled = true else tapUp = true
                                break
                            }
                            if (change.isConsumed) {
                                canceled = true
                                break
                            }
                            val dx = change.position.x - down.position.x
                            val dy = change.position.y - down.position.y
                            if (abs(dx) > touchSlop && abs(dx) >= abs(dy)) {
                                dragStarted = true
                                change.consume()
                                val n = snapNorm(normAt(change.position.x), safeSteps)
                                rawValue = rawOf(n, valueRange)
                                onChangeState.value(rawValue)
                                applyTarget(n, animate = false)
                                break
                            }
                            if (abs(dy) > touchSlop && abs(dy) > abs(dx)) {
                                // 竖向滚动接管：不消费事件，取消本次按压。
                                canceled = true
                                break
                            }
                        }
                        if (dragStarted) {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id }
                                if (change == null) {
                                    canceled = true
                                    break
                                }
                                if (!change.pressed) {
                                    if (change.isConsumed) canceled = true
                                    break
                                }
                                if (change.isConsumed) {
                                    canceled = true
                                    break
                                }
                                val n = snapNorm(normAt(change.position.x), safeSteps)
                                val raw = rawOf(n, valueRange)
                                if (raw != rawValue) {
                                    rawValue = raw
                                    onChangeState.value(raw)
                                }
                                applyTarget(n, animate = true)
                                change.consume()
                            }
                            if (!canceled) committed = true
                        } else if (tapUp) {
                            // 点按：定位到按下位置并一次提交。
                            val n = snapNorm(normAt(down.position.x), safeSteps)
                            rawValue = rawOf(n, valueRange)
                            targetNorm = n
                            scope.launch { visual.snapTo(n) }
                            onChangeState.value(rawValue)
                            committed = true
                        }
                    } finally {
                        if (committed) {
                            // 拖动中 onValueChange 已连续上报；松手只额外触发一次 onCommit。
                            onCommitState.value(rawValue)
                        } else {
                            // 取消/竖向滚动/被禁用：把预览值还给手势开始前的值，不提交。
                            val restoreNorm = displayNorm(startRaw)
                            targetNorm = restoreNorm
                            scope.launch { visual.animateTo(restoreNorm, if (motion) FlGlassMotion.segment else snapSpring()) }
                            if (dragStarted && rawValue != startRaw) onChangeState.value(startRaw)
                        }
                        dragging = false
                        pressing = false
                    }
                }
            },
        contentAlignment = Alignment.CenterStart,
    ) {
        val insetDp = 14.dp
        val usableDp = (maxWidth - insetDp * 2).coerceAtLeast(1.dp)
        val trackCenterNorm = visualNow.coerceIn(0f, 1f)
        val thumbCenterDp = insetDp + usableDp * trackCenterNorm
        val thumbW = 24.dp + 6.dp * pressNow + 9.dp * stretch
        val thumbH = 24.dp + 4.dp * pressNow - 6.dp * stretch
        val thumbFill = lerp(accent, Color.White, 0.12f + 0.30f * pressNow)
        // BoxWithConstraints 使用 CenterStart：竖直方向已经居中。这里只叠加按压缩放后的轻微上浮，
        // 不能再加原来的 (44dp - thumbH)/2，否则滑块会整体沉到轨道下方并碰到胶囊下沿。
        // 水平方向把滑块圆心限制在胶囊内，按压/拉伸时也不会在最右或最左端被圆角裁掉。
        val thumbHalf = thumbW / 2f
        val minCenter = thumbHalf + 2.dp
        val maxCenter = (maxWidth - thumbHalf - 2.dp).coerceAtLeast(minCenter)
        val thumbCenterX = (thumbCenterDp + lag.dp * 6f).coerceIn(minCenter, maxCenter)

        // 1) 液态轨道：变粗的槽、选中填充、刻度点与跟随指尖/滑块的高光。
        Canvas(Modifier.matchParentSize()) {
            val inset = insetDp.toPx()
            val usable = (size.width - inset * 2f).coerceAtLeast(1f)
            val centerY = size.height / 2f
            val trackH = (11.dp.toPx() + 5.dp.toPx() * pressNow)
            val trackTop = centerY - trackH / 2f
            val radius = CornerRadius(trackH / 2f, trackH / 2f)
            val thumbX = inset + usable * trackCenterNorm
            val restColor = colors.onSurface.copy(alpha = if (tokens.dark) 0.22f else 0.15f)
            drawRoundRect(
                color = restColor,
                topLeft = Offset(inset, trackTop),
                size = Size(usable, trackH),
                cornerRadius = radius,
            )
            if (thumbX > inset + 0.5f) {
                drawRoundRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(accent.copy(alpha = 0.72f), accent.copy(alpha = 0.96f)),
                        startX = inset,
                        endX = thumbX,
                    ),
                    topLeft = Offset(inset, trackTop),
                    size = Size(thumbX - inset, trackH),
                    cornerRadius = radius,
                )
                // 高光团跟着滑块走，按压越深越亮。
                val glowRadius = 34.dp.toPx() * (0.62f + 0.38f * pressNow)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = (0.10f + 0.24f * pressNow).coerceIn(0f, 1f)),
                            Color.Transparent,
                        ),
                        center = Offset(thumbX, centerY),
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = Offset(thumbX, centerY),
                )
            }
            // 步进刻度：选中一侧用浅色、未选中一侧用深色小圆点。
            if (safeSteps > 0) {
                val intervals = safeSteps + 1
                val tickRadius = 1.6.dp.toPx()
                for (i in 0..intervals) {
                    val tickX = inset + usable * (i.toFloat() / intervals)
                    if (abs(tickX - thumbX) < thumbW.toPx() * 0.48f) continue
                    val activeTick = tickX < thumbX
                    drawCircle(
                        color = if (activeTick) Color.White.copy(alpha = 0.78f) else restColor.copy(alpha = restColor.alpha + 0.22f),
                        radius = tickRadius,
                        center = Offset(tickX, centerY),
                    )
                }
            }
        }

        // 2) 独立 Backdrop 玻璃滑块；按压时膨胀、随跟随滞后横向拉伸并上浮。
        Box(
            modifier = Modifier
                .offset(
                    x = thumbCenterX - thumbHalf,
                    y = -1.2.dp * pressNow,
                )
                .size(width = thumbW, height = thumbH)
                .shadow(
                    elevation = (2f + 5.5f * pressNow).dp,
                    shape = thumbShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.20f),
                    spotColor = Color.Black.copy(alpha = 0.24f),
                )
                .backdropGlass(
                    fill = thumbFill,
                    dark = tokens.dark,
                    kind = BackdropGlassKind.Capsule,
                    corner = 15.dp,
                    tintAlphaBoost = 1.72f,
                )
                .clip(thumbShape)
                .drawWithContent {
                    drawContent()
                    // 镜片左上角柔光与下缘冷影，让滑块不是一块纯色。
                    drawRect(
                        Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.42f + 0.22f * pressNow).coerceIn(0f, 1f)),
                                Color.Transparent,
                            ),
                            center = Offset(size.width * 0.34f, size.height * 0.24f),
                            radius = size.maxDimension * 0.72f,
                        ),
                    )
                    drawRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.10f + 0.08f * pressNow)),
                            startY = size.height * 0.45f,
                            endY = size.height,
                        ),
                    )
                }
                .border(0.8.dp, Color.White.copy(alpha = 0.55f), thumbShape),
        )
    }
}
