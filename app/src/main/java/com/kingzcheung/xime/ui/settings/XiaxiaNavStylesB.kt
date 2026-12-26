/*
 * 底部导航栏 · 夏夏的 AI 灵感开源动效库（xiaxia-motion/xiaxia-motion-library，MIT）
 *
 * 本文件是后 5 款底栏的具体几何，逐条移植原库 xiaxia_37_*.js 的 show() 段：
 *   06 环轨居中 —— 一条向后弯曲的轨道，入口沿轨重排，选中项永远回到中线的玻璃窗内
 *   07 抽屉书签 —— 选中的卡片从抽屉里升起，前景纸套遮住下半截，只露出图标与名字
 *   08 聚光追踪 —— 顶沿灯条滑行并向下投出梯形光束，图标随光束由灰转白
 *   09 双岛开合 —— 两片冰蓝底座向两侧让开，中间鼓起一枚蓝色圆钮
 *   10 墨滴相连 —— 黑色墨滴从旧槽拉伸到新槽再收回成圆，槽内图标翻白
 *
 * 所有坐标都是原库的设计单位，脚手架负责换算成像素。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

// ───────────────────────────── 各款竖向基准（设计单位） ─────────────────────────────

private const val ORBIT_Y = 40f
private const val BOOKMARK_Y = -15f
private const val SPOTLIGHT_Y = 4f
private const val SPLIT_Y = -1.5f
private const val INK_Y = 0f

/**
 * 核心 drawNavIcon / drawNavText 在脚手架的 scale(u) 之外又套了一层 scale(1/u)，
 * 脚手架的纵向平移 ty 因此被缩成 ty/u，图标与文字整体下沉 ty*(1/u-1) 像素。
 * 核心若已去掉那层 scale(1/u)，把这里改成 false 即可。
 */
private const val FIX_CORE_VERTICAL_OFFSET = false

/** 纵向偏移修正量（设计单位）。 */
private fun DrawScope.dockVerticalFix(u: Float, yOffset: Float): Float {
    if (!FIX_CORE_VERTICAL_OFFSET) return 0f
    val ty = size.height / 2f - yOffset * u
    return ty * (1f - u) / (u * u)
}

/** 图标：调用核心 drawNavIcon，并补回核心那层多余的 1/u 缩放带来的纵向偏移。 */
private fun DrawScope.dockIcon(
    painter: Painter,
    cx: Float,
    cy: Float,
    sizeDesign: Float,
    color: Color,
    u: Float,
    yOffset: Float,
    alpha: Float = 1f,
    scaleXY: Float = 1f,
    rotation: Float = 0f,
) {
    drawNavIcon(
        painter = painter,
        cx = cx,
        cy = cy + dockVerticalFix(u, yOffset),
        sizeDesign = sizeDesign,
        color = color,
        u = u,
        alpha = alpha,
        scaleXY = scaleXY,
        rotation = rotation,
    )
}

/** 文字：调用核心 drawNavText，纵向偏移与 dockIcon 一致。 */
private fun DrawScope.dockText(
    measurer: TextMeasurer,
    text: String,
    x: Float,
    y: Float,
    fontDesign: Float,
    color: Color,
    u: Float,
    yOffset: Float,
    density: Density,
    weight: FontWeight = FontWeight.Medium,
    center: Boolean = true,
    alpha: Float = 1f,
) {
    drawNavText(
        measurer = measurer,
        text = text,
        x = x,
        y = y + dockVerticalFix(u, yOffset),
        fontDesign = fontDesign,
        color = color,
        u = u,
        density = density,
        weight = weight,
        center = center,
        alpha = alpha,
    )
}

/** 原库 shade()：一圈渐宽的柔边描边。 */
private fun DrawScope.softShade(path: Path, blur: Float, color: Color, steps: Int = 16) {
    for (j in 0 until steps) {
        val t = (j + 0.5f) / steps
        val grow = blur * t
        val weight = exp(-grow * grow * 0.5f)
        drawPath(
            path = path,
            color = color.copy(alpha = color.alpha * weight / steps),
            style = Stroke(width = grow * 2f),
        )
    }
}

