/*
 * FlClash/prism_ui `LiquidGlassStyle.regular` 的 rim 受光（设置首页 regular 表面第一步）。
 *
 * 参考 lib/liquid_glass.dart `LiquidGlassStyle.regular` 与 shaders/liquid_glass.frag：
 *   rim .28, rimWidth 1.2dp, rimTail .17, rimFocus 1, rimAdded .38, kLine .67dp, kRimTail 4.5dp。
 * 与原 Backdrop 的静态高光不同，这里读取已合成的整块玻璃，沿圆角矩形法线只在上/下弧边加光：
 *   facing = mix(normal.y², .5*normal.y²*|normal.y|*(1+normal.y^16), rimFocus)
 *   band   = clamp(1 - max(inset-kLine, 0)/rimWidth, 0, 1)
 *   tail   = clamp(1 - max(inset-kLine, 0)/4.5dp, 0, 1)
 *   shine  = min(rim * facing * mix(band, tail, .17), 1)
 *   glass += (coverage - (1-rimAdded)*glass) * shine
 * 只加在玻璃本该受天光的上沿与下沿；左右端 facing→0，保持原 Backdrop 材质/透镜/内容不变。
 */
package com.kingzcheung.xime.ui.settings

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.min

private const val REGULAR_RIM_STRENGTH = 0.28f
private const val REGULAR_RIM_WIDTH_DP = 1.2f
private const val REGULAR_RIM_TAIL = 0.17f
private const val REGULAR_RIM_FOCUS = 1f
private const val REGULAR_RIM_ADDED = 0.38f

/**
 * 给 regular 玻璃（首页分组卡片、搜索胶囊）追加 FlClash rim 受光。
 * 必须包在 `backdropGlass` 外层；`enabled=false` 直接返回原 Modifier，不注册纹理层。
 */
@Composable
internal fun Modifier.flClashRegularRim(
    corner: Dp,
    dark: Boolean,
    enabled: Boolean = true,
): Modifier {
    if (!enabled) return this
    val density = LocalDensity.current
    val radiusPx = with(density) { corner.toPx() }
    val densityNow = density.density
    val layer = rememberGraphicsLayer()
    val host = remember(dark) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            RegularRimHost().takeIf { it.available }
        } else {
            null
        }
    }
    return drawWithContent {
        val w = size.width
        val h = size.height
        if (w <= 2f || h <= 2f || host == null) {
            drawContent()
            drawRegularRimFallback(w, h, radiusPx, densityNow, dark)
            return@drawWithContent
        }
        val ok = host.draw(
            scope = this,
            layer = layer,
            width = w,
            height = h,
            radiusPx = radiusPx,
            density = densityNow,
            content = { this@drawWithContent.drawContent() },
        )
        if (!ok) {
            drawContent()
            drawRegularRimFallback(w, h, radiusPx, densityNow, dark)
        }
    }
}

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class RegularRimHost {
    private val shader: RuntimeShader? = try {
        RuntimeShader(FL_REGULAR_RIM_AGSL)
    } catch (t: Throwable) {
        Log.w("ZutoRegularRim", "AGSL regular rim unavailable, using Compose rim fallback", t)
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
        content: DrawScope.() -> Unit,
    ): Boolean {
        val s = shader ?: return false
        return try {
            s.setFloatUniform("size", width, height)
            s.setFloatUniform("cornerRadius", min(radiusPx, min(width, height) * 0.5f))
            s.setFloatUniform("dp", density)
            s.setFloatUniform("rimStrength", REGULAR_RIM_STRENGTH)
            s.setFloatUniform("rimWidthDp", REGULAR_RIM_WIDTH_DP)
            s.setFloatUniform("rimTail", REGULAR_RIM_TAIL)
            s.setFloatUniform("rimFocus", REGULAR_RIM_FOCUS)
            s.setFloatUniform("rimAdded", REGULAR_RIM_ADDED)
            layer.record(
                Density(density),
                LayoutDirection.Ltr,
                IntSize(width.toInt().coerceAtLeast(1), height.toInt().coerceAtLeast(1)),
            ) { content() }
            val effect = RenderEffect.createRuntimeShaderEffect(s, "content")
            layer.renderEffect = effect.asComposeRenderEffect()
            with(scope) { drawLayer(layer) }
            true
        } catch (t: Throwable) {
            Log.w("ZutoRegularRim", "AGSL regular rim draw failed, using Compose fallback", t)
            layer.renderEffect = null
            false
        }
    }
}

