package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.settings.CustomKeyFonts
import com.kingzcheung.xime.settings.KeyFontStyle
import com.kingzcheung.xime.settings.KeyOverride
import com.kingzcheung.xime.settings.KeyOverrideShape
import com.kingzcheung.xime.settings.KeyOverrides
import com.kingzcheung.xime.settings.KeySticker
import com.kingzcheung.xime.settings.KeyStickers
import com.kingzcheung.xime.settings.KeyTint
import com.kingzcheung.xime.settings.KeyTints
import com.kingzcheung.xime.settings.PressEffectStyle
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.keyboard.AppFonts
import com.kingzcheung.xime.ui.keyboard.LocalKeyCornerRadius
import com.kingzcheung.xime.ui.theme.KeyCapOutline
import com.kingzcheung.xime.ui.theme.KeyboardSkins
import com.kingzcheung.xime.ui.theme.LocalKeyboardPalette

/**
 * 每键定制：一个 26 字母网格，点字母弹对话框单独改这个键的 轮廓 / 字体 / 按下动效 / 底色 / 贴纸；
 * 每项都可以「跟随 / 无」回到全局（原来「按键贴纸」「按键配色」两块也并到这里）。
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeyPerKeyPicker() {
    val context = LocalContext.current
    var editing by remember { mutableStateOf<Char?>(null) }
    val overrides = KeyOverrides.current
    val tints = KeyTints.current
    val stickers = KeyStickers.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    SettingsSection(title = "每键定制") {
        Column(Modifier.settingsSearchAnchor("每键定制").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("点字母，单独改这个键的轮廓、字体、动效、底色和贴纸；跟随 = 用全局设置。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (ch in 'a'..'z') {
                    val key = ch.toString()
                    val tint = tints[key]
                    val sticker = stickers[key]
                    val active = overrides[key] != null
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                        .background(tint?.background(dark) ?: if (active) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .then(if (active) Modifier.border(1.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(10.dp)) else Modifier)
                        .clickable { editing = ch }
                        .testTag("key-per-key:$key"),
                        contentAlignment = Alignment.Center) {
                        Text(ch.uppercase(), style = MaterialTheme.typography.labelLarge,
                            color = tint?.foreground(dark) ?: if (active) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (sticker != null) {
                            Text(sticker.glyph, fontSize = 9.sp, lineHeight = 9.sp,
                                modifier = Modifier.align(Alignment.TopEnd).padding(1.dp))
                        }
                    }
                }
            }
        }
    }

    val letter = editing
    if (letter != null) {
        KeyPerKeyDialog(letter = letter, onDismiss = { editing = null }) { override, tint, sticker ->
            val key = letter.toString()
            KeyOverrides.set(context, key, override)
            KeyTints.set(context, key, tint)
            KeyStickers.set(context, key, sticker)
            editing = null
        }
    }
}

@Composable
private fun KeyPerKeyDialog(
    letter: Char,
    onDismiss: () -> Unit,
    onDone: (KeyOverride, KeyTint?, KeySticker?) -> Unit,
) {
    val key = letter.toString()
    val saved = KeyOverrides.current[key]
    var shape by remember(letter) { mutableStateOf(saved?.shape) }
    var font by remember(letter) { mutableStateOf(saved?.font) }
    var press by remember(letter) { mutableStateOf(saved?.pressEffect) }
    var tint by remember(letter) { mutableStateOf(KeyTints.current[key]) }
    var sticker by remember(letter) { mutableStateOf(KeyStickers.current[key]) }
    val hasCustomFont = CustomKeyFonts.family != null
    val fontOptions = buildList<Pair<KeyFontStyle?, String>> {
        add(null to "跟随")
        KeyFontStyle.entries.forEach { style ->
            if (style != KeyFontStyle.CUSTOM || hasCustomFont || font == KeyFontStyle.CUSTOM) add(style to style.title)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${letter.uppercase()} 键") },
        text = {
            Column(Modifier.heightIn(max = 560.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 实时预览：轮廓 / 字体 / 底色 / 贴纸的当前选择马上画在一颗样键上；按下动效仍需在键盘上按。
                val previewDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                val keyboard = LocalKeyboardPalette.current
                val previewBase = tint?.background(previewDark) ?: keyboard?.key ?: MaterialTheme.colorScheme.surfaceContainerHigh
                val previewInk = tint?.foreground(previewDark) ?: keyboard?.text ?: MaterialTheme.colorScheme.onSurface
                val globalSkin = KeyboardSkins.current
                val previewFont = AppFonts.keyFontFamilyFor(font ?: globalSkin.keyFont)
                val previewSticker = sticker
                val previewOverrideShape = shape
                val globalRadius = LocalKeyCornerRadius.current
                val previewShape = when (previewOverrideShape) {
                    KeyOverrideShape.CAPSULE -> RoundedCornerShape(percent = 50)
                    null -> if (globalSkin.outline == KeyCapOutline.CAPSULE) RoundedCornerShape(percent = 50)
                        else RoundedCornerShape(globalRadius)
                    else -> RoundedCornerShape(previewOverrideShape.shape!!.radius(globalRadius))
                }
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(keyboard?.background ?: MaterialTheme.colorScheme.surface)
                    .padding(10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.width(76.dp).height(46.dp).clip(previewShape).background(previewBase),
                        contentAlignment = Alignment.Center) {
                        Text(letter.uppercase(), color = previewInk,
                            style = MaterialTheme.typography.titleLarge.copy(fontFamily = previewFont))
                        if (previewSticker != null) Text(previewSticker.glyph, fontSize = 11.sp, lineHeight = 11.sp,
                            modifier = Modifier.align(Alignment.TopEnd).padding(2.dp))
                    }
                }
                ChoiceGroup("轮廓", listOf<Pair<KeyOverrideShape?, String>>(null to "跟随") +
                    KeyOverrideShape.entries.map { it to it.title }, shape) { shape = it }
                ChoiceGroup("字体", fontOptions, font) { font = it }
                ChoiceGroup("按下动效", listOf<Pair<PressEffectStyle?, String>>(null to "跟随") +
                    PressEffectStyle.entries.map { it to it.title }, press) { press = it }
                ChoiceGroup("底色", listOf<Pair<KeyTint?, String>>(null to "跟随") +
                    KeyTint.entries.map { it to it.title }, tint) { tint = it }
                ChoiceGroup("贴纸", listOf<Pair<KeySticker?, String>>(null to "无") +
                    KeySticker.entries.map { it to "${it.glyph} ${it.title}" }, sticker) { sticker = it }
                TextButton(onClick = { shape = null; font = null; press = null; tint = null; sticker = null }) {
                    Text("恢复跟随全局")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onDone(KeyOverride(shape = shape, font = font, pressEffect = press), tint, sticker) }) {
                Text("完成")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } },
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> ChoiceGroup(title: String, options: List<Pair<T?, String>>, selected: T?, onSelect: (T?) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(title, style = MaterialTheme.typography.titleSmall)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (value, label) ->
                val isSelected = if (value == null) selected == null else selected == value
                Box(Modifier.clip(RoundedCornerShape(50))
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { onSelect(value) }
                    .padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(label, style = MaterialTheme.typography.bodySmall,
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}
