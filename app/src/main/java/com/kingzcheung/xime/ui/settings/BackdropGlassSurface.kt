/* Zuto 设置中心的液态玻璃宿主：Kyant Backdrop 1.0.6（Apache-2.0，见 docs/backdrop-liquid-glass.md）。
 *
 * 只用于设置中心的 Compose 表面；键盘侧 ui/theme/LiquidGlass.kt 不受影响。
 * 每块玻璃用 rememberCanvasBackdrop 提供一块受控的柔和渐变底，再依次颜色控制 → 模糊 → 透镜。
 * 不直接抓屏、不跨窗口读取其他应用的像素；因此在所有设置子页面、预览区和深色模式下表现一致。
 * - 大卡片、列表行：只做色彩校正、模糊与表面覆色，不跑透镜。列表行用横向渐变，逐行衔接不产生条纹。
 * - 胶囊、按钮、开关、图标砖：额外启用保守的 Backdrop lens（仅 Android 13+；低版本自动跳过）。
 * - 色散固定关闭，避免彩色毛边；高光由 Backdrop 的 Highlight 绘制，API < 33 退化为单色细描边。
 * - Android 12 以下没有 RenderEffect：Backdrop 仍绘制渐变底、覆色和普通高光，不崩溃。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.BackdropGlassConfig
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import com.kyant.backdrop.effects.lens
import com.kyant.backdrop.highlight.Highlight
import com.kyant.backdrop.highlight.HighlightStyle
import com.kyant.backdrop.shadow.Shadow
import kotlin.math.min

/** 正式界面读取的已保存参数；拖动预览时只有预览区读取 [LocalBackdropGlassPreviewConfigState]。 */
val LocalBackdropGlassConfigState = staticCompositionLocalOf<State<BackdropGlassConfig>> { mutableStateOf(BackdropGlassConfig()) }
val LocalBackdropGlassPreviewConfigState = staticCompositionLocalOf<State<BackdropGlassConfig>> { mutableStateOf(BackdropGlassConfig()) }
val LocalBackdropGlassApply = staticCompositionLocalOf<(BackdropGlassConfig, Boolean) -> Unit> { { _, _ -> } }
/** debug 首页试点的真实内容底图；为空时底栏继续使用隔离的合成渐变。 */
val LocalFlGlassDockBackdrop = staticCompositionLocalOf<com.kyant.backdrop.Backdrop?> { null }

/** 玻璃在设置中心的载体。 */
internal enum class BackdropGlassKind { Surface, Capsule, Tile, Row, Menu, Alert, RegularSurface, RegularCapsule }

private data class BackdropRecipe(
    /** 100% 通透度时的表面覆色不透明度。 */
    val tintAlpha: Float,
    /** 100% 模糊时的 RenderEffect 半径（dp）。 */
    val blurDp: Float,
    /** 玻璃背后渐变的饱和度与对比度、轻微提亮。 */
    val saturation: Float,
    val contrast: Float,
    val brightness: Float,
)

