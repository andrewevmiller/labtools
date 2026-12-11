package com.example.labtools.data

/**
 * A flat JSON object for [LogEntryEntity.inputsJson]. Values are written as
 * JSON strings, numbers or booleans; null becomes JSON null. Tools use this so
 * every log entry has the same shape without each module re-implementing
 * escaping.
 */
fun logInputsJson(vararg pairs: Pair<String, Any?>): String =
    pairs.joinToString(prefix = "{", postfix = "}", separator = ",") { (k, v) ->
        jsonString(k) + ":" + when (v) {
            null -> "null"
            is Boolean -> v.toString()
            is Double -> if (v.isFinite()) v.toString() else "null"
            is Number -> v.toString()
            else -> jsonString(v.toString())
        }
    }

private fun jsonString(s: String): String = buildString {
    append('"')
    for (ch in s) {
        when (ch) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (ch < ' ') append("\\u").append(ch.code.toString(16).padStart(4, '0')) else append(ch)
        }
    }
    append('"')
}
