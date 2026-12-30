package com.pausa.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Process
import androidx.test.core.app.ApplicationProvider
import com.pausa.app.data.UsageRepo
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder
import java.time.LocalDate

/** Uso que cruza la medianoche. Se mira «ayer» y «anteayer» para que el resultado no dependa de la hora de la prueba. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class MidnightTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val before = LocalDate.now().minusDays(2)
    private val after = LocalDate.now().minusDays(1)
    private val midnight = UsageRepo.startOf(after)
    private val min = 60_000L

    @Before fun permission() {
        shadowOf(ctx.getSystemService(AppOpsManager::class.java)).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName, AppOpsManager.MODE_ALLOWED)
        UsageRepo.invalidate()
    }

    /** [at] en minutos respecto a la medianoche (negativo = antes); [ms] milisegundos de más. */
    private fun ev(at: Long, type: Int, pkg: String = "com.app", cls: String? = "Main", ms: Long = 0) {
        val b = EventBuilder.buildEvent().setPackage(pkg).setTimeStamp(midnight + at * min + ms).setEventType(type)
        if (cls != null) b.setClass(cls)
        shadowOf(ctx.getSystemService(UsageStatsManager::class.java)).addEvent(b.build())
    }

    private fun minutes(d: LocalDate) = UsageRepo.compute(ctx, d).totalMs / min

    /** El fallo: pasas a otra pantalla de la app, Android para la anterior después, y se dejaba de contar. */
    @Test fun secondScreenKeepsCountingAcrossMidnight() {
        ev(-20, Event.ACTIVITY_RESUMED, cls = "Main")
        ev(-15, Event.ACTIVITY_PAUSED, cls = "Main")
        ev(-15, Event.ACTIVITY_RESUMED, cls = "Video", ms = 50)
        ev(-15, Event.ACTIVITY_STOPPED, cls = "Main", ms = 600)
        ev(25, Event.ACTIVITY_PAUSED, cls = "Video")
        assertEquals("después de las 00:00", 25L, minutes(after))
        assertEquals("antes de las 00:00", 19L, minutes(before))      // 20 min menos los 50 ms del cambio
    }

    /** Igual cuando las dos pantallas son del mismo tipo (de un chat o un vídeo a otro). */
    @Test fun sameKindOfScreen() {
        ev(-15, Event.ACTIVITY_RESUMED); ev(-10, Event.ACTIVITY_PAUSED)
        ev(-10, Event.ACTIVITY_RESUMED, ms = 50); ev(-10, Event.ACTIVITY_STOPPED, ms = 600)
        ev(25, Event.ACTIVITY_PAUSED)
        assertEquals(25L, minutes(after))
    }

    /** Una película empezada más de tres horas antes, sin ningún evento en medio. */
    @Test fun longSessionStartedEarlyInTheEvening() {
        ev(-240, Event.ACTIVITY_RESUMED)
        ev(30, Event.ACTIVITY_PAUSED)
        assertEquals(30L, minutes(after))
        assertEquals(240L, minutes(before))
    }

    /** Y no se cuenta de más: ni con la pantalla apagada ni en el escritorio ni si ya habías salido. */
    @Test fun stopsWhenYouLeave() {
        ev(-30, Event.ACTIVITY_RESUMED); ev(-10, Event.SCREEN_NON_INTERACTIVE, "android", null)
        ev(-10, Event.ACTIVITY_PAUSED, ms = 200); ev(-10, Event.ACTIVITY_STOPPED, ms = 400)
        assertEquals(0L, minutes(after)); assertEquals(20L, minutes(before))
        ev(5, Event.SCREEN_INTERACTIVE, "android", null); ev(5, Event.ACTIVITY_RESUMED); ev(8, Event.ACTIVITY_PAUSED); ev(8, Event.ACTIVITY_STOPPED, ms = 500)
        ev(8, Event.ACTIVITY_RESUMED, "com.otra", "X"); ev(10, Event.SCREEN_NON_INTERACTIVE, "android", null)
        assertEquals(5L, minutes(after))
        assertEquals(1, UsageRepo.compute(ctx, after).app("com.app")!!.opens)
    }

    /** La captura del 30/12: una app del sistema se abre sola con el móvil bloqueado y a oscuras. */
    @Test fun appOpenedInTheDarkDoesNotCount() {
        ev(38, Event.SCREEN_NON_INTERACTIVE, "android", null); ev(38, Event.KEYGUARD_SHOWN, "android", null)
        ev(40, Event.ACTIVITY_RESUMED, "com.motorola.x", "Dream")
        ev(399, Event.ACTIVITY_STOPPED, "com.motorola.x", "Dream")
        ev(648, Event.SCREEN_INTERACTIVE, "android", null)
        ev(648, Event.ACTIVITY_RESUMED, ms = 100); ev(648, Event.KEYGUARD_HIDDEN, "android", null, 300)
        ev(658, Event.ACTIVITY_PAUSED, ms = 300)
        val d = UsageRepo.compute(ctx, after)
        assertEquals(null, d.app("com.motorola.x"))
        assertEquals("lo que abres al desbloquear sí", 10L, d.totalMs / min)
        assertEquals(1, d.app("com.app")!!.opens)
    }

    /** Con la pantalla encendida pero bloqueada (reloj de noche, protector) tampoco. */
    @Test fun appOverLockScreenDoesNotCount() {
        ev(30, Event.KEYGUARD_SHOWN, "android", null); ev(30, Event.SCREEN_INTERACTIVE, "android", null, 100)
        ev(40, Event.ACTIVITY_RESUMED, "com.motorola.x", "Dream"); ev(399, Event.ACTIVITY_PAUSED, "com.motorola.x", "Dream")
        assertEquals(0L, minutes(after))
    }

    /** Un día guardado con la noche de más se corrige y devuelve la racha y los puntos, una sola vez. */
    @Test fun wrongNightGivesStreakBack() {
        val st = com.pausa.app.data.Store.get(ctx); st.resetAll(); st.goalMinutes = 180
        fun day(m: Long) = com.pausa.app.data.DayStats(0L, m * min, 5, 5, listOf(com.pausa.app.data.AppStat("com.app", m * min, 5)), LongArray(24), null)
        for (i in 2..4) st.saveDay(LocalDate.now().minusDays(i.toLong()).toString(), day(100), st.goalMs)
        st.saveDay(after.toString(), day(400), st.goalMs)
        st.lastEvaluated = after.toString(); st.streak = 0; st.bestStreak = 3
        val pts = st.points
        ev(600, Event.ACTIVITY_RESUMED); ev(640, Event.ACTIVITY_PAUSED)
        com.pausa.app.logic.Gamification.evaluate(ctx)
        assertEquals(4, st.streak); assertEquals(4, st.bestStreak)
        assertEquals(40 * min, UsageRepo.day(ctx, after).totalMs)
        val once = st.points
        org.junit.Assert.assertTrue(once > pts)
        com.pausa.app.logic.Gamification.evaluate(ctx)
        assertEquals(once, st.points); assertEquals(4, st.streak)
    }
}
