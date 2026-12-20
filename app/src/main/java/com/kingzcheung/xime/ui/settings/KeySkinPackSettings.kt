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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.KeyboardSkinPack
import com.kingzcheung.xime.ui.i18n.Text

/** 键帽外观 → 皮肤包：导出当前整套键帽外观 / 导入 zip 立即套用。 */
@Composable
internal fun KeySkinPackSettings(onImported: () -> Unit = {}) {
    val context = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            KeyboardSkinPack.import(context, uri).onSuccess { name ->
                Toast.makeText(context, "已导入皮肤：$name", Toast.LENGTH_SHORT).show()
                onImported()
            }.onFailure { e ->
                Toast.makeText(context, "导入失败：${e.message ?: "请检查皮肤包"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    SettingsSection(title = "皮肤包") {
        Column(Modifier.settingsSearchAnchor("皮肤包").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("导出整套外观：键帽（视觉样式、外观层、形状、字体、特殊键、每键定制、按下动效）+ 自定义配色 + 自定义字体文件（有的话）。导入后立即套用。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    if (!KeyboardSkinPack.share(context)) Toast.makeText(context, "导出失败", Toast.LENGTH_SHORT).show()
                }) { Text("导出并分享") }
                TextButton(onClick = {
                    launcher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
                }) { Text("导入皮肤包") }
            }
        }
    }
}
