package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.filled.Keyboard as NavKeyboard
import androidx.compose.material.icons.filled.Palette as NavPalette
import androidx.compose.material.icons.filled.AutoAwesome as NavAutoAwesome
import androidx.compose.material.icons.filled.Tune as NavTune
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsAccent
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyle
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kingzcheung.xime.ui.settings.theme.SettingsHomeEntry
import com.kingzcheung.xime.ui.settings.theme.SettingsHomeToggle
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.outlined.Draw
import androidx.compose.material.icons.outlined.Swipe
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.AppSettingsAlt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.BlurOn

import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.KeyboardAlt
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Style
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Straighten
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.TableChart
import androidx.compose.material.icons.outlined.ToggleOn
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.TypeSpecimen
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MediumTopAppBar
import androidx.compose.material3.Scaffold
import com.kingzcheung.xime.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import com.kingzcheung.xime.R
import com.kingzcheung.xime.settings.SettingsPreferences
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.withContext

/** 首页入口右侧的状态：输入法启用/选中、实体键盘连接、当前主题。 */
internal data class MainEntryStatus(
    val imeEnabled: Boolean = false,
    val imeSelected: Boolean = false,
    val keyboardConnected: Boolean = false,
    val themeName: String = "",
    val sttEnabled: Boolean = false,
)

internal fun readMainEntryStatus(context: android.content.Context): MainEntryStatus {
    val input = context.getSystemService(android.content.Context.INPUT_SERVICE) as? android.hardware.input.InputManager
    val devices: List<android.view.InputDevice> =
        input?.let { manager -> manager.inputDeviceIds.map { id -> manager.getInputDevice(id) }.filterNotNull() }.orEmpty()
    val theme = com.kingzcheung.xime.ui.theme.KeyboardThemes.getThemeById(SettingsPreferences.getKeyboardTheme(context)).name
    val glass = com.kingzcheung.xime.settings.FrostedGlassPreferences.read(context).enabled
    return MainEntryStatus(
        imeEnabled = isCyimeEnabled(context),
        imeSelected = isCyimeSelected(context),
        keyboardConnected = com.kingzcheung.xime.service.hasPhysicalTextKeyboard(devices,
            com.kingzcheung.xime.settings.HardwareKeyboardPreferences.typedKeyboards(context)),
        themeName = if (glass) context.getString(R.string.status_glass_suffix, theme) else theme,
        sttEnabled = SettingsPreferences.isSttEnabled(context),
    )
}

/** 下载提示里的大小：和模型管理里写的 MB 一样按 1024 × 1024 字节算，取整。 */
internal fun formatModelMegabytes(bytes: Long): String = "${(bytes + 524_288) / 1_048_576} MB"

/**
 * 智能组里的打字统计：开关一直在。标题栏那行小字关掉统计后就不显示了，原来关了只能靠搜索找回
 * （搜索又写着在「智能」里，智能里却没有，用户 11-13）。点行进统计页，点开关直接开关，同语音转文本那一行。
 */
/** 首页上直接开关统计时让标题栏的小字跟着出现、消失（它平时只在回到前台时重读）。 */
private val typingStatsSwitched = androidx.compose.runtime.mutableIntStateOf(0)

/** 打字统计开关状态：回到前台重读（在统计页里关掉后回来要跟着变），切换后同步标题栏小字。 */
@androidx.compose.runtime.Composable
private fun rememberTypingStatsState(): Pair<Boolean, (Boolean) -> Unit> {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var enabled by remember { mutableStateOf(com.kingzcheung.xime.stats.TypingStats.isEnabled(context)) }
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            enabled = com.kingzcheung.xime.stats.TypingStats.isEnabled(context)
        }
    }
    val onChange: (Boolean) -> Unit = { value ->
        enabled = value
        com.kingzcheung.xime.stats.TypingStats.setEnabled(context, value)
        typingStatsSwitched.intValue++
    }
    return enabled to onChange
}

