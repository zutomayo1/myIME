/* 设置中心里基于 Kyant Backdrop 的交互控件：开关、胶囊按钮、分段选择、步进滑条。
 * Backdrop 负责静态玻璃质感；弹性按压、滑块过冲/抬起透镜、分段胶囊滑行等运动参数
 * 从 FlClash 的 prism_ui（GPL-3.0，见 FlGlassMotion.kt）原生移植为 Compose 弹簧。
 * 开关与滑条的具体实现分别在 FlGlassSwitch.kt / FlGlassSlider.kt，本文件保留对外签名与其余控件。
 * 全部保留 Material 的读屏语义、键盘/触摸可操作性与禁用态。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 默认风格（流光/素雅）的玻璃开关。
 * 实现见 [FlGlassSwitch]：44×24dp 紧凑轻量玻璃轨道 + 18dp 珍珠滑块；支持水平拖动、
 * 点击/键盘/读屏切换；按下快速轻抬、松手立即落回，不再为小开关建立 Backdrop 离屏层。
 */
@Composable
internal fun BackdropGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    FlGlassSwitch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        modifier = modifier,
        thumbContent = thumbContent,
        enabled = enabled,
        colors = colors,
        interactionSource = interactionSource,
    )
}

/**
 * 设置中心主操作胶囊。按下时整颗玻璃按 FlClash `ElasticPress.growthOf` 膨胀：
 * 长边最多 +1/8、总增长最多 16dp；拖动时位移和反向拉伸带橡皮筋上限（最短边 × 7/32、拉伸系数 0.5），
 * 松手后即使轻点也先升到 97.5% 再弹回，避免“点一下没反应”。同时从指尖点亮一团扩散柔光。
 * 手势取消（多指按下、组件禁用/移出组合）都会收束回弹光晕，不留卡住的按压态。
 */
