/*
 * 底部导航栏 · 夏夏的 AI 灵感开源动效库（xiaxia-motion/xiaxia-motion-library，MIT）
 *
 * 本文件是 16 / 18 两款底栏的具体几何，逐条移植原库：
 *   16 三键导航栏 —— xiaxia_16-geo-nav.js 的 shell() / inside() / keyFace() / printPlate()
 *   18 下划线导航 —— xiaxia_18-mono-tabs.js 的 surface() 与 renderTabs()
 *
 * 两款原文都把图形画在各自的设计坐标里（16 为 1000×750 画面坐标，18 为 810×170 的 SVG），
 * 这里保留原库设计单位，脚手架负责换算成像素；改成四键时只延长外壳 / 均分标签槽，
 * 键面、字号、线宽与颜色都照原库。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

// ───────────────────────────── 16 三键导航栏（geo-nav） ─────────────────────────────
// 原库 16-geo-nav.js 设计坐标：外壳 box(117, 319, 766, 137, 63, 43, 64, 26)，
// 折光版画 (139, 339, 96, 96) r36，键面 165×88 r39 自 x=260 起、键距 187（键心 y=386），
// 选中胶囊 165×88 r39；按压缩放：胶囊 (+2, +4, −4, −3)·dep，键面下沉 4·p、高减 1.3·p。
// 四键版：键距、键面、版画尺寸照原库，外壳向右延长到末键右侧 84（同原库右边距）。
private const val GEO_PITCH = 187f
private const val GEO_KEY_W = 165f
private const val GEO_KEY_H = 88f
private const val GEO_KEY_R = 39f
private const val GEO_KEY_TOP = 341f
private const val GEO_GLYPH_Y = 386f
private const val GEO_ICON_X = 41f
private const val GEO_ICON_SIZE = 28f
private const val GEO_LABEL_X = 102f
private const val GEO_FONT = 26f
private const val GEO_KEY0_LEFT = 260f
private const val GEO_PLATE = 96f
private const val GEO_PLATE_LEFT = 139f
private const val GEO_PLATE_TOP = 339f
private const val GEO_PLATE_R = 36f
private const val GEO_SHELL_LEFT = 117f
private const val GEO_SHELL_TOP = 319f
private const val GEO_SHELL_H = 137f
private const val GEO_SHELL_RIGHT_MARGIN = 84f

/** 外壳竖向中心：(319 + 456) / 2。 */
private const val GEO_Y_OFFSET = 387.5f

/** 圆角矩形但四角半径各异（原库 Canvas 2D roundRect 的 radii 数组：左上、右上、右下、左下）。 */
private fun geoAsymPath(
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
    tl: Float,
    tr: Float,
    br: Float,
    bl: Float,
): Path = Path().apply {
    addRoundRect(
        RoundRect(
            left = left,
            top = top,
            right = right,
            bottom = bottom,
            topLeftCornerRadius = CornerRadius(tl),
            topRightCornerRadius = CornerRadius(tr),
            bottomRightCornerRadius = CornerRadius(br),
            bottomLeftCornerRadius = CornerRadius(bl),
        ),
    )
}

