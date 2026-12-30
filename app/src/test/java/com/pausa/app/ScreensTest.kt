package com.pausa.app

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.graphics.Bitmap
import android.os.Process
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.core.app.ApplicationProvider
import com.pausa.app.data.AppLimit
import com.pausa.app.data.Celebration
import com.pausa.app.data.Focus
import com.pausa.app.data.Schedule
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Blocker
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.ChestTier as ChestTierX
import com.pausa.app.ui.*
import org.junit.Assert.assertEquals
import androidx.compose.ui.test.performScrollToIndex
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowUsageStatsManager.EventBuilder
import java.io.File
import java.io.FileOutputStream
import java.time.LocalDate

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "w400dp-h860dp-xxhdpi")
class ScreensTest {
    @get:Rule val rule = createAndroidComposeRule<ComponentActivity>()
    private val ctx get() = ApplicationProvider.getApplicationContext<android.app.Application>()
    private val out = File(System.getProperty("user.dir"), "../screenshots").apply { mkdirs() }

    private val apps = mapOf(
        "com.instagram.android" to "Instagram", "com.google.android.youtube" to "YouTube",
        "com.whatsapp" to "WhatsApp", "com.zhiliaoapp.musically" to "TikTok",
        "com.spotify.music" to "Spotify", "com.android.chrome" to "Chrome",
    )

    /** Icono de prueba: en el móvil sale el de cada app. */
    private fun fakeIcon(label: String): android.graphics.drawable.Drawable {
        val b = Bitmap.createBitmap(144, 144, Bitmap.Config.ARGB_8888)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        android.graphics.Canvas(b).apply {
            drawColor(android.graphics.Color.HSVToColor(floatArrayOf((label.hashCode() and 0xFF) * 1.4f, 0.45f, 0.55f)))
            p.color = -1; p.textSize = 84f; p.textAlign = android.graphics.Paint.Align.CENTER; drawText(label.take(1), 72f, 102f, p)
        }
        return android.graphics.drawable.BitmapDrawable(ctx.resources, b)
    }

    @get:Rule val test = org.junit.rules.TestName()

    @Before fun setup() {
        val pm = shadowOf(ctx.packageManager)
        apps.forEach { (pkg, label) ->
            val ai = ApplicationInfo().apply { packageName = pkg; nonLocalizedLabel = label; name = label }
            shadowOf(ctx.packageManager).setApplicationIcon(pkg, fakeIcon(label))
            pm.installPackage(PackageInfo().apply { packageName = pkg; applicationInfo = ai })
        }
        shadowOf(ctx.getSystemService(AppOpsManager::class.java))
            .setMode(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName, AppOpsManager.MODE_ALLOWED)
        val usm = shadowOf(ctx.getSystemService(UsageStatsManager::class.java))
        val now = System.currentTimeMillis()
        val start = UsageRepo.todayStart()
        // Simula el día de hoy: sesiones repartidas desde el inicio del día hasta "ahora".
        val span = now - start
        val plan = listOf(
            "com.instagram.android" to 0.08, "com.whatsapp" to 0.03, "com.google.android.youtube" to 0.10,
            "com.instagram.android" to 0.05, "com.zhiliaoapp.musically" to 0.06, "com.whatsapp" to 0.02,
            "com.spotify.music" to 0.02, "com.android.chrome" to 0.03, "com.instagram.android" to 0.04,
        )
        var t = start + span / 20
        plan.forEach { (pkg, frac) ->
            val dur = (span * frac * (if (test.methodName == "app1") 0.2 else 1.0)).toLong() // app1: un día bueno
            usm.addEvent(EventBuilder.buildEvent().setPackage("android").setTimeStamp(t - 1000).setEventType(UsageEvents.Event.KEYGUARD_HIDDEN).build())
            usm.addEvent(EventBuilder.buildEvent().setPackage(pkg).setTimeStamp(t).setEventType(UsageEvents.Event.ACTIVITY_RESUMED).build())
            usm.addEvent(EventBuilder.buildEvent().setPackage(pkg).setTimeStamp(t + dur).setEventType(UsageEvents.Event.ACTIVITY_PAUSED).build())
            usm.addEvent(EventBuilder.buildEvent().setPackage("android").setTimeStamp(t + dur + 500).setEventType(UsageEvents.Event.SCREEN_NON_INTERACTIVE).build())
            t += dur + span / 25
        }
        val st = Store.get(ctx)
        st.resetAll()
        st.onboarded = true
        st.name = "Alex"
        st.goalMinutes = 180
        st.distracting = setOf("com.instagram.android", "com.zhiliaoapp.musically", "com.google.android.youtube")
        st.streak = 4; st.bestStreak = 9; st.points = 640
        st.lastEvaluated = LocalDate.now().minusDays(1).toString()
        st.achievements = mapOf("first_goal" to 1L, "streak_3" to 1L, "focus_1" to 1L, "first_limit" to 1L)
        st.setLimit(AppLimit("com.instagram.android", 45, 0))
        st.setLimit(AppLimit("com.zhiliaoapp.musically", 30, 15))
        st.saveSchedule(Schedule("1", "Noche sin pantallas", 23 * 60, 7 * 60, (1..7).toSet(), st.distracting, true, false))
        st.saveSchedule(Schedule("2", "Trabajo", 9 * 60, 14 * 60, setOf(1, 2, 3, 4, 5), st.distracting, false, true))
        Gamification.startChallenge(ctx, "goal7")
        // Histórico de días anteriores
        val totals = listOf(150, 205, 170, 120, 260, 140, 165)
        totals.forEachIndexed { i, m ->
            val d = LocalDate.now().minusDays((i + 1).toLong())
            val s = com.pausa.app.data.DayStats(UsageRepo.startOf(d), m * 60_000L, 40 + i * 6, 120 + i * 9,
                listOf(com.pausa.app.data.AppStat("com.instagram.android", m * 30_000L, 30),
                    com.pausa.app.data.AppStat("com.whatsapp", m * 20_000L, 50)),
                LongArray(24) { h -> if (h in 8..22) m * 60_000L / 15 else 0 }, null)
            st.saveDay(d.toString(), s, st.goalMs)
        }
        UsageRepo.invalidate()
    }

    private var current by androidx.compose.runtime.mutableStateOf<@Composable () -> Unit>({})
    private var started = false

    private fun shot(name: String, content: @Composable () -> Unit) = shot(name, null, content)

