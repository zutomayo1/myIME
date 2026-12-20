package com.kingzcheung.xime.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.kingzcheung.xime.settings.SettingsPreferences
import org.json.JSONObject

/** 自定义配色里可编辑的五个基本色（浅/深各一份）。 */
data class CustomColors(
    val keyboardBg: Int,
    val keyBg: Int,
    val keyText: Int,
    val specialKeyBg: Int,
    val accent: Int,
) {
    fun keyboardColor(): Color = Color(keyboardBg)
    fun keyColor(): Color = Color(keyBg)
    fun keyTextColor(): Color = Color(keyText)
    fun specialKeyColor(): Color = Color(specialKeyBg)
    fun accentColor(): Color = Color(accent)

    companion object {
        fun from(scheme: KeyboardColorScheme, dark: Boolean): CustomColors = CustomColors(
            keyboardBg = (if (dark) scheme.keyboardBgDark else scheme.keyboardBgLight).toArgb(),
            keyBg = (if (dark) scheme.keyBgDark else scheme.keyBgLight).toArgb(),
            keyText = (if (dark) scheme.keyTextColorDark else scheme.keyTextColorLight).toArgb(),
            specialKeyBg = (if (dark) scheme.specialKeyDark else scheme.specialKeyLight).toArgb(),
            accent = (if (dark) scheme.accentDark else scheme.accentLight).toArgb(),
        )
    }
}

/** 用户自己调的一套配色：基于某个内置主题（取底纹/分隔线等未编辑的项），保存浅/深两套五个颜色。 */
data class CustomPalette(
    val baseId: String,
    val light: CustomColors,
    val dark: CustomColors,
)

/**
 * 「自定义配色」主题：id 固定 custom_colors。存 prefs 的 custom_color_palette（JSON）。
 * KeyboardThemes.reload 时如果存在就把它追加进主题表；用户在内置主题卡片里选中它，或在主题编辑器里保存应用。
 */
object CustomColorTheme {
    const val ID = "custom_colors"
    const val NAME = "自定义配色"
    const val PREF_KEY = "custom_color_palette"

    var palette by mutableStateOf<CustomPalette?>(null)
        private set

    fun load(context: Context) {
        palette = decode(SettingsPreferences.getPrefsPublic(context).getString(PREF_KEY, null))
    }

    fun save(context: Context, value: CustomPalette) {
        palette = value
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(value)).apply()
    }

    fun remove(context: Context) {
        palette = null
        SettingsPreferences.getPrefsPublic(context).edit().remove(PREF_KEY).apply()
    }

    /**
     * 把五个编辑项盖到底版上，得到完整配色；候选栏底色跟键盘背景，候选字色跟强调色，不再单独编辑。
     */
    fun build(base: KeyboardColorScheme, p: CustomPalette): KeyboardColorScheme {
        val l = p.light
        val d = p.dark
        return base.copy(
            id = ID,
            name = NAME,
            keyboardBgLight = Color(l.keyboardBg),
            keyboardBgDark = Color(d.keyboardBg),
            keyBgLight = Color(l.keyBg),
            keyBgDark = Color(d.keyBg),
            keyTextColorLight = Color(l.keyText),
            keyTextColorDark = Color(d.keyText),
            specialKeyLight = Color(l.specialKeyBg),
            specialKeyDark = Color(d.specialKeyBg),
            accentLight = Color(l.accent),
            accentDark = Color(d.accent),
            primaryLight = Color(l.accent),
            primaryDark = Color(d.accent),
            primaryContainerLight = Color(l.specialKeyBg),
            primaryContainerDark = Color(d.specialKeyBg),
            candidateBarBgLight = Color(l.keyboardBg),
            candidateBarBgDark = Color(d.keyboardBg),
            candidateTextColorLight = Color(l.accent),
            candidateTextColorDark = Color(d.accent),
            candidateSelectedTextColorLight = Color(l.accent),
            candidateSelectedTextColorDark = Color(d.accent),
            keyboardBackground = null,
            keyBackground = null,
            candidateBarBackground = null,
            isDynamic = false,
            useThemeColors = false,
            enterKeyLight = null,
            enterKeyDark = null,
            specialKeyTextColorLight = null,
            specialKeyTextColorDark = null,
        )
    }

    fun encode(p: CustomPalette): String = JSONObject()
        .put("baseId", p.baseId)
        .put("light", colorsJson(p.light))
        .put("dark", colorsJson(p.dark))
        .toString()

    fun decode(text: String?): CustomPalette? {
        if (text.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(text)
            CustomPalette(
                baseId = o.getString("baseId"),
                light = colorsFromJson(o.getJSONObject("light")),
                dark = colorsFromJson(o.getJSONObject("dark")),
            )
        }.getOrNull()
    }

    private fun colorsJson(c: CustomColors): JSONObject = JSONObject()
        .put("keyboardBg", c.keyboardBg)
        .put("keyBg", c.keyBg)
        .put("keyText", c.keyText)
        .put("specialKeyBg", c.specialKeyBg)
        .put("accent", c.accent)

    private fun colorsFromJson(o: JSONObject): CustomColors = CustomColors(
        keyboardBg = o.getInt("keyboardBg"),
        keyBg = o.getInt("keyBg"),
        keyText = o.getInt("keyText"),
        specialKeyBg = o.getInt("specialKeyBg"),
        accent = o.getInt("accent"),
    )
}
