package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/** 设置中心可选的风格。加新风格：新建一个 [SettingsStyle] 实现并在 [SettingsStyles] 注册。 */
enum class SettingsStyleId(val id: String, val label: String) {
    M3_VIBRANT("m3_vibrant", "流光");

    companion object {
        fun from(id: String?): SettingsStyleId =
            entries.firstOrNull { it.id == id } ?: M3_VIBRANT
    }
}

/**
 * 设置中心风格。
 *
 * - 轻量风格：只换 [tokens]（颜色、形状、间距、字号）。
 * - 重风格（如液态玻璃）：重写 [Surface] 换表面材质，重写 [Root] 换页面骨架/背景/过渡。
 *
 * 组件层（SettingsComponents）和业务页面只依赖 tokens 与 [Surface]，因此新风格只需一个文件。
 */
interface SettingsStyle {
    val id: SettingsStyleId

    @Composable
    fun tokens(dark: Boolean): SettingsTokens

    @Composable
    fun Surface(
        level: SettingsSurfaceLevel,
        modifier: Modifier,
        content: @Composable BoxScope.() -> Unit,
    )

    /** 页面最外层外壳（背景、转场等）。默认只调用 content()。 */
    @Composable
    fun Root(content: @Composable () -> Unit) {
        content()
    }
}

object SettingsStyles {
    private val registry: Map<SettingsStyleId, SettingsStyle> =
        SettingsStyleId.entries.associateWith { styleFor(it) }

    private fun styleFor(id: SettingsStyleId): SettingsStyle = when (id) {
        SettingsStyleId.M3_VIBRANT -> M3VibrantStyle()
    }

    fun all(): List<SettingsStyle> = registry.values.toList()

    fun byId(id: SettingsStyleId): SettingsStyle = registry.getValue(id)

    fun byId(id: String?): SettingsStyle = byId(SettingsStyleId.from(id))
}
