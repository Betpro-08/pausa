package com.pausa.app.work

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.fmtDur
import com.pausa.app.widget.PausaWidget
import java.time.LocalDate
import java.time.LocalTime
import java.util.concurrent.TimeUnit

/** Cada 15 min: cierra días, comprueba avisos, envía felicitaciones y actualiza el widget. */
class PeriodicWorker(ctx: Context, params: WorkerParameters) : CoroutineWorker(ctx, params) {
    override suspend fun doWork(): Result {
        val ctx = applicationContext
        try { runChecks(ctx) } catch (_: Exception) {}
        return Result.success()
    }

    companion object {
        fun schedule(ctx: Context) {
            val req = PeriodicWorkRequestBuilder<PeriodicWorker>(15, TimeUnit.MINUTES).build()
            WorkManager.getInstance(ctx).enqueueUniquePeriodicWork("pausa", ExistingPeriodicWorkPolicy.KEEP, req)
        }

        fun runChecks(ctx: Context) {
            val st = Store.get(ctx)
            if (!UsageRepo.hasPermission(ctx)) return
            Gamification.evaluate(ctx)
            Gamification.checkFocus(ctx)
            Gamification.updateChallenges(ctx)
            UsageRepo.invalidate()
            val s = UsageRepo.today(ctx)
            val date = LocalDate.now().toString()
            val goal = st.goalMs
            if (st.notifLimits && goal > 0) {
                if (s.totalMs >= goal && !st.flag("100_$date")) {
                    st.setFlag("100_$date"); st.setFlag("80_$date")
                    Notifier.show(ctx, 11, "Has llegado a tu objetivo de hoy",
                        "Llevas ${fmtDur(s.totalMs)} de pantalla. Buen momento para dejar el móvil un rato.", limits = true)
                } else if (s.totalMs >= goal * 8 / 10 && !st.flag("80_$date")) {
                    st.setFlag("80_$date")
                    Notifier.show(ctx, 10, "Vas por el 80 % de tu objetivo",
                        "Llevas ${fmtDur(s.totalMs)} de ${fmtDur(goal)}. Te quedan ${fmtDur(goal - s.totalMs)}.", limits = true)
                }
            }
            if (st.notifDaily && LocalTime.now().hour >= 21 && !st.flag("sum_$date")) {
                st.setFlag("sum_$date")
                val top = s.apps.firstOrNull()?.let { " La que más: ${com.pausa.app.data.Apps.label(ctx, it.pkg)} (${fmtDur(it.ms)})." } ?: ""
                val ok = if (s.totalMs <= goal) "Vas dentro de tu objetivo 🎉" else "Hoy te has pasado un poco, mañana más."
                Notifier.show(ctx, 12, "Tu día en Pausa",
                    "${fmtDur(s.totalMs)} de pantalla, ${s.pickups} desbloqueos y ${s.opens} aperturas.$top $ok")
            }
            Notifier.flush(ctx)
            PausaWidget.updateAll(ctx, s)
            PetNotification.update(ctx)
        }
    }
}
