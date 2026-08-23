package com.willykez.misale.data.engine

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.Month

object SwahiliDateFormat {

    private val monthNames = mapOf(
        Month.JANUARY to "Januari", Month.FEBRUARY to "Februari", Month.MARCH to "Machi",
        Month.APRIL to "Aprili", Month.MAY to "Mei", Month.JUNE to "Juni",
        Month.JULY to "Julai", Month.AUGUST to "Agosti", Month.SEPTEMBER to "Septemba",
        Month.OCTOBER to "Oktoba", Month.NOVEMBER to "Novemba", Month.DECEMBER to "Desemba",
    )

    private val weekdayFull = mapOf(
        DayOfWeek.SUNDAY to "Jumapili", DayOfWeek.MONDAY to "Jumatatu",
        DayOfWeek.TUESDAY to "Jumanne", DayOfWeek.WEDNESDAY to "Jumatano",
        DayOfWeek.THURSDAY to "Alhamisi", DayOfWeek.FRIDAY to "Ijumaa",
        DayOfWeek.SATURDAY to "Jumamosi",
    )

    // Two-letter calendar-header codes, matching the Stitch prototype's
    // Mon-first week layout: J2 J3 J4 Al Ij Jm Jp
    private val weekdayShort = mapOf(
        DayOfWeek.MONDAY to "J2", DayOfWeek.TUESDAY to "J3", DayOfWeek.WEDNESDAY to "J4",
        DayOfWeek.THURSDAY to "Al", DayOfWeek.FRIDAY to "Ij", DayOfWeek.SATURDAY to "Jm",
        DayOfWeek.SUNDAY to "Jp",
    )

    fun monthName(month: Month): String = monthNames.getValue(month)

    fun weekdayName(dayOfWeek: DayOfWeek): String = weekdayFull.getValue(dayOfWeek)

    fun weekdayShortCode(dayOfWeek: DayOfWeek): String = weekdayShort.getValue(dayOfWeek)

    /** e.g. "Jumanne, 21 Januari 2025" */
    fun fullDate(date: LocalDate): String =
        "${weekdayName(date.dayOfWeek)}, ${date.dayOfMonth} ${monthName(date.month)} ${date.year}"

    /** e.g. "Januari 2025" */
    fun monthYear(date: LocalDate): String = "${monthName(date.month)} ${date.year}"

    /** e.g. "Machi 25" -- matches the "tarehe" format used throughout the JSON. */
    fun tareheOf(date: LocalDate): String = "${monthName(date.month)} ${date.dayOfMonth}"
}
