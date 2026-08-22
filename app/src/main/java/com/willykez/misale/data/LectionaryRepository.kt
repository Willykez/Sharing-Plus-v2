package com.willykez.misale.data

import android.content.Context
import com.willykez.misale.core.LiturgicalColor
import com.willykez.misale.core.LiturgicalDayResolver
import com.willykez.misale.core.Reading
import com.willykez.misale.core.RegionSettings
import com.willykez.misale.core.ResolvedDay
import com.willykez.misale.core.Saint
import com.willykez.misale.core.Season
import com.willykez.misale.core.SwahiliDate
import java.time.LocalDate

/** Everything the UI needs to render a single day. */
data class DayResult(
    val resolved: ResolvedDay,
    val readings: List<Reading>,
    val optionalMemorial: Saint?
)

/** One of the twelve fixed-civil-date entries in `sikukuu_maalum`. As of this data revision the
 *  `readings.day` column is NULL for the whole table (a change from the previous bundle, which
 *  carried e.g. "Agosti 15" there) — the civil date now has to be supplied by the app itself, so
 *  this list is the single source of truth for it. Dates cross-checked against the Roman Rite
 *  General Calendar. */
private data class FixedSolemnity(
    val periodKey: String,
    val month: Int,
    val day: Int,
    val entryKeyAllowlist: List<String>? = null // null = take every row for this period_key
)

private val FIXED_SOLEMNITIES = listOf(
    FixedSolemnity("kutolewa_hekaluni_bwana", 2, 2),                    // Presentation of the Lord
    FixedSolemnity("yosefu_bwana_arusi_wa_bikira_maria", 3, 19),        // St Joseph
    FixedSolemnity("tangazo_la_bwana", 3, 25),                          // Annunciation
    FixedSolemnity("kuzaliwa_yohana_mbatizaji", 6, 24),                 // Birth of John the Baptist
    FixedSolemnity("petro_na_paulo_mitume", 6, 29),                     // Peter & Paul
    FixedSolemnity("kubadilika_sura_kwa_bwana", 8, 6),                  // Transfiguration (year-split Gospel)
    FixedSolemnity("kupalizwa_bikira_maria_mbinguni", 8, 15, listOf("siku")), // Assumption — main-day Mass only
    FixedSolemnity("kuinuliwa_msalaba_mtakatifu", 9, 14),               // Exaltation of the Holy Cross
    FixedSolemnity("watakatifu_wote", 11, 1),                           // All Saints
    FixedSolemnity("wafu_wote", 11, 2),                                 // All Souls
    FixedSolemnity("kuwekwa_wakfu_kanisa_kuu_la_laterano", 11, 9),      // Dedication of St John Lateran
    FixedSolemnity("mimba_takatifu_ya_bikira_maria", 12, 8)             // Immaculate Conception
)

class LectionaryRepository(context: Context) {

    private val dao = LectionaryDao(DatabaseProvider.get(context.applicationContext))

    fun getForDate(date: LocalDate, region: RegionSettings): DayResult {
        val seasonal = LiturgicalDayResolver.resolveSeasonal(date, region)
        val skipSaints = LiturgicalDayResolver.skipsSaintMemorials(date, seasonal.season)
        val fullDate = SwahiliDate.full(date)

        // Sikukuu Kuu solemnities (ngazi 2/4 in daraja_precedence) beat everything except the
        // proper-of-time days already handled directly by season resolution — see
        // LiturgicalDayResolver.blocksSolemnityOverride for exactly which days those are.
        val fixedMatch = FIXED_SOLEMNITIES.firstOrNull { it.month == date.monthValue && it.day == date.dayOfMonth }
        if (fixedMatch != null && !LiturgicalDayResolver.blocksSolemnityOverride(date, seasonal.season)) {
            val rows = dao.sikukuuFixedReadings(fixedMatch.periodKey, seasonal.cycleYear ?: "A", fixedMatch.entryKeyAllowlist)
            if (rows.isNotEmpty()) {
                val overridden = seasonal.copy(
                    season = Season.SIKUKUU_MAALUM,
                    periodKey = fixedMatch.periodKey,
                    label = prettyLabel(fixedMatch.periodKey),
                    entryKeys = rows.mapNotNull { it.entryKey },
                    color = LiturgicalColor.NYEUPE
                )
                return DayResult(overridden, rows, findOptionalMemorial(fullDate, skipSaints))
            }
        }

        // An obligatory memorial/feast changes the day's identity (name + colour) but this
        // dataset has no "Common of Saints" text bank, so the underlying seasonal readings are kept —
        // exactly the fallback APP_LOGIC.md §9 recommends for any kalenda_ya_watakatifu lookup miss,
        // applied here even on a hit, since there's no proper text to substitute.
        var resolvedDay = seasonal
        if (!skipSaints) {
            val saintHits = dao.saintFor(fullDate)
            val obligatory = saintHits.firstOrNull { it.daraja != "Kumbukumbu ya Hiari" }
            if (obligatory != null) {
                resolvedDay = seasonal.copy(
                    overridingSaint = obligatory,
                    color = LiturgicalColor.fromSwahili(obligatory.rangi)
                )
            }
        }

        val readings = dao.readings(seasonal.season.key, seasonal.periodKey, seasonal.entryKeys, seasonal.dayFilter)
        return DayResult(resolvedDay, readings, findOptionalMemorial(fullDate, skipSaints))
    }

    private fun findOptionalMemorial(fullDate: String, skipSaints: Boolean): Saint? {
        if (skipSaints) return null
        return dao.saintFor(fullDate).firstOrNull { it.daraja == "Kumbukumbu ya Hiari" }
    }

    fun allSaints(): List<Saint> = dao.allSaints()

    /** Pentecost Vigil's default first reading + the three alternates, offered as a picker. */
    fun pentecostVigilAlternates(): List<Reading> =
        dao.readings("pasaka", "pentekoste", listOf("vigilia", "vigilia_chaguo_1", "vigilia_chaguo_2", "vigilia_chaguo_3"))

    /** Pentecost Day Mass optional Second-Reading/Gospel substitutions for Years B & C. */
    fun pentecostDayOptional(cycle: String): List<Reading> =
        if (cycle == "B" || cycle == "C") dao.readings("pasaka", "pentekoste", listOf("siku_hiari_mwaka_$cycle")) else emptyList()

    /** A short Swahili explanation of when/why today's liturgical colour is used, from `rangi_za_liturujia`. */
    fun colorDescription(color: LiturgicalColor): String? = dao.colorDescription(color.dataKey)

    private fun prettyLabel(periodKey: String): String = periodKey
        .replace('_', ' ')
        .replaceFirstChar { it.uppercase() }
}
