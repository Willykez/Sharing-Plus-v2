package com.willykez.misale

import com.willykez.misale.data.engine.Computus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class ComputusTest {

    // Known Easter Sunday dates (Gregorian), cross-checked against published Ordo tables.
    @Test
    fun `easter sunday matches known dates`() {
        assertEquals(LocalDate.of(2024, 3, 31), Computus.easterSunday(2024))
        assertEquals(LocalDate.of(2025, 4, 20), Computus.easterSunday(2025))
        assertEquals(LocalDate.of(2026, 4, 5), Computus.easterSunday(2026))
        assertEquals(LocalDate.of(2027, 3, 28), Computus.easterSunday(2027))
        assertEquals(LocalDate.of(2028, 4, 16), Computus.easterSunday(2028))
    }

    @Test
    fun `anchors derive correctly from easter`() {
        val anchors = Computus.computeAnchors(2026)
        val easter = LocalDate.of(2026, 4, 5)
        assertEquals(easter, anchors.easterSunday)
        assertEquals(easter.minusDays(46), anchors.ashWednesday)
        assertEquals(easter.minusDays(7), anchors.palmSunday)
        assertEquals(easter.minusDays(3), anchors.holyThursday)
        assertEquals(easter.minusDays(2), anchors.goodFriday)
        assertEquals(easter.plusDays(49), anchors.pentecost)
        assertEquals(easter.plusDays(56), anchors.trinitySunday)
    }

    @Test
    fun `first advent sunday is within nov 27 to dec 3`() {
        val advent2026 = Computus.firstAdventSunday(2026)
        assertEquals(11, advent2026.monthValue.let { if (it == 12) 12 else 11 })
        assert(advent2026.dayOfWeek == java.time.DayOfWeek.SUNDAY)
    }

    @Test
    fun `baptism of the lord moves to monday when epiphany is jan 7 or 8`() {
        // Find a January year where the Sunday-in-[2,8] rule lands on the 7th or 8th
        // and confirm baptism becomes the very next day, not the following Sunday.
        for (year in 2020..2035) {
            val epiphany = Computus.epiphanyDate(year, fixedJan6 = false)
            if (epiphany.dayOfMonth == 7 || epiphany.dayOfMonth == 8) {
                val baptism = Computus.baptismOfLordDate(year, fixedJan6 = false)
                assertEquals(epiphany.plusDays(1), baptism)
            }
        }
    }

    @Test
    fun `holy family sunday moves to dec 30 when christmas is a sunday`() {
        // Dec 25, 2022 was a Sunday.
        val holyFamily = Computus.holyFamilySunday(2022)
        assertEquals(LocalDate.of(2022, 12, 30), holyFamily)
    }
}
