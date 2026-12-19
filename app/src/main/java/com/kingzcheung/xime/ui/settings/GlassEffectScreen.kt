package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.BlurOn
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text as M3Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.settings.QyinGlassConfig
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.qyin.liquidglass.compose.GlassSlider
import kotlin.math.roundToInt

/** 设置中心「液态玻璃效果」：反光类型、透明度、磨砂、厚度、折射与按压手感，拖动即时预览、松手保存。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GlassEffectContent(onBack: () -> Unit) {
    val previewState = LocalQyinGlassPreviewConfigState.current
    val applyGlass = LocalQyinGlassApply.current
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
            SettingsSection(title = "反光与材质", searchKey = "液态玻璃反光与材质", content = {
                ReflectionSettingsRow(previewState, applyGlass)
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "透明度",
                    detail = "越高越通透；100% 为标准覆盖，越低越接近实色",
                    range = QyinGlassConfig.TRANSPARENCY_RANGE,
                    default = 100,
                    tag = "qyin-transparency",
                    searchKey = "透明度",
                    field = { it.transparencyPercent },
                    update = { config, value -> config.copy(transparencyPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "磨砂",
                    detail = "越高越朦胧、反光更散；越低越清脆，100% 为标准磨砂",
                    range = QyinGlassConfig.FROST_RANGE,
                    default = 100,
                    tag = "qyin-frost",
                    searchKey = "磨砂",
                    field = { it.frostPercent },
                    update = { config, value -> config.copy(frostPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "厚度",
                    detail = "玻璃边缘的弯曲与纵深；100% 为标准厚度",
                    range = QyinGlassConfig.THICKNESS_RANGE,
                    default = 100,
                    tag = "qyin-thickness",
                    searchKey = "厚度",
                    field = { it.thicknessPercent },
                    update = { config, value -> config.copy(thicknessPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "折射",
                    detail = "高光与斜向反光带的强度；100% 为标准折射",
                    range = QyinGlassConfig.REFRACTION_RANGE,
                    default = 100,
                    tag = "qyin-refraction",
                    searchKey = "折射",
                    field = { it.refractionPercent },
                    update = { config, value -> config.copy(refractionPercent = value) },
                )
            })
            SettingsSection(title = "按压手感", searchKey = "液态玻璃按压手感", content = {
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "弹性",
                    detail = "按钮回弹的 Q 弹程度，100% 为标准值",
                    range = QyinGlassConfig.FEEL_RANGE,
                    default = 100,
                    tag = "qyin-elasticity",
                    searchKey = "弹性",
                    field = { it.elasticityPercent },
                    update = { config, value -> config.copy(elasticityPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "拉伸",
                    detail = "拖动时的形变幅度，100% 为标准值",
                    range = QyinGlassConfig.FEEL_RANGE,
                    default = 100,
                    tag = "qyin-stretch",
                    searchKey = "拉伸",
                    field = { it.stretchPercent },
                    update = { config, value -> config.copy(stretchPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "跟随",
                    detail = "按钮跟随手指的紧密程度，100% 为标准值",
                    range = QyinGlassConfig.FEEL_RANGE,
                    default = 100,
                    tag = "qyin-follow",
                    searchKey = "跟随",
                    field = { it.followPercent },
                    update = { config, value -> config.copy(followPercent = value) },
                )
                SettingsRowDivider()
                GlassFieldSlider(
                    configState = previewState,
                    apply = applyGlass,
                    title = "回弹",
                    detail = "松手后回正的速度，越大越慢，100% 为标准值",
                    range = QyinGlassConfig.FEEL_RANGE,
                    default = 100,
                    tag = "qyin-release",
                    searchKey = "回弹",
                    field = { it.releasePercent },
                    update = { config, value -> config.copy(releasePercent = value) },
                )
            })
            SettingsSection(title = "重置", searchKey = "液态玻璃恢复默认", content = {
                Box(Modifier.fillMaxWidth().padding(16.dp)) {
                    QyinCapsuleButton(
                        onClick = { applyGlass(QyinGlassConfig(), true) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("qyin-glass-reset"),
                        accent = MaterialTheme.colorScheme.primary,
                        foreground = MaterialTheme.colorScheme.onSurface,
                        backdropColor = LocalSettingsTokens.current.card,
                    ) {
                        Text("恢复默认效果", color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Medium)
                    }
                }
            })
            SettingsNote("只改设置中心的液态玻璃效果，键盘皮肤在「主题与外观」里设置。拖动即时预览，松手保存；「按压手感」影响底栏、开关、分段和按钮。")
        }
    }
}

@Composable
private fun GlassEffectPreview(
    previewState: State<QyinGlassConfig>,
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
                    .qyinGlass(fill = tokens.inset, dark = tokens.dark, kind = QyinGlassKind.Capsule, corner = 22.dp, configOverride = previewState)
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
                    .qyinGlass(fill = tokens.card, dark = tokens.dark, kind = QyinGlassKind.Surface, corner = tokens.cardCorner, configOverride = previewState)
                    .clip(RoundedCornerShape(tokens.cardCorner))
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(tokens.iconTileSize)
                        .qyinGlass(
                            fill = tokens.secondaryContainer,
                            dark = tokens.dark,
                            kind = QyinGlassKind.Tile,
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
        }
    }
}

@Composable
private fun ReflectionSettingsRow(
    configState: State<QyinGlassConfig>,
    apply: (QyinGlassConfig, Boolean) -> Unit,
) {
    val reflection by remember(configState) { derivedStateOf { configState.value.reflection } }
    SettingsChoiceRow(
        title = "反光类型",
        detail = reflectionDetail(reflection),
        searchKey = "反光类型",
    ) {
        SettingsSegmented(
            options = QyinGlassConfig.REFLECTIONS,
            selected = reflection,
            label = ::reflectionLabel,
            tag = "qyin-reflection",
            key = { it },
        ) { next -> apply(configState.value.copy(reflection = next), true) }
    }
}

@Composable
private fun GlassFieldSlider(
    configState: State<QyinGlassConfig>,
    apply: (QyinGlassConfig, Boolean) -> Unit,
    title: String,
    detail: String,
    range: IntRange,
    default: Int,
    tag: String,
    searchKey: String,
    field: (QyinGlassConfig) -> Int,
    update: (QyinGlassConfig, Int) -> QyinGlassConfig,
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
        GlassQyinSlider(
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
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
            tag = tag,
        )
    }
}

@Composable
private fun GlassQyinSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    onCommit: (Float) -> Unit,
    valueRange: ClosedFloatingPointRange<Float>,
    modifier: Modifier,
    tag: String,
) {
    val tokens = LocalSettingsTokens.current
    val style = rememberQyinStyle(accent = MaterialTheme.colorScheme.primary, foreground = MaterialTheme.colorScheme.onSurface)
    val backdrop = rememberQyinBackdrop(tokens.card)
    GlassSlider(
        value = value,
        onValueChange = onValueChange,
        onCommit = onCommit,
        valueRange = valueRange,
        modifier = modifier.testTag(tag),
        style = style,
        backdrop = backdrop,
    )
}

private fun reflectionLabel(id: String): String = when (id) {
    QyinGlassConfig.REFLECTION_SOFT -> "柔和"
    QyinGlassConfig.REFLECTION_SUBTLE -> "微光"
    else -> "晶莹"
}

private fun reflectionDetail(id: String): String = when (id) {
    QyinGlassConfig.REFLECTION_SOFT -> "亮边弱化、略带环境色，日常最耐看"
    QyinGlassConfig.REFLECTION_SUBTLE -> "暗部少泛白，只留一圈细光，适合深色"
    else -> "明亮方向性高光，玻璃更通透醒目"
}
