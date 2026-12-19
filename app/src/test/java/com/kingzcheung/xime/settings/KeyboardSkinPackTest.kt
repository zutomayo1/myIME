package com.kingzcheung.xime.settings

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class KeyboardSkinPackTest {
    private fun zipWith(name: String, text: String): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            zip.putNextEntry(ZipEntry(name))
            zip.write(text.toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        return out.toByteArray()
    }

    private fun rejects(block: () -> Unit): Boolean = try {
        block()
        false
    } catch (_: Exception) {
        true
    }

    @Test fun `round trip keeps every skin field`() {
        val doc = SkinPackDocument(name = "我的测试", outline = "capsule", material = "jelly",
            visualStyle = "original", specialAccent = true, keyShape = "square")
        val back = KeyboardSkinPack.readZip(zipWith("pack/nested/skin.json", KeyboardSkinPack.encode(doc)))
        assertEquals(doc, back)
    }

    @Test fun `defaults are flat classic rounded class panel`() {
        val back = KeyboardSkinPack.decode(KeyboardSkinPack.encode(SkinPackDocument()))
        assertEquals("classic", back.outline)
        assertEquals("flat", back.material)
        assertEquals("original", back.visualStyle)
        assertEquals(false, back.specialAccent)
        assertEquals("rounded", back.keyShape)
        assertEquals(KeyboardSkinPack.DEFAULT_NAME, back.name)
    }

    @Test fun `blank names fall back and unknown fields are ignored`() {
        val text = """{"format":"zuto-keyboard-skin","version":1,"name":"   ","outline":"capsule","futureField":123}"""
        val back = KeyboardSkinPack.decode(text)
        assertEquals(KeyboardSkinPack.DEFAULT_NAME, back.name)
        assertEquals("capsule", back.outline)
        assertEquals("flat", back.material)
    }

    @Test fun `bad format version enum and missing entry are rejected`() {
        assertTrue(rejects { KeyboardSkinPack.decode("not json") })
        assertTrue(rejects { KeyboardSkinPack.decode(KeyboardSkinPack.encode(SkinPackDocument(format = "other"))) })
        assertTrue(rejects { KeyboardSkinPack.decode(KeyboardSkinPack.encode(SkinPackDocument(version = 99))) })
        assertTrue(rejects { KeyboardSkinPack.decode(KeyboardSkinPack.encode(SkinPackDocument(material = "chrome"))) })
        assertTrue(rejects { KeyboardSkinPack.decode(KeyboardSkinPack.encode(SkinPackDocument(visualStyle = "mechanical"))) })
        assertTrue(rejects { KeyboardSkinPack.decode(KeyboardSkinPack.encode(SkinPackDocument(keyShape = "hex"))) })
        assertTrue(rejects { KeyboardSkinPack.readZip(zipWith("readme.txt", "hi")) })
    }
}
