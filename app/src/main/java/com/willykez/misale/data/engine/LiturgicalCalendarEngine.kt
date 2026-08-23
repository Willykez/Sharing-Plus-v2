package com.willykez.misale.data.engine

import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.model.ReadingGroup
import com.willykez.misale.data.model.ReadingTab
import com.willykez.misale.data.model.SaintDay
import com.willykez.misale.data.model.SundayCycle
import com.willykez.misale.data.model.WeekdayCycle
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import java.time.DayOfWeek
import java.time.LocalDate

/**
 * Resolves "what are today's readings?" for any [LocalDate], following the
 * algorithm documented in APP_LOGIC.md (bundled alongside the source data):
 *   1. Compute movable anchors for the civil year (Computus).
 *   2. Determine the liturgical season.
 *   3. Resolve the specific period/entry within that season.
 *   4. Resolve the Sunday (A/B/C) or Weekday (I/II) reading cycle.
 *   5. Apply the data-driven precedence table for fixed-date overrides.
 *   6. Build the reading tabs from the resolved JSON leaf object(s).
 *
 * Known, documented simplifications (see README "Known limitations"):
 *   - Ascension/Corpus Christi transfer and Epiphany-fixed-date are exposed
 *     via [DioceseSettings] but default to the common US practice.
 *   - `kalenda_ya_watakatifu` observances are only surfaced on plain
 *     Ordinary Time weekdays, matching this dataset's own precedence table
 *     (ngazi 1-3 seasons already outrank every santoral entry outright).
 *   - The rare "Second Sunday after Christmas" is not resolved (see
 *     APP_LOGIC.md §1, majilio/noeli notes) since almost every diocese
 *     transfers Epiphany to Sunday, which structurally prevents it.
 */
