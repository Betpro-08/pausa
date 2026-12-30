package com.pausa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.text.style.TextAlign
import com.pausa.app.R
import com.pausa.app.logic.Mood
import com.pausa.app.logic.Pet
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.data.Apps
import com.pausa.app.data.DayStats
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Blocker
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.ES
import com.pausa.app.logic.fmtClock
import com.pausa.app.logic.fmtCountdown
import com.pausa.app.logic.fmtDur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

private class HomeData(val today: DayStats, val weekAvg: Long, val yesterday: DayStats)

@Composable
fun HomeScreen(onOpenApp: (String) -> Unit, onSettings: () -> Unit, onGoFocus: () -> Unit, onGoPet: () -> Unit = {}, onGoAwards: () -> Unit = {}) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val data by produceState<HomeData?>(null, tick) {
        value = withContext(Dispatchers.IO) {
            val t = UsageRepo.today(ctx, 5_000L)
            val past = (1..7).map { UsageRepo.day(ctx, LocalDate.now().minusDays(it.toLong())) }
            val withData = past.filter { it.totalMs > 0 }
            HomeData(t, if (withData.isEmpty()) 0 else withData.sumOf { it.totalMs } / withData.size, past[0])
        }
    }
    val usageOk = remember(tick) { Perms.usage(ctx) }
    val accOk = remember(tick) { Perms.accessibility(ctx) }
    var showAll by remember { mutableStateOf(false) }

    val d = data
    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding()) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) {
                Column(Modifier.weight(1f)) {
                    val h = LocalTime.now().hour
                    val greet = when { h < 6 -> "Buenas noches"; h < 13 -> "Buenos días"; h < 21 -> "Buenas tardes"; else -> "Buenas noches" }
                    Text(if (st.name.isBlank()) greet else "$greet, ${st.name}", style = MaterialTheme.typography.headlineMedium, color = P.c.text)
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ES)).replaceFirstChar { it.uppercase() },
                        color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onSettings) { Glyph(R.drawable.g_modos, desc = "Ajustes") }
            }
        }

        if (!usageOk || !accOk) item {
            Panel(Modifier.padding(bottom = 12.dp), box = true, onClick = { if (!usageOk) Perms.openUsage(ctx) else Perms.openAccessibility(ctx) }) {
                Text(if (!usageOk) "Falta el permiso de acceso al uso" else "El bloqueo de apps está desactivado",
                    color = P.c.warn, fontWeight = FontWeight.SemiBold)
                Text(if (!usageOk) "Sin él no podemos medir tu tiempo de pantalla. Toca para activarlo."
                else "Activa Pausa en Accesibilidad para que funcionen los límites, horarios y el enfoque.", color = P.c.muted)
            }
        }

        if (d == null) {
            item {
                Column(Modifier.fillMaxWidth().height(300.dp), Arrangement.Center, Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = P.c.accent)
                    Spacer(Modifier.height(12.dp))
                    Text("Leyendo tu uso de hoy", color = P.c.muted)
                }
            }
            return@LazyColumn
        }
        val t = d.today
        val goal = st.goalMs
        val ratio = if (goal > 0) t.totalMs.toFloat() / goal else 0f

        // Loomy dentro del anillo: lo primero que se ve es cómo está, y debajo cuánto llevas
        item {
            val pet by rememberPetState()
            val look = remember(tick) { Pet.look(ctx) }
            Column(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                ProgressRing(ratio, ratioColor(ratio), 268.dp, 14.dp) {
                    Box(Modifier.size(216.dp).clip(CircleShape).clickable(onClickLabel = "Ver a ${st.petName}", onClick = onGoPet), contentAlignment = Alignment.Center) {
                        PetView(pet?.mood ?: Mood.CALM, look, 188.dp, Modifier.offset(y = (-8).dp))
                    }
                }
                Spacer(Modifier.height(14.dp))
                Text(if (t.totalMs == 0L) "0 min" else fmtDur(t.totalMs), fontSize = 46.sp, lineHeight = 50.sp, letterSpacing = (-1).sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                Text("de pantalla, con ${fmtDur(goal)} de objetivo", color = P.c.muted, style = MaterialTheme.typography.bodyLarge)
                Spacer(Modifier.height(14.dp))
                Text(when {
                    ratio >= 1f -> "Te has pasado ${fmtDur(t.totalMs - goal)}. Dejar el móvil ahora aún ayuda a ${st.petName}."
                    ratio >= 0.8f -> "Casi en el límite: te quedan ${fmtDur(goal - t.totalMs)}."
                    ratio >= 0.4f -> "Vas bien. Te quedan ${fmtDur(goal - t.totalMs)}."
                    else -> "Te quedan ${fmtDur(goal - t.totalMs)}. Si sigues así, hoy suma a tu racha."
                }, color = P.c.text, style = MaterialTheme.typography.bodyLarge, textAlign = TextAlign.Center)
                if (d.weekAvg > 0) {
                    // Comparación con la media de la semana a esta misma hora del día
                    val frac = ((System.currentTimeMillis() - t.dayStart).toFloat() / 86_400_000f).coerceIn(0.05f, 1f)
                    val expected = (d.weekAvg * frac).toLong()
                    val diff = if (expected > 0) ((t.totalMs - expected) * 100 / expected).toInt() else 0
                    Text(
                        when { diff == 0 -> "Igual que tu media a esta hora"; diff < 0 -> "${-diff} % menos que tu media a esta hora"; else -> "$diff % más que tu media a esta hora" },
                        color = if (diff <= 0) P.c.accent else P.c.warn, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center
                    )
                }
            }
            Spacer(Modifier.height(20.dp))
            val s = pet
            if (s != null) FactRow(R.drawable.g_loomy, "${st.petName}: ${s.mood.label.lowercase()}", "Salud sobre 100", "${s.health}", moodColor(s.mood), onGoPet)
            val pr = t.pickups.toFloat() / st.pickupGoal.coerceAtLeast(1)
            FactRow(R.drawable.g_movil, "Desbloqueos", "Tu máximo es ${st.pickupGoal}", "${t.pickups}", if (pr >= 0.8f) ratioColor(pr) else P.c.text)
            val n = t.apps.count { it.opens > 0 }
            FactRow(R.drawable.g_puerta, "Aperturas", if (n == 1) "En 1 app" else "En $n apps", "${t.opens}")
            FactRow(R.drawable.g_fuego, "Racha", "La mejor, ${st.bestStreak} ${if (st.bestStreak == 1) "día" else "días"}", "${st.streak} ${if (st.streak == 1) "día" else "días"}", onClick = onGoAwards)
            val lv = Gamification.level(st.points)
            FactRow(R.drawable.g_arbol, "Nivel ${lv.n}, ${lv.name.lowercase()}", "Faltan ${lv.to - st.points} puntos para el ${lv.n + 1}", "${st.points}", onClick = onGoAwards)
        }

        // Enfoque
        item {
            Spacer(Modifier.height(12.dp))
            val f = st.focus
            val active = f != null && !f.completed && System.currentTimeMillis() < f.endAt
            if (active && f != null) {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(f.endAt) { while (now < f.endAt) { delay(1000); now = System.currentTimeMillis() } ; Ui.bump() }
                Panel(onClick = onGoFocus, box = true, chevron = false) {
                    Text("Enfoque en curso", style = MaterialTheme.typography.titleMedium, color = P.c.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(fmtCountdown(f.endAt - now), fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                    Spacer(Modifier.height(10.dp))
                    Bar((now - f.startAt).toFloat() / (f.endAt - f.startAt), P.c.accent)
                }
            } else {
                Panel(onClick = onGoFocus, box = true, chevron = false) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Sesión de enfoque", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                            Text("Bloquea las apps que te distraen y gana un punto por minuto", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        }
                        Box(Modifier.clip(RoundedCornerShape(14.dp)).background(P.c.accent).padding(horizontal = 16.dp, vertical = 12.dp)) {
                            Text("Empezar", color = P.c.onAccent, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        // Por horas
        item {
            SectionTitle("Por horas")
            Panel {
                BarChart(t.hourly.map { it.toFloat() }, (0..23).map { "$it" }, height = 110.dp, labelEvery = 6,
                    selected = LocalTime.now().hour)
                t.firstPickupAt?.let {
                    val lt = Instant.ofEpochMilli(it).atZone(ZoneId.systemDefault()).toLocalTime()
                    Spacer(Modifier.height(10.dp))
                    Text("Primer desbloqueo a las ${fmtClock(lt.hour * 60 + lt.minute)}", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        // Apps
        item {
            SectionTitle("Apps más usadas hoy") {
                if (t.apps.size > 6) Text(if (showAll) "Ver menos" else "Ver todas", color = P.c.accent, fontWeight = FontWeight.Medium,
                    modifier = Modifier.clip(RoundedCornerShape(10.dp)).clickable { showAll = !showAll }.padding(horizontal = 8.dp, vertical = 12.dp))
            }
        }
        val maxMs = t.apps.firstOrNull()?.ms ?: 1L
        val list = if (showAll) t.apps else t.apps.take(6)
        if (list.isEmpty()) item { Panel { Text("Aún no has usado ninguna app hoy. Aparecerán aquí en cuanto abras una.", color = P.c.muted) } }
        items(list, key = { it.pkg }) { a ->
            val lim = st.limitFor(a.pkg)
            // con aperturas limitadas solo se dice lo que queda: dos cuentas juntas confundían
            val sub = when {
                lim != null && lim.opens > 0 -> com.pausa.app.logic.opensLeftText(lim.opens - st.grantedToday(lim.pkg), lim.opens) +
                    (Blocker.pausedLeft(ctx, lim.pkg).takeIf { it > 0 }?.let { "\nUna en pausa: quedan ${com.pausa.app.logic.fmtCountdown(it)}" } ?: "")
                lim != null && lim.minutes > 0 -> com.pausa.app.logic.opensText(a.opens) + ", límite de ${fmtDur(lim.minutes * 60_000L)}"
                else -> com.pausa.app.logic.opensText(a.opens)
            }
            AppRow(a.pkg, Apps.label(ctx, a.pkg), sub, a.ms.toFloat() / maxMs, fmtDur(a.ms)) { onOpenApp(a.pkg) }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

/** Texto para compartir el progreso. */
fun shareText(ctx: android.content.Context): String {
    val st = Store.get(ctx)
    val t = UsageRepo.today(ctx)
    val lv = Gamification.level(st.points)
    return "Hoy llevo ${fmtDur(t.totalMs)} de pantalla y ${t.pickups} desbloqueos con Pausa." +
        (if (st.streak > 0) " Racha de ${st.streak} días." else "") +
        " Nivel ${lv.n} (${lv.name}) · ${st.points} puntos." +
        (if (Blocker.focusActive(ctx)) " Ahora mismo estoy en una sesión de enfoque." else "")
}
