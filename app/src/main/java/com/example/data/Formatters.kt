package com.example.data

import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToLong

object LabFormatters {
    private val ptBr = Locale("pt", "BR")
    private val isoRegex = Regex("""^\d{4}-\d{2}-\d{2}$""")

    fun formatCurrency(cents: Long): String {
        val formatter = NumberFormat.getCurrencyInstance(ptBr)
        return formatter.format(cents / 100.0)
    }

    fun formatCurrencyCompact(cents: Long): String {
        val value = cents / 100.0
        return String.format(ptBr, "%.2f", value)
    }

    fun parseCurrencyToCents(input: String): Long? {
        val raw = input.trim().replace("R$", "").replace(" ", "")
        if (raw.isBlank()) return 0L
        val normalized = when {
            raw.contains(",") && raw.contains(".") -> {
                if (raw.lastIndexOf(',') > raw.lastIndexOf('.')) {
                    raw.replace(".", "").replace(",", ".")
                } else {
                    raw.replace(",", "")
                }
            }
            raw.contains(",") -> raw.replace(",", ".")
            raw.contains(".") -> {
                val afterDot = raw.substringAfterLast('.')
                if (afterDot.length == 3 && raw.count { it == '.' } >= 1) {
                    raw.replace(".", "")
                } else {
                    raw
                }
            }
            else -> raw
        }
        val parsed = normalized.toDoubleOrNull() ?: return null
        if (parsed < 0.0 || parsed > 1_000_000.0) return null
        return (parsed * 100.0).roundToLong()
    }

    fun formatHoursMinutes(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        val hours = safe / 60L
        val minutes = safe % 60L
        return String.format(ptBr, "%02dh(s)%02d", hours, minutes)
    }

    fun formatHoursShort(totalMinutes: Long): String {
        val safe = totalMinutes.coerceAtLeast(0L)
        val hours = safe / 60L
        val minutes = safe % 60L
        return if (minutes == 0L) "${hours}h" else "${hours}h${String.format(ptBr, "%02d", minutes)}"
    }

    fun formatFicha(seq: Long): String {
        val safe = seq.coerceAtLeast(1L)
        return String.format(Locale.US, "%05d-1", safe)
    }

    fun todayIso(): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(Calendar.getInstance().time)
    }

    fun addDaysIso(baseIso: String, days: Int): String {
        val cal = parseIsoCalendar(baseIso) ?: Calendar.getInstance()
        cal.add(Calendar.DAY_OF_YEAR, days)
        return formatCalendarIso(cal)
    }

    fun currentWeekStartIso(referenceIso: String = todayIso()): String {
        val cal = parseIsoCalendar(referenceIso) ?: Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.SUNDAY
        val dow = cal.get(Calendar.DAY_OF_WEEK) // Sunday = 1
        cal.add(Calendar.DAY_OF_YEAR, -(dow - Calendar.SUNDAY))
        return formatCalendarIso(cal)
    }

    fun weekDaysIso(startIso: String): List<String> =
        (0..6).map { addDaysIso(startIso, it) }

    fun currentMonthPrefix(): String = todayIso().take(7)

    fun isoToDisplayDate(iso: String): String {
        if (!isoRegex.matches(iso)) return iso
        val parts = iso.split("-")
        return "${parts[2]}/${parts[1]}/${parts[0]}"
    }

    fun isoToShortDate(iso: String): String {
        if (!isoRegex.matches(iso)) return iso
        val parts = iso.split("-")
        return "${parts[2]}/${parts[1]}"
    }

    fun isoToDayNameShort(iso: String): String {
        val cal = parseIsoCalendar(iso) ?: return ""
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "Dom"
            Calendar.MONDAY -> "Seg"
            Calendar.TUESDAY -> "Ter"
            Calendar.WEDNESDAY -> "Qua"
            Calendar.THURSDAY -> "Qui"
            Calendar.FRIDAY -> "Sex"
            Calendar.SATURDAY -> "Sáb"
            else -> ""
        }
    }

    fun isoToDayNameFull(iso: String): String {
        val cal = parseIsoCalendar(iso) ?: return ""
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.SUNDAY -> "domingo"
            Calendar.MONDAY -> "segunda"
            Calendar.TUESDAY -> "terça"
            Calendar.WEDNESDAY -> "quarta"
            Calendar.THURSDAY -> "quinta"
            Calendar.FRIDAY -> "sexta"
            Calendar.SATURDAY -> "sábado"
            else -> ""
        }
    }

    fun dayOfWeekIndexSundayFirst(iso: String): Int? {
        val cal = parseIsoCalendar(iso) ?: return null
        return cal.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY // 0..6
    }

    fun isValidIsoDate(iso: String): Boolean = isoRegex.matches(iso)

    fun sanitizeIdSegment(raw: String): String {
        val cleaned = raw.lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9]+"), "_")
            .trim('_')
            .take(40)
        return cleaned.ifBlank { "bancada" }
    }

    private fun parseIsoCalendar(iso: String): Calendar? {
        if (!isoRegex.matches(iso)) return null
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { isLenient = false }
        return try {
            val date = fmt.parse(iso) ?: return null
            Calendar.getInstance().apply { time = date }
        } catch (_: Exception) {
            null
        }
    }

    private fun formatCalendarIso(cal: Calendar): String {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return fmt.format(cal.time)
    }

    val weekLabels = listOf("Dom", "Seg", "Ter", "Qua", "Qui", "Sex", "Sáb")
}
