package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.animation.core.spring
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.twotone.MenuBook
import androidx.compose.material.icons.twotone.Draw
import androidx.compose.material.icons.twotone.Swipe
import androidx.compose.material.icons.twotone.Language
import androidx.compose.material.icons.twotone.AppSettingsAlt
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.twotone.Speed
import androidx.compose.material.icons.twotone.AutoAwesome
import androidx.compose.material.icons.twotone.Backup

import androidx.compose.material.icons.twotone.Build
import androidx.compose.material.icons.twotone.CloudDownload
import androidx.compose.material.icons.twotone.Description
import androidx.compose.material.icons.twotone.Extension
import androidx.compose.material.icons.twotone.GraphicEq
import androidx.compose.material.icons.twotone.Info
import androidx.compose.material.icons.twotone.Keyboard
import androidx.compose.material.icons.twotone.MoreHoriz
import androidx.compose.material.icons.twotone.KeyboardAlt
import androidx.compose.material.icons.twotone.Palette
import androidx.compose.material.icons.twotone.Style
import androidx.compose.material.icons.twotone.QueryStats
import androidx.compose.material.icons.twotone.Storefront
import androidx.compose.material.icons.twotone.Straighten
import androidx.compose.material.icons.twotone.ContentPaste
import androidx.compose.material.icons.twotone.TableChart
import androidx.compose.material.icons.twotone.ToggleOn
import androidx.compose.material.icons.twotone.Tune
import androidx.compose.material.icons.twotone.TypeSpecimen
import androidx.compose.material.icons.twotone.Vibration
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

@androidx.compose.runtime.Composable
private fun TypingStatsSmartRow(onClick: () -> Unit) {
    val context = LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var enabled by remember { mutableStateOf(com.kingzcheung.xime.stats.TypingStats.isEnabled(context)) }
    LaunchedEffect(lifecycle) {
        // 在统计页里开关后回到首页要跟着变。
        lifecycle.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.RESUMED) {
            enabled = com.kingzcheung.xime.stats.TypingStats.isEnabled(context)
        }
    }
    SettingsToggleItem(
        icon = Icons.TwoTone.QueryStats,
        title = "打字统计", searchKey = "打字统计",
        subtitle = "只在本机记字数、速度和码长，不记内容",
        checked = enabled,
        showArrow = true,
        onClick = onClick,
        onCheckedChange = {
            enabled = it
            com.kingzcheung.xime.stats.TypingStats.setEnabled(context, it)
            typingStatsSwitched.intValue++
        },
        costItem = com.kingzcheung.xime.settings.PerformanceCosts.Item.TYPING_STATS,
    )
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

