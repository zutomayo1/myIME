/* 设置中心的 GooSurface：把相邻的圆形 / 胶囊用粘液颈部融合成一张连续表面。
 *
 * 几何思路移植自 FlClash/prism_ui 的 lib/goo.dart（GPL-3.0，见 GooGeometry）：
 * 相邻胶囊的相向端半圆之间，按两胶囊的间距生成一条由粗变细的颈部；间距超过混合半径后
 * 颈部自然消失。这里不搬 Flutter 的 SDF 多边形采样，而是用圆端切线与三次贝塞尔
 * 直接构造颈部，再与各胶囊的 roundRect 轮廓做 Path 并集；全程是 Compose Path，无 RenderScript。
 *
 * 公开给设置页复用的入口：
 * - FlGooSurface：底层表面，传入若干 FlGooBlob（像素矩形），Tint 或 Glass 两种材质；
 * - FlGooSegmented：已接好的可切换分段控件，选中胶囊滑动时带滞后拖尾液滴，靠颈部相连；
 * - FlGooDemo：独立演示（玻璃 + 彩色两种风格），可直接放进设置页做手工验收。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop
import com.kyant.backdrop.drawBackdrop
import com.kyant.backdrop.effects.blur
import com.kyant.backdrop.effects.colorControls
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/** 组成 GooSurface 的一滴“粘液”：像素坐标下的矩形 + 圆角。默认取胶囊圆角（短边一半）。 */
@Immutable
internal data class FlGooBlob(
    val rect: Rect,
    val corner: Float = minOf(rect.width, rect.height) * 0.5f,
)

/** 表面材质：Tint 为纯色/主题色填充，Glass 为 Kyant Backdrop 模糊玻璃 + 内沿高光。 */
internal enum class FlGooStyle { Tint, Glass }

/** 粘液几何：圆角矩形主体 + 相邻胶囊之间的三次贝塞尔颈部。全部为纯函数，方便单帧重算。 */
internal object FlGooGeometry {
    /** 颈部最大张角（弧度）：两胶囊相接的瞬间肩部最宽。 */
    private const val MAX_ANGLE = 0.9599f // 55°

    /** 切线长度相对端圆半径的比例：控制颈部收腰的深浅。 */
    private const val TANGENT = 0.82f

    /**
     * 把 [blobs] 融合成一条轮廓。相邻两项之间尝试生成颈部；
     * 只有圆端胶囊（corner ≈ 短边一半）且相向端间距小于 [blend] 时才连接。
     */
    fun outline(blobs: List<FlGooBlob>, blend: Float): Path {
        var shape = Path()
        for (blob in blobs) {
            if (blob.rect.width <= 0f || blob.rect.height <= 0f) continue
            val r = blob.corner.coerceIn(0f, minOf(blob.rect.width, blob.rect.height) * 0.5f)
            shape.addRoundRect(RoundRect(blob.rect, CornerRadius(r, r)))
        }
        if (blobs.size < 2 || blend <= 0f) return shape
        for (index in 1 until blobs.size) {
            val neck = neck(blobs[index - 1], blobs[index], blend) ?: continue
            val merged = Path()
            if (merged.op(shape, neck, PathOperation.Union)) {
                shape = merged
            } else {
                shape.addPath(neck)
            }
        }
        return shape
    }

