/* 设置中心里基于 Kyant Backdrop 的交互控件：开关、胶囊按钮、分段选择、步进滑条。
 * 全部保留 Material 的读屏语义、键盘/触摸可操作性与禁用态；不再依赖 Qyin 的 Glass* 控件。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens

/**
 * 设置中心默认风格（流光 / 素雅）的玻璃开关。
 * 轨道是 Backdrop 胶囊玻璃，圆形滑块用主题的 checkedThumbColor；状态、读屏与切换语义由 toggleable 提供。
 */
@Composable
internal fun BackdropGlassSwitch(
    checked: Boolean,
    onCheckedChange: ((Boolean) -> Unit)?,
    modifier: Modifier = Modifier,
    thumbContent: (@Composable () -> Unit)? = null,
    enabled: Boolean = true,
    colors: SwitchColors = SwitchDefaults.colors(),
    interactionSource: MutableInteractionSource? = null,
) {
    val active = enabled && onCheckedChange != null
    val tokens = LocalSettingsTokens.current
    val accent = colors.checkedTrackColor.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.primary
    val checkedThumb = colors.checkedThumbColor.takeUnless { it == Color.Unspecified } ?: MaterialTheme.colorScheme.onPrimary
    val uncheckedThumb = colors.uncheckedThumbColor.takeUnless { it == Color.Unspecified } ?: tokens.onSurfaceVariant
    val source = interactionSource ?: remember { MutableInteractionSource() }
    val offset by animateDpAsState(
        targetValue = if (checked) 22.dp else 2.dp,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 780f),
        label = "backdrop-switch-thumb",
    )
    val thumbColor by animateColorAsState(
        targetValue = if (checked) checkedThumb else uncheckedThumb,
        label = "backdrop-switch-thumb-color",
    )
    val trackFill = if (checked) accent else tokens.outlineVariant
    Box(
        modifier = modifier
            .size(width = 52.dp, height = 32.dp)
            .alpha(if (active) 1f else 0.42f)
            .toggleable(
                value = checked,
                enabled = active,
                role = Role.Switch,
                interactionSource = source,
                onValueChange = { onCheckedChange?.invoke(it) },
            )
            .backdropGlass(
                fill = trackFill,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 16.dp,
                tintAlphaBoost = if (checked) 1.28f else 1.1f,
            ),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .offset(x = offset)
                .size(28.dp)
                .shadow(elevation = 1.5.dp, shape = CircleShape, clip = false)
                .background(thumbColor, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (thumbContent != null) thumbContent()
        }
    }
}

/**
 * 设置中心的主操作胶囊（首次向导、推荐配置、打字统计、键盘设置底部的「显示键盘」等）。
 * 点击、长按与禁用态保持 Material 语义；按下时轻微缩到 0.975，松手回弹，替代旧库的弹性形变。
 */
@Composable
internal fun BackdropCapsuleButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    accent: Color = MaterialTheme.colorScheme.primary,
    foreground: Color = MaterialTheme.colorScheme.onSurface,
    backdropColor: Color = LocalSettingsTokens.current.card,
    onLongClick: (() -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    val tokens = LocalSettingsTokens.current
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 720f),
        label = "backdrop-button-press",
    )
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier = modifier
            .alpha(if (enabled) 1f else 0.48f)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .backdropGlass(
                fill = backdropColor,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 28.dp,
                floating = true,
                tintAlphaBoost = 1.08f,
            )
            .clip(shape)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickableCompat(
                        enabled = enabled,
                        interactionSource = source,
                        onClick = onClick,
                        onLongClick = onLongClick,
                    )
                } else {
                    Modifier.clickableCompat(
                        enabled = enabled,
                        interactionSource = source,
                        onClick = onClick,
                    )
                }
            )
            .padding(horizontal = 22.dp, vertical = 11.dp),
        contentAlignment = Alignment.Center,
    ) {
        content()
    }
}

/** 使用不含默认圆形涟漪的 clickable，避免 Material 涟漪盖住玻璃高光；按压反馈由缩放提供。 */
private fun Modifier.clickableCompat(
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
): Modifier = this.clickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
    )

