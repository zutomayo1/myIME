/*
 * 底部导航栏 · 夏夏的 AI 灵感开源动效库（xiaxia-motion/xiaxia-motion-library，MIT）
 *
 * 本文件是两款 SVG 模板风格底栏的具体几何，逐条移植原库：
 *   17 三段模式选择 —— xiaxia_17-ice-tabs.js：冰晶三段控件。冰壳底板 + 高光描边 + 顶部反光带 + 深色凹槽，
 *      “冻结”滑块（#377d9d 底块 + chrome 渐变 + #daf8ff 描边 + 顶部反光）在两槽之间滑行，
 *      图标与文字由浅色 #edffff 过渡到深色 #123e52（权重 > 0.5 切粗体）。
 *   19 三段实体模式键 —— xiaxia_19-neumorph-tabs.js：新拟物实体键。哑光底板 surface()（双向柔影 + 暗/亮偏移实体 + 冰灰渐变 + 顶沿高光线），
 *      4 枚键帽（#aab3a8 投影 + r 渐变键帽 + f 渐变键面），按下量 d = 0.78·选中权重 + 0.35·落键接触，
 *      驱动键帽下沉、键面收小（inset 4→9）、渐变翻转、文字与指示线随 d 位移。
 *
 * 原库是 3 槽组件，App 有 4 个入口：槽位等分成 4 份，原库的外框、圆角、颜色、绘制顺序与竖向尺寸保持不变。
 * 原库 SVG 的 <text> 基线 y 已换算成 drawNavText 的“字心 y”（基线下方 0.38em）。
 * 19 的底板 width/height/radius 原库取自页面全局 window.SETTINGS（不在源文件里），这里取 1040×224 / r56。
 * 渐变柔影（feDropShadow）用多层外扩圆角矩形按高斯衰减叠加近似，不依赖 AGSL。
 *
 * 所有坐标都是原库的设计单位，脚手架负责换算成像素。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import kotlin.math.exp

// ───────────────────────────── 17 三段模式选择（ice tabs） ─────────────────────────────

/** 原库 SVG 外框 296×92（x0 y0 rx28），竖向范围 0..112（含下方投影），图形中心在 (148, 56)。 */
private const val ICE_W = 296f
private const val ICE_H = 92f
private const val ICE_DH = 112f
private const val ICE_Y_OFFSET = 10f
/** 滑块宽 88、槽距 88：3 槽时最外侧中心距中点 176/2=88；4 槽等分 272 内槽后槽距 66。 */
private const val ICE_HALF_SPAN = 99f

