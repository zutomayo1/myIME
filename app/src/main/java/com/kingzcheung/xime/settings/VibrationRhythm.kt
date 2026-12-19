package com.kingzcheung.xime.settings

/** 按键振动的节奏：标准单拍 / 双击 / 三下渐强。 */
enum class VibrationRhythm(val id: String, val label: String) {
    SINGLE("single", "标准"),
    DOUBLE("double", "双击"),
    RAMP("ramp", "渐强");

    companion object {
        fun of(id: String?): VibrationRhythm = entries.firstOrNull { it.id == id } ?: SINGLE
    }
}
