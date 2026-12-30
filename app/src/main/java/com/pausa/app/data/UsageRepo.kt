package com.pausa.app.data

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import com.pausa.app.logic.Blocker
import java.time.LocalDate
import java.time.ZoneId

/**
 * Calcula tiempo de pantalla, desbloqueos y aperturas de apps a partir de los eventos
 * de uso de Android (UsageStatsManager.queryEvents).
 */
object UsageRepo {
    private const val HOUR = 3_600_000L
    /** Cuánto se mira hacia atrás para saber qué app estaba abierta al llegar las 00:00. */
    private const val LOOKBACK = 12 * HOUR
    /** Android guarda los eventos alrededor de una semana; estos días seguro que están enteros. */
    const val RECENT_DAYS = 5L
    /** Lo que puede tardar Pausa en ponerse encima de una app recién abierta. */
    private const val GATE_DELAY = 10_000L
    private val OVERLAYS = setOf("com.pausa.app.ui.GateActivity", "com.pausa.app.ui.BlockActivity")
    private val zone: ZoneId get() = ZoneId.systemDefault()

    private val pastCache = HashMap<Long, DayStats>()

    /** Apps cuyo tiempo no cuenta para el tiempo de pantalla (se pueden seguir limitando). */
    val notCounted = setOf("com.anthropic.claude")
    /** Las que solo se conocen por su nombre: «Moto Unplugged» es la de desconexión de Motorola y se abre sola. */
    private val notCountedNames = setOf("Moto Unplugged")

    private fun skips(ctx: Context, pkg: String) = pkg in notCounted || Apps.label(ctx, pkg) in notCountedNames

    /** Quita de un día guardado el tiempo de las apps que no cuentan. */
    private fun stripped(ctx: Context, d: DayStats): DayStats {
        val out = d.apps.filter { skips(ctx, it.pkg) }
        if (out.isEmpty()) return d
        val apps = d.apps.filter { it !in out }
        return DayStats(d.dayStart, apps.sumOf { it.ms }, d.pickups, apps.sumOf { it.opens }, apps, d.hourly, d.firstPickupAt)
    }
    private var todayCache: DayStats? = null
    private var todayCacheAt = 0L

    fun startOf(date: LocalDate): Long = date.atStartOfDay(zone).toInstant().toEpochMilli()
    fun todayStart(): Long = startOf(LocalDate.now())

