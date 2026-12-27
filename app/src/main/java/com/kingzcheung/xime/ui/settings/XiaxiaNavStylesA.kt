/*
 * 底部导航栏 · 夏夏的 AI 灵感开源动效库（xiaxia-motion/xiaxia-motion-library，MIT）
 *
 * 本文件是前 5 款底栏的具体几何，逐条移植原库 xiaxia_37_*.js 的 show() 段：
 *   01 伸缩标签 —— 变宽槽位把黑色标签顶开，名字从标签里裁切出来
 *   02 浮岛让位 —— 底座顶端开真实凹槽，薄荷按钮浮在凹槽上方
 *   03 弹线落点 —— 弹线随落点起拱，红珠沿线下落
 *   04 磨砂透镜 —— 玻璃底板 + 可拖拽的磨砂放大镜
 *   05 翻面选中 —— 瓷片绕水平轴对翻，选中面翻成黄瓷并露出名字
 *
 * 所有坐标都是原库的设计单位，脚手架负责换算成像素。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.delay
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlin.math.sin

/** 原库 5 槽位变量宽度排布：基础宽 186，选中槽再吃 192，总宽恒定 186×5+192=1122。 */
private const val LABEL_BASE_WIDTH = 186f
private const val LABEL_EXPAND = 192f
private const val LABEL_ICON_OFFSET = 82f

private class LabelSlot(val center: Float, val icon: Float, val weight: Float)

/**
 * 01 的槽位排布：槽宽 = 186 + 192×权重，选中槽变宽、两侧被挤窄，整体总宽不变。
 */
private fun labelSlots(motion: XiaxiaNavMotion): List<LabelSlot> {
    val n = motion.count
    var total = 0f
    for (j in 0 until n) total += LABEL_BASE_WIDTH + LABEL_EXPAND * motion.weight(j)
    var x = -total / 2f
    val slots = ArrayList<LabelSlot>(n)
    for (j in 0 until n) {
        val weight = motion.weight(j)
        val width = LABEL_BASE_WIDTH + LABEL_EXPAND * weight
        val center = x + width / 2f
        slots.add(LabelSlot(center, center - LABEL_ICON_OFFSET * weight, weight))
        x += width
    }
    return slots
}

/** 默认槽位：中心到最外侧的距离是 halfSpan。 */
private fun slotXs(count: Int, halfSpan: Float): FloatArray {
    if (count <= 1) return FloatArray(count) { 0f }
    val step = 2f * halfSpan / (count - 1)
    return FloatArray(count) { (it - (count - 1) / 2f) * step }
}

// ───────────────────────────── 01 伸缩标签 ─────────────────────────────

