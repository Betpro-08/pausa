package com.pausa.app.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.PI
import kotlin.math.sin

/** Piezas nuevas de cabeza, cara y cuello. Cada una va en su sitio para poder combinarlas. */
object WearPainter {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val TAU = (2 * PI).toFloat()
    private fun argb(a: Int, c: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
    private fun fill(c: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = c }
    private fun stroke(c: Int, w: Float) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = c }

    /** Objetos con forma de anillo alrededor de la cabeza: su mitad de atrás va detrás de las orejas y la cabeza. */
    val rings = setOf("orbita", "aureola", "halo_fuego")

    /**
     * Dibuja la mitad de atrás (front = false, antes de orejas y cuerpo) o la de delante (front = true)
     * de un objeto en anillo. En la elipse, sin(a) < 0 es la parte de arriba, que queda más lejos.
     */
    fun ring(c: Canvas, s: Float, id: String, top: Float, t: Float, front: Boolean): Boolean {
        val start = if (front) 0f else 180f
        fun isFront(a: Float) = sin(a) >= 0f
        when (id) {
            "orbita" -> {
                val hx = 0.5f * s; val hy = top + 0.02f * s
                val rx = 0.34f * s; val ry = 0.07f * s
                stroke(argb(110, 0xFF9FE8FF.toInt()), 0.008f * s)
                c.drawArc(RectF(hx - rx, hy - ry, hx + rx, hy + ry), start, 180f, false, p)
                val a = t * TAU * 2
                if (isFront(a) == front) {
                    val px = hx + kotlin.math.cos(a) * rx; val py = hy + sin(a) * ry
                    p.style = Paint.Style.FILL; p.color = Color.WHITE
                    p.shader = android.graphics.RadialGradient(px - 0.01f * s, py - 0.01f * s, 0.035f * s, 0xFFFFC2E2.toInt(), 0xFFB14FD6.toInt(), Shader.TileMode.CLAMP)
                    c.drawCircle(px, py, 0.03f * s, p); p.shader = null
                    stroke(argb(200, 0xFFFFE08A.toInt()), 0.007f * s)
                    c.drawOval(RectF(px - 0.05f * s, py - 0.012f * s, px + 0.05f * s, py + 0.012f * s), p)
                }
            }
            "aureola" -> {
                val dy = sin(t * TAU * 2) * 0.012f * s
                val glow = 0.5f + 0.5f * sin(t * TAU * 3)
                val r = RectF(0.3f * s, top - 0.13f * s + dy, 0.7f * s, top - 0.04f * s + dy)
                stroke(Color.argb((50 + 90 * glow).toInt(), 255, 236, 150), (0.022f + 0.012f * glow) * s); p.strokeCap = Paint.Cap.BUTT
                c.drawArc(r, start, 180f, false, p)
                stroke(0xFFF7DE7A.toInt(), 0.014f * s); p.strokeCap = Paint.Cap.BUTT
                c.drawArc(r, start, 180f, false, p)
            }
            "halo_fuego" -> {
                val cx = 0.5f * s; val hy = top - 0.07f * s
                stroke(Color.argb(200, 255, 170, 60), 0.014f * s); p.strokeCap = Paint.Cap.BUTT
                c.drawArc(RectF(cx - 0.2f * s, hy - 0.04f * s, cx + 0.2f * s, hy + 0.04f * s), start, 180f, false, p)
                // Primero las llamas de más atrás para que las de delante las tapen
                val order = (0 until 9).sortedBy { sin(it / 9f * TAU) }
                for (i in order) {
                    val a = i / 9f * TAU
                    if (isFront(a) != front) continue
                    val fx = cx + kotlin.math.cos(a) * 0.2f * s
                    val fy = hy + sin(a) * 0.04f * s
                    val h = (0.06f + 0.03f * sin(t * TAU * 6f + i * 1.3f)) * s
                    val w = 0.03f * s
                    p.style = Paint.Style.FILL; p.color = Color.WHITE
                    p.shader = LinearGradient(0f, fy - h, 0f, fy, 0xFFFFF1A6.toInt(), 0xFFFF5A1F.toInt(), Shader.TileMode.CLAMP)
                    c.drawPath(Path().apply {
                        moveTo(fx - w, fy); quadTo(fx - w, fy - h * 0.5f, fx, fy - h); quadTo(fx + w, fy - h * 0.5f, fx + w, fy); close()
                    }, p)
                    p.shader = null
                }
            }
            else -> return false
        }
        p.shader = null
        return true
    }

