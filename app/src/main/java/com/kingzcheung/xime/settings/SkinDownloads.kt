package com.kingzcheung.xime.settings

import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

/** 在线皮肤目录里的一项。zip 被切成多个小于 GitHub contents API 1 MB 限制的块，下载后拼接并校验。 */
data class RemoteSkin(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val description: String,
    val size: Int,
    val sha256: String,
    val chunks: List<String>,
)

/** 应用内自取皮肤：目录和分块都放在 GitHub 公开仓库的 skins/ 目录，走 api.github.com 的 raw 响应。 */
object SkinDownloads {
    private const val REPO = "zutomayo1/myIME"
    private const val REF = "mozhu"
    private const val ACCEPT_RAW = "application/vnd.github.raw"
    // jsDelivr CDN 在国内通常比 raw.githubusercontent 可达；两个节点互为备份，最后退回 GitHub contents API。
    private val MIRRORS = listOf(
        "https://testingcf.jsdelivr.net/gh/$REPO@$REF/",
        "https://fastly.jsdelivr.net/gh/$REPO@$REF/",
        "https://api.github.com/repos/$REPO/contents/",
    )
    // 目录很小、更新要快：优先 GitHub API（不被 CDN 缓存），失败再走 jsDelivr。
    private val CATALOG_MIRRORS = listOf(
        "https://api.github.com/repos/$REPO/contents/",
        "https://testingcf.jsdelivr.net/gh/$REPO@$REF/",
        "https://fastly.jsdelivr.net/gh/$REPO@$REF/",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    @Volatile
    private var cachedCatalog: List<RemoteSkin>? = null

    fun fetchCatalog(force: Boolean = false): List<RemoteSkin> {
        if (!force) cachedCatalog?.let { return it }
        val root = JSONObject(String(fetchFile("skins/catalog.json", CATALOG_MIRRORS), Charsets.UTF_8))
        val array = root.getJSONArray("skins")
        val result = ArrayList<RemoteSkin>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val chunks = item.getJSONArray("chunks")
            val list = ArrayList<String>(chunks.length())
            for (j in 0 until chunks.length()) list.add(chunks.getString(j))
            result.add(
                RemoteSkin(
                    id = item.getString("id"),
                    name = item.getString("name"),
                    author = item.optString("author", "我"),
                    version = item.getString("version"),
                    description = item.optString("description", ""),
                    size = item.getInt("size"),
                    sha256 = item.getString("sha256"),
                    chunks = list,
                )
            )
        }
        cachedCatalog = result
        return result
    }

    fun download(skin: RemoteSkin): ByteArray {
        val out = ByteArrayOutputStream(skin.size.coerceAtLeast(0))
        for (path in skin.chunks) out.write(fetchFile(path))
        val bytes = out.toByteArray()
        if (bytes.size != skin.size) throw IOException("下载大小不匹配")
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
            .joinToString("") { "%02x".format(it) }
        if (!digest.equals(skin.sha256, ignoreCase = true)) throw IOException("皮肤包校验失败")
        return bytes
    }

    private fun fetchFile(path: String, mirrors: List<String> = MIRRORS): ByteArray {
        var lastError: Exception? = null
        for (mirror in mirrors) {
            val url = if (mirror.contains("api.github.com")) "${mirror}${path}?ref=$REF" else mirror + path
            val request = Request.Builder()
                .url(url)
                .header("Accept", ACCEPT_RAW)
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
}
