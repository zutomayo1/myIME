package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyle

/**
 * 设置子页面的统一外壳：顶栏由当前风格决定（[com.kingzcheung.xime.ui.settings.theme.SettingsStyle.PageShell]），
 * 页面只管内容和返回。
 */
@Composable
internal fun SettingsPageShell(
    title: String,
    onBack: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
    content: @Composable (PaddingValues) -> Unit,
) {
    LocalSettingsStyle.current.PageShell(
        title = title,
        onBack = onBack,
        modifier = modifier,
        actions = actions,
        content = content,
    )
}
