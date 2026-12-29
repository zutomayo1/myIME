package com.kingzcheung.xime.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.Canvas
import com.kingzcheung.xime.settings.KeyFaceLight
import com.kingzcheung.xime.settings.PerformanceCosts
import com.kingzcheung.xime.viewmodel.KeyEffectUiState
import com.kingzcheung.xime.settings.KeysConfigHelper
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.TextButton
import com.kingzcheung.xime.ui.i18n.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.CompositionLocalProvider
import com.kingzcheung.xime.ui.keyboard.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.sp
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.kingzcheung.xime.viewmodel.KeyEffectSettingsViewModel
import com.kingzcheung.xime.settings.KeyFeelPreset
import com.kingzcheung.xime.settings.KeyFeelPresets
import com.kingzcheung.xime.settings.KeyFeelState
import com.kingzcheung.xime.settings.CustomSoundPack

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KeyEffectSettingsContent(
    onBack: () -> Unit
) {
    val viewModel: KeyEffectSettingsViewModel = viewModel()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    KeyboardSettingsScaffold("按键效果", onBack, preview = true) { modifier ->
        val listState = rememberSettingsSearchListState()
        LazyColumn(
            state = listState,
            modifier = modifier.settingsGutterScroll(listState)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = keyboardPreviewContentPadding()
        ) {
            item {
                KeyFeelPresetSection(
                    active = KeyFeelPresets.matching(
                        KeyFeelState(
                            soundEnabled = uiState.soundEnabled,
                            soundStyle = uiState.keySoundStyle,
                            hapticMode = uiState.hapticMode,
                            faceLight = KeyFaceLight.from(uiState.keyHighlightEnabled, uiState.keyGlowEnabled),
                            keyAnimation = uiState.keyAnimationEnabled,
                            gapLight = uiState.gapLight.enabled,
                            soundVariation = uiState.soundVariation,
                            vibrationRhythm = uiState.vibrationRhythm,
                        )
                    )?.id,
                    onSelect = viewModel::applyKeyFeelPreset,
                )
            }

            item {
                SettingsSection(title = "按键音效", content = {
                    Row(
                        modifier = Modifier.settingsSearchAnchor("启用按键音")
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "启用按键音",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "按键时播放音效",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = uiState.soundEnabled,
                            onCheckedChange = { viewModel.setSoundEnabled(it) }
                        )
                    }

                    if (uiState.soundEnabled) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        // 按键音色：和音量一样是按键音的从属行，按键音关掉时一起隐藏；写入即时生效（FeedbackManager 监听这个键）。
                        KeySoundStyleSetting(uiState.keySoundStyle, viewModel::setKeySoundStyle)
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        Column(
                            modifier = Modifier.settingsSearchAnchor("音量大小").padding(16.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "音量大小",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${uiState.soundVolume}%",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Slider(
                                value = uiState.soundVolume.toFloat(),
                                onValueChange = { viewModel.setSoundVolume(it.toInt()) },
                                valueRange = 0f..100f,
                                steps = 19
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        Row(
                            modifier = Modifier.settingsSearchAnchor("同键随机微变")
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "同键随机微变",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "每次按键的音高、音量略有不同；连按删除时音高逐级升高",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.soundVariation,
                                onCheckedChange = { viewModel.setSoundVariationEnabled(it) }
                            )
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        KeySoundCapturableSetting()
                    }
                })
            }

            item {
                SettingsSection(title = "振动反馈", content = {
                    Column(modifier = Modifier.settingsSearchAnchor("触觉反馈模式").padding(16.dp)) {
                        Text(
                            text = "触觉反馈模式",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            // 有人调了半天不知道强弱在哪调（用户转述 10-31）：直接说强弱归谁管。
                            text = "跟随系统：强弱在系统设置里调",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        // 卡片高度按字号算：图示两行文字 + 间距 + 卡片内外边距 + 下方标题，大字体下也不裁字。
                        val hapticRowHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
                            HAPTIC_CARD_TEXT_HEIGHT.toDp() + MaterialTheme.typography.bodyMedium.lineHeight.toDp()
                        } + 4.dp + 32.dp + 6.dp + 4.dp
                        Row(
                            modifier = Modifier.fillMaxWidth().height(maxOf(104.dp, hapticRowHeight)),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(
                                "following_system" to "跟随系统",
                                "enabled" to "启用",
                                "disabled" to "关闭"
                            ).forEach { (value, label) ->
                                IllustratedChoiceCard(label, uiState.hapticMode == value,
                                    onClick = { viewModel.setHapticMode(value) },
                                    modifier = Modifier.weight(1f), tag = "haptic-mode:$value") {
                                    HapticModeIllustration(value)
                                }
                            }
                        }
                    }

                    if (uiState.hapticMode != "disabled") {
                        Column(modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "振动节奏",
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                text = "标准单拍 / 双击 / 三下渐强；按键抬起、光标移动和连删重复不受影响。跟随系统时双击、渐强用默认强度，不跟系统强弱。",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            SettingsSegmented(
                                options = listOf("single", "double", "ramp"),
                                selected = uiState.vibrationRhythm,
                                label = { when (it) {
                                    "double" -> "双击"
                                    "ramp" -> "渐强"
                                    else -> "标准"
                                } },
                                tag = "vibration-rhythm",
                            ) { viewModel.setVibrationRhythm(it) }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 16.dp),
                            thickness = 0.5.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                        )
                        Row(
                            modifier = Modifier.settingsSearchAnchor("按键抬起振动")
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "按键抬起振动",
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                Text(
                                    text = "手指抬起时也振动一下",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = uiState.hapticOnKeyUp,
                                onCheckedChange = { viewModel.setHapticOnKeyUp(it) }
                            )
                        }
                    }

                    if (uiState.hapticMode == "enabled") {
                        // 12-07：原来四条滑条（点按/长按 × 时长 ms/振幅 0–255），要懂马达参数才会调，多数机器上又只有一种起作用。
                        // 合成两条强度滑条：每档同时定好时长和振幅，机器认哪个用哪个；拖到哪档就按那档振一下（见 VibrationStrength）。
                        val view = androidx.compose.ui.platform.LocalView.current
                        val context = androidx.compose.ui.platform.LocalContext.current
                        val feedback = androidx.compose.runtime.remember {
                            com.kingzcheung.xime.service.FeedbackManager(context.applicationContext).also { it.initialize() }
                        }
                        androidx.compose.runtime.DisposableEffect(feedback) { onDispose { feedback.release() } }
                        @Composable
                        fun StrengthRow(title: String, detail: String, longPress: Boolean, duration: Int, amplitude: Int,
                            tag: String, save: (Int, Int) -> Unit) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 16.dp),
                                thickness = 0.5.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                            )
                            val level = com.kingzcheung.xime.settings.VibrationStrength.levelOf(duration, amplitude, uiState.hapticPrimitives)
                            SettingsChoiceRow(title, detail) {
                                SettingsStepSlider(com.kingzcheung.xime.settings.VibrationStrength.LEVELS.toList(), level,
                                    label = com.kingzcheung.xime.settings.VibrationStrength::label, default = 0, tag = tag,
                                    onChange = { next ->
                                        if (next != level) {
                                            val (d, a) = com.kingzcheung.xime.settings.VibrationStrength.values(next,
                                                uiState.hapticPrimitives, uiState.hasAmplitudeControl)
                                            save(d, a)
                                            // 每换一档振一下，手上感觉到就是键盘里的样子。
                                            view.post { feedback.hapticFeedback(view, longPress = longPress) }
                                        }
                                    },
                                    onCommit = {})
                            }
                        }
                        StrengthRow("点按振动", "打字时每个键的振动", false, uiState.pressDuration, uiState.pressAmplitude,
                            "vibration-press-strength") { d, a ->
                            viewModel.setPressDuration(d); viewModel.setPressAmplitude(a)
                        }
                        StrengthRow("长按振动", "长按出符号、连删时的振动", true, uiState.longPressDuration, uiState.longPressAmplitude,
                            "vibration-long-press-strength") { d, a ->
                            viewModel.setLongPressDuration(d); viewModel.setLongPressAmplitude(a)
                        }
                    }
                })
            }
            item {
                KeyVisualEffectSettings(
                    uiState, viewModel::setFaceLight, viewModel::setKeyAnimationEnabled,
                    viewModel::setGapLightEnabled, viewModel::setGapLight,
                    viewModel::setPressEffect,
                )
            }
        }
    }
}