/** 标题栏右边一行小字：今天打了多少字，点进打字统计（11-02「标题栏右侧一个小字显示…不占空间」）。关掉统计后不显示。 */
@androidx.compose.runtime.Composable
private fun TypingStatsTitleEntry(onClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var summary by remember { mutableStateOf<com.kingzcheung.xime.stats.TypingStatsData?>(null) }
    LaunchedEffect(lifecycle, typingStatsSwitched.intValue) {
        // 从统计页关掉后回到首页要跟着变，所以每次回到前台都重读一次。
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            summary = if (!com.kingzcheung.xime.stats.TypingStats.isEnabled(context)) null
                else withContext(Dispatchers.IO) { com.kingzcheung.xime.stats.TypingStats.snapshot(context) }
        }
    }
    val stats = summary ?: return
    val today = com.kingzcheung.xime.stats.TypingStats.today()
    TextButton(onClick = onClick) {
        Text("今天 ${com.kingzcheung.xime.stats.TypingStatsText.count(stats.chars(today))} 字",
            style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary, maxLines = 1)
    }
}

// ─────────────────────────── 设置首页 · 四 Tab（输入 / 外观 / 智能 / 系统） ───────────────────────────

private val settingsTabItems = listOf(
    DockTabItem("输入", Icons.Filled.NavKeyboard),
    DockTabItem("外观", Icons.Filled.NavPalette),
    DockTabItem("智能", Icons.Filled.NavAutoAwesome),
    DockTabItem("系统", Icons.Filled.NavTune),
)

@Composable
private fun SettingsTabsHeader(listState: androidx.compose.foundation.lazy.LazyListState, title: String, subtitle: String) {
    LocalSettingsStyle.current.ScrollHeader(listState, title, subtitle)
}

@Composable
private fun SettingsTabsNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    LiquidGlassDock(
        selected = selected,
        onSelect = onSelect,
        items = settingsTabItems,
        modifier = modifier,
    )
}

