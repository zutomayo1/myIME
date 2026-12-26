package com.kingzcheung.xime.ui.settings

import com.kingzcheung.xime.ui.theme.LocalSelectedCandidateWeight
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.SwitchColors
import androidx.compose.material3.SwitchDefaults
import com.kingzcheung.xime.ui.i18n.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.ui.keyboard.preeditTabOutline
import androidx.compose.ui.unit.sp
import androidx.compose.ui.tooling.preview.Preview
import com.kingzcheung.xime.settings.SchemaInfo
import com.kingzcheung.xime.settings.BackgroundConfig
import com.kingzcheung.xime.ui.theme.XimeTheme
import com.kingzcheung.xime.settings.KeysConfigHelper
import com.kingzcheung.xime.settings.KeyboardColorsConfig
import com.kingzcheung.xime.ui.theme.KeyboardColorScheme
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.ui.theme.keyboardBackground
import com.kingzcheung.xime.ui.theme.visualMaterial
import com.kingzcheung.xime.ui.theme.VisualStyles
import com.kingzcheung.xime.ui.keyboard.legibleForTheme
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsAccent
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsStyle
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.kingzcheung.xime.ui.settings.theme.SettingsSurfaceLevel

@Composable
fun SettingsSection(
    title: String,
    /** 设置搜索跳转用的定位名；标题随界面语言翻译时传中文原名，搜索仍能找到这里。 */
    searchKey: String = title,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalSettingsStyle.current
    Column {
        style.SectionHeader(title)
        style.GroupSurface(
            modifier = Modifier.fillMaxWidth().then(
                if (LocalSettingsSearchAnchors.current) Modifier.settingsSearchAnchor(searchKey) else Modifier
            ),
        ) {
            content()
        }
    }
}

/**
 * 列表页（词库、布局管理、已安装的方案）的一行：和 [SettingsSection] 同一种底色和圆角。每行单独放进 LazyColumn，
 * 组里第一行圆上边、最后一行圆下边，中间用和首页一样的细分隔线，几行连起来就是一张卡片，长列表也不用一次排完。
 */
@Composable
internal fun SettingsGroupRow(index: Int, count: Int, modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val tokens = LocalSettingsTokens.current
    val radius = tokens.cardCorner
    val top = if (index == 0) radius else 0.dp
    val bottom = if (index >= count - 1) radius else 0.dp
    val shape = RoundedCornerShape(topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom)
    Column(
        modifier.fillMaxWidth().then(
            if (tokens.glassSurfaces) {
                Modifier
                    .backdropGlass(
                        fill = tokens.card, dark = tokens.dark, kind = BackdropGlassKind.Row,
                        topStart = top, topEnd = top, bottomStart = bottom, bottomEnd = bottom,
                        topEdge = index == 0, bottomEdge = index >= count - 1,
                    )
                    .clip(shape)
            } else {
                Modifier.clip(shape).background(tokens.card)
            }
        )
    ) {
        if (index > 0) SettingsRowDivider()
        content()
    }
}

/** 卡片里两行之间的分隔线：实现交给当前风格的 [SettingsStyle.Divider] 插槽。 */
@Composable
internal fun SettingsRowDivider(modifier: Modifier = Modifier) {
    LocalSettingsStyle.current.Divider(modifier)
}

/**
 * 卡片上方的组名。[SettingsSection] 和各页自己排的组名都走这里，所有设置页的组名同一个样子。
 * 组名比卡片里的项大一号、加粗，左边一条主题色短竖条，上方多留一点空：滑得快时也一眼分得出哪是组、哪是项
 * （以前组名是 14sp 主题色小字，比项的标题还小，快速滑动认不出来）。
 */
@Composable
internal fun SettingsGroupTitle(title: String, modifier: Modifier = Modifier) {
    LocalSettingsStyle.current.SectionHeader(title, modifier)
}

/** 卡片下面的一句说明：小字、次要色。提醒色只留给真正的警告。[jumps] 里列出的「」指路点一下跳到那一项（见 [settingsJumpText]）。 */
@Composable
internal fun SettingsNote(text: String, modifier: Modifier = Modifier, jumps: List<String> = emptyList()) {
    Text(settingsJumpText(text, jumps, MaterialTheme.colorScheme.primary), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp))
}

