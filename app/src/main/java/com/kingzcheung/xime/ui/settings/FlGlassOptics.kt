/* Zuto 设置中心：真实背景捕获 + 可复用的玻璃光学增强。
 *
 * 这个文件不依赖 Flutter / FlClash 源码，只使用 Compose 的 GraphicsLayer、Kyant Backdrop 的
 * Backdrop 接口和 Android 13 的 AGSL RuntimeShader：
 *  - 真采样：FlGlassCapture 把一块页面内容录进 GraphicsLayer，玻璃通过 capture.backdrop 读取真实底图；
 *    录制期间（玻璃嵌在被录制的子树里）自动退回主题渐变，避免采样到自己造成反馈/递归。
 *  - 光学增强：Modifier.flGlassOptics 给整块玻璃（Backdrop + 内容）加一层边缘折射、轻微 RGB 色散、
 *    随局部明暗变化的边光，以及沿边缘缓慢流动的柔光。边带之外的像素原样返回。
 *  - 安全降级：API 33+ 才创建 RuntimeShader；AGSL 编译/设置失败或 API 31/32 只画 Compose 渐变边光，
 *    不崩溃、不影响中心文字。动画遵循系统"移除动画"设置。
 *
 * 使用示例（主 Agent 在 BackdropGlassSurface.kt 集成时参考）：
 *
 *   // 1) 页面级：只把"玻璃下面的内容"标成捕获源，玻璃自身不要放进这个子树：
 *   val capture = rememberFlGlassContentBackdrop()
 *   Box(Modifier.fillMaxSize()) {
 *       Box(Modifier.fillMaxSize().then(capture.sourceModifier)) { 页面背景 / 列表内容 }
 *       悬浮玻璃（如顶栏、底栏、或在捕获源之外的玻璃）用 capture.backdrop
 *   }
 *
 *   // 2) 玻璃表面（backdropGlass 新增可空参数 backdropOverride: Backdrop?）：
 *   Modifier
 *       .flGlassOptics(FlGlassOpticalSpec(dark = dark, cornerRadius = corner))
 *       .backdropGlass(fill, dark, kind, corner, backdropOverride = capture.backdrop)
 *
 *   // 只给主视觉玻璃（顶栏、底栏、首屏大卡片）加光学层；普通列表行不开，避免每行一块离屏层。
 *   // 注意顺序：flGlassOptics 写在 backdropGlass 之前（外层），才能采样到整块玻璃而不只是文字。
 */
package com.kingzcheung.xime.ui.settings

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toIntSize
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kyant.backdrop.Backdrop
import kotlin.math.PI
import kotlin.math.sin

/** 设置页实际绘制的环境底图捕获；仅在宿主提供有效捕获时覆盖各玻璃的默认合成底图。 */
internal val LocalFlGlassBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** FlClash 式外栏 pill 的 sharp/haze 输入：需要直接读取页面捕获层，与 Backdrop 接口并行提供。 */
internal val LocalFlGlassDockCapture = staticCompositionLocalOf<FlGlassCapture?> { null }

// ---------------------------------------------------------------------------------------------
// 1) 真实内容捕获
// ---------------------------------------------------------------------------------------------

/**
 * 一块设置页内容的"实时底图"。由 [rememberFlGlassContentBackdrop] 创建，
 * 把 [sourceModifier] 所在子树录进 GraphicsLayer；玻璃把 [backdrop] 当普通 Kyant Backdrop 使用即可，
 * 原有的 colorControls / blur / lens 会作用在真实页面上。
 *
 * 约定：
 *  - 一个 capture 只挂一处 [sourceModifier]；需要多个底图就创建多个 capture。
 *  - 玻璃放在捕获源子树之外（通常是之后绘制的兄弟节点）；若玻璃嵌在源内部，会自动退回主题渐变。
 *  - 录制失败（极端 OOM/驱动异常）时页面直接绘制，玻璃读取不到有效层也会退回主题渐变。
 */
