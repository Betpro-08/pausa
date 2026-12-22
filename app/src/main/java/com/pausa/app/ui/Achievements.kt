package com.pausa.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.border
import com.pausa.app.R
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.ChallengeProgress
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.dayShort
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDate

@Composable
fun AchievementsScreen() {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val points = remember(tick) { st.points }
    val lv = Gamification.level(points)
    val unlocked = remember(tick) { st.achievements }
    val active = remember(tick) { st.challenges }
    val progress by produceState<List<ChallengeProgress>>(emptyList(), tick) {
        value = withContext(Dispatchers.IO) { active.mapNotNull { Gamification.progress(ctx, it) } }
    }
    val last7 by produceState<List<Boolean?>>(List(7) { null }, tick) {
        value = withContext(Dispatchers.IO) {
            (7 downTo 1).map { i ->
                val d = LocalDate.now().minusDays(i.toLong())
                val s = UsageRepo.day(ctx, d)
                if (s.totalMs == 0L && s.pickups == 0) null else s.totalMs <= (st.dayGoal(d.toString()) ?: st.goalMs)
            }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = screenPadding()) {
        item {
            Text("Logros", style = MaterialTheme.typography.headlineMedium, color = P.c.text, modifier = Modifier.padding(top = 8.dp, bottom = 12.dp))
            Panel(padding = 22.dp) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProgressRing((points - lv.from).toFloat() / (lv.to - lv.from), P.c.accent, 84.dp, 8.dp) {
                        Text("${lv.n}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = P.c.text)
                    }
                    Spacer(Modifier.width(18.dp))
                    Column {
                        Text("Nivel ${lv.n}, ${lv.name.lowercase()}", style = MaterialTheme.typography.titleLarge, color = P.c.text)
                        Text("$points puntos", color = P.c.accent, fontWeight = FontWeight.Medium)
                        Text("Faltan ${lv.to - points} para el nivel ${lv.n + 1}", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Panel {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(R.drawable.g_fuego, 36.dp, if (st.streak > 0) P.c.accent else P.c.muted)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text("${st.streak} ${if (st.streak == 1) "día" else "días"} de racha", style = MaterialTheme.typography.titleLarge, color = P.c.text)
                        Text("Mejor racha: ${st.bestStreak} días", color = P.c.muted)
                    }
                }
                Spacer(Modifier.height(14.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    last7.forEachIndexed { i, ok ->
                        val d = LocalDate.now().minusDays((7 - i).toLong())
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Box(
                                Modifier.size(30.dp).clip(CircleShape).background(
                                    when (ok) { true -> P.c.accent; false -> P.c.danger.copy(alpha = 0.35f); null -> P.c.surface2 }
                                ), contentAlignment = Alignment.Center
                            ) { if (ok == true) Glyph(R.drawable.g_ok, 20.dp, P.c.onAccent, "Cumplido") else if (ok == false) Box(Modifier.size(10.dp, 3.dp).background(P.c.text)) }
                            Spacer(Modifier.height(4.dp))
                            Text(dayShort(d.dayOfWeek.value), fontSize = 13.sp, color = P.c.muted)
                        }
                    }
                }
            }
        }

        if (progress.isNotEmpty()) item { SectionTitle("Tus retos") }
        items(progress, key = { "a" + it.def.id }) { p ->
            Panel(Modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(glyphOf(p.def.emoji), 28.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(p.def.title, color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text(when (p.active.status) {
                            "done" -> "Superado, ${p.def.reward} puntos más"
                            "failed" -> "No superado esta vez"
                            else -> "${p.done} de ${p.target}, quedan ${p.daysLeft} días"
                        }, color = when (p.active.status) { "done" -> P.c.accent; "failed" -> P.c.danger; else -> P.c.muted },
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    when (p.active.status) {
                        "running" -> TextButton({ Gamification.abandonChallenge(ctx, p.def.id); Ui.bump() }) { Text("Dejar", color = P.c.muted) }
                        "failed" -> TextButton({ Gamification.startChallenge(ctx, p.def.id); Ui.bump() }) { Text("Reintentar", color = P.c.accent) }
                        else -> TextButton({ Gamification.abandonChallenge(ctx, p.def.id); Ui.bump() }) { Text("Quitar", color = P.c.muted) }
                    }
                }
                Spacer(Modifier.height(10.dp))
                Bar(p.done.toFloat() / p.target, if (p.active.status == "failed") P.c.danger else P.c.accent)
            }
        }

        val available = Gamification.challengeDefs.filter { d -> active.none { it.id == d.id } }
        if (available.isNotEmpty()) item { SectionTitle("Retos disponibles") }
        items(available, key = { "c" + it.id }) { d ->
            Panel(Modifier) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Glyph(glyphOf(d.emoji), 28.dp)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(d.title, color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text("${d.desc}. Da ${d.reward} puntos", color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                    }
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.clip(RoundedCornerShape(14.dp)).background(P.c.surface2)) {
                        TextButton({ Gamification.startChallenge(ctx, d.id); Ui.bump() }) {
                            Text("Unirme", color = P.c.text, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item { SectionTitle("Medallas, ${unlocked.size} de ${Gamification.achievements.size}") }
        items(Gamification.achievements.chunked(3), key = { it.first().id }) { row ->
            Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                row.forEach { a ->
                    val on = a.id in unlocked
                    Column(
                        Modifier.weight(1f).padding(vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // conseguida: disco relleno; pendiente: solo el contorno
                        Box(Modifier.size(64.dp).clip(CircleShape).then(if (on) Modifier.background(P.c.accent) else Modifier.border(1.5.dp, P.c.muted.copy(alpha = 0.6f), CircleShape)), contentAlignment = Alignment.Center) {
                            Glyph(glyphOf(a.emoji), 30.dp, if (on) P.c.onAccent else P.c.muted, if (on) "Conseguida" else "Pendiente")
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(a.title, color = if (on) P.c.text else P.c.muted, fontSize = 14.sp, lineHeight = 17.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center)
                        Text(a.desc, color = P.c.muted, fontSize = 12.sp, textAlign = TextAlign.Center, lineHeight = 15.sp)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        item { Spacer(Modifier.height(24.dp)) }
    }
}
