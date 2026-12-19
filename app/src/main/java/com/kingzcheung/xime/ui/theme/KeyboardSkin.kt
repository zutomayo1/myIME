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
import com.kingzcheung.xime.settings.PressEffectStyle

/**
 * 键盘皮肤策略层（形态/材质）。
 *
 * 颜色仍由主题 token 给；这里只管键帽的形态：轮廓（经典走按键形状的圆角 / 胶囊）和材质
 * （平面 / 机械键帽 / 果冻玻璃 / 描边）。材质选项和原来的「视觉样式」共用同一个选择器
 * （见 VisualStylePicker 的 KEYBOARD_LOOKS）；按键绘制（KeyButton 等）只读这一层。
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

/** 特殊键（空格 / 回车 / 删除 / Shift / 语言、数字、符号等功能键）自己的轮廓，独立于普通键的按键形状。 */
enum class SpecialKeyShape(val id: String, val title: String) {
    FOLLOW("follow", "跟随键帽"),
    CAPSULE("capsule", "胶囊"),
    ROUND("round", "圆角");

    companion object {
        fun fromId(id: String?): SpecialKeyShape = entries.firstOrNull { it.id == id } ?: FOLLOW
    }
}

/** 空格中间的图案。 */
enum class SpaceGlyphStyle(val id: String, val title: String) {
    DEFAULT("default", "默认"),
    LINE("line", "线条"),
    PAW("paw", "猫爪");

    companion object {
        fun fromId(id: String?): SpaceGlyphStyle = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}

/** 回车键图标：跟随动作（发送/搜索/完成…各有图标）或固定回车符号。 */
enum class EnterIconStyle(val id: String, val title: String) {
    AUTO("auto", "跟随动作"),
    RETURN("return", "回车符号");

    companion object {
        fun fromId(id: String?): EnterIconStyle = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/** Shift 键图标：原来的三态箭头，或文字（shift / Shift / SHIFT 对应三态）。 */
enum class ShiftIconStyle(val id: String, val title: String) {
    ARROW("arrow", "箭头"),
    TEXT("text", "文字");

    companion object {
        fun fromId(id: String?): ShiftIconStyle = entries.firstOrNull { it.id == id } ?: ARROW
    }
}

/** 「特殊键造型」是整套换的：一个预设同时定轮廓、空格图案、回车图标、Shift 图标。 */
data class SpecialKeyLook(
    val id: String,
    val title: String,
    val shape: SpecialKeyShape,
    val space: SpaceGlyphStyle,
    val enter: EnterIconStyle,
    val shift: ShiftIconStyle,
)

object SpecialKeyLooks {
    val all: List<SpecialKeyLook> = listOf(
        SpecialKeyLook("follow", "跟随键帽", SpecialKeyShape.FOLLOW, SpaceGlyphStyle.DEFAULT, EnterIconStyle.AUTO, ShiftIconStyle.ARROW),
        SpecialKeyLook("paw", "猫爪", SpecialKeyShape.CAPSULE, SpaceGlyphStyle.PAW, EnterIconStyle.RETURN, ShiftIconStyle.TEXT),
        SpecialKeyLook("minimal", "极简", SpecialKeyShape.CAPSULE, SpaceGlyphStyle.LINE, EnterIconStyle.RETURN, ShiftIconStyle.TEXT),
    )
    fun byId(id: String?): SpecialKeyLook? = all.firstOrNull { it.id == id }
    fun matching(shape: SpecialKeyShape, space: SpaceGlyphStyle, enter: EnterIconStyle, shift: ShiftIconStyle): SpecialKeyLook? =
        all.firstOrNull { it.shape == shape && it.space == space && it.enter == enter && it.shift == shift }
}

data class KeyboardSkinSpec(
    val outline: KeyCapOutline = KeyCapOutline.CLASSIC,
    val material: KeyCapMaterial = KeyCapMaterial.FLAT,
    /** 空格 / 回车 / 删除 / Shift 这些特殊键加一圈强调色描边。 */
    val specialAccent: Boolean = false,
    val specialShape: SpecialKeyShape = SpecialKeyShape.FOLLOW,
    val spaceGlyph: SpaceGlyphStyle = SpaceGlyphStyle.DEFAULT,
    val enterIcon: EnterIconStyle = EnterIconStyle.AUTO,
    val shiftIcon: ShiftIconStyle = ShiftIconStyle.ARROW,
    /** 按下时键面上的动效（无 / 涟漪 / 墨滴）。 */
    val pressEffect: PressEffectStyle = PressEffectStyle.NONE,
)

object KeyboardSkins {
    var current by mutableStateOf(KeyboardSkinSpec())
        internal set

    fun apply(
        outline: KeyCapOutline = current.outline,
        material: KeyCapMaterial = current.material,
        specialAccent: Boolean = current.specialAccent,
        specialShape: SpecialKeyShape = current.specialShape,
        spaceGlyph: SpaceGlyphStyle = current.spaceGlyph,
        enterIcon: EnterIconStyle = current.enterIcon,
        shiftIcon: ShiftIconStyle = current.shiftIcon,
        pressEffect: PressEffectStyle = current.pressEffect,
    ) {
        current = KeyboardSkinSpec(outline, material, specialAccent, specialShape, spaceGlyph, enterIcon, shiftIcon, pressEffect)
    }
}

/** 这颗键是不是胶囊：普通键看按键轮廓；特殊键先看自己的「特殊键轮廓」，跟随才看普通键。 */
fun KeyboardSkinSpec.isCapsule(special: Boolean = false): Boolean = if (!special) {
    outline == KeyCapOutline.CAPSULE
} else when (specialShape) {
    SpecialKeyShape.FOLLOW -> outline == KeyCapOutline.CAPSULE
    SpecialKeyShape.CAPSULE -> true
    SpecialKeyShape.ROUND -> false
}

/** 按皮肤策略算裁剪形状（蜂窝键仍用 HexagonShape，不走这里）。[special] 的键用特殊键轮廓。 */
fun KeyboardSkinSpec.keyShape(cornerRadius: Dp, special: Boolean = false): Shape =
    if (isCapsule(special)) RoundedCornerShape(percent = 50) else RoundedCornerShape(cornerRadius)

/**
 * 把材质叠在键帽底色上、键帽文字下面。必须放在 clip(shape) 之后（父级已经裁剪）；
 * 只读 [held] 的状态到绘制阶段，所以按下时不重组键帽。
 */
@Composable
internal fun Modifier.keyCapMaterial(
    spec: KeyboardSkinSpec,
    cornerRadius: Dp,
    foreground: Color,
    /** false 供设置页的预览用；真实键帽上为 true 时，液态玻璃开着就由它接管（和原来的视觉样式同一条规则）。 */
    respectOverrides: Boolean = true,
    /** 这颗键是不是按胶囊画（特殊键轮廓可能盖过普通键的轮廓）。 */
    capsule: Boolean = spec.isCapsule(special = false),
    held: () -> Boolean = { false },
): Modifier {
    val material = spec.material
    if (material == KeyCapMaterial.FLAT) return this
    if (respectOverrides) {
        val input = com.kingzcheung.xime.ui.keyboard.LocalKeyboardInputPreferences.current
        val liquidGlassWins = input.frostedGlass.enabled && LiquidGlass.enabled(LocalContext.current)
        if (VisualStyles.current != VisualStyle.ORIGINAL || liquidGlassWins) return this
    }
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
    capsule: Boolean = spec.isCapsule(special = false),
    held: () -> Boolean = { false },
): Modifier {
    if (!spec.specialAccent) return this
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