    private fun shot(name: String, before: (() -> Unit)?, content: @Composable () -> Unit) {
        rule.runOnUiThread { current = content }
        if (!started) {
            started = true
            rule.setContent { val tick = Ui.tick; androidx.compose.runtime.key(current, tick) { PausaTheme(Store.get(ctx).theme) { Surface(Modifier.fillMaxSize(), color = P.c.bg) { current() } } } }
        }
        rule.mainClock.autoAdvance = false
        repeat(5) { rule.mainClock.advanceTimeByFrame(); Thread.sleep(100) }
        repeat(45) { rule.mainClock.advanceTimeBy(100); Thread.sleep(40) }
        if (before != null) { before(); repeat(15) { rule.mainClock.advanceTimeBy(100); Thread.sleep(20) } }
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        v.draw(android.graphics.Canvas(bmp))
        rule.mainClock.autoAdvance = true
        FileOutputStream(File(out, "$name.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun usageComputation() {
        val s = UsageRepo.today(ctx, 0)
        println("TOTAL=${s.totalMs / 60000} min pickups=${s.pickups} opens=${s.opens} apps=${s.apps.map { it.pkg + ":" + it.ms / 60000 + "m/" + it.opens }}")
        assertEquals(9, s.pickups)
        assertEquals(9, s.opens)
        assertEquals(3, s.app("com.instagram.android")!!.opens)
        assertTrue(s.totalMs > 0)
        assertEquals(s.totalMs, s.hourly.sum())
    }

    @Test fun blockerRules() {
        val st = Store.get(ctx)
        val today = { UsageRepo.today(ctx, 0) }
        // Instagram tiene límite de 45 min; según el reloj del test puede o no haberse superado.
        val insta = today().app("com.instagram.android")!!.ms
        val r = Blocker.check(ctx, "com.instagram.android", today)
        if (insta >= 45 * 60_000L) assertNotNull(r)
        // Enfoque bloquea apps de la lista
        st.focus = Focus(System.currentTimeMillis(), System.currentTimeMillis() + 600_000, setOf("com.whatsapp"), false, false)
        assertEquals("focus", Blocker.check(ctx, "com.whatsapp", today)?.kind)
        st.focus = null
        // Horario nocturno que cruza medianoche
        val s = Schedule("x", "n", 23 * 60, 7 * 60, (1..7).toSet(), setOf("a"), true, false)
        assertTrue(Blocker.scheduleActive(s, java.time.LocalDateTime.of(2026, 1, 5, 23, 30)))
        assertTrue(Blocker.scheduleActive(s, java.time.LocalDateTime.of(2026, 1, 6, 6, 59)))
        assertTrue(!Blocker.scheduleActive(s, java.time.LocalDateTime.of(2026, 1, 6, 7, 0)))
    }

    @Test fun focusCompletionAwardsPoints() {
        val st = Store.get(ctx)
        val before = st.points
        val now = System.currentTimeMillis()
        st.focus = Focus(now - 25 * 60_000L, now - 1000, setOf("com.whatsapp"), false, false)
        assertTrue(Gamification.checkFocus(ctx))
        assertTrue(st.points >= before + 25)
        assertTrue(st.celebrations.any { it.title.contains("Sesión completada") })
    }

    @Test fun gateFlow() {
        val st = Store.get(ctx)
        val pkg = "com.whatsapp"
        st.setLimit(AppLimit(pkg, 0, 3, 5))
        var g = Blocker.gate(ctx, pkg)!!
        assertEquals(3, g.left); assertEquals(5, g.perOpen); assertTrue(!g.expired)
        // Abrir: se gasta una apertura y durante 5 min no vuelve a salir la pantalla
        st.grantOpen(pkg, System.currentTimeMillis() + Blocker.sessionLength(g.perOpen))
        assertEquals(null, Blocker.gate(ctx, pkg))
        // Se acaba el tiempo: vuelve la pantalla, marcada como "se acabó tu tiempo"
        st.setSessionUntil(pkg, System.currentTimeMillis() - 1000)
        g = Blocker.gate(ctx, pkg)!!
        assertEquals(2, g.left); assertTrue(g.expired)
        st.grantOpen(pkg, 1); st.grantOpen(pkg, 1)
        assertEquals(0, Blocker.gate(ctx, pkg)!!.left)
        // El límite de tiempo diario no interfiere si no está puesto
        assertEquals(null, Blocker.check(ctx, pkg) { UsageRepo.today(ctx, 0) })
    }

    @Test fun s11() = shot("11_aperturas") { GateContent("Instagram", "com.instagram.android", 3, 5, 5, false, {}, {}) }
    @Test fun s12() = shot("12_sin_aperturas") { GateContent("TikTok", "com.zhiliaoapp.musically", 0, 5, 5, false, {}, {}) }
    @Test fun s13() = shot("13_limite") { LimitDialog("com.instagram.android", null) {} }

    @Test fun petMoods() {
        assertEquals(com.pausa.app.logic.Mood.RADIANT, com.pausa.app.logic.Pet.mood(com.pausa.app.logic.Pet.health(0f, 0)))
        assertEquals(com.pausa.app.logic.Mood.SAD, com.pausa.app.logic.Pet.mood(com.pausa.app.logic.Pet.health(1f, 10)))
        assertEquals(com.pausa.app.logic.Mood.SICK, com.pausa.app.logic.Pet.mood(com.pausa.app.logic.Pet.health(1.3f, 10)))
        // La racha sube el ánimo
        assertTrue(com.pausa.app.logic.Pet.health(0.6f, 5) > com.pausa.app.logic.Pet.health(0.6f, 0))
        // Un logro da un sobre (no semillas)
        val st = Store.get(ctx)
        st.achievements = st.achievements - "streak_3"
        val before = st.coins
        st.chests = emptyList()
        Gamification.unlock(ctx, "streak_3")
        assertEquals(before, st.coins)
        assertEquals(listOf("plata"), st.chests)
    }

    @Test fun shopFlow() {
        val Shop = com.pausa.app.logic.Shop
        val st = Store.get(ctx)
        st.coins = 100
        val corona = Shop.item("corona")!!
        assertTrue(!Shop.buy(st, corona)) // no llega
        assertEquals(100, st.coins)
        val gafas = Shop.item("gafas")!!
        assertTrue(Shop.buy(st, gafas))
        assertEquals(20, st.coins)
        assertEquals("gafas", st.petFace)
        assertEquals("ninguno", st.petAcc) // la cabeza queda libre: se combina
        assertTrue(Shop.owns(st, "gafas"))
        assertTrue(Shop.owns(st, "menta")) // gratis
        // Equipar algo no comprado no hace nada
        Shop.equip(st, Shop.item("bg_circuito")!!)
        assertEquals("bg_noche", st.appBg)
        // Misiones diarias: 3 distintas y estables para el mismo día
        val d = Shop.dailyMissions(LocalDate.of(2026, 1, 5))
        assertEquals(3, d.map { it.id }.toSet().size)
        assertEquals(d, Shop.dailyMissions(LocalDate.of(2026, 1, 5)))
        // Cofres: nunca dan míticos y el objeto pasa a ser tuyo
        repeat(60) { i ->
            st.chests = st.chests + ChestTierX.ORO.id
            val r = Shop.openChest(st, ChestTierX.ORO, kotlin.random.Random(i))!!
            if (r.item != null) {
                assertTrue(r.item!!.rarity != com.pausa.app.logic.Rarity.MITICO)
                assertTrue(Shop.owns(st, r.item!!.id))
            }
        }
        assertTrue(st.chests.isEmpty())
        assertTrue(Shop.items.none { it.rarity == com.pausa.app.logic.Rarity.MITICO && Shop.owns(st, it.id) })
        assertTrue(Shop.dailyMissions(LocalDate.of(2026, 1, 5)).last().chest)
        // Migración a piezas: quien llevaba el mago con gafas conserva todo y gana el sombrero
        st.owned = st.owned + "mago"; st.petOutfit = "mago"; st.petAcc = "gafas"; st.petFace = "sin_cara"
        ctx.getSharedPreferences("pausa", 0).edit().remove("flag_slots_v2").commit()
        Shop.migrateSlots(st)
        assertEquals("gafas", st.petFace)
        assertEquals("sombrero_mago", st.petAcc)
        assertTrue(Shop.owns(st, "sombrero_mago"))
        // Todos los ids son únicos
        assertEquals(Shop.items.size, Shop.items.map { it.id }.toSet().size)
    }

    @Test fun s14() { Store.get(ctx).petAcc = "bufanda"; Store.get(ctx).petEyes = "oceano"; shot("14_mascota") { PetScreen() } }
    @Test fun s15() = shot("15_estados") {
        androidx.compose.foundation.layout.Column {
            com.pausa.app.logic.Mood.entries.forEach { m ->
                androidx.compose.foundation.layout.Row {
                    listOf("ninguno", "gorro", "gafas", "corona").forEach { a ->
                        PetView(m, com.pausa.app.logic.PetLook(com.pausa.app.logic.Shop.item("menta")!!.skin!!, com.pausa.app.logic.Shop.item("noche")!!.skin!!, a), androidx.compose.ui.unit.Dp(96f), animate = false)
                    }
                }
            }
        }
    }

    private fun Modifier.androidBg(c: Long) = this.background(androidx.compose.ui.graphics.Color(c))

    @Composable
    private fun NotifCard(themed: android.content.Context, rv: android.widget.RemoteViews) {
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxWidth()
                .clip(androidx.compose.foundation.shape.RoundedCornerShape(androidx.compose.ui.unit.Dp(24f)))
                .androidBg(0xFF26282D).padding(androidx.compose.ui.unit.Dp(16f))
        ) {
            androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                androidx.compose.foundation.Canvas(Modifier.size(androidx.compose.ui.unit.Dp(18f))) {
                    drawPausaLogo(center, size.minDimension / 2, androidx.compose.ui.graphics.SolidColor(androidx.compose.ui.graphics.Color(0xFF9BE7C4)))
                }
                androidx.compose.material3.Text("  Pausa", color = androidx.compose.ui.graphics.Color(0xFFB8BCC4),
                    fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
            }
            androidx.compose.ui.viewinterop.AndroidView(
                factory = { rv.apply(themed, android.widget.FrameLayout(themed)) },
                modifier = Modifier.fillMaxWidth().padding(top = androidx.compose.ui.unit.Dp(8f))
            )
        }
    }

    /** La app entera, con su barra de cristal. [index]: hasta qué elemento de la lista se baja. */
    private fun app(name: String, tab: Int, bg: String = "bg_noche", index: Int = 0) =
        shot(name, if (index == 0) ({
            for (i in 1..60) if (rule.onAllNodes(androidx.compose.ui.test.hasText("Leyendo tu uso", substring = true)).fetchSemanticsNodes().isNotEmpty()) { Thread.sleep(50); rule.mainClock.advanceTimeBy(50) }
        }) else ({
            // los datos llegan en segundo plano: se espera a que la lista tenga ese elemento
            for (i in 1..60) try {
                rule.onAllNodes(androidx.compose.ui.test.hasScrollToIndexAction())[0].performScrollToIndex(index); break
            } catch (e: IllegalArgumentException) { if (i == 60) throw e; Thread.sleep(50); rule.mainClock.advanceTimeBy(50) }
        })) {
            val back = rememberBackdrop().also { backdrop = it }
            androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
                AppBackground(com.pausa.app.logic.Shop.item(bg)!!.bg!!, Modifier.fillMaxSize().recordInto(back, back.back), dark = P.c.dark)
                androidx.compose.runtime.key(name) { MainScaffold(back, tab) }
            }
        }
    private var backdrop: Backdrop? = null

