package com.pausa.app.logic

import android.content.Context
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import java.time.LocalDate

/** Mensajes con los que la mascota intenta convencerte de no abrir una app. */
object Persuade {
    private val generic = listOf(
        "¿Qué ibas a buscar? Si no lo sabes, seguramente no lo necesitas.",
        "Respira hondo tres veces antes de decidir.",
        "Las ganas de abrirla se pasan en un par de minutos si no les haces caso.",
        "Piensa en algo que quieras hacer hoy que no sea mirar el móvil.",
        "Un vaso de agua, estirarte o mirar por la ventana: cualquier cosa vale más que otro rato de scroll.",
        "Dentro de una hora, ¿te alegrarás de haber entrado?",
        "Lo que haya ahí dentro seguirá estando luego.",
    )

    private fun veces(n: Int) = if (n == 1) "vez" else "veces"

    /** Primero los mensajes con tus datos de hoy y después consejos generales, en orden aleatorio. */
    fun reasons(ctx: Context, pkg: String, label: String, seed: Long = System.nanoTime()): List<String> {
        val st = Store.get(ctx)
        val rnd = java.util.Random(seed)
        val personal = mutableListOf<String>()
        try {
            val s = UsageRepo.today(ctx)
            val app = s.app(pkg)
            val opened = st.grantedToday(pkg)   // el intento de ahora no cuenta
            if (opened > 0) personal += "Hoy ya has abierto $label $opened ${veces(opened)}."
            if (app != null && app.ms >= 4 * 60_000L) {
                val pages = app.ms / 120_000L
                personal += "Llevas ${fmtDur(app.ms)} en $label hoy. Con ese tiempo podrías haber leído unas $pages páginas."
            }
            val goal = st.goalMs
            if (goal > 0 && s.totalMs >= 60_000L) {
                val pct = (s.totalMs * 100 / goal).toInt()
                personal += if (pct >= 100) "Ya te has pasado de tu objetivo de hoy: llevas ${fmtDur(s.totalMs)} de móvil."
                else "Hoy llevas ${fmtDur(s.totalMs)} de móvil, el $pct % de tu objetivo."
            }
            val pet = Pet.current(ctx)
            personal += "${st.petName} está al ${pet.health} % de salud. Cada minuto en $label le baja un poco."
        } catch (_: Exception) {}
        if (st.streak > 0) personal += "Llevas ${st.streak} ${if (st.streak == 1) "día" else "días"} seguidos cumpliendo tu objetivo. No lo rompas por un rato de $label."
        val gateMission = Shop.dailyMissions(LocalDate.now()).firstOrNull { it.id == "d_gate" }
        if (gateMission != null && !Shop.claimed(st, gateMission) && !st.flag("gate_back_${LocalDate.now()}"))
            personal += "Si vuelves al inicio ahora, completas la misión de hoy y ganas ${gateMission.coins} semillas."
        return personal.shuffled(rnd) + generic.shuffled(rnd)
    }
}