/** 卡片里的一行：标题、灰色第二行，右边放这一行的开关或按钮。和 [SettingsItem] 同样的字号字重，只是不带图标。 */
@Composable
internal fun SettingsListRow(title: String, detail: String, modifier: Modifier = Modifier,
                             /** 灰字要提醒时换的颜色（如词库超出正常的代价）；不填是平常的灰字。 */
                             detailColor: Color = Color.Unspecified,
                             trailing: @Composable () -> Unit = {}) {
    val tokens = LocalSettingsTokens.current
    Row(modifier.fillMaxWidth().heightIn(min = tokens.rowMinHeight).padding(start = 16.dp, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(vertical = 10.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge.copy(fontSize = tokens.rowTitleSize.sp), fontWeight = tokens.rowTitleWeight)
            if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall.copy(fontSize = tokens.rowSubtitleSize.sp, fontWeight = tokens.rowSubtitleWeight),
                color = detailColor.takeOrElse { tokens.onSurfaceVariant })
        }
        trailing()
    }
}

@Composable
fun SettingsItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    showArrow: Boolean = false,
    /** 右侧状态小字，如「已设置」「未连接」或当前主题名；[statusTone] 决定颜色。 */
    status: String? = null,
    statusTone: SettingsStatusTone = SettingsStatusTone.NEUTRAL,
    /** 搜索定位和测试标签用的名字，见 [SettingsSection]。 */
    searchKey: String = title,
) {
    val tokens = LocalSettingsTokens.current
    val accent = LocalSettingsAccent.current
    // 行与图标砖共用同一个交互源：按下整行时两者一起响应，静态装饰不订阅。
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .then(if (LocalSettingsSearchAnchors.current) Modifier.settingsSearchAnchor(searchKey) else Modifier)
            .fillMaxWidth()
            .heightIn(min = tokens.rowMinHeight)
            .flGlassPressFeedback(
                enabled = tokens.glassSurfaces,
                interactionSource = pressSource,
                style = FlGlassPressStyle.Row,
            )
            .clickable(
                interactionSource = pressSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = tokens.rowPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tokens.iconTile) {
            Box(
                modifier = Modifier
                    .size(tokens.iconTileSize)
                    .flGlassPressFeedback(
                        enabled = tokens.glassSurfaces,
                        interactionSource = pressSource,
                        style = FlGlassPressStyle.Tile,
                        corner = tokens.tileCorner,
                    )
                    .then(
                        if (tokens.glassSurfaces) {
                            Modifier
                                .flClashRegularRim(corner = tokens.tileCorner, dark = tokens.dark)
                                .backdropGlass(fill = accent?.container ?: tokens.secondaryContainer, dark = tokens.dark, kind = BackdropGlassKind.Tile, corner = tokens.tileCorner)
                        } else {
                            Modifier.background(accent?.container ?: tokens.secondaryContainer)
                        }
                    )
                    .clip(RoundedCornerShape(tokens.tileCorner)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent?.content ?: tokens.onSecondaryContainer,
                    modifier = Modifier.size(tokens.iconSize)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.plainIconTint,
                modifier = Modifier.size(tokens.iconSize)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = tokens.rowTitleSize.sp, fontWeight = tokens.rowTitleWeight),
                color = tokens.onSurface
            )
            // 一行一值：已经有右侧状态值时不再铺第二行说明，标题和值并排更干净。
            // 不用 LineBreak.Heading：它按字数均分两行，会把「麦克风」「文件」从词中间劈开；
            // 说明文案靠精简控制在一行，实在要折就交给默认断行（优先在逗号、顿号处断）。
            if (subtitle.isNotEmpty() && !(tokens.trailingValueRows && status != null)) Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = tokens.rowSubtitleSize.sp, fontWeight = tokens.rowSubtitleWeight,
                ),
                color = tokens.onSurfaceVariant
            )
        }
        if (status != null) {
            Spacer(Modifier.width(12.dp))
            Text(status, style = MaterialTheme.typography.labelMedium.copy(fontSize = tokens.valueSize.sp, fontWeight = tokens.valueWeight), color = statusTone.color(),
                maxLines = 1, modifier = Modifier.testTag("settings-status:$searchKey"))
        }
        if (showArrow) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
    }
}