/**
 * 与核心 navBase 同款的底板，但支持整体透明度 —— 09 的两片底座要随宽度淡入，
 * 而核心 navBase 不接受 alpha。
 */
private fun DrawScope.navBaseWithAlpha(
    dw: Float,
    dh: Float,
    r: Float,
    dark: Boolean,
    alpha: Float,
    cx: Float = 0f,
    cy: Float = 0f,
) {
    if (alpha <= 0.002f || dw <= 0f) return
    val l = cx - dw / 2f
    val t = cy - dh / 2f
    val rr = cx + dw / 2f
    val bb = cy + dh / 2f
    val top = (if (dark) Color(0xFF131519) else Color(0xFFFFFFFF)).copy(alpha = alpha)
    val bottom = (if (dark) Color(0xFF212328) else Color(0xFFF6F7F8)).copy(alpha = alpha)
    val shadowColor = if (dark) Color(0xFF020406) else Color(0xFF1F2F4D)
    val shadowAlpha = (if (dark) 0.48f else 0.16f) * alpha

    xGlowEllipse(cx, cy + dh * 0.49f + 16f, dw * 0.62f, dh * 0.51f, shadowColor, shadowAlpha)
    xGlowEllipse(
        cx,
        cy + dh * 0.49f + 13f,
        dw * 0.62f * 0.64f,
        dh * 0.51f * 0.36f,
        shadowColor,
        shadowAlpha * 0.61f,
    )

    val shadeColor = if (dark) Color(0xFF000000) else Color(0xFF1F3054)
    val shadeAlpha = (if (dark) 0.282f else 0.102f) * alpha
    withTransform({ translate(0f, 10f) }) {
        drawRoundRect(
            color = shadeColor.copy(alpha = shadeAlpha * 0.68f),
            topLeft = Offset(l, t),
            size = Size(dw, dh),
            cornerRadius = CornerRadius(r),
        )
        val steps = 18
        for (j in 0 until steps) {
            val s = (j + 0.5f) / steps
            val edge = 2.6f * s
            val weight = exp(-edge * edge * 0.5f)
            val a = min(1f, shadeAlpha * 1.27f * weight / steps)
            drawRoundRect(
                color = shadeColor.copy(alpha = a),
                topLeft = Offset(l, t),
                size = Size(dw, dh),
                cornerRadius = CornerRadius(r),
                style = Stroke(width = 19f * edge),
            )
        }
    }

    drawRoundRect(
        brush = Brush.verticalGradient(top, bottom, startY = t, endY = bb),
        topLeft = Offset(l, t),
        size = Size(dw, dh),
        cornerRadius = CornerRadius(r),
    )
    val strokeTop = Color.White.copy(alpha = (if (dark) 0.26f else 0.93f) * alpha)
    val strokeBottom = (if (dark) Color.White else Color.Black).copy(alpha = 0.063f * alpha)
    drawRoundRect(
        brush = Brush.verticalGradient(strokeTop, strokeBottom, startY = t, endY = bb),
        topLeft = Offset(l, t),
        size = Size(dw, dh),
        cornerRadius = CornerRadius(r),
        style = Stroke(width = 2.7f),
    )
}

// ───────────────────────────── 06 环轨居中 ─────────────────────────────

/** 原库 railX()：轨道弧长 → 水平坐标，越靠外越向内收。 */
private fun orbitRailX(a: Float): Float = 241f * a - 4.1f * a * a * a

/**
 * 轨道是 5 条车道的环形折返（原库 cyclic = mod(v+2.5,5)-2.5）。
 * App 只有 4 个入口，所以会空出一条车道；折叠点落在 ±2.5，
 * 那里图标透明度为 0，跨过去看不到跳变。
 */
private const val ORBIT_LANES = 5

