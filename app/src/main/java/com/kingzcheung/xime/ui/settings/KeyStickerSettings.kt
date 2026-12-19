package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.settings.KeySticker
import com.kingzcheung.xime.settings.KeyStickers
import com.kingzcheung.xime.ui.i18n.Text

/** 逐键贴纸：先选贴纸，再点字母贴上去；同一个字母再点一次取消。一块里完成。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeyStickerPicker() {
    val context = LocalContext.current
    var ink by remember { mutableStateOf("none") }
    val assigned = KeyStickers.current
    SettingsSection(title = "按键贴纸") {
        Column(Modifier.settingsSearchAnchor("按键贴纸").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSegmented(listOf("none") + KeySticker.entries.map { it.id }, ink,
                { id -> KeySticker.fromId(id)?.title ?: "无" }, "key-sticker-ink") { ink = it }
            Text("选贴纸后点字母；同一个字母再点取消。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (ch in 'a'..'z') {
                    val key = ch.toString()
                    val sticker = assigned[key]
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                        .background(if (sticker != null) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { KeyStickers.toggle(context, key, KeySticker.fromId(ink.takeIf { it != "none" })) }
                        .testTag("key-sticker:$key"),
                        contentAlignment = Alignment.Center) {
                        Text(ch.uppercase(), style = MaterialTheme.typography.labelLarge,
                            color = if (sticker != null) MaterialTheme.colorScheme.onSecondaryContainer
                            else MaterialTheme.colorScheme.onSurfaceVariant)
                        if (sticker != null) Text(sticker.glyph, fontSize = 9.sp, lineHeight = 9.sp,
                            modifier = Modifier.align(Alignment.TopEnd).padding(1.dp))
                    }
                }
            }
        }
    }
}
