/*
 * FlClash/prism_ui 菜单与弹窗的边缘 "uShine" 受光（shader 与 Compose 降级各一份）。
 *
 * 参考：
 *  - prism_ui/lib/liquid_glass.dart `LiquidGlassRim.menu / alert`、`_shineAround`、`_shineBands`；
 *  - prism_ui/shaders/liquid_glass.frag `shineAround / shineAcross` 与 main 末尾的 uShine 注入。
 *
 * 与 FlClash 一致，它是往玻璃上"加光"（BlendMode.Plus / 预乘颜色相加），不是盖一层白色；
 * 光在八个方向上按 turn（离开竖直中线的角度）从竖边的亮度衰减到左右两端为零，
 * 向内再按九条不同宽度的带逐渐变暗。现有 Backdrop 玻璃先完成自身 tint/blur/highlight，
 * 本修饰器在最外层读取已合成的圆角窗口，只在边缘加这一份 uShine，不碰中心文字。
 */
package com.kingzcheung.xime.ui.settings

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.min
import com.google.android.material.color.utilities.Hct

/** FlClash `LiquidGlassRim`：前三个值控制暗线，[shine] 是受光强度。 */
internal data class FlClashRim(
    val side: Float,
    val corner: Float,
    val flat: Float,
    val shine: Float,
) {
    fun scaled(amount: Float): FlClashRim {
        val t = amount.coerceIn(0f, 1f)
        return FlClashRim(side * t, corner * t, flat * t, shine * t)
    }

    companion object {
        fun menu(dark: Boolean): FlClashRim = if (dark) {
            FlClashRim(side = 0.27f, corner = 0.10f, flat = 0.02f, shine = 0.22f)
        } else {
            FlClashRim(side = 0.25f, corner = 0.15f, flat = 0.09f, shine = 0.16f)
        }

        fun alert(dark: Boolean): FlClashRim = if (dark) {
            FlClashRim(side = 0.75f, corner = 0.10f, flat = 0.03f, shine = 0.22f)
        } else {
            FlClashRim(side = 0.35f, corner = 0.22f, flat = 0.12f, shine = 0.16f)
        }
    }
}

/** 离开竖直中线、朝左右横轴走时的六个取样：沿圆角边/下移多少倍圆角，以及相对亮度。 */
private val SHINE_AROUND = arrayOf(
    floatArrayOf(1.53f, 0.0f, 0.68f),
    floatArrayOf(1.0f, 0.0f, 0.48f),
    floatArrayOf(0.3f, 0.3f, 0.38f),
    floatArrayOf(0.0f, 1.0f, 0.17f),
    floatArrayOf(0.0f, 1.5f, 0.07f),
    floatArrayOf(0.0f, 2.0f, 0.03f),
)

/** 从边沿向内的九条受光带：起始深度/宽度均直接以 dp 计；参考 `_shineBands`。 */
private val SHINE_BANDS = arrayOf(
    floatArrayOf(0f, 1f / 3f, 1.0f),
    floatArrayOf(1f / 3f, 1f / 3f, 0.70f),
    floatArrayOf(2f / 3f, 1f / 3f, 0.47f),
    floatArrayOf(1f, 2f / 3f, 0.18f),
    floatArrayOf(5f / 3f, 2f / 3f, 0.12f),
    floatArrayOf(7f / 3f, 2f / 3f, 0.085f),
    floatArrayOf(3f, 2f / 3f, 0.065f),
    floatArrayOf(11f / 3f, 2f / 3f, 0.045f),
    floatArrayOf(13f / 3f, 2f / 3f, 0.035f),
)

/** FlClash `_darkGlassTint`：surfaceContainer 的 HCT tone + 7；浅色用 surfaceBright。 */
@Composable
internal fun rememberFlClashMenuTint(dark: Boolean): Color {
    val colors = MaterialTheme.colorScheme
    return remember(colors.surfaceContainer, colors.surfaceBright, dark) {
        if (dark) {
            val card = Hct.fromInt(colors.surfaceContainer.toArgb())
            Color(Hct.from(card.hue, card.chroma, (card.tone + 7.0).coerceAtMost(100.0)).toInt())
        } else {
            colors.surfaceBright
        }
    }
}

/** FlClash regular：dark 同样取 _darkGlassTint(tone+7)，light 固定近白 #FDFDFD；alpha 由材质配方乘。 */
@Composable
internal fun rememberFlClashRegularTint(dark: Boolean): Color {
    return if (dark) rememberFlClashMenuTint(true) else remember { Color(0xFFFDFDFD) }
}

