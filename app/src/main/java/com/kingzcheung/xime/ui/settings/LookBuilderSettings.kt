package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.theme.BuiltLook
import com.kingzcheung.xime.ui.theme.LookBorderTone
import com.kingzcheung.xime.ui.theme.LookBuilder
import com.kingzcheung.xime.ui.theme.LookLayers
import com.kingzcheung.xime.ui.theme.LookShadowDirection
import com.kingzcheung.xime.ui.theme.LookTexture
import kotlin.math.roundToInt

/**
 * Visual Style Builder：在现有视觉样式 / 键帽材质上叠一层可调的高光、边框、阴影、纹理。
 * 六个原有样式卡片保持原样，这一层是额外自由参数；关闭时不影响原外观。
 */
@Composable
internal fun LookBuilderSettings() {
    val context = LocalContext.current
    val look = LookBuilder.current
    var showEditor by remember { mutableStateOf(false) }
    SettingsSection(title = "外观 Builder") {
        Column(Modifier.settingsSearchAnchor("外观 Builder").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("自定义外观层", style = MaterialTheme.typography.bodyLarge)
                    Text("在现有外观上叠加高光 / 边框 / 阴影 / 纹理",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Switch(checked = look.enabled, onCheckedChange = { checked ->
                    LookBuilder.save(context, look.copy(enabled = checked))
                })
            }
            OutlinedButton(onClick = { showEditor = true }) { Text("编辑图层") }
        }
    }
    if (showEditor) {
        LookBuilderDialog(initial = look, onDismiss = { showEditor = false }, onSaved = { updated ->
            LookBuilder.save(context, updated)
            showEditor = false
        })
    }
}

@Composable
private fun LookBuilderDialog(initial: BuiltLook, onDismiss: () -> Unit, onSaved: (BuiltLook) -> Unit) {
    var enabled by remember { mutableStateOf(initial.enabled) }
    var layers by remember { mutableStateOf(initial.layers) }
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
