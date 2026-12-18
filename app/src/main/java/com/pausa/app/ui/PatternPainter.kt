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

/**
 * Estampados del cuerpo de la mascota. Todo va recortado a la silueta (lo hace quien llama).
 * Las posiciones son fracciones: x de 0 a 1 en el ancho, y de 0 (arriba) a 1 (pies).
 */
object PatternPainter {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val TAU = (2 * PI).toFloat()
    private fun argb(a: Int, c: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
    private fun fill(c: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = c }
    private fun stroke(c: Int, w: Float) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = c }
    private fun mark(m: List<Int>, i: Int, def: Int = Color.DKGRAY) = m.getOrNull(i) ?: m.firstOrNull() ?: def

    /** Mancha irregular (como una gota con bultos). */
    private fun blob(c: Canvas, x: Float, y: Float, r: Float, seed: Int, bumps: Int = 6, wob: Float = 0.28f) {
        val path = Path()
        val n = bumps * 2
        for (i in 0..n) {
            val a = i / n.toFloat() * TAU
            val rr = r * (1f + wob * sin(a * bumps / 2f + seed * 1.7f) * (if (i % 2 == 0) 1f else 0.6f))
            val px = x + kotlin.math.cos(a) * rr; val py = y + sin(a) * rr * 0.85f
            if (i == 0) path.moveTo(px, py) else {
                val pa = (i - 0.5f) / n * TAU
                path.quadTo(x + kotlin.math.cos(pa) * rr * 1.08f, y + sin(pa) * rr * 0.92f, px, py)
            }
        }
        path.close(); c.drawPath(path, p)
    }

