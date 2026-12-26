package com.kingzcheung.xime.settings

import android.content.Context

/**
 * 设置中心液态玻璃（Kyant Backdrop）的可调参数。
 *
 * 这些百分比都是「越大效果越强」，100% 为默认值：
 * - 透明度：越高，表面覆色越少，底下的折射/模糊越明显；越低越接近实色。
 * - 模糊：Backdrop `blur(radius)` 的倍率；0 为不模糊但仍保留色调与高光。
 * - 折射：胶囊、按钮、开关等小圆角表面的透镜折射倍率；0 为关闭，卡片与列表行不参与透镜。
 * - 高光：边缘高光强度的倍率。
 *
 * 使用独立的新键 `backdrop_glass_*`。旧版青音调的 `qyin_glass_*` 不再读取，
 * 避免把另一套光学参数（尤其色散/乳浊度）直接套到 Backdrop 上。
 */
data class BackdropGlassConfig(
    val reflection: String = REFLECTION_SOFT,
    val transparencyPercent: Int = 100,
    val blurPercent: Int = 100,
    val refractionPercent: Int = 60,
    val highlightPercent: Int = 100,
    /** 底部导航外观：flclash 原版，或 xiaxia-nav 10 款原生移植 id；与玻璃参数一起持久化/备份。 */
    val dockStyle: String = "flclash",
) {
    val isDefault: Boolean get() = this == DEFAULT

    fun sanitized(): BackdropGlassConfig = copy(
        reflection = reflection.takeIf { it in REFLECTIONS } ?: REFLECTION_SOFT,
        transparencyPercent = transparencyPercent.coerceIn(TRANSPARENCY_RANGE.first, TRANSPARENCY_RANGE.last),
        blurPercent = blurPercent.coerceIn(BLUR_RANGE.first, BLUR_RANGE.last),
        refractionPercent = refractionPercent.coerceIn(REFRACTION_RANGE.first, REFRACTION_RANGE.last),
        highlightPercent = highlightPercent.coerceIn(HIGHLIGHT_RANGE.first, HIGHLIGHT_RANGE.last),
        dockStyle = com.kingzcheung.xime.ui.settings.XiaxiaNavCatalog.sanitize(dockStyle),
    )

    companion object {
        const val REFLECTION_SOFT = "soft"
        const val REFLECTION_CRYSTAL = "crystal"
        const val REFLECTION_SUBTLE = "subtle"
        val REFLECTIONS = listOf(REFLECTION_SOFT, REFLECTION_CRYSTAL, REFLECTION_SUBTLE)
        val TRANSPARENCY_RANGE = 50..170
        val BLUR_RANGE = 0..200
        val REFRACTION_RANGE = 0..200
        val HIGHLIGHT_RANGE = 0..200
        val DEFAULT = BackdropGlassConfig()
    }
}

/** 与「设置中心风格」共用 kime_settings；由 SettingsStyleHost 读取并提供实时预览状态。 */
object BackdropGlassPreferences {
    private const val PREFS_NAME = "kime_settings"
    private const val KEY_REFLECTION = "backdrop_glass_reflection"
    private const val KEY_TRANSPARENCY = "backdrop_glass_transparency"
    private const val KEY_BLUR = "backdrop_glass_blur"
    private const val KEY_REFRACTION = "backdrop_glass_refraction"
    private const val KEY_HIGHLIGHT = "backdrop_glass_highlight"
    private const val KEY_DOCK_STYLE = "backdrop_glass_dock_style"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(context: Context): BackdropGlassConfig {
        val p = prefs(context)
        fun int(key: String, default: Int, range: IntRange): Int = p.getInt(key, default).coerceIn(range.first, range.last)
        val reflection = p.getString(KEY_REFLECTION, null)
            ?.takeIf { it in BackdropGlassConfig.REFLECTIONS }
            ?: BackdropGlassConfig.REFLECTION_SOFT
        return BackdropGlassConfig(
            reflection = reflection,
            transparencyPercent = int(KEY_TRANSPARENCY, 100, BackdropGlassConfig.TRANSPARENCY_RANGE),
            blurPercent = int(KEY_BLUR, 100, BackdropGlassConfig.BLUR_RANGE),
            refractionPercent = int(KEY_REFRACTION, 60, BackdropGlassConfig.REFRACTION_RANGE),
            highlightPercent = int(KEY_HIGHLIGHT, 100, BackdropGlassConfig.HIGHLIGHT_RANGE),
            dockStyle = com.kingzcheung.xime.ui.settings.XiaxiaNavCatalog.sanitize(
                p.getString(KEY_DOCK_STYLE, null)
            ),
        ).sanitized()
    }

    fun write(context: Context, config: BackdropGlassConfig) {
        val safe = config.sanitized()
        prefs(context).edit()
            .putString(KEY_REFLECTION, safe.reflection)
            .putInt(KEY_TRANSPARENCY, safe.transparencyPercent)
            .putInt(KEY_BLUR, safe.blurPercent)
            .putInt(KEY_REFRACTION, safe.refractionPercent)
            .putInt(KEY_HIGHLIGHT, safe.highlightPercent)
            .putString(KEY_DOCK_STYLE, safe.dockStyle)
            .apply()
    }
}
