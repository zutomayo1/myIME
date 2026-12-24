/* FlClash 风格的液态警示框包装：所有设置页原有 AlertDialog 调用保持签名不变，
 * 在启用玻璃表面的风格里换成 Backdrop 玻璃面板，并加入：
 * 入场从约 1.2 倍凝聚到 1（spring）；按住整体膨胀、拖动橡皮筋拉伸，松手回弹；
 * 请求关闭（返回键/点外部/显式 onDismissRequest）时先收缩淡出再真正关闭。
 * 非玻璃风格直接走原 Material3 AlertDialog，不改变既有行为。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.size
import androidx.compose.material3.AlertDialogDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlinx.coroutines.launch
import kotlin.math.abs

@Composable
fun AlertDialog(
    onDismissRequest: () -> Unit,
    confirmButton: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    dismissButton: (@Composable () -> Unit)? = null,
    icon: (@Composable () -> Unit)? = null,
    title: (@Composable () -> Unit)? = null,
    text: (@Composable () -> Unit)? = null,
    shape: Shape = AlertDialogDefaults.shape,
    containerColor: Color = AlertDialogDefaults.containerColor,
    iconContentColor: Color = AlertDialogDefaults.iconContentColor,
    titleContentColor: Color = AlertDialogDefaults.titleContentColor,
    textContentColor: Color = AlertDialogDefaults.textContentColor,
    tonalElevation: Dp = AlertDialogDefaults.TonalElevation,
    properties: DialogProperties = DialogProperties(),
) {
    val tokens = LocalSettingsTokens.current
    if (!tokens.glassSurfaces) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = onDismissRequest,
            confirmButton = confirmButton,
            modifier = modifier,
            dismissButton = dismissButton,
            icon = icon,
            title = title,
            text = text,
            shape = shape,
            containerColor = containerColor,
            iconContentColor = iconContentColor,
            titleContentColor = titleContentColor,
            textContentColor = textContentColor,
            tonalElevation = tonalElevation,
            properties = properties,
        )
        return
    }
    val motion = rememberSettingsMotionEnabled()
    val scope = rememberCoroutineScope()
    val appear = remember { Animatable(0f) }
    val press = remember { Animatable(0f) }
    val pull = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var size by remember { mutableStateOf(IntSize.Zero) }
    var closing by remember { mutableStateOf(false) }
    var origin by remember { mutableStateOf(Offset.Zero) }
    val jobs = remember { arrayOfNulls<kotlinx.coroutines.Job>(2) }

    LaunchedEffect(Unit) {
        if (motion) {
            press.snapTo(0.22f)
            appear.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.68f, stiffness = 360f))
        } else {
            appear.snapTo(1f)
        }
    }

    fun dismiss() {
        if (closing) return
        closing = true
        jobs.forEach { it?.cancel() }
        scope.launch {
            if (motion) {
                press.animateTo(0f, FlGlassMotion.press)
                pull.animateTo(Offset.Zero, FlGlassMotion.pressOffset)
                appear.animateTo(0f, tween(150))
            } else {
                appear.snapTo(0f)
            }
            onDismissRequest()
        }
    }

    val fill = if (containerColor == AlertDialogDefaults.containerColor) tokens.card else containerColor
    // 入场由更圆润的 44dp 圆角凝到常态 28dp；过冲略低于 28dp，松手回弹仍保留。
    val cornerDp = (44f - 16f * appear.value.coerceIn(0f, 1.08f)).coerceIn(27f, 44f).dp
    val liveShape = androidx.compose.foundation.shape.RoundedCornerShape(cornerDp)
    val glassModifier = Modifier
        .onSizeChanged { size = it }
        .graphicsLayer {
            val p = appear.value.coerceIn(0f, 1.08f)
            val grown = 1f + 0.03f * press.value.coerceAtLeast(0f)
            val base = if (motion) 1.2f - 0.2f * p else 1f
            val w = size.width.coerceAtLeast(1).toFloat()
            val h = size.height.coerceAtLeast(1).toFloat()
            val px = pull.value
            scaleX = base * grown * (1f + abs(px.x) / w * 0.5f)
            scaleY = base * grown * (1f + abs(px.y) / h * 0.5f)
            translationX = px.x
            // 从略偏下 10dp 向上凝到位；拖动时叠加橡皮筋位移。
            translationY = px.y + (1f - p.coerceIn(0f, 1f)) * 10.dp.toPx()
            alpha = if (motion) p.coerceIn(0f, 1f) else 1f
        }
        .observeGlassPress(
            enabled = !closing,
            onDown = { pos ->
                origin = pos
                closing = false
                jobs[0]?.cancel()
                jobs[0] = scope.launch {
                    press.animateTo(1f, if (motion) FlGlassMotion.press else snapSpring())
                }
            },
            onMove = { pos ->
                val limit = minOf(size.width, size.height) * (7f / 32f)
                val raw = pos - origin
                val target = Offset(
                    FlGlassMotion.rubberBand(raw.x, limit),
                    FlGlassMotion.rubberBand(raw.y, limit),
                )
                jobs[1]?.cancel()
                jobs[1] = scope.launch { pull.animateTo(target, if (motion) FlGlassMotion.trackOffset else snapSpring()) }
            },
            onRelease = {
                jobs[0]?.cancel()
                jobs[0] = scope.launch { press.animateTo(0f, if (motion) FlGlassMotion.press else snapSpring()) }
                jobs[1]?.cancel()
                jobs[1] = scope.launch { pull.animateTo(Offset.Zero, if (motion) FlGlassMotion.pressOffset else snapSpring()) }
            },
        )
        .backdropGlass(
            fill = fill,
            dark = tokens.dark,
            kind = BackdropGlassKind.Surface,
            corner = cornerDp,
            floating = true,
            tintAlphaBoost = 1.04f,
        )

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { dismiss() },
        confirmButton = confirmButton,
        modifier = modifier.then(glassModifier),
        dismissButton = dismissButton,
        icon = icon,
        title = title,
        text = text,
        shape = liveShape,
        containerColor = Color.Transparent,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        tonalElevation = tonalElevation,
        properties = properties,
    )
}