@Composable
internal fun LabelNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    XiaxiaNavScaffold(
        designWidth = 1166f,
        designHeight = 228f,
        yOffset = 0f,
        halfSpan = 468f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        slotCenters = { motion -> labelSlots(motion).map { it.icon }.toFloatArray() },
    ) { motion, u, painters, measurer ->
        val slots = labelSlots(motion)
        val ring = motion.ring()
        navBase(1166f, 228f, 116f, dark)

        val pillWidth = 351f + 37f * motion.flow() + 27f * ring
        val from = slots.getOrElse(motion.firstIdx) { slots.first() }
        val to = slots.getOrElse(motion.tapIdx) { slots.first() }
        // 黑色标签连续跟随选中槽（不是离散吸附），并随余振轻推。
        val pillCenter = xmix(from.icon, to.icon, motion.u()) + LABEL_ICON_OFFSET +
            11f * motion.dir * ring
        val pillLeft = pillCenter - pillWidth / 2f
        val pillRight = pillCenter + pillWidth / 2f
        val pillBrush = Brush.linearGradient(
            Color(0xFF31343A),
            Color(0xFF0D0F12),
            start = Offset(pillLeft, -76f),
            end = Offset(pillRight, 76f),
        )

        drawRoundRect(
            brush = pillBrush,
            topLeft = Offset(pillLeft, -85f),
            size = Size(pillWidth, 170f),
            cornerRadius = CornerRadius(85f),
        )

        // 墨色图标先铺满，标签里的那部分稍后被白色覆盖。
        for (j in (0 until motion.count)) {
            val slot = slots[j]
            val bounce = motion.bounce(j)
            drawNavIcon(
                painter = painters[j],
                cx = slot.icon + 96f * slot.weight,
                cy = -7f * bounce,
                sizeDesign = 96f + 4f * slot.weight + 6f * bounce,
                color = Color(0xFF343843),
                u = u,
            )
        }

        // 标签内部：白图标 + 名字（名字从标签左侧裁切窗里显出来）。
        clipPath(navRoundRectPath(pillLeft, -85f, pillRight, 85f, 85f)) {
            drawRoundRect(
                brush = pillBrush,
                topLeft = Offset(pillLeft, -85f),
                size = Size(pillWidth, 170f),
                cornerRadius = CornerRadius(0f),
            )
            for (j in (0 until motion.count)) {
                val slot = slots[j]
                val bounce = motion.bounce(j)
                drawNavIcon(
                    painter = painters[j],
                    cx = slot.icon + 96f * slot.weight,
                    cy = -7f * bounce,
                    sizeDesign = 96f + 4f * slot.weight + 6f * bounce,
                    color = Color.White,
                    u = u,
                )
                drawNavText(
                    measurer = measurer,
                    text = items[j].label,
                    x = slot.icon + 69f,
                    y = 1f,
                    fontDesign = 59f,
                    color = Color.White,
                    u = u,
                    density = this,
                    weight = FontWeight.Medium,
                    center = false,
                    alpha = xsm(0.765f, 0.979f, slot.weight),
                )
            }
        }

        val focusSlot = slots.getOrElse(motion.tapIdx) { slots.first() }
        navFocus(
            cx = focusSlot.center - LABEL_ICON_OFFSET,
            cy = 0f,
            r = 73f,
            h = motion.h(),
            color = Color.White,
            amp = 0.51f,
        )
    }
}

// ───────────────────────────── 02 浮岛让位 ─────────────────────────────

