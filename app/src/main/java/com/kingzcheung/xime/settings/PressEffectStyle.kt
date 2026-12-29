package com.kingzcheung.xime.settings

/** 按下时键面上的动效：无（原有）/ 涟漪 / 墨滴 / 星屑 / 进度环。和键面光效、回弹、键缝光效互不替代。 */
enum class PressEffectStyle(val id: String, val title: String) {
    NONE("none", "无"),
    RIPPLE("ripple", "涟漪"),
    INK("ink", "墨滴"),
    SPARK("spark", "星屑"),
    RING("ring", "进度环"),
    HALO("halo", "光晕"),
    BOUNCE("bounce", "回弹"),
    WAVE("wave", "波纹"),
    SPIRAL("spiral", "旋涡"),
    BUBBLE("bubble", "泡泡");

    companion object {
        fun fromId(id: String?): PressEffectStyle = entries.firstOrNull { it.id == id } ?: NONE
    }
}