    /** Debajo de la barriga y la ropa. */
    fun under(c: Canvas, s: Float, pattern: String, m: List<Int>, base: Int, top: Float, cy: Float, bottom: Float, t: Float) {
        val h = bottom - top
        fun X(f: Float) = f * s
        fun Y(f: Float) = top + h * f
        when (pattern) {
            "spots" -> {
                fill(mark(m, 0))
                listOf(Triple(0.3f, 0.12f, 0.045f), Triple(0.7f, 0.2f, 0.035f), Triple(0.2f, 0.4f, 0.04f), Triple(0.82f, 0.45f, 0.05f),
                    Triple(0.52f, 0.06f, 0.025f), Triple(0.25f, 0.7f, 0.035f), Triple(0.78f, 0.75f, 0.04f), Triple(0.62f, 0.32f, 0.022f),
                    Triple(0.4f, 0.28f, 0.02f), Triple(0.16f, 0.58f, 0.022f), Triple(0.88f, 0.62f, 0.025f))
                    .forEachIndexed { i, (x, y, r) -> blob(c, X(x), Y(y), r * s, i, 4, 0.15f) }
            }
            "cow" -> {
                fill(mark(m, 0))
                blob(c, X(0.24f), Y(0.18f), 0.11f * s, 1, 5, 0.3f)
                blob(c, X(0.8f), Y(0.42f), 0.12f * s, 4, 5, 0.32f)
                blob(c, X(0.22f), Y(0.78f), 0.1f * s, 7, 5, 0.3f)
                blob(c, X(0.66f), Y(0.06f), 0.06f * s, 2, 4, 0.25f)
            }
            "giraffe" -> {
                fill(mark(m, 0))
                var row = 0
                var y = 0.02f
                while (y < 1.05f) {
                    var x = if (row % 2 == 0) 0.1f else 0.2f
                    while (x < 0.98f) {
                        val r = 0.062f * s
                        c.drawPath(Path().apply {
                            for (i in 0 until 6) {
                                val a = i / 6f * TAU + (row + x * 7f) * 0.4f
                                val rr = r * (0.85f + 0.2f * sin(i * 2.3f + x * 11f))
                                val px = X(x) + kotlin.math.cos(a) * rr; val py = Y(y) + sin(a) * rr
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }, p)
                        x += 0.19f
                    }
                    y += 0.2f; row++
                }
            }
            "dots" -> {
                fill(mark(m, 0))
                var row = 0
                var y = 0.06f
                while (y < 1.02f) {
                    var x = if (row % 2 == 0) 0.16f else 0.26f
                    while (x < 0.92f) { c.drawCircle(X(x), Y(y), 0.024f * s, p); x += 0.2f }
                    y += 0.14f; row++
                }
            }
            "stripes" -> {
                // Rayas de tigre/cebra: entran desde los lados y se afinan
                fill(mark(m, 0))
                val rows = listOf(0.1f, 0.24f, 0.38f, 0.52f, 0.66f, 0.8f, 0.93f)
                rows.forEachIndexed { i, yf ->
                    val len = if (i % 2 == 0) 0.22f else 0.16f
                    for (side in intArrayOf(-1, 1)) {
                        val x0 = if (side < 0) 0.12f else 0.88f
                        val x1 = x0 - side * len
                        val y = Y(yf + (if (side > 0) 0.035f else 0f))
                        val w = 0.03f * s
                        c.drawPath(Path().apply {
                            moveTo(X(x0), y - w)
                            quadTo(X((x0 + x1) / 2), y - w * 0.6f - 0.02f * s, X(x1), y + 0.01f * s)
                            quadTo(X((x0 + x1) / 2), y + w * 0.9f, X(x0), y + w)
                            close()
                        }, p)
                    }
                }
                // Tres rayitas en la frente
                for (k in -1..1) c.drawPath(Path().apply {
                    val x = X(0.5f + k * 0.07f)
                    moveTo(x - 0.016f * s, Y(0f)); lineTo(x + 0.016f * s, Y(0f)); lineTo(x, Y(0.09f - kotlin.math.abs(k) * 0.025f)); close()
                }, p)
            }
            "vstripes" -> {
                stroke(mark(m, 0), 0.045f * s)
                var x = 0.1f
                while (x < 0.95f) {
                    c.drawPath(Path().apply {
                        moveTo(X(x), Y(-0.05f))
                        var y = -0.05f
                        while (y < 1.05f) {
                            quadTo(X(x + 0.025f), Y(y + 0.06f), X(x), Y(y + 0.12f)); quadTo(X(x - 0.025f), Y(y + 0.18f), X(x), Y(y + 0.24f)); y += 0.24f
                        }
                    }, p)
                    x += 0.14f
                }
            }
            "candy" -> {
                c.save()
                c.rotate(-35f, 0.5f * s, cy)
                fill(mark(m, 0))
                var x = -0.4f
                while (x < 1.4f) { c.drawRect(X(x), top - 0.4f * s, X(x + 0.07f), bottom + 0.4f * s, p); x += 0.16f }
                c.restore()
            }
            "split" -> {
                val col = mark(m, 0)
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0.5f * s, top, 0.86f * s, bottom,
                    blendC(col, Color.WHITE, 0.3f), blendC(col, Color.BLACK, 0.16f), Shader.TileMode.CLAMP)
                c.drawPath(Path().apply {
                    moveTo(X(0.5f), top - 0.1f * s)
                    var y = top - 0.1f * s; var k = 0
                    // Borde en zigzag suave
                    while (y < bottom + 0.1f * s) { y += 0.06f * s; lineTo(X(if (k % 2 == 0) 0.53f else 0.47f), y); k++ }
                    lineTo(s, bottom + 0.1f * s); lineTo(s, top - 0.1f * s); close()
                }, p)
                p.shader = null
            }
            "camo" -> {
                val list = listOf(Triple(0.25f, 0.15f, 0.08f), Triple(0.72f, 0.12f, 0.07f), Triple(0.5f, 0.4f, 0.075f), Triple(0.18f, 0.55f, 0.08f),
                    Triple(0.85f, 0.5f, 0.08f), Triple(0.35f, 0.85f, 0.08f), Triple(0.7f, 0.82f, 0.07f), Triple(0.5f, 0.05f, 0.05f))
                list.forEachIndexed { i, (x, y, r) ->
                    fill(mark(m, i % 2)); blob(c, X(x), Y(y), r * s, i * 3, 5, 0.35f)
                }
            }
            "marble" -> {
                val col = mark(m, 0)
                stroke(argb(235, col), 0.014f * s)
                c.drawPath(Path().apply { moveTo(X(0.1f), Y(0.15f)); cubicTo(X(0.35f), Y(0.05f), X(0.4f), Y(0.4f), X(0.7f), Y(0.3f)); quadTo(X(0.85f), Y(0.26f), X(0.95f), Y(0.4f)) }, p)
                c.drawPath(Path().apply { moveTo(X(0.05f), Y(0.6f)); cubicTo(X(0.3f), Y(0.5f), X(0.5f), Y(0.85f), X(0.95f), Y(0.7f)) }, p)
                stroke(argb(200, col), 0.009f * s)
                c.drawPath(Path().apply { moveTo(X(0.4f), Y(0.4f)); quadTo(X(0.32f), Y(0.55f), X(0.38f), Y(0.68f)) }, p)
                c.drawPath(Path().apply { moveTo(X(0.7f), Y(0.3f)); quadTo(X(0.75f), Y(0.45f), X(0.66f), Y(0.6f)) }, p)
                c.drawPath(Path().apply { moveTo(X(0.2f), Y(0.85f)); quadTo(X(0.35f), Y(0.92f), X(0.5f), Y(0.95f)) }, p)
                stroke(argb(60, Color.WHITE), 0.02f * s)
                c.drawPath(Path().apply { moveTo(X(0.15f), Y(0.35f)); cubicTo(X(0.4f), Y(0.3f), X(0.6f), Y(0.55f), X(0.9f), Y(0.5f)) }, p)
            }
            "chrome" -> {
                // Reflejos de metal: bandas claras y oscuras horizontales
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0f, top, 0f, bottom,
                    intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(150, 255, 255, 255), Color.argb(0, 255, 255, 255),
                        Color.argb(70, 30, 40, 60), Color.argb(0, 0, 0, 0), Color.argb(110, 255, 255, 255), Color.argb(0, 0, 0, 0)),
                    floatArrayOf(0f, 0.22f, 0.32f, 0.5f, 0.62f, 0.8f, 0.92f), Shader.TileMode.CLAMP)
                c.drawRect(0f, top, s, bottom, p); p.shader = null
                // Brillo que pasa de lado a lado
                val sx = ((t * 1.5f) % 1f) * 1.6f - 0.3f
                p.shader = LinearGradient(X(sx - 0.12f), 0f, X(sx + 0.12f), 0f,
                    intArrayOf(Color.argb(0, 255, 255, 255), Color.argb(120, 255, 255, 255), Color.argb(0, 255, 255, 255)), null, Shader.TileMode.CLAMP)
                c.drawRect(0f, top, s, bottom, p); p.shader = null
            }
            "neon" -> {
                // Rejilla luminosa dentro del cuerpo
                stroke(argb(70, mark(m, 0)), 0.006f * s)
                var y = 0.1f
                while (y < 1f) { c.drawLine(0f, Y(y), s, Y(y), p); y += 0.12f }
                var x = 0.1f
                while (x < 1f) { c.drawLine(X(x), top, X(x), bottom, p); x += 0.12f }
            }
            "starry" -> {
                // Nebulosa suave
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = android.graphics.RadialGradient(X(0.7f), Y(0.3f), 0.35f * s, argb(110, 0xFFB46CF5.toInt()), argb(0, 0xFFB46CF5.toInt()), Shader.TileMode.CLAMP)
                c.drawRect(0f, top, s, bottom, p)
                p.shader = android.graphics.RadialGradient(X(0.25f), Y(0.75f), 0.3f * s, argb(90, 0xFF4FB7FF.toInt()), argb(0, 0xFF4FB7FF.toInt()), Shader.TileMode.CLAMP)
                c.drawRect(0f, top, s, bottom, p); p.shader = null
            }
        }
        p.shader = null
    }

    /** Encima de la barriga (destellos, estrellas). */
    fun over(c: Canvas, s: Float, pattern: String, m: List<Int>, top: Float, cy: Float, bottom: Float, t: Float) {
        val h = bottom - top
        fun X(f: Float) = f * s
        fun Y(f: Float) = top + h * f
        when (pattern) {
            "glitter" -> {
                val pts = listOf(0.25f to 0.15f, 0.7f to 0.1f, 0.18f to 0.45f, 0.82f to 0.38f, 0.4f to 0.62f, 0.62f to 0.8f, 0.3f to 0.88f,
                    0.78f to 0.66f, 0.5f to 0.32f, 0.12f to 0.7f, 0.88f to 0.85f, 0.58f to 0.52f, 0.42f to 0.05f, 0.22f to 0.28f)
                pts.forEachIndexed { i, (x, y) ->
                    val a = (0.5f + 0.5f * sin(t * TAU * 4 + i * 2.1f))
                    val col = mark(m, i % 2, Color.WHITE)
                    fill(argb((150 + 105 * a).toInt(), col))
                    if (i % 2 == 0) sparkle(c, X(x), Y(y), (0.026f + 0.018f * a) * s)
                    else c.drawCircle(X(x), Y(y), (0.009f + 0.005f * a) * s, p)
                }
            }
            "starry" -> {
                val pts = listOf(0.24f to 0.12f, 0.7f to 0.18f, 0.2f to 0.42f, 0.84f to 0.4f, 0.45f to 0.25f, 0.6f to 0.08f, 0.3f to 0.66f,
                    0.76f to 0.7f, 0.15f to 0.86f, 0.86f to 0.9f, 0.5f to 0.9f, 0.37f to 0.4f)
                pts.forEachIndexed { i, (x, y) ->
                    val a = (0.5f + 0.5f * sin(t * TAU * 3 + i * 1.3f))
                    fill(argb((90 + 165 * a).toInt(), mark(m, if (i % 4 == 0) 1 else 0, Color.WHITE)))
                    if (i % 4 == 0) sparkle(c, X(x), Y(y), 0.022f * s) else c.drawCircle(X(x), Y(y), 0.0065f * s, p)
                }
                // Lunita
                fill(mark(m, 1, Color.WHITE))
                val mx = X(0.74f); val my = Y(0.24f); val r = 0.035f * s
                val moon = Path().apply { addCircle(mx, my, r, Path.Direction.CW) }
                moon.op(Path().apply { addCircle(mx + r * 0.45f, my - r * 0.3f, r * 0.85f, Path.Direction.CW) }, Path.Op.DIFFERENCE)
                c.drawPath(moon, p)
            }
        }
        p.shader = null
    }

    /** Fuera de la silueta: borde de neón que brilla. */
    fun rim(c: Canvas, s: Float, pattern: String, m: List<Int>, rect: RectF, t: Float) {
        if (pattern != "neon") return
        val a = 0.5f - 0.5f * kotlin.math.cos(t * TAU * 2)
        val col = blendC(mark(m, 0), mark(m, 1), a)
        for ((w, al) in listOf(0.075f to 45, 0.05f to 80, 0.03f to 150)) {
            stroke(argb(al, col), w * s); c.drawRoundRect(rect, 0.36f * s, 0.33f * s, p)
        }
        stroke(blendC(col, Color.WHITE, 0.2f), 0.014f * s); c.drawRoundRect(rect, 0.36f * s, 0.33f * s, p)
        // Línea de neón en la tripa
        stroke(argb(200, blendC(mark(m, 1), mark(m, 0), a)), 0.012f * s)
        val cx = rect.centerX(); val y0 = rect.top + rect.height() * 0.62f
        c.drawArc(RectF(cx - 0.17f * s, y0 - 0.02f * s, cx + 0.17f * s, rect.bottom - 0.02f * s), 200f, 140f, false, p)
        p.shader = null
    }

    private fun sparkle(c: Canvas, x: Float, y: Float, r: Float) {
        c.drawPath(Path().apply {
            moveTo(x, y - r); quadTo(x, y, x + r, y); quadTo(x, y, x, y + r); quadTo(x, y, x - r, y); quadTo(x, y, x, y - r); close()
        }, p)
    }

    fun blendC(a: Int, b: Int, t: Float): Int = Color.argb(
        255,
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt(),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt(),
    )
}
