/* 设置中心玻璃开关：保留 Material toggleable 的点击、键盘与读屏语义，
 * 额外用内层 pointerInput 观察水平拖动（越过 touchSlop 后消费事件，toggleable 自动取消点击）。
 * 拖动时滑块直接跟手，松手按 0.5 阈值提交一次；取消或被其他手势抢走则弹回真实 checked。
 * 按住时滑块膨胀抬起；选中轨道会记录进 Kyant Backdrop 的 LayerBackdrop，
 * 抬起后的滑块作为独立玻璃透镜采样轨道（API 31+ 带模糊，API 33+ 带折射，低版本退化为透明覆层）。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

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
    val checkedThumb = colors.checkedThumbColor.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.onPrimary
    val uncheckedThumb = colors.uncheckedThumbColor.takeUnless { it == Color.Unspecified } ?: tokens.onSurfaceVariant
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val interactionPressed by source.collectIsPressedAsState()

    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val jobs = remember { arrayOfNulls<Job>(2) }
    val checkedNow by rememberUpdatedState(checked)
    val activeNow by rememberUpdatedState(active)
    val onChangeNow by rememberUpdatedState(onCheckedChange)
    var pointerPressed by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }

    fun startLift() {
        jobs[1]?.cancel()
        jobs[1] = scope.launch { lift.animateTo(1f, if (motion) FlGlassMotion.lift else snapSpring()) }
    }

    fun releaseLift() {
        jobs[1]?.cancel()
        jobs[1] = scope.launch {
            if (!motion) {
                lift.snapTo(0f)
                return@launch
            }
            // 轻点也要有一次清晰的抬起，再留约 200ms 落回。
            if (lift.value < 0.975f) lift.animateTo(1f, FlGlassMotion.press)
            delay(200)
            lift.animateTo(0f, FlGlassMotion.press)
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
            // 先乐观滑向手指决定的一侧；若父组件未接受（受控值不变），两帧后按真实 checked 回弹。
            launch {
                withFrameNanos { }
                withFrameNanos { }
                val actual = if (checkedNow) 1f else 0f
                if (actual != desired) {
                    if (motion) progress.animateTo(actual, FlGlassMotion.switchSlide) else progress.snapTo(actual)
                }
            }
            if (motion) progress.animateTo(desired, FlGlassMotion.switchSlide) else progress.snapTo(desired)
        }
    }

    // 外部 checked（含点击后父组件写回）驱动弹簧；拖拽过程中不抢位置，由 finishDrag/cancelDrag 接管。
    LaunchedEffect(checked, motion) {
        if (dragging) return@LaunchedEffect
        jobs[0]?.cancel()
        val target = if (checked) 1f else 0f
        if (motion) progress.animateTo(target, FlGlassMotion.switchSlide) else progress.snapTo(target)
    }

    // 键盘/读屏点击时 toggleable 也会发出 press interaction；指针按下由手势直接驱动。
    LaunchedEffect(interactionPressed, motion) {
        if (interactionPressed) {
            if (!pointerPressed) startLift()
        } else if (!pointerPressed && !dragging && (lift.value > 0.001f || jobs[1]?.isActive == true)) {
            releaseLift()
        }
    }

    val liftNow = lift.value.coerceIn(0f, 1f)
    val solidThumb by animateColorAsState(
        targetValue = if (checked) checkedThumb else uncheckedThumb,
        label = "backdrop-switch-thumb-color",
    )
    val thumbPaint = lerp(solidThumb, Color.White, liftNow * 0.55f)
    val trackFill = if (checked) accent else tokens.outlineVariant
    val p = progress.value.coerceIn(-0.06f, 1.06f)
    val crossing = sin((PI * progress.value.coerceIn(0f, 1f)).toFloat()).coerceIn(0f, 1f)
    // 静止 28dp；交叉中点果冻拉宽压扁；按住再膨胀并上浮。
    val thumbW = 28.dp + 7.dp * liftNow + 6.dp * crossing
    val thumbH = 28.dp + 4.dp * liftNow - 2.5.dp * crossing
    val centerX = 16.dp + 20.dp * p
    val thumbTop = (32.dp - thumbH) / 2f - 1.5.dp * liftNow
    val thumbShape = RoundedCornerShape(percent = 50)
    val lensActive = liftNow > 0.02f
    val trackBackdrop = rememberLayerBackdrop()

    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .alpha(if (active) 1f else 0.42f)
            .graphicsLayer {
                // 整条轨道也随按压轻微鼓起，和滑块上浮一起形成液态感。
                val s = 1f + 0.035f * liftNow
                scaleX = s
                scaleY = s
            }
            .toggleable(
                value = checked,
                enabled = active,
                role = Role.Switch,
                interactionSource = source,
                onValueChange = { onCheckedChange?.invoke(it) },
            )
            // 放在 toggleable 之后（内层）：Main 阶段先收到事件，超过 slop 即消费，外层点击自动取消。
            .pointerInput(active, motion) {
                if (!active) return@pointerInput
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pointerPressed = true
                    startLift()
                    var moved = false
                    var settled = false
                    try {
                        val startProgress = progress.value.coerceIn(0f, 1f)
                        var dragProgress = startProgress
                        val travel = 20.dp.toPx().coerceAtLeast(1f)
                        val crossed = awaitHorizontalTouchSlopOrCancellation(down.id) { change, overSlop ->
                            change.consume()
                            moved = true
                            dragging = true
                            dragProgress = (startProgress + overSlop / travel).coerceIn(0f, 1f)
                            scope.launch { progress.snapTo(dragProgress) }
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
                                    // 拖动后的抬起由本手势提交；被消费的 up 视为取消。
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
                                    scope.launch { progress.snapTo(dragProgress) }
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
                        pointerPressed = false
                        if (activeNow) releaseLift() else {
                            jobs[1]?.cancel()
                            scope.launch { lift.snapTo(0f) }
                        }
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        // 1) 轨道玻璃；同一份绘制同时记录到 LayerBackdrop，供抬起的滑块折射/模糊。
        Box(Modifier.matchParentSize().layerBackdrop(trackBackdrop)) {
            Box(
                Modifier
                    .matchParentSize()
                    .backdropGlass(
                        fill = trackFill,
                        dark = tokens.dark,
                        kind = BackdropGlassKind.Capsule,
                        corner = 16.dp,
                        tintAlphaBoost = if (checked) 1.28f else 1.1f,
                    )
                    // 轨道内一层很淡的顶部高光，透镜抬起后能看出被弯折的明暗。
                    .background(
                        androidx.compose.ui.graphics.Brush.verticalGradient(
                            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.08f)),
                        ),
                        RoundedCornerShape(16.dp),
                    ),
            )
        }

        // 2) 可拖动的滑块：静止为实体；按住后切换为采样轨道的独立 Backdrop 透镜。
        Box(
            modifier = Modifier
                // 父 Box 使用 contentAlignment = Center，子项默认已按尺寸居中；
                // offset 只能追加“相对居中位置”的位移，不能直接把目标左上角当地偏移。
                // 水平：目标中心 centerX 减容器中心 26dp；竖直：只保留抬起上浮量。
                .offset(x = centerX - 26.dp, y = -1.5.dp * liftNow)
                .size(width = thumbW, height = thumbH)
                .shadow(
                    elevation = (1.4f + 6.2f * liftNow).dp,
                    shape = thumbShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.26f),
                )
                .background(thumbPaint, thumbShape)
                .then(
                    if (lensActive) {
                        Modifier.drawBackdrop(
                            backdrop = trackBackdrop,
                            shape = { thumbShape },
                            effects = {
                                colorControls(
                                    brightness = 1f + 0.05f * liftNow,
                                    contrast = 1.04f,
                                    saturation = 1.12f,
                                )
                                blur((1.2f + 1.8f * liftNow).dp.toPx())
                                val h = minOf(size.minDimension * 0.38f, 8.dp.toPx() * liftNow)
                                if (h > 0.01f) {
                                    lens(
                                        refractionHeight = h,
                                        refractionAmount = h * 1.55f,
                                        depthEffect = false,
                                        chromaticAberration = false,
                                    )
                                }
                            },
                            highlight = {
                                Highlight(
                                    width = 1.dp,
                                    blurRadius = 0.55.dp,
                                    alpha = (0.52f + 0.36f * liftNow).coerceIn(0f, 1f),
                                    style = HighlightStyle.Default(color = Color.White, angle = 45f, falloff = 1f),
                                )
                            },
                            shadow = null,
                            onDrawSurface = {
                                drawRect(
                                    Color.White.copy(
                                        alpha = ((if (tokens.dark) 0.30f else 0.48f) * (0.35f + 0.65f * liftNow)).coerceIn(0f, 1f),
                                    ),
                                )
                            },
                        )
                    } else {
                        Modifier.border(0.8.dp, Color.White.copy(alpha = 0.35f), thumbShape)
                    },
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbContent != null) thumbContent()
        }
    }
}
