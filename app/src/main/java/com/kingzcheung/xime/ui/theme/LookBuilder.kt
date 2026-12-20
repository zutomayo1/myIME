package com.kingzcheung.xime.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.kingzcheung.xime.settings.SettingsPreferences
import org.json.JSONObject
import java.io.File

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

/** 键帽底覆盖：不覆盖（照旧用主题键色/材质）、渐变、或用户选的图片。 */
enum class LookKeyFill(val id: String, val title: String) {
    NONE("none", "不覆盖"),
    GRADIENT("gradient", "渐变"),
    IMAGE("image", "图片");

    companion object {
        fun fromId(id: String?): LookKeyFill = entries.firstOrNull { it.id == id } ?: NONE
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
    /** 键帽底覆盖；渐变用上下两色；图片是应用私有目录里的 keycap_bg 文件（hasKeyImage 表示开启）。 */
    val keyFill: LookKeyFill = LookKeyFill.NONE,
    val keyGradientFrom: Int = 0xFFFFFFFF.toInt(),
    val keyGradientTo: Int = 0xFFE3E7EE.toInt(),
    val hasKeyImage: Boolean = false,
) {
    companion object {
        val DEFAULT = LookLayers()
    }
}

/** 六个原视觉样式拆出来的可调层配方（先用它把外观层参数填好，之后仍可继续改）。 */
data class LookPreset(val id: String, val title: String, val layers: LookLayers)

object LookPresets {
    val all: List<LookPreset> = listOf(
        LookPreset("original", "原有", LookLayers(highlight = 0f, borderWidth = 0f, borderGlow = 0f, shadowDepth = 0f)),
        LookPreset("neon", "霓光", LookLayers(highlight = 0.04f, highlightReach = 0.20f, borderWidth = 1.8f,
            borderTone = LookBorderTone.ACCENT, borderGlow = 0.55f, shadowDepth = 0.06f)),
        LookPreset("facet", "折面", LookLayers(highlight = 0.16f, highlightReach = 0.35f, borderWidth = 0f,
            borderGlow = 0f, shadowDepth = 0.22f)),
        LookPreset("mechanical", "机械", LookLayers(highlight = 0.22f, highlightReach = 0.50f, borderWidth = 0.8f,
            borderTone = LookBorderTone.WHITE, borderGlow = 0.05f, shadowDepth = 0.40f)),
        LookPreset("jelly", "果冻", LookLayers(highlight = 0.35f, highlightReach = 0.55f, borderWidth = 0.5f,
            borderTone = LookBorderTone.WHITE, borderGlow = 0.15f, shadowDepth = 0.08f)),
        LookPreset("outline", "描边", LookLayers(highlight = 0.04f, highlightReach = 0.20f, borderWidth = 1.8f,
            borderTone = LookBorderTone.WHITE, borderGlow = 0f, shadowDepth = 0f)),
    )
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

    /** 用户选的键帽底图片：私有目录 look/keycap_bg。 */
    fun keyImageFile(context: Context): File = File(File(context.filesDir, "look"), "keycap_bg")

    fun writeKeyImage(context: Context, bytes: ByteArray): Result<Unit> = runCatching {
        require(bytes.size <= 8 * 1024 * 1024) { "图片太大（最多 8 MB）" }
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        require(options.outWidth > 0 && options.outHeight > 0) { "不是可用的图片" }
        val dir = File(context.filesDir, "look").apply { mkdirs() }
        File(dir, "keycap_bg").writeBytes(bytes)
    }

    fun importKeyImage(context: Context, uri: Uri): Result<Unit> = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (out.size() + n > 8 * 1024 * 1024) throw IllegalArgumentException("图片太大（最多 8 MB）")
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: error("无法读取这张图片")
        writeKeyImage(context, bytes).getOrThrow()
    }

    fun removeKeyImage(context: Context) {
        keyImageFile(context).delete()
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
            .put("keyFill", l.keyFill.id)
            .put("keyGradientFrom", l.keyGradientFrom)
            .put("keyGradientTo", l.keyGradientTo)
            .put("hasKeyImage", l.hasKeyImage)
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
                    keyFill = LookKeyFill.fromId(o.optString("keyFill")),
                    keyGradientFrom = o.optInt("keyGradientFrom", LookLayers.DEFAULT.keyGradientFrom),
                    keyGradientTo = o.optInt("keyGradientTo", LookLayers.DEFAULT.keyGradientTo),
                    hasKeyImage = o.optBoolean("hasKeyImage", false),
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
