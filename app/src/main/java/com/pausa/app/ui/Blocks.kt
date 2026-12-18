package com.pausa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pausa.app.data.Apps
import com.pausa.app.data.DayStats
import com.pausa.app.data.Focus
import com.pausa.app.data.Schedule
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Blocker
import com.pausa.app.logic.dayShort
import com.pausa.app.logic.fmtClock
import com.pausa.app.logic.fmtCountdown
import com.pausa.app.logic.fmtDur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.util.UUID

@Composable
fun BlocksScreen() {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val limits = remember(tick) { st.limits }
    val schedules = remember(tick) { st.schedules }
    val distracting = remember(tick) { st.distracting }
    val accOk = remember(tick) { Perms.accessibility(ctx) }
    val today by produceState<DayStats?>(null, tick) { value = withContext(Dispatchers.IO) { UsageRepo.today(ctx) } }

    var pickLimitApp by remember { mutableStateOf(false) }
    var limitFor by remember { mutableStateOf<String?>(null) }
    var editSchedule by remember { mutableStateOf<Schedule?>(null) }
    var pickDistracting by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            Text("Bloqueos", style = MaterialTheme.typography.headlineMedium, color = P.c.text, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            if (!accOk) {
                Panel(Modifier.padding(bottom = 12.dp), onClick = { Perms.openAccessibility(ctx) }) {
                    Text("El bloqueo no está activo", color = P.c.warn, fontWeight = FontWeight.SemiBold)
                    Text("Activa Pausa en Ajustes → Accesibilidad para que se apliquen tus bloqueos.", color = P.c.muted)
                }
                RestrictedHelp()
                Spacer(Modifier.height(12.dp))
            }
            StudyPanel()
            FocusPanel(onPickApps = { pickDistracting = true })
        }

        item {
            SectionTitle("Límites diarios") {
                IconButton({ pickLimitApp = true }) { Icon(Icons.Default.Add, "Añadir", tint = P.c.accent) }
            }
            if (limits.isEmpty()) Panel(onClick = { pickLimitApp = true }) {
                Text("Limita las aperturas o el tiempo de una app", color = P.c.text)
                Text("Por ejemplo: 5 aperturas al día de 5 minutos cada una.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(limits, key = { "l" + it.pkg }) { l ->
            val a = today?.app(l.pkg)
            val ratio = maxOf(
                if (l.minutes > 0) (a?.ms ?: 0L).toFloat() / (l.minutes * 60_000L) else 0f,
                if (l.opens > 0) st.grantedToday(l.pkg).toFloat() / l.opens else 0f,
            )
            val used = listOfNotNull(
                if (l.minutes > 0) "${fmtDur(a?.ms ?: 0L).ifEmpty { "0 min" }} de ${fmtDur(l.minutes * 60_000L)}" else null,
                if (l.opens > 0) "quedan ${maxOf(0, l.opens - st.grantedToday(l.pkg))} de ${l.opens} aperturas" + (if (l.perOpen > 0) " (${l.perOpen} min)" else "") else null,
                nextOpensText(l),
            ).joinToString(" · ")
            Column(Modifier.padding(vertical = 2.dp)) {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable { limitFor = l.pkg }.padding(vertical = 8.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AppIcon(l.pkg, 38.dp)
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Apps.label(ctx, l.pkg), color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text(if (ratio >= 1f) (if (l.opens > 0 && st.grantedToday(l.pkg) >= l.opens) "Sin aperturas hasta mañana" else "Bloqueada hasta mañana") else used, color = if (ratio >= 1f) P.c.danger else P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(6.dp))
                        Bar(ratio, ratioColor(ratio), height = 4.dp)
                    }
                }
            }
        }

        item {
            SectionTitle("Horarios") {
                IconButton({ editSchedule = Schedule(UUID.randomUUID().toString(), "", 22 * 60, 7 * 60, (1..7).toSet(), distracting, true, false) }) {
                    Icon(Icons.Default.Add, "Añadir", tint = P.c.accent)
                }
            }
            if (schedules.isEmpty()) Panel(onClick = {
                editSchedule = Schedule(UUID.randomUUID().toString(), "Noche sin pantallas", 23 * 60, 7 * 60, (1..7).toSet(), distracting, true, false)
            }) {
                Text("Programa bloqueos automáticos", color = P.c.text)
                Text("Por ejemplo, sin redes sociales de 23:00 a 7:00 o mientras trabajas.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
            }
        }
        items(schedules, key = { "s" + it.id }) { s ->
            val active = Blocker.scheduleActive(s)
            Panel(Modifier.padding(bottom = 10.dp), onClick = { editSchedule = s }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(s.name.ifBlank { "Horario" }, color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text("${fmtClock(s.startMin)} – ${fmtClock(s.endMin)} · ${daysText(s.days)} · ${s.pkgs.size} apps",
                            color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        if (active) Text("Activo ahora" + if (s.strict) " · estricto" else "", color = P.c.accent, style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(s.enabled, { on -> st.saveSchedule(s.copy(enabled = on)); Ui.bump() }, enabled = !(active && s.strict))
                }
            }
        }

        item {
            SectionTitle("Opciones")
            Panel(onClick = { pickDistracting = true }) {
                Text("Apps que distraen", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                Text("${distracting.size} apps · se bloquean en el enfoque", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(10.dp))
            val snooze = remember(tick) { st.allowSnooze }
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Permitir «5 minutos más»", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text("Desde la pantalla de bloqueo, a cambio de 10 puntos (máx. 3 al día). Nunca en modo estricto.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    Switch(snooze, { st.allowSnooze = it; Ui.bump() })
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (pickLimitApp) AppPickerDialog("Elige una app", emptySet(), single = true, onDismiss = { pickLimitApp = false }) {
        pickLimitApp = false; limitFor = it.firstOrNull()
    }
    limitFor?.let { pkg -> LimitDialog(pkg, st.limitFor(pkg), onDismiss = { limitFor = null }) }
    editSchedule?.let { s -> ScheduleEditor(s, onDismiss = { editSchedule = null }) }
    if (pickDistracting) AppPickerDialog("Apps que distraen", distracting, onDismiss = { pickDistracting = false }) {
        st.distracting = it; pickDistracting = false; Ui.bump()
    }
}

fun daysText(days: Set<Int>): String = when {
    days.size == 7 -> "todos los días"
    days == setOf(1, 2, 3, 4, 5) -> "de lunes a viernes"
    days == setOf(6, 7) -> "fines de semana"
    else -> days.sorted().joinToString(" ") { dayShort(it) }
}

/**
 * Horarios de estudio elegidos en dinamic island: concentración estricta con tus apps que distraen.
 * Cuentan como sesiones de enfoque y se borran solos al terminar.
 */
@Composable
private fun StudyPanel() {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(tick) {
        while (true) {
            delay(1000); now = System.currentTimeMillis()
            if (st.studies.any { it.endAt <= now }) { withContext(Dispatchers.IO) { com.pausa.app.logic.Gamification.checkStudies(ctx) }; Ui.bump() }
        }
    }
    val studies = remember(tick, now / 60_000L) { st.studies.filter { it.endAt > now } }
    if (studies.isEmpty()) return
    val active = studies.firstOrNull { now >= it.startAt }
    Panel(Modifier.padding(bottom = 12.dp), padding = 22.dp) {
        Text(if (active != null) "ESTUDIANDO AHORA" else "ESTUDIO PROGRAMADO", style = MaterialTheme.typography.labelMedium, color = P.c.accent)
        if (active != null) {
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ProgressRing((now - active.startAt).toFloat() / (active.endAt - active.startAt), P.c.accent, 180.dp, 12.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fmtCountdown(active.endAt - now), fontSize = 34.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                        Text("${active.pkgs.size} apps bloqueadas", color = P.c.muted)
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
            Text("Modo estricto hasta las ${fmtClock(com.pausa.app.logic.Blocker.minuteOfDay(active.endAt))}. Cuenta como sesión de enfoque.",
                color = P.c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
        } else {
            Text("Elegido en dinamic island. Bloquea tus apps que distraen en modo estricto y cuenta como sesión de enfoque.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
        }
        val next = studies.filter { it !== active }
        if (next.isNotEmpty()) Spacer(Modifier.height(10.dp))
        next.forEach { s ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(P.c.accent.copy(alpha = 0.15f)), contentAlignment = Alignment.Center) {
                    Text("📚", fontSize = 18.sp)
                }
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text("${fmtClock(com.pausa.app.logic.Blocker.minuteOfDay(s.startAt))} – ${fmtClock(com.pausa.app.logic.Blocker.minuteOfDay(s.endAt))}",
                        color = P.c.text, style = MaterialTheme.typography.titleMedium)
                    Text(studyDay(s.startAt) + " · " + fmtDur(s.endAt - s.startAt), color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
                TextButton({ st.removeStudy(s.id); Ui.bump() }) { Text("Quitar", color = P.c.muted) }
            }
        }
    }
}

private fun studyDay(t: Long): String {
    val d = java.time.Instant.ofEpochMilli(t).atZone(java.time.ZoneId.systemDefault()).toLocalDate()
    val today = java.time.LocalDate.now()
    return when (d) {
        today -> "Hoy"
        today.plusDays(1) -> "Mañana"
        else -> d.format(java.time.format.DateTimeFormatter.ofPattern("EEEE d", java.util.Locale("es"))).replaceFirstChar { it.uppercase() }
    }
}

@Composable
private fun FocusPanel(onPickApps: () -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val focus = remember(tick) { st.focus }
    val active = focus != null && !focus.completed && System.currentTimeMillis() < focus.endAt
    var minutes by remember { mutableIntStateOf(25) }
    var strict by remember { mutableStateOf(false) }
    var confirmStop by remember { mutableStateOf(false) }
    val distracting = remember(tick) { st.distracting }

    Panel(padding = 22.dp) {
        if (active && focus != null) {
            var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
            LaunchedEffect(focus.endAt) {
                while (now < focus.endAt) { delay(1000); now = System.currentTimeMillis() }
                withContext(Dispatchers.IO) { com.pausa.app.logic.Gamification.checkFocus(ctx) }
                Ui.bump()
            }
            Text("ENFOQUE EN CURSO", style = MaterialTheme.typography.labelMedium, color = P.c.accent)
            Spacer(Modifier.height(18.dp))
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                ProgressRing((now - focus.startAt).toFloat() / (focus.endAt - focus.startAt), P.c.accent, 200.dp, 12.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(fmtCountdown(focus.endAt - now), fontSize = 36.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                        Text("${focus.pkgs.size} apps bloqueadas", color = P.c.muted)
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            if (focus.strict) {
                Text("Modo estricto: la sesión no se puede cancelar. ¡Ánimo!", color = P.c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
            } else {
                GhostButton("Terminar antes", { confirmStop = true })
            }
        } else {
            Text("Sesión de enfoque", style = MaterialTheme.typography.titleLarge, color = P.c.text)
            Text("Bloquea tus apps que distraen durante un rato. Ganas 1 punto por minuto.", color = P.c.muted)
            Spacer(Modifier.height(16.dp))
            Text(fmtDur(minutes * 60_000L), fontSize = 40.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
            Text("Duración en minutos", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(15, 25, 45, 60, 90, 120).forEach { m ->
                    Chip("$m", minutes == m, { minutes = m }, Modifier.weight(1f))
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable(onClick = onPickApps).padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy((-8).dp)) {
                    distracting.take(6).forEach { Box(Modifier.clip(CircleShape).background(P.c.surface).padding(2.dp)) { AppIcon(it, 28.dp) } }
                }
                Text(if (distracting.isEmpty()) "Elegir apps" else "${distracting.size} apps", color = P.c.accent, fontWeight = FontWeight.Medium)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Modo estricto", color = P.c.text)
                    Text("No podrás cancelarla ni pedir más tiempo", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
                Switch(strict, { strict = it })
            }
            Spacer(Modifier.height(14.dp))
            PrimaryButton("Empezar enfoque", enabled = distracting.isNotEmpty(), onClick = {
                val now = System.currentTimeMillis()
                st.focus = Focus(now, now + minutes * 60_000L, distracting, strict, false)
                Ui.bump()
            })
        }
    }

    if (confirmStop) AlertDialog(
        onDismissRequest = { confirmStop = false },
        containerColor = P.c.surface,
        title = { Text("¿Terminar el enfoque?", color = P.c.text) },
        text = { Text("Si lo terminas ahora no sumarás los puntos de esta sesión.", color = P.c.muted) },
        confirmButton = { TextButton({ st.focus = null; confirmStop = false; Ui.bump() }) { Text("Terminar", color = P.c.danger) } },
        dismissButton = { TextButton({ confirmStop = false }) { Text("Seguir", color = P.c.accent) } },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ScheduleEditor(initial: Schedule, onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val exists = remember { st.schedules.any { it.id == initial.id } }
    var s by remember { mutableStateOf(initial) }
    var pickTime by remember { mutableStateOf<Int?>(null) } // 0 inicio, 1 fin
    var pickApps by remember { mutableStateOf(false) }
    val lockedStrict = exists && initial.strict && Blocker.scheduleActive(initial)

    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(P.c.bg).systemBarsPadding().padding(20.dp)) {
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState())) {
                Text(if (exists) "Editar horario" else "Nuevo horario", style = MaterialTheme.typography.headlineMedium, color = P.c.text)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(s.name, { s = s.copy(name = it) }, Modifier.fillMaxWidth(), singleLine = true,
                    label = { Text("Nombre") }, placeholder = { Text("Ej. Noche sin pantallas") }, shape = RoundedCornerShape(16.dp))
                Spacer(Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Panel(Modifier.weight(1f), onClick = { pickTime = 0 }) {
                        Text("DESDE", style = MaterialTheme.typography.labelMedium, color = P.c.muted)
                        Text(fmtClock(s.startMin), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                    }
                    Panel(Modifier.weight(1f), onClick = { pickTime = 1 }) {
                        Text("HASTA", style = MaterialTheme.typography.labelMedium, color = P.c.muted)
                        Text(fmtClock(s.endMin), fontSize = 28.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text("Días", color = P.c.muted)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    (1..7).forEach { d ->
                        Chip(dayShort(d), d in s.days, { s = s.copy(days = if (d in s.days) s.days - d else s.days + d) }, Modifier.weight(1f))
                    }
                }
                Spacer(Modifier.height(16.dp))
                Panel(onClick = { pickApps = true }) {
                    Text("Apps bloqueadas", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                    Text(if (s.pkgs.isEmpty()) "Ninguna · toca para elegir" else s.pkgs.take(4).joinToString(", ") { Apps.label(ctx, it) } +
                        if (s.pkgs.size > 4) " y ${s.pkgs.size - 4} más" else "", color = P.c.muted)
                }
                Spacer(Modifier.height(12.dp))
                Panel {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Modo estricto", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                            Text("Sin «5 minutos más» y sin poder desactivarlo mientras está activo", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        }
                        Switch(s.strict, { s = s.copy(strict = it) }, enabled = !lockedStrict)
                    }
                }
                if (lockedStrict) {
                    Spacer(Modifier.height(10.dp))
                    Text("Este horario estricto está activo ahora: podrás cambiarlo cuando termine.", color = P.c.warn)
                }
            }
            PrimaryButton("Guardar", enabled = s.days.isNotEmpty() && s.pkgs.isNotEmpty() && !lockedStrict, onClick = {
                st.saveSchedule(s.copy(name = s.name.ifBlank { "Horario" })); Ui.bump(); onDismiss()
            })
            if (exists && !lockedStrict) GhostButton("Eliminar horario", { st.removeSchedule(s.id); Ui.bump(); onDismiss() })
            GhostButton("Cancelar", onDismiss)
        }
    }

    pickTime?.let { which ->
        val cur = if (which == 0) s.startMin else s.endMin
        val state = rememberTimePickerState(cur / 60, cur % 60, true)
        AlertDialog(
            onDismissRequest = { pickTime = null },
            containerColor = P.c.surface,
            text = { TimePicker(state) },
            confirmButton = {
                TextButton({
                    val m = state.hour * 60 + state.minute
                    s = if (which == 0) s.copy(startMin = m) else s.copy(endMin = m)
                    pickTime = null
                }) { Text("Aceptar", color = P.c.accent) }
            },
            dismissButton = { TextButton({ pickTime = null }) { Text("Cancelar", color = P.c.muted) } },
        )
    }
    if (pickApps) AppPickerDialog("Apps bloqueadas", s.pkgs, onDismiss = { pickApps = false }) { s = s.copy(pkgs = it); pickApps = false }
}