    fun hasPermission(ctx: Context): Boolean {
        val ops = ctx.getSystemService(AppOpsManager::class.java)
        val mode = if (Build.VERSION.SDK_INT >= 29)
            ops.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else @Suppress("DEPRECATION")
            ops.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Estadísticas de hoy (caché de unos segundos). */
    @Synchronized
    fun today(ctx: Context, maxAgeMs: Long = 10_000L): DayStats {
        val now = System.currentTimeMillis()
        val start = todayStart()
        val c = todayCache
        if (c != null && c.dayStart == start && now - todayCacheAt < maxAgeMs) return c
        val s = compute(ctx, LocalDate.now())
        todayCache = s; todayCacheAt = now
        return s
    }

    /** Estadísticas de cualquier día: hoy en vivo; días pasados desde el histórico o los eventos. */
    @Synchronized
    fun day(ctx: Context, date: LocalDate): DayStats {
        if (date == LocalDate.now()) return today(ctx)
        val start = startOf(date)
        pastCache[start]?.let { return it }
        val stored = Store.get(ctx).loadDay(date.toString(), start)?.let { stripped(ctx, it) }
        val live = if (hasPermission(ctx)) compute(ctx, date) else DayStats.empty(start)
        // Si el sistema ya borró los eventos, nos quedamos con lo guardado.
        // En los últimos días aún están todos, y manda lo que dicen ellos.
        val recent = !date.isBefore(LocalDate.now().minusDays(RECENT_DAYS))
        val best = if (stored != null && stored.totalMs >= live.totalMs && !(recent && live.totalMs > 0)) stored else live
        if (best.totalMs > 0 || stored != null) pastCache[start] = best
        return best
    }

    fun invalidate() { todayCache = null }

    fun compute(ctx: Context, date: LocalDate): DayStats {
        val dayStart = startOf(date)
        val dayEnd = startOf(date.plusDays(1))
        if (!hasPermission(ctx)) return DayStats.empty(dayStart)
        val usm = ctx.getSystemService(UsageStatsManager::class.java)
        val now = System.currentTimeMillis()
        val end = minOf(now, dayEnd)
        val ignore = Apps.ignored(ctx)

        val apps = HashMap<String, AppStat>()
        val hourly = LongArray(24)
        var cur: String? = null
        var curScreen: String? = null
        var curStart = 0L
        // Aperturas: volver antes de un minuto es seguir en la misma, igual que en la pantalla de aperturas.
        var openPkg: String? = null
        var openAt = 0L
        var openCounted = false
        val leftAt = HashMap<String, Long>()
        // Solo cuenta con la pantalla encendida y el móvil desbloqueado: el sistema abre apps a oscuras o sobre el bloqueo.
        var lit = true
        var locked = false
        var keyguard = 0
        var screenOn = 0
        var firstPickup: Long? = null

        fun addSpan(pkg: String, s0: Long, e0: Long) {
            val s = maxOf(s0, dayStart); val e = minOf(e0, end)
            if (e <= s) return
            apps.getOrPut(pkg) { AppStat(pkg) }.ms += e - s
            var t = s
            while (t < e) {
                val h = ((t - dayStart) / HOUR).toInt().coerceIn(0, 23)
                val hEnd = if (h == 23) e else minOf(e, dayStart + (h + 1) * HOUR)
                hourly[h] += hEnd - t
                if (hEnd <= t) break
                t = hEnd
            }
        }

        fun close(t: Long) {
            val c = cur ?: return
            if (lit && !locked) addSpan(c, curStart, t)
            cur = null
        }

        fun leave(t: Long) {
            openPkg?.let { leftAt[it] = t }
            openPkg = null
        }

        fun countOpen(pkg: String, t: Long) {
            if (openPkg == pkg) return
            leave(t)
            val l = leftAt[pkg]
            openCounted = t >= dayStart && (l == null || t - l > Blocker.LEAVE_GRACE)
            if (openCounted) apps.getOrPut(pkg) { AppStat(pkg) }.opens++
            openPkg = pkg; openAt = t
        }

        /** Sale la pantalla de aperturas o la de pausa: ese intento no cuenta; si al final entras, contará entonces. */
        fun stopped(t: Long) {
            val p = openPkg ?: return
            if (openCounted && t - openAt < GATE_DELAY) apps[p]?.let { it.opens-- }
            leftAt.remove(p)
            openPkg = null
        }

        /** Se enciende, se apaga, se bloquea o se desbloquea: lo que haya delante empieza o deja de contar. */
        fun visibility(t: Long, nowLit: Boolean, nowLocked: Boolean) {
            val was = lit && !locked
            val c = cur
            if (was && c != null) addSpan(c, curStart, t)
            lit = nowLit; locked = nowLocked
            if (was && !(lit && !locked)) leave(t)
            if (c != null) { curStart = t; if (!was && lit && !locked) countOpen(c, t) }
        }

        val events = usm.queryEvents(dayStart - LOOKBACK, end)
        val e = UsageEvents.Event()
        while (events.hasNextEvent()) {
            events.getNextEvent(e)
            val t = e.timeStamp
            val pkg = e.packageName ?: continue
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> { // == ACTIVITY_RESUMED
                    if (pkg in ignore || Apps.isHelper(pkg) || skips(ctx, pkg)) {
                        close(t)
                        if (pkg == ctx.packageName && e.className in OVERLAYS) stopped(t) else leave(t)
                    } else {
                        if (cur != pkg) { close(t); cur = pkg; curStart = t }
                        curScreen = e.className
                        if (lit && !locked) countOpen(pkg, t)
                    }
                }
                // Solo cuenta la pausa de la pantalla que se está viendo. ACTIVITY_STOPPED no sirve: al pasar de una
                // pantalla a otra de la misma app llega tarde, con la nueva ya abierta, y cortaba la cuenta.
                UsageEvents.Event.MOVE_TO_BACKGROUND -> if (pkg == cur && e.className == curScreen) close(t)
                23 /* ACTIVITY_STOPPED */ -> if ((!lit || locked) && pkg == cur && e.className == curScreen) cur = null
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, 26 /* DEVICE_SHUTDOWN */ -> { close(t); leave(t); lit = false }
                UsageEvents.Event.KEYGUARD_SHOWN -> visibility(t, lit, true)
                UsageEvents.Event.KEYGUARD_HIDDEN -> {
                    visibility(t, true, false)
                    if (t >= dayStart) { keyguard++; if (firstPickup == null) firstPickup = t }
                }
                UsageEvents.Event.SCREEN_INTERACTIVE -> {
                    visibility(t, true, locked)
                    if (t >= dayStart) screenOn++
                }
            }
        }
        if (cur != null) close(end)

        val list = apps.values.filter { it.ms >= 1000 || it.opens > 0 }.sortedByDescending { it.ms }
        return DayStats(
            dayStart = dayStart,
            totalMs = list.sumOf { it.ms },
            pickups = if (keyguard > 0) keyguard else screenOn,
            opens = list.sumOf { it.opens },
            apps = list,
            hourly = hourly,
            firstPickupAt = firstPickup,
        )
    }
}