private fun recipeOf(kind: BackdropGlassKind, dark: Boolean): BackdropRecipe = when (kind) {
    BackdropGlassKind.Surface ->
        if (dark) BackdropRecipe(0.35f, 16f, 0.96f, 1.02f, 0.046f)
        else BackdropRecipe(0.54f, 16f, 0.94f, 1.02f, 0.008f)
    BackdropGlassKind.Capsule ->
        if (dark) BackdropRecipe(0.31f, 13f, 0.97f, 1.02f, 0.046f)
        else BackdropRecipe(0.48f, 13f, 0.95f, 1.03f, 0.012f)
    BackdropGlassKind.Tile ->
        if (dark) BackdropRecipe(0.31f, 12f, 0.97f, 1.02f, 0.058f)
        else BackdropRecipe(0.46f, 12f, 0.95f, 1.03f, 0.012f)
    BackdropGlassKind.Row ->
        if (dark) BackdropRecipe(0.36f, 14f, 0.97f, 1.02f, 0.038f)
        else BackdropRecipe(0.55f, 14f, 0.96f, 1.02f, 0.008f)
    // FlClash LiquidGlassStyle.menu / alert：更厚的 HCT tone+7 tint、12/16dp 模糊、高饱和。
    BackdropGlassKind.Menu ->
        if (dark) BackdropRecipe(0.63f, 12f, 1.75f, 1f, 1.18f)
        else BackdropRecipe(0.55f, 12f, 2f, 1f, 1.04f)
    BackdropGlassKind.Alert ->
        if (dark) BackdropRecipe(0.63f, 16f, 1.75f, 1f, 1.18f)
        else BackdropRecipe(0.55f, 16f, 2f, 1f, 1.04f)
    // FlClash LiquidGlassStyle.regular：更厚的自有 tint（dark alpha .62 / light #FDFDFD .541）、
    // 高饱和、低模糊。亮度沿用 Zuto Backdrop 的 0..1 colorControls 标度（不是上游 shader 的乘法标度）。
    BackdropGlassKind.RegularSurface ->
        if (dark) BackdropRecipe(0.62f, 3f, 2.35f, 1f, 0.046f)
        else BackdropRecipe(0.541f, 3f, 2.08f, 1f, 0.008f)
    BackdropGlassKind.RegularCapsule ->
        if (dark) BackdropRecipe(0.62f, 3f, 2.35f, 1f, 0.050f)
        else BackdropRecipe(0.541f, 3f, 2.08f, 1f, 0.012f)
}

/**
 * 每块玻璃自己的底图：清透的冰蓝 → 雾蓝 → 淡紫，按玻璃尺寸画柔光底色。
 * 不是抓屏，只是给 Backdrop 的 blur / lens 一张可控、低饱和的底图；
 * glassIntensity 来自当前设置风格（流光 1.0，素雅 0.45），越低越接近中性底色。
 */
@Composable
private fun rememberGlassBackdrop(
    dark: Boolean,
    kind: BackdropGlassKind,
    intensity: Float,
): Backdrop {
    val energy = intensity.coerceIn(0.25f, 1.2f)
    val paints = remember(dark, kind, energy) {
        // 暖中性玻璃本色：深色中性石墨、浅色象牙暖白；不再预染冰蓝/淡紫，避免整块玻璃泛蓝。
        val neutral = if (dark) Color(0xFF1C1C1B) else Color(0xFFF5F3EF)
        val cool = if (dark) Color(0xFF252422) else Color(0xFFEDEAE4)
        val blue = if (dark) Color(0xFF292825) else Color(0xFFE5E1DA)
        val violet = if (dark) Color(0xFF2D2B28) else Color(0xFFEEE9E1)
        val w = lerp(neutral, cool, energy.coerceAtMost(1f))
        val b = lerp(neutral, blue, energy.coerceAtMost(1f))
        val v = lerp(neutral, violet, energy.coerceAtMost(1f))
        Triple(w, b, v)
    }
    val draw: DrawScope.() -> Unit = remember(paints, kind, dark) {
        {
            val (w, b, v) = paints
            if (kind == BackdropGlassKind.Row) {
                // 横向渐变：同一列表的每一行左右色调一致，纵向滚动不会出现逐行重启的斜纹。
                drawRect(
                    Brush.horizontalGradient(
                        colors = listOf(w, b, v),
                        startX = 0f,
                        endX = size.width.coerceAtLeast(1f),
                    )
                )
            } else {
                drawRect(
                    Brush.linearGradient(
                        colors = listOf(w, b, v),
                        start = Offset(-size.width * 0.12f, -size.height * 0.18f),
                        end = Offset(size.width * 1.08f, size.height * 1.12f),
                    )
                )
                // 两团很淡的柔光，给镜片边缘一点可折射的明暗变化；不是硬边图案。
                val light = if (dark) Color.White.copy(alpha = 0.07f) else Color.White.copy(alpha = 0.34f)
                val tint = if (dark) Color(0xFF8CC8FF).copy(alpha = 0.055f) else Color(0xFFA8CEFF).copy(alpha = 0.20f)
                drawCircle(
                    color = light,
                    radius = size.minDimension * 0.72f,
                    center = Offset(size.width * 0.10f, size.height * 0.02f),
                )
                drawCircle(
                    color = tint,
                    radius = size.minDimension * 0.62f,
                    center = Offset(size.width * 0.96f, size.height * 0.98f),
                )
            }
        }
    }
    return rememberCanvasBackdrop(draw)
}

