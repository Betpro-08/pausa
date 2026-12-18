package com.pausa.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.WbSunny
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.Shop
import androidx.compose.ui.graphics.Color
import com.pausa.app.service.BlockerService
import com.pausa.app.work.Notifier
import com.pausa.app.work.PeriodicWorker
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/** Contador global para refrescar la interfaz tras cualquier cambio. */
object Ui {
    var tick by mutableIntStateOf(0)
    fun bump() { tick++ }
    /** Fondo que se está probando en la tienda (null = el equipado). */
    var previewBg by mutableStateOf<String?>(null)
}

object Perms {
    fun usage(ctx: Context) = UsageRepo.hasPermission(ctx)
    fun accessibility(ctx: Context) = BlockerService.isEnabled(ctx)
    fun notifications(ctx: Context) = Notifier.canNotify(ctx)

    fun openUsage(ctx: Context) = open(ctx, Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
    fun openAccessibility(ctx: Context) = open(ctx, Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
    fun openAppDetails(ctx: Context) =
        open(ctx, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)))

    private fun open(ctx: Context, i: Intent) {
        try { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        catch (_: Exception) { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Notifier.createChannels(this)
        PeriodicWorker.schedule(this)
        setContent { Root(this) }
    }

    fun applyBars(dark: Boolean) {
        val p = if (dark) DarkPalette else LightPalette
        val clear = android.graphics.Color.TRANSPARENT
        val style = if (dark) SystemBarStyle.dark(clear) else SystemBarStyle.light(clear, p.bg.copy(alpha = 0.5f).toArgb())
        enableEdgeToEdge(style, style)
    }
}

@Composable
private fun Root(activity: MainActivity) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick

    // Refrescar al volver a la app y cada 30 s.
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val obs = LifecycleEventObserver { _, e -> if (e == Lifecycle.Event.ON_RESUME) { UsageRepo.invalidate(); Ui.bump() } }
        owner.lifecycle.addObserver(obs)
        onDispose { owner.lifecycle.removeObserver(obs) }
    }
    LaunchedEffect(Unit) {
        while (true) {
            withContext(Dispatchers.IO) {
                try {
                    Shop.migrate(st)
                    Gamification.evaluate(ctx)
                    Gamification.checkFocus(ctx)
                    Gamification.updateChallenges(ctx)
                    com.pausa.app.work.PetNotification.update(ctx)
                    com.pausa.app.widget.PausaWidget.refresh(ctx)
                } catch (_: Exception) {}
            }
            Ui.bump()
            delay(30_000L)
        }
    }

    val theme = remember(tick) { st.theme }
    val dark = when (theme) { "light" -> false; "system" -> androidx.compose.foundation.isSystemInDarkTheme(); else -> true }
    LaunchedEffect(dark) { activity.applyBars(dark) }

    PausaTheme(theme) {
        val bgId = Ui.previewBg ?: remember(tick) { st.appBg }
        val bgDef = remember(bgId, tick) {
            (Shop.item(bgId)?.takeIf { it.kind == "bg" && (Ui.previewBg != null || Shop.owns(st, it.id)) } ?: Shop.item("bg_noche")!!).bg!!
        }
        Box(Modifier.fillMaxSize()) {
            AppBackground(bgDef, Modifier.fillMaxSize(), dark = dark)
        Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
            val onboarded = remember(tick) { st.onboarded }
            if (!onboarded) Onboarding { st.onboarded = true; Ui.bump() }
            else MainScaffold()

            // Felicitaciones pendientes
            val celeb = remember(tick) { st.celebrations.firstOrNull() }
            if (onboarded && celeb != null) {
                CelebrationDialog(celeb) {
                    st.celebrations = st.celebrations.drop(1)
                    Ui.bump()
                }
            }
        }
        }
    }
}

private data class Tab(val label: String, val icon: androidx.compose.ui.graphics.vector.ImageVector)

private val tabs = listOf(
    Tab("Hoy", Icons.Outlined.WbSunny),
    Tab("Mascota", Icons.Outlined.Pets),
    Tab("Datos", Icons.Outlined.BarChart),
    Tab("Bloqueos", Icons.Outlined.Lock),
    Tab("Logros", Icons.Outlined.EmojiEvents),
)

@Composable
private fun MainScaffold() {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var appDetail by rememberSaveable { mutableStateOf<String?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = appDetail != null || settings || tab != 0) {
        when {
            appDetail != null -> appDetail = null
            settings -> settings = false
            else -> tab = 0
        }
    }

    Scaffold(
        containerColor = Color.Transparent,
        bottomBar = {
            if (appDetail == null && !settings) {
                NavigationBar(containerColor = P.c.bg.copy(alpha = 0.88f), tonalElevation = androidx.compose.ui.unit.Dp(0f)) {
                    tabs.forEachIndexed { i, t ->
                        NavigationBarItem(
                            selected = tab == i,
                            onClick = { tab = i },
                            icon = { Icon(t.icon, t.label) },
                            label = { Text(t.label, maxLines = 1) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = P.c.onAccent, indicatorColor = P.c.accent,
                                selectedTextColor = P.c.text, unselectedIconColor = P.c.muted, unselectedTextColor = P.c.muted,
                            )
                        )
                    }
                }
            }
        }
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad)) {
            val screen = when {
                appDetail != null -> "app"
                settings -> "settings"
                else -> "tab$tab"
            }
            AnimatedContent(screen, transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "nav") { s ->
                when (s) {
                    "app" -> AppDetailScreen(appDetail ?: "", onBack = { appDetail = null })
                    "settings" -> SettingsScreen(onBack = { settings = false })
                    "tab0" -> HomeScreen(onOpenApp = { appDetail = it }, onSettings = { settings = true }, onGoFocus = { tab = 3 }, onGoPet = { tab = 1 })
                    "tab1" -> PetScreen()
                    "tab2" -> StatsScreen(onOpenApp = { appDetail = it })
                    "tab3" -> BlocksScreen()
                    else -> AchievementsScreen()
                }
            }
        }
    }
}