class LiturgicalCalendarEngine(
    private val root: JsonObject,
    private val settings: DioceseSettings = DioceseSettings(),
) {

    private val majilio = root.obj("majilio")
    private val noeli = root.obj("noeli")
    private val kwaresima = root.obj("kwaresima")
    private val pasaka = root.obj("pasaka")
    private val mudaWaKawaida = root.obj("muda_wa_kawaida")
    private val sikukuuMaalum = root.obj("sikukuu_maalum")
    private val watakatifu = root.arr("kalenda_ya_watakatifu")
    private val mizunguko = root.obj("mizunguko_ya_miaka")

    private val sikukuuColorOverrides = mapOf(
        "kutolewa_hekaluni_bwana" to "nyeupe",
        "yosefu_bwana_arusi_wa_bikira_maria" to "nyeupe",
        "tangazo_la_bwana" to "nyeupe",
        "kuzaliwa_yohane_mbatizaji" to "nyeupe",
        "petro_na_paulo_mitume" to "nyekundu",
        "kubadilika_sura_kwa_bwana" to "nyeupe",
        "kupalizwa_bikira_maria_mbinguni" to "nyeupe",
        "kuinuliwa_msalaba_mtakatifu" to "nyekundu",
        "watakatifu_wote" to "nyeupe",
        "wafu_wote" to "zambarau",
        "kuwekwa_wakfu_kanisa_kuu_la_laterano" to "nyeupe",
        "mimba_takatifu_ya_bikira_maria" to "nyeupe",
    )

    private val sikukuuTitles = mapOf(
        "kutolewa_hekaluni_bwana" to "Kutolewa kwa Bwana Hekaluni",
        "yosefu_bwana_arusi_wa_bikira_maria" to "Yosefu, Bwana Arusi wa Bikira Maria",
        "tangazo_la_bwana" to "Tangazo la Bwana",
        "kuzaliwa_yohane_mbatizaji" to "Kuzaliwa kwa Yohane Mbatizaji",
        "petro_na_paulo_mitume" to "Petro na Paulo, Mitume",
        "kubadilika_sura_kwa_bwana" to "Kubadilika Sura kwa Bwana",
        "kupalizwa_bikira_maria_mbinguni" to "Kupalizwa kwa Bikira Maria Mbinguni",
        "kuinuliwa_msalaba_mtakatifu" to "Kuinuliwa kwa Msalaba Mtakatifu",
        "watakatifu_wote" to "Watakatifu Wote",
        "wafu_wote" to "Wafu Wote",
        "kuwekwa_wakfu_kanisa_kuu_la_laterano" to "Kuwekwa Wakfu kwa Kanisa Kuu la Laterano",
        "mimba_takatifu_ya_bikira_maria" to "Mimba Takatifu ya Bikira Maria",
    )

    fun anchorsFor(year: Int): Anchors = Computus.computeAnchors(year, settings)

    // ---------------------------------------------------------------- cycles

    private fun sundayCycleFor(liturgicalYear: Int): SundayCycle {
        val fromTable = mizunguko?.obj("mzunguko_wa_dominika")?.str(liturgicalYear.toString())
        val label = fromTable ?: run {
            // Extrapolate: table confirms liturgical year 2026 = Cycle A (repeats A,B,C).
            val offset = ((liturgicalYear - 2026) % 3 + 3) % 3
            listOf("A", "B", "C")[offset]
        }
        return SundayCycle.valueOf(label)
    }

    private fun weekdayCycleFor(civilYear: Int): WeekdayCycle {
        val fromTable = mizunguko?.obj("mzunguko_wa_wiki")?.str(civilYear.toString())
        val label = fromTable ?: if (civilYear % 2 == 0) "II" else "I"
        return WeekdayCycle.valueOf(label)
    }

    /** The "liturgical year" a date belongs to: bumps forward once Advent starts. */
    private fun liturgicalYearFor(date: LocalDate, anchors: Anchors): Int =
        if (!date.isBefore(anchors.firstSundayAdvent)) date.year + 1 else date.year

    // --------------------------------------------------------------- season

    private enum class Season { MAJILIO, NOELI, KWARESIMA, PASAKA, KAWAIDA }

    private fun detectSeason(date: LocalDate, anchors: Anchors): Season {
        if (isInChristmasWindow(date)) return Season.NOELI
        if ((date.month.value == 11 || date.month.value == 12) &&
            !date.isBefore(anchors.firstSundayAdvent) &&
            !date.isAfter(LocalDate.of(anchors.firstSundayAdvent.year, 12, 24))
        ) return Season.MAJILIO
        val holyWednesday = anchors.holyThursday.minusDays(1)
        if (!date.isBefore(anchors.ashWednesday) && !date.isAfter(holyWednesday)) return Season.KWARESIMA
        if (!date.isBefore(anchors.holyThursday) && !date.isAfter(anchors.pentecost)) return Season.PASAKA
        return Season.KAWAIDA
    }

    private fun isInChristmasWindow(date: LocalDate): Boolean {
        val januaryYear = if (date.month.value == 12) date.year + 1 else date.year
        if (date.month.value != 12 && date.month.value != 1) return false
        if (date.month.value == 12 && date.dayOfMonth < 25) return false
        val baptism = Computus.baptismOfLordDate(januaryYear, settings.fixedEpiphanyJan6)
        return !date.isAfter(baptism)
    }

    // ---------------------------------------------------------------- entry

    fun resolve(date: LocalDate): DayLiturgy {
        val anchors = anchorsFor(date.year)
        val season = detectSeason(date, anchors)
        val liturgicalYear = liturgicalYearFor(date, anchors)
        val sundayCycle = sundayCycleFor(liturgicalYear)
        val weekdayCycle = weekdayCycleFor(date.year)

        return when (season) {
            Season.MAJILIO -> resolveMajilio(date, anchors, sundayCycle)
            Season.NOELI -> resolveNoeli(date, anchors, sundayCycle)
            Season.KWARESIMA -> resolveKwaresima(date, anchors, sundayCycle, weekdayCycle)
            Season.PASAKA -> resolvePasaka(date, anchors, sundayCycle)
            Season.KAWAIDA -> resolveKawaida(date, anchors, sundayCycle, weekdayCycle)
        }
    }

    /** Lightweight variant used by the calendar month grid (color + title only). */
    fun resolveSummary(date: LocalDate): com.willykez.misale.data.model.DaySummary {
        val full = resolve(date)
        return com.willykez.misale.data.model.DaySummary(
            date = date,
            liturgicalColorKey = full.liturgicalColorKey,
            title = full.title,
            rank = full.rank,
        )
    }

    // -------------------------------------------------------------- majilio

    private fun resolveMajilio(date: LocalDate, anchors: Anchors, cycle: SundayCycle): DayLiturgy {
        majilio ?: return fallback(date, "majilio")
        val dec17to24 = majilio.arr("desemba_17_hadi_24")
        if (date.month.value == 12 && date.dayOfMonth in 17..24) {
            val needle = if (date.dayOfMonth == 24) "Des 24" else "Des ${date.dayOfMonth}"
            val leaf = dec17to24?.findByTareheContains(needle)
            val groups = mutableListOf<ReadingGroup>()
            if (leaf != null) groups += ReadingGroup("Des ${date.dayOfMonth}", buildReadingTabs(leaf, cycle))
            if (date.dayOfMonth == 24) {
                noeli?.obj("usiku_wa_krismasi_vigilia")?.let {
                    groups += ReadingGroup("Vigilia ya Krismasi (Jioni)", buildReadingTabs(it, cycle))
                }
            }
            return DayLiturgy(
                date = date, season = "majilio", seasonLabel = "Majilio",
                title = "Majilio — Desemba ${date.dayOfMonth}",
                subtitle = "Wiki ya Nne ya Majilio", weekLabel = null,
                liturgicalColorKey = "zambarau", sundayCycle = cycle, weekdayCycle = null,
                readingGroups = groups.ifEmpty { listOf(emptyGroup()) },
                saint = null, rank = 3,
            )
        }

        val weekIndex = ((java.time.temporal.ChronoUnit.DAYS.between(anchors.firstSundayAdvent, date) / 7) + 1)
            .toInt().coerceIn(1, 4)
        val weekKey = "wiki_%02d".format(weekIndex)
        val weekObj = majilio.obj(weekKey)
        val isGaudete = weekIndex == 3 && date.dayOfWeek == DayOfWeek.SUNDAY

        val leaf = if (date.dayOfWeek == DayOfWeek.SUNDAY) {
            weekObj?.obj("dominika_mwaka_${cycle.name}")
        } else {
            weekObj?.arr("siku_za_wiki")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
        }

        val title = if (date.dayOfWeek == DayOfWeek.SUNDAY) "Jumapili ya $weekIndex ya Majilio" else "Wiki ya $weekIndex ya Majilio"
        return DayLiturgy(
            date = date, season = "majilio", seasonLabel = "Majilio",
            title = title, subtitle = SwahiliDateFormat.weekdayName(date.dayOfWeek),
            weekLabel = "Wiki ya $weekIndex ya Majilio",
            liturgicalColorKey = if (isGaudete) "waridi" else "zambarau",
            sundayCycle = cycle, weekdayCycle = null,
            readingGroups = listOf(ReadingGroup("Masomo ya Leo", leaf?.let { buildReadingTabs(it, cycle) } ?: emptyList())),
            saint = null, rank = if (date.dayOfWeek == DayOfWeek.SUNDAY) 2 else 8,
        )
    }

    // ---------------------------------------------------------------- noeli

    // Anchors aren't needed here (Christmas boundaries are self-computed from
    // the date directly) -- kept as a parameter so all five season resolvers
    // share one uniform signature, called identically from resolve().
    @Suppress("UNUSED_PARAMETER")
    private fun resolveNoeli(date: LocalDate, anchors: Anchors, cycle: SundayCycle): DayLiturgy {
        noeli ?: return fallback(date, "noeli")
        val decYear = if (date.month.value == 12) date.year else date.year - 1
        val januaryYear = decYear + 1
        val epiphany = Computus.epiphanyDate(januaryYear, settings.fixedEpiphanyJan6)
        val baptism = Computus.baptismOfLordDate(januaryYear, settings.fixedEpiphanyJan6)
        val holyFamily = Computus.holyFamilySunday(decYear)

        fun result(title: String, groups: List<ReadingGroup>, color: String = "nyeupe", rank: Int = 1) = DayLiturgy(
            date = date, season = "noeli", seasonLabel = "Noeli",
            title = title, subtitle = null, weekLabel = null,
            liturgicalColorKey = color, sundayCycle = cycle, weekdayCycle = null,
            readingGroups = groups.ifEmpty { listOf(emptyGroup()) }, saint = null, rank = rank,
        )

        if (date.month.value == 12 && date.dayOfMonth == 25) {
            val mchana = noeli.obj("mchana")
            val manane = noeli.obj("usiku_wa_manane")
            val alfajiri = noeli.obj("alfajiri")
            val groups = listOfNotNull(
                mchana?.let { ReadingGroup("Misa ya Mchana", buildReadingTabs(it, cycle)) },
                manane?.let { ReadingGroup("Misa ya Usiku wa Manane", buildReadingTabs(it, cycle)) },
                alfajiri?.let { ReadingGroup("Misa ya Alfajiri", buildReadingTabs(it, cycle)) },
            )
            return result("Noeli — Sikukuu ya Kuzaliwa kwa Bwana", groups, rank = 1)
        }

        if (date == holyFamily) {
            val leaf = noeli.obj("familia_takatifu")?.obj("mwaka_${cycle.name}")
            return result("Familia Takatifu", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 5)
        }

        if (date.month.value == 12 && date.dayOfMonth in 26..31) {
            val leaf = noeli.arr("oktava")?.findByTareheContains("Des ${date.dayOfMonth}")
            return result(leaf?.str("tarehe") ?: "Oktava ya Noeli", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }

        if (date.month.value == 1 && date.dayOfMonth == 1) {
            val leaf = noeli.obj("maria_mama_wa_mungu")
            return result("Maria Mama wa Mungu", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }

        if (date.month.value == 1 && date.dayOfMonth in 2..5 && date.isBefore(epiphany)) {
            val leaf = noeli.arr("oktava")?.findByTareheContains("Jan ${date.dayOfMonth}")
            return result(leaf?.str("tarehe") ?: "Oktava ya Noeli", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }

        if (date == epiphany) {
            val leaf = noeli.obj("epifania")
            return result("Epifania ya Bwana", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }

        if (date == baptism) {
            val leaf = noeli.obj("ubatizo_wa_bwana")?.obj("mwaka_${cycle.name}")
            return result("Ubatizo wa Bwana", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }

        // Weekdays strictly between Epiphany and Baptism.
        val leaf = noeli.arr("baada_ya_epifania")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
        return result("Baada ya Epifania", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
    }

    // ----------------------------------------------------------- kwaresima

    private fun resolveKwaresima(date: LocalDate, anchors: Anchors, cycle: SundayCycle, weekdayCycle: WeekdayCycle): DayLiturgy {
        kwaresima ?: return fallback(date, "kwaresima")

        fun result(title: String, subtitle: String?, groups: List<ReadingGroup>, color: String = "zambarau", rank: Int = 3) = DayLiturgy(
            date = date, season = "kwaresima", seasonLabel = "Kwaresima",
            title = title, subtitle = subtitle, weekLabel = null,
            liturgicalColorKey = color, sundayCycle = cycle, weekdayCycle = weekdayCycle,
            readingGroups = groups.ifEmpty { listOf(emptyGroup()) }, saint = null, rank = rank,
        )

        if (date == anchors.ashWednesday) {
            val leaf = kwaresima.obj("jumatano_ya_majivu")
            return result("Jumatano ya Majivu", null, leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 2)
        }
        if (date.isAfter(anchors.ashWednesday) && date < anchors.ashWednesday.plusDays(4)) {
            val leaf = kwaresima.arr("baada_ya_majivu")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
            return result("Baada ya Jumatano ya Majivu", SwahiliDateFormat.weekdayName(date.dayOfWeek), leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList())
        }
        if (date == anchors.palmSunday) {
            val leaf = kwaresima.obj("dominika_ya_matawi")?.obj("mwaka_${cycle.name}")
            return result("Jumapili ya Matawi", "Kuingia kwa Bwana Yerusalemu", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), color = "nyekundu", rank = 2)
        }
        if (date.isAfter(anchors.palmSunday) && date.isBefore(anchors.holyThursday)) {
            val leaf = kwaresima.arr("wiki_takatifu")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
            return result("Wiki Takatifu", SwahiliDateFormat.weekdayName(date.dayOfWeek), leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 2)
        }

        val firstSundayLent = anchors.ashWednesday.plusDays(4)
        val weekIndex = ((java.time.temporal.ChronoUnit.DAYS.between(firstSundayLent, date) / 7) + 1).toInt().coerceIn(1, 5)
        val weekKey = "wiki_%02d".format(weekIndex)
        val weekObj = kwaresima.obj(weekKey)
        val isLaetare = weekIndex == 4 && date.dayOfWeek == DayOfWeek.SUNDAY

        val leaf = if (date.dayOfWeek == DayOfWeek.SUNDAY) {
            weekObj?.obj("dominika_mwaka_${cycle.name}")
        } else {
            weekObj?.arr("siku_za_wiki")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
        }
        val title = if (date.dayOfWeek == DayOfWeek.SUNDAY) "Jumapili ya $weekIndex ya Kwaresima" else "Wiki ya $weekIndex ya Kwaresima"
        return result(
            title, SwahiliDateFormat.weekdayName(date.dayOfWeek),
            listOf(ReadingGroup("Masomo ya Leo", leaf?.let { buildReadingTabs(it, cycle) } ?: emptyList())),
            color = if (isLaetare) "waridi" else "zambarau",
            rank = if (date.dayOfWeek == DayOfWeek.SUNDAY) 2 else 3,
        )
    }

    // -------------------------------------------------------------- pasaka

    private fun resolvePasaka(date: LocalDate, anchors: Anchors, cycle: SundayCycle): DayLiturgy {
        pasaka ?: return fallback(date, "pasaka")

        fun result(title: String, groups: List<ReadingGroup>, color: String = "nyeupe", rank: Int = 1) = DayLiturgy(
            date = date, season = "pasaka", seasonLabel = "Pasaka",
            title = title, subtitle = null, weekLabel = null,
            liturgicalColorKey = color, sundayCycle = cycle, weekdayCycle = null,
            readingGroups = groups.ifEmpty { listOf(emptyGroup()) }, saint = null, rank = rank,
        )

        val jkt = pasaka.obj("juma_kuu_takatifu")
        if (date == anchors.holyThursday) {
            val leaf = jkt?.obj("alhamisi_kuu")
            return result("Alhamisi Kuu — Misa ya Karamu ya Bwana", leaf?.let { listOf(ReadingGroup("Misa ya Jioni", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }
        if (date == anchors.goodFriday) {
            val leaf = jkt?.obj("ijumaa_kuu")
            return result("Ijumaa Kuu — Mateso ya Bwana", leaf?.let { listOf(ReadingGroup("Ibada ya Mateso", buildReadingTabs(it, cycle))) } ?: emptyList(), color = "nyekundu", rank = 1)
        }
        if (date == anchors.easterVigil) {
            val vigil = jkt?.obj("vigilia_ya_pasaka")
            val tabs = mutableListOf<ReadingTab>()
            vigil?.arr("masomo_ya_agano_la_kale")?.forEachIndexed { idx, el ->
                val o = el.asObjOrNull() ?: return@forEachIndexed
                val n = o.str("namba") ?: (idx + 1).toString()
                o.str("SOMO")?.let { tabs += ReadingTab("ot_${idx}_somo", "Somo la $n", it) }
                o.str("WIMBO")?.let { tabs += ReadingTab("ot_${idx}_wimbo", "Wimbo — Somo $n", it) }
            }
            vigil?.let { tabs += buildReadingTabs(it, cycle) }
            return result("Vigilia ya Pasaka", listOf(ReadingGroup("Vigilia ya Usiku", tabs)), rank = 1)
        }
        if (date == anchors.easterSunday) {
            val leaf = pasaka.obj("dominika_ya_ufufuo")
            return result("Dominika ya Ufufuo wa Bwana", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }
        if (date.isAfter(anchors.easterSunday) && date < anchors.easterSunday.plusDays(7)) {
            val leaf = pasaka.arr("oktava")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
            return result("Oktava ya Pasaka", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }
        if (date == anchors.ascension) {
            val leaf = pasaka.obj("kupaa_kwa_bwana")?.obj("mwaka_${cycle.name}")
            return result("Kupaa kwa Bwana Mbinguni", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), rank = 1)
        }
        if (date == anchors.pentecost) {
            val pent = pasaka.obj("pentekoste")
            val siku = pent?.obj("siku")
            val vigilia = pent?.obj("vigilia")
            val groups = listOfNotNull(
                siku?.let { ReadingGroup("Siku ya Pentekoste", buildReadingTabs(it, cycle)) },
                vigilia?.let { ReadingGroup("Vigilia ya Pentekoste (Jioni)", buildReadingTabs(it, cycle)) },
            )
            return result("Pentekoste", groups, color = "nyekundu", rank = 1)
        }

        val weekIndex = ((java.time.temporal.ChronoUnit.DAYS.between(anchors.easterSunday, date) / 7) + 1).toInt()
        val periodKey = when (weekIndex) {
            2 -> "wiki_02_huruma_ya_mungu"; 3 -> "wiki_03"; 4 -> "wiki_04_mchungaji_mwema"
            5 -> "wiki_05"; 6 -> "wiki_06"; 7 -> "wiki_07"; else -> "wiki_07"
        }
        val weekObj = pasaka.obj(periodKey)
        val leaf = if (date.dayOfWeek == DayOfWeek.SUNDAY) {
            weekObj?.obj("mwaka_${cycle.name}")
        } else {
            weekObj?.arr("siku_za_wiki")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
        }
        val title = if (date.dayOfWeek == DayOfWeek.SUNDAY) "Jumapili ya $weekIndex ya Pasaka" else "Wiki ya $weekIndex ya Pasaka"
        return result(title, listOf(ReadingGroup("Masomo ya Leo", leaf?.let { buildReadingTabs(it, cycle) } ?: emptyList())), rank = if (date.dayOfWeek == DayOfWeek.SUNDAY) 2 else 8)
    }

    // ------------------------------------------------------------- kawaida

    private fun resolveKawaida(date: LocalDate, anchors: Anchors, cycle: SundayCycle, weekdayCycle: WeekdayCycle): DayLiturgy {
        mudaWaKawaida ?: return fallback(date, "muda_wa_kawaida")

        fun result(title: String, groups: List<ReadingGroup>, color: String = "kijani", saint: SaintDay? = null, rank: Int = 8, notes: List<String> = emptyList()) = DayLiturgy(
            date = date, season = "muda_wa_kawaida", seasonLabel = "Muda wa Kawaida",
            title = title, subtitle = SwahiliDateFormat.weekdayName(date.dayOfWeek), weekLabel = null,
            liturgicalColorKey = color, sundayCycle = cycle, weekdayCycle = weekdayCycle,
            readingGroups = groups.ifEmpty { listOf(emptyGroup()) }, saint = saint, rank = rank, notes = notes,
        )

        // "Sikukuu za Bwana" that live under pasaka[] but fall chronologically
        // in Ordinary Time (ngazi 5 -- they replace the plain OT Sunday/day).
        if (date == anchors.trinitySunday) {
            val leaf = pasaka?.obj("utatu_mtakatifu")?.obj("mwaka_${cycle.name}")
            return result("Utatu Mtakatifu", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), color = "nyeupe", rank = 5)
        }
        if (date == anchors.corpusChristi) {
            val leaf = pasaka?.obj("fungu_takatifu_la_mwili_na_damu_ya_kristo")?.obj("mwaka_${cycle.name}")
            return result("Fungu Takatifu la Mwili na Damu ya Kristo", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), color = "nyeupe", rank = 5)
        }
        if (date == anchors.sacredHeart) {
            val leaf = pasaka?.obj("moyo_mtakatifu_wa_yesu")?.obj("mwaka_${cycle.name}")
            return result("Moyo Mtakatifu wa Yesu", leaf?.let { listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(it, cycle))) } ?: emptyList(), color = "nyekundu", rank = 5)
        }

        val tarehe = SwahiliDateFormat.tareheOf(date)

        // Fixed-date solemnities/feasts (ngazi 4) -- beat plain OT Sunday(5)/weekday(8).
        sikukuuMaalum?.entries?.firstOrNull { (_, v) -> v.asObjOrNull()?.str("tarehe") == tarehe }?.let { (key, v) ->
            val leaf = v.asObjOrNull()!!
            val title = sikukuuTitles[key] ?: key
            val color = sikukuuColorOverrides[key] ?: "nyeupe"
            return result(title, listOf(ReadingGroup("Masomo ya Leo", buildReadingTabs(leaf, cycle))), color = color, rank = 4)
        }

        // Ordinary Time week number: forward from Baptism (Block 1), or
        // backward from Christ the King = week 34 (Block 2).
        val weekIndex = ordinaryWeekIndex(date, anchors)
        val weekKey = "wiki_%02d".format(weekIndex.coerceIn(1, 34))
        val weekObj = mudaWaKawaida.obj(weekKey)

        if (date.dayOfWeek == DayOfWeek.SUNDAY) {
            val leaf = weekObj?.obj("dominika_mwaka_${cycle.name}")
            val title = if (weekIndex == 34) "Kristo Mfalme wa Ulimwengu" else "Jumapili ya $weekIndex ya Mwaka"
            return result(title, listOf(ReadingGroup("Masomo ya Leo", leaf?.let { buildReadingTabs(it, cycle) } ?: emptyList())), rank = if (weekIndex == 34) 5 else 5)
        }

        // Weekday: check santoral (kalenda_ya_watakatifu) for this fixed date.
        val saintEntry = watakatifu?.mapNotNull { it.asObjOrNull() }?.firstOrNull { it.str("tarehe") == tarehe }
        val saint = saintEntry?.let {
            SaintDay(
                tarehe = it.str("tarehe") ?: tarehe,
                jina = it.str("jina") ?: "",
                daraja = it.str("daraja") ?: "",
                rangi = it.str("rangi") ?: "nyeupe",
                wasifu = it.str("wasifu") ?: "",
            )
        }
        val plainLeaf = weekObj?.arr("siku_za_wiki_mwaka_${weekdayCycle.name}")?.findBySiku(date.dayOfWeek.jsonSikuAbbrev())
        val plainGroup = ReadingGroup("Masomo ya Leo", plainLeaf?.let { buildReadingTabs(it, cycle) } ?: emptyList())

        return if (saint != null && saint.daraja != "Kumbukumbu ya Hiari") {
            // Memorial/Feast overrides the color and title, but this dataset
            // has no Common-of-Saints readings yet (see APP_LOGIC.md §9) --
            // fall back to the plain weekday reading underneath the saint's name.
            result(saint.jina, listOf(plainGroup), color = saint.rangi, saint = saint, rank = if (saint.daraja.contains("Sikukuu")) 6 else 7,
                notes = listOf("Kalenda hii haina masomo maalum ya Mtakatifu (Common of Saints); masomo ya wiki ya kawaida yanaonyeshwa."))
        } else {
            result("Wiki ya $weekIndex ya Mwaka", listOf(plainGroup), saint = saint, rank = 8,
                notes = if (saint != null) listOf("Leo pia ni ukumbusho wa hiari wa ${saint.jina}.") else emptyList())
        }
    }

    private fun ordinaryWeekIndex(date: LocalDate, anchors: Anchors): Int {
        val weekStartSunday = date.minusDays((date.dayOfWeek.value % 7).toLong()) // most recent Sunday <= date

        return if (date.isBefore(anchors.ashWednesday)) {
            // Block 1: forward count from the Sunday after Baptism (= week 2).
            val baptismDate = Computus.baptismOfLordDate(date.year, settings.fixedEpiphanyJan6)
            var week2Sunday = baptismDate.plusDays(1)
            while (week2Sunday.dayOfWeek != DayOfWeek.SUNDAY) week2Sunday = week2Sunday.plusDays(1)
            val weeks = java.time.temporal.ChronoUnit.WEEKS.between(week2Sunday, weekStartSunday)
            (2 + weeks).toInt().coerceAtLeast(1)
        } else {
            // Block 2: backward count from Christ the King = week 34.
            val weeks = java.time.temporal.ChronoUnit.WEEKS.between(weekStartSunday, anchors.christTheKing)
            (34 - weeks).toInt()
        }
    }

    // ------------------------------------------------------------- helpers

    private fun emptyGroup() = ReadingGroup("Masomo ya Leo", emptyList(), note = "Masomo ya siku hii hayapatikani kwenye kanzidata bado.")

    private fun fallback(date: LocalDate, season: String) = DayLiturgy(
        date = date, season = season, seasonLabel = season, title = "Siku ya Kiliturujia",
        subtitle = null, weekLabel = null, liturgicalColorKey = "kijani", sundayCycle = null,
        weekdayCycle = null, readingGroups = listOf(emptyGroup()), saint = null, rank = 8,
        notes = listOf("Sehemu hii ya kanzidata haikupatikana."),
    )

    /** Builds the ordered list of reading tabs from a "leaf" JSON reading
     * object, resolving *_mwaka_X cycle variants and surfacing any optional
     * "hiari"/"machaguo" alternates as extra tabs. */
    private fun buildReadingTabs(leaf: JsonObject, cycle: SundayCycle): List<ReadingTab> {
        val tabs = mutableListOf<ReadingTab>()
        val used = mutableSetOf<String>()

        fun addTab(key: String, label: String) {
            if (key in used) return
            val el = leaf[key] ?: return
            val text = when {
                el is JsonArray -> el.mapNotNull { it.asStringOrNull() }.joinToString(" / ")
                else -> el.asStringOrNull()
            } ?: return
            if (text.isBlank()) return
            tabs += ReadingTab(key, label, text)
            used += key
        }

        fun addCanonical(base: String, label: String) {
            addTab(base, label)
            addTab("${base}_mwaka_${cycle.name}", label)
        }

        addCanonical("SOMO_LA_KWANZA", "Somo la Kwanza")
        addCanonical("WIMBO_WA_KATIKATI", "Wimbo wa Katikati")
        addCanonical("SOMO_LA_PILI", "Somo la Pili")
        addCanonical("SHANGILIO", "Shangilio")
        addTab("INJILI_MSAFARA", "Injili — Msafara")
        addTab("INJILI_MISA_YA_MATESO", "Injili — Misa ya Mateso")
        addCanonical("INJILI", "Injili")

        // Any remaining optional/alternate keys (hiari, machaguo mengine, etc.)
        for (key in leaf.keys) {
            if (key in used || key in setOf("tarehe", "siku", "maelezo", "namba")) continue
            addTab(key, humanizeKey(key))
        }
        return tabs
    }

    private fun humanizeKey(key: String): String = key
        .replace("_", " ")
        .replace("mwaka A", "(Mwaka A)").replace("mwaka B", "(Mwaka B)").replace("mwaka C", "(Mwaka C)")
        .replaceFirstChar { it.uppercase() }
}