@Composable
internal fun IceTabsNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = ICE_W,
        designHeight = ICE_DH,
        yOffset = ICE_Y_OFFSET,
        halfSpan = ICE_HALF_SPAN,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val half = (count - 1) / 2f
        val step = if (count > 1) 2f * ICE_HALF_SPAN / (count - 1) else 0f

        // ① 投影：原库 #overviewShadow（dy10 σ9 #29607e .19；dy3 σ2 #326a86 .15）+ 后层实体 #448ca9（y+5）
        xGlowEllipse(0f, 55f, 154f, 17f, Color(0xFF29607E), 0.19f)
        xGlowEllipse(0f, 52f, 150f, 9f, Color(0xFF326A86), 0.15f)
        drawRoundRect(
            color = Color(0xFF448CA9),
            topLeft = Offset(-148f, -41f),
            size = Size(ICE_W, ICE_H),
            cornerRadius = CornerRadius(28f),
        )

        // ② 冰壳底板：ice 渐变（.12,0→.86,1）+ rim 渐变描边（1.5）
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFD9F8FF),
                0.22f to Color(0xFFA3DDF0),
                0.54f to Color(0xFF81C8E2),
                0.82f to Color(0xFF60AFCF),
                1f to Color(0xFF3D8FAF),
                start = Offset(-112.48f, -46f),
                end = Offset(106.56f, 46f),
            ),
            topLeft = Offset(-148f, -46f),
            size = Size(ICE_W, ICE_H),
            cornerRadius = CornerRadius(28f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFE2FCFF).copy(alpha = 0.95f),
                0.55f to Color(0xFFC5EFF9).copy(alpha = 0.35f),
                1f to Color(0xFF367B9C).copy(alpha = 0.40f),
                start = Offset(-148f, -46f),
                end = Offset(148f, 46f),
            ),
            topLeft = Offset(-148f, -46f),
            size = Size(ICE_W, ICE_H),
            cornerRadius = CornerRadius(28f),
            style = Stroke(width = 1.5f),
        )

        // ③ 内唇：x2 y2 292×87 r26，lip 渐变描边（1.2）
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFF4FFFF),
                0.18f to Color(0xFFD3F7FF),
                0.5f to Color(0xFF89C6DE),
                1f to Color(0xFF31769A),
                start = Offset(-146f, -44f),
                end = Offset(0f, -0.5f),
            ),
            topLeft = Offset(-146f, -44f),
            size = Size(292f, 87f),
            cornerRadius = CornerRadius(26f),
            style = Stroke(width = 1.2f),
        )

        // ④ 顶部反光带：x6 y5 284×26.68 r21，#f5ffff .7 → #bcecfb 0（.8 处）
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFF5FFFF).copy(alpha = 0.7f),
                0.8f to Color(0xFFBCECFB).copy(alpha = 0f),
                1f to Color(0xFFBCECFB).copy(alpha = 0f),
                start = Offset(-142f, -41f),
                end = Offset(-85.2f, -14.32f),
            ),
            topLeft = Offset(-142f, -41f),
            size = Size(284f, 26.68f),
            cornerRadius = CornerRadius(21f),
        )

        // ⑤ 凹槽：外层 #c1effa（x11 y13 274×67 r23）+ 内层 overviewWell 渐变（x12 y14 272×64 r22）
        drawRoundRect(
            color = Color(0xFFC1EFFA),
            topLeft = Offset(-137f, -33f),
            size = Size(274f, 67f),
            cornerRadius = CornerRadius(23f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFF123F59),
                0.45f to Color(0xFF225C78),
                1f to Color(0xFF2F6E89),
                start = Offset(-136f, -32f),
                end = Offset(-81.6f, 32f),
            ),
            topLeft = Offset(-136f, -32f),
            size = Size(272f, 64f),
            cornerRadius = CornerRadius(22f),
        )

        // ⑥ “冻结”滑块：中心连续跟随 motion.pos()（原库 translate(tabs-190) 的 0.18s 缓动由引擎的位移时长承担）
        //    投影（dy3 σ2 #164c6e .32）→ 底块 #377d9d（y+3）→ chrome 渐变 + #daf8ff 描边 → 顶部反光
        val blockCx = (motion.pos() - half) * step
        val blockLeft = blockCx - 33f
        xGlowEllipse(blockCx, 30f, 46f, 11f, Color(0xFF164C6E), 0.32f)
        drawRoundRect(
            color = Color(0xFF377D9D),
            topLeft = Offset(blockLeft, -24f),
            size = Size(66f, 54f),
            cornerRadius = CornerRadius(18f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFF438EAF),
                0.18f to Color(0xFF9AD8EF),
                0.46f to Color(0xFFD4F7FF),
                0.66f to Color(0xFF9EDCF1),
                0.85f to Color(0xFF5AA6C9),
                1f to Color(0xFF337B9F),
                start = Offset(blockLeft, -27f),
                end = Offset(blockLeft + 66f, -27f + 0.55f * 54f),
            ),
            topLeft = Offset(blockLeft, -27f),
            size = Size(66f, 54f),
            cornerRadius = CornerRadius(18f),
        )
        drawRoundRect(
            color = Color(0xFFDAF8FF),
            topLeft = Offset(blockLeft, -27f),
            size = Size(66f, 54f),
            cornerRadius = CornerRadius(18f),
            style = Stroke(width = 1f),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFF5FFFF).copy(alpha = 0.7f),
                0.8f to Color(0xFFBCECFB).copy(alpha = 0f),
                1f to Color(0xFFBCECFB).copy(alpha = 0f),
                start = Offset(blockLeft + 3f, -24f),
                end = Offset(blockLeft + 3f + 0.2f * 60f, -2.4f),
            ),
            topLeft = Offset(blockLeft + 3f, -24f),
            size = Size(60f, 21.6f),
            cornerRadius = CornerRadius(15f),
        )

        // ⑦ 图标与文字：未选中 #edffff / 400，选中 #123e52 / 700（原库在 > 0.5 处切粗体，颜色按权重连续混合）
        //    原库只有 18 号字；App 入口带图标，图标在上（26）、名字在下（16），仍落在 54 高的滑块内。
        for (j in 0 until count) {
            val w = motion.weight(j)
            val x = (j - half) * step
            val ink = xBlendColors(Color(0xFFEDFFFF), Color(0xFF123E52), w)
            drawNavIcon(
                painter = painters[j],
                cx = x,
                cy = -9.5f,
                sizeDesign = 26f,
                color = ink,
                u = u,
            )
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = x,
                y = 15f,
                fontDesign = 16f,
                color = ink,
                u = u,
                density = this,
                weight = if (w > 0.5f) FontWeight.Bold else FontWeight.Normal,
            )
        }
    }
}

