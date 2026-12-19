package com.kingzcheung.xime.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyCapSkinTest {
    @Test fun `unknown skin ids fall back to flat classic`() {
        assertEquals(KeyCapMaterial.FLAT, KeyCapMaterial.fromId(null))
        assertEquals(KeyCapMaterial.FLAT, KeyCapMaterial.fromId("nope"))
        assertEquals(KeyCapMaterial.MECHANICAL, KeyCapMaterial.fromId("mechanical"))
        assertEquals(KeyCapMaterial.JELLY, KeyCapMaterial.fromId("jelly"))
        assertEquals(KeyCapOutline.CLASSIC, KeyCapOutline.fromId(null))
        assertEquals(KeyCapOutline.CAPSULE, KeyCapOutline.fromId("capsule"))
    }

    @Test fun `default skin is flat classic so existing keyboards look unchanged`() {
        val s = KeyboardSkinSpec()
        assertEquals(KeyCapOutline.CLASSIC, s.outline)
        assertEquals(KeyCapMaterial.FLAT, s.material)
        assertEquals(KeyboardPanelOutline.DEFAULT, s.panel)
        assertEquals(false, s.specialAccent)
        assertEquals(KeyboardPanelOutline.DEFAULT, KeyboardPanelOutline.fromId(null))
        assertEquals(KeyboardPanelOutline.DEFAULT, KeyboardPanelOutline.fromId("square"))
        assertEquals(KeyboardPanelOutline.ROUND, KeyboardPanelOutline.fromId("round"))
    }

    @Test fun `skin ids are unique and apply updates only the chosen dimension`() {
        assertEquals(4, KeyCapMaterial.entries.map { it.id }.toSet().size)
        assertEquals(2, KeyCapOutline.entries.map { it.id }.toSet().size)
        KeyboardSkins.apply(KeyCapOutline.CAPSULE, KeyCapMaterial.JELLY)
        assertEquals(KeyCapOutline.CAPSULE, KeyboardSkins.current.outline)
        assertEquals(KeyCapMaterial.JELLY, KeyboardSkins.current.material)
        KeyboardSkins.apply(panel = KeyboardPanelOutline.ROUND, specialAccent = true)
        assertEquals(KeyboardPanelOutline.ROUND, KeyboardSkins.current.panel)
        assertEquals(true, KeyboardSkins.current.specialAccent)
        assertEquals(KeyCapOutline.CAPSULE, KeyboardSkins.current.outline)
        KeyboardSkins.apply(material = KeyCapMaterial.FLAT)
        assertEquals(KeyCapOutline.CAPSULE, KeyboardSkins.current.outline)
        assertEquals(KeyCapMaterial.FLAT, KeyboardSkins.current.material)
        KeyboardSkins.apply(KeyCapOutline.CLASSIC, KeyCapMaterial.FLAT, KeyboardPanelOutline.DEFAULT, false)
    }
}
