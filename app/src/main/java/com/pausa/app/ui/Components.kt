package com.pausa.app.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.pausa.app.data.AppInfo
import com.pausa.app.data.Apps
import com.pausa.app.data.Celebration
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.random.Random

/**
 * Grupo de contenido. Por defecto va suelto sobre el fondo, separado por espacio; [box] le pone caja y se
 * reserva para lo que hay que ver aparte, como la sesión de enfoque.
 */
@Composable
fun Panel(
    modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, padding: Dp = 18.dp, box: Boolean = false,
    chevron: Boolean = onClick != null, content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(if (box) 24.dp else 14.dp)
    val m = modifier.fillMaxWidth().clip(shape)
        .let { if (box) it.background(P.c.surface) else it }
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .let { if (box) it.padding(padding) else it.heightIn(min = 48.dp).padding(vertical = 8.dp) }
    if (!chevron) Column(m, content = content)
    else Row(m, verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), content = content)
        Spacer(Modifier.width(12.dp))
        Glyph(com.pausa.app.R.drawable.g_chevron, 20.dp, P.c.muted)
    }
}

@Composable
fun SectionTitle(text: String, modifier: Modifier = Modifier, action: (@Composable () -> Unit)? = null) {
    Row(modifier.fillMaxWidth().padding(top = 28.dp, bottom = 8.dp).heightIn(min = 32.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(text, style = MaterialTheme.typography.titleLarge, color = P.c.text, modifier = Modifier.weight(1f).semantics { heading() })
        action?.invoke()
    }
}

/** Fila de datos: icono, nombre, explicación y el valor a la derecha. */
@Composable
fun FactRow(icon: Int, title: String, sub: String, value: String, valueColor: Color = P.c.text, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .heightIn(min = 60.dp).padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Glyph(icon, 26.dp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, color = P.c.text, style = MaterialTheme.typography.titleMedium)
            Text(sub, color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
        }
        Spacer(Modifier.width(12.dp))
        Text(value, color = valueColor, fontSize = 22.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun ProgressRing(progress: Float, color: Color, size: Dp, stroke: Dp, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit = {}) {
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), tween(900), label = "ring")
    val track = P.c.line
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val s = stroke.toPx()
            val d = this.size.minDimension - s
            val tl = Offset(s / 2, s / 2)
            drawArc(track, 0f, 360f, false, tl, Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
            if (anim > 0f) drawArc(color, -90f, 360f * anim, false, tl, Size(d, d), style = Stroke(s, cap = StrokeCap.Round))
        }
        content()
    }
}

@Composable
fun Bar(progress: Float, color: Color, modifier: Modifier = Modifier, height: Dp = 6.dp) {
    val anim by animateFloatAsState(progress.coerceIn(0f, 1f), tween(700), label = "bar")
    Box(modifier.fillMaxWidth().height(height).clip(CircleShape).background(P.c.line)) {
        if (anim > 0f) Box(Modifier.fillMaxWidth(anim).fillMaxHeight().clip(CircleShape).background(color))
    }
}

@Composable
fun AppIcon(pkg: String, size: Dp = 36.dp) {
    val ctx = LocalContext.current
    val bmp by produceState(initialValue = null as androidx.compose.ui.graphics.ImageBitmap?, pkg) {
        value = withContext(Dispatchers.IO) { Apps.icon(ctx, pkg) }
    }
    val b = bmp
    if (b != null) Image(b, null, Modifier.size(size).clip(RoundedCornerShape(size / 4)))
    else Box(Modifier.size(size).clip(RoundedCornerShape(size / 4)).background(P.c.surface2))
}

@Composable
fun StatTile(label: String, value: String, sub: String?, modifier: Modifier = Modifier, progress: Float? = null, color: Color = P.c.accent) {
    Column(
        modifier.padding(vertical = 6.dp)
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = P.c.muted)
        Spacer(Modifier.height(2.dp))
        Text(value, fontSize = 26.sp, fontWeight = FontWeight.SemiBold, color = P.c.text)
        if (sub != null) Text(sub, style = MaterialTheme.typography.bodyMedium, color = P.c.muted, maxLines = 1)
        if (progress != null) { Spacer(Modifier.height(10.dp)); Bar(progress, color) }
    }
}

