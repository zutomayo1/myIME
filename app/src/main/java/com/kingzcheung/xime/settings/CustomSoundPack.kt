package com.kingzcheung.xime.settings

import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.media.MediaPlayer
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/** 用户导入的按键音效包：zip 里放 standard.wav / space.wav / enter.wav / delete.wav。 */
object CustomSoundPack {
    const val VERSION_KEY = "key_sound_custom_version"
    const val NAME_KEY = "key_sound_custom_name"
    val KINDS = listOf("standard", "space", "enter", "delete")
    // 皮肤音效可选的扩展：三个普通键变体 + Shift/特殊键/切换语言。旧的四文件音效包仍然有效。
    val EXTRA_KINDS = listOf("standard_2", "standard_3", "shift", "special", "switch_lang")
    val ALL_KINDS = KINDS + EXTRA_KINDS

    private const val MAX_FILE_BYTES = 1_500_000
    private const val MIN_MS = 20.0
    private const val MAX_MS = 2_500.0

    fun dir(context: Context): File = File(File(context.filesDir, "key_sounds"), "custom")

    fun file(context: Context, kind: String): File = File(dir(context), "$kind.wav")

    fun name(context: Context): String? =
        SettingsPreferences.getPrefsPublic(context).getString(NAME_KEY, null)?.takeIf { it.isNotBlank() }

    fun exists(context: Context): Boolean = KINDS.all { file(context, it).isFile }

