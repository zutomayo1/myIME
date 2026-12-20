package com.kingzcheung.xime.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kingzcheung.xime.ui.theme.KeyShape
import org.json.JSONObject

/** 每键独立外观里的轮廓档位（不带「跟随」，null 表示跟随全局）。 */
enum class KeyOverrideShape(val id: String, val title: String, val shape: KeyShape?) {
    SHARP("sharp", "直角", KeyShape.SHARP),
    SQUARE("square", "方形", KeyShape.SQUARE),
    ROUNDED("rounded", "圆角", KeyShape.ROUNDED),
    ROUNDER("rounder", "大圆角", KeyShape.ROUNDER),
    CAPSULE("capsule", "胶囊", null);

    companion object {
        fun fromId(id: String?): KeyOverrideShape? = entries.firstOrNull { it.id == id }
    }
}

/** 单个字母键的外观覆盖；各项为 null 表示跟随全局。颜色和贴纸仍分别存在 KeyTints / KeyStickers。 */
data class KeyOverride(
    val shape: KeyOverrideShape? = null,
    val font: KeyFontStyle? = null,
    val pressEffect: PressEffectStyle? = null,
) {
    val isEmpty: Boolean get() = shape == null && font == null && pressEffect == null

    companion object {
        val NONE = KeyOverride()
    }
}

/** 逐键外观：只认单个 a–z 字母；pref key_overrides 存 JSON（如 {"a":{"shape":"capsule","font":"serif"}}）。 */
object KeyOverrides {
    const val PREF_KEY = "key_overrides"
    var current by mutableStateOf<Map<String, KeyOverride>>(emptyMap())
        private set

    fun forText(text: String): KeyOverride? {
        if (text.length != 1) return null
        val c = text[0].lowercaseChar()
        if (c !in 'a'..'z') return null
        return current[c.toString()]
    }

    fun shapeFor(text: String): KeyOverrideShape? = forText(text)?.shape
    fun fontFor(text: String): KeyFontStyle? = forText(text)?.font
    fun pressFor(text: String): PressEffectStyle? = forText(text)?.pressEffect

    fun encode(map: Map<String, KeyOverride>): String {
        val root = JSONObject()
        for ((key, o) in map) {
            if (o.isEmpty) continue
            val obj = JSONObject()
            o.shape?.let { obj.put("shape", it.id) }
            o.font?.let { obj.put("font", it.id) }
            o.pressEffect?.let { obj.put("press", it.id) }
            root.put(key, obj)
        }
        return root.toString()
    }

    fun decode(text: String?): Map<String, KeyOverride> {
        if (text.isNullOrBlank()) return emptyMap()
        return runCatching {
            val root = JSONObject(text)
            val out = LinkedHashMap<String, KeyOverride>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val key = keys.next()
                if (key.length != 1 || key[0] !in 'a'..'z') continue
                val obj = root.optJSONObject(key) ?: continue
                val o = KeyOverride(
                    shape = obj.optString("shape").takeIf { it.isNotEmpty() }?.let { KeyOverrideShape.fromId(it) },
                    font = obj.optString("font").takeIf { it.isNotEmpty() }?.let { KeyFontStyle.fromId(it) },
                    pressEffect = obj.optString("press").takeIf { it.isNotEmpty() }?.let { PressEffectStyle.fromId(it) },
                )
                if (!o.isEmpty) out[key] = o
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun load(context: Context) {
        current = decode(SettingsPreferences.getPrefsPublic(context).getString(PREF_KEY, null))
    }

    /** 整套替换（皮肤包导入用）。 */
    fun replace(context: Context, map: Map<String, KeyOverride>) {
        current = map.toMap()
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(map)).apply()
    }

    /** 设置一个字母键的覆盖；null 或全空 = 跟随全局（删除覆盖）。 */
    fun set(context: Context, letter: String, override: KeyOverride?) {
        if (letter.length != 1) return
        val key = letter.lowercase()
        if (key[0] !in 'a'..'z') return
        val next = current.toMutableMap()
        if (override == null || override.isEmpty) next.remove(key) else next[key] = override
        current = next
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(next)).apply()
    }
}
