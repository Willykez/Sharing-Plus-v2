package com.willykez.misale.data.bible

/** One contiguous verse range, possibly spanning two chapters
 * (e.g. "18:1" to "19:42" for the Passion reading). */
data class VerseSegment(
    val startChapter: Int,
    val startVerse: Int,
    val endChapter: Int,
    val endVerse: Int,
)

data class ParsedReference(
    /** The book name exactly as it appears in the `chapters.title` column,
     * or as a normalized deuterocanonical name when [available] is false. */
    val bookName: String,
    val available: Boolean,
    val segments: List<VerseSegment>,
)

/**
 * Best-effort parser for the reference strings used throughout the bundled
 * lectionary JSON. Handles the vast majority of forms found in the data:
 *   "Isaya 2:1-5"
 *   "Mwanzo 49:2, 8-10"
 *   "Kutoka 12:1-8, 11-14"
 *   "Warumi 13:11-14"
 *   "1 Wakorintho 1:3-9"
 *   "Isaya 63:16b-17, 19b; 64:2b-7"           (semicolon = new chapter)
 *   "Yohana 18:1-19:42"                        (cross-chapter range)
 *   "kama katika Luka 4:18"                    ("as in <ref>" prefix)
 *   "Isaya 61:1 (kama ilivyonukuliwa ...)"      (trailing gloss, stripped)
 *
 * Sub-verse letter suffixes (4b, 8ab, 12cd) are treated as their base verse
 * number, since the underlying Bible text isn't segmented below the verse
 * level -- documented as a known simplification.
 *
 * Deliberately NOT parsed (returns null): O Antiphon titles ("Ee Adonai..."),
 * "[hakuna mstari maalum]"-style markers, and anything without a recognizable
 * "Book chapter:verse" shape.
 */
object ScriptureReferenceParser {

    // Canonical book titles exactly as stored in chapters.title.
    private val canonicalBooks = listOf(
        "Mwanzo", "Kutoka", "Mambo ya Walawi", "Hesabu", "Kumbukumbu la Torati",
        "Yoshua", "Waamuzi", "Ruthu", "1 Samweli", "2 Samweli", "1 Wafalme", "2 Wafalme",
        "1 Mambo ya Nyakati", "2 Mambo ya Nyakati", "Ezra", "Nehemia", "Esta", "Ayubu",
        "Zaburi", "Mithali", "Mhubiri", "Wimbo Ulio Bora", "Isaya", "Yeremia", "Maombolezo",
        "Ezekieli", "Danieli", "Hosea", "Yoeli", "Amosi", "Obadia", "Yona", "Mika", "Nahumu",
        "Habakuki", "Sefania", "Hagai", "Zekaria", "Malaki",
        "Mathayo", "Marko", "Luka", "Yohana", "Matendo ya Mitume", "Warumi",
        "1 Wakorintho", "2 Wakorintho", "Wagalatia", "Waefeso", "Wafilipi", "Wakolosai",
        "1 Wathesalonike", "2 Wathesalonike", "1 Timotheo", "2 Timotheo", "Tito", "Filemoni",
        "Waebrania", "Yakobo", "1 Petro", "2 Petro", "1 Yohana", "2 Yohana", "3 Yohana",
        "Yuda", "Ufunuo wa Yohana",
    ).sortedByDescending { it.length }

    // Deuterocanonical / Apocrypha books referenced by the lectionary that
    // this 66-book Protestant-canon database does not contain.
    private val unavailableBooks = listOf(
        "1 Wamakabayo", "2 Wamakabayo", "Baruku", "Hekima", "Sira", "Tobiti",
    ).sortedByDescending { it.length }

    private val aliases = mapOf(
        "Ufunuo" to "Ufunuo wa Yohana",
        "Jon" to "Yona",
        "Wimbo wa Kutoka" to "Kutoka",
        "Yoshua bin Sira" to "Sira",
    )

