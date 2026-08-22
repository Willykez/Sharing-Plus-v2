package com.willykez.misale.core

import java.time.LocalDate

object LiturgicalDayResolver {

    /** Pure seasonal resolution — no saint/solemnity override applied yet (APP_LOGIC.md §2 steps 1-4). */
    fun resolveSeasonal(date: LocalDate, region: RegionSettings): ResolvedDay {
        val season = SeasonResolver.detect(date, region)
        val liturgicalYear = CycleResolver.liturgicalYearFor(date)
        val sundayCycle = CycleResolver.sundayCycle(liturgicalYear)
        val weekdayCycle = CycleResolver.weekdayCycle(date.year)
        val spot = PeriodResolver.resolve(date, season, region, sundayCycle, weekdayCycle)

        return ResolvedDay(
            date = date,
            season = season,
            periodKey = spot.periodKey,
            label = spot.label,
            cycleYear = sundayCycle,
            weekdayCycle = weekdayCycle,
            entryKeys = spot.entryKeys,
            dayFilter = spot.dayFilter,
            color = spot.color
        )
    }

    /** ngazi 3 (per `daraja_precedence`): Lent weekdays and Advent Dec 17-24 block a saint's
     *  Feast/Memorial from `watakatifu` outright — but explicitly NOT a Sikukuu Kuu solemnity
     *  from `sikukuu_maalum` ("isipokuwa Sikukuu Kuu" in the table's own wording). St Joseph
     *  (Mar 19) and the Annunciation (Mar 25) commonly fall on Lent weekdays and must still win. */
    fun skipsSaintMemorials(date: LocalDate, season: Season): Boolean =
        season == Season.KWARESIMA || (season == Season.MAJILIO && date.monthValue == 12 && date.dayOfMonth in 17..24)

    /** A fixed-date Sikukuu Kuu solemnity (ngazi ~2/4) still loses to the proper-of-time on:
     *  - any Sunday of Advent/Lent (ngazi 2, always wins — the real rubric transfers the
     *    solemnity to the following Monday rather than dropping it; this app simplifies to
     *    "keep the Sunday" rather than implementing the transfer), and
     *  - the whole Pasaka block, as a safety net for the rare early-Easter years where Mar 19/25
     *    fall inside Holy Week or the Easter Octave (also normally transferred, not dropped, in
     *    the real rubrics — same simplification).
     *  None of this dataset's twelve fixed solemnities fall within Noeli or Advent's Dec 17-24
     *  window, so those are not specifically guarded here. */
    fun blocksSolemnityOverride(date: LocalDate, season: Season): Boolean =
        season == Season.PASAKA ||
            (date.dayOfWeek == java.time.DayOfWeek.SUNDAY && (season == Season.MAJILIO || season == Season.KWARESIMA))
}
