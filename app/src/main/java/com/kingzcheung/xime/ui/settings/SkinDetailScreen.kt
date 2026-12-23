package com.kingzcheung.xime.ui.settings

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.settings.ParsedSkin
import com.kingzcheung.xime.settings.RemoteSkin
import com.kingzcheung.xime.settings.SkinHighlight
import com.kingzcheung.xime.settings.SkinSwatch

/** 详情页统一数据：在线目录的图文内容，或本地自定义包的 manifest 兜底。 */
private data class SkinDetailModel(
    val id: String,
    val name: String,
    val author: String,
    val version: String,
    val sizeBytes: Long,
    val tagline: String,
    val story: List<String>,
    val keywords: List<String>,
    val highlights: List<SkinHighlight>,
    val palette: List<SkinSwatch>,
    val previewFile: String,
    val localPreview: ByteArray?,
    val isOnline: Boolean,
)

private data class DetailShot(val bitmap: ImageBitmap?, val caption: String)

/**
 * 在线皮肤的图文详情。目录里带 tagline / story / highlights / palette 时按杂志式版式铺开；
 * 老目录只有 description 时自动退化为「大图 + 简介」，不会空白。
 */
@Composable
internal fun SkinDetailScreen(
    skin: RemoteSkin,
    localPreview: ByteArray?,
    installedVersion: String?,
    progress: Int?,
    onBack: () -> Unit,
    onDownload: () -> Unit,
    onOpenLibrary: () -> Unit,
) {
    val model = SkinDetailModel(
        id = skin.id,
        name = skin.name,
        author = skin.author,
        version = skin.version,
        sizeBytes = skin.size.toLong(),
        tagline = skin.tagline.ifBlank { skin.description },
        story = skin.story.ifEmpty { listOfNotNull(skin.description.takeIf { it.isNotBlank() }) },
        keywords = skin.keywords,
        highlights = skin.highlights,
        palette = skin.palette,
        previewFile = skin.preview,
        localPreview = localPreview,
        isOnline = true,
    )
    SkinDetailPage(model, installedVersion, progress, onBack, onDownload, onOpenLibrary)
}

/** 不在在线目录里的本地/旧版导入包：用包内 manifest 与预览图展示详情。 */
@Composable
internal fun LocalSkinDetailContent(parsed: ParsedSkin, onBack: () -> Unit) {
    val m = parsed.manifest
    val features = buildList {
        add("已保存在本地皮肤库")
        if (parsed.legacy) add("旧版迁移")
        if (parsed.fontBytes != null) add("自定义字体")
        if (parsed.keyImageBytes != null) add("键帽底图")
        if (m.assets.sounds.isNotEmpty()) add("按键音效")
    }
    val model = SkinDetailModel(
        id = m.id,
        name = m.name,
        author = m.author.ifBlank { "佚名" },
        version = m.version,
        sizeBytes = parsed.sizeBytes,
        tagline = m.description.ifBlank { "保存在本地的皮肤包，可在「我的皮肤包」里预览并应用。" },
        story = listOf("这是保存在本地皮肤库的皮肤包。返回「我的皮肤包」即可预览并应用；应用前会先验证全部字段与资源，失败会回滚原外观。"),
        keywords = features,
        highlights = emptyList(),
        palette = emptyList(),
        previewFile = "",
        localPreview = parsed.previewPng,
        isOnline = false,
    )
    SkinDetailPage(model, installedVersion = m.version, progress = null, onBack, onDownload = null, onOpenLibrary = null)
}

