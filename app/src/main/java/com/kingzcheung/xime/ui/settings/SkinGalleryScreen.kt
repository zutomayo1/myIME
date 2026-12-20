package com.kingzcheung.xime.ui.settings

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.BuiltinSkins
import com.kingzcheung.xime.settings.ParsedSkin
import com.kingzcheung.xime.settings.SkinLibrary
import com.kingzcheung.xime.settings.SkinPackages
import com.kingzcheung.xime.settings.SkinPreviewRenderer
import com.kingzcheung.xime.settings.shareSkinZip
import com.kingzcheung.xime.ui.i18n.Text
import java.io.File
import java.util.Locale

private data class PendingSkin(val parsed: ParsedSkin, val bytes: ByteArray? = null, val isNewImport: Boolean = false)

/** 皮肤管理页：当前 / 内置 / 导入三组，卡片带缩略图；应用前预览，删除只删包不改当前外观。 */
@Composable
internal fun SkinGalleryContent(onBack: () -> Unit, onThemeChanged: () -> Unit = {}) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<PendingSkin?>(null) }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            runCatching {
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: error("无法读取这个文件")
                require(bytes.size <= SkinPackages.MAX_ZIP_BYTES) { "皮肤包超过 24 MB 上限" }
                bytes
            }.onSuccess { bytes ->
                SkinPackages.parse(context, bytes).onSuccess { parsed ->
                    pending = PendingSkin(parsed, bytes, isNewImport = true)
                }.onFailure { e ->
                    Toast.makeText(context, "导入失败：${e.message ?: "皮肤包损坏"}", Toast.LENGTH_LONG).show()
                }
            }.onFailure { e -> Toast.makeText(context, "导入失败：${e.message ?: "无法读取文件"}", Toast.LENGTH_LONG).show() }
        }
    }
    val imported = remember(reload) {
        SkinLibrary.files(context).mapNotNull { file ->
            runCatching { file to SkinPackages.parse(context, file.readBytes()).getOrThrow() }.getOrNull()
        }
    }
    val builtins = remember { BuiltinSkins.all }
    val currentDoc = remember(reload) { SkinPackages.captureDocument(context) }
    val currentPreview = remember(reload) { SkinPreviewRenderer.render(context, currentDoc) }

    KeyboardSettingsScaffold("皮肤包", onBack, preview = false) { modifier ->
        LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
            item {
                Text("真皮肤包 = manifest + preview.png + theme.json（可带字体/键帽底图）。导入先预览，确认后才应用；旧 skin.json 包自动迁移。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                OutlinedButton(onClick = { launcher.launch(arrayOf("application/zip", "application/octet-stream")) },
                    modifier = Modifier.fillMaxWidth()) { Text("导入皮肤包 (.zip)") }
            }
            item { GallerySectionTitle("当前") }
            item {
                SkinCard(name = "当前外观", subtitle = "正在使用 · 由当前设置生成", previewPng = currentPreview,
                    badges = "未打包", actions = {
                        TextButton(onClick = {
                            runCatching { SkinPackages.currentPackage(context) }
                                .onSuccess { bytes -> if (!shareSkinZip(context, bytes, "zuto-skin-${System.currentTimeMillis()}")) Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(context, "导出失败：${it.message ?: "请重试"}", Toast.LENGTH_LONG).show() }
                        }) { Text("导出 / 分享") }
                    })
            }
            item { GallerySectionTitle("内置") }
            items(builtins.size) { index ->
                val doc = builtins[index]
                val manifest = BuiltinSkins.manifestFor(doc)
                val preview = remember(reload, index) { SkinPreviewRenderer.render(context, doc) }
                SkinCard(name = doc.name, subtitle = "Zuto 内置 · 跟随当前主题色", previewPng = preview,
                    badges = "v${manifest.version}", actions = {
                        TextButton(onClick = {
                            val png = preview
                            if (png != null) pending = PendingSkin(ParsedSkin(manifest, doc, png, sizeBytes = 0))
                        }) { Text("应用") }
                    })
            }
            item { GallerySectionTitle("导入") }
            if (imported.isEmpty()) {
                item {
                    Text("还没有导入的皮肤包。", style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 6.dp))
                }
            }
            items(imported.size) { index ->
                val (file, parsed) = imported[index]
                val m = parsed.manifest
                SkinCard(name = m.name,
                    subtitle = listOf(m.author.ifBlank { "佚名" }, "v${m.version}", formatSize(parsed.sizeBytes)).joinToString(" · "),
                    previewPng = parsed.previewPng, badges = if (parsed.legacy) "旧版已迁移" else "",
                    actions = {
                        TextButton(onClick = { pending = PendingSkin(parsed) }) { Text("应用") }
                        TextButton(onClick = {
                            runCatching { shareSkinZip(context, file.readBytes(), m.name + "-v" + m.version) }
                                .onSuccess { ok -> if (!ok) Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show() }
                                .onFailure { Toast.makeText(context, "分享失败：${it.message}", Toast.LENGTH_SHORT).show() }
                        }) { Text("导出 / 分享") }
                        TextButton(onClick = { deleteTarget = file }) { Text("删除") }
                    })
            }
            item {
                Text("删除只移除本地包，不会改变当前外观；应用新皮肤前会先验证全部字段与资源，失败会回滚原外观。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }

    pending?.let { p ->
        SkinPreviewDialog(p, onDismiss = { pending = null }, onApply = {
            val result = SkinPackages.apply(context, p.parsed)
            result.onSuccess { name ->
                if (p.isNewImport && p.bytes != null) runCatching { SkinLibrary.save(context, p.parsed) }
                pending = null
                reload++
                onThemeChanged()
                Toast.makeText(context, "已应用：$name", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, e.message ?: "应用失败", Toast.LENGTH_LONG).show()
            }
        })
    }
    deleteTarget?.let { file ->
        AlertDialog(onDismissRequest = { deleteTarget = null }, title = { Text("删除皮肤包？") },
            text = { Text("只删除这个本地包，不会改变当前外观。") },
            confirmButton = { TextButton(onClick = {
                if (SkinLibrary.delete(file)) reload++
                deleteTarget = null
            }) { Text("删除") } },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("取消") } })
    }
}

