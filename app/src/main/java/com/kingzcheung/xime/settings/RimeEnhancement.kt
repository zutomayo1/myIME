package com.kingzcheung.xime.settings

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import java.util.zip.ZipInputStream

/**
 * 可选「增强词库」：雾凇扩展词库 + 腾讯词向量。
 *
 * 这两本词库原始共约 25 MB，压缩后约 8.7 MB，APK 默认不再内置（只带基础词库）。
 * 需要更全的中文候选时在「词库 → 导入的词库」顶部一键下载：
 * 分块从 jsDelivr 拉取并校验 SHA-256 → 解压到 rime/cn_dicts/ → 把两行 import 写回 rime_ice.dict.yaml → 重新部署。
 * 升级 APK 后内置的 rime_ice.dict.yaml 会被覆盖，启动时会按开关再次自动写回 import。
 */
object RimeEnhancement {
    const val PREF_ENABLED = "rime_enhance_enabled"
    private const val REPO = "zutomayo1/myIME"
    private const val REF = "mozhu"
    private const val PACK_SIZE = 8704560
    private const val PACK_SHA256 = "547f3a68c065826664ea6f928a73e19c8f1d2dbf07a4f8bc406c1e61f0792343"
    private const val CHUNK_COUNT = 10
    val FILES = listOf("cn_dicts/ext.dict.yaml", "cn_dicts/tencent.dict.yaml")

    private val MIRRORS = listOf(
        "https://testingcf.jsdelivr.net/gh/$REPO@$REF/extras/rime-enhance/",
        "https://fastly.jsdelivr.net/gh/$REPO@$REF/extras/rime-enhance/",
        "https://api.github.com/repos/$REPO/contents/extras/rime-enhance/",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun rimeDir(context: Context): File = File(context.filesDir, "rime")
    private fun dictFile(context: Context) = File(rimeDir(context), "rime_ice.dict.yaml")

    /** 词库文件是否已经在设备上（包括旧版 APK 留下、但当前没启用的）。 */
    fun hasFiles(context: Context): Boolean = FILES.all { File(rimeDir(context), it).isFile }

    private fun importsActive(text: String): Boolean =
        text.lineSequence().any { it.trim() == "- cn_dicts/ext" } &&
            text.lineSequence().any { it.trim() == "- cn_dicts/tencent" }

    /** 已下载且 import 已写回（正在生效）。 */
    fun isActive(context: Context): Boolean = runCatching { importsActive(dictFile(context).readText()) }.getOrDefault(false)

    fun isEnabled(context: Context): Boolean =
        SettingsPreferences.getPrefsPublic(context).getBoolean(PREF_ENABLED, false)

    /** 下载 10 个分块并校验整包大小和 SHA-256；[onProgress] 在 IO 线程回调。 */
    fun download(onProgress: ((Int, Int) -> Unit)? = null): ByteArray {
        val out = ByteArrayOutputStream(PACK_SIZE)
        onProgress?.invoke(0, PACK_SIZE)
        for (i in 0 until CHUNK_COUNT) {
            val name = "part-%02d.bin".format(i)
            val chunk = fetchWithRetry(name)
            out.write(chunk)
            onProgress?.invoke(out.size(), PACK_SIZE)
        }
        val bytes = out.toByteArray()
        if (bytes.size != PACK_SIZE) throw IOException("下载大小不匹配")
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
        if (!digest.equals(PACK_SHA256, ignoreCase = true)) throw IOException("增强词库校验失败")
        return bytes
    }

    private fun fetchWithRetry(name: String): ByteArray {
        var last: Exception? = null
        repeat(2) {
            try {
                return fetch(name)
            } catch (e: Exception) {
                last = e
            }
        }
        throw last ?: IOException("网络错误")
    }

    private fun fetch(name: String): ByteArray {
        var lastError: Exception? = null
        for (mirror in MIRRORS) {
            val url = if (mirror.contains("api.github.com")) "${mirror}${name}?ref=$REF" else mirror + name
            val request = Request.Builder().url(url)
                .header("Accept", if (url.contains("api.github.com")) "application/vnd.github.raw" else "*/*")
                .header("User-Agent", "ZutoIME/0.1.0")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .build()
            try {
                client.newCall(request).execute().use { response ->
                    if (response.isSuccessful) return response.body.bytes()
                    lastError = IOException(if (response.code == 403 || response.code == 429) "下载服务繁忙，请稍后再试" else "HTTP ${response.code}")
                }
            } catch (e: Exception) {
                lastError = e
            }
        }
        throw lastError ?: IOException("网络错误")
    }

    /** 把下载的 zip 解到 rime 目录（两个 yaml 各自先写临时文件再替换）。 */
    fun extract(context: Context, zipBytes: ByteArray) {
        val dir = rimeDir(context)
        val pending = HashMap<String, File>()
        var found = 0
        ZipInputStream(zipBytes.inputStream()).use { zin ->
            while (true) {
                val entry = zin.nextEntry ?: break
                val name = entry.name.replace('\\', '/').removePrefix("/")
                if (!entry.isDirectory && name in FILES) {
                    val target = File(dir, name).canonicalFile
                    require(target.path.startsWith(dir.canonicalPath + File.separator)) { "词库路径不合法" }
                    target.parentFile?.mkdirs()
                    val tmp = File(target.parentFile, target.name + ".installing")
                    tmp.outputStream().use { zin.copyTo(it) }
                    pending[name] = tmp
                    found++
                }
                zin.closeEntry()
            }
        }
        require(found == FILES.size) { "增强词库包不完整" }
        pending.forEach { (name, tmp) -> java.nio.file.Files.move(tmp.toPath(), File(dir, name).toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING) }
    }

    private fun patchedDict(text: String, enable: Boolean): String {
        val lines = text.lines().toMutableList()
        val ext = "  - cn_dicts/ext"
        val tencent = "  - cn_dicts/tencent"
        val isOur = { l: String -> l.trim() == "- cn_dicts/ext" || l.trim() == "- cn_dicts/tencent" }
        lines.removeAll { isOur(it) }
        if (enable) {
            // 原词库的顺序是 8105 → base → ext → tencent → others；先匹配去掉行尾注释后的 base 行。
            val baseAt = lines.indexOfFirst { it.trim().startsWith("- cn_dicts/base") }
            val at = if (baseAt >= 0) baseAt + 1 else lines.indexOfFirst { it.trim() == "import_tables:" }.let { if (it >= 0) it + 1 else lines.size }
            lines.addAll(at, listOf(ext, tencent))
        }
        return lines.joinToString("\n")
    }

    /** 写回/移除 rime_ice.dict.yaml 里的两行 import，并记住开关。调用后需要 redeploy 才生效。 */
    fun setEnabled(context: Context, enabled: Boolean): Boolean {
        val file = dictFile(context)
        require(file.isFile) { "缺少 rime_ice.dict.yaml" }
        val before = file.readText()
        val after = patchedDict(before, enabled)
        if (after != before) {
            val tmp = File(file.parentFile, file.name + ".enhance-tmp")
            tmp.writeText(after)
            java.nio.file.Files.move(tmp.toPath(), file.toPath(), java.nio.file.StandardCopyOption.REPLACE_EXISTING)
        }
        SettingsPreferences.getPrefsPublic(context).edit().putBoolean(PREF_ENABLED, enabled).apply()
        return true
    }

    /** 应用升级覆盖了 rime_ice.dict.yaml 之后，把用户开启过的增强词库 import 自动补回去。 */
    fun reapplyIfEnabled(context: Context) {
        if (!isEnabled(context) || !hasFiles(context)) return
        runCatching { setEnabled(context, true) }
    }
}
