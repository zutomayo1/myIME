/* Zuto 设置中心的青音液态玻璃宿主轻量材质（观感参考 Qyin Liquid Glass 2.0 晶莹 + 常驻，MIT）。
 *
 * 搜索胶囊、卡片、列表行与图标砖的圆角并不都是胶囊，面积也远大于按钮；
 * 青音 GlassLens 的折射路径只按圆角 = min(宽, 高) / 2 的圆角矩形绘制，大面积逐帧采样代价也高。
 * 按青音规范，这些地方采用宿主轻量玻璃：半透明底色 + 方向性高光 + 斜向反光 + 亮边描边，
 * 背景按页面纯色近似，不读取真实滚动内容，也不跑折射 shader。
 * 反光类型、透明度、磨砂、厚度与折射跟随「液态玻璃效果」设置实时变化。 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.QyinGlassConfig

/** 玻璃在设置中心里的四种载体：卡片、胶囊搜索框、图标砖、列表行。 */
internal enum class QyinGlassKind { Surface, Capsule, Tile, Row }

private class QyinGlassLook(
    /** 半透明底色覆盖度：越低越通透，页面底色透出得越多。 */
    val fillAlpha: Float,
    /** 顶部受光。 */
    val topLight: Float,
    /** 底部冷色厚度阴影。 */
    val bottomTint: Float,
    /** 左右方向的环境受光/冷色边。 */
    val sideLight: Float,
    val sideTint: Float,
    /** 斜向晶莹反光带。 */
    val band: Float,
    /** 左上角高光团。 */
    val bloom: Float,
    /** 外圈亮边强度。 */
    val rim: Float,
    /** 内圈折射细线强度。 */
    val innerRim: Float,
    /** 高磨砂时的乳白雾面覆盖。 */
    val frostHaze: Float,
)

private fun baseQyinGlassLook(kind: QyinGlassKind, dark: Boolean): QyinGlassLook = when (kind) {
    QyinGlassKind.Surface -> if (dark) QyinGlassLook(
        fillAlpha = 0.60f, topLight = 0.09f, bottomTint = 0.10f,
        sideLight = 0.05f, sideTint = 0.08f, band = 0.18f, bloom = 0.08f, rim = 0.50f, innerRim = 0.14f,
        frostHaze = 0f,
    ) else QyinGlassLook(
        fillAlpha = 0.68f, topLight = 0.24f, bottomTint = 0.09f,
        sideLight = 0.14f, sideTint = 0.09f, band = 0.50f, bloom = 0.24f, rim = 1.00f, innerRim = 0.50f,
        frostHaze = 0f,
    )
    QyinGlassKind.Capsule -> if (dark) QyinGlassLook(
        fillAlpha = 0.56f, topLight = 0.11f, bottomTint = 0.10f,
        sideLight = 0.07f, sideTint = 0.08f, band = 0.24f, bloom = 0.10f, rim = 0.56f, innerRim = 0.16f,
        frostHaze = 0f,
    ) else QyinGlassLook(
        fillAlpha = 0.62f, topLight = 0.30f, bottomTint = 0.10f,
        sideLight = 0.20f, sideTint = 0.10f, band = 0.62f, bloom = 0.28f, rim = 1.00f, innerRim = 0.55f,
        frostHaze = 0f,
    )
    QyinGlassKind.Tile -> if (dark) QyinGlassLook(
        fillAlpha = 0.70f, topLight = 0.12f, bottomTint = 0.10f,
        sideLight = 0.07f, sideTint = 0.08f, band = 0.30f, bloom = 0.12f, rim = 0.60f, innerRim = 0.18f,
        frostHaze = 0f,
    ) else QyinGlassLook(
        fillAlpha = 0.76f, topLight = 0.34f, bottomTint = 0.10f,
        sideLight = 0.20f, sideTint = 0.10f, band = 0.72f, bloom = 0.34f, rim = 1.00f, innerRim = 0.60f,
        frostHaze = 0f,
    )
    QyinGlassKind.Row -> if (dark) QyinGlassLook(
        fillAlpha = 0.59f, topLight = 0.08f, bottomTint = 0.09f,
        sideLight = 0.05f, sideTint = 0.08f, band = 0f, bloom = 0.06f, rim = 0.46f, innerRim = 0.12f,
        frostHaze = 0f,
    ) else QyinGlassLook(
        fillAlpha = 0.68f, topLight = 0.26f, bottomTint = 0.08f,
        sideLight = 0.13f, sideTint = 0.09f, band = 0f, bloom = 0.18f, rim = 0.95f, innerRim = 0.45f,
        frostHaze = 0f,
    )
}

