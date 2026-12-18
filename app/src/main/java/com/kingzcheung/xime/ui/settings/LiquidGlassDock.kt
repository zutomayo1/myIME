package com.kingzcheung.xime.ui.settings

import android.graphics.RuntimeShader
import androidx.compose.ui.graphics.CompositingStrategy
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sign

internal data class DockTabItem(val label: String, val icon: ImageVector)

/**
 * 按 FlClash 的 prism_ui NavigationDock 规格实现的悬浮液态玻璃底栏：
 * bar 62dp、左右 21dp、内边距 4dp、最大 360dp；真实背景模糊 + 饱和度提升；
 * 选中镜片静止是淡色托盘，按下抬起变成透明镜片并放大内容；支持拖拽镜片与回弹。
 */
@Composable
internal fun LiquidGlassDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    backdropLayer: GraphicsLayer?,
    blurLayer: GraphicsLayer?,
    useBackdropBlur: Boolean,
    rootOrigin: Offset,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val dark = tokens.dark
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = maxOf(21.dp, bottomInset)
    val agsSupported = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && backdropLayer != null
    val glassShader = remember(agsSupported) {
        if (agsSupported && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) createDockGlassShader() else null
    }
    val glassBlurPx = with(density) { 15.6.dp.toPx() }
    val glassEffect = remember(glassShader, glassBlurPx) {
        if (glassShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            buildDockGlassEffect(glassShader, glassBlurPx)
        } else null
    }
    val barShape = RoundedCornerShape(31.dp)
    var barOriginInRoot by remember { mutableStateOf(Offset.Zero) }

    val lens = remember { Animatable(selected.toFloat()) }
    val lift = remember { Animatable(0f) }
    val swell = remember { Animatable(0f) }
    val stretch = remember { Animatable(0f) }
    val glow = remember { Animatable(0f) }
    var touchGlowCenter by remember { mutableStateOf(Offset.Zero) }
    var pressedIndex by remember { mutableStateOf<Int?>(null) }
    val currentSelected by rememberUpdatedState(selected)
    val currentItems by rememberUpdatedState(items)

    // 选中项变化时镜片滑向新位置（travel spring 400ms, bounce 0.15 近似）
    LaunchedEffect(selected) {
        if (pressedIndex == null) {
            scope.launch { lens.animateTo(selected.toFloat(), spring(dampingRatio = 0.76f, stiffness = 250f)) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 21.dp, end = 21.dp, bottom = bottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 360.dp)
                .fillMaxWidth()
                .height(62.dp)
                .graphicsLayer {
                    val s = 1f + 0.012f * swell.value
                    scaleX = s
                    scaleY = s
                }
                .shadow(
                    elevation = 12.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.22f),
                )
                .onGloballyPositioned { barOriginInRoot = it.positionInRoot() - rootOrigin }
                .clip(barShape)
                .drawBehind {
                    if (agsSupported) return@drawBehind
                    val radius = CornerRadius(31.dp.toPx(), 31.dp.toPx())
                    val shapePath = androidx.compose.ui.graphics.Path().apply {
                        addRoundRect(
                            androidx.compose.ui.geometry.RoundRect(
                                left = 0f, top = 0f, right = size.width, bottom = size.height,
                                cornerRadius = radius,
                            )
                        )
                    }
                    // 1) 真实背景模糊（API 31+），对齐 bar 在内容层中的位置
                    if (useBackdropBlur && blurLayer != null) {
                        clipPath(shapePath) {
                            translate(left = -barOriginInRoot.x, top = -barOriginInRoot.y) {
                                drawLayer(blurLayer)
                            }
                        }
                    } else {
                        // Android 8-11 降级：更实的磨砂底，避免透出清晰内容
                        drawRoundRect(
                            color = if (dark) Color(0xFF22252C).copy(alpha = 0.88f)
                            else Color(0xFFF4F4F7).copy(alpha = 0.92f),
                            cornerRadius = radius,
                        )
                    }
                    // 2) prism_ui LiquidGlassStyle.pill 的 tint：
                    // light #93F4F4F4 (alpha .58) + contrast/saturation；dark 深色玻璃 alpha .48
                    val base = if (dark) listOf(
                        Color(0xFF262A33).copy(alpha = 0.52f),
                        Color(0xFF1F222A).copy(alpha = 0.48f),
                        Color(0xFF1A1D24).copy(alpha = 0.52f),
                    ) else listOf(
                        Color(0xFFF7F7F8).copy(alpha = 0.54f),
                        Color(0xFFF4F4F4).copy(alpha = 0.58f),
                        Color(0xFFEFEFF1).copy(alpha = 0.56f),
                    )
                    drawRoundRect(brush = Brush.verticalGradient(base), cornerRadius = radius)
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (dark) 0.08f else 0.18f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = size.height * 0.58f,
                        ),
                        cornerRadius = radius,
                    )
                    // 3) rim 高光：上缘最强、下缘次之、两端收暗（rimFocus=0）
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (dark) listOf(
                                Color.White.copy(alpha = 0.36f),
                                Color.White.copy(alpha = 0.04f),
                                Color.White.copy(alpha = 0.16f),
                            ) else listOf(
                                Color.White.copy(alpha = 0.95f),
                                Color.White.copy(alpha = 0.24f),
                                Color.White.copy(alpha = 0.62f),
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                        cornerRadius = radius,
                        style = Stroke(width = 1.25.dp.toPx()),
                    )
                    // 4) hairline：light 0.35 细黑外线；dark 无
                    if (!dark) {
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.13f),
                            cornerRadius = radius,
                            style = Stroke(width = 0.67.dp.toPx()),
                        )
                    }
                    // 5) 内侧折射亮边
                    val inset = 1.5.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (dark) 0.06f else 0.18f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(
                            (31.dp.toPx() - inset).coerceAtLeast(0f),
                            (31.dp.toPx() - inset).coerceAtLeast(0f),
                        ),
                        style = Stroke(width = 0.6.dp.toPx()),
                    )
                },
        ) {
            if (agsSupported && glassShader != null && glassEffect != null && backdropLayer != null) {
                // AGSL 着色器：真实折射（圆角 bevel 位移采样）+ 饱和度 + 顶部/底部 rim 反射 + 细黑 hairline + 触控高光
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            compositingStrategy = CompositingStrategy.Offscreen
                            renderEffect = glassEffect
                        }
                        .drawBehind {
                            updateDockGlassUniforms(
                                shader = glassShader,
                                widthPx = size.width,
                                heightPx = size.height,
                                densityPx = density.density,
                                dark = dark,
                                glowCenter = touchGlowCenter,
                                glowValue = glow.value,
                            )
                            translate(left = -barOriginInRoot.x, top = -barOriginInRoot.y) {
                                drawLayer(backdropLayer!!)
                            }
                        }
                )
            }
            val innerWidth = maxWidth - 8.dp
            val layout = remember(innerWidth) { computeDockLayout(innerWidth.value, items.size) }

            fun positionAt(dx: Float): Float {
                val pos = layout.positionOf(dx)
                return when {
                    pos < 0f -> -rubberBand(-pos, 0.35f)
                    pos > layout.last -> layout.last + rubberBand(pos - layout.last, 0.35f)
                    else -> pos
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            if (pressedIndex != null) return@awaitEachGesture
                            val downX = down.position.x
                            val padPx = 4f * density.density
                            touchGlowCenter = Offset(downX + padPx, down.position.y + padPx)
                            scope.launch { glow.animateTo(1f, tween(120)) }
                            val downPos = positionAt(downX / density.density)
                            val downIndex = layout.indexAt(downPos)
                            pressedIndex = downIndex
                            scope.launch { swell.animateTo(1f, spring(dampingRatio = 0.593f, stiffness = 311f)) }
                            scope.launch { lift.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 260f)) }
                            scope.launch { lens.animateTo(downIndex.toFloat(), spring(dampingRatio = 0.76f, stiffness = 250f)) }
                            var dragging = false
                            val pressX = down.position.x
                            var finished = false
                            while (!finished) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val commit = event.type == PointerEventType.Release
                                    val releaseIndex = pressedIndex
                                    pressedIndex = null
                                    finished = true
                                    val target = if (commit && releaseIndex != null) releaseIndex else currentSelected
                                    if (commit && releaseIndex != null && releaseIndex != currentSelected) {
                                        onSelect(releaseIndex)
                                    } else {
                                        // 选中项没变（拖回原位或按下同一项）时自己把镜片送回原位
                                        scope.launch {
                                            lens.animateTo(target.toFloat(), spring(dampingRatio = 0.76f, stiffness = 250f))
                                        }
                                    }
                                    // 各自动画放独立协程：lens 的动画互相抢占取消时不能把 lift 卡在 1
                                    scope.launch { glow.animateTo(0f, tween(360)) }
                                    scope.launch { stretch.animateTo(0f, spring(dampingRatio = 0.593f, stiffness = 311f)) }
                                    scope.launch { swell.animateTo(0f, spring(dampingRatio = 0.593f, stiffness = 311f)) }
                                    scope.launch {
                                        // 等选中切换触发的 LaunchedEffect 启动完再回落，视觉上镜片先到位再落下
                                        kotlinx.coroutines.delay(140)
                                        lift.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 300f))
                                    }
                                } else {
                                    val dxPx = change.position.x
                                    if (!dragging && abs(dxPx - pressX) >= viewConfiguration.touchSlop) dragging = true
                                    if (dragging) {
                                        val overshoot = dxPx - dxPx.coerceIn(0f, innerWidth.toPx())
                                        scope.launch {
                                            stretch.animateTo(
                                                rubberBand(overshoot, 54f * 7f / 32f * density.density),
                                                spring(dampingRatio = 0.6f, stiffness = 500f),
                                            )
                                        }
                                        touchGlowCenter = Offset(dxPx + padPx, change.position.y + padPx)
                                        val pos = positionAt(dxPx / density.density)
                                        scope.launch { lens.animateTo(pos, spring(dampingRatio = 0.9f, stiffness = 1024f)) }
                                        val idx = layout.indexAt(pos).coerceIn(0, currentItems.lastIndex.coerceAtLeast(0))
                                        if (idx != pressedIndex) {
                                            pressedIndex = idx
                                            haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }
                    },
            ) {
                val liftValue = lift.value.coerceIn(0f, 1f)
                val lensRect = layout.lensRect(lens.value, stretch.value, 54f, liftValue)
                val platterShape = RoundedCornerShape((minOf(lensRect.width, lensRect.height) / 2f).dp)
                val platterColor = (if (dark) Color(0xFF151218) else Color(0xFFE8E0E9)).copy(alpha = 0.85f)
                val baseRow = layout

                // 选中镜片托盘（抬起时淡出，变成透明玻璃镜片）
                if (liftValue < 0.995f) {
                    Box(
                        modifier = Modifier
                            .offset(x = lensRect.left.dp, y = lensRect.top.dp)
                            .width(lensRect.width.dp)
                            .height(lensRect.height.dp)
                            .clip(platterShape)
                            .background(platterColor.copy(alpha = 0.85f * (1f - liftValue))),
                    )
                }

                // 目的地行（按 prism layout 的单元宽度与 inset 排版）
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = baseRow.inset.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    items.forEachIndexed { index, item ->
                        val isSelected = index == selected
                        val inLens = liftValue > 0.01f && index == pressedIndex
                        val baseColor by animateColorAsState(
                            targetValue = if (isSelected && liftValue < 0.5f) tokens.primary else tokens.onSurfaceVariant,
                            animationSpec = tween(160),
                            label = "dockTabColor",
                        )
                        Box(
                            modifier = Modifier
                                .width(baseRow.cells.getOrElse(index) { 0f }.dp)
                                .fillMaxHeight()
                                .graphicsLayer { alpha = if (inLens) 1f - liftValue else 1f },
                            contentAlignment = Alignment.Center,
                        ) {
                            TabContent(item, baseColor)
                        }
                    }
                }

                // 抬起后的透明玻璃镜片：高光边 + 放大内容（1 + 0.16*lift）
                if (liftValue > 0.01f) {
                    val pressed = pressedIndex ?: selected
                    val idx = pressed.coerceIn(0, items.lastIndex.coerceAtLeast(0))
                    Box(
                        modifier = Modifier
                            .offset(x = lensRect.left.dp, y = lensRect.top.dp)
                            .width(lensRect.width.dp)
                            .height(lensRect.height.dp)
                            .clip(platterShape)
                            .graphicsLayer { alpha = liftValue }
                            .drawBehind {
                                val r = CornerRadius(size.height / 2f, size.height / 2f)
                                drawRoundRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = if (dark) 0.42f else 0.75f),
                                            Color.White.copy(alpha = 0.08f),
                                            Color.White.copy(alpha = if (dark) 0.20f else 0.42f),
                                        ),
                                        start = Offset.Zero,
                                        end = Offset(size.width, size.height),
                                    ),
                                    cornerRadius = r,
                                    style = Stroke(width = 1.1.dp.toPx()),
                                )
                                drawRoundRect(
                                    brush = Brush.radialGradient(
                                        colors = listOf(
                                            Color.White.copy(alpha = if (dark) 0.08f else 0.15f),
                                            Color.Transparent,
                                        ),
                                        center = Offset(size.width * 0.5f, size.height * 0.12f),
                                        radius = size.width * 0.85f,
                                    ),
                                    cornerRadius = r,
                                )
                                // 镜面斜向反射带
                                drawRoundRect(
                                    brush = Brush.linearGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = if (dark) 0.16f else 0.32f),
                                            Color.Transparent,
                                        ),
                                        start = Offset(size.width * 0.10f, size.height * 0.05f),
                                        end = Offset(size.width * 0.52f, size.height * 0.95f),
                                    ),
                                    cornerRadius = r,
                                )
                            },
                    ) {
                        val cellCenterX = layout.centers.getOrElse(idx) { 0f }
                        val cellW = layout.cells.getOrElse(idx) { 0f }
                        val localCenterX = cellCenterX - lensRect.left
                        val localCenterY = 27f - lensRect.top
                        Box(
                            modifier = Modifier
                                .offset(x = (localCenterX - cellW / 2f).dp, y = (localCenterY - 27f).dp)
                                .width(cellW.dp)
                                .height(54.dp)
                                .graphicsLayer {
                                    val s = 1f + 0.16f * liftValue
                                    scaleX = s
                                    scaleY = s
                                    transformOrigin = TransformOrigin.Center
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            items.getOrNull(idx)?.let { TabContent(it, tokens.primary) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContent(item: DockTabItem, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(1.dp))
        Text(item.label, fontSize = 10.sp, lineHeight = 12.sp, color = color, fontWeight = FontWeight.Medium, maxLines = 1)
    }
}

private data class DockLayout(
    val inset: Float,
    val cells: List<Float>,
    val lenses: List<Float>,
    val centers: List<Float>,
) {
    val last: Int get() = cells.size - 1
    fun pitchAt(position: Float): Float {
        if (last < 1) return cells.firstOrNull() ?: 1f
        val i = floor(position).toInt().coerceIn(0, last - 1)
        return centers[i + 1] - centers[i]
    }
    fun centerAt(position: Float): Float {
        if (cells.isEmpty()) return 0f
        if (last < 1) return centers.first() + position * pitchAt(0f)
        val i = floor(position).toInt().coerceIn(0, last - 1)
        return centers[i] + (position - i) * pitchAt(position)
    }
    fun lensAt(position: Float): Float {
        if (cells.isEmpty()) return 0f
        val clamped = position.coerceIn(0f, last.toFloat())
        val i = floor(clamped).toInt()
        if (i >= last) return lenses[last]
        return lenses[i] + (lenses[i + 1] - lenses[i]) * (clamped - i)
    }
    /** position 是目的地坐标（0..last 可带小数），先换算成横坐标再找所在单元。 */
    fun indexAt(position: Float): Int {
        val centerX = centerAt(position)
        var end = inset
        for (i in 0 until last) {
            end += cells[i]
            if (centerX < end) return i
        }
        return last.coerceAtLeast(0)
    }
    fun positionOf(dx: Float): Float {
        if (cells.isEmpty()) return 0f
        var i = 0
        while (i < last - 1 && dx > centers[i + 1]) i++
        return i + (dx - centers[i]) / pitchAt(i.toFloat())
    }
    fun lensRect(position: Float, stretch: Float, height: Float, lift: Float): androidx.compose.ui.geometry.Rect {
        val growth = 8f * 2f * lift
        val width = (lensAt(position) + growth) * (1f + stretch)
        val lensHeight = (height + growth) * (1f - stretch * 1.4f)
        val center = centerAt(position)
        return androidx.compose.ui.geometry.Rect(
            left = center - width / 2f,
            top = (height - lensHeight) / 2f,
            right = center + width / 2f,
            bottom = (height + lensHeight) / 2f,
        )
    }
}


private const val DOCK_GLASS_AGSL = """
uniform shader uContent;
uniform float2 uSize;
uniform float uDensity;
uniform float uRadius;
uniform float uRefraction;
uniform float uBevel;
uniform float uLineWidth;
uniform float uHairline;
uniform float uSaturation;
uniform float uBrightness;
uniform float3 uTint;
uniform float uTintAlpha;
uniform float uRim;
uniform float uRimWidth;
uniform float uRimFocus;
uniform float2 uGlowCenter;
uniform float uGlowStrength;
uniform float uGlowReach;
uniform float uGlowWash;

half4 main(float2 fragCoord) {
    float2 halfSize = uSize * 0.5;
    float2 centered = fragCoord - halfSize;
    float radius = min(uRadius, min(halfSize.x, halfSize.y));
    float2 q = abs(centered) - halfSize + float2(radius);
    float sdf = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - radius;
    float inset = max(-sdf, 0.0);
    float coverage = clamp(0.5 - sdf, 0.0, 1.0);

    float sx = centered.x < 0.0 ? -1.0 : 1.0;
    float sy = centered.y < 0.0 ? -1.0 : 1.0;
    float2 normal;
    if (q.x > 0.0 && q.y > 0.0) {
        normal = normalize(q) * float2(sx, sy);
    } else if (q.x > q.y) {
        normal = float2(sx, 0.0);
    } else {
        normal = float2(0.0, sy);
    }

    float halfMinor = min(halfSize.x, halfSize.y);
    float bevel = max(min(uBevel, halfMinor * 0.5), 0.001);
    float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
    float depth = min(uRefraction, halfMinor) * (1.0 - sqrt(max(0.0, 1.0 - rise * rise)));
    float2 shift = -normal * depth;

    half4 sampled = uContent.eval(fragCoord + shift);
    float alpha = float(sampled.a);
    float3 color = alpha > 0.0001 ? float3(sampled.rgb) / alpha : float3(0.0);
    float luma = dot(color, float3(0.2126, 0.7152, 0.0722));
    color = mix(float3(luma), color, uSaturation) * uBrightness;

    float tintA = uTintAlpha;
    float3 glass = color * (1.0 - tintA) + uTint * tintA;
    float3 premul = glass * coverage;

    float within = max(inset - uLineWidth, 0.0);
    float rise2 = normal.y * normal.y;
    float rise4 = rise2 * rise2;
    float rise16 = rise4 * rise4 * rise4 * rise4;
    float facing = mix(rise2, 0.5 * rise2 * abs(normal.y) * (1.0 + rise16), uRimFocus);
    float band = clamp(1.0 - within / max(uRimWidth, 0.001), 0.0, 1.0);
    float shine = clamp(uRim * facing * band, 0.0, 1.0);
    premul += (float3(coverage) - premul) * shine;

    if (uHairline > 0.0) {
        float line = clamp((uLineWidth - inset) / (1.0 / max(uDensity, 0.001)) + 0.5, 0.0, 1.0);
        float3 dark = max(color - float3(0.298), color * 0.22);
        float3 lined = mix(color, dark, uHairline);
        premul = mix(premul, lined * coverage, line);
    }

    if (uGlowStrength > 0.0) {
        float2 toGlow = fragCoord - uGlowCenter;
        float reach = max(uGlowReach * uGlowReach, 1.0);
        float g = exp(-dot(toGlow, toGlow) / reach);
        float glowAmount = uGlowStrength * coverage * mix(g, 1.0, uGlowWash);
        premul += float3(glowAmount);
    }

    float3 outRgb = clamp(premul, float3(0.0), float3(coverage));
    return half4(outRgb, coverage);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun createDockGlassShader(): RuntimeShader = RuntimeShader(DOCK_GLASS_AGSL)

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildDockGlassEffect(shader: RuntimeShader, blurPx: Float): androidx.compose.ui.graphics.RenderEffect {
    val blur = android.graphics.RenderEffect.createBlurEffect(blurPx, blurPx, android.graphics.Shader.TileMode.CLAMP)
    val runtime = android.graphics.RenderEffect.createRuntimeShaderEffect(shader, "uContent")
    return android.graphics.RenderEffect.createChainEffect(runtime, blur).asComposeRenderEffect()
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun updateDockGlassUniforms(
    shader: RuntimeShader,
    widthPx: Float,
    heightPx: Float,
    densityPx: Float,
    dark: Boolean,
    glowCenter: Offset,
    glowValue: Float,
) {
    val radiusPx = 31f * densityPx
    val lineWidthPx = 0.67f * densityPx
    val rimWidthPx = 1.3f * densityPx
    val tint = if (dark) floatArrayOf(0.149f, 0.165f, 0.200f) else floatArrayOf(0.957f, 0.957f, 0.957f)
    val tintAlpha = if (dark) 0.48f else 0.58f
    val saturation = if (dark) 1.925f else 2.1f
    val rim = if (dark) 0.35f else 0.60f
    val hairline = if (dark) 0.0f else 0.35f
    val g = glowValue.coerceIn(0f, 1f)
    val glowStrength = 0.06f * g * g
    val glowReach = 28f * (1f + 3f * (1f - g)) * densityPx
    shader.setFloatUniform("uSize", widthPx, heightPx)
    shader.setFloatUniform("uDensity", densityPx)
    shader.setFloatUniform("uRadius", radiusPx)
    shader.setFloatUniform("uRefraction", 60f * densityPx)
    shader.setFloatUniform("uBevel", 20f * densityPx)
    shader.setFloatUniform("uLineWidth", lineWidthPx)
    shader.setFloatUniform("uHairline", hairline)
    shader.setFloatUniform("uSaturation", saturation)
    shader.setFloatUniform("uBrightness", 1f)
    shader.setFloatUniform("uTint", tint[0], tint[1], tint[2])
    shader.setFloatUniform("uTintAlpha", tintAlpha)
    shader.setFloatUniform("uRim", rim)
    shader.setFloatUniform("uRimWidth", rimWidthPx)
    shader.setFloatUniform("uRimFocus", 0f)
    shader.setFloatUniform("uGlowCenter", glowCenter.x, glowCenter.y)
    shader.setFloatUniform("uGlowStrength", glowStrength)
    shader.setFloatUniform("uGlowReach", glowReach)
    shader.setFloatUniform("uGlowWash", 0.7f)
}

/** prism_ui _dockLayout：四个双字中文标签（rooms=54，shortTitles=true）的精确公式。 */
private fun computeDockLayout(span: Float, count: Int): DockLayout {
    if (count <= 0) return DockLayout(4f, emptyList(), emptyList(), emptyList())
    val barPadding = 4f
    val maxItemExtent = 86f
    val minCell = 54f
    val titleRoom = 12f
    val crowdedOverlap = 20f
    val shortestRoom = 54f // max(minCell, 2 个中文字宽 20 + titleRoom)
    val rooms = List(count) { shortestRoom }
    val widest = 20f
    if (count <= 3) {
        val lens = (span + barPadding * 2 * (count - 1)) / count.coerceAtLeast(1)
        return evenLayout(span, count, lens, barPadding)
    }
    val slack = if (count == 4) 82f else 78f
    val total = rooms.sum()
    if (span < total + slack) return titledLayout(span, rooms, crowdedOverlap)
    val rest = if (count == 4) 40f / 3f else 8.25f
    var lens = maxOf((span + rest * (count - 1)) / count, widest + 40f)
    val most = if (count == 4) 22f else 20f
    if ((lens * count - span) / (count - 1) > most) {
        val loose = if (count == 4) 28f else 22f
        return titledLayout(span, rooms, loose)
    }
    if (count == 4) lens = maxOf(lens, 94f)
    return evenLayout(span, count, lens, barPadding)
}

private fun evenLayout(span: Float, count: Int, lens: Float, barPadding: Float): DockLayout {
    if (count <= 1) {
        return DockLayout(barPadding, listOf(maxOf(span - barPadding * 2, 0f)), listOf(if (count == 1) span else lens), listOf(span / 2f))
    }
    val overlap = (lens * count - span) / (count - 1)
    val inset = overlap / 2f
    val cell = maxOf(lens - overlap, 0f)
    val cells = List(count) { cell }
    val lenses = List(count) { lens }
    val centers = ArrayList<Float>(count)
    var start = inset
    for (c in cells) { centers += start + c / 2f; start += c }
    return DockLayout(inset, cells, lenses, centers)
}

private fun titledLayout(span: Float, rooms: List<Float>, overlap: Float): DockLayout {
    val room = maxOf(span - overlap, 0f)
    val total = rooms.sum()
    val cells = if (total <= room) rooms.map { it * room / total }
    else rooms.map { room / rooms.size }
    val lenses = cells.map { it + overlap }
    val inset = overlap / 2f
    val centers = ArrayList<Float>(cells.size)
    var start = inset
    for (c in cells) { centers += start + c / 2f; start += c }
    return DockLayout(inset, cells, lenses, centers)
}

private fun rubberBand(overshoot: Float, limit: Float): Float {
    if (limit <= 0f) return 0f
    val pull = 1f - 1f / (abs(overshoot) * 0.55f / limit + 1f)
    return limit * pull * sign(overshoot)
}

@RequiresApi(Build.VERSION_CODES.S)
internal fun buildGlassBackdropEffect(blurPx: Float, saturation: Float): androidx.compose.ui.graphics.RenderEffect {
    val blur = android.graphics.RenderEffect.createBlurEffect(blurPx, blurPx, android.graphics.Shader.TileMode.CLAMP)
    val matrix = ColorMatrix().apply { setSaturation(saturation) }
    val filter = ColorMatrixColorFilter(matrix)
    return android.graphics.RenderEffect.createColorFilterEffect(filter, blur).asComposeRenderEffect()
}
