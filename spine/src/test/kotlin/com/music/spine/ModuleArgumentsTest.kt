package com.music.spine

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

class ModuleArgumentsTest {
    @Test
    fun roundTripSpecialCharacters() {
        val text = "quote\" backslash\\ newline\n unicode\u2028\u2029"
        val args = JsonArray(listOf(JsonPrimitive(text), JsonPrimitive(50),
            moduleContext(mapOf(text to text))))
        val encoded = serializeModuleArguments(args)
        val decoded = Json.parseToJsonElement(encoded).jsonPrimitive.content
        assertEquals(args, Json.parseToJsonElement(decoded))
    }
}
