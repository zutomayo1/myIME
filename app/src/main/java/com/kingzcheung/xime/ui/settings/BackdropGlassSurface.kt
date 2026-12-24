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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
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
internal enum class BackdropGlassKind { Surface, Capsule, Tile, Row }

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
    val allowLens = kind == BackdropGlassKind.Capsule || kind == BackdropGlassKind.Tile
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
        },
    )
}
