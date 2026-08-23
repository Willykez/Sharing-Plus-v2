package com.willykez.misale.data.bible

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Wraps `assets/bible_swahili.sqlite` (a 66-book Swahili Union Bible with an
 * embedded, per-verse KJV interlinear that we strip out at read time).
 *
 * SQLiteDatabase can't open a file living inside the APK/assets directly, so
 * on first use we stream-copy it into internal storage once and reopen it
 * read-only from there on every subsequent launch.
 */
class BibleRepository private constructor(private val db: SQLiteDatabase) {

    private val bookIdCache = HashMap<String, Int?>()
    private val lookupCache = HashMap<String, ScriptureLookupResult>()

    fun lookup(reference: String): ScriptureLookupResult {
        lookupCache[reference]?.let { return it }
        val result = lookupInternal(reference)
        lookupCache[reference] = result
        return result
    }

    private fun lookupInternal(reference: String): ScriptureLookupResult {
        val parsed = ScriptureReferenceParser.parse(reference) ?: return ScriptureLookupResult.NotAReference
        if (!parsed.available) return ScriptureLookupResult.BookUnavailable(parsed.bookName)

        val bookId = bookIdFor(parsed.bookName) ?: return ScriptureLookupResult.BookUnavailable(parsed.bookName)

        val verses = LinkedHashMap<Pair<Int, Int>, BibleVerse>() // dedupe by (chapter,verse), keep order
        for (seg in parsed.segments) {
            versesForSegment(bookId, seg).forEach { v -> verses[v.chapter to v.verse] = v }
        }
        val ordered = verses.values.sortedWith(compareBy({ it.chapter }, { it.verse }))
        return if (ordered.isEmpty()) ScriptureLookupResult.NotAReference else ScriptureLookupResult.Found(parsed.bookName, ordered)
    }

    private fun bookIdFor(title: String): Int? {
        bookIdCache[title]?.let { return it }
        if (bookIdCache.containsKey(title)) return null
        val id = db.rawQuery("SELECT _id FROM chapters WHERE title = ? LIMIT 1", arrayOf(title)).use { c ->
            if (c.moveToFirst()) c.getInt(0) else null
        }
        bookIdCache[title] = id
        return id
    }

    private fun versesForSegment(bookId: Int, seg: VerseSegment): List<BibleVerse> {
        if (seg.startChapter == seg.endChapter) {
            return queryVerses(bookId, seg.startChapter, seg.startVerse, seg.endVerse)
        }
        val out = mutableListOf<BibleVerse>()
        // Rest of the start chapter.
        out += queryVerses(bookId, seg.startChapter, seg.startVerse, Int.MAX_VALUE)
        // Any fully-intervening chapters.
        for (ch in (seg.startChapter + 1) until seg.endChapter) {
            out += queryVerses(bookId, ch, 1, Int.MAX_VALUE)
        }
        // Beginning of the end chapter.
        out += queryVerses(bookId, seg.endChapter, 1, seg.endVerse)
        return out
    }

    private fun queryVerses(bookId: Int, chapterNum: Int, fromVerse: Int, toVerse: Int): List<BibleVerse> {
        val upper = if (toVerse == Int.MAX_VALUE) Int.MAX_VALUE else toVerse
        val cursor = db.rawQuery(
            "SELECT position, text FROM texts WHERE chapter_id = ? AND chapter_num = ? AND head = 0 AND position >= ? AND position <= ? ORDER BY position",
            arrayOf(bookId.toString(), chapterNum.toString(), fromVerse.toString(), upper.toString())
        )
        val out = mutableListOf<BibleVerse>()
        cursor.use { c ->
            while (c.moveToNext()) {
                val pos = c.getInt(0)
                val raw = c.getString(1) ?: continue
                out += BibleVerse(chapterNum, pos, cleanVerseText(raw))
            }
        }
        return out
    }

    private fun cleanVerseText(raw: String): String {
        var t = raw
        val idx = t.indexOf("<i>", ignoreCase = true)
        if (idx >= 0) t = t.substring(0, idx)
        t = t.replace(Regex("<br\\s*/?>", RegexOption.IGNORE_CASE), " ")
        t = t.replace(Regex("<[^>]+>"), "")
        t = t.replace(Regex("\\s+"), " ").trim()
        return t
    }

    companion object {
        private const val DB_ASSET_NAME = "bible_swahili.sqlite"
        private val lock = Any()

        @Volatile private var instance: BibleRepository? = null

        suspend fun getInstance(context: Context): BibleRepository = withContext(Dispatchers.IO) {
            instance?.let { return@withContext it }
            synchronized(lock) {
                instance?.let { return@withContext it }
            }
            val dbFile = File(context.applicationContext.filesDir, DB_ASSET_NAME)
            if (!dbFile.exists() || dbFile.length() == 0L) {
                context.applicationContext.assets.open(DB_ASSET_NAME).use { input ->
                    FileOutputStream(dbFile).use { output -> input.copyTo(output) }
                }
            }
            val db = SQLiteDatabase.openDatabase(dbFile.absolutePath, null, SQLiteDatabase.OPEN_READONLY)
            val repo = BibleRepository(db)
            synchronized(lock) {
                instance = repo
            }
            repo
        }
    }
}
