package com.pausa.app

import android.app.AppOpsManager
import android.app.Application
import android.app.KeyguardManager
import android.app.usage.UsageEvents.Event
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.os.PowerManager
import android.os.Process
import android.view.accessibility.AccessibilityEvent
import androidx.test.core.app.ApplicationProvider
import com.pausa.app.data.AppLimit
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Blocker
import com.pausa.app.service.BlockerService
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowLooper
import org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder
import java.time.LocalDate

/** 1.9.3: qué es una apertura, en las estadísticas y en la pantalla que las limita. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class OpensTest {
    private val ctx: Application = ApplicationProvider.getApplicationContext()
    private val st get() = Store.get(ctx)
    private val ig = "com.instagram.android"
    private val home = "com.launcher"
    private val day = LocalDate.now().minusDays(1)

    @Before fun setup() {
        shadowOf(ctx.getSystemService(AppOpsManager::class.java)).setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName, AppOpsManager.MODE_ALLOWED)
        st.resetAll(); UsageRepo.invalidate()
        st.limits = listOf(AppLimit(ig, 0, 7, 5))
    }

    // ---------- estadísticas ----------
    private fun go(sec: Long, pkg: String, cls: String = "Main") = ev(sec, Event.ACTIVITY_RESUMED, pkg, cls)
    private fun ev(sec: Long, type: Int, pkg: String = "android", cls: String? = null) {
        val b = EventBuilder.buildEvent().setPackage(pkg).setTimeStamp(UsageRepo.startOf(day) + 36_000_000L + sec * 1000).setEventType(type)
        if (cls != null) b.setClass(cls)
        shadowOf(ctx.getSystemService(UsageStatsManager::class.java)).addEvent(b.build())
    }
    private fun opens(p: String = ig) = UsageRepo.compute(ctx, day).app(p)?.opens ?: 0

    @Test fun enteringThroughGateCountsOnce() {
        go(0, ig); go(1, "com.pausa.app", "com.pausa.app.ui.GateActivity"); go(12, ig)
        assertEquals(1, opens())
        go(312, "com.pausa.app", "com.pausa.app.ui.GateActivity"); go(325, ig)   // se acaba el tiempo y gasta otra
        assertEquals(2, opens())
    }

    @Test fun givingUpDoesNotCount() {
        go(0, ig); go(1, "com.pausa.app", "com.pausa.app.ui.GateActivity"); go(5, home)
        go(8, ig); go(9, "com.pausa.app", "com.pausa.app.ui.GateActivity"); go(14, home)
        assertEquals(0, opens())
    }

    @Test fun shortDetoursAreTheSameOpening() {
        go(0, ig); go(30, "com.google.android.permissioncontroller"); go(35, ig)
        go(60, "com.whatsapp"); go(100, ig)
        ev(120, Event.SCREEN_NON_INTERACTIVE); ev(150, Event.SCREEN_INTERACTIVE); go(151, ig)
        assertEquals(1, opens()); assertEquals(1, opens("com.whatsapp"))
        assertEquals(0, opens("com.google.android.permissioncontroller"))
        go(200, home); go(300, ig)
        assertEquals("más de un minuto fuera es otra", 2, opens())
    }

    // ---------- límite ----------
    @Test fun comingBackKeepsTheMinutes() {
        val now = System.currentTimeMillis()
        assertTrue(Blocker.open(ctx, ig))
        val until = st.sessionUntil(ig)
        Blocker.left(ctx, ig, now - 40_000)
        Blocker.back(ctx, ig, now)
        assertEquals("la apertura conserva sus 5 min", until, st.sessionUntil(ig)); assertEquals(0L, st.leftAt(ig))
        assertNull(Blocker.gate(ctx, ig))
        st.setLeftAt(ig, now - 61_000)
        val g = Blocker.gate(ctx, ig)
        assertNotNull("más de un minuto fuera: se acabó", g)
        assertFalse("no se te acabó el tiempo, saliste tú", g!!.expired)
        assertEquals(6, g.left)
    }

    @Test fun doubleTapSpendsOne() {
        assertTrue(Blocker.open(ctx, ig)); assertTrue(Blocker.open(ctx, ig))
        assertEquals(1, st.grantedToday(ig))
        repeat(6) { st.setSessionUntil(ig, 1); assertTrue(Blocker.open(ctx, ig)) }
        st.setSessionUntil(ig, 1)
        assertFalse("ya no quedan", Blocker.open(ctx, ig)); assertEquals(7, st.grantedToday(ig))
    }

    // ---------- servicio ----------
    private fun service() = Robolectric.buildService(BlockerService::class.java).create().get().also {
        BlockerService::class.java.getDeclaredMethod("onServiceConnected").apply { isAccessible = true }.invoke(it)
        settle()
    }
    private fun settle() { repeat(6) { Thread.sleep(40); ShadowLooper.idleMainLooper() } }
    private fun BlockerService.see(pkg: String, cls: String = "$pkg.Main") {
        @Suppress("DEPRECATION")
        onAccessibilityEvent(AccessibilityEvent.obtain(AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED).apply { packageName = pkg; className = cls })
        settle()
    }
    private fun shown(): String? { var r: String? = null; while (true) { r = (shadowOf(ctx).nextStartedActivity ?: break).component?.shortClassName }; return r }

    @Test fun gateComesBackAtOnceAfterGivingUp() {
        val s = service()
        s.see(ig); assertEquals(".ui.GateActivity", shown())
        s.see("com.pausa.app"); s.see(home); s.see(ig)
        assertEquals(".ui.GateActivity", shown())
        s.onDestroy()
    }

    @Test fun floatingWindowsAreNotApps() {
        val s = service()
        Blocker.open(ctx, ig)
        s.see(ig)
        s.see("com.otra", "android.widget.FrameLayout"); s.see("com.google.android.permissioncontroller")
        assertEquals("sigues en Instagram", 0L, st.leftAt(ig))
        s.see(home); assertTrue(st.leftAt(ig) > 0)
        s.see(ig); assertEquals(0L, st.leftAt(ig)); assertNull(shown())
        // un aviso flotante de una app limitada no hace saltar su pantalla
        st.setSessionUntil(ig, 1); s.see(home); shown()
        s.see(ig, "android.widget.Toast\$TN"); assertNull(shown())
        s.onDestroy()
    }

    @Test fun nothingPopsUpWithScreenOff() {
        val s = service()
        Blocker.open(ctx, ig); s.see(ig); shown()
        val pm = shadowOf(ctx.getSystemService(PowerManager::class.java))
        pm.setIsInteractive(false); ctx.sendBroadcast(Intent(Intent.ACTION_SCREEN_OFF)); settle()
        assertTrue("apagar es salir", st.leftAt(ig) > 0)
        st.setSessionUntil(ig, 1)
        ShadowLooper.idleMainLooper(6, java.util.concurrent.TimeUnit.SECONDS); settle()
        assertNull(shown())
        pm.setIsInteractive(true); shadowOf(ctx.getSystemService(KeyguardManager::class.java)).setKeyguardLocked(false)
        ctx.sendBroadcast(Intent(Intent.ACTION_USER_PRESENT)); settle()
        assertEquals(".ui.GateActivity", shown())
        s.onDestroy()
    }
}
