package com.kingzcheung.xime.ui.keyboard

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.random.Random
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.ui.theme.KeyboardSkins
import com.kingzcheung.xime.ui.theme.KeyCapOutline
import com.kingzcheung.xime.ui.theme.isCapsule
import com.kingzcheung.xime.ui.theme.visualMaterial
import com.kingzcheung.xime.ui.theme.liquidGlassCap
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.PressEffectStyle
import com.kingzcheung.xime.settings.KeyOverrideShape

internal const val KEY_GLOW_DURATION_MS = 500
internal const val KEY_CAP_DURATION_MS = 235
/** Background tint kept while a key is held after the press animation, and its release fade. */
internal const val KEY_GLOW_HOLD_ALPHA = 0.4f
internal const val KEY_GLOW_RELEASE_MS = 180
internal const val KEY_PRESS_EFFECT_DURATION_MS = 420

private data class GlowSquare(val x: Float, val y: Float, val side: Float, val angle: Float, val spin: Float)

/** Transform only the cap/shadow, inside the unchanged key hit target. */
internal fun Modifier.keyGlow(
    cap: Modifier, animateCap: Boolean = true,
    materialLevel: com.kingzcheung.xime.ui.theme.MaterialLevel = com.kingzcheung.xime.ui.theme.MaterialLevel.BASE,
    particleSize: androidx.compose.ui.unit.DpSize? = null,
    particleOffset: androidx.compose.ui.unit.DpOffset = androidx.compose.ui.unit.DpOffset.Zero,
    applyMaterial: Boolean = true,
    // 1 = full glow; drops toward 0 while a semantic flick colour (clear/undo) takes over the key.
    glowVisibility: Float = 1f,
    /** 液态玻璃只给有键帽的按键；表情格、编辑页的无底色键不画。 */
    liquid: Boolean = true,
    /** 键缝动效里这个键按下时画什么（见 KeyGapLight.kt）；键缝动效关着时不起作用。 */
    gapLight: GapLightKind = GapLightKind.PRESS,
    /** 键缝动效的长按进度：这个键按多少毫秒算长按；没有长按是 null。 */
    gapLightHoldMillis: Long? = null,
    /** 键缝动效：键自己报点按生效、移光标（空格、回车）。 */
    gapLightTrigger: KeyGapLightTrigger? = null,
    /**
     * 滑到哪个键按哪个键（用户 11-16，像三星键盘）：手指滑到这个键上是 true，从这个键起手、已经滑走是 false，
     * 不在滑是 null（照旧只看手指按在这个键上）。变成 true 时像按下一样亮一次并保持，离开时淡出。
     */
    slideLit: Boolean? = null,
    /** 特殊键（空格/回车/删除/Shift/语言等功能键）：它们的「特殊键轮廓」可能把胶囊覆盖成圆角或反过来。 */
    special: Boolean = false,
    /** 每键独立外观：这个键自己的按下动效（null 跟随全局）。 */
    pressEffectOverride: PressEffectStyle? = null,
    /** 每键独立外观：这个键自己的轮廓档位（null 跟随全局）。 */
    keyShapeOverride: KeyOverrideShape? = null,
): Modifier = composed {
    val visibility by rememberUpdatedState(glowVisibility.coerceIn(0f, 1f))
    val preferences = LocalKeyboardInputPreferences.current
    val pressEffect = pressEffectOverride ?: KeyboardSkins.current.pressEffect
    // 液态玻璃（玻璃开着才生效）代替按键上的视觉样式；蜂窝布局的六边形键不画（高光按圆角矩形画）。
    val liquidCap = applyMaterial && liquid && preferences.frostedGlass.enabled && !LocalHoneycombKeys.current &&
        com.kingzcheung.xime.ui.theme.LiquidGlass.enabled(androidx.compose.ui.platform.LocalContext.current)
    // 胶囊轮廓：给 visualMaterial / 液态玻璃一个“超过半高”的圆角（它们内部会夹到半高），亮边和透镜才跟胶囊对齐。
    val capsuleCap = (if (keyShapeOverride != null) keyShapeOverride == KeyOverrideShape.CAPSULE
        else KeyboardSkins.current.isCapsule(special)) && !LocalHoneycombKeys.current
    val capRadius = if (capsuleCap) 999.dp
        else (keyShapeOverride?.shape?.radius(LocalKeyCornerRadius.current) ?: LocalKeyCornerRadius.current)
    val paintedCap = when {
        liquidCap -> Modifier.liquidGlassCap(cap, capRadius, preferences.keyHighlightEnabled)
        applyMaterial -> cap.visualMaterial(VisualStyles.current, capRadius, materialLevel)
        else -> cap
    }
    val glowEnabled = preferences.keyGlowEnabled
    val motionEnabled = preferences.keyAnimationEnabled && animateCap
    // 键缝动效：在键帽上登记位置、旁观按下；没开时是空的。放在键帽缩放之前，登记的是不缩放的位置。
    val gapSource = keyGapLightSource(gapLight, holdMillis = gapLightHoldMillis, trigger = gapLightTrigger,
        slideLit = slideLit == true)
    if (!glowEnabled && !motionEnabled && pressEffect == com.kingzcheung.xime.settings.PressEffectStyle.NONE) {
        return@composed this.then(gapSource).then(paintedCap)
    }
    // One coherent colour per press, as in the reference; overlapping squares
    // vary in brightness instead of mixing three unrelated theme colours.
    // 光色跟随主题强调色（相邻几种色相）；单色主题用带一点冷暖的中性光，不再是固定的七彩。
    val themeAccent = com.kingzcheung.xime.ui.theme.LocalKeyboardPalette.current?.accent
    val glowColors = remember(themeAccent) { themeAccent?.let(::themedGlowPalette) ?: glowPalette }
    var color by remember(glowEnabled, motionEnabled) { mutableStateOf(glowColors.first()) }
    val elapsed = remember(glowEnabled, motionEnabled) { Animatable(1f) }
    val scope = rememberCoroutineScope()
    var animation by remember(glowEnabled, motionEnabled) { mutableStateOf<Job?>(null) }
    var particles by remember(glowEnabled, motionEnabled) { mutableStateOf(emptyList<GlowSquare>()) }
    // 按下位置（键帽坐标）：涟漪 / 墨滴从这里扩散；滑行/无坐标时退回键中心。
    var pressOrigin by remember(glowEnabled, motionEnabled) { mutableStateOf(Offset.Unspecified) }
    // 进度环：有长按动作的键按到长按生效为止；用单独的时钟，跟炫光/回弹的时长互不影响。
    val ringProgress = remember { Animatable(0f) }
    var ringJob by remember { mutableStateOf<Job?>(null) }
    // While the finger stays down (e.g. a repeating arrow key) the colour stays lit after the
    // squares finish, and only fades once the key is released.
    val held = remember(glowEnabled, motionEnabled) { Animatable(0f) }
    var release by remember(glowEnabled, motionEnabled) { mutableStateOf<Job?>(null) }
    DisposableEffect(glowEnabled, motionEnabled) {
        onDispose { animation?.cancel(); ringJob?.cancel() }
    }
    fun pressLight(origin: Offset = Offset.Unspecified) {
        animation?.cancel()
        release?.cancel()
        pressOrigin = origin
        ringJob?.cancel()
        if (pressEffect == PressEffectStyle.RING && gapLightHoldMillis != null && gapLightHoldMillis > 0L) {
            val holdMillis = gapLightHoldMillis.coerceAtMost(60_000L).toInt()
            ringJob = scope.launch {
                ringProgress.snapTo(0f)
                ringProgress.animateTo(1f, tween(holdMillis, easing = LinearEasing))
            }
        } else {
            scope.launch { ringProgress.snapTo(0f) }
        }
        if (glowEnabled) scope.launch { held.snapTo(KEY_GLOW_HOLD_ALPHA) }
        if (glowEnabled) {
            color = glowColors[Random.nextInt(glowColors.size)]
            particles = List(4) { index ->
                GlowSquare(0.2f + (index % 2) * 0.6f + (Random.nextFloat() - 0.5f) * 0.25f,
                    0.15f + (index / 2) * 0.7f + (Random.nextFloat() - 0.5f) * 0.25f,
                    0.85f + Random.nextFloat() * 0.50f,
                    Random.nextFloat() * 60f - 30f, Random.nextFloat() * 100f - 50f)
            }
        }
        animation = scope.launch {
            elapsed.snapTo(0f)
            // This is only the clock. Scale, travel and opacity each have their own
            // continuous nonlinear curve below; none waits at an intermediate state.
            val duration = when {
                glowEnabled -> KEY_GLOW_DURATION_MS
                motionEnabled -> KEY_CAP_DURATION_MS
                else -> KEY_PRESS_EFFECT_DURATION_MS
            }
            // Keep the original cap curve; motion-only stops its clock after cap recovery.
            elapsed.animateTo(duration.toFloat() / KEY_GLOW_DURATION_MS, tween(duration, easing = LinearEasing))
        }
    }
    fun releaseLight() {
        ringJob?.cancel()
        scope.launch { ringProgress.snapTo(0f) }
        if (glowEnabled) {
            release?.cancel()
            release = scope.launch { held.animateTo(0f, tween(KEY_GLOW_RELEASE_MS)) }
        }
    }
    val penWrites by rememberUpdatedState(LocalPenWritesOnKeyboard.current)
    val observed = this.pointerInput(glowEnabled, motionEnabled) {
        awaitEachGesture {
            // 只旁观 DOWN，因此同一帧内按下/松开也不会丢失动画；不干扰拂动和长按。
            val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            if (down.isConsumed || (penWrites && down.type.isPen())) return@awaitEachGesture
            pressLight(down.position)
            // Watch (never consume) until every pointer is up, then let the held colour fade.
            do {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.any { it.id == down.id && it.isConsumed }) break
            } while (event.changes.any { it.pressed })
            releaseLight()
        }
    }
    // 滑到哪个键按哪个键：手指滑到这个键上就像按下一样亮，滑走就淡出；起手的键手指一滑走就淡出，
    // 不再一直亮到松手（用户 11-16：要像三星键盘那样滑到哪亮到哪）。
    val slideState = remember(glowEnabled, motionEnabled) { arrayOfNulls<Boolean>(1) }
    LaunchedEffect(slideLit, glowEnabled, motionEnabled) {
        val before = slideState[0]
        slideState[0] = slideLit
        when (slideGlowStep(before, slideLit)) {
            SlideGlowStep.PRESS -> pressLight()
            SlideGlowStep.RELEASE -> releaseLight()
            SlideGlowStep.NONE -> Unit
        }
    }
    val animatedCap = if (motionEnabled) {
        // 回弹在 235 ms 结束，剩下的炫光帧不再重复更新缩放图层。
        val scale = remember(elapsed) { derivedStateOf(structuralEqualityPolicy()) { keyGlowScale(elapsed.value) } }
        Modifier.graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        }
    } else Modifier
    val painted = observed.then(gapSource).then(animatedCap).then(paintedCap)
    if (!glowEnabled && pressEffect == com.kingzcheung.xime.settings.PressEffectStyle.NONE) return@composed painted
    painted.drawWithCache {
        // A direction sector owns a disc-sized hit target, but its particles use one key's size.
        val lightSize = particleSize?.let { Size(it.width.toPx(), it.height.toPx()) } ?: size
        val lightOrigin = Offset((size.width - lightSize.width) / 2 + particleOffset.x.toPx(),
            (size.height - lightSize.height) / 2 + particleOffset.y.toPx())
        // Only the halo uses a gradient. The four particles must remain squares.
        val glowBrush = Brush.radialGradient(
            listOf(color.copy(alpha = 0.25f), Color.Transparent),
            center = Offset.Zero, radius = lightSize.maxDimension.coerceAtLeast(1f) * 0.8f,
        )
        val effectColor = themeAccent ?: Color.White
        val effectOrigin = pressOrigin.takeIf { it.x.isFinite() && it.y.isFinite() } ?: Offset(size.width / 2f, size.height / 2f)
        onDrawWithContent {
            // The glow sits above the key fill, so it must yield to the clear/undo warning colour.
            val shown = visibility
            if (shown <= 0f) { drawContent(); return@onDrawWithContent }
            val t = elapsed.value
            val hold = held.value * shown
            if (glowEnabled && t >= 1f && hold > 0f && particles.isNotEmpty()) drawRect(color, alpha = hold)
            if (glowEnabled && t < 1f && particles.isNotEmpty()) {
                val remaining = keyGlowRemaining(t)
                // The first rendered DOWN frame is already lit in the reference.
                val fade = remaining * shown
                val travel = keyGlowTravel(t)
                drawRect(color, alpha = maxOf(fade * 0.75f, hold))
                val glowCenter = lightOrigin + Offset(lightSize.width * 0.5f, lightSize.height * 0.55f)
                translate(glowCenter.x, glowCenter.y) {
                    drawRect(glowBrush, topLeft = -glowCenter, size = size, alpha = fade,
                        blendMode = BlendMode.Screen)
                }
                particles.forEach { square ->
                    val side = lightSize.minDimension * square.side * keyGlowSquareSize(t)
                    val center = Offset(
                        lightOrigin.x + lightSize.width * square.x,
                        lightOrigin.y + lightSize.height * (square.y - travel * 0.06f),
                    )
                    rotate(square.angle + square.spin * travel, center) {
                        drawKeyGlowSquare(color, center, side, fade)
                    }
                }
            }
            val holdingRing = pressEffect == PressEffectStyle.RING && (gapLightHoldMillis ?: 0L) > 0L
            if (pressEffect != PressEffectStyle.NONE) {
                if (holdingRing) {
                    val ring = ringProgress.value
                    if (ring > 0f && ring < 1f) drawPressEffect(PressEffectStyle.RING, ring, effectOrigin, effectColor, shown)
                } else if (t < 1f) {
                    drawPressEffect(pressEffect, t, effectOrigin, effectColor, shown)
                }
            }
            drawContent() // Keep glyphs sharp, above the light.
        }
    }
}

