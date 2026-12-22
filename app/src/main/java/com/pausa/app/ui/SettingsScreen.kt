package com.pausa.app.ui

import android.content.Intent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.selection.toggleable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pausa.app.data.Store
import com.pausa.app.logic.fmtDur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun SettingsScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    var name by remember { mutableStateOf(st.name) }
    var goal by remember { mutableFloatStateOf(st.goalMinutes.toFloat()) }
    var pickups by remember { mutableFloatStateOf(st.pickupGoal.toFloat()) }
    var confirmReset by remember { mutableStateOf(false) }
    val theme = remember(tick) { st.theme }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, top = 12.dp, bottom = LocalBarSpace.current)) {
        IconButton({ st.name = name.trim(); onBack() }) { Glyph(com.pausa.app.R.drawable.g_atras, desc = "Atrás") }
        Text("Ajustes", style = MaterialTheme.typography.headlineMedium, color = P.c.text)

        SectionTitle("Perfil")
        OutlinedTextField(name, { name = it; st.name = it.trim() }, Modifier.fillMaxWidth(), singleLine = true,
            label = { Text("Tu nombre") }, shape = RoundedCornerShape(16.dp))

        SectionTitle("Objetivos")
        Panel {
            Text("Tiempo de pantalla al día", color = P.c.muted)
            Text(fmtDur(goal.toLong() * 60_000L), style = MaterialTheme.typography.titleLarge, color = P.c.text)
            Slider(goal, { goal = (it / 15f).toInt() * 15f }, valueRange = 30f..480f,
                onValueChangeFinished = { st.goalMinutes = goal.toInt(); Ui.bump() })
            Spacer(Modifier.height(8.dp))
            Text("Desbloqueos al día", color = P.c.muted)
            Text("${pickups.toInt()}", style = MaterialTheme.typography.titleLarge, color = P.c.text)
            Slider(pickups, { pickups = (it / 5f).toInt() * 5f }, valueRange = 10f..200f,
                onValueChangeFinished = { st.pickupGoal = pickups.toInt(); Ui.bump() })
        }

        SectionTitle("Pantalla de aperturas")
        Panel {
            Text("Espera antes de poder entrar", color = P.c.text, style = MaterialTheme.typography.titleMedium)
            Text("Mientras esperas, ${st.petName} intenta convencerte de no abrir la app.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(10.dp))
            val wait = remember(tick) { st.gateWait }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0 to "No", 5 to "5 s", 10 to "10 s", 20 to "20 s", 30 to "30 s").forEach { (sec, lbl) ->
                    Chip(lbl, wait == sec, { st.gateWait = sec; Ui.bump() })
                }
            }
        }

        SectionTitle("Apariencia")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("Oscuro", theme == "dark", { st.theme = "dark"; Ui.bump() })
            Chip("Claro", theme == "light", { st.theme = "light"; Ui.bump() })
            Chip("Sistema", theme == "system", { st.theme = "system"; Ui.bump() })
        }

        SectionTitle("Notificaciones")
        Panel {
            SwitchRow("Avisos de tiempo", "Al llegar al 80 % y al 100 % de tu objetivo", remember(tick) { st.notifLimits }) { st.notifLimits = it; Ui.bump() }
            Spacer(Modifier.height(10.dp))
            SwitchRow("Resumen diario", "Cada noche, a partir de las 21:00", remember(tick) { st.notifDaily }) { st.notifDaily = it; Ui.bump() }
        }

        SectionTitle("Permisos")
        PermissionsBlock()

        SectionTitle("Compartir")
        Panel(onClick = {
            scope.launch {
                val text = withContext(Dispatchers.IO) { shareText(ctx) }
                ctx.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text), "Compartir progreso")
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }) {
            Text("Compartir mi progreso", color = P.c.text, style = MaterialTheme.typography.titleMedium)
            Text("Envía tu tiempo de hoy, tu racha y tu nivel a tus amigos", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
        }

        SectionTitle("Datos")
        Panel(onClick = { confirmReset = true }, chevron = false) {
            Text("Borrar todos los datos", color = P.c.danger, style = MaterialTheme.typography.titleMedium)
            Text("Puntos, rachas, logros, límites y horarios", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.height(18.dp))
        Text("Pausa 1.8.1. Tus datos no salen de este móvil.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.align(Alignment.CenterHorizontally))
        Spacer(Modifier.height(30.dp))
    }

    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        containerColor = P.c.surface,
        title = { Text("¿Borrar todo?", color = P.c.text) },
        text = { Text("Se perderán tus puntos, rachas, logros, límites y horarios. No se puede deshacer.", color = P.c.muted) },
        confirmButton = { TextButton({ st.resetAll(); confirmReset = false; Ui.bump(); onBack() }) { Text("Borrar", color = P.c.danger) } },
        dismissButton = { TextButton({ confirmReset = false }) { Text("Cancelar", color = P.c.accent) } },
    )
}

@Composable
fun SwitchRow(title: String, sub: String, value: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).toggleable(value, role = androidx.compose.ui.semantics.Role.Switch, onValueChange = onChange)
            .heightIn(min = 56.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).padding(end = 14.dp)) {
            Text(title, color = P.c.text, style = MaterialTheme.typography.titleMedium)
            Text(sub, color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
        }
        Switch(value, null)
    }
}

@Composable
private fun PermissionsBlock() {
    Column { PermissionsPageContentOnly() }
}

@Composable
private fun PermissionsPageContentOnly() {
    val ctx = LocalContext.current
    val tick = Ui.tick
    val usage = remember(tick) { Perms.usage(ctx) }
    val acc = remember(tick) { Perms.accessibility(ctx) }
    val notif = remember(tick) { Perms.notifications(ctx) }
    PermissionRow("Acceso al uso", "Medir tiempo, desbloqueos y aperturas", usage) { Perms.openUsage(ctx) }
    Spacer(Modifier.height(10.dp))
    PermissionRow("Notificaciones", "Avisos, resumen y felicitaciones", notif) { Perms.openAppDetails(ctx) }
    Spacer(Modifier.height(10.dp))
    PermissionRow("Accesibilidad", "Necesario para bloquear apps", acc) { Perms.openAccessibility(ctx) }
    if (!acc) { Spacer(Modifier.height(10.dp)); RestrictedHelp() }
}

