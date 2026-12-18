package com.pausa.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.data.AppLimit
import com.pausa.app.data.Apps
import com.pausa.app.data.DayStats
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.ES
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.dayName
import com.pausa.app.logic.dayShort
import com.pausa.app.logic.fmtDur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun StatsScreen(onOpenApp: (String) -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    var weekOffset by remember { mutableIntStateOf(0) }
    var metric by remember { mutableIntStateOf(0) } // 0 tiempo, 1 desbloqueos, 2 aperturas
    val today = LocalDate.now()
    val monday = today.with(DayOfWeek.MONDAY).minusWeeks(weekOffset.toLong())
    var selected by remember(weekOffset) { mutableIntStateOf(if (weekOffset == 0) today.dayOfWeek.value - 1 else 6) }
    val week by produceState<List<DayStats>?>(null, weekOffset, Ui.tick) {
        value = withContext(Dispatchers.IO) {
            (0..6).map { i ->
                val d = monday.plusDays(i.toLong())
                if (d.isAfter(today)) DayStats.empty(UsageRepo.startOf(d)) else UsageRepo.day(ctx, d)
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            Text("Estadísticas", style = MaterialTheme.typography.headlineMedium, color = P.c.text, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton({ weekOffset++ }) { Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, "Anterior", tint = P.c.text) }
                val f = DateTimeFormatter.ofPattern("d MMM", ES)
                Text(
                    when (weekOffset) { 0 -> "Esta semana"; 1 -> "Semana pasada"; else -> "${monday.format(f)} – ${monday.plusDays(6).format(f)}" },
                    Modifier.weight(1f), color = P.c.text, style = MaterialTheme.typography.titleMedium,
                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                )
                IconButton({ if (weekOffset > 0) weekOffset-- }, enabled = weekOffset > 0) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, "Siguiente", tint = if (weekOffset > 0) P.c.text else P.c.surface2)
                }
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("Tiempo", metric == 0, { metric = 0 })
                Chip("Desbloqueos", metric == 1, { metric = 1 })
                Chip("Aperturas", metric == 2, { metric = 2 })
            }
            Spacer(Modifier.height(12.dp))
        }
        val w = week
        if (w == null) {
            item { Box(Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = P.c.accent) } }
            return@LazyColumn
        }
        val counted = w.filterIndexed { i, _ -> !monday.plusDays(i.toLong()).isAfter(today) }.filter { it.totalMs > 0 || it.pickups > 0 }
        val n = counted.size.coerceAtLeast(1)
        item {
            Panel {
                val (avgTxt, totalTxt) = when (metric) {
                    0 -> fmtDur(counted.sumOf { it.totalMs } / n) to "Total: ${fmtDur(counted.sumOf { it.totalMs })}"
                    1 -> "${counted.sumOf { it.pickups } / n}" to "Total: ${counted.sumOf { it.pickups }} desbloqueos"
                    else -> "${counted.sumOf { it.opens } / n}" to "Total: ${counted.sumOf { it.opens }} aperturas"
                }
                Text("MEDIA DIARIA", style = MaterialTheme.typography.labelMedium, color = P.c.muted)
                Text(if (counted.isEmpty()) "—" else avgTxt, fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                Text(totalTxt, color = P.c.muted)
                Spacer(Modifier.height(18.dp))
                val values = w.map { when (metric) { 0 -> it.totalMs.toFloat(); 1 -> it.pickups.toFloat(); else -> it.opens.toFloat() } }
                val goal = when (metric) { 0 -> st.goalMs.toFloat(); 1 -> st.pickupGoal.toFloat(); else -> null }
                BarChart(values, (1..7).map { dayShort(it) }, selected = selected, goal = goal, height = 160.dp) { selected = it }
                if (metric == 0) {
                    val met = counted.count { it.totalMs <= st.goalMs }
                    Spacer(Modifier.height(10.dp))
                    Text("Objetivo cumplido $met de ${counted.size} días", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        val sd = w[selected]
        val date = monday.plusDays(selected.toLong())
        item {
            SectionTitle(if (date == today) "Hoy" else "${dayName(date.dayOfWeek)} ${date.dayOfMonth}")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("TIEMPO", com.pausa.app.logic.fmtDurShort(sd.totalMs), null, Modifier.weight(1f))
                StatTile("DESBLOQ.", "${sd.pickups}", null, Modifier.weight(1f))
                StatTile("APERT.", "${sd.opens}", null, Modifier.weight(1f))
            }
            Spacer(Modifier.height(12.dp))
        }
        val maxMs = sd.apps.firstOrNull()?.ms ?: 1L
        if (sd.apps.isEmpty()) item { Panel { Text(if (date.isAfter(today)) "Este día aún no ha llegado." else "No hay datos de este día.", color = P.c.muted) } }
        items(sd.apps.take(30), key = { it.pkg }) { a ->
            AppRow(a.pkg, Apps.label(ctx, a.pkg), com.pausa.app.logic.opensText(a.opens), a.ms.toFloat() / maxMs, fmtDur(a.ms)) { onOpenApp(a.pkg) }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}

@Composable
fun AppDetailScreen(pkg: String, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val today = LocalDate.now()
    val days by produceState<List<DayStats>?>(null, pkg, tick) {
        value = withContext(Dispatchers.IO) { (6 downTo 0).map { UsageRepo.day(ctx, today.minusDays(it.toLong())) } }
    }
    var editLimit by remember { mutableStateOf(false) }
    val limit = remember(tick) { st.limitFor(pkg) }
    val distracting = remember(tick) { pkg in st.distracting }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            IconButton(onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "Atrás", tint = P.c.text) }
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 8.dp)) {
                AppIcon(pkg, 56.dp)
                Spacer(Modifier.width(16.dp))
                Text(Apps.label(ctx, pkg), style = MaterialTheme.typography.headlineMedium, color = P.c.text)
            }
        }
        val d = days ?: return@LazyColumn
        val t = d.last().app(pkg)
        item {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                val lr = limit?.takeIf { it.minutes > 0 }?.let { (t?.ms ?: 0L).toFloat() / (it.minutes * 60_000L) }
                StatTile("HOY", if ((t?.ms ?: 0L) == 0L) "0 min" else fmtDur(t?.ms ?: 0L),
                    limit?.takeIf { it.minutes > 0 }?.let { "de ${fmtDur(it.minutes * 60_000L)}" }, Modifier.weight(1f), lr, ratioColor(lr ?: 0f))
                val granted = st.grantedToday(pkg)
                val or = limit?.takeIf { it.opens > 0 }?.let { granted.toFloat() / it.opens }
                if (limit != null && limit.opens > 0)
                    StatTile("APERTURAS", "${maxOf(0, limit.opens - granted)}", "restantes de ${limit.opens}", Modifier.weight(1f), or, ratioColor(or ?: 0f))
                else StatTile("APERTURAS", "${t?.opens ?: 0}", "hoy", Modifier.weight(1f))
            }
        }
        item {
            SectionTitle("Últimos 7 días")
            Panel {
                val vals = d.map { (it.app(pkg)?.ms ?: 0L).toFloat() }
                val avg = vals.sum() / 7f
                Text("Media: ${fmtDur(avg.toLong())} al día · ${d.sumOf { it.app(pkg)?.opens ?: 0 }} aperturas", color = P.c.muted)
                Spacer(Modifier.height(14.dp))
                BarChart(vals, (6 downTo 0).map { dayShort(today.minusDays(it.toLong()).dayOfWeek.value) },
                    selected = 6, goal = limit?.takeIf { it.minutes > 0 }?.let { it.minutes * 60_000f }, height = 130.dp)
            }
        }
        item {
            SectionTitle("Límite diario")
            Panel(onClick = { editLimit = true }) {
                if (limit == null) {
                    Text("Sin límite", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                    Text("Toca para limitar el tiempo o las aperturas diarias", color = P.c.muted)
                } else {
                    Text(limitText(limit), color = P.c.text, style = MaterialTheme.typography.titleMedium)
                    Text("Toca para cambiarlo", color = P.c.muted)
                }
            }
            Spacer(Modifier.height(12.dp))
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("App que distrae", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text("Se bloquea durante las sesiones de enfoque", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(distracting, { on ->
                        st.distracting = if (on) st.distracting + pkg else st.distracting - pkg; Ui.bump()
                    })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
    if (editLimit) LimitDialog(pkg, limit, onDismiss = { editLimit = false })
}

fun limitText(l: AppLimit): String = listOfNotNull(
    if (l.minutes > 0) "${fmtDur(l.minutes * 60_000L)} al día" else null,
    if (l.opens > 0) "${l.opens} aperturas al día" + (if (l.perOpen > 0) " de ${fmtDur(l.perOpen * 60_000L)}" else "") else null,
    nextOpensText(l),
).joinToString(" · ").ifEmpty { "Sin límite" }

/** "Desde mañana: 3 aperturas" cuando hay un cambio de aperturas pendiente. */
fun nextOpensText(l: AppLimit): String? = l.nextOpens?.let {
    "desde mañana: " + if (it == 0) "sin límite de aperturas" else "$it ${if (it == 1) "apertura" else "aperturas"}"
}

@Composable
fun LimitDialog(pkg: String, existing: AppLimit?, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    var minutes by remember { mutableFloatStateOf((existing?.minutes ?: 0).toFloat()) }
    var opens by remember { mutableFloatStateOf((existing?.nextOpens ?: existing?.opens ?: 5).toFloat()) }
    var perOpen by remember { mutableFloatStateOf((existing?.perOpen ?: 5).toFloat()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = P.c.surface,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AppIcon(pkg, 32.dp); Spacer(Modifier.width(12.dp)); Text(Apps.label(ctx, pkg), color = P.c.text)
            }
        },
        text = {
            Column(Modifier.verticalScroll(androidx.compose.foundation.rememberScrollState())) {
                Text("Aperturas al día", color = P.c.muted)
                Text(if (opens.toInt() == 0) "Sin límite de aperturas" else "${opens.toInt()} ${if (opens.toInt() == 1) "vez" else "veces"}", fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                Slider(opens, { opens = it.toInt().toFloat() }, valueRange = 0f..30f)
                val todayOpens = existing?.opens ?: 0
                androidx.compose.animation.AnimatedVisibility(todayOpens > 0 && opens.toInt() != todayOpens) {
                    Text("📅 Este cambio se aplicará mañana. Hoy sigues con $todayOpens ${if (todayOpens == 1) "apertura" else "aperturas"}.",
                        color = P.c.accent, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(bottom = 10.dp))
                }
                if (opens.toInt() > 0) {
                    Text("Tiempo por apertura", color = P.c.muted)
                    Text(if (perOpen.toInt() == 0) "Hasta que salgas de la app" else fmtDur(perOpen.toLong() * 60_000L), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                    Slider(perOpen, { perOpen = it.toInt().toFloat() }, valueRange = 0f..60f)
                    Text("Antes de abrirla verás cuántas aperturas te quedan y un botón «Abrir aplicación». Al acabarse el tiempo, volverás a esa pantalla.",
                        color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                    Spacer(Modifier.height(14.dp))
                }
                Text("Tiempo total al día", color = P.c.muted)
                Text(if (minutes.toInt() == 0) "Sin límite de tiempo" else fmtDur(minutes.toLong() * 60_000L), fontSize = 24.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                Slider(minutes, { minutes = (it / 5f).toInt() * 5f }, valueRange = 0f..240f)
                Text("Al llegar al tiempo total, la app se bloqueará hasta mañana.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton({
                if (minutes.toInt() == 0 && opens.toInt() == 0) st.removeLimit(pkg)
                else {
                    st.setLimit(AppLimit(pkg, minutes.toInt(), opens.toInt(), if (opens.toInt() > 0) perOpen.toInt() else 0))
                    Gamification.unlock(ctx, "first_limit")
                }
                Ui.bump(); onDismiss()
            }) { Text("Guardar", color = P.c.accent, fontWeight = FontWeight.SemiBold) }
        },
        dismissButton = {
            Row {
                if (existing != null) TextButton({ st.removeLimit(pkg); Ui.bump(); onDismiss() }) { Text("Quitar", color = P.c.danger) }
                TextButton(onDismiss) { Text("Cancelar", color = P.c.muted) }
            }
        }
    )
}
