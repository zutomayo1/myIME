/* Qyin Liquid Glass 2.0 integration for Zuto settings (MIT, see com/qyin/liquidglass/LICENSE-MIT) */
package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import android.graphics.Canvas as AndroidCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.toArgb
import com.kingzcheung.xime.settings.QyinGlassConfig
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.qyin.liquidglass.GlassLens
import com.qyin.liquidglass.GlassStyle
import com.qyin.liquidglass.compose.GlassButton
import com.qyin.liquidglass.compose.GlassSwitch

/**
 * 当前生效的液态玻璃参数状态，由 SettingsStyleHost 提供。
 * 以 State 形式下发，轻量玻璃表面在绘制阶段读取并在需要时重绘，避免拖动滑条时整页重组。
 */
val LocalQyinGlassConfigState = staticCompositionLocalOf<State<QyinGlassConfig>> { mutableStateOf(QyinGlassConfig()) }

/**
 * 拖动滑条时的实时预览参数，只在「液态玻璃效果」页的预览区读取；
 * 正式界面仍读 [LocalQyinGlassConfigState]，松手提交后一次性更新，避免拖动时整页玻璃重绘。
 */
val LocalQyinGlassPreviewConfigState = staticCompositionLocalOf<State<QyinGlassConfig>> { mutableStateOf(QyinGlassConfig()) }

/** 更新液态玻璃参数：第二个参数为 true 时同时写入偏好（拖动中只更新内存，松手再保存）。 */
val LocalQyinGlassApply = staticCompositionLocalOf<(QyinGlassConfig, Boolean) -> Unit> { { _, _ -> } }

/**
 * 青音液态玻璃 2.0 在设置中心的统一配置：
 * 反光类型、透明度、磨砂、厚度、折射与弹性/拉伸/跟随/回弹都来自 [LocalQyinGlassConfigState]；
 * 玻璃常驻显示（PERSISTENT）。系统开启「减少动态效果」或动画时长为 0 时，GlassStyle.reduced() 会自动关闭弹性位移与追光。
 */
@Composable
internal fun rememberQyinStyle(
    accent: Color = MaterialTheme.colorScheme.primary,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
): GlassStyle {
    val config = LocalQyinGlassConfigState.current.value
    return remember(accent, foreground, config) {
        GlassStyle().apply {
            reflection = when (config.reflection) {
                QyinGlassConfig.REFLECTION_SOFT -> GlassStyle.Reflection.SOFT
                QyinGlassConfig.REFLECTION_SUBTLE -> GlassStyle.Reflection.SUBTLE
                else -> GlassStyle.Reflection.CRYSTAL
            }
            appearance = GlassStyle.Appearance.PERSISTENT
            quality = GlassStyle.Quality.AUTO
            opacity = config.opacity
            frost = config.frost
            thickness = config.thickness
            refraction = config.refraction
            elasticity = config.elasticity
            stretch = config.stretch
            follow = config.follow
            release = config.release
            this.accent = accent.toArgb()
            this.foreground = foreground.toArgb()
            highlight = true
        }
    }
}

/**
 * 用当前表面底色作为青音镜片的背景采样：玻璃按真实底色折射并保留清晰的前景文字。
 * 标记为纯色背景后，GlassLens 只在颜色或尺寸变化时重建采样位图，动画期间不再逐帧改写被采样的纹理，
 * 避免部分 GPU 驱动/转译层采样到半上传纹理导致底栏闪烁。
 */
private class QyinSolidBackdrop(private val argb: Int) : GlassLens.Backdrop, GlassLens.Solid {
    override fun draw(canvas: AndroidCanvas) { canvas.drawColor(argb) }
    override fun solidColor(): Int = argb
}

@Composable
internal fun rememberQyinBackdrop(color: Color): GlassLens.Backdrop {
    val argb = color.toArgb()
    return remember(argb) { QyinSolidBackdrop(argb) }
}

/**
 * 设置里所有开关的统一入口：换成青音 GlassSwitch。
 * 保留 Material3 Switch 的调用签名、真实 checked 状态、读屏语义与键盘（空格/回车）支持；
 * 配色沿用原颜色：选中轨道取 checkedTrackColor，滑块取 checkedThumbColor，禁用时整颗淡出。
 */
@Composable
internal fun GlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val active = enabled && onCheckedChange != null
    val accent = if (colors.checkedTrackColor == Color.Unspecified) {
        MaterialTheme.colorScheme.primary
    } else colors.checkedTrackColor
    val foreground = if (colors.checkedThumbColor == Color.Unspecified) {
        MaterialTheme.colorScheme.onPrimary
    } else colors.checkedThumbColor
    val style = rememberQyinStyle(accent = accent, foreground = foreground)
    val backdrop = rememberQyinBackdrop(LocalSettingsTokens.current.card)
    GlassSwitch(
        checked = checked,
        onCheckedChange = { if (onCheckedChange != null) onCheckedChange(it) },
        modifier = modifier.graphicsLayer { alpha = if (active) 1f else 0.42f },
        enabled = active,
        style = style,
        backdrop = backdrop,
    )
}

/** 设置页的主要操作胶囊：青音 GlassButton，保留原点击与长按语义。 */
@Composable
internal fun QyinCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
    backdropColor: Color = LocalSettingsTokens.current.card,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val style = rememberQyinStyle(accent = accent, foreground = foreground)
    val backdrop = rememberQyinBackdrop(backdropColor)
    GlassButton(
        onClick = onClick,
        modifier = modifier.graphicsLayer { alpha = if (enabled) 1f else 0.48f },
        enabled = enabled,
        style = style,
        backdrop = backdrop,
        onLongClick = onLongClick,
        content = content,
    )
}
