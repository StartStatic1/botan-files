package com.botan.files.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

object Formatters {
    private val localePtBr = Locale("pt", "BR")
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm", localePtBr)
    private val dayMonthFormatter = DateTimeFormatter.ofPattern("dd MMM", localePtBr)
    private val fullDateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy", localePtBr)
    private val classicDateFormatter = DateTimeFormatter.ofPattern("d 'de' MMM 'de' yyyy", localePtBr)
    private val batchDateFormatter = DateTimeFormatter.ofPattern("dd MMM · HH:mm", localePtBr)

    /** Percentage with 1 decimal in pt-BR (e.g. "94,6%"). */
    fun formatPercent(fraction: Float): String {
        val pct = (fraction.coerceIn(0f, 1f) * 100f)
        return String.format(localePtBr, "%.1f%%", pct)
    }

    fun formatSize(bytes: Long): String {
        if (bytes < 0L) return "0 B"
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(localePtBr, "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(localePtBr, "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(localePtBr, "%.2f GB", gb)
    }

    fun formatItemCount(count: Int): String = when {
        count < 0 -> "Pasta"
        count == 0 -> "0 itens"
        count == 1 -> "1 item"
        else -> "$count itens"
    }

    fun formatDate(millis: Long, nowDate: LocalDate = LocalDate.now()): String {
        if (millis <= 0L) return "—"
        return try {
            val zdt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            val date = zdt.toLocalDate()
            when {
                date == nowDate -> "Hoje, ${timeFormatter.format(zdt)}"
                date == nowDate.minusDays(1) -> "Ontem, ${timeFormatter.format(zdt)}"
                date.year == nowDate.year -> dayMonthFormatter.format(zdt)
                else -> fullDateFormatter.format(zdt)
            }
        } catch (_: Throwable) {
            "—"
        }
    }

    /** Classic PC-style date format in pt-BR (e.g. "21 de dez. de 2026"). */
    fun formatClassicDate(millis: Long): String {
        if (millis <= 0L) return "—"
        return try {
            val zdt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            val raw = classicDateFormatter.format(zdt)
            // Ensure month abbreviation ends with a period in pt-BR if JDK omits it
            raw
        } catch (_: Throwable) {
            "—"
        }
    }

    fun formatBatchDate(millis: Long): String {
        if (millis <= 0L) return "Recente"
        return try {
            val zdt = Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault())
            batchDateFormatter.format(zdt)
        } catch (_: Throwable) {
            "Recente"
        }
    }
}