/** Gráfico de barras minimalista. */
@Composable
fun BarChart(
    values: List<Float>,
    labels: List<String>,
    modifier: Modifier = Modifier,
    selected: Int? = null,
    goal: Float? = null,
    height: Dp = 140.dp,
    labelEvery: Int = 1,
    onSelect: ((Int) -> Unit)? = null,
) {
    val max = maxOf(values.maxOrNull() ?: 0f, goal ?: 0f, 0.0001f)
    val accent = P.c.accent; val dim = P.c.muted.copy(alpha = 0.72f); val line = P.c.muted; val muted = P.c.muted
    Column(modifier) {
        Box(Modifier.fillMaxWidth().height(height)) {
            Row(Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(if (values.size > 12) 3.dp else 8.dp), verticalAlignment = Alignment.Bottom) {
                values.forEachIndexed { i, v ->
                    val frac by animateFloatAsState((v / max).coerceIn(0f, 1f), tween(600), label = "b$i")
                    val isSel = selected == null || selected == i
                    Box(
                        Modifier.weight(1f).fillMaxHeight()
                            .let { if (onSelect != null) it.clickable { onSelect(i) } else it },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Box(Modifier.fillMaxWidth().fillMaxHeight(maxOf(frac, 0.015f))
                            .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp, bottomStart = 2.dp, bottomEnd = 2.dp))
                            .background(if (isSel) accent else dim))
                    }
                }
            }
            if (goal != null && goal > 0f) {
                Canvas(Modifier.fillMaxSize()) {
                    val y = size.height * (1f - goal / max)
                    var x = 0f
                    while (x < size.width) {
                        drawLine(line, Offset(x, y), Offset(minOf(x + 8f, size.width), y), strokeWidth = 2f)
                        x += 16f
                    }
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(if (values.size > 12) 3.dp else 8.dp)) {
            labels.forEachIndexed { i, l ->
                Text(if (i % labelEvery == 0) l else "", Modifier.weight(1f), fontSize = 11.sp, color = if (selected == i) P.c.text else muted, textAlign = TextAlign.Center, maxLines = 1)
            }
        }
    }
}

@Composable
fun AppRow(pkg: String, title: String, sub: String, progress: Float?, right: String?, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
            .padding(vertical = 8.dp, horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIcon(pkg, 38.dp)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = P.c.text, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                if (right != null) Text(right, style = MaterialTheme.typography.bodyMedium, color = P.c.text)
            }
            Text(sub, style = MaterialTheme.typography.bodyMedium, color = P.c.muted, maxLines = 1)
            if (progress != null) { Spacer(Modifier.height(6.dp)); Bar(progress, P.c.accent, height = 4.dp) }
        }
    }
}

@Composable
fun Chip(text: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, tight: Dp = 14.dp) {
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).heightIn(min = 44.dp)
            .background(if (selected) P.c.accent else P.c.surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = tight, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(text, color = if (selected) P.c.onAccent else P.c.text, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
    }
}

@Composable
fun PrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, color: Color = P.c.accent) {
    Button(
        onClick, modifier.fillMaxWidth().height(54.dp), enabled = enabled,
        shape = RoundedCornerShape(18.dp),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = P.c.onAccent)
    ) { Text(text, fontSize = 16.sp, fontWeight = FontWeight.SemiBold) }
}

@Composable
fun GhostButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    TextButton(onClick, modifier.fillMaxWidth().height(50.dp), shape = RoundedCornerShape(18.dp)) {
        Text(text, color = P.c.muted, fontSize = 15.sp)
    }
}

