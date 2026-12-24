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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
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
    val fill = if (containerColor == Color.Unspecified) tokens.card else containerColor
    // 锚点处长出时圆角更饱满（30dp），回弹后收为菜单的 18dp。
    val cornerDp = (30f - 12f * appear.value.coerceIn(0f, 1.08f)).coerceIn(17f, 30f).dp
    val liveShape = RoundedCornerShape(cornerDp)
    val animated = modifier
        .graphicsLayer {
            val p = appear.value.coerceIn(0f, 1.1f)
            val s = 0.82f + 0.18f * p
            scaleX = s
            scaleY = s
            alpha = if (motion) p.coerceIn(0f, 1f) else 1f
            transformOrigin = TransformOrigin(1f, 0f)
            // 从顶部锚点略上方 8dp 落下并回弹，像从触发项长出。
            translationY = (1f - p.coerceIn(0f, 1f)) * -8.dp.toPx()
        }
        .backdropGlass(
            fill = fill,
            dark = tokens.dark,
            kind = BackdropGlassKind.Surface,
            corner = cornerDp,
            floating = true,
            tintAlphaBoost = 1.05f,
        )
    androidx.compose.material3.DropdownMenu(
        expanded = true,
        onDismissRequest = onDismissRequest,
        modifier = animated,
        offset = offset,
        scrollState = scrollState,
        properties = properties,
        shape = liveShape,
        containerColor = Color.Transparent,
        tonalElevation = tonalElevation,
        shadowElevation = shadowElevation,
        border = border,
        content = content,
    )
}
