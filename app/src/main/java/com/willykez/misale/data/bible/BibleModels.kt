package com.willykez.misale.data.bible

/** One verse of Swahili scripture text, ready for display. */
data class BibleVerse(
    val chapter: Int,
    val verse: Int,
    val text: String,
)

/** The outcome of trying to resolve a lectionary reference string (e.g.
 * "Isaya 2:1-5") against the bundled Bible database. */
sealed class ScriptureLookupResult {
    /** Successfully found and extracted verse text. */
    data class Found(
        val bookTitle: String,
        val verses: List<BibleVerse>,
    ) : ScriptureLookupResult()

    /** Parsed fine, but the book isn't in this Bible (almost always a
     * deuterocanonical/Apocrypha book -- Baruku, Hekima, Sira, Tobiti,
     * 1-2 Wamakabayo -- which this 66-book Protestant-canon database
     * doesn't include). */
    data class BookUnavailable(val bookName: String) : ScriptureLookupResult()

    /** The reference text isn't a scripture citation at all (an O Antiphon
     * title, a "[hakuna mstari maalum]" marker, a Missal cross-reference,
     * etc.) -- or it's a pattern the parser doesn't yet understand. */
    object NotAReference : ScriptureLookupResult()
}
