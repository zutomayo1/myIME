package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.KeyFontStyle
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.theme.KeyboardSkins
import androidx.compose.ui.platform.LocalContext

/** 键帽主字字体：默认 / 等宽 / 衬线 / 手写。只改键帽主字，候选项和角标小字不变。 */
@Composable
internal fun KeyFontPicker() {
    val context = LocalContext.current
    val current = KeyboardSkins.current.keyFont
    SettingsSection(title = "键帽字体") {
        Column(Modifier.settingsSearchAnchor("键帽字体").fillMaxWidth().padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SettingsSegmented(KeyFontStyle.entries, current, { it.title }, "key-font-style") { style ->
                SettingsPreferences.setKeyFontStyle(context, style)
            }
        }
    }
}
