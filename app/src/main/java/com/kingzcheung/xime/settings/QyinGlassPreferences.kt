package com.kingzcheung.xime.settings

import android.content.Context

/**
 * 设置中心青音液态玻璃的可调参数。
 *
 * 百分比字段在界面上都是「越大越高」，内部再换算到青音 GlassStyle / 轻量玻璃的系数：
 * - 透明度：越高越通透（100% = 青音 opacity 1.0；50% -> 1.5，180% -> 0.2）
 * - 磨砂 / 厚度 / 折射 / 手感：100% = 青音标准值 1.0
 */
data class QyinGlassConfig(
    val reflection: String = REFLECTION_CRYSTAL,
    val transparencyPercent: Int = 100,
    val frostPercent: Int = 100,
    val thicknessPercent: Int = 100,
    val refractionPercent: Int = 100,
    val elasticityPercent: Int = 100,
    val stretchPercent: Int = 100,
    val followPercent: Int = 100,
    val releasePercent: Int = 100,
) {
    /** 青音 GlassStyle.opacity：越小越透。透明度 100% 时为 1.0。 */
    val opacity: Float
        get() = ((200 - transparencyPercent) / 100f).coerceIn(0.2f, 1.5f)
    val frost: Float get() = frostPercent / 100f
    val thickness: Float get() = thicknessPercent / 100f
    val refraction: Float get() = refractionPercent / 100f
    val elasticity: Float get() = elasticityPercent / 100f
    val stretch: Float get() = stretchPercent / 100f
    val follow: Float get() = followPercent / 100f
    val release: Float get() = releasePercent / 100f

    val isDefault: Boolean get() = this == DEFAULT

    fun sanitized(): QyinGlassConfig = copy(
        reflection = reflection.takeIf { it in REFLECTIONS } ?: REFLECTION_CRYSTAL,
        transparencyPercent = transparencyPercent.coerceIn(TRANSPARENCY_RANGE.first, TRANSPARENCY_RANGE.last),
        frostPercent = frostPercent.coerceIn(FROST_RANGE.first, FROST_RANGE.last),
        thicknessPercent = thicknessPercent.coerceIn(THICKNESS_RANGE.first, THICKNESS_RANGE.last),
        refractionPercent = refractionPercent.coerceIn(REFRACTION_RANGE.first, REFRACTION_RANGE.last),
        elasticityPercent = elasticityPercent.coerceIn(FEEL_RANGE.first, FEEL_RANGE.last),
        stretchPercent = stretchPercent.coerceIn(FEEL_RANGE.first, FEEL_RANGE.last),
        followPercent = followPercent.coerceIn(FEEL_RANGE.first, FEEL_RANGE.last),
        releasePercent = releasePercent.coerceIn(FEEL_RANGE.first, FEEL_RANGE.last),
    )

    companion object {
        const val REFLECTION_CRYSTAL = "crystal"
        const val REFLECTION_SOFT = "soft"
        const val REFLECTION_SUBTLE = "subtle"
        val REFLECTIONS = listOf(REFLECTION_CRYSTAL, REFLECTION_SOFT, REFLECTION_SUBTLE)
        val TRANSPARENCY_RANGE = 50..180
        val FROST_RANGE = 20..160
        val THICKNESS_RANGE = 50..170
        val REFRACTION_RANGE = 40..160
        val FEEL_RANGE = 40..160
        val DEFAULT = QyinGlassConfig()
    }
}

/** 存在和设置共用的 kime_settings，和「设置中心风格」一样由 SettingsStyleHost 提供实时状态。 */
object QyinGlassPreferences {
    private const val PREFS_NAME = "kime_settings"
    private const val KEY_REFLECTION = "qyin_glass_reflection"
    private const val KEY_TRANSPARENCY = "qyin_glass_transparency"
    private const val KEY_FROST = "qyin_glass_frost"
    private const val KEY_THICKNESS = "qyin_glass_thickness"
    private const val KEY_REFRACTION = "qyin_glass_refraction"
    private const val KEY_ELASTICITY = "qyin_glass_elasticity"
    private const val KEY_STRETCH = "qyin_glass_stretch"
    private const val KEY_FOLLOW = "qyin_glass_follow"
    private const val KEY_RELEASE = "qyin_glass_release"

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun read(context: Context): QyinGlassConfig {
        val p = prefs(context)
        fun int(key: String, default: Int, range: IntRange): Int =
            p.getInt(key, default).coerceIn(range.first, range.last)
        val reflection = p.getString(KEY_REFLECTION, null)
            ?.takeIf { it in QyinGlassConfig.REFLECTIONS } ?: QyinGlassConfig.REFLECTION_CRYSTAL
        return QyinGlassConfig(
            reflection = reflection,
            transparencyPercent = int(KEY_TRANSPARENCY, 100, QyinGlassConfig.TRANSPARENCY_RANGE),
            frostPercent = int(KEY_FROST, 100, QyinGlassConfig.FROST_RANGE),
            thicknessPercent = int(KEY_THICKNESS, 100, QyinGlassConfig.THICKNESS_RANGE),
            refractionPercent = int(KEY_REFRACTION, 100, QyinGlassConfig.REFRACTION_RANGE),
            elasticityPercent = int(KEY_ELASTICITY, 100, QyinGlassConfig.FEEL_RANGE),
            stretchPercent = int(KEY_STRETCH, 100, QyinGlassConfig.FEEL_RANGE),
            followPercent = int(KEY_FOLLOW, 100, QyinGlassConfig.FEEL_RANGE),
            releasePercent = int(KEY_RELEASE, 100, QyinGlassConfig.FEEL_RANGE),
        ).sanitized()
    }

    fun write(context: Context, config: QyinGlassConfig) {
        val safe = config.sanitized()
        prefs(context).edit()
            .putString(KEY_REFLECTION, safe.reflection)
            .putInt(KEY_TRANSPARENCY, safe.transparencyPercent)
            .putInt(KEY_FROST, safe.frostPercent)
            .putInt(KEY_THICKNESS, safe.thicknessPercent)
            .putInt(KEY_REFRACTION, safe.refractionPercent)
            .putInt(KEY_ELASTICITY, safe.elasticityPercent)
            .putInt(KEY_STRETCH, safe.stretchPercent)
            .putInt(KEY_FOLLOW, safe.followPercent)
            .putInt(KEY_RELEASE, safe.releasePercent)
            .apply()
    }
}
