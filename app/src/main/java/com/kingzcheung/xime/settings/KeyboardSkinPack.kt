package com.kingzcheung.xime.settings

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.content.FileProvider
import com.kingzcheung.xime.ui.theme.KeyCapMaterial
import com.kingzcheung.xime.ui.theme.KeyCapOutline
import com.kingzcheung.xime.ui.theme.KeyShape
import com.kingzcheung.xime.ui.theme.VisualStyle
import com.kingzcheung.xime.ui.theme.SpecialKeyShape
import com.kingzcheung.xime.ui.theme.SpaceGlyphStyle
import com.kingzcheung.xime.ui.theme.EnterIconStyle
import com.kingzcheung.xime.ui.theme.ShiftIconStyle
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.ui.theme.KeyboardSkins
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.ui.theme.BuiltLook
import com.kingzcheung.xime.ui.theme.LookLayers
import com.kingzcheung.xime.ui.theme.LookBuilder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 皮肤包里 skin.json 的内容。字段用稳定 id（不是显示名），缺省值等于当前默认外观。 */
@Serializable
data class KeyOverridePack(
    val shape: String? = null,
    val font: String? = null,
    val press: String? = null,
)

/** 外观 Builder（自定义外观层）在皮肤包里的参数；色 id 用稳定值。 */
@Serializable
data class LookBuilderPack(
    val enabled: Boolean = false,
    val highlight: Float = 0.18f,
    val highlightReach: Float = 0.40f,
    val borderWidth: Float = 1.5f,
    val borderTone: String = "accent",
    val borderGlow: Float = 0.25f,
    val shadowDepth: Float = 0.15f,
    val shadowDirection: String = "bottom",
    val texture: String = "none",
    val textureOpacity: Float = 0.10f,
    val keyFill: String = "none",
    val keyGradientFrom: Int = 0xFFFFFFFF.toInt(),
    val keyGradientTo: Int = 0xFFE3E7EE.toInt(),
    val hasKeyImage: Boolean = false,
)

/** 皮肤包里 skin.json 的内容。字段用稳定 id（不是显示名），缺省值等于当前默认外观。 */
@Serializable
data class SkinPackDocument(
    val format: String = KeyboardSkinPack.FORMAT,
    val version: Int = KeyboardSkinPack.VERSION,
    val name: String = KeyboardSkinPack.DEFAULT_NAME,
    val outline: String = KeyCapOutline.CLASSIC.id,
    val material: String = KeyCapMaterial.FLAT.id,
    /** 和原来「视觉样式」同一组选项（original / neon / facet）；选了键帽材质时它固定为 original。 */
    val visualStyle: String = VisualStyle.ORIGINAL.id,
    val specialAccent: Boolean = false,
    val specialShape: String = "follow",
    val spaceGlyph: String = "default",
    val enterIcon: String = "auto",
    val shiftIcon: String = "arrow",
    val keyShape: String = KeyShape.ROUNDED.id,
    val keyFont: String = KeyFontStyle.DEFAULT.id,
    val pressEffect: String = PressEffectStyle.NONE.id,
    val keyStickers: Map<String, String> = emptyMap(),
    val keyTints: Map<String, String> = emptyMap(),
    val keyOverrides: Map<String, KeyOverridePack> = emptyMap(),
    val lookBuilder: LookBuilderPack = LookBuilderPack(),
    /** 自定义配色（CustomColorTheme.encode 的 JSON 文本）；null = 包不带配色。 */
    val colorTheme: String? = null,
    /** 自定义字体在设备上显示的原文件名（字体字节在 zip 的 keyfont.ttf 里）。 */
    val customFontName: String? = null,
    /** 当前按键音色（如 mahjong/custom）；null = 旧包没记录，应用时不改音色。 */
    val keySoundStyle: String? = null,
)

