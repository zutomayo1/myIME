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

/** 「主题与外观 → 键帽材质」底下的皮肤包：导出当前形态 / 导入 zip 立即套用。 */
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
    Column(Modifier.settingsSearchAnchor("皮肤包").fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)) {
        SettingsGroupTitle("皮肤包")
        Text("把当前整套键帽外观（样式、形状、字体、特殊键、贴纸、按下动效）导出成 zip；导入后立即套用。颜色仍跟随当前主题。",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            TextButton(onClick = {
                if (!KeyboardSkinPack.share(context)) Toast.makeText(context, "导出失败", Toast.LENGTH_SHORT).show()
            }) { Text("导出并分享") }
            TextButton(onClick = {
                launcher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            }) { Text("导入皮肤包") }
        }
    }
}