/**
 * 把任意内容画成 Backdrop 玻璃表面。
 *
 * @param fill 覆色来源：通常是当前 token 的卡片/输入框/图标底色；会按通透度换算透明度。
 * @param kind 决定底图排列、模糊/覆色配方以及是否允许小面积透镜。
 * @param configOverride 只有「液态玻璃效果」页的实时预览传入；正式界面读已保存状态。
 * @param floating 悬浮控件（主操作胶囊、底栏）在下方加很轻的柔和阴影；卡片和列表行不加。
 * @param tintAlphaBoost 开关选中轨道等需要更有颜色的表面可略增覆色。
 */
@Composable
internal fun Modifier.backdropGlass(
    fill: Color,
    dark: Boolean,
    kind: BackdropGlassKind,
    corner: Dp = 20.dp,
    topStart: Dp = corner,
    topEnd: Dp = corner,
    bottomStart: Dp = corner,
    bottomEnd: Dp = corner,
    topEdge: Boolean = true,
    bottomEdge: Boolean = true,
    configOverride: State<BackdropGlassConfig>? = null,
    floating: Boolean = false,
    tintAlphaBoost: Float = 1f,
    backdropOverride: com.kyant.backdrop.Backdrop? = null,
    /** 非空时玻璃本体、高光、阴影和内容裁剪都沿这份动态轮廓，而不是圆角矩形。 */
    shapeOverride: Shape? = null,
): Modifier {
    val configState = configOverride ?: LocalBackdropGlassConfigState.current
    val config = configState.value.sanitized()
    val tokens = LocalSettingsTokens.current
    val intensity = tokens.glassIntensity.coerceIn(0.25f, 1.2f)
    val recipe = recipeOf(kind, dark)
    val generatedBackdrop = rememberGlassBackdrop(dark, kind, intensity)
    val backdrop = backdropOverride ?: LocalFlGlassBackdrop.current ?: generatedBackdrop
    val shape: () -> Shape = remember(topStart, topEnd, bottomStart, bottomEnd) {
        {
            shapeOverride ?: RoundedCornerShape(
                topStart = topStart,
                topEnd = topEnd,
                bottomStart = bottomStart,
                bottomEnd = bottomEnd,
            )
        }
    }

    val transparency = ((200 - config.transparencyPercent) / 100f).coerceIn(0.2f, 1.5f)
    val calmMoreSolid = 1f + (1f - intensity.coerceAtMost(1f)) * 0.14f
    val tintAlpha = (recipe.tintAlpha * transparency * calmMoreSolid * tintAlphaBoost).coerceIn(0f, 0.94f)
    val blurDp = recipe.blurDp * (config.blurPercent / 100f)
    val refraction = config.refractionPercent / 100f
    val highlightEnergy = config.highlightPercent / 100f * (0.55f + 0.45f * intensity.coerceAtMost(1f))
    val highlightAlpha = ((if (dark) 0.58f else 0.76f) * highlightEnergy).coerceIn(0f, 1f)
    val minCorner = minOf(topStart.value, topEnd.value, bottomStart.value, bottomEnd.value).coerceAtLeast(0f)
    val allowLens = kind == BackdropGlassKind.Capsule || kind == BackdropGlassKind.Tile ||
        kind == BackdropGlassKind.RegularCapsule
    val light = if (dark) 0.96f else 1f
    // topEdge/bottomEdge 预留给分段卡片首尾；玻璃本体按完整圆角矩形绘制，不截断内阴影。
    @Suppress("UNUSED_VARIABLE") val edges = topEdge to bottomEdge

    return drawBackdrop(
        backdrop = backdrop,
        shape = shape,
        effects = {
            colorControls(
                brightness = recipe.brightness * light * intensity.coerceAtMost(1f),
                contrast = 1f + (recipe.contrast - 1f) * intensity.coerceAtMost(1f),
                saturation = 1f + (recipe.saturation - 1f) * intensity.coerceAtMost(1f),
            )
            if (blurDp > 0.01f) blur(blurDp.dp.toPx())
            if (allowLens && refraction > 0f && minCorner > 0f) {
                val cornerPx = minCorner.dp.toPx()
                val maxHeight = min(size.minDimension * 0.18f, cornerPx * 0.68f)
                val requested = 7.dp.toPx() * refraction * (0.62f + 0.38f * intensity.coerceAtMost(1f))
                val height = min(requested, maxHeight)
                if (height > 0.01f) {
                    // 折射量约 1.45 倍折射高度；色散始终关闭，边缘只做干净的弯曲与小范围提亮。
                    lens(refractionHeight = height, refractionAmount = height * 1.45f, depthEffect = false, chromaticAberration = false)
                }
            }
        },
        highlight = if (config.highlightPercent <= 0 || highlightAlpha <= 0.001f) {
            null
        } else {
            {
                when (config.reflection) {
                    BackdropGlassConfig.REFLECTION_CRYSTAL -> Highlight(
                        width = 1.dp,
                        blurRadius = 0.45.dp,
                        alpha = highlightAlpha,
                        style = HighlightStyle.Default(color = Color.White, angle = 45f, falloff = 1f),
                    )
                    BackdropGlassConfig.REFLECTION_SUBTLE -> Highlight(
                        width = 0.8.dp,
                        blurRadius = 0.32.dp,
                        alpha = highlightAlpha * 0.86f,
                        style = HighlightStyle.Plain(color = Color.White.copy(alpha = if (dark) 0.34f else 0.48f)),
                    )
                    else -> Highlight(
                        // 柔光改为左上来光的方向性高光：只提亮迎光上沿，不再整圈描边像凹槽。
                        width = 1.05.dp,
                        blurRadius = 0.55.dp,
                        alpha = highlightAlpha * if (dark) 0.90f else 0.82f,
                        style = HighlightStyle.Default(color = Color.White, angle = 45f, falloff = 0.92f),
                    )
                }
            }
        },
        // 凸面层次：卡片始终带很轻的下落阴影；悬浮胶囊保留更明显投影。
        shadow = if (kind == BackdropGlassKind.Surface || kind == BackdropGlassKind.Capsule ||
            kind == BackdropGlassKind.Menu || kind == BackdropGlassKind.Alert ||
            kind == BackdropGlassKind.RegularSurface || kind == BackdropGlassKind.RegularCapsule ||
            (floating && kind == BackdropGlassKind.Tile)) {
            {
                Shadow(
                    radius = if (floating) 18.dp else 12.dp,
                    offset = DpOffset(0.dp, if (floating) 6.dp else 3.dp),
                    color = Color.Black.copy(alpha = if (dark) { if (floating) 0.26f else 0.24f } else { if (floating) 0.10f else 0.075f }),
                )
            }
        } else null,
        // 内阴影保持关闭：只靠 Backdrop 的外沿高光和覆色，避免底部冷色阴影让浅色玻璃显脏。
        innerShadow = null,
        onDrawSurface = {
            drawRect(fill.copy(alpha = tintAlpha))
            // 菜单/弹窗按 FlClash menu/alert：只有 tint 与边缘 uShine/rim，不再叠 Zuto 卡片的上下照明渐变。
            val regularRecipe = kind == BackdropGlassKind.RegularSurface || kind == BackdropGlassKind.RegularCapsule
            if (kind != BackdropGlassKind.Menu && kind != BackdropGlassKind.Alert && !regularRecipe) {
                // 上亮下收的柔和照明，画在玻璃自身、文字之下：上沿有受光，底部略收暗，读作凸起。
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (dark) 0.075f else 0.16f),
                            Color.White.copy(alpha = if (dark) 0.018f else 0.035f),
                            Color.Transparent,
                        ),
                        startY = 0f,
                        endY = size.height.coerceAtLeast(1f),
                    )
                )
                drawRect(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = if (dark) 0.075f else 0.025f),
                        ),
                        startY = size.height * 0.55f,
                        endY = size.height.coerceAtLeast(1f),
                    )
                )
            }
        },
    )
}

