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
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.dp
import com.pausa.app.R
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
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
        val backdrop = rememberBackdrop()
        Box(Modifier.fillMaxSize()) {
            AppBackground(bgDef, Modifier.fillMaxSize().recordInto(backdrop, backdrop.back), dark = dark)
        Surface(Modifier.fillMaxSize(), color = Color.Transparent) {
            val onboarded = remember(tick) { st.onboarded }
            if (!onboarded) Onboarding { st.onboarded = true; Ui.bump() }
            else MainScaffold(backdrop)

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

private val tabs = listOf(
    BarItem("Hoy", R.drawable.g_hoy),
    BarItem("Mascota", R.drawable.g_loomy),
    BarItem("Datos", R.drawable.g_datos),
    BarItem("Bloqueos", R.drawable.g_candado),
    BarItem("Logros", R.drawable.g_medalla),
)

@Composable
internal fun MainScaffold(backdrop: Backdrop, startTab: Int = 0) {
    var tab by rememberSaveable { mutableIntStateOf(startTab) }
    var appDetail by rememberSaveable { mutableStateOf<String?>(null) }
    var settings by rememberSaveable { mutableStateOf(false) }

    BackHandler(enabled = appDetail != null || settings || tab != 0) {
        when {
            appDetail != null -> appDetail = null
            settings -> settings = false
            else -> tab = 0
        }
    }

    val screen = when {
        appDetail != null -> "app"
        settings -> "settings"
        else -> "tab$tab"
    }
    // Mientras una pantalla entra o llegan sus datos, el cristal se va refrescando con ella
    LaunchedEffect(screen, Ui.tick) {
        val t0 = withFrameNanos { it }
        do { backdrop.changed(); val now = withFrameNanos { it } } while (now - t0 < 900_000_000L)
    }
    val showBar = appDetail == null && !settings
    val nav = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val space = nav + if (showBar) (64 + 14 + 22).dp else 24.dp

    Box(Modifier.fillMaxSize()) {
        CompositionLocalProvider(LocalBarSpace provides space) {
            Box(Modifier.fillMaxSize().recordInto(backdrop, backdrop.content).backdropScroll(backdrop).statusBarsPadding()) {
                val ease = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)
                AnimatedContent(screen, transitionSpec = {
                    (fadeIn(tween(260)) + slideInVertically(tween(260, easing = ease)) { it / 40 }) togetherWith fadeOut(tween(140))
                }, label = "nav") { s ->
                    when (s) {
                        "app" -> AppDetailScreen(appDetail ?: "", onBack = { appDetail = null })
                        "settings" -> SettingsScreen(onBack = { settings = false })
                        "tab0" -> HomeScreen(onOpenApp = { appDetail = it }, onSettings = { settings = true }, onGoFocus = { tab = 3 }, onGoPet = { tab = 1 }, onGoAwards = { tab = 4 })
                        "tab1" -> PetScreen()
                        "tab2" -> StatsScreen(onOpenApp = { appDetail = it })
                        "tab3" -> BlocksScreen()
                        else -> AchievementsScreen()
                    }
                }
            }
        }
        AnimatedVisibility(showBar, Modifier.align(Alignment.BottomCenter), enter = fadeIn(tween(220)) + slideInVertically(tween(260)) { it }, exit = fadeOut(tween(160)) + slideOutVertically(tween(200)) { it }) {
            GlassBar(tabs, tab, backdrop, Modifier.padding(start = 14.dp, end = 14.dp, bottom = nav + 14.dp).fillMaxWidth()) { tab = it }
        }
    }
}

@Composable
internal fun rememberBackdrop(): Backdrop {
    val back = rememberGraphicsLayer(); val content = rememberGraphicsLayer()
    return remember { Backdrop(back, content) }
}
