package com.kingzcheung.xime.ui.theme

import android.content.ClipData
import android.content.Context
import android.content.Intent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.kingzcheung.xime.settings.BackgroundConfig
import com.kingzcheung.xime.settings.SettingsPreferences
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * 自定义配色里可编辑的颜色（浅/深各一份）。
 * 前五个是基础项；其余为 null 时按规则回退（特殊键字色跟强调色、候选栏底色跟键盘背景等），
 * 编辑器保存时会用 [CustomColorTheme.withDefaults] 把回退值写成明确色。
 */
data class CustomColors(
    val keyboardBg: Int,
    val keyBg: Int,
    val keyText: Int,
    val specialKeyBg: Int,
    val accent: Int,
    val specialKeyText: Int? = null,
    val enterKeyBg: Int? = null,
    val candidateBarBg: Int? = null,
    val candidateText: Int? = null,
    val candidateSelectedText: Int? = null,
    val divider: Int? = null,
    val surface: Int? = null,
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
            specialKeyText = (if (dark) scheme.specialKeyTextColorDark else scheme.specialKeyTextColorLight)?.toArgb(),
            enterKeyBg = (if (dark) scheme.enterKeyDark else scheme.enterKeyLight)?.toArgb(),
            candidateBarBg = (if (dark) scheme.candidateBarBgDark else scheme.candidateBarBgLight).toArgb(),
            candidateText = (if (dark) scheme.candidateTextColorDark else scheme.candidateTextColorLight).toArgb(),
            candidateSelectedText = (if (dark) scheme.candidateSelectedTextColorDark
                else scheme.candidateSelectedTextColorLight).toArgb(),
            divider = (if (dark) scheme.dividerColorDark else scheme.dividerColorLight).toArgb(),
            surface = (if (dark) scheme.surfaceDark else scheme.surfaceLight).toArgb(),
        )
    }
}

/**
 * 用户自己调的一套配色：基于某个内置主题（未编辑的项取底版），保存浅/深两套颜色，
 * 以及键盘背景的渐变（为空 = 纯色）、渐变角度和背景不透明度。
 */
data class CustomPalette(
    val baseId: String,
    val light: CustomColors,
    val dark: CustomColors,
    val gradientAngle: Int = 0,
    val gradientLight: List<Int> = emptyList(),
    val gradientDark: List<Int> = emptyList(),
    val backgroundOpacity: Float = 1f,
)

/**
 * 「自定义配色」主题：id 固定 custom_colors。存 prefs 的 custom_color_palette（JSON）。
 * KeyboardThemes.reload 时如果存在就把它追加进主题表；用户在内置主题卡片里选中它，或在主题编辑器里保存应用。
 */
object CustomColorTheme {
    const val ID = "custom_colors"
    const val NAME = "自定义配色"
    const val PREF_KEY = "custom_color_palette"
    const val EXPORT_FORMAT = "zuto-color-theme"
    const val EXPORT_VERSION = 1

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

    /** 特殊键字色缺省：暗色跟强调色，亮色用强调色压暗（和原来的取色规则一致）。 */
    fun defaultSpecialKeyText(accent: Int, dark: Boolean): Int {
        val a = Color(accent)
        return if (dark) accent
        else Color(red = a.red * 0.6f, green = a.green * 0.6f, blue = a.blue * 0.6f, alpha = a.alpha).toArgb()
    }

    /** 把 null 项补成回退色：编辑器显示用，也保证存下来的颜色是明确的。 */
    fun withDefaults(c: CustomColors, base: KeyboardColorScheme, dark: Boolean): CustomColors = c.copy(
        specialKeyText = c.specialKeyText ?: defaultSpecialKeyText(c.accent, dark),
        enterKeyBg = c.enterKeyBg ?: c.specialKeyBg,
        candidateBarBg = c.candidateBarBg ?: c.keyboardBg,
        candidateText = c.candidateText ?: c.accent,
        candidateSelectedText = c.candidateSelectedText ?: c.accent,
        divider = c.divider ?: (if (dark) base.dividerColorDark else base.dividerColorLight).toArgb(),
        surface = c.surface ?: (if (dark) base.surfaceDark else base.surfaceLight).toArgb(),
    )

    /**
     * 把全部颜色盖到底版上，得到完整配色。键盘背景可以为渐变（gradientLight / gradientDark 各 >=2 色）；
     * 背景不透明度同时作用于纯色与渐变色。
     */
    fun build(base: KeyboardColorScheme, p: CustomPalette): KeyboardColorScheme {
        val l = withDefaults(p.light, base, dark = false)
        val d = withDefaults(p.dark, base, dark = true)
        val opacity = p.backgroundOpacity.coerceIn(0f, 1f)
        val hasGradient = p.gradientLight.size >= 2 && p.gradientDark.size >= 2
        fun alphaColor(argb: Int): Color = Color(argb).copy(alpha = Color(argb).alpha * opacity)
        fun hex(color: Color): Long = color.toArgb().toLong() and 0xFFFFFFFFL
        val lightBg = alphaColor(p.gradientLight.firstOrNull() ?: l.keyboardBg)
        val darkBg = alphaColor(p.gradientDark.firstOrNull() ?: d.keyboardBg)
        val background = if (hasGradient) BackgroundConfig(
            type = "gradient",
            colors = p.gradientLight.map { hex(alphaColor(it)) },
            colorsDark = p.gradientDark.map { hex(alphaColor(it)) },
            angle = p.gradientAngle,
        ) else null
        return base.copy(
            id = ID,
            name = NAME,
            keyboardBgLight = lightBg,
            keyboardBgDark = darkBg,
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
            candidateBarBgLight = Color(l.candidateBarBg!!),
            candidateBarBgDark = Color(d.candidateBarBg!!),
            candidateTextColorLight = Color(l.candidateText!!),
            candidateTextColorDark = Color(d.candidateText!!),
            candidateSelectedTextColorLight = Color(l.candidateSelectedText!!),
            candidateSelectedTextColorDark = Color(d.candidateSelectedText!!),
            dividerColorLight = Color(l.divider!!),
            dividerColorDark = Color(d.divider!!),
            surfaceLight = Color(l.surface!!),
            surfaceDark = Color(d.surface!!),
            enterKeyLight = Color(l.enterKeyBg!!),
            enterKeyDark = Color(d.enterKeyBg!!),
            specialKeyTextColorLight = Color(l.specialKeyText!!),
            specialKeyTextColorDark = Color(d.specialKeyText!!),
            keyboardBackground = background,
            keyBackground = null,
            candidateBarBackground = null,
            isDynamic = false,
            useThemeColors = false,
        )
    }

