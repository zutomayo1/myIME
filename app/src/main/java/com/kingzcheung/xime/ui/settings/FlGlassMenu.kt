/* FlClash 风格的锚点下拉菜单包装：设置包内同名 DropdownMenu 保持 Material3 调用签名。
 * 流光/素雅下由 Backdrop 玻璃 + 光学边带替代不透明菜单纸，入场从顶部锚点侧约 0.82 倍
 * 带轻微过冲长出并淡入；收起先缩回淡出约 130ms 再真正移除。普通风格直接透传 Material3。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MenuDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.PopupProperties
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens

@Composable
fun DropdownMenu(
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    offset: DpOffset = DpOffset(0.dp, 0.dp),
    scrollState: ScrollState = rememberScrollState(),
    properties: PopupProperties = PopupProperties(focusable = true),
    shape: Shape = RoundedCornerShape(18.dp),
    containerColor: Color = Color.Unspecified,
    tonalElevation: Dp = 0.dp,
    shadowElevation: Dp = 0.dp,
    border: BorderStroke? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val tokens = LocalSettingsTokens.current
    if (!tokens.glassSurfaces) {
        androidx.compose.material3.DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            modifier = modifier,
            offset = offset,
            scrollState = scrollState,
            properties = properties,
            shape = shape,
            containerColor = if (containerColor == Color.Unspecified) MenuDefaults.containerColor else containerColor,
            tonalElevation = tonalElevation,
            shadowElevation = shadowElevation,
            border = border,
            content = content,
        )
        return
    }
    val motion = rememberSettingsMotionEnabled()
    val appear = remember { Animatable(0f) }
    var visible by remember { mutableStateOf(expanded) }
    LaunchedEffect(expanded) {
        if (expanded) {
            visible = true
            appear.snapTo(0f)
            if (motion) appear.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 420f)) else appear.snapTo(1f)
        } else if (visible) {
            if (motion) appear.animateTo(0f, tween(130))
            visible = false
        }
    }
    if (!visible) return
    val menuTint = rememberFlClashMenuTint(tokens.dark)
    val fill = if (containerColor == Color.Unspecified) menuTint else containerColor
    // 真轮廓由 FlGooMenuShape 产生：液滴留锚点、主体胶囊展开并生出粘液颈，最后收为菜单圆角。
    // 不再对最终矩形做 scaleX/scaleY 假生长；这里只保留内容淡入。
    val currentDensity = LocalDensity.current
    // 在组合阶段读取动画值：每帧产生新的 Shape/Outline，Material Surface 与 Backdrop 才会一起重画。
    // 若在 Shape.createOutline 内直接读 Animatable，绘制缓存不会因此失效，轮廓会停在首帧。
    val appearNow = appear.value
    val liveOutline = remember(appearNow, currentDensity) {
        FlGooMenuShape(appearNow, finalCornerDp = 18f, density = currentDensity)
    }
    // 文字不跟玻璃轮廓一起被硬切：等主体轮廓基本成形后再淡入并轻轻上移，避免入场中段出现半截字。
    val contentAlpha = if (motion) ((appearNow - 0.58f) / 0.34f).coerceIn(0f, 1f) else 1f
    // 设置根页面捕获到的真实内容；跨 Window 对齐失败或未挂载时自动用主题渐变。
    val realPopupBackdrop = rememberFlGlassOverlayBackdrop(LocalFlGlassOverlayCapture.current, visible)
    val animated = modifier
        // FlClash LiquidGlassRim.menu：外层加光而非白膜，随液滴长成同步渐强。
        .flClashRimShine(
            rim = FlClashRim.menu(tokens.dark),
            corner = 18.dp,
            reveal = appearNow,
        )
        // 每帧直接按进度裁剪整层（外部玻璃背景 + 内部菜单内容）。Backdrop 本身用稳定的圆角
        // 玻璃路径生成材质，这里只决定最终显示哪些像素；因此不需要自定义 Surface Outline，
        // 也不会出现通用 Outline 被 RenderNode 缓存为成长中胶囊的问题。
        .drawWithContent {
            val outline = liveOutline.pathFor(size, this)
            clipPath(outline) {
                this@drawWithContent.drawContent()
            }
        }
        .backdropGlass(
            fill = fill,
            dark = tokens.dark,
            kind = BackdropGlassKind.Menu,
            corner = 18.dp,
            floating = true,
            tintAlphaBoost = 1.05f,
            backdropOverride = realPopupBackdrop,
        )
    androidx.compose.material3.DropdownMenu(
        expanded = true,
        onDismissRequest = onDismissRequest,
        modifier = animated,
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = RectangleShape,
        containerColor = Color.Transparent,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
        content = {
            Column(Modifier.graphicsLayer {
                alpha = contentAlpha
                translationY = (1f - contentAlpha) * 5.dp.toPx()
            }) {
                this@DropdownMenu.content()
            }
        },
    )
}