/**
 * 键帽皮肤包：zip 里一份 skin.json（UTF-8），记录键帽轮廓、材质、视觉样式、特殊键造型、按键形状、字体、按下动效和逐键贴纸。
 * 只打形态参数，颜色/背景仍跟当前主题走。导出的 zip 在 files/skins/export/，走 FileProvider 分享。
 */
object KeyboardSkinPack {
    const val FORMAT = "zuto-keyboard-skin"
    /** v2 起带颜色主题 / 自定义字体 / 外观层；v1 旧包仍可读。 */
    const val VERSION = 2
    private const val LEGACY_VERSION = 1
    const val DEFAULT_NAME = "我的键帽皮肤"
    const val ENTRY_NAME = "skin.json"
    const val FONT_ENTRY = "keyfont.ttf"
    const val KEY_IMAGE_ENTRY = "keybg.bin"
    private const val MAX_DOCUMENT_BYTES = 64 * 1024
    private const val MAX_ZIP_BYTES = 24 * 1024 * 1024
    private const val MAX_FONT_BYTES = 16 * 1024 * 1024
    private const val MAX_KEY_IMAGE_BYTES = 8 * 1024 * 1024
    private val json = Json { ignoreUnknownKeys = true; prettyPrint = true; encodeDefaults = true }

    fun encode(doc: SkinPackDocument): String = json.encodeToString(SkinPackDocument.serializer(), doc)

    /** 解析并校验 skin.json；任何不认识的枚举 id 或格式/版本不对都抛 [IllegalArgumentException]。 */
    fun decode(text: String): SkinPackDocument {
        val doc = json.decodeFromString(SkinPackDocument.serializer(), text)
        require(doc.format == FORMAT) { "不是 Zuto 键帽皮肤包（format=${doc.format}）" }
        require(doc.version in LEGACY_VERSION..VERSION) {
            "不支持这个皮肤包版本（v${doc.version}，支持 v$LEGACY_VERSION–v$VERSION）"
        }
        require(doc.outline in KeyCapOutline.entries.map { it.id }) { "未知的键帽轮廓：${doc.outline}" }
        require(doc.material in KeyCapMaterial.entries.map { it.id }) { "未知的键帽材质：${doc.material}" }
        require(doc.visualStyle in VisualStyle.offered.map { it.id }) { "未知的视觉样式：${doc.visualStyle}" }
        require(doc.specialShape in SpecialKeyShape.entries.map { it.id }) { "未知的特殊键轮廓：${doc.specialShape}" }
        require(doc.spaceGlyph in SpaceGlyphStyle.entries.map { it.id }) { "未知的空格图案：${doc.spaceGlyph}" }
        require(doc.enterIcon in EnterIconStyle.entries.map { it.id }) { "未知的回车图标：${doc.enterIcon}" }
        require(doc.shiftIcon in ShiftIconStyle.entries.map { it.id }) { "未知的 Shift 图标：${doc.shiftIcon}" }
        require(doc.keyShape in KeyShape.entries.map { it.id }) { "未知的按键形状：${doc.keyShape}" }
        require(doc.keyFont in KeyFontStyle.entries.map { it.id }) { "未知的键帽字体：${doc.keyFont}" }
        require(doc.pressEffect in PressEffectStyle.entries.map { it.id }) { "未知的按下动效：${doc.pressEffect}" }
        require(doc.keyStickers.all { (key, value) ->
            key.length == 1 && key[0] in 'a'..'z' && KeySticker.fromId(value) != null
        }) { "按键贴纸格式不正确" }
        require(doc.keyTints.all { (key, value) ->
            key.length == 1 && key[0] in 'a'..'z' && KeyTint.fromId(value) != null
        }) { "按键配色格式不正确" }
        require(doc.keyOverrides.all { (key, value) ->
            key.length == 1 && key[0] in 'a'..'z' &&
                (value.shape == null || value.shape in KeyOverrideShape.entries.map { it.id }) &&
                (value.font == null || value.font in KeyFontStyle.entries.map { it.id }) &&
                (value.press == null || value.press in PressEffectStyle.entries.map { it.id })
        }) { "按键独立外观格式不正确" }
        require(doc.lookBuilder.borderTone in com.kingzcheung.xime.ui.theme.LookBorderTone.entries.map { it.id }) {
            "未知的边框颜色：${doc.lookBuilder.borderTone}"
        }
        require(doc.lookBuilder.shadowDirection in com.kingzcheung.xime.ui.theme.LookShadowDirection.entries.map { it.id }) {
            "未知的阴影方向：${doc.lookBuilder.shadowDirection}"
        }
        require(doc.lookBuilder.texture in com.kingzcheung.xime.ui.theme.LookTexture.entries.map { it.id }) {
            "未知的纹理：${doc.lookBuilder.texture}"
        }
        require(doc.lookBuilder.keyFill in com.kingzcheung.xime.ui.theme.LookKeyFill.entries.map { it.id }) {
            "未知的键帽底：${doc.lookBuilder.keyFill}"
        }
        require(doc.colorTheme == null || com.kingzcheung.xime.ui.theme.CustomColorTheme.decode(doc.colorTheme) != null) {
            "配色主题格式不正确"
        }
        return doc.copy(name = doc.name.trim().ifBlank { DEFAULT_NAME }.take(40))
    }

