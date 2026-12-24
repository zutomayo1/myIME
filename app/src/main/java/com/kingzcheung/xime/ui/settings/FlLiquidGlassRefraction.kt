/*
 * Zuto 底栏的真实液态透镜。
 *
 * 这里不是 Kyant Backdrop 的 lens 参数，也不是给渐变加高光：它把
 * FlClash / prism_ui `shaders/liquid_glass.frag` 的凸面（raised lens）光路
 * 直接移植为 Android 13+ AGSL，并在同一个 RenderEffect 里完成：
 *  1. 胶囊 SDF 求向内距离与法线；
 *  2. `smoothstep(0, bevel, inset) * (1 - smoothstep(bevel, halfMinor, inset))`
 *     的圆形剖面位移：边缘不弯、bevel 处向外拉满 4.3dp、向中心渐弱，
 *     因此镜片外圈会把紧贴边缘的底图“拽出来”，不再是简单的向内挤压；
 *  3. 红/蓝沿法线镜像分开（最多 6.5dp，外圈 7dp 内逐渐闭合），绿通道留在中心，
 *     得到 FlClash 那种边缘棱镜色散；
 *  4. 暗色提亮 1/3、圆端压暗、顶端/底端窄受光、0.67dp 暗线；
 *  5. 用真实录制的整条底栏（静态玻璃 + 图标文字）作为输入纹理，
 *     所以滑动时是图标和玻璃一起被镜片弯曲，而不是一层透明色块。
 *
 * 输入层与镜片层都是 Compose GraphicsLayer；低版本或驱动拒绝 AGSL 时由调用方保留旧实现。
 * 参数对照 prism_ui/lib/liquid_glass.dart `LiquidGlassStyle.lens`:
 *   refraction -4.3, bevel 5.5, dispersion 6.5, rim (.6/.3), rimWidth 1.1,
 *   endShade .045, hairline .42, brightness 1.33 (dark) / 1 (light)。
 * 与 FlClash `LensContent` 的 `LensGlass.seen(lift)` 一样，这些量按抬起量渐入：静止时是
 * Backdrop 的暖色选中底片（不使用 AGSL），一旦抬起才让位给真正的折射镜片，松手落回后退出。
 */
package com.kingzcheung.xime.ui.settings

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import android.util.Log
import androidx.annotation.RequiresApi
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.floor

/** 透镜采样层在胶囊外侧留出的安全边，容纳向外位移、色散与抗锯齿。 */
private const val LENS_PADDING_DP = 12f

