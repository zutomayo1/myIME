package com.kingzcheung.xime.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.Slider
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.SolidColor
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
import kotlin.math.roundToInt

private enum class ColorSlot(val title: String) {
    KEYBOARD_BG("键盘背景"),
    KEY_BG("键帽底色"),
    KEY_TEXT("键帽字色"),
    SPECIAL_KEY_BG("特殊键底色"),
    SPECIAL_KEY_TEXT("特殊键字色"),
    ENTER_KEY_BG("回车键底色"),
    ACCENT("强调色"),
    CANDIDATE_BAR_BG("候选栏底色"),
    CANDIDATE_TEXT("候选字色"),
    CANDIDATE_SELECTED_TEXT("选中候选字色"),
    DIVIDER("分隔线"),
}

private fun CustomColors.colorOf(slot: ColorSlot): Color = when (slot) {
    ColorSlot.KEYBOARD_BG -> keyboardColor()
    ColorSlot.KEY_BG -> keyColor()
    ColorSlot.KEY_TEXT -> keyTextColor()
    ColorSlot.SPECIAL_KEY_BG -> specialKeyColor()
    ColorSlot.SPECIAL_KEY_TEXT -> Color(specialKeyText ?: accent)
    ColorSlot.ENTER_KEY_BG -> Color(enterKeyBg ?: specialKeyBg)
    ColorSlot.ACCENT -> accentColor()
    ColorSlot.CANDIDATE_BAR_BG -> Color(candidateBarBg ?: keyboardBg)
    ColorSlot.CANDIDATE_TEXT -> Color(candidateText ?: accent)
    ColorSlot.CANDIDATE_SELECTED_TEXT -> Color(candidateSelectedText ?: accent)
    ColorSlot.DIVIDER -> Color(divider ?: 0xFFDADCE0.toInt())
}

private fun CustomColors.withColor(slot: ColorSlot, color: Color): CustomColors {
    val argb = color.toArgb()
    return when (slot) {
        ColorSlot.KEYBOARD_BG -> copy(keyboardBg = argb)
        ColorSlot.KEY_BG -> copy(keyBg = argb)
        ColorSlot.KEY_TEXT -> copy(keyText = argb)
        ColorSlot.SPECIAL_KEY_BG -> copy(specialKeyBg = argb)
        ColorSlot.SPECIAL_KEY_TEXT -> copy(specialKeyText = argb)
        ColorSlot.ENTER_KEY_BG -> copy(enterKeyBg = argb)
        ColorSlot.ACCENT -> copy(accent = argb)
        ColorSlot.CANDIDATE_BAR_BG -> copy(candidateBarBg = argb)
        ColorSlot.CANDIDATE_TEXT -> copy(candidateText = argb)
        ColorSlot.CANDIDATE_SELECTED_TEXT -> copy(candidateSelectedText = argb)
        ColorSlot.DIVIDER -> copy(divider = argb)
    }
}

private fun colorHex(color: Color): String = String.format(java.util.Locale.ROOT, "#%06X", color.toArgb() and 0xFFFFFF)

private fun parseHexColor(text: String): Color? {
    val hex = text.trim().removePrefix("#")
    if (!Regex("^[0-9a-fA-F]{6}$").matches(hex)) return null
    return Color(0xFF000000L or hex.toLong(16))
}

private fun gradientAngleLabel(angle: Int): String = when (angle) {
    0 -> "横向"
    90 -> "纵向"
    45 -> "斜向"
    else -> "反斜"
}