/** 选中项在轨道上的连续位置（带一点落点前的超前量）。 */
private fun orbitActive(motion: XiaxiaNavMotion): Float =
    motion.pos() + 0.073f * motion.dir * motion.ring()

/** 第 j 个入口当前所在的轨道横坐标。 */
private fun orbitSlotX(motion: XiaxiaNavMotion, j: Int): Float {
    val a = xcyclic(j - orbitActive(motion), ORBIT_LANES)
    val z = abs(a)
    return orbitRailX(a) * (1f - 0.37f * motion.flow() * (1f - xsm(0.5f, 1.37f, z)))
}

private fun orbitSlots(motion: XiaxiaNavMotion): FloatArray =
    FloatArray(motion.count) { j -> orbitSlotX(motion, j) }

@Composable
internal fun OrbitNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1184f,
        designHeight = 338f,
        yOffset = ORBIT_Y,
        halfSpan = 449.2f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        slotCenters = { motion -> orbitSlots(motion) },
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val accent = Color(0xFFD6C6FF)
        val pale = Color(0xFFE0DCF2)
        val inkCol = Color(0xFF2D1D49)
        val flow = motion.flow()
        val windowWidth = 209f + 96f * flow
        val window = navRoundRectPath(-windowWidth / 2f, -101f, windowWidth / 2f, 116f, 69f)

        // 深色底板 + 内层紫调面板
        withTransform({ translate(0f, 9f) }) { navBase(1184f, 277f, 139f, true) }
        drawRoundRect(
            brush = Brush.horizontalGradient(
                listOf(
                    Color(0xFF101016),
                    Color(0xFF23202D),
                    Color(0xFF272431),
                    Color(0xFF1E1C25),
                    Color(0xFF101016),
                ),
                startX = -577f,
                endX = 577f,
            ),
            topLeft = Offset(-577f, -114f),
            size = Size(1154f, 246f),
            cornerRadius = CornerRadius(123f),
        )
        drawRoundRect(
            color = Color(0x30B29CD4),
            topLeft = Offset(-577f, -114f),
            size = Size(1154f, 246f),
            cornerRadius = CornerRadius(123f),
            style = Stroke(width = 2.5f),
        )
        xGlowEllipse(0f, 35f, 365f, 251f, Color(0xFFAA86FF), 0.17f)

        clipPath(navRoundRectPath(-575f, -111f, 575f, 128f, 126f)) {
            // 中央固定玻璃窗
            drawPath(
                path = window,
                brush = Brush.linearGradient(
                    listOf(Color(0xFFF2EAFF), Color(0xFFC3ACFC)),
                    start = Offset(-101f, -86f),
                    end = Offset(105f, 106f),
                ),
            )
            drawPath(path = window, color = Color.White, style = Stroke(width = 2.4f))

            // 入口：沿轨滑行，越靠近中线越亮、越大
            for (j in 0 until count) {
                val a = xcyclic(j - orbitActive(motion), ORBIT_LANES)
                val z = abs(a)
                val x = orbitRailX(a) * (1f - 0.37f * flow * (1f - xsm(0.5f, 1.37f, z)))
                val k = xhot(z, 0f, 0.807f)
                val glyphSize = 97f - 11f * z
                val on = xsm(0.38f, 0.85f, motion.weight(j))
                val alpha = (1f - xsm(1.91f, 2.455f, z)) * (1f - 0.15f * z)
                val sx = 1f - 0.098f * z
                val sy = 1f - 0.065f * z
                val iconY = 6f + 4f * z - 32f * k * on * sy
                val labelY = 6f + 4f * z + 61f * sy

                fun drawGlyph(color: Color) {
                    dockIcon(
                        painter = painters[j],
                        cx = x,
                        cy = iconY,
                        sizeDesign = glyphSize,
                        color = color,
                        u = u,
                        yOffset = ORBIT_Y,
                        alpha = alpha,
                        scaleXY = sx,
                    )
                    dockText(
                        measurer = measurer,
                        text = items[j].label,
                        x = x,
                        y = labelY,
                        fontDesign = 41f * sy,
                        color = color,
                        u = u,
                        yOffset = ORBIT_Y,
                        density = this,
                        weight = FontWeight.SemiBold,
                        alpha = xsm(0.61f, 0.969f, k) * on * alpha,
                    )
                }

                val dist = abs(x)
                if (dist > windowWidth / 2f + 56f) {
                    drawGlyph(pale)
                } else if (dist < windowWidth / 2f - 54f) {
                    drawGlyph(inkCol)
                } else {
                    // 压在窗沿上：窗外浅色，窗内换成墨色
                    drawGlyph(pale)
                    clipPath(window) { drawGlyph(inkCol) }
                }
            }

            // 顶部一层紫调渐变
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0x1AA587FF), Color(0x00FFFFFF), Color(0x32000000)),
                    startY = -112f,
                    endY = 134f,
                ),
                topLeft = Offset(-575f, -113f),
                size = Size(1150f, 247f),
                cornerRadius = CornerRadius(112f),
            )
        }

        // 轨道指示点
        for (j in 0 until count) {
            val a = xhot(xcyclic(motion.pos() - j, ORBIT_LANES), 0f, 1f)
            val w = 10f + 27f * a
            val cx = (j - (count - 1) / 2f) * 43f
            drawRoundRect(
                color = xBlendColors(Color(0xFF6F657E), accent, a),
                topLeft = Offset(cx - w / 2f, 199f),
                size = Size(w, 10f),
                cornerRadius = CornerRadius(5f),
            )
        }
    }
}

