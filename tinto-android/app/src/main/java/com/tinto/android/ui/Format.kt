package com.tinto.android.ui

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

private val monthYear = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
private val monthDayYear = DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault())

private fun parseIso(iso: String): LocalDate? = try {
    Instant.parse(iso).atZone(ZoneId.systemDefault()).toLocalDate()
} catch (e: Exception) {
    try {
        LocalDate.parse(iso.take(10))
    } catch (e: Exception) {
        null
    }
}

/** "Mar 2026" — mirrors the iOS `.dateTime.month(.abbreviated).year()` format. */
fun formatIsoMonthYear(iso: String): String = parseIso(iso)?.format(monthYear) ?: ""

/** "Mar 3, 2026" — mirrors the iOS `.dateTime.month(.abbreviated).day().year()` format. */
fun formatIsoDate(iso: String): String = parseIso(iso)?.format(monthDayYear) ?: ""