/**
 * 程序化高光反射（非环境镜像）。画在覆色之上、内容之下，因此不会洗白文字；调用方已经按圆角
 * 或真实 Goo 轮廓裁剪。左上为暖白主反光，右下为暖金次反光，暗色更克制、浅色更清透。
 */
internal fun DrawScope.drawFlGlassReflection(dark: Boolean, energy: Float, mode: String) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f || energy <= 0.01f) return
    val modeWeight = when (mode) {
        BackdropGlassConfig.REFLECTION_CRYSTAL -> 1f
        BackdropGlassConfig.REFLECTION_SUBTLE -> 0.38f
        else -> 0.78f
    }
    val e = (energy.coerceIn(0f, 1.4f) * modeWeight).coerceIn(0f, 1.4f)
    if (e <= 0.01f) return
    // 小胶囊上高度占比大，减弱柔光箱避免整颗胶囊被涂白；大卡片上保留较宽的反射面。
    val smallSurface = (h / (w * 0.16f)).coerceIn(0.35f, 1f)
    val warmWhite = Color(0xFFFFFCF4)
    val warmGold = Color(0xFFFFD9A6)
    val broad = if (dark) 0.115f else 0.26f
    val streak = if (dark) 0.085f else 0.22f
    val gold = if (dark) 0.045f else 0.10f

    // 1) 左上柔光箱的宽椭圆倒影，略倾斜，像一整片窗光压在玻璃上。
    rotate(degrees = -13f, pivot = Offset(w * 0.23f, h * 0.18f)) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    warmWhite.copy(alpha = broad * e * (0.75f + 0.25f * smallSurface)),
                    warmWhite.copy(alpha = broad * 0.42f * e),
                    Color.Transparent,
                ),
                center = Offset(w * 0.20f, h * 0.14f),
                radius = w * 0.40f,
            ),
            topLeft = Offset(w * 0.025f, -h * 0.12f),
            size = Size(w * 0.44f, h * 0.46f),
        )
        // 2) 更窄更亮的第二道反射条，给玻璃一个清楚的镜面高光焦点。
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    warmWhite.copy(alpha = streak * e),
                    Color.Transparent,
                ),
                start = Offset(w * 0.08f, h * 0.07f),
                end = Offset(w * 0.50f, h * 0.07f),
            ),
            topLeft = Offset(w * 0.16f, h * 0.025f),
            size = Size(w * 0.30f, h * 0.095f),
            cornerRadius = CornerRadius(h * 0.0475f),
        )
    }
    // 3) 右下暖金环境反光：与主反射相对，让表面读成完整凸透镜而不是只有一条亮线。
    if (w > h * 1.25f) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    warmGold.copy(alpha = gold * e),
                    Color.Transparent,
                ),
                center = Offset(w * 0.87f, h * 0.80f),
                radius = w * 0.34f,
            ),
            topLeft = Offset(w * 0.69f, h * 0.56f),
            size = Size(w * 0.36f, h * 0.58f),
        )
    }
}

