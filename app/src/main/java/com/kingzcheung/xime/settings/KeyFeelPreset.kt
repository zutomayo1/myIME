package com.kingzcheung.xime.settings

/**
 * 按键效果的「手感预设」：把音色、按键音开关、触觉模式、键面光效、回弹、键缝光效、同键随机微变和振动节奏打包成一套。
 * 点一下整组写入；用户之后单独改了其中任何一项，就显示为自定义（不再高亮任何预设）。
 */
data class KeyFeelState(
    val soundEnabled: Boolean,
    val soundStyle: String,
    val hapticMode: String,
    val faceLight: KeyFaceLight,
    val keyAnimation: Boolean,
    val gapLight: Boolean,
    /** 同键随机微变（后来加的开关；旧构造点不传时按默认开）。 */
    val soundVariation: Boolean = true,
    /** 振动节奏 single / double / ramp（旧构造点不传时按标准单拍）。 */
    val vibrationRhythm: String = "single",
)

data class KeyFeelPreset(
    val id: String,
    val label: String,
    val caption: String,
    val state: KeyFeelState,
)

object KeyFeelPresets {
    val all: List<KeyFeelPreset> = listOf(
        KeyFeelPreset(
            id = "mechanical",
            label = "机械轴",
            caption = "Rain75 · 振动 · 炫光",
            state = KeyFeelState(
                soundEnabled = true,
                soundStyle = "mahjong",
                hapticMode = "enabled",
                faceLight = KeyFaceLight.GLOW,
                keyAnimation = true,
                gapLight = false,
            ),
        ),
        KeyFeelPreset(
            id = "silent",
            label = "静音",
            caption = "不发声 · 保留振动",
            state = KeyFeelState(
                soundEnabled = false,
                soundStyle = "mahjong",
                hapticMode = "enabled",
                faceLight = KeyFaceLight.OFF,
                keyAnimation = false,
                gapLight = false,
            ),
        ),
        KeyFeelPreset(
            id = "zen",
            label = "禅意",
            caption = "木鱼 · 跟随系统",
            state = KeyFeelState(
                soundEnabled = true,
                soundStyle = "muyu",
                hapticMode = "following_system",
                faceLight = KeyFaceLight.HIGHLIGHT,
                keyAnimation = false,
                gapLight = false,
            ),
        ),
        KeyFeelPreset(
            id = "cute",
            label = "软萌",
            caption = "气泡 · 炫光 · 键缝光",
            state = KeyFeelState(
                soundEnabled = true,
                soundStyle = "qipao",
                hapticMode = "following_system",
                faceLight = KeyFaceLight.GLOW,
                keyAnimation = true,
                gapLight = true,
            ),
        ),
    )

    fun byId(id: String?): KeyFeelPreset? = all.firstOrNull { it.id == id }

    /** 当前设置正好等于某个预设时返回它；任何一项被改过就返回 null（自定义）。 */
    fun matching(state: KeyFeelState): KeyFeelPreset? = all.firstOrNull { it.state == state }
}