class FlGlassCapture internal constructor(
    internal val layer: GraphicsLayer,
    internal val fallback: DrawScope.() -> Unit,
) {
    internal var sourceCoordinates: LayoutCoordinates? = null
    internal var isRecording: Boolean = false

    /** 传给 Kyant `drawBackdrop(backdrop = ...)` 的真实内容底图；内含递归保护与渐变兜底。 */
    val backdrop: Backdrop = FlGlassCaptureBackdrop(this)

    /** 需要被玻璃采样的页面内容挂这个 Modifier（通常是页面最底层背景/滚动内容容器）。 */
    val sourceModifier: Modifier = Modifier
        .onGloballyPositioned { coordinates ->
            sourceCoordinates = coordinates.takeIf { it.isAttached }
        }
        .drawWithContent {
            if (isRecording) {
                // 同一节点重入时不再嵌套录制，直接画当前内容。
                drawContent()
                return@drawWithContent
            }
            isRecording = true
            try {
                layer.record(size.toIntSize()) {
                    val previousDensity = drawContext.density
                    drawContext.density = this@drawWithContent
                    try {
                        this@drawWithContent.drawContent()
                    } finally {
                        drawContext.density = previousDensity
                    }
                }
                drawLayer(layer)
            } catch (_: Throwable) {
                // 录制是加速路径，失败不能影响页面本身显示。
                drawContent()
            } finally {
                isRecording = false
            }
        }
}

private class FlGlassCaptureBackdrop(
    private val capture: FlGlassCapture,
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (GraphicsLayerScope.() -> Unit)?,
    ) {
        val layer = capture.layer
        val source = capture.sourceCoordinates
        // isRecording == true：玻璃正嵌在被捕获子树里绘制，读上一帧会形成自采样反馈，直接兜底。
        if (capture.isRecording || source == null || !source.isAttached || coordinates == null ||
            layer.size.width <= 0 || layer.size.height <= 0
        ) {
            capture.fallback.invoke(this)
            return
        }
        val offset = try {
            source.localPositionOf(coordinates)
        } catch (_: Throwable) {
            null
        }
        if (offset == null) {
            capture.fallback.invoke(this)
            return
        }
        // 把整张底图平移，使玻璃局部原点对上页面被遮挡处。
        withTransform({ translate(-offset.x, -offset.y) }) {
            drawLayer(layer)
        }
    }
}

/**
 * 新建一块实时内容捕获。用法见文件头注释。
 * 返回的 [FlGlassCapture.backdrop] 在尚未录到内容或检测到递归时，会画一层跟随设置主题的柔和渐变，
 * 因此首帧、主题切换或异常路径都不会出现透明黑洞。
 */
@Composable
fun rememberFlGlassContentBackdrop(): FlGlassCapture {
    val layer = rememberGraphicsLayer()
    val tokens = LocalSettingsTokens.current
    val fallback: DrawScope.() -> Unit = remember(tokens.dark, tokens.pageBackground, tokens.primary) {
        val base = tokens.pageBackground
        val cool = lerp(base, tokens.primary, if (tokens.dark) 0.22f else 0.10f)
        val glow = lerp(base, Color.White, if (tokens.dark) 0.05f else 0.32f)
        val brush = Brush.linearGradient(colors = listOf(cool, base, glow))
        val drawFallback: DrawScope.() -> Unit = { drawRect(brush = brush) }
        drawFallback
    }
    return remember(layer, fallback) { FlGlassCapture(layer, fallback) }
}

// ---------------------------------------------------------------------------------------------
// 2) 光学增强
// ---------------------------------------------------------------------------------------------

/**
 * 玻璃光学层的可调参数。默认值按设置中心的浅色玻璃调过，深色请传 `dark = true`（或保持 null 让组件读主题）。
 *
 * @param dark 边框冷暖/暗底提亮按深色模式计算；null 表示读取 [LocalSettingsTokens] 当前模式。
 * @param energy 整体强度（0..1.5）；`highlightPercent` 为 0 时应传 0 关闭边光。
 * @param cornerRadius 玻璃圆角，需与实际表面一致；四个角不同可用 [cornerRadii]。
 * @param cornerRadii 可选四角顺序：左上、右上、右下、左下。
 * @param edgeWidth 光学作用边带宽度（dp），只影响圆角矩形内侧这一圈，中心内容不动。
 * @param dispersion 仅在 API 33+ 生效：边带内 RGB 径向错位比例（0 关闭，建议 0.08–0.22）。
 * @param refraction 仅在 API 33+ 生效：边带内向内折射位移（dp），0 表示不折射只保留边光。
 * @param flowSpeed 边缘流光速度（圈/秒），约 0.085 即 ~12 秒扫一圈。
 * @param flowStrength 流光强度（0 关闭，1 默认）；关闭后只剩静态边光。
 * @param animate 是否允许时间驱动流光；系统"移除动画"开启时始终不动。
 */
