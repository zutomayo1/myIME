package com.kingzcheung.xime.ui.theme

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kingzcheung.xime.settings.SettingsPreferences
import org.json.JSONObject

enum class LookBorderTone(val id: String, val title: String) {
    ACCENT("accent", "强调色"),
    WHITE("white", "白"),
    BLACK("black", "黑");

    companion object {
        fun fromId(id: String?): LookBorderTone = entries.firstOrNull { it.id == id } ?: ACCENT
    }
}

enum class LookShadowDirection(val id: String, val title: String) {
    BOTTOM("bottom", "下"),
    TOP("top", "上"),
    LEFT("left", "左"),
    RIGHT("right", "右");

    companion object {
        fun fromId(id: String?): LookShadowDirection = entries.firstOrNull { it.id == id } ?: BOTTOM
    }
}

enum class LookTexture(val id: String, val title: String) {
    NONE("none", "无"),
    STRIPES("stripes", "斜纹"),
    DOTS("dots", "点阵"),
    HONEYCOMB("honeycomb", "蜂窝");

    companion object {
        fun fromId(id: String?): LookTexture = entries.firstOrNull { it.id == id } ?: NONE
    }
}

/** Visual Style Builder 的可调层：高光 / 边框（可发光）/ 阴影（方向）/ 纹理。叠加在现有视觉样式和键帽材质之上。 */
data class LookLayers(
    val highlight: Float = 0.18f,
    val highlightReach: Float = 0.40f,
    val borderWidth: Float = 1.5f,
    val borderTone: LookBorderTone = LookBorderTone.ACCENT,
    val borderGlow: Float = 0.25f,
    val shadowDepth: Float = 0.15f,
    val shadowDirection: LookShadowDirection = LookShadowDirection.BOTTOM,
    val texture: LookTexture = LookTexture.NONE,
    val textureOpacity: Float = 0.10f,
) {
    companion object {
        val DEFAULT = LookLayers()
    }
}

data class BuiltLook(val enabled: Boolean = false, val layers: LookLayers = LookLayers.DEFAULT)

/** 外观 Builder 的开关和层参数；pref look_builder 存 JSON。只在开启时才画。 */
object LookBuilder {
    const val PREF_KEY = "look_builder"
    var current by mutableStateOf(BuiltLook())
        private set

    fun load(context: Context) {
        current = decode(SettingsPreferences.getPrefsPublic(context).getString(PREF_KEY, null))
    }

    fun save(context: Context, look: BuiltLook) {
        current = look.normalized()
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_KEY, encode(current)).apply()
    }

    fun encode(look: BuiltLook): String {
        val l = look.layers
        return JSONObject()
            .put("enabled", look.enabled)
            .put("highlight", l.highlight.toDouble())
            .put("highlightReach", l.highlightReach.toDouble())
            .put("borderWidth", l.borderWidth.toDouble())
            .put("borderTone", l.borderTone.id)
            .put("borderGlow", l.borderGlow.toDouble())
            .put("shadowDepth", l.shadowDepth.toDouble())
            .put("shadowDirection", l.shadowDirection.id)
            .put("texture", l.texture.id)
            .put("textureOpacity", l.textureOpacity.toDouble())
            .toString()
    }

    fun decode(text: String?): BuiltLook {
        if (text.isNullOrBlank()) return BuiltLook()
        return runCatching {
            val o = JSONObject(text)
            BuiltLook(
                enabled = o.optBoolean("enabled", false),
                layers = LookLayers(
                    highlight = o.optDouble("highlight", LookLayers.DEFAULT.highlight.toDouble()).toFloat(),
                    highlightReach = o.optDouble("highlightReach", LookLayers.DEFAULT.highlightReach.toDouble()).toFloat(),
                    borderWidth = o.optDouble("borderWidth", LookLayers.DEFAULT.borderWidth.toDouble()).toFloat(),
                    borderTone = LookBorderTone.fromId(o.optString("borderTone")),
                    borderGlow = o.optDouble("borderGlow", LookLayers.DEFAULT.borderGlow.toDouble()).toFloat(),
                    shadowDepth = o.optDouble("shadowDepth", LookLayers.DEFAULT.shadowDepth.toDouble()).toFloat(),
                    shadowDirection = LookShadowDirection.fromId(o.optString("shadowDirection")),
                    texture = LookTexture.fromId(o.optString("texture")),
                    textureOpacity = o.optDouble("textureOpacity", LookLayers.DEFAULT.textureOpacity.toDouble()).toFloat(),
                ),
            ).normalized()
        }.getOrDefault(BuiltLook())
    }

    private fun BuiltLook.normalized(): BuiltLook = copy(layers = layers.copy(
        highlight = layers.highlight.coerceIn(0f, 1f),
        highlightReach = layers.highlightReach.coerceIn(0.05f, 1f),
        borderWidth = layers.borderWidth.coerceIn(0f, 4f),
        borderGlow = layers.borderGlow.coerceIn(0f, 1f),
        shadowDepth = layers.shadowDepth.coerceIn(0f, 1f),
        textureOpacity = layers.textureOpacity.coerceIn(0f, 0.5f),
    ))
}
