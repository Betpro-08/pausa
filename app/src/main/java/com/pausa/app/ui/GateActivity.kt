package com.pausa.app.ui

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.data.Apps
import com.pausa.app.data.Store
import com.pausa.app.logic.Blocker
import com.pausa.app.logic.fmtDur
import com.pausa.app.logic.Mood
import com.pausa.app.logic.PetLook

/** Si la pantalla de aperturas o la de pausa está ahora mismo delante (para no abrirla dos veces). */
object OverlayState { @Volatile var visible = false }

/** Pantalla que aparece antes de abrir una app con aperturas limitadas. */
class GateActivity : ComponentActivity() {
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
        val max = i.getIntExtra("max", 0)
        val left = i.getIntExtra("left", 0)
        val per = i.getIntExtra("per", 0)
        val expired = i.getBooleanExtra("expired", false)
        val st = Store.get(this)
        val label = Apps.label(this, pkg)
        val look = com.pausa.app.logic.Pet.look(this)
        setContent {
            val reasons by produceState(emptyList<String>(), pkg) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try { com.pausa.app.logic.Persuade.reasons(this@GateActivity, pkg, label) } catch (_: Exception) { emptyList() }
                }
            }
            val mood by produceState(com.pausa.app.logic.Mood.CALM, pkg) {
                value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                    try { com.pausa.app.logic.Pet.current(this@GateActivity).mood } catch (_: Exception) { com.pausa.app.logic.Mood.CALM }
                }
            }
            PausaTheme(st.theme) {
                GateContent(
                    label = label, pkg = pkg, left = left, max = max, per = per, expired = expired,
                    onOpen = {
                        if (!isFinishing) {
                            if (Blocker.open(this, pkg)) {
                                com.pausa.app.logic.Gamification.unlock(this, "gate_1")
                                packageManager.getLaunchIntentForPackage(pkg)?.let {
                                    startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                                finish()
                            } else render(Intent(i).putExtra("left", 0))   // se gastaron mientras esta pantalla esperaba
                        }
                    },
                    onHome = { if (left > 0) renounce(); goHome() },
                    wait = if (st.gateWait > 0) st.gateWait else 0,
                    reasons = if (st.gateWait > 0) reasons else emptyList(),
                    look = if (st.gateWait > 0) look else null,
                    mood = mood, petName = st.petName,
                )
            }
        }
    }

    override fun onResume() { super.onResume(); OverlayState.visible = true }
    override fun onPause() { OverlayState.visible = false; super.onPause() }

    /** Has decidido no entrar: cuenta para la misión «Renuncia a una apertura». */
    private fun renounce() {
        Store.get(this).setFlag("gate_back_${java.time.LocalDate.now()}")
    }

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finish()
    }
}