// ───────────────────────────── 19 三段实体模式键（neumorph tabs） ─────────────────────────────

/**
 * 原库 P 调色板（19-neumorph-tabs.js）：bg #e7e7e3、ink #2f443b、muted #45534d、accent #376653、on #ffffff、
 * well #d8dcd5、dark #344d42、light #f8faf5、line #b3beb4、tint #c4d8c7、surface #e7e7e3、contrast #c7cbc4。
 * materialTabs 只取 ink 给文字；键帽/键面渐变在原库里是内联 RGB 三元组，直接写在绘制处。
 */
private val NEU_INK = Color(0xFF2F443B)

/**
 * 底板尺寸：原库 `const { width, height, radius } = window.SETTINGS` 取自演示页全局配置，源文件未带该值，
 * 这里取 1040×224 / 圆角 56（与原库键帽 88 高、左右各 40 边距的排布相称）。
 * 键帽高 88、键宽 = 槽距 − 24，由底板宽与入口数推出（4 键：槽距 240、键宽 216，中心 ±360 / ±120）。
 */
private const val NEU_W = 1040f
private const val NEU_H = 224f
private const val NEU_R = 56f
/** 含上下柔影（σ11 × 2.2 ≈ 24）的绘制范围：224 + 2×27 ≈ 244 → 图形中心在底板中心。 */
private const val NEU_DH = 244f
private const val NEU_HALF_SPAN = 360f
private const val NEU_KEY_H = 88f

/** 标准正态分布右尾 Q(x) = ½·erfc(x/√2)（Abramowitz & Stegun 7.1.26，误差 < 1.5e-7）。 */
private fun normalTail(x: Float): Float {
    if (x <= 0f) return 1f
    val z = x * 0.70710678f
    val t = 1f / (1f + 0.5f * z)
    val poly = t * (1.00002368f + t * (0.37409196f + t * (0.09678418f + t * (-0.18628806f +
        t * (0.27886807f + t * (-1.13520398f + t * (1.48851587f + t * (-0.82215223f + t * 0.17087277f))))))))
    return 0.5f * t * exp(-z * z - 1.26551223f + poly)
}

/**
 * 近似 feDropShadow 的高斯柔影：把阴影形状按 σ 逐层外扩（g = 0..2.2σ），每层的不透明度按
 * 「多层叠加后的累计覆盖率 = α·Q(g/σ)」反解，叠加结果与高斯模糊外沿一致。
 */