    /** El mismo dibujo que hace el móvil: capas por hardware, desenfoque y lente de verdad. */
    @Test @Config(sdk = [34]) fun appHardware() {
        app("app_bloqueos", 3)
        System.setProperty("robolectric.pixelCopyRenderMode", "hardware")
        val v = rule.activity.window.decorView
        val bmp = Bitmap.createBitmap(v.width, v.height, Bitmap.Config.ARGB_8888)
        var res = -1
        android.view.PixelCopy.request(rule.activity.window, bmp, { res = it }, android.os.Handler(android.os.Looper.getMainLooper()))
        shadowOf(android.os.Looper.getMainLooper()).idle()
        assertEquals(android.view.PixelCopy.SUCCESS, res)
        FileOutputStream(File(out, "app_hardware.png")).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun app1() = app("app_hoy", 0)
    @Test fun app1b() {
        val st = Store.get(ctx); val pkg = "com.zhiliaoapp.musically"; val now = System.currentTimeMillis()
        st.limits = st.limits.map { if (it.pkg == pkg) it.copy(perOpen = 5) else it }
        st.grantOpen(pkg, now + 180_000); st.setLeftAt(pkg, now)
        app("app_hoy_2", 0, index = 4)
    }
    @Test fun app2() { Store.get(ctx).coins = 420; app("app_mascota", 1) }
    @Test fun app3() = app("app_datos", 2)
    @Test fun app3b() = app("app_datos_2", 2, index = 6)
    @Test fun app4() = app("app_bloqueos", 3)
    @Test fun app4b() = app("app_bloqueos_2", 3, index = 4)
    @Test fun app5() = app("app_logros", 4)
    @Test fun app5b() = app("app_logros_2", 4, index = 9)
    @Test fun app6() { Store.get(ctx).theme = "light"; app("app_claro_hoy", 0) }
    @Test fun app6b() { Store.get(ctx).theme = "light"; app("app_claro_datos", 2) }
    @Test fun app6c() { Store.get(ctx).theme = "light"; app("app_claro_bloqueos", 3) }
    @Test fun app7() = app("app_fondo", 0, "bg_circuito")
    @Test fun app7b() { Store.get(ctx).theme = "light"; app("app_claro_mascota", 1) }

    /** Con la pantalla quieta, el cristal no puede hacer que se redibuje nada. */
    @Test fun glassRests() {
        app("app_bloqueos", 3)
        rule.mainClock.autoAdvance = false
        val n = backdrop!!.observe()
        repeat(20) { rule.mainClock.advanceTimeByFrame(); rule.runOnUiThread { rule.activity.window.decorView.let { v -> v.measure(android.view.View.MeasureSpec.makeMeasureSpec(v.width, android.view.View.MeasureSpec.EXACTLY), android.view.View.MeasureSpec.makeMeasureSpec(v.height, android.view.View.MeasureSpec.EXACTLY)) } }; Thread.sleep(10) }
        assertEquals(n, backdrop!!.observe())
    }

    private fun withBg(id: String, content: @Composable () -> Unit): @Composable () -> Unit = {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize()) {
            AppBackground(com.pausa.app.logic.Shop.item(id)!!.bg!!, Modifier.fillMaxSize())
            content()
        }
    }

