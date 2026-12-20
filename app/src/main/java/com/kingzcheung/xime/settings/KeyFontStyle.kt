package com.kingzcheung.xime.settings

/** 键帽主字的字体：默认用 AppFonts 里配置的键帽字体，系统等宽 / 衬线 / 手写，或用户导入的自定义字体。 */
enum class KeyFontStyle(val id: String, val title: String) {
    DEFAULT("default", "默认"),
    MONOSPACE("mono", "等宽"),
    SERIF("serif", "衬线"),
    CURSIVE("cursive", "手写"),
    CUSTOM("custom", "自定义");

    companion object {
        fun fromId(id: String?): KeyFontStyle = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
