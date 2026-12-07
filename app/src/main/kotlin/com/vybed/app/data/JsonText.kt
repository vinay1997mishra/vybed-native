package com.vybed.app.data

/**
 * Minimal flat-JSON helpers for local prefs stores — Phase 8 follow-up.
 *
 * Hand-written pure Kotlin on purpose: `org.json` lives in android.jar,
 * whose classes are stubs in JVM unit tests (they throw at runtime
 * there), so any JSON a unit test must parse or build goes through
 * these functions instead. Only flat objects are supported (string /
 * long fields, no nesting) — that is all the local stores need.
 * Used by [BlocklistStore] and [VisitorStore].
 */

/** Escape one JSON string value (quotes, backslash, control chars). */
fun jsonEscape(value: String): String = buildString {
    for (c in value) {
        when (c) {
            '"' -> append("\\\"")
            '\\' -> append("\\\\")
            '\n' -> append("\\n")
            '\r' -> append("\\r")
            '\t' -> append("\\t")
            else -> if (c < ' ') append("\\u%04x".format(c.code)) else append(c)
        }
    }
}

/** Unescape one JSON string value (the reverse of [jsonEscape]). */
fun jsonUnescape(value: String): String {
    val out = StringBuilder()
    var i = 0
    while (i < value.length) {
        val c = value[i]
        if (c == '\\' && i + 1 < value.length) {
            when (value[i + 1]) {
                '"' -> out.append('"')
                '\\' -> out.append('\\')
                'n' -> out.append('\n')
                'r' -> out.append('\r')
                't' -> out.append('\t')
                'u' -> {
                    val hex = value.substring(
                        (i + 2).coerceAtMost(value.length),
                        (i + 6).coerceAtMost(value.length),
                    )
                    out.append(hex.toIntOrNull(16)?.toChar() ?: '?')
                    i += 4
                }
                else -> out.append(value[i + 1])
            }
            i += 2
        } else {
            out.append(c)
            i++
        }
    }
    return out.toString()
}

/** Split a JSON array's top-level `{...}` objects (string-aware, no nesting). */
fun splitTopLevelObjects(json: String): List<String> {
    val out = mutableListOf<String>()
    var depth = 0
    var start = -1
    var inString = false
    var escaped = false
    for (i in json.indices) {
        val c = json[i]
        if (inString) {
            if (escaped) escaped = false
            else if (c == '\\') escaped = true
            else if (c == '"') inString = false
            continue
        }
        when (c) {
            '"' -> inString = true
            '{' -> {
                if (depth == 0) start = i
                depth++
            }
            '}' -> {
                depth--
                if (depth == 0 && start >= 0) {
                    out += json.substring(start, i + 1)
                    start = -1
                }
            }
        }
    }
    return out
}

/** One `"key": "string value"` field from a flat JSON object, or null. */
fun jsonStringField(obj: String, key: String): String? {
    val match = Regex(
        "\"" + Regex.escape(key) + "\"\\s*:\\s*\"((?:[^\"\\\\]|\\\\.)*)\"",
    ).find(obj) ?: return null
    return jsonUnescape(match.groupValues[1])
}

/** One `"key": 123` field from a flat JSON object, or 0. */
fun jsonLongField(obj: String, key: String): Long =
    Regex("\"" + Regex.escape(key) + "\"\\s*:\\s*(-?\\d+)")
        .find(obj)?.groupValues?.get(1)?.toLongOrNull() ?: 0L
