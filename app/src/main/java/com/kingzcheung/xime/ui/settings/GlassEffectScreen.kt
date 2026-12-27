package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.filled.Keyboard as NavKeyboard
import androidx.compose.material.icons.filled.Palette as NavPalette
import androidx.compose.material.icons.filled.AutoAwesome as NavAutoAwesome
import androidx.compose.material.icons.filled.Tune as NavTune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.settings.BackdropGlassConfig
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import kotlin.math.roundToInt

/** 设置中心「液态玻璃效果」：Kyant Backdrop 的反光、通透、模糊、折射，拖动即时预览、松手保存。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassEffectContent(onBack: () -> Unit) {
    val previewState = LocalBackdropGlassPreviewConfigState.current
    val applyGlass = LocalBackdropGlassApply.current
    var previewTab by remember { mutableStateOf(0) }
    // 拖动中只改预览状态、不落盘；离开页面时把当前值保存一次，避免拖到一半返回丢值。
    DisposableEffect(previewState) { onDispose { applyGlass(previewState.value, true) } }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.surface,
        topBar = {
            SettingsTopBar(
                title = { Text("液态玻璃效果") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                    titleContentColor = MaterialTheme.colorScheme.onSurface,
                ),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp)
                .settingsVerticalScroll(),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            SettingsSection(title = "效果预览", searchKey = "液态玻璃效果", content = {
                GlassEffectPreview(previewState)
            })
            SettingsSection(title = "底栏预览", searchKey = "底栏预览 导航栏预览 液态玻璃预览", content = {
                DockLivePreview(previewState, previewTab) { previewTab = it }
            })
            SettingsSection(title = "底部导航栏", searchKey = "底部导航栏", content = {
                DockStylePicker(previewState, applyGlass)
            })
            SettingsSection(title = "反光与材质", searchKey = "液态玻璃反光与材质", content = {
                ReflectionSettingsRow(previewState, applyGlass)
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "高光",
                    detail = "边缘受光的强度；越高越亮，越低越克制",
                    // 对外只开放 0–100%；配置层的 200% 是给配方留的内部超调，不应让 100% 停在中点。
                    range = 0..100,
                    default = 100,
                    tag = "backdrop-highlight",
                    searchKey = "高光",
                    field = { it.highlightPercent },
                    update = { config, value -> config.copy(highlightPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "透明度",
                    detail = "越高越通透，冰蓝与淡紫的柔光更明显；越低越接近实色",
                    range = 0..100,
                    default = 100,
                    tag = "backdrop-transparency",
                    searchKey = "透明度",
                    field = { it.transparencyPercent },
                    update = { config, value -> config.copy(transparencyPercent = value) },
                )
            })
            SettingsSection(title = "模糊与折射", searchKey = "液态玻璃模糊与折射", content = {
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "模糊",
                    detail = "越高越朦胧、底色越柔和；0% 不模糊，只保留清透的色调与高光",
                    range = 0..100,
                    default = 100,
                    tag = "backdrop-blur",
                    searchKey = "模糊",
                    field = { it.blurPercent },
                    update = { config, value -> config.copy(blurPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "折射",
                    detail = "作用于胶囊、按钮、开关与图标砖；卡片和列表行只用模糊与高光",
                    range = 0..100,
                    default = 60,
                    tag = "backdrop-refraction",
                    searchKey = "折射",
                    field = { it.refractionPercent },
                    update = { config, value -> config.copy(refractionPercent = value) },
                )
            })
            SettingsSection(title = "重置", searchKey = "液态玻璃恢复默认", content = {
                Box(Modifier.fillMaxWidth().padding(16.dp)) {
                    BackdropCapsuleButton(
                        onClick = { applyGlass(BackdropGlassConfig(), true) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("backdrop-glass-reset"),
                        accent = MaterialTheme.colorScheme.primary,
                        foreground = MaterialTheme.colorScheme.onSurface,
                        backdropColor = LocalSettingsTokens.current.card,
                    ) {
                        Text("恢复默认效果", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    }
                }
            })
            SettingsNote("只改设置中心的液态玻璃效果（Kyant Backdrop），键盘皮肤仍在「主题与外观」里设置。拖动即时预览，松手保存；色散固定关闭，避免彩色毛边。折射透镜需 Android 13 及以上，较低版本自动使用模糊与高光。")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DockStylePicker(
    configState: State<BackdropGlassConfig>,
    apply: (BackdropGlassConfig, Boolean) -> Unit,
) {
    val tokens = LocalSettingsTokens.current
    val selected by remember(configState) { derivedStateOf { configState.value.dockStyle } }
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        M3Text(
            text = "保留原版 FlClash 液态底栏，另增夏夏动效库的 10 种底部导航；点选立即切换首页底栏。",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.onSurfaceVariant,
        )
        Spacer(Modifier.height(10.dp))
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            XiaxiaNavCatalog.ids.forEach { id ->
                val on = id == selected
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (on) MaterialTheme.colorScheme.primary else tokens.secondaryContainer)
                        .clickable(enabled = true) { apply(configState.value.copy(dockStyle = id), true) }
                        .testTag("dock-style:$id")
                        .padding(horizontal = 13.dp, vertical = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    M3Text(
                        text = XiaxiaNavCatalog.label(id),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (on) MaterialTheme.colorScheme.onPrimary else tokens.onSecondaryContainer,
                        maxLines = 1,
                    )
                }
            }
        }
        val selectedEntry = XiaxiaNavCatalog.entries.firstOrNull { it.id == selected }
        Spacer(Modifier.height(9.dp))
        M3Text(
            text = selectedEntry?.let { "${it.name}：${it.hint}" } ?: "原版液态底栏：静止常驻镜片，按压与拖动跟随手指。",
            style = MaterialTheme.typography.bodySmall,
            color = tokens.onSurfaceVariant,
        )
        Spacer(Modifier.height(6.dp))
        M3Text(
            text = "导航栏灵感与动效来源：夏夏的 AI 灵感开源动效库 · ${XiaxiaNavCatalog.PROJECT_NAME}（作者 ${XiaxiaNavCatalog.AUTHOR}，MIT）。Android 端为 Compose 原生移植。",
            style = MaterialTheme.typography.labelSmall,
            color = tokens.onSurfaceVariant.copy(alpha = 0.82f),
        )
    }
}

@Composable
private fun GlassEffectPreview(
    previewState: State<BackdropGlassConfig>,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .padding(12.dp)
            .clip(shape)
            .background(tokens.pageBackground)
            .border(1.dp, tokens.outlineVariant.copy(alpha = 0.5f), shape)
            .padding(12.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .height(44.dp)
                    .backdropGlass(
                        fill = tokens.inset,
                        dark = tokens.dark,
                        kind = BackdropGlassKind.Capsule,
                        corner = 22.dp,
                        configOverride = previewState,
                    )
                    .clip(RoundedCornerShape(22.dp))
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Search,
                    contentDescription = null,
                    tint = tokens.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
                M3Text(
                    text = "玻璃搜索栏",
                    style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                    color = tokens.onSurfaceVariant,
                )
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .backdropGlass(
                        fill = tokens.card,
                        dark = tokens.dark,
                        kind = BackdropGlassKind.Surface,
                        corner = tokens.cardCorner,
                        configOverride = previewState,
                    )
                    .clip(RoundedCornerShape(tokens.cardCorner))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(tokens.iconTileSize)
                        .backdropGlass(
                            fill = tokens.secondaryContainer,
                            dark = tokens.dark,
                            kind = BackdropGlassKind.Tile,
                            corner = tokens.tileCorner,
                            configOverride = previewState,
                        )
                        .clip(RoundedCornerShape(tokens.tileCorner)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Outlined.BlurOn,
                        contentDescription = null,
                        tint = tokens.onSecondaryContainer,
                        modifier = Modifier.size(tokens.iconSize),
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    M3Text(
                        text = "玻璃卡片与图标砖",
                        style = MaterialTheme.typography.bodyLarge.copy(fontSize = tokens.rowTitleSize.sp, fontWeight = FontWeight.Medium),
                        color = tokens.onSurface,
                    )
                    M3Text(
                        text = "拖动下方滑条，效果即时预览",
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = tokens.rowSubtitleSize.sp),
                        color = tokens.onSurfaceVariant,
                    )
                }
            }
            BackdropGlassSwitch(
                checked = true,
                onCheckedChange = {},
                colors = settingsSwitchColors(),
            )
        }
    }
}

@Composable
private fun ReflectionSettingsRow(
    configState: State<BackdropGlassConfig>,
    apply: (BackdropGlassConfig, Boolean) -> Unit,
) {
    val reflection by remember(configState) { derivedStateOf { configState.value.reflection } }
    SettingsChoiceRow(
        title = "反光类型",
        detail = reflectionDetail(reflection),
        searchKey = "反光类型",
    ) {
        SettingsSegmented(
            options = BackdropGlassConfig.REFLECTIONS,
            selected = reflection,
            label = ::reflectionLabel,
            tag = "backdrop-reflection",
            key = { it },
        ) { next -> apply(configState.value.copy(reflection = next), true) }
    }
}

@Composable
private fun GlassFieldSlider(
    configState: State<BackdropGlassConfig>,
    apply: (BackdropGlassConfig, Boolean) -> Unit,
    title: String,
    detail: String,
    range: IntRange,
    default: Int,
    tag: String,
    searchKey: String,
    field: (BackdropGlassConfig) -> Int,
    update: (BackdropGlassConfig, Int) -> BackdropGlassConfig,
) {
    val value by remember(configState, field) { derivedStateOf { field(configState.value) } }
    Column(
        modifier = Modifier
            .settingsSearchAnchor(searchKey)
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(
                    title,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                if (detail.isNotEmpty()) Text(
                    detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                "$value%",
                style = MaterialTheme.typography.bodyMedium,
                color = if (value == default) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                modifier = Modifier.testTag("$tag:value"),
            )
        }
        BackdropGlassSlider(
            value = value.toFloat().coerceIn(range.first.toFloat(), range.last.toFloat()),
            onValueChange = { raw ->
                val next = raw.roundToInt().coerceIn(range.first, range.last)
                if (next != value) apply(update(configState.value, next), false)
            },
            onCommit = { raw ->
                val next = raw.roundToInt().coerceIn(range.first, range.last)
                apply(update(configState.value, next), true)
            },
            valueRange = range.first.toFloat()..range.last.toFloat(),
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp).testTag(tag),
        )
    }
}

private fun reflectionLabel(id: String): String = when (id) {
    BackdropGlassConfig.REFLECTION_CRYSTAL -> "通透"
    BackdropGlassConfig.REFLECTION_SUBTLE -> "微光"
    else -> "柔光"
}

private fun reflectionDetail(id: String): String = when (id) {
    BackdropGlassConfig.REFLECTION_CRYSTAL -> "方向性高光更明亮，玻璃层次更鲜明"
    BackdropGlassConfig.REFLECTION_SUBTLE -> "只留极细一圈亮边，深色下更克制"
    else -> "环境柔光，边缘过渡均匀，默认最耐看"
}

private val glassDockItems = listOf(
    DockTabItem("输入", Icons.Filled.NavKeyboard),
    DockTabItem("外观", Icons.Filled.NavPalette),
    DockTabItem("智能", Icons.Filled.NavAutoAwesome),
    DockTabItem("系统", Icons.Filled.NavTune),
)

/**
 * 液态玻璃效果页的底栏预览：示例内容上面浮着当前选中的底栏。
 * 原版 FlClash 用 backdropGlass 胶囊按当前滑条参数实时渲染；
 * 夏夏各款直接调用 XiaxiaNavDock，可点可拖。
 */