/**
 * 在已经画好的圆角玻璃外侧追加 FlClash uShine。
 *
 * 必须在玻璃链的最外层调用（在 `drawWithContent.clipPath` 与 `backdropGlass` 之前），
 * 才能读取到最终合成好的边缘与文字。`reveal` 用于菜单液滴长成/弹窗入场时与原动画同步：
 * 0 时完全关闭，1 为满强度；它同时缩放暗线与受光。
 */
@Composable
internal fun Modifier.flClashRimShine(
    rim: FlClashRim,
    corner: Dp,
    reveal: Float = 1f,
): Modifier {
    val amount = if (reveal.isFinite()) reveal.coerceIn(0f, 1f) else 0f
    if (amount <= 0.001f || rim.shine <= 0.0001f) return this
    val effective = rim.scaled(amount)
    val density = LocalDensity.current
    val radiusPx = with(density) { corner.toPx() }
    val densityNow = density.density
    val layer = rememberGraphicsLayer()
    val host = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            FlRimShineShaderHost().takeIf { it.available }
        } else {
            null
        }
    }
    return drawWithContent {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f || host == null) {
            drawContent()
            drawFallbackRimShine(w, h, radiusPx, densityNow, effective)
            drawRimHairline(w, h, radiusPx, densityNow, effective)
            return@drawWithContent
        }
        val drawn = host.draw(
            scope = this,
            layer = layer,
            width = w,
            height = h,
            radiusPx = radiusPx,
            density = densityNow,
            rim = effective,
            drawContent = { this@drawWithContent.drawContent() },
        )
        if (!drawn) {
            drawContent()
            drawFallbackRimShine(w, h, radiusPx, densityNow, effective)
        }
        drawRimHairline(w, h, radiusPx, densityNow, effective)
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FlRimShineShaderHost {
    private val shader: RuntimeShader? = try {
        RuntimeShader(FL_RIM_SHINE_AGSL)
    } catch (t: Throwable) {
        Log.w("ZutoRimShine", "AGSL rim shine unavailable, using Compose sweep fallback", t)
        null
    }
    val available: Boolean get() = shader != null

    fun draw(
        scope: DrawScope,
        layer: GraphicsLayer,
        width: Float,
        height: Float,
        radiusPx: Float,
        density: Float,
        rim: FlClashRim,
        drawContent: DrawScope.() -> Unit,
    ): Boolean {
        val shader = shader ?: return false
        return try {
            val radius = min(radiusPx, min(width, height) * 0.5f)
            val turns = turnsFor(width, height, radius)
            val turns0 = floatArrayOf(turns[0].first, turns[1].first, turns[2].first, turns[3].first)
            val turns1 = floatArrayOf(turns[4].first, turns[5].first, turns[6].first, turns[7].first)
            val lits = FloatArray(8) { rim.shine * turns[it].second }
            val lit0 = floatArrayOf(lits[0], lits[1], lits[2], lits[3])
            val lit1 = floatArrayOf(lits[4], lits[5], lits[6], lits[7])
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("cornerRadius", radius)
            shader.setFloatUniform("dp", density)
            shader.setFloatUniform("turns0", turns0[0], turns0[1], turns0[2], turns0[3])
            shader.setFloatUniform("turns1", turns1[0], turns1[1], turns1[2], turns1[3])
            shader.setFloatUniform("lit0", lit0[0], lit0[1], lit0[2], lit0[3])
            shader.setFloatUniform("lit1", lit1[0], lit1[1], lit1[2], lit1[3])
            layer.record(
                Density(density),
                LayoutDirection.Ltr,
                IntSize(width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1)),
            ) {
                drawContent()
            }
            val effect = RenderEffect.createRuntimeShaderEffect(shader, "content")
            layer.renderEffect = effect.asComposeRenderEffect()
            with(scope) { drawLayer(layer) }
            true
        } catch (t: Throwable) {
            Log.w("ZutoRimShine", "AGSL rim shine draw failed, using Compose sweep fallback", t)
            layer.renderEffect = null
            false
        }
    }

    /**
     * LiquidGlassRim._turns：先由圆角半径算沿圆角走一单位/下移多少时
     * 对应的 atan2(x,y)，得到六个角度；首尾是竖边最亮与横边全暗。
     */
    private fun turnsFor(width: Float, height: Float, radius: Float): Array<Pair<Float, Float>> {
        val halfW = width * 0.5f
        val halfH = height * 0.5f
        val out = Array<Pair<Float, Float>>(8) { 0f to 0f }
        out[0] = 0f to 1f
        var previous = 0f
        for (i in SHINE_AROUND.indices) {
            val along = SHINE_AROUND[i][0]
            val down = SHINE_AROUND[i][1]
            val lit = SHINE_AROUND[i][2]
            val x = halfW - min(along * radius, halfW)
            val y = halfH - min(down * radius, halfH)
            val turn = atan2(x, y)
            previous = maxOf(previous, turn)
            out[i + 1] = previous to lit
        }
        out[7] = (PI.toFloat() * 0.5f) to 0f
        return out
    }
}

