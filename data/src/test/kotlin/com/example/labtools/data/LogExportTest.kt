package com.example.labtools.data

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset

class LogExportTest {
    private val utc: ZoneId = ZoneOffset.UTC
    private val t0 = LocalDateTime.of(2026, 12, 10, 14, 5).toInstant(ZoneOffset.UTC).toEpochMilli()

    @Test
    fun csvField_plainTextIsNotQuoted() {
        assertEquals("Seeding", csvField("Seeding"))
        assertEquals("", csvField(""))
        assertEquals("1.5 µL × 10⁶", csvField("1.5 µL × 10⁶"))
    }

    @Test
    fun csvField_quotesCommas() {
        assertEquals("\"a,b\"", csvField("a,b"))
    }

    @Test
    fun csvField_doublesQuotes() {
        assertEquals("\"say \"\"hi\"\"\"", csvField("say \"hi\""))
        assertEquals("\"\"\"\"", csvField("\""))
    }

    @Test
    fun csvField_quotesNewlines() {
        assertEquals("\"1. Mix.\n2. Seed.\"", csvField("1. Mix.\n2. Seed."))
        assertEquals("\"a\r\nb\"", csvField("a\r\nb"))
        assertEquals("\"a\rb\"", csvField("a\rb"))
    }

    @Test
    fun csvField_quotesLeadingOrTrailingSpace() {
        assertEquals("\" a\"", csvField(" a"))
        assertEquals("\"a \"", csvField("a "))
    }

    @Test
    fun logToCsv_oneRowPerEntryWithCrlf() {
        val entries = listOf(
            LogEntryEntity(1, t0, "Seeding", """{"nWells":96,"vessel":"96-well"}""", "1. Mix 2.0 mL.\n2. Add 100 µL, \"gently\"."),
            LogEntryEntity(2, t0 + 60_000, "C1V1", "{}", "Dilute")
        )
        val expected = "Date,Tool,Inputs,Protocol\r\n" +
            "2026-12-10 14:05,Seeding,\"{\"\"nWells\"\":96,\"\"vessel\"\":\"\"96-well\"\"}\",\"1. Mix 2.0 mL.\n2. Add 100 µL, \"\"gently\"\".\"\r\n" +
            "2026-12-10 14:06,C1V1,{},Dilute\r\n"
        assertEquals(expected, logToCsv(entries, utc))
    }

    @Test
    fun logToCsv_parsesBackToTheSameFields() {
        val protocol = "Line 1, with comma\nLine \"2\"\r\nLine 3"
        val csv = logToCsv(listOf(LogEntryEntity(1, t0, "Tool, odd", "{\"a\":\"b,c\"}", protocol)), utc)
        val records = parseCsv(csv)
        assertEquals(listOf(LOG_CSV_HEADER, listOf("2026-12-10 14:05", "Tool, odd", "{\"a\":\"b,c\"}", protocol)), records)
    }

    @Test
    fun logToCsv_emptyLogIsJustTheHeader() {
        assertEquals("Date,Tool,Inputs,Protocol\r\n", logToCsv(emptyList(), utc))
    }

    @Test
    fun logToText_blocksSeparatedByBlankLine() {
        val entries = listOf(
            LogEntryEntity(1, t0, "Seeding", "{}", "1. Mix.\n2. Seed.\n"),
            LogEntryEntity(2, t0, "C1V1", "{\"v\":1}", "Dilute.")
        )
        val expected = "2026-12-10 14:05 · Seeding\nInputs: {}\n1. Mix.\n2. Seed.\n\n" +
            "2026-12-10 14:05 · C1V1\nInputs: {\"v\":1}\nDilute.\n"
        assertEquals(expected, logToText(entries, utc))
        assertEquals("", logToText(emptyList(), utc))
    }

    /** A minimal RFC 4180 reader, to check the writer's output parses back. */
    private fun parseCsv(text: String): List<List<String>> {
        val records = mutableListOf<List<String>>()
        var fields = mutableListOf<String>()
        val field = StringBuilder()
        var i = 0
        var quoted = false
        while (i < text.length) {
            val c = text[i]
            if (quoted) {
                if (c == '"' && text.getOrNull(i + 1) == '"') { field.append('"'); i++ }
                else if (c == '"') quoted = false
                else field.append(c)
            } else when {
                c == '"' -> quoted = true
                c == ',' -> { fields.add(field.toString()); field.clear() }
                c == '\r' && text.getOrNull(i + 1) == '\n' -> {
                    fields.add(field.toString()); field.clear(); records.add(fields); fields = mutableListOf(); i++
                }
                else -> field.append(c)
            }
            i++
        }
        return records
    }
}