@Composable
internal fun IslandNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1156f,
        designHeight = 285f,
        yOffset = 13.5f,
        halfSpan = 414f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val mint = Color(0xFF9EFFCF)
        val count = motion.count
        val half = (count - 1) / 2f
        val step = if (count > 1) 2f * 414f / (count - 1) else 0f
        val ring = motion.ring()
        val x = (motion.pos() - half) * step
        val y = -78f - 51f * motion.flow() - 16f * ring
        val top = -58f
        val bottom = 156f
        val chosen = if (motion.u() < 0.5f) motion.firstIdx else motion.tapIdx

        xGlowEllipse(0f, bottom, 716f, 100f, Color(0xFF030E0F), 0.53f)

        // 底座：顶端在选中槽位处切出一个真正的凹槽。
        val notch = 132f - 46f * xsm(307f, 435f, abs(x))
        val d = notch * 0.68f
        val body = Path().apply {
            moveTo(-578f, 83f)
            lineTo(-578f, top + 65f)
            quadraticTo(-578f, top, -504f, top)
            lineTo(x - notch, top)
            cubicTo(x - d, top, x - d, 55f, x, 55f)
            cubicTo(x + d, 55f, x + d, top, x + notch, top)
            lineTo(509f, top)
            quadraticTo(578f, top, 578f, 11f)
            lineTo(578f, 84f)
            quadraticTo(578f, bottom, 507f, bottom)
            lineTo(-506f, bottom)
            quadraticTo(-578f, bottom, -578f, 83f)
            close()
        }
        drawPath(
            path = body,
            brush = Brush.verticalGradient(
                Color(0xFF344F4E),
                Color(0xFF1A3335),
                startY = -58f,
                endY = 166f,
            ),
        )
        drawPath(
            path = body,
            brush = Brush.verticalGradient(
                Color(0x5FFFFFFF),
                Color(0xFF4A6C6C),
                startY = -58f,
                endY = 156f,
            ),
            style = Stroke(width = 3f),
        )

        // 入口图标：按钮靠近时让位（hot 距离衰减），选中项的图标交给按钮承载。
        for (j in 0 until count) {
            val xx = (j - half) * step
            val near = xhot(xx, x, 131f)
            if (j != chosen) {
                drawNavIcon(
                    painter = painters[j],
                    cx = xx,
                    cy = 49f - 68f * near,
                    sizeDesign = 88f,
                    color = Color(0xFFC4D5D1),
                    u = u,
                    alpha = 1f - near,
                )
            }
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = xx,
                y = 101f,
                fontDesign = 47f,
                color = mint,
                u = u,
                density = this,
                weight = FontWeight.Medium,
                alpha = xsm(0.69f, 0.96f, motion.weight(j)),
            )
        }

        // 薄荷按钮：浮在凹槽上方，带柔绿光晕。
        xGlowEllipse(x, y + 24f, 205f, 192f, Color(0xFF6DFFBD), 0.182f)
        val buttonScale = 1f - 0.047f * motion.hit() + 0.046f * ring
        withTransform({
            scale(buttonScale, buttonScale, Offset.Zero)
            translate(x, y)
        }) {
            drawCircle(color = Color(0xFF163639), radius = 102f, center = Offset(0f, 7f))
            drawCircle(
                brush = Brush.linearGradient(
                    Color(0xFFD6FFE9),
                    Color(0xFF82EECA),
                    Color(0xFF51C59E),
                    start = Offset(-54f, -109f),
                    end = Offset(58f, 104f),
                ),
                radius = 101f,
                center = Offset.Zero,
            )
            drawCircle(
                color = Color(0xFFC1FEE6),
                radius = 101f,
                center = Offset.Zero,
                style = Stroke(width = 3.4f),
            )
            withTransform({
                rotate(-0.118f * motion.speed() * 180f / PI.toFloat(), Offset.Zero)
                translate(0f, 0f)
            }) {
                drawNavIcon(
                    painter = painters[chosen],
                    cx = 0f,
                    cy = 0f,
                    sizeDesign = 102f,
                    color = Color(0xFF0A342E),
                    u = u,
                )
            }
        }

        navFocus(cx = x, cy = y, r = 114f, h = motion.h(), color = mint, amp = 0.84f)
    }
}

// ───────────────────────────── 03 弹线落点 ─────────────────────────────

@Composable
internal fun SpringNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    XiaxiaNavScaffold(
        designWidth = 1198f,
        designHeight = 288f,
        yOffset = 0f,
        halfSpan = 456f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val vermilion = Color(0xFFED4A2E)
        val count = motion.count
        val half = (count - 1) / 2f
        val step = if (count > 1) 2f * 456f / (count - 1) else 0f
        val x = (motion.pos() - half) * step
        val h = motion.h()
        val lift = 45f * sin(PI.toFloat() * motion.u())
        val drop = 24f * xwave(h + 0.02f, 15f, 5.01f) + 15f * motion.hit()

        navBase(1198f, 288f, 66f, dark)

        fun cordY(pos: Float): Float {
            val d = abs(pos - x)
            return 111f +
                drop * exp(-((d / 141f) * (d / 141f))) -
                lift * 0.65f * exp(-((d / 185f) * (d / 185f))) +
                xwave(h - d / 931f, 19f, 6.5f) * 11.2f
        }

        for (j in 0 until count) {
            val x0 = (j - half) * step
            val weight = motion.weight(j)
            val bounce = motion.bounce(j)
            drawNavIcon(
                painter = painters[j],
                cx = x0,
                cy = -13f - 48f * weight + 7.4f * bounce,
                sizeDesign = 97f + 9f * weight,
                color = xBlendColors(Color(0xFF2F2A28), vermilion, weight),
                u = u,
            )
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = x0,
                y = 32f + 12f * (1f - weight),
                fontDesign = 45f,
                color = vermilion,
                u = u,
                density = this,
                weight = FontWeight.SemiBold,
                alpha = xsm(0.712f, 0.962f, weight),
            )
        }

        // 弹线：先画粉色底线，再画随落点位置变色的主线。
        val cord = Path()
        for (n in 0..160) {
            val px = -544f + n * 1088f / 160f
            val py = cordY(px)
            if (n == 0) cord.moveTo(px, py) else cord.lineTo(px, py)
        }
        drawPath(cord, color = Color(0xFFF0C9BC), style = Stroke(width = 5.4f))
        drawPath(
            path = cord,
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0x00EB4A2C),
                    vermilion,
                    vermilion,
                    vermilion,
                    Color(0x00EB4A2C),
                ),
                startX = x - 169f,
                endX = x + 169f,
            ),
            style = Stroke(width = 7.5f),
        )

        // 落点红珠。
        val beadY = cordY(x) - 14f - 0.52f * lift
        drawCircle(color = vermilion, radius = 17f + 4f * motion.hit(), center = Offset(x, beadY))
        drawCircle(
            color = Color.White,
            radius = 17f + 4f * motion.hit(),
            center = Offset(x, beadY),
            style = Stroke(width = 4.5f),
        )
        drawCircle(color = Color(0xFFE2B7A9), radius = 6f, center = Offset(-544f, 111f))
        drawCircle(color = Color(0xFFE2B7A9), radius = 6f, center = Offset(544f, 111f))
    }
}

