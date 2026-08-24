# Misale ya Waumini

A native Android app (Kotlin + Jetpack Compose + Material 3) that shows the
Catholic daily Mass readings ("Masomo ya Misa") in Swahili, built from the
Stitch UI prototypes and the bundled lectionary/Bible data.

- **App name:** Misale ya Waumini
- **Package:** `com.willykez.misale`
- **Min SDK:** 26 (Android 8.0) · **Target/Compile SDK:** 35
- **UI:** 100% Jetpack Compose, Material 3, single-Activity + Navigation Compose

## What it does

The app has two tabs — there used to be a third, standalone "Masomo ya Leo"
screen, but it's now merged directly into both of the tabs below as an
expandable readings accordion (tap a row to expand it in place; a copy
button on each row copies the reference + verse text to the clipboard):

- **Mwanzo** — a daily dashboard: today's liturgical season/date, a "Neno la
  Leo" verse card, the Tafakari/Sikiliza placeholder cards, and — right below
  that — today's full Mass readings as an expandable accordion.
- **Kalenda** — a month calendar with a colored dot per day (the day's
  liturgical color). Tap any day and its readings accordion loads directly
  underneath the grid, in the same scrollable screen — no navigation away
  from the calendar required.

Both accordions render the same reading tabs (Somo la Kwanza, Wimbo wa
Katikati, Somo la Pili, Shangilio, Injili — plus extra tabs/service groups
for days with more than one formulary, like Christmas, the Easter Vigil,
Pentecost, and Palm Sunday's dual Gospel) via one shared composable,
`ui/reading/ReadingsAccordion.kt`, each backed by its own
`ReadingsAccordionViewModel` instance (Home's always shows "today"; Calendar's
re-syncs to whichever date is selected).

Every date in the app is computed live — there's no pre-baked yearly
calendar. The engine implements Computus (the Easter-date algorithm) and the
full season/period/precedence logic described in `APP_LOGIC.md` (bundled
with the original data drop) to resolve *any* date, past or future.

## How readings are resolved

`data/engine/LiturgicalCalendarEngine.kt` is the heart of the app:

1. **Computus** (`Anchors.kt`) computes Easter Sunday and every date that
   moves with it (Ash Wednesday, Palm Sunday, Pentecost, Christ the King, …)
   for a given civil year.
2. The engine figures out which **season** a date falls in (Majilio, Noeli,
   Kwaresima, Pasaka, Muda wa Kawaida).
3. It resolves the specific **period/entry** within that season (which week,
   which weekday, which named feast) by walking the bundled
   `lectionary_swahili.json` asset.
4. It resolves the **Sunday cycle (A/B/C)** and **weekday cycle (I/II)**.
5. It applies the dataset's own **precedence rules** (fixed solemnities beat
   plain Ordinary Time Sundays; Ordinary Time weekdays defer to the saint of
   the day when there is one, etc.).
6. Finally it builds the list of **reading tabs** from whatever fields exist
   on the resolved JSON "leaf" object, so cycle-specific keys
   (`INJILI_mwaka_B`), optional alternates (`SOMO_LA_PILI_hiari_mwaka_B`),
   and the Palm Sunday dual-Gospel keys (`INJILI_MSAFARA` /
   `INJILI_MISA_YA_MATESO`) all surface automatically without being
   individually hard-coded.

This is exercised by `LiturgicalCalendarEngineTest` (JVM unit tests, no
emulator needed) and `ComputusTest`.

## How scripture text is resolved

The lectionary data only stores **references** ("Isaya 2:1-5"), not verse
text. `data/bible/` resolves those references against the bundled
`bible_swahili.sqlite` (a 66-book Swahili Bible with a per-verse English
interlinear, which is stripped out at read time — see `BibleRepository.
cleanVerseText`):

1. `ScriptureReferenceParser` parses a reference string into a book name and
   one or more verse ranges (handling comma lists, semicolon-separated
   multi-chapter references, and cross-chapter ranges like
   `"Yohana 18:1-19:42"`).
2. `BibleRepository` copies the bundled database into app-internal storage on
   first launch (SQLite can't be opened directly from inside an APK/assets),
   then queries and stitches together the verse text.
3. `ReadingsAccordionSection` (`ui/reading/ReadingsAccordion.kt`) renders the
   result inline — tapping a reading's row expands it in place. If parsing
   fails, or the reference is for a book this Bible doesn't contain, the row
   shows the citation plus a clear explanation and a button to open the
   reference in an external Bible app/site — it never silently shows
   nothing.

### Known gap: deuterocanonical books

`bible_swahili.sqlite` is a **66-book Protestant-canon** Bible. The Catholic
lectionary regularly cites **Baruku, Hekima (Wisdom), Sira (Sirach), Tobiti
(Tobit), and 1–2 Wamakabayo (Maccabees)** — none of which exist in this
database. `ScriptureReferenceParser` still recognizes these as real
references (so the UI can show a proper explanation instead of a generic
"couldn't parse" message), but no verse text can be shown for them today.
Swapping in a Catholic-canon Swahili Bible database with the same `chapters`
/ `texts` schema (see below) would close this gap without any other code
changes.

### Bible DB schema this app expects

```
chapters(_id, title, num, ...)         -- one row per BOOK; title = Swahili book name
texts(chapter_id, chapter_num, position, text, head, ...)
                                        -- one row per VERSE
                                        -- chapter_id  -> chapters._id (the book)
                                        -- chapter_num -> chapter number within the book
                                        -- position    -> verse number (0 / head=1 rows are section headings, skipped)
```

## Known limitations (please read before relying on this for liturgy)

This mirrors §9 of the original `APP_LOGIC.md`, plus a few implementation
notes:

- **No Common of Saints.** When a weekday memorial/feast is shown, the app
  displays the saint's name and liturgical color, but falls back to that
  week's ordinary weekday readings underneath (a proper Catholic Ordo would
  offer the Common of Saints/Martyrs/Pastors readings instead). This is
  flagged in the UI via `DayLiturgy.notes`.
