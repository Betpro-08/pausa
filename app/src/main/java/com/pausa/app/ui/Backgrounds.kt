package com.pausa.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.animation.core.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.lerp
import com.pausa.app.logic.BgDef
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Tiempo en segundos que avanza con cada fotograma (solo si hace falta animar). */
@Composable
fun rememberFrameTime(animate: Boolean): State<Float> {
    if (!animate) return remember { mutableFloatStateOf(0f) }
    // Una transición infinita lineal: Compose la gestiona (y la pausa) como cualquier animación.
    val tr = rememberInfiniteTransition(label = "time")
    return tr.animateFloat(0f, 3600f, infiniteRepeatable(tween(3_600_000, easing = LinearEasing)), label = "t")
}

private fun frac(x: Float) = x - kotlin.math.floor(x)

/**
 * Fondo de la app: liso, degradado o animado.
 * En tema claro se aclaran los colores para que el texto siga leyéndose.
 */
@Composable
fun AppBackground(def: BgDef, modifier: Modifier = Modifier, dark: Boolean = true, animate: Boolean = true) {
    val moving = def.type != "solid" && def.type != "gradient"
    val time by rememberFrameTime(animate && moving)
    val light = LightPalette.bg
    fun tone(c: Int): Color = when { dark -> Color(c); Color(c) == DarkPalette.bg -> light; else -> lerp(Color(c), light, 0.94f) }
    fun ink(c: Int, a: Float): Color = Color(c).copy(alpha = if (dark) a else a * 0.55f)
    val base = tone(def.colors[0])
    val parts = def.colors.drop(1)
    val seed = def.type.hashCode()
    Canvas(modifier.clipToBounds()) {
        val w = size.width; val h = size.height
        val u = minOf(w, h) / 400f
        drawRect(base)
        val t = time
        when (def.type) {
            "gradient" -> drawRect(Brush.verticalGradient(listOf(tone(def.colors[0]), tone(def.colors.getOrElse(1) { def.colors[0] }))))
            "aurora" -> {
                parts.forEachIndexed { i, c ->
                    val path = Path()
                    val y0 = h * (0.18f + i * 0.09f)
                    path.moveTo(0f, y0)
                    var x = 0f
                    while (x <= w) {
                        val y = y0 + sin(x / w * 2 * PI.toFloat() * 1.3f + t * 0.5f + i * 1.7f) * h * 0.06f +
                            sin(x / w * 5f - t * 0.3f + i) * h * 0.02f
                        path.lineTo(x, y); x += w / 40f
                    }
                    path.lineTo(w, 0f); path.lineTo(0f, 0f); path.close()
                    val a = 0.18f + 0.08f * sin(t * 0.7f + i * 2f)
                    drawPath(path, Brush.verticalGradient(listOf(Color.Transparent, ink(c, a), Color.Transparent), 0f, y0 + h * 0.12f))
                }
            }
            "leaves", "petals" -> {
                val n = 18
                val rnd = Random(seed)
                repeat(n) { i ->
                    val sp = 0.035f + rnd.nextFloat() * 0.04f
                    val x0 = rnd.nextFloat()
                    val ph = rnd.nextFloat()
                    val sz = (8f + rnd.nextFloat() * 10f) * u
                    val c = parts[i % parts.size]
                    val y = frac(ph + t * sp) * (h + 80 * u) - 40 * u
                    val x = x0 * w + sin(t * 0.8f + i) * 30 * u + frac(ph + t * sp) * 60 * u
                    rotate(((t * 40f + i * 37f) % 360f), Offset(x, y)) {
                        if (def.type == "leaves") {
                            drawOval(ink(c, 0.55f), Offset(x - sz, y - sz * 0.45f), Size(sz * 2, sz * 0.9f))
                            drawLine(ink(c, 0.8f), Offset(x - sz, y), Offset(x + sz, y), 1.2f * u)
                        } else {
                            drawOval(ink(c, 0.5f), Offset(x - sz * 0.6f, y - sz * 0.4f), Size(sz * 1.2f, sz * 0.8f))
                        }
                    }
                }
            }
            "snow" -> {
                val rnd = Random(seed)
                repeat(70) { i ->
                    val layer = i % 3
                    val sp = 0.03f + layer * 0.025f
                    val x0 = rnd.nextFloat(); val ph = rnd.nextFloat()
                    val y = frac(ph + t * sp) * h
                    val x = frac(x0 + sin(t * 0.5f + i) * 0.01f) * w
                    drawCircle(ink(parts[0], 0.35f + layer * 0.2f), (1.2f + layer * 1.1f) * u, Offset(x, y))
                }
            }
            "rain" -> {
                val rnd = Random(seed)
                repeat(60) { i ->
                    val sp = 0.35f + rnd.nextFloat() * 0.25f
                    val x0 = rnd.nextFloat(); val ph = rnd.nextFloat()
                    val y = frac(ph + t * sp) * (h + 40 * u) - 20 * u
                    val x = x0 * w - y * 0.08f
                    val len = (12f + rnd.nextFloat() * 14f) * u
                    drawLine(ink(parts[0], 0.35f), Offset(x, y), Offset(x - len * 0.08f, y + len), 1.3f * u, StrokeCap.Round)
                }
            }
            "stars" -> {
                val rnd = Random(seed)
                repeat(90) { i ->
                    val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * h
                    val ph = rnd.nextFloat() * 6f
                    val a = 0.25f + 0.6f * (0.5f + 0.5f * sin(t * (1f + i % 3) + ph))
                    drawCircle(ink(parts[i % parts.size], a), (0.8f + (i % 4) * 0.5f) * u, Offset(x, y))
                }
                // Estrella fugaz cada ~7 s
                val k = t / 7f; val p = frac(k)
                if (p < 0.12f) {
                    val r2 = Random(k.toInt())
                    val sx = r2.nextFloat() * w * 0.7f + w * 0.2f; val sy = r2.nextFloat() * h * 0.4f
                    val q = p / 0.12f
                    val hx = sx - q * 220 * u; val hy = sy + q * 120 * u
                    drawLine(Brush.linearGradient(listOf(Color.Transparent, ink(parts[0], 0.9f)), Offset(hx + 70 * u, hy - 38 * u), Offset(hx, hy)),
                        Offset(hx + 70 * u, hy - 38 * u), Offset(hx, hy), 2f * u, StrokeCap.Round)
                }
            }
            "bubbles" -> {
                val rnd = Random(seed)
                repeat(26) { i ->
                    val sp = 0.03f + rnd.nextFloat() * 0.04f
                    val x0 = rnd.nextFloat(); val ph = rnd.nextFloat()
                    val r = (5f + rnd.nextFloat() * 16f) * u
                    val y = h + r - frac(ph + t * sp) * (h + 2 * r)
                    val x = x0 * w + sin(t * 1.2f + i) * 12 * u
                    drawCircle(ink(parts[0], 0.35f), r, Offset(x, y), style = Stroke(1.4f * u))
                    drawCircle(ink(parts[0], 0.08f), r, Offset(x, y))
                    drawCircle(ink(0xFFFFFFFF.toInt(), 0.4f), r * 0.2f, Offset(x - r * 0.35f, y - r * 0.35f))
                }
            }
            "fireflies" -> {
                val rnd = Random(seed)
                repeat(28) { i ->
                    val cx = rnd.nextFloat(); val cy = rnd.nextFloat()
                    val ph = rnd.nextFloat() * 10f
                    val x = cx * w + sin(t * 0.4f + ph) * 40 * u
                    val y = cy * h + cos(t * 0.33f + ph * 1.3f) * 30 * u
                    val a = (0.5f + 0.5f * sin(t * 1.6f + ph)).let { it * it }
                    drawCircle(Brush.radialGradient(listOf(ink(parts[0], 0.45f * a), Color.Transparent), Offset(x, y), 14 * u), 14 * u, Offset(x, y))
                    drawCircle(ink(parts[0], 0.9f * a), 2f * u, Offset(x, y))
                }
            }
            "circuit" -> drawCircuit(ink(parts[0], 0.16f), ink(parts[0], 0.95f), seed, t, u)
            "confetti" -> {
                val rnd = Random(seed)
                repeat(40) { i ->
                    val sp = 0.05f + rnd.nextFloat() * 0.05f
                    val x0 = rnd.nextFloat(); val ph = rnd.nextFloat()
                    val y = frac(ph + t * sp) * (h + 40 * u) - 20 * u
                    val x = x0 * w + sin(t * 2f + i) * 14 * u
                    val c = parts[i % parts.size]
                    val flip = abs(sin(t * 3f + i))
                    rotate(t * 90f + i * 30f, Offset(x, y)) {
                        drawRect(ink(c, 0.7f), Offset(x - 4 * u, y - 2.5f * u * flip), Size(8 * u, 5 * u * flip + 0.5f))
                    }
                }
            }
            "waves" -> {
                for (i in 0 until 4) {
                    val path = Path()
                    val y0 = h * (0.62f + i * 0.1f)
                    path.moveTo(0f, h)
                    var x = 0f
                    while (x <= w + 10) {
                        path.lineTo(x, y0 + sin(x / w * 2 * PI.toFloat() * (1.2f + i * 0.3f) + t * (0.6f + i * 0.2f) + i) * 14 * u)
                        x += w / 40f
                    }
                    path.lineTo(w, h); path.close()
                    drawPath(path, ink(parts[i % parts.size], 0.1f + i * 0.04f))
                }
            }
            "geo" -> {
                val rnd = Random(seed)
                repeat(14) { i ->
                    val sp = 0.012f + rnd.nextFloat() * 0.02f
                    val x0 = rnd.nextFloat(); val ph = rnd.nextFloat()
                    val r = (10f + rnd.nextFloat() * 20f) * u
                    val y = h + r - frac(ph + t * sp) * (h + 2 * r)
                    val x = x0 * w
                    val c = ink(parts[i % parts.size], 0.35f)
                    rotate(t * 20f * (if (i % 2 == 0) 1 else -1) + i * 40f, Offset(x, y)) {
                        when (i % 3) {
                            0 -> drawRect(c, Offset(x - r, y - r), Size(2 * r, 2 * r), style = Stroke(1.5f * u))
                            1 -> drawCircle(c, r, Offset(x, y), style = Stroke(1.5f * u))
                            else -> drawPath(Path().apply {
                                moveTo(x, y - r); lineTo(x + r * 0.87f, y + r / 2); lineTo(x - r * 0.87f, y + r / 2); close()
                            }, c, style = Stroke(1.5f * u))
                        }
                    }
                }
            }
            "matrix" -> {
                val col = 14 * u
                val cols = (w / col).toInt() + 1
                val rnd = Random(seed)
                for (i in 0 until cols) {
                    val sp = 0.08f + rnd.nextFloat() * 0.12f
                    val ph = rnd.nextFloat()
                    val headY = frac(ph + t * sp) * (h + 300 * u)
                    for (k in 0 until 14) {
                        val y = headY - k * col
                        if (y < -col || y > h) continue
                        val a = (1f - k / 14f) * (if (k == 0) 0.9f else 0.35f)
                        val bit = ((i * 31 + k * 17 + (t * 4).toInt()) % 3)
                        if (bit == 0) drawRect(ink(parts[0], a), Offset(i * col + col * 0.3f, y), Size(col * 0.4f, col * 0.7f))
                        else drawCircle(ink(parts[0], a), col * 0.18f, Offset(i * col + col * 0.5f, y + col * 0.35f))
                    }
                }
            }
            "galaxy" -> {
                val rnd = Random(seed)
                repeat(80) { i ->
                    val x = rnd.nextFloat() * w; val y = rnd.nextFloat() * h
                    val a = 0.2f + 0.5f * (0.5f + 0.5f * sin(t * (0.8f + i % 3) + i))
                    drawCircle(ink(0xFFFFFFFF.toInt(), a), (0.7f + (i % 3) * 0.5f) * u, Offset(x, y))
                }
                val cx = w * 0.5f; val cy = h * 0.42f
                drawCircle(Brush.radialGradient(listOf(ink(parts[0], 0.35f), Color.Transparent), Offset(cx, cy), 160 * u), 160 * u, Offset(cx, cy))
                val rot = t * 0.06f
                for (arm in 0 until 3) {
                    for (k in 0 until 90) {
                        val f = k / 90f
                        val ang = f * 7f + arm * 2.094f + rot
                        val r = f * 210 * u + 6 * u
                        val jitter = sin(k * 12.9898f + arm * 78.233f) * 10 * u * f
                        val px = cx + cos(ang) * (r + jitter); val py = cy + sin(ang) * (r + jitter) * 0.62f
                        val c = parts[(k / 6 + arm) % parts.size]
                        drawCircle(ink(c, 0.75f * (1f - f) + 0.15f), (2.4f - f * 1.4f) * u, Offset(px, py))
                    }
                }
                drawCircle(Brush.radialGradient(listOf(ink(0xFFFFF4D6.toInt(), 0.9f), Color.Transparent), Offset(cx, cy), 26 * u), 26 * u, Offset(cx, cy))
            }
            "hearts" -> {
                val rnd = Random(seed)
                repeat(18) { i ->
                    val sp = 0.025f + rnd.nextFloat() * 0.03f
                    val x0 = rnd.nextFloat(); val ph = rnd.nextFloat()
                    val r = (6f + rnd.nextFloat() * 8f) * u
                    val y = h + r - frac(ph + t * sp) * (h + 2 * r)
                    val x = x0 * w + sin(t + i) * 16 * u
                    drawHeart(ink(parts[i % parts.size], 0.4f), x, y, r)
                }
            }
        }
    }
}

