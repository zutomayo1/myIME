package com.kingzcheung.xime.settings

import android.content.Context
import androidx.compose.ui.graphics.toArgb
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import androidx.core.content.FileProvider
import androidx.compose.ui.graphics.asAndroidBitmap
import android.content.ClipData
import android.content.Intent
import com.kingzcheung.xime.ui.theme.CustomColorTheme
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.ui.theme.KeyCapMaterial
import com.kingzcheung.xime.ui.theme.LookBuilder
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 新一代皮肤包的 manifest.json：元数据，主题本体在 theme.json，预览在 preview.png。 */
@Serializable
data class SkinAssets(
    /** 键面主文字（小写，如 q / abc / 重输）→ zip 内图片路径（assets/...）。 */
    val keys: Map<String, String> = emptyMap(),
    /** 同上，按下态；某个键没配按下图时用普通图。 */
    val keysPressed: Map<String, String> = emptyMap(),
    /** 按键音效：standard / space / enter / delete → zip 内 WAV 路径（四种必须齐全）。 */
    val sounds: Map<String, String> = emptyMap(),
)

@Serializable
data class SkinManifest(
    val format: String = SkinPackages.FORMAT,
    val formatVersion: Int = SkinPackages.FORMAT_VERSION,
    val id: String = "",
    val name: String = "未命名皮肤",
    val author: String = "",
    val version: String = "1.0",
    val description: String = "",
    val themeFile: String = "theme.json",
    val previewFile: String = "preview.png",
    /** 逐键位图资源；空 = 普通参数皮肤。 */
    val assets: SkinAssets = SkinAssets(),
)

/** 解析后的内存皮肤包：不碰任何设置，确认应用前先拿它做预览。 */
data class ParsedSkin(
    val manifest: SkinManifest,
    val doc: SkinPackDocument,
    val previewPng: ByteArray,
    val fontBytes: ByteArray? = null,
    val keyImageBytes: ByteArray? = null,
    val legacy: Boolean = false,
    val sizeBytes: Long = 0,
    /** 归一化的 zip 路径 → 图片字节；只包含 manifest.assets 引用到的文件。 */
    val assetBytes: Map<String, ByteArray> = emptyMap(),
)