@Composable
private fun GallerySectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 6.dp))
}

@Composable
private fun SkinCard(name: String, subtitle: String, previewPng: ByteArray?, badges: String, actions: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
        .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SkinPreviewImage(previewPng)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f))
            if (badges.isNotBlank()) Text(badges, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) { actions() }
    }
}

@Composable
private fun SkinPreviewImage(bytes: ByteArray?) {
    val bitmap = remember(bytes) {
        if (bytes == null) null else runCatching {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        }.getOrNull()
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = "皮肤预览", contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(12.dp)))
    } else {
        Box(Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh), contentAlignment = Alignment.Center) {
            Text("暂无预览", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SkinPreviewDialog(pending: PendingSkin, onDismiss: () -> Unit, onApply: () -> Unit) {
    val m = pending.parsed.manifest
    AlertDialog(onDismissRequest = onDismiss, title = { Text(if (pending.isNewImport) "导入皮肤包" else "应用皮肤") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SkinPreviewImage(pending.parsed.previewPng)
                Text(m.name, style = MaterialTheme.typography.titleLarge)
                Text("作者：${m.author.ifBlank { "未填写" }}", style = MaterialTheme.typography.bodyMedium)
                Text("版本：v${m.version}    大小：${formatSize(pending.parsed.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
                if (m.description.isNotBlank()) Text(m.description, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (pending.parsed.legacy) Text("旧版 skin.json 皮肤包：已自动生成 manifest 与预览，应用后转存为新格式。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                if (pending.parsed.fontBytes != null) Text("包含自定义字体文件", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (pending.parsed.keyImageBytes != null) Text("包含键帽底图片", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        },
        confirmButton = { TextButton(onClick = onApply) { Text("应用") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("取消") } })
}

private fun formatSize(bytes: Long): String = when {
    bytes <= 0 -> "内置"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
}