private fun DrawScope.drawHeart(c: Color, x: Float, y: Float, r: Float) {
    drawPath(Path().apply {
        moveTo(x, y + r)
        cubicTo(x - r * 1.6f, y - r * 0.1f, x - r * 0.6f, y - r * 1.3f, x, y - r * 0.35f)
        cubicTo(x + r * 0.6f, y - r * 1.3f, x + r * 1.6f, y - r * 0.1f, x, y + r)
        close()
    }, c)
}

/** Circuito electrónico: pistas en ángulo recto con pulsos de luz que las recorren. */
private fun DrawScope.drawCircuit(lineC: Color, glow: Color, seed: Int, t: Float, u: Float) {
    val w = size.width; val h = size.height
    val g = 28f * u
    val rnd = Random(seed)
    val traces = 22
    repeat(traces) { i ->
        // Cada pista: 3-4 tramos horizontales/verticales/diagonales en rejilla
        val pts = ArrayList<Offset>()
        var x = (rnd.nextInt((w / g).toInt().coerceAtLeast(1)) * g)
        var y = (rnd.nextInt((h / g).toInt().coerceAtLeast(1)) * g)
        pts += Offset(x, y)
        repeat(3 + rnd.nextInt(2)) {
            val len = (2 + rnd.nextInt(5)) * g
            when (rnd.nextInt(4)) {
                0 -> x += len
                1 -> y += len
                2 -> { x += len * 0.5f; y += len * 0.5f }
                else -> y -= len
            }
            pts += Offset(x, y)
        }
        val path = Path().apply { moveTo(pts[0].x, pts[0].y); pts.drop(1).forEach { lineTo(it.x, it.y) } }
        drawPath(path, lineC, style = Stroke(1.6f * u))
        drawCircle(lineC, 3.5f * u, pts.first(), style = Stroke(1.6f * u))
        drawCircle(lineC, 3.5f * u, pts.last())
        // Pulso que recorre la pista
        val segs = pts.zipWithNext()
        val total = segs.sumOf { (a, b) -> (b - a).getDistance().toDouble() }.toFloat()
        val speed = 0.12f + (i % 5) * 0.03f
        val p = frac(t * speed + i * 0.37f) * total * 1.4f
        if (p <= total) {
            var acc = 0f
            for ((a, b) in segs) {
                val d = (b - a).getDistance()
                if (p <= acc + d) {
                    val q = (p - acc) / d
                    val pos = a + (b - a) * q
                    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = glow.alpha * 0.5f), Color.Transparent), pos, 12 * u), 12 * u, pos)
                    drawCircle(glow, 2.6f * u, pos)
                    break
                }
                acc += d
            }
        } else {
            // Al llegar, el nodo final parpadea
            val fade = 1f - (p - total) / (total * 0.4f)
            drawCircle(glow.copy(alpha = glow.alpha * fade.coerceIn(0f, 1f) * 0.7f), 4.5f * u, pts.last())
        }
    }
    // Chips
    repeat(4) {
        val cx = rnd.nextFloat() * w; val cy = rnd.nextFloat() * h
        translate(cx, cy) {
            drawRect(lineC, Offset(-18 * u, -12 * u), Size(36 * u, 24 * u), style = Stroke(1.6f * u))
            for (k in 0 until 4) {
                val px = -13.5f * u + k * 9 * u
                drawLine(lineC, Offset(px, -12 * u), Offset(px, -18 * u), 1.4f * u)
                drawLine(lineC, Offset(px, 12 * u), Offset(px, 18 * u), 1.4f * u)
            }
        }
    }
}
