package com.pausa.app.logic

import android.content.Context
import com.pausa.app.data.ActiveChallenge
import com.pausa.app.data.Celebration
import com.pausa.app.data.DayStats
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import java.time.LocalDate
import java.time.ZoneId

data class Achievement(val id: String, val emoji: String, val title: String, val desc: String)

data class ChallengeDef(
    val id: String,
    val emoji: String,
    val title: String,
    val desc: String,
    val days: Int,
    val reward: Int,
    /** null = reto basado en sesiones de enfoque. */
    val daily: ((DayStats, Store) -> Boolean)?,
    val focusTarget: Int = 0,
)

data class ChallengeProgress(val def: ChallengeDef, val active: ActiveChallenge, val done: Int, val target: Int, val daysLeft: Int)

data class Level(val n: Int, val name: String, val from: Int, val to: Int)

/** Puntos, niveles, rachas, logros, retos y felicitaciones. */
object Gamification {
    const val PTS_GOAL = 50
    const val PTS_PICKUPS = 20
    const val PTS_ACHIEVEMENT = 30
    const val SNOOZE_COST = 10

    private val levelNames = listOf(
        "Semilla", "Brote", "Raíz", "Tallo", "Hoja", "Flor", "Árbol", "Arboleda", "Bosque", "Montaña", "Cielo",
    )

    fun level(points: Int): Level {
        var n = 1; var from = 0; var step = 200
        while (points >= from + step) { from += step; n++; step += 100 }
        return Level(n, levelNames[minOf(n - 1, levelNames.lastIndex)], from, from + step)
    }

    val achievements = listOf(
        Achievement("first_goal", "🌱", "Primer día presente", "Cumple tu objetivo diario por primera vez"),
        Achievement("streak_3", "🔥", "Racha de 3", "Cumple tu objetivo 3 días seguidos"),
        Achievement("streak_7", "⚡", "Una semana entera", "Racha de 7 días"),
        Achievement("streak_14", "🌙", "Dos semanas", "Racha de 14 días"),
        Achievement("streak_30", "🏔️", "Un mes presente", "Racha de 30 días"),
        Achievement("under_1h", "🕊️", "Ligero", "Un día con menos de 1 h de pantalla"),
        Achievement("pickups_30", "🤲", "Manos libres", "Un día con menos de 30 desbloqueos"),
        Achievement("night", "😴", "Noche libre", "Nada de móvil entre las 00:00 y las 06:00"),
        Achievement("morning", "☀️", "Mañana tranquila", "Menos de 5 min de móvil antes de las 9:00"),
        Achievement("focus_1", "🎯", "Primer enfoque", "Completa una sesión de enfoque"),
        Achievement("focus_10", "🧘", "Mente clara", "Completa 10 sesiones de enfoque"),
        Achievement("focus_600", "⏳", "10 horas de enfoque", "Suma 10 h en sesiones de enfoque"),
        Achievement("first_limit", "🛡️", "Primer límite", "Pon un límite a una app"),
        Achievement("gate_1", "🚪", "Apertura consciente", "Abre una app desde la pantalla de aperturas"),
        Achievement("challenge_1", "🏅", "Reto superado", "Completa tu primer reto"),
        Achievement("level_5", "🌳", "Nivel 5", "Alcanza el nivel 5"),
    )

    val challengeDefs = listOf(
        ChallengeDef("goal7", "🔥", "7 días de objetivo", "Cumple tu objetivo diario 7 días seguidos", 7, 300,
            { d, s -> d.totalMs <= s.goalMs }),
        ChallengeDef("under3", "⏱️", "Semana bajo 3 h", "Menos de 3 h de pantalla cada día durante 7 días", 7, 250,
            { d, _ -> d.totalMs < 3 * 3_600_000L }),
        ChallengeDef("under2", "🍃", "5 días bajo 2 h", "Menos de 2 h de pantalla 5 días seguidos", 5, 300,
            { d, _ -> d.totalMs < 2 * 3_600_000L }),
        ChallengeDef("pickups50", "🤲", "Menos desbloqueos", "Menos de 50 desbloqueos al día durante 5 días", 5, 200,
            { d, _ -> d.pickups < 50 }),
        ChallengeDef("nights3", "😴", "3 noches libres", "Sin móvil de 00:00 a 06:00 durante 3 noches", 3, 150,
            { d, _ -> d.hourly.take(6).sum() < 60_000L }),
        ChallengeDef("focus5", "🎯", "5 enfoques en 7 días", "Completa 5 sesiones de enfoque en una semana", 7, 250,
            null, focusTarget = 5),
    )

