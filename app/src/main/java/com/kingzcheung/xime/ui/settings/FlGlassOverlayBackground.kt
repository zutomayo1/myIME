/*
 * 设置中心 Popup / Dialog 的真实页面底图。
 *
 * Android 的 Popup/Dialog 是独立 Window，不能直接把根页面 GraphicsLayer 当 Backdrop 坐标使用。
 * 这里用仅在本应用设置窗口内生效的受控捕获：
 *  1. SettingsScreen 把当前 NavHost 绘入一张屏幕尺寸层，只在有菜单/弹窗消费时录制；
 *  2. Popup/Dialog 的 Backdrop 在绘制时，用两个根 View 的屏幕位置与 LayoutCoordinates.positionInWindow()
 *     把根页面层平移对齐到自己的局部原点，再交给 Kyant drawBackdrop 做 colorControls/blur；
 *  3. 坐标失效、层未附着或异常时退回主题渐变，不抓屏、不读其它应用、不需要 MediaProjection。
 *
 * 它只为 FlGlassMenu / FlGlassDialog 提供背景；普通卡片/底栏继续用原有捕获，不形成自采样。
 */
package com.kingzcheung.xime.ui.settings

import android.os.Build
import android.view.View
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.toIntSize
import androidx.compose.runtime.staticCompositionLocalOf
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kyant.backdrop.Backdrop
import com.kyant.backdrop.backdrops.rememberCanvasBackdrop

internal val LocalFlGlassOverlayCapture = staticCompositionLocalOf<FlGlassOverlayCapture?> { null }

/** 设置页根内容的按需捕获；activeCount 为 0 时不创建离屏层。 */
internal class FlGlassOverlayCapture(
    internal val layer: GraphicsLayer,
    internal var sourceView: View?,
    internal val fallbackDraw: DrawScope.() -> Unit,
) {
    internal var sourceCoordinates: LayoutCoordinates? = null
    private var recording = false
    // 状态计数：Popup 打开时 acquire 让根页面立即失效并重绘一次，确保层不是上次菜单留下的旧画面。
    private var activeCount by mutableIntStateOf(0)

    fun acquire() { activeCount++ }
    fun release() { if (activeCount > 0) activeCount-- }

    val sourceModifier: Modifier = Modifier
        .onGloballyPositioned { sourceCoordinates = it.takeIf { c -> c.isAttached } }
        .drawWithContent {
            val source = sourceCoordinates
            if (activeCount <= 0 || recording || source == null || !source.isAttached) {
                drawContent()
                return@drawWithContent
            }
            recording = true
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
                drawContent()
            } finally {
                recording = false
            }
        }

    fun isValid(): Boolean = !recording && layer.size.width > 0 && layer.size.height > 0
}

/**
 * 在 SettingsScreen 的 NavHost 外创建根页面捕获。仅玻璃风格、API31+ 创建对象；
 * 真正录制还要求 Popup/Dialog 的 acquire() 计数大于 0。
 */
@Composable
internal fun rememberFlGlassOverlayCapture(): FlGlassOverlayCapture? {
    val tokens = LocalSettingsTokens.current
    if (!tokens.glassSurfaces || Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
    val layer = rememberGraphicsLayer()
    val view = LocalView.current
    val fallback: DrawScope.() -> Unit = remember(tokens.dark, tokens.pageBackground, tokens.primary) {
        val base = tokens.pageBackground
        val cool = androidx.compose.ui.graphics.lerp(base, tokens.primary, if (tokens.dark) 0.22f else 0.10f)
        val glow = androidx.compose.ui.graphics.lerp(base, Color.White, if (tokens.dark) 0.05f else 0.32f)
        val brush = Brush.linearGradient(colors = listOf(cool, base, glow))
        val draw: DrawScope.() -> Unit = { drawRect(brush = brush) }
        draw
    }
    return remember(layer, fallback) {
        FlGlassOverlayCapture(layer, view, fallback).also { it.sourceView = view }
    }.also { it.sourceView = view }
}

/** Popup/Dialog 每次显示期间持有记录引用，关闭即释放，根页面不再额外录制。 */
@Composable
internal fun rememberFlGlassOverlayBackdrop(
    capture: FlGlassOverlayCapture?,
    visible: Boolean,
): Backdrop? {
    val glassView = LocalView.current
    val tokens = LocalSettingsTokens.current
    val fallback: DrawScope.() -> Unit = remember(tokens.dark, tokens.pageBackground, tokens.primary) {
        val base = tokens.pageBackground
        val cool = androidx.compose.ui.graphics.lerp(base, tokens.primary, if (tokens.dark) 0.22f else 0.10f)
        val glow = androidx.compose.ui.graphics.lerp(base, Color.White, if (tokens.dark) 0.05f else 0.32f)
        val brush = Brush.linearGradient(colors = listOf(cool, base, glow))
        val draw: DrawScope.() -> Unit = { drawRect(brush = brush) }
        draw
    }
    DisposableEffect(capture, visible) {
        if (capture != null && visible) capture.acquire()
        onDispose { if (capture != null && visible) capture.release() }
    }
    if (capture == null) return null
    return remember(capture, glassView, fallback) {
        FlGlassOverlayCrossWindowBackdrop(capture, glassView, fallback)
    }
}

private class FlGlassOverlayCrossWindowBackdrop(
    private val capture: FlGlassOverlayCapture,
    private val glassView: View,
    private val fallback: DrawScope.() -> Unit,
) : Backdrop {
    override val isCoordinatesDependent: Boolean = true

    override fun DrawScope.drawBackdrop(
        density: androidx.compose.ui.unit.Density,
        coordinates: LayoutCoordinates?,
        layerBlock: (androidx.compose.ui.graphics.GraphicsLayerScope.() -> Unit)?,
    ) {
        val source = capture.sourceCoordinates
        val sourceView = capture.sourceView
        if (!capture.isValid() || source == null || !source.isAttached || sourceView == null ||
            !sourceView.isAttachedToWindow || !glassView.isAttachedToWindow || coordinates == null ||
            !coordinates.isAttached
        ) {
            fallback.invoke(this)
            return
        }
        val drawn = try {
            val sourceScreen = IntArray(2).also { sourceView.getLocationOnScreen(it) }
            val glassScreen = IntArray(2).also { glassView.getLocationOnScreen(it) }
            val sourceLocal = source.positionInWindow()
            val glassLocal = coordinates.positionInWindow()
            val dx = (sourceScreen[0] - glassScreen[0]) + (sourceLocal.x - glassLocal.x)
            val dy = (sourceScreen[1] - glassScreen[1]) + (sourceLocal.y - glassLocal.y)
            // 根页面层整张平移到弹窗局部坐标；玻璃只显示自身 bounds 内的区域，后续 Backdrop 效果照常作用。
            withTransform({ translate(dx, dy) }) { drawLayer(capture.layer) }
            true
        } catch (_: Throwable) {
            false
        }
        if (!drawn) fallback.invoke(this)
    }
}
