package com.willykez.misale.data

import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import com.willykez.misale.core.Reading
import com.willykez.misale.core.Saint

class LectionaryDao(private val db: SQLiteDatabase) {

    private fun Cursor.toReading(): Reading = Reading(
        id = getInt(getColumnIndexOrThrow("id")),
        season = getString(getColumnIndexOrThrow("season")),
        periodKey = getString(getColumnIndexOrThrow("period_key")),
        entryKey = getString(getColumnIndexOrThrow("entry_key")),
        day = getString(getColumnIndexOrThrow("day")),
        somoLaKwanza = getString(getColumnIndexOrThrow("somo_la_kwanza")),
        wimboLaKatikati = getString(getColumnIndexOrThrow("wimbo_la_katikati")),
        somoLaPili = getString(getColumnIndexOrThrow("somo_la_pili")),
        shangilio = getString(getColumnIndexOrThrow("shangilio")),
        injili = getString(getColumnIndexOrThrow("injili")),
        mwakaLiturujia = getString(getColumnIndexOrThrow("mwaka_liturujia"))
    )

    private fun Cursor.toSaint(): Saint = Saint(
        id = getInt(getColumnIndexOrThrow("id")),
        tarehe = getString(getColumnIndexOrThrow("tarehe")),
        jina = getString(getColumnIndexOrThrow("jina")),
        daraja = getString(getColumnIndexOrThrow("daraja")),
        rangi = getString(getColumnIndexOrThrow("rangi")),
        wasifu = getString(getColumnIndexOrThrow("wasifu"))
    )

    /** Fetch one or more entry_key rows for a period, optionally filtered by the `day` column. */
    fun readings(season: String, periodKey: String, entryKeys: List<String>, day: String? = null): List<Reading> {
        val placeholders = entryKeys.joinToString(",") { "?" }
        val args = mutableListOf(season, periodKey).apply { addAll(entryKeys) }
        var sql = "SELECT * FROM readings WHERE season=? AND period_key=? AND entry_key IN ($placeholders)"
        if (day != null) {
            sql += " AND day=?"
            args.add(day)
        }
        val results = mutableListOf<Reading>()
        db.rawQuery(sql, args.toTypedArray()).use { c ->
            while (c.moveToNext()) results.add(c.toReading())
        }
        // Preserve the caller's requested entryKey order (matters for e.g. Easter Vigil OT readings).
        return results.sortedBy { entryKeys.indexOf(it.entryKey) }
    }

    /**
     * Fixed-date solemnity/feast lookup by `period_key` (e.g. "kupalizwa_bikira_maria_mbinguni").
     * NOTE: as of this data revision `readings.day` is NULL for every `sikukuu_maalum` row — the
     * old "match by Swahili date string" approach no longer works, so the caller supplies the
     * canonical civil date itself (see LectionaryRepository.FIXED_SOLEMNITIES) and this just
     * narrows by period_key, an optional entry_key allowlist (e.g. Assumption's "siku" vs
     * "vigilia"), and an optional Sunday-cycle filter for the handful of entries that split by
     * year (mwaka_liturujia) instead of by date (e.g. the Transfiguration's per-year Gospel).
     */
    fun sikukuuFixedReadings(periodKey: String, sundayCycle: String, entryKeyAllowlist: List<String>? = null): List<Reading> {
        val conditions = mutableListOf("season='sikukuu_maalum'", "period_key=?")
        val args = mutableListOf(periodKey)

        if (entryKeyAllowlist != null) {
            val placeholders = entryKeyAllowlist.joinToString(",") { "?" }
            conditions.add("entry_key IN ($placeholders)")
            args.addAll(entryKeyAllowlist)
        }
        // Rows that don't vary by year store mwaka_liturujia as NULL, so this condition is a
        // no-op for them and only actually filters the year-split entries (e.g. Transfiguration).
        conditions.add("(mwaka_liturujia=? OR mwaka_liturujia IS NULL)")
        args.add("mwaka_$sundayCycle")

        val sql = "SELECT * FROM readings WHERE " + conditions.joinToString(" AND ")
        val results = mutableListOf<Reading>()
        db.rawQuery(sql, args.toTypedArray()).use { c -> while (c.moveToNext()) results.add(c.toReading()) }
        return results
    }

    fun saintFor(tarehe: String): List<Saint> {
        val results = mutableListOf<Saint>()
        db.rawQuery("SELECT * FROM watakatifu WHERE tarehe=?", arrayOf(tarehe)).use { c ->
            while (c.moveToNext()) results.add(c.toSaint())
        }
        return results
    }

    fun allSaints(): List<Saint> {
        val results = mutableListOf<Saint>()
        db.rawQuery("SELECT * FROM watakatifu ORDER BY id", null).use { c ->
            while (c.moveToNext()) results.add(c.toSaint())
        }
        return results
    }

    /** `rangi_za_liturujia.maelezo` — a short Swahili explanation of when/why a colour is used. */
    fun colorDescription(dataKey: String): String? {
        db.rawQuery("SELECT maelezo FROM rangi_za_liturujia WHERE rangi=?", arrayOf(dataKey)).use { c ->
            return if (c.moveToFirst()) c.getString(c.getColumnIndexOrThrow("maelezo")) else null
        }
    }
}