/** 主题编辑器：浅/深各一套颜色（全套配色字段）、键盘背景纯色或渐变、背景不透明度；可导出/导入配色 JSON。 */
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
    var baseId by remember { mutableStateOf(saved?.baseId ?: fallbackBaseId) }
    val baseScheme = remember(baseId) { KeyboardThemes.getThemeById(baseId) }
    fun resolved(c: CustomColors?, dark: Boolean): CustomColors =
        CustomColorTheme.withDefaults(c ?: CustomColors.from(baseScheme, dark), baseScheme, dark)

    var light by remember { mutableStateOf(resolved(saved?.light, false)) }
    var dark by remember { mutableStateOf(resolved(saved?.dark, true)) }
    var mode by remember { mutableStateOf("light") }
    var gradientMode by remember {
        mutableStateOf(if (saved != null && saved.gradientLight.size >= 2 && saved.gradientDark.size >= 2) "gradient" else "solid")
    }
    var gradientAngle by remember { mutableStateOf(saved?.gradientAngle ?: 0) }
    var gradientLight by remember { mutableStateOf(saved?.gradientLight ?: emptyList()) }
    var gradientDark by remember { mutableStateOf(saved?.gradientDark ?: emptyList()) }
    var opacity by remember { mutableFloatStateOf((saved?.backgroundOpacity ?: 1f).coerceIn(0f, 1f)) }
    var pickedSlot by remember { mutableStateOf<ColorSlot?>(null) }
    var pickedStop by remember { mutableStateOf<Int?>(null) }
    val editing = if (mode == "light") light else dark
    val stops = if (mode == "light") gradientLight else gradientDark

    fun snapshot(): CustomPalette = CustomPalette(
        baseId = baseId, light = light, dark = dark,
        gradientAngle = gradientAngle,
        gradientLight = if (gradientMode == "gradient") gradientLight else emptyList(),
        gradientDark = if (gradientMode == "gradient") gradientDark else emptyList(),
        backgroundOpacity = opacity,
    )
    val previewScheme = CustomColorTheme.build(baseScheme, snapshot())

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { reader ->
                    val limit = 512 * 1024
                    val sb = java.lang.StringBuilder()
                    val buf = CharArray(4096)
                    while (true) {
                        val n = reader.read(buf)
                        if (n < 0) break
                        if (sb.length + n > limit) throw IllegalArgumentException("文件太大")
                        sb.append(buf, 0, n)
                    }
                    sb.toString()
                } ?: error("无法读取这个文件")
                CustomColorTheme.decodeExport(text) ?: error("不是 Zuto 配色文件或版本不支持")
            }.onSuccess { p ->
                baseId = p.baseId
                val base = KeyboardThemes.getThemeById(p.baseId)
                light = CustomColorTheme.withDefaults(p.light, base, dark = false)
                dark = CustomColorTheme.withDefaults(p.dark, base, dark = true)
                gradientAngle = p.gradientAngle
                gradientLight = p.gradientLight
                gradientDark = p.gradientDark
                opacity = p.backgroundOpacity
                gradientMode = if (p.gradientLight.size >= 2 && p.gradientDark.size >= 2) "gradient" else "solid"
                Toast.makeText(context, "已导入配色，点保存并应用", Toast.LENGTH_SHORT).show()
            }.onFailure { e -> Toast.makeText(context, "导入失败：${e.message ?: "请检查配色文件"}", Toast.LENGTH_LONG).show() }
        }
    }

    Scaffold(containerColor = MaterialTheme.colorScheme.surface, topBar = {
        SettingsTopBar(title = { Text("主题编辑器") }, navigationIcon = {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") }
        }, colors = TopAppBarDefaults.topAppBarColors(containerColor = MaterialTheme.colorScheme.surface))
    }) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).settingsVerticalScroll().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)) {
            ThemeDraftPreview(previewScheme, dark = mode == "dark")
            SettingsSection(title = "自定义配色") {
                Column(Modifier.settingsSearchAnchor("自定义配色").fillMaxWidth().padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SettingsSegmented(listOf("light", "dark"), mode, { if (it == "light") "浅色" else "深色" },
                        "custom-color-mode") { mode = it }
                    SettingsSegmented(listOf("solid", "gradient"), gradientMode, { if (it == "solid") "纯色" else "渐变" },
                        "custom-bg-mode") { next ->
                        if (next == "gradient") {
                            if (gradientLight.size < 2) gradientLight = listOf(light.keyboardBg, light.accent)
                            if (gradientDark.size < 2) gradientDark = listOf(dark.keyboardBg, dark.accent)
                        }
                        gradientMode = next
                    }
                    if (gradientMode == "gradient") {
                        stops.forEachIndexed { index, argb ->
                            ColorEditorRow("渐变色 ${index + 1}", Color(argb)) { pickedStop = index }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            TextButton(enabled = stops.size < 4, onClick = {
                                if (stops.size < 4) {
                                    if (mode == "light") gradientLight = gradientLight + gradientLight.last()
                                    else gradientDark = gradientDark + gradientDark.last()
                                }
                            }) { Text("添加色标") }
                            if (stops.size > 2) {
                                TextButton(onClick = {
                                    if (mode == "light") gradientLight = gradientLight.dropLast(1)
                                    else gradientDark = gradientDark.dropLast(1)
                                    pickedStop = null
                                }) { Text("删除末项") }
                            }
                        }
                        SettingsSegmented(listOf(0, 90, 45, 135), gradientAngle, { gradientAngleLabel(it) },
                            "custom-bg-angle") { gradientAngle = it }
                    }
                    Text("背景不透明度 ${(opacity * 100).roundToInt()}%",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Slider(value = opacity, onValueChange = { opacity = it.coerceIn(0f, 1f) },
                        valueRange = 0f..1f, modifier = Modifier.fillMaxWidth())
                    ColorSlot.entries.forEach { slot ->
                        if (slot == ColorSlot.KEYBOARD_BG && gradientMode == "gradient") return@forEach
                        ColorEditorRow(slot.title, editing.colorOf(slot)) { pickedSlot = slot }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    val palette = snapshot()
                    CustomColorTheme.save(context, palette)
                    KeyboardThemes.reload(context)
                    onApplied(palette.baseId)
                    onBack()
                }, modifier = Modifier.weight(1f)) { Text("保存并应用") }
                if (saved != null) {
                    OutlinedButton(onClick = {
                        CustomColorTheme.remove(context)
                        KeyboardThemes.reload(context)
                        onRemoved(baseId)
                        onBack()
                    }, modifier = Modifier.weight(1f)) { Text("删除") }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    if (!CustomColorTheme.share(context, snapshot())) {
                        Toast.makeText(context, "导出失败", Toast.LENGTH_SHORT).show()
                    }
                }, modifier = Modifier.weight(1f)) { Text("导出配色") }
                OutlinedButton(onClick = { importLauncher.launch(arrayOf("application/json", "text/plain", "*/*")) },
                    modifier = Modifier.weight(1f)) { Text("导入配色") }
            }
        }
    }

    pickedSlot?.let { slot ->
        ColorPickDialog(title = slot.title, initial = editing.colorOf(slot), onDismiss = { pickedSlot = null }) { color ->
            if (mode == "light") light = light.withColor(slot, color) else dark = dark.withColor(slot, color)
            pickedSlot = null
        }
    }
    pickedStop?.let { index ->
        val argb = (if (mode == "light") gradientLight else gradientDark).getOrNull(index)
        if (argb != null) {
            ColorPickDialog(title = "渐变色 ${index + 1}", initial = Color(argb), onDismiss = { pickedStop = null }) { color ->
                if (mode == "light") {
                    val list = gradientLight.toMutableList()
                    if (index in list.indices) list[index] = color.toArgb()
                    gradientLight = list
                } else {
                    val list = gradientDark.toMutableList()
                    if (index in list.indices) list[index] = color.toArgb()
                    gradientDark = list
                }
                pickedStop = null
            }
        }
    }
}