@Composable
fun GateContent(
    label: String, pkg: String, left: Int, max: Int, per: Int, expired: Boolean, onOpen: () -> Unit, onHome: () -> Unit,
    wait: Int = 0, reasons: List<String> = emptyList(), look: PetLook? = null, mood: Mood = Mood.CALM, petName: String = "Loomy",
    startLeft: Int = wait,
) {
    val t = rememberInfiniteTransition(label = "gate")
    val scale by t.animateFloat(0.8f, 1f, infiniteRepeatable(tween(4000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "s")
    val accent = P.c.accent
    val ringColor = if (left == 0) P.c.danger else accent
    // Cuenta atrás: hasta que llegue a 0 no se puede entrar
    var secs by remember(pkg) { mutableIntStateOf(if (left > 0) startLeft else 0) }
    LaunchedEffect(pkg, wait) { while (secs > 0) { kotlinx.coroutines.delay(1000L); secs-- } }
    // El mensaje cambia cada pocos segundos
    var msgIdx by remember(pkg) { mutableIntStateOf(0) }
    if (reasons.size > 1) LaunchedEffect(pkg, reasons) { while (true) { kotlinx.coroutines.delay(3500L); msgIdx = (msgIdx + 1) % reasons.size } }
    val persuading = left > 0 && look != null && reasons.isNotEmpty()

    Surface(Modifier.fillMaxSize(), color = P.c.bg) {
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.weight(1f))
            if (persuading) {
                // La mascota con un bocadillo y un aro que se va vaciando
                val frac = if (wait > 0) secs / wait.toFloat() else 0f
                val anim by animateFloatAsState(frac, tween(950, easing = LinearEasing), label = "ring")
                val track = P.c.surface2
                Box(Modifier.size(190.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(accent.copy(alpha = 0.08f), radius = size.minDimension / 2 * scale)
                        val sw = 6.dp.toPx()
                        val r = size.minDimension / 2 - sw
                        val tl = androidx.compose.ui.geometry.Offset(center.x - r, center.y - r)
                        val sz = androidx.compose.ui.geometry.Size(r * 2, r * 2)
                        drawArc(track, 0f, 360f, false, tl, sz, style = androidx.compose.ui.graphics.drawscope.Stroke(sw))
                        if (anim > 0f) drawArc(accent, -90f, 360f * anim, false, tl, sz,
                            style = androidx.compose.ui.graphics.drawscope.Stroke(sw, cap = androidx.compose.ui.graphics.StrokeCap.Round))
                    }
                    PetView(mood, look!!, 140.dp)
                }
                Spacer(Modifier.height(14.dp))
                Box(
                    Modifier.fillMaxWidth().clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)).background(P.c.surface)
                        .padding(horizontal = 20.dp, vertical = 16.dp).heightIn(min = 72.dp),
                    contentAlignment = Alignment.Center
                ) {
                    androidx.compose.animation.Crossfade(reasons[msgIdx % reasons.size], label = "msg") { msg ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text(petName, color = accent, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.labelLarge)
                            Spacer(Modifier.height(4.dp))
                            Text(msg, color = P.c.text, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AppIcon(pkg, 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(if (expired) "Se acabó tu tiempo en $label" else "¿Abrir $label?", style = MaterialTheme.typography.titleLarge, color = P.c.text)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    repeat(max.coerceAtMost(20)) { i ->
                        Box(Modifier.size(8.dp).clip(CircleShape).background(if (i < left) ringColor else P.c.surface2))
                    }
                    Spacer(Modifier.width(6.dp))
                    Text(if (left == 1) "queda 1 apertura" else "quedan $left aperturas", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
            } else {
                Box(Modifier.size(170.dp), contentAlignment = Alignment.Center) {
                    Canvas(Modifier.fillMaxSize()) {
                        drawCircle(ringColor.copy(alpha = 0.10f), radius = size.minDimension / 2 * scale)
                        drawCircle(ringColor.copy(alpha = 0.18f), radius = size.minDimension / 2.7f * scale)
                    }
                    AppIcon(pkg, 60.dp)
                }
                Spacer(Modifier.height(24.dp))
                Text(
                    when {
                        left == 0 -> "No te quedan aperturas de $label"
                        expired -> "Se acabó tu tiempo en $label"
                        else -> "¿Abrir $label?"
                    },
                    style = MaterialTheme.typography.headlineMedium, color = P.c.text, textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                Text("$left", fontSize = 72.sp, fontWeight = FontWeight.SemiBold, color = ringColor, lineHeight = 72.sp)
                Text(
                    if (left == 1) "apertura restante hoy" else "aperturas restantes hoy",
                    color = P.c.muted, style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(16.dp))
                // Una marca por apertura: llenas las que quedan, apagadas las usadas.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    repeat(max.coerceAtMost(20)) { i ->
                        Box(Modifier.size(10.dp).clip(CircleShape).background(if (i < left) ringColor else P.c.surface2))
                    }
                }
                Spacer(Modifier.height(20.dp))
                Text(
                    when {
                        left == 0 -> "Has usado las $max de hoy. Vuelven mañana."
                        per > 0 -> "Cada apertura te da ${fmtDur(per * 60_000L)}. Al terminar, volverás a esta pantalla."
                        else -> "La apertura dura hasta que salgas de la app."
                    },
                    color = P.c.muted, textAlign = TextAlign.Center, style = MaterialTheme.typography.bodyLarge
                )
            }
            Spacer(Modifier.weight(1f))
            when {
                left == 0 -> PrimaryButton("Volver al inicio", onHome)
                persuading -> {
                    // Lo fácil es no entrar: ese es el botón grande
                    PrimaryButton("Mejor no, volver al inicio", onHome)
                    Spacer(Modifier.height(6.dp))
                    OutlinedButton(
                        onOpen, Modifier.fillMaxWidth().height(50.dp), enabled = secs == 0,
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
                    ) {
                        Text(if (secs > 0) "Podrás entrar en $secs s" else "Abrir $label de todos modos",
                            color = if (secs > 0) P.c.muted else P.c.text, fontSize = 15.sp)
                    }
                }
                else -> {
                    PrimaryButton("Abrir aplicación", onOpen)
                    GhostButton("Volver al inicio", onHome)
                }
            }
        }
    }
}