@Composable
internal fun GeoNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val n = items.size.coerceAtLeast(1)
    // 原库三键外壳 x∈[117, 883]（右边距 84）；四键时把外壳向右多带一个键距，其余锚点不动。
    val shellRight = GEO_KEY0_LEFT + (n - 1) * GEO_PITCH + GEO_KEY_W + GEO_SHELL_RIGHT_MARGIN
    val designWidth = shellRight - GEO_SHELL_LEFT
    val centerX = (GEO_SHELL_LEFT + shellRight) / 2f
    val keyLeft0 = GEO_KEY0_LEFT - centerX
    val plateLeft = GEO_PLATE_LEFT - centerX
    val slot0 = keyLeft0 + GEO_KEY_W / 2f
    val halfSpan = max(abs(slot0), abs(slot0 + (n - 1) * GEO_PITCH))

    XiaxiaNavScaffold(
        designWidth = designWidth,
        designHeight = GEO_SHELL_H,
        yOffset = GEO_Y_OFFSET,
        halfSpan = halfSpan,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
        // 原库键位：首键在版画右侧，键心相距 187（相对外壳中心并不对称，外壳才是居中的）。
        slotCenters = { motion -> FloatArray(motion.count) { j -> slot0 + j * GEO_PITCH } },
    ) { motion, u, painters, measurer ->
        val shell = Color(0xFF322438)   // P.dark：梅紫外壳
        val ink = Color(0xFF352339)     // P.ink：版画线稿与胶囊内字色
        val light = Color(0xFFFFF6E5)   // P.light：键上浅色字
        val mint = Color(0xFFDAE990)    // P.mint：青柠版画与胶囊
        val pink = Color(0xFFF1A1B5)    // P.pink：版画圆点
        val violet = Color(0xFFBBA4E9)  // P.violet：落点光晕
        val face = Color(0xFF59425D)    // keyFace() 键面
        val depth = Color(0xFF251A29)   // keyFace() 键底（下沉 5）

        val count = motion.count
        val pos = motion.pos()
        val flow = motion.flow()
        val ring = motion.ring()
        // 原库 pressure(f, t)：按下沉到底，松开后在滑行的头 ~10 帧里读完，胶囊同时 (+2,+4,−4,−3)。
        // 这里用「本次位移已走完的缓动进度」作释放曲线（起手即按下），落点再由 hit() 补一下轻压。
        val press = xsat((1f - motion.u()) + 0.5f * motion.hit())

        // 1) 外壳：不对称圆角，左上 63 / 右上 43 / 右下 64 / 左下 26。
        val halfW = designWidth / 2f
        drawPath(
            path = geoAsymPath(
                left = -halfW,
                top = GEO_SHELL_TOP,
                right = halfW,
                bottom = GEO_SHELL_TOP + GEO_SHELL_H,
                tl = 63f,
                tr = 43f,
                br = 64f,
                bl = 26f,
            ),
            color = shell,
        )

        // 2) 折光版画 printPlate(139, 339, 96, 96, r=36, id=0)：青柠底，
        //    15 片绕版画中心旋转的椭圆线稿（a = −1.15 + k·2.63，k = j/15；rx = .332m，ry = (.091 + .026k)m，
        //    笔宽 .011m），圆心 (0.04, 0.012)m 处一枚半径 0.056m 的圆点。
        val plateCx = plateLeft + GEO_PLATE / 2f
        val plateCy = GEO_PLATE_TOP + GEO_PLATE / 2f
        clipPath(
            navRoundRectPath(
                plateLeft,
                GEO_PLATE_TOP,
                plateLeft + GEO_PLATE,
                GEO_PLATE_TOP + GEO_PLATE,
                GEO_PLATE_R,
            ),
        ) {
            drawRect(
                color = mint,
                topLeft = Offset(plateLeft, GEO_PLATE_TOP),
                size = Size(GEO_PLATE, GEO_PLATE),
            )
            val m = GEO_PLATE
            // 原库 printPlate 的 spin 参数（弧度）：原片导航取 0；这里让折光在滑行时轻转、落点余振一下。
            val spin = 0.10f * flow + 0.06f * ring
            for (j in 0 until 15) {
                val k = j / 15f
                val rx = 0.332f * m
                val ry = (0.091f + k * 0.026f) * m
                withTransform({
                    rotate((spin + (-1.15f + k * 2.63f)) * 180f / PI.toFloat(), Offset(plateCx, plateCy))
                }) {
                    drawOval(
                        color = ink,
                        topLeft = Offset(plateCx + 0.052f * m - rx, plateCy - ry),
                        size = Size(2f * rx, 2f * ry),
                        style = Stroke(width = 0.011f * m),
                    )
                }
            }
            drawCircle(
                color = pink,
                radius = 0.056f * m,
                center = Offset(plateCx + 0.04f * m, plateCy + 0.012f * m),
            )
        }

        // 3) 键面 keyFace()：深底统一下沉 5（#251a29）；键面 #59425d 随该键按压下沉 4·p、高减 1.3·p。
        //    原片把键面裁在胶囊之外画；这里先画键面、后叠胶囊，结果相同（胶囊不透明盖住其内部分）。
        for (j in 0 until count) {
            val kx = keyLeft0 + j * GEO_PITCH
            val p = if (j == motion.tapIdx) press else 0f
            drawRoundRect(
                color = depth,
                topLeft = Offset(kx, GEO_KEY_TOP + 5f),
                size = Size(GEO_KEY_W, GEO_KEY_H),
                cornerRadius = CornerRadius(GEO_KEY_R),
            )
            drawRoundRect(
                color = face,
                topLeft = Offset(kx, GEO_KEY_TOP + 4f * p),
                size = Size(GEO_KEY_W, GEO_KEY_H - 1.3f * p),
                cornerRadius = CornerRadius(GEO_KEY_R),
            )
        }

        // 4) 青柠胶囊：原库 K = box(260 + active·187 + 2·dep, 341 + 4·dep, 165 − 4·dep, 88 − 3·dep, 39)。
        //    active 换成连续的 motion.pos()，滑行中不吸附；四键同宽同位，只随 pos 平移。
        val capLeft = keyLeft0 + pos * GEO_PITCH + 2f * press
        val capTop = GEO_KEY_TOP + 4f * press
        val capW = GEO_KEY_W - 4f * press
        val capH = GEO_KEY_H - 3f * press
        // 落点的一圈紫罗兰柔光（随 motion.ring() 起落）。
        if (ring > 0.002f) {
            xGlowEllipse(
                cx = capLeft + capW / 2f,
                cy = capTop + capH / 2f,
                rx = 128f,
                ry = 70f,
                color = violet,
                alpha = 0.30f * ring,
            )
        }
        drawRoundRect(
            color = mint,
            topLeft = Offset(capLeft, capTop),
            size = Size(capW, capH),
            cornerRadius = CornerRadius(GEO_KEY_R),
        )

        // 5) 字形（原库 glyphs()）：图标在 x+41、名字中心在 x+102，字号 26 / 字重 730，y = 386 + 4·按压。
        //    先整条铺浅色，再裁剪进胶囊、以墨色重画 —— 胶囊滑过处，字形随遮罩转为深色。
        fun DrawScope.geoGlyphs(color: Color) {
            for (j in 0 until count) {
                val kx = keyLeft0 + j * GEO_PITCH
                val yy = GEO_GLYPH_Y + (if (j == motion.tapIdx) 4f * press else 0f)
                drawNavIcon(
                    painter = painters[j],
                    cx = kx + GEO_ICON_X,
                    cy = yy,
                    sizeDesign = GEO_ICON_SIZE,
                    color = color,
                    u = u,
                )
                drawNavText(
                    measurer = measurer,
                    text = items[j].label,
                    x = kx + GEO_LABEL_X,
                    y = yy,
                    fontDesign = GEO_FONT,
                    color = color,
                    u = u,
                    density = this,
                    weight = FontWeight(730),
                    center = true,
                )
            }
        }
        geoGlyphs(light)
        clipPath(navRoundRectPath(capLeft, capTop, capLeft + capW, capTop + capH, GEO_KEY_R)) {
            geoGlyphs(ink)
        }
    }
}

