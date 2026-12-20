package com.kingzcheung.xime.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color

/** 逐键配色：给字母键单独挑一个底色 / 字色，浅色和深色主题各一对（保证可读）。 */
enum class KeyTint(
    val id: String,
    val title: String,
    private val lightBg: Long,
    private val lightFg: Long,
    private val darkBg: Long,
    private val darkFg: Long,
) {
    RED("red", "红", 0xFFFFDAD6, 0xFF7A1500, 0xFF5C1B16, 0xFFFFDAD6),
    ORANGE("orange", "橙", 0xFFFFE0C2, 0xFF6E3600, 0xFF5C2D00, 0xFFFFE0C2),
    YELLOW("yellow", "黄", 0xFFFFF1B8, 0xFF5A4500, 0xFF4F3E00, 0xFFFFF1B8),
    GREEN("green", "绿", 0xFFC8F2C4, 0xFF134F1A, 0xFF1C4A22, 0xFFC8F2C4),
    BLUE("blue", "蓝", 0xFFD2E4FF, 0xFF0B3D73, 0xFF1D3A5E, 0xFFD2E4FF),
    PURPLE("purple", "紫", 0xFFEAD8FF, 0xFF4A1E78, 0xFF3D2859, 0xFFEAD8FF),
    PINK("pink", "粉", 0xFFFFD9E7, 0xFF6E1E45, 0xFF5A243B, 0xFFFFD9E7);

    fun background(dark: Boolean): Color = Color(0xFF000000 or (if (dark) darkBg else lightBg))
    fun foreground(dark: Boolean): Color = Color(0xFF000000 or (if (dark) darkFg else lightFg))

    companion object {
        fun fromId(id: String?): KeyTint? = entries.firstOrNull { it.id == id }
    }
}

/** 逐键配色映射（只认单个 a–z 字母），存成 "a:red,d:blue" 一行 pref，Compose state 可观察。 */
object KeyTints {
    const val PREF_KEY = "key_tints"
    var current by mutableStateOf<Map<String, KeyTint>>(emptyMap())
        private set

    fun forText(text: String): KeyTint? {
        if (text.length != 1) return null
        val c = text[0].lowercaseChar()
        if (c !in 'a'..'z') return null
        return current[c.toString()]
    }

    fun encode(map: Map<String, KeyTint>): String =
        map.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.id}" }

    fun decode(text: String?): Map<String, KeyTint> {
        if (text.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, KeyTint>()
        for (part in text.split(',')) {
            val key = part.substringBefore(':', "").trim().lowercase()
            val tint = KeyTint.fromId(part.substringAfter(':', "").trim()) ?: continue
            if (key.length == 1 && key[0] in 'a'..'z') map[key] = tint
        }
        return map
    }

    fun load(context: Context) {
        current = decode(SettingsPreferences.getPrefsPublic(context).getString(PREF_KEY, null))
    }

    /** 整套替换（皮肤包导入用）。 */
    fun replace(context: Context, map: Map<String, KeyTint>) {
        current = map.toMap()
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(map)).apply()
    }

    /** 给字母上色 / 换色；同一个颜色再点一次取消；[tint] 为 null（选了「无」）只取消。 */
    fun toggle(context: Context, letter: String, tint: KeyTint?) {
        if (letter.length != 1) return
        val key = letter.lowercase()
        if (key[0] !in 'a'..'z') return
        val next = current.toMutableMap()
        if (tint == null || next[key] == tint) next.remove(key) else next[key] = tint
        current = next
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(next)).apply()
    }

    /** 直接设成某个颜色；null 清除（每键定制对话框用）。 */
    fun set(context: Context, letter: String, tint: KeyTint?) {
        if (letter.length != 1) return
        val key = letter.lowercase()
        if (key[0] !in 'a'..'z') return
        val next = current.toMutableMap()
        if (tint == null) next.remove(key) else next[key] = tint
        current = next
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(next)).apply()
    }
}
