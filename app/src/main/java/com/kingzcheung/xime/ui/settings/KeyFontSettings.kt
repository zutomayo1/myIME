package com.kingzcheung.xime.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.CustomKeyFonts
import com.kingzcheung.xime.settings.KeyFontStyle
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.theme.KeyboardSkins

/** 键帽主字字体：默认为系统字体或 AppFonts 配置，另可导入自己的 .ttf / .otf。只改键帽主字。 */
@Composable
internal fun KeyFontPicker() {
    val context = LocalContext.current
    val current = KeyboardSkins.current.keyFont
    val customName = CustomKeyFonts.name
    val hasCustom = CustomKeyFonts.family != null
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            CustomKeyFonts.import(context, uri).onSuccess { name ->
                Toast.makeText(context, "已导入字体：$name", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, "导入失败：${e.message ?: "请换一个字体文件"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    SettingsSection(title = "键帽字体") {
        Column(Modifier.settingsSearchAnchor("键帽字体").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSegmented(KeyFontStyle.entries, current, { it.title }, "key-font-style") { style ->
                if (style == KeyFontStyle.CUSTOM && !hasCustom) {
                    Toast.makeText(context, "先导入一个 .ttf / .otf 字体文件", Toast.LENGTH_SHORT).show()
                } else SettingsPreferences.setKeyFontStyle(context, style)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = when {
                        hasCustom -> customName ?: "自定义字体"
                        customName != null -> "字体文件不可用，请重新导入"
                        else -> "导入 .ttf / .otf，最大 16 MB"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                TextButton(onClick = { launcher.launch(arrayOf("*/*")) }) {
                    Text(if (customName == null) "导入字体" else "更换")
                }
                if (customName != null) {
                    TextButton(onClick = {
                        CustomKeyFonts.remove(context)
                        Toast.makeText(context, "已移除自定义字体", Toast.LENGTH_SHORT).show()
                    }) { Text("移除") }
                }
            }
        }
    }
}
