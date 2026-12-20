package com.kingzcheung.xime.settings

import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.font.FontFamily
import java.io.File

/**
 * 用户导入的键帽主字字体：一个 .ttf / .otf 复制到私有目录 files/fonts/keycap_custom_font，
 * 字体名存在 pref custom_key_font_name。导入后立刻切到 KeyFontStyle.CUSTOM；移除时退回默认。
 */
object CustomKeyFonts {
    const val PREF_NAME = "custom_key_font_name"
    private const val STORED_NAME = "keycap_custom_font"
    private const val MAX_BYTES = 16 * 1024 * 1024

    /** 文件里原本的文件名（去掉路径），给设置页显示。 */
    var name by mutableStateOf<String?>(null)
        private set
    var family by mutableStateOf<FontFamily?>(null)
        private set

    fun fontFile(context: Context): File = File(File(context.filesDir, "fonts"), STORED_NAME)

    fun load(context: Context) {
        val saved = SettingsPreferences.getPrefsPublic(context).getString(PREF_NAME, null)
        name = saved?.takeIf { it.isNotBlank() }
        val f = fontFile(context)
        family = if (name != null && f.isFile) runCatching { FontFamily(Typeface.createFromFile(f)) }.getOrNull() else null
    }

    /** 选了一个字体文件：检查扩展名/大小/字体头，复制进私有目录并设为当前键帽字体。 */
    fun import(context: Context, uri: Uri): Result<String> = runCatching {
        val resolver = context.contentResolver
        val display = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        val fileName = display?.trim()?.ifBlank { null } ?: "自定义字体"
        val ext = fileName.substringAfterLast('.', "").lowercase()
        require(ext == "ttf" || ext == "otf") { "只支持 .ttf / .otf 字体文件" }
        val bytes = resolver.openInputStream(uri)?.use { input ->
            val out = java.io.ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = input.read(buf)
                if (n < 0) break
                if (out.size() + n > MAX_BYTES) throw IllegalArgumentException("字体文件太大（最多 16 MB）")
                out.write(buf, 0, n)
            }
            out.toByteArray()
        } ?: error("无法读取这个文件")
        val shown = installBytes(context, bytes, fileName)
        SettingsPreferences.setKeyFontStyle(context, KeyFontStyle.CUSTOM)
        shown
    }

    /** 写进字体文件并设为可用的自定义字体（不切换当前字体）；读取/皮肤包导入用。 */
    fun installBytes(context: Context, bytes: ByteArray, fileName: String): String {
        require(bytes.size <= MAX_BYTES) { "字体文件太大（最多 16 MB）" }
        require(isFontFile(bytes)) { "不是可用的字体文件" }
        val dir = File(context.filesDir, "fonts").apply { mkdirs() }
        val tmp = File(dir, "$STORED_NAME.tmp")
        val dest = File(dir, STORED_NAME)
        tmp.writeBytes(bytes)
        val face = try {
            Typeface.createFromFile(tmp)
        } catch (e: Exception) {
            tmp.delete()
            throw IllegalArgumentException("无法解析这个字体")
        }
        if (dest.exists()) dest.delete()
        if (!tmp.renameTo(dest)) {
            tmp.copyTo(dest, overwrite = true)
            tmp.delete()
        }
        val shown = fileName.trim().take(48).ifBlank { "自定义字体" }
        name = shown
        family = FontFamily(face)
        SettingsPreferences.getPrefsPublic(context).edit().putString(PREF_NAME, shown).apply()
        return shown
    }

    /** 皮肤包带的字体字节：恢复可用，但不改当前字体选择（是否选 custom 由皮肤包的 keyFont 决定）。 */
    fun restore(context: Context, bytes: ByteArray, fileName: String?): Result<String> = runCatching {
        installBytes(context, bytes, fileName?.takeIf { it.isNotBlank() } ?: "自定义字体")
    }

    fun remove(context: Context) {
        fontFile(context).delete()
        SettingsPreferences.getPrefsPublic(context).edit().remove(PREF_NAME).apply()
        name = null
        family = null
        if (com.kingzcheung.xime.ui.theme.KeyboardSkins.current.keyFont == KeyFontStyle.CUSTOM) {
            SettingsPreferences.setKeyFontStyle(context, KeyFontStyle.DEFAULT)
        }
    }

    /** sfnt 头：TTF 0x00010000 / true / typ1，或 OTF 的 OTTO。 */
    private fun isFontFile(bytes: ByteArray): Boolean {
        if (bytes.size < 4) return false
        val tag = String(bytes, 0, 4, Charsets.ISO_8859_1)
        return tag == "OTTO" || tag == "true" || tag == "typ1" || tag == "\u0000\u0001\u0000\u0000"
    }
}
