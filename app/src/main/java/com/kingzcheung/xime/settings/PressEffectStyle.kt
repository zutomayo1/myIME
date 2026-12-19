package com.kingzcheung.xime.settings

/** 按下时键面上的动效：无（原有）/ 涟漪 / 墨滴。和键面光效、回弹、键缝光效互不替代。 */
enum class PressEffectStyle(val id: String, val title: String) {
    NONE("none", "无"),
    RIPPLE("ripple", "涟漪"),
    INK("ink", "墨滴");

    companion object {
        fun fromId(id: String?): PressEffectStyle = entries.firstOrNull { it.id == id } ?: NONE
    }
}