@Immutable
data class FlGlassOpticalSpec(
    val dark: Boolean? = null,
    val energy: Float = 0.9f,
    val cornerRadius: Dp = 24.dp,
    val cornerRadii: List<Dp>? = null,
    val edgeWidth: Dp = 11.dp,
    val dispersion: Float = 0.16f,
    val refraction: Dp = 3.2.dp,
    val flowSpeed: Float = 0.085f,
    val flowStrength: Float = 1f,
    val animate: Boolean = true,
) {
    /**
     * 从设置中心现有 Backdrop 参数映射一份建议配方：
     * 高光滑条为 0 时自动关掉流光，流光强度 1.0 强度、0.45 素雅。
     */
    internal fun tunedFor(highlightPercent: Int, intensity: Float): FlGlassOpticalSpec {
        val calm = intensity.coerceIn(0.25f, 1.2f)
        val glow = (highlightPercent / 100f).coerceIn(0f, 2f)
        return copy(
            energy = ((0.45f + 0.55f * glow) * (0.55f + 0.45f * calm.coerceAtMost(1f))).coerceIn(0f, 1.5f),
            flowStrength = if (highlightPercent <= 0) 0f else (0.55f + 0.45f * calm.coerceAtMost(1f)).coerceIn(0f, 1f),
        )
    }
}

/**
 * 给整块玻璃加一层光学增强。**必须写在 `backdropGlass` 之前（外层）**，才能把 Backdrop 的输出一起纳入；
 * 只写在内容控件上则边带会切到文字/图标边缘。
 *
 *  - API 33+：GraphicsLayer 记录整块玻璃 → AGSL RuntimeShader（RenderEffect）处理边带 → 绘制回屏幕。
 *    着色器只修改圆角矩形内侧 [FlGlassOpticalSpec.edgeWidth] 的边带；中心文字、背景原样返回。
 *  - API 31/32 或着色器初始化失败：原样绘制内容后叠一层 Compose 边光（半透明渐变描边 + 沿边滑动的柔光带），
 *    不用任何 API 33 类型；没有真实色散/折射，这是有意的降级而不是物理透镜。
 */
@Composable
fun Modifier.flGlassOptics(
    spec: FlGlassOpticalSpec = FlGlassOpticalSpec(),
): Modifier {
    val tokens = LocalSettingsTokens.current
    val dark = spec.dark ?: tokens.dark
    val energy = if (spec.energy.isFinite()) spec.energy.coerceIn(0f, 1.5f) else 0f
    val flowStrength = if (spec.flowStrength.isFinite()) spec.flowStrength.coerceIn(0f, 1f) else 0f
    // 所有光学项都乘 energy；energy 为 0 时连静态边光都没有，直接不做任何绘制。
    if (energy <= 0.001f) return this

    val density = LocalDensity.current
    val corners = spec.cornerRadii?.takeIf { it.size == 4 } ?: List(4) { spec.cornerRadius }
    val radiiPx = remember(corners, density) {
        FloatArray(4) { index -> with(density) { corners[index].toPx() } }
    }
    val edgePx = remember(spec.edgeWidth, density) { with(density) { spec.edgeWidth.toPx() } }
    val refractionPx = remember(spec.refraction, density) { with(density) { spec.refraction.toPx() } }
    val dispersion = if (spec.dispersion.isFinite()) spec.dispersion.coerceIn(0f, 0.5f) else 0f

    val layer = rememberGraphicsLayer()
    val time = remember { mutableFloatStateOf(0f) }
    val motionEnabled = rememberSettingsMotionEnabled()
    val animate = motionEnabled && spec.animate && flowStrength > 0.001f && energy > 0.001f
    val safeSpeed = if (spec.flowSpeed.isFinite()) spec.flowSpeed.coerceIn(0.01f, 0.5f) else 0.085f
    LaunchedEffect(animate, safeSpeed) {
        time.floatValue = 0f
        if (!animate) return@LaunchedEffect
        var start = 0L
        while (true) {
            withFrameNanos { now ->
                if (start == 0L) start = now
                val seconds = (now - start) / 1_000_000_000.0
                time.floatValue = ((seconds * safeSpeed) % 1.0).toFloat()
            }
        }
    }

    // 只有 API 33+ 才实例化持有 RuntimeShader 的类；低版本这里为 null，走 Compose 渐变路径。
    val shaderHost = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) FlGlassShaderHost() else null
    }

    return drawWithContent {
        val width = size.width
        val height = size.height
        if (width <= 0f || height <= 0f) {
            drawContent()
            return@drawWithContent
        }
        // API 33+ 且宿主存在时才进入 AGSL 路径；helper 上的 @RequiresApi 让静态检查也放心。
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && shaderHost != null) {
            val drawnByShader = drawFlGlassOpticsShader(
                host = shaderHost,
                layer = layer,
                radiiPx = radiiPx,
                dark = dark,
                energy = energy,
                edgePx = edgePx,
                dispersion = dispersion,
                refractionPx = refractionPx,
                time = time.floatValue,
                flowStrength = flowStrength,
                drawOriginal = { this.drawContent() },
            )
            if (drawnByShader) return@drawWithContent
        }
        // API 31/32 或 AGSL 路径失败：原样绘制 + Compose 边光。
        drawContent()
        drawFlGlassRim(
            radiiPx = radiiPx,
            dark = dark,
            energy = energy,
            edgePx = edgePx,
            flowStrength = flowStrength,
            phase = time.floatValue,
        )
    }
}

