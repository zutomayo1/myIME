package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.DockTabItem
import com.kingzcheung.xime.ui.settings.LocalSettingsSearchAnchors
import com.kingzcheung.xime.ui.settings.SettingsItem
import com.kingzcheung.xime.ui.settings.SettingsRowDivider
import com.kingzcheung.xime.ui.settings.SettingsStatusTone
import com.kingzcheung.xime.ui.settings.SettingsToggleItem
import com.kingzcheung.xime.ui.settings.settingsSearchAnchor

/** 设置中心可选的风格。加新风格：新建一个 [SettingsStyle] 实现并在 [SettingsStyles] 注册。 */
enum class SettingsStyleId(val id: String, val label: String) {
    M3_VIBRANT("m3_vibrant", "流光"),
    M3_CALM("m3_calm", "素雅"),
    MIUIX("miuix", "Miuix"),
    MATERIAL("material", "Material"),
    IOS("ios", "iOS 简约");

    companion object {
        fun from(id: String?): SettingsStyleId =
            entries.firstOrNull { it.id == id } ?: M3_VIBRANT
    }
}

/** 首页一项的开关状态：勾选值 + 切换回调。 */
data class SettingsHomeToggle(
    val checked: Boolean,
    val onCheckedChange: (Boolean) -> Unit,
)

/**
 * 首页的一个设置项。默认实现把它画成 [SettingsItem] / [SettingsToggleItem]；
 * 结构风格（Miuix 两列卡片网格）可以按自己的骨架重排这些项，页面代码不用改。
 *
 * [onClick] 与 [toggle] 同时存在时，点行跳转、开关独立切换（和 [SettingsToggleItem] 一致）；
 * 只有 [toggle] 时点整行切换。
 */
data class SettingsHomeEntry(
    val icon: ImageVector,
    val title: String,
    val subtitle: String,
    val onClick: (() -> Unit)? = null,
    val showArrow: Boolean = false,
    val status: String? = null,
    val statusTone: SettingsStatusTone = SettingsStatusTone.NEUTRAL,
    val toggle: SettingsHomeToggle? = null,
    val searchKey: String = title,
    /** 耗性能的开关下面多一行实测代价（仅开关项用）。 */
    val costItem: com.kingzcheung.xime.settings.PerformanceCosts.Item? = null,
)

/**
 * 设置中心风格。
 *
 * - 轻量风格：只换 [tokens]（颜色、形状、间距、字号、字重）。
 * - 重风格（如液态玻璃）：重写 [Surface] 换表面材质，重写 [Root] 换页面骨架/背景/过渡。
 * - 结构风格（如 iOS 简约 / Miuix / Material）：按需重写组件插槽
 *   [Header]、[Switch]、[Divider]、[Dock]，公共组件与页面不再堆风格判断。
 *
 * 组件层（SettingsComponents）和业务页面只依赖 tokens、[Surface] 与这些插槽，因此新风格只需一个文件。
 */
interface SettingsStyle {
    val id: SettingsStyleId

    @Composable
    fun tokens(dark: Boolean): SettingsTokens

    @Composable
    fun Surface(
        level: SettingsSurfaceLevel,
        modifier: Modifier,
        content: @Composable BoxScope.() -> Unit,
    )

    /** 旧页面用的 MaterialTheme 色板，跟着当前风格走。 */
    fun colorScheme(dark: Boolean): ColorScheme

    /** 页面最外层外壳（背景、转场等）。默认只调用 content()。 */
    @Composable
    fun Root(content: @Composable () -> Unit) {
        content()
    }

