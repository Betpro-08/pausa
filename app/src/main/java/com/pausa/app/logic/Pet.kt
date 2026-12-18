package com.pausa.app.logic

import android.content.Context
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo

/** Ánimo de la mascota, de peor a mejor. */
enum class Mood(val label: String, val verb: String, val phrase: String) {
    SICK("Se encuentra mal", "se encuentra mal", "Demasiada pantalla hoy. Necesita un descanso."),
    SAD("Triste", "está triste", "Te estás acercando a tu límite de hoy."),
    CALM("En calma", "está en calma", "Todo bien, pero ojo con el tiempo."),
    HAPPY("Feliz", "está feliz", "¡Vais muy bien hoy!"),
    RADIANT("Radiante", "brilla de alegría", "Le encanta que estés presente."),
}

data class PetLook(val body: Skin, val eyes: Skin, val acc: String, val outfit: String = "ninguna", val face: String = "sin_cara", val neck: String = "sin_cuello") {
    /** Si algo de lo que lleva se mueve solo. */
    val moving: Boolean get() = body.animated || eyes.animated || acc in Shop.animatedAcc || face in Shop.animatedAcc || neck in Shop.animatedAcc || outfit in Shop.animatedOutfits
}

data class PetState(val health: Int, val mood: Mood, val ratio: Float, val usedMs: Long, val goalMs: Long)

/** Lógica de la mascota: salud, ánimo, aspecto y premios de las misiones. */
object Pet {
    /**
     * Salud 0–100. Baja según te acercas a tu objetivo de hoy (0 al llegar al 125 %)
     * y sube con la racha de días cumplidos (hasta +21), solo si aún no te has pasado.
     */
    fun health(ratio: Float, streak: Int): Int {
        val base = 100f * (1f - ratio / 1.25f)
        val bonus = if (ratio < 1f) minOf(streak, 7) * 3f else 0f
        return (base + bonus).toInt().coerceIn(0, 100)
    }

    fun mood(health: Int): Mood = when {
        health >= 75 -> Mood.RADIANT
        health >= 55 -> Mood.HAPPY
        health >= 35 -> Mood.CALM
        health >= 15 -> Mood.SAD
        else -> Mood.SICK
    }

    fun current(ctx: Context, maxAgeMs: Long = 10_000L): PetState {
        val st = Store.get(ctx)
        val used = UsageRepo.today(ctx, maxAgeMs).totalMs
        val goal = st.goalMs.coerceAtLeast(1L)
        val ratio = used.toFloat() / goal
        val h = health(ratio, st.streak)
        return PetState(h, mood(h), ratio, used, goal)
    }

    fun islandText(ctx: Context, s: PetState): Pair<String, String> {
        val name = Store.get(ctx).petName
        val sub = when {
            s.ratio >= 1f -> "Te has pasado ${fmtDur(s.usedMs - s.goalMs)} de tu objetivo"
            s.usedMs < 60_000L -> s.mood.phrase
            else -> "Llevas ${fmtDur(s.usedMs)} de ${fmtDur(s.goalMs)} hoy"
        }
        return "$name ${s.mood.verb}" to sub
    }

    // ---------- Aspecto ----------

    fun look(ctx: Context): PetLook {
        val st = Store.get(ctx)
        fun pick(kind: String, def: String): ShopItem {
            val it = Shop.item(Shop.equippedId(st, kind))
            return if (it != null && it.kind == kind && Shop.owns(st, it.id)) it else Shop.item(def)!!
        }
        return PetLook(pick("body", "menta").skin!!, pick("eyes", "noche").skin!!, pick("acc", "ninguno").id, pick("outfit", "ninguna").id,
            pick("face", "sin_cara").id, pick("neck", "sin_cuello").id)
    }

    /** Progreso 0–1 de una misión (las que se pueden medir por partes). */
    fun progress(ctx: Context, achievementId: String): Float {
        val st = Store.get(ctx)
        if (achievementId in st.achievements) return 1f
        return when (achievementId) {
            "streak_3" -> st.bestStreak / 3f
            "streak_7" -> st.bestStreak / 7f
            "streak_14" -> st.bestStreak / 14f
            "streak_30" -> st.bestStreak / 30f
            "focus_10" -> st.focusLog.size / 10f
            "focus_600" -> st.focusLog.sumOf { it.second } / 600f
            "level_5" -> Gamification.level(st.points).n / 5f
            else -> 0f
        }.coerceIn(0f, 1f)
    }
}