// ───────────────────────────── 04 磨砂透镜 ─────────────────────────────

@Composable
internal fun LensNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val ambient = remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) {
        val start = System.nanoTime()
        while (true) {
            delay(33)
            ambient.value = (System.nanoTime() - start) / 1_000_000_000f
        }
    }
    XiaxiaNavScaffold(
        designWidth = 1202f,
        designHeight = 263f,
        yOffset = 3.5f,
        halfSpan = 448f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = true,
        modifier = modifier,
        caption = true,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val half = (count - 1) / 2f
        val step = if (count > 1) 2f * 448f / (count - 1) else 0f
        val ring = motion.ring()
        val x = (motion.pos() - half) * step + 11f * motion.dir * ring
        val t = ambient.value

        // 环境光：缓慢摆动的蓝紫光晕。
        val angle = -0.27f + 0.035f * sin(t * 2f)
        val drift = 41f * sin(t * 1.73f) + x * 0.09f
        withTransform({
            scale(1f, 1f, Offset.Zero)
            rotate(angle * 180f / PI.toFloat(), Offset.Zero)
            translate(drift, 0f)
        }) {
            xGlowEllipse(-230f, -52f, 1242f, 368f, Color(0xFF579EFF), 0.413f)
            xGlowEllipse(207f, 117f, 846f, 245f, Color(0xFF8977FB), 0.397f)
            for (j in 0..1) {
                val k = if (j == 0) 1f else -1f
                val ribbon = Path().apply {
                    moveTo(-1190f, 160f * k)
                    cubicTo(-356f, -119f * k, 132f, 275f * k, 1140f, -158f * k)
                    lineTo(1160f, k * 890f)
                    lineTo(-1190f, k * 890f)
                    close()
                }
                drawPath(
                    path = ribbon,
                    brush = Brush.verticalGradient(
                        (if (j == 0) Color(0xFFDCD3FF) else Color(0xFF8EB3FF)).copy(alpha = 0.205f),
                        Color(0xFF9BC8FE).copy(alpha = 0f),
                        startY = -132f * k,
                        endY = 328f * k,
                    ),
                )
                drawPath(
                    path = ribbon,
                    color = Color.White.copy(alpha = 0.118f),
                    style = Stroke(width = 2f),
                )
            }
        }

        // 玻璃底板。原库底栏浮在深色背景上，玻璃才是通透的；设置页是浅色列表，
        // 少了底色白图标会糊进浅底，列表文字也会透上来，所以先垫一层深海军蓝底。
        xGlowEllipse(0f, 142f, 785f, 115f, Color(0xFF010724), 0.282f)
        drawRoundRect(
            brush = Brush.verticalGradient(
                Color(0xFF263C66),
                Color(0xFF101B30),
                startY = -128f,
                endY = 135f,
            ),
            topLeft = Offset(-601f, -128f),
            size = Size(1202f, 263f),
            cornerRadius = CornerRadius(134f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                Color(0x4FC9EAFF),
                Color(0x22FAFBFF),
                Color(0x3B6598FE),
                Color(0x50DFDDFF),
                start = Offset(-509f, -107f),
                end = Offset(489f, 143f),
            ),
            topLeft = Offset(-601f, -128f),
            size = Size(1202f, 263f),
            cornerRadius = CornerRadius(134f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                Color(0xC8EFFAFF),
                Color(0x5695A6E3),
                Color(0xD1FFFFFF),
                Color(0x6CCCEEFF),
                Color(0xB0FFFFFF),
                start = Offset(-620f, -84f),
                end = Offset(603f, 99f),
            ),
            topLeft = Offset(-601f, -128f),
            size = Size(1202f, 263f),
            cornerRadius = CornerRadius(134f),
            style = Stroke(width = 3.4f),
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                Color(0x47FFFFFF),
                Color(0x00FFFFFF),
                Color(0x44FFFFFF),
                startY = -130f,
                endY = 132f,
            ),
            topLeft = Offset(-596f, -122f),
            size = Size(1192f, 250f),
            cornerRadius = CornerRadius(126f),
            style = Stroke(width = 2f),
        )

        // 入口图标：透镜下的那个交给透镜放大重绘。
        val active = motion.pos().roundToInt().coerceIn(0, count - 1)
        for (j in 0 until count) {
            val xx = (j - half) * step
            val fade = xsm(129f, 194f, abs(xx - x))
            if (j != active) {
                drawNavIcon(
                    painter = painters[j],
                    cx = xx,
                    cy = 2f,
                    sizeDesign = 96f,
                    color = Color(0xFFEFF5FF),
                    u = u,
                    alpha = fade,
                )
            }
        }

        // 磨砂透镜：跟着位移走，放大镜下的图标变大并变成深墨色。
        val lensScale = 116f + 22f * motion.flow()
        withTransform({
            scale(
                1f - 0.052f * motion.hit() + 0.044f * ring,
                1f - 0.052f * motion.hit() + 0.044f * ring,
                Offset.Zero,
            )
            translate(x, 0f)
        }) {
            drawCircle(color = Color(0x3A01092A), radius = 118f, center = Offset(3f, 11f))
            withTransform({
                scale(lensScale / 116f, 1f - 0.065f * motion.flow(), Offset.Zero)
                translate(0f, 0f)
            }) {
                drawCircle(
                    brush = Brush.radialGradient(
                        Color(0xFFF7FFFF),
                        Color(0xFFCFE6FF),
                        Color(0xFFA6C9FF),
                        Color(0xFFF2FBFF),
                        center = Offset(-46f, -39f),
                        radius = 174f,
                    ),
                    radius = 115f,
                    center = Offset(0f, 1f),
                )
                drawLensGlass(0f, 1f, 116f, 0.55f * sin(t * 2f) + 0.38f)
            }
            withTransform({
                scale(1f - 0.102f * motion.flow(), 1f - 0.102f * motion.flow(), Offset.Zero)
                rotate(-0.094f * motion.speed() * 180f / PI.toFloat(), Offset.Zero)
                translate(0f, -2f)
            }) {
                drawNavIcon(
                    painter = painters[active],
                    cx = 0f,
                    cy = 0f,
                    sizeDesign = 129f,
                    color = Color(0xFF142D58),
                    u = u,
                )
            }
            xGlowEllipse(-32f, -91f, 56f, 9f, Color.White, 0.8f, -0.24f)
        }

        navFocus(cx = x, cy = 0f, r = 124f, h = motion.h(), color = Color.White, amp = 0.72f)
    }
}

