package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import com.kingzcheung.xime.ui.i18n.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.theme.MaterialLevel
import com.kingzcheung.xime.ui.theme.VisualStyle
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.ui.theme.KeyShape
import com.kingzcheung.xime.ui.theme.KeyboardSkinSpec
import com.kingzcheung.xime.ui.theme.KeyCapOutline
import com.kingzcheung.xime.ui.theme.KeyCapMaterial
import com.kingzcheung.xime.ui.theme.keyShape
import com.kingzcheung.xime.ui.theme.keyCapMaterial
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.ui.theme.visualMaterial
import com.kingzcheung.xime.ui.theme.visualEnvironment
import com.kingzcheung.xime.ui.theme.LocalKeyboardPalette
import com.kingzcheung.xime.ui.theme.LocalMaterialPalette
import com.kingzcheung.xime.ui.theme.MaterialPalette
import kotlin.math.roundToInt

/** 「视觉样式」和键帽材质共用的一组外观选项：原有三款走原来的 visualMaterial，机械键帽 / 果冻玻璃 / 描边走 keyCapMaterial。 */
internal data class KeyboardLookOption(val id: String, val title: String, val style: VisualStyle, val material: KeyCapMaterial)

internal val KEYBOARD_LOOKS = listOf(
    KeyboardLookOption("original", "原有外观", VisualStyle.ORIGINAL, KeyCapMaterial.FLAT),
    KeyboardLookOption("neon", "霓光描边", VisualStyle.NEON, KeyCapMaterial.FLAT),
    KeyboardLookOption("facet", "柔光折面", VisualStyle.FACET, KeyCapMaterial.FLAT),
    KeyboardLookOption("mechanical", "机械键帽", VisualStyle.ORIGINAL, KeyCapMaterial.MECHANICAL),
    KeyboardLookOption("jelly", "果冻玻璃", VisualStyle.ORIGINAL, KeyCapMaterial.JELLY),
    KeyboardLookOption("outline", "描边", VisualStyle.ORIGINAL, KeyCapMaterial.OUTLINE),
)