    // Aliases where the parenthetical gloss sits INSIDE the book name rather
    // than trailing the whole reference -- see parse()'s handling above.
    private val embeddedParenAliases = mapOf(
        "Yoshua bin Sira (Sira)" to "Sira",
    )

    private val leadingBookPattern = Regex("^([1-3]?\\s?[A-Za-zÀ-ÿ][A-Za-zÀ-ÿ .]*?)\\s+(\\d.*)$")

    fun parse(raw: String): ParsedReference? {
        var s = raw.trim()
        if (s.isEmpty()) return null
        if (s.startsWith("kama katika ")) s = s.removePrefix("kama katika ").trim()
        if (s.startsWith("kama ilivyonukuliwa")) return null // pure gloss, no citation of its own

        // A couple of aliases embed a parenthetical INSIDE the book name itself
        // (e.g. "Yoshua bin Sira (Sira) 15:16-21"). Resolve those before the
        // generic trailing-parenthetical stripping below, which would otherwise
        // truncate the string at that "(" and throw away the chapter:verse
        // locator that follows it.
        for ((from, to) in embeddedParenAliases) {
            if (s.startsWith(from)) {
                s = to + s.removePrefix(from)
                break
            }
        }

        // Strip a trailing parenthetical/bracket gloss, e.g. "(au Mwaka A: ...)".
        val parenIdx = s.indexOfFirst { it == '(' || it == '[' }
        if (parenIdx > 0) s = s.substring(0, parenIdx).trim()
        s = s.trimEnd(',', ';', ' ')
        if (s.isEmpty()) return null

        val m = leadingBookPattern.find(s) ?: return null
        var name = m.groupValues[1].trim()
        val locator = m.groupValues[2].trim()
        name = aliases[name] ?: name

        val canonical = canonicalBooks.firstOrNull { name == it || name.startsWith(it) || it.startsWith(name) }
        if (canonical != null) {
            val segments = parseLocator(locator)
            if (segments.isEmpty()) return null
            return ParsedReference(canonical, available = true, segments = segments)
        }

        val deutero = unavailableBooks.firstOrNull { name == it || name.startsWith(it) || it.startsWith(name) }
        if (deutero != null) return ParsedReference(deutero, available = false, segments = emptyList())

        return null
    }

    private fun parseLocator(locator: String): List<VerseSegment> {
        val segments = mutableListOf<VerseSegment>()
        for (rawSegment in locator.split(";")) {
            val segment = rawSegment.trim()
            if (segment.isEmpty()) continue
            val colonIdx = segment.indexOf(':')
            if (colonIdx < 0) continue
            val chapterPart = segment.substring(0, colonIdx).trim()
            val versePart = segment.substring(colonIdx + 1).trim()
            val startChapter = chapterPart.toIntOrNull() ?: continue

            // Cross-chapter range within one segment, e.g. "1-19:42".
            val crossChapter = Regex("^(\\d+)[a-zA-Z]*-(\\d+):(\\d+)[a-zA-Z]*$").find(versePart)
            if (crossChapter != null) {
                val (v1, ch2, v2) = crossChapter.destructured
                segments += VerseSegment(startChapter, v1.toInt(), ch2.toInt(), v2.toInt())
                continue
            }

            for (rawPart in versePart.split(",")) {
                val part = rawPart.trim().removeSuffix(".")
                if (part.isEmpty()) continue
                val range = Regex("^(\\d+)[a-zA-Z]*-(\\d+)[a-zA-Z]*$").find(part)
                if (range != null) {
                    val (v1, v2) = range.destructured
                    segments += VerseSegment(startChapter, v1.toInt(), startChapter, v2.toInt())
                    continue
                }
                val single = Regex("^(\\d+)[a-zA-Z]*$").find(part)
                if (single != null) {
                    val v = single.groupValues[1].toInt()
                    segments += VerseSegment(startChapter, v, startChapter, v)
                }
                // Anything else in the sub-part (rare malformed fragments) is skipped.
            }
        }
        return segments
    }
}