@Composable
internal fun BackdropCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
    backdropColor: Color = LocalSettingsTokens.current.card,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val tokens = LocalSettingsTokens.current
    val motion = rememberSettingsMotionEnabled()
    val scope = rememberCoroutineScope()
    val source = remember { MutableInteractionSource() }
    val lift = remember { Animatable(0f) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    val glow = remember { Animatable(0f) }
    val spread = remember { Animatable(0f) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val glowAt = remember { mutableStateOf(Offset.Zero) }
    var buttonSize by remember { mutableStateOf(IntSize.Zero) }
    val jobs = remember { arrayOfNulls<Job>(3) }
    val shape = RoundedCornerShape(28.dp)

    fun pressAt(position: Offset) {
        origin = position
        glowAt.value = position
        jobs[0]?.cancel()
        jobs[0] = scope.launch { lift.animateTo(1f, if (motion) FlGlassMotion.press else snapSpring()) }
        jobs[1]?.cancel()
        jobs[1] = scope.launch { pull.animateTo(Offset.Zero, if (motion) FlGlassMotion.trackOffset else snapSpring()) }
        jobs[2]?.cancel()
        jobs[2] = scope.launch {
            if (motion) {
                spread.snapTo(0f)
                glow.animateTo(1f, FlGlassMotion.glowIn)
            } else {
                spread.snapTo(1f)
                glow.snapTo(1f)
            }
        }
    }

    fun moveTo(position: Offset) {
        if (motion) glowAt.value = position
        val limit = minOf(buttonSize.width, buttonSize.height) * (7f / 32f)
        val raw = position - origin
        val target = Offset(FlGlassMotion.rubberBand(raw.x, limit), FlGlassMotion.rubberBand(raw.y, limit))
        jobs[1]?.cancel()
        jobs[1] = scope.launch { pull.animateTo(target, if (motion) FlGlassMotion.trackOffset else snapSpring()) }
    }

    fun releaseAt() {
        jobs[0]?.cancel()
        jobs[0] = scope.launch {
            if (!motion) {
                lift.snapTo(0f)
                return@launch
            }
            if (lift.value < 0.975f) lift.animateTo(1f, FlGlassMotion.press)
            lift.animateTo(0f, FlGlassMotion.press)
        }
        jobs[1]?.cancel()
        jobs[1] = scope.launch { pull.animateTo(Offset.Zero, if (motion) FlGlassMotion.pressOffset else snapSpring()) }
        jobs[2]?.cancel()
        jobs[2] = scope.launch {
            if (motion) {
                launch { glow.animateTo(0f, FlGlassMotion.glowOut) }
                launch { spread.animateTo(1f, FlGlassMotion.glowOut) }
            } else {
                glow.snapTo(0f)
            }
        }
    }

    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.48f)
            .onSizeChanged { buttonSize = it }
            .graphicsLayer {
                val l = lift.value
                val p = pull.value
                val sideDp = maxOf(size.width, size.height).coerceAtLeast(1f) / density
                val swell = 1f + l * FlGlassMotion.growthOf(sideDp)
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                scaleX = swell * (1f + abs(p.x) / w * 0.5f)
                scaleY = swell * (1f + abs(p.y) / h * 0.5f)
                translationX = p.x
                translationY = p.y
            }
            .backdropGlass(
                fill = backdropColor,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 28.dp,
                floating = true,
                tintAlphaBoost = 1.08f,
            )
            .clip(shape)
            .drawWithContent {
                drawContent()
                val g = glow.value
                if (g > 0.001f) {
                    val strength = 0.075f * g * g
                    val reach = 28.dp.toPx() * (1f + 3f * spread.value)
                    val center = glowAt.value
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = strength.coerceIn(0f, 1f)),
                                Color.White.copy(alpha = (strength * 0.32f).coerceIn(0f, 1f)),
                                Color.Transparent,
                            ),
                            center = center,
                            radius = reach.coerceAtLeast(1f),
                        ),
                        blendMode = BlendMode.Plus,
                    )
                    if (g > 0.01f) {
                        drawRect(Color.White.copy(alpha = strength * 0.10f), blendMode = BlendMode.Plus)
                    }
                }
            }
            .observeCapsulePress(enabled = enabled, onDown = ::pressAt, onMove = ::moveTo, onRelease = { releaseAt() })
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickableCompat(
                        enabled = enabled,
                        interactionSource = source,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickableCompat(
                        enabled = enabled,
                        interactionSource = source,
                        onClick = onClick,
                    )
                }
            )
            .padding(horizontal = 22.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

private fun Modifier.clickableCompat(
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
): Modifier = this.clickable(
    interactionSource = interactionSource,
    indication = null,
    enabled = enabled,
    role = Role.Button,
    onClick = onClick,
)

private fun Modifier.combinedClickableCompat(
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = this.combinedClickable(
    interactionSource = interactionSource,
    indication = null,
    enabled = enabled,
    role = Role.Button,
    onClick = onClick,
    onLongClick = onLongClick,
)

/**
 * 胶囊按钮的按下/拖动观察器：只观察不消费（点击仍交给 clickable）。
 * 相比 FlGlassMotion.observeGlassPress 增加 finally 收束与多指中断：
 * 指针被系统取消、组件禁用/移出组合或第二根手指按下时都会调用 onRelease 回弹。
 */
private fun Modifier.observeCapsulePress(
    enabled: Boolean,
    onDown: (Offset) -> Unit,
    onMove: (Offset) -> Unit,
    onRelease: () -> Unit,
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onDown(down.position)
        var finished = false
        try {
            var last = down.position
            while (true) {
                val event = awaitPointerEvent()
                // 多指：第二根手指按下时终止本次按压，避免两指拉扯或重复回调。
                if (event.changes.any { it.id != down.id && it.pressed }) break
                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                if (!change.pressed) break
                if (change.position != last) {
                    last = change.position
                    onMove(change.position)
                }
            }
        } finally {
            if (!finished) {
                finished = true
                onRelease()
            }
        }
    }
}

/**
 * Backdrop 分段按钮：选中格不再是静态换底色，而是一枚带回弹的胶囊弹簧滑到新档位；
 * 按下任意一格时选中胶囊膨胀、果冻拉伸并随滑行方向摆动，被按的格内内容也轻微鼓起。
 * 底层仍是 Backdrop 玻璃轨道，每格保留 selectable(role = Tab) 与 `slotModifier` 测试定位。
 */
@Composable
internal fun BackdropGlassTabs(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: (Int) -> Boolean = { true },
    slotModifier: (Int) -> Modifier = { Modifier },
    content: @Composable (Int) -> Unit,
) {
    if (count <= 0) return
    val tokens = LocalSettingsTokens.current
    val colors = MaterialTheme.colorScheme
    val motion = rememberSettingsMotionEnabled()
    val outerCorner = RoundedCornerShape(23.dp)
    val innerCorner = RoundedCornerShape(20.dp)
    val fillBase = colors.primary.copy(alpha = if (tokens.dark) 0.25f else 0.13f)
    val borderBase = colors.primary.copy(alpha = if (tokens.dark) 0.46f else 0.32f)
    val targetFraction = selected.coerceIn(0, count - 1).toFloat()
    val fraction by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = if (motion) FlGlassMotion.segment else snapSpring(),
        label = "backdrop-tabs-slide",
    )
    var pressedIndex by remember { mutableStateOf(-1) }
    val pressAmount = remember { Animatable(0f) }
    LaunchedEffect(pressedIndex, motion) {
        val target = if (pressedIndex >= 0) 1f else 0f
        if (motion) pressAmount.animateTo(target, FlGlassMotion.press) else pressAmount.snapTo(target)
    }
    BoxWithConstraints(
        modifier = modifier
            .backdropGlass(
                fill = tokens.field,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 23.dp,
                tintAlphaBoost = 0.92f,
            )
            .clip(outerCorner)
            .padding(3.dp)
            .selectableGroup(),
    ) {
        val cell = maxWidth / count
        val pressNow = pressAmount.value.coerceIn(0f, 1f)
        // 滑行滞后量：目标在右滞后为正，胶囊沿运动方向拉长并压扁；弹簧过冲时反向摆动形成果冻。
        val lag = (targetFraction - fraction).coerceIn(-0.35f, 0.35f)
        val stretch = abs(lag)
        val indicatorWidth = cell * (1f + 0.10f * pressNow + 0.24f * stretch)
        val indicatorHeightScale = (1f + 0.07f * pressNow - 0.11f * stretch).coerceAtLeast(0.75f)
        val indicatorX = cell * fraction + (cell - indicatorWidth) / 2f
        Box(
            modifier = Modifier
                .offset(x = indicatorX)
                .width(indicatorWidth)
                .fillMaxHeight()
                .graphicsLayer {
                    scaleY = indicatorHeightScale
                    translationX = lag * cell.toPx() * 0.10f
                }
                .clip(innerCorner)
                .background(fillBase.copy(alpha = (fillBase.alpha * (1f + 0.55f * pressNow)).coerceAtMost(0.9f)))
                .border(0.75.dp, borderBase.copy(alpha = (borderBase.alpha * (1f + 0.35f * pressNow)).coerceAtMost(1f)), innerCorner)
                .drawWithContent {
                    drawContent()
                    // 选中胶囊顶部的薄薄高光，按压时略提亮，像一小片被顶起的玻璃。
                    drawRect(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = (0.12f + 0.16f * pressNow).coerceIn(0f, 1f)),
                                Color.Transparent,
                                Color.Black.copy(alpha = 0.035f),
                            ),
                        ),
                    )
                },
        )
        Row(Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            for (index in 0 until count) {
                val on = index == selected
                val active = enabled(index)
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .alpha(if (active) 1f else 0.45f)
                        .graphicsLayer {
                            val a = if (pressedIndex == index) pressAmount.value.coerceIn(0f, 1f) else 0f
                            val s = 1f + 0.055f * a
                            scaleX = s
                            scaleY = s
                        }
                        // 只观察按压不消费事件，点击与选择仍由内层 selectable 完成。
                        .pointerInput(active, index) {
                            if (!active) return@pointerInput
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                pressedIndex = index
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        // 多指或当前指针抬起/消失时收束，避免按压态卡住。
                                        if (event.changes.any { it.id != down.id && it.pressed }) break
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                    }
                                } finally {
                                    if (pressedIndex == index) pressedIndex = -1
                                }
                            }
                        }
                        .selectable(
                            selected = on,
                            enabled = active,
                            role = Role.Tab,
                            onClick = { if (!on) onSelect(index) },
                        )
                        .then(slotModifier(index)),
                    contentAlignment = Alignment.Center,
                ) {
                    content(index)
                }
            }
        }
    }
}

/**
 * Backdrop 步进滑条。实现见 [FlGlassSlider]：自绘液态轨道与独立 Backdrop 玻璃滑块，
 * 保留拖拽、点按、方向键与读屏 SetProgress；松手才触发一次 onCommit。
 */
@Composable
internal fun BackdropGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    FlGlassSlider(
        value = value,
        onValueChange = onValueChange,
        onCommit = onCommit,
        valueRange = valueRange,
        modifier = modifier,
        steps = steps,
        enabled = enabled,
    )
}