// ───────────────────────────── 18 下划线导航（mono-tabs） ─────────────────────────────
// 原库 18-mono-tabs.js（810×170 的 SVG，外壳居中于 (405, 85)）：
//   surface(w, h, r=6)：先铺错位 (+2, +4) 的墨色影 #171717，再画 810×170 r6 白底 #ffffff、
//     1.8 的墨边 #171717（#ice 渐变两端都是 #ffffff）。
//   renderTabs(w=810, h=170)：边距 40 内等分；标签字号 34、墨色 #171717、选中 700 / 未选 400，
//     基线 y = h/2 + 2（外壳中心 +2）；轨道 y = h/2 + 36（中心 +36）宽 1.5 #bdbdbd 圆头；
//     选中下划线 y = h/2 + 36 宽 4 #171717、两端各内收 23；tab 以 smoothstep 滑行（原片 0.11s）。
// 四键版：外壳 810×170 不变，span = (810 − 80) / 4 = 182.5，下划线长 span − 46 = 136.5。
private const val MONO_W = 810f
private const val MONO_H = 170f
private const val MONO_R = 6f
private const val MONO_INSET = 40f
private const val MONO_FONT = 34f
private const val MONO_TRACK_Y = 36f
private const val MONO_TRACK_W = 1.5f
private const val MONO_INDICATOR_W = 4f
private const val MONO_INDICATOR_INSET = 23f
private const val MONO_STROKE = 1.8f
private const val MONO_SHADOW_X = 2f
private const val MONO_SHADOW_Y = 4f