/** 透镜玻璃：斜向高光描边 + 内部折射渐变 + 两道镜面反光。 */
private fun DrawScope.drawLensGlass(cx: Float, cy: Float, r: Float, twist: Float) {
    val cs = cos(twist) * r
    val sn = sin(twist) * r
    drawCircle(
        color = Color(0x0AFFFFFC),
        radius = r,
        center = Offset(cx, cy),
    )
    drawCircle(
        brush = Brush.linearGradient(
            Color(0xECFFFFFF),
            Color(0x33FFFFFF),
            Color(0x4D10131F),
            Color(0xCFFFFFFF),
            Color(0x4AFFFFFF),
            Color(0xEBFFFFFF),
            start = Offset(cx - cs, cy - sn),
            end = Offset(cx + cs, cy + sn),
        ),
        radius = r,
        center = Offset(cx, cy),
        style = Stroke(width = 5.6f),
    )
    drawCircle(
        brush = Brush.radialGradient(
            colorStops = arrayOf(
                0f to Color.Transparent,
                0f to Color.Transparent,
                0.78f to Color.White.copy(alpha = 0.009f),
                0.91f to Color.White.copy(alpha = 0.054f),
                1f to Color.White.copy(alpha = 0.459f),
            ),
            center = Offset(cx, cy),
            radius = r,
        ),
        radius = r - 5f,
        center = Offset(cx, cy),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.684f),
        startAngle = (3.58f + twist) * 180f / PI.toFloat(),
        sweepAngle = (4.66f - 3.58f) * 180f / PI.toFloat(),
        useCenter = false,
        topLeft = Offset(cx - (r - 8f), cy - (r - 8f)),
        size = Size((r - 8f) * 2f, (r - 8f) * 2f),
        style = Stroke(width = 4f),
    )
    drawArc(
        color = Color.White.copy(alpha = 0.414f),
        startAngle = (0.4f + twist) * 180f / PI.toFloat(),
        sweepAngle = (1.19f - 0.4f) * 180f / PI.toFloat(),
        useCenter = false,
        topLeft = Offset(cx - (r - 10f), cy - (r - 10f)),
        size = Size((r - 10f) * 2f, (r - 10f) * 2f),
        style = Stroke(width = 3.5f),
    )
}

