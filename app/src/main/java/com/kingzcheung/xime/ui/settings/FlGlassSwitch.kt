/* 设置中心紧凑玻璃开关（0.4.45 重做）：
 * - 44x24dp 轨道、18dp 珍珠滑块，保留 toggleable 的点击/键盘/读屏语义与水平拖动提交；
 * - 轨道/滑块不再每帧经过 Backdrop 离屏采样，改用轻量渐变玻璃与柔和边光，保证触摸动画帧率；
 * - progress / lift 只在 graphicsLayer / drawBehind 绘制阶段读取，滑动期间不重组整棵控件；
 * - 按下只快速抬起约 2dp，松手立即落回，不再强制等待 200ms；切换用低过冲弹簧。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

private val SWITCH_WIDTH = 44.dp
private val SWITCH_HEIGHT = 24.dp
private val SWITCH_PAD = 3.dp
private val SWITCH_THUMB = 18.dp
private val SWITCH_TRAVEL = 20.dp

@Composable
internal fun FlGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val active = enabled && onCheckedChange != null
    val motion = rememberSettingsMotionEnabled()
    val tokens = LocalSettingsTokens.current
    val accent = colors.checkedTrackColor.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.primary
    // 开关配色由主题 control 传入时，Material 默认会给灰棕/深棕滑块；这里统一炼成主题色的珍珠白，
    // 避免暖色动态方案把小型滑块染成一颗“土色球”。轨道仍用传入的 checkedTrackColor。
    val checkedThumb = lerp(accent, Color.White, if (tokens.dark) 0.88f else 0.94f)
    val uncheckedThumb = lerp(accent, Color.White, if (tokens.dark) 0.78f else 0.90f)
    val source = interactionSource ?: remember { MutableInteractionSource() }

    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val jobs = remember { arrayOfNulls<Job>(2) }
    val checkedNow by rememberUpdatedState(checked)
    val activeNow by rememberUpdatedState(active)
    val onChangeNow by rememberUpdatedState(onCheckedChange)
    var dragging by remember { mutableStateOf(false) }

    fun startLift() {
        jobs[1]?.cancel()
        jobs[1] = scope.launch {
            if (motion) lift.animateTo(1f, FlGlassMotion.switchPress) else lift.snapTo(1f)
        }
    }

    fun releaseLift() {
        jobs[1]?.cancel()
        jobs[1] = scope.launch {
            if (motion) lift.animateTo(0f, FlGlassMotion.switchRelease) else lift.snapTo(0f)
        }
    }

    fun settleProgress(target: Float) {
        jobs[0]?.cancel()
        jobs[0] = scope.launch {
            if (motion) progress.animateTo(target, FlGlassMotion.switchSlide) else progress.snapTo(target)
        }
    }

    fun cancelDrag() = settleProgress(if (checkedNow) 1f else 0f)

    fun finishDrag(dragProgress: Float) {
        val want = dragProgress >= 0.5f
        val desired = if (want) 1f else 0f
        jobs[0]?.cancel()
        jobs[0] = scope.launch {
            if (checkedNow != want) onChangeNow?.invoke(want)
            if (!motion) {
                progress.snapTo(desired)
                return@launch
            }
            // 被父组件拒绝时（受控 checked 未变），两帧后滑回真实状态。
            launch {
                withFrameNanos { }
                withFrameNanos { }
                val actual = if (checkedNow) 1f else 0f
                if (actual != desired) progress.animateTo(actual, FlGlassMotion.switchSlide)
            }
            progress.animateTo(desired, FlGlassMotion.switchSlide)
        }
    }

    // 外部 checked（点击后父组件写回）驱动滑动；拖拽中由手势独占 progress。
    LaunchedEffect(checked, motion) {
        if (dragging) return@LaunchedEffect
        settleProgress(if (checked) 1f else 0f)
    }

    val trackColor by animateColorAsState(
        targetValue = if (checked) accent else tokens.outlineVariant,
        animationSpec = tween(durationMillis = if (motion) 190 else 0),
        label = "compact-switch-track",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) checkedThumb else uncheckedThumb,
        animationSpec = tween(durationMillis = if (motion) 170 else 0),
        label = "compact-switch-thumb",
    )
    val thumbShape = RoundedCornerShape(percent = 50)

    Box(
        modifier = modifier
            .size(width = SWITCH_WIDTH, height = SWITCH_HEIGHT)
            .alpha(if (active) 1f else 0.42f)
            .graphicsLayer {
                val l = lift.value.coerceIn(0f, 1f)
                val s = 1f + 0.018f * l
                scaleX = s
                scaleY = s
            }
            .drawBehind {
                val radius = CornerRadius(size.height * 0.5f)
                val l = lift.value.coerceIn(0f, 1f)
                drawRoundRect(color = trackColor, cornerRadius = radius)
                // 轻量玻璃轨道：竖向天光 + 底部收暗 + 一圈柔白边光，不再为小开关建离屏 Backdrop。
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = ((if (tokens.dark) 0.17f else 0.30f) + 0.08f * l)),
                            Color.Transparent,
                            Color.Black.copy(alpha = if (tokens.dark) 0.11f else 0.045f),
                        ),
                    ),
                    cornerRadius = radius,
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = (if (tokens.dark) 0.18f else 0.55f) + 0.12f * l),
                    cornerRadius = radius,
                    style = Stroke(width = 0.75.dp.toPx()),
                )
            }
            .toggleable(
                value = checked,
                enabled = active,
                role = Role.Switch,
                interactionSource = source,
                onValueChange = { onCheckedChange?.invoke(it) },
            )
            // 内层手势超过 touchSlop 后消费事件，外层的点击自动取消，由这里按 0.5 阈值提交。
            .pointerInput(active, motion) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    startLift()
                    var moved = false
                    var settled = false
                    try {
                        val startProgress = progress.value.coerceIn(0f, 1f)
                        var dragProgress = startProgress
                        val travel = SWITCH_TRAVEL.toPx().coerceAtLeast(1f)
                        val crossed = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            moved = true
                            if (!dragging) {
                                dragging = true
                                jobs[0]?.cancel()
                            }
                            dragProgress = (startProgress + overSlop / travel).coerceIn(0f, 1f)
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(dragProgress) }
                        }
                        if (crossed != null && moved) {
                            var canceled = false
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
                                val dx = change.position.x - change.previousPosition.x
                                if (dx != 0f) {
                                    dragProgress = (dragProgress + dx / travel).coerceIn(0f, 1f)
                                    scope.launch(start = CoroutineStart.UNDISPATCHED) { progress.snapTo(dragProgress) }
                                }
                                change.consume()
                            }
                            dragging = false
                            settled = true
                            if (canceled) cancelDrag() else finishDrag(dragProgress)
                        }
                    } finally {
                        if (dragging) {
                            dragging = false
                            if (!settled) cancelDrag()
                        }
                        if (activeNow) releaseLift() else {
                            jobs[1]?.cancel()
                            scope.launch(start = CoroutineStart.UNDISPATCHED) { lift.snapTo(0f) }
                        }
                    }
                }
            },
        contentAlignment = Alignment.TopStart,
    ) {
        // 滑块只改绘制层平移/缩放：touch 拖动、弹簧回弹、按下抬手都不重组轨道。
        Box(
            modifier = Modifier
                .offset(x = SWITCH_PAD, y = SWITCH_PAD)
                .size(SWITCH_THUMB)
                .graphicsLayer {
                    val p = progress.value.coerceIn(-0.04f, 1.04f)
                    val l = lift.value.coerceIn(0f, 1f)
                    translationX = SWITCH_TRAVEL.toPx() * p
                    translationY = -0.75.dp.toPx() * l
                    val raw = 1f + 0.11f * l
                    val s = raw.coerceAtMost(19.6.dp.toPx() / size.height.coerceAtLeast(1f))
                    scaleX = s
                    scaleY = s
                }
                .shadow(
                    elevation = 1.5.dp,
                    shape = thumbShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.20f),
                    spotColor = Color.Black.copy(alpha = 0.24f),
                )
                .drawBehind {
                    val radius = CornerRadius(size.minDimension * 0.5f)
                    val l = lift.value.coerceIn(0f, 1f)
                    val c = lerp(thumbColor, Color.White, l * 0.16f)
                    drawRoundRect(color = c, cornerRadius = radius)
                    // 珍珠玻璃滑块：左上柔亮 + 下沿薄暗部 + 白色 rim。
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.White.copy(alpha = 0.50f), Color.White.copy(alpha = 0.10f), Color.Transparent),
                            center = Offset(size.width * 0.34f, size.height * 0.24f),
                            radius = size.minDimension * 0.82f,
                        ),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.07f)),
                            startY = size.height * 0.48f,
                            endY = size.height,
                        ),
                        cornerRadius = radius,
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.58f),
                        cornerRadius = radius,
                        style = Stroke(width = 0.65.dp.toPx()),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (thumbContent != null) thumbContent()
        }
    }
}
