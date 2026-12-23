/* 设置中心静态玻璃载体的按压反馈：只追加绘制与缩放，不接管点击。
 *
 * 列表行、图标砖共用调用方传入的 MutableInteractionSource：
 * - 按下：快速压到预设比例，同时点亮一层主题色调和斜向/径向柔光；
 * - 松手：用 FlGlassMotion.press 弹簧回到 1，带一点轻微膨胀回弹；柔光用 glowOut 慢慢退掉。
 * 缩放和柔光只在 graphicsLayer / draw 阶段读取 Animatable，不触发逐帧重组；
 * 不改 clickable / toggleable 的语义、长按、涟漪与无障碍角色，静态装饰不要调用。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsAccent
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.launch
import kotlin.math.max

/**
 * 三种玻璃载体的按压配方。数值刻意保守：
 * 列表行只缩一点几毫米，图标砖缩小约 8% 后靠弹簧回弹；行/卡片用上亮下淡的斜向高光，图标砖用左上角一点径向柔光。
 *
 * @param pressedScale 按住时目标缩放（小于 1 为压缩，松手弹簧自然过冲到 1 以上一点）
 * @param insetX / insetY 高光相对载体边缘的内缩，列表行借此画成内嵌的小圆角片而不盖住整张卡片
 * @param corner 高光圆角，默认值用于列表行/卡片；图标砖调用时传 tokens.tileCorner
 * @param tintAlpha 主题色调（LocalSettingsAccent.content，缺省用 tokens.primary）的不透明度上限
 * @param sheenAlpha 白色柔光/斜向高光的不透明度上限
 * @param rimAlpha 内沿细亮边的不透明度上限
 */
internal enum class FlGlassPressStyle(
    val pressedScale: Float,
    val insetX: Dp,
    val insetY: Dp,
    val corner: Dp,
    val tintAlpha: Float,
    val sheenAlpha: Float,
    val rimAlpha: Float,
) {
    /** 设置行、开关行、搜索结果行。 */
    Row(
        pressedScale = 0.985f,
        insetX = 2.dp,
        insetY = 2.dp,
        corner = 14.dp,
        tintAlpha = 0.060f,
        sheenAlpha = 0.160f,
        rimAlpha = 0.230f,
    ),

    /** 可点击的大玻璃卡片（如以后的入口卡）；比列表行略深一点，保留回弹。 */
    Card(
        pressedScale = 0.974f,
        insetX = 3.dp,
        insetY = 3.dp,
        corner = 20.dp,
        tintAlpha = 0.055f,
        sheenAlpha = 0.180f,
        rimAlpha = 0.250f,
    ),

    /** 图标砖：整体缩放更明显一些，柔光集中在左上，像玻璃被按亮。 */
    Tile(
        pressedScale = 0.920f,
        insetX = 0.dp,
        insetY = 0.dp,
        corner = 12.dp,
        tintAlpha = 0.075f,
        sheenAlpha = 0.340f,
        rimAlpha = 0.400f,
    ),
}

/**
 * 给玻璃载体追加按压弹性与局部高光。
 *
 * @param enabled 只有当前项真的可点时传 true；被锁住/禁用的行、以及非玻璃风格传 false，此时不注册任何状态与绘制。
 * @param interactionSource 必须与同一容器的 clickable / toggleable 共用，才能读到按下、取消、长按与无障碍触发的 PressInteraction。
 * @param style 按压配方，见 [FlGlassPressStyle]。
 * @param corner 高光圆角，默认取 [style] 的圆角；图标砖传 tokens.tileCorner 贴合自身形状。
 */
