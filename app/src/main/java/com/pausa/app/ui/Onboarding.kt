package com.pausa.app.ui

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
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
import com.pausa.app.data.Apps
import com.pausa.app.data.Store
import com.pausa.app.logic.fmtDur
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun Onboarding(onDone: () -> Unit) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    var page by remember { mutableIntStateOf(0) }
    var name by remember { mutableStateOf(st.name) }
    var goal by remember { mutableFloatStateOf(st.goalMinutes.toFloat()) }
    var pickups by remember { mutableFloatStateOf(st.pickupGoal.toFloat()) }
    var picker by remember { mutableStateOf(false) }
    var distracting by remember { mutableStateOf(st.distracting) }

    LaunchedEffect(Unit) {
        if (distracting.isEmpty()) {
            val installed = withContext(Dispatchers.IO) { Apps.launchable(ctx).map { it.pkg }.toSet() }
            distracting = Apps.commonDistracting.filter { it in installed }.toSet()
        }
    }

    Column(Modifier.fillMaxSize().systemBarsPadding().padding(24.dp)) {
        // Indicador de páginas
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            repeat(4) { i ->
                Box(Modifier.weight(1f).height(4.dp).clip(CircleShape).background(if (i <= page) P.c.accent else P.c.surface2))
            }
        }
        AnimatedContent(page, Modifier.weight(1f), transitionSpec = { fadeIn() togetherWith fadeOut() }, label = "ob") { pg ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 32.dp)) {
                when (pg) {
                    0 -> {
                        ProgressRing(0.72f, P.c.accent, 120.dp, 10.dp) {
                            Text("II", fontSize = 34.sp, fontWeight = FontWeight.Bold, color = P.c.accent)
                        }
                        Spacer(Modifier.height(32.dp))
                        Text("Pausa", style = MaterialTheme.typography.displayLarge, color = P.c.text)
                        Spacer(Modifier.height(8.dp))
                        Text("Menos pantalla, más vida. Mide tu tiempo, pon límites y celebra cada día que lo consigues.",
                            style = MaterialTheme.typography.bodyLarge, color = P.c.muted)
                        Spacer(Modifier.height(32.dp))
                        Text("¿Cómo te llamas?", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(name, { name = it }, Modifier.fillMaxWidth(), singleLine = true,
                            placeholder = { Text("Tu nombre") }, shape = RoundedCornerShape(16.dp))
                    }
                    1 -> {
                        Text("Tu objetivo diario", style = MaterialTheme.typography.headlineMedium, color = P.c.text)
                        Spacer(Modifier.height(8.dp))
                        Text("¿Cuánto tiempo de pantalla quieres como máximo al día? Si lo cumples, sumas puntos y alargas tu racha.",
                            color = P.c.muted, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(36.dp))
                        Text(fmtDur(goal.toLong() * 60_000L), style = MaterialTheme.typography.displayLarge, color = P.c.accent)
                        Slider(goal, { goal = (it / 15f).toInt() * 15f }, valueRange = 30f..480f)
                        Spacer(Modifier.height(28.dp))
                        Text("Desbloqueos al día", style = MaterialTheme.typography.titleMedium, color = P.c.text)
                        Text("Cuántas veces quieres coger el móvil como mucho.", color = P.c.muted)
                        Spacer(Modifier.height(10.dp))
                        Text("${pickups.toInt()}", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = P.c.accent)
                        Slider(pickups, { pickups = (it / 5f).toInt() * 5f }, valueRange = 10f..200f)
                    }
                    2 -> PermissionsPage()
                    else -> {
                        Text("Apps que te distraen", style = MaterialTheme.typography.headlineMedium, color = P.c.text)
                        Spacer(Modifier.height(8.dp))
                        Text("Estas apps se bloquearán en tus sesiones de enfoque. Puedes cambiarlas cuando quieras.",
                            color = P.c.muted, style = MaterialTheme.typography.bodyLarge)
                        Spacer(Modifier.height(20.dp))
                        Panel(onClick = { picker = true }) {
                            if (distracting.isEmpty()) Text("Ninguna seleccionada · toca para elegir", color = P.c.muted)
                            distracting.take(8).forEach { pkg ->
                                Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    AppIcon(pkg, 30.dp); Spacer(Modifier.width(12.dp))
                                    Text(Apps.label(ctx, pkg), color = P.c.text)
                                }
                            }
                            if (distracting.size > 8) Text("y ${distracting.size - 8} más", color = P.c.muted)
                            Spacer(Modifier.height(6.dp))
                            Text("Editar selección", color = P.c.accent, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }
        val usageOk = remember(Ui.tick) { Perms.usage(ctx) }
        PrimaryButton(
            when (page) { 3 -> "Empezar"; 2 -> if (usageOk) "Continuar" else "Continuar sin permiso"; else -> "Continuar" },
            onClick = {
                when (page) {
                    0 -> st.name = name.trim()
                    1 -> { st.goalMinutes = goal.toInt(); st.pickupGoal = pickups.toInt() }
                    3 -> { st.distracting = distracting; onDone(); return@PrimaryButton }
                }
                page++
            }
        )
        if (page > 0) GhostButton("Atrás", { page-- })
    }

    if (picker) AppPickerDialog("Apps que te distraen", distracting, onDismiss = { picker = false }) {
        distracting = it; picker = false
    }
}

@Composable
fun PermissionsPage() {
    val ctx = LocalContext.current
    val tick = Ui.tick
    val usage = remember(tick) { Perms.usage(ctx) }
    val acc = remember(tick) { Perms.accessibility(ctx) }
    var notif by remember(tick) { mutableStateOf(Perms.notifications(ctx)) }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { notif = it; Ui.bump() }

    Text("Permisos", style = MaterialTheme.typography.headlineMedium, color = P.c.text)
    Spacer(Modifier.height(8.dp))
    Text("Pausa funciona entera en tu móvil. Ningún dato sale de él.", color = P.c.muted, style = MaterialTheme.typography.bodyLarge)
    Spacer(Modifier.height(20.dp))
    PermissionRow("Acceso al uso", "Para medir tu tiempo de pantalla, desbloqueos y aperturas. Busca «Pausa» en la lista y actívalo.", usage) { Perms.openUsage(ctx) }
    Spacer(Modifier.height(12.dp))
    PermissionRow("Notificaciones", "Para avisarte de tus límites, enviarte el resumen diario y felicitarte.", notif) {
        if (Build.VERSION.SDK_INT >= 33) launcher.launch(Manifest.permission.POST_NOTIFICATIONS) else Perms.openAppDetails(ctx)
    }
    Spacer(Modifier.height(12.dp))
    PermissionRow("Bloqueo de apps (accesibilidad)", "Para bloquear apps cuando superas un límite, en un horario o durante el enfoque. Ve a Apps instaladas → Pausa y actívalo.", acc) { Perms.openAccessibility(ctx) }
    if (!acc) {
        Spacer(Modifier.height(12.dp))
        RestrictedHelp()
    }
}

@Composable
fun RestrictedHelp() {
    val ctx = LocalContext.current
    var open by remember { mutableStateOf(false) }
    Panel(onClick = { open = !open }) {
        Text("¿Sale «Ajuste restringido» o no te deja activarlo?", color = P.c.warn, fontWeight = FontWeight.Medium)
        if (open) {
            Spacer(Modifier.height(8.dp))
            Text("Android protege la accesibilidad en las apps instaladas fuera de la Play Store. Para permitirlo:\n\n" +
                "1. Intenta activarlo una vez en Accesibilidad (saldrá el aviso).\n" +
                "2. Pulsa el botón de abajo para abrir la info de Pausa.\n" +
                "3. Toca ⋮ (arriba a la derecha) → «Permitir ajustes restringidos».\n" +
                "4. Vuelve a Accesibilidad y activa Pausa.", color = P.c.muted)
            Spacer(Modifier.height(12.dp))
            PrimaryButton("Abrir info de Pausa", { Perms.openAppDetails(ctx) })
        } else {
            Text("Toca para ver cómo solucionarlo", color = P.c.muted)
        }
    }
}

@Composable
fun PermissionRow(title: String, desc: String, granted: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.c.surface)
            .clickable(enabled = !granted, onClick = onClick).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, color = P.c.text, style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(4.dp))
            Text(desc, color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(12.dp))
        if (granted) Box(Modifier.size(30.dp).clip(CircleShape).background(P.c.accent), contentAlignment = Alignment.Center) {
            Icon(Icons.Default.Check, null, tint = P.c.onAccent, modifier = Modifier.size(18.dp))
        } else Text("Activar", color = P.c.accent, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
    }
}