// ───────────────────────────── 05 翻面选中 ─────────────────────────────

@Composable
internal fun FlipNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1174f,
        designHeight = 319f,
        yOffset = -4.5f,
        halfSpan = 452f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val scope = this
        val count = motion.count
        val xs = slotXs(count, 452f)

        // 蜡石外框 + 浅色内面 + 深色凹槽。
        xGlowEllipse(0f, 153f, 693f, 136f, Color(0xFF3B4A66), 0.23f)
        drawRoundRect(
            color = Color(0xFF8A93A6),
            topLeft = Offset(-587f, -152f),
            size = Size(1174f, 317f),
            cornerRadius = CornerRadius(61f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                Color(0xFFF7FAFF),
                Color(0xFFEBF0F8),
                Color(0xFFBFC9DC),
                start = Offset(-588f, -150f),
                end = Offset(588f, 169f),
            ),
            topLeft = Offset(-587f, -164f),
            size = Size(1174f, 319f),
            cornerRadius = CornerRadius(61f),
        )
        drawRoundRect(
            color = Color(0xFFF9F7F1),
            topLeft = Offset(-587f, -164f),
            size = Size(1174f, 319f),
            cornerRadius = CornerRadius(61f),
            style = Stroke(width = 3f),
        )
        drawRoundRect(
            color = Color(0xFF2B2A28),
            topLeft = Offset(-573f, -149f),
            size = Size(1146f, 286f),
            cornerRadius = CornerRadius(49f),
        )

        for (j in 0 until count) {
            val x = xs[j]
            val weight = motion.weight(j)
            val angle = PI.toFloat() * weight
            val sy = abs(cos(angle))
            val lift = sin(angle)
            val on = weight > 0.5f
            val ink = if (on) Color(0xFF16294F) else Color(0xFF474540)
            val corners = when (j) {
                0 -> floatArrayOf(40f, 18f, 18f, 40f)
                count - 1 -> floatArrayOf(18f, 40f, 40f, 18f)
                else -> floatArrayOf(18f, 18f, 18f, 18f)
            }

            // 插槽、卡口与转轴。
            drawRoundRect(
                brush = Brush.verticalGradient(
                    Color(0xFF423D33),
                    Color(0xFF211E19),
                    Color(0xFF443F37),
                    startY = -137f,
                    endY = 127f,
                ),
                topLeft = Offset(x - 108f, -137f),
                size = Size(216f, 264f),
                cornerRadius = CornerRadius(17f),
            )
            drawLine(
                color = Color(0xFF8E806B),
                start = Offset(x - 103f, -4f),
                end = Offset(x + 103f, -4f),
                strokeWidth = 9f,
            )
            for (d in listOf(-1f, 1f)) {
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        Color(0xFFC2B9A3),
                        Color(0xFF69645A),
                        Color(0xFFC2B9A3),
                        startY = -27f,
                        endY = 18f,
                    ),
                    topLeft = Offset(x + 97f * d - 6f, -22f),
                    size = Size(12f, 37f),
                    cornerRadius = CornerRadius(5f),
                )
            }

            // 翻起的瓷片边缘：高度随翻转进度收缩。
            drawRoundRect(
                brush = Brush.verticalGradient(
                    Color(0xFF8FA4C8),
                    Color(0xFFC9D8F0),
                    Color(0xFF6C82A6),
                    startY = -137f,
                    endY = 137f,
                ),
                topLeft = Offset(x - 108f, -7f - 132f * sy),
                size = Size(216f, 16f + 260f * sy),
                cornerRadius = CornerRadius(16f),
            )

            // 瓷面：竖向压缩即“翻面”，翻过来的一侧露出黄瓷与名字。
            withTransform({
                scale(1f, sy, Offset.Zero)
                translate(x, -6f - 9f * motion.bounce(j))
            }) {
                val face = Path().apply {
                    addRoundRect(
                        RoundRect(
                            -108f, -132f, 108f, 132f,
                            CornerRadius(corners[0], corners[0]),
                            CornerRadius(corners[1], corners[1]),
                            CornerRadius(corners[2], corners[2]),
                            CornerRadius(corners[3], corners[3]),
                        )
                    )
                }
                drawPath(
                    path = face,
                    brush = Brush.verticalGradient(
                        if (on) Color(0xFFC4DAFF) else Color(0xFFFFFDF6),
                        if (on) Color(0xFF7FA8EE) else Color(0xFFE3DED3),
                        startY = -134f,
                        endY = 132f,
                    ),
                )
                drawPath(
                    path = face,
                    color = if (on) Color(0xFFDCE9FF) else Color.White,
                    style = Stroke(width = 3f),
                )
                if (on) {
                    drawNavIcon(
                        painter = painters[j],
                        cx = 0f,
                        cy = -32f,
                        sizeDesign = 99f,
                        color = ink,
                        u = u,
                    )
                    drawNavText(
                        measurer = measurer,
                        text = items[j].label,
                        x = 0f,
                        y = 67f,
                        fontDesign = 44f,
                        color = ink,
                        u = u,
                        density = scope,
                        weight = FontWeight.Medium,
                    )
                } else {
                    drawNavIcon(
                        painter = painters[j],
                        cx = 0f,
                        cy = 0f,
                        sizeDesign = 90f,
                        color = ink,
                        u = u,
                    )
                }
                // 翻转时的明暗：翻到一半时先暗后亮。
                drawPath(
                    path = face,
                    brush = Brush.verticalGradient(
                        Color(0xFF392E20).copy(alpha = 0.44f * lift),
                        Color.White.copy(alpha = 0.27f * lift),
                        startY = -132f,
                        endY = 132f,
                    ),
                )
            }
        }
    }
}