// ───────────────────────────── 07 抽屉书签 ─────────────────────────────

@Composable
internal fun BookmarkNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1146f,
        designHeight = 466f,
        yOffset = BOOKMARK_Y,
        halfSpan = 438f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val palette = listOf(
            Color(0xFF9FCABA),
            Color(0xFFECC28F),
            Color(0xFF97B6EB),
            Color(0xFFED9A86),
            Color(0xFFC1AAE3),
        )
        val black = Color(0xFF191B2A)
        val step = if (count > 1) 2f * 438f / (count - 1) else 0f
        val ty = size.height / 2f - BOOKMARK_Y * u

        // 抽屉外壳
        xGlowEllipse(0f, 209f, 666f, 107f, Color(0xFF222826), 0.205f)
        xGlowEllipse(0f, 206f, 666f * 0.64f, 107f * 0.36f, Color(0xFF222826), 0.205f * 0.61f)
        drawRoundRect(
            color = Color(0xFF9B9D94),
            topLeft = Offset(-573f, -66f),
            size = Size(1146f, 271f),
            cornerRadius = CornerRadius(55f),
        )
        drawRoundRect(
            color = Color(0xFFD7D9CE),
            topLeft = Offset(-573f, -66f),
            size = Size(1146f, 271f),
            cornerRadius = CornerRadius(55f),
            style = Stroke(width = 3f),
        )
        drawRoundRect(
            color = Color(0xFF65675F),
            topLeft = Offset(-562f, -52f),
            size = Size(1124f, 198f),
            cornerRadius = CornerRadius(51f),
        )

        // 书签卡片：选中项整张升起，邻居只微微翘边
        for (j in 0 until count) {
            val x = (j - (count - 1) / 2f) * step
            val k = motion.weight(j)
            val lift = k * 137f +
                28f * motion.bounce(j) +
                9f * motion.flow() * xhot(j - motion.pos(), 0f, 1.44f)
            val groupY = -111f - lift
            val tilt = (j - (count - 1) / 2f) * 0.012f * k
            val col = palette[j % palette.size]
            withTransform({ rotate(tilt * 180f / PI.toFloat(), Offset(x * u, groupY * u + ty)) }) {
                // 卡背
                drawRoundRect(
                    color = xBlendColors(col, black, 0.34f),
                    topLeft = Offset(x - 104f, groupY + 6f),
                    size = Size(208f, 318f),
                    cornerRadius = CornerRadius(36f),
                )
                // 卡面
                drawRoundRect(
                    brush = Brush.verticalGradient(
                        listOf(
                            xBlendColors(col, Color.White, 0.173f),
                            col,
                            xBlendColors(col, black, 0.21f),
                        ),
                        startY = groupY,
                        endY = groupY + 314f,
                    ),
                    topLeft = Offset(x - 104f, groupY),
                    size = Size(208f, 313f),
                    cornerRadius = CornerRadius(36f),
                )
                drawRoundRect(
                    color = Color(0xA2FFFFFF),
                    topLeft = Offset(x - 104f, groupY),
                    size = Size(208f, 313f),
                    cornerRadius = CornerRadius(36f),
                    style = Stroke(width = 2.7f),
                )
                // 卡上的小把手
                drawRoundRect(
                    color = Color(0x45222B34),
                    topLeft = Offset(x - 40f, groupY + 19f),
                    size = Size(80f, 7f),
                    cornerRadius = CornerRadius(3.5f),
                )
                dockIcon(
                    painter = painters[j],
                    cx = x,
                    cy = groupY + 101f,
                    sizeDesign = 89f,
                    color = Color(0xFF1F2929),
                    u = u,
                    yOffset = BOOKMARK_Y,
                )
                dockText(
                    measurer = measurer,
                    text = items[j].label,
                    x = x,
                    y = groupY + 202f,
                    fontDesign = 47f,
                    color = Color(0xFF1C292C),
                    u = u,
                    yOffset = BOOKMARK_Y,
                    density = this,
                    weight = FontWeight.SemiBold,
                )
                drawLine(
                    color = Color(0x35172125),
                    start = Offset(x - 54f, groupY + 254f),
                    end = Offset(x + 54f, groupY + 254f),
                    strokeWidth = 3.1f,
                )
            }
        }

        // 前景纸套：遮住下半截，只让升起的卡片露脸
        val sleeve = Path().apply {
            addRoundRect(
                RoundRect(
                    -577f, 67f, 577f, 218f,
                    CornerRadius(24f, 24f),
                    CornerRadius(24f, 24f),
                    CornerRadius(53f, 53f),
                    CornerRadius(53f, 53f),
                )
            )
        }
        softShade(sleeve, 11f, Color(0xFF252A2B).copy(alpha = 0.188f))
        drawPath(
            path = sleeve,
            brush = Brush.verticalGradient(
                listOf(Color(0xFFFBFBF6), Color(0xFFE9E9DE)),
                startY = 74f,
                endY = 227f,
            ),
        )
        drawPath(path = sleeve, color = Color(0xFFFFFEF7), style = Stroke(width = 3f))

        // 抽屉拉手
        drawRoundRect(
            color = Color(0xFFB8BAB1),
            topLeft = Offset(-73f, 133f),
            size = Size(146f, 18f),
            cornerRadius = CornerRadius(9f),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(-73f, 133f),
            size = Size(146f, 18f),
            cornerRadius = CornerRadius(9f),
            style = Stroke(width = 3f),
        )
        drawRoundRect(
            color = Color(0xFF6B706A),
            topLeft = Offset(-70f, 135f),
            size = Size(140f, 11f),
            cornerRadius = CornerRadius(5.5f),
        )
    }
}

