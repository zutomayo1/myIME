package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.i18n.Text

/** 键帽外观页的皮肤包入口：真正的皮肤列表/预览/导入在 [SkinGalleryContent] 子页。 */
@Composable
internal fun KeySkinPackSettings(onOpen: () -> Unit) {
    SettingsSection(title = "皮肤包") {
        Column(Modifier.settingsSearchAnchor("皮肤包").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text("当前外观、内置皮肤与导入的皮肤都在管理页：缩略图预览、应用、删除、导出 / 分享。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) { Text("打开皮肤管理") }
        }
    }
}
