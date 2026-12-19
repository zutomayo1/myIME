package com.kingzcheung.xime.settings

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class CustomSoundPackTest {
    private val raw = File("src/main/res/raw")

    private fun rejects(bytes: ByteArray): Boolean = try {
        validatePcmWav(bytes)
        false
    } catch (_: IllegalArgumentException) {
        true
    }

    @Test fun `shipped key sounds pass the custom pack wav validation`() {
        for (name in listOf("kb_qingci_standard.wav", "kb_muyu_space.wav", "kb_qipao_enter.wav", "kb_shuidi_delete.wav")) {
            val ms = validatePcmWav(File(raw, name).readBytes(), name)
            assertTrue("$name $ms", ms in 20.0..2500.0)
        }
    }

    @Test fun `non wav and truncated data are rejected`() {
        assertTrue(rejects(ByteArray(10)))
        val good = File(raw, "kb_qingci_standard.wav").readBytes()
        assertTrue(rejects(good.copyOf(20)))
        val bad = good.copyOf()
        bad[0] = 'X'.code.toByte()
        assertTrue(rejects(bad))
    }

    @Test fun `eight bit wav is rejected because soundpool needs pcm16`() {
        val good = File(raw, "kb_qingci_standard.wav").readBytes()
        // bits per sample is at offset 34 in the canonical 44-byte header
        val b = good.copyOf()
        b[34] = 8
        assertTrue(rejects(b))
    }
}