    /** 页面标题区：大标题 + 副标题。默认按排版 token 渲染，风格可重写改变留白与结构。 */
    @Composable
    fun Header(title: String, subtitle: String) {
        val tokens = LocalSettingsTokens.current
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = tokens.headerTop, bottom = tokens.headerBottom),
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontSize = tokens.pageTitleSize.sp,
                    fontWeight = tokens.pageTitleWeight,
                    letterSpacing = tokens.pageTitleLetterSpacing.sp,
                ),
                color = tokens.onSurface,
            )
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontSize = tokens.pageSubtitleSize.sp,
                    fontWeight = tokens.pageSubtitleWeight,
                ),
                color = tokens.onSurfaceVariant,
                modifier = Modifier.padding(top = tokens.headerSubtitleTop),
            )
        }
    }

    /**
     * 开关组件插槽。默认沿用 Backdrop 玻璃开关与通用开关配色；
     * 风格可以换成自己的开关（iOS 绿 / Miuix 蓝 / Material 表达性开关）。
     *
     * [onCheckedChange] 为 null 表示只读开关（按不可拨的样子画）。
     * [colors] 只在风格没有自己的配色时生效（默认风格用得上）。
     */
    @Composable
    fun Switch(
        checked: Boolean,
        onCheckedChange: ((Boolean) -> Unit)?,
        modifier: Modifier = Modifier,
        enabled: Boolean = true,
        colors: SwitchColors? = null,
    ) {
        com.kingzcheung.xime.ui.settings.BackdropGlassSwitch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = modifier,
            enabled = enabled,
            colors = colors ?: com.kingzcheung.xime.ui.settings.settingsSwitchColors(),
        )
    }

    /**
     * 一组设置项的容器：默认是普通卡片（[Surface] 的 Card 层级）。
     * 风格可以换成玻璃面板、平铺、分段卡片等不同骨架，页面代码不用改。
     */
    @Composable
    fun GroupSurface(
        modifier: Modifier = Modifier,
        content: @Composable ColumnScope.() -> Unit,
    ) {
        Surface(
            level = SettingsSurfaceLevel.Card,
            modifier = modifier,
        ) {
            Column(content = content)
        }
    }

    /** 分组标题：默认是灰色小标题；风格可以换成胶囊标签、彩色小标题等。 */
    @Composable
    fun SectionHeader(title: String, modifier: Modifier = Modifier) {
        val tokens = LocalSettingsTokens.current
        Text(
            title,
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = tokens.sectionTitleSize.sp,
                fontWeight = tokens.sectionTitleWeight,
                letterSpacing = tokens.sectionTitleLetterSpacing.sp,
            ),
            color = tokens.sectionTitleColor,
            modifier = modifier
                .padding(top = 8.dp, bottom = tokens.sectionBottom, start = 4.dp, end = 4.dp)
                .semantics { heading() },
        )
    }

    /**
     * 首页标题区（随列表滚动）。默认就是普通标题；
     * 风格可以拿 [listState] 做折叠大标题（iOS 简约）。
     */
    @Composable
    fun ScrollHeader(listState: LazyListState, title: String, subtitle: String) {
        Header(title, subtitle)
    }

    /**
     * 首页顶栏：浮在内容之上、不随列表滚动。默认不画，
     * 风格可以在这里做滚动后出现的导航条（iOS 简约）。
     */
    @Composable
    fun HomeTopBar(listState: LazyListState, title: String) {
    }

    /**
     * 首页的一个分组：组标题 + 一组设置项。默认按纵向列表画（[SettingsItem] / [SettingsToggleItem]）；
     * 结构风格可以换骨架 —— Miuix 把它排成两列卡片网格，页面只交数据。
     */
    @Composable
    fun HomeSection(
        title: String,
        entries: List<SettingsHomeEntry>,
        modifier: Modifier = Modifier,
        searchKey: String = title,
    ) {
        Column(modifier) {
            // 首页页头已经写着这一组的名字时（如 Tab「智能」下的首页组）传空串，不再重复画一遍组名。
            if (title.isNotEmpty()) SectionHeader(title)
            GroupSurface(
                modifier = Modifier.fillMaxWidth().then(
                    if (LocalSettingsSearchAnchors.current) Modifier.settingsSearchAnchor(searchKey) else Modifier
                ),
            ) {
                entries.forEachIndexed { index, entry ->
                    if (index > 0) SettingsRowDivider()
                    val toggle = entry.toggle
                    if (toggle != null) {
                        SettingsToggleItem(
                            icon = entry.icon,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            checked = toggle.checked,
                            onCheckedChange = toggle.onCheckedChange,
                            onClick = entry.onClick,
                            showArrow = entry.showArrow,
                            searchKey = entry.searchKey,
                            costItem = entry.costItem,
                        )
                    } else {
                        SettingsItem(
                            icon = entry.icon,
                            title = entry.title,
                            subtitle = entry.subtitle,
                            onClick = entry.onClick ?: {},
                            showArrow = entry.showArrow,
                            status = entry.status,
                            statusTone = entry.statusTone,
                            searchKey = entry.searchKey,
                        )
                    }
                }
            }
        }
    }

    /**
     * 首页悬浮层：FAB、底部操作栏等。默认不画。
     * 页面只提供「搜索」「回到顶部」两个动作，具体画什么由风格决定（Material 3 Expressive）。
     */
    @Composable
    fun HomeOverlay(
        listState: LazyListState,
        onSearch: () -> Unit,
        onScrollToTop: () -> Unit,
        modifier: Modifier = Modifier,
    ) {
    }

    /**
     * 子页面顶栏。默认是 Material3 顶栏（迁移前后行为一致），
     * 风格可以换成玻璃顶栏、带品牌标识的顶栏等，页面代码不用改。
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun TopBar(
        title: @Composable () -> Unit,
        modifier: Modifier = Modifier,
        navigationIcon: @Composable () -> Unit = {},
        actions: @Composable RowScope.() -> Unit = {},
        colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
        scrollBehavior: TopAppBarScrollBehavior? = null,
    ) {
        TopAppBar(
            title = title,
            modifier = modifier,
            navigationIcon = navigationIcon,
            actions = actions,
            colors = colors,
            scrollBehavior = scrollBehavior,
        )
    }

    /**
     * 页面外壳：顶栏 + 内容区。默认是 Material3 顶栏（迁移前后的行为一致），
     * 风格可以换成玻璃顶栏、带品牌标识的顶栏等，页面代码不用改。
     */
    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    fun PageShell(
        title: String,
        onBack: (() -> Unit)?,
        modifier: Modifier,
        actions: @Composable RowScope.() -> Unit,
        content: @Composable (PaddingValues) -> Unit,
    ) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.surface,
            topBar = {
                TopBar(
                    title = { Text(title) },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
                            }
                        }
                    },
                    actions = { actions() },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface,
                    ),
                )
            },
            content = content,
        )
    }

    /** 行间分隔线插槽。默认是内缩 64dp 的细分隔线；风格可改为整宽、分段缺口或不画。 */
    @Composable
    fun Divider(modifier: Modifier = Modifier) {
        val tokens = LocalSettingsTokens.current
        HorizontalDivider(
            modifier.padding(start = 64.dp),
            thickness = 0.5.dp,
            color = tokens.outlineVariant.copy(alpha = 0.55f),
        )
    }

    /** 底部导航栏插槽：每个风格提供自己的材质与结构。 */
    @Composable
    fun Dock(
        selected: Int,
        onSelect: (Int) -> Unit,
        items: List<DockTabItem>,
        bottomInset: Dp,
        modifier: Modifier,
    )
}

object SettingsStyles {
    private val registry: Map<SettingsStyleId, SettingsStyle> =
        SettingsStyleId.entries.associateWith { styleFor(it) }

    private fun styleFor(id: SettingsStyleId): SettingsStyle = when (id) {
        SettingsStyleId.M3_VIBRANT -> M3VibrantStyle()
        SettingsStyleId.M3_CALM -> M3CalmStyle()
        SettingsStyleId.MIUIX -> MiuixStyle()
        SettingsStyleId.MATERIAL -> MaterialStyle()
        SettingsStyleId.IOS -> IosStyle()
    }

    fun all(): List<SettingsStyle> = registry.values.toList()

    fun byId(id: SettingsStyleId): SettingsStyle = registry.getValue(id)

    fun byId(id: String?): SettingsStyle = byId(SettingsStyleId.from(id))
}

/** 当前会话切换设置风格（由 [SettingsStyleHost] 提供，写偏好并立即重组）。 */
val LocalSettingsStyleController = staticCompositionLocalOf<(SettingsStyleId) -> Unit> { {} }