- **Deuterocanonical scripture text is unavailable** (see above) — citations
  still display correctly, just not the verse text.
- **Sub-verse letter precision (4b, 12cd, …) isn't modeled.** The bundled
  Bible only stores whole verses, so a reference like "Zaburi 130:5+7" shows
  the full verses 5 and 7, not just the specific half-verses.
- **The "Second Sunday after Christmas"** (a rare configuration some
  dioceses use when Epiphany isn't transferred to Sunday) isn't resolved —
  see `LiturgicalCalendarEngine`'s class doc.
- **Ascension/Corpus Christi transfer and a fixed Jan 6 Epiphany** are
  supported (`DioceseSettings`) but default to the common US practice
  (Sunday transfer, Sunday-in-Jan-2–8 Epiphany). Wire a settings screen to
  `DioceseSettings` if you need to expose this to users.
- **"Tafakari" (reflection) and "Sikiliza" (audio)** on the home screen are
  placeholder cards (no content data exists for them yet) — tapping shows a
  "coming soon" dialog rather than pretending to work.

## App size

The release build type (`app/build.gradle.kts`) runs full-mode R8
(`android.enableR8.fullMode=true` in `gradle.properties`) with 5 optimization
passes, aggressive access modification/repackaging/interface-merging, and
`Log.*` calls stripped as dead code — see `app/proguard-rules.pro` for the
full rule set and rationale for each keep rule.

**Important:** none of this shrinks `bible_swahili.sqlite` (~18MB) or
`lectionary_swahili.json` (~230KB) under `app/src/main/assets/`. R8/ProGuard
only processes compiled code and app resources — it has no effect on opaque
data assets. Those two files, and the Bible database especially, will remain
the dominant contributor to APK size regardless of how aggressive the code
shrinking is. If you need a materially smaller APK, the lever to pull is the
Bible database itself (e.g. stripping the unused English interlinear text
out of `bible_swahili.sqlite` at build time, or shipping it compressed and
decompressing once on first launch instead of bundling it raw), not
ProGuard/R8 configuration.

## Fonts

The original Stitch prototypes specify Google Fonts "Inter" (UI) and
"Merriweather" (headlines/scripture). To keep this repo buildable fully
offline (no network fetch of font files needed), `ui/theme/Type.kt` maps
those roles onto the closest bundled system fonts (`FontFamily.SansSerif`
and `FontFamily.Serif`). For pixel-exact typography, drop the real `.ttf`
files under `app/src/main/res/font/` and swap the two `FontFamily` values in
`Type.kt`.

## Project structure

```
app/src/main/java/com/willykez/misale/
├── MainActivity.kt
├── data/
│   ├── model/            # DayLiturgy, ReadingGroup/Tab, SaintDay, etc.
│   ├── engine/            # Computus, season/period resolution, JSON helpers
│   ├── bible/              # Reference parsing + SQLite verse lookup
│   └── repo/              # LectionaryRepository (caches resolved days)
└── ui/
    ├── theme/              # Color/Type/Theme (from the Stitch M3 tokens)
    ├── navigation/         # NavHost + bottom nav destinations (2 tabs)
    ├── components/         # Shared top bars, bottom bar, color chip
    ├── home/               # Mwanzo
    ├── calendar/           # Kalenda
    └── reading/            # ReadingsAccordion + its ViewModel -- shared by
                            # both Mwanzo and Kalenda, not a screen of its own
```

## Building

### Android Studio (recommended)
Open the project root in Android Studio (Koala/2024.1+). It will generate
the Gradle wrapper jar automatically on first sync. Run the `app`
configuration.

### Command line
The repo includes `gradlew` / `gradlew.bat` and
`gradle/wrapper/gradle-wrapper.properties` (pinned to Gradle 8.7), but **not**
the wrapper jar binary (it's a binary file that shouldn't be hand-written).
Generate it once with a local Gradle install, then use `./gradlew` normally:

```bash
gradle wrapper --gradle-version 8.7   # one-time, requires a local Gradle install
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

The bundled CI workflow (`.github/workflows/android-ci.yml`) does this
automatically on every push, so you always get a built debug APK as a
workflow artifact even without doing this step locally.

## Testing

- `ComputusTest` — validates Easter/Ash Wednesday/Pentecost/etc. against
  known published dates.
- `LiturgicalCalendarEngineTest` — loads the real bundled JSON and checks
  season/color/tab resolution for Christmas, Ash Wednesday, Palm Sunday,
  Easter, Pentecost, Christ the King, and a plain Ordinary Time weekday.
- `ScriptureReferenceParserTest` — covers the reference grammar variations
  found in the actual dataset (comma lists, semicolon multi-chapter,
  cross-chapter dashes, aliases, deuterocanonical detection, non-reference
  markers like O Antiphons).

Run them all with `./gradlew test`.

## Content licensing — please verify before shipping

This repo bundles two third-party data files as Android assets:
`lectionary_swahili.json` (reading references + calendar data) and
`bible_swahili.sqlite` (Swahili scripture text with an embedded KJV
interlinear). Their original source/license wasn't provided alongside them.
Before publishing this app, please confirm you have the right to
redistribute both — the Bible text in particular, since some Swahili
translations are still in copyright even though this specific file appears
to pair with the public-domain KJV as an interlinear (a pattern common to
older, freely-distributed "Union Version"-style Bible datasets, but not a
guarantee of the license terms for *this* file).
