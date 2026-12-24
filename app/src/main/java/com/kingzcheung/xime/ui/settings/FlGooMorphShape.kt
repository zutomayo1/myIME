package com.kingzcheung.xime.ui.settings

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.pow

/**
 * 菜单入场的真实 Goo 轮廓：不再缩放一个最终圆角面板。
 *
 * progress=0 时是锚点旁的液滴；增长阶段由液滴留在右上起点，主体胶囊向菜单中心展开，
 * FlGooGeometry.outline 用切线连续的三次贝塞尔颈把两者并成一条 Path。尾部被吸收后，
 * 主体在收尾阶段从胶囊圆角过渡为正式菜单圆角。Shape 直接交给 Backdrop 与 Material Surface，
 * 因而填充、模糊、高光、阴影和内容裁剪共用这一条轮廓。
 */
internal class FlGooMenuShape(
    private val progress: Float,
    private val finalCornerDp: Float,
    private val density: Density,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Generic(Path())
        return Outline.Generic(buildPath(size, density))
    }

    private fun buildPath(size: Size, density: Density): Path {
        val dp = density.density
        val raw = progress.coerceIn(0f, 1.12f)
        val p = raw.coerceIn(0f, 1f)
        // 先快后慢地展开，保留弹簧驱动带来的轻微过冲。
        val grow = 1f - (1f - p).pow(2.4f)
        val full = Rect(0f, 0f, size.width, size.height)
        val tailRadius = 12f * dp * (1f - p).pow(1.35f)
        val anchor = Offset(size.width - 34f * dp, 18f * dp + 9f * dp * dp)

        if (p >= 0.82f || raw > 1f) {
            val fromCapsule = ((0.82f - p) / 0.18f)
            val capsule = minOf(size.width, size.height) * 0.5f
            val finalR = finalCornerDp * dp
            val r = if (p < 1f) finalR + (capsule - finalR) * fromCapsule.coerceIn(0f, 1f)
                    else finalR
            return Path().apply { addRoundRect(RoundRect(full, CornerRadius(r, r))) }
        }

        // 主体从锚点右下侧的种子胶囊展开，向菜单最终中心移动；尺寸稍慢增长，
        // 这样尾滴能真正留在主体外面，颈部有可见的张开和收细。
        val seedW = 76f * dp
        val seedH = 44f * dp
        val seedCenter = Offset(anchor.x - 40f * dp, anchor.y + 8f * dp)
        val finalCenter = Offset(size.width * 0.5f, size.height * 0.5f)
        val center = Offset(
            seedCenter.x + (finalCenter.x - seedCenter.x) * grow,
            seedCenter.y + (finalCenter.y - seedCenter.y) * grow,
        )
        // 尺寸用更慢的曲线增长，避免开头就把尾滴吞进主体。
        val sizeT = grow.pow(1.65f)
        val w = seedW + (size.width - seedW) * sizeT
        val h = seedH + (size.height - seedH) * sizeT
        val main = Rect(center.x - w * 0.5f, center.y - h * 0.5f,
            center.x + w * 0.5f, center.y + h * 0.5f)
        val mainBlob = FlGooBlob(main)
        if (tailRadius <= 0.6f * dp) {
            return Path().apply { addRoundRect(RoundRect(main, CornerRadius(minOf(w, h) * 0.5f, minOf(w, h) * 0.5f))) }
        }
        val tail = Rect(anchor.x - tailRadius, anchor.y - tailRadius,
            anchor.x + tailRadius, anchor.y + tailRadius)
        val tailBlob = FlGooBlob(tail)
        val ordered = listOf(mainBlob, tailBlob).sortedBy { it.rect.center.x }
        return FlGooGeometry.outline(ordered, blend = 54f * dp)
    }

    /** 供 DrawScope.drawWithContent 每帧裁剪整层使用，绕开 RenderNode 对通用 Outline 的缓存。 */
    fun pathFor(size: Size, density: Density): Path = buildPath(size, density)
}

/**
 * 警示框的液滴凝聚轮廓。不同于菜单从锚点侧向长出，对话框没有外部锚点：
 * 从屏幕中央的种子液滴起，主体向上/向外膨胀；顶部小液滴通过同一套粘液颈与主体相连，
 * 随进度收细并被吸收，最后从胶囊圆角过渡到正式 28dp 圆角面板。
 */
internal class FlGooDialogShape(
    private val progress: Float,
    private val finalCornerDp: Float,
    private val density: Density,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        if (size.width <= 0f || size.height <= 0f) return Outline.Generic(Path())
        return Outline.Generic(pathFor(size, density))
    }

    /** 供 DrawScope.drawWithContent 每帧裁剪整层。 */
    fun pathFor(size: Size, density: Density): Path {
        val dp = density.density
        val p = progress.coerceIn(0f, 1f)
        val grow = (1f - (1f - p).pow(2.4f)).coerceIn(0f, 1f)
        val visible = grow.pow(1.12f)
        val w = (88f * dp + (size.width - 88f * dp) * visible).coerceAtMost(size.width)
        val h = (48f * dp + (size.height - 48f * dp) * visible).coerceAtMost(size.height)
        val main = Rect(
            size.width * 0.5f - w * 0.5f,
            size.height * 0.5f - h * 0.5f,
            size.width * 0.5f + w * 0.5f,
            size.height * 0.5f + h * 0.5f,
        )
        val capsule = minOf(w, h) * 0.5f
        val absorb = (p / 0.88f).coerceIn(0f, 1f)
        val tailRadius = 18f * dp * (1f - absorb).pow(1.25f)
        if (tailRadius > 0.8f * dp && p < 0.88f) {
            val gap = 5f * dp
            val tailCenterY = main.top - gap - tailRadius
            val tail = Rect(
                size.width * 0.5f - tailRadius, tailCenterY - tailRadius,
                size.width * 0.5f + tailRadius, tailCenterY + tailRadius,
            )
            // tail 在上、main 在下；两者都是圆端胶囊，FlGooGeometry 沿纵向生成贝塞尔颈。
            return FlGooGeometry.outline(listOf(FlGooBlob(tail), FlGooBlob(main)), blend = 50f * dp)
        }
        // 尾滴吸收后逐渐收圆角；最终一帧精确使用正式面板矩形与圆角。
        if (p >= 0.999f) {
            val r = finalCornerDp * dp
            return Path().apply {
                addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(r, r)))
            }
        }
        val settle = ((p - 0.88f) / 0.12f).coerceIn(0f, 1f)
        val radius = capsule + (finalCornerDp * dp - capsule) * settle
        return Path().apply { addRoundRect(RoundRect(main, CornerRadius(radius, radius))) }
    }
}