enum class SettingsStatusTone { OK, WARNING, NEUTRAL }

/** 绿色和提醒色按页面底色深浅取不同明度，浅色、深色与半透明玻璃底上都看得清。 */
@Composable
internal fun SettingsStatusTone.color(): Color {
    val dark = MaterialTheme.colorScheme.surface.luminance() < .5f
    return when (this) {
        SettingsStatusTone.OK -> if (dark) Color(0xFF81C995) else Color(0xFF1E8E3E)
        SettingsStatusTone.WARNING -> MaterialTheme.colorScheme.error
        SettingsStatusTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
    }
}

@Composable
fun SettingsToggleItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    onClick: (() -> Unit)? = null,
    showArrow: Boolean = false,
    /** 被别的设置锁住时的原因（如「已被『按键角标的符号和数字：长按输入』锁定」）：开关置灰不可点，并在说明下显示这句。 */
    lockMessage: String? = null,
    /** 搜索定位用的名字，见 [SettingsSection]。 */
    searchKey: String = title,
    /** 说明里可点的「」指路，见 [settingsJumpText]。 */
    subtitleJumps: List<String> = emptyList(),
    /** 耗性能的开关：说明下面多一行实测代价（没测过不显示），见 [PerformanceCostNote]。 */
    costItem: com.kingzcheung.xime.settings.PerformanceCosts.Item? = null,
    /** [costItem] 下面再加的代价行（如同一组模糊音在九键上的代价）。 */
    extraCost: (@Composable () -> Unit)? = null,
    /** 暂时拨不了（如正在加载模型）：和 [lockMessage] 一样置灰不可点，但不加红字说明。 */
    enabled: Boolean = true,
) {
    val tokens = LocalSettingsTokens.current
    val accent = LocalSettingsAccent.current
    val locked = lockMessage != null || !enabled
    val pressSource = remember { MutableInteractionSource() }
    Row(
        modifier = Modifier
            .then(if (LocalSettingsSearchAnchors.current) Modifier.settingsSearchAnchor(searchKey) else Modifier)
            .fillMaxWidth()
            .heightIn(min = tokens.rowMinHeight)
            .flGlassPressFeedback(
                enabled = !locked && tokens.glassSurfaces,
                interactionSource = pressSource,
                style = FlGlassPressStyle.Row,
            )
            .then(
                if (locked) Modifier
                else if (onClick != null) Modifier.clickable(
                    interactionSource = pressSource,
                    indication = LocalIndication.current,
                    onClick = onClick,
                )
                else Modifier.clickable(
                    interactionSource = pressSource,
                    indication = LocalIndication.current,
                ) { onCheckedChange(!checked) }
            )
            .padding(horizontal = tokens.rowPadding, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (tokens.iconTile) {
            Box(
                modifier = Modifier
                    .size(tokens.iconTileSize)
                    .flGlassPressFeedback(
                        enabled = !locked && tokens.glassSurfaces,
                        interactionSource = pressSource,
                        style = FlGlassPressStyle.Tile,
                        corner = tokens.tileCorner,
                    )
                    .then(
                        if (tokens.glassSurfaces) {
                            Modifier
                                .flClashRegularRim(corner = tokens.tileCorner, dark = tokens.dark)
                                .backdropGlass(fill = accent?.container ?: tokens.secondaryContainer, dark = tokens.dark, kind = BackdropGlassKind.Tile, corner = tokens.tileCorner)
                        } else {
                            Modifier.background(accent?.container ?: tokens.secondaryContainer)
                        }
                    )
                    .clip(RoundedCornerShape(tokens.tileCorner)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent?.content ?: tokens.onSecondaryContainer,
                    modifier = Modifier.size(tokens.iconSize)
                )
            }
        } else {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tokens.plainIconTint,
                modifier = Modifier.size(tokens.iconSize)
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge.copy(fontSize = tokens.rowTitleSize.sp, fontWeight = tokens.rowTitleWeight),
                color = tokens.onSurface
            )
            if (subtitle.isNotEmpty()) Text(
                text = settingsJumpText(subtitle, subtitleJumps, tokens.primary),
                style = MaterialTheme.typography.bodySmall.copy(
                    fontSize = tokens.rowSubtitleSize.sp, fontWeight = tokens.rowSubtitleWeight,
                ),
                color = tokens.onSurfaceVariant
            )
            if (lockMessage != null) SettingsLockNote(lockMessage)
            costItem?.let { PerformanceCostNote(it) }
            extraCost?.invoke()
        }
        Spacer(modifier = Modifier.width(12.dp))
        if (showArrow) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = tokens.onSurfaceVariant.copy(alpha = 0.55f)
            )
        }
        LocalSettingsStyle.current.Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            enabled = !locked,
            colors = settingsSwitchColors(),
        )
    }
}