@Composable
private fun DockLivePreview(
    previewState: State<BackdropGlassConfig>,
    selected: Int,
    onSelect: (Int) -> Unit,
) {
    val tokens = LocalSettingsTokens.current
    val configState = LocalBackdropGlassPreviewConfigState.current
    val dockStyle by remember(configState) { derivedStateOf { configState.value.dockStyle } }
    val shape = RoundedCornerShape(20.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(12.dp)
            .height(236.dp)
            .clip(shape)
            .background(tokens.pageBackground)
            .border(1.dp, tokens.outlineVariant.copy(alpha = 0.5f), shape),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Column(
            modifier = Modifier.align(Alignment.TopStart).fillMaxWidth().padding(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            repeat(3) { index ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(34.dp).clip(RoundedCornerShape(10.dp))
                            .background(tokens.secondaryContainer)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Box(
                            Modifier.width((130 - index * 16).dp).height(10.dp)
                                .clip(RoundedCornerShape(5.dp))
                                .background(tokens.outlineVariant.copy(alpha = 0.55f))
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            Modifier.width((190 - index * 22).dp).height(8.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(tokens.outlineVariant.copy(alpha = 0.30f))
                        )
                    }
                }
            }
        }
        if (dockStyle == XiaxiaNavCatalog.DEFAULT_ID) {
            FlGlassDockPreview(selected, onSelect, previewState)
        } else {
            XiaxiaNavDock(
                styleId = dockStyle,
                selected = selected,
                onSelect = onSelect,
                items = glassDockItems,
                bottomInset = 0.dp,
                modifier = Modifier.testTag("dock-preview"),
            )
        }
    }
}