internal enum class SlideGlowStep { PRESS, RELEASE, NONE }

/**
 * 滑到哪个键按哪个键时一个键的炫光怎么变（[before] → [now]，见 keyGlow 的 slideLit）：
 * 手指滑上来亮一次；滑走淡出；起手的键开始滑（null → false）也淡出；滑完松手（false → null）交给原来的松手淡出。
 */
internal fun slideGlowStep(before: Boolean?, now: Boolean?): SlideGlowStep = when {
    now == true && before != true -> SlideGlowStep.PRESS
    now != true && before == true -> SlideGlowStep.RELEASE
    now == false && before == null -> SlideGlowStep.RELEASE
    else -> SlideGlowStep.NONE
}

/** Narrow feather around a square, preserving straight sides and four corners. */
internal fun DrawScope.drawKeyGlowSquare(color: Color, center: Offset, side: Float, alpha: Float) {
    for (layer in 2 downTo 0) {
        val edge = side * layer * 0.015f
        val extent = side + edge * 2f
        drawRoundRect(
            color = color,
            topLeft = center - Offset(extent / 2f, extent / 2f),
            size = Size(extent, extent),
            cornerRadius = CornerRadius(side * 0.09f + edge),
            alpha = alpha * if (layer == 0) 0.22f else 0.035f,
            blendMode = BlendMode.Screen,
        )
    }
}

