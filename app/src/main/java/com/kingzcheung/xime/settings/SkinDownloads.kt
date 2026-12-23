package com.kingzcheung.xime.settings

import android.content.Context
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/** 详情页里的一条设计看点。 */
data class SkinHighlight(val title: String, val note: String)

/** 详情页配色灵感里的一枚色卡；[hex] 形如 #RRGGBB。 */
data class SkinSwatch(val hex: String, val name: String)

/**
 * 在线皮肤目录里的一项。zip 被切成多个小于 GitHub contents API 1 MB 限制的块，下载后拼接并校验。
 * [preview]、[tagline]、[story] 等是目录里后加的可选展示字段：老目录没有它们时页面仍能正常显示，
 * 新上架的皮肤不用发版就能自带缩略图和图文详情。
 */
data class RemoteSkin(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val description: String,
    val size: Int,
    val sha256: String,
    val chunks: List<String>,
    val preview: String = "",
    val tagline: String = "",
    val story: List<String> = emptyList(),
    val keywords: List<String> = emptyList(),
    val highlights: List<SkinHighlight> = emptyList(),
    val palette: List<SkinSwatch> = emptyList(),
)

/**
 * 应用内自取皮肤：目录和分块都放在 GitHub 公开仓库的 skins/ 目录。
 *
 * 目录（几 KB）优先走 GitHub contents API：带 ETag 条件请求，304 时直接复用上次结果，
 * 这样既不会每次打开都消耗匿名 API 额度，也能第一时间拿到刚发布的版本。
 * 成功的目录还会落盘缓存；API 被限流或断网时退回 CDN 上的缓存副本，再不行用本地旧缓存。
 * 分块下载仍优先 jsDelivr 国内节点，失败再退回 GitHub API。
 */
object SkinDownloads {
    private const val REPO = "zutomayo1/myIME"
    private const val REF = "mozhu"
    private const val ACCEPT_RAW = "application/vnd.github.raw"
    private const val USER_AGENT = "ZutoIME/0.1.0"
    private const val CATALOG_TTL_MS = 10 * 60_000L

    // jsDelivr CDN 在国内通常比 raw.githubusercontent 可达；两个 jsDelivr 节点、gcore、GitHub raw 互为备份，
    // 最后退回 GitHub contents API。新上架皮肤的预览与分块都是新路径，不会命中分支上的旧缓存。
    private val MIRRORS = listOf(
        "https://testingcf.jsdelivr.net/gh/$REPO@$REF/",
        "https://fastly.jsdelivr.net/gh/$REPO@$REF/",
        "https://gcore.jsdelivr.net/gh/$REPO@$REF/",
        "https://raw.githubusercontent.com/$REPO/$REF/",
        "https://api.github.com/repos/$REPO/contents/",
    )
    // 目录很小、更新要快：优先 GitHub API（不被 CDN 缓存），失败再走 GitHub raw 与 gcore。
    // testingcf / fastly 的 @branch 地址可能还缓存着上一次目录；它们只作最后兜底，放在能立即拿到新提交的源之后。
    private val CATALOG_MIRRORS = listOf(
        "https://api.github.com/repos/$REPO/contents/",
        "https://raw.githubusercontent.com/$REPO/$REF/",
        "https://gcore.jsdelivr.net/gh/$REPO@$REF/",
        "https://testingcf.jsdelivr.net/gh/$REPO@$REF/",
        "https://fastly.jsdelivr.net/gh/$REPO@$REF/",
    )