private data class SettingsTabItem(
    val label: String,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val settingsTabItems = listOf(
    SettingsTabItem("输入", Icons.Filled.NavKeyboard),
    SettingsTabItem("外观", Icons.Filled.NavPalette),
    SettingsTabItem("智能", Icons.Filled.NavAutoAwesome),
    SettingsTabItem("系统", Icons.Filled.NavTune),
)

@Composable
private fun SettingsTabsHeader(title: String, subtitle: String) {
    val tokens = LocalSettingsTokens.current
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = tokens.pageTitleSize.sp,
                fontWeight = FontWeight.Medium,
                letterSpacing = (-0.3).sp,
            ),
            color = tokens.onSurface,
        )
        Text(
            subtitle,
            style = MaterialTheme.typography.bodyMedium.copy(fontSize = tokens.pageSubtitleSize.sp),
            color = tokens.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun SettingsTabsNavBar(
    selected: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val dark = tokens.dark
    val bottomInset = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val bottomMargin = maxOf(21.dp, bottomInset)
    val barShape = RoundedCornerShape(31.dp)
    val platterShape = RoundedCornerShape(27.dp)
    var pressingIndex by remember { mutableStateOf(-1) }

    Box(
        modifier = modifier.fillMaxWidth().padding(start = 21.dp, end = 21.dp, bottom = bottomMargin),
        contentAlignment = Alignment.Center,
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 360.dp)
                .height(62.dp)
                .shadow(
                    elevation = 12.dp,
                    shape = barShape,
                    ambientColor = Color.Black.copy(alpha = if (dark) 0.45f else 0.16f),
                    spotColor = Color.Black.copy(alpha = if (dark) 0.55f else 0.22f),
                )
                .clip(barShape)
                .drawBehind {
                    val radius = CornerRadius(31.dp.toPx(), 31.dp.toPx())
                    // FlClash prism_ui LiquidGlassStyle.pill：
                    // light tint #93F4F4F4 + 高饱和磨砂 + 细黑 hairline；dark 为深色玻璃。
                    val base = if (dark) listOf(
                        Color(0xFF2D313A).copy(alpha = 0.60f),
                        Color(0xFF23262E).copy(alpha = 0.56f),
                        Color(0xFF1C1F26).copy(alpha = 0.58f),
                    ) else listOf(
                        Color(0xFFF7F7F9).copy(alpha = 0.72f),
                        Color(0xFFF4F4F4).copy(alpha = 0.64f),
                        Color(0xFFEDEDF0).copy(alpha = 0.60f),
                    )
                    drawRoundRect(brush = Brush.verticalGradient(base), cornerRadius = radius)
                    // 顶部磨砂提亮（haze 的雾面感）
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color.White.copy(alpha = if (dark) 0.10f else 0.26f),
                                Color.Transparent,
                            ),
                            startY = 0f,
                            endY = size.height * 0.58f,
                        ),
                        cornerRadius = radius,
                    )
                    // 圆形镜片边缘：上缘高光最强，下缘次之，两端收暗（rimFocus = 0）
                    val edgeStroke = 1.25.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = if (dark) listOf(
                                Color.White.copy(alpha = 0.36f),
                                Color.White.copy(alpha = 0.05f),
                                Color.White.copy(alpha = 0.16f),
                            ) else listOf(
                                Color.White.copy(alpha = 0.96f),
                                Color.White.copy(alpha = 0.28f),
                                Color.White.copy(alpha = 0.62f),
                            ),
                            startY = 0f,
                            endY = size.height,
                        ),
                        cornerRadius = radius,
                        style = Stroke(width = edgeStroke),
                    )
                    // 外圈 hairline：light 0.35 细黑线，dark 不画
                    if (!dark) {
                        drawRoundRect(
                            color = Color.Black.copy(alpha = 0.13f),
                            cornerRadius = radius,
                            style = Stroke(width = 0.67.dp.toPx()),
                        )
                    }
                    // 内侧一圈微亮折射边（让玻璃有厚度）
                    val inset = 1.5.dp.toPx()
                    drawRoundRect(
                        color = Color.White.copy(alpha = if (dark) 0.06f else 0.20f),
                        topLeft = Offset(inset, inset),
                        size = Size(size.width - inset * 2, size.height - inset * 2),
                        cornerRadius = CornerRadius(
                            (31.dp.toPx() - inset).coerceAtLeast(0f),
                            (31.dp.toPx() - inset).coerceAtLeast(0f),
                        ),
                        style = Stroke(width = 0.6.dp.toPx()),
                    )
                },
        ) {
            val innerWidth = maxWidth - 8.dp
            val cellWidth = innerWidth / settingsTabItems.size
            // 四个短标题时 iOS dock 的镜片宽度 = 单元宽 + 10dp
            val lensWidth = cellWidth + 10.dp
            val lensX by animateDpAsState(
                targetValue = 4.dp + cellWidth * selected - 5.dp,
                animationSpec = spring(dampingRatio = 0.80f, stiffness = 420f),
                label = "dockLensX",
            )
            val platterColor = if (dark) Color(0xFF141418).copy(alpha = 0.86f)
            else Color(0xFFE9E8EE).copy(alpha = 0.88f)

            Box(Modifier.fillMaxSize()) {
                // 选中项：淡色玻璃托盘（prism_ui _Lens 的 resting platter）
                Box(
                    modifier = Modifier
                        .offset(x = lensX, y = 4.dp)
                        .width(lensWidth)
                        .height(54.dp)
                        .clip(platterShape)
                        .background(platterColor),
                )
                Row(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    settingsTabItems.forEachIndexed { index, item ->
                        val isSelected = index == selected
                        val interaction = remember { MutableInteractionSource() }
                        val pressed by interaction.collectIsPressedAsState()
                        val pressScale by animateFloatAsState(
                            targetValue = if (pressed) 0.90f else 1f,
                            animationSpec = spring(dampingRatio = 0.55f, stiffness = 520f),
                            label = "dockPress",
                        )
                        LaunchedEffect(pressed) {
                            if (pressed) pressingIndex = index
                            else if (pressingIndex == index) pressingIndex = -1
                        }
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) tokens.primary else tokens.onSurfaceVariant,
                            animationSpec = tween(180),
                            label = "dockItemColor",
                        )
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .clickable(
                                    interactionSource = interaction,
                                    indication = null,
                                ) { onSelect(index) }
                                .graphicsLayer {
                                    scaleX = pressScale
                                    scaleY = pressScale
                                },
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = contentColor,
                                modifier = Modifier.size(28.dp),
                            )
                            Spacer(Modifier.height(1.dp))
                            Text(
                                item.label,
                                fontSize = 10.sp,
                                lineHeight = 12.sp,
                                color = contentColor,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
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
    val divider: @Composable () -> Unit = {
        HorizontalDivider(
            modifier = Modifier.padding(start = 64.dp),
            thickness = 0.5.dp,
            color = tokens.outlineVariant.copy(alpha = 0.55f),
        )
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 124.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SettingsTabsHeader(
                    title = when (tab) { 0 -> "输入"; 1 -> "外观"; 2 -> "智能"; else -> "系统" },
                    subtitle = when (tab) {
                        0 -> "语言、键盘布局与按键"
                        1 -> "主题、候选窗与按键观感"
                        2 -> "词库、联想与学习"
                        else -> "更新、数据与关于"
                    },
                )
            }
            item { SettingsSearchField(searchQuery, { searchQuery = it }) }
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
                        SettingsSection(title = stringResource(R.string.section_model_download), searchKey = "模型下载", content = {
                            SettingsItem(
                                icon = Icons.TwoTone.CloudDownload,
                                title = "整句模型还没装好", searchKey = "整句模型还没装好",
                                subtitle = notice,
                                status = if (sentenceModel is com.kingzcheung.xime.model.SentenceModelGuarantee.Status.Downloading) "下载中" else "自动重试",
                                statusTone = SettingsStatusTone.WARNING,
                                onClick = { onNavigateToRoute(SettingsRoutes.ModelLocal) }
                            )
                        })
                    }
                }
                if (waitingModelBytes > 0) item {
                    SettingsSection(title = stringResource(R.string.section_model_download), searchKey = "模型下载", content = {
                        SettingsItem(
                            icon = Icons.TwoTone.CloudDownload,
                            title = stringResource(R.string.item_wait_wifi_title), searchKey = "等连上 Wi-Fi 再下载模型",
                            subtitle = stringResource(R.string.item_wait_wifi_summary, formatModelMegabytes(waitingModelBytes)),
                            status = stringResource(R.string.status_wait_wifi),
                            statusTone = SettingsStatusTone.WARNING,
                            onClick = { com.kingzcheung.xime.model.DefaultModelInstaller.allowMeteredDownload(context) }
                        )
                    })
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
                    SettingsSection(title = stringResource(R.string.section_setup), searchKey = "配置选择", content = {
                        SettingsItem(
                            icon = Icons.TwoTone.AppSettingsAlt,
                            title = stringResource(R.string.item_enable_ime_title), searchKey = "启用输入法",
                            subtitle = stringResource(R.string.item_enable_ime_summary),
                            status = if (entryStatus.imeEnabled) stringResource(R.string.status_set) else stringResource(R.string.status_not_set),
                            statusTone = if (entryStatus.imeEnabled) SettingsStatusTone.OK else SettingsStatusTone.WARNING,
                            onClick = {
                                val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)
                                context.startActivity(intent)
                            }
                        )
                        divider()
                        SettingsItem(
                            icon = Icons.TwoTone.ToggleOn,
                            title = stringResource(R.string.item_select_ime_title), searchKey = "选择输入法",
                            subtitle = stringResource(R.string.item_select_ime_summary),
                            status = if (entryStatus.imeSelected) stringResource(R.string.status_set) else stringResource(R.string.status_not_set),
                            statusTone = if (entryStatus.imeSelected) SettingsStatusTone.OK else SettingsStatusTone.WARNING,
                            onClick = {
                                val imm = context.getSystemService(android.content.Context.INPUT_METHOD_SERVICE) as InputMethodManager
                                imm.showInputMethodPicker()
                            }
                        )
                    })
                }
                item {
                    SettingsSection(title = stringResource(R.string.section_input), searchKey = "输入", content = {
                        SettingsItem(icon = Icons.TwoTone.Language, title = stringResource(R.string.item_languages_title), searchKey = "语言与方案",
                            subtitle = stringResource(R.string.item_languages_summary), onClick = onNavigateToLanguages, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Keyboard, title = stringResource(R.string.item_layouts_title), searchKey = "键盘布局",
                            subtitle = stringResource(R.string.item_layouts_summary), onClick = onNavigateToLayoutDisplay, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Swipe, title = stringResource(R.string.item_gestures_title), searchKey = "按键与手势",
                            subtitle = stringResource(R.string.item_gestures_summary), onClick = { onNavigateToRoute("${SettingsRoutes.LayoutDisplay}?page=gestures") }, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.KeyboardAlt, title = stringResource(R.string.item_hardware_title), searchKey = "物理键盘",
                            subtitle = stringResource(R.string.item_hardware_summary), onClick = onNavigateToHardwareKeyboard,
                            status = if (entryStatus.keyboardConnected) stringResource(R.string.status_connected) else stringResource(R.string.status_not_connected),
                            statusTone = if (entryStatus.keyboardConnected) SettingsStatusTone.OK else SettingsStatusTone.NEUTRAL)
                    })
                }
                item {
                    var sttEnabled by remember(entryStatus.sttEnabled) { mutableStateOf(entryStatus.sttEnabled) }
                    SettingsSection(title = "辅助", searchKey = "辅助", content = {
                        SettingsToggleItem(
                            icon = Icons.TwoTone.GraphicEq,
                            title = stringResource(R.string.item_speech_title), searchKey = "语音转文本",
                            subtitle = stringResource(R.string.item_speech_summary),
                            checked = sttEnabled, showArrow = true,
                            onClick = onNavigateToSpeechToText,
                            onCheckedChange = { enabled -> sttEnabled = enabled; SettingsPreferences.setSttEnabled(context, enabled) }
                        )
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Draw, title = stringResource(R.string.item_handwriting_title), searchKey = "手写",
                            subtitle = stringResource(R.string.item_handwriting_summary), onClick = { onNavigateToRoute(SettingsRoutes.Handwriting) }, showArrow = true)
                    })
                }
            } else if (tab == 1) {
                item {
                    SettingsSection(title = stringResource(R.string.section_look), searchKey = "外观", content = {
                        SettingsItem(icon = Icons.TwoTone.Palette, title = stringResource(R.string.item_theme_title), searchKey = "主题与外观",
                            subtitle = stringResource(R.string.item_theme_summary), status = entryStatus.themeName, onClick = onNavigateToTheme, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.TableChart, title = stringResource(R.string.item_candidates_title), searchKey = "候选词",
                            subtitle = stringResource(R.string.item_candidates_summary), onClick = { onNavigateToRoute("${SettingsRoutes.LayoutDisplay}?page=candidates") }, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Vibration, title = stringResource(R.string.item_key_effect_title), searchKey = "按键效果",
                            subtitle = stringResource(R.string.item_key_effect_summary), onClick = onNavigateToKeyEffect, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Style, title = "设置中心风格", searchKey = "设置中心风格",
                            subtitle = "设置页的卡片、圆角与配色风格", onClick = { onNavigateToRoute(SettingsRoutes.SettingsStyle) }, showArrow = true)
                    })
                }
            } else if (tab == 2) {
                item {
                    SettingsSection(title = stringResource(R.string.section_smart), searchKey = "智能", content = {
                        SettingsItem(icon = Icons.AutoMirrored.TwoTone.MenuBook, title = stringResource(R.string.item_dictionary_title), searchKey = "词库",
                            subtitle = stringResource(R.string.item_dictionary_summary), onClick = onNavigateToDictionary, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.AutoAwesome, title = stringResource(R.string.item_prediction_title), searchKey = "智能联想",
                            subtitle = stringResource(R.string.item_prediction_summary), onClick = onNavigateToSmartPrediction, showArrow = true)
                        divider()
                        TypingStatsSmartRow { onNavigateToRoute(SettingsRoutes.TypingStats) }
                        divider()
                        SettingsItem(icon = Icons.TwoTone.ContentPaste, title = stringResource(R.string.item_clipboard_title), searchKey = "剪贴板",
                            subtitle = stringResource(R.string.item_clipboard_summary), onClick = onNavigateToClipboard, showArrow = true)
                    })
                }
            } else if (tab == 3) {
                item {
                    SettingsSection(title = stringResource(R.string.section_system), searchKey = "系统", content = {
                        SettingsItem(icon = Icons.TwoTone.Storefront, title = stringResource(R.string.item_extensions_title), searchKey = "扩展",
                            subtitle = stringResource(R.string.item_extensions_summary), onClick = onNavigateToMarket, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Tune, title = stringResource(R.string.item_setup_guide_title), searchKey = "按设备推荐配置",
                            subtitle = stringResource(R.string.item_setup_guide_summary), onClick = { onNavigateToRoute(SettingsRoutes.SetupGuide) }, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.MoreHoriz, title = stringResource(R.string.item_other_title), searchKey = "其他设置",
                            subtitle = stringResource(if (com.kingzcheung.xime.BuildConfig.DEV_TOOLS || com.kingzcheung.xime.BuildConfig.DEBUG)
                                R.string.item_other_summary_with_language else R.string.item_other_summary),
                            onClick = { onNavigateToRoute(SettingsRoutes.Other) }, showArrow = true)
                        divider()
                        SettingsItem(icon = Icons.TwoTone.Info, title = stringResource(R.string.item_about_title), searchKey = "关于 Zuto",
                            subtitle = stringResource(R.string.item_about_summary), onClick = onNavigateToAbout, showArrow = true)
                    })
                }
            }
        }
        SettingsTabsNavBar(
            selected = tab,
            onSelect = { tab = it; if (it != 0) searchQuery = "" },
            modifier = Modifier.align(Alignment.BottomCenter),
        )
    }
}
