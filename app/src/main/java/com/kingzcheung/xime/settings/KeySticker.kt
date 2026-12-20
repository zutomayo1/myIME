package com.kingzcheung.xime.settings

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** 字母键上的小贴纸（逐键设置）：星星 / 爱心 / 猫爪 / 小花 / 樱桃。 */
enum class KeySticker(val id: String, val title: String, val glyph: String) {
    STAR("star", "星星", "⭐"),
    HEART("heart", "爱心", "❤️"),
    PAW("paw", "猫爪", "🐾"),
    FLOWER("flower", "小花", "🌸"),
    CHERRY("cherry", "樱桃", "🍒");

    companion object {
        fun fromId(id: String?): KeySticker? = entries.firstOrNull { it.id == id }
    }
}

/**
 * 逐键贴纸：只认 a–z 的单个字母键。存成 "a:star,b:paw" 这样的一行 pref；状态是 Compose state，
 * 改了键盘上的字马上跟着变。贴纸画在键帽左上角，不替换字母，不挡角标。
 */
object KeyStickers {
    const val PREF_KEY = "key_stickers"
    var current by mutableStateOf<Map<String, KeySticker>>(emptyMap())
        private set

    fun forText(text: String): KeySticker? {
        if (text.length != 1) return null
        val c = text[0].lowercaseChar()
        if (c !in 'a'..'z') return null
        return current[c.toString()]
    }

    fun encode(map: Map<String, KeySticker>): String =
        map.entries.sortedBy { it.key }.joinToString(",") { "${it.key}:${it.value.id}" }

    fun decode(text: String?): Map<String, KeySticker> {
        if (text.isNullOrBlank()) return emptyMap()
        val map = LinkedHashMap<String, KeySticker>()
        for (part in text.split(',')) {
            val key = part.substringBefore(':', "").trim().lowercase()
            val sticker = KeySticker.fromId(part.substringAfter(':', "").trim()) ?: continue
            if (key.length == 1 && key[0] in 'a'..'z') map[key] = sticker
        }
        return map
    }

    fun load(context: Context) {
        current = decode(SettingsPreferences.getPrefsPublic(context).getString(PREF_KEY, null))
    }

    /** 整套替换（皮肤包导入用），同时写回 pref。 */
    fun replace(context: Context, map: Map<String, KeySticker>) {
        current = map.toMap()
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(map)).apply()
    }

    /** 给一个字母贴 / 换贴纸；同一个贴纸再贴一次就取消；[sticker] 为 null（选了「无」）只取消。 */
    fun toggle(context: Context, letter: String, sticker: KeySticker?) {
        if (letter.length != 1) return
        val key = letter.lowercase()
        if (key[0] !in 'a'..'z') return
        val next = current.toMutableMap()
        if (sticker == null || next[key] == sticker) next.remove(key) else next[key] = sticker
        current = next
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(next)).apply()
    }

    /** 直接设成某个贴纸；null 清除（每键定制对话框用）。 */
    fun set(context: Context, letter: String, sticker: KeySticker?) {
        if (letter.length != 1) return
        val key = letter.lowercase()
        if (key[0] !in 'a'..'z') return
        val next = current.toMutableMap()
        if (sticker == null) next.remove(key) else next[key] = sticker
        current = next
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(next)).apply()
    }
}