/** 调色时即时反馈：背景（含渐变/不透明度）、候选栏、普通键、特殊键、强调键一眼就能看到。 */
@Composable
private fun ThemeDraftPreview(scheme: com.kingzcheung.xime.ui.theme.KeyboardColorScheme, dark: Boolean) {
    val bg = if (dark) scheme.keyboardBgDark else scheme.keyboardBgLight
    val key = if (dark) scheme.keyBgDark else scheme.keyBgLight
    val ink = if (dark) scheme.keyTextColorDark else scheme.keyTextColorLight
    val special = if (dark) scheme.specialKeyDark else scheme.specialKeyLight
    val specialInk = if (dark) (scheme.specialKeyTextColorDark ?: scheme.accentDark)
        else (scheme.specialKeyTextColorLight ?: scheme.accentLight)
    val accent = if (dark) scheme.accentDark else scheme.accentLight
    val candidateBg = if (dark) scheme.candidateBarBgDark else scheme.candidateBarBgLight
    val candidateInk = if (dark) scheme.candidateTextColorDark else scheme.candidateTextColorLight
    val selectedInk = if (dark) scheme.candidateSelectedTextColorDark else scheme.candidateSelectedTextColorLight

    val bgConfig = scheme.keyboardBackground
    val gradient = if (bgConfig?.type == "gradient")
        (if (dark) bgConfig.colorsDark ?: bgConfig.colors else bgConfig.colors)?.map { Color(it.toInt()) }
    else null
    val brush: Brush = if (gradient != null && gradient.size >= 2) when (bgConfig?.angle ?: 0) {
        0 -> Brush.horizontalGradient(gradient)
        90 -> Brush.verticalGradient(gradient)
        else -> Brush.linearGradient(gradient)
    } else SolidColor(bg)

    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(brush).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(candidateBg).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("候选", color = candidateInk, style = MaterialTheme.typography.bodySmall)
            Text("你好", color = selectedInk, style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.weight(1f))
            Text("实时预览", color = candidateInk.copy(alpha = 0.7f), style = MaterialTheme.typography.labelSmall)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            listOf("A", "S", "D").forEach { label ->
                Box(Modifier.weight(1f).height(34.dp).clip(RoundedCornerShape(8.dp)).background(key),
                    contentAlignment = Alignment.Center) {
                    Text(label, color = ink, style = MaterialTheme.typography.bodyLarge)
                }
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(5.dp)) {
            Box(Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(10.dp)).background(special),
                contentAlignment = Alignment.Center) {
                Text("123", color = specialInk, style = MaterialTheme.typography.labelMedium)
            }
            Box(Modifier.weight(1.5f).height(28.dp).clip(RoundedCornerShape(10.dp)).background(special),
                contentAlignment = Alignment.Center) {
                Text("拼音", color = specialInk, style = MaterialTheme.typography.labelMedium)
            }
            Box(Modifier.weight(1f).height(28.dp).clip(RoundedCornerShape(10.dp)).background(accent),
                contentAlignment = Alignment.Center) {
                Text("发送", color = if (accent.luminance() < 0.5f) Color.White else Color.Black,
                    style = MaterialTheme.typography.labelMedium)
            }
        }
    }
}

@Composable
internal fun ColorEditorRow(title: String, value: Color, onClick: () -> Unit) {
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
internal fun ColorPickDialog(title: String, initial: Color, onDismiss: () -> Unit, onPick: (Color) -> Unit) {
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