    /** Devuelve false si el id no es una de estas piezas. */
    fun draw(c: Canvas, s: Float, id: String, top: Float, cy: Float, eyeY: Float, ex: FloatArray, t: Float): Boolean {
        if (ring(c, s, id, top, t, front = true)) return true
        val ny = cy + 0.13f * s // línea del cuello
        // Punto de la curva del cuello (f de 0 a 1, de izquierda a derecha)
        fun neckAt(f: Float, dip: Float = 0.07f): Pair<Float, Float> {
            val x0 = 0.22f * s; val x1 = 0.78f * s; val y0 = ny - 0.03f * s; val cyy = ny + dip * s
            val u = 1 - f
            return (u * u * x0 + 2 * u * f * 0.5f * s + f * f * x1) to (u * u * y0 + 2 * u * f * cyy + f * f * y0)
        }
        when (id) {
            // ---------- Cabeza ----------
            "gorra" -> {
                val col = 0xFF3F7BE0.toInt()
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0f, top - 0.1f * s, 0f, top + 0.06f * s, blend(col, Color.WHITE, 0.2f), blend(col, Color.BLACK, 0.2f), Shader.TileMode.CLAMP)
                c.drawArc(RectF(0.27f * s, top - 0.1f * s, 0.73f * s, top + 0.16f * s), 180f, 180f, true, p); p.shader = null
                fill(blend(col, Color.BLACK, 0.3f))
                c.drawPath(Path().apply {
                    moveTo(0.3f * s, top + 0.03f * s); quadTo(0.6f * s, top + 0.01f * s, 0.9f * s, top + 0.05f * s)
                    quadTo(0.86f * s, top + 0.09f * s, 0.6f * s, top + 0.075f * s); quadTo(0.42f * s, top + 0.07f * s, 0.3f * s, top + 0.05f * s); close()
                }, p)
                stroke(argb(90, Color.WHITE), 0.008f * s)
                c.drawLine(0.5f * s, top - 0.1f * s, 0.5f * s, top + 0.03f * s, p)
                fill(Color.WHITE); c.drawCircle(0.5f * s, top - 0.1f * s, 0.016f * s, p)
                fill(0xFFF2D06B.toInt()); c.drawCircle(0.42f * s, top - 0.02f * s, 0.022f * s, p)
            }
            "boina" -> {
                val col = 0xFFB0304A.toInt()
                c.save(); c.rotate(-9f, 0.5f * s, top)
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0f, top - 0.09f * s, 0f, top + 0.05f * s, blend(col, Color.WHITE, 0.18f), blend(col, Color.BLACK, 0.25f), Shader.TileMode.CLAMP)
                c.drawOval(RectF(0.24f * s, top - 0.09f * s, 0.8f * s, top + 0.05f * s), p); p.shader = null
                fill(blend(col, Color.BLACK, 0.35f))
                c.drawRoundRect(RectF(0.32f * s, top + 0.02f * s, 0.68f * s, top + 0.055f * s), 0.02f * s, 0.02f * s, p)
                stroke(blend(col, Color.BLACK, 0.4f), 0.014f * s)
                c.drawLine(0.52f * s, top - 0.09f * s, 0.54f * s, top - 0.125f * s, p)
                c.restore()
            }

