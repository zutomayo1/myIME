package com.kingzcheung.xime.data

import com.kingzcheung.xime.clipboard.AndroidPinyinInitials
import com.kingzcheung.xime.clipboard.ClipboardLiveQuery
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 颜文字关键词搜索：复用 [EmojiSearchIndex] 的完整词/前缀/拼音首字母/9键匹配规则。
 * 每个专题名都可直接搜；新增专题再补充日常中文与英文关键词。
 * 只在搜索打开时构建一次，不改动面板顺序与单字提交逻辑。
 */
internal object KaomojiSearch {
    private val aliases = mapOf(
        "猫猫" to listOf("猫猫", "猫", "小猫", "猫咪", "喵", "cat", "meow", "neko"),
        "贴贴" to listOf("贴贴", "亲亲", "抱抱", "撒娇", "喜欢你", "kiss", "hug", "love"),
        "庆祝" to listOf("庆祝", "恭喜", "开心", "高兴", "欢呼", "彩带", "胜利", "congrats", "celebrate", "party"),
        "摆烂" to listOf("摆烂", "躺平", "累了", "摸鱼", "放空", "疲惫", "tired", "lazy", "chill"),
        "墨镜" to listOf("墨镜", "酷", "耍酷", "装酷", "自信", "得意", "帅", "cool", "sunglasses"),
        "开心" to listOf("开心", "高兴", "快乐", "哈哈", "happy", "smile"),
        "惊讶" to listOf("惊讶", "震惊", "惊了", "surprised", "shock"),
        "爱你" to listOf("爱你", "爱心", "比心", "love", "heart"),
        "哭泣" to listOf("哭泣", "哭", "难过", "委屈", "sad", "cry"),
        "生气" to listOf("生气", "愤怒", "气死了", "angry", "mad"),
        "加油" to listOf("加油", "打气", "努力", "go", "fighting"),
        "困了" to listOf("困了", "睡觉", "晚安", "sleep", "sleepy"),
        "拥抱" to listOf("拥抱", "抱抱", "贴贴", "hug"),
        "感谢" to listOf("感谢", "谢谢", "多谢", "thanks", "thank"),
        "打招呼" to listOf("打招呼", "你好", "哈喽", "hello", "hi"),
        "摊手耸肩" to listOf("摊手", "耸肩", "无语", "无奈", "shrug"),
        "掀桌子" to listOf("掀桌子", "暴躁", "气炸", "摔桌", "table flip"),
    )

    private val index: EmojiSearchIndex by lazy {
        val panel = KaomojiData.categories.flatMap { it.faces }
        val lines = KaomojiData.categories.flatMap { category ->
            val words = (listOf(category.name) + aliases[category.name].orEmpty()).distinct()
            words.map { word -> word + "\t" + word + " " + category.faces.joinToString(" ") }
        }
        EmojiSearchIndex.build(lines.asSequence(), panel, AndroidPinyinInitials::initialOf) { null }
    }

    suspend fun search(query: ClipboardLiveQuery, candidate: String?, limit: Int = 80): List<String> =
        withContext(Dispatchers.Default) { index.search(query, candidate, limit) }
}
