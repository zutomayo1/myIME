package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.foundation.layout.heightIn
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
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

/** 主题编辑器：浅/深各五个颜色，用调色盘（饱和度/明度区 + 色相条）或输入十六进制取色；保存后把它作为「自定义配色」主题应用。 */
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

@Composable
private fun ColorPickDialog(title: String, initial: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
    val initialHsv = remember(initial) {
        FloatArray(3).also { android.graphics.Color.colorToHSV(initial.toArgb(), it) }
    }
    var hue by remember { mutableFloatStateOf(initialHsv[0]) }
    var sat by remember { mutableFloatStateOf(initialHsv[1]) }
    var value by remember { mutableFloatStateOf(initialHsv[2]) }
    var input by remember { mutableStateOf(colorHex(initial)) }
    val color = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, sat, value)))
    val parsed = parseHexColor(input)
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.heightIn(max = 520.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // 调色盘：横向饱和度（左白→右纯色），纵向明度（上亮→下黑）。
                SaturationValuePad(hue, sat, value) { s, v ->
                    sat = s
                    value = v
                    input = colorHex(Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, s, v))))
                }
                // 色相条：0° 红 → 黄 → 绿 → 青 → 蓝 → 洋红 → 360° 红。
                HueBar(hue) { h ->
                    hue = h
                    input = colorHex(Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sat, value))))
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(parsed ?: color))
                    OutlinedTextField(value = input, onValueChange = { text ->
                        input = text
                        parseHexColor(text)?.let { c ->
                            val hsv = FloatArray(3)
                            android.graphics.Color.colorToHSV(c.toArgb(), hsv)
                            hue = hsv[0]
                            sat = hsv[1]
                            value = hsv[2]
                        }
                    }, singleLine = true, isError = parsed == null, label = { Text("HEX") },
                        modifier = Modifier.weight(1f))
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

@Composable
private fun SaturationValuePad(hue: Float, saturation: Float, value: Float, onChange: (Float, Float) -> Unit) {
    val pure = Color(android.graphics.Color.HSVToColor(floatArrayOf(hue, 1f, 1f)))
    Canvas(Modifier.fillMaxWidth().height(160.dp).clip(RoundedCornerShape(10.dp))
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun apply(pos: Offset) {
                    onChange((pos.x / size.width).coerceIn(0f, 1f), (1f - pos.y / size.height).coerceIn(0f, 1f))
                }
                apply(down.position)
                drag(down.id) { change -> apply(change.position); change.consume() }
            }
        }) {
        drawRect(brush = Brush.horizontalGradient(listOf(Color.White, pure)))
        drawRect(brush = Brush.verticalGradient(listOf(Color.Transparent, Color.Black)))
        val cx = (size.width * saturation.coerceIn(0f, 1f)).coerceIn(0f, size.width)
        val cy = (size.height * (1f - value.coerceIn(0f, 1f))).coerceIn(0f, size.height)
        val center = Offset(cx, cy)
        drawCircle(Color.Black.copy(alpha = 0.55f), radius = 9.dp.toPx(), center = center, style = Stroke(width = 1.dp.toPx()))
        drawCircle(Color.White, radius = 9.dp.toPx(), center = center, style = Stroke(width = 2.dp.toPx()))
    }
}

@Composable
private fun HueBar(hue: Float, onChange: (Float) -> Unit) {
    val rainbow = listOf(Color(0xFFFF0000), Color(0xFFFFFF00), Color(0xFF00FF00), Color(0xFF00FFFF),
        Color(0xFF0000FF), Color(0xFFFF00FF), Color(0xFFFF0000))
    Canvas(Modifier.fillMaxWidth().height(28.dp).clip(RoundedCornerShape(14.dp))
        .pointerInput(Unit) {
            awaitEachGesture {
                val down = awaitFirstDown()
                fun apply(pos: Offset) {
                    onChange((pos.x / size.width).coerceIn(0f, 1f) * 360f)
                }
                apply(down.position)
                drag(down.id) { change -> apply(change.position); change.consume() }
            }
        }) {
        drawRect(brush = Brush.horizontalGradient(rainbow))
        val normalized = ((hue % 360f) + 360f) % 360f
        val x = (size.width * (normalized / 360f)).coerceIn(0f, size.width)
        drawLine(Color.White, Offset(x, 0f), Offset(x, size.height), strokeWidth = 3.dp.toPx())
        drawLine(Color.Black.copy(alpha = 0.45f), Offset(x, 0f), Offset(x, size.height), strokeWidth = 1.dp.toPx())
    }
}