/** Selector de apps (multi). */
@Composable
fun AppPickerDialog(title: String, initial: Set<String>, single: Boolean = false, onDismiss: () -> Unit, onDone: (Set<String>) -> Unit) {
    val ctx = LocalContext.current
    val apps by produceState(initialValue = emptyList<AppInfo>()) { value = withContext(Dispatchers.IO) { Apps.launchable(ctx) } }
    var sel by remember { mutableStateOf(initial) }
    var q by remember { mutableStateOf("") }
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(P.c.bg).padding(20.dp).systemBarsPadding()) {
            Text(title, style = MaterialTheme.typography.headlineMedium, color = P.c.text)
            Spacer(Modifier.height(14.dp))
            OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Buscar") },
                leadingIcon = { Glyph(com.pausa.app.R.drawable.g_buscar, 22.dp, P.c.muted) }, singleLine = true, shape = RoundedCornerShape(16.dp))
            Spacer(Modifier.height(8.dp))
            val sorted = remember(apps, q) {
                apps.filter { q.isBlank() || it.label.contains(q, true) }
                    .sortedWith(compareByDescending<AppInfo> { it.pkg in initial }.thenByDescending { it.pkg in Apps.commonDistracting })
            }
            LazyColumn(Modifier.weight(1f)) {
                items(sorted, key = { it.pkg }) { a ->
                    val on = a.pkg in sel
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).clickable {
                            if (single) { onDone(setOf(a.pkg)); return@clickable }
                            sel = if (on) sel - a.pkg else sel + a.pkg
                        }.padding(vertical = 10.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AppIcon(a.pkg, 34.dp)
                        Spacer(Modifier.width(14.dp))
                        Text(a.label, Modifier.weight(1f), color = P.c.text, style = MaterialTheme.typography.bodyLarge)
                        if (!single) Box(
                            Modifier.size(24.dp).clip(CircleShape).background(if (on) P.c.accent else P.c.surface2),
                            contentAlignment = Alignment.Center
                        ) { if (on) Glyph(com.pausa.app.R.drawable.g_ok, 18.dp, P.c.onAccent) }
                    }
                }
            }
            if (!single) {
                Spacer(Modifier.height(10.dp))
                PrimaryButton(if (sel.isEmpty()) "Guardar sin apps" else "Guardar ${sel.size} ${if (sel.size == 1) "app" else "apps"}", { onDone(sel) })
            }
            GhostButton("Cancelar", onDismiss)
        }
    }
}

// ---------------- Felicitaciones con confeti ----------------

private class Piece(val x: Float, val delay: Float, val speed: Float, val drift: Float, val rot: Float, val color: Color, val w: Float)

@Composable
fun Confetti(modifier: Modifier = Modifier) {
    val colors = listOf(P.c.accent, P.c.warn, P.c.danger, Color(0xFF8FB8FF), Color(0xFFD9A6FF))
    val pieces = remember { List(90) { Piece(Random.nextFloat(), Random.nextFloat() * 0.35f, 0.6f + Random.nextFloat() * 0.6f, (Random.nextFloat() - 0.5f) * 0.3f, Random.nextFloat() * 360f, colors.random(), 6f + Random.nextFloat() * 8f) } }
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(3200, easing = LinearEasing)) }
    Canvas(modifier) {
        val time = t.value
        pieces.forEach { p ->
            val local = ((time - p.delay) / (1f - p.delay)).coerceIn(0f, 1f)
            if (local <= 0f) return@forEach
            val y = -20f + local * p.speed * size.height * 1.3f
            val x = (p.x + p.drift * local) * size.width
            val alpha = if (local > 0.8f) (1f - local) / 0.2f else 1f
            rotate(p.rot + local * 720f, Offset(x, y)) {
                drawRect(p.color.copy(alpha = alpha), Offset(x - p.w / 2, y - p.w / 4), Size(p.w, p.w / 2))
            }
        }
    }
}

@Composable
fun CelebrationDialog(c: Celebration, onDismiss: () -> Unit) {
    Dialog(onDismiss, DialogProperties(usePlatformDefaultWidth = false)) {
        Box(Modifier.fillMaxSize().background(P.c.bg.copy(alpha = 0.6f)).clickable(onClick = onDismiss), contentAlignment = Alignment.Center) {
            Column(
                Modifier.padding(28.dp).clip(RoundedCornerShape(28.dp)).background(P.c.surface).clickable(enabled = false) {}.padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Glyph(glyphOf(c.emoji), 72.dp, P.c.accent)
                Spacer(Modifier.height(12.dp))
                Text(c.title, style = MaterialTheme.typography.titleLarge, color = P.c.text, textAlign = TextAlign.Center)
                Spacer(Modifier.height(8.dp))
                Text(c.message, style = MaterialTheme.typography.bodyLarge, color = P.c.muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(22.dp))
                PrimaryButton("Seguir", onDismiss)
            }
            Confetti(Modifier.fillMaxSize())
        }
    }
}
