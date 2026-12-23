/* 设置中心里基于 Kyant Backdrop 的交互控件：开关、胶囊按钮、分段选择、步进滑条。
 * Backdrop 负责静态玻璃质感；弹性按压、滑块过冲/抬起透镜、分段胶囊滑行等运动参数
 * 从 FlClash 的 prism_ui（GPL-3.0，见 FlGlassMotion.kt）原生移植为 Compose 弹簧。
 * 全部保留 Material 的读屏语义、键盘/触摸可操作性与禁用态。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * 默认风格（流光/素雅）的玻璃开关。
 * 按下时轨道轻轻膨胀，滑块抬起、变得通透并带明亮边缘；切换时由带回弹的弹簧滑过去，
 * 松手后保留约 200 ms 的透镜状态再落回（对应 FlClash 开关的 lift/release 节奏）。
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
    val active = enabled && onCheckedChange != null
    val motion = rememberSettingsMotionEnabled()
    val tokens = LocalSettingsTokens.current
    val accent = colors.checkedTrackColor.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.primary
    val checkedThumb = colors.checkedThumbColor.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.onPrimary
    val uncheckedThumb = colors.uncheckedThumbColor.takeUnless { it == Color.Unspecified } ?: tokens.onSurfaceVariant
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val progress = remember { Animatable(if (checked) 1f else 0f) }
    val lift = remember { Animatable(0f) }
    val target = if (checked) 1f else 0f
    LaunchedEffect(checked, motion) {
        if (motion) progress.animateTo(target, FlGlassMotion.switchSlide) else progress.snapTo(target)
    }
    LaunchedEffect(pressed, checked, motion) {
        if (!motion) {
            lift.snapTo(0f)
        } else if (pressed) {
            lift.animateTo(1f, FlGlassMotion.lift)
        } else {
            delay(200)
            lift.animateTo(0f, FlGlassMotion.press)
        }
    }
    val solidThumb by animateColorAsState(
        targetValue = if (checked) checkedThumb else uncheckedThumb,
        label = "backdrop-switch-thumb-color",
    )
    val liftedLens = Color.White.copy(alpha = if (tokens.dark) 0.88f else 0.94f)
    val liftNow = lift.value.coerceIn(0f, 1f)
    val thumbPaint = lerp(solidThumb, liftedLens, liftNow)
    val x = (2f + 20f * progress.value).coerceIn(0.8f, 23.2f).dp
    val trackFill = if (checked) accent else tokens.outlineVariant
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .alpha(if (active) 1f else 0.42f)
            .graphicsLayer {
                val s = 1f + 0.045f * lift.value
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
            .backdropGlass(
                fill = trackFill,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 16.dp,
                tintAlphaBoost = if (checked) 1.28f else 1.1f,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = x)
                .size(28.dp)
                .graphicsLayer {
                    val l = lift.value.coerceIn(0f, 1f)
                    val lag = abs(progress.value - target)
                    scaleX = 1f + 0.11f * l + 0.17f * lag * (0.4f + 0.6f * l)
                    scaleY = 1f + 0.09f * l - 0.055f * lag
                    translationY = -1.6.dp.toPx() * l
                }
                .shadow(
                    elevation = (1.5f + 3.2f * liftNow).dp,
                    shape = CircleShape,
                    clip = false,
                    ambientColor = Color.Black.copy(alpha = 0.22f),
                    spotColor = Color.Black.copy(alpha = 0.26f),
                )
                .background(thumbPaint, CircleShape)
                .then(
                    if (liftNow > 0.02f) {
                        Modifier.border(0.8.dp, Color.White.copy(alpha = 0.82f * liftNow), CircleShape)
                    } else Modifier
                ),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbContent != null) thumbContent()
        }
    }
}

/**
 * 设置中心主操作胶囊。按下时整颗玻璃按 FlClash `ElasticPress.growthOf` 膨胀：
 * 长边最多 +1/8、总增长最多 16dp；拖动时位移和反向拉伸带橡皮筋上限（最短边 × 7/32、拉伸系数 0.5），
 * 松手后即使轻点也先升到 97.5% 再弹回，避免“点一下没反应”。同时从指尖点亮一团扩散柔光。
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
            .observeGlassPress(enabled = enabled, onDown = ::pressAt, onMove = ::moveTo, onRelease = { releaseAt() })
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
 * Backdrop 分段按钮：选中格不再是静态换底色，而是一枚带回弹的胶囊弹簧滑到新档位；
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
    val selectedFill = colors.primary.copy(alpha = if (tokens.dark) 0.25f else 0.13f)
    val selectedBorder = colors.primary.copy(alpha = if (tokens.dark) 0.46f else 0.32f)
    val fraction by animateFloatAsState(
        targetValue = selected.coerceIn(0, count - 1).toFloat(),
        animationSpec = if (motion) FlGlassMotion.segment else snapSpring(),
        label = "backdrop-tabs-slide",
    )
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
        Box(
            modifier = Modifier
                .offset(x = cell * fraction.coerceIn(-0.12f, (count - 1 + 0.12f)))
                .width(cell)
                .fillMaxHeight()
                .clip(innerCorner)
                .background(selectedFill)
                .border(0.75.dp, selectedBorder, innerCorner),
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
 * Backdrop 步进滑条：玻璃胶囊底 + Material3 Slider 的拖拽、键盘、读屏语义；
 * 按下/拖动时滑条底轻微膨胀并追随指尖光晕，松手才触发一次 onCommit。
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
    val tokens = LocalSettingsTokens.current
    val colors = MaterialTheme.colorScheme
    val motion = rememberSettingsMotionEnabled()
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    var lastRaw by remember(valueRange) { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }
    val lift = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .graphicsLayer {
                val s = 1f + 0.025f * lift.value
                scaleX = s
                scaleY = s
            }
            .backdropGlass(
                fill = tokens.field,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 22.dp,
                tintAlphaBoost = 0.88f,
            )
            .clip(shape)
            .observeGlassPress(
                enabled = enabled,
                onDown = {
                    job?.cancel()
                    job = scope.launch { lift.animateTo(1f, if (motion) FlGlassMotion.press else snapSpring()) }
                },
                onMove = {},
                onRelease = {
                    job?.cancel()
                    job = scope.launch { lift.animateTo(0f, if (motion) FlGlassMotion.press else snapSpring()) }
                },
            )
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { raw ->
                lastRaw = raw
                currentOnChange(raw)
            },
            onValueChangeFinished = { currentOnCommit(lastRaw) },
            valueRange = valueRange,
            steps = steps.coerceAtLeast(0),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.onSurface.copy(alpha = if (tokens.dark) 0.24f else 0.16f),
                disabledThumbColor = colors.onSurface.copy(alpha = 0.38f),
                disabledActiveTrackColor = colors.onSurface.copy(alpha = 0.28f),
                disabledInactiveTrackColor = colors.onSurface.copy(alpha = 0.12f),
            ),
        )
    }
}