/** 按下动效：涟漪是一圈由按点扩散并淡出的光，墨滴是两团软光慢慢摊开。只画在键帽的矩形范围内。 */
private fun DrawScope.drawPressEffect(style: com.kingzcheung.xime.settings.PressEffectStyle, t: Float, origin: Offset, color: Color, visibility: Float) {
    val p = t.coerceIn(0f, 1f)
    val eased = 1f - (1f - p) * (1f - p)
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val center = Offset(origin.x.coerceIn(0f, w), origin.y.coerceIn(0f, h))
    val maxR = minOf(w, h) * 0.52f
    clipRect(0f, 0f, w, h) {
        when (style) {
            com.kingzcheung.xime.settings.PressEffectStyle.RIPPLE -> {
                val r = maxR * (0.18f + 0.82f * eased)
                val alpha = (1f - p).coerceIn(0f, 1f) * 0.7f * visibility
                drawCircle(color = color.copy(alpha = alpha), radius = r, center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = (1.8.dp.toPx() * (1f - p * 0.4f)).coerceAtLeast(1f)))
                drawCircle(color = color.copy(alpha = alpha * 0.35f), radius = r * 0.72f, center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.dp.toPx()))
            }
            com.kingzcheung.xime.settings.PressEffectStyle.INK -> {
                val r = maxR * (0.2f + 0.8f * eased)
                val alpha = (1f - p).coerceIn(0f, 1f) * visibility
                drawCircle(color = color.copy(alpha = alpha * 0.30f), radius = r, center = center)
                drawCircle(color = color.copy(alpha = alpha * 0.32f), radius = r * 0.55f, center = center)
            }
            com.kingzcheung.xime.settings.PressEffectStyle.SPARK -> {
                val fade = (1f - p).coerceIn(0f, 1f) * visibility
                for (i in 0 until 9) {
                    val angle = (-90f + i * 40f) * (Math.PI / 180.0)
                    val reach = maxR * (0.52f + (i % 3) * 0.20f)
                    val d = reach * eased
                    val x = center.x + (kotlin.math.cos(angle) * d).toFloat()
                    val y = center.y + (kotlin.math.sin(angle) * d).toFloat()
                    val radius = (if (i % 2 == 0) 2.4f else 1.6f).dp.toPx() * (1f - p * 0.7f)
                    drawCircle(color.copy(alpha = fade * (if (i % 2 == 0) 0.9f else 0.6f)), radius = radius, center = Offset(x, y))
                    if (i % 2 == 0) {
                        val arm = radius * 2.6f
                        drawLine(color.copy(alpha = fade * 0.72f), Offset(x - arm, y), Offset(x + arm, y), strokeWidth = 1.dp.toPx())
                        drawLine(color.copy(alpha = fade * 0.72f), Offset(x, y - arm), Offset(x, y + arm), strokeWidth = 1.dp.toPx())
                    }
                }
                drawCircle(color.copy(alpha = fade * 0.18f), radius = maxR * 0.35f * (1f - p), center = center)
            }
            com.kingzcheung.xime.settings.PressEffectStyle.HALO -> {
                val fade = (1f - p).coerceIn(0f, 1f) * visibility
                val r = maxR * (0.35f + 0.65f * eased)
                for (k in 3 downTo 1) {
                    drawCircle(color.copy(alpha = 0.10f * fade * (4 - k)), radius = r * (0.55f + 0.15f * k), center = center)
                }
                drawCircle(color.copy(alpha = 0.50f * fade), radius = r, center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = (1.4.dp.toPx() * (1f - p * 0.5f)).coerceAtLeast(0.8f)))
            }
            com.kingzcheung.xime.settings.PressEffectStyle.BOUNCE -> {
                val c1 = 1.70158f
                val c3 = c1 + 1f
                val u = p - 1f
                val back = 1f + c3 * u * u * u + c1 * u * u
                val fade = (1f - p).coerceIn(0f, 1f) * visibility
                val r = (maxR * (0.28f + 0.78f * back)).coerceIn(0f, maxR * 1.12f)
                drawCircle(color.copy(alpha = 0.62f * fade), radius = r, center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(
                        width = (2f.dp.toPx() * (1f - p * 0.45f)).coerceAtLeast(1f)))
                val inner = maxR * (0.16f + 0.10f * (1f - p))
                drawCircle(color.copy(alpha = 0.25f * fade), radius = inner, center = center)
                drawCircle(color.copy(alpha = 0.45f * fade), radius = inner, center = center,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1f.dp.toPx()))
            }
            com.kingzcheung.xime.settings.PressEffectStyle.WAVE -> {
                // 波纹：两圈横向拉宽的椭圆波从按点荡开
                for (k in 0..1) {
                    val phase = ((p + k * 0.35f) % 1f + 1f) % 1f
                    val grow = 1f - (1f - phase) * (1f - phase)
                    val alpha = (1f - phase).coerceIn(0f, 1f) * 0.62f * visibility
                    val ew = maxR * 1.6f * (0.35f + 0.65f * grow)
                    val eh = ew * 0.52f
                    drawOval(
                        color = color.copy(alpha = alpha),
                        topLeft = Offset(center.x - ew / 2f, center.y - eh / 2f),
                        size = androidx.compose.ui.geometry.Size(ew, eh),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(
                            width = (1.7.dp.toPx() * (1f - phase * 0.4f)).coerceAtLeast(1f))
                    )
                }
            }
            com.kingzcheung.xime.settings.PressEffectStyle.SPIRAL -> {
                // 旋涡：三段弧绕按点旋转着扩散
                val fade = (1f - p).coerceIn(0f, 1f) * visibility
                val stroke = androidx.compose.ui.graphics.drawscope.Stroke(
                    width = 2.dp.toPx(), cap = androidx.compose.ui.graphics.StrokeCap.Round)
                for (i in 0..2) {
                    val radius = maxR * (0.34f + 0.58f * eased) * (1f - i * 0.12f)
                    val start = -90f + p * 240f + i * 120f
                    drawArc(
                        color = color.copy(alpha = fade * (0.7f - i * 0.18f)),
                        startAngle = start,
                        sweepAngle = 96f * (1f - p * 0.28f),
                        useCenter = false,
                        topLeft = Offset(center.x - radius, center.y - radius),
                        size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                        style = stroke,
                    )
                }
                drawCircle(color.copy(alpha = fade * 0.22f), radius = maxR * 0.16f * (1f - p * 0.5f), center = center)
            }
            com.kingzcheung.xime.settings.PressEffectStyle.BUBBLE -> {
                // 泡泡：几颗小气泡从按点摇摇晃晃往上飘
                val base = maxR * 0.95f
                for (i in 0 until 5) {
                    val phase = ((p + i * 0.17f) % 1f + 1f) % 1f
                    val rise = phase.coerceIn(0f, 1f)
                    val x = center.x + kotlin.math.sin(rise * 6.2f + i * 1.7f) * maxR * 0.24f
                    val y = center.y - base * rise
                    val radius = maxR * (0.06f + 0.035f * (i % 3)) * (1f - rise * 0.25f)
                    val alpha = (1f - rise).coerceIn(0f, 1f) * 0.75f * visibility
                    drawCircle(color.copy(alpha = alpha * 0.22f), radius = radius, center = Offset(x, y))
                    drawCircle(color.copy(alpha = alpha), radius = radius, center = Offset(x, y),
                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.1.dp.toPx()))
                }
            }
            com.kingzcheung.xime.settings.PressEffectStyle.RING -> {
                val ringCenter = Offset(w / 2f, h / 2f)
                val radius = minOf(w, h) * 0.34f
                drawCircle(color.copy(alpha = 0.22f * visibility), radius = radius, center = ringCenter,
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.dp.toPx()))
                drawArc(color = color.copy(alpha = visibility * (1f - p * 0.25f)), startAngle = -90f, sweepAngle = 360f * p,
                    useCenter = false, topLeft = Offset(ringCenter.x - radius, ringCenter.y - radius),
                    size = androidx.compose.ui.geometry.Size(radius * 2f, radius * 2f),
                    style = androidx.compose.ui.graphics.drawscope.Stroke(width = 2.4.dp.toPx(),
                        cap = androidx.compose.ui.graphics.StrokeCap.Round))
                drawCircle(color.copy(alpha = visibility * 0.85f), radius = 1.8.dp.toPx(),
                    center = Offset(ringCenter.x, ringCenter.y - radius))
            }
            else -> Unit
        }
    }
}