@Composable
private fun SkinDetailPage(
    model: SkinDetailModel,
    installedVersion: String?,
    progress: Int?,
    onBack: () -> Unit,
    onDownload: (() -> Unit)?,
    onOpenLibrary: (() -> Unit)?,
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val previewBytes = rememberSkinPreviewBytes(context, model.id, model.previewFile, model.localPreview)
    val bitmap = rememberSkinBitmap(previewBytes, sampleSize = 1)
    KeyboardSettingsScaffold("皮肤详情", onBack, preview = false) { modifier ->
        BoxWithConstraints(modifier.fillMaxSize()) {
            if (maxWidth >= 720.dp) {
                Row(
                    Modifier.fillMaxSize().padding(start = 24.dp, end = 24.dp, top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(24.dp),
                ) {
                    Column(
                        Modifier.weight(0.43f).fillMaxHeight()
                            .verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
                    ) {
                        DetailCover(model, bitmap, installedVersion, progress, onDownload, onOpenLibrary)
                    }
                    Column(
                        Modifier.weight(0.57f).fillMaxHeight()
                            .verticalScroll(rememberScrollState()).padding(top = 2.dp, bottom = 32.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        DetailStory(model, bitmap)
                    }
                }
            } else {
                LazyColumn(
                    Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 36.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp),
                ) {
                    item { DetailCover(model, bitmap, installedVersion, progress, onDownload, onOpenLibrary) }
                    item { DetailStory(model, bitmap) }
                }
            }
        }
    }
}

@Composable
private fun DetailCover(
    model: SkinDetailModel,
    bitmap: ImageBitmap?,
    installedVersion: String?,
    progress: Int?,
    onDownload: (() -> Unit)?,
    onOpenLibrary: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val heroShape = RoundedCornerShape(24.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(16f / 10f).clip(heroShape)
            .background(colors.surfaceContainerHigh)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), heroShape),
        contentAlignment = Alignment.Center,
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = "${model.name} 完整预览",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    model.name.trim().take(1).ifBlank { "肤" },
                    style = MaterialTheme.typography.displaySmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.primary.copy(alpha = 0.55f),
                )
                Text("预览图暂时无法加载", style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            }
        }
    }
    Spacer(Modifier.height(10.dp))
    Text(
        model.name,
        style = MaterialTheme.typography.headlineSmall,
        fontWeight = FontWeight.Bold,
        color = colors.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
    )
    if (model.tagline.isNotBlank()) {
        Spacer(Modifier.height(4.dp))
        Text(model.tagline, style = MaterialTheme.typography.bodyMedium, color = colors.primary, lineHeight = 22.sp)
    }
    Spacer(Modifier.height(6.dp))
    Text(
        "${model.author.ifBlank { "佚名" }} · v${model.version} · ${formatSkinSize(model.sizeBytes)}",
        style = MaterialTheme.typography.bodySmall,
        color = colors.onSurfaceVariant,
    )
    Spacer(Modifier.height(12.dp))
    DetailAction(model, installedVersion, progress, onDownload, onOpenLibrary)
    if (model.palette.isNotEmpty()) {
        Spacer(Modifier.height(14.dp))
        DetailPalette(model.palette)
    }
}