// ───────────────────────────── 08 聚光追踪 ─────────────────────────────

@Composable
internal fun SpotlightNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1214f,
        designHeight = 288f,
        yOffset = SPOTLIGHT_Y,
        halfSpan = 454f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = true,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val step = if (count > 1) 2f * 454f / (count - 1) else 0f
        val xx = (motion.pos() - (count - 1) / 2f) * step
        val x = xx + 7f * motion.ring() * motion.dir
        val light = Color(0xFFC4CAFF)
        val top = -121f

        // 炭黑底板
        xGlowEllipse(0f, 146f, 727f, 193f, Color(0xFF040406), 0.455f)
        xGlowEllipse(0f, 143f, 727f * 0.64f, 193f * 0.36f, Color(0xFF040406), 0.455f * 0.61f)
        drawRoundRect(
            color = Color(0xFF0C0F17),
            topLeft = Offset(-607f, top),
            size = Size(1214f, 269f),
            cornerRadius = CornerRadius(72f),
        )
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF22242C), Color(0xFF101116)),
                startY = -128f,
                endY = 139f,
            ),
            topLeft = Offset(-607f, top - 13f),
            size = Size(1214f, 268f),
            cornerRadius = CornerRadius(72f),
        )
        drawRoundRect(
            color = Color(0xFF4E5058),
            topLeft = Offset(-607f, top - 13f),
            size = Size(1214f, 268f),
            cornerRadius = CornerRadius(72f),
            style = Stroke(width = 2.5f),
        )

        clipPath(navRoundRectPath(-606f, top - 12f, 606f, top + 253f, 72f)) {
            // 灯条光晕 + 梯形光束
            val end = x - 70f * motion.speed()
            xGlowEllipse(x, -129f, 287f, 119f, Color(0xFFB7BAFF), 0.66f)
            val beam = Path().apply {
                moveTo(x - 76f, -133f)
                lineTo(x + 76f, -133f)
                lineTo(end + 164f, 123f)
                lineTo(end - 164f, 123f)
                close()
            }
            drawPath(
                path = beam,
                brush = Brush.verticalGradient(
                    listOf(Color(0x87A5B6FF), Color(0x3796A4FF), Color(0x03919BFF)),
                    startY = -129f,
                    endY = 116f,
                ),
            )
            xGlowEllipse(end, -32f, 172f, 219f, Color(0xFF99B1FF), 0.288f, motion.speed() * 0.29f)

            // 入口：被光扫过时由灰转白，并被托起
            for (j in 0 until count) {
                val z = (j - (count - 1) / 2f) * step
                val k = xhot(z, xx, 163f)
                val bounce = motion.bounce(j)
                val lift = motion.weight(j)
                if (k > 0.31f) xGlowEllipse(z, -24f, 157f, 112f, Color(0xFFA295FF), k * 0.16f)
                dockIcon(
                    painter = painters[j],
                    cx = z,
                    cy = -26f * lift - 14f * bounce,
                    sizeDesign = 92f + 11f * lift,
                    color = xBlendColors(Color(0xFFA1A4B1), Color.White, k),
                    u = u,
                    yOffset = SPOTLIGHT_Y,
                )
                dockText(
                    measurer = measurer,
                    text = items[j].label,
                    x = z,
                    y = 68f,
                    fontDesign = 48f,
                    color = light,
                    u = u,
                    yOffset = SPOTLIGHT_Y,
                    density = this,
                    weight = FontWeight.SemiBold,
                    alpha = xsm(0.48f, 0.957f, k) * xsm(0.59f, 0.9f, lift),
                )
            }
        }

        // 顶沿滑动的灯条
        val width = 139f + 42f * motion.flow() - 18f * motion.hit()
        xGlowEllipse(x, top - 8f, 183f, 46f, Color(0xFF9DAAFF), 0.82f)
        drawRoundRect(
            color = Color(0xFFE4ECFF),
            topLeft = Offset(x - width / 2f, top - 19f),
            size = Size(width, 14f),
            cornerRadius = CornerRadius(7f),
        )
        drawRoundRect(
            color = light,
            topLeft = Offset(x - width / 2f, top - 19f),
            size = Size(width, 14f),
            cornerRadius = CornerRadius(7f),
            style = Stroke(width = 2f),
        )
    }
}