@Composable
internal fun KeyVisualEffectSettings(
    state: KeyEffectUiState,
    onLightChange: (KeyFaceLight) -> Unit,
    onAnimationChange: (Boolean) -> Unit,
    onGapLightChange: (Boolean) -> Unit,
    onGapLightConfigChange: (com.kingzcheung.xime.settings.KeyGapLightConfig) -> Unit,
    onPressEffectChange: (String) -> Unit,
) {
    val light = KeyFaceLight.from(state.keyHighlightEnabled, state.keyGlowEnabled)
    val gapLight = state.gapLight
    SettingsSection(title = "键面光效") {
        Column(Modifier.selectableGroup()) {
            TierRow("关闭", "按下时键面颜色不变。", light == KeyFaceLight.OFF) { onLightChange(KeyFaceLight.OFF) }
            SettingsRowDivider()
            TierRow("仅亮灭", "按下变色，松手立即恢复。", light == KeyFaceLight.HIGHLIGHT) { onLightChange(KeyFaceLight.HIGHLIGHT) }
            SettingsRowDivider()
            TierRow("炫光", "按住发光，松手后逐渐淡出。", light == KeyFaceLight.GLOW) { onLightChange(KeyFaceLight.GLOW) }
            PerformanceCostNote(PerformanceCosts.Item.KEY_GLOW, Modifier.padding(start = 56.dp, end = 12.dp, bottom = 8.dp))
        }
    }
    Spacer(Modifier.height(16.dp))
    SettingsSection(title = "其他动效", content = {
        Column(Modifier.padding(16.dp)) {
            KeyVisualEffectToggle("键帽回弹", "点按时键帽缩放回弹。",
                state.keyAnimationEnabled, onAnimationChange, PerformanceCosts.Item.KEY_ANIMATION)
            Spacer(Modifier.height(12.dp))
            KeyVisualEffectToggle("键缝动效", "点按时光沿键缝扩散",
                gapLight.enabled, onGapLightChange, PerformanceCosts.Item.KEY_GAP_LIGHT)
            if (gapLight.enabled) KeyGapLightDetailSettings(gapLight, onGapLightConfigChange)
            Spacer(Modifier.height(12.dp))
            CandidateMotionToggle()
            Spacer(Modifier.height(12.dp))
            Text("按下动效", style = MaterialTheme.typography.titleSmall)
            Spacer(Modifier.height(6.dp))
            SettingsSegmented(
                options = listOf("none", "ripple", "ink", "spark", "ring", "halo", "bounce", "wave", "spiral", "bubble"),
                selected = state.pressEffect,
                label = { when (it) { "ripple" -> "涟漪"; "ink" -> "墨滴"; "spark" -> "星屑"; "ring" -> "进度环"; "halo" -> "光晕"; "bounce" -> "回弹"; "wave" -> "波纹"; "spiral" -> "旋涡"; "bubble" -> "泡泡"; else -> "无" } },
                tag = "press-effect",
            ) { onPressEffectChange(it) }
            Spacer(Modifier.height(12.dp))
            Text("点按下方按键预览。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val preview = rememberKeyboardInputPreferences().copy(
                keyHighlightEnabled = state.keyHighlightEnabled, keyGlowEnabled = state.keyGlowEnabled,
                keyAnimationEnabled = state.keyAnimationEnabled, gapLight = gapLight)
            CompositionLocalProvider(LocalKeyboardInputPreferences provides preview,
                LocalKeyCornerRadius provides KeysConfigHelper.getKeyboardKeyConfig().cornerRadius.dp) {
                // 预览也带键缝光层：和键盘上一样画在键帽底下，从这四个键的键缝里露出来。
                val gapLightField = rememberKeyGapLight()
                CompositionLocalProvider(LocalKeyGapLight provides gapLightField) {
                    Box(Modifier.fillMaxWidth().height(56.dp)) {
                        KeyGapLightLayer(gapLightField, Modifier.matchParentSize())
                        Row(Modifier.fillMaxSize()) {
                            listOf("A", "あ", "123").forEach { label ->
                                KeyButton(label, {}, MaterialTheme.colorScheme.secondaryContainer,
                                    MaterialTheme.colorScheme.onSecondaryContainer, Modifier.weight(1f))
                            }
                            ActionKeyButton("删除", {}, MaterialTheme.colorScheme.primaryContainer,
                                MaterialTheme.colorScheme.onPrimaryContainer, Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    })
    Spacer(Modifier.height(16.dp))
    ToolbarButtonSizeSettings()
}

/** 工具栏与候选栏两端按钮的尺寸（紧凑 / 标准 / 宽松），影响 toolbarPillSize 与 edgePillSize。 */
@Composable
private fun ToolbarButtonSizeSettings() {
    val prefs = com.kingzcheung.xime.settings.SettingsPreferences.getPrefsPublic(androidx.compose.ui.platform.LocalContext.current)
    var size by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(com.kingzcheung.xime.settings.KeyEffectPreferences.toolbarButtonSize(prefs))
    }
    SettingsSection(title = "工具栏与候选栏按钮", content = {
        Column(Modifier.padding(16.dp)) {
            Text("按钮尺寸", style = MaterialTheme.typography.bodyLarge)
            Text("影响工具栏图标、候选栏两端返回/展开等小胶囊的大小", style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            SettingsSegmented(
                options = listOf("compact", "standard", "loose"),
                selected = size,
                label = { when (it) { "compact" -> "紧凑"; "loose" -> "宽松"; else -> "标准" } },
                tag = "toolbar-button-size",
            ) { next ->
                size = next
                com.kingzcheung.xime.settings.KeyEffectPreferences.setToolbarButtonSize(prefs, next)
            }
        }
    })
}

/** 候选出现动效（默认关）：开始打字、候选换一批时候选从下方滑上来淡入。所有布局和实体键盘候选条共用这一个开关。 */
@Composable
private fun CandidateMotionToggle() {
    val prefs = com.kingzcheung.xime.settings.SettingsPreferences.getPrefsPublic(androidx.compose.ui.platform.LocalContext.current)
    var enabled by androidx.compose.runtime.remember { androidx.compose.runtime.mutableStateOf(com.kingzcheung.xime.settings.KeyEffectPreferences.candidateMotionEnabled(prefs)) }
    Row(Modifier.settingsSearchAnchor("候选出现动效", bleed = 16.dp).fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(value = enabled, role = Role.Switch, onValueChange = {
            enabled = it
            com.kingzcheung.xime.settings.KeyEffectPreferences.setCandidateMotionEnabled(prefs, it)
        }),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("候选出现动效", style = MaterialTheme.typography.bodyLarge)
            Text("开始打字、候选换一批时，候选从下方滑上来淡入。关着时直接出现，不晃。",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

@Composable
private fun KeyVisualEffectToggle(title: String, description: String, enabled: Boolean, onChange: (Boolean) -> Unit,
    costItem: PerformanceCosts.Item) {
    Row(Modifier.settingsSearchAnchor(title, bleed = 16.dp).fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(value = enabled, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PerformanceCostNote(costItem)
        }
        Switch(checked = enabled, onCheckedChange = null)
    }
}

/** 键缝动效的细调项：样式、六根滑条、七个分项开关。改了立即生效，下面的预览行可以直接点着看。 */
@Composable
private fun KeyGapLightDetailSettings(
    config: com.kingzcheung.xime.settings.KeyGapLightConfig,
    onChange: (com.kingzcheung.xime.settings.KeyGapLightConfig) -> Unit,
) {
    val ranges = com.kingzcheung.xime.settings.KeyGapLightPreferences
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text("样式", style = MaterialTheme.typography.bodyLarge)
        Spacer(Modifier.height(8.dp))
        val rowHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
            HAPTIC_CARD_TEXT_HEIGHT.toDp() + MaterialTheme.typography.bodyMedium.lineHeight.toDp()
        } + 4.dp + 32.dp + 6.dp + 4.dp
        Row(Modifier.fillMaxWidth().height(maxOf(96.dp, rowHeight)), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                com.kingzcheung.xime.settings.KeyGapLightStyle.TRACE to ("┼" to "沿键缝走"),
                com.kingzcheung.xime.settings.KeyGapLightStyle.FRAME to ("□" to "方框扩开"),
                com.kingzcheung.xime.settings.KeyGapLightStyle.DIAMOND to ("◇" to "菱形扩开"),
            ).forEach { (style, art) ->
                IllustratedChoiceCard(style.title, config.style == style, onClick = { onChange(config.copy(style = style)) },
                    modifier = Modifier.weight(1f), tag = "key-gap-light-style:${style.id}") {
                    val primary = MaterialTheme.colorScheme.primary
                    Text(art.first, fontSize = 20.sp, lineHeight = 24.sp, color = primary)
                    Spacer(Modifier.height(4.dp))
                    Text(art.second, fontSize = 12.sp, lineHeight = 16.sp, color = primary, maxLines = 1)
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        KeyGapLightSlider("速度", "%.2f 倍".format(config.speed), config.speed, ranges.SPEED_RANGE, 5) {
            onChange(config.copy(speed = it))
        }
        KeyGapLightSlider("范围", "%.1f 个键".format(config.reach), config.reach, ranges.REACH_RANGE, 5) {
            onChange(config.copy(reach = it))
        }
        KeyGapLightSlider("线宽", "%.1f".format(config.widthDp), config.widthDp, ranges.WIDTH_RANGE, 5) {
            onChange(config.copy(widthDp = it))
        }
        KeyGapLightSlider("亮度", "${Math.round(config.brightness * 100)}%", config.brightness, ranges.BRIGHTNESS_RANGE, 6) {
            onChange(config.copy(brightness = it))
        }
        KeyGapLightSlider("拖尾", "${Math.round(config.tail * 100)}%", config.tail, ranges.TAIL_RANGE, 9) {
            onChange(config.copy(tail = it))
        }
        KeyGapLightSlider("层数", "${config.layers} 道", config.layers.toFloat(),
            ranges.LAYERS_RANGE.first.toFloat()..ranges.LAYERS_RANGE.last.toFloat(), ranges.LAYERS_RANGE.last - ranges.LAYERS_RANGE.first - 1) {
            onChange(config.copy(layers = Math.round(it)))
        }
        // 画多少跟这三根滑条走：调大了每帧要画的线段更多。
        Text("调大更耗电。", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(bottom = 4.dp))
        // 每一种单独记性能开销（用户 11-11「性能一定要分的细一点」）：觉得卡可以只关最费的那种。
        // 每种动效的代价项见 PerformanceCosts.Item.KEY_GAP_LIGHT_*。
        KeyGapLightEventToggle("打字", "按键时光线往四周走。", config.typing, PerformanceCosts.Item.KEY_GAP_LIGHT_TYPING) { onChange(config.copy(typing = it)) }
        KeyGapLightEventToggle("删除", "删除时光线往回收。", config.delete, PerformanceCosts.Item.KEY_GAP_LIGHT_DELETE) { onChange(config.copy(delete = it)) }
        KeyGapLightEventToggle("上屏和发送", "点空格、回车时的光效", config.commit, PerformanceCosts.Item.KEY_GAP_LIGHT_COMMIT) { onChange(config.copy(commit = it)) }
        KeyGapLightEventToggle("切换大小写", "切换大小写、中英、语言和符号页时整块键盘的光效", config.switch, PerformanceCosts.Item.KEY_GAP_LIGHT_SWITCH) { onChange(config.copy(switch = it)) }
        KeyGapLightEventToggle("长按进度", "按住时沿键边显示进度", config.hold, PerformanceCosts.Item.KEY_GAP_LIGHT_HOLD) { onChange(config.copy(hold = it)) }
        KeyGapLightEventToggle("空格移光标", "滑动空格移动光标时的光效", config.space, PerformanceCosts.Item.KEY_GAP_LIGHT_SPACE) { onChange(config.copy(space = it)) }
        KeyGapLightEventToggle("语音音量", "说话时键缝显示音量", config.voice, PerformanceCosts.Item.KEY_GAP_LIGHT_VOICE) { onChange(config.copy(voice = it)) }
    }
}

@Composable
private fun KeyGapLightSlider(title: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>,
    steps: Int, onChange: (Float) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Spacer(Modifier.width(8.dp))
            Text(valueText, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary)
        }
        Slider(value = value, onValueChange = onChange, valueRange = range, steps = steps)
    }
}

/** 整行开关：标题、一行说明、这一种的性能开销、右侧 Switch。 */
@Composable
private fun KeyGapLightEventToggle(title: String, description: String, checked: Boolean,
    costItem: com.kingzcheung.xime.settings.PerformanceCosts.Item, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp)
        .toggleable(value = checked, role = Role.Switch, onValueChange = onChange),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            PerformanceCostNote(costItem)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

/**
 * 录屏时包含按键音：按键音的从属行，按键音关掉时一起隐藏；默认关。
 * 键名与 FeedbackManager.KEY_SOUND_CAPTURABLE 相同，FeedbackManager 监听这个键即时切换。
 */
@Composable
private fun KeySoundCapturableSetting() {
    val context = androidx.compose.ui.platform.LocalContext.current
    val prefs = com.kingzcheung.xime.settings.SettingsPreferences.getPrefsPublic(context)
    var capturable by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(prefs.getBoolean("key_sound_capturable", false))
    }
    val onChange: (Boolean) -> Unit = {
        capturable = it
        prefs.edit().putBoolean("key_sound_capturable", it).apply()
    }
    Row(Modifier.settingsSearchAnchor("录屏时包含按键音").fillMaxWidth().toggleable(value = capturable, role = Role.Switch, onValueChange = onChange).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).padding(end = 12.dp)) {
            Text("录屏时包含按键音", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("录屏时能录到按键音",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = capturable, onCheckedChange = null)
    }
}

/** 一个按键音色选项：偏好值、名称、卡片里的两三字说明；图标由 [KeySoundStyleIcon] 按 value 画。 */
private data class KeySoundStyleOption(val value: String, val label: String, val caption: String)

/** 手感预设：四张卡，一键把音色、按键音开关、触觉模式、键面光效、回弹和键缝光效换成同一套。 */
@Composable
private fun KeyFeelPresetSection(active: String?, onSelect: (KeyFeelPreset) -> Unit) {
    SettingsSection(title = "手感预设", searchKey = "手感预设", content = {
        Column(Modifier.settingsSearchAnchor("手感预设").padding(16.dp)) {
            Text("一键换手感", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
            Text("音色、振动、键面光效、键缝光效一起换；单独改过任何一项就是自定义",
                style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(8.dp))
            val rowHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
                HAPTIC_CARD_TEXT_HEIGHT.toDp() + MaterialTheme.typography.bodyMedium.lineHeight.toDp() * 2
            } + 4.dp + 32.dp + 6.dp + 4.dp
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                KeyFeelPresets.all.chunked(2).forEach { rowPresets ->
                    Row(modifier = Modifier.fillMaxWidth().height(maxOf(104.dp, rowHeight)),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        rowPresets.forEach { preset ->
                            IllustratedChoiceCard(preset.label, active == preset.id,
                                onClick = { onSelect(preset) },
                                modifier = Modifier.weight(1f),
                                tag = "key-feel:${preset.id}") {
                                val primary = MaterialTheme.colorScheme.primary
                                Icon(
                                    imageVector = keyFeelIcon(preset.id),
                                    contentDescription = null,
                                    tint = primary,
                                    modifier = Modifier.width(26.dp).height(26.dp),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(preset.caption, fontSize = 12.sp, lineHeight = 16.sp,
                                    color = primary, maxLines = 2,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
            if (active == null) {
                Spacer(Modifier.height(8.dp))
                Text("当前为自定义组合", style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    })
}

private fun keyFeelIcon(id: String) = when (id) {
    "mechanical" -> Icons.Outlined.Keyboard
    "silent" -> Icons.Outlined.VolumeOff
    "zen" -> Icons.Outlined.Spa
    else -> Icons.Outlined.Favorite
}

/** 按键音色：原有 default / mahjong，加合成的 qingci（青瓷）/ muyu（木鱼）、CC0 实录的若干音色，以及用户导入的 custom。 */
@Composable
private fun KeySoundStyleSetting(style: String, onSelect: (String) -> Unit) {
    val context = LocalContext.current
    var customName by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(CustomSoundPack.name(context))
    }
    var customExists by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(CustomSoundPack.exists(context))
    }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            CustomSoundPack.import(context, uri).onSuccess { name ->
                customName = name
                customExists = true
                onSelect("custom")
                Toast.makeText(context, "已导入「$name」", Toast.LENGTH_SHORT).show()
            }.onFailure { e ->
                Toast.makeText(context, "导入失败：${e.message ?: "请检查音效包"}", Toast.LENGTH_LONG).show()
            }
        }
    }
    Column(modifier = Modifier.settingsSearchAnchor("按键音色").padding(16.dp)) {
        Text(text = "按键音色", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(text = "选好立即生效", style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
        Spacer(modifier = Modifier.height(8.dp))
        val rowHeight = with(androidx.compose.ui.platform.LocalDensity.current) {
            // 标题按两行算：「Rain75 紫薇轴」在窄屏要换行才放得下。
            HAPTIC_CARD_TEXT_HEIGHT.toDp() + MaterialTheme.typography.bodyMedium.lineHeight.toDp() * 2
        } + 4.dp + 32.dp + 6.dp + 4.dp
        val styles = buildList {
            add(KeySoundStyleOption("mahjong", "Rain75 紫薇轴", "默认 · 线性轴"))
            add(KeySoundStyleOption("default", "经典音色", "屏幕键盘原音"))
            add(KeySoundStyleOption("hongzhou", "红轴", "顺滑 · 线性直上直下"))
            add(KeySoundStyleOption("chazhou", "茶轴", "微段落 · 轻脆确认"))
            add(KeySoundStyleOption("jingdianrong", "静电容", "厚实 · 低沉闷响"))
            add(KeySoundStyleOption("qingci", "青瓷", "清脆 · 瓷质回响"))
            add(KeySoundStyleOption("muyu", "木鱼", "温润 · 木质敲击"))
            add(KeySoundStyleOption("shuidi", "水滴", "清澈 · 水珠滴落"))
            add(KeySoundStyleOption("fengling", "风铃", "轻盈 · 玻璃清响"))
            add(KeySoundStyleOption("cherry", "Cherry 原声", "真实 · 键盘实录"))
            add(KeySoundStyleOption("qinxian", "琴弦", "清亮 · 拨弦余音"))
            add(KeySoundStyleOption("muqin", "木琴", "圆润 · 木琴敲击"))
            add(KeySoundStyleOption("qipao", "气泡", "俏皮 · 气泡轻响"))
            if (customExists) add(KeySoundStyleOption("custom", customName ?: "自定义音效包", "我的 · 自定义音效包"))
        }
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            styles.chunked(2).forEach { rowStyles ->
                Row(modifier = Modifier.fillMaxWidth().height(maxOf(104.dp, rowHeight)),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowStyles.forEach { option ->
                        IllustratedChoiceCard(option.label, style == option.value, onClick = {
                            onSelect(option.value)
                        }, modifier = Modifier.weight(1f), tag = "key-sound-style:${option.value}", titleMaxLines = 2) {
                            val primary = MaterialTheme.colorScheme.primary
                            KeySoundStyleIcon(option.value, Modifier.width(52.dp).height(32.dp))
                            Spacer(Modifier.height(4.dp))
                            Text(option.caption, fontSize = 12.sp, lineHeight = 16.sp, color = primary, maxLines = 1)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
        Spacer(Modifier.height(10.dp))
        Text(text = "自定义音效包", style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
        Text(
            text = "zip 内含 standard.wav / space.wav / enter.wav / delete.wav（16-bit PCM，每个 ≤1.5MB、20ms–2.5s）",
            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            TextButton(onClick = {
                importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
            }) { Text(if (customExists) "更换音效包" else "导入音效包") }
            if (customExists) {
                TextButton(onClick = {
                    if (!CustomSoundPack.preview(context)) Toast.makeText(context, "试听失败", Toast.LENGTH_SHORT).show()
                }) { Text("试听") }
                TextButton(onClick = {
                    if (!CustomSoundPack.share(context)) Toast.makeText(context, "分享失败", Toast.LENGTH_SHORT).show()
                }) { Text("分享") }
                TextButton(onClick = {
                    CustomSoundPack.delete(context)
                    customExists = false
                    customName = null
                    if (style == "custom") onSelect("mahjong")
                    Toast.makeText(context, "已删除自定义音效包", Toast.LENGTH_SHORT).show()
                }) { Text("删除") }
            }
        }
    }
}

/**
 * 按键音色的标志图，全部用 Canvas 画（不用汉字）：键帽 / 音符 / 红轴 / 茶轴 / 静电容 / 青瓷杯 / 木鱼与槌 / 水滴 / 风铃 /
 * 樱桃 / 里拉琴 / 木琴 / 气泡。
 * 线稿坐标按 56×36 设计，随 [modifier] 的尺寸缩放；颜色取主题 primary，填充用同色低透明度。
 */
@Composable
private fun KeySoundStyleIcon(style: String, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun x(v: Float) = v / 56f * w
        fun y(v: Float) = v / 36f * h
        val soft = primary.copy(alpha = 0.22f)
        val stroke = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        fun fillAndStroke(path: Path) {
            drawPath(path, soft)
            drawPath(path, primary, style = stroke)
        }
        when (style) {
            "mahjong" -> {
                // 键帽 + 轴心
                drawRoundRect(color = soft, topLeft = Offset(x(13f), y(3f)), size = Size(x(30f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()))
                drawRoundRect(color = primary, topLeft = Offset(x(13f), y(3f)), size = Size(x(30f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()), style = stroke)
                drawRoundRect(color = primary.copy(alpha = 0.55f), topLeft = Offset(x(20f), y(8f)),
                    size = Size(x(16f), y(9f)), cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                    style = Stroke(width = 1.1.dp.toPx()))
                drawLine(primary, Offset(x(28f), y(23f)), Offset(x(28f), y(32f)),
                    strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(primary, Offset(x(21f), y(28f)), Offset(x(35f), y(28f)),
                    strokeWidth = 2.2.dp.toPx(), cap = StrokeCap.Round)
            }
            "default" -> {
                // 八分音符
                rotate(degrees = -18f, pivot = Offset(x(18f), y(26f))) {
                    drawOval(color = primary, topLeft = Offset(x(11.5f), y(22f)), size = Size(x(12f), y(8f)))
                }
                drawLine(primary, Offset(x(23f), y(25f)), Offset(x(23f), y(6.5f)),
                    strokeWidth = 2.1.dp.toPx(), cap = StrokeCap.Round)
                val flag = Path().apply {
                    moveTo(x(23f), y(6.5f))
                    quadraticBezierTo(x(29f), y(10f), x(35f), y(12f))
                    quadraticBezierTo(x(37f), y(16f), x(34f), y(19f))
                }
                drawPath(flag, primary, style = stroke)
            }
            "qingci" -> {
                // 青瓷杯：杯身 + 椭圆杯口 + 圈足 + 两缕热气
                val bowl = Path().apply {
                    moveTo(x(13f), y(17f))
                    lineTo(x(43f), y(17f))
                    cubicTo(x(42f), y(25f), x(36f), y(30f), x(28f), y(30f))
                    cubicTo(x(20f), y(30f), x(14f), y(25f), x(13f), y(17f))
                    close()
                }
                fillAndStroke(bowl)
                drawOval(color = primary.copy(alpha = 0.10f), topLeft = Offset(x(13f), y(12.5f)),
                    size = Size(x(30f), y(8f)))
                drawOval(color = primary, topLeft = Offset(x(13f), y(12.5f)),
                    size = Size(x(30f), y(8f)), style = Stroke(width = 1.5.dp.toPx()))
                drawRoundRect(color = primary.copy(alpha = 0.4f), topLeft = Offset(x(23f), y(29.5f)),
                    size = Size(x(10f), y(2.6f)), cornerRadius = CornerRadius(1.2.dp.toPx(), 1.2.dp.toPx()))
                val steam = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round)
                val steam1 = Path().apply {
                    moveTo(x(23f), y(10f))
                    cubicTo(x(21f), y(7.5f), x(25f), y(6f), x(23f), y(3f))
                }
                val steam2 = Path().apply {
                    moveTo(x(32f), y(10f))
                    cubicTo(x(30f), y(7.5f), x(34f), y(6f), x(32f), y(3f))
                }
                drawPath(steam1, primary.copy(alpha = 0.55f), style = steam)
                drawPath(steam2, primary.copy(alpha = 0.55f), style = steam)
            }
            "muyu" -> {
                // 木鱼（圆润本体 + 刻槽 + 鱼眼）与木槌
                drawOval(color = soft, topLeft = Offset(x(10f), y(12f)), size = Size(x(31f), y(21f)))
                drawOval(color = primary, topLeft = Offset(x(10f), y(12f)), size = Size(x(31f), y(21f)),
                    style = Stroke(width = 1.6.dp.toPx()))
                val mouth = Path().apply {
                    moveTo(x(18f), y(25f))
                    cubicTo(x(23f), y(29f), x(31f), y(29f), x(37f), y(24f))
                }
                drawPath(mouth, primary, style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(color = primary.copy(alpha = 0.65f), radius = 1.4.dp.toPx(), center = Offset(x(19f), y(18f)))
                drawLine(primary, Offset(x(40f), y(12.5f)), Offset(x(49f), y(6f)),
                    strokeWidth = 2.0.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(color = primary.copy(alpha = 0.30f), radius = x(3.4f), center = Offset(x(49f), y(6f)))
                drawCircle(color = primary, radius = x(3.4f), center = Offset(x(49f), y(6f)),
                    style = Stroke(width = 1.4.dp.toPx()))
            }
            "shuidi" -> {
                // 一滴水 + 两粒小水珠 + 水面涟漪
                val drop = Path().apply {
                    moveTo(x(27f), y(2f))
                    cubicTo(x(27f), y(2f), x(15f), y(15f), x(15f), y(21f))
                    cubicTo(x(15f), y(26.5f), x(20.5f), y(30f), x(27f), y(30f))
                    cubicTo(x(33.5f), y(30f), x(39f), y(26.5f), x(39f), y(21f))
                    cubicTo(x(39f), y(15f), x(27f), y(2f), x(27f), y(2f))
                    close()
                }
                fillAndStroke(drop)
                drawCircle(color = primary.copy(alpha = 0.35f), radius = x(2.2f), center = Offset(x(23.5f), y(22f)))
                drawCircle(color = primary.copy(alpha = 0.55f), radius = x(1.6f), center = Offset(x(43f), y(10f)))
                drawCircle(color = primary.copy(alpha = 0.40f), radius = x(1.2f), center = Offset(x(11f), y(12f)))
                drawArc(color = primary.copy(alpha = 0.38f), startAngle = 200f, sweepAngle = 140f, useCenter = false,
                    topLeft = Offset(x(9f), y(32f)), size = Size(x(36f), y(4f)),
                    style = Stroke(width = 1.3.dp.toPx(), cap = StrokeCap.Round))
            }
            "fengling" -> {
                // 风铃：挂环 + 顶盘 + 三根长短不一的铃管
                drawCircle(color = primary, radius = x(2f), center = Offset(x(28f), y(4f)),
                    style = Stroke(width = 1.4.dp.toPx()))
                drawLine(primary, Offset(x(28f), y(6f)), Offset(x(28f), y(10f)),
                    strokeWidth = 1.4.dp.toPx(), cap = StrokeCap.Round)
                drawRoundRect(color = primary.copy(alpha = 0.45f), topLeft = Offset(x(15f), y(10f)),
                    size = Size(x(26f), y(3.2f)), cornerRadius = CornerRadius(1.6.dp.toPx(), 1.6.dp.toPx()))
                listOf(Triple(18.5f, 15f, 13f), Triple(26f, 15f, 19f), Triple(33.5f, 15f, 15f)).forEach { (lx, ty, len) ->
                    drawRoundRect(color = soft, topLeft = Offset(x(lx), y(ty)), size = Size(x(4.6f), y(len)),
                        cornerRadius = CornerRadius(2.3.dp.toPx(), 2.3.dp.toPx()))
                    drawRoundRect(color = primary, topLeft = Offset(x(lx), y(ty)), size = Size(x(4.6f), y(len)),
                        cornerRadius = CornerRadius(2.3.dp.toPx(), 2.3.dp.toPx()),
                        style = Stroke(width = 1.3.dp.toPx()))
                }
            }
            "cherry" -> {
                // 一对樱桃：两颗果实 + 果柄 + 一片叶子
                drawCircle(color = soft, radius = x(6.6f), center = Offset(x(21f), y(25f)))
                drawCircle(color = primary, radius = x(6.6f), center = Offset(x(21f), y(25f)),
                    style = Stroke(width = 1.6.dp.toPx()))
                drawCircle(color = soft, radius = x(6.0f), center = Offset(x(36f), y(26f)))
                drawCircle(color = primary, radius = x(6.0f), center = Offset(x(36f), y(26f)),
                    style = Stroke(width = 1.6.dp.toPx()))
                drawCircle(color = primary.copy(alpha = 0.30f), radius = x(1.7f), center = Offset(x(18.5f), y(22.5f)))
                drawCircle(color = primary.copy(alpha = 0.30f), radius = x(1.4f), center = Offset(x(33.8f), y(23.8f)))
                val stem = Path().apply {
                    moveTo(x(21f), y(19f))
                    quadraticBezierTo(x(23f), y(12f), x(29f), y(7f))
                    moveTo(x(36f), y(20f))
                    quadraticBezierTo(x(34f), y(12f), x(29f), y(7f))
                }
                drawPath(stem, primary, style = Stroke(width = 1.6.dp.toPx(), cap = StrokeCap.Round))
                val leaf = Path().apply {
                    moveTo(x(29f), y(7f))
                    cubicTo(x(32f), y(3.5f), x(38f), y(2.5f), x(43f), y(4.5f))
                    cubicTo(x(40f), y(9f), x(34f), y(10f), x(29f), y(7f))
                    close()
                }
                fillAndStroke(leaf)
            }
            "qinxian" -> {
                // 里拉琴：两侧弯柱 + 底边 + 顶梁 + 三根琴弦
                val frame = Path().apply {
                    moveTo(x(19f), y(8f))
                    cubicTo(x(12.5f), y(15f), x(13f), y(25f), x(18f), y(31f))
                    lineTo(x(38f), y(31f))
                    cubicTo(x(43f), y(25f), x(43.5f), y(15f), x(37f), y(8f))
                }
                drawPath(frame, primary, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                drawRoundRect(color = primary.copy(alpha = 0.50f), topLeft = Offset(x(17f), y(6f)),
                    size = Size(x(22f), y(2.8f)), cornerRadius = CornerRadius(1.4.dp.toPx(), 1.4.dp.toPx()))
                for (sx in listOf(23f, 28f, 33f)) {
                    drawLine(primary.copy(alpha = 0.72f), Offset(x(sx), y(9.5f)), Offset(x(sx), y(29.5f)),
                        strokeWidth = 1.1.dp.toPx(), cap = StrokeCap.Round)
                }
            }
            "muqin" -> {
                // 木琴：四根由长到短、居中排列的木条
                val bars = listOf(Triple(10f, 6f, 36f), Triple(13f, 12.4f, 30f), Triple(16f, 18.8f, 24f), Triple(19f, 25.2f, 18f))
                bars.forEachIndexed { i, (left, top, len) ->
                    val radius = CornerRadius(2.2.dp.toPx(), 2.2.dp.toPx())
                    val size = Size(x(len), y(4.4f))
                    val topLeft = Offset(x(left), y(top))
                    drawRoundRect(color = if (i % 2 == 0) soft else primary.copy(alpha = 0.34f),
                        topLeft = topLeft, size = size, cornerRadius = radius)
                    drawRoundRect(color = primary, topLeft = topLeft, size = size,
                        cornerRadius = radius, style = Stroke(width = 1.2.dp.toPx()))
                }
            }
            "qipao" -> {
                // 气泡：一大两小 + 高光
                drawCircle(color = soft, radius = x(8.6f), center = Offset(x(24f), y(22f)))
                drawCircle(color = primary, radius = x(8.6f), center = Offset(x(24f), y(22f)),
                    style = Stroke(width = 1.6.dp.toPx()))
                drawArc(color = primary.copy(alpha = 0.55f), startAngle = 190f, sweepAngle = 62f, useCenter = false,
                    topLeft = Offset(x(18.2f), y(16.2f)), size = Size(x(11.6f), y(11.6f)),
                    style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round))
                drawCircle(color = primary.copy(alpha = 0.30f), radius = x(3.6f), center = Offset(x(41f), y(11f)))
                drawCircle(color = primary, radius = x(3.6f), center = Offset(x(41f), y(11f)),
                    style = Stroke(width = 1.3.dp.toPx()))
                drawCircle(color = primary.copy(alpha = 0.55f), radius = x(1.9f), center = Offset(x(44f), y(27f)))
                drawCircle(color = primary.copy(alpha = 0.35f), radius = x(1.3f), center = Offset(x(11f), y(9f)))
            }
            "hongzhou" -> {
                // 红轴：键帽 + 十字轴心 + 下方直线（直上直下）
                drawRoundRect(color = soft, topLeft = Offset(x(9f), y(4f)), size = Size(x(38f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()))
                drawRoundRect(color = primary, topLeft = Offset(x(9f), y(4f)), size = Size(x(38f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()), style = stroke)
                drawLine(primary, Offset(x(22f), y(14f)), Offset(x(34f), y(14f)),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(primary, Offset(x(28f), y(9f)), Offset(x(28f), y(19f)),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(primary.copy(alpha = 0.7f), Offset(x(14f), y(30f)), Offset(x(42f), y(30f)),
                    strokeWidth = 1.8.dp.toPx(), cap = StrokeCap.Round)
            }
            "chazhou" -> {
                // 茶轴：键帽 + 十字轴心 + 下方小段落凸起
                drawRoundRect(color = soft, topLeft = Offset(x(9f), y(4f)), size = Size(x(38f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()))
                drawRoundRect(color = primary, topLeft = Offset(x(9f), y(4f)), size = Size(x(38f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()), style = stroke)
                drawLine(primary, Offset(x(22f), y(14f)), Offset(x(34f), y(14f)),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(primary, Offset(x(28f), y(9f)), Offset(x(28f), y(19f)),
                    strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                val bump = Path().apply {
                    moveTo(x(13f), y(31f))
                    lineTo(x(22f), y(31f))
                    quadraticBezierTo(x(25f), y(31f), x(28f), y(27f))
                    quadraticBezierTo(x(31f), y(31f), x(34f), y(31f))
                    lineTo(x(43f), y(31f))
                }
                drawPath(bump, primary.copy(alpha = 0.75f),
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
            }
            "jingdianrong" -> {
                // 静电容：键帽 + 下方穹顶弧与底边（胶碗）
                drawRoundRect(color = soft, topLeft = Offset(x(9f), y(4f)), size = Size(x(38f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()))
                drawRoundRect(color = primary, topLeft = Offset(x(9f), y(4f)), size = Size(x(38f), y(20f)),
                    cornerRadius = CornerRadius(4.5.dp.toPx(), 4.5.dp.toPx()), style = stroke)
                drawRoundRect(color = primary.copy(alpha = 0.45f), topLeft = Offset(x(23f), y(11f)),
                    size = Size(x(10f), y(6f)), cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()))
                val dome = Path().apply {
                    moveTo(x(14f), y(32f))
                    cubicTo(x(18f), y(25.5f), x(38f), y(25.5f), x(42f), y(32f))
                }
                drawPath(dome, primary, style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round))
                drawLine(primary.copy(alpha = 0.7f), Offset(x(13f), y(33f)), Offset(x(43f), y(33f)),
                    strokeWidth = 1.6.dp.toPx(), cap = StrokeCap.Round)
            }
            "custom" -> {
                // 自定义音效包：五根高低不同的声波条
                val heights = listOf(8f, 15f, 24f, 13f, 9f)
                heights.forEachIndexed { i, hgt ->
                    val cx = x(15f + i * 6.5f)
                    drawLine(primary, Offset(cx, y(18f - hgt / 2f)), Offset(cx, y(18f + hgt / 2f)),
                        strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                }
            }
        }
    }
}