private fun Modifier.combinedClickableCompat(
    enabled: Boolean,
    interactionSource: MutableInteractionSource,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
): Modifier = this.combinedClickable(
        interactionSource = interactionSource,
        indication = null,
        enabled = enabled,
        role = Role.Button,
        onClick = onClick,
        onLongClick = onLongClick,
    )

/**
 * Backdrop 分段按钮：外层是一条玻璃胶囊，选中格用主题色的半透明胶囊 + 细边标出。
 * 保留 `slotModifier` 供既有测试定位每一格；每格以 selectable(role = Tab) 暴露选中语义。
 */
@Composable
internal fun BackdropGlassTabs(
    count: Int,
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    enabled: (Int) -> Boolean = { true },
    slotModifier: (Int) -> Modifier = { Modifier },
    content: @Composable (Int) -> Unit,
) {
    if (count <= 0) return
    val tokens = LocalSettingsTokens.current
    val colors = MaterialTheme.colorScheme
    val outerCorner = RoundedCornerShape(23.dp)
    val innerCorner = RoundedCornerShape(20.dp)
    val selectedFill = colors.primary.copy(alpha = if (tokens.dark) 0.25f else 0.13f)
    val selectedBorder = colors.primary.copy(alpha = if (tokens.dark) 0.46f else 0.32f)
    Row(
        modifier = modifier
            .backdropGlass(
                fill = tokens.field,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 23.dp,
                tintAlphaBoost = 0.92f,
            )
            .clip(outerCorner)
            .padding(3.dp)
            .selectableGroup(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        for (index in 0 until count) {
            val on = index == selected
            val active = enabled(index)
            val bg by animateColorAsState(
                targetValue = if (on) selectedFill else Color.Transparent,
                label = "backdrop-tabs-fill",
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .alpha(if (active) 1f else 0.45f)
                    .clip(innerCorner)
                    .background(bg)
                    .then(if (on) Modifier.border(0.75.dp, selectedBorder, innerCorner) else Modifier)
                    .selectable(
                        selected = on,
                        enabled = active,
                        role = Role.Tab,
                        onClick = { if (!on) onSelect(index) },
                    )
                    .then(slotModifier(index)),
                contentAlignment = Alignment.Center,
            ) {
                content(index)
            }
        }
    }
}

/**
 * Backdrop 步进滑条：底是玻璃胶囊，内部沿用 Material3 Slider 的拖拽、键盘和读屏语义。
 * onValueChange 给实时原始值；松手后 onValueChangeFinished 触发一次 onCommit。
 */
@Composable
internal fun BackdropGlassSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier = Modifier,
    steps: Int = 0,
    enabled: Boolean = true,
) {
    val tokens = LocalSettingsTokens.current
    val colors = MaterialTheme.colorScheme
    val currentOnChange by rememberUpdatedState(onValueChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    var lastRaw by remember(valueRange) { mutableFloatStateOf(value.coerceIn(valueRange.start, valueRange.endInclusive)) }
    val shape = RoundedCornerShape(22.dp)
    Box(
        modifier = modifier
            .height(44.dp)
            .backdropGlass(
                fill = tokens.field,
                dark = tokens.dark,
                kind = BackdropGlassKind.Capsule,
                corner = 22.dp,
                tintAlphaBoost = 0.88f,
            )
            .clip(shape)
            .padding(horizontal = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = { raw ->
                lastRaw = raw
                currentOnChange(raw)
            },
            onValueChangeFinished = { currentOnCommit(lastRaw) },
            valueRange = valueRange,
            steps = steps.coerceAtLeast(0),
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
            colors = SliderDefaults.colors(
                thumbColor = colors.primary,
                activeTrackColor = colors.primary,
                inactiveTrackColor = colors.onSurface.copy(alpha = if (tokens.dark) 0.24f else 0.16f),
                disabledThumbColor = colors.onSurface.copy(alpha = 0.38f),
                disabledActiveTrackColor = colors.onSurface.copy(alpha = 0.28f),
                disabledInactiveTrackColor = colors.onSurface.copy(alpha = 0.12f),
            ),
        )
    }
}
