package com.willykez.misale.data.repo

import android.content.Context
import com.willykez.misale.data.engine.DioceseSettings
import com.willykez.misale.data.engine.LectionaryJsonLoader
import com.willykez.misale.data.engine.LiturgicalCalendarEngine
import com.willykez.misale.data.model.DayLiturgy
import com.willykez.misale.data.model.DaySummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.YearMonth

/**
 * Single entry point the UI layer talks to. Keeps a small in-memory cache so
 * scrolling the calendar month view (which resolves ~30 days at a time)
 * doesn't redo season/precedence resolution work on every recomposition.
 */
class LectionaryRepository private constructor(
    private val engine: LiturgicalCalendarEngine,
) {
    private val fullCache = LinkedHashMap<LocalDate, DayLiturgy>()
    private val summaryCache = LinkedHashMap<LocalDate, DaySummary>()

    suspend fun dayLiturgy(date: LocalDate): DayLiturgy = withContext(Dispatchers.Default) {
        fullCache.getOrPut(date) { engine.resolve(date) }
    }

    suspend fun monthSummaries(month: YearMonth): List<DaySummary> = withContext(Dispatchers.Default) {
        (1..month.lengthOfMonth()).map { day ->
            val date = month.atDay(day)
            summaryCache.getOrPut(date) { engine.resolveSummary(date) }
        }
    }

    companion object {
        @Volatile private var instance: LectionaryRepository? = null

        fun getInstance(context: Context, settings: DioceseSettings = DioceseSettings()): LectionaryRepository {
            instance?.let { return it }
            synchronized(this) {
                instance?.let { return it }
                val root = LectionaryJsonLoader.load(context.applicationContext)
                val engine = LiturgicalCalendarEngine(root, settings)
                val repo = LectionaryRepository(engine)
                instance = repo
                return repo
            }
        }
    }
}
