package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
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
import com.kingzcheung.xime.ui.theme.CustomColorTheme
import com.kingzcheung.xime.ui.theme.CustomColors
import com.kingzcheung.xime.ui.theme.CustomImageTheme
import com.kingzcheung.xime.ui.theme.CustomPalette
import com.kingzcheung.xime.ui.theme.KeyboardThemes

private enum class ColorSlot(val title: String) {
    KEYBOARD_BG("键盘背景"),
    KEY_BG("键帽底色"),
    KEY_TEXT("键帽字色"),
    SPECIAL_KEY_BG("特殊键底色"),
    ACCENT("强调色"),
}

private fun CustomColors.colorOf(slot: ColorSlot): Color = when (slot) {
    ColorSlot.KEYBOARD_BG -> keyboardColor()
    ColorSlot.KEY_BG -> keyColor()
    ColorSlot.KEY_TEXT -> keyTextColor()
    ColorSlot.SPECIAL_KEY_BG -> specialKeyColor()
    ColorSlot.ACCENT -> accentColor()
}

private fun CustomColors.withColor(slot: ColorSlot, color: Color): CustomColors {
    val argb = color.toArgb()
    return when (slot) {
        ColorSlot.KEYBOARD_BG -> copy(keyboardBg = argb)
        ColorSlot.KEY_BG -> copy(keyBg = argb)
        ColorSlot.KEY_TEXT -> copy(keyText = argb)
        ColorSlot.SPECIAL_KEY_BG -> copy(specialKeyBg = argb)
        ColorSlot.ACCENT -> copy(accent = argb)
    }
}

private fun colorHex(color: Color): String = String.format(java.util.Locale.ROOT, "#%06X", color.toArgb() and 0xFFFFFF)

private fun parseHexColor(text: String): Color? {
    val hex = text.trim().removePrefix("#")
    if (!Regex("^[0-9a-fA-F]{6}$").matches(hex)) return null
    return Color(0xFF000000L or hex.toLong(16))
}

private val pickerSwatches = listOf(
    0xFFFFFFFF, 0xFF000000, 0xFFF2F2F7, 0xFFD1D1D6, 0xFF8E8E93, 0xFF48484A, 0xFF1C1B1F,
    0xFFFF3B30, 0xFFFF6B3D, 0xFFFF9500, 0xFFFFCC00, 0xFFFFF07A, 0xFF34C759, 0xFF30D5C8,
    0xFF007AFF, 0xFF5856D6, 0xFFAF52DE, 0xFFFF2D55, 0xFFFFD6E2, 0xFFFFE0C2, 0xFFC8F2C4,
    0xFFD2E4FF, 0xFFEAD8FF, 0xFF8E5A3C,
)

/** 主题编辑器：浅/深各五个颜色，可点预设色或输入十六进制；保存后把它作为「自定义配色」主题应用。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ColorThemeEditorContent(
    onBack: () -> Unit,
    onApplied: (baseId: String) -> Unit,
    onRemoved: (baseId: String) -> Unit,
) {
    val context = LocalContext.current
    val saved = CustomColorTheme.palette
    val fallbackBaseId = SettingsPreferences.getKeyboardTheme(context).let { current ->
        when (current) {
            CustomColorTheme.ID -> SettingsPreferences.defaultKeyboardTheme
            CustomImageTheme.ID -> CustomImageTheme.baseFor(context, current)
            else -> current
        }
    }
    val baseId = saved?.baseId ?: fallbackBaseId
    val baseScheme = remember(baseId) { KeyboardThemes.getThemeById(baseId) }
    var light by remember { mutableStateOf(saved?.light ?: CustomColors.from(baseScheme, dark = false)) }
    var dark by remember { mutableStateOf(saved?.dark ?: CustomColors.from(baseScheme, dark = true)) }
    var mode by remember { mutableStateOf("light") }
    var pickedSlot by remember { mutableStateOf<ColorSlot?>(null) }
    val editing = if (mode == "light") light else dark
    val pickColor: (ColorSlot) -> Color = { slot -> editing.colorOf(slot) }

    Scaffold(containerColor = MaterialTheme.colorScheme.surface, topBar = {
        SettingsTopBar(title = { Text("主题编辑器") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
        }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface))
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).settingsVerticalScroll().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            SettingsSection(title = "自定义配色") {
                Column(Modifier.settingsSearchAnchor("自定义配色").fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSegmented(listOf("light", "dark"), mode, { if (it == "light") "浅色" else "深色" },
                        "custom-color-mode") { mode = it }
                    ColorSlot.entries.forEach { slot ->
                        ColorEditorRow(slot.title, editing.colorOf(slot)) { pickedSlot = slot }
                    }
                }
            }
            Text("候选栏底色跟键盘背景，候选字色跟强调色。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val palette = CustomPalette(baseId = baseId, light = light, dark = dark)
                    CustomColorTheme.save(context, palette)
                    KeyboardThemes.reload(context)
                    onApplied(palette.baseId)
                    onBack()
                }, modifier = Modifier.weight(1f)) { Text("保存并应用") }
                if (saved != null) {
                    OutlinedButton(onClick = {
                        val base = saved.baseId
                        CustomColorTheme.remove(context)
                        KeyboardThemes.reload(context)
                        onRemoved(base)
                        onBack()
                    }, modifier = Modifier.weight(1f)) { Text("删除") }
                }
            }
        }
    }

    pickedSlot?.let { slot ->
        ColorPickDialog(title = slot.title, initial = pickColor(slot), onDismiss = { pickedSlot = null }) { color ->
            if (mode == "light") light = light.withColor(slot, color) else dark = dark.withColor(slot, color)
            pickedSlot = null
        }
    }
}

@Composable
private fun ColorEditorRow(title: String, value: Color, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onClick)
        .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        Text(colorHex(value), style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(Modifier.width(10.dp))
        Box(Modifier.size(24.dp).clip(RoundedCornerShape(6.dp)).background(value))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ColorPickDialog(title: String, initial: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
    var input by remember { mutableStateOf(colorHex(initial)) }
    val parsed = parseHexColor(input)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(parsed ?: initial))
                    OutlinedTextField(value = input, onValueChange = { input = it }, singleLine = true,
                        isError = parsed == null, label = { Text("HEX") }, modifier = Modifier.weight(1f))
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    pickerSwatches.forEach { argb ->
                        val swatch = Color(argb)
                        Box(Modifier.size(28.dp).clip(CircleShape).background(swatch).clickable { input = colorHex(swatch) })
                    }
                }
                if (parsed == null) {
                    Text("十六进制颜色，如 #F2F2F7", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(enabled = parsed != null, onClick = { parsed?.let(onPick) }) { Text("确定") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}
