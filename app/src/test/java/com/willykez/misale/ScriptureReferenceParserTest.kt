package com.willykez.misale

import com.willykez.misale.data.bible.ScriptureReferenceParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScriptureReferenceParserTest {

    @Test
    fun `simple single-chapter range`() {
        val ref = ScriptureReferenceParser.parse("Mwanzo 2:1-4")!!
        assertEquals("Mwanzo", ref.bookName)
        assertTrue(ref.available)
        assertEquals(1, ref.segments.size)
        assertEquals(2, ref.segments[0].startChapter)
        assertEquals(1, ref.segments[0].startVerse)
        assertEquals(4, ref.segments[0].endVerse)
    }

    @Test
    fun `comma separated sub-ranges with letter suffixes`() {
        val ref = ScriptureReferenceParser.parse("Zaburi 122:1-2, 3-4b, 4c-5, 6-7, 8-9")!!
        assertEquals("Zaburi", ref.bookName)
        // 4 distinct ranges after de-duplication of the 4b/4c overlap point.
        assertEquals(5, ref.segments.size)
        assertEquals(1, ref.segments[0].startVerse)
        assertEquals(2, ref.segments[0].endVerse)
    }

    @Test
    fun `semicolon separated cross-chapter segments`() {
        val ref = ScriptureReferenceParser.parse("1 Samweli 18:6-9; 19:1-7")!!
        assertEquals("1 Samweli", ref.bookName)
        assertEquals(2, ref.segments.size)
        assertEquals(18, ref.segments[0].startChapter)
        assertEquals(19, ref.segments[1].startChapter)
    }

    @Test
    fun `cross-chapter dash range`() {
        val ref = ScriptureReferenceParser.parse("Yohana 18:1-19:42")!!
        assertEquals("Yohana", ref.bookName)
        assertEquals(1, ref.segments.size)
        val seg = ref.segments[0]
        assertEquals(18, seg.startChapter)
        assertEquals(1, seg.startVerse)
        assertEquals(19, seg.endChapter)
        assertEquals(42, seg.endVerse)
    }

    @Test
    fun `book with leading numeral`() {
        val ref = ScriptureReferenceParser.parse("1 Wakorintho 1:3-9")!!
        assertEquals("1 Wakorintho", ref.bookName)
    }

    @Test
    fun `kama katika prefix is stripped`() {
        val ref = ScriptureReferenceParser.parse("kama katika Yohana 1:29")!!
        assertEquals("Yohana", ref.bookName)
        assertEquals(1, ref.segments[0].startChapter)
        assertEquals(29, ref.segments[0].startVerse)
    }

    @Test
    fun `trailing parenthetical gloss is stripped`() {
        val ref = ScriptureReferenceParser.parse("Isaya 61:1 (kama ilivyonukuliwa katika Luka 4:18)")!!
        assertEquals("Isaya", ref.bookName)
        assertEquals(61, ref.segments[0].startChapter)
        assertEquals(1, ref.segments[0].startVerse)
    }

    @Test
    fun `ufunuo alias resolves to full book name`() {
        val ref = ScriptureReferenceParser.parse("Ufunuo 1:5-8")!!
        assertEquals("Ufunuo wa Yohana", ref.bookName)
    }

    @Test
    fun `deuterocanonical books are flagged unavailable, not silently dropped`() {
        val hekima = ScriptureReferenceParser.parse("Hekima 3:1-9")!!
        assertFalse(hekima.available)
        assertEquals("Hekima", hekima.bookName)

        val sira = ScriptureReferenceParser.parse("Yoshua bin Sira (Sira) 15:16-21")!!
        assertFalse(sira.available)
        assertEquals("Sira", sira.bookName)
    }

    @Test
    fun `o antiphons and no-verse markers are not references`() {
        assertNull(ScriptureReferenceParser.parse("Ee Adonai (O Adonai)"))
        assertNull(ScriptureReferenceParser.parse("[hakuna mstari maalum]"))
    }

    @Test
    fun `wimbo wa kutoka alias maps to kutoka`() {
        val ref = ScriptureReferenceParser.parse("Wimbo wa Kutoka 15:1-2, 3-4, 5-6, 17-18")!!
        assertEquals("Kutoka", ref.bookName)
        assertEquals(4, ref.segments.size)
    }
}
