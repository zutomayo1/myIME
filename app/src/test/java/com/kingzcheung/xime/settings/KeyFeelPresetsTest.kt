package com.kingzcheung.xime.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyFeelPresetsTest {
    @Test fun `four presets with unique ids and complete states`() {
        assertEquals(4, KeyFeelPresets.all.size)
        assertEquals(4, KeyFeelPresets.all.map { it.id }.toSet().size)
        for (p in KeyFeelPresets.all) {
            assertEquals(p, KeyFeelPresets.byId(p.id))
            assertEquals(p, KeyFeelPresets.matching(p.state))
            assertTrue(p.label.isNotBlank())
            assertTrue(p.caption.isNotBlank())
        }
        assertNull(KeyFeelPresets.byId("nope"))
    }

    @Test fun `sound styles used by presets resolve to themselves on both keyboards`() {
        for (p in KeyFeelPresets.all) {
            val s = p.state.soundStyle
            assertEquals(s, com.kingzcheung.xime.service.FeedbackManager.resolveKeySoundStyle(s, hardware = false))
            assertEquals(s, com.kingzcheung.xime.service.FeedbackManager.resolveKeySoundStyle(s, hardware = true))
        }
    }

    @Test fun `changing any tracked field turns a preset into custom`() {
        val p = KeyFeelPresets.byId("mechanical")!!
        assertNull(KeyFeelPresets.matching(p.state.copy(soundEnabled = false)))
        assertNull(KeyFeelPresets.matching(p.state.copy(soundStyle = "qipao")))
        assertNull(KeyFeelPresets.matching(p.state.copy(hapticMode = "disabled")))
        assertNull(KeyFeelPresets.matching(p.state.copy(faceLight = KeyFaceLight.OFF)))
        assertNull(KeyFeelPresets.matching(p.state.copy(keyAnimation = false)))
        assertNull(KeyFeelPresets.matching(p.state.copy(gapLight = true)))
        assertNull(KeyFeelPresets.matching(p.state.copy(soundVariation = false)))
        assertNull(KeyFeelPresets.matching(p.state.copy(vibrationRhythm = "ramp")))
    }

    @Test fun `presets differ in sound haptics and light so each one is distinctive`() {
        assertEquals(listOf("mechanical", "silent", "zen", "cute"), KeyFeelPresets.all.map { it.id })
        assertEquals(KeyFaceLight.GLOW, KeyFeelPresets.byId("mechanical")!!.state.faceLight)
        assertEquals("enabled", KeyFeelPresets.byId("mechanical")!!.state.hapticMode)
        assertEquals(false, KeyFeelPresets.byId("silent")!!.state.soundEnabled)
        assertEquals(KeyFaceLight.OFF, KeyFeelPresets.byId("silent")!!.state.faceLight)
        assertEquals("muyu", KeyFeelPresets.byId("zen")!!.state.soundStyle)
        assertEquals("following_system", KeyFeelPresets.byId("zen")!!.state.hapticMode)
        assertEquals("qipao", KeyFeelPresets.byId("cute")!!.state.soundStyle)
        assertTrue(KeyFeelPresets.byId("cute")!!.state.gapLight)
        assertTrue(KeyFeelPresets.byId("cute")!!.state.keyAnimation)
        for (p in KeyFeelPresets.all) {
            assertEquals(true, p.state.soundVariation)
            assertEquals("single", p.state.vibrationRhythm)
        }
    }
}