    /**
     * 两胶囊之间的颈部。以相向端半圆的圆心连线为轴：顶部轮廓从 A 的右肩沿圆切线离开，
     * 经两个控制点收腰后沿切线切回 B 的左肩；底部镜像。切线连续，填充后与两端胶囊无缝并集。
     */
    private fun neck(a: FlGooBlob, b: FlGooBlob, blend: Float): Path? {
        val ra = minOf(a.rect.width, a.rect.height) * 0.5f
        val rb = minOf(b.rect.width, b.rect.height) * 0.5f
        if (ra <= 0f || rb <= 0f) return null
        // 只对圆端胶囊造颈；普通圆角矩形保持各自独立的 roundRect。
        if (a.corner < ra - 0.75f || b.corner < rb - 0.75f) return null
        val dx = b.rect.center.x - a.rect.center.x
        val dy = b.rect.center.y - a.rect.center.y
        if (abs(dx) < 0.01f && abs(dy) < 0.01f) return null

        // 取彼此相向的那一端半圆圆心：横向相邻取左右端，纵向相邻取上下端。
        val ca: Offset
        val cb: Offset
        if (abs(dx) >= abs(dy)) {
            if (dx > 0f) {
                ca = Offset(a.rect.right - ra, a.rect.center.y)
                cb = Offset(b.rect.left + rb, b.rect.center.y)
            } else {
                ca = Offset(a.rect.left + ra, a.rect.center.y)
                cb = Offset(b.rect.right - rb, b.rect.center.y)
            }
        } else {
            if (dy > 0f) {
                ca = Offset(a.rect.center.x, a.rect.bottom - ra)
                cb = Offset(b.rect.center.x, b.rect.top + rb)
            } else {
                ca = Offset(a.rect.center.x, a.rect.top + ra)
                cb = Offset(b.rect.center.x, b.rect.bottom - rb)
            }
        }
        val vx = cb.x - ca.x
        val vy = cb.y - ca.y
        val distance = kotlin.math.sqrt(vx * vx + vy * vy)
        if (distance < 0.001f) return null
        val gap = distance - ra - rb
        // 间距达到混合半径时颈部已收成一条线；重度重叠时并集本身已足够圆润，不再加料。
        if (gap >= blend || gap < -minOf(ra, rb) * 0.45f) return null

        // s=1 表示刚好相接（颈肩最宽），s→0 表示即将断开（收成细丝）。
        val s = (1f - gap / blend).coerceIn(0f, 1f)
        if (s <= 0.001f) return null
        val phi = MAX_ANGLE * s.pow(0.65f)
        val sinPhi = sin(phi)
        val cosPhi = cos(phi)
        val ux = vx / distance
        val uy = vy / distance
        // 法线 n = (-uy, ux)，顶部在 -n 一侧。
        val nx = -uy
        val ny = ux
        fun point(cx: Float, cy: Float, along: Float, normal: Float): Offset =
            Offset(cx + ux * along + nx * normal, cy + uy * along + ny * normal)

        val ta = ra * sinPhi * TANGENT
        val tb = rb * sinPhi * TANGENT

        val aTop = point(ca.x, ca.y, ra * cosPhi, -ra * sinPhi)
        val bTop = point(cb.x, cb.y, -rb * cosPhi, -rb * sinPhi)
        val aTopCtrl = point(aTop.x, aTop.y, ta * sinPhi, ta * cosPhi)
        val bTopCtrl = point(bTop.x, bTop.y, -tb * sinPhi, tb * cosPhi)

        val aBottom = point(ca.x, ca.y, ra * cosPhi, ra * sinPhi)
        val bBottom = point(cb.x, cb.y, -rb * cosPhi, rb * sinPhi)
        val aBottomCtrl = point(aBottom.x, aBottom.y, ta * sinPhi, -ta * cosPhi)
        val bBottomCtrl = point(bBottom.x, bBottom.y, -tb * sinPhi, -tb * cosPhi)

        return Path().apply {
            moveTo(aTop.x, aTop.y)
            cubicTo(aTopCtrl.x, aTopCtrl.y, bTopCtrl.x, bTopCtrl.y, bTop.x, bTop.y)
            // 两端用直线在圆内闭合，直线段被胶囊本体覆盖，并集只留下上下两段贝塞尔颈部。
            lineTo(bBottom.x, bBottom.y)
            cubicTo(bBottomCtrl.x, bBottomCtrl.y, aBottomCtrl.x, aBottomCtrl.y, aBottom.x, aBottom.y)
            close()
        }
    }
}

/** 把动态 Goo 轮廓交给 Backdrop 作为裁剪 Shape；每次取轮廓都重新计算，保证动画逐帧贴合。 */
private class FlGooShape(private val build: () -> Path) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline =
        Outline.Generic(build())
}

/**
 * 液态融合表面：在 [modifier] 对应的区域内绘制 [blobs] 的融合轮廓，[content] 叠在玻璃之上。
 *
 * @param blobs 组成表面的圆形/胶囊，像素坐标以本组件左上角为原点；顺序即尝试连接的相邻顺序。
 * @param style Tint 主题色实心；Glass 用 Kyant Backdrop 的 blur/colorControls 绘制半透明玻璃。
 * @param color Tint 填充色，默认主题主色；同时作为 Glass 的折射点缀色。
 * @param fill Glass 覆色基底，默认当前设置卡片色。
 * @param neck 两个胶囊相距小于该值时仍会拉出粘液颈部。
 * @param shadow 是否在轮廓外投柔和阴影。
 */