object SkinPackages {
    const val FORMAT = "zuto-skin-pack"
    const val FORMAT_VERSION = 1
    const val MANIFEST_ENTRY = "manifest.json"
    const val THEME_ENTRY = "theme.json"
    const val PREVIEW_ENTRY = "preview.png"
    const val LEGACY_ENTRY = "skin.json"
    const val MAX_ZIP_BYTES = 24 * 1024 * 1024
    private const val MAX_PREVIEW_BYTES = 2 * 1024 * 1024
    private const val MAX_THEME_BYTES = 256 * 1024
    private const val MAX_MANIFEST_BYTES = 64 * 1024
    private const val MAX_FONT_BYTES = 16 * 1024 * 1024
    private const val MAX_IMAGE_BYTES = 8 * 1024 * 1024
    private const val MAX_KEY_ASSET_BYTES = 6 * 1024 * 1024
    private const val MAX_KEY_ASSETS_BYTES = 24 * 1024 * 1024
    private const val MAX_KEY_ASSETS = 200
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; prettyPrint = true }

    fun cleanManifest(m: SkinManifest, fallbackId: String): SkinManifest = m.copy(
        id = m.id.trim().take(64).ifBlank { fallbackId },
        name = m.name.trim().take(60).ifBlank { "未命名皮肤" },
        author = m.author.trim().take(40),
        version = m.version.trim().take(24).ifBlank { "1.0" },
        description = m.description.trim().take(240),
    )

    /** 读出 zip 里所有认识的条目（含 assets/ 下的逐键图片）；未知条目忽略。只读内存，不按包内路径写盘。 */
    private fun readEntries(bytes: ByteArray): Map<String, ByteArray> {
        require(bytes.size <= MAX_ZIP_BYTES) { "皮肤包超过 ${MAX_ZIP_BYTES / 1024 / 1024} MB 上限" }
        val caps = mapOf(
            MANIFEST_ENTRY to MAX_MANIFEST_BYTES, THEME_ENTRY to MAX_THEME_BYTES, LEGACY_ENTRY to MAX_THEME_BYTES,
            PREVIEW_ENTRY to MAX_PREVIEW_BYTES, "keyfont.ttf" to MAX_FONT_BYTES, "keybg.bin" to MAX_IMAGE_BYTES,
        )
        val out = LinkedHashMap<String, ByteArray>()
        var assetCount = 0
        var totalAssetBytes = 0
        ZipInputStream(bytes.inputStream()).use { zip ->
            var entry = zip.nextEntry
            var count = 0
            while (entry != null) {
                if (!entry.isDirectory) {
                    count++
                    require(count <= 400) { "皮肤包里的文件太多了" }
                    val raw = entry.name.replace('\\', '/').trimStart('/').lowercase()
                    val isAsset = raw.startsWith("assets/")
                    val name = raw.substringAfterLast('/')
                    val key = if (isAsset) raw else name
                    val cap = if (isAsset) MAX_KEY_ASSET_BYTES else caps[name]
                    if (cap != null && key !in out) {
                        if (isAsset) {
                            assetCount++
                            require(assetCount <= MAX_KEY_ASSETS) { "皮肤包里的键帽图片超过 $MAX_KEY_ASSETS 张" }
                        }
                        val buf = ByteArrayOutputStream()
                        val chunk = ByteArray(8192)
                        while (true) {
                            val n = zip.read(chunk)
                            if (n < 0) break
                            if (buf.size() + n > cap) throw IllegalArgumentException("皮肤包里的 $key 太大了")
                            buf.write(chunk, 0, n)
                        }
                        if (isAsset) {
                            totalAssetBytes += buf.size()
                            require(totalAssetBytes <= MAX_KEY_ASSETS_BYTES) { "皮肤包里的键帽图片总大小超过 24 MB" }
                        }
                        out[key] = buf.toByteArray()
                    }
                }
                entry = zip.nextEntry
            }
        }
        return out
    }

    /**
     * 解析 zip 为 [ParsedSkin]：有 manifest.json + theme.json + preview.png 就是新包；
     * 只有 skin.json 的按旧包迁移；其它情况给出明确错误。整个过程不写任何设置/文件。
     */
    fun parse(context: Context, bytes: ByteArray): Result<ParsedSkin> = runCatching {
        val entries = readEntries(bytes)
        val themeText = when {
            MANIFEST_ENTRY in entries -> {
                entries[THEME_ENTRY]?.toString(Charsets.UTF_8) ?: error("皮肤包缺少 theme.json")
            }
            LEGACY_ENTRY in entries -> entries[LEGACY_ENTRY]!!.toString(Charsets.UTF_8)
            else -> error("不是皮肤包：缺少 manifest.json 或 skin.json")
        }
        val doc = KeyboardSkinPack.decode(themeText)
        if (MANIFEST_ENTRY in entries) {
            val manifest = json.decodeFromString(SkinManifest.serializer(),
                entries[MANIFEST_ENTRY]!!.toString(Charsets.UTF_8))
            require(manifest.format == FORMAT) { "不是 Zuto 皮肤包（format=${manifest.format}）" }
            require(manifest.formatVersion == FORMAT_VERSION) {
                "不支持这个皮肤包格式版本（v${manifest.formatVersion}，需要 v$FORMAT_VERSION）"
            }
            val preview = entries[PREVIEW_ENTRY] ?: error("皮肤包缺少 preview.png")
            val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(preview, 0, preview.size, opts)
            require(opts.outWidth > 0 && opts.outHeight > 0) { "preview.png 不是可用的图片" }
            val id = "pkg-" + Integer.toHexString(bytes.contentHashCode())
            val clean = cleanManifest(manifest, id)
            val usedPaths = (clean.assets.keys.values + clean.assets.keysPressed.values)
                .map { it.replace('\\', '/').trimStart('/').lowercase() }.distinct()
            val assetBytes = LinkedHashMap<String, ByteArray>()
            for (path in usedPaths) {
                require(path.startsWith("assets/") && ".." !in path.split('/')) { "键帽图片路径不合法：$path" }
                val data = entries[path] ?: error("皮肤包缺少键帽图片：$path")
                val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(data, 0, data.size, o)
                require(o.outWidth > 0 && o.outHeight > 0) { "键帽图片不是可用的图片：$path" }
                assetBytes[path] = data
            }
            if (clean.assets.sounds.isNotEmpty()) {
                val soundFiles = LinkedHashMap<String, ByteArray>()
                for ((kind, rawPath) in clean.assets.sounds) {
                    val path = rawPath.replace('\\', '/').trimStart('/').lowercase()
                    require(path.startsWith("assets/") && ".." !in path.split('/')) { "音效路径不合法：$path" }
                    val data = entries[path] ?: error("皮肤包缺少音效：$path")
                    soundFiles[kind] = data
                    assetBytes[path] = data
                }
                runCatching { CustomSoundPack.validateForSkin(soundFiles) }
                    .onFailure { error("按键音效无效：${it.message ?: "文件损坏"}") }
            }
            ParsedSkin(clean, doc, preview, entries["keyfont.ttf"], entries["keybg.bin"],
                legacy = false, sizeBytes = bytes.size.toLong(), assetBytes = assetBytes)
        } else {
            val preview = SkinPreviewRenderer.render(context, doc) ?: error("无法为旧版皮肤包生成预览")
            val id = "legacy-" + Integer.toHexString(bytes.contentHashCode())
            val manifest = cleanManifest(SkinManifest(id = id, name = doc.name, author = "旧版导入", version = "1.0",
                description = "旧版 skin.json 皮肤包（已迁移）"), id)
            ParsedSkin(manifest, doc, preview, entries["keyfont.ttf"], entries["keybg.bin"],
                legacy = true, sizeBytes = bytes.size.toLong())
        }
    }

    fun encodeManifest(m: SkinManifest): String = json.encodeToString(SkinManifest.serializer(), m)

    /** 打包成新格式 zip：manifest.json + theme.json + preview.png + 可选字体/键帽底图。 */
    fun encode(manifest: SkinManifest, doc: SkinPackDocument, previewPng: ByteArray,
               fontBytes: ByteArray? = null, keyImageBytes: ByteArray? = null,
               assetBytes: Map<String, ByteArray> = emptyMap()): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            fun put(name: String, bytes: ByteArray) {
                zip.putNextEntry(ZipEntry(name)); zip.write(bytes); zip.closeEntry()
            }
            put(MANIFEST_ENTRY, encodeManifest(manifest).toByteArray(Charsets.UTF_8))
            put(THEME_ENTRY, KeyboardSkinPack.encode(doc).toByteArray(Charsets.UTF_8))
            put(PREVIEW_ENTRY, previewPng)
            fontBytes?.let { put("keyfont.ttf", it) }
            keyImageBytes?.let { put("keybg.bin", it) }
            assetBytes.forEach { (name, data) -> put(name, data) }
        }
        return out.toByteArray()
    }

    /** 把当前外观抓成主题文档（导入回滚、导出当前皮肤都用它，和旧 KeyboardSkinPack.export 字段一致）。 */
    fun captureDocument(context: Context): SkinPackDocument = SkinPackDocument(
        name = SettingsPreferences.getKeycapSkinName(context) ?: "当前外观",
        outline = SettingsPreferences.getKeyCapOutline(context).id,
        material = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.material.id,
        visualStyle = com.kingzcheung.xime.ui.theme.VisualStyles.current.id,
        specialAccent = SettingsPreferences.isKeyCapSpecialAccentEnabled(context),
        specialShape = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.specialShape.id,
        spaceGlyph = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.spaceGlyph.id,
        enterIcon = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.enterIcon.id,
        shiftIcon = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.shiftIcon.id,
        keyShape = SettingsPreferences.getKeyShape(context).id,
        keyFont = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.keyFont.id,
        pressEffect = com.kingzcheung.xime.ui.theme.KeyboardSkins.current.pressEffect.id,
        keyStickers = KeyStickers.current.mapValues { it.value.id },
        keyTints = KeyTints.current.mapValues { it.value.id },
        keyOverrides = KeyOverrides.current.mapValues { (_, o) ->
            KeyOverridePack(shape = o.shape?.id, font = o.font?.id, press = o.pressEffect?.id)
        },
        lookBuilder = LookBuilder.current.let { look -> LookBuilderPack(
            enabled = look.enabled,
            highlight = look.layers.highlight, highlightReach = look.layers.highlightReach,
            borderWidth = look.layers.borderWidth, borderTone = look.layers.borderTone.id,
            borderGlow = look.layers.borderGlow, shadowDepth = look.layers.shadowDepth,
            shadowDirection = look.layers.shadowDirection.id, texture = look.layers.texture.id,
            textureOpacity = look.layers.textureOpacity,
            keyFill = look.layers.keyFill.id, keyGradientFrom = look.layers.keyGradientFrom,
            keyGradientTo = look.layers.keyGradientTo,
            hasKeyImage = look.layers.hasKeyImage && LookBuilder.keyImageFile(context).isFile,
        ) },
        colorTheme = CustomColorTheme.palette?.let { CustomColorTheme.encode(it) },
        customFontName = CustomKeyFonts.name?.takeIf { CustomKeyFonts.family != null },
        keySoundStyle = SettingsPreferences.getPrefsPublic(context)
            .getString(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, null) ?: "mahjong",
    )

    /** 当前设置打成一个新格式 zip 字节（预览图现场生成）；导出/分享用。 */
    fun currentPackage(context: Context): ByteArray {
        val doc = captureDocument(context)
        val preview = SkinPreviewRenderer.render(context, doc, useActiveAssets = true) ?: error("无法生成皮肤预览")
        val font = if (CustomKeyFonts.family != null) CustomKeyFonts.fontFile(context).takeIf { it.isFile }?.readBytes() else null
        val image = LookBuilder.keyImageFile(context).takeIf { it.isFile }?.readBytes()
        val activeAssets = com.kingzcheung.xime.ui.theme.KeySkinImages.snapshot(context)
        val assetBytes = LinkedHashMap(activeAssets.second)
        var manifestAssets = activeAssets.first
        if (SettingsPreferences.getPrefsPublic(context)
                .getString(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, null) == "custom") {
            CustomSoundPack.snapshot(context)?.let { (files, _) ->
                val map = files.keys.associateWith { "assets/sounds/$it.wav" }
                manifestAssets = manifestAssets.copy(sounds = map)
                map.forEach { (kind, path) -> assetBytes[path] = files.getValue(kind) }
            }
        }
        val manifest = cleanManifest(SkinManifest(id = "current-" + Integer.toHexString(preview.contentHashCode()),
            name = doc.name, author = "我", version = "1.0", description = "从当前外观导出",
            assets = manifestAssets), "current")
        return encode(manifest, doc, preview, font, image, assetBytes)
    }

    /** 检查可写：不通过就直接抛，应用时不会再碰一半。 */
    private fun validateAssets(fontBytes: ByteArray?, keyImageBytes: ByteArray?) {
        fontBytes?.let { bytes ->
            require(bytes.size <= MAX_FONT_BYTES) { "字体文件超过 16 MB" }
            require(bytes.size >= 4) { "字体文件损坏" }
            val tag = String(bytes, 0, 4, Charsets.ISO_8859_1)
            require(tag == "OTTO" || tag == "true" || tag == "typ1" || tag == "\u0000\u0001\u0000\u0000") { "不是可用的字体文件" }
        }
        keyImageBytes?.let { bytes ->
            require(bytes.size <= MAX_IMAGE_BYTES) { "键帽底图片超过 8 MB" }
            val o = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, o)
            require(o.outWidth > 0 && o.outHeight > 0) { "键帽底图片损坏" }
        }
    }

    /** 把解析后的皮肤写进当前设置；失败会回滚到应用前的外观（应用前先验证全部字段/资源）。 */
    fun apply(context: Context, skin: ParsedSkin): Result<String> = runCatching {
        validateAssets(skin.fontBytes, skin.keyImageBytes)
        val beforeDoc = captureDocument(context)
        val beforeFont = if (CustomKeyFonts.family != null) CustomKeyFonts.fontFile(context).takeIf { it.isFile }?.readBytes() else null
        val beforeImage = LookBuilder.keyImageFile(context).takeIf { it.isFile }?.readBytes()
        val beforeAssets = com.kingzcheung.xime.ui.theme.KeySkinImages.snapshot(context)
        val beforeSound = CustomSoundPack.snapshot(context)
        val beforeThemeId = SettingsPreferences.getKeyboardTheme(context)
        val beforeHadPalette = CustomColorTheme.palette != null
        try {
            val soundFiles = LinkedHashMap<String, ByteArray>()
            skin.manifest.assets.sounds.forEach { (kind, raw) ->
                val path = raw.replace('\\', '/').trimStart('/').lowercase()
                skin.assetBytes[path]?.let { soundFiles[kind] = it }
            }
            applyDoc(context, skin.doc, skin.fontBytes, skin.keyImageBytes, skin.manifest.assets, skin.assetBytes,
                sounds = soundFiles, soundPackName = skin.manifest.name + " 音效")
            skin.manifest.name
        } catch (e: Throwable) {
            runCatching {
                applyDoc(context, beforeDoc, beforeFont, beforeImage, beforeAssets.first, beforeAssets.second,
                    sounds = beforeSound?.first ?: emptyMap(),
                    soundPackName = beforeSound?.second ?: "皮肤音效")
                if (beforeSound == null && CustomSoundPack.exists(context)) CustomSoundPack.delete(context)
                // colorTheme 只说明「有没有保存配色」，不记录当时选中的是内置主题还是自定义主题。
                if (!beforeHadPalette) CustomColorTheme.remove(context)
                if (SettingsPreferences.getKeyboardTheme(context) != beforeThemeId) {
                    SettingsPreferences.setKeyboardTheme(context, beforeThemeId)
                }
                KeyboardThemes.reload(context)
            }
            throw IllegalArgumentException("应用失败：${e.message ?: "请重试"}（已恢复原外观）")
        }
    }

    private fun applyDoc(context: Context, doc: SkinPackDocument, fontBytes: ByteArray?, keyImageBytes: ByteArray?,
                         assets: SkinAssets = SkinAssets(), assetBytes: Map<String, ByteArray> = emptyMap(),
                         sounds: Map<String, ByteArray> = emptyMap(), soundPackName: String = "皮肤音效") {
        fontBytes?.let { CustomKeyFonts.restore(context, it, doc.customFontName).getOrThrow() }
        keyImageBytes?.let { LookBuilder.writeKeyImage(context, it).getOrThrow() }
        com.kingzcheung.xime.ui.theme.KeySkinImages.install(context, assets, assetBytes)
        if (sounds.isNotEmpty()) CustomSoundPack.installForSkin(context, soundPackName, sounds)
        val soundStyle = doc.keySoundStyle ?: if (sounds.isNotEmpty()) "custom" else null
        soundStyle?.let {
            SettingsPreferences.getPrefsPublic(context).edit()
                .putString(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, it).apply()
        }
        val material = KeyCapMaterial.fromId(doc.material)
        val style = if (material != KeyCapMaterial.FLAT) com.kingzcheung.xime.ui.theme.VisualStyle.ORIGINAL
            else com.kingzcheung.xime.ui.theme.VisualStyle.fromId(doc.visualStyle)
        SettingsPreferences.setVisualStyle(context, style)
        SettingsPreferences.setKeyCapMaterial(context, material)
        SettingsPreferences.setKeyCapOutline(context, com.kingzcheung.xime.ui.theme.KeyCapOutline.fromId(doc.outline))
        SettingsPreferences.setKeyCapSpecialAccentEnabled(context, doc.specialAccent)
        SettingsPreferences.setSpecialKeyShape(context, com.kingzcheung.xime.ui.theme.SpecialKeyShape.fromId(doc.specialShape))
        SettingsPreferences.setSpaceGlyphStyle(context, com.kingzcheung.xime.ui.theme.SpaceGlyphStyle.fromId(doc.spaceGlyph))
        SettingsPreferences.setEnterIconStyle(context, com.kingzcheung.xime.ui.theme.EnterIconStyle.fromId(doc.enterIcon))
        SettingsPreferences.setShiftIconStyle(context, com.kingzcheung.xime.ui.theme.ShiftIconStyle.fromId(doc.shiftIcon))
        SettingsPreferences.setKeyShape(context, com.kingzcheung.xime.ui.theme.KeyShape.fromId(doc.keyShape))
        val wantedFont = KeyFontStyle.fromId(doc.keyFont)
        SettingsPreferences.setKeyFontStyle(context,
            if (wantedFont == KeyFontStyle.CUSTOM && CustomKeyFonts.family == null) KeyFontStyle.DEFAULT else wantedFont)
        SettingsPreferences.setPressEffectStyle(context, PressEffectStyle.fromId(doc.pressEffect))
        KeyStickers.replace(context, doc.keyStickers.mapNotNull { (k, v) -> KeySticker.fromId(v)?.let { k to it } }.toMap())
        KeyTints.replace(context, doc.keyTints.mapNotNull { (k, v) -> KeyTint.fromId(v)?.let { k to it } }.toMap())
        KeyOverrides.replace(context, doc.keyOverrides.mapNotNull { (k, p) ->
            val o = KeyOverride(p.shape?.let { KeyOverrideShape.fromId(it) }, p.font?.let { KeyFontStyle.fromId(it) },
                p.press?.let { PressEffectStyle.fromId(it) })
            if (o.isEmpty) null else k to o
        }.toMap())
        val lb = doc.lookBuilder
        LookBuilder.save(context, com.kingzcheung.xime.ui.theme.BuiltLook(enabled = lb.enabled,
            layers = com.kingzcheung.xime.ui.theme.LookLayers(
                highlight = lb.highlight, highlightReach = lb.highlightReach, borderWidth = lb.borderWidth,
                borderTone = com.kingzcheung.xime.ui.theme.LookBorderTone.fromId(lb.borderTone),
                borderGlow = lb.borderGlow, shadowDepth = lb.shadowDepth,
                shadowDirection = com.kingzcheung.xime.ui.theme.LookShadowDirection.fromId(lb.shadowDirection),
                texture = com.kingzcheung.xime.ui.theme.LookTexture.fromId(lb.texture), textureOpacity = lb.textureOpacity,
                keyFill = com.kingzcheung.xime.ui.theme.LookKeyFill.fromId(lb.keyFill),
                keyGradientFrom = lb.keyGradientFrom, keyGradientTo = lb.keyGradientTo,
                hasKeyImage = lb.hasKeyImage && LookBuilder.keyImageFile(context).isFile,
            )))
        doc.colorTheme?.let { text ->
            val palette = CustomColorTheme.decode(text) ?: error("配色主题格式不正确")
            CustomColorTheme.save(context, palette)
            SettingsPreferences.setKeyboardTheme(context, CustomColorTheme.ID)
        }
        SettingsPreferences.setKeycapSkinName(context, doc.name)
        KeyboardThemes.reload(context)
    }
}

