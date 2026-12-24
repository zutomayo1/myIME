package com.kingzcheung.xime.ui.settings

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kingzcheung.xime.ui.settings.theme.M3VibrantStyle

/** Debug-only hosted acceptance screen for the production DropdownMenu wrapper; not packaged in release. */
class FlGlassDebugMenuActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                CompositionLocalProvider(LocalSettingsTokens provides M3VibrantStyle().tokens(true)) {
                    var expanded by remember { mutableStateOf(false) }
                    var picked by remember { mutableStateOf("未选择") }
                    var dialog by remember { mutableStateOf(false) }
                    Box(Modifier.fillMaxSize().background(Color(0xFF0D111A)), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Button(onClick = { expanded = true }, modifier = Modifier.testTag("open-glass-menu")) {
                                Text("打开玻璃菜单")
                            }
                            Text(picked, color = Color.White, modifier = Modifier.padding(16.dp))
                            Button(onClick = { dialog = true }, modifier = Modifier.testTag("open-glass-dialog")) {
                                Text("打开玻璃警示框")
                            }
                            // 锚点必须与 DropdownMenu 同在一个 Box 中，走正式设置包内的包装。
                            androidx.compose.foundation.layout.Box {
                                Button(onClick = { expanded = true }) { Text("锚点") }
                                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                    DropdownMenuItem(text = { Text("调整位置") }, onClick = {
                                        picked = "已选择：调整位置"; expanded = false
                                    })
                                    DropdownMenuItem(text = { Text("换一张") }, onClick = {
                                        picked = "已选择：换一张"; expanded = false
                                    })
                                }
                            }
                        }
                    }
                    if (dialog) {
                        AlertDialog(
                            onDismissRequest = { dialog = false },
                            confirmButton = { Button(onClick = { dialog = false }) { Text("知道了") } },
                            title = { Text("玻璃警示框") },
                            text = { Text("这是真实轮廓过渡的验收对话框。") },
                        )
                    }
                }
            }
        }
    }
}
