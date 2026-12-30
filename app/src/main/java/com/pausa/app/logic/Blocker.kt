package com.pausa.app.logic

import android.content.Context
import com.pausa.app.data.DayStats
import com.pausa.app.data.Schedule
import com.pausa.app.data.Store
import java.time.LocalDateTime

/** Decide si una app debe bloquearse ahora mismo y por qué. */
object Blocker {
    data class Reason(
        val kind: String,      // focus | schedule | limit
        val title: String,
        val detail: String,
        val strict: Boolean,
    )

    fun scheduleActive(s: Schedule, now: LocalDateTime = LocalDateTime.now()): Boolean {
        if (!s.enabled) return false
        val m = now.hour * 60 + now.minute
        val d = now.dayOfWeek.value
        val prev = if (d == 1) 7 else d - 1
        return when {
            s.startMin == s.endMin -> d in s.days
            s.startMin < s.endMin -> d in s.days && m >= s.startMin && m < s.endMin
            else -> (d in s.days && m >= s.startMin) || (prev in s.days && m < s.endMin)
        }
    }

    fun focusActive(ctx: Context): Boolean {
        if (activeStudy(ctx) != null) return true
        val f = Store.get(ctx).focus ?: return false
        return !f.completed && System.currentTimeMillis() < f.endAt
    }

    /** Intervalo de estudio en curso (elegido desde dinamic island). */
    fun activeStudy(ctx: Context, now: Long = System.currentTimeMillis()) =
        Store.get(ctx).studies.firstOrNull { now >= it.startAt && now < it.endAt }

    fun check(ctx: Context, pkg: String, today: () -> DayStats): Reason? {
        val st = Store.get(ctx)
        val now = System.currentTimeMillis()

        st.focus?.let { f ->
            if (!f.completed && now < f.endAt && pkg in f.pkgs) {
                return Reason("focus", "Sesión de enfoque",
                    "Quedan ${fmtDur(f.endAt - now)}. Tú puedes.", f.strict)
            }
        }

        // Estudio: concentración estricta, como una sesión de enfoque que no se puede cancelar
        st.studies.firstOrNull { now >= it.startAt && now < it.endAt && pkg in it.pkgs }?.let { s ->
            return Reason("focus", "Hora de estudio",
                "Hasta las ${fmtClock(minuteOfDay(s.endAt))}. Quedan ${fmtDur(s.endAt - now)}. Tú puedes.", true)
        }

        val snoozed = st.snoozeUntil(pkg) > now

        st.schedules.firstOrNull { pkg in it.pkgs && scheduleActive(it) }?.let { s ->
            if (!snoozed || s.strict) {
                return Reason("schedule", s.name.ifBlank { "Horario bloqueado" },
                    "Bloqueado hasta las ${fmtClock(s.endMin)}.", s.strict)
            }
        }

        val limit = st.limitFor(pkg) ?: return null
        if (snoozed) return null
        val app = today().app(pkg)
        val used = app?.ms ?: 0L
        if (limit.minutes > 0 && used >= limit.minutes * 60_000L) {
            return Reason("limit", "Límite diario alcanzado",
                "Hoy llevas ${fmtDur(used)} de ${fmtDur(limit.minutes * 60_000L)}.", false)
        }
        return null
    }

    fun minuteOfDay(t: Long): Int = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).let { it.hour * 60 + it.minute }

    /** Datos para la pantalla previa a abrir una app con aperturas limitadas. */
    data class Gate(val pkg: String, val left: Int, val max: Int, val perOpen: Int, val expired: Boolean)

    /** Devuelve la pantalla de aperturas si la app la necesita ahora (no hay una apertura en curso). */
    fun gate(ctx: Context, pkg: String): Gate? {
        val st = Store.get(ctx)
        val limit = st.limitFor(pkg) ?: return null
        if (limit.opens <= 0) return null
        val now = System.currentTimeMillis()
        if (st.snoozeUntil(pkg) > now) return null
        val until = st.sessionUntil(pkg)
        if (sessionActive(st, pkg, now)) return null
        val granted = st.grantedToday(pkg)
        // "expired": la apertura acaba de terminar por tiempo (en los últimos 10 min).
        val expired = granted > 0 && until > 0 && now - until in 0 until 10 * 60_000L
        return Gate(pkg, maxOf(0, limit.opens - granted), limit.opens, limit.perOpen, expired)
    }

    /** En las estadísticas y en las aperturas sin minutos, volver antes de esto es seguir en la misma. */
    const val LEAVE_GRACE = 60_000L

    private fun sessionActive(st: Store, pkg: String, now: Long): Boolean {
        val left = st.leftAt(pkg)
        val until = st.sessionUntil(pkg)
        return when {
            left == 0L -> until > now
            until <= left -> false
            now - left <= LEAVE_GRACE -> true
            // con minutos el temporizador está en pausa hasta que vuelvas (los que sobran no pasan al día siguiente)
            else -> timed(st, pkg) && dayOf(left) == dayOf(now)
        }
    }

    private fun timed(st: Store, pkg: String) = (st.limitFor(pkg)?.perOpen ?: 0) > 0
    private fun dayOf(t: Long) = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate()

    /** Lo que queda de una apertura en pausa (0 = no hay ninguna). */
    fun pausedLeft(ctx: Context, pkg: String, now: Long = System.currentTimeMillis()): Long {
        val st = Store.get(ctx)
        val left = st.leftAt(pkg)
        return if (left != 0L && timed(st, pkg) && sessionActive(st, pkg, now)) st.sessionUntil(pkg) - left else 0L
    }

    /** Has salido de [pkg]: el temporizador de su apertura se pausa. */
    fun left(ctx: Context, pkg: String, now: Long = System.currentTimeMillis()) {
        val st = Store.get(ctx)
        if (st.leftAt(pkg) == 0L && st.sessionUntil(pkg) > now) st.setLeftAt(pkg, now)
    }

    /** Has vuelto a [pkg]: el temporizador sigue con los minutos que le quedaban. */
    fun back(ctx: Context, pkg: String, now: Long = System.currentTimeMillis()) {
        val st = Store.get(ctx)
        val left = st.leftAt(pkg)
        if (left == 0L || !sessionActive(st, pkg, now)) return
        st.resume(pkg, st.sessionUntil(pkg) + if (timed(st, pkg)) maxOf(0L, now - left) else 0L)
    }

    /** Gasta una apertura al pulsar «Abrir». Devuelve false si ya no quedan. Pulsar dos veces solo gasta una. */
    @Synchronized
    fun open(ctx: Context, pkg: String): Boolean {
        val g = gate(ctx, pkg) ?: return true
        if (g.left <= 0) return false
        Store.get(ctx).grantOpen(pkg, System.currentTimeMillis() + sessionLength(g.perOpen))
        return true
    }

    /** Duración de una apertura nueva. Sin tope de minutos, dura hasta que sales de la app. */
    fun sessionLength(perOpen: Int): Long = if (perOpen > 0) perOpen * 60_000L else 12 * 3_600_000L
}
