package com.pausa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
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
fun HomeScreen(onOpenApp: (String) -> Unit, onSettings: () -> Unit, onGoFocus: () -> Unit, onGoPet: () -> Unit = {}) {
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

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp)) {
                Column(Modifier.weight(1f)) {
                    val h = LocalTime.now().hour
                    val greet = when { h < 6 -> "Buenas noches"; h < 13 -> "Buenos días"; h < 21 -> "Buenas tardes"; else -> "Buenas noches" }
                    Text(if (st.name.isBlank()) greet else "$greet, ${st.name}", style = MaterialTheme.typography.headlineMedium, color = P.c.text)
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d 'de' MMMM", ES)).replaceFirstChar { it.uppercase() },
                        color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
                IconButton(onSettings) { Icon(Icons.Outlined.Settings, "Ajustes", tint = P.c.muted) }
            }
        }

        if (!usageOk || !accOk) item {
            Panel(Modifier.padding(bottom = 12.dp), onClick = { if (!usageOk) Perms.openUsage(ctx) else Perms.openAccessibility(ctx) }) {
                Text(if (!usageOk) "Falta el permiso de acceso al uso" else "El bloqueo de apps está desactivado",
                    color = P.c.warn, fontWeight = FontWeight.SemiBold)
                Text(if (!usageOk) "Sin él no podemos medir tu tiempo de pantalla. Toca para activarlo."
                else "Activa Pausa en Accesibilidad para que funcionen los límites, horarios y el enfoque.", color = P.c.muted)
            }
        }

        val d = data
        if (d == null) {
            item { Box(Modifier.fillMaxWidth().height(300.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = P.c.accent) } }
            return@LazyColumn
        }
        val t = d.today
        val goal = st.goalMs
        val ratio = if (goal > 0) t.totalMs.toFloat() / goal else 0f

        // Anillo principal
        item {
            Panel(padding = 24.dp) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    ProgressRing(ratio, ratioColor(ratio), 220.dp, 16.dp) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("Tiempo de pantalla", color = P.c.muted, style = MaterialTheme.typography.labelMedium)
                            Text(if (t.totalMs == 0L) "0 min" else fmtDur(t.totalMs), fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                            Text("de ${fmtDur(goal)}", color = P.c.muted)
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
                val msg = when {
                    ratio >= 1f -> "Has superado tu objetivo en ${fmtDur(t.totalMs - goal)}. Aún puedes cerrar bien el día."
                    ratio >= 0.8f -> "Casi en el límite: te quedan ${fmtDur(goal - t.totalMs)}."
                    ratio >= 0.4f -> "Vas bien. Te quedan ${fmtDur(goal - t.totalMs)} para tu objetivo."
                    else -> "¡Gran comienzo! Sigue así y hoy sumarás a tu racha."
                }
                Text(msg, color = P.c.text, style = MaterialTheme.typography.bodyLarge)
                if (d.weekAvg > 0) {
                    // Comparación con la media de la semana a esta misma hora del día
                    val frac = ((System.currentTimeMillis() - t.dayStart).toFloat() / 86_400_000f).coerceIn(0.05f, 1f)
                    val expected = (d.weekAvg * frac).toLong()
                    val diff = if (expected > 0) ((t.totalMs - expected) * 100 / expected).toInt() else 0
                    Spacer(Modifier.height(6.dp))
                    Text(
                        if (diff <= 0) "↓ ${-diff} % menos que tu media a esta hora" else "↑ $diff % más que tu media a esta hora",
                        color = if (diff <= 0) P.c.accent else P.c.warn, style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }

        // Mascota
        item {
            Spacer(Modifier.height(12.dp))
            PetCard(onGoPet)
        }

        // Tarjetas
        item {
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val pr = t.pickups.toFloat() / st.pickupGoal.coerceAtLeast(1)
                StatTile("DESBLOQUEOS", "${t.pickups}", "objetivo ${st.pickupGoal}", Modifier.weight(1f), pr, ratioColor(pr))
                StatTile("APERTURAS", "${t.opens}", "en ${t.apps.count { it.opens > 0 }} apps", Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                StatTile("RACHA", "🔥 ${st.streak}", "mejor: ${st.bestStreak} días", Modifier.weight(1f))
                val lv = Gamification.level(st.points)
                StatTile("NIVEL ${lv.n}", "${st.points} pts", lv.name, Modifier.weight(1f),
                    (st.points - lv.from).toFloat() / (lv.to - lv.from))
            }
        }

        // Enfoque
        item {
            Spacer(Modifier.height(12.dp))
            val f = st.focus
            val active = f != null && !f.completed && System.currentTimeMillis() < f.endAt
            if (active && f != null) {
                var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
                LaunchedEffect(f.endAt) { while (now < f.endAt) { delay(1000); now = System.currentTimeMillis() } ; Ui.bump() }
                Panel(onClick = onGoFocus) {
                    Text("ENFOQUE EN CURSO", style = MaterialTheme.typography.labelMedium, color = P.c.accent)
                    Spacer(Modifier.height(4.dp))
                    Text(fmtCountdown(f.endAt - now), fontSize = 30.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                    Spacer(Modifier.height(10.dp))
                    Bar((now - f.startAt).toFloat() / (f.endAt - f.startAt), P.c.accent)
                }
            } else {
                Panel(onClick = onGoFocus) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Sesión de enfoque", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                            Text("Bloquea tus distracciones un rato y gana puntos", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        }
                        Box(Modifier.clip(CircleShape).background(P.c.accent).padding(horizontal = 16.dp, vertical = 8.dp)) {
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
                if (t.apps.size > 6) Text(if (showAll) "Ver menos" else "Ver todas", color = P.c.accent,
                    modifier = Modifier.clickable { showAll = !showAll })
            }
        }
        val maxMs = t.apps.firstOrNull()?.ms ?: 1L
        val list = if (showAll) t.apps else t.apps.take(6)
        if (list.isEmpty()) item { Panel { Text("Aún no hay uso registrado hoy.", color = P.c.muted) } }
        items(list, key = { it.pkg }) { a ->
            val lim = st.limitFor(a.pkg)
            val limTxt = lim?.let { l ->
                if (l.opens > 0) " · quedan ${maxOf(0, l.opens - st.grantedToday(l.pkg))}/${l.opens}"
                else if (l.minutes > 0) " · límite ${fmtDur(l.minutes * 60_000L)}" else ""
            } ?: ""
            AppRow(a.pkg, Apps.label(ctx, a.pkg), com.pausa.app.logic.opensText(a.opens) + limTxt, a.ms.toFloat() / maxMs, fmtDur(a.ms)) { onOpenApp(a.pkg) }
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
        (if (st.streak > 0) " Racha de ${st.streak} días 🔥." else "") +
        " Nivel ${lv.n} (${lv.name}) · ${st.points} puntos." +
        (if (Blocker.focusActive(ctx)) " Ahora mismo estoy en una sesión de enfoque 🎯." else "")
}