private fun qyinGlassLook(
    kind: QyinGlassKind,
    dark: Boolean,
    config: QyinGlassConfig,
    intensity: Float = 1f,
): QyinGlassLook {
    val base = baseQyinGlassLook(kind, dark)
    val reflectionGain = when (config.reflection) {
        QyinGlassConfig.REFLECTION_SOFT -> 0.62f
        QyinGlassConfig.REFLECTION_SUBTLE -> 0.34f
        else -> 1f
    }
    val thickness = config.thickness
    val refraction = config.refraction
    val frost = config.frost
    // 磨砂越高：反光带更散、高光团更软，再叠一层很淡的乳白雾面。
    val bandSoften = 1f / (0.78f + 0.22f * frost)
    val haze = ((frost - 0.55f) * 0.16f).coerceIn(0f, 0.18f) * (if (dark) 0.55f else 1f)
    // 强度只压反光与亮边，不压玻璃底色：素雅仍是玻璃，只是不张扬。
    val i = intensity.coerceIn(0f, 1f)
    val soft = 0.45f + 0.55f * i
    return QyinGlassLook(
        fillAlpha = (base.fillAlpha * config.opacity).coerceIn(0.10f, 0.96f),
        topLight = base.topLight * reflectionGain * i,
        bottomTint = base.bottomTint * (0.70f + 0.30f * thickness) * soft,
        sideLight = base.sideLight * reflectionGain * i,
        sideTint = base.sideTint * (0.70f + 0.30f * thickness) * soft,
        band = base.band * reflectionGain * refraction * bandSoften * i,
        bloom = base.bloom * reflectionGain * (0.55f + 0.45f * refraction) * (0.75f + 0.25f * frost) * i,
        rim = base.rim * reflectionGain * i,
        innerRim = base.innerRim * reflectionGain * (0.65f + 0.35f * refraction) * (0.70f + 0.30f * thickness) * i,
        frostHaze = haze * i,
    )
}

/**
 * 青音轻量水晶玻璃：画在内容下面，内容本身照常布局、滚动、输入和响应点击。
 * 调用方在它后面接 `.clip(形状)` 裁切内容，别在它前面裁，否则外圈亮边会被切掉一半。
 * 参数取自 [LocalQyinGlassConfigState]，在「液态玻璃效果」页调整后立即重绘。
 *
 * @param fill 玻璃的基底色（卡片白、搜索框浅灰、图标砖淡紫等），只调透明度不改色相。
 * @param dark 当前深色主题：深色下压低白色高光、保留边缘微光。
 * @param kind 载体类型，决定通透度与高光强度。
 * @param topEdge / bottomEdge 列表行连成一张卡片时，只在组首画上边、组尾画下边，避免行间接缝出现横线。
 */
@Composable
internal fun Modifier.qyinGlass(
    fill: Color,
    dark: Boolean,
    kind: QyinGlassKind,
    corner: Dp = 20.dp,
    topStart: Dp = corner,
    topEnd: Dp = corner,
    bottomStart: Dp = corner,
    bottomEnd: Dp = corner,
    topEdge: Boolean = true,
    bottomEdge: Boolean = true,
    configOverride: State<QyinGlassConfig>? = null,
): Modifier {
    val configState = configOverride ?: LocalQyinGlassConfigState.current
    val intensity = com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens.current.glassIntensity
    return qyinGlassWithConfig(
        fill, dark, kind, configState, corner, topStart, topEnd, bottomStart, bottomEnd, topEdge, bottomEdge, intensity,
    )
}