/** 把当前皮肤包字节存到本地库；旧包在保存时转换成新格式 zip。 */
object SkinLibrary {
    private const val BUNDLED_DIR = "bundled-skins"
    private const val BUNDLED_PREFS = "bundled_skins"
    private const val BUNDLED_REVISION = "2026-12-20-1"

    fun dir(context: Context): File = File(File(context.filesDir, "skins"), "library").apply { mkdirs() }

    /**
     * APK 内置的五套皮肤（assets/bundled-skins 目录下的五个 zip）：首次启动或内置素材更新时复制到本地库。
     * 复制完成后记下素材版本；用户之后在皮肤库里删掉内置包，不会每次启动都被强行加回来。
     */
    @Synchronized
    fun ensureBundled(context: Context) {
        val prefs = context.getSharedPreferences(BUNDLED_PREFS, Context.MODE_PRIVATE)
        if (prefs.getString("revision", null) == BUNDLED_REVISION) return
        val names = context.assets.list(BUNDLED_DIR).orEmpty()
            .filter { it.endsWith(".zip") }
            .sorted()
        if (names.isEmpty()) return
        val library = dir(context)
        for (name in names) {
            val tmp = File(library, "$name.tmp")
            val dest = File(library, name)
            context.assets.open("$BUNDLED_DIR/$name").use { input ->
                tmp.outputStream().use { output -> input.copyTo(output) }
            }
            if (!tmp.renameTo(dest)) {
                tmp.copyTo(dest, overwrite = true)
                tmp.delete()
            }
        }
        prefs.edit().putString("revision", BUNDLED_REVISION).apply()
    }