/**
 * 导航栏移动透镜的**动态反射**：不是固定椭圆，而是随滑动方向/速度/抬起程度变化的镜面反光。
 * - [motion] 0..1：滑动/拖拽速度（底栏用目标与透镜的滞后差）；
 * - [direction] -1..1：向哪边滑，正为右、负为左；
 * - [bounds]：移动主体胶囊当前像素边界，反射固定在其表面内，再被真实 Goo 轮廓裁剪。
 * 行进方向上的反光带被拉长并提前，垂直方向反而收窄；停下时回到中央柔和反光。
 */
internal fun DrawScope.drawFlGlassMovingReflection(
    dark: Boolean,
    energy: Float,
    bounds: Rect,
    motion: Float,
    direction: Float,
) {
    val w = bounds.width
    val h = bounds.height
    if (w <= 1f || h <= 1f || energy <= 0.01f) return
    val m = motion.coerceIn(0f, 1f)
    val d = direction.coerceIn(-1f, 1f)
    val e = energy.coerceIn(0.2f, 1.6f)
    val warmWhite = Color(0xFFFFFCF3)
    val warmGold = Color(0xFFFFDEB2)
    val cx = bounds.left + w * (0.5f + 0.27f * d * m)
    val cy = bounds.top + h * 0.34f
    val tilt = -13f + 17f * d * m
    val broadAlpha = (if (dark) 0.24f else 0.46f) * e
    val streakAlpha = (if (dark) 0.30f else 0.50f) * e
    val goldAlpha = (if (dark) 0.085f else 0.18f) * e
    val stretch = 1f + 0.36f * m

    rotate(degrees = tilt, pivot = Offset(cx, cy)) {
        // 1) 主反光：滑动时顺行进方向拉长并迁移；中心透视随运动抬起。
        val broadW = w * 0.50f * stretch
        val broadH = h * (0.58f - 0.10f * m)
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    warmWhite.copy(alpha = broadAlpha.coerceIn(0f, 0.8f)),
                    warmWhite.copy(alpha = broadAlpha * 0.40f),
                    Color.Transparent,
                ),
                center = Offset(cx + w * 0.07f * d * m, bounds.top + h * 0.24f),
                radius = broadW * 0.64f,
            ),
            topLeft = Offset(cx - broadW / 2f, bounds.top - h * 0.12f),
            size = Size(broadW, broadH),
        )
        // 2) 镜面亮带：细而亮，滑动越快越长，前置量越大；停止时只剩较短的静态柔亮。
        val streakW = w * (0.22f + 0.24f * m)
        val streakH = h * (0.105f - 0.020f * m)
        val streakX = cx + w * 0.13f * d * m
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    warmWhite.copy(alpha = streakAlpha.coerceIn(0f, 0.86f)),
                    Color.Transparent,
                ),
                start = Offset(streakX - streakW / 2f, cy),
                end = Offset(streakX + streakW / 2f, cy),
            ),
            topLeft = Offset(streakX - streakW / 2f, bounds.top + h * (0.145f - 0.03f * m)),
            size = Size(streakW, streakH),
            cornerRadius = CornerRadius(streakH / 2f, streakH / 2f),
        )
        // 3) 更细的第二道反射，随抬起从主反光边缘扫出，形成扫过玻璃的移动亮点。
        if (m > 0.025f) {
            val glintW = w * (0.10f + 0.16f * m)
            val glintX = cx + w * (0.17f + 0.08f * m) * d
            drawRoundRect(
                color = warmWhite.copy(alpha = ((0.20f * m + 0.08f) * e.coerceAtMost(1.2f)).coerceIn(0f, 0.58f)),
                topLeft = Offset(glintX - glintW / 2f, bounds.top + h * (0.30f - 0.04f * m)),
                size = Size(glintW, h * 0.050f),
                cornerRadius = CornerRadius(h * 0.025f, h * 0.025f),
            )
        }
    }
    // 4) 反面暖金反射：始终位于与行进方向相反的一端，滑动越快越明显，表现环境暖光在背面的倒影。
    val backX = bounds.left + w * (0.5f - 0.25f * d * m)
    if (w > h * 1.15f) {
        drawOval(
            brush = Brush.radialGradient(
                colors = listOf(
                    warmGold.copy(alpha = (goldAlpha * (0.72f + 0.55f * m)).coerceIn(0f, 0.34f)),
                    Color.Transparent,
                ),
                center = Offset(backX, bounds.top + h * 0.80f),
                radius = w * 0.28f,
            ),
            topLeft = Offset(backX - w * 0.18f, bounds.top + h * 0.48f),
            size = Size(w * 0.36f, h * 0.64f),
        )
    }
}