@Composable
private fun DetailAction(
    model: SkinDetailModel,
    installedVersion: String?,
    progress: Int?,
    onDownload: (() -> Unit)?,
    onOpenLibrary: (() -> Unit)?,
) {
    val colors = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(50)
    when {
        !model.isOnline -> Row(
            Modifier.fillMaxWidth().height(44.dp).clip(pill).background(colors.surfaceContainerHigh)
                .padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.onSurfaceVariant, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(6.dp))
            Text("保存在本地皮肤库", style = MaterialTheme.typography.labelLarge, color = colors.onSurfaceVariant)
        }
        progress != null -> Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(46.dp).clip(pill).background(colors.primary.copy(alpha = 0.14f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                CircularProgressIndicator(
                    progress = { progress.coerceIn(0, 100) / 100f },
                    modifier = Modifier.size(18.dp),
                    strokeWidth = 2.dp,
                    color = colors.primary,
                    trackColor = colors.primary.copy(alpha = 0.2f),
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "正在下载 $progress%",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
            }
            Spacer(Modifier.height(9.dp))
            LinearProgressIndicator(
                progress = { progress.coerceIn(0, 100) / 100f },
                modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(2.dp)),
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.16f),
            )
            Spacer(Modifier.height(7.dp))
            Text(
                "下载完成后自动校验并保存到皮肤库",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
            )
        }
        installedVersion == model.version -> Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier.fillMaxWidth().height(46.dp).clip(pill).background(colors.primary.copy(alpha = 0.12f)),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Rounded.Check, contentDescription = null, tint = colors.primary, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(
                    "已下载 · v${model.version}",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.primary,
                )
            }
            if (onOpenLibrary != null) {
                Spacer(Modifier.height(6.dp))
                TextButton(onClick = onOpenLibrary, modifier = Modifier.fillMaxWidth()) {
                    Text("去「我的皮肤包」应用  →", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Medium)
                }
            }
        }
        else -> Button(
            onClick = { onDownload?.invoke() },
            enabled = onDownload != null,
            modifier = Modifier.fillMaxWidth().height(46.dp),
            shape = pill,
            colors = ButtonDefaults.buttonColors(containerColor = colors.primary, contentColor = colors.onPrimary),
            contentPadding = PaddingValues(horizontal = 20.dp),
        ) {
            Icon(
                if (installedVersion != null) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.Download,
                contentDescription = null,
                modifier = Modifier.size(19.dp),
            )
            Spacer(Modifier.width(8.dp))
            Text(
                if (installedVersion != null) "更新到 v${model.version}" else "下载皮肤 · ${formatSkinSize(model.sizeBytes)}",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}

@Composable
private fun DetailPalette(palette: List<SkinSwatch>) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth()) {
        SkinDetailSectionTitle("配色灵感")
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            palette.forEach { swatch ->
                val swatchColor = remember(swatch.hex) {
                    runCatching { Color(android.graphics.Color.parseColor(swatch.hex)) }.getOrDefault(Color.Transparent)
                }
                val swatchShape = RoundedCornerShape(10.dp)
                Column(
                    Modifier.weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Box(
                        Modifier.fillMaxWidth().height(32.dp).clip(swatchShape).background(swatchColor)
                            .border(1.dp, colors.outlineVariant.copy(alpha = 0.5f), swatchShape),
                    )
                    Text(
                        swatch.name,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, letterSpacing = 0.sp),
                        color = colors.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailStory(model: SkinDetailModel, bitmap: ImageBitmap?) {
    val colors = MaterialTheme.colorScheme
    if (model.story.isNotEmpty()) {
        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
            model.story.forEachIndexed { index, paragraph ->
                Text(
                    paragraph,
                    style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 23.sp),
                    color = if (index == 0) colors.onSurface else colors.onSurface.copy(alpha = 0.86f),
                )
            }
        }
    }
    if (model.keywords.isNotEmpty()) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val chipShape = RoundedCornerShape(50)
            model.keywords.forEach { keyword ->
                Box(
                    Modifier.clip(chipShape).background(colors.primary.copy(alpha = 0.10f))
                        .border(1.dp, colors.primary.copy(alpha = 0.24f), chipShape)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                ) {
                    Text(keyword, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium, color = colors.primary)
                }
            }
        }
    }
    if (model.highlights.isNotEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            SkinDetailSectionTitle("设计看点")
            Spacer(Modifier.height(12.dp))
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                model.highlights.forEachIndexed { index, highlight ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier.size(24.dp).clip(RoundedCornerShape(50)).background(colors.primary.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                (index + 1).toString().padStart(2, '0'),
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = colors.primary,
                            )
                        }
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            if (highlight.title.isNotBlank()) {
                                Text(highlight.title, style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold, color = colors.onSurface)
                            }
                            if (highlight.note.isNotBlank()) {
                                Text(highlight.note, style = MaterialTheme.typography.bodySmall.copy(lineHeight = 19.sp),
                                    color = colors.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
    }
    val shots = rememberDetailShots(bitmap)
    if (shots.isNotEmpty()) {
        Column(Modifier.fillMaxWidth()) {
            SkinDetailSectionTitle("细节特写")
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                shots.forEach { shot ->
                    DetailShotTile(shot, Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 从包内 960×600 的完整预览里裁两张真实局部：左中部的主键区、右下部的功能键区。
 * 不额外下载第二套大图，也不会伪造皮肤里没有的图案；预览为空时整节不画。
 */
@Composable
private fun rememberDetailShots(bitmap: ImageBitmap?): List<DetailShot> = remember(bitmap) {
    if (bitmap == null) return@remember emptyList<DetailShot>()
    val source = try { bitmap.asAndroidBitmap() } catch (e: Throwable) { null } ?: return@remember emptyList<DetailShot>()
    val w = source.width
    val h = source.height
    if (w <= 0 || h <= 0) return@remember emptyList<DetailShot>()
    fun crop(x0: Float, y0: Float, x1: Float, y1: Float): ImageBitmap? {
        return try {
            val left = (w * x0).toInt().coerceIn(0, w - 1)
            val top = (h * y0).toInt().coerceIn(0, h - 1)
            val right = (w * x1).toInt().coerceIn(left + 1, w)
            val bottom = (h * y1).toInt().coerceIn(top + 1, h)
            val cropped = Bitmap.createBitmap(source, left, top, right - left, bottom - top)
            cropped.asImageBitmap()
        } catch (e: Throwable) {
            null
        }
    }
    listOfNotNull(
        crop(0.10f, 0.30f, 0.645f, 0.95f)?.let { DetailShot(it, "主键区 · 材质与纹样") },
        crop(0.54f, 0.45f, 0.98f, 0.975f)?.let { DetailShot(it, "功能键 · 点睛配色") },
    )
}

@Composable
private fun DetailShotTile(shot: DetailShot, modifier: Modifier = Modifier) {
    val colors = MaterialTheme.colorScheme
    val shotShape = RoundedCornerShape(16.dp)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(shotShape)
                .background(colors.surfaceContainerHigh)
                .border(1.dp, colors.outlineVariant.copy(alpha = 0.35f), shotShape),
        ) {
            if (shot.bitmap != null) {
                Image(
                    bitmap = shot.bitmap,
                    contentDescription = shot.caption,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Text(shot.caption, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}