// ───────────────────────────── 09 双岛开合 ─────────────────────────────

@Composable
internal fun SplitNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1200f,
        designHeight = 257f,
        yOffset = SPLIT_Y,
        halfSpan = 492f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = true,
        modifier = modifier,
        caption = true,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val step = if (count > 1) 2f * 492f / (count - 1) else 0f
        val cx = (motion.pos() - (count - 1) / 2f) * step
        val width = 126f + 12f * motion.flow()
        val carrier = if (motion.u() < 0.5f) motion.firstIdx else motion.tapIdx

        // 两片底座向两侧让开
        fun bank(l: Float, r: Float) {
            if (r - l < 4f) return
            val k = r - l
            navBaseWithAlpha(
                dw = k,
                dh = 229f,
                r = min(116f, k / 2f),
                dark = false,
                alpha = xsm(117f, 218f, k),
                cx = (l + r) / 2f,
                cy = 12f,
            )
        }
        bank(-600f, cx - width)
        bank(cx + width, 600f)

        // 底座上的入口（被按钮挡住的那一个不画）
        for (j in 0 until count) {
            if (j == carrier) continue
            val x = (j - (count - 1) / 2f) * step
            val fade = xsm(width + 53f, width + 102f, abs(x - cx))
            dockIcon(
                painter = painters[j],
                cx = x,
                cy = 12f,
                sizeDesign = 94f,
                color = Color(0xFF293757),
                u = u,
                yOffset = SPLIT_Y,
                alpha = fade,
            )
        }

        // 鼓出来的圆钮
        val r = 116f + 5f * motion.ring() - 6f * motion.hit()
        val y = -12f - 65f * motion.flow() - 8f * motion.ring()
        xGlowEllipse(cx, 118f, 201f, 79f, Color(0xFF244DA2), 0.309f)
        xGlowEllipse(cx, 115f, 201f * 0.64f, 79f * 0.36f, Color(0xFF244DA2), 0.309f * 0.61f)
        withTransform({
            scale(1f + 0.119f * motion.flow(), 1f - 0.073f * motion.flow(), Offset.Zero)
            rotate(-0.12f * motion.speed() * 180f / PI.toFloat(), Offset.Zero)
            translate(cx, y)
        }) {
            drawCircle(color = Color(0xFF183D96), radius = r, center = Offset(0f, 4f))
            drawCircle(
                brush = Brush.linearGradient(
                    listOf(Color(0xFF5D9CFF), Color(0xFF235DE1), Color(0xFF2640B6)),
                    start = Offset(-63f, -113f),
                    end = Offset(77f, 103f),
                ),
                radius = r,
                center = Offset.Zero,
            )
            drawCircle(
                color = Color(0xFF5389FB),
                radius = r,
                center = Offset.Zero,
                style = Stroke(width = 3.2f),
            )
            drawArc(
                color = Color(0xFF9DC2FF),
                startAngle = 3.8f * 180f / PI.toFloat(),
                sweepAngle = (5.006f - 3.8f) * 180f / PI.toFloat(),
                useCenter = false,
                topLeft = Offset(-(r - 6f), -(r - 6f)),
                size = Size((r - 6f) * 2f, (r - 6f) * 2f),
                style = Stroke(width = 2.5f),
            )
            // 图标经过槽心时横向压扁
            val turn = abs(cos(PI.toFloat() * xsm(0.249f, 0.745f, motion.u())))
            withTransform({
                scale(0.032f + 0.968f * turn, 1f - 0.053f * motion.flow(), Offset.Zero)
            }) {
                dockIcon(
                    painter = painters[carrier],
                    cx = 0f,
                    cy = 0f,
                    sizeDesign = 109f,
                    color = Color.White,
                    u = u,
                    yOffset = SPLIT_Y,
                )
            }
        }

        navFocus(
            cx = cx,
            cy = y,
            r = 121f,
            h = motion.h(),
            color = Color(0xFF2E68DC),
            amp = 1f,
        )
    }
}