    fun encode(p: CustomPalette): String = JSONObject()
        .put("baseId", p.baseId)
        .put("light", colorsJson(p.light))
        .put("dark", colorsJson(p.dark))
        .put("gradientAngle", p.gradientAngle)
        .put("gradientLight", intsJson(p.gradientLight))
        .put("gradientDark", intsJson(p.gradientDark))
        .put("backgroundOpacity", p.backgroundOpacity.toDouble())
        .toString()

    fun decode(text: String?): CustomPalette? {
        if (text.isNullOrBlank()) return null
        return runCatching {
            val o = JSONObject(text)
            CustomPalette(
                baseId = o.getString("baseId"),
                light = colorsFromJson(o.getJSONObject("light")),
                dark = colorsFromJson(o.getJSONObject("dark")),
                gradientAngle = o.optInt("gradientAngle", 0),
                gradientLight = intsFromJson(o.optJSONArray("gradientLight")),
                gradientDark = intsFromJson(o.optJSONArray("gradientDark")),
                backgroundOpacity = o.optDouble("backgroundOpacity", 1.0).toFloat().coerceIn(0f, 1f),
            )
        }.getOrNull()
    }

    /** 独立导出的配色 JSON：带 format / version 与 palette 对象。 */
    fun encodeExport(p: CustomPalette): String = JSONObject()
        .put("format", EXPORT_FORMAT)
        .put("version", EXPORT_VERSION)
        .put("palette", JSONObject(encode(p)))
        .toString()

    fun decodeExport(text: String): CustomPalette? = runCatching {
        val o = JSONObject(text)
        if (o.getString("format") != EXPORT_FORMAT) return@runCatching null
        if (o.getInt("version") != EXPORT_VERSION) return@runCatching null
        decode(o.getJSONObject("palette").toString())
    }.getOrNull()

    /** 导出配色 JSON 到应用私有目录（再由 [share] 通过 FileProvider 分享出去）。 */
    fun exportFile(context: Context, p: CustomPalette): File {
        val dir = File(File(context.filesDir, "color_themes"), "export").apply { mkdirs() }
        val out = File(dir, "zuto-color-theme.json")
        out.writeText(encodeExport(p), Charsets.UTF_8)
        return out
    }

    /** 分享导出的配色 JSON（和其它 FileProvider 分享一样需要 ClipData 才能在 Android 15 分享面板读到）。 */
    fun share(context: Context, p: CustomPalette): Boolean = runCatching {
        val out = exportFile(context, p)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("color-theme", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "分享配色").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = intent.clipData
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    private fun colorsJson(c: CustomColors): JSONObject {
        val o = JSONObject()
            .put("keyboardBg", c.keyboardBg)
            .put("keyBg", c.keyBg)
            .put("keyText", c.keyText)
            .put("specialKeyBg", c.specialKeyBg)
            .put("accent", c.accent)
        c.specialKeyText?.let { o.put("specialKeyText", it) }
        c.enterKeyBg?.let { o.put("enterKeyBg", it) }
        c.candidateBarBg?.let { o.put("candidateBarBg", it) }
        c.candidateText?.let { o.put("candidateText", it) }
        c.candidateSelectedText?.let { o.put("candidateSelectedText", it) }
        c.divider?.let { o.put("divider", it) }
        c.surface?.let { o.put("surface", it) }
        return o
    }

    private fun colorsFromJson(o: JSONObject): CustomColors = CustomColors(
        keyboardBg = o.getInt("keyboardBg"),
        keyBg = o.getInt("keyBg"),
        keyText = o.getInt("keyText"),
        specialKeyBg = o.getInt("specialKeyBg"),
        accent = o.getInt("accent"),
        specialKeyText = o.optNullableInt("specialKeyText"),
        enterKeyBg = o.optNullableInt("enterKeyBg"),
        candidateBarBg = o.optNullableInt("candidateBarBg"),
        candidateText = o.optNullableInt("candidateText"),
        candidateSelectedText = o.optNullableInt("candidateSelectedText"),
        divider = o.optNullableInt("divider"),
        surface = o.optNullableInt("surface"),
    )

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) getInt(key) else null

    private fun intsJson(values: List<Int>): JSONArray = JSONArray().also { array ->
        values.forEach { array.put(it) }
    }

    private fun intsFromJson(array: JSONArray?): List<Int> {
        if (array == null) return emptyList()
        val out = ArrayList<Int>(array.length())
        for (i in 0 until array.length()) {
            runCatching { out.add(array.getInt(i)) }
        }
        return out
    }
}