private fun DrawScope.softRoundShadow(
    l: Float,
    t: Float,
    r: Float,
    b: Float,
    radius: Float,
    dx: Float,
    dy: Float,
    sigma: Float,
    color: Color,
    alpha: Float,
    steps: Int = 10,
) {
    if (alpha <= 0.002f || sigma <= 0f) return
    val reach = 2.2f * sigma
    val q = FloatArray(steps + 1) { m -> alpha * normalTail(reach * m / steps / sigma) }
    for (m in 0..steps) {
        val g = reach * m / steps
        val a = if (m == steps) q[m] else (q[m] - q[m + 1]) / (1f - q[m + 1])
        if (a <= 0.0005f) continue
        drawRoundRect(
            color = color.copy(alpha = a),
            topLeft = Offset(l + dx - g, t + dy - g),
            size = Size((r - l) + 2f * g, (b - t) + 2f * g),
            cornerRadius = CornerRadius(radius + g),
        )
    }
}

@Composable
internal fun NeumorphNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    XiaxiaNavScaffold(
        designWidth = NEU_W,
        designHeight = NEU_DH,
        yOffset = 0f,
        halfSpan = NEU_HALF_SPAN,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val count = motion.count
        val span = (NEU_W - 80f) / count
        val firstX = -NEU_W / 2f + 40f + span / 2f
        val keyW = span - 24f

        // ① 底板 surface(w, h, r, main)：
        //    #shadow 滤镜（dx-15 dy-15 σ10 #ffffff .94；dx15 dy15 σ11 #a7afa5 .49）
        //    → 暗侧实体 #b4b9ae(.50) @(+5,+9) → 亮侧实体 #ffffff @(-4,-5)
        //    → 本体 ice 渐变（.12,0→.86,1：#ecece8 / #e6e6e2 / #dedfda）→ 顶沿高光线 #fbfff8（宽 3）
        val l = -NEU_W / 2f
        val t = -NEU_H / 2f
        val r = NEU_W / 2f
        val b = NEU_H / 2f
        softRoundShadow(l, t, r, b, NEU_R, -15f, -15f, 10f, Color.White, 0.94f)
        softRoundShadow(l, t, r, b, NEU_R, 15f, 15f, 11f, Color(0xFFA7AFA5), 0.49f)
        drawRoundRect(
            color = Color(0xFFB4B9AE).copy(alpha = 0.50f),
            topLeft = Offset(l + 5f, t + 9f),
            size = Size(NEU_W, NEU_H),
            cornerRadius = CornerRadius(NEU_R),
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(l - 4f, t - 5f),
            size = Size(NEU_W, NEU_H),
            cornerRadius = CornerRadius(NEU_R),
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                0f to Color(0xFFECECE8),
                0.5f to Color(0xFFE6E6E2),
                1f to Color(0xFFDEDFDA),
                start = Offset(l + 0.12f * NEU_W, t),
                end = Offset(l + 0.86f * NEU_W, b),
            ),
            topLeft = Offset(l, t),
            size = Size(NEU_W, NEU_H),
            cornerRadius = CornerRadius(NEU_R),
        )
        drawLine(
            color = Color(0xFFFBFFF8),
            start = Offset(l + NEU_R, t + 2f),
            end = Offset(r - NEU_R, t + 2f),
            strokeWidth = 3f,
            cap = StrokeCap.Round,
        )

        // ② 实体键 materialTabs：按下量 d = clamp(0.78·选中权重 + 0.35·落键接触)
        //    选中权重 = 原库 max(0, 1-|tab-i|)（连续）；接触 = 原库 contact 脉冲 → 引擎的落键 bump(hit)
        for (j in 0 until count) {
            val x = firstX + j * span
            val sel = motion.weight(j)
            val contact = if (j == motion.tapIdx) motion.hit() else 0f
            val d = xsat(0.78f * sel + 0.35f * contact)
            val lift = 7f * (1f - d)
            val gx = x
            val gy = -5f + 7f * d
            // 原库 blend 四组端点色：键帽顶/底、键面两段
            val keyTop = xBlendColors(Color(0xFFFAFBF5), Color(0xFF97A99B), d)    // [250,251,245] → [151,169,155]
            val keyBottom = xBlendColors(Color(0xFFA7B1A5), Color(0xFFF7F9F0), d) // [167,177,165] → [247,249,240]
            val face1 = xBlendColors(Color(0xFFF7F9F1), Color(0xFFB7C8BA), d)      // [247,249,241] → [183,200,186]
            val face2 = xBlendColors(Color(0xFFD5DCD2), Color(0xFFDCE8D8), d)      // [213,220,210] → [220,232,216]

            // 键帽投影 #aab3a8（+2, +5+lift）：落键时 lift 与组位移 7d 抵消，投影固定在原地
            drawRoundRect(
                color = Color(0xFFAAB3A8),
                topLeft = Offset(gx - keyW / 2f + 2f, gy - NEU_KEY_H / 2f + 5f + lift),
                size = Size(keyW, NEU_KEY_H),
                cornerRadius = CornerRadius(25f),
            )
            // 键帽本体：r 渐变（0 顶 / .48 face2 / 1 底），r25
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to keyTop,
                    0.48f to face2,
                    1f to keyBottom,
                    start = Offset(gx - keyW / 2f, gy - NEU_KEY_H / 2f),
                    end = Offset(gx - keyW / 2f + 0.2f * keyW, gy + NEU_KEY_H / 2f),
                ),
                topLeft = Offset(gx - keyW / 2f, gy - NEU_KEY_H / 2f),
                size = Size(keyW, NEU_KEY_H),
                cornerRadius = CornerRadius(25f),
            )
            // 键面：按下时 inset 4→9 且再下沉 2d，f 渐变（0 face1 / .45 face2 / 1 face2），r20
            val inset = 4f + 5f * d
            val faceW = keyW - 2f * inset
            val faceH = NEU_KEY_H - 2f * inset
            val faceL = gx - keyW / 2f + inset
            val faceT = gy - NEU_KEY_H / 2f + inset + 2f * d
            drawRoundRect(
                brush = Brush.linearGradient(
                    0f to face1,
                    0.45f to face2,
                    1f to face2,
                    start = Offset(faceL, faceT),
                    end = Offset(faceL + 0.2f * faceW, faceT + faceH),
                ),
                topLeft = Offset(faceL, faceT),
                size = Size(faceW, faceH),
                cornerRadius = CornerRadius(20f),
            )
            // 图标 + 名字：原库 33 号字 / 墨色 #2f443b / 字重 650，基线 y = 9 + 5d → 字心 = 基线 − 0.38em
            // 原库只有文字三枚；App 入口带图标，图标放名字左侧（名字右移），整组仍居中于键帽。
            val textY = gy + 9f + 5f * d - 12.5f
            drawNavIcon(
                painter = painters[j],
                cx = gx - 38f,
                cy = textY,
                sizeDesign = 42f,
                color = NEU_INK,
                u = u,
            )
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = gx + 26f,
                y = textY,
                fontDesign = 33f,
                color = NEU_INK,
                u = u,
                density = this,
                weight = FontWeight(650),
            )
            // 指示线：blend([208,216,204],[72,111,89], select)，线宽 2 + select，y = 24 + 5d（随键面位移）
            drawLine(
                color = xBlendColors(Color(0xFFD0D8CC), Color(0xFF486F59), sel),
                start = Offset(gx + 26f - 15f, gy + 24f + 5f * d),
                end = Offset(gx + 26f + 15f, gy + 24f + 5f * d),
                strokeWidth = 2f + sel,
                cap = StrokeCap.Round,
            )
        }
    }
}