/** 原库 SVG 的标签基线在外壳中心 +2；34 号汉字视觉中心约在基线上方 0.36em → 约 −10.4。 */
private const val MONO_LABEL_Y = -10.4f

/** 含描边与错位影的整幅外延：x∈[−405.9, 407]、y∈[−85.9, 89]。 */
private const val MONO_DESIGN_W = 813f
private const val MONO_DESIGN_H = 175f
private const val MONO_Y_OFFSET = 2f

@Composable
internal fun MonoNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val n = items.size.coerceAtLeast(1)
    // 原库 span = (w − 80) / 标签数；槽位中心 = x + span·(i + 0.5)，首尾对称，最外侧槽位距中心 span·(n−1)/2。
    val span = (MONO_W - 2f * MONO_INSET) / n
    XiaxiaNavScaffold(
        designWidth = MONO_DESIGN_W,
        designHeight = MONO_DESIGN_H,
        yOffset = MONO_Y_OFFSET,
        halfSpan = span * (n - 1) / 2f,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, _, measurer ->
        val ink = Color(0xFF171717)      // P.ink / P.accent
        val surface = Color(0xFFFFFFFF)  // P.surface（原库 #ice 两端都是 #ffffff）
        val line = Color(0xFFBDBDBD)     // P.line

        val count = motion.count
        val tabSpan = (MONO_W - 2f * MONO_INSET) / count
        val left = -MONO_W / 2f + MONO_INSET
        val right = MONO_W / 2f - MONO_INSET
        val pos = motion.pos()

        // 外壳 surface()：错位 (2, 4) 的墨色影 → 白底 r6 → 1.8 墨边。
        drawRoundRect(
            color = ink,
            topLeft = Offset(-MONO_W / 2f + MONO_SHADOW_X, -MONO_H / 2f + MONO_SHADOW_Y),
            size = Size(MONO_W, MONO_H),
            cornerRadius = CornerRadius(MONO_R),
        )
        drawRoundRect(
            color = surface,
            topLeft = Offset(-MONO_W / 2f, -MONO_H / 2f),
            size = Size(MONO_W, MONO_H),
            cornerRadius = CornerRadius(MONO_R),
        )
        drawRoundRect(
            color = ink,
            topLeft = Offset(-MONO_W / 2f, -MONO_H / 2f),
            size = Size(MONO_W, MONO_H),
            cornerRadius = CornerRadius(MONO_R),
            style = Stroke(width = MONO_STROKE),
        )

        // 轨道：line(40, y + 36, w − 40, y + 36, P.line, 1.5)，圆头。
        drawLine(
            color = line,
            start = Offset(left, MONO_TRACK_Y),
            end = Offset(right, MONO_TRACK_Y),
            strokeWidth = MONO_TRACK_W,
            cap = StrokeCap.Round,
        )

        // 选中下划线：line(x + tab·span + 23, y + 36, x + tab·span + span − 23, y + 36, P.ink, 4)。
        // tab 取连续槽位坐标 motion.pos()（缓动滑行，不吸附到整数索引），长度恒为 span − 46。
        val indCenter = left + tabSpan * (pos + 0.5f)
        val indHalf = tabSpan / 2f - MONO_INDICATOR_INSET
        if (indHalf > 0f) {
            drawLine(
                color = ink,
                start = Offset(indCenter - indHalf, MONO_TRACK_Y),
                end = Offset(indCenter + indHalf, MONO_TRACK_Y),
                strokeWidth = MONO_INDICATOR_W,
                cap = StrokeCap.Round,
            )
        }

        // 标签：原库 text(…, 34, "ink", "middle", font-weight = 选中 700 / 未选 400)。
        // 字重由 motion.weight(j) 在 400 → 700 之间连续过渡（静止时与原文 700 / 400 完全一致）。
        for (j in 0 until count) {
            val w = motion.weight(j)
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = left + tabSpan * (j + 0.5f),
                y = MONO_LABEL_Y,
                fontDesign = MONO_FONT,
                color = ink,
                u = u,
                density = this,
                weight = FontWeight((400f + 300f * w).roundToInt()),
                center = true,
            )
        }
    }
}
