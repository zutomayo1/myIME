package com.kingzcheung.xime.ui.settings

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kingzcheung.xime.ui.i18n.Text
import com.kingzcheung.xime.ui.settings.theme.LocalSettingsTokens
import com.qyin.liquidglass.compose.GlassSlider
import com.qyin.liquidglass.compose.GlassTabs
import kotlin.math.roundToInt

/**
 * 设置里「几档选一」的统一样子（用户 12-07：剪贴板 1 行 2 行 4 行 8 行一排单选，像工程参数，不像产品）。
 * 一行标题 + 一句现在选的是什么意思，下面一条分段按钮：一眼看到全部档位和选中的那档，不再一档占一行。
 * 档位是数量、时长这类本来就是几个固定值的用它；大小、强弱这种连续的用 [SettingsStepSlider]。
 */
@Composable
internal fun SettingsChoiceRow(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    /** 搜索定位用的名字，见 [SettingsSection]。 */
    searchKey: String = title,
    control: @Composable () -> Unit,
) {
    Column(modifier.settingsSearchAnchor(searchKey).fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp)) {
        Text(title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface)
        if (detail.isNotEmpty()) Text(detail, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(Modifier.padding(top = 10.dp)) { control() }
    }
}

/**
 * 分段按钮：等宽几格连成一条圆角胶囊，选中的一格用主题色底。每格测试标签是 "$tag:${key(option)}"。
 * 不用 Material 的 SegmentedButton：它选中时塞一个对勾，五格时字被挤掉；这里只靠底色区分。
 */
@Composable
internal fun <T> SettingsSegmented(
    options: List<T>,
    selected: T,
    label: (T) -> String,
    tag: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    key: (T) -> String = { it.toString() },
    onSelect: (T) -> Unit,
) {
    if (options.isEmpty()) return
    val colors = MaterialTheme.colorScheme
    val tokens = LocalSettingsTokens.current
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val style = rememberQyinStyle(accent = colors.primary, foreground = colors.onSurface)
    GlassTabs(
        count = options.size,
        selected = selectedIndex,
        onSelect = { index -> if (options[index] != selected) onSelect(options[index]) },
        enabled = { enabled },
        modifier = modifier.fillMaxWidth().height(46.dp).testTag(tag),
        style = style,
        backdrop = rememberQyinBackdrop(tokens.card),
        slotModifier = { index -> Modifier.testTag("$tag:${key(options[index])}") },
    ) { index ->
        val on = options[index] == selected
        Box(Modifier.fillMaxSize().padding(horizontal = 4.dp, vertical = 8.dp), contentAlignment = Alignment.Center) {
            Text(label(options[index]), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp,
                fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                color = when {
                    !enabled -> colors.onSurface.copy(alpha = .38f)
                    on -> colors.onSecondaryContainer
                    else -> colors.onSurfaceVariant
                })
        }
    }
}

/**
 * 几档的滑条：两头放小号、大号的样字（[start]、[end]），下面是刻度尺，[default] 那一格加粗标「默认」。
 * 拖动时值就变，上面的预览跟着变；松手才存（[onCommit]），不会一拖存十几次。
 */
@Composable
internal fun <T> SettingsStepSlider(
    options: List<T>,
    value: T,
    label: (T) -> String,
    default: T,
    tag: String,
    onChange: (T) -> Unit,
    onCommit: (T) -> Unit,
    modifier: Modifier = Modifier,
    start: @Composable () -> Unit = {},
    end: @Composable () -> Unit = {},
) {
    val index = options.indexOf(value).coerceAtLeast(0)
    val last = (options.size - 1).coerceAtLeast(1)
    val currentOptions by rememberUpdatedState(options)
    val currentOnChange by rememberUpdatedState(onChange)
    val currentOnCommit by rememberUpdatedState(onCommit)
    val colors = MaterialTheme.colorScheme
    val tokens = LocalSettingsTokens.current
    val style = rememberQyinStyle(accent = colors.primary, foreground = colors.onSurface)
    val backdrop = rememberQyinBackdrop(tokens.card)
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            start()
            GlassSlider(
                value = index.toFloat(),
                onValueChange = { raw ->
                    if (currentOptions.isNotEmpty()) {
                        val next = raw.roundToInt().coerceIn(0, currentOptions.lastIndex)
                        currentOnChange(currentOptions[next])
                    }
                },
                onCommit = { raw ->
                    if (currentOptions.isNotEmpty()) {
                        val next = raw.roundToInt().coerceIn(0, currentOptions.lastIndex)
                        currentOnCommit(currentOptions[next])
                    }
                },
                valueRange = 0f..last.toFloat(),
                steps = (options.size - 2).coerceAtLeast(0),
                modifier = Modifier.weight(1f).padding(horizontal = 8.dp).testTag(tag),
                style = style,
                backdrop = backdrop,
            )
            end()
        }
        SliderScaleMarks(0f..last.toFloat(),
            options.mapIndexed { i, option -> SliderMark(i.toFloat(), label(option), if (option == default) "默认" else null) },
            highlight = options.indexOf(default).toFloat(), modifier = Modifier.padding(horizontal = 32.dp))
    }
}