@Composable
internal fun VisualStylePicker(selected: VisualStyle, material: KeyCapMaterial, onSelect: (VisualStyle, KeyCapMaterial) -> Unit) {
    val keyboard = LocalKeyboardPalette.current
    val keyRadius = KeysConfigHelper.getKeyboardKeyConfig().cornerRadius.dp
    val selectedId = if (material != KeyCapMaterial.FLAT) material.id else selected.id
    Column(Modifier.settingsSearchAnchor("视觉样式", bleed = 6.dp, bleedVertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsGroupTitle("视觉样式")
        Text("只改材质，颜色跟随主题。机械键帽 / 果冻玻璃 / 描边 和原有样式共用这一个选择；开了液态玻璃时由液态玻璃接管。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        KEYBOARD_LOOKS.chunked(2).forEach { row ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { look ->
                    val style = look.style
                    val isSelected = selectedId == look.id
                    val palette = MaterialTheme.colorScheme
                    val surface = keyboard?.background ?: palette.surface
                    val accent = keyboard?.accent ?: palette.primary
                    val key = keyboard?.key ?: palette.surfaceContainerHigh
                    val ink = keyboard?.text ?: palette.onSurface
                    val shape = RoundedCornerShape(16.dp)
                    val spec = KeyboardSkinSpec(KeyCapOutline.CLASSIC, look.material)
                    CompositionLocalProvider(LocalMaterialPalette provides MaterialPalette(surface, accent)) {
                    Column(Modifier.weight(1f).testTag("visual-style-${look.id}")
                        .semantics { this.selected = isSelected }
                        .clip(shape).background(surface).visualEnvironment(style)
                        .border(if (isSelected) 2.dp else 1.dp,
                            accent.copy(alpha = if (isSelected) 1f else .24f), shape)
                        .clickable { onSelect(style, look.material) }.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("拼音    你好", color = keyboard?.candidateText ?: ink, fontSize = 13.sp,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp)
                                .visualMaterial(style, 6.dp, level = MaterialLevel.BASE)
                                .padding(horizontal = 7.dp, vertical = 6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            listOf("A", "S", "D").forEach { label ->
                                Box(Modifier.weight(1f).height(42.dp)
                                    .clip(spec.keyShape(keyRadius))
                                    .background(key)
                                    .visualMaterial(style, keyRadius)
                                    .keyCapMaterial(spec, keyRadius, ink, respectOverrides = false) { false },
                                    contentAlignment = Alignment.Center) {
                                    Text(label, color = ink, fontSize = 16.sp)
                                }
                            }
                        }
                        Text(look.title + if (isSelected) " · 已选" else "",
                            color = ink, style = MaterialTheme.typography.labelLarge)
                    }
                    }
                }
                if (row.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/**
 * Key corners: one preview of real-size keys in the current material and colours, and a slider under it (11-11: four
 * cards with the same two keys were redundant). The slider has exactly the four stored shapes as stops, ordered by
 * radius, so nothing is stored differently and an upgraded keyboard keeps its look. Dragging only moves the preview;
 * the choice is saved on release, so the keyboard theme is not reloaded on every step.
 */
@Composable
internal fun KeyShapePicker(selected: KeyShape, capsule: Boolean = false, onSelect: (KeyShape) -> Unit, onSelectCapsule: () -> Unit = {}) {
    val keyboard = LocalKeyboardPalette.current
    val style = VisualStyles.current
    // The theme's own radius; the preview caps it the way the keyboard would.
    val configured = KeysConfigHelper.configuredKeyCornerRadius()
    val stops = KEY_SHAPE_SLIDER_STOPS
    // 前四档是原来的四种圆角，第五档「胶囊」和它们共用同一条滑块（不再有第二个轮廓控件）。
    val capsuleIndex = stops.size
    val selectedIndex = if (capsule) capsuleIndex else stops.indexOf(selected).coerceAtLeast(0)
    var position by remember(selected, capsule) { mutableFloatStateOf(selectedIndex.toFloat()) }
    val index = position.roundToInt().coerceIn(0, capsuleIndex)
    val shown = stops.getOrNull(index)
    val shownTitle = shown?.title ?: "胶囊"
    val isCapsulePreview = index == capsuleIndex
    Column(Modifier.settingsSearchAnchor("按键形状", bleed = 6.dp, bleedVertical = 6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SettingsGroupTitle("按键形状：$shownTitle")
        Text("所有布局的按键一起改。", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val palette = MaterialTheme.colorScheme
        val surface = keyboard?.background ?: palette.surface
        val accent = keyboard?.accent ?: palette.primary
        val key = keyboard?.key ?: palette.surfaceContainerHigh
        val ink = keyboard?.text ?: palette.onSurface
        val radius = shown?.radius(configured)?.dp ?: 999.dp
        val previewShape = if (isCapsulePreview) RoundedCornerShape(percent = 50) else RoundedCornerShape(radius)
        val cardShape = RoundedCornerShape(16.dp)
        CompositionLocalProvider(LocalMaterialPalette provides MaterialPalette(surface, accent)) {
            Row(Modifier.fillMaxWidth().testTag("key-shape-preview").clip(cardShape).background(surface)
                .visualEnvironment(style).border(1.dp, accent.copy(alpha = .24f), cardShape).padding(10.dp),
                horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                listOf("A", "S", "D", "F").forEach { label ->
                    Box(Modifier.weight(1f).height(42.dp).clip(previewShape)
                        .background(key)
                        .visualMaterial(style, radius), contentAlignment = Alignment.Center) {
                        Text(label, color = ink, fontSize = 16.sp)
                    }
                }
            }
        }
        Slider(value = position, onValueChange = { position = it },
            onValueChangeFinished = {
                val chosenIndex = position.roundToInt().coerceIn(0, capsuleIndex)
                if (chosenIndex == capsuleIndex) {
                    if (!capsule) onSelectCapsule()
                } else {
                    val chosen = stops[chosenIndex]
                    if (capsule || chosen != selected) onSelect(chosen)
                }
            },
            valueRange = 0f..capsuleIndex.toFloat(), steps = capsuleIndex - 1,
            modifier = Modifier.fillMaxWidth().testTag("key-shape-slider")
                .semantics { stateDescription = shownTitle })
        // Stop names under the track: the four radii then 胶囊, last.
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            (stops.map { it.title } + "胶囊").forEach { title ->
                Text(title, style = MaterialTheme.typography.bodySmall,
                    color = if (title == shownTitle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Slider stops from square to round. Same four stored shapes as before; only the order on screen is by radius. */
internal val KEY_SHAPE_SLIDER_STOPS = listOf(KeyShape.SHARP, KeyShape.SQUARE, KeyShape.ROUNDED, KeyShape.ROUNDER)

/** 特殊键（空格 / 回车 / 删除 / Shift / 语言等功能键）的强调描边开关；不改变键帽形状和底色。 */
@Composable
internal fun SpecialKeyAccentSetting(specialAccent: Boolean, onSpecialAccent: (Boolean) -> Unit) {
    Row(Modifier.settingsSearchAnchor("特殊键强调描边").fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text("特殊键强调描边", style = MaterialTheme.typography.bodyLarge)
            Text("空格、回车、删除、Shift、数字/符号切换等功能键多一圈主题色线",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = specialAccent, onCheckedChange = onSpecialAccent)
    }
}