    @Test fun s16() { Store.get(ctx).coins = 420; shot("16_tienda_cuerpo", withBg("bg_noche") { ShopSection(0, "galaxia") }) }
    @Test fun s17() { Store.get(ctx).coins = 120; shot("17_tienda_fondos", withBg("bg_circuito") { ShopSection(6, "bg_galaxia") }) }
    @Test fun s18() { Store.get(ctx).coins = 320; shot("18_tienda_accesorios", withBg("bg_noche") { ShopSection(2, "aureola") }) }
    @Test fun s19() = shot("19_hoy_circuito", withBg("bg_circuito") { HomeScreen({}, {}, {}) })
    @Test fun s20() = shot("20_fondos") {
        val ids = listOf("bg_aurora", "bg_hojas", "bg_nieve", "bg_lluvia", "bg_estrellas", "bg_burbujas", "bg_luciernagas", "bg_circuito_azul",
            "bg_confeti", "bg_olas", "bg_petalos", "bg_geometria", "bg_datos", "bg_corazones", "bg_g_crepusculo")
        androidx.compose.foundation.layout.Column {
            ids.chunked(3).forEach { row ->
                androidx.compose.foundation.layout.Row {
                    row.forEach { id ->
                        AppBackground(com.pausa.app.logic.Shop.item(id)!!.bg!!, Modifier.size(androidx.compose.ui.unit.Dp(133f), androidx.compose.ui.unit.Dp(170f)))
                    }
                }
            }
        }
    }
    @Test fun s21() = shot("21_cuerpos") {
        val sk = { id: String -> com.pausa.app.logic.Shop.item(id)!!.skin!! }
        androidx.compose.foundation.layout.Column {
            listOf(listOf("amanecer", "atardecer", "uva", "fuego_g"), listOf("arcoiris", "aurora", "galaxia", "holo"), listOf("lava", "sirena", "hielo", "algodon")).forEachIndexed { r, row ->
                androidx.compose.foundation.layout.Row {
                    row.forEachIndexed { i, b ->
                        val eyes = listOf("galaxia_o", "arcoiris_o", "fuego_o", "noche")[(i + r) % 4]
                        val acc = listOf("aureola", "antenas", "copa", "cuernitos", "pajarita", "estrella")[(i + r * 4) % 6]
                        PetView(com.pausa.app.logic.Mood.HAPPY, com.pausa.app.logic.PetLook(sk(b), sk(eyes), acc), androidx.compose.ui.unit.Dp(100f))
                    }
                }
            }
        }
    }
    @Test fun s23() = shot("23_ropa") {
        val sk = { id: String -> com.pausa.app.logic.Shop.item(id)!!.skin!! }
        val outfits = listOf("pijama", "chandal", "futbol", "basket", "medico", "chef", "bombero", "pirata", "astronauta", "mago", "heroe", "realeza", "dragon", "cosmico", "ninguna", "ninguna")
        val bodies = listOf("menta", "cielo", "rosa", "melocoton", "lavanda", "limon", "coral", "turquesa", "nube", "uva", "amanecer", "oro", "bosque_g", "nebulosa", "menta", "menta")
        androidx.compose.foundation.layout.Column {
            outfits.chunked(4).forEachIndexed { r, row ->
                androidx.compose.foundation.layout.Row {
                    row.forEachIndexed { i, o ->
                        val n = r * 4 + i
                        PetView(com.pausa.app.logic.Mood.HAPPY, com.pausa.app.logic.PetLook(sk(bodies[n]), sk("noche"), if (n == 15) "halo_fuego" else "ninguno", o), androidx.compose.ui.unit.Dp(100f))
                    }
                }
            }
        }
    }
    @Test fun s24() { Store.get(ctx).chests = listOf("madera", "oro", "oro", "diamante"); shot("24_cofres") { PetScreen(2) } }
    @Test fun s25() = shot("25_carta") {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.foundation.layout.Box(Modifier.size(androidx.compose.ui.unit.Dp(360f), androidx.compose.ui.unit.Dp(680f))) {
                PackReveal(ChestTierX.ORO, {}, preset = com.pausa.app.logic.ChestResult(ChestTierX.ORO, com.pausa.app.logic.Shop.item("mago"), com.pausa.app.logic.Rarity.LEGENDARIO, 0))
            }
        }
    }
    @Test fun s26() { Store.get(ctx).coins = 600; shot("26_tienda_ropa", withBg("bg_noche") { ShopSection(5, "astronauta") }) }
    @Test fun s27() = shot("27_sobre_cerrado") {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.foundation.layout.Box(Modifier.size(androidx.compose.ui.unit.Dp(360f), androidx.compose.ui.unit.Dp(680f))) {
                PackReveal(ChestTierX.DIAMANTE, {})
            }
        }
    }
    @Test fun s28() = shot("28_sobres") {
        androidx.compose.foundation.layout.Column {
            androidx.compose.foundation.layout.Row {
                ChestTierX.entries.forEach { t -> PackArt(t, androidx.compose.ui.unit.Dp(100f), Modifier.padding(androidx.compose.ui.unit.Dp(0f))) }
            }
            androidx.compose.foundation.layout.Row {
                listOf(0.3f, 0.6f, 0.9f).forEach { p -> PackArt(ChestTierX.ORO, androidx.compose.ui.unit.Dp(133f), tear = p) }
            }
        }
    }
    @Test fun s29() = shot("29_cartas") {
        val look = com.pausa.app.logic.Pet.look(ctx)
        androidx.compose.foundation.layout.Column {
            listOf(listOf("cielo", "futbol"), listOf("cuernitos", "heroe"), listOf("bg_circuito", "realeza")).forEach { row ->
                androidx.compose.foundation.layout.Row {
                    row.forEach { id -> ItemCard(com.pausa.app.logic.Shop.item(id)!!, look, androidx.compose.ui.unit.Dp(190f), Modifier.padding(androidx.compose.ui.unit.Dp(5f))) }
                }
            }
        }
    }
    @Test fun s30() = shot("30_rasgando") {
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize(), contentAlignment = androidx.compose.ui.Alignment.Center) {
            androidx.compose.foundation.layout.Box(Modifier.size(androidx.compose.ui.unit.Dp(360f), androidx.compose.ui.unit.Dp(680f))) {
                PackReveal(ChestTierX.PLATA, {}, previewTear = 0.55f)
            }
        }
    }
    @Test fun s31() = shot("31_notificacion") {
        val states = listOf(
            com.pausa.app.logic.PetState(88, com.pausa.app.logic.Mood.RADIANT, 0.1f, 25 * 60_000L, 180 * 60_000L),
            com.pausa.app.logic.PetState(62, com.pausa.app.logic.Mood.HAPPY, 0.4f, 72 * 60_000L, 180 * 60_000L),
            com.pausa.app.logic.PetState(24, com.pausa.app.logic.Mood.SAD, 0.95f, 171 * 60_000L, 180 * 60_000L),
        )
        val dark = android.view.ContextThemeWrapper(ctx.createConfigurationContext(android.content.res.Configuration(ctx.resources.configuration).apply {
            uiMode = (uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK.inv()) or android.content.res.Configuration.UI_MODE_NIGHT_YES
        }), android.R.style.Theme_DeviceDefault_DayNight)
        androidx.compose.foundation.layout.Column(
            Modifier.fillMaxSize().androidBg(0xFF0E0F12).padding(androidx.compose.ui.unit.Dp(12f)),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(androidx.compose.ui.unit.Dp(10f))
        ) {
            androidx.compose.material3.Text("12:30   mié, 12 dic", color = androidx.compose.ui.graphics.Color.White,
                fontSize = androidx.compose.ui.unit.TextUnit(22f, androidx.compose.ui.unit.TextUnitType.Sp),
                modifier = Modifier.padding(androidx.compose.ui.unit.Dp(8f)))
            states.forEachIndexed { i, st ->
                val (small, big) = com.pausa.app.work.PetNotification.views(ctx, st)
                NotifCard(dark, if (i == 0) big else small)
            }
            NotifCard(dark, com.pausa.app.work.PetNotification.views(ctx, states[2]).second)
        }
    }

    // ---------- Colores y piezas combinables ----------
    @androidx.compose.runtime.Composable
    private fun PetGrid(cells: List<Pair<String, com.pausa.app.logic.PetLook>>, cols: Int, size: Float, title: String) {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().androidBg(0xFF0D0E11).padding(androidx.compose.ui.unit.Dp(10f))) {
            androidx.compose.material3.Text(title, color = androidx.compose.ui.graphics.Color.White, fontSize = androidx.compose.ui.unit.TextUnit(19f, androidx.compose.ui.unit.TextUnitType.Sp),
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold, modifier = Modifier.padding(androidx.compose.ui.unit.Dp(8f)))
            cells.chunked(cols).forEach { row ->
                androidx.compose.foundation.layout.Row {
                    row.forEach { (name, look) ->
                        androidx.compose.foundation.layout.Column(Modifier.weight(1f), horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
                            PetView(com.pausa.app.logic.Mood.HAPPY, look, androidx.compose.ui.unit.Dp(size), animate = false)
                            androidx.compose.material3.Text(name, color = androidx.compose.ui.graphics.Color(0xFFB8BEC8), maxLines = 2, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                lineHeight = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp),
                                fontSize = androidx.compose.ui.unit.TextUnit(11f, androidx.compose.ui.unit.TextUnitType.Sp))
                        }
                    }
                    repeat(cols - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                }
            }
        }
    }
    private fun sk(id: String) = com.pausa.app.logic.Shop.item(id)!!.skin!!
    private fun nm(id: String) = com.pausa.app.logic.Shop.item(id)!!.name
    private fun lk(body: String = "menta", eyes: String = "noche", acc: String = "ninguno", outfit: String = "ninguna", face: String = "sin_cara", neck: String = "sin_cuello") =
        com.pausa.app.logic.PetLook(sk(body), sk(eyes), acc, outfit, face, neck)

    @Test fun s32() = shot("32_colores_nuevos") {
        val ids = listOf("matcha", "terracota", "salvia", "chicle", "mostaza", "petroleo", "berenjena", "electrico", "pomelo", "tornasol", "abismo_g", "melon",
            "dalmata", "vaca", "lunares", "tigre", "cebra", "sandia", "caramelo", "arlequin", "camuflaje", "marmol", "jirafa", "cromo", "purpurina", "neon", "noche_estrellada")
        PetGrid(ids.map { nm(it) to lk(body = it) }, 5, 66f, "Cuerpos nuevos")
    }
    @Test fun s33() = shot("33_ojos_nuevos") {
        val ids = listOf("esmeralda", "cobre", "lila_o", "hetero", "hetero2", "gato_o", "corazon_o", "estrella_o")
        androidx.compose.foundation.layout.Box(Modifier.fillMaxSize().androidBg(0xFF0D0E11)) {
            PetGrid(ids.map { nm(it) to lk(body = "nube", eyes = it).copy() }.map { (n, l) -> n to l }, 2, 175f, "Ojos nuevos (de cerca)")
        }
    }
    @Test fun s34() = shot("34_piezas_nuevas") {
        val cells = listOf(
            "Gorra" to lk(acc = "gorra"), "Boina" to lk(body = "nube", acc = "boina"),
            "Pecas" to lk(body = "melocoton", face = "pecas"), "Gafas de sol" to lk(body = "cielo", face = "gafas_sol"),
            "Gafas amor" to lk(body = "nube", face = "gafas_corazon"), "Monóculo" to lk(body = "lavanda", face = "monoculo"),
            "Visor neón" to lk(body = "grafito", face = "visor"), "Parche" to lk(face = "parche"),
            "Bandana" to lk(body = "arena", neck = "bandana"), "Corbata" to lk(body = "nube", neck = "corbata"),
            "Cascabel" to lk(body = "limon", neck = "cascabel"), "Collar de perlas" to lk(body = "lila", neck = "collar_perlas"),
            "Collar de flores" to lk(body = "turquesa", neck = "collar_flores"), "Medalla de oro" to lk(body = "cielo", neck = "medalla"),
            "Casco espacial" to lk(body = "rosa", acc = "casco_espacial"))
        PetGrid(cells, 3, 104f, "Cabeza, cara y cuello nuevos")
    }
    @Test fun s35() = shot("35_combinaciones") {
        val cells = listOf(
            "Chef + gorra + gafas de sol" to lk(body = "terracota", outfit = "chef", acc = "gorra", face = "gafas_sol"),
            "Pirata + sombrero de mago" to lk(body = "dalmata", outfit = "pirata", acc = "sombrero_mago", face = "parche"),
            "Astronauta + corona" to lk(body = "noche_estrellada", eyes = "estrella_o", outfit = "astronauta", acc = "corona"),
            "Héroe + boina + monóculo" to lk(body = "tigre", outfit = "heroe", acc = "boina", face = "monoculo", neck = "collar_perlas"),
            "Pijama + antifaz" to lk(body = "lunares", eyes = "corazon_o", outfit = "pijama", acc = "gorro_dormir", face = "antifaz"),
            "Futbolista + medalla" to lk(body = "cromo", outfit = "futbol", acc = "cinta", neck = "medalla"),
            "Mago + visor neón" to lk(body = "neon", outfit = "mago", face = "visor", acc = "antenas"),
            "Realeza + gorra" to lk(body = "purpurina", eyes = "hetero", outfit = "realeza", acc = "gorra", face = "gafas_corazon"),
            "Dragón + cascabel" to lk(body = "jirafa", eyes = "gato_o", outfit = "dragon", acc = "capucha_dragon", neck = "cascabel"),
            "Médico + casco + bandana" to lk(body = "marmol", outfit = "medico", acc = "casco_bombero", neck = "bandana"),
            "Chándal + collar de flores" to lk(body = "sandia", outfit = "chandal", acc = "flor", neck = "collar_flores", face = "pecas"),
            "Baloncesto + corbata" to lk(body = "arlequin", outfit = "basket", acc = "aureola", neck = "corbata", face = "gafas"))
        PetGrid(cells, 3, 112f, "Combinaciones")
    }
    @Test fun s36() { Store.get(ctx).coins = 420; Store.get(ctx).petAcc = "gorra"; Store.get(ctx).owned = setOf("gorra"); shot("36_tienda_cara", withBg("bg_noche") { ShopSection(3, "gafas_sol") }) }

    @androidx.compose.runtime.Composable
    private fun PetAt(look: com.pausa.app.logic.PetLook, mood: com.pausa.app.logic.Mood, t: Float, sizeDp: Float, label: String, modifier: Modifier = Modifier) {
        androidx.compose.foundation.layout.Column(modifier, horizontalAlignment = androidx.compose.ui.Alignment.CenterHorizontally) {
            androidx.compose.foundation.Canvas(Modifier.size(androidx.compose.ui.unit.Dp(sizeDp))) {
                drawIntoCanvas { com.pausa.app.ui.PetPainter.draw(it.nativeCanvas, size.width, size.height, mood, look, 0.5f, false, t) }
            }
            androidx.compose.material3.Text(label, color = androidx.compose.ui.graphics.Color(0xFFB8BEC8), maxLines = 1,
                fontSize = androidx.compose.ui.unit.TextUnit(10f, androidx.compose.ui.unit.TextUnitType.Sp))
        }
    }
    @Test fun s37() = shot("37_orejas") {
        val heads = com.pausa.app.logic.Shop.items.filter { it.kind == "acc" && it.id != "ninguno" }.map { it.id }
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().androidBg(0xFF0D0E11).padding(androidx.compose.ui.unit.Dp(6f))) {
            // La órbita en 6 momentos: el planeta pasa por detrás de orejas y cabeza
            heads.size
            androidx.compose.material3.Text("Órbita: el planeta da la vuelta", color = androidx.compose.ui.graphics.Color.White, fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp),
                modifier = Modifier.padding(androidx.compose.ui.unit.Dp(8f)))
            for (r in 0 until 2) androidx.compose.foundation.layout.Row {
                for (k in 0 until 3) { val n = r * 3 + k
                    PetAt(lk(body = "rosa", acc = "orbita"), com.pausa.app.logic.Mood.HAPPY, n / 12f + 0.02f, 125f, if (kotlin.math.sin((n / 12f + 0.02f) * 2 * Math.PI * 2) >= 0) "por delante" else "por detrás", Modifier.weight(1f)) }
            }
            androidx.compose.material3.Text("Aureola y halo de fuego", color = androidx.compose.ui.graphics.Color.White, fontSize = androidx.compose.ui.unit.TextUnit(17f, androidx.compose.ui.unit.TextUnitType.Sp),
                modifier = Modifier.padding(androidx.compose.ui.unit.Dp(8f)))
            androidx.compose.foundation.layout.Row {
                PetAt(lk(body = "cielo", acc = "aureola"), com.pausa.app.logic.Mood.HAPPY, 0.3f, 125f, "Aureola", Modifier.weight(1f))
                PetAt(lk(body = "cielo", acc = "halo_fuego"), com.pausa.app.logic.Mood.HAPPY, 0.3f, 125f, "Halo de fuego", Modifier.weight(1f))
                PetAt(lk(body = "cielo", acc = "orbita"), com.pausa.app.logic.Mood.SAD, 0.3f, 125f, "Órbita (triste)", Modifier.weight(1f))
            }
        }
    }

    @Test fun s38() = shot("38_animados") {
        androidx.compose.foundation.layout.Column(Modifier.fillMaxSize().androidBg(0xFF0D0E11).padding(androidx.compose.ui.unit.Dp(6f))) {
            androidx.compose.material3.Text("Brillo arreglado (ya no se sale)", color = androidx.compose.ui.graphics.Color.White,
                fontSize = androidx.compose.ui.unit.TextUnit(16f, androidx.compose.ui.unit.TextUnitType.Sp), modifier = Modifier.padding(androidx.compose.ui.unit.Dp(6f)))
            androidx.compose.foundation.layout.Row {
                for (b in listOf("noche_estrellada", "galaxia", "uva", "grafito")) PetAt(lk(body = b), com.pausa.app.logic.Mood.HAPPY, 0f, 90f, nm(b), Modifier.weight(1f))
            }
            val rows = listOf(
                "Cromo" to lk(body = "cromo"), "Chistera" to lk(body = "nube", acc = "copa"), "Aureola" to lk(body = "cielo", acc = "aureola"),
                "Corona" to lk(body = "lavanda", acc = "corona"), "Corona real" to lk(body = "rosa", acc = "corona_real"),
                "Capucha de dragón" to lk(body = "limamenta", acc = "capucha_dragon"), "Medalla de oro" to lk(body = "cielo", neck = "medalla"))
            rows.forEach { (name, look) ->
                androidx.compose.foundation.layout.Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                    androidx.compose.material3.Text(name, color = androidx.compose.ui.graphics.Color(0xFFB8BEC8), modifier = Modifier.weight(1.1f),
                        fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
                    for (ph in listOf(0.03f, 0.08f, 0.13f, 0.2f)) PetAt(look, com.pausa.app.logic.Mood.HAPPY, ph, 72f, "", Modifier.weight(1f))
                }
            }
        }
    }

    @Test fun s39() {
        val st = Store.get(ctx)
        st.petBody = "cielo"; st.petAcc = "gorra"; st.owned = setOf("cielo", "gorra")
        shot("39_widget") {
            val day = com.pausa.app.data.UsageRepo.today(ctx)
            val stats = com.pausa.app.data.DayStats(day.dayStart, 84 * 60_000L, 31, 40, emptyList(), LongArray(24), null)
            val pet = com.pausa.app.logic.PetState(72, com.pausa.app.logic.Mood.HAPPY, 0.47f, stats.totalMs, st.goalMs)
            val W = com.pausa.app.widget.PausaWidget
            @androidx.compose.runtime.Composable
            fun Cell(label: String, kind: com.pausa.app.widget.PausaWidget.Kind, w: Float, h: Float) {
                androidx.compose.foundation.layout.Column(Modifier.padding(androidx.compose.ui.unit.Dp(10f))) {
                    androidx.compose.material3.Text(label, color = androidx.compose.ui.graphics.Color.White,
                        fontSize = androidx.compose.ui.unit.TextUnit(13f, androidx.compose.ui.unit.TextUnitType.Sp))
                    androidx.compose.foundation.layout.Box(Modifier.size(androidx.compose.ui.unit.Dp(w), androidx.compose.ui.unit.Dp(h))) {
                        androidx.compose.ui.viewinterop.AndroidView({ c -> W.views(c, kind, stats, pet).apply(c, android.widget.FrameLayout(c)) }, Modifier.fillMaxSize())
                    }
                }
            }
            androidx.compose.foundation.layout.Column(Modifier.fillMaxSize()
                .background(androidx.compose.ui.graphics.Brush.verticalGradient(listOf(androidx.compose.ui.graphics.Color(0xFF3B4C7A), androidx.compose.ui.graphics.Color(0xFF7A5C8F), androidx.compose.ui.graphics.Color(0xFFD9947A))))
                .padding(androidx.compose.ui.unit.Dp(8f))) {
                Cell("2x1 · al ponerlo", com.pausa.app.widget.PausaWidget.Kind.SMALL, 160f, 64f)
                Cell("4x1 · más ancho", com.pausa.app.widget.PausaWidget.Kind.WIDE, 330f, 80f)
                androidx.compose.foundation.layout.Row {
                    Cell("2x2 · más alto", com.pausa.app.widget.PausaWidget.Kind.TALL, 160f, 170f)
                }
                Cell("4x2 · grande", com.pausa.app.widget.PausaWidget.Kind.BIG, 330f, 160f)
            }
        }
    }

    private val gateReasons = listOf("Hoy ya has abierto Instagram 7 veces. ¿Seguro que esta vez es diferente?",
        "Llevas 48 min en Instagram hoy. Con ese tiempo podrías haber leído unas 24 páginas.")
    @Test fun s40() = shot("40_espera") {
        GateContent("Instagram", "com.instagram.android", 3, 5, 5, false, {}, {}, wait = 10, startLeft = 6,
            reasons = listOf("Llevas 48 min en Instagram hoy. Con ese tiempo podrías haber leído unas 24 páginas."), look = lk(body = "cielo", acc = "gorra"),
            mood = com.pausa.app.logic.Mood.HAPPY)
    }
    @Test fun s41() = shot("41_espera_fin") {
        GateContent("Instagram", "com.instagram.android", 3, 5, 5, false, {}, {}, wait = 10, startLeft = 0,
            reasons = listOf("Loomy está al 62 % de salud. Cada minuto en Instagram le baja un poco."), look = lk(body = "cielo", acc = "gorra"),
            mood = com.pausa.app.logic.Mood.CALM)
    }

    @Test fun s22() { Store.get(ctx).coins = 80; shot("22_misiones") { PetScreen() } }

    @Test fun s1() = shot("1_hoy") { HomeScreen({}, {}, {}) }
    @Test fun s2() = shot("2_estadisticas") { StatsScreen {} }
    @Test fun s3() = shot("3_bloqueos") { BlocksScreen() }
    @Test fun s4() = shot("4_logros") { AchievementsScreen() }
    @Test fun s5() = shot("5_app") { AppDetailScreen("com.instagram.android") {} }
    @Test fun s6() = shot("6_ajustes") { SettingsScreen {} }
    @Test fun s7() { Store.get(ctx).onboarded = false; shot("7_bienvenida") { Onboarding {} } }
    @Test fun s8() {
        val now = System.currentTimeMillis()
        Store.get(ctx).focus = Focus(now - 10 * 60_000L, now + 15 * 60_000L, Store.get(ctx).distracting, false, false)
        shot("8_enfoque") { BlocksScreen() }
    }
    /** 1.8.0: horarios de estudio elegidos en dinamic island. */
    @Test fun s42() {
        val st = Store.get(ctx)
        val now = System.currentTimeMillis()
        val zone = java.time.ZoneId.systemDefault()
        val tomorrow = java.time.LocalDate.now().plusDays(1).atStartOfDay(zone)
        st.studies = emptyList()
        st.addStudy(now - 35 * 60_000L, now + 85 * 60_000L)
        st.addStudy(tomorrow.plusHours(16).toInstant().toEpochMilli(), tomorrow.plusHours(18).toInstant().toEpochMilli())
        st.addStudy(tomorrow.plusHours(19).toInstant().toEpochMilli(), tomorrow.plusHours(20).plusMinutes(30).toInstant().toEpochMilli())
        shot("42_estudio") { BlocksScreen() }
    }

    /** 1.8.1: al editar las aperturas máximas, el cambio vale desde mañana. */
    @Test fun s43() {
        val st = Store.get(ctx)
        st.limits = listOf(AppLimit("com.instagram.android", 0, 5, 5))
        st.setLimit(AppLimit("com.instagram.android", 0, 10, 5))
        st.studies = emptyList(); shot("43_limite_manana") { BlocksScreen() }
    }

    @Test fun opensChangeAppliesTomorrow() {
        val st = Store.get(ctx)
        val pkg = "com.instagram.android"
        val today = java.time.LocalDate.now().toString()
        // un límite nuevo se aplica al momento
        st.limits = emptyList()
        st.setLimit(AppLimit(pkg, 30, 5, 5))
        org.junit.Assert.assertEquals(5, st.limitFor(pkg)!!.opens)
        org.junit.Assert.assertNull(st.limitFor(pkg)!!.nextOpens)
        // subir las aperturas: hoy sigue con 5, mañana 10; el tiempo total cambia ya
        st.setLimit(AppLimit(pkg, 60, 10, 5))
        st.limitFor(pkg)!!.let {
            org.junit.Assert.assertEquals(5, it.opens); org.junit.Assert.assertEquals(10, it.nextOpens)
            org.junit.Assert.assertEquals(60, it.minutes)
            org.junit.Assert.assertEquals(java.time.LocalDate.now().plusDays(1).toString(), it.nextFrom)
        }
        // volver al valor de hoy cancela el cambio pendiente
        st.setLimit(AppLimit(pkg, 60, 5, 5))
        org.junit.Assert.assertNull(st.limitFor(pkg)!!.nextOpens)
        // quitar el límite: hoy sigue con sus aperturas
        st.removeLimit(pkg)
        st.limitFor(pkg)!!.let { org.junit.Assert.assertEquals(5, it.opens); org.junit.Assert.assertEquals(0, it.nextOpens) }
        // al llegar el día siguiente se aplica (aquí simulado poniendo la fecha de hoy)
        st.limits = listOf(st.limitFor(pkg)!!.copy(nextFrom = today))
        org.junit.Assert.assertNull(st.limitFor(pkg))
        st.limits = listOf(AppLimit(pkg, 0, 5, 5, nextOpens = 2, nextFrom = today))
        st.limitFor(pkg)!!.let { org.junit.Assert.assertEquals(2, it.opens); org.junit.Assert.assertNull(it.nextOpens) }
        st.limits = emptyList()
    }

    @Test fun studyCountsAsFocus() {
        val st = Store.get(ctx)
        st.studies = emptyList(); st.focusLog = emptyList()
        val now = System.currentTimeMillis()
        val s = st.addStudy(now - 60 * 60_000L, now + 30 * 60_000L)!!
        // bloquea en estricto las apps que distraen, como una sesión de enfoque
        val r = com.pausa.app.logic.Blocker.check(ctx, "com.instagram.android") { com.pausa.app.data.DayStats.empty(0) }
        org.junit.Assert.assertEquals("focus", r?.kind)
        org.junit.Assert.assertTrue(r!!.strict)
        org.junit.Assert.assertNull(com.pausa.app.logic.Blocker.check(ctx, "com.android.chrome") { com.pausa.app.data.DayStats.empty(0) })
        // al acabar cuenta como sesión de enfoque y se borra
        org.junit.Assert.assertFalse(com.pausa.app.logic.Gamification.checkStudies(ctx, now))
        org.junit.Assert.assertTrue(com.pausa.app.logic.Gamification.checkStudies(ctx, s.endAt + 1))
        org.junit.Assert.assertTrue(st.studies.isEmpty())
        org.junit.Assert.assertEquals(90, st.focusLog.last().second)
        org.junit.Assert.assertTrue("focus_1" in st.achievements)
        // un horario que ya ha pasado no se guarda
        org.junit.Assert.assertNull(st.addStudy(now - 120 * 60_000L, now - 60 * 60_000L))
    }

    /** Imágenes de Loomy para las capturas de dinamic island. */
    @Test fun loomyForIsland() {
        // solo si el proyecto de dinamic island está al lado (para sus capturas)
        val island = java.io.File(System.getProperty("user.dir"), "../../betpro-08/dinamic-island")
        if (!island.isDirectory) return
        val out = java.io.File(island, "app/src/test/resources/pausa").apply { mkdirs() }
        for ((name, mood, look) in listOf(
            Triple("loomy_happy", com.pausa.app.logic.Mood.HAPPY, lk(body = "cielo", acc = "gorra")),
            Triple("loomy_sad", com.pausa.app.logic.Mood.SAD, lk(body = "cielo", acc = "gorra")),
            Triple("loomy_calm", com.pausa.app.logic.Mood.CALM, lk(body = "cielo", acc = "gorra")),
        )) {
            val b = com.pausa.app.ui.PetPainter.bitmap(192, mood, look)
            java.io.File(out, "$name.png").outputStream().use { b.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    @Test fun s9() = shot("9_felicitacion") { CelebrationDialog(Celebration("🎉", "¡Objetivo cumplido!", "Ayer usaste el móvil 2 h 10 min, 50 min menos que tu objetivo. +50 puntos. Racha de 5 días 🔥")) {} }
    @Test fun s10() { Store.get(ctx).theme = "light"; shot("10_hoy_claro") { HomeScreen({}, {}, {}) } }
}