    fun def(id: String) = challengeDefs.firstOrNull { it.id == id }

    // ---------- Evaluación diaria ----------

    /** Cierra los días pasados aún no evaluados: rachas, puntos, logros, retos, felicitaciones. */
    @Synchronized
    fun evaluate(ctx: Context) {
        val st = Store.get(ctx)
        val today = LocalDate.now()
        val last = st.lastEvaluated?.let { LocalDate.parse(it) }
        if (last == null) {
            // Primera vez: guardamos el histórico de los últimos días sin dar premios.
            if (UsageRepo.hasPermission(ctx)) {
                for (i in 7 downTo 1) {
                    val d = today.minusDays(i.toLong())
                    st.saveDay(d.toString(), UsageRepo.compute(ctx, d), st.goalMs)
                }
                st.lastEvaluated = today.minusDays(1).toString()
            }
            return
        }
        if (!UsageRepo.hasPermission(ctx)) return
        repairNights(ctx, st, last)
        var d = maxOf(last.plusDays(1), today.minusDays(10))
        while (d.isBefore(today)) {
            closeDay(ctx, st, d)
            st.lastEvaluated = d.toString()
            d = d.plusDays(1)
        }
        updateChallenges(ctx)
    }

    /**
     * 1.9.1 contaba de más si una app se abría sola con el móvil bloqueado. Una sola vez: corrige los últimos días
     * guardados y, si alguno sí cumplía el objetivo, devuelve sus puntos y la racha.
     */
    private fun repairNights(ctx: Context, st: Store, last: LocalDate) {
        if (st.flag("nights_fixed")) return
        st.setFlag("nights_fixed")
        fun met(d: LocalDate) = st.loadDay(d.toString(), 0L)?.let { it.totalMs <= (st.dayGoal(d.toString()) ?: st.goalMs) }
        var back = 0
        for (i in 0 until UsageRepo.RECENT_DAYS) {
            val d = last.minusDays(i)
            if (d.isBefore(LocalDate.now().minusDays(UsageRepo.RECENT_DAYS))) break
            val old = st.loadDay(d.toString(), 0L) ?: continue
            val live = UsageRepo.compute(ctx, d)
            if (live.totalMs == 0L || live.totalMs >= old.totalMs) continue
            val before = met(d)
            st.saveDay(d.toString(), live, st.dayGoal(d.toString()) ?: st.goalMs)
            if (before == false && met(d) == true) back++
        }
        if (back == 0) return
        addPoints(ctx, PTS_GOAL * back)
        val run = generateSequence(last) { it.minusDays(1) }.take(60).takeWhile { met(it) == true }.count()
        st.streak = maxOf(st.streak, run)
        st.bestStreak = maxOf(st.bestStreak, st.streak)
    }

