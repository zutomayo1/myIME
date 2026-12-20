package com.kingzcheung.xime.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kingzcheung.xime.settings.SettingsPreferences
import com.kingzcheung.xime.ui.theme.KeyCapOutline
import com.kingzcheung.xime.ui.theme.KeyboardSkins
import com.kingzcheung.xime.ui.theme.KeyShapes
import com.kingzcheung.xime.ui.theme.VisualStyles

/**
 * 键帽外观：从「主题与外观」分出来的一页，按「材质 → 形状 → 字体 → 特殊键 → 贴纸 → 皮肤包」排。
 * 父页只留配色、背景、显示模式和键盘上显示的字等大项，不再堆一串键帽小控件。
 */
@Composable
internal fun KeycapStyleContent(onBack: () -> Unit, onThemeChanged: () -> Unit = {}, onOpenSkins: () -> Unit = {}) {
    val context = LocalContext.current
    KeyboardSettingsScaffold("键帽外观", onBack, preview = true) { modifier ->
        val listState = rememberSettingsSearchListState()
        LazyColumn(
            state = listState,
            modifier = modifier.settingsGutterScroll(listState).padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = keyboardPreviewContentPadding(),
        ) {
            item {
                val skin = KeyboardSkins.current
                VisualStylePicker(VisualStyles.current, skin.material) { style, material ->
                    changeAppearance(context, onThemeChanged) {
                        SettingsPreferences.setKeyCapMaterial(context, material)
                        SettingsPreferences.setVisualStyle(context, style)
                        // 六种原样式与自定义外观层互斥：选了原样式就关掉外观层。
                        com.kingzcheung.xime.ui.theme.LookBuilder.save(context,
                            com.kingzcheung.xime.ui.theme.LookBuilder.current.copy(enabled = false))
                    }
                }
            }
            item { LookBuilderSettings(onThemeChanged = onThemeChanged) }
            item {
                val capsuleOutline = KeyboardSkins.current.outline == KeyCapOutline.CAPSULE
                KeyShapePicker(KeyShapes.current, capsule = capsuleOutline,
                    onSelect = { shape ->
                        changeAppearance(context, onThemeChanged) {
                            SettingsPreferences.setKeyShape(context, shape)
                            if (capsuleOutline) SettingsPreferences.setKeyCapOutline(context, KeyCapOutline.CLASSIC)
                        }
                    },
                    onSelectCapsule = {
                        changeAppearance(context, onThemeChanged) {
                            SettingsPreferences.setKeyCapOutline(context, KeyCapOutline.CAPSULE)
                        }
                    })
            }
            item { KeyFontPicker() }
            item {
                val skin = KeyboardSkins.current
                SpecialKeyStylePicker(
                    specialShape = skin.specialShape,
                    spaceGlyph = skin.spaceGlyph,
                    enterIcon = skin.enterIcon,
                    shiftIcon = skin.shiftIcon,
                    onSpecialShape = { v -> changeAppearance(context, onThemeChanged) { SettingsPreferences.setSpecialKeyShape(context, v) } },
                    onSpaceGlyph = { v -> changeAppearance(context, onThemeChanged) { SettingsPreferences.setSpaceGlyphStyle(context, v) } },
                    onEnterIcon = { v -> changeAppearance(context, onThemeChanged) { SettingsPreferences.setEnterIconStyle(context, v) } },
                    onShiftIcon = { v -> changeAppearance(context, onThemeChanged) { SettingsPreferences.setShiftIconStyle(context, v) } },
                    specialAccent = skin.specialAccent,
                    onSpecialAccent = { on -> changeAppearance(context, onThemeChanged) {
                        SettingsPreferences.setKeyCapSpecialAccentEnabled(context, on)
                    } },
                )
            }
            item { KeyPerKeyPicker() }
            item { KeySkinPackSettings(onOpen = onOpenSkins) }
        }
    }
}