/** 绘制期缓存：几何与路径仅在尺寸/厚度变化时重建，渐变画刷仅在对应外观参数变化时重建。 */
private class QyinGlassRender(
    private val kind: QyinGlassKind,
    private val dark: Boolean,
    private val fill: Color,
    private val width: Float,
    private val height: Float,
    private val maxCorner: Float,
    private val ts: Float,
    private val te: Float,
    private val bs: Float,
    private val be: Float,
    private val dpInnerStroke: Float,
    private val dpRimWidth: Float,
    private val dpInnerInset: Float,
    private val intensity: Float,
) {
    private var look: QyinGlassLook? = null
    private var geometryThickness = Float.NaN
    private var geometryFrost = Float.NaN
    private var outerPath: Path? = null
    private var innerPath: Path? = null
    var innerStroke: Float = 0f; private set
    var rimWidth: Float = 0f; private set
    var baseFill: Color = Color.Transparent; private set
    var hazeColor: Color = Color.Transparent; private set
    var innerColor: Color = Color.Transparent; private set
    var band: Float = 0f; private set
    var bloom: Float = 0f; private set
    var rim: Float = 0f; private set
    var sideBrush: Brush? = null; private set
    var topBrush: Brush? = null; private set
    var bottomBrush: Brush? = null; private set
    var bandBrush: Brush? = null; private set
    var bloomBrush: Brush? = null; private set
    var rimBrush: Brush? = null; private set
    val outer: Path get() = outerPath!!
    val inner: Path? get() = innerPath

    private fun buildGeometry(thickness: Float) {
        geometryThickness = thickness
        innerStroke = dpInnerStroke * (0.75f + 0.25f * thickness)
        rimWidth = dpRimWidth * (0.62f + 0.38f * thickness)
        val innerInset = dpInnerInset * (0.78f + 0.22f * thickness)
        outerPath = Path().apply {
            addRoundRect(
                RoundRect(
                    left = 0f, top = 0f, right = width, bottom = height,
                    topLeftCornerRadius = CornerRadius(ts, ts),
                    topRightCornerRadius = CornerRadius(te, te),
                    bottomRightCornerRadius = CornerRadius(be, be),
                    bottomLeftCornerRadius = CornerRadius(bs, bs),
                )
            )
        }
        innerPath = if (width > innerInset * 2f && height > innerInset * 2f) {
            val innerMax = (maxCorner - innerInset).coerceAtLeast(0f)
            fun r(v: Float) = CornerRadius((v - innerInset).coerceIn(0f, innerMax), (v - innerInset).coerceIn(0f, innerMax))
            Path().apply {
                addRoundRect(
                    RoundRect(
                        left = innerInset, top = innerInset,
                        right = width - innerInset, bottom = height - innerInset,
                        topLeftCornerRadius = r(ts),
                        topRightCornerRadius = r(te),
                        bottomRightCornerRadius = r(be),
                        bottomLeftCornerRadius = r(bs),
                    )
                )
            }
        } else null
    }

    fun prepare(config: QyinGlassConfig) {
        if (geometryThickness != config.thickness) buildGeometry(config.thickness)
        val next = qyinGlassLook(kind, dark, config, intensity)
        baseFill = fill.copy(alpha = next.fillAlpha)
        hazeColor = Color(0xFFF4F8FF).copy(alpha = next.frostHaze)
        innerColor = Color.White.copy(alpha = next.innerRim)
        band = next.band
        bloom = next.bloom
        rim = next.rim
        val prev = look
        if (prev == null || prev.sideLight != next.sideLight || prev.sideTint != next.sideTint) {
            sideBrush = Brush.horizontalGradient(
                0f to Color.White.copy(alpha = next.sideLight),
                0.55f to Color.Transparent,
                1f to Color(0xFF9BC0F0).copy(alpha = next.sideTint),
            )
        }
        if (prev == null || prev.topLight != next.topLight) {
            topBrush = Brush.verticalGradient(
                0f to Color.White.copy(alpha = next.topLight),
                0.52f to Color.Transparent,
            )
        }
        if (prev == null || prev.bottomTint != next.bottomTint) {
            bottomBrush = Brush.verticalGradient(
                0.62f to Color.Transparent,
                1f to Color(0xFF6E93C8).copy(alpha = next.bottomTint),
            )
        }
        if (prev == null || prev.band != next.band) {
            bandBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = next.band * 0.85f),
                    0.16f to Color.White.copy(alpha = next.band * 0.26f),
                    0.40f to Color.Transparent,
                    0.62f to Color(0xFFE8F6FF).copy(alpha = next.band * 0.40f),
                    0.78f to Color.Transparent,
                    1.00f to Color.White.copy(alpha = next.band * 0.16f),
                ),
                start = Offset.Zero,
                end = Offset(width, height),
            )
        }
        if (prev == null || prev.bloom != next.bloom || geometryFrost != config.frost) {
            geometryFrost = config.frost
            bloomBrush = Brush.radialGradient(
                colors = listOf(Color.White.copy(alpha = next.bloom), Color.Transparent),
                center = Offset(width * 0.20f, height * 0.06f),
                radius = maxOf(width * 0.72f, height * 1.15f) * (0.85f + 0.15f * config.frost),
            )
        }
        if (prev == null || prev.rim != next.rim) {
            rimBrush = Brush.linearGradient(
                colorStops = arrayOf(
                    0.00f to Color.White.copy(alpha = next.rim),
                    0.27f to Color(0xFFE8F6FF).copy(alpha = next.rim * 0.55f),
                    0.50f to Color(0xFF7393AC).copy(alpha = next.rim * 0.20f),
                    0.78f to Color(0xFFB2CCED).copy(alpha = next.rim * 0.62f),
                    1.00f to Color.White.copy(alpha = next.rim * 0.92f),
                ),
                start = Offset.Zero,
                end = Offset(width, height),
            )
        }
        look = next
    }
}