@Composable
internal fun Modifier.flGlassPressFeedback(
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    style: FlGlassPressStyle = FlGlassPressStyle.Row,
    corner: Dp = style.corner,
): Modifier {
    if (!enabled) return this
    val motion = rememberSettingsMotionEnabled()
    val tokens = LocalSettingsTokens.current
    val accent = LocalSettingsAccent.current?.content ?: tokens.primary
    val pressed by interactionSource.collectIsPressedAsState()
    val scale = remember { Animatable(1f) }
    val glow = remember { Animatable(0f) }
    // 按下与松开各用一条弹簧、柔光单独淡出；快速连点时 animateTo 从当前值接续，不会跳变。
    LaunchedEffect(pressed, motion) {
        if (!motion) {
            scale.snapTo(if (pressed) style.pressedScale else 1f)
            glow.snapTo(if (pressed) 1f else 0f)
            return@LaunchedEffect
        }
        if (pressed) {
            launch { scale.animateTo(style.pressedScale, FlGlassMotion.lift) }
            launch { glow.animateTo(1f, FlGlassMotion.glowIn) }
        } else {
            launch { scale.animateTo(1f, FlGlassMotion.press) }
            launch { glow.animateTo(0f, FlGlassMotion.glowOut) }
        }
    }
    return this
        .graphicsLayer {
            // 仅在绘制阶段读 Animatable，动画期间不重组页面。
            val s = scale.value
            scaleX = s
            scaleY = s
        }
        .drawWithContent {
            drawContent()
            val g = glow.value.coerceIn(0f, 1f)
            if (g > 0.001f) {
                val left = style.insetX.toPx().coerceAtMost(size.width / 2f)
                val top = style.insetY.toPx().coerceAtMost(size.height / 2f)
                val w = (size.width - left * 2f).coerceAtLeast(1f)
                val h = (size.height - top * 2f).coerceAtLeast(1f)
                val radius = CornerRadius(corner.toPx().coerceAtMost(minOf(w, h) / 2f))
                val origin = Offset(left, top)
                val area = Size(w, h)

                // 色调响应：按下时薄薄染上一层当前分组色，深色模式提亮、浅色模式加深一点，不盖住文字。
                drawRoundRect(
                    color = accent.copy(alpha = style.tintAlpha * g),
                    topLeft = origin,
                    size = area,
                    cornerRadius = radius,
                )
                // 局部高光：图标砖是左上角径向亮点；行与卡片是从左上斜向右下淡出的白色柔光。
                if (style == FlGlassPressStyle.Tile) {
                    val sheen = if (tokens.dark) style.sheenAlpha * g else style.sheenAlpha * 0.9f * g
                    drawRoundRect(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                Color.White.copy(alpha = sheen),
                                Color.White.copy(alpha = sheen * 0.38f),
                                Color.Transparent,
                            ),
                            center = Offset(left + w * 0.30f, top + h * 0.22f),
                            radius = max(w, h) * 0.92f,
                        ),
                        topLeft = origin,
                        size = area,
                        cornerRadius = radius,
                    )
                } else {
                    val sheen = style.sheenAlpha * g * (if (tokens.dark) 0.72f else 1f)
                    drawRoundRect(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                Color.White.copy(alpha = sheen),
                                Color.White.copy(alpha = sheen * 0.28f),
                                Color.Transparent,
                            ),
                            start = origin,
                            end = Offset(left + w * 0.82f, top + h),
                        ),
                        topLeft = origin,
                        size = area,
                        cornerRadius = radius,
                    )
                }
                // 内沿细亮边：比纯白更贴玻璃，左上是主题提亮，右下收回到几乎看不见。
                val rimWidth = 0.8.dp.toPx()
                val glowLight = lerp(accent, Color.White, if (tokens.dark) 0.55f else 0.35f)
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            glowLight.copy(alpha = style.rimAlpha * g),
                            Color.White.copy(alpha = style.rimAlpha * 0.46f * g),
                            Color.Transparent,
                        ),
                        start = origin,
                        end = Offset(left + w, top + h),
                    ),
                    topLeft = origin,
                    size = area,
                    cornerRadius = radius,
                    style = Stroke(width = rimWidth),
                )
            }
        }
}
