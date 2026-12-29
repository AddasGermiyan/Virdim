package com.virdim.zikir

import com.virdim.zikir.importer.TextBlockParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TextBlockParserTest {

    @Test
    fun uc_katman_ve_tekrar_ayrilir() {
        val text = "سُبْحَانَ اللهِ\nOkunuş: Sübhânallâh\nAnlam: Allah noksanlıklardan uzaktır\n33 defa"
        val block = TextBlockParser.parse(text, "Sabah").single().blocks.single()
        assertEquals("سُبْحَانَ اللهِ", block.arabic)
        assertEquals("Sübhânallâh", block.transliteration)
        assertEquals("Allah noksanlıklardan uzaktır", block.translation)
        assertEquals(33, block.repeatCount)
    }

    @Test
    fun basliklar_bolum_olusturur() {
        val sections = TextBlockParser.parse("# Sabah\nbir\n\niki\n# Akşam\nüç", "x")
        assertEquals(listOf("Sabah", "Akşam"), sections.map { it.title })
        assertEquals(listOf(2, 1), sections.map { it.blocks.size })
    }

    @Test
    fun ayirici_varsa_bos_satir_bloku_bolmez() {
        val blocks = TextBlockParser.parse("bir\n\niki\n---\nüç", "x").single().blocks
        assertEquals(2, blocks.size)
        assertEquals("bir\niki", blocks[0].translation)
    }

    @Test
    fun bos_metin_bos_liste_dondurur() {
        assertTrue(TextBlockParser.parse("  \r\n\n", "x").isEmpty())
    }
}