/** Miuix 风格的简洁开关：蓝色胶囊轨道 + 白色圆形滑块，无可拨动状态时整体淡出。 */
@Composable
internal fun MiuixSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val track by animateColorAsState(
        if (checked) tokens.primary else if (tokens.dark) Color(0xFF3A3A3C) else Color(0xFFE3E3E6),
        label = "miuix-switch-track",
    )
    val thumbOffset by animateDpAsState(
        if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.82f, stiffness = 700f),
        label = "miuix-switch-thumb",
    )
    Box(
        modifier = modifier
            .size(width = 50.dp, height = 30.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .clip(CircleShape)
            .background(track)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(26.dp)
                .shadow(1.5.dp, CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

/** iOS 风格开关：绿色胶囊轨道 + 白色圆形滑块，关闭时浅灰轨道，无可拨动状态时整体淡出。 */
@Composable
internal fun IosSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    val track by animateColorAsState(
        if (checked) tokens.switchTint else if (tokens.dark) Color(0xFF39393D) else Color(0xFFE9E9EA),
        label = "ios-switch-track",
    )
    val thumbOffset by animateDpAsState(
        if (checked) 20.dp else 0.dp,
        animationSpec = spring(dampingRatio = 0.86f, stiffness = 800f),
        label = "ios-switch-thumb",
    )
    Box(
        modifier = modifier
            .size(width = 51.dp, height = 31.dp)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
            .clip(CircleShape)
            .background(track)
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = onCheckedChange)
            .padding(2.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .offset(x = thumbOffset)
                .size(27.dp)
                .shadow(1.5.dp, CircleShape)
                .background(Color.White, CircleShape)
        )
    }
}

/** Material 风格表达性开关：选中为蓝色轨道配白色圆形滑块，滑块内带勾选/关闭图标。 */
@Composable
internal fun MaterialExpressiveSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val tokens = LocalSettingsTokens.current
    androidx.compose.material3.Switch(
        checked = checked,
        onCheckedChange = onCheckedChange,
        enabled = enabled,
        modifier = modifier,
        colors = materialSwitchColors(),
        thumbContent = {
            Icon(
                imageVector = if (checked) Icons.Filled.Check else Icons.Filled.Close,
                contentDescription = null,
                tint = if (checked) tokens.primary else tokens.field,
                modifier = Modifier.size(SwitchDefaults.IconSize),
            )
        },
    )
}

@Composable
private fun materialSwitchColors(): SwitchColors {
    val tokens = LocalSettingsTokens.current
    val scheme = MaterialTheme.colorScheme
    fun faded(color: Color) = color.copy(alpha = 0.55f).compositeOver(scheme.surface)
    return SwitchDefaults.colors(
        checkedThumbColor = tokens.onPrimary,
        checkedTrackColor = tokens.primary,
        checkedBorderColor = Color.Transparent,
        checkedIconColor = tokens.primary,
        uncheckedThumbColor = tokens.outline,
        uncheckedTrackColor = tokens.field,
        uncheckedBorderColor = tokens.outline,
        uncheckedIconColor = tokens.field,
        disabledCheckedThumbColor = faded(tokens.onPrimary),
        disabledCheckedTrackColor = faded(tokens.primary),
        disabledCheckedIconColor = faded(tokens.primary),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = faded(tokens.outline),
        disabledUncheckedTrackColor = faded(tokens.field),
        disabledUncheckedIconColor = faded(tokens.field),
        disabledUncheckedBorderColor = faded(tokens.outline),
    )
}