@Composable
internal fun FlGooSurface(
    blobs: List<FlGooBlob>,
    modifier: Modifier = Modifier,
    style: FlGooStyle = FlGooStyle.Glass,
    color: Color? = null,
    fill: Color? = null,
    dark: Boolean? = null,
    neck: Dp = 24.dp,
    shadow: Boolean = true,
    content: @Composable BoxScope.() -> Unit = {},
) {
    val tokens = LocalSettingsTokens.current
    val isDark = dark ?: tokens.dark
    val tintColor = color ?: tokens.primary
    val glassFill = fill ?: tokens.card
    val neckPx = with(LocalDensity.current) { neck.toPx() }

    // 每块 GooSurface 自己的可控底图（与设置中心其他玻璃同源），不是抓屏。
    val paints = remember(isDark) {
        // 分段/按钮的液态材质同样不预染蓝紫，保持暖中性玻璃本色。
        val neutral = if (isDark) Color(0xFF1B1B1A) else Color(0xFFF5F3EF)
        val cool = if (isDark) Color(0xFF242321) else Color(0xFFEAE7E1)
        val blue = if (isDark) Color(0xFF292724) else Color(0xFFE2DED6)
        val violet = if (isDark) Color(0xFF2D2B28) else Color(0xFFEDE8E0)
        Triple(cool, blue, violet)
    }
    val gradient: DrawScope.() -> Unit = remember(paints) {
        {
            val (cool, blue, violet) = paints
            drawRect(
                brush = Brush.linearGradient(
                    colors = listOf(cool, blue, violet),
                    start = Offset(-size.width * 0.12f, -size.height * 0.18f),
                    end = Offset(size.width * 1.08f, size.height * 1.12f),
                ),
            )
        }
    }
    val backdrop = rememberCanvasBackdrop(gradient)

    val shadowModifier = if (shadow) {
        Modifier.drawBehind {
            val path = FlGooGeometry.outline(blobs, neckPx)
            if (!path.isEmpty) {
                drawFlPathShadow(
                    path = path,
                    blurPx = 16.dp.toPx(),
                    offsetY = 6.dp.toPx(),
                    color = Color.Black.copy(alpha = if (isDark) 0.34f else 0.16f),
                )
            }
        }
    } else {
        Modifier
    }

    val fillModifier = if (style == FlGooStyle.Glass) {
        // Backdrop 的 shape 只给稳定矩形，真正可见轮廓由每帧 clipPath 决定。
        // 直接把随动画变化的通用 Outline 交给 drawBackdrop 会被图层缓存，切换档位后旧胶囊留在原地。
        Modifier.drawWithContent {
            val path = FlGooGeometry.outline(blobs, neckPx)
            clipPath(path) {
                this@drawWithContent.drawContent()
            }
        }.drawBackdrop(
            backdrop = backdrop,
            shape = { RectangleShape },
            effects = {
                colorControls(
                    brightness = if (isDark) 0f else 0.015f,
                    contrast = 1.02f,
                    saturation = if (isDark) 0.97f else 0.95f,
                )
                blur(13.dp.toPx())
            },
            highlight = null,
            shadow = null,
            innerShadow = null,
            onDrawSurface = {
                drawRect(glassFill.copy(alpha = if (isDark) 0.46f else 0.50f))
            },
        )
    } else {
        Modifier.drawBehind {
            val path = FlGooGeometry.outline(blobs, neckPx)
            if (!path.isEmpty) {
                val lit = Color(
                    red = tintColor.red + (1f - tintColor.red) * 0.22f,
                    green = tintColor.green + (1f - tintColor.green) * 0.22f,
                    blue = tintColor.blue + (1f - tintColor.blue) * 0.22f,
                    alpha = 1f,
                )
                drawPath(
                    path = path,
                    brush = Brush.linearGradient(
                        colors = listOf(lit.copy(alpha = 0.98f), tintColor.copy(alpha = 0.93f)),
                        start = Offset.Zero,
                        end = Offset(size.width, size.height),
                    ),
                )
            }
        }
    }

    Box(
        modifier = modifier
            .then(shadowModifier)
            .then(fillModifier)
            // 内沿高光与渐变描边画在填充之上、内容之下；轮廓每帧由 blobs 重算。
            .drawWithContent {
                val path = FlGooGeometry.outline(blobs, neckPx)
                if (!path.isEmpty) {
                    drawFlGlassFinish(
                        path = path,
                        bounds = Rect(Offset.Zero, size),
                        thickness = 1f,
                        dark = isDark || style == FlGooStyle.Tint,
                        // Glass 受光保持暖白中性；只有 Tint 实心样式用主题色描边，避免蓝色主色染蓝整颗玻璃。
                        accent = if (style == FlGooStyle.Glass) Color(0xFFFFFBF2) else tintColor,
                    )
                }
                drawContent()
            },
        content = content,
    )
}

/** 拖尾液滴的弹簧：比选中胶囊的 travel 更软，先被拉长成颈，再被主体吸回去。 */
private val GooTrailSpring = spring<Float>(dampingRatio = 0.76f, stiffness = 170f)

/**
 * 可切换的液态分段控件：选中胶囊用 FlGlassMotion.travel 滑到新档位，尾随液滴稍慢，
 * 两者拉开时由 FlGooSurface 长出粘液颈部；追上后重新融为一颗胶囊。
 * 每格保留 selectable(role = Tab) 语义，禁用态与系统“关闭动画”均可用。
 *
 * @param options 每档文字，至少一项。
 * @param selected 当前档位下标，越界时夹到合法范围。
 * @param onSelect 点击其他档位时回调；重复点击当前档不会触发。
 */
