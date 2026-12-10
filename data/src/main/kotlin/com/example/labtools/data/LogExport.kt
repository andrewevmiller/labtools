package com.example.labtools.data

import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/*
 * Experiment log export (module spec §4.2): CSV (RFC 4180) and plain text.
 * Entries are written in the order given; LogEntryDao.getAllChronological()
 * gives oldest first.
 */

/** Column headers of [logToCsv]. */
val LOG_CSV_HEADER: List<String> = listOf("Date", "Tool", "Inputs", "Protocol")

private val DATE_FORMAT: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.ROOT)

/** "2026-12-10 14:05" in [zone]. */
fun formatLogDate(dateMillis: Long, zone: ZoneId = ZoneId.systemDefault()): String =
    DATE_FORMAT.format(Instant.ofEpochMilli(dateMillis).atZone(zone))

/**
 * One RFC 4180 field: quoted when it contains a comma, a double quote, CR or
 * LF (or starts or ends with a space, so spreadsheets keep it); an embedded
 * double quote is doubled.
 */
fun csvField(value: String): String {
    val needsQuotes = value.any { it == ',' || it == '"' || it == '\r' || it == '\n' } ||
        value.startsWith(' ') || value.endsWith(' ')
    return if (needsQuotes) "\"" + value.replace("\"", "\"\"") + "\"" else value
}

/** One CSV record (no line break). */
fun csvRow(fields: List<String>): String = fields.joinToString(",") { csvField(it) }

/**
 * The log as CSV: a header row, then one row per entry (date, tool, inputs
 * JSON, protocol text). Records end in CRLF, as RFC 4180 says; line breaks
 * inside a protocol are kept inside its quoted field.
 */
fun logToCsv(entries: List<LogEntryEntity>, zone: ZoneId = ZoneId.systemDefault()): String =
    buildString {
        append(csvRow(LOG_CSV_HEADER)).append("\r\n")
        for (e in entries) {
            append(csvRow(listOf(formatLogDate(e.dateMillis, zone), e.tool, e.inputsJson, e.protocolText)))
            append("\r\n")
        }
    }

/** The log as plain text for an ELN: one block per entry, separated by a blank line. */
fun logToText(entries: List<LogEntryEntity>, zone: ZoneId = ZoneId.systemDefault()): String =
    entries.joinToString("\n\n") { e ->
        buildString {
            append(formatLogDate(e.dateMillis, zone)).append(" · ").append(e.tool).append('\n')
            append("Inputs: ").append(e.inputsJson).append('\n')
            append(e.protocolText.trimEnd())
        }
    }.let { if (it.isEmpty()) it else it + "\n" }