// ---------------------------------------------------------------------------------------------
// 3) API 33+ AGSL 着色器宿主
// ---------------------------------------------------------------------------------------------

/**
 * AGSL 路径的实际绘制：整块玻璃先录进离屏层，套上 RuntimeShader 的 RenderEffect 后画回。
 * 任何一步抛异常都返回 false，由调用方接着画 Compose 降级；不会把异常抛到 UI 线程。
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun DrawScope.drawFlGlassOpticsShader(
    host: FlGlassShaderHost,
    layer: GraphicsLayer,
    radiiPx: FloatArray,
    dark: Boolean,
    energy: Float,
    edgePx: Float,
    dispersion: Float,
    refractionPx: Float,
    time: Float,
    flowStrength: Float,
    drawOriginal: () -> Unit,
): Boolean {
    val effect = host.effectFor(
        width = size.width,
        height = size.height,
        radiiPx = radiiPx,
        dark = dark,
        energy = energy,
        edgePx = edgePx,
        dispersion = dispersion,
        refractionPx = refractionPx,
        time = time,
        flow = flowStrength,
    ) ?: return false
    return try {
        layer.record(size.toIntSize()) { drawOriginal() }
        layer.renderEffect = effect.asComposeRenderEffect()
        drawLayer(layer)
        true
    } catch (_: Throwable) {
        false
    }
}

/**
 * 持有并复用 RuntimeShader / RenderEffect。AGSL 只在 API 33+ 可用；
 * 构造函数失败或 uniform 不被接受时把 failed 置真，之后一直走 Compose 降级，不会反复抛异常。
 */
@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private class FlGlassShaderHost {
    private var shader: RuntimeShader? = null
    private var effect: RenderEffect? = null
    private var failed: Boolean = false

    fun effectFor(
        width: Float,
        height: Float,
        radiiPx: FloatArray,
        dark: Boolean,
        energy: Float,
        edgePx: Float,
        dispersion: Float,
        refractionPx: Float,
        time: Float,
        flow: Float,
    ): RenderEffect? {
        if (failed) return null
        return try {
            val shader = shader ?: RuntimeShader(FL_GLASS_OPTICS_AGSL).also { shader = it }
            val limit = minOf(width, height) * 0.5f
            fun radius(index: Int): Float = radiiPx.getOrElse(index) { 0f }.coerceIn(0f, limit)
            shader.setFloatUniform("size", width, height)
            shader.setFloatUniform("radii", radius(0), radius(1), radius(2), radius(3))
            shader.setFloatUniform("dark", if (dark) 1f else 0f)
            shader.setFloatUniform("energy", energy)
            shader.setFloatUniform("dispersion", dispersion)
            shader.setFloatUniform("time", time)
            shader.setFloatUniform("flow", flow)
            shader.setFloatUniform("edgeWidth", edgePx.coerceAtMost(limit))
            shader.setFloatUniform("refraction", refractionPx.coerceAtMost(limit * 0.5f))
            effect ?: RenderEffect.createRuntimeShaderEffect(shader, "content").also { effect = it }
        } catch (_: Throwable) {
            failed = true
            shader = null
            effect = null
            null
        }
    }
}

