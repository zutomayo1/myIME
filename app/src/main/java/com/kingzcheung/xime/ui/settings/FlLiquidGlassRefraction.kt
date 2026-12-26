/*
 * Zuto 底栏的真实液态透镜。
 *
 * 这里不是 Kyant Backdrop 的 lens 参数，也不是给渐变加高光：它把
 * FlClash / prism_ui `shaders/liquid_glass.frag` 的两块相邻镜片直接移植为 Android 13+ AGSL：
 *  1. 抬起的 GlassLens（负深度）：只读底栏自身的玻璃层；圆形剖面在 5.5dp bevel 处向外
 *     拉满 4.3dp、向中心渐弱；红蓝沿法线镜像分开最多 6.5dp；圆端压暗、上下受光、0.67dp 暗线；
 *  2. 盖在 Destination 上的 LensContent（正深度）：只读 116% 放大、主色染色的选中项副本，
 *     以 14dp 深度 / 11.2dp bevel 向内折、3.6dp 色散；透明字形按直通 alpha 合成，缺失通道用 ground 补边。
 * 两者均带 FlClash 的 rimBlur（Vogel disc frost）以软化边缘色散。
 *
 * 输入层与镜片层都是 Compose GraphicsLayer；低版本或驱动拒绝 AGSL 时由调用方保留旧实现。
 * 参数对照 prism_ui/lib/liquid_glass.dart `LiquidGlassStyle.lens`:
 *   refraction -4.3, bevel 5.5, dispersion 6.5, rim (.6/.3), rimWidth 1.1,
 *   endShade .045, hairline .42, rimBlur 1.5；LensContent: refraction 14, bevel 11.2,
 *   dispersion 3.6, rimBlur 2.5, rim/hairline/endShade 0。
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
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import kotlin.math.ceil
import kotlin.math.floor

/** 透镜采样层在胶囊外侧留出的安全边，容纳向外位移、色散与抗锯齿。 */
private const val LENS_PADDING_DP = 12f

/**
 * 静止底片到液态镜片的连续过渡量（0..1）：先慢后快再收住，
 * 让 shader 光学、轮廓生长、主色副本放大与底片淡出共用同一条曲线。
 */
internal fun liquidGlassAmount(lift: Float): Float {
    val x = lift.coerceIn(0f, 1f)
    return x * x * (3f - 2f * x)
}

/**
 * 选中项静止时也保持一小份液态玻璃的折射/受光（[restAmount]），按下后再连续升到满抬起量。
 * 不再从一块纯色底片硬切到液态镜片；静止与按下共用同一支 AGSL、同一轮廓和同一主色副本。
 */
internal fun liquidPresentationAmount(lift: Float, restAmount: Float): Float {
    val rest = if (restAmount.isFinite()) restAmount.coerceIn(0f, 1f) else 0f
    return rest + (1f - rest) * liquidGlassAmount(lift)
}

