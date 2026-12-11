package com.fitvault.app.data.remote.gemini

import kotlinx.serialization.json.Json

object GeminiJsonParser {
    val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
    }

    fun stripMarkdownFences(raw: String): String {
        var cleaned = raw.trim()
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.removePrefix("```json")
                .removePrefix("```JSON")
                .removePrefix("```")
                .trim()
            if (cleaned.endsWith("```")) {
                cleaned = cleaned.removeSuffix("```").trim()
            }
        }
        val firstObj = cleaned.indexOf('{')
        val firstArr = cleaned.indexOf('[')
        val start = when {
            firstObj == -1 && firstArr == -1 -> return cleaned
            firstObj == -1 -> firstArr
            firstArr == -1 -> firstObj
            else -> minOf(firstObj, firstArr)
        }
        val endChar = if (cleaned[start] == '{') '}' else ']'
        val end = cleaned.lastIndexOf(endChar)
        return if (end > start) cleaned.substring(start, end + 1).trim() else cleaned
    }

    inline fun <reified T> decode(rawText: String): T {
        val cleaned = stripMarkdownFences(rawText)
        return json.decodeFromString<T>(cleaned)
    }
}
