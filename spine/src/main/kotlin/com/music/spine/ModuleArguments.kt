package com.music.spine

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

internal fun moduleContext(settings: Map<String, String>): JsonObject =
    JsonObject(mapOf("settings" to JsonObject(mapOf("value" to
        JsonObject(settings.mapValues { JsonPrimitive(it.value) })
    ))))

// Encode the argument array as data, then encode that JSON as a JS string literal.
internal fun serializeModuleArguments(args: List<JsonElement>): String =
    JsonPrimitive(JsonArray(args).toString()).toString()
        .replace("\u2028", "\\u2028")
        .replace("\u2029", "\\u2029")