/**
 * 强调色两侧 ±40° 的五个色相，统一成柔和高亮（Screen 混合下不刺眼，也不压过强提示色）。
 * 强调色接近灰（iOS 渐变/玻璃、黑白主题）时没有色相可跟，返回 null 用原来的七彩光，不再退成白光。
 */
internal fun themedGlowPalette(accent: Color): List<Color>? {
    val hsv = FloatArray(3)
    android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
    if (hsv[1] < .15f) return null
    val saturation = hsv[1].coerceIn(.35f, .55f)
    return listOf(0f, -20f, 20f, -40f, 40f).map { shift ->
        Color(android.graphics.Color.HSVToColor(floatArrayOf((hsv[0] + shift + 360f) % 360f, saturation, .96f)))
    }
}

private val glowPalette = listOf(
    Color(0xFF83E8AC), Color(0xFFFFD58F), Color(0xFF9C9AEC),
    Color(0xFFB19BCC), Color(0xFFEFACD2), Color(0xFFD9ED8B), Color(0xFF89E9D0),
)

// Measured cap widths from the user's 2026-09-24 recording, relative to rest.
// Cubic Hermite interpolation keeps velocity continuous between captured frames.
private val capTimes = floatArrayOf(0f, 17f, 33f, 50f, 67f, 83f, 100f, 117f, 133f, 150f, 167f, 183f, 200f, 217f, 235f)
private val capScales = floatArrayOf(1f, .952f, .852f, .752f, .686f, .667f, .743f, .867f, .967f, 1.029f, 1.052f, 1.052f, 1.033f, 1.014f, 1f)