/**
 * 设置里所有可能不能拨的开关（英文始终开启、被别的设置锁住、条件不满足、正在保存）都用这套颜色：
 * Material 默认「不能拨且开着」是灰底深色滑块，深色主题下看着像关着；「不能拨且关着」的底几乎透明，
 * 深色主题下是一块近黑的槽，和旁边能拨的关着开关不像一类（10-31 走查「右半边也放 G 键」）。
 * 这里两种都照能拨时的样子调淡：开着保留主题色，关着保留灰底、描边和滑块，一眼能分清开关状态，也能看出现在拨不动。
 */
@Composable
internal fun settingsSwitchColors(): SwitchColors {
    val scheme = MaterialTheme.colorScheme
    fun faded(color: Color) = color.copy(alpha = 0.55f).compositeOver(scheme.surface)
    return SwitchDefaults.colors(
        disabledCheckedThumbColor = scheme.onPrimary,
        disabledCheckedTrackColor = faded(scheme.primary),
        disabledCheckedIconColor = faded(scheme.primary),
        disabledCheckedBorderColor = Color.Transparent,
        disabledUncheckedThumbColor = faded(scheme.outline),
        disabledUncheckedTrackColor = faded(scheme.surfaceContainerHighest),
        disabledUncheckedIconColor = faded(scheme.surfaceContainerHighest),
        disabledUncheckedBorderColor = faded(scheme.outline),
    )
}

/** 被锁住的设置下面那一行「已被…锁定」，各页统一样式。「」里写的那项设置点一下跳过去，在那边关掉就解锁。 */
@Composable
fun SettingsLockNote(message: String, modifier: Modifier = Modifier) {
    Text(settingsJumpText(message, null, MaterialTheme.colorScheme.error), style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error, modifier = modifier.padding(top = 2.dp).testTag("settings-lock:$message"))
}

@Composable
fun CodeDisplayCard(
    title: String,
    isSelected: Boolean,
    showCodeInInputBox: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val selectedBg = primary.copy(alpha = 0.15f)

    Column(modifier = modifier) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.dp,
                            color = primary,
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                )
        ) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp,
                onClick = onClick
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(8.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .padding(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(MaterialTheme.colorScheme.surface)
                                .border(
                                    0.5.dp,
                                    MaterialTheme.colorScheme.outlineVariant,
                                    RoundedCornerShape(4.dp)
                                )
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (showCodeInInputBox) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "Zuto shu ru fa",
                                        fontSize = 12.sp,
                                        color = onSurface,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.width(1.dp))
                                    Box(
                                        modifier = Modifier
                                            .width(1.dp)
                                            .height(13.dp)
                                            .background(primary)
                                    )
                                }
                            }
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 4.dp)
                        ) {
                            Column(
                                verticalArrangement = Arrangement.Center,
                                modifier = Modifier.padding(vertical = 0.dp)
                            ) {
                                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                                    Text(
                                        "shu ru fa",
                                        fontSize = 10.sp,
                                        lineHeight = 1.sp,
                                        color = onSurface.copy(alpha = 0.6f)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {

                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(selectedBg)
                                            .padding(horizontal = 4.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = "输入法",
                                            fontSize = 13.sp,
                                            color = primary,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "力学",
                                        fontSize = 13.sp,
                                        color = onSurface,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) primary else onSurface
            )
        }
    }
}

/**
 * 「拼音位置」的图例卡（11-20 他要的「同样需要设置图例」，和上面「编码显示」两张卡同一种样子）：
 * 上面是应用的输入框，下面是键盘顶（候选栏和一排键），拼音画在各自的位置。
 * [style] 取 SettingsPreferences.PREEDIT_STYLE_*（气泡、圆角小签、贴边方块、顶上一行），[align] 取 PREEDIT_ALIGN_*。
 */
