/* 设置中心液态组件的原生 Canvas 玻璃画笔（仅 Compose，无 RenderScript）。
 *
 * 这里负责三件 Backdrop 不直接提供的“形态相关”绘制：
 * - 任意圆角矩形 / 粘液轮廓的 Path → 外投影（android.graphics.Paint.setShadowLayer，API 28+）；
 * - 轮廓内侧的顶部高光、底部反射与渐变描边；厚度参数让小胶囊在展开时“由薄变厚”；
 * - 菜单 platter 的原生玻璃底：投影 + 竖向渐变覆色 + 高光描边。
 * 固定矩形的玻璃表面（如液态对话框）仍走 BackdropGlassSurface.kt 的 Kyant Backdrop。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp

/** 生成一个圆角矩形轮廓；半径自动夹在 [0, 短边一半]，退化成胶囊或直角。 */
internal fun flRoundedPath(rect: Rect, radius: Float): Path {
    val path = Path()
    if (rect.width <= 0f || rect.height <= 0f) return path
    val r = radius.coerceIn(0f, minOf(rect.width, rect.height) * 0.5f)
    path.addRoundRect(RoundRect(rect, CornerRadius(r, r)))
    return path
}

/**
 * 只画轮廓外侧的投影。先把轮廓本身从画布裁掉，半透明玻璃叠上去时不会和自己的阴影重叠发黑。
 * setShadowLayer 在 Android 9+ 的硬件画布上对 Path 生效，MuMu API 32 可直接使用。
 */
internal fun DrawScope.drawFlPathShadow(
    path: Path,
    blurPx: Float,
    offsetY: Float,
    color: Color,
) {
    if (blurPx <= 0f && offsetY == 0f) return
    if (color.alpha <= 0.001f) return
    drawIntoCanvas { canvas ->
        val paint = Paint()
        val native = paint.asFrameworkPaint()
        native.isAntiAlias = true
        native.color = color.toArgb()
        native.setShadowLayer(blurPx, 0f, offsetY, color.toArgb())
        canvas.save()
        canvas.clipPath(path, ClipOp.Difference)
        canvas.drawPath(path, paint)
        canvas.restore()
        native.setShadowLayer(0f, 0f, 0f, 0)
    }
}

/**
 * 玻璃内沿的光学收尾：越厚顶部越亮、底部品牌色反射越明显、描边越清晰。
 * [thickness] 0f = 刚冒出锚点的薄玻璃，1f = 落定后的完整厚度。
 */
internal fun DrawScope.drawFlGlassFinish(
    path: Path,
    bounds: Rect,
    thickness: Float,
    dark: Boolean,
    accent: Color,
) {
    if (bounds.width <= 0f || bounds.height <= 0f) return
    val t = thickness.coerceIn(0f, 1f)
    if (t <= 0.001f) return

    clipPath(path) {
        // 顶部弧面高光：像一滴玻璃上沿的天光，向下快速衰减。
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.White.copy(alpha = ((if (dark) 0.17f else 0.34f) * t).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = 0.035f * t),
                    Color.Transparent,
                ),
                startY = bounds.top,
                endY = bounds.top + bounds.height * 0.58f,
            ),
            topLeft = bounds.topLeft,
            size = Size(bounds.width, bounds.height * 0.58f),
        )
        // 底部内侧反射：带一点主题色，随厚度出现。
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    accent.copy(alpha = ((if (dark) 0.15f else 0.075f) * t).coerceIn(0f, 1f)),
                ),
                startY = bounds.top + bounds.height * 0.52f,
                endY = bounds.bottom,
            ),
            topLeft = bounds.topLeft,
            size = bounds.size,
        )
    }

    val rimWidth = (0.7f + 0.55f * t).dp.toPx()
    val strong = t.coerceAtLeast(0.35f)
    val rim = listOf(
        Color.White.copy(alpha = ((if (dark) 0.64f else 0.94f) * strong).coerceIn(0f, 1f)),
        accent.copy(alpha = ((if (dark) 0.34f else 0.26f) * t).coerceIn(0f, 1f)),
        Color.White.copy(alpha = ((if (dark) 0.18f else 0.56f) * t).coerceIn(0f, 1f)),
    )
    drawPath(
        path = path,
        brush = Brush.linearGradient(rim, start = bounds.topLeft, end = bounds.bottomRight),
        style = Stroke(width = rimWidth),
    )
}

/**
 * 原生“platter”玻璃：用于从锚点生长、尺寸每帧都变的菜单，Backdrop 的固定矩形布局不适合这种形态。
 * 投影、覆色透明度、顶部高光和描边都由 [thickness] 联动，实现玻璃由薄到厚的 morph。
 */
internal fun DrawScope.drawFlNativePlatter(
    rect: Rect,
    radius: Float,
    thickness: Float,
    dark: Boolean,
    accent: Color,
    base: Color,
    shadow: Boolean = true,
) {
    if (rect.width <= 1f || rect.height <= 1f) return
    val t = thickness.coerceIn(0f, 1f)
    val path = flRoundedPath(rect, radius)

    if (shadow) {
        val blur = lerpF(7f, 26f, t).dp.toPx()
        val drop = lerpF(1.5f, 9f, t).dp.toPx()
        val alpha = lerpF(0.10f, if (dark) 0.42f else 0.20f, t)
        drawFlPathShadow(path, blurPx = blur, offsetY = drop, color = Color.Black.copy(alpha = alpha))
    }

    // 薄的时候更淡，长出后逐渐变得通透可读；浅色偏冰白，深色保留石板底色。
    val lit = lerp(base, Color.White, (if (dark) 0.10f else 0.26f) * t)
    val shaded = lerp(base, accent, (if (dark) 0.13f else 0.055f) * t)
    val top = lit.copy(alpha = lerpF(0.48f, if (dark) 0.88f else 0.88f, t))
    val bottom = shaded.copy(alpha = lerpF(0.40f, if (dark) 0.82f else 0.78f, t))
    drawPath(
        path = path,
        brush = Brush.verticalGradient(
            colors = listOf(top, bottom),
            startY = rect.top,
            endY = rect.bottom,
        ),
    )
    drawFlGlassFinish(path, rect, t, dark, accent)
}

private fun lerpF(start: Float, end: Float, fraction: Float): Float =
    start + (end - start) * fraction.coerceIn(0f, 1f)