// ───────────────────────────── 10 墨滴相连 ─────────────────────────────

/** 槽位坐标 → 横坐标（4 槽时最外侧仍是 ±456）。 */
@Composable
internal fun InkNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = 1184f,
        designHeight = 242f,
        yOffset = INK_Y,
        halfSpan = 456f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = true,
        modifier = modifier,
        caption = true,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val step = if (count > 1) 2f * 456f / (count - 1) else 0f
        fun slotX(v: Float): Float = (v - (count - 1) / 2f) * step
        val slots = FloatArray(count) { j -> slotX(j.toFloat()) }

        // 暖白底板
        navBase(1184f, 241f, 121f, false)

        // 墨滴几何：拖尾端 x1 → 头部 x2，两端各带一个圆帽
        val a = motion.fromV
        val f = motion.toV
        val progress = motion.u()
        val dir = if (f > a) 1f else if (f < a) -1f else 0f
        val trail = if (progress <= 0f) 0f else xsm(0.304f, 1f, progress)
        val nose = xsm(0f, 0.764f, progress)
        val x1 = slotX(xmix(a, f, trail))
        val x2 = slotX(xmix(a, f, nose))
        val span = abs(x2 - x1)
        val lo = min(x1, x2)
        val hi = max(x1, x2)
        val bulge = sin(PI.toFloat() * progress)
        val rL = 98f - 25f * bulge + (if (dir < 0f) 15f else -6f) * bulge + 7f * motion.ring()
        val rR = 98f - 25f * bulge + (if (dir > 0f) 15f else -6f) * bulge + 7f * motion.ring()

        // 墨滴外的深色图标
        for (j in 0 until count) {
            val bounce = motion.bounce(j)
            val w = motion.weight(j)
            dockIcon(
                painter = painters[j],
                cx = slots[j],
                cy = -6f * bounce,
                sizeDesign = 94f + 8f * w,
                color = Color(0xFF282A2E),
                u = u,
                yOffset = INK_Y,
            )
        }

        val blob = Path()
        if (span < 4f) {
            val rad = (rL + rR) * 0.5f
            blob.addOval(Rect((lo + hi) / 2f - rad, -rad, (lo + hi) / 2f + rad, rad))
        } else {
            val neck = 1f - xsm(14f, 303f, span)
            val h = min(rL, rR) * (0.168f + 0.832f * neck)
            val w1 = span * 0.232f
            blob.moveTo(lo, -rL)
            blob.cubicTo(lo + w1, -rL, lo + span * 0.371f, -h, lo + span * 0.5f, -h)
            blob.cubicTo(lo + span * 0.629f, -h, hi - w1, -rR, hi, -rR)
            blob.arcTo(Rect(hi - rR, -rR, hi + rR, rR), -90f, 180f, false)
            blob.cubicTo(hi - w1, rR, lo + span * 0.629f, h, lo + span * 0.5f, h)
            blob.cubicTo(lo + span * 0.371f, h, lo + w1, rL, lo, rL)
            blob.arcTo(Rect(lo - rL, -rL, lo + rL, rL), 90f, 180f, false)
            blob.close()
        }

        clipPath(blob) {
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFF343537), Color(0xFF0B0C0F)),
                    startY = -111f,
                    endY = 119f,
                ),
                topLeft = Offset(-630f, -120f),
                size = Size(1260f, 242f),
            )
            // 墨滴里的图标翻白
            for (j in 0 until count) {
                val bounce = motion.bounce(j)
                val w = motion.weight(j)
                dockIcon(
                    painter = painters[j],
                    cx = slots[j],
                    cy = -6f * bounce,
                    sizeDesign = 94f + 8f * w,
                    color = Color.White,
                    u = u,
                    yOffset = INK_Y,
                )
            }
        }

        navFocus(
            cx = slots[motion.tapIdx.coerceIn(0, count - 1)],
            cy = 0f,
            r = 107f,
            h = motion.h(),
            color = Color(0xFF5E6264),
            amp = 0.571f,
        )
    }
}
