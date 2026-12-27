package com.kingzcheung.xime.ui.settings

import android.graphics.BitmapFactory
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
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

private const val TAB_ONLINE = 0
private const val TAB_LOCAL = 1

/**
 * 皮肤包页：
 * - 「在线下载」是默认页签：缩略图卡片网格，一屏浏览多套；点卡片进图文详情，胶囊按钮原地下载/更新；
 * - 「我的皮肤包」页签：沿用本地库卡片，负责应用、导出分享、删除和导入本地 zip。
 * 两个页签共用同一份下载进度与已安装版本，详情页里下载完成后返回、切页签状态都会即时同步。
 */
@Composable
internal fun SkinGalleryContent(onBack: () -> Unit, onThemeChanged: () -> Unit = {}) {
    val context = LocalContext.current
    var reload by remember { mutableIntStateOf(0) }
    var pending by remember { mutableStateOf<PendingSkin?>(null) }
    var disableSkin by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<File?>(null) }
    val scope = rememberCoroutineScope()

    var tab by rememberSaveable { mutableIntStateOf(TAB_ONLINE) }
    var detailRemoteId by rememberSaveable { mutableStateOf<String?>(null) }
    var detailLocalId by rememberSaveable { mutableStateOf<String?>(null) }
    val onlineGridState = rememberLazyGridState()
    val localListState = rememberLazyListState()

    var remoteSkins by remember { mutableStateOf<List<RemoteSkin>?>(null) }
    var remoteError by remember { mutableStateOf<String?>(null) }
    var remoteRefreshing by remember { mutableStateOf(false) }
    var remoteReload by remember { mutableIntStateOf(0) }
    val downloading = remember { mutableStateMapOf<String, Int>() }
    LaunchedEffect(remoteReload) {
        remoteError = null
        remoteRefreshing = true
        val force = remoteReload > 0
        val result = withContext(Dispatchers.IO) { runCatching { SkinDownloads.fetchCatalog(context, force) } }
        result.onSuccess { remoteSkins = it }
            .onFailure { if (remoteSkins == null) remoteError = it.message ?: "网络错误" }
        remoteRefreshing = false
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
    val localPreviews = remember(imported) { imported.associate { it.second.manifest.id to it.second.previewPng } }

    /** 卡片与详情页共用的一次下载：分块、校验、落库后 reload，所有显示已下载/更新的地方同步刷新。 */
    fun startDownload(skin: RemoteSkin) {
        if (downloading.containsKey(skin.id)) return
        downloading[skin.id] = 0
        scope.launch {
            var lastPercent = -1
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val bytes = SkinDownloads.download(skin) { done, total ->
                        val percent = if (total <= 0) 0 else (done * 100L / total).toInt().coerceIn(0, 100)
                        if (percent != lastPercent) {
                            lastPercent = percent
                            scope.launch {
                                // 下载已经结束/被清理后，迟到的进度回调不能把状态又写回来。
                                if (downloading.containsKey(skin.id)) downloading[skin.id] = percent
                            }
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
    }

    val selectedRemote = detailRemoteId?.let { id -> remoteSkins?.firstOrNull { it.id == id } }
        ?: detailLocalId?.let { id -> remoteSkins?.firstOrNull { it.id == id } }
    val selectedLocalOnly = detailLocalId?.let { id -> imported.firstOrNull { it.second.manifest.id == id } }
    val selectedLocalPreview = selectedRemote?.let { localPreviews[it.id] }

    if (selectedRemote != null) {
        SkinDetailScreen(
            skin = selectedRemote,
            localPreview = selectedLocalPreview,
            installedVersion = installedVersions[selectedRemote.id],
            progress = downloading[selectedRemote.id],
            onBack = { detailRemoteId = null; detailLocalId = null },
            onDownload = { startDownload(selectedRemote) },
            onOpenLibrary = {
                detailRemoteId = null
                detailLocalId = null
                tab = TAB_LOCAL
            },
        )
    } else if (selectedLocalOnly != null) {
        // 目录里没有的自定义/旧版导入包：用本地 manifest 和预览图给出一个简洁的详情。
        LocalSkinDetailContent(
            parsed = selectedLocalOnly.second,
            onBack = { detailLocalId = null; detailRemoteId = null },
        )
    } else {
        KeyboardSettingsScaffold("皮肤包", onBack, preview = false) { modifier ->
            BoxWithConstraints(modifier.fillMaxSize()) {
                val columns = when {
                    maxWidth >= 680.dp -> 4
                    maxWidth >= 500.dp -> 3
                    else -> 2
                }
                Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
                    Spacer(Modifier.height(2.dp))
                    SkinGalleryTabs(
                        selected = tab,
                        onlineCount = remoteSkins?.size?.toString() ?: "…",
                        localCount = imported.size,
                        onSelect = { tab = it },
                    )
                    Spacer(Modifier.height(6.dp))
                    when (tab) {
                        TAB_ONLINE -> OnlineSkinsTab(
                            modifier = Modifier.weight(1f),
                            columns = columns,
                            remote = remoteSkins,
                            error = remoteError,
                            refreshing = remoteRefreshing,
                            installedVersions = installedVersions,
                            downloading = downloading,
                            localPreviews = localPreviews,
                            gridState = onlineGridState,
                            onRefresh = { remoteReload++ },
                            onRetry = { remoteReload++ },
                            onOpen = { detailRemoteId = it.id; detailLocalId = null },
                            onDownload = { startDownload(it) },
                        )
                        else -> LocalSkinsTab(
                            modifier = Modifier.weight(1f),
                            imported = imported,
                            listState = localListState,
                            onDisableSkin = { disableSkin = true },
                            onImport = { launcher.launch(arrayOf("application/zip", "application/octet-stream")) },
                            onExportCurrent = {
                                runCatching { SkinPackages.currentPackage(context) }
                                    .onSuccess { bytes ->
                                        if (!shareSkinZip(context, bytes, "zuto-skin-${System.currentTimeMillis()}")) {
                                            Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                    .onFailure {
                                        Toast.makeText(context, "导出失败：${it.message ?: "请重试"}", Toast.LENGTH_LONG).show()
                                    }
                            },
                            onOpen = { parsed ->
                                val id = parsed.manifest.id
                                if (remoteSkins?.any { it.id == id } == true) {
                                    detailRemoteId = id
                                    detailLocalId = null
                                } else {
                                    detailLocalId = id
                                    detailRemoteId = null
                                }
                            },
                            onApply = { pending = PendingSkin(it) },
                            onShare = { file, parsed ->
                                runCatching { shareSkinZip(context, file.readBytes(), parsed.manifest.name + "-v" + parsed.manifest.version) }
                                    .onSuccess { ok -> if (!ok) Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show() }
                                    .onFailure { Toast.makeText(context, "分享失败：${it.message}", Toast.LENGTH_SHORT).show() }
                            },
                            onDelete = { deleteTarget = it },
                        )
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
    if (disableSkin) {
        AlertDialog(
            onDismissRequest = { disableSkin = false },
            title = { Text("停用皮肤包？") },
            text = { Text("会恢复默认键帽外观：配色主题、自定义颜色、材质与形状、外观层、字体、逐键贴纸/配色/覆盖、按键音效都会清回初始，并删掉皮肤包带来的键帽图片。其它设置和图片文件不动。") },
            confirmButton = {
                TextButton(onClick = {
                    disableSkin = false
                    resetAppearanceDefaults(context)
                    reload++
                    onThemeChanged()
                    Toast.makeText(context, "已停用皮肤包，恢复默认外观", Toast.LENGTH_SHORT).show()
                }) { Text("停用并恢复默认") }
            },
            dismissButton = { TextButton(onClick = { disableSkin = false }) { Text("取消") } },
        )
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
private fun SkinGalleryTabs(selected: Int, onlineCount: String, localCount: Int, onSelect: (Int) -> Unit) {
    val shape = RoundedCornerShape(50)
    val colors = MaterialTheme.colorScheme
    Row(
        Modifier.clip(shape).background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.24f), shape)
            .padding(4.dp).selectableGroup(),
    ) {
        SkinTabPill("在线下载 · $onlineCount", selected == TAB_ONLINE, Modifier) { onSelect(TAB_ONLINE) }
        SkinTabPill("我的皮肤包 · $localCount", selected == TAB_LOCAL, Modifier) { onSelect(TAB_LOCAL) }
    }
}

@Composable
private fun SkinTabPill(label: String, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Box(
        modifier.clip(RoundedCornerShape(50))
            .background(if (selected) colors.primary else Color.Transparent)
            .selectable(selected = selected, onClick = onClick, role = Role.Tab)
            .padding(horizontal = 18.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onPrimary else colors.onSurfaceVariant,
            maxLines = 1,
        )
    }
}

@Composable
private fun OnlineSkinsTab(
    modifier: Modifier,
    columns: Int,
    remote: List<RemoteSkin>?,
    error: String?,
    refreshing: Boolean,
    installedVersions: Map<String, String>,
    downloading: Map<String, Int>,
    localPreviews: Map<String, ByteArray>,
    gridState: LazyGridState,
    onRefresh: () -> Unit,
    onRetry: () -> Unit,
    onOpen: (RemoteSkin) -> Unit,
    onDownload: (RemoteSkin) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(modifier) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 40.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                if (remote != null) "共 ${remote.size} 套 · 下载后到「我的皮肤包」里应用" else "在线皮肤库",
                style = MaterialTheme.typography.bodySmall,
                color = colors.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onRefresh,
                enabled = !refreshing,
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                modifier = Modifier.heightIn(min = 36.dp),
            ) {
                if (refreshing) {
                    CircularProgressIndicator(Modifier.size(15.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(4.dp))
                Text(if (refreshing) "刷新中" else "刷新", style = MaterialTheme.typography.labelMedium)
            }
        }
        when {
            remote == null && error == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.padding(bottom = 48.dp)) {
                    CircularProgressIndicator(Modifier.size(32.dp), strokeWidth = 3.dp)
                    Text("正在获取在线皮肤…", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                }
            }
            remote == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 56.dp),
                ) {
                    Box(
                        Modifier.size(48.dp).clip(RoundedCornerShape(50)).background(colors.errorContainer),
                        contentAlignment = Alignment.Center,
                    ) { Text("!", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = colors.onErrorContainer) }
                    Spacer(Modifier.height(4.dp))
                    Text("在线皮肤暂时没加载出来", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface)
                    Text(error ?: "网络错误", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant,
                        textAlign = TextAlign.Center)
                    TextButton(onClick = onRetry) { Text("重试") }
                }
            }
            remote.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("在线目录暂时是空的，稍后刷新试试。", style = MaterialTheme.typography.bodySmall,
                    color = colors.onSurfaceVariant, modifier = Modifier.padding(bottom = 48.dp))
            }
            else -> {
                val previewContext = LocalContext.current
                LazyVerticalGrid(
                    columns = GridCells.Fixed(columns),
                    state = gridState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(top = 4.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(count = remote.size, key = { remote[it].id }, contentType = { "online-skin-card" }) { index ->
                        val skin = remote[index]
                        OnlineSkinCard(
                            skin = skin,
                            installedVersion = installedVersions[skin.id],
                            progress = downloading[skin.id],
                            previewBytes = rememberRemoteSkinPreview(previewContext, skin, localPreviews[skin.id]),
                            onClick = { onOpen(skin) },
                            onDownload = { onDownload(skin) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LocalSkinsTab(
    modifier: Modifier,
    imported: List<Pair<File, ParsedSkin>>,
    listState: LazyListState,
    onDisableSkin: () -> Unit,
    onImport: () -> Unit,
    onExportCurrent: () -> Unit,
    onOpen: (ParsedSkin) -> Unit,
    onApply: (ParsedSkin) -> Unit,
    onShare: (File, ParsedSkin) -> Unit,
    onDelete: (File) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        state = listState,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 36.dp),
    ) {
        item {
            Text("已安装的皮肤都在这里：先预览再应用，删除只删本地包，不改当前外观。想换新外观，可以去「在线下载」看看。",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onImport, modifier = Modifier.weight(1f)) { Text("导入皮肤包") }
                OutlinedButton(onClick = onExportCurrent, modifier = Modifier.weight(1f)) { Text("导出当前外观") }
            }
        }
        item {
            Column(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(colors.surfaceContainerLow)
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Column(Modifier.weight(1f)) {
                        Text("不使用皮肤包", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                        Text("停用皮肤包，把键帽外观恢复成默认（配色、材质、字体、贴纸、音效）", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                    }
                    TextButton(onClick = onDisableSkin) { Text("停用") }
                }
            }
        }
        if (imported.isEmpty()) {
            item {
                Column(
                    Modifier.fillMaxWidth().padding(vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Text("还没有皮肤包", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                        color = colors.onSurface)
                    Text("去「在线下载」挑一套喜欢的，或点上面「导入皮肤包」选本地 zip。",
                        style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant, textAlign = TextAlign.Center)
                }
            }
        } else {
            item { GallerySectionTitle("已安装 · ${imported.size} 套") }
        }
        items(imported.size) { index ->
            val (file, parsed) = imported[index]
            val m = parsed.manifest
            SkinCard(name = m.name,
                subtitle = listOf(m.author.ifBlank { "佚名" }, "v${m.version}", formatSkinSize(parsed.sizeBytes)).joinToString(" · "),
                previewPng = parsed.previewPng, badges = if (parsed.legacy) "旧版已迁移" else "",
                onClick = { onOpen(parsed) },
                actions = {
                    TextButton(onClick = { onApply(parsed) }) { Text("应用") }
                    TextButton(onClick = { onShare(file, parsed) }) { Text("导出 / 分享") }
                    TextButton(onClick = { onDelete(file) }) { Text("删除") }
                })
        }
        if (imported.isNotEmpty()) item {
            Text("应用前会先验证全部字段与资源，失败会回滚原外观。",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
private fun GallerySectionTitle(title: String) {
    Text(title, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 2.dp))
}

@Composable
private fun SkinCard(
    name: String,
    subtitle: String,
    previewPng: ByteArray?,
    badges: String,
    actions: @Composable () -> Unit,
    onClick: (() -> Unit)? = null,
) {
    val shape = RoundedCornerShape(18.dp)
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().clip(shape)
        .background(colors.surfaceContainerLow)
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SkinPreviewImage(previewPng)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(name, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (badges.isNotBlank()) Text(badges, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            if (onClick != null) Icon(Icons.Rounded.ChevronRight, contentDescription = "查看详情",
                modifier = Modifier.size(18.dp), tint = colors.onSurfaceVariant)
        }
        Text(subtitle, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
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
                Text("版本：v${m.version}    大小：${formatSkinSize(pending.parsed.sizeBytes)}", style = MaterialTheme.typography.bodyMedium)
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

internal fun formatSkinSize(bytes: Long): String = when {
    bytes <= 0 -> "内置"
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> String.format(Locale.ROOT, "%.1f MB", bytes / 1024.0 / 1024.0)
}