    /** 从 zip 字节里找 skin.json（忽略目录、大小写），读出来校验。 */
    fun readZip(bytes: ByteArray): SkinPackDocument {
        require(bytes.size <= MAX_ZIP_BYTES) { "皮肤包超过 ${MAX_ZIP_BYTES / 1024} KB 上限" }
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.substringAfterLast('/').equals(ENTRY_NAME, ignoreCase = true)) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(4096)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        if (out.size() + n > MAX_DOCUMENT_BYTES) throw IllegalArgumentException("skin.json 超过 64 KB 上限")
                        out.write(buf, 0, n)
                    }
                    return decode(out.toString(Charsets.UTF_8.name()))
                }
                entry = zip.nextEntry
            }
        }
        throw IllegalArgumentException("皮肤包里没有 skin.json")
    }

    /** 读 zip 里可选的附带文件（自定义字体 / 键帽底图片）；没有或超限返回 null/抛错。 */
    private fun readZipExtra(bytes: ByteArray, entryName: String, cap: Int, tooBig: String): ByteArray? {
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory && entry.name.substringAfterLast('/').equals(entryName, ignoreCase = true)) {
                    val out = ByteArrayOutputStream()
                    val buf = ByteArray(8192)
                    while (true) {
                        val n = zip.read(buf)
                        if (n < 0) break
                        if (out.size() + n > cap) throw IllegalArgumentException(tooBig)
                        out.write(buf, 0, n)
                    }
                    return out.toByteArray()
                }
                entry = zip.nextEntry
            }
        }
        return null
    }

    /** 把当前形态设置打包成 zip 放在 files/skins/export/。 */
    fun export(context: Context): File {
        val doc = SkinPackDocument(
            name = SettingsPreferences.getKeycapSkinName(context) ?: DEFAULT_NAME,
            outline = SettingsPreferences.getKeyCapOutline(context).id,
            material = KeyboardSkins.current.material.id,
            visualStyle = VisualStyles.current.id,
            specialAccent = SettingsPreferences.isKeyCapSpecialAccentEnabled(context),
            specialShape = KeyboardSkins.current.specialShape.id,
            spaceGlyph = KeyboardSkins.current.spaceGlyph.id,
            enterIcon = KeyboardSkins.current.enterIcon.id,
            shiftIcon = KeyboardSkins.current.shiftIcon.id,
            keyShape = SettingsPreferences.getKeyShape(context).id,
            keyFont = KeyboardSkins.current.keyFont.id,
            pressEffect = KeyboardSkins.current.pressEffect.id,
            keyStickers = KeyStickers.current.mapValues { it.value.id },
            keyTints = KeyTints.current.mapValues { it.value.id },
            keyOverrides = KeyOverrides.current.mapValues { (_, o) ->
                KeyOverridePack(shape = o.shape?.id, font = o.font?.id, press = o.pressEffect?.id)
            },
            lookBuilder = LookBuilder.current.let { look -> LookBuilderPack(
                enabled = look.enabled,
                highlight = look.layers.highlight,
                highlightReach = look.layers.highlightReach,
                borderWidth = look.layers.borderWidth,
                borderTone = look.layers.borderTone.id,
                borderGlow = look.layers.borderGlow,
                shadowDepth = look.layers.shadowDepth,
                shadowDirection = look.layers.shadowDirection.id,
                texture = look.layers.texture.id,
                textureOpacity = look.layers.textureOpacity,
                keyFill = look.layers.keyFill.id,
                keyGradientFrom = look.layers.keyGradientFrom,
                keyGradientTo = look.layers.keyGradientTo,
                hasKeyImage = look.layers.hasKeyImage && LookBuilder.keyImageFile(context).isFile,
            ) },
            colorTheme = com.kingzcheung.xime.ui.theme.CustomColorTheme.palette?.let {
                com.kingzcheung.xime.ui.theme.CustomColorTheme.encode(it)
            },
            customFontName = CustomKeyFonts.name?.takeIf { CustomKeyFonts.family != null },
        )
        val dir = File(File(context.filesDir, "skins"), "export")
        dir.mkdirs()
        val out = File(dir, "zuto-keyboard-skin.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            zip.putNextEntry(ZipEntry(ENTRY_NAME))
            zip.write(encode(doc).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
            if (CustomKeyFonts.family != null) {
                val font = CustomKeyFonts.fontFile(context)
                if (font.isFile) {
                    zip.putNextEntry(ZipEntry(FONT_ENTRY))
                    zip.write(font.readBytes())
                    zip.closeEntry()
                }
            }
            if (LookBuilder.current.layers.hasKeyImage) {
                val img = LookBuilder.keyImageFile(context)
                if (img.isFile) {
                    zip.putNextEntry(ZipEntry(KEY_IMAGE_ENTRY))
                    zip.write(img.readBytes())
                    zip.closeEntry()
                }
            }
        }
        return out
    }

    /** 分享导出的皮肤包（Android 15 分享面板需要 ClipData 才能读 FileProvider）。 */
    fun share(context: Context): Boolean = runCatching {
        val out = export(context)
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newRawUri("skin", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "分享键帽皮肤").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = intent.clipData
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    /** 读用户选的 zip、校验、套用为当前皮肤；返回皮肤名。 */
    fun import(context: Context, uri: Uri): Result<String> = runCatching {
        val input = context.contentResolver.openInputStream(uri) ?: error("无法读取这个文件")
        val bytes = input.use { stream ->
            val out = ByteArrayOutputStream()
            val buf = ByteArray(8192)
            while (true) {
                val n = stream.read(buf)
                if (n < 0) break
                if (out.size() + n > MAX_ZIP_BYTES) throw IllegalArgumentException("皮肤包超过 ${MAX_ZIP_BYTES / 1024} KB 上限")
                out.write(buf, 0, n)
            }
            out.toByteArray()
        }
        val doc = readZip(bytes)
        readZipExtra(bytes, FONT_ENTRY, MAX_FONT_BYTES, "字体文件超过 16 MB")?.let { fontBytes ->
            CustomKeyFonts.restore(context, fontBytes, doc.customFontName).getOrThrow()
        }
        readZipExtra(bytes, KEY_IMAGE_ENTRY, MAX_KEY_IMAGE_BYTES, "键帽底图片超过 8 MB")?.let { imageBytes ->
            LookBuilder.writeKeyImage(context, imageBytes).getOrThrow()
        }
        val material = KeyCapMaterial.fromId(doc.material)
        // 材质与视觉样式共用同一个「外观」选择：选了材质就固定成原有外观，避免两套叠加。
        val style = if (material != KeyCapMaterial.FLAT) VisualStyle.ORIGINAL else VisualStyle.fromId(doc.visualStyle)
        SettingsPreferences.setVisualStyle(context, style)
        SettingsPreferences.setKeyCapMaterial(context, material)
        SettingsPreferences.setKeyCapOutline(context, KeyCapOutline.fromId(doc.outline))
        SettingsPreferences.setKeyCapSpecialAccentEnabled(context, doc.specialAccent)
        SettingsPreferences.setSpecialKeyShape(context, SpecialKeyShape.fromId(doc.specialShape))
        SettingsPreferences.setSpaceGlyphStyle(context, SpaceGlyphStyle.fromId(doc.spaceGlyph))
        SettingsPreferences.setEnterIconStyle(context, EnterIconStyle.fromId(doc.enterIcon))
        SettingsPreferences.setShiftIconStyle(context, ShiftIconStyle.fromId(doc.shiftIcon))
        SettingsPreferences.setKeyShape(context, KeyShape.fromId(doc.keyShape))
        val wantedFont = KeyFontStyle.fromId(doc.keyFont)
        // 包里有字体已先恢复；本机仍没有自定义字体就退回默认，不留选着「自定义」却没字体的状态。
        SettingsPreferences.setKeyFontStyle(context,
            if (wantedFont == KeyFontStyle.CUSTOM && CustomKeyFonts.family == null) KeyFontStyle.DEFAULT else wantedFont)
        SettingsPreferences.setPressEffectStyle(context, PressEffectStyle.fromId(doc.pressEffect))
        KeyStickers.replace(context, doc.keyStickers.mapNotNull { (key, value) ->
            KeySticker.fromId(value)?.let { key to it }
        }.toMap())
        KeyTints.replace(context, doc.keyTints.mapNotNull { (key, value) ->
            KeyTint.fromId(value)?.let { key to it }
        }.toMap())
        KeyOverrides.replace(context, doc.keyOverrides.mapNotNull { (key, p) ->
            val o = KeyOverride(
                shape = p.shape?.let { KeyOverrideShape.fromId(it) },
                font = p.font?.let { KeyFontStyle.fromId(it) },
                pressEffect = p.press?.let { PressEffectStyle.fromId(it) },
            )
            if (o.isEmpty) null else key to o
        }.toMap())
        doc.lookBuilder.let { lb ->
            LookBuilder.save(context, BuiltLook(
                enabled = lb.enabled,
                layers = LookLayers(
                    highlight = lb.highlight,
                    highlightReach = lb.highlightReach,
                    borderWidth = lb.borderWidth,
                    borderTone = com.kingzcheung.xime.ui.theme.LookBorderTone.fromId(lb.borderTone),
                    borderGlow = lb.borderGlow,
                    shadowDepth = lb.shadowDepth,
                    shadowDirection = com.kingzcheung.xime.ui.theme.LookShadowDirection.fromId(lb.shadowDirection),
                    texture = com.kingzcheung.xime.ui.theme.LookTexture.fromId(lb.texture),
                    textureOpacity = lb.textureOpacity,
                    keyFill = com.kingzcheung.xime.ui.theme.LookKeyFill.fromId(lb.keyFill),
                    keyGradientFrom = lb.keyGradientFrom,
                    keyGradientTo = lb.keyGradientTo,
                    hasKeyImage = lb.hasKeyImage && LookBuilder.keyImageFile(context).isFile,
                ),
            ))
        }
        doc.colorTheme?.let { text ->
            val palette = com.kingzcheung.xime.ui.theme.CustomColorTheme.decode(text)
                ?: error("配色主题格式不正确")
            com.kingzcheung.xime.ui.theme.CustomColorTheme.save(context, palette)
            SettingsPreferences.setKeyboardTheme(context, com.kingzcheung.xime.ui.theme.CustomColorTheme.ID)
        }
        SettingsPreferences.setKeycapSkinName(context, doc.name)
        KeyboardThemes.reload(context)
        doc.name
    }
}
