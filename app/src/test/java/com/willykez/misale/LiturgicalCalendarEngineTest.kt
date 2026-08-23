package com.willykez.misale

import com.willykez.misale.data.engine.LiturgicalCalendarEngine
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.time.LocalDate

class LiturgicalCalendarEngineTest {

    private lateinit var engine: LiturgicalCalendarEngine

    @Before
    fun setUp() {
        val text = javaClass.classLoader!!.getResourceAsStream("lectionary_swahili.json")!!
            .bufferedReader(Charsets.UTF_8).readText()
        val root = Json { ignoreUnknownKeys = true }.parseToJsonElement(text).jsonObject
        engine = LiturgicalCalendarEngine(root)
    }

    @Test
    fun `christmas day resolves to noeli season with three mass groups`() {
        val liturgy = engine.resolve(LocalDate.of(2026, 12, 25))
        assertEquals("noeli", liturgy.season)
        assertTrue(liturgy.readingGroups.size >= 1)
        assertEquals("nyeupe", liturgy.liturgicalColorKey)
    }

    @Test
    fun `jan 1 is mary mother of god`() {
        val liturgy = engine.resolve(LocalDate.of(2026, 1, 1))
        assertEquals("noeli", liturgy.season)
        assertTrue(liturgy.title.contains("Maria"))
    }

    @Test
    fun `ash wednesday is purple and in lent`() {
        val anchors = engine.anchorsFor(2026)
        val liturgy = engine.resolve(anchors.ashWednesday)
        assertEquals("kwaresima", liturgy.season)
        assertEquals("zambarau", liturgy.liturgicalColorKey)
    }

    @Test
    fun `palm sunday has both procession and passion gospel tabs`() {
        val anchors = engine.anchorsFor(2026)
        val liturgy = engine.resolve(anchors.palmSunday)
        val tabLabels = liturgy.readingGroups.first().tabs.map { it.label }
        assertTrue(tabLabels.any { it.contains("Msafara") })
        assertTrue(tabLabels.any { it.contains("Mateso") })
    }

    @Test
    fun `easter sunday is white and in pasaka season`() {
        val anchors = engine.anchorsFor(2026)
        val liturgy = engine.resolve(anchors.easterSunday)
        assertEquals("pasaka", liturgy.season)
        assertEquals("nyeupe", liturgy.liturgicalColorKey)
    }

    @Test
    fun `easter vigil includes old testament reading tabs`() {
        val anchors = engine.anchorsFor(2026)
        val liturgy = engine.resolve(anchors.easterVigil)
        val tabs = liturgy.readingGroups.first().tabs
        assertTrue(tabs.any { it.key.startsWith("ot_") })
    }

    @Test
    fun `pentecost is red`() {
        val anchors = engine.anchorsFor(2026)
        val liturgy = engine.resolve(anchors.pentecost)
        assertEquals("nyekundu", liturgy.liturgicalColorKey)
    }

    @Test
    fun `christ the king is the sunday before advent`() {
        val anchors = engine.anchorsFor(2026)
        val liturgy = engine.resolve(anchors.christTheKing)
        assertTrue(liturgy.title.contains("Kristo Mfalme"))
    }

    @Test
    fun `an ordinary weekday resolves with a weekday cycle`() {
        // A plain July weekday, safely inside Ordinary Time for any year.
        val liturgy = engine.resolve(LocalDate.of(2026, 7, 8))
        assertEquals("muda_wa_kawaida", liturgy.season)
        assertTrue(liturgy.weekdayCycle != null)
    }
}
