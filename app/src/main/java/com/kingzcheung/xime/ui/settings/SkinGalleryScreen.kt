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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.ParsedSkin
import com.kingzcheung.xime.settings.RemoteSkin
import com.kingzcheung.xime.settings.SkinDownloads
import com.kingzcheung.xime.settings.SkinLibrary
import com.kingzcheung.xime.settings.SkinPackages
import com.kingzcheung.xime.settings.shareSkinZip
import com.kingzcheung.xime.ui.i18n.Text
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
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
    val scope = rememberCoroutineScope()
    var remoteSkins by remember { mutableStateOf<List<RemoteSkin>?>(null) }
    var remoteError by remember { mutableStateOf<String?>(null) }
    var remoteReload by remember { mutableIntStateOf(0) }
    val downloading = remember { mutableStateMapOf<String, String>() }
    LaunchedEffect(remoteReload) {
        remoteError = null
        val force = remoteReload > 0
        withContext(Dispatchers.IO) { runCatching { SkinDownloads.fetchCatalog(context, force) } }
            .onSuccess { remoteSkins = it }
            .onFailure { remoteError = it.message ?: "网络错误" }
    }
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
    val installedVersions = remember(imported) { imported.associate { it.second.manifest.id to it.second.manifest.version } }
    KeyboardSettingsScaffold("皮肤包", onBack, preview = false) { modifier ->
        LazyColumn(modifier = modifier.fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 8.dp, bottom = 40.dp)) {
            item {
                Text("已安装的皮肤都在这里：先预览再应用，删除只删本地包，不改当前外观。也可以在下面在线下载，或导入本地 zip。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = { launcher.launch(arrayOf("application/zip", "application/octet-stream")) },
                        modifier = Modifier.weight(1f)) { Text("导入皮肤包") }
                    OutlinedButton(onClick = {
                        runCatching { SkinPackages.currentPackage(context) }
                            .onSuccess { bytes -> if (!shareSkinZip(context, bytes, "zuto-skin-${System.currentTimeMillis()}")) Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show() }
                            .onFailure { Toast.makeText(context, "导出失败：${it.message ?: "请重试"}", Toast.LENGTH_LONG).show() }
                    }, modifier = Modifier.weight(1f)) { Text("导出当前外观") }
                }
            }
            if (imported.isEmpty()) {
                item {
                    Text("还没有皮肤包。可在下面「在线下载」选一套，或点上面「导入皮肤包」选本地 zip。",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(vertical = 12.dp))
                }
            } else {
                item { GallerySectionTitle("我的皮肤包 · ${imported.size}") }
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
            if (imported.isNotEmpty()) item {
                Text("应用前会先验证全部字段与资源，失败会回滚原外观。",
                    style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { GallerySectionTitle("在线下载") }
                    TextButton(onClick = { remoteReload++ }) { Text("刷新列表") }
                }
            }
            val remote = remoteSkins
            if (remote == null) {
                item {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(if (remoteError == null) "正在获取在线皮肤…" else "加载失败：$remoteError",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (remoteError == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f))
                        if (remoteError != null) TextButton(onClick = { remoteReload++ }) { Text("重试") }
                    }
                }
            } else {
                item {
                    Text("点「下载」保存到本地皮肤库，然后在上面的「我的皮肤包」里点应用。",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                items(remote, key = { it.id }) { skin ->
                    val state = downloading[skin.id]
                    val installed = installedVersions[skin.id]
                    val upToDate = installed == skin.version
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerLow).padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(skin.name, style = MaterialTheme.typography.titleMedium,
                                maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text("${skin.author} · v${skin.version} · ${formatSize(skin.size.toLong())}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant)
                            if (skin.description.isNotBlank()) Text(skin.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(
                            enabled = state == null && !upToDate,
                            onClick = {
                                downloading[skin.id] = "下载中 0%"
                                scope.launch {
                                    var lastPercent = -1
                                    val result = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val bytes = SkinDownloads.download(skin) { done, total ->
                                                val percent = if (total <= 0) 0 else (done * 100L / total).toInt()
                                                if (percent != lastPercent) {
                                                    lastPercent = percent
                                                    scope.launch { downloading[skin.id] = "下载中 $percent%" }
                                                }
                                            }
                                            val parsed = SkinPackages.parse(context, bytes).getOrThrow()
                                            require(parsed.manifest.id == skin.id) { "皮肤目录与文件不一致" }
                                            SkinLibrary.save(context, parsed)
                                            parsed
                                        }
                                    }
                                    downloading.remove(skin.id)
                                    result.onSuccess {
                                        reload++
                                        Toast.makeText(context, "已下载：${skin.name}", Toast.LENGTH_SHORT).show()
                                    }.onFailure {
                                        Toast.makeText(context, "下载失败：${it.message ?: "请重试"}，可再点一次重试", Toast.LENGTH_LONG).show()
                                    }
                                }
                            },
                        ) {
                            Text(when {
                                state != null -> state
                                upToDate -> "已下载"
                                installed != null -> "更新"
                                else -> "下载"
                            })
                        }
                    }
                }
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
                if (pending.parsed.manifest.assets.sounds.isNotEmpty()) Text("包含按键音效", style = MaterialTheme.typography.bodySmall,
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
