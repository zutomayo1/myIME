package com.kingzcheung.xime.ui.settings

/**
 * 夏夏的 AI 灵感开源动效库 · 10 种底部导航 UI（xiaxia-motion/xiaxia-motion-library，MIT）。
 * 这里保存原生 Compose 移植后的款式名与说明；默认仍保留原 FlClash 液态底栏。
 */
internal data class XiaxiaNavEntry(
    val id: String,
    val name: String,
    val hint: String,
)

internal object XiaxiaNavCatalog {
    const val DEFAULT_ID = "flclash"
    const val PROJECT_NAME = "xiaxia-motion-library"
    const val AUTHOR = "xiaxia-motion"
    const val PROJECT_URL = "https://github.com/xiaxia-motion/xiaxia-motion-library"

    val entries = listOf(
        XiaxiaNavEntry("label", "伸缩标签", "点按图标，黑色标签展开，给名字腾出位置"),
        XiaxiaNavEntry("island", "浮岛让位", "薄荷按键浮起，底座随它下凹"),
        XiaxiaNavEntry("spring", "弹线落点", "沿底栏横拖，红珠随弹线落向新入口"),
        XiaxiaNavEntry("lens", "磨砂透镜", "横拖磨砂透镜，放大镜下的图标变大变深"),
        XiaxiaNavEntry("flip", "翻面选中", "新旧瓷片对翻，黄色瓷面承载选中项"),
        XiaxiaNavEntry("orbit", "环轨居中", "选中项回到中央紫色玻璃窗，两侧沿弧轨收缩"),
        XiaxiaNavEntry("bookmark", "抽屉书签", "彩色书签从收纳条抽起，露出图标和名字"),
        XiaxiaNavEntry("spotlight", "聚光追踪", "横拖光束依次照亮深色底栏里的入口"),
        XiaxiaNavEntry("split", "双岛开合", "横拖蓝色主按钮，两侧底座分开再合拢"),
        XiaxiaNavEntry("ink", "墨滴相连", "黑色墨滴横拖拉长，再收圆落在新入口"),
        XiaxiaNavEntry("geo", "几何三键", "梅紫壳里的青柠胶囊滑到选中的一键，按下键面会下沉"),
        XiaxiaNavEntry("ice", "冰晶分段", "磨砂轨道上的高光块滑到选中的那一段"),
        XiaxiaNavEntry("mono", "下划线", "一条细下划线滑向选中的入口，其余只有明暗变化"),
        XiaxiaNavEntry("neumorph", "实体键", "哑光底的实体键帽，选中的一枚按下去凹陷"),
        XiaxiaNavEntry("keycap", "键帽按压", "选中的键帽下沉进槽底，换项时旧键弹回"),
        XiaxiaNavEntry("morph", "形变指示", "指示块滑行时圆角在胶囊与方糖之间变形"),
        XiaxiaNavEntry("fan", "扇形展开", "点圆钮展开四个入口，沿弧线散开，选完收拢"),
        XiaxiaNavEntry("deck", "叠卡", "四张卡片叠成一摞，点哪张抽到最前"),
        XiaxiaNavEntry("drawer", "上拉抽屉", "底部小把手，点开抽屉上滑出四格"),
        XiaxiaNavEntry("bead", "磁吸珠", "轨道上的珠子跟手滑，靠近槽位被吸住，松手弹进最近的槽"),
    )
    val ids: List<String> = listOf(DEFAULT_ID) + entries.map { it.id }
    fun label(id: String): String = entries.firstOrNull { it.id == id }?.name ?: "原版液态底栏"
    fun sanitize(id: String?): String = id?.takeIf { it in ids } ?: DEFAULT_ID
}