@Composable
internal fun FlGooSegmented(
    options: List<String>,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    style: FlGooStyle = FlGooStyle.Glass,
    enabled: Boolean = true,
    enabledAt: (Int) -> Boolean = { true },
    slotModifier: (Int) -> Modifier = { Modifier },
) {
    if (options.isEmpty()) return
    val count = options.size
    val safeSelected = selected.coerceIn(0, count - 1)
    val tokens = LocalSettingsTokens.current
    val motion = rememberSettingsMotionEnabled()
    val target = safeSelected.toFloat()
    val core by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motion) FlGlassMotion.travel else snapSpring(),
        label = "fl-goo-core",
    )
    val trail by animateFloatAsState(
        targetValue = target,
        animationSpec = if (motion) GooTrailSpring else snapSpring(),
        label = "fl-goo-trail",
    )
    var surfaceSize by remember { mutableStateOf(IntSize.Zero) }
    val density = LocalDensity.current
    val insetPx = with(density) { 4.dp.toPx() }
    val gapPx = with(density) { 2.dp.toPx() }
    val shape = RoundedCornerShape(24.dp)
    val trackColor = if (tokens.dark) Color.White.copy(alpha = 0.065f) else Color.Black.copy(alpha = 0.055f)

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(shape)
            .background(trackColor, shape)
            .onSizeChanged { surfaceSize = it },
    ) {
        if (surfaceSize.width > 0 && surfaceSize.height > 0) {
            val cell = (surfaceSize.width - insetPx * 2f) / count
            val pillWidth = (cell - gapPx * 2f).coerceAtLeast(1f)
            val pillHeight = (surfaceSize.height - insetPx * 2f).coerceAtLeast(1f)
            fun pill(position: Float): Rect {
                val cx = insetPx + cell * (position + 0.5f)
                return Rect(cx - pillWidth / 2f, insetPx, cx + pillWidth / 2f, insetPx + pillHeight)
            }

            val coreRect = pill(core)
            // 尾滴更小，静止时完全藏在主体里；被拉开时从主体后方探出并被颈部连接。
            val trailWidth = pillWidth * 0.64f
            val trailHeight = pillHeight * 0.68f
            val trailCenter = pill(trail).center
            val trailRect = Rect(
                trailCenter.x - trailWidth / 2f,
                trailCenter.y - trailHeight / 2f,
                trailCenter.x + trailWidth / 2f,
                trailCenter.y + trailHeight / 2f,
            )
            FlGooSurface(
                blobs = listOf(FlGooBlob(coreRect), FlGooBlob(trailRect)),
                modifier = Modifier.matchParentSize(),
                style = style,
                color = tokens.primary,
                fill = tokens.card,
                dark = tokens.dark,
                neck = 24.dp,
            )
        }
        Row(modifier = Modifier.fillMaxSize(), verticalAlignment = Alignment.CenterVertically) {
            options.forEachIndexed { index, label ->
                val on = index == safeSelected
                val itemEnabled = enabled && enabledAt(index)
                val interaction = remember(index) { MutableInteractionSource() }
                val labelColor = when {
                    !itemEnabled -> tokens.onSurfaceVariant.copy(alpha = 0.45f)
                    style == FlGooStyle.Tint && on -> tokens.onPrimary
                    on -> tokens.primary
                    else -> tokens.onSurfaceVariant
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .selectable(
                            selected = on,
                            enabled = itemEnabled,
                            role = Role.Tab,
                            interactionSource = interaction,
                            indication = null,
                            onClick = { if (!on) onSelect(index) },
                        )
                        .then(slotModifier(index)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = labelColor,
                        fontSize = 13.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 独立演示组件：上下两排（Backdrop 玻璃选中态 + 主题色选中态），各自可点、可拖动进度验收粘液颈。
 * 仅用于预览/设置页联调，不读写任何设置项；业务接入用 [FlGooSegmented] 或 [FlGooSurface]。
 */
@Composable
internal fun FlGooDemo(modifier: Modifier = Modifier) {
    var glassIndex by remember { mutableIntStateOf(1) }
    var tintIndex by remember { mutableIntStateOf(0) }
    Column(modifier = modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
        FlGooSegmented(
            options = listOf("轻快", "标准", "沉稳"),
            selected = glassIndex,
            onSelect = { glassIndex = it },
            modifier = Modifier.fillMaxWidth(),
            style = FlGooStyle.Glass,
        )
        Spacer(Modifier.height(14.dp))
        FlGooSegmented(
            options = listOf("左", "中", "右"),
            selected = tintIndex,
            onSelect = { tintIndex = it },
            modifier = Modifier.fillMaxWidth(),
            style = FlGooStyle.Tint,
        )
    }
}
