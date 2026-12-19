package com.kingzcheung.xime.settings

/** 键帽主字的字体：默认用 AppFonts 里配置的键帽字体，或换成系统的等宽 / 衬线 / 手写体。 */
enum class KeyFontStyle(val id: String, val title: String) {
    DEFAULT("default", "默认"),
    MONOSPACE("mono", "等宽"),
    SERIF("serif", "衬线"),
    CURSIVE("cursive", "手写");

    companion object {
        fun fromId(id: String?): KeyFontStyle = entries.firstOrNull { it.id == id } ?: DEFAULT
    }
}
