package com.kingzcheung.xime.ui.settings

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.RemoteSkin
import com.kingzcheung.xime.settings.SkinDownloads
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 在线皮肤的预览字节：优先用已缓存/已下载的本地预览，没有再从在线目录的预览路径取并落盘。
 * 失败或目录没带预览时返回 null，由界面画占位图；它和皮肤包下载互不影响。
 */
@Composable
internal fun rememberSkinPreviewBytes(
    context: android.content.Context,
    id: String,
    previewPath: String,
    localFallback: ByteArray? = null,
): ByteArray? {
    var bytes by remember(id, previewPath, localFallback) {
        mutableStateOf(SkinDownloads.cachedPreview(context, id, previewPath) ?: localFallback)
    }
    LaunchedEffect(id, previewPath) {
        if (bytes == null && previewPath.isNotBlank()) {
            bytes = withContext(Dispatchers.IO) {
                runCatching { SkinDownloads.fetchPreview(context, id, previewPath) }.getOrNull()
            }
        }
    }
    return bytes
}

@Composable
internal fun rememberRemoteSkinPreview(
    context: android.content.Context,
    skin: RemoteSkin,
    localFallback: ByteArray? = null,
): ByteArray? = rememberSkinPreviewBytes(context, skin.id, skin.preview, localFallback)

/** 把皮肤预览解码成位图；列表卡片用 2 倍降采样省内存，详情页保留 960×600 原图。 */
@Composable
internal fun rememberSkinBitmap(bytes: ByteArray?, sampleSize: Int = 1) = remember(bytes, sampleSize) {
    bytes?.let { data ->
        runCatching {
            val options = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(data, 0, data.size, options)?.asImageBitmap()
        }.getOrNull()
    }
}

/**
 * 在线皮肤网格里的一张卡片：整张卡点进图文详情，右下角胶囊单独负责下载/更新。
 * 宽度按 4 列平板（约 190dp）设计，所以按钮是紧凑胶囊，下载中用「环形进度 + 百分比」避免挤掉元数据。
 */
@Composable
internal fun OnlineSkinCard(
    skin: RemoteSkin,
    installedVersion: String?,
    progress: Int?,
    previewBytes: ByteArray?,
    onClick: () -> Unit,
    onDownload: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(20.dp)
    val colors = MaterialTheme.colorScheme
    Column(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(colors.surfaceContainerLow)
            .border(1.dp, colors.outlineVariant.copy(alpha = 0.32f), shape)
            .clickable(onClick = onClick),
    ) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(16f / 10f)
                .background(colors.surfaceContainerHigh),
        ) {
            val bitmap = rememberSkinBitmap(previewBytes, sampleSize = 2)
            if (bitmap != null) {
                Image(
                    bitmap = bitmap,
                    contentDescription = "${skin.name} 皮肤预览",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        skin.name.trim().take(1).ifBlank { "肤" },
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.primary.copy(alpha = 0.55f),
                    )
                }
            }
        }
        Row(
            Modifier.fillMaxWidth().padding(start = 12.dp, end = 10.dp, top = 9.dp, bottom = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    skin.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${skin.author} · v${skin.version} · ${formatSkinSize(skin.size.toLong())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            SkinCardAction(
                installedVersion = installedVersion,
                targetVersion = skin.version,
                progress = progress,
                onDownload = onDownload,
            )
        }
    }
}

@Composable
private fun SkinCardAction(
    installedVersion: String?,
    targetVersion: String,
    progress: Int?,
    onDownload: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val pill = RoundedCornerShape(50)
    when {
        progress != null -> Row(
            Modifier.height(30.dp).clip(pill).background(colors.primary.copy(alpha = 0.12f))
                .padding(horizontal = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            CircularProgressIndicator(
                progress = { progress.coerceIn(0, 100) / 100f },
                modifier = Modifier.size(12.dp),
                strokeWidth = 1.6.dp,
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.2f),
            )
            Text(
                "$progress%",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.primary,
                maxLines = 1,
            )
        }
        installedVersion == targetVersion -> Row(
            Modifier.height(30.dp).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(14.dp),
                tint = colors.onSurfaceVariant)
            Text(
                "已下载",
                style = MaterialTheme.typography.labelSmall,
                color = colors.onSurfaceVariant,
                maxLines = 1,
            )
        }
        installedVersion != null -> Row(
            Modifier.height(30.dp).clip(pill)
                .border(1.dp, colors.primary.copy(alpha = 0.72f), pill)
                .clickable(onClick = onDownload)
                .padding(start = 5.dp, end = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(Icons.Rounded.KeyboardArrowUp, contentDescription = null, modifier = Modifier.size(15.dp),
                tint = colors.primary)
            Text(
                "更新",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Medium,
                color = colors.primary,
                maxLines = 1,
            )
        }
        else -> Box(
            Modifier.height(30.dp).clip(pill).background(colors.primary)
                .clickable(onClick = onDownload)
                .padding(horizontal = 13.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                "下载",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.onPrimary,
                maxLines = 1,
            )
        }
    }
}

/** 详情页的小节标题：左侧一小段主题色竖线，加粗标题。 */
@Composable
internal fun SkinDetailSectionTitle(title: String, icon: ImageVector? = null, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (icon != null) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.primary)
        } else {
            Box(Modifier.width(3.dp).height(15.dp).clip(RoundedCornerShape(2.dp))
                .background(MaterialTheme.colorScheme.primary))
        }
        Text(
            title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(Modifier.weight(1f))
    }
}