/**
 * AGSL：`content` 是先画好的聚合玻璃纹理（预乘 alpha）。
 * `edge` 为像素到圆角矩形内侧的距离；只处理深度 5dp 内的边带，
 * 中心区域直接原样返回，因此不会像覆盖整块的滤光片那样影响文字对比度。
 */
private const val FL_RIM_SHINE_AGSL = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
uniform float dp;
uniform float4 turns0;
uniform float4 turns1;
uniform float4 lit0;
uniform float4 lit1;

float shineBand(float fromDepth, float toDepth, float share, float a, float b) {
    return max(min(b, toDepth) - max(a, fromDepth), 0.0) * share;
}

// LiquidGlassRim._shineBands / shineAcross：九条以 dp 计的弧形受光带。
float shineAcross(float a, float b) {
    float sum = 0.0;
    sum += shineBand(0.0, 0.33333334, 1.0, a, b);
    sum += shineBand(0.33333334, 0.6666667, 0.7, a, b);
    sum += shineBand(0.6666667, 1.0, 0.47, a, b);
    sum += shineBand(1.0, 1.6666666, 0.18, a, b);
    sum += shineBand(1.6666666, 2.3333333, 0.12, a, b);
    sum += shineBand(2.3333333, 3.0, 0.085, a, b);
    sum += shineBand(3.0, 3.6666667, 0.065, a, b);
    sum += shineBand(3.6666667, 4.3333335, 0.045, a, b);
    sum += shineBand(4.3333335, 5.0, 0.035, a, b);
    return sum / max(b - a, 0.0001);
}

float shineAround(float turn) {
    float4 startTurns = turns0;
    float4 lastTurns = turns1;
    float4 startLit = lit0;
    float4 lastLit = lit1;
    float4 firstEnds = float4(startTurns.yzw, lastTurns.x);
    float3 lastEnds = lastTurns.yzw;
    float4 firstRise = float4(startLit.yzw, lastLit.x) - startLit;
    float3 lastRise = lastLit.yzw - lastLit.xyz;
    return startLit.x
        + dot(firstRise, clamp((turn - startTurns) / max(firstEnds - startTurns, 1e-5), 0.0, 1.0))
        + dot(lastRise, clamp((turn - lastTurns.xyz) / max(lastEnds - lastTurns.xyz, 1e-5), 0.0, 1.0));
}

