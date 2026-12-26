/*
 * 底部导航栏 · 库外补充款式
 *
 * 15 键帽按压（keycap）—— 一排键帽，选中的一枚下沉进槽底，换项时旧键弹回。
 * 16 形变指示（morph）—— 选中指示块滑行时，圆角在「胶囊 ↔ 方糖」之间连续形变。
 *
 * 几何全部使用设计单位，脚手架负责缩放与居中；运动复用 XiaxiaNavMotion。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens

// 4 个入口等分：键宽 264 + 间距 14 → 步距 278，最外侧槽位距中心 1.5×278 = 417。
private const val KC_STEP = 278f
private const val KC_KEY_W = 264f
private const val KC_KEY_H = 104f
private const val KC_HALF_SPAN = KC_STEP * 1.5f
private const val KC_DESIGN_W = 1160f
private const val KC_DESIGN_H = 200f
private const val KC_PRESS = 4.5f

@Composable
internal fun KeycapNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    XiaxiaNavScaffold(
        designWidth = KC_DESIGN_W,
        designHeight = KC_DESIGN_H,
        yOffset = 0f,
        halfSpan = KC_HALF_SPAN,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val plate = if (dark) Color(0xFF1B1D22) else Color(0xFFEDEBE5)
        val plateEdge = if (dark) Color(0xFF2C3038) else Color(0xFFDAD7CF)
        val skirt = if (dark) Color(0xFF0D0E11) else Color(0xFFC7C4BB)
        val face = if (dark) Color(0xFF2A2D34) else Color.White
        val faceEdge = if (dark) Color(0xFF3A3F4A) else Color(0xFFF6F5F1)
        val ink = if (dark) Color(0xFFC7CCD6) else Color(0xFF3D4350)
        val selSkirt = if (dark) Color(0xFF222C3D) else Color(0xFFAEBBD6)
        val selFace = if (dark) Color(0xFF3B4559) else Color(0xFFE6EBF6)
        val selInk = if (dark) Color.White else Color(0xFF1D2A44)

        // 底座：浅色槽板 + 细描边。
        drawRoundRect(
            color = plate,
            topLeft = Offset(-KC_DESIGN_W / 2f + 20f, -KC_KEY_H / 2f - 28f),
            size = Size(KC_DESIGN_W - 40f, KC_KEY_H + 56f),
            cornerRadius = CornerRadius(30f),
        )
        drawRoundRect(
            color = plateEdge,
            topLeft = Offset(-KC_DESIGN_W / 2f + 20f, -KC_KEY_H / 2f - 28f),
            size = Size(KC_DESIGN_W - 40f, KC_KEY_H + 56f),
            cornerRadius = CornerRadius(30f),
            style = Stroke(width = 2f),
        )

        for (j in 0 until motion.count) {
            val cx = (j - (motion.count - 1) / 2f) * KC_STEP
            val w = motion.weight(j)
            val bounce = motion.bounce(j)
            // 按下深度：权重连续过渡 + 落点余振多压一点
            val press = KC_PRESS * w + 3f * bounce

            // 键帽底座（始终不动，露出多少决定按键深浅）
            drawRoundRect(
                color = if (w > 0.5f) selSkirt else skirt,
                topLeft = Offset(cx - KC_KEY_W / 2f, -KC_KEY_H / 2f),
                size = Size(KC_KEY_W, KC_KEY_H),
                cornerRadius = CornerRadius(18f),
            )
            // 键面：按下时下移，底边被底座吃掉 → 看起来沉进槽里
            val faceTop = -KC_KEY_H / 2f + press
            val faceH = KC_KEY_H - press
            drawRoundRect(
                color = if (w > 0.5f) selFace else face,
                topLeft = Offset(cx - KC_KEY_W / 2f, faceTop),
                size = Size(KC_KEY_W, faceH),
                cornerRadius = CornerRadius(18f),
            )
            drawRoundRect(
                color = faceEdge,
                topLeft = Offset(cx - KC_KEY_W / 2f + 1f, faceTop + 1f),
                size = Size(KC_KEY_W - 2f, faceH - 2f),
                cornerRadius = CornerRadius(17f),
                style = Stroke(width = 2f),
            )

            val inkColor = if (w > 0.5f) selInk else ink
            drawNavIcon(
                painter = painters[j],
                cx = cx,
                cy = -16f + press,
                sizeDesign = 60f,
                color = inkColor,
                u = u,
                alpha = 1f,
            )
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = cx,
                y = 30f + press,
                fontDesign = 42f,
                color = inkColor,
                u = u,
                density = this,
                weight = if (w > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}

// ───────────────────────────── 16 形变指示（Material 3 Expressive） ─────────────────────────────

private const val MP_STEP = 278f
private const val MP_HALF_SPAN = MP_STEP * 1.5f
private const val MP_DESIGN_W = 1160f
private const val MP_DESIGN_H = 210f
private const val MP_IND_H = 124f
private const val MP_IND_W = 250f

/** 每个入口的指示块圆角：圆（胶囊）↔ 方糖交替，滑行时按 u 连续插值。 */
private fun morphRadius(index: Int): Float = when (index and 3) {
    0 -> MP_IND_H / 2f
    1 -> 26f
    2 -> MP_IND_H / 2f
    else -> 20f
}

