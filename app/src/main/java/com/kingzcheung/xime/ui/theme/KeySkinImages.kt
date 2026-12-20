package com.kingzcheung.xime.ui.theme

import android.content.Context
import android.graphics.BitmapFactory
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.kingzcheung.xime.settings.SkinAssets
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.math.roundToInt

/**
 * 逐键位图皮肤的当前资源：按「键面主文字」找图（q / abc / 重输 / space，九键角标数字另支持 num_1…num_0）。
 * 图片从当前皮肤的 assets/ 复制到私有目录，按 index.json 映射；应用新皮肤时整体替换，回滚也走 install。
 */
object KeySkinImages {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private const val DIR = "active_key_assets"
    private var active: SkinAssets = SkinAssets()
    private var loaded = false
    private val cache = HashMap<String, ImageBitmap?>()

    private fun dir(context: Context): File = File(File(context.filesDir, "skins"), DIR)

    private fun normalize(value: String): String = value.replace('\\', '/').trimStart('/').lowercase()

    private fun cleanKey(key: String): String = key.trim().lowercase().replace(Regex("\\s+"), "")

    fun load(context: Context) {
        val file = File(dir(context), "index.json")
        active = if (file.isFile) runCatching {
            json.decodeFromString(SkinAssets.serializer(), file.readText(Charsets.UTF_8))
        }.getOrNull() ?: SkinAssets() else SkinAssets()
        cache.clear()
        loaded = true
    }

    /** 应用一个皮肤的位图资源；空 assets 会清掉旧皮肤的逐键图。 */
    fun install(context: Context, assets: SkinAssets, assetBytes: Map<String, ByteArray>) {
        val outDir = dir(context)
        outDir.deleteRecursively()
        outDir.mkdirs()
        val bytes = assetBytes.entries.associate { normalize(it.key) to it.value }
        val mapped = HashMap<String, String>()
        var next = 0
        fun convert(value: String): String? {
            val norm = normalize(value)
            return mapped.getOrPut(norm) {
                val data = bytes[norm] ?: return null
                val local = "img_${next++}.png"
                File(outDir, local).writeBytes(data)
                "assets/current/$local"
            }
        }
        val keys = LinkedHashMap<String, String>()
        assets.keys.forEach { (k, v) -> convert(v)?.let { keys[cleanKey(k)] = it } }
        val pressed = LinkedHashMap<String, String>()
        assets.keysPressed.forEach { (k, v) -> convert(v)?.let { pressed[cleanKey(k)] = it } }
        active = SkinAssets(keys, pressed)
        File(outDir, "index.json").writeText(json.encodeToString(SkinAssets.serializer(), active), Charsets.UTF_8)
        cache.clear()
        loaded = true
    }

    fun clear(context: Context) {
        dir(context).deleteRecursively()
        active = SkinAssets()
        cache.clear()
        loaded = true
    }

    /** 当前生效的逐键资源（zip 内路径）与字节；导出当前皮肤、回滚快照用。 */
    fun snapshot(context: Context): Pair<SkinAssets, Map<String, ByteArray>> {
        if (!loaded) load(context)
        val base = dir(context)
        val files = LinkedHashMap<String, ByteArray>()
        (active.keys.values + active.keysPressed.values).distinct().forEach { path ->
            val file = File(base, path.substringAfterLast('/'))
            if (file.isFile) files[path] = file.readBytes()
        }
        return active to files
    }

    private fun bitmap(context: Context, name: String): ImageBitmap? {
        if (cache.containsKey(name)) return cache[name]
        val file = File(dir(context), name.substringAfterLast('/'))
        val image = if (file.isFile) runCatching {
            BitmapFactory.decodeFile(file.path)?.asImageBitmap()
        }.getOrNull() else null
        cache[name] = image
        return image
    }

    private fun candidates(text: String, badgeText: String?): List<String> = buildList {
        add(cleanKey(text))
        if (badgeText != null) {
            val badge = badgeText.trim().lowercase()
            if (badge.isNotEmpty()) add("num_$badge")
        }
    }.distinct()

    /** 按主文字 / 九键角标数字找普通或按下态图；按下态没配就退回普通图，再没有返回 null（走原生键帽）。 */
    fun bitmapFor(context: Context, text: String, badgeText: String? = null, pressed: Boolean = false): ImageBitmap? {
        if (!loaded) load(context)
        if (active.keys.isEmpty() && active.keysPressed.isEmpty()) return null
        val c = candidates(text, badgeText)
        val name = (if (pressed) c.firstNotNullOfOrNull { active.keysPressed[it] } else null)
            ?: c.firstNotNullOfOrNull { active.keys[it] } ?: return null
        return bitmap(context, name)
    }

    /** 整盘底纹/插画：键名 keyboard_background 拉伸铺满；keyboard_background_tile 按原尺寸平铺。 */
    fun board(context: Context): KeySkinBoard? {
        if (!loaded) load(context)
        bitmapFor(context, "keyboard_background_tile")?.let { return KeySkinBoard(it, tile = true) }
        bitmapFor(context, "keyboard_background")?.let { return KeySkinBoard(it, tile = false) }
        return null
    }

    /** 候选栏底图：candidate_bar_tile 平铺 / candidate_bar 拉伸；未配就保持主题色。 */
    fun candidateBar(context: Context): KeySkinBoard? {
        if (!loaded) load(context)
        bitmapFor(context, "candidate_bar_tile")?.let { return KeySkinBoard(it, tile = true) }
        bitmapFor(context, "candidate_bar")?.let { return KeySkinBoard(it, tile = false) }
        return null
    }
}

data class KeySkinBoard(val bitmap: ImageBitmap, val tile: Boolean)

/** 位图皮肤整盘背景：画在主题背景色/渐变之上、所有键和面板之下。 */
fun Modifier.keySkinBoardBackground(board: KeySkinBoard?): Modifier {
    if (board == null) return this
    return drawBehind {
        if (board.tile) {
            drawRect(brush = ShaderBrush(ImageShader(board.bitmap, TileMode.Repeated, TileMode.Repeated)))
        } else {
            drawImage(board.bitmap, dstOffset = IntOffset.Zero,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.Medium)
        }
    }
}

/**
 * 把逐键位图画在键帽底色/材质之上、文字之下（调用方已经按当前键轮廓 clip）。
 * 有按下态图就用它；普通图在按下时叠一层很轻的暗色作为最低反馈。
 */
fun Modifier.keySkinImage(image: ImageBitmap?, pressed: Boolean = false): Modifier {
    if (image == null) return this
    return drawWithContent {
        drawImage(image, dstOffset = IntOffset.Zero,
            dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
            filterQuality = FilterQuality.Medium)
        if (pressed) drawRect(Color.Black.copy(alpha = 0.08f))
        drawContent()
    }
}