/**
 * API 33+ 的原生 FlClash 玻璃镜片。同一支 AGSL 同时承载：
 *  - 抬起的 `GlassLens`（负深度，向外取景，6.5dp 色散、rim、hairline）；
 *  - 选中项覆盖层的 `LensContent`（正深度 14dp、bevel 11.2dp、3.6dp 色散，超级采样底图透明通道）。
 * 构造失败时 [available] 为 false，调用方继续画旧 Backdrop 透镜。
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
        bounds: Rect,
        density: Float,
        dark: Boolean,
        lift: Float,
        /** 静止时保留的液态量；底栏默认非零，其它只做抬起的调用保持 0。 */
        restAmount: Float = 0f,
        dispersionScale: Float = 1f,
        refractionDp: Float = -4.3f,
        bevelDp: Float = 5.5f,
        dispersionDp: Float = 6.5f,
        rimStrength: Float = if (dark) 0.30f else 0.60f,
        rimWidthDp: Float = 1.1f,
        hairlineShare: Float = 0.42f,
        endShade: Float = 0.045f,
        darkBrightness: Float = 1.33f,
        saturation: Float = 1f,
        rimBlurDp: Float = 1.5f,
        ground: FloatArray? = null,
        /** Straight RGBA FlClash uTint；null/alpha0 表示全透明染色（GlassLens / LensContent）。 */
        tint: FloatArray? = null,
        /** FlClash style.contrast；只有带 tint 的 pill 使用，按底色明暗自动加厚 tint。 */
        tintContrast: Float = 0f,
        /** [centerX, centerY, strength, reachPx, wash] 对应 uGlow/uGlowSpread；null 或 strength0 无光。 */
        glow: FloatArray? = null,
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
            // 同一个 GraphicsLayer 下一帧重录前先去掉旧 effect，避免把上一帧的折射结果再折一次。
            lensLayer.renderEffect = null
            lensLayer.record(Density(density), LayoutDirection.Ltr, IntSize(layerW, layerH)) {
                withTransform({ translate(-originX.toFloat(), -originY.toFloat()) }) {
                    drawLayer(barLayer)
                }
            }
            val amount = liquidPresentationAmount(lift, restAmount)
            val refractionPx = refractionDp * amount * density
            val brightness = 1f + ((if (dark) darkBrightness else 1f) - 1f) * amount
            shader.setFloatUniform("layerSize", layerW.toFloat(), layerH.toFloat())
            shader.setFloatUniform(
                "glassRect",
                (bounds.left - originX),
                (bounds.top - originY),
                bounds.width,
                bounds.height,
            )
            shader.setFloatUniform("dp", density)
            shader.setFloatUniform("optics", refractionPx, saturation, brightness)
            shader.setFloatUniform(
                "edge",
                dispersionDp * amount * density * dispersionScale.coerceIn(0f, 1f),
                hairlineShare * amount,
                endShade * amount,
                rimStrength * amount,
            )
            shader.setFloatUniform("details", bevelDp * density, rimWidthDp * density)
            shader.setFloatUniform("frostDp", rimBlurDp)
            val groundRgb = if (ground != null && ground.size >= 3) ground else floatArrayOf(0f, 0f, 0f)
            shader.setFloatUniform("ground", groundRgb[0], groundRgb[1], groundRgb[2])
            val tintRgba = if (tint != null && tint.size >= 4) tint else floatArrayOf(0f, 0f, 0f, 0f)
            shader.setFloatUniform("tint", tintRgba[0], tintRgba[1], tintRgba[2], tintRgba[3])
            shader.setFloatUniform("contrast", tintContrast)
            val glowValues = if (glow != null && glow.size >= 5) glow else floatArrayOf(0f, 0f, 0f, 1f, 0f)
            shader.setFloatUniform(
                "glow",
                glowValues[0], glowValues[1], glowValues[2], tintContrast,
            )
            shader.setFloatUniform("glowSpread", glowValues[3], glowValues[4])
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
 * 忠实移植 FlClash/prism_ui `shaders/liquid_glass.frag` 的两条镜片光路：
 *  - 抬起的 GlassLens（负 uOptics.x）：外取景、RGB 分光、圆端压暗、受光带、最外圈暗线；
 *  - LensContent（正 uOptics.x）：向内圆形剖面位移、透明字形层的直通 alpha 合成与 ground 补边。
 * AGSL 没有 Flutter/GLSL include；这里保留本透镜用到的原函数、常量与公式，不做风格化。
 */