/**
 * 边带光学着色器（AGSL，Android 13+）。`content` 是整块已绘制的玻璃；仅当像素位于圆角矩形内侧边带时：
 *  1. 沿 SDF 向内法线做小幅位移，R/G/B 取稍不同的位移得到克制的色散/折射；
 *  2. 用更靠内侧的局部亮度决定边缘对比增益和冷暖（暗底偏冷、亮底偏暖）；
 *  3. 叠加左上主光与沿对角线缓慢扫过的柔光带。边带外原样返回。
 * 这是风格化近似，不是严格的光学追迹。
 */
private const val FL_GLASS_OPTICS_AGSL = """
uniform shader content;
uniform float2 size;
uniform float4 radii;
uniform float dark;
uniform float energy;
uniform float dispersion;
uniform float time;
uniform float flow;
uniform float edgeWidth;
uniform float refraction;

float radiusOf(float2 p, float4 r) {
    if (p.x >= 0.0) {
        if (p.y <= 0.0) return r.y;
        return r.z;
    }
    if (p.y <= 0.0) return r.x;
    return r.w;
}

float sdRoundRect(float2 p, float2 halfSize, float4 r) {
    float rad = radiusOf(p, r);
    float2 q = abs(p) - (halfSize - float2(rad));
    return length(max(q, float2(0.0))) + min(max(q.x, q.y), 0.0) - rad;
}

float luma(float3 c) {
    return dot(c, float3(0.2126, 0.7152, 0.0722));
}

half4 main(float2 coord) {
    half4 base = content.eval(coord);
    if (energy <= 0.001) return base;

    float2 halfSize = max(size * 0.5, float2(1.0));
    float2 p = coord - halfSize;
    float sd = sdRoundRect(p, halfSize, radii);
    if (sd >= 0.0) return base;

    float depth = -sd;
    float edge = max(edgeWidth, 0.5);
    float band = 1.0 - smoothstep(0.0, edge, depth);
    if (band <= 0.001) return base;

    // SDF 差分求向外法线，比解析梯度在圆角接缝处更稳。
    float eps = 1.0;
    float2 n = float2(
        sdRoundRect(p + float2(eps, 0.0), halfSize, radii) - sdRoundRect(p - float2(eps, 0.0), halfSize, radii),
        sdRoundRect(p + float2(0.0, eps), halfSize, radii) - sdRoundRect(p - float2(0.0, eps), halfSize, radii)
    );
    n = normalize(n + float2(0.0001, 0.0001));

    // 1) 边带内向内折射，R/G/B 径向错位得到轻微色散。
    float push = refraction * band * band;
    float2 inner = coord - n * push;
    float spread = push * dispersion;
    float3 refracted = float3(
        float(content.eval(inner - n * spread).r),
        float(content.eval(inner).g),
        float(content.eval(inner + n * spread).b)
    );

    // 2) 更靠内一层的局部亮度：驱动对比增益与边光冷暖。
    float2 probeAt = clamp(coord - n * (edge * 1.6), float2(0.0), size);
    half4 probe = content.eval(probeAt);
    float innerLuma = luma(float3(float(probe.r), float(probe.g), float(probe.b)));
    float gain = 1.0 + (0.10 + 0.10 * (1.0 - innerLuma)) * energy * band;
    refracted = clamp((refracted - float3(0.5)) * gain + float3(0.5), float3(0.0), float3(1.0));

    float3 baseRgb = float3(float(base.r), float(base.g), float(base.b));
    float3 color = mix(baseRgb, refracted, band * (0.55 + 0.35 * energy));

    // 3) 左上主光 + 沿对角线流动的柔光带，只加在边带上。
    float3 rimTint = mix(float3(0.78, 0.89, 1.0), float3(1.0, 0.975, 0.94), smoothstep(0.15, 0.85, innerLuma));
    float2 lightDir = normalize(float2(-0.55, -0.85));
    float rim = pow(clamp(dot(n, lightDir), 0.0, 1.0), 1.35);
    float extent = max(size.x * 0.76 + size.y * 0.65, 1.0);
    float sweep = 0.5 + (p.x * 0.76 + p.y * 0.65) / extent;
    float t = fract(time);
    float turn = smoothstep(0.0, 0.18, t) * (1.0 - smoothstep(0.82, 1.0, t));
    float bandPos = mix(-0.25, 1.15, t);
    float delta = (sweep - bandPos) / 0.11;
    float spot = exp(-delta * delta) * turn;
    float rimAmt = band * band * energy;
    float light = rimAmt * (rim * (0.16 + 0.12 * dark) + flow * spot * (0.18 + 0.16 * rim));
    color = clamp(color + rimTint * light, float3(0.0), float3(1.0));

    // 深色玻璃的边带轻微偏冷提亮，模拟厚玻璃对暗背景的染色。
    float darkLift = (1.0 - smoothstep(0.0, 0.55, innerLuma)) * dark * energy * band * band;
    color = clamp(color + float3(0.05, 0.075, 0.11) * darkLift, float3(0.0), float3(1.0));

    return half4(half3(color), base.a);
}
"""

