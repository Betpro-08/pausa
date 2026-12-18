package com.pausa.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.data.Apps
import com.pausa.app.data.Store
import com.pausa.app.logic.Gamification

/** Pantalla que aparece encima de una app bloqueada. */
class BlockActivity : ComponentActivity() {
    private val quotes = listOf(
        "Respira hondo. Lo que buscabas puede esperar.",
        "La vida está pasando fuera de la pantalla.",
        "¿Qué harías ahora si no tuvieras el móvil?",
        "Un pequeño descanso para tu mente.",
        "Estás eligiendo tu tiempo. Bien hecho.",
        "Mira a tu alrededor un momento.",
        "Las mejores ideas llegan cuando paras.",
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        render(intent)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        render(intent)
    }

    private fun render(i: Intent) {
        val pkg = i.getStringExtra("pkg") ?: ""
        val title = i.getStringExtra("title") ?: "Pausa"
        val detail = i.getStringExtra("detail") ?: ""
        val strict = i.getBooleanExtra("strict", false)
        val st = Store.get(this)
        val canSnooze = !strict && st.allowSnooze && st.snoozesToday() < 3 && st.points >= Gamification.SNOOZE_COST
        val quote = quotes.random()
        setContent {
            PausaTheme(st.theme) {
                Surface(Modifier.fillMaxSize(), color = P.c.bg) {
                    Column(
                        Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Spacer(Modifier.weight(1f))
                        Breathing(pkg)
                        Spacer(Modifier.height(32.dp))
                        Text(title, style = MaterialTheme.typography.headlineMedium, color = P.c.text, textAlign = TextAlign.Center)
                        Spacer(Modifier.height(8.dp))
                        Text("${Apps.label(this@BlockActivity, pkg)} está en pausa. $detail", color = P.c.muted, textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(24.dp))
                        Text("“$quote”", color = P.c.accent, textAlign = TextAlign.Center, fontSize = 17.sp, fontWeight = FontWeight.Medium)
                        Spacer(Modifier.weight(1f))
                        PrimaryButton("Volver al inicio", { goHome() })
                        if (canSnooze) {
                            GhostButton("5 minutos más (−${Gamification.SNOOZE_COST} puntos)", {
                                st.setSnooze(pkg, System.currentTimeMillis() + 5 * 60_000L)
                                st.addSnoozeToday()
                                st.points = st.points - Gamification.SNOOZE_COST
                                packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                                finish()
                            })
                        } else if (strict) {
                            Text("Modo estricto activo", color = P.c.muted, modifier = Modifier.padding(top = 12.dp))
                        }
                    }
                }
            }
        }
    }

    override fun onResume() { super.onResume(); OverlayState.visible = true }
    override fun onPause() { OverlayState.visible = false; super.onPause() }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

@Composable
private fun Breathing(pkg: String) {
    val t = rememberInfiniteTransition(label = "breath")
    val scale by t.animateFloat(0.75f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    val accent = P.c.accent
    Box(Modifier.size(200.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            drawCircle(accent.copy(alpha = 0.10f), radius = size.minDimension / 2 * scale)
            drawCircle(accent.copy(alpha = 0.18f), radius = size.minDimension / 2.6f * scale)
        }
        AppIcon(pkg, 64.dp)
    }
    Spacer(Modifier.height(12.dp))
    Text(if (scale > 0.9f) "Suelta el aire" else "Respira", color = P.c.muted, style = MaterialTheme.typography.labelMedium)
}