@Composable
fun PreeditStyleCard(
    title: String,
    style: String,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    align: String = com.kingzcheung.xime.settings.SettingsPreferences.PREEDIT_ALIGN_LEFT,
    testTag: String = "preedit-style:$style",
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    // 键盘和后面的「应用」底色要明显分开，小签贴在它上面才看得出是键盘长出来的。原来用 outlineVariant，
    // 深色主题下和应用底色几乎一样，三种贴边样式看着全是「拼音平铺在候选上面」（11-21 他：「这三个一样」）。
    // 改成从应用底色往字色推一截：深色时亮一档、浅色时暗一档。
    val app = MaterialTheme.colorScheme.surfaceVariant
    val keyboard = androidx.compose.ui.graphics.lerp(app, onSurface, 0.22f)
    val key = MaterialTheme.colorScheme.surface
    val prefs = com.kingzcheung.xime.settings.SettingsPreferences
    val bubble = style == prefs.PREEDIT_STYLE_BUBBLE
    val strip = style == prefs.PREEDIT_STYLE_STRIP
    val block = style == prefs.PREEDIT_STYLE_BLOCK
    val left = align == prefs.PREEDIT_ALIGN_LEFT
    val right = align == prefs.PREEDIT_ALIGN_RIGHT
    // 贴在键盘上的靠边时，键盘那一角画成直角（实际键盘上那一角的圆角被补平）。
    // 整行是键盘自己多出来的一行（11-23），键盘照旧两角圆、整块加高，不另画一条。
    val keyboardCorner = 6.dp
    val keyboardShape = RoundedCornerShape(
        topStart = if (!strip && !bubble && left) 0.dp else keyboardCorner,
        topEnd = if (!strip && !bubble && right) 0.dp else keyboardCorner)
    Column(modifier = modifier.testTag(testTag)) {
        Box(Modifier.fillMaxWidth().weight(1f)
            .then(if (isSelected) Modifier.border(2.dp, primary, RoundedCornerShape(12.dp)) else Modifier)) {
            Surface(onClick = onClick, modifier = Modifier.fillMaxSize(), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surface,
                shadowElevation = 0.dp) {
                Column(Modifier.fillMaxSize().padding(8.dp).clip(RoundedCornerShape(6.dp))
                    .background(app)) {
                    // 应用的输入框
                    Box(Modifier.padding(5.dp).fillMaxWidth().height(18.dp).clip(RoundedCornerShape(4.dp))
                        .background(MaterialTheme.colorScheme.surface)
                        .border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp)))
                    Spacer(Modifier.weight(1f))
                    // 键盘上方，按实际键盘的比例画（小签 26dp、方块 36dp、候选栏约 40dp）：
                    // 气泡隔开一点、圆角、按键色、带边框；小签贴着键盘、键盘同色、矮、只圆上两角（贴边那角直角）、宽度跟拼音走；
                    // 方块直角、高出小签一截、字大；顶上一行整行宽、和键盘连成一体。
                    val tabShape = when {
                        bubble -> RoundedCornerShape(4.dp)
                        strip -> RoundedCornerShape(topStart = keyboardCorner, topEnd = keyboardCorner)
                        block -> RoundedCornerShape(0.dp)
                        else -> RoundedCornerShape(topStart = if (left) 0.dp else 5.dp, topEnd = if (right) 0.dp else 5.dp)
                    }
                    val tabHeight = when {
                        bubble -> null
                        block -> 18.dp
                        else -> 12.dp
                    }
                    val horizontal = when {
                        strip -> Alignment.Start
                        left -> Alignment.Start
                        right -> Alignment.End
                        else -> Alignment.CenterHorizontally
                    }
                    if (!strip) Box(Modifier.align(horizontal)
                        .padding(start = if (bubble && left) 4.dp else 0.dp, end = if (bubble && right) 4.dp else 0.dp,
                            bottom = if (bubble) 4.dp else 0.dp)
                        .then(if (strip) Modifier.fillMaxWidth() else Modifier)
                        .then(if (tabHeight != null) Modifier.height(tabHeight) else Modifier)
                        .clip(tabShape)
                        .background(if (bubble) key else keyboard)
                        .then(if (bubble) Modifier.border(0.5.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(4.dp))
                            // 和键盘上一样沿上边和两侧描细线（底边接键盘），形状一眼看得出。
                            else Modifier.preeditTabOutline(onSurface.copy(alpha = com.kingzcheung.xime.ui.keyboard.PREEDIT_TAB_OUTLINE_ALPHA),
                                if (strip) keyboardCorner else if (block || left) 0.dp else 5.dp,
                                if (strip) keyboardCorner else if (block || right) 0.dp else 5.dp))
                        .padding(horizontal = if (block) 7.dp else if (strip) 6.dp else 4.dp, vertical = if (bubble) 2.dp else 0.dp),
                        contentAlignment = when {
                            !strip || left -> Alignment.CenterStart
                            right -> Alignment.CenterEnd
                            else -> Alignment.Center
                        }) {
                        Text("shu'ru'fa", fontSize = if (block) 12.sp else if (bubble) 10.sp else 9.sp,
                            lineHeight = if (block) 13.sp else 11.sp, color = onSurface, maxLines = 1)
                    }
                    // 键盘：（整行时多一行拼音）+ 候选栏 + 一排键
                    Column(Modifier.fillMaxWidth().clip(keyboardShape).background(keyboard)
                        .padding(horizontal = 4.dp, vertical = 3.dp)) {
                        if (strip) Box(Modifier.fillMaxWidth().height(12.dp).padding(horizontal = 2.dp),
                            contentAlignment = when {
                                left -> Alignment.CenterStart
                                right -> Alignment.CenterEnd
                                else -> Alignment.Center
                            }) {
                            Text("shu'ru'fa", fontSize = 9.sp, lineHeight = 11.sp, color = onSurface, maxLines = 1)
                        }
                        Row(Modifier.fillMaxWidth().height(18.dp), verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.clip(RoundedCornerShape(4.dp)).background(primary.copy(alpha = 0.15f))
                                .padding(horizontal = 3.dp)) {
                                Text("输入法", fontSize = 11.sp, color = primary, fontWeight = FontWeight.Medium, maxLines = 1)
                            }
                            Spacer(Modifier.width(4.dp))
                            Text("力学", fontSize = 11.sp, color = onSurface, maxLines = 1)
                        }
                        Row(Modifier.fillMaxWidth().padding(top = 2.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            repeat(6) { Box(Modifier.weight(1f).height(12.dp).clip(RoundedCornerShape(2.dp)).background(key)) }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(title, Modifier.fillMaxWidth(), style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
            color = if (isSelected) primary else onSurface, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            maxLines = 1)
    }
}

// ========== Previews ==========

@Composable
fun KeyboardThemeCard(
    theme: KeyboardColorScheme,
    glass: com.kingzcheung.xime.settings.FrostedGlassProfiles,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    title: String? = null,
    previewDark: Boolean? = null,
    previewAspectRatio: Float = 1.75f,
) {
    val kbColors = KeysConfigHelper.getKeyboardColors()
    val selectionColor = MaterialTheme.colorScheme.primary
    val swatchColor = if (MaterialTheme.colorScheme.surface.luminance() < 0.5f) theme.accentDark else theme.accentLight
    val longToColor: (Long) -> Color = { if (it > 0xFFFFFF) Color(it) else Color(0xFF000000 or it) }
    val globalKeyBgLight = KeyboardThemes.getKeyBgColorOverride(theme.id, false)
        ?: longToColor(kbColors.keyBgColor)
    val globalKeyBgDark = KeyboardThemes.getKeyBgColorOverride(theme.id, true)
        ?: longToColor(kbColors.keyBgColorDark)
    Column(
        modifier = modifier
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(previewAspectRatio)
                .then(
                    if (isSelected) {
                        Modifier.border(
                            width = 2.dp,
                            color = selectionColor,
                            shape = RoundedCornerShape(12.dp)
                        )
                    } else {
                        Modifier
                    }
                ),
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            shadowElevation = 0.dp,
            onClick = onClick
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(6.dp)
            ) {
                Row(modifier = Modifier.fillMaxSize()) {
                    if (previewDark != true) ThemeHalfPreview(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        glass = glass.light.legibleForTheme(theme.id, false),
                        keyboardBackground = theme.keyboardBackground,
                        isDark = false,
                        fallbackBg = theme.keyboardBgLight,
                        candidateBarColor = theme.candidateBarBgLight,
                        accentColor = theme.accentLight,
                        keyColor = globalKeyBgLight,
                        specialKeyColor = com.kingzcheung.xime.ui.theme.resolvedSpecialKeyColor(theme, false, kbColors.specialKeyBgColor?.let(longToColor)),
                        enterKeyColor = KeyboardThemes.getEnterKeyColor(theme.id, false),
                        isLeft = true,
                        single = previewDark != null,
                    )
                    if (previewDark != false) ThemeHalfPreview(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight(),
                        glass = glass.dark.legibleForTheme(theme.id, true),
                        keyboardBackground = theme.keyboardBackground,
                        isDark = true,
                        fallbackBg = theme.keyboardBgDark,
                        candidateBarColor = theme.candidateBarBgDark,
                        accentColor = theme.accentDark,
                        keyColor = globalKeyBgDark,
                        specialKeyColor = com.kingzcheung.xime.ui.theme.resolvedSpecialKeyColor(theme, true, kbColors.specialKeyBgColorDark?.let(longToColor)),
                        enterKeyColor = KeyboardThemes.getEnterKeyColor(theme.id, true),
                        isLeft = false,
                        single = previewDark != null,
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 8.dp, bottom = 4.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(10.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(swatchColor)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = title ?: theme.name,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal,
                color = if (isSelected) selectionColor else MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ThemeHalfPreview(
    modifier: Modifier = Modifier,
    glass: com.kingzcheung.xime.settings.FrostedGlassConfig,
    keyboardBackground: BackgroundConfig?,
    isDark: Boolean,
    fallbackBg: Color,
    candidateBarColor: Color,
    accentColor: Color,
    keyColor: Color,
    specialKeyColor: Color,
    enterKeyColor: Color,
    isLeft: Boolean,
    single: Boolean = false,
) {
    val shape = when {
        single -> RoundedCornerShape(8.dp)
        isLeft -> RoundedCornerShape(topStart = 8.dp, bottomStart = 8.dp)
        else -> RoundedCornerShape(topEnd = 8.dp, bottomEnd = 8.dp)
    }
    Box(
        modifier = modifier
            .clip(shape)
            // 玻璃预览透出同明暗的页面，而不是卡片本身的底色（与键盘实际效果一致）。
            .then(if (glass.enabled) Modifier.background(glassPreviewHost(isDark)) else Modifier)
            .keyboardBackground(keyboardBackground, isDark, fallbackBg, glass)
            .padding(4.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(12.dp)
                    .padding(horizontal = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (isLeft) {
                    Box(
                        modifier = Modifier
                            .width(16.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(accentColor)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            repeat(3) { rowIndex ->
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(vertical = 1.dp),
                    horizontalArrangement = Arrangement.spacedBy(1.5.dp)
                ) {
                    val keysInRow = if (rowIndex == 2) 2 else 5
                    repeat(keysInRow) { keyIndex ->
                        val isSpecial =
                            (isLeft && rowIndex == 2 && (keyIndex == 0)) || (!isLeft && rowIndex == 2 && keyIndex == 1)
                        val isSpace = (rowIndex == 2 && keyIndex == if (isLeft) 1 else 0)
                        Box(
                            modifier = Modifier
                                .weight(if (isSpace) 3f else 1f)
                                .fillMaxHeight()
                                .clip(RoundedCornerShape(1.5.dp))
                                .background(com.kingzcheung.xime.ui.keyboard.frostedKeyColor(when {
                                    !isLeft && rowIndex == 2 && keyIndex == 1 -> enterKeyColor
                                    isSpecial -> specialKeyColor
                                    else -> keyColor
                                }, if (isDark) Color.White else Color.Black, glass))
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun CandidateTextSizeCard(
    candidateTextSize: Float,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
            ) {
                Row(modifier = Modifier.padding(vertical = 2.dp)) {
                    Text(
                        "shu ru fa",
                        fontSize = 10.sp,
                        lineHeight = 1.sp,
                        color = onSurface.copy(alpha = 0.6f)
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(primary.copy(alpha = 0.2f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = "输入法",
                            fontSize = candidateTextSize.sp,
                            color = if (LocalSelectedCandidateWeight.current == FontWeight.Normal) onSurface else primary,
                            fontWeight = LocalSelectedCandidateWeight.current,
                            maxLines = 1
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "力学",
                        fontSize = candidateTextSize.sp,
                        color = onSurface,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
