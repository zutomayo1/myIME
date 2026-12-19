package com.kingzcheung.xime.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * 键盘皮肤策略层（形态/材质）。
 *
 * 颜色仍由主题 token 给；这里管的是「键帽长什么样」：轮廓（经典沿用按键形状的圆角 / 胶囊）和
 * 材质（平面 / 机械键帽 / 果冻玻璃 / 描边）。按键绘制（KeyButton 等）只读这一层，不再各自判断；
 * 以后皮肤包、特殊键造型、面板轮廓也都接在这里。
 */

/** 键帽材质：只影响键帽本身的画法，不改颜色 token。 */
enum class KeyCapMaterial(val id: String, val title: String) {
    FLAT("flat", "平面"),
    MECHANICAL("mechanical", "机械键帽"),
    JELLY("jelly", "果冻玻璃"),
    OUTLINE("outline", "描边");

    companion object {
        fun fromId(id: String?): KeyCapMaterial = entries.firstOrNull { it.id == id } ?: FLAT
    }
}

/** 键帽轮廓：经典 = 沿用「按键形状」的四档圆角；胶囊 = 一整颗圆头。 */
enum class KeyCapOutline(val id: String, val title: String) {
    CLASSIC("classic", "经典"),
    CAPSULE("capsule", "胶囊");