    private fun closeDay(ctx: Context, st: Store, date: LocalDate) {
        val s = UsageRepo.compute(ctx, date)
        st.saveDay(date.toString(), s, st.goalMs)
        val met = s.totalMs <= st.goalMs
        if (met) {
            st.streak = st.streak + 1
            st.bestStreak = maxOf(st.bestStreak, st.streak)
            addPoints(ctx, PTS_GOAL)
            val saved = st.goalMs - s.totalMs
            val when_ = if (date == LocalDate.now().minusDays(1)) "Ayer" else dayName(date.dayOfWeek)
            st.celebrate(Celebration("🎉", "¡Objetivo cumplido!",
                "$when_ usaste el móvil ${fmtDur(s.totalMs)}, ${fmtDur(saved)} menos que tu objetivo. +$PTS_GOAL puntos." +
                    if (st.streak > 1) " Racha de ${st.streak} días." else ""))
            unlock(ctx, "first_goal")
            if (st.streak >= 3) unlock(ctx, "streak_3")
            if (st.streak >= 7) unlock(ctx, "streak_7")
            if (st.streak >= 14) unlock(ctx, "streak_14")
            if (st.streak >= 30) unlock(ctx, "streak_30")
        } else {
            if (st.streak >= 3) {
                st.celebrate(Celebration("🌱", "Nuevo comienzo",
                    "Tu racha de ${st.streak} días ha terminado, pero tu mejor marca sigue siendo ${st.bestStreak}. Hoy es un buen día para empezar otra."), notify = false)
            }
            st.streak = 0
        }
        if (s.pickups in 1 until st.pickupGoal) addPoints(ctx, PTS_PICKUPS)
        if (s.totalMs in 1 until 3_600_000L) unlock(ctx, "under_1h")
        if (s.pickups in 1 until 30) unlock(ctx, "pickups_30")
        if (s.totalMs > 0 && s.hourly.take(6).sum() < 60_000L) unlock(ctx, "night")
        if (s.totalMs > 0 && s.hourly.take(9).sum() < 5 * 60_000L) unlock(ctx, "morning")
    }

    fun unlock(ctx: Context, id: String) {
        val st = Store.get(ctx)
        if (id in st.achievements) return
        val a = achievements.firstOrNull { it.id == id } ?: return
        st.achievements = st.achievements + (id to System.currentTimeMillis())
        val pack = Shop.packFor(id)
        st.chests = st.chests + pack.id
        st.celebrate(Celebration(a.emoji, "Logro desbloqueado: ${a.title}", "${a.desc}. +$PTS_ACHIEVEMENT puntos y un ${pack.label.lowercase()}."))
        addPoints(ctx, PTS_ACHIEVEMENT)
    }

    fun addPoints(ctx: Context, pts: Int) {
        val st = Store.get(ctx)
        val before = level(st.points)
        st.points = st.points + pts
        val after = level(st.points)
        if (after.n > before.n) {
            st.chests = st.chests + Shop.PACK_LEVEL.id
            st.celebrate(Celebration("✨", "¡Subes al nivel ${after.n}!", "Ahora eres ${after.name}. Te llevas un ${Shop.PACK_LEVEL.label.lowercase()}."))
            if (after.n >= 5) unlock(ctx, "level_5")
        }
    }

    // ---------- Enfoque ----------

    /** Marca como completada la sesión de enfoque si ya terminó. */
    fun checkFocus(ctx: Context): Boolean {
        val studied = checkStudies(ctx)
        return checkSession(ctx) || studied
    }

    /**
     * Los intervalos de estudio cuentan igual que una sesión de enfoque (puntos, misiones, logros).
     * Al acabar se registran y se borran.
     */
    fun checkStudies(ctx: Context, now: Long = System.currentTimeMillis()): Boolean {
        val st = Store.get(ctx)
        val ended = st.studies.filter { it.endAt <= now }
        if (ended.isEmpty()) return false
        st.studies = st.studies.filter { it.endAt > now }
        for (s in ended) {
            val minutes = ((s.endAt - s.startAt + 30_000L) / 60_000L).toInt()
            if (minutes <= 0) continue
            st.focusLog = st.focusLog + (s.startAt to minutes)
            addPoints(ctx, minutes)
            st.celebrate(Celebration("📚", "¡Estudio completado!",
                "Has estudiado $minutes min sin distracciones. +$minutes puntos."))
        }
        val log = st.focusLog
        if (log.isNotEmpty()) unlock(ctx, "focus_1")
        if (log.size >= 10) unlock(ctx, "focus_10")
        if (log.sumOf { it.second } >= 600) unlock(ctx, "focus_600")
        updateChallenges(ctx)
        return true
    }

