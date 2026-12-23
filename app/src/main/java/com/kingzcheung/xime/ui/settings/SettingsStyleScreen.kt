package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalMinimumInteractiveComponentSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.FrostedGlassPreferences
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyle
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyleController
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kingzcheung.xime.ui.settings.theme.SettingsStyle
import com.kingzcheung.xime.ui.settings.theme.SettingsStyleId
import com.kingzcheung.xime.ui.settings.theme.SettingsStyles
import com.kingzcheung.xime.ui.settings.theme.SettingsSurfaceLevel

/** 设置中心风格选择页：每个风格带一张实时预览，点一下立即切换并记住。 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsStyleContent(onBack: () -> Unit) {
    val dark = FrostedGlassPreferences.isDark(LocalContext.current)
    val current = LocalSettingsStyle.current
    val controller = LocalSettingsStyleController.current
    val tokens = LocalSettingsTokens.current
    SettingsPageShell(title = "设置中心风格", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = tokens.screenPadding)
                .settingsVerticalScroll(),
            verticalArrangement = Arrangement.spacedBy(tokens.sectionSpacing),
        ) {
            SettingsSection(title = "选择风格", searchKey = "设置中心风格", content = {
                SettingsStyles.all().forEachIndexed { index, style ->
                    if (index > 0) SettingsRowDivider()
                    StyleOptionRow(
                        style = style,
                        selected = style.id == current.id,
                        dark = dark,
                        onClick = { controller(style.id) },
                    )
                }
            })
            SettingsNote("只改设置中心的样子，键盘皮肤在「主题与外观」里设置。切换后立即生效。")
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StyleOptionRow(
    style: SettingsStyle,
    selected: Boolean,
    dark: Boolean,
    onClick: () -> Unit,
) {
    val tokens = LocalSettingsTokens.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
            .padding(horizontal = tokens.rowPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // 标题与单选圈同行，说明另起一行占满整宽——放在单选圈左侧会把每行挤窄，尾字孤行。
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                style.id.label,
                style = MaterialTheme.typography.bodyLarge.copy(fontWeight = FontWeight.Medium),
                modifier = Modifier.weight(1f),
            )
            CompositionLocalProvider(LocalMinimumInteractiveComponentSize provides 24.dp) {
                RadioButton(selected = selected, onClick = null)
            }
        }
        Text(
            styleDescription(style.id),
            style = MaterialTheme.typography.bodySmall,
            color = tokens.onSurfaceVariant,
        )
        StylePreview(style = style, dark = dark, modifier = Modifier.fillMaxWidth())
    }
}

private fun styleDescription(id: SettingsStyleId): String = when (id) {
    SettingsStyleId.M3_VIBRANT -> "玻璃面板与亮边、胶囊分组标签，整页带反光与高光"
    SettingsStyleId.M3_CALM -> "更柔的玻璃（强度 0.45）、小圆角无描边，折叠淡出页头与左对齐细线分组标题"
    SettingsStyleId.MIUIX -> "纯白平面卡片、简洁图标、蓝色主色与独立悬浮底栏"
    SettingsStyleId.MATERIAL -> "柔和紫灰卡片、分段圆角、表达性开关与底部导航栏"
    SettingsStyleId.IOS -> "折叠大标题、内嵌白卡与内缩发丝线、绿色开关与全宽 tab bar"
}

/** 用该风格自己的 tokens/Surface 画一张缩小的设置页，重风格（如液态玻璃）也能预览到材质。 */
@Composable
private fun StylePreview(style: SettingsStyle, dark: Boolean, modifier: Modifier = Modifier) {
    val outer = LocalSettingsTokens.current
    val tokens = style.tokens(dark)
    val shape = RoundedCornerShape(14.dp)
    CompositionLocalProvider(
        LocalSettingsTokens provides tokens,
        LocalSettingsStyle provides style,
    ) {
        Box(
            modifier = modifier
                .height(134.dp)
                .clip(shape)
                .background(tokens.pageBackground)
                .border(1.dp, outer.outlineVariant.copy(alpha = 0.6f), shape)
                .padding(10.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    Modifier
                        .padding(start = 2.dp)
                        .width(34.dp)
                        .height(5.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(tokens.outline.copy(alpha = 0.7f))
                )
                style.Surface(level = SettingsSurfaceLevel.Card, modifier = Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(7.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (tokens.iconTile) {
                                Box(
                                    Modifier
                                        .size(22.dp)
                                        .backdropGlass(
                                            fill = tokens.secondaryContainer, dark = tokens.dark,
                                            kind = BackdropGlassKind.Tile, corner = tokens.tileCorner.coerceAtMost(8.dp),
                                        )
                                        .clip(RoundedCornerShape(tokens.tileCorner.coerceAtMost(8.dp)))
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = null,
                                    tint = tokens.plainIconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Box(
                                    Modifier
                                        .width(62.dp)
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp))
                                        .background(tokens.onSurface)
                                )
                                Box(
                                    Modifier
                                        .width(42.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(tokens.onSurfaceVariant.copy(alpha = 0.55f))
                                )
                            }
                            if (tokens.iconTile) {
                                Box(
                                    Modifier
                                        .size(12.dp)
                                        .backdropGlass(fill = tokens.secondaryContainer, dark = tokens.dark, kind = BackdropGlassKind.Tile, corner = 4.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                )
                            } else {
                                Box(
                                    Modifier
                                        .width(22.dp)
                                        .height(13.dp)
                                        .clip(RoundedCornerShape(7.dp))
                                        .background(tokens.switchTint)
                                        .padding(2.dp),
                                    contentAlignment = Alignment.CenterEnd,
                                ) {
                                    Box(
                                        Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(Color.White)
                                    )
                                }
                            }
                        }
                        style.Surface(
                            level = SettingsSurfaceLevel.Field,
                            modifier = Modifier.fillMaxWidth().height(22.dp),
                        ) {}
                    }
                }
                style.Surface(
                    level = SettingsSurfaceLevel.Nav,
                    modifier = Modifier.fillMaxWidth().height(26.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        listOf(true, false, false, false).forEach { active ->
                            Box(
                                Modifier
                                    .width(if (active) 20.dp else 6.dp)
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(
                                        if (active) tokens.primary
                                        else tokens.onSurfaceVariant.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }
            }
        }
    }
}
