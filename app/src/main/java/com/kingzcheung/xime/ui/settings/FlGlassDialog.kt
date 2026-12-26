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
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.platform.LocalDensity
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

    val alertTint = rememberFlClashMenuTint(tokens.dark)
    val fill = if (containerColor == AlertDialogDefaults.containerColor) alertTint else containerColor
    // 真正轮廓：种子液滴 + 顶部尾滴粘液颈 + 膨胀主体（见 FlGooDialogShape）。
    // 在组合期读取动画值，每帧由外层 drawWithContent.clipPath 裁剪整块玻璃与内容。
    val appearNow = appear.value
    val currentDensity = LocalDensity.current
    val gooShape = remember(appearNow, currentDensity) {
        FlGooDialogShape(appearNow, finalCornerDp = 28f, density = currentDensity)
    }
    val contentAlpha = if (motion) ((appearNow - 0.56f) / 0.34f).coerceIn(0f, 1f) else 1f
    val contentReveal = Modifier.graphicsLayer {
        alpha = contentAlpha
        translationY = (1f - contentAlpha) * 6.dp.toPx()
    }
    val realPopupBackdrop = rememberFlGlassOverlayBackdrop(LocalFlGlassOverlayCapture.current, true)
    val glassModifier = Modifier
        .onSizeChanged { size = it }
        .graphicsLayer {
            // 入场形变已完全交给真实 Path，不再缩放最终面板。按住膨胀/拖动橡皮筋保留。
            val grown = 1f + 0.03f * press.value.coerceAtLeast(0f)
            val w = size.width.coerceAtLeast(1).toFloat()
            val h = size.height.coerceAtLeast(1).toFloat()
            val px = pull.value
            scaleX = grown * (1f + abs(px.x) / w * 0.5f)
            scaleY = grown * (1f + abs(px.y) / h * 0.5f)
            translationX = px.x
            translationY = px.y
        }
        // FlClash LiquidGlassRim.alert：比普通面板更集中的边缘加光，随入场一起显现。
        .flClashRimShine(
            rim = FlClashRim.alert(tokens.dark),
            corner = 28.dp,
            reveal = appearNow,
        )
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
        .drawWithContent {
            val outline = gooShape.pathFor(this.size, this)
            clipPath(outline) {
                this@drawWithContent.drawContent()
            }
        }
        .backdropGlass(
            fill = fill,
            dark = tokens.dark,
            kind = BackdropGlassKind.Alert,
            corner = 28.dp,
            floating = true,
            // 稍厚一点的玻璃覆色，避免透明到把弹窗背后的按钮字影读成玻璃边缘接缝。
            tintAlphaBoost = 1.18f,
            backdropOverride = realPopupBackdrop,
        )

    androidx.compose.material3.AlertDialog(
        onDismissRequest = { dismiss() },
        confirmButton = { Box(contentReveal) { confirmButton() } },
        modifier = modifier.then(glassModifier),
        dismissButton = dismissButton?.let { slot -> { Box(contentReveal) { slot() } } },
        icon = icon?.let { slot -> { Box(contentReveal) { slot() } } },
        title = title?.let { slot -> { Box(contentReveal) { slot() } } },
        text = text?.let { slot -> { Box(contentReveal) { slot() } } },
        // Surface 用最终圆角绘制自身透明底与投影，避免矩形投影从动态轮廓上下露出；
        // 入场时的可见轮廓更小，由外层 drawWithContent.clipPath 精确裁剪，不会先露出完整面板。
        shape = androidx.compose.foundation.shape.RoundedCornerShape(28.dp),
        containerColor = Color.Transparent,
        iconContentColor = iconContentColor,
        titleContentColor = titleContentColor,
        textContentColor = textContentColor,
        // 透明玻璃分支的阴影由 Backdrop 自己按动态轮廓绘制；Material Surface 再叠默认
        // 6dp tonal shadow 会在上下缘露出矩形/短横接缝，因此这里关掉第二层投影。
        tonalElevation = 0.dp,
        properties = properties,
    )
}