/**
 * API 33+ 的原生 FlClash 式凸透镜。构造失败时 [available] 为 false，调用方继续画旧 Backdrop 透镜。
 * 复用同一个 RuntimeShader，避免每帧编译着色器；RenderEffect 每帧按新位置重新绑定。
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
internal class FlLiquidGlassShaderHost {
    private var loggedFailures = 0
    private val shader: RuntimeShader? = try {
        RuntimeShader(FL_RAISED_LENS_AGSL)
    } catch (t: Throwable) {
        Log.w("ZutoLiquidGlass", "AGSL raised-lens unavailable, falling back to Backdrop.lens", t)
        null
    }
    val available: Boolean get() = shader != null

    /**
     * 把 [barLayer] 中位于 [bounds] 的底栏画面录进 [lensLayer]（带 padding 的局部坐标），
     * 套上凸透镜 RenderEffect；成功返回图层左上角在父节点中的像素坐标，失败返回 null。
     */
    fun compose(
        lensLayer: GraphicsLayer,
        barLayer: GraphicsLayer,
        pageCapture: FlGlassCapture?,
        barCoordinates: LayoutCoordinates?,
        bounds: Rect,
        density: Float,
        dark: Boolean,
        lift: Float,
        dispersionScale: Float = 1f,
        selectedOverlap: Float = 0f,
    ): LensLayerPlacement? {
        val shader = shader ?: return null
        if (bounds.width <= 1f || bounds.height <= 1f || density <= 0f) return null
        val pad = ceil(LENS_PADDING_DP * density).toInt().coerceAtLeast(4)
        val originX = floor(bounds.left).toInt() - pad
        val originY = floor(bounds.top).toInt() - pad
        val layerW = (bounds.width + pad * 2 + 1f).toInt()
        val layerH = (bounds.height + pad * 2 + 1f).toInt()
        if (layerW <= 0 || layerH <= 0) return null

        return try {
            // 抬起的镜片比底栏高，越出底栏的上下边缘要读取真实页面而不是透明像素。
            // 与 FlGlassCaptureBackdrop 相同，用页面捕获与底栏的全局坐标求平移量。
            val pageLayer = pageCapture?.layer
            val pageOffset = if (
                pageCapture != null && !pageCapture.isRecording &&
                pageLayer != null && pageLayer.size.width > 0 &&
                barCoordinates?.isAttached == true
            ) {
                runCatching {
                    pageCapture.sourceCoordinates?.takeIf { it.isAttached }
                        ?.localPositionOf(barCoordinates)
                }.getOrNull()
            } else {
                null
            }
            // 同一个 GraphicsLayer 下一帧重录前先去掉旧 effect，避免把上一帧的折射结果再折一次。
            lensLayer.renderEffect = null
            lensLayer.record(Density(density), LayoutDirection.Ltr, IntSize(layerW, layerH)) {
                if (pageLayer != null && pageOffset != null) {
                    try {
                        withTransform({
                            translate(
                                -originX.toFloat() - pageOffset.x,
                                -originY.toFloat() - pageOffset.y,
                            )
                        }) {
                            drawLayer(pageLayer)
                        }
                    } catch (_: Throwable) {
                        // 页面捕获异常时仍保留底栏输入层，镜片不会消失或污染底图。
                    }
                }
                withTransform({ translate(-originX.toFloat(), -originY.toFloat()) }) {
                    drawLayer(barLayer)
                }
            }
            val amount = lift.coerceIn(0f, 1f)
            val refractionPx = -4.3f * amount * density
            // 选中项在 FlClash 中由第二块镜片处理，不应被抬起的 GlassLens 再提亮；
            // 镜片边缘仍压着它时收住提亮，离开后恢复 1.33（dark）。
            val brightness = if (dark) {
                1f + 0.33f * amount * (1f - 0.78f * selectedOverlap.coerceIn(0f, 1f))
            } else {
                1f
            }
            shader.setFloatUniform("layerSize", layerW.toFloat(), layerH.toFloat())
            shader.setFloatUniform(
                "glassRect",
                (bounds.left - originX),
                (bounds.top - originY),
                bounds.width,
                bounds.height,
            )
            shader.setFloatUniform("dp", density)
            shader.setFloatUniform("optics", refractionPx, 1f, brightness)
            shader.setFloatUniform(
                "edge",
                6.5f * amount * density * dispersionScale.coerceIn(0f, 1f), // dispersion dp -> px
                0.42f * amount,                   // hairline share，FlClash lens.hairline
                0.045f * amount,                  // endShade，圆端随 lift 压暗
                (if (dark) 0.30f else 0.60f) * amount, // rim 高光
            )
            shader.setFloatUniform("details", 5.5f * density, 1.1f * density)
            // 每帧都从当前 shader 新建 RenderEffect：Compose GraphicsLayer 在重录同一图层时，
            // 复用上次的 RenderEffect 实例会被当成未变化而沿用旧显示列表，表现为镜片移动后“消失”。
            val effect = RenderEffect.createRuntimeShaderEffect(shader, "content")
            lensLayer.renderEffect = effect.asComposeRenderEffect()
            LensLayerPlacement(originX, originY, layerW, layerH)
        } catch (t: Throwable) {
            if (loggedFailures < 6) {
                loggedFailures++
                Log.w("ZutoLiquidGlass", "AGSL raised-lens draw failed, using static bar only", t)
            }
            lensLayer.renderEffect = null
            null
        }
    }
}

internal data class LensLayerPlacement(
    val originX: Int,
    val originY: Int,
    val width: Int,
    val height: Int,
)

/**
 * 忠实移植 FlClash/prism_ui `shaders/liquid_glass.frag` 的 raised lens 分支（负 uOptics.x）：
 * 该片元着色器同时负责真实纹理位移、RGB 分光、圆端压暗、受光带与最外圈暗线。
 * AGSL 没有 Flutter/GLSL include；这里只保留本透镜用到的常量与函数，不做额外风格化。
 */