            // ---------- Cara ----------
            "pecas" -> {
                fill(argb(150, 0xFFB86F45.toInt()))
                for ((i, x) in ex.withIndex()) {
                    val side = if (i == 0) -1 else 1
                    val bx = x + side * 0.05f * s; val by = eyeY + 0.07f * s
                    c.drawCircle(bx - 0.022f * s, by, 0.008f * s, p)
                    c.drawCircle(bx, by + 0.012f * s, 0.009f * s, p)
                    c.drawCircle(bx + 0.022f * s, by - 0.002f * s, 0.007f * s, p)
                }
            }
            "gafas_sol" -> {
                for (x in ex) {
                    val r = RectF(x - 0.08f * s, eyeY - 0.055f * s, x + 0.08f * s, eyeY + 0.06f * s)
                    p.style = Paint.Style.FILL; p.color = Color.WHITE
                    p.shader = LinearGradient(0f, r.top, 0f, r.bottom, 0xFF3A3550.toInt(), 0xFF101016.toInt(), Shader.TileMode.CLAMP)
                    c.drawRoundRect(r, 0.035f * s, 0.035f * s, p); p.shader = null
                    stroke(0xFF15171B.toInt(), 0.012f * s); c.drawRoundRect(r, 0.035f * s, 0.035f * s, p)
                    stroke(argb(170, Color.WHITE), 0.01f * s)
                    c.drawLine(x - 0.05f * s, eyeY - 0.03f * s, x - 0.025f * s, eyeY - 0.03f * s, p)
                }
                stroke(0xFF15171B.toInt(), 0.014f * s)
                c.drawLine(ex[0] + 0.08f * s, eyeY - 0.03f * s, ex[1] - 0.08f * s, eyeY - 0.03f * s, p)
                c.drawLine(ex[0] - 0.08f * s, eyeY - 0.03f * s, 0.16f * s, eyeY - 0.045f * s, p)
                c.drawLine(ex[1] + 0.08f * s, eyeY - 0.03f * s, 0.84f * s, eyeY - 0.045f * s, p)
            }
            "gafas_corazon" -> {
                for (x in ex) {
                    val w = 0.085f * s; val y = eyeY - 0.03f * s
                    val heart = Path().apply {
                        moveTo(x, eyeY + 0.065f * s)
                        cubicTo(x - w * 1.25f, y + 0.02f * s, x - w * 0.85f, y - 0.065f * s, x, y - 0.012f * s)
                        cubicTo(x + w * 0.85f, y - 0.065f * s, x + w * 1.25f, y + 0.02f * s, x, eyeY + 0.065f * s); close()
                    }
                    fill(argb(150, 0xFFFF5E8A.toInt())); c.drawPath(heart, p)
                    stroke(0xFFE03C6C.toInt(), 0.013f * s); c.drawPath(heart, p)
                    fill(argb(170, Color.WHITE)); c.drawCircle(x - 0.035f * s, y + 0.0f * s, 0.01f * s, p)
                }
                stroke(0xFFE03C6C.toInt(), 0.013f * s)
                c.drawLine(ex[0] + 0.05f * s, eyeY - 0.04f * s, ex[1] - 0.05f * s, eyeY - 0.04f * s, p)
            }
            "monoculo" -> {
                val x = ex[1]; val r = 0.072f * s
                fill(argb(55, 0xFFDDEEFF.toInt())); c.drawCircle(x, eyeY, r, p)
                stroke(0xFFD9A63A.toInt(), 0.014f * s); c.drawCircle(x, eyeY, r, p)
                stroke(argb(150, Color.WHITE), 0.008f * s)
                c.drawArc(RectF(x - r * 0.7f, eyeY - r * 0.7f, x + r * 0.7f, eyeY + r * 0.7f), 200f, 60f, false, p)
                // Cadenita
                stroke(0xFFD9A63A.toInt(), 0.006f * s)
                c.drawPath(Path().apply { moveTo(x + r * 0.7f, eyeY + r * 0.7f); quadTo(x + 0.13f * s, eyeY + 0.2f * s, x + 0.04f * s, ny + 0.02f * s) }, p)
            }
            "visor" -> {
                val r = RectF(0.2f * s, eyeY - 0.06f * s, 0.8f * s, eyeY + 0.06f * s)
                val off = t * 0.6f * s
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(r.left + off, 0f, r.left + off + 0.6f * s,
                    0f, intArrayOf(argb(170, 0xFF3BF0C8.toInt()), argb(170, 0xFF5B8CFF.toInt()), argb(170, 0xFFFF5EC8.toInt()), argb(170, 0xFF3BF0C8.toInt())), null, Shader.TileMode.MIRROR)
                c.drawRoundRect(r, 0.06f * s, 0.06f * s, p); p.shader = null
                stroke(0xFF20242C.toInt(), 0.016f * s); c.drawRoundRect(r, 0.06f * s, 0.06f * s, p)
                // Línea que escanea
                val sy = r.top + (0.5f + 0.5f * sin(t * TAU * 2)) * r.height()
                stroke(argb(220, Color.WHITE), 0.008f * s); c.drawLine(r.left + 0.03f * s, sy, r.right - 0.03f * s, sy, p)
            }

