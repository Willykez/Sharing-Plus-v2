package com.willykez.misale.data.engine

import java.time.DayOfWeek
import java.time.LocalDate

/** Movable-feast anchor dates for one civil year, per APP_LOGIC.md section 3. */
data class Anchors(
    val ashWednesday: LocalDate,
    val palmSunday: LocalDate,
    val holyThursday: LocalDate,
    val goodFriday: LocalDate,
    val easterVigil: LocalDate,
    val easterSunday: LocalDate,
    val ascension: LocalDate,
    val pentecost: LocalDate,
    val trinitySunday: LocalDate,
    val corpusChristi: LocalDate,
    val sacredHeart: LocalDate,
    val firstSundayAdvent: LocalDate,
    val christTheKing: LocalDate,
)

/** App-wide diocesan settings that shift a couple of anchor dates. */
data class DioceseSettings(
    /** If true, Ascension & Corpus Christi stay on their Thursday instead of
     * being transferred to the following Sunday (a handful of US provinces). */
    val keepThursdaySolemnities: Boolean = false,
    /** If true, treat Epiphany as always Jan 6 instead of the Sunday in
     * Jan 2-8 (matches many non-US dioceses). */
    val fixedEpiphanyJan6: Boolean = false,
)

object Computus {

    /** Anonymous Gregorian / Meeus algorithm for the date of Easter Sunday. */
    fun easterSunday(year: Int): LocalDate {
        val a = year % 19
        val b = year / 100
        val c = year % 100
        val d = b / 4
        val e = b % 4
        val f = (b + 8) / 25
        val g = (b - f + 1) / 3
        val h = (19 * a + b - d - g + 15) % 30
        val i = c / 4
        val k = c % 4
        val l = (32 + 2 * e + 2 * i - h - k) % 7
        val m = (a + 11 * h + 22 * l) / 451
        val month = (h + l - 7 * m + 114) / 31
        val day = ((h + l - 7 * m + 114) % 31) + 1
        return LocalDate.of(year, month, day)
    }

    /** Sunday in [Nov 27, Dec 3] -- the Sunday closest to Nov 30. */
    fun firstAdventSunday(year: Int): LocalDate {
        var d = LocalDate.of(year, 11, 27)
        while (d.dayOfWeek != DayOfWeek.SUNDAY) d = d.plusDays(1)
        return d
    }

    fun computeAnchors(year: Int, settings: DioceseSettings = DioceseSettings()): Anchors {
        val easter = easterSunday(year)
        val advent1 = firstAdventSunday(year)
        val ascensionThu = easter.plusDays(39)
        val corpusThu = easter.plusDays(60)
        return Anchors(
            ashWednesday = easter.minusDays(46),
            palmSunday = easter.minusDays(7),
            holyThursday = easter.minusDays(3),
            goodFriday = easter.minusDays(2),
            easterVigil = easter.minusDays(1),
            easterSunday = easter,
            ascension = if (settings.keepThursdaySolemnities) ascensionThu else easter.plusDays(42),
            pentecost = easter.plusDays(49),
            trinitySunday = easter.plusDays(56),
            corpusChristi = if (settings.keepThursdaySolemnities) corpusThu else easter.plusDays(63),
            sacredHeart = easter.plusDays(68),
            firstSundayAdvent = advent1,
            christTheKing = advent1.minusDays(7),
        )
    }

    /** Epiphany: Sunday in [Jan 2, Jan 8] (US/most-diocese default), or a
     * fixed Jan 6 when [fixedJan6] is set. [januaryYear] is the calendar
     * year in which January falls (i.e. the year *after* the related Dec 25). */
    fun epiphanyDate(januaryYear: Int, fixedJan6: Boolean): LocalDate {
        if (fixedJan6) return LocalDate.of(januaryYear, 1, 6)
        var d = LocalDate.of(januaryYear, 1, 2)
        while (d.dayOfWeek != DayOfWeek.SUNDAY) d = d.plusDays(1)
        return d
    }

    /** Baptism of the Lord: the Sunday after Epiphany, EXCEPT when Epiphany
     * itself falls on Jan 7 or 8 -- then it moves to the following Monday. */
    fun baptismOfLordDate(januaryYear: Int, fixedJan6: Boolean): LocalDate {
        val epiphany = epiphanyDate(januaryYear, fixedJan6)
        return if (epiphany.dayOfMonth >= 7) epiphany.plusDays(1) else epiphany.plusDays(7)
    }

    /** The single Sunday between Dec 26-31 (Holy Family), or Dec 30 if
     * Christmas Day itself was a Sunday. [decYear] is the year of Dec 25. */
    fun holyFamilySunday(decYear: Int): LocalDate {
        val christmas = LocalDate.of(decYear, 12, 25)
        if (christmas.dayOfWeek == DayOfWeek.SUNDAY) return LocalDate.of(decYear, 12, 30)
        var d = LocalDate.of(decYear, 12, 26)
        while (d.dayOfWeek != DayOfWeek.SUNDAY) d = d.plusDays(1)
        return d
    }
}

/** Maps a [DayOfWeek] to the English 3-letter "siku" abbreviation used as a
 * key throughout the bundled JSON (Mon..Sat -- Sunday is never used as a
 * weekday-array key since Sundays always resolve via a *_mwaka_X sibling). */
fun DayOfWeek.jsonSikuAbbrev(): String = when (this) {
    DayOfWeek.MONDAY -> "Mon"
    DayOfWeek.TUESDAY -> "Tue"
    DayOfWeek.WEDNESDAY -> "Wed"
    DayOfWeek.THURSDAY -> "Thu"
    DayOfWeek.FRIDAY -> "Fri"
    DayOfWeek.SATURDAY -> "Sat"
    DayOfWeek.SUNDAY -> "Sun"
}