    private val client = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(90, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    private class CatalogSnapshot(val skins: List<RemoteSkin>, val etag: String?, val savedAt: Long)

    @Volatile
    private var memoryCatalog: CatalogSnapshot? = null

    /** 本次进程里已经取到的预览图（WebP/图片字节），避免列表滚回去又读盘。 */
    private val previewMemory = ConcurrentHashMap<String, ByteArray>()

    private fun cacheFile(context: Context): File = File(context.filesDir, "skin-catalog-cache.json")
    private fun metaFile(context: Context): File = File(context.filesDir, "skin-catalog-cache.meta")

    private fun parseCatalog(raw: String): List<RemoteSkin> {
        val root = JSONObject(raw)
        val array = root.getJSONArray("skins")
        val result = ArrayList<RemoteSkin>(array.length())
        for (i in 0 until array.length()) {
            val item = array.getJSONObject(i)
            val chunks = item.getJSONArray("chunks")
            val list = ArrayList<String>(chunks.length())
            for (j in 0 until chunks.length()) list.add(chunks.getString(j))
            val story = ArrayList<String>()
            item.optJSONArray("story")?.let { array ->
                for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(story::add)
            }
            val keywords = ArrayList<String>()
            item.optJSONArray("keywords")?.let { array ->
                for (i in 0 until array.length()) array.optString(i).takeIf { it.isNotBlank() }?.let(keywords::add)
            }
            val highlights = ArrayList<SkinHighlight>()
            item.optJSONArray("highlights")?.let { array ->
                for (i in 0 until array.length()) {
                    val row = array.optJSONObject(i) ?: continue
                    val title = row.optString("title").trim()
                    val note = row.optString("note").trim()
                    if (title.isNotEmpty() || note.isNotEmpty()) highlights.add(SkinHighlight(title, note))
                }
            }
            val palette = ArrayList<SkinSwatch>()
            item.optJSONArray("palette")?.let { array ->
                for (i in 0 until array.length()) {
                    val row = array.optJSONObject(i) ?: continue
                    val hex = row.optString("hex").trim().uppercase()
                    if (Regex("^#[0-9A-F]{6}$").matches(hex)) {
                        palette.add(SkinSwatch(hex, row.optString("name").trim()))
                    }
                }
            }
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
                    preview = item.optString("preview", "").trim(),
                    tagline = item.optString("tagline", "").trim(),
                    story = story,
                    keywords = keywords,
                    highlights = highlights,
                    palette = palette,
                )
            )
        }
        return result
    }

    private fun readDiskCache(context: Context): CatalogSnapshot? = runCatching {
        val raw = cacheFile(context).readText()
        if (raw.isBlank()) return@runCatching null
        val meta = runCatching { JSONObject(metaFile(context).readText()) }.getOrNull()
        CatalogSnapshot(
            skins = parseCatalog(raw),
            etag = meta?.optString("etag")?.takeIf { it.isNotBlank() },
            savedAt = meta?.optLong("savedAt", 0L) ?: 0L,
        )
    }.getOrNull() ?: memoryCatalog

    private fun writeDiskCache(context: Context, raw: String, snapshot: CatalogSnapshot) {
        runCatching {
            cacheFile(context).writeText(raw)
            metaFile(context).writeText(
                JSONObject().put("etag", snapshot.etag ?: "").put("savedAt", snapshot.savedAt).toString()
            )
        }
    }

    private fun persist(context: Context?, snapshot: CatalogSnapshot, raw: String? = null) {
        memoryCatalog = snapshot
        if (context != null && raw != null) writeDiskCache(context, raw, snapshot)
    }

    /**
     * 取在线皮肤目录。
     * - [force] = false 时，内存/磁盘缓存未满 10 分钟且非强制刷新，直接返回；
     * - 否则带 ETag 向 GitHub 询问，304 视为未变化；
     * - 网络失败时：有旧缓存宁可显示旧列表，也不让在线区整体消失。
     */
    fun fetchCatalog(context: Context? = null, force: Boolean = false): List<RemoteSkin> {
        val now = System.currentTimeMillis()
        val cached = memoryCatalog ?: context?.let { readDiskCache(it) }?.also { memoryCatalog = it }
        if (!force && cached != null && now - cached.savedAt in 0 until CATALOG_TTL_MS) return cached.skins

        val conditional = cached?.etag
        val viaApi = fetchCatalogHttp(CATALOG_MIRRORS.first(), conditional)
        if (viaApi.notModified && cached != null) {
            val refreshed = CatalogSnapshot(cached.skins, viaApi.etag ?: cached.etag, now)
            persist(context, refreshed)
            return refreshed.skins
        }
        viaApi.bytes?.let { bytes ->
            val raw = String(bytes, Charsets.UTF_8)
            val parsed = runCatching { parseCatalog(raw) }.getOrElse { lastError ->
                if (cached != null) return cached.skins
                throw lastError
            }
            val snapshot = CatalogSnapshot(parsed, viaApi.etag, now)
            persist(context, snapshot, raw)
            return parsed
        }

        // GitHub API 不通或被限流（403/429）：先试 CDN 上的目录副本。
        var lastError: Exception? = viaApi.error
        for (mirror in CATALOG_MIRRORS.drop(1)) {
            val result = fetchCatalogHttp(mirror, null)
            if (result.bytes != null) {
                val raw = String(result.bytes, Charsets.UTF_8)
                val parsed = try { parseCatalog(raw) } catch (e: Exception) { lastError = e; continue }
                val snapshot = CatalogSnapshot(parsed, cached?.etag, now)
                persist(context, snapshot, raw)
                return parsed
            }
            lastError = result.error ?: lastError
        }
        // 全都不行：有本地旧目录就继续展示，避免读者打开皮肤页只看到一块报错。
        if (cached != null) return cached.skins
        throw lastError ?: IOException("网络错误")
    }

    private class CatalogHttp(val bytes: ByteArray?, val notModified: Boolean, val etag: String?, val error: Exception?)

    private fun fetchCatalogHttp(base: String, etag: String?): CatalogHttp {
        val isApi = base.contains("api.github.com")
        val url = if (isApi) "${base}skins/catalog.json?ref=$REF" else base + "skins/catalog.json"
        val builder = Request.Builder()
            .url(url)
            .header("Accept", ACCEPT_RAW)
            .header("User-Agent", USER_AGENT)
            .header("X-GitHub-Api-Version", "2022-11-28")
        if (isApi && etag != null) builder.header("If-None-Match", etag)
        return try {
            client.newCall(builder.build()).execute().use { response ->
                val newEtag = response.header("ETag") ?: etag
                when {
                    response.code == 304 -> CatalogHttp(null, true, newEtag, null)
                    response.isSuccessful -> CatalogHttp(response.body.bytes(), false, newEtag, null)
                    else -> CatalogHttp(
                        null, false, null,
                        IOException(if (response.code == 403 || response.code == 429) "下载服务繁忙，请稍后再试" else "HTTP ${response.code}")
                    )
                }
            }
        } catch (e: Exception) {
            CatalogHttp(null, false, null, e)
        }
    }

    /**
     * 下载整套皮肤。分块逐个拉取并校验 SHA-256；[onProgress] 在 IO 线程回调，单位为字节。
     * 某一块失败时该块会自动重试一次（重新走镜像顺序），再失败才放弃。
     */
    fun download(skin: RemoteSkin, onProgress: ((downloaded: Int, total: Int) -> Unit)? = null): ByteArray {
        val out = ByteArrayOutputStream(skin.size.coerceAtLeast(0))
        onProgress?.invoke(0, skin.size)
        for (path in skin.chunks) {
            var lastError: Exception? = null
            var bytes: ByteArray? = null
            for (attempt in 0 until 2) {
                try {
                    bytes = fetchFile(path)
                    break
                } catch (e: Exception) {
                    lastError = e
                }
            }
            val chunk = bytes ?: throw lastError ?: IOException("网络错误")
            out.write(chunk)
            onProgress?.invoke(out.size(), skin.size)
        }
        val result = out.toByteArray()
        if (result.size != skin.size) throw IOException("下载大小不匹配")
        val digest = MessageDigest.getInstance("SHA-256").digest(result)
            .joinToString("") { "%02x".format(it) }
        if (!digest.equals(skin.sha256, ignoreCase = true)) throw IOException("皮肤包校验失败")
        return result
    }

    private fun previewCacheFile(context: Context, id: String): File {
        val safe = id.replace(Regex("[^A-Za-z0-9_-]"), "_").take(64).ifBlank { "skin" }
        val dir = File(context.filesDir, "skin-previews").apply { mkdirs() }
        return File(dir, "$safe.webp")
    }

    /** 只读本地/内存里已有的预览，不发起网络请求。 */
    fun cachedPreview(context: Context, id: String, previewPath: String): ByteArray? {
        if (previewPath.isBlank()) return null
        previewMemory[id]?.let { return it }
        val file = previewCacheFile(context, id)
        if (!file.isFile) return null
        val bytes = runCatching { file.readBytes() }.getOrNull()?.takeIf { it.isNotEmpty() } ?: return null
        previewMemory[id] = bytes
        return bytes
    }

    fun cachedPreview(context: Context, skin: RemoteSkin): ByteArray? = cachedPreview(context, skin.id, skin.preview)

    /**
     * 取一套在线皮肤的预览图：先内存、再磁盘缓存，都没有才按与皮肤包相同的镜像顺序下载并落盘。
     * 返回 null 或抛异常都由界面决定占位图，不影响目录与下载功能。
     */
    fun fetchPreview(context: Context, id: String, previewPath: String): ByteArray? {
        cachedPreview(context, id, previewPath)?.let { return it }
        if (previewPath.isBlank()) return null
        val bytes = fetchFile(previewPath)
        if (bytes.isEmpty() || bytes.size > 1_500_000) throw IOException("预览图无效")
        previewMemory[id] = bytes
        runCatching {
            val file = previewCacheFile(context, id)
            val tmp = File(file.parentFile, "${file.name}.${Thread.currentThread().id}.tmp")
            tmp.writeBytes(bytes)
            if (!tmp.renameTo(file)) {
                file.writeBytes(bytes)
                tmp.delete()
            }
        }
        return bytes
    }

    fun fetchPreview(context: Context, skin: RemoteSkin): ByteArray? = fetchPreview(context, skin.id, skin.preview)

    private fun fetchFile(path: String, mirrors: List<String> = MIRRORS): ByteArray {
        var lastError: Exception? = null
        for (mirror in mirrors) {
            val url = if (mirror.contains("api.github.com")) "${mirror}${path}?ref=$REF" else mirror + path
            val request = Request.Builder()
                .url(url)
                .header("Accept", ACCEPT_RAW)
                .header("User-Agent", USER_AGENT)
                .header("X-GitHub-Api-Version", "2022-11-28")
                .cacheControl(CacheControl.FORCE_NETWORK)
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
