package com.kingzcheung.xime.ui.settings

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.rime.RimeConfigHelper
import com.kingzcheung.xime.settings.RimeEnhancement
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * 「导入的词库」顶部的一张卡片：可选增强词库（扩展 + 腾讯词向量）。
 * 状态三选一：已启用 / 文件在但没启用 / 没下载。下载后写回 import 并触发重新部署。
 */
@Composable
internal fun RimeEnhancementCard() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tick by remember { mutableIntStateOf(0) }
    val active = remember(tick) { RimeEnhancement.isActive(context) }
    val hasFiles = remember(tick) { RimeEnhancement.hasFiles(context) }
    var progress by remember { mutableStateOf<Int?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var redeploying by remember { mutableStateOf(false) }

    fun redeployAndDone(message: String) {
        scope.launch {
            redeploying = true
            val ok = withContext(Dispatchers.IO) { runCatching { RimeConfigHelper.redeploy(context) }.getOrDefault(false) }
            redeploying = false
            tick++
            val text = if (ok) message else "$message（重新打开键盘后生效）"
            Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
        }
    }

    OutlinedCard(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("增强词库 · 扩展 + 腾讯词向量", style = MaterialTheme.typography.titleSmall)
            Text(
                when {
                    active -> "已启用。扩展词库和腾讯词向量已参与候选，候选更全，首次部署会稍慢。"
                    hasFiles -> "词库文件已在设备上，但还没启用。启用后中文候选更全。"
                    else -> "扩展词库 + 腾讯词向量，约 8.3 MB。下载装好后中文候选更全；基础词库已内置，不装也能正常打字。"
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            error?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
            val downloading = progress != null
            val label = when {
                redeploying -> "正在重新部署…"
                downloading -> "下载中 ${progress}%"
                active -> "关闭增强词库"
                hasFiles -> "启用增强词库"
                else -> "下载并启用"
            }
            Button(
                enabled = !downloading && !redeploying,
                onClick = {
                    error = null
                    if (active) {
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { RimeEnhancement.setEnabled(context, false) } }
                            result.onSuccess { redeployAndDone("已关闭增强词库") }
                                .onFailure { error = "关闭失败：${it.message ?: "请重试"}"; tick++ }
                        }
                    } else if (hasFiles) {
                        scope.launch {
                            val result = withContext(Dispatchers.IO) { runCatching { RimeEnhancement.setEnabled(context, true) } }
                            result.onSuccess { redeployAndDone("已启用增强词库") }
                                .onFailure { error = "启用失败：${it.message ?: "请重试"}"; tick++ }
                        }
                    } else {
                        progress = 0
                        scope.launch {
                            var lastPercent = -1
                            val result = withContext(Dispatchers.IO) {
                                runCatching {
                                    val bytes = RimeEnhancement.download { done, total ->
                                        val percent = if (total <= 0) 0 else (done * 100L / total).toInt()
                                        if (percent != lastPercent) {
                                            lastPercent = percent
                                            progress = percent
                                        }
                                    }
                                    RimeEnhancement.extract(context, bytes)
                                    RimeEnhancement.setEnabled(context, true)
                                }
                            }
                            progress = null
                            result.onSuccess { redeployAndDone("增强词库已下载并启用") }
                                .onFailure { error = "下载失败：${it.message ?: "请重试"}，可再点一次重试"; tick++ }
                        }
                    }
                },
            ) { Text(label) }
        }
    }
}