private const val FL_RAISED_LENS_AGSL = """
uniform shader content;
uniform float2 layerSize;
uniform float4 glassRect;
uniform float dp;
uniform float3 optics;
uniform float4 edge;
uniform float2 details;

// FlClash liquid_glass.frag 的原函数（roundedBoxDistance / roundedBoxNormal）。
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

half4 readGlass(float2 p) {
    float2 c = clamp(p, float2(0.0), layerSize - float2(1.0));
    return content.eval(c);
}

half4 main(float2 coord) {
    float2 local = coord - glassRect.xy;
    float2 halfSize = glassRect.zw * 0.5;
    float2 centered = local - halfSize;
    float halfMinor = min(halfSize.x, halfSize.y);
    float radius = halfMinor;
    float signedDistance = roundedBoxDistance(centered, halfSize, radius);
    // 胶囊外为 0；边缘 0.5px 抗锯齿，避免把镜片画成一个硬边矩形层。
    float coverage = clamp(0.5 - signedDistance, 0.0, 1.0);
    if (coverage <= 0.001) return half4(0.0);

    half4 unshifted = readGlass(coord);
    float inset = max(-signedDistance, 0.0);
    float2 normal = roundedBoxNormal(centered, halfSize, radius);

    // ---- 1. bevel 圆形剖面的真实位移 ------------------------------------------------
    // 与 FlClash 完全一致：负深度是凸起的 raised lens，光线沿法线向外（normal）取景。
    float bevel = max(min(details.x, halfMinor * 0.5), 0.001);
    float rise = 1.0 - clamp(inset / bevel, 0.0, 1.0);
    float2 shift = float2(0.0);
    if (optics.x < 0.0) {
        shift = normal * -optics.x * smoothstep(0.0, bevel, inset)
            * (1.0 - smoothstep(bevel, halfMinor, inset));
    } else {
        float depth = min(optics.x, halfMinor) * (1.0 - sqrt(max(1.0 - rise * rise, 0.0)));
        shift = -normal * depth;
    }

    float2 sampleAt = coord + shift;
    half4 base = readGlass(sampleAt);
    float alpha = float(base.a);
    float3 color = float3(float(base.r), float(base.g), float(base.b)) / max(alpha, 0.0001);

    // ---- 2. 棱镜色散：红蓝沿法线镜像分开，绿留在中心 ---------------------------------
    // kPartHold = 7dp，kPartReach = 10dp；顶部/底部最大，圆端约 60%。
    if (edge.x > 0.001 && inset < 10.0 * dp) {
        float hold = 7.0 * dp;
        float reach = 10.0 * dp;
        float2 part = normal.yx * 0.5 * edge.x
            * (0.6 + 0.4 * abs(normal.y) * max(1.0 - inset / hold, 0.0))
            * (1.0 - smoothstep(hold, reach, inset));
        half4 redSample = readGlass(sampleAt + part);
        half4 blueSample = readGlass(sampleAt - part);
        color = float3(float(redSample.r), color.g, float(blueSample.b));
    }

    // ---- 3. 颜色与明暗：saturation / brightness，再压暗圆端 ---------------------------
    float luma = dot(color, float3(0.2126, 0.7152, 0.0722));
    color = mix(float3(luma), color, optics.y) * optics.z;
    color *= 1.0 - edge.z * abs(normal.x) * exp(-inset / (3.0 * dp));

    // 以下与 FlClash 相同用预乘色运算。
    float3 glass = color * alpha;

    // ---- 4. 顶端/底端的镜片受光带：rim .6/.3，宽 1.1dp，只沿圆端上下 ------------------
    // lens 分支 facing = smoothstep(.65,.95,abs(normal.y))，rimTail=0、rimAdded=0。
    float within = max(inset - 0.67 * dp, 0.0);
    float facing = smoothstep(0.65, 0.95, abs(normal.y));
    float band = clamp(1.0 - within / max(details.y, 0.001), 0.0, 1.0);
    float shine = min(edge.w * facing * band, 1.0);
    glass += (float3(alpha) - glass) * shine;

    // ---- 5. 0.67dp 暗线：只在最外沿，向底色混合 42% 的较暗版本 -----------------------
    float line = clamp((0.67 * dp - inset) + 0.5, 0.0, 1.0);
    if (edge.y > 0.001 && line > 0.0) {
        float3 under = float3(float(unshifted.r), float(unshifted.g), float(unshifted.b));
        float3 dark = max(under - 0.298 * alpha, 0.22 * under);
        glass = mix(glass, mix(under, dark, edge.y), line);
    }

    glass = clamp(glass, float3(0.0), float3(alpha));
    return half4(half3(glass * coverage), half(alpha * coverage));
}
"""
