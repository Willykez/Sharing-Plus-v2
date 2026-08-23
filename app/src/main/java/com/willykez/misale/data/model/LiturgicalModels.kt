package com.willykez.misale.data.model

import java.time.LocalDate

/** Sunday lectionary cycle. */
enum class SundayCycle { A, B, C }

/** Ferial (weekday) lectionary cycle used in Ordinary Time. */
enum class WeekdayCycle { I, II }

/** One tab's worth of reading content (e.g. "Somo la Kwanza" -> "Mwanzo 2:1-4"). */
data class ReadingTab(
    val key: String,
    val label: String,
    val reference: String
)

/** A single "Mass" worth of readings -- most days have exactly one group, but
 * days with more than one Mass formulary (Christmas, the Easter Vigil,
 * Pentecost, Christmas Eve) expose more than one. */
data class ReadingGroup(
    val label: String,
    val tabs: List<ReadingTab>,
    val note: String? = null
)

/** A saint / santoral entry for a fixed civil date. */
data class SaintDay(
    val tarehe: String,
    val jina: String,
    val daraja: String,
    val rangi: String,
    val wasifu: String
)

/** Fully resolved liturgical information for one calendar date, ready for the UI. */
data class DayLiturgy(
    val date: LocalDate,
    val season: String,
    val seasonLabel: String,
    val title: String,
    val subtitle: String?,
    val weekLabel: String?,
    val liturgicalColorKey: String,
    val sundayCycle: SundayCycle?,
    val weekdayCycle: WeekdayCycle?,
    val readingGroups: List<ReadingGroup>,
    val saint: SaintDay?,
    val rank: Int,
    val notes: List<String> = emptyList()
)

/** Lightweight summary used by the month calendar grid (avoids building full
 * reading groups for every day just to paint a color dot). */
data class DaySummary(
    val date: LocalDate,
    val liturgicalColorKey: String,
    val title: String,
    val rank: Int
)