@Composable
fun SettingsMainTabsContent(
    onNavigateToSchema: () -> Unit,
    onNavigateToMarket: () -> Unit = {},
    onNavigateToTheme: () -> Unit,
    onNavigateToKeyEffect: () -> Unit,
    onNavigateToLayoutDisplay: () -> Unit,
    onNavigateToDictionary: () -> Unit,
    onNavigateToPlugins: () -> Unit,
    onNavigateToModelLocal: () -> Unit = {},
    onNavigateToHandwritingTraining: () -> Unit = {},
    onNavigateToSmartPrediction: () -> Unit,
    onNavigateToSpeechToText: () -> Unit,
    onNavigateToAbout: () -> Unit,
    onNavigateToClipboard: () -> Unit = {},
    onNavigateToBackup: () -> Unit = {},
    onNavigateToHardwareKeyboard: () -> Unit = {},
    onNavigateToLanguages: () -> Unit = {},
    onNavigateToRoute: (String) -> Unit = {},
) {
    val context = LocalContext.current
    var tab by androidx.compose.runtime.saveable.rememberSaveable { androidx.compose.runtime.mutableIntStateOf(0) }
    var searchQuery by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf("") }
    // 稳定回调：切换 Tab 或状态刷新时搜索框可跳过重组，不必重绘玻璃胶囊。
    val onSearchQueryChange: (String) -> Unit = remember { { value -> searchQuery = value } }
    var entryStatus by remember { mutableStateOf(MainEntryStatus()) }
    var entryLoaded by remember { mutableStateOf(false) }
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            while (true) {
                val fresh = withContext(Dispatchers.IO) { readMainEntryStatus(context) }
                if (fresh != entryStatus || !entryLoaded) { entryStatus = fresh; entryLoaded = true }
                kotlinx.coroutines.delay(1500)
            }
        }
    }
    val waitingModelBytes by com.kingzcheung.xime.model.DefaultModelInstaller.waitingForWifiBytes.collectAsState()
    val updateState by com.kingzcheung.xime.update.AppUpdater.state.collectAsState()
    LaunchedEffect(Unit) { com.kingzcheung.xime.update.AppUpdater.checkIfDue(context) }
    val skippedUpdate by com.kingzcheung.xime.update.AppUpdater.skipped.collectAsState()
    val updatePrompt = rememberAppUpdatePrompt()
    AppUpdatePromptDialogs(updatePrompt)
    val sentenceModel by com.kingzcheung.xime.model.SentenceModelGuarantee.status.collectAsState()
    LaunchedEffect(Unit) { com.kingzcheung.xime.model.SentenceModelGuarantee.ensure(context) }
    var showReleaseNotesNotice by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        showReleaseNotesNotice = withContext(Dispatchers.IO) { com.kingzcheung.xime.update.ReleaseNotes.shouldPromptNow(context) }
    }
    val tokens = LocalSettingsTokens.current
    val statusBarTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val divider: @Composable () -> Unit = { SettingsRowDivider() }
    val listState = rememberLazyListState()
    val tabTitle = when (tab) { 0 -> "输入"; 1 -> "外观"; 2 -> "智能"; else -> "系统" }
    val tabSubtitle = when (tab) {
        0 -> "语言、键盘布局与按键"
        1 -> "主题、候选窗与按键观感"
        2 -> "词库、联想与学习"
        else -> "更新、数据与关于"
    }
    // 每个分组一组配色：图标底板跟着当前分组换色，风格没定义配色时保持统一。
    val tabAccent = remember(tokens, tab) {
        val palette = tokens.accentPalette
        if (palette.isEmpty()) null else palette[tab % palette.size]
    }
    val searchFocus = remember { androidx.compose.ui.focus.FocusRequester() }
    val scope = rememberCoroutineScope()
    val scrollToTop: () -> Unit = remember(listState, scope) {
        { scope.launch { listState.animateScrollToItem(0) } }
    }
    val focusSearch: () -> Unit = remember(listState, searchFocus, scope) {
        {
            scope.launch {
                listState.animateScrollToItem(0)
                runCatching { searchFocus.requestFocus() }
            }
        }
    }
    // 流光正式启用真实内容底图：首页滚动列表绘入 GraphicsLayer，前景底栏/移动透镜读取它做 blur/lens。
    // 只在 Android12+ 的玻璃风格挂载；其它风格不录制、零额外离屏层。底栏与顶栏是 LazyColumn 的兄弟节点，
    // 不在捕获子树内，不会自采样。录制失败由 FlGlassCapture 自动退回主题渐变，不影响页面正常显示。
    val useHomeCapture = tokens.glassSurfaces && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S
    val homeContentCapture = if (useHomeCapture) rememberFlGlassContentBackdrop() else null

    Box(Modifier.fillMaxSize()) {
      CompositionLocalProvider(LocalSettingsAccent provides tabAccent) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize().padding(horizontal = tokens.screenPadding)
                .then(homeContentCapture?.sourceModifier ?: Modifier),
            contentPadding = PaddingValues(top = 8.dp + statusBarTop, bottom = tokens.homeBottomPadding),
            verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing),
        ) {
            item {
                SettingsTabsHeader(
                    listState = listState,
                    title = tabTitle,
                    subtitle = tabSubtitle,
                )
            }
            item { SettingsSearchField(searchQuery, onSearchQueryChange, focusRequester = searchFocus) }
            if (searchQuery.isNotBlank()) {
                item {
                    SettingsSearchResults(searchQuery) { entry ->
                        if (entry.target == SEARCH_TARGET_CUSTOM_LAYOUT) {
                            context.startActivity(Intent(context, com.kingzcheung.xime.CustomLayoutActivity::class.java))
                        } else if (isKeyEditorTarget(entry.target)) openKeyEditorTarget(context, entry.target)
                        else onNavigateToRoute(entry.target)
                    }
                }
            } else if (tab == 0) {
                com.kingzcheung.xime.model.SentenceModelGuarantee.noticeText(sentenceModel)?.let { notice ->
                    item {
                        LocalSettingsStyle.current.HomeSection(
                            title = stringResource(R.string.section_model_download),
                            searchKey = "模型下载",
                            entries = listOf(
                                SettingsHomeEntry(
                                    icon = Icons.Outlined.CloudDownload,
                                    title = "整句模型还没装好",
                                    subtitle = notice,
                                    status = if (sentenceModel is com.kingzcheung.xime.model.SentenceModelGuarantee.Status.Downloading) "下载中" else "自动重试",
                                    statusTone = SettingsStatusTone.WARNING,
                                    onClick = { onNavigateToRoute(SettingsRoutes.ModelLocal) },
                                    searchKey = "整句模型还没装好",
                                ),
                            ),
                        )
                    }
                }
                if (waitingModelBytes > 0) item {
                    LocalSettingsStyle.current.HomeSection(
                        title = stringResource(R.string.section_model_download),
                        searchKey = "模型下载",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.Outlined.CloudDownload,
                                title = stringResource(R.string.item_wait_wifi_title),
                                subtitle = stringResource(R.string.item_wait_wifi_summary, formatModelMegabytes(waitingModelBytes)),
                                status = stringResource(R.string.status_wait_wifi),
                                statusTone = SettingsStatusTone.WARNING,
                                onClick = { com.kingzcheung.xime.model.DefaultModelInstaller.allowMeteredDownload(context) },
                                searchKey = "等连上 Wi-Fi 再下载模型",
                            ),
                        ),
                    )
                }
                pendingUpdate(updateState)
                    ?.takeIf { updateState !is com.kingzcheung.xime.update.AppUpdateState.Available ||
                        !com.kingzcheung.xime.update.AppUpdater.isSkipped(it, skippedUpdate) }
                    ?.let { release ->
                        item {
                            AppUpdateHomeNotice(updateState, release,
                                onShowNotes = { updatePrompt.notesFor = release },
                                onOpenAbout = onNavigateToAbout)
                        }
                    }
                if (showReleaseNotesNotice) item {
                    ReleaseNotesHomeNotice(
                        onOpen = {
                            showReleaseNotesNotice = false
                            onNavigateToRoute(SettingsRoutes.ReleaseNotes)
                        },
                        onDismiss = {
                            showReleaseNotesNotice = false
                            com.kingzcheung.xime.update.ReleaseNotes.markSeen(context)
                        },
                    )
                }
                if (entryLoaded && (!entryStatus.imeEnabled || !entryStatus.imeSelected)) item {
                    LocalSettingsStyle.current.HomeSection(
                        title = stringResource(R.string.section_setup),
                        searchKey = "配置选择",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.Outlined.AppSettingsAlt,
                                title = stringResource(R.string.item_enable_ime_title),
                                subtitle = stringResource(R.string.item_enable_ime_summary),
                                status = if (entryStatus.imeEnabled) stringResource(R.string.status_set) else stringResource(R.string.status_not_set),
                                statusTone = if (entryStatus.imeEnabled) SettingsStatusTone.OK else SettingsStatusTone.WARNING,
                                onClick = {
                                    val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                                    context.startActivity(intent)
                                },
                                searchKey = "启用输入法",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.ToggleOn,
                                title = stringResource(R.string.item_select_ime_title),
                                subtitle = stringResource(R.string.item_select_ime_summary),
                                status = if (entryStatus.imeSelected) stringResource(R.string.status_set) else stringResource(R.string.status_not_set),
                                statusTone = if (entryStatus.imeSelected) SettingsStatusTone.OK else SettingsStatusTone.WARNING,
                                onClick = {
                                    val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager
                                    imm.showInputMethodPicker()
                                },
                                searchKey = "选择输入法",
                            ),
                        ),
                    )
                }
                item {
                    LocalSettingsStyle.current.HomeSection(
                        title = "", // 页头已写「输入」，首页组名不再重复显示
                        searchKey = "输入",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Language,
                                title = stringResource(R.string.item_languages_title),
                                subtitle = stringResource(R.string.item_languages_summary),
                                onClick = onNavigateToLanguages,
                                showArrow = true,
                                searchKey = "语言与方案",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Keyboard,
                                title = stringResource(R.string.item_layouts_title),
                                subtitle = stringResource(R.string.item_layouts_summary),
                                onClick = onNavigateToLayoutDisplay,
                                showArrow = true,
                                searchKey = "键盘布局",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Swipe,
                                title = stringResource(R.string.item_gestures_title),
                                subtitle = stringResource(R.string.item_gestures_summary),
                                onClick = { onNavigateToRoute("${SettingsRoutes.LayoutDisplay}?page=gestures") },
                                showArrow = true,
                                searchKey = "按键与手势",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.KeyboardAlt,
                                title = stringResource(R.string.item_hardware_title),
                                subtitle = stringResource(R.string.item_hardware_summary),
                                onClick = onNavigateToHardwareKeyboard,
                                status = if (entryStatus.keyboardConnected) stringResource(R.string.status_connected) else stringResource(R.string.status_not_connected),
                                statusTone = if (entryStatus.keyboardConnected) SettingsStatusTone.OK else SettingsStatusTone.NEUTRAL,
                                searchKey = "物理键盘",
                            ),
                        ),
                    )
                }
                item {
                    var sttEnabled by remember(entryStatus.sttEnabled) { mutableStateOf(entryStatus.sttEnabled) }
                    LocalSettingsStyle.current.HomeSection(
                        title = "辅助",
                        searchKey = "辅助",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.Outlined.GraphicEq,
                                title = stringResource(R.string.item_speech_title),
                                subtitle = stringResource(R.string.item_speech_summary),
                                onClick = onNavigateToSpeechToText,
                                showArrow = true,
                                toggle = SettingsHomeToggle(sttEnabled) { enabled ->
                                    sttEnabled = enabled
                                    SettingsPreferences.setSttEnabled(context, enabled)
                                },
                                searchKey = "语音转文本",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Draw,
                                title = stringResource(R.string.item_handwriting_title),
                                subtitle = stringResource(R.string.item_handwriting_summary),
                                onClick = { onNavigateToRoute(SettingsRoutes.Handwriting) },
                                showArrow = true,
                                searchKey = "手写",
                            ),
                        ),
                    )
                }
            } else if (tab == 1) {
                item {
                    LocalSettingsStyle.current.HomeSection(
                        title = "", // 页头已写「外观」，首页组名不再重复显示
                        searchKey = "外观",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Palette,
                                title = stringResource(R.string.item_theme_title),
                                subtitle = stringResource(R.string.item_theme_summary),
                                status = entryStatus.themeName,
                                onClick = onNavigateToTheme,
                                showArrow = true,
                                searchKey = "主题与外观",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.TableChart,
                                title = stringResource(R.string.item_candidates_title),
                                subtitle = stringResource(R.string.item_candidates_summary),
                                onClick = { onNavigateToRoute("${SettingsRoutes.LayoutDisplay}?page=candidates") },
                                showArrow = true,
                                searchKey = "候选词",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Vibration,
                                title = stringResource(R.string.item_key_effect_title),
                                subtitle = stringResource(R.string.item_key_effect_summary),
                                onClick = onNavigateToKeyEffect,
                                showArrow = true,
                                searchKey = "按键效果",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Style,
                                title = "设置中心风格",
                                subtitle = "设置页的卡片、圆角与配色风格",
                                onClick = { onNavigateToRoute(SettingsRoutes.SettingsStyle) },
                                showArrow = true,
                                searchKey = "设置中心风格",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.BlurOn,
                                title = "液态玻璃效果",
                                subtitle = "反光、高光、模糊与折射",
                                onClick = { onNavigateToRoute(SettingsRoutes.GlassEffect) },
                                showArrow = true,
                                searchKey = "液态玻璃效果",
                            ),
                        ),
                    )
                }
            } else if (tab == 2) {
                item {
                    val (typingEnabled, onTypingChanged) = rememberTypingStatsState()
                    LocalSettingsStyle.current.HomeSection(
                        title = "", // 页头已写「智能」，首页组名不再重复显示
                        searchKey = "智能",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.AutoMirrored.Outlined.MenuBook,
                                title = stringResource(R.string.item_dictionary_title),
                                subtitle = stringResource(R.string.item_dictionary_summary),
                                onClick = onNavigateToDictionary,
                                showArrow = true,
                                searchKey = "词库",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.AutoAwesome,
                                title = stringResource(R.string.item_prediction_title),
                                subtitle = stringResource(R.string.item_prediction_summary),
                                onClick = onNavigateToSmartPrediction,
                                showArrow = true,
                                searchKey = "智能联想",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.QueryStats,
                                title = "打字统计",
                                subtitle = "本机记字数、速度、码长，不记内容",
                                onClick = { onNavigateToRoute(SettingsRoutes.TypingStats) },
                                showArrow = true,
                                toggle = SettingsHomeToggle(typingEnabled, onTypingChanged),
                                searchKey = "打字统计",
                                costItem = com.kingzcheung.xime.settings.PerformanceCosts.Item.TYPING_STATS,
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.ContentPaste,
                                title = stringResource(R.string.item_clipboard_title),
                                subtitle = stringResource(R.string.item_clipboard_summary),
                                onClick = onNavigateToClipboard,
                                showArrow = true,
                                searchKey = "剪贴板",
                            ),
                        ),
                    )
                }
            } else if (tab == 3) {
                item {
                    LocalSettingsStyle.current.HomeSection(
                        title = "", // 页头已写「系统」，首页组名不再重复显示
                        searchKey = "系统",
                        entries = listOf(
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Storefront,
                                title = stringResource(R.string.item_extensions_title),
                                subtitle = stringResource(R.string.item_extensions_summary),
                                onClick = onNavigateToMarket,
                                showArrow = true,
                                searchKey = "扩展",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Tune,
                                title = stringResource(R.string.item_setup_guide_title),
                                subtitle = stringResource(R.string.item_setup_guide_summary),
                                onClick = { onNavigateToRoute(SettingsRoutes.SetupGuide) },
                                showArrow = true,
                                searchKey = "按设备推荐配置",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.MoreHoriz,
                                title = stringResource(R.string.item_other_title),
                                subtitle = stringResource(
                                    if (com.kingzcheung.xime.BuildConfig.DEV_TOOLS || com.kingzcheung.xime.BuildConfig.DEBUG)
                                        R.string.item_other_summary_with_language else R.string.item_other_summary
                                ),
                                onClick = { onNavigateToRoute(SettingsRoutes.Other) },
                                showArrow = true,
                                searchKey = "其他设置",
                            ),
                            SettingsHomeEntry(
                                icon = Icons.Outlined.Info,
                                title = stringResource(R.string.item_about_title),
                                subtitle = stringResource(R.string.item_about_summary),
                                onClick = onNavigateToAbout,
                                showArrow = true,
                                searchKey = "关于 Zuto",
                            ),
                        ),
                    )
                }
            }
        }
      }
        LocalSettingsStyle.current.HomeTopBar(listState = listState, title = tabTitle)
        LocalSettingsStyle.current.HomeOverlay(
            listState = listState,
            onSearch = focusSearch,
            onScrollToTop = scrollToTop,
            modifier = Modifier.fillMaxSize(),
        )
        CompositionLocalProvider(
            LocalFlGlassDockBackdrop provides homeContentCapture?.backdrop,
            LocalFlGlassDockCapture provides homeContentCapture,
        ) {
            SettingsTabsNavBar(
                selected = tab,
                onSelect = { tab = it; if (it != 0) searchQuery = "" },
                modifier = Modifier.align(Alignment.BottomCenter),
            )
        }
    }
}