    fun save(context: Context, parsed: ParsedSkin): File {
        val safe = parsed.manifest.id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "skin" }
        val file = File(dir(context), "$safe.zip")
        file.writeBytes(SkinPackages.encode(parsed.manifest.copy(id = safe), parsed.doc, parsed.previewPng,
            parsed.fontBytes, parsed.keyImageBytes, parsed.assetBytes))
        return file
    }

    fun files(context: Context): List<File> = dir(context).listFiles()?.filter { it.isFile && it.name.endsWith(".zip") }?.sortedBy { it.name }.orEmpty()

    fun delete(file: File): Boolean = file.delete()
}

/** 程序生成的缩略预览（当前/内置/旧包迁移）：用实际主题色画一块小键盘；导入的新包直接显示包里 preview.png。 */
object SkinPreviewRenderer {
    fun render(context: Context, doc: SkinPackDocument, useActiveAssets: Boolean = false): ByteArray? = runCatching {
        val custom = doc.colorTheme?.let { CustomColorTheme.decode(it) }
        val scheme = if (custom != null) {
            val base = KeyboardThemes.getThemeById(custom.baseId)
            CustomColorTheme.build(base, custom)
        } else {
            KeyboardThemes.getThemeById(SettingsPreferences.getKeyboardTheme(context))
        }
        val bgInt = scheme.keyboardBgLight.toArgb()
        val keyInt = scheme.keyBgLight.toArgb()
        val textInt = scheme.keyTextColorLight.toArgb()
        val specialInt = scheme.specialKeyLight.toArgb()
        val accentInt = scheme.accentLight.toArgb()
        val candidateInt = scheme.candidateBarBgLight.toArgb()
        val w = 480; val h = 300
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        val bgConfig = scheme.keyboardBackground
        val gradientColors = if (bgConfig?.type == "gradient") bgConfig.colors else null
        if (gradientColors != null && gradientColors.size >= 2) {
            paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
                gradientColors.map { it.toInt() }.toIntArray(), null, Shader.TileMode.CLAMP)
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
            paint.shader = null
        } else {
            paint.color = bgInt
            canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        }
        fun drawBoardArt(board: com.kingzcheung.xime.ui.theme.KeySkinBoard, rect: RectF) {
            val art = board.bitmap.asAndroidBitmap()
            if (board.tile) {
                val iw = art.width.toFloat().coerceAtLeast(1f)
                val ih = art.height.toFloat().coerceAtLeast(1f)
                var ty = rect.top
                while (ty < rect.bottom) {
                    var tx = rect.left
                    while (tx < rect.right) {
                        val right = (tx + iw).coerceAtMost(rect.right)
                        val bottom = (ty + ih).coerceAtMost(rect.bottom)
                        val src = android.graphics.Rect(0, 0, ((right - tx) / iw * art.width).toInt().coerceAtLeast(1),
                            ((bottom - ty) / ih * art.height).toInt().coerceAtLeast(1))
                        canvas.drawBitmap(art, src, RectF(tx, ty, right, bottom), paint)
                        tx += iw
                    }
                    ty += ih
                }
            } else canvas.drawBitmap(art, null, rect, paint)
        }
        val board = if (useActiveAssets) com.kingzcheung.xime.ui.theme.KeySkinImages.board(context) else null
        if (board != null) drawBoardArt(board, RectF(0f, 0f, w.toFloat(), h.toFloat()))
        val candArt = if (useActiveAssets) com.kingzcheung.xime.ui.theme.KeySkinImages.candidateBar(context) else null
        if (candArt != null) {
            drawBoardArt(candArt, RectF(24f, 18f, w - 24f, 48f))
        } else {
            paint.color = candidateInt
            canvas.drawRoundRect(RectF(24f, 18f, w - 24f, 48f), 10f, 10f, paint)
            paint.color = scheme.candidateTextColorLight.toArgb()
            canvas.drawRoundRect(RectF(38f, 28f, 130f, 38f), 4f, 4f, paint)
            canvas.drawRoundRect(RectF(150f, 28f, 230f, 38f), 4f, 4f, paint)
        }
        val gap = 8f; val left = 24f; val totalW = w - left * 2
        val columns = 6; val keyW = (totalW - gap * (columns - 1)) / columns
        val radius = when (doc.keyShape) {
            "sharp" -> 1f; "square" -> 7f; "rounder" -> 18f; "capsule" -> 18f; else -> 12f
        }
        for (row in 0 until 3) {
            val y = 62f + row * 56f
            for (col in 0 until columns) {
                val x = left + col * (keyW + gap)
                val isSpecial = row == 2 && (col == 0 || col == columns - 1)
                val artKey = if (!isSpecial && useActiveAssets) {
                    val label = arrayOf("qwerty", "asdfgh", "zxcvbn")[row].substring(col, col + 1)
                    com.kingzcheung.xime.ui.theme.KeySkinImages.bitmapFor(context, label)
                } else null
                if (artKey != null) {
                    canvas.drawBitmap(artKey.asAndroidBitmap(), null, RectF(x, y, x + keyW, y + 46f), paint)
                } else {
                    paint.color = if (isSpecial) specialInt else keyInt
                    val r = if (doc.keyShape == "capsule") 28f else radius
                    canvas.drawRoundRect(RectF(x, y, x + keyW, y + 46f), r, r, paint)
                    paint.color = if (isSpecial) accentInt else textInt
                    canvas.drawRoundRect(RectF(x + keyW * 0.28f, y + 19f, x + keyW * 0.72f, y + 27f), 3f, 3f, paint)
                }
            }
        }
        val spaceArt = if (useActiveAssets) com.kingzcheung.xime.ui.theme.KeySkinImages.bitmapFor(context, "space") else null
        if (spaceArt != null) {
            canvas.drawBitmap(spaceArt.asAndroidBitmap(), null, RectF(w * 0.34f, 246f, w * 0.66f, 280f), paint)
        } else {
            paint.color = accentInt
            canvas.drawRoundRect(RectF(w * 0.34f, 246f, w * 0.66f, 280f), 16f, 16f, paint)
        }
        val out = ByteArrayOutputStream()
        bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        bmp.recycle()
        out.toByteArray()
    }.getOrNull()
}

/** 导出/分享字节为 zip。 */
fun shareSkinZip(context: Context, bytes: ByteArray, name: String): Boolean = runCatching {
    val dir = File(File(context.filesDir, "skins"), "export").apply { mkdirs() }
    val out = File(dir, name.replace(Regex("[^A-Za-z0-9_.-]"), "_").take(48) + ".zip")
    out.writeBytes(bytes)
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = "application/zip"; putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("skin", uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    val chooser = Intent.createChooser(intent, "分享皮肤包").apply {
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK); clipData = intent.clipData
    }
    context.startActivity(chooser); true
}.getOrDefault(false)