    /** 导入 zip：校验四个 WAV 后原子替换；返回音效包名字。 */
    fun import(context: Context, uri: Uri): Result<String> = runCatching {
        val resolver = context.contentResolver
        val display = runCatching {
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) c.getString(0) else null
            }
        }.getOrNull()
        val packName = (display ?: "自定义音效包").removeSuffix(".zip").removeSuffix(".ZIP").trim()
            .ifBlank { "自定义音效包" }.take(40)
        val incoming = HashMap<String, ByteArray>()
        val input = resolver.openInputStream(uri) ?: error("无法读取这个文件")
        ZipInputStream(BufferedInputStream(input)).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val base = entry.name.substringAfterLast('/').lowercase()
                    val kind = ALL_KINDS.firstOrNull { "$it.wav" == base }
                    if (kind != null) {
                        val bytes = readLimited(zip, MAX_FILE_BYTES, base)
                        validatePcmWav(bytes, base)
                        incoming[kind] = bytes
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        val missing = KINDS.filter { it !in incoming }
        require(missing.isEmpty()) { "缺少：${missing.joinToString("、") { "$it.wav" }}" }
        val target = dir(context)
        val tmp = File(target.parentFile, "custom.tmp")
        tmp.deleteRecursively()
        require(tmp.mkdirs()) { "无法创建音效目录" }
        ALL_KINDS.forEach { kind -> incoming[kind]?.let { File(tmp, "$kind.wav").writeBytes(it) } }
        if (target.exists()) target.deleteRecursively()
        check(tmp.renameTo(target)) { "无法保存音效包" }
        SettingsPreferences.getPrefsPublic(context).edit()
            .putString(NAME_KEY, packName)
            .putLong(VERSION_KEY, System.currentTimeMillis())
            .apply()
        packName
    }

    fun delete(context: Context) {
        dir(context).deleteRecursively()
        SettingsPreferences.getPrefsPublic(context).edit()
            .remove(NAME_KEY)
            .putLong(VERSION_KEY, System.currentTimeMillis())
            .apply()
    }

    /** 把当前包打回一个 zip 放到应用私有目录（FileProvider 可分享）。 */
    fun exportZip(context: Context): File? {
        if (!exists(context)) return null
        val safe = (name(context) ?: "zuto-key-sound").replace(Regex("[\\\\/:*?\"<>|]"), "_").ifBlank { "zuto-key-sound" }
        val dir = File(File(context.filesDir, "key_sounds"), "export")
        dir.mkdirs()
        val out = File(dir, "$safe.zip")
        ZipOutputStream(out.outputStream().buffered()).use { zip ->
            for (kind in ALL_KINDS) {
                if (!file(context, kind).isFile) continue
                zip.putNextEntry(java.util.zip.ZipEntry("$kind.wav"))
                file(context, kind).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
        return out
    }

    /** 系统分享面板分享 zip。 */
    fun share(context: Context): Boolean = runCatching {
        val out = exportZip(context) ?: return false
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", out)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/zip"
            putExtra(Intent.EXTRA_STREAM, uri)
            // Android 15 的分享面板要读 ClipData 才能预览/转授 URI 权限；只带 EXTRA_STREAM 会 Permission Denial。
            clipData = ClipData.newRawUri("soundpack", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        val chooser = Intent.createChooser(intent, "分享音效包").apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            clipData = intent.clipData
        }
        context.startActivity(chooser)
        true
    }.getOrDefault(false)

    /** 用系统播放器试听包里的普通键音。 */
    fun preview(context: Context): Boolean = runCatching {
        val f = file(context, "standard")
        if (!f.isFile) return false
        val player = MediaPlayer.create(context, Uri.fromFile(f)) ?: return false
        val v = SettingsPreferences.getSoundVolume(context).coerceIn(0, 100) / 100f
        player.setVolume(v, v)
        player.setOnCompletionListener { it.release() }
        player.setOnErrorListener { p, _, _ -> p.release(); true }
        player.start()
        true
    }.getOrDefault(false)

    /** 皮肤包里的音效：四种 WAV 必须齐全且都是合法 PCM。 */
    fun validateForSkin(files: Map<String, ByteArray>) {
        val missing = KINDS.filter { it !in files }
        require(missing.isEmpty()) { "缺少按键音效：${missing.joinToString("、") { "$it.wav" }}" }
        val unknown = files.keys.filter { it !in ALL_KINDS }
        require(unknown.isEmpty()) { "未知按键音效：${unknown.joinToString("、")}" }
        ALL_KINDS.forEach { kind ->
            val bytes = files[kind] ?: return@forEach
            require(bytes.size <= MAX_FILE_BYTES) { "音效 $kind.wav 超过 1.5 MB" }
            validatePcmWav(bytes, "$kind.wav")
        }
    }

    /** 把皮肤包里的音效装成自定义音效包（不切音色；调用方决定是否选 custom）。 */
    fun installForSkin(context: Context, packName: String, files: Map<String, ByteArray>) {
        validateForSkin(files)
        val target = dir(context)
        val tmp = File(target.parentFile, "custom.tmp")
        tmp.deleteRecursively()
        require(tmp.mkdirs()) { "无法创建音效目录" }
        ALL_KINDS.forEach { kind -> files[kind]?.let { File(tmp, "$kind.wav").writeBytes(it) } }
        if (target.exists()) target.deleteRecursively()
        check(tmp.renameTo(target)) { "无法保存音效包" }
        SettingsPreferences.getPrefsPublic(context).edit()
            .putString(NAME_KEY, packName.take(40).ifBlank { "皮肤音效" })
            .putLong(VERSION_KEY, System.currentTimeMillis())
            .apply()
    }

    /** 当前自定义音效的文件快照：导出当前皮肤、应用失败回滚用；没有完整包时 null。 */
    fun snapshot(context: Context): Pair<Map<String, ByteArray>, String>? {
        if (!exists(context)) return null
        val files = ALL_KINDS.mapNotNull { kind ->
            file(context, kind).takeIf { it.isFile }?.let { kind to it.readBytes() }
        }.toMap()
        return files to (name(context) ?: "自定义音效包")
    }
}

/** 读取 zip 里的一个条目，超过上限直接报错。 */
private fun readLimited(zip: ZipInputStream, max: Int, label: String): ByteArray {
    val out = ByteArrayOutputStream()
    val buf = ByteArray(8192)
    while (true) {
        val n = zip.read(buf)
        if (n < 0) break
        if (out.size() + n > max) throw IllegalArgumentException("$label 超过 ${max / 1024} KB 上限")
        out.write(buf, 0, n)
    }
    return out.toByteArray()
}

/**
 * 校验一个 PCM WAV 的头部，返回时长（毫秒）；不合格抛 [IllegalArgumentException]。
 * 只接受 16-bit PCM、8k–48k 采样率、1–2 声道、20ms–2.5s。
 */
internal fun validatePcmWav(bytes: ByteArray, label: String = "wav"): Double {
    require(bytes.size >= 44) { "$label 文件太小，不是 WAV" }
    fun ascii(off: Int) = String(bytes, off, 4, Charsets.US_ASCII)
    require(ascii(0) == "RIFF" && ascii(8) == "WAVE") { "$label 不是 WAV" }
    val bb = ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN)
    var pos = 12
    var channels = -1
    var sampleRate = 0
    var bits = 0
    var dataBytes = -1L
    while (pos + 8 <= bytes.size) {
        val id = ascii(pos)
        val size = bb.getInt(pos + 4)
        val body = pos + 8
        if (size < 0 || body + size > bytes.size) break
        when (id) {
            "fmt " -> {
                require(size >= 16) { "$label 的 fmt 块不完整" }
                val fmt = bb.getShort(body).toInt() and 0xFFFF
                require(fmt == 1) { "$label 不是 PCM WAV（需 16-bit PCM）" }
                channels = bb.getShort(body + 2).toInt() and 0xFFFF
                sampleRate = bb.getInt(body + 4)
                bits = bb.getShort(body + 14).toInt() and 0xFFFF
            }
            "data" -> dataBytes = size.toLong()
        }
        pos = body + size + (size and 1)
    }
    require(channels in 1..2) { "$label 需为单声道或立体声" }
    require(sampleRate in 8000..48000) { "$label 采样率需在 8k–48kHz" }
    require(bits == 16) { "$label 需为 16-bit PCM" }
    require(dataBytes > 0) { "$label 没有音频数据" }
    val ms = dataBytes / (sampleRate.toDouble() * channels * 2) * 1000.0
    require(ms in 20.0..2500.0) { "$label 时长需在 20ms–2.5s（现在 ${ms.toInt()}ms）" }
    return ms
}
