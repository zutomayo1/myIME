package com.kingzcheung.xime.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.theme.BuiltLook
import com.kingzcheung.xime.ui.theme.LookBorderTone
import com.kingzcheung.xime.ui.theme.LookBuilder
import com.kingzcheung.xime.ui.theme.LookKeyFill
import com.kingzcheung.xime.ui.theme.LookLayers
import com.kingzcheung.xime.ui.theme.LookPresets
import com.kingzcheung.xime.ui.theme.LookShadowDirection
import com.kingzcheung.xime.ui.theme.LookTexture
import com.kingzcheung.xime.ui.theme.KeyCapMaterial
import com.kingzcheung.xime.ui.theme.LocalKeyboardPalette
import com.kingzcheung.xime.ui.theme.VisualStyle
import com.kingzcheung.xime.ui.theme.lookBuilderLayer
import kotlin.math.roundToInt

/**
 * 自定义外观层：选一个六款旧样式的配方预设或自己新建，再微调高光 / 边框 / 阴影 / 纹理和键帽底。
 * 预设会切回「原有外观」并关闭原键帽材质，由外观层统一画，所以不会和旧材质叠加冲突。
 */
@Composable
internal fun LookBuilderSettings(onThemeChanged: () -> Unit = {}) {
    val context = LocalContext.current
    val look = LookBuilder.current
    var showEditor by remember { mutableStateOf(false) }
    SettingsSection(title = "自定义外观层") {
        Column(Modifier.settingsSearchAnchor("自定义外观层").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("开启后接管材质", style = MaterialTheme.typography.bodyLarge)
                    Text("高光 / 边框 / 阴影 / 纹理 / 键帽底可调；原六种样式让位",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = look.enabled, onCheckedChange = { checked ->
                    LookBuilder.save(context, look.copy(enabled = checked))
                    if (checked) changeAppearance(context, onThemeChanged) {
                        SettingsPreferences.setVisualStyle(context, VisualStyle.ORIGINAL)
                        SettingsPreferences.setKeyCapMaterial(context, KeyCapMaterial.FLAT)
                    }
                })
            }
            OutlinedButton(onClick = { showEditor = true }) { Text("编辑图层") }
        }
    }
    if (showEditor) {
        LookBuilderDialog(initial = look, onThemeChanged = onThemeChanged,
            onDismiss = { showEditor = false }, onSaved = { updated ->
                LookBuilder.save(context, updated)
                showEditor = false
            })
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LookBuilderDialog(initial: BuiltLook, onThemeChanged: () -> Unit, onDismiss: () -> Unit, onSaved: (BuiltLook) -> Unit) {
    val context = LocalContext.current
    var enabled by remember { mutableStateOf(initial.enabled) }
    var layers by remember { mutableStateOf(initial.layers) }
    var editingKeyColor by remember { mutableStateOf<Int?>(null) }
    val imageLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            LookBuilder.importKeyImage(context, uri).onSuccess {
                layers = layers.copy(hasKeyImage = true, keyFill = LookKeyFill.IMAGE)
            }.onFailure { e ->
                Toast.makeText(context, "选图失败：${e.message ?: "请换一张图片"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("编辑外观层") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("启用", style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
                // 实时预览：三颗样键直接用这一版 draft layers 画；拖动滑块/换预设/换底色马上能看到。
                val keyboard = LocalKeyboardPalette.current
                val previewBg = keyboard?.background ?: MaterialTheme.colorScheme.surface
                val previewKey = keyboard?.key ?: MaterialTheme.colorScheme.surfaceContainerHigh
                val previewAccent = keyboard?.accent ?: MaterialTheme.colorScheme.primary
                val previewInk = keyboard?.text ?: MaterialTheme.colorScheme.onSurface
                Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(previewBg).padding(10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf("A", "S", "D").forEach { label ->
                        Box(Modifier.weight(1f).height(36.dp).clip(RoundedCornerShape(10.dp)).background(previewKey)
                            .lookBuilderLayer(10.dp, false, previewAccent, previewInk, allowKeyFill = true, layersOverride = layers),
                            contentAlignment = Alignment.Center) {
                            Text(label, color = previewInk, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Text("配方预设", style = MaterialTheme.typography.titleSmall)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    LookPresets.all.forEach { preset ->
                        val selected = layers == preset.layers
                        Box(Modifier.clip(RoundedCornerShape(50))
                            .background(if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable {
                                layers = preset.layers
                                enabled = true
                                changeAppearance(context, onThemeChanged) {
                                    SettingsPreferences.setVisualStyle(context, VisualStyle.ORIGINAL)
                                    SettingsPreferences.setKeyCapMaterial(context, KeyCapMaterial.FLAT)
                                }
                            }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                            Text(preset.title, style = MaterialTheme.typography.bodySmall,
                                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
                Text("键帽底", style = MaterialTheme.typography.titleSmall)
                SettingsSegmented(LookKeyFill.entries, layers.keyFill, { it.title }, "look-key-fill") { fill ->
                    layers = layers.copy(keyFill = fill)
                }
                if (layers.keyFill == LookKeyFill.GRADIENT) {
                    ColorEditorRow("渐变上", Color(layers.keyGradientFrom)) { editingKeyColor = 0 }
                    ColorEditorRow("渐变下", Color(layers.keyGradientTo)) { editingKeyColor = 1 }
                }
                if (layers.keyFill == LookKeyFill.IMAGE) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (layers.hasKeyImage) "已选键帽底图片" else "还没有选图片",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
                        TextButton(onClick = { imageLauncher.launch(arrayOf("image/*")) }) {
                            Text(if (layers.hasKeyImage) "换图" else "选择图片")
                        }
                        if (layers.hasKeyImage) {
                            TextButton(onClick = {
                                LookBuilder.removeKeyImage(context)
                                layers = layers.copy(hasKeyImage = false)
                            }) { Text("移除") }
                        }
                    }
                }
                LookSlider("高光强度", layers.highlight, 0f..1f, { "${(it * 100).roundToInt()}%" }) {
                    layers = layers.copy(highlight = it)
                }
                LookSlider("高光范围", layers.highlightReach, 0.05f..1f, { "${(it * 100).roundToInt()}%" }) {
                    layers = layers.copy(highlightReach = it)
                }
                LookSlider("边框宽度", layers.borderWidth, 0f..4f,
                    { String.format(java.util.Locale.ROOT, "%.1f dp", it) }) { layers = layers.copy(borderWidth = it) }
                SettingsSegmented(LookBorderTone.entries, layers.borderTone, { it.title }, "look-border-tone") {
                    layers = layers.copy(borderTone = it)
                }
                LookSlider("边框发光", layers.borderGlow, 0f..1f, { "${(it * 100).roundToInt()}%" }) {
                    layers = layers.copy(borderGlow = it)
                }
                LookSlider("阴影深度", layers.shadowDepth, 0f..1f, { "${(it * 100).roundToInt()}%" }) {
                    layers = layers.copy(shadowDepth = it)
                }
                SettingsSegmented(LookShadowDirection.entries, layers.shadowDirection, { it.title }, "look-shadow-dir") {
                    layers = layers.copy(shadowDirection = it)
                }
                SettingsSegmented(LookTexture.entries, layers.texture, { it.title }, "look-texture") {
                    layers = layers.copy(texture = it)
                }
                LookSlider("纹理透明度", layers.textureOpacity, 0f..0.5f, { "${(it * 100).roundToInt()}%" }) {
                    layers = layers.copy(textureOpacity = it)
                }
                TextButton(onClick = { layers = LookLayers.DEFAULT }) { Text("恢复默认层") }
            }
        },
        confirmButton = { TextButton(onClick = { onSaved(BuiltLook(enabled = enabled, layers = layers)) }) { Text("保存") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
    editingKeyColor?.let { which ->
        val initial = Color(if (which == 0) layers.keyGradientFrom else layers.keyGradientTo)
        ColorPickDialog(title = if (which == 0) "渐变上" else "渐变下", initial = initial,
            onDismiss = { editingKeyColor = null }) { color ->
            layers = if (which == 0) layers.copy(keyGradientFrom = color.toArgb())
            else layers.copy(keyGradientTo = color.toArgb())
            editingKeyColor = null
        }
    }
}

@Composable
private fun LookSlider(
    title: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    display: (Float) -> String,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            Text(display(value), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, modifier = Modifier.fillMaxWidth())
    }
}
