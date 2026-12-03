package com.example.util

import com.google.firebase.Timestamp
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private val INDONESIAN_LOCALE: Locale = Locale("id", "ID")

fun formatRupiah(amount: Long): String {
    val isNegative = amount < 0
    val absAmount = if (isNegative) -amount else amount
    val formatter = NumberFormat.getNumberInstance(INDONESIAN_LOCALE)
    val formatted = formatter.format(absAmount)
    return if (isNegative) "-Rp $formatted" else "Rp $formatted"
}

fun formatCompactRupiah(amount: Long): String {
    return when {
        amount >= 1_000_000L -> {
            val jt = amount / 1_000_000.0
            if (amount % 1_000_000L == 0L) "${amount / 1_000_000L}jt"
            else String.format(INDONESIAN_LOCALE, "%.1fjt", jt)
        }
        amount >= 1_000L -> {
            val rb = amount / 1_000.0
            if (amount % 1_000L == 0L) "${amount / 1_000L}rb"
            else String.format(INDONESIAN_LOCALE, "%.1frb", rb)
        }
        else -> amount.toString()
    }
}

fun currentDateKey(date: Date = Date()): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(date)

fun currentMonthKey(date: Date = Date()): String =
    SimpleDateFormat("yyyy-MM", Locale.US).format(date)

fun currentYearKey(date: Date = Date()): String =
    SimpleDateFormat("yyyy", Locale.US).format(date)

fun formatTimeOnly(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("HH:mm", INDONESIAN_LOCALE).format(date)
}

fun formatDateTimeFull(timestamp: Timestamp?): String {
    val date = (timestamp ?: Timestamp.now()).toDate()
    return SimpleDateFormat("dd MMM yyyy • HH:mm", INDONESIAN_LOCALE).format(date)
}

fun formatDayLabel(calendar: Calendar): String {
    val today = Calendar.getInstance()
    val isToday = calendar.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
        calendar.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR)
    val formatted = SimpleDateFormat("d MMM yyyy", INDONESIAN_LOCALE).format(calendar.time)
    return if (isToday) "Hari Ini • $formatted" else {
        val dayName = SimpleDateFormat("EEE", INDONESIAN_LOCALE).format(calendar.time)
        "$dayName, $formatted"
    }
}

fun formatMonthLabel(calendar: Calendar): String =
    SimpleDateFormat("MMMM yyyy", INDONESIAN_LOCALE).format(calendar.time)

fun formatYearLabel(calendar: Calendar): String =
    "Tahun ${calendar.get(Calendar.YEAR)}"

fun shortIndonesianMonth(monthIndexZeroBased: Int): String {
    val names = listOf("Jan", "Feb", "Mar", "Apr", "Mei", "Jun", "Jul", "Agu", "Sep", "Okt", "Nov", "Des")
    return names.getOrElse(monthIndexZeroBased) { "" }
}
