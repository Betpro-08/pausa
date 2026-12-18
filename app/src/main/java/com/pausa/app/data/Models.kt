package com.pausa.app.data

class AppStat(val pkg: String, var ms: Long = 0L, var opens: Int = 0)

/** Uso calculado de un día (en vivo a partir de los eventos del sistema o desde el histórico). */
class DayStats(
    val dayStart: Long,
    val totalMs: Long,
    val pickups: Int,
    val opens: Int,
    val apps: List<AppStat>,
    val hourly: LongArray,
    val firstPickupAt: Long?,
) {
    fun app(pkg: String): AppStat? = apps.firstOrNull { it.pkg == pkg }

    companion object {
        fun empty(dayStart: Long) = DayStats(dayStart, 0, 0, 0, emptyList(), LongArray(24), null)
    }
}

/** minutes: tiempo máx. al día · opens: aperturas al día · perOpen: minutos por apertura (0 = sin tope). */
data class AppLimit(
    val pkg: String, val minutes: Int, val opens: Int, val perOpen: Int = 0,
    /** Cambio de aperturas máximas pendiente: se aplica a partir del día [nextFrom] (yyyy-MM-dd). */
    val nextOpens: Int? = null, val nextFrom: String? = null,
)

data class Schedule(
    val id: String,
    val name: String,
    val startMin: Int,
    val endMin: Int,
    val days: Set<Int>, // 1 = lunes … 7 = domingo
    val pkgs: Set<String>,
    val enabled: Boolean,
    val strict: Boolean,
)

data class Focus(
    val startAt: Long,
    val endAt: Long,
    val pkgs: Set<String>,
    val strict: Boolean,
    val completed: Boolean,
)

/** Intervalo de estudio elegido desde dinamic island: concentración estricta que cuenta como una sesión de enfoque. */
data class Study(val id: String, val startAt: Long, val endAt: Long, val pkgs: Set<String>)

data class ActiveChallenge(val id: String, val startDate: String, val status: String) // running | done | failed

data class Celebration(val emoji: String, val title: String, val message: String)