    companion object {
        fun fromId(id: String?): KeyCapOutline = entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

/**
 * 固定键盘底板圆角的半径：标准沿用原来的 16dp，或大圆角 28dp。
 * 「哪几个角圆」仍由键盘顶部样式 / 键盘底部圆角决定，这张枚举不再覆盖直角；旧存的 square 读回 DEFAULT。
 */
enum class KeyboardPanelOutline(val id: String, val title: String) {
    DEFAULT("default", "标准"),
    ROUND("round", "大圆角");

    companion object {
        fun fromId(id: String?): KeyboardPanelOutline = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

data class KeyboardSkinSpec(
    val outline: KeyCapOutline = KeyCapOutline.CLASSIC,
    val material: KeyCapMaterial = KeyCapMaterial.FLAT,
    val panel: KeyboardPanelOutline = KeyboardPanelOutline.DEFAULT,
    /** 空格 / 回车 / 删除 / Shift 这些特殊键加一圈强调色描边。 */
    val specialAccent: Boolean = false,
)

object KeyboardSkins {
    var current by mutableStateOf(KeyboardSkinSpec())
        internal set

    fun apply(
        outline: KeyCapOutline = current.outline,
        material: KeyCapMaterial = current.material,
        panel: KeyboardPanelOutline = current.panel,
        specialAccent: Boolean = current.specialAccent,
    ) {
        current = KeyboardSkinSpec(outline, material, panel, specialAccent)
    }
}

/** 按皮肤策略算普通键的裁剪形状（蜂窝键仍用 HexagonShape，不走这里）。 */
fun KeyboardSkinSpec.keyShape(cornerRadius: Dp): Shape = when (outline) {
    KeyCapOutline.CLASSIC -> RoundedCornerShape(cornerRadius)
    KeyCapOutline.CAPSULE -> RoundedCornerShape(percent = 50)
}

/**
 * 把材质叠在键帽底色上、键帽文字下面。必须放在 clip(shape) 之后（父级已经裁剪）；
 * 只读 [held] 的状态到绘制阶段，所以按下时不重组键帽。
 */
@Composable
internal fun Modifier.keyCapMaterial(
    spec: KeyboardSkinSpec,
    cornerRadius: Dp,
    foreground: Color,
    /** false 供设置页的预览用；真实键帽上为 true：视觉样式 / 液态玻璃开着时它们优先，材质不叠画。 */
    respectOverrides: Boolean = true,
    held: () -> Boolean = { false },
): Modifier {
    val material = spec.material
    if (material == KeyCapMaterial.FLAT) return this
    if (respectOverrides) {
        val input = com.kingzcheung.xime.ui.keyboard.LocalKeyboardInputPreferences.current
        val liquidGlassWins = input.frostedGlass.enabled &&
            LiquidGlass.enabled(LocalContext.current)
        if (VisualStyles.current != VisualStyle.ORIGINAL || liquidGlassWins) return this
    }
    val capsule = spec.outline == KeyCapOutline.CAPSULE
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    return this.drawBehind {
        val r = if (capsule) size.height / 2f else radiusPx
        drawKeyCapMaterial(material, r, foreground, held())
    }
}

/** 键帽材质的实际画法；坐标跑在已裁剪到的键帽区域里。 */
internal fun DrawScope.drawKeyCapMaterial(
    material: KeyCapMaterial,
    radius: Float,
    foreground: Color,
    pressed: Boolean,
) {
    val w = size.width
    val h = size.height
    if (w <= 0f || h <= 0f) return
    val corner = CornerRadius(radius.coerceIn(0f, minOf(w, h) / 2f))
    when (material) {
        KeyCapMaterial.FLAT -> Unit
        KeyCapMaterial.MECHANICAL -> {
            // 机械键帽：下沿留一条较暗的侧壁 + 顶部高光梯度 + 亮边；按下时侧壁变窄，像被压下去。
            val depth = (h * (if (pressed) 0.025f else 0.075f)).coerceIn(2f, 16f)
            drawRect(color = Color.Black.copy(alpha = if (pressed) 0.10f else 0.20f),
                topLeft = Offset(0f, h - depth), size = Size(w, depth))
            val faceRadius = CornerRadius((corner.x - depth * 0.55f).coerceAtLeast(0f))
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = (if (pressed) 0.05f else 0.16f)),
                    Color.Transparent,
                )),
                topLeft = Offset(depth * 0.4f, depth * 0.4f),
                size = Size(w - depth * 0.8f, (h - depth * 1.2f).coerceAtLeast(0f)),
                cornerRadius = faceRadius,
            )
            drawRoundRect(color = Color.White.copy(alpha = 0.26f), topLeft = Offset(1.3f, 1.3f),
                size = Size(w - 2.6f, h - 2.6f), cornerRadius = corner,
                style = Stroke(width = 1.1.dp.toPx()))
        }
        KeyCapMaterial.JELLY -> {
            // 果冻玻璃：上亮下暗的渐变 + 左上柔光椭圆 + 右下小反光 + 白色亮边。
            val a = if (pressed) 0.7f else 1f
            drawRoundRect(
                brush = Brush.verticalGradient(listOf(
                    Color.White.copy(alpha = 0.26f * a),
                    Color.White.copy(alpha = 0.02f),
                    Color.Black.copy(alpha = 0.10f * a),
                )),
                topLeft = Offset.Zero, size = size, cornerRadius = corner,
            )
            drawOval(color = Color.White.copy(alpha = 0.32f * a),
                topLeft = Offset(w * 0.12f, h * 0.08f), size = Size(w * 0.46f, h * 0.20f))
            drawCircle(color = Color.White.copy(alpha = 0.22f * a),
                radius = minOf(w, h) * 0.035f, center = Offset(w * 0.82f, h * 0.76f))
            drawRoundRect(color = Color.White.copy(alpha = 0.52f * a), topLeft = Offset(0.9f, 0.9f),
                size = Size(w - 1.8f, h - 1.8f), cornerRadius = corner,
                style = Stroke(width = 1.3.dp.toPx()))
        }
        KeyCapMaterial.OUTLINE -> {
            // 描边键帽：四周一圈用文字色/前景色的线，里面保留主题底色。
            drawRoundRect(color = foreground.copy(alpha = if (pressed) 0.88f else 0.55f),
                topLeft = Offset(1.3f, 1.3f), size = Size(w - 2.6f, h - 2.6f), cornerRadius = corner,
                style = Stroke(width = 1.8.dp.toPx()))
        }
    }
}

/** 特殊键（空格、回车、删除、Shift）的强调描边：只画一圈主题强调色线，不改变键帽形状与底色。 */
@Composable
internal fun Modifier.specialKeyAccent(
    spec: KeyboardSkinSpec,
    cornerRadius: Dp,
    accent: Color,
    held: () -> Boolean = { false },
): Modifier {
    if (!spec.specialAccent) return this
    val capsule = spec.outline == KeyCapOutline.CAPSULE
    val radiusPx = with(LocalDensity.current) { cornerRadius.toPx() }
    return this.drawBehind {
        val r = if (capsule) size.height / 2f else radiusPx
        val corner = CornerRadius(r.coerceIn(0f, minOf(size.width, size.height) / 2f))
        val inset = 2.2.dp.toPx()
        if (size.width <= inset * 2 || size.height <= inset * 2) return@drawBehind
        drawRoundRect(
            color = accent.copy(alpha = if (held()) 0.85f else 0.5f),
            topLeft = Offset(inset, inset),
            size = Size(size.width - inset * 2, size.height - inset * 2),
            cornerRadius = CornerRadius((corner.x - inset).coerceAtLeast(0f)),
            style = Stroke(width = 1.5.dp.toPx()),
        )
    }
}
