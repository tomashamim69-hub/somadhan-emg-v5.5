package com.example.util

import com.google.firebase.Timestamp
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Result of parsing a CSV file
 */
data class CsvParsedResult(
    val headers: List<String>,
    val rows: List<Map<String, String>>,
    val rawRowCount: Int
)

/**
 * Summary of CSV Import execution
 */
data class CsvImportSummary(
    val totalRows: Int,
    val addedCount: Int,
    val updatedCount: Int,
    val skippedCount: Int,
    val errors: List<String> = emptyList()
)

/**
 * Utility for parsing CSV streams and providing type-tolerant comparison & conversion.
 */
object CsvImportUtil {

    private val dateFormats = listOf(
        SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss.SSS'Z'", Locale.US),
        SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US),
        SimpleDateFormat("yyyy-MM-dd", Locale.US)
    )

    /**
     * Parses an input stream into headers and row maps.
     * Accurately handles UTF-8 BOM, quoted fields containing commas, escaped quotes (""),
     * and multiline fields (such as serialized JSON objects or long descriptions).
     */
    fun parseCsv(inputStream: InputStream): CsvParsedResult {
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        var fullText = reader.readText()

        // Strip UTF-8 BOM if present
        if (fullText.startsWith("\uFEFF")) {
            fullText = fullText.substring(1)
        }

        val allTokens = parseAllCsvRows(fullText)
        if (allTokens.isEmpty()) {
            return CsvParsedResult(headers = emptyList(), rows = emptyList(), rawRowCount = 0)
        }

        val headers = allTokens.first().map { it.trim().removeSurrounding("\"").replace("\"\"", "\"") }
        val dataRows = mutableListOf<Map<String, String>>()

        for (i in 1 until allTokens.size) {
            val rowTokens = allTokens[i]
            // Skip empty rows
            if (rowTokens.all { it.isBlank() }) continue

            val rowMap = mutableMapOf<String, String>()
            headers.forEachIndexed { index, header ->
                val rawVal = if (index < rowTokens.size) rowTokens[index] else ""
                rowMap[header] = rawVal
            }
            dataRows.add(rowMap)
        }

        return CsvParsedResult(
            headers = headers,
            rows = dataRows,
            rawRowCount = dataRows.size
        )
    }

    /**
     * Full CSV state machine parser to handle multiline quoted strings and escaped quotes.
     */
    private fun parseAllCsvRows(text: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        val currentRow = mutableListOf<String>()
        val currentField = StringBuilder()
        var insideQuotes = false
        var i = 0
        val len = text.length

        while (i < len) {
            val c = text[i]

            if (insideQuotes) {
                if (c == '"') {
                    if (i + 1 < len && text[i + 1] == '"') {
                        // Escaped double quote
                        currentField.append('"')
                        i++ // Skip second quote
                    } else {
                        // Closing quote
                        insideQuotes = false
                    }
                } else {
                    currentField.append(c)
                }
            } else {
                when (c) {
                    '"' -> {
                        insideQuotes = true
                    }
                    ',' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                    }
                    '\r' -> {
                        if (i + 1 < len && text[i + 1] == '\n') {
                            i++ // Skip '\n'
                        }
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    '\n' -> {
                        currentRow.add(currentField.toString())
                        currentField.clear()
                        rows.add(currentRow.toList())
                        currentRow.clear()
                    }
                    else -> {
                        currentField.append(c)
                    }
                }
            }
            i++
        }

        if (currentField.isNotEmpty() || currentRow.isNotEmpty()) {
            currentRow.add(currentField.toString())
            rows.add(currentRow.toList())
        }

        return rows
    }

    /**
     * Converts a raw string cell into typed Firestore value (Boolean, Long, Double, Timestamp, Map, List, String, or null)
     */
    fun parseRawValueToTyped(raw: String): Any? {
        val trimmed = raw.trim()
        if (trimmed.isEmpty() || trimmed.equals("null", ignoreCase = true)) {
            return null
        }

        // Boolean check
        if (trimmed.equals("true", ignoreCase = true)) return true
        if (trimmed.equals("false", ignoreCase = true)) return false

        // JSON Object check
        if (trimmed.startsWith("{") && trimmed.endsWith("}")) {
            try {
                val json = JSONObject(trimmed)
                return jsonObjectToMap(json)
            } catch (_: Exception) { }
        }

        // JSON Array check
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
            try {
                val jsonArr = JSONArray(trimmed)
                return jsonArrayToList(jsonArr)
            } catch (_: Exception) { }
        }

        // Timestamp / Date check
        for (format in dateFormats) {
            try {
                val date = format.parse(trimmed)
                if (date != null && trimmed.length >= 10 && (trimmed.contains("-") || trimmed.contains("/"))) {
                    // Only convert if it really looks like a date string and parsed fully
                    return Timestamp(date)
                }
            } catch (_: Exception) { }
        }

        // Integer / Long check
        trimmed.toLongOrNull()?.let { return it }

        // Double check
        trimmed.toDoubleOrNull()?.let { return it }

        // Fallback to string
        return trimmed
    }

    /**
     * Type-tolerant equivalence check between CSV cell string and Firestore existing value.
     * Prevents false negatives (e.g. "100" vs 100 or "true" vs true).
     */
    fun areValuesEquivalent(csvVal: String?, existingVal: Any?): Boolean {
        val c = csvVal?.trim() ?: ""

        // Null / Empty equivalences
        if (existingVal == null) {
            return c.isEmpty() || c.equals("null", ignoreCase = true)
        }
        if (c.isEmpty() || c.equals("null", ignoreCase = true)) {
            return existingVal == null || existingVal.toString().trim().isEmpty()
        }

        // Boolean check
        if (existingVal is Boolean) {
            val cBool = when {
                c.equals("true", ignoreCase = true) -> true
                c.equals("false", ignoreCase = true) -> false
                else -> null
            }
            return cBool == existingVal
        }

        // Number check (Integer, Long, Float, Double)
        if (existingVal is Number) {
            val cNum = c.toDoubleOrNull()
            val eNum = existingVal.toDouble()
            if (cNum != null) {
                return cNum == eNum
            }
        }

        // Timestamp check
        if (existingVal is Timestamp) {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
            val existingFormatted = sdf.format(existingVal.toDate())
            if (c == existingFormatted) return true

            for (format in dateFormats) {
                try {
                    val parsedDate = format.parse(c)
                    if (parsedDate != null && parsedDate.time == existingVal.toDate().time) {
                        return true
                    }
                } catch (_: Exception) { }
            }
        }

        // Map comparison
        if (existingVal is Map<*, *>) {
            try {
                if (c.startsWith("{") && c.endsWith("}")) {
                    val csvMap = jsonObjectToMap(JSONObject(c))
                    return mapsEquivalent(csvMap, existingVal as Map<String, Any?>)
                }
            } catch (_: Exception) { }
        }

        // List comparison
        if (existingVal is List<*>) {
            try {
                if (c.startsWith("[") && c.endsWith("]")) {
                    val csvList = jsonArrayToList(JSONArray(c))
                    return listsEquivalent(csvList, existingVal as List<Any?>)
                }
            } catch (_: Exception) { }
        }

        // String fallback
        return c == existingVal.toString().trim()
    }

    private fun mapsEquivalent(m1: Map<String, Any?>, m2: Map<String, Any?>): Boolean {
        if (m1.size != m2.size) return false
        for ((k, v1) in m1) {
            val v2 = m2[k]
            if (v1 == null && v2 == null) continue
            if (v1 == null || v2 == null) return false
            if (v1.toString().trim() != v2.toString().trim()) return false
        }
        return true
    }

    private fun listsEquivalent(l1: List<Any?>, l2: List<Any?>): Boolean {
        if (l1.size != l2.size) return false
        for (i in l1.indices) {
            val v1 = l1[i]
            val v2 = l2[i]
            if (v1 == null && v2 == null) continue
            if (v1 == null || v2 == null) return false
            if (v1.toString().trim() != v2.toString().trim()) return false
        }
        return true
    }

    private fun jsonObjectToMap(json: JSONObject): Map<String, Any?> {
        val map = mutableMapOf<String, Any?>()
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            var value = json.get(key)
            if (value is JSONObject) {
                value = jsonObjectToMap(value)
            } else if (value is JSONArray) {
                value = jsonArrayToList(value)
            } else if (value == JSONObject.NULL) {
                value = null
            }
            map[key] = value
        }
        return map
    }

    private fun jsonArrayToList(json: JSONArray): List<Any?> {
        val list = mutableListOf<Any?>()
        for (i in 0 until json.length()) {
            var value = json.get(i)
            if (value is JSONObject) {
                value = jsonObjectToMap(value)
            } else if (value is JSONArray) {
                value = jsonArrayToList(value)
            } else if (value == JSONObject.NULL) {
                value = null
            }
            list.add(value)
        }
        return list
    }
}