internal fun keyGlowScale(t: Float): Float {
    val ms = t.coerceIn(0f, 1f) * 500f
    if (ms >= capTimes.last()) return 1f
    val i = (0 until capTimes.lastIndex).first { ms < capTimes[it + 1] }
    val span = capTimes[i + 1] - capTimes[i]
    val x = (ms - capTimes[i]) / span
    fun slope(j: Int): Float = if (j == 0 || j == capTimes.lastIndex) 0f else
        (capScales[j + 1] - capScales[j - 1]) / (capTimes[j + 1] - capTimes[j - 1])
    val x2 = x * x
    val x3 = x2 * x
    return (2f * x3 - 3f * x2 + 1f) * capScales[i] +
        (x3 - 2f * x2 + x) * span * slope(i) +
        (-2f * x3 + 3f * x2) * capScales[i + 1] +
        (x3 - x2) * span * slope(i + 1)
}

/** Keep visible square faces during the tail, instead of collapsing to dots. */
internal fun keyGlowSquareSize(t: Float): Float = 0.3f + 0.7f * (1f - t.coerceIn(0f, 1f))

/** Opacity has an independent smooth tail across the complete 500 ms. */
internal fun keyGlowRemaining(t: Float): Float {
    val remaining = 1f - t.coerceIn(0f, 1f)
    return remaining * remaining * (3f - 2f * remaining)
}

/** Rotation and outward travel start fast and decelerate continuously. */
internal fun keyGlowTravel(t: Float): Float {
    val remaining = 1f - t.coerceIn(0f, 1f)
    return 1f - remaining * remaining * remaining * remaining
}
