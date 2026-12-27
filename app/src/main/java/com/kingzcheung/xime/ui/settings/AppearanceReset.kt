package com.kingzcheung.xime.ui.settings

import android.content.Context
import com.kingzcheung.xime.settings.CustomKeyFonts
import com.kingzcheung.xime.settings.CustomSoundPack
import com.kingzcheung.xime.settings.KeyFontStyle
import com.kingzcheung.xime.settings.KeyOverrides
import com.kingzcheung.xime.settings.KeyStickers
import com.kingzcheung.xime.settings.KeyTints
import com.kingzcheung.xime.settings.PressEffectStyle
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.theme.BuiltLook
import com.kingzcheung.xime.ui.theme.CustomColorTheme
import com.kingzcheung.xime.ui.theme.EnterIconStyle
import com.kingzcheung.xime.ui.theme.KeyCapMaterial
import com.kingzcheung.xime.ui.theme.KeyCapOutline
import com.kingzcheung.xime.ui.theme.KeyShape
import com.kingzcheung.xime.ui.theme.KeyboardThemes
import com.kingzcheung.xime.ui.theme.LookBuilder
import com.kingzcheung.xime.ui.theme.ShiftIconStyle
import com.kingzcheung.xime.ui.theme.SpaceGlyphStyle
import com.kingzcheung.xime.ui.theme.SpecialKeyShape
import com.kingzcheung.xime.ui.theme.VisualStyle

/**
 * 恢复默认外观：把颜色主题/自定义配色、视觉样式+键帽材质、外观层、形状、字体（含导入字体）、
 * 特殊键造型、按下动效、逐键贴纸/配色/覆盖全部清回初始。其它设置和用户图片文件不动。
 */
internal fun resetAppearanceDefaults(context: Context) {
    SettingsPreferences.setVisualStyle(context, VisualStyle.ORIGINAL)
    SettingsPreferences.setKeyCapMaterial(context, KeyCapMaterial.FLAT)
    SettingsPreferences.setKeyShape(context, KeyShape.ROUNDED)
    SettingsPreferences.setKeyCapOutline(context, KeyCapOutline.CLASSIC)
    CustomKeyFonts.remove(context)
    SettingsPreferences.setKeyFontStyle(context, KeyFontStyle.DEFAULT)
    SettingsPreferences.setSpecialKeyShape(context, SpecialKeyShape.FOLLOW)
    SettingsPreferences.setSpaceGlyphStyle(context, SpaceGlyphStyle.DEFAULT)
    SettingsPreferences.setEnterIconStyle(context, EnterIconStyle.AUTO)
    SettingsPreferences.setShiftIconStyle(context, ShiftIconStyle.ARROW)
    SettingsPreferences.setKeyCapSpecialAccentEnabled(context, false)
    SettingsPreferences.setPressEffectStyle(context, PressEffectStyle.NONE)
    KeyStickers.replace(context, emptyMap())
    KeyTints.replace(context, emptyMap())
    KeyOverrides.replace(context, emptyMap())
    LookBuilder.save(context, BuiltLook())
    LookBuilder.removeKeyImage(context)
    CustomColorTheme.remove(context)
    SettingsPreferences.setKeyboardTheme(context, SettingsPreferences.defaultKeyboardTheme)
    // 皮肤包带来的东西也一起清：键帽图片、自定义音效包与皮肤包名。
    com.kingzcheung.xime.ui.theme.KeySkinImages.clear(context)
    CustomSoundPack.delete(context)
    val prefs = SettingsPreferences.getPrefsPublic(context)
    if (prefs.getString(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE, null) == "custom") {
        prefs.edit().remove(com.kingzcheung.xime.service.FeedbackManager.KEY_SOUND_STYLE).apply()
    }
    SettingsPreferences.clearKeycapSkinName(context)
    KeyboardThemes.reload(context)
}
