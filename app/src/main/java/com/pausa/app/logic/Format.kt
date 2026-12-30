package com.pausa.app.logic

import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

val ES: Locale = Locale("es", "ES")

fun fmtDur(ms: Long): String {
    val totalMin = ms / 60_000L
    val h = totalMin / 60
    val m = totalMin % 60
    return when {
        ms in 1..59_999 -> "<1 min"
        h == 0L -> "$m min"
        m == 0L -> "$h h"
        else -> "$h h $m min"
    }
}

fun fmtDurShort(ms: Long): String {
    val totalMin = ms / 60_000L
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h == 0L) "${m}m" else "${h}h ${m}m"
}

fun fmtClock(minOfDay: Int): String = "%02d:%02d".format(minOfDay / 60, minOfDay % 60)

fun fmtCountdown(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    val h = s / 3600; val m = (s % 3600) / 60; val sec = s % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, sec) else "%02d:%02d".format(m, sec)
}

fun dayShort(d: Int): String = DayOfWeek.of(d).getDisplayName(TextStyle.SHORT, ES).take(1).uppercase()
fun dayName(d: DayOfWeek): String = d.getDisplayName(TextStyle.FULL, ES).replaceFirstChar { it.uppercase() }

fun opensText(n: Int): String = if (n == 1) "1 apertura" else "$n aperturas"

fun opensLeftText(left: Int, max: Int): String = when {
    left <= 0 -> "Sin aperturas hasta mañana"
    left == 1 -> "Queda 1 de $max aperturas"
    else -> "Quedan $left de $max aperturas"
}