private const val FL_REGULAR_RIM_AGSL = """
uniform shader content;
uniform float2 size;
uniform float cornerRadius;
uniform float dp;
uniform float rimStrength;
uniform float rimWidthDp;
uniform float rimTail;
uniform float rimFocus;
uniform float rimAdded;

const float kLine = 0.67;
const float kRimTail = 4.5;

float roundedBoxDistance(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - radius;
}

float2 roundedBoxNormal(float2 p, float2 halfSize, float radius) {
    float2 q = abs(p) - halfSize + radius;
    float2 n = q.x > 0.0 && q.y > 0.0
        ? normalize(q)
        : (q.x > q.y ? float2(1.0, 0.0) : float2(0.0, 1.0));
    return n * float2(p.x < 0.0 ? -1.0 : 1.0, p.y < 0.0 ? -1.0 : 1.0);
}

half4 main(float2 coord) {
    half4 base = content.eval(coord);
    if (base.a <= 0.0001 || dp <= 0.0001 || rimStrength <= 0.0001) return base;
    float2 halfSize = size * 0.5;
    float2 centered = coord - halfSize;
    float radius = min(cornerRadius, min(halfSize.x, halfSize.y));
    float d = roundedBoxDistance(centered, halfSize, radius);
    if (d > 0.0) return base;
    float inset = max(-d, 0.0) / dp;
    float2 normal = roundedBoxNormal(centered, halfSize, radius);
    float within = max(inset - kLine, 0.0);
    float rise2 = normal.y * normal.y;
    float rise4 = rise2 * rise2;
    float rise16 = rise4 * rise4 * rise4 * rise4;
    float facing = mix(rise2, 0.5 * rise2 * abs(normal.y) * (1.0 + rise16), rimFocus);
    float band = clamp(1.0 - within / max(rimWidthDp, 0.001), 0.0, 1.0);
    float tail = clamp(1.0 - max(inset - kLine, 0.0) / kRimTail, 0.0, 1.0);
    float shine = min(rimStrength * facing * mix(band, tail, rimTail), 1.0);
    float3 coverage = float3(float(base.a));
    float3 glass = float3(float(base.r), float(base.g), float(base.b));
    glass += (coverage - (1.0 - rimAdded) * glass) * shine;
    return half4(half3(min(glass, coverage)), base.a);
}
"""

/** API32 / Shader 失败：只在上/下弧边叠一层很轻的白色描边，无纹理采样/真实法线。 */
private fun DrawScope.drawRegularRimFallback(
    width: Float,
    height: Float,
    radiusPx: Float,
    density: Float,
    dark: Boolean,
) {
    if (width <= 2f || height <= 2f) return
    val stroke = REGULAR_RIM_WIDTH_DP * density
    val r = min(radiusPx, min(width, height) * 0.5f)
    val alpha = REGULAR_RIM_STRENGTH * if (dark) 0.36f else 0.24f
    drawRoundRect(
        brush = Brush.verticalGradient(
            colors = listOf(
                Color.White.copy(alpha = alpha),
                Color.Transparent,
                Color.White.copy(alpha = alpha * 0.70f),
            ),
            startY = 0f,
            endY = height,
        ),
        topLeft = Offset(stroke * 0.5f, stroke * 0.5f),
        size = Size(width - stroke, height - stroke),
        cornerRadius = CornerRadius((r - stroke * 0.5f).coerceAtLeast(0f)),
        style = Stroke(width = stroke),
    )
}