            // ---------- Cuello ----------
            "bandana" -> {
                val col = 0xFFE5484D.toInt()
                fill(col)
                c.drawPath(Path().apply {
                    val (ax, ay) = neckAt(0f); val (bx, by) = neckAt(1f)
                    moveTo(ax, ay); quadTo(0.5f * s, ny + 0.07f * s, bx, by)
                    lineTo(0.56f * s, ny + 0.1f * s); quadTo(0.5f * s, ny + 0.17f * s, 0.44f * s, ny + 0.1f * s); close()
                }, p)
                fill(argb(220, Color.WHITE))
                listOf(0.4f to 0.05f, 0.5f to 0.1f, 0.6f to 0.05f, 0.3f to 0.02f, 0.7f to 0.02f, 0.5f to 0.035f).forEach { (x, y) -> c.drawCircle(x * s, ny + y * s, 0.009f * s, p) }
            }
            "corbata" -> {
                val col = 0xFF2F4FA8.toInt()
                stroke(Color.WHITE, 0.025f * s)
                c.drawPath(Path().apply { val (ax, ay) = neckAt(0.15f); val (bx, by) = neckAt(0.85f); moveTo(ax, ay); quadTo(0.5f * s, ny + 0.06f * s, bx, by) }, p)
                fill(col)
                c.drawPath(Path().apply {
                    moveTo(0.47f * s, ny + 0.02f * s); lineTo(0.53f * s, ny + 0.02f * s); lineTo(0.545f * s, ny + 0.05f * s); lineTo(0.455f * s, ny + 0.05f * s); close()
                }, p)
                c.drawPath(Path().apply {
                    moveTo(0.46f * s, ny + 0.055f * s); lineTo(0.54f * s, ny + 0.055f * s); lineTo(0.565f * s, ny + 0.17f * s)
                    lineTo(0.5f * s, ny + 0.215f * s); lineTo(0.435f * s, ny + 0.17f * s); close()
                }, p)
                stroke(0xFFF2D06B.toInt(), 0.01f * s)
                c.drawLine(0.455f * s, ny + 0.1f * s, 0.55f * s, ny + 0.08f * s, p)
                c.drawLine(0.445f * s, ny + 0.15f * s, 0.56f * s, ny + 0.13f * s, p)
            }
            "cascabel" -> {
                stroke(0xFFE5484D.toInt(), 0.03f * s)
                c.drawPath(Path().apply { val (ax, ay) = neckAt(0f); val (bx, by) = neckAt(1f); moveTo(ax, ay); quadTo(0.5f * s, ny + 0.07f * s, bx, by) }, p)
                val bx = 0.5f * s; val by = ny + 0.065f * s; val r = 0.036f * s
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = android.graphics.RadialGradient(bx - r * 0.35f, by - r * 0.35f, r * 1.3f, 0xFFFFF1B0.toInt(), 0xFFC9961E.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(bx, by, r, p); p.shader = null
                stroke(0xFF8A6210.toInt(), 0.007f * s)
                c.drawLine(bx - r * 0.8f, by - r * 0.05f, bx + r * 0.8f, by - r * 0.05f, p)
                fill(0xFF5A3F08.toInt()); c.drawCircle(bx, by + r * 0.4f, r * 0.17f, p)
                c.drawRect(bx - r * 0.06f, by + r * 0.4f, bx + r * 0.06f, by + r * 0.85f, p)
            }
            "collar_perlas" -> {
                val n = 11
                for (i in 0 until n) {
                    val (x, y) = neckAt(0.04f + i / (n - 1f) * 0.92f, 0.09f)
                    val r = (if (i == n / 2) 0.024f else 0.018f) * s
                    p.style = Paint.Style.FILL; p.color = Color.WHITE
                    p.shader = android.graphics.RadialGradient(x - r * 0.4f, y - r * 0.4f, r * 1.4f, Color.WHITE, 0xFFD8D0E0.toInt(), Shader.TileMode.CLAMP)
                    c.drawCircle(x, y, r, p); p.shader = null
                }
            }
            "collar_flores" -> {
                val cols = intArrayOf(0xFFFF8FB1.toInt(), 0xFFFFD166.toInt(), 0xFFB79CF2.toInt(), 0xFF7FDBDA.toInt())
                val n = 8
                for (i in 0 until n) {
                    val (x, y) = neckAt(0.03f + i / (n - 1f) * 0.94f, 0.09f)
                    fill(cols[i % cols.size])
                    for (k in 0 until 5) {
                        val a = k / 5f * TAU + i
                        c.drawCircle(x + kotlin.math.cos(a) * 0.017f * s, y + sin(a) * 0.017f * s, 0.015f * s, p)
                    }
                    fill(0xFFFFF4C2.toInt()); c.drawCircle(x, y, 0.009f * s, p)
                }
            }
            "medalla" -> {
                fill(0xFF2F6FD6.toInt())
                c.drawPath(Path().apply { val (ax, ay) = neckAt(0.18f); moveTo(ax, ay); lineTo(ax + 0.05f * s, ay); lineTo(0.52f * s, ny + 0.08f * s); lineTo(0.48f * s, ny + 0.09f * s); close() }, p)
                fill(0xFFE5484D.toInt())
                c.drawPath(Path().apply { val (ax, ay) = neckAt(0.82f); moveTo(ax, ay); lineTo(ax - 0.05f * s, ay); lineTo(0.48f * s, ny + 0.08f * s); lineTo(0.52f * s, ny + 0.09f * s); close() }, p)
                val mx = 0.5f * s; val my = ny + 0.12f * s; val r = 0.045f * s
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(mx - r, my - r, mx + r, my + r, intArrayOf(0xFFFFF0B0.toInt(), 0xFFE0A93B.toInt(), 0xFFFFE08A.toInt(), 0xFFB07A1C.toInt()), null, Shader.TileMode.CLAMP)
                c.drawCircle(mx, my, r, p); p.shader = null
                stroke(0xFFB07A1C.toInt(), 0.007f * s); c.drawCircle(mx, my, r * 0.78f, p)
                fill(0xFFFFF4C9.toInt())
                c.drawPath(Path().apply {
                    for (i in 0 until 10) {
                        val rr = if (i % 2 == 0) r * 0.5f else r * 0.22f
                        val a = Math.toRadians(i * 36.0 - 90.0)
                        val px = mx + (rr * Math.cos(a)).toFloat(); val py = my + (rr * Math.sin(a)).toFloat()
                        if (i == 0) moveTo(px, py) else lineTo(px, py)
                    }
                    close()
                }, p)
                // Destello
                val a = sin(t * TAU * 2).coerceAtLeast(0f)
                if (a > 0.05f) { fill(argb((230 * a).toInt(), Color.WHITE)); c.drawCircle(mx + r * 0.5f, my - r * 0.5f, 0.008f * s * (1 + a), p) }
            }
            else -> return false
        }
        p.shader = null
        return true
    }

    private fun blend(a: Int, b: Int, t: Float): Int = Color.argb(
        255,
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt(),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt(),
    )
}