private fun Modifier.qyinGlassWithConfig(
    fill: Color,
    dark: Boolean,
    kind: QyinGlassKind,
    configState: State<QyinGlassConfig>,
    corner: Dp,
    topStart: Dp,
    topEnd: Dp,
    bottomStart: Dp,
    bottomEnd: Dp,
    topEdge: Boolean,
    bottomEdge: Boolean,
    intensity: Float,
): Modifier = drawWithCache {
    val maxCorner = minOf(size.width, size.height) / 2f
    val ts = topStart.toPx().coerceIn(0f, maxCorner)
    val te = topEnd.toPx().coerceIn(0f, maxCorner)
    val bs = bottomStart.toPx().coerceIn(0f, maxCorner)
    val be = bottomEnd.toPx().coerceIn(0f, maxCorner)
    val render = QyinGlassRender(
        kind = kind,
        dark = dark,
        fill = fill,
        width = size.width,
        height = size.height,
        maxCorner = maxCorner,
        ts = ts,
        te = te,
        bs = bs,
        be = be,
        dpInnerStroke = 0.9.dp.toPx(),
        dpRimWidth = 1.15.dp.toPx(),
        dpInnerInset = 1.5.dp.toPx(),
        intensity = intensity,
    )

    onDrawBehind {
        // 在绘制阶段读取配置：拖动滑条只触发重绘，不触发设置项重组。
        val config = configState.value
        render.prepare(config)
        val path = render.outer
        drawPath(path, render.baseFill)
        render.sideBrush?.let { drawPath(path, it) }
        if (topEdge) render.topBrush?.let { drawPath(path, it) }
        if (bottomEdge) render.bottomBrush?.let { drawPath(path, it) }
        if (render.band > 0f) render.bandBrush?.let { drawPath(path, it) }
        if (topEdge && render.bloom > 0f) render.bloomBrush?.let { drawPath(path, it) }
        if (render.hazeColor.alpha > 0f) drawPath(path, render.hazeColor)
        val innerPath = render.inner
        if (innerPath != null && render.innerColor.alpha > 0f) {
            drawPath(innerPath, render.innerColor, style = Stroke(width = render.innerStroke))
        }
        val rimBrush = render.rimBrush
        if (rimBrush != null) {
            if (topEdge && bottomEdge) {
                drawPath(path, rimBrush, style = Stroke(width = render.rimWidth))
            } else {
                val cut = render.rimWidth * 0.55f
                clipRect(
                    left = 0f,
                    top = if (topEdge) 0f else cut,
                    right = size.width,
                    bottom = if (bottomEdge) size.height else size.height - cut,
                ) {
                    drawPath(path, rimBrush, style = Stroke(width = render.rimWidth))
                }
            }
        }
    }
}
