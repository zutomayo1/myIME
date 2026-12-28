/* 设置中心玻璃交互的动效基础：从 FlClash 的 prism_ui（chen08209/prism_ui，
 * pinned c661c8040033daac613f12e8bedae0f4d061e69f，GPL-3.0）中的 native 交互算法移植为 Compose。
 *
 * 这里只搬“运动”而不搬 Flutter 渲染：弹簧刚度/阻尼、过冲限制与橡皮筋公式来自
 * lib/navigation_dock.dart（_pressSpring/_followSpring/_travelSpring/_jellySpring、
 * ElasticPress.growthOf、_rubberBand、_lensGrowth/_lensMagnify 等）。
 * 玻璃材质仍由 Backdrop 的静态画布负责；不依赖 Flutter。
 */
package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import kotlin.math.abs

/** FlClash/prism_ui 的运动参数（质量归一）：数值直接对应其 SpringDescription。 */
internal object FlGlassMotion {
    /** _pressSpring：mass 1, stiffness 311, ratio .593。按钮/底栏弹性按压。 */
    val press = spring<Float>(dampingRatio = 0.593f, stiffness = 311f)
    val pressOffset = spring<Offset>(dampingRatio = 0.593f, stiffness = 311f)

    /** _followSpring：stiffness 1024, ratio .9。拖动底栏透镜时紧跟手指。 */
    val follow = spring<Float>(dampingRatio = 0.9f, stiffness = 1024f)

    /** _travelSpring：400 ms，bounce .15。点选目的地时透镜滑行带一点回弹。 */
    val travel = spring<Float>(dampingRatio = 0.85f, stiffness = 350f)

    /**
     * 底栏专用长距离滑行：约 400 ms 完成。
     * 原 travel 约 100 ms 就冲到 70% 以上，短促且停顿硬；180 / .9 的起步、中段、
     * 落点都有更长的缓动余量，仅保留极轻的收尾，且不改变其它控件使用的手感。
     */
    val dockTravel = spring<Float>(dampingRatio = 0.87f, stiffness = 205f)

    /** _liftSpring：250 ms 无回弹。透镜抬起/放下。 */
    val lift = spring<Float>(dampingRatio = 1f, stiffness = 1400f)

    /** 底栏专用抬起：比上游更快更硬的手感放慢，避免静止底片到液态镜片在一两帧内突变。 */
    val dockLift = spring<Float>(dampingRatio = 0.86f, stiffness = 300f)

    /** _trackSpring：约 120 ms 无回弹。指针拖动拉伸的跟踪。 */
    val track = spring<Float>(dampingRatio = 1f, stiffness = 1200f)
    val trackOffset = spring<Offset>(dampingRatio = 1f, stiffness = 1200f)

    /** _glowInSpring：手指按下时柔光快速点亮。 */
    val glowIn = spring<Float>(dampingRatio = 1f, stiffness = 1800f)

    /** 底栏洗光与抬起同步渐入，不再先于镜片瞬间点亮。 */
    val dockGlowIn = spring<Float>(dampingRatio = 1f, stiffness = 420f)

    /** _glowOutSpring：松手后 500 ms 左右扩散淡出。 */
    val glowOut = spring<Float>(dampingRatio = 1f, stiffness = 180f)

    /** 分段选择胶囊滑行：沿用分段控件略带回弹的弹簧。 */
    val segment = spring<Float>(dampingRatio = 0.72f, stiffness = 420f)

    /** 紧凑开关滑行：快而克制，仅保留约 1%–2% 的收尾过冲，避免大幅晃动。 */
    val switchSlide = spring<Float>(dampingRatio = 0.82f, stiffness = 680f)
    /** 开关按下快速抬起（无等待、迅速落回）。 */
    val switchPress = spring<Float>(dampingRatio = 0.9f, stiffness = 900f)
    val switchRelease = spring<Float>(dampingRatio = 1f, stiffness = 760f)

    /**
     * FlClash `_rubberBand`：超过边界的拖动量按阻力衰减，永远不超过 limit。
     */
    fun rubberBand(overshoot: Float, limit: Float): Float {
        if (limit <= 0f || overshoot == 0f) return 0f
        val pull = 1f - 1f / (abs(overshoot) * 0.55f / limit + 1f)
        return limit * pull * if (overshoot > 0f) 1f else -1f
    }

    /**
     * FlClash `ElasticPress.growthOf`：按下时以最长边为基准膨胀，
     * 最多长边 1/8（整体边长增长 1/8 即放大 25%），且边长总增长不超过 16dp。
     * 对设置页的胶囊按钮按 dp 计，得到约 2%–7% 的可见回弹。
     */
    fun growthOf(longestSideDp: Float): Float {
        if (longestSideDp <= 0f) return 0f
        return minOf(1f / 8f, 16f / longestSideDp)
    }

    /** FlClash `_saturate`：速度/制动信号柔和压到 (-1,1)。 */
    fun saturate(value: Float): Float = 1f - 2f / (kotlin.math.exp(2f * value) + 1f)
}

/** 无动画模式：动画时长为 0 时直接落到目标，常驻位置与语义不依赖动画。 */
internal fun <T> snapSpring(): androidx.compose.animation.core.FiniteAnimationSpec<T> =
    androidx.compose.animation.core.snap()

/**
 * 只观察不消费原始指针：用于按钮在点击（clickable）之外同时得到按下、拖动、松开，
 * 由调用方用弹簧驱动膨胀、位移和光晕。禁用时不注册手势。
 */
internal fun Modifier.observeGlassPress(
    enabled: Boolean,
    onDown: (Offset) -> Unit,
    onMove: (Offset) -> Unit,
    onRelease: (Offset) -> Unit,
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        onDown(down.position)
        var last = down.position
        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                onRelease(change.position)
                break
            }
            if (change.position != last) {
                last = change.position
                onMove(change.position)
            }
        }
    }
}
