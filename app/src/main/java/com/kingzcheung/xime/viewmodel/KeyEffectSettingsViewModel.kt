package com.kingzcheung.xime.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.settings.KeyEffectPreferences
import com.kingzcheung.xime.settings.KeyFaceLight
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import com.kingzcheung.xime.platform.AndroidPlatform

data class KeyEffectUiState(
    val soundEnabled: Boolean = true,
    /** 当前按键音色（FeedbackManager 的 key_sound_style；未知值按 resolveKeySoundStyle 回退后的结果）。 */
    val keySoundStyle: String = "mahjong",
    /** 同键随机微变（音高/音量），默认开。 */
    val soundVariation: Boolean = true,
    /** 振动节奏：single / double / ramp。 */
    val vibrationRhythm: String = "single",
    /** 按下动效：none / ripple / ink。 */
    val pressEffect: String = "none",
    val keyHighlightEnabled: Boolean = true,
    val keyGlowEnabled: Boolean = false,
    val keyAnimationEnabled: Boolean = false,
    val gapLight: com.kingzcheung.xime.settings.KeyGapLightConfig = com.kingzcheung.xime.settings.KeyGapLightConfig(),
    val soundVolume: Int = 50,
    val hapticMode: String = "following_system",
    val hapticOnKeyUp: Boolean = false,
    val pressDuration: Int = 0,
    val longPressDuration: Int = 0,
    val pressAmplitude: Int = 0,
    val longPressAmplitude: Int = 0,
    val hasAmplitudeControl: Boolean = false,
    /** 支持点击/轻触组合原语（线性马达）：按键触感由马达决定时长，时长设置不生效（见 FeedbackManager.vibratePrimitive）。 */
    val hapticPrimitives: Boolean = false,
)

class KeyEffectSettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val context = application.applicationContext

    private val _uiState = MutableStateFlow(KeyEffectUiState(
        soundEnabled = SettingsPreferences.isSoundEnabled(context),
        keySoundStyle = com.kingzcheung.xime.service.FeedbackManager.resolveKeySoundStyle(
            SettingsPreferences.getPrefsPublic(context).getString(
                com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, null),
            hardware = false,
        ),
        soundVariation = KeyEffectPreferences.soundVariationEnabled(SettingsPreferences.getPrefsPublic(context)),
        vibrationRhythm = KeyEffectPreferences.vibrationRhythm(SettingsPreferences.getPrefsPublic(context)).id,
        pressEffect = KeyEffectPreferences.pressEffect(SettingsPreferences.getPrefsPublic(context)).id,
        keyHighlightEnabled = KeyEffectPreferences.highlightEnabled(SettingsPreferences.getPrefsPublic(context)),
        keyGlowEnabled = KeyEffectPreferences.glowEnabled(SettingsPreferences.getPrefsPublic(context)),
        keyAnimationEnabled = KeyEffectPreferences.animationEnabled(SettingsPreferences.getPrefsPublic(context)),
        gapLight = com.kingzcheung.xime.settings.KeyGapLightPreferences.read(SettingsPreferences.getPrefsPublic(context)),
        soundVolume = SettingsPreferences.getSoundVolume(context),
        hapticMode = SettingsPreferences.getHapticMode(context),
        hapticOnKeyUp = SettingsPreferences.isHapticOnKeyUp(context),
        pressDuration = SettingsPreferences.getVibrationPressDuration(context),
        longPressDuration = SettingsPreferences.getVibrationLongPressDuration(context),
        pressAmplitude = SettingsPreferences.getVibrationPressAmplitude(context),
        longPressAmplitude = SettingsPreferences.getVibrationLongPressAmplitude(context)
    ))
    val uiState: StateFlow<KeyEffectUiState> = _uiState.asStateFlow()

    init {
        updateHasAmplitudeControl()
    }

    private fun updateHasAmplitudeControl() {
        val vibrator = if (AndroidPlatform.vibratorManager) {
            val vm = context.getSystemService(android.content.Context.VIBRATOR_MANAGER_SERVICE) as android.os.VibratorManager
            vm.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(android.content.Context.VIBRATOR_SERVICE) as android.os.Vibrator
        }
        val hasAmp = vibrator.hasAmplitudeControl()
        val primitives = !com.kingzcheung.xime.service.FeedbackManager.bypassesHapticPrimitives(AndroidPlatform.vendor) &&
            AndroidPlatform.hapticQuery &&
            vibrator.areAllPrimitivesSupported(android.os.VibrationEffect.Composition.PRIMITIVE_CLICK,
                android.os.VibrationEffect.Composition.PRIMITIVE_TICK)
        _uiState.update { it.copy(hasAmplitudeControl = hasAmp, hapticPrimitives = primitives) }
    }

    fun setFaceLight(light: KeyFaceLight) {
        KeyEffectPreferences.setFaceLight(SettingsPreferences.getPrefsPublic(context), light)
        _uiState.update { it.copy(keyHighlightEnabled = light.highlight, keyGlowEnabled = light.glow) }
    }

    fun setKeyAnimationEnabled(enabled: Boolean) {
        KeyEffectPreferences.setAnimationEnabled(SettingsPreferences.getPrefsPublic(context), enabled)
        _uiState.update { it.copy(keyAnimationEnabled = enabled) }
    }

    fun setGapLightEnabled(enabled: Boolean) {
        com.kingzcheung.xime.settings.KeyGapLightPreferences.setEnabled(SettingsPreferences.getPrefsPublic(context), enabled)
        _uiState.update { it.copy(gapLight = it.gapLight.copy(enabled = enabled)) }
    }

    /** 键缝动效的细调项（样式、滑条、分项开关）。 */
    fun setGapLight(config: com.kingzcheung.xime.settings.KeyGapLightConfig) {
        com.kingzcheung.xime.settings.KeyGapLightPreferences.save(SettingsPreferences.getPrefsPublic(context), config)
        _uiState.update { it.copy(gapLight = config) }
    }

    fun setSoundEnabled(enabled: Boolean) {
        SettingsPreferences.setSoundEnabled(context, enabled)
        _uiState.update { it.copy(soundEnabled = enabled) }
    }

    fun setSoundVolume(volume: Int) {
        SettingsPreferences.setSoundVolume(context, volume)
        _uiState.update { it.copy(soundVolume = volume) }
    }

    fun setKeySoundStyle(style: String) {
        SettingsPreferences.getPrefsPublic(context).edit()
            .putString(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, style).apply()
        _uiState.update { it.copy(keySoundStyle = style) }
    }

    fun setSoundVariationEnabled(enabled: Boolean) {
        KeyEffectPreferences.setSoundVariationEnabled(SettingsPreferences.getPrefsPublic(context), enabled)
        _uiState.update { it.copy(soundVariation = enabled) }
    }

    fun setVibrationRhythm(id: String) {
        KeyEffectPreferences.setVibrationRhythm(SettingsPreferences.getPrefsPublic(context), id)
        _uiState.update { it.copy(vibrationRhythm = id) }
    }

    fun setPressEffect(id: String) {
        SettingsPreferences.setPressEffectStyle(context, com.kingzcheung.xime.settings.PressEffectStyle.fromId(id))
        _uiState.update { it.copy(pressEffect = id) }
    }

    /** 一键手感预设：按键音开关、音色、触觉模式、键面光效、回弹、键缝光效、随机微变、振动节奏一起写。 */
    fun applyKeyFeelPreset(preset: com.kingzcheung.xime.settings.KeyFeelPreset) {
        val s = preset.state
        val prefs = SettingsPreferences.getPrefsPublic(context)
        SettingsPreferences.setSoundEnabled(context, s.soundEnabled)
        prefs.edit()
            .putString(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, s.soundStyle)
            .apply()
        SettingsPreferences.setHapticMode(context, s.hapticMode)
        KeyEffectPreferences.setFaceLight(prefs, s.faceLight)
        KeyEffectPreferences.setAnimationEnabled(prefs, s.keyAnimation)
        com.kingzcheung.xime.settings.KeyGapLightPreferences.setEnabled(prefs, s.gapLight)
        KeyEffectPreferences.setSoundVariationEnabled(prefs, s.soundVariation)
        KeyEffectPreferences.setVibrationRhythm(prefs, s.vibrationRhythm)
        _uiState.update {
            it.copy(
                soundEnabled = s.soundEnabled,
                keySoundStyle = s.soundStyle,
                hapticMode = s.hapticMode,
                keyHighlightEnabled = s.faceLight.highlight,
                keyGlowEnabled = s.faceLight.glow,
                keyAnimationEnabled = s.keyAnimation,
                gapLight = it.gapLight.copy(enabled = s.gapLight),
                soundVariation = s.soundVariation,
                vibrationRhythm = s.vibrationRhythm,
            )
        }
    }

    fun setHapticMode(mode: String) {
        SettingsPreferences.setHapticMode(context, mode)
        _uiState.update { it.copy(hapticMode = mode) }
    }

    fun setHapticOnKeyUp(enabled: Boolean) {
        SettingsPreferences.setHapticOnKeyUp(context, enabled)
        _uiState.update { it.copy(hapticOnKeyUp = enabled) }
    }

    fun setPressDuration(duration: Int) {
        SettingsPreferences.setVibrationPressDuration(context, duration)
        _uiState.update { it.copy(pressDuration = duration) }
    }

    fun setLongPressDuration(duration: Int) {
        SettingsPreferences.setVibrationLongPressDuration(context, duration)
        _uiState.update { it.copy(longPressDuration = duration) }
    }

    fun setPressAmplitude(amplitude: Int) {
        SettingsPreferences.setVibrationPressAmplitude(context, amplitude)
        _uiState.update { it.copy(pressAmplitude = amplitude) }
    }

    fun setLongPressAmplitude(amplitude: Int) {
        SettingsPreferences.setVibrationLongPressAmplitude(context, amplitude)
        _uiState.update { it.copy(longPressAmplitude = amplitude) }
    }
}