@Composable
internal fun MorphNavDock(
    selected: Int,
    onSelect: (Int) -> Unit,
    items: List<DockTabItem>,
    bottomInset: Dp,
    modifier: Modifier = Modifier,
) {
    val dark = LocalSettingsTokens.current.dark
    XiaxiaNavScaffold(
        designWidth = MP_DESIGN_W,
        designHeight = MP_DESIGN_H,
        yOffset = 0f,
        halfSpan = MP_HALF_SPAN,
        items = items,
        selected = selected,
        onSelect = onSelect,
        bottomInset = bottomInset,
        draggable = false,
        modifier = modifier,
    ) { motion, u, painters, measurer ->
        val plate = if (dark) Color(0xFF1C1E23) else Color(0xFFF4F2EE)
        val plateEdge = if (dark) Color(0xFF2D3139) else Color(0xFFE2DFD7)
        val indicator = if (dark) Color(0xFF2C3850) else Color(0xFFE3E8F5)
        val idle = if (dark) Color(0xFF8E96A6) else Color(0xFF7C8493)
        val active = if (dark) Color.White else Color(0xFF1E2A44)

        // 底座
        drawRoundRect(
            color = plate,
            topLeft = Offset(-MP_DESIGN_W / 2f + 20f, -MP_DESIGN_H / 2f + 10f),
            size = Size(MP_DESIGN_W - 40f, MP_DESIGN_H - 20f),
            cornerRadius = CornerRadius(34f),
        )
        drawRoundRect(
            color = plateEdge,
            topLeft = Offset(-MP_DESIGN_W / 2f + 20f, -MP_DESIGN_H / 2f + 10f),
            size = Size(MP_DESIGN_W - 40f, MP_DESIGN_H - 20f),
            cornerRadius = CornerRadius(34f),
            style = Stroke(width = 2f),
        )

        // 指示块：跟随连续槽位 pos()，圆角在上一项与目标项之间按 u 连续形变，中段略微拉宽。
        val cx = (motion.pos() - (motion.count - 1) / 2f) * MP_STEP
        val indW = MP_IND_W + 16f * motion.flow()
        val radius = xmix(morphRadius(motion.firstIdx), morphRadius(motion.tapIdx), motion.u())
        val indTop = -MP_IND_H / 2f + 6f
        drawRoundRect(
            color = indicator,
            topLeft = Offset(cx - indW / 2f, indTop),
            size = Size(indW, MP_IND_H),
            cornerRadius = CornerRadius(radius),
        )
        drawRoundRect(
            color = active.copy(alpha = 0.08f),
            topLeft = Offset(cx - indW / 2f, indTop),
            size = Size(indW, MP_IND_H),
            cornerRadius = CornerRadius(radius),
            style = Stroke(width = 2f),
        )

        for (j in 0 until motion.count) {
            val ix = (j - (motion.count - 1) / 2f) * MP_STEP
            val w = motion.weight(j)
            val inkColor = xBlendColors(idle, active, w)
            drawNavIcon(
                painter = painters[j],
                cx = ix,
                cy = -16f,
                sizeDesign = 58f + 4f * w,
                color = inkColor,
                u = u,
                scaleXY = 1f + 0.05f * w,
            )
            drawNavText(
                measurer = measurer,
                text = items[j].label,
                x = ix,
                y = 30f,
                fontDesign = 42f,
                color = inkColor,
                u = u,
                density = this,
                weight = if (w > 0.5f) FontWeight.SemiBold else FontWeight.Medium,
            )
        }
    }
}