private const val FL_RAISED_LENS_AGSL = """
uniform shader content;
uniform float2 layerSize;
uniform float4 glassRect;
uniform float dp;
uniform float3 optics;
uniform float4 edge;
uniform float2 details;
uniform float3 ground;
uniform float frostDp;
uniform float4 tint;
uniform float contrast;
uniform float4 glow;
uniform float2 glowSpread;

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

// FlClash `sampleFrosted` 的 Vogel disc：镜片的 rimBlur 只在 bevel 内随 rise^2 出现。
// 与原引擎同样按 sigma 选择 16 / 32 / 64 taps（2px、3.5px 两档；最宽 sigma 4.5px 用满 64），
// 不再用固定 16 taps 将就，保证宽霜化的边缘色散带观感一致。
half4 readFrosted(float2 p, float sigma) {
    float reach = max(sigma - 0.5, 0.0) * 2.07846096908;
    if (reach <= 0.01 || sigma <= 0.001) return readGlass(p);
    float taps = sigma <= 2.0 ? 16.0 : (sigma <= 3.5 ? 32.0 : 64.0);
    float ratio = reach / sigma;
    float falloff = 0.5 * ratio * ratio;
    float decay = exp(-falloff / taps);
    float weight = sqrt(decay);
    float2 turn = float2(cos(2.39996322973), sin(2.39996322973));
    float2 ray = float2(1.0, 0.0);
    half4 sum = half4(0.0);
    float total = 0.0;
    for (int i = 0; i < 64; i++) {
        if (float(i) >= taps) break;
        float spread = sqrt((float(i) + 0.5) / taps);
        sum += readGlass(p + ray * reach * spread) * half(weight);
        total += weight;
        weight *= decay;
        ray = float2(ray.x * turn.x - ray.y * turn.y, ray.x * turn.y + ray.y * turn.x);
    }
    return sum / half(total);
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
    float frostSigma = frostDp * dp * rise * rise;
    half4 base = readFrosted(sampleAt, frostSigma);
    float alpha = float(base.a);
    float3 premult = float3(float(base.r), float(base.g), float(base.b));

    // ---- 2. 棱镜色散：红蓝沿法线镜像分开，绿留在中心 ---------------------------------
    // kPartHold = 7dp，kPartReach = 10dp；顶部/底部最大，圆端约 60%。
    if (edge.x > 0.001 && inset < 10.0 * dp) {
        float hold = 7.0 * dp;
        float reach = 10.0 * dp;
        float2 part = normal.yx * 0.5 * edge.x
            * (0.6 + 0.4 * abs(normal.y) * max(1.0 - inset / hold, 0.0))
            * (1.0 - smoothstep(hold, reach, inset));
        half4 redSample = readFrosted(sampleAt + part, frostSigma);
        half4 blueSample = readFrosted(sampleAt - part, frostSigma);
        float redAlpha = float(redSample.a);
        float greenAlpha = float(base.a);
        float blueAlpha = float(blueSample.a);
        float widest = max(redAlpha, max(greenAlpha, blueAlpha));
        // 与 FlClash 一样：直通 alpha 下每个颜色通道取自己的覆盖，缺失的通道露出 ground；
        // 否则透明字形层只会取到中间 G 的 alpha，正深度 LensContent 就会丢掉红蓝边缘。
        premult = float3(float(redSample.r), float(base.g), float(blueSample.b))
            + (float3(widest) - float3(redAlpha, greenAlpha, blueAlpha)) * ground;
        alpha = widest;
    }
    float3 color = premult / max(alpha, 0.0001);
    // 上游 clash 读的是未饱和/未提亮的底图亮度；这里在颜色变换前保存。
    float behindLuma = dot(premult / max(alpha, 0.0001), float3(0.2126, 0.7152, 0.0722));

    // ---- 3. 颜色与明暗：saturation / brightness，再压暗圆端 ---------------------------
    float luma = dot(color, float3(0.2126, 0.7152, 0.0722));
    color = mix(float3(luma), color, optics.y) * optics.z;
    color *= 1.0 - edge.z * abs(normal.x) * exp(-inset / (3.0 * dp));

    // 以下与 FlClash 相同用预乘色运算。uTint 直通 alpha；静态 pill 用 FlClash 的
    // tint alpha（dark .48 / light .576），GlassLens / LensContent 为全透明。
    float tintCover = clamp(tint.a, 0.0, 1.0);
    if (abs(contrast) > 0.0001) {
        float tintLuma = dot(tint.rgb, float3(0.2126, 0.7152, 0.0722));
        float clash = clamp(
            (sign(contrast) * (tintLuma - behindLuma) - 0.3) / 0.5, 0.0, 1.0
        );
        tintCover = clamp(tint.a + (1.0 - tint.a) * clash * abs(contrast), 0.0, 1.0);
    }
    float coverageBase = alpha * (1.0 - tintCover) + tintCover;
    float3 glass = color * alpha * (1.0 - tintCover) + tint.rgb * tintCover;

    // ---- 4. 顶端/底端的镜片受光带：rim .6/.3，宽 1.1dp，只沿圆端上下 ------------------
    // lens 分支 facing = smoothstep(.65,.95,abs(normal.y))，rimTail=0、rimAdded=0。
    float within = max(inset - 0.67 * dp, 0.0);
    float facing = smoothstep(0.65, 0.95, abs(normal.y));
    float band = clamp(1.0 - within / max(details.y, 0.001), 0.0, 1.0);
    float shine = min(edge.w * facing * band, 1.0);
    glass += (float3(coverageBase) - glass) * shine;

    // ---- 5. 0.67dp 暗线：只在最外沿，向底色混合 42% 的较暗版本 -----------------------
    float line = clamp((0.67 * dp - inset) + 0.5, 0.0, 1.0);
    if (edge.y > 0.001 && line > 0.0) {
        float3 under = float3(float(unshifted.r), float(unshifted.g), float(unshifted.b));
        float3 dark = max(under - 0.298 * alpha, 0.22 * under);
        glass = mix(glass, mix(under, dark, edge.y), line);
    }

    // ---- 6. FlClash uGlow：按下/拖动时从指尖照亮外栏玻璃，release 时扩散淡出 --------
    if (glow.z > 0.0001) {
        float2 toGlow = local - glow.xy;
        float reach = max(glowSpread.x * glowSpread.x, 1.0);
        glass += glow.z * coverageBase
            * mix(exp(-dot(toGlow, toGlow) / reach), 1.0, glowSpread.y);
    }

    glass = clamp(glass, float3(0.0), float3(coverageBase));
    return half4(half3(glass * coverage), half(coverageBase * coverage));
}
"""