half4 main(float2 coord) {
    half4 base = content.eval(coord);
    if (base.a <= 0.0005 || dp <= 0.0001) return base;
    float2 halfSize = size * 0.5;
    float2 centered = coord - halfSize;
    float r = min(cornerRadius, min(halfSize.x, halfSize.y));
    float2 q = abs(centered) - (halfSize - float2(r));
    float sd = length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - r;
    if (sd > 0.0) return base;
    float edgeDp = -sd / dp;
    float pixelDp = 0.5 / dp;
    if (edgeDp >= 5.0 + pixelDp) return base;
    float turn = atan(abs(centered.x), abs(centered.y));
    float lit = shineAround(turn) * shineAcross(max(edgeDp - pixelDp, 0.0), edgeDp + pixelDp);
    float3 rgb = base.rgb + float3(lit) * float(base.a);
    return half4(half3(min(rgb, float3(float(base.a)))), base.a);
}
"""

/**
 * API <33 / Shader 失败：不读纹理，按同一组角度与九条深度带在圆角路径上叠
 * 白色扫光（BlendMode.Plus）。路径为普通圆角，是 Flutter 超椭圆轮廓的可移植近似。
 */
private fun DrawScope.drawFallbackRimShine(
    width: Float,
    height: Float,
    radiusPx: Float,
    density: Float,
    rim: FlClashRim,
) {
    if (width <= 2f || height <= 2f || rim.shine <= 0.0001f) return
    val r = min(radiusPx, min(width, height) * 0.5f)
    val halfW = width * 0.5f
    val halfH = height * 0.5f
    val turns = ArrayList<Pair<Float, Float>>(8).apply {
        add(0f to 1f)
        var previous = 0f
        for (spec in SHINE_AROUND) {
            val turn = atan2(
                halfW - min(spec[0] * r, halfW),
                halfH - min(spec[1] * r, halfH),
            )
            previous = maxOf(previous, turn)
            add(previous to spec[2])
        }
        add((PI.toFloat() * 0.5f) to 0f)
    }
    val full = (PI * 2.0).toFloat()
    val stops = ArrayList<Pair<Float, Float>>(26).apply {
        for ((turn, lit) in turns.asReversed()) add(((PI * 0.5f - turn) / full).toFloat() to lit)
        for ((turn, lit) in turns.drop(1)) add(((PI * 0.5f + turn) / full).toFloat() to lit)
        for ((turn, lit) in turns.asReversed().drop(1)) add(((PI * 1.5f - turn) / full).toFloat() to lit)
        for ((turn, lit) in turns.drop(1)) add(((PI * 1.5f + turn) / full).toFloat() to lit)
    }
    val center = Offset(halfW, halfH)
    fun rounded(inset: Float): Path {
        val rr = (r - inset).coerceAtLeast(0f)
        return Path().apply {
            addRoundRect(
                RoundRect(
                    Rect(inset, inset, width - inset, height - inset),
                    CornerRadius(rr),
                )
            )
        }
    }
    for (band in SHINE_BANDS) {
        val depth = band[0] * density
        val thickness = band[1] * density
        val alpha = rim.shine * band[2]
        if (depth + thickness >= halfW || depth + thickness >= halfH) continue
        val ring = Path().apply {
            op(rounded(depth), rounded(depth + thickness), PathOperation.Difference)
        }
        val brush = Brush.sweepGradient(
            *stops.map { (stop, lit) ->
                stop.coerceIn(0f, 1f) to Color.White.copy(alpha = (alpha * lit).coerceIn(0f, 1f))
            }.toTypedArray(),
            center = center,
        )
        clipPath(ring) {
            drawRect(brush = brush, blendMode = androidx.compose.ui.graphics.BlendMode.Plus)
        }
    }
}

/**
 * LiquidGlassRim.paintLine：沿玻璃外轮廓的 0.67dp 暗线。
 * FlClash 把线画在玻璃外侧；Compose 的窗口层会在边界裁切，这里把线居中压到边界内半像素，
 * 颜色按侧边 side → 圆角 corner → 平边 flat 的六点线性渐变。暗色弹窗两侧更重，浅色更轻。
 */
private fun DrawScope.drawRimHairline(
    width: Float,
    height: Float,
    radiusPx: Float,
    density: Float,
    rim: FlClashRim,
) {
    if (rim.side <= 0.0001f && rim.corner <= 0.0001f && rim.flat <= 0.0001f) return
    val stroke = 0.67f * density
    val half = stroke * 0.5f
    val r = min(radiusPx, min(width, height) * 0.5f)
    val across = (r / width.coerceAtLeast(1f)).coerceAtMost(0.4f)
    val dark = { alpha: Float -> Color.Black.copy(alpha = alpha.coerceIn(0f, 1f)) }
    val brush = Brush.linearGradient(
        *arrayOf(
            0f to dark(rim.side),
            (across * 0.25f).coerceIn(0f, 1f) to dark(rim.corner),
            across.coerceIn(0f, 1f) to dark(rim.flat),
            (1f - across).coerceIn(0f, 1f) to dark(rim.flat),
            (1f - across * 0.25f).coerceIn(0f, 1f) to dark(rim.corner),
            1f to dark(rim.side),
        ),
        start = Offset(0f, 0f),
        end = Offset(width, 0f),
    )
    drawRoundRect(
        brush = brush,
        topLeft = Offset(half, half),
        size = androidx.compose.ui.geometry.Size(
            (width - stroke).coerceAtLeast(0f),
            (height - stroke).coerceAtLeast(0f),
        ),
        cornerRadius = CornerRadius((r - half).coerceAtLeast(0f)),
        style = androidx.compose.ui.graphics.drawscope.Stroke(width = stroke),
    )
}