    private fun checkSession(ctx: Context): Boolean {
        val st = Store.get(ctx)
        val f = st.focus ?: return false
        if (f.completed || System.currentTimeMillis() < f.endAt) return false
        val minutes = ((f.endAt - f.startAt + 30_000L) / 60_000L).toInt()
        st.focus = f.copy(completed = true)
        st.focusLog = st.focusLog + (f.startAt to minutes)
        addPoints(ctx, minutes)
        st.celebrate(Celebration("🎯", "¡Sesión completada!",
            "Has estado $minutes min sin distracciones. +$minutes puntos."))
        val log = st.focusLog
        unlock(ctx, "focus_1")
        if (log.size >= 10) unlock(ctx, "focus_10")
        if (log.sumOf { it.second } >= 600) unlock(ctx, "focus_600")
        updateChallenges(ctx)
        return true
    }

    // ---------- Retos ----------

    fun startChallenge(ctx: Context, id: String) {
        val st = Store.get(ctx)
        st.challenges = st.challenges.filter { it.id != id } + ActiveChallenge(id, LocalDate.now().toString(), "running")
    }

    fun abandonChallenge(ctx: Context, id: String) {
        val st = Store.get(ctx)
        st.challenges = st.challenges.filter { it.id != id }
    }

    fun progress(ctx: Context, c: ActiveChallenge): ChallengeProgress? {
        val def = def(c.id) ?: return null
        val st = Store.get(ctx)
        val start = LocalDate.parse(c.startDate)
        val today = LocalDate.now()
        val endExcl = start.plusDays(def.days.toLong())
        val daysLeft = maxOf(0, java.time.temporal.ChronoUnit.DAYS.between(today, endExcl).toInt())
        return if (def.daily == null) {
            val zone = ZoneId.systemDefault()
            val from = start.atStartOfDay(zone).toInstant().toEpochMilli()
            val to = endExcl.atStartOfDay(zone).toInstant().toEpochMilli()
            val n = st.focusLog.count { it.first in from until to }
            ChallengeProgress(def, c, minOf(n, def.focusTarget), def.focusTarget, daysLeft)
        } else {
            var ok = 0
            var d = start
            while (d.isBefore(today) && d.isBefore(endExcl)) {
                val s = UsageRepo.day(ctx, d)
                if (def.daily.invoke(s, st)) ok++
                d = d.plusDays(1)
            }
            ChallengeProgress(def, c, ok, def.days, daysLeft)
        }
    }

    fun updateChallenges(ctx: Context) {
        val st = Store.get(ctx)
        val today = LocalDate.now()
        var changed = false
        val list = st.challenges.map { c ->
            if (c.status != "running") return@map c
            val p = progress(ctx, c) ?: return@map c
            val def = p.def
            val start = LocalDate.parse(c.startDate)
            val elapsedClosed = java.time.temporal.ChronoUnit.DAYS.between(start, today).toInt().coerceAtMost(def.days)
            when {
                p.done >= p.target -> {
                    changed = true
                    addPoints(ctx, def.reward)
                    st.chests = st.chests + Shop.PACK_CHALLENGE.id
                    st.celebrate(Celebration("🏆", "¡Reto superado!", "${def.title}: lo has conseguido. +${def.reward} puntos y un ${Shop.PACK_CHALLENGE.label.lowercase()}."))
                    unlock(ctx, "challenge_1")
                    c.copy(status = "done")
                }
                def.daily != null && elapsedClosed > p.done -> {
                    changed = true
                    st.celebrate(Celebration("💪", "Reto no superado", "${def.title}: esta vez no ha salido. Puedes volver a intentarlo cuando quieras."), notify = false)
                    c.copy(status = "failed")
                }
                def.daily == null && p.daysLeft == 0 -> {
                    changed = true
                    c.copy(status = "failed")
                }
                else -> c
            }
        }
        if (changed) st.challenges = list
    }
}
