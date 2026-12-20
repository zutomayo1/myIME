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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.KeyTint
import com.kingzcheung.xime.settings.KeyTints
import com.kingzcheung.xime.ui.i18n.Text

/** 逐键配色：先选颜色再点字母，给那个字母键单独上底色；同一个字母再点一次取消。 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeyTintPicker() {
    val context = LocalContext.current
    var ink by remember { mutableStateOf("none") }
    val assigned = KeyTints.current
    val dark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    SettingsSection(title = "按键配色") {
        Column(Modifier.settingsSearchAnchor("按键配色").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSegmented(listOf("none") + KeyTint.entries.map { it.id }, ink,
                { id -> KeyTint.fromId(id)?.title ?: "无" }, "key-tint-ink") { ink = it }
            Text("选颜色后点字母；同一个字母再点取消。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                for (ch in 'a'..'z') {
                    val key = ch.toString()
                    val tint = assigned[key]
                    Box(Modifier.size(38.dp).clip(RoundedCornerShape(10.dp))
                        .background(tint?.background(dark) ?: MaterialTheme.colorScheme.surfaceContainerHigh)
                        .clickable { KeyTints.toggle(context, key, KeyTint.fromId(ink.takeIf { it != "none" })) }
                        .testTag("key-tint:$key"),
                        contentAlignment = Alignment.Center) {
                        Text(ch.uppercase(), style = MaterialTheme.typography.labelLarge,
                            color = tint?.foreground(dark) ?: MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
