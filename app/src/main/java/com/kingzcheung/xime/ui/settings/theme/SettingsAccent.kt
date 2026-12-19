package com.kingzcheung.xime.ui.settings.theme

import androidx.compose.runtime.staticCompositionLocalOf

/**
 * 当前分组使用的图标底板配色。页面按分组提供（见 [SettingsTokens.accentPalette]），
 * 没提供时组件回落到主题的 secondaryContainer。
 */
val LocalSettingsAccent = staticCompositionLocalOf<SettingsAccent?> { null }