/** 原版液态底栏的预览：玻璃胶囊四格，沿用原版图标下小字与选中胶囊。 */
@Composable
private fun FlGlassDockPreview(
    selected: Int,
    onSelect: (Int) -> Unit,
    previewState: State<BackdropGlassConfig>,
) {
    val tokens = LocalSettingsTokens.current
    val shape = RoundedCornerShape(31.dp)
    Box(
        modifier = Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp)
                .backdropGlass(
                    fill = tokens.card,
                    dark = tokens.dark,
                    kind = BackdropGlassKind.Capsule,
                    corner = 31.dp,
                    configOverride = previewState,
                )
                .clip(shape)
                .padding(4.dp)
                .testTag("dock-preview"),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            glassDockItems.forEachIndexed { index, item ->
                val on = index == selected
                val color = if (on) tokens.primary else tokens.onSurfaceVariant
                val interaction = remember { MutableInteractionSource() }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(27.dp))
                        .background(if (on) tokens.secondaryContainer else Color.Transparent)
                        .selectable(
                            selected = on,
                            interactionSource = interaction,
                            indication = null,
                            role = Role.Tab,
                            onClick = { onSelect(index) },
                        ),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(item.icon, contentDescription = null, tint = color, modifier = Modifier.size(24.dp))
                    Spacer(Modifier.height(1.dp))
                    M3Text(
                        text = item.label,
                        fontSize = 10.sp,
                        lineHeight = 12.sp,
                        color = color,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