// ---------------------------------------------------------------------------------------------
// 4) API < 33 与异常时的 Compose 渐变降级
// ---------------------------------------------------------------------------------------------

/**
 * 不用任何 API 33 类型：圆角描边叠一层左上亮、右下淡的线性渐变（Plus 混合），
 * 再从外轮廓减去内轮廓得到边环，在环内画一条随时间横移的柔光带。
 * 没有真实背景采样/色散/折射，只保留"边光呼吸 + 沿边流光"的视觉语言。
 */
private fun DrawScope.drawFlGlassRim(
    radiiPx: FloatArray,
    dark: Boolean,
    energy: Float,
    edgePx: Float,
    flowStrength: Float,
    phase: Float,
) {
    val w = size.width
    val h = size.height
    if (w <= 1f || h <= 1f) return
    val limit = minOf(w, h) * 0.5f
    fun radius(index: Int): Float = radiiPx.getOrElse(index) { 0f }.coerceIn(0f, limit)
    val tl = radius(0)
    val tr = radius(1)
    val br = radius(2)
    val bl = radius(3)

    val outer = Path().apply {
        addRoundRect(
            RoundRect(
                0f, 0f, w, h,
                topLeftCornerRadius = CornerRadius(tl),
                topRightCornerRadius = CornerRadius(tr),
                bottomRightCornerRadius = CornerRadius(br),
                bottomLeftCornerRadius = CornerRadius(bl),
            )
        )
    }
    val e = energy.coerceIn(0f, 1.5f)
    val rimLight = if (dark) Color(0xFFCFE4FF) else Color.White

    // 1) 静态边光：左上亮、右上中、下缘淡。
    drawPath(
        path = outer,
        brush = Brush.linearGradient(
            colors = listOf(
                rimLight.copy(alpha = 0.32f * e),
                rimLight.copy(alpha = 0.10f * e),
                Color.Transparent,
                rimLight.copy(alpha = 0.12f * e),
            ),
            start = Offset(0f, 0f),
            end = Offset(w, h),
        ),
        style = Stroke(width = 1.2.dp.toPx()),
        blendMode = BlendMode.Plus,
    )

    // 2) 流动柔光带：只在边环内可见，避免扫过中心文字。
    val flow = flowStrength.coerceIn(0f, 1f)
    if (flow <= 0.001f || e <= 0.001f) return
    val t = phase.coerceIn(0f, 1f)
    val turn = sin(PI * t).toFloat().coerceIn(0f, 1f)
    if (turn <= 0.001f) return
    val band = edgePx.coerceIn(1.5f, limit * 0.5f)
    val inner = Path().apply {
        addRoundRect(
            RoundRect(
                band, band, w - band, h - band,
                topLeftCornerRadius = CornerRadius((tl - band).coerceAtLeast(0f)),
                topRightCornerRadius = CornerRadius((tr - band).coerceAtLeast(0f)),
                bottomRightCornerRadius = CornerRadius((br - band).coerceAtLeast(0f)),
                bottomLeftCornerRadius = CornerRadius((bl - band).coerceAtLeast(0f)),
            )
        )
    }
    val ring = Path().apply { op(outer, inner, PathOperation.Difference) }
    val span = w + h
    val bandCenter = span * (0.10f + 0.80f * t)
    val halfBand = span * 0.085f
    clipPath(ring) {
        drawRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    rimLight.copy(alpha = 0.30f * e * flow * turn),
                    Color.Transparent,
                ),
                start = Offset(bandCenter - halfBand, 0f),
                end = Offset(bandCenter + halfBand, h),
            ),
            blendMode = BlendMode.Plus,
        )
    }
}
