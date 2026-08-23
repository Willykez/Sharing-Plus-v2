package com.willykez.misale.data.engine

import android.content.Context
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.BufferedReader
import java.io.InputStreamReader

/** Loads `assets/lectionary_swahili.json` once and caches the parsed root. */
object LectionaryJsonLoader {
    @Volatile private var cached: JsonObject? = null

    fun load(context: Context): JsonObject {
        cached?.let { return it }
        synchronized(this) {
            cached?.let { return it }
            val text = context.assets.open("lectionary_swahili.json").use { stream ->
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).readText()
            }
            val parsed = Json { ignoreUnknownKeys = true }.parseToJsonElement(text).jsonObject
            cached = parsed
            return parsed
        }
    }
}

// ---- small, defensive navigation helpers over kotlinx.serialization.json ----

fun JsonObject.obj(key: String): JsonObject? = this[key]?.let { runCatching { it.jsonObject }.getOrNull() }
fun JsonObject.arr(key: String): JsonArray? = this[key]?.let { runCatching { it.jsonArray }.getOrNull() }
fun JsonObject.str(key: String): String? =
    this[key]?.let { runCatching { it.jsonPrimitive.content }.getOrNull() }

fun JsonElement.asObjOrNull(): JsonObject? = runCatching { jsonObject }.getOrNull()
fun JsonElement.asStringOrNull(): String? = runCatching { jsonPrimitive.content }.getOrNull()

/** True if this element is a "leaf" reading object (has at least one of the
 * canonical reading fields) rather than a container of sub-periods. */
fun JsonObject.looksLikeReadingLeaf(): Boolean =
    containsKey("SOMO_LA_KWANZA") || containsKey("INJILI") || keys.any { it.startsWith("INJILI") }

/** Find an entry in a JsonArray of day-objects whose "siku" field equals [dayAbbrev]. */
fun JsonArray.findBySiku(dayAbbrev: String): JsonObject? =
    mapNotNull { it.asObjOrNull() }.firstOrNull { it.str("siku") == dayAbbrev }

/** Find an entry in a JsonArray of date-tagged objects whose "tarehe" field
 * contains [needle] (case sensitive substring match, e.g. "Des 26"). */
fun JsonArray.findByTareheContains(needle: String): JsonObject? =
    mapNotNull { it.asObjOrNull() }.firstOrNull { (it.str("tarehe") ?: "").contains(needle) }
