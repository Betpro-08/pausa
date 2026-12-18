package com.pausa.app.ui

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Ropa de la mascota. Se dibuja en tres capas:
 * back (detrás del cuerpo), body (sobre el cuerpo, recortada a su silueta) y head (sobre la cara).
 * t: fase 0..1 para los conjuntos animados.
 */
object OutfitPainter {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private fun argb(a: Int, c: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
    private fun fill(c: Int) { p.shader = null; p.style = Paint.Style.FILL; p.color = c }
    private fun stroke(c: Int, w: Float) { p.shader = null; p.style = Paint.Style.STROKE; p.strokeWidth = w; p.strokeCap = Paint.Cap.ROUND; p.strokeJoin = Paint.Join.ROUND; p.color = c }
    private val TAU = (2 * PI).toFloat()

    /** Color de las mangas (bracitos); null = brazos sin ropa. */
    fun sleeve(id: String): Int? = when (id) {
        "pijama" -> 0xFF9DBEF2.toInt()
        "chandal" -> 0xFF3B4A6B.toInt()
        "futbol" -> 0xFFE5484D.toInt()
        "medico", "chef" -> 0xFFF1F3F6.toInt()
        "bombero" -> 0xFF3B4048.toInt()
        "pirata" -> 0xFF2A3550.toInt()
        "astronauta" -> 0xFFE9ECF1.toInt()
        "mago" -> 0xFF4B3A8F.toInt()
        "heroe" -> 0xFF2F6FD6.toInt()
        "realeza" -> 0xFF9E1B32.toInt()
        "cosmico" -> 0xFF3A2C8F.toInt()
        else -> null
    }

    // ---------- Detrás del cuerpo ----------
    fun back(c: Canvas, s: Float, id: String, top: Float, cy: Float, bottom: Float, t: Float) {
        when (id) {
            "heroe", "realeza" -> {
                val col = if (id == "heroe") 0xFFE03C3C.toInt() else 0xFF7A1026.toInt()
                val wave = sin(t * TAU * 3) * 0.015f * s
                val path = Path().apply {
                    moveTo(0.24f * s, cy - 0.08f * s)
                    lineTo(0.76f * s, cy - 0.08f * s)
                    quadTo(0.9f * s, cy + 0.15f * s, 0.95f * s + wave, bottom + 0.01f * s)
                    quadTo(0.72f * s, bottom - 0.03f * s, 0.5f * s, bottom + 0.02f * s)
                    quadTo(0.28f * s, bottom - 0.03f * s, 0.05f * s - wave, bottom + 0.01f * s)
                    quadTo(0.1f * s, cy + 0.15f * s, 0.24f * s, cy - 0.08f * s)
                    close()
                }
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0f, cy, 0f, bottom, col, darker(col, 0.35f), Shader.TileMode.CLAMP)
                c.drawPath(path, p); p.shader = null
            }
            "dragon" -> {
                val flap = sin(t * TAU * 4) * 12f
                for (side in intArrayOf(-1, 1)) {
                    c.save()
                    val ax = 0.5f * s + side * 0.25f * s; val ay = cy - 0.04f * s
                    c.rotate(side * (-10f + flap), ax, ay)
                    val tip = 0.5f * s + side * 0.48f * s
                    val wing = Path().apply {
                        moveTo(ax, ay)
                        lineTo(tip, top - 0.02f * s)
                        quadTo(0.5f * s + side * 0.42f * s, cy - 0.02f * s, 0.5f * s + side * 0.44f * s, cy + 0.06f * s)
                        quadTo(0.5f * s + side * 0.36f * s, cy + 0.0f * s, 0.5f * s + side * 0.34f * s, cy + 0.08f * s)
                        quadTo(0.5f * s + side * 0.3f * s, cy + 0.02f * s, ax, ay + 0.08f * s)
                        close()
                    }
                    fill(0xFF5B3FB0.toInt()); c.drawPath(wing, p)
                    stroke(0xFF3E2A80.toInt(), 0.012f * s)
                    c.drawLine(ax, ay, tip, top - 0.02f * s, p)
                    c.drawLine(ax, ay, 0.5f * s + side * 0.44f * s, cy + 0.06f * s, p)
                    c.restore()
                }
            }
        }
    }

    // ---------- Sobre el cuerpo (recortado a la silueta) ----------
    /** La ropa empieza por debajo de la boca (y0) y llega hasta los pies. */
    fun body(c: Canvas, s: Float, id: String, bodyPath: Path, top: Float, cy: Float, bottom: Float, t: Float) {
        if (id == "ninguna") return
        val y0 = cy + 0.13f * s
        val h = bottom - y0
        fun Y(f: Float) = y0 + h * f
        c.save()
        c.clipPath(bodyPath)
        when (id) {
            "pijama" -> {
                shirt(c, s, 0xFF9DBEF2.toInt(), y0, bottom)
                fill(argb(210, Color.WHITE))
                listOf(0.25f to 0.35f, 0.38f to 0.7f, 0.62f to 0.3f, 0.72f to 0.68f, 0.3f to 0.85f, 0.66f to 0.92f).forEach { (x, y) -> star(c, x * s, Y(y), 0.016f * s) }
                fill(0xFF6E92D6.toInt())
                for (k in 0..2) c.drawCircle(0.5f * s, Y(0.25f + k * 0.25f), 0.01f * s, p)
            }
            "chandal" -> {
                shirt(c, s, 0xFF3B4A6B.toInt(), y0, bottom)
                fill(Color.WHITE)
                c.drawRect(0.22f * s, y0, 0.25f * s, bottom, p); c.drawRect(0.75f * s, y0, 0.78f * s, bottom, p)
                stroke(0xFFB7C0D3.toInt(), 0.009f * s); c.drawLine(0.5f * s, y0, 0.5f * s, bottom, p)
                fill(0xFFB7C0D3.toInt()); c.drawRoundRect(RectF(0.487f * s, Y(0.1f), 0.513f * s, Y(0.3f)), 0.007f * s, 0.007f * s, p)
                stroke(0xFF2A3550.toInt(), 0.022f * s); c.drawPath(neck(s, y0), p)
            }
            "futbol" -> {
                shirt(c, s, 0xFFE5484D.toInt(), y0, bottom)
                fill(argb(120, Color.WHITE))
                c.drawRect(0.22f * s, y0, 0.25f * s, bottom, p); c.drawRect(0.75f * s, y0, 0.78f * s, bottom, p)
                stroke(Color.WHITE, 0.014f * s)
                c.drawPath(Path().apply { moveTo(0.44f * s, y0 - 0.012f * s); lineTo(0.5f * s, y0 + 0.035f * s); lineTo(0.56f * s, y0 - 0.012f * s) }, p)
                number(c, s, "10", 0.5f * s, Y(0.66f), 0.075f * s, Color.WHITE)
                fill(0xFF1E2A4A.toInt()); c.drawRect(0f, bottom - 0.045f * s, s, s, p)
                fill(Color.WHITE); c.drawRect(0.2f * s, bottom - 0.045f * s, 0.23f * s, s, p); c.drawRect(0.77f * s, bottom - 0.045f * s, 0.8f * s, s, p)
            }
            "basket" -> {
                val jersey = 0xFFF2A93B.toInt(); val trim = 0xFF5B3FA8.toInt()
                val tank = Path().apply {
                    moveTo(0.3f * s, y0 - 0.03f * s); lineTo(0.38f * s, y0 - 0.03f * s)
                    quadTo(0.5f * s, y0 + 0.06f * s, 0.62f * s, y0 - 0.03f * s)
                    lineTo(0.7f * s, y0 - 0.03f * s)
                    quadTo(0.72f * s, y0 + 0.05f * s, 0.86f * s, y0 + 0.06f * s)
                    lineTo(0.86f * s, s); lineTo(0.14f * s, s); lineTo(0.14f * s, y0 + 0.06f * s)
                    quadTo(0.28f * s, y0 + 0.05f * s, 0.3f * s, y0 - 0.03f * s)
                    close()
                }
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0f, y0, 0f, bottom, jersey, darker(jersey, 0.2f), Shader.TileMode.CLAMP)
                c.drawPath(tank, p); p.shader = null
                stroke(trim, 0.016f * s); c.drawPath(tank, p)
                number(c, s, "23", 0.5f * s, Y(0.72f), 0.07f * s, trim)
                fill(trim); c.drawRect(0f, bottom - 0.045f * s, s, s, p)
            }
            "medico" -> {
                shirt(c, s, 0xFFF1F3F6.toInt(), y0 - 0.01f * s, bottom)
                fill(0xFF4FB3A9.toInt())
                c.drawPath(Path().apply { moveTo(0.43f * s, y0 - 0.03f * s); lineTo(0.57f * s, y0 - 0.03f * s); lineTo(0.5f * s, Y(0.45f)); close() }, p)
                stroke(0xFFC3C9D2.toInt(), 0.01f * s)
                c.drawLine(0.43f * s, y0 - 0.02f * s, 0.48f * s, bottom, p); c.drawLine(0.57f * s, y0 - 0.02f * s, 0.52f * s, bottom, p)
                c.drawRoundRect(RectF(0.6f * s, Y(0.35f), 0.7f * s, Y(0.72f)), 0.01f * s, 0.01f * s, p)
                fill(0xFFE5484D.toInt())
                c.drawRect(0.642f * s, Y(0.42f), 0.658f * s, Y(0.64f), p)
                c.drawRect(0.62f * s, Y(0.49f), 0.68f * s, Y(0.57f), p)
                stroke(0xFF3A3F48.toInt(), 0.011f * s)
                c.drawPath(Path().apply { moveTo(0.4f * s, y0 - 0.01f * s); quadTo(0.36f * s, Y(0.45f), 0.42f * s, Y(0.6f)) }, p)
                c.drawPath(Path().apply { moveTo(0.6f * s, y0 - 0.01f * s); quadTo(0.57f * s, Y(0.4f), 0.44f * s, Y(0.6f)) }, p)
                fill(0xFFC9CED6.toInt()); c.drawCircle(0.43f * s, Y(0.66f), 0.02f * s, p)
                fill(0xFF8A919C.toInt()); c.drawCircle(0.43f * s, Y(0.66f), 0.009f * s, p)
            }
            "chef" -> {
                shirt(c, s, 0xFFF1F3F6.toInt(), y0, bottom)
                fill(0xFF2A2E36.toInt())
                for (k in 0..1) for (x in floatArrayOf(0.43f, 0.57f)) c.drawCircle(x * s, Y(0.4f + k * 0.3f), 0.01f * s, p)
                fill(0xFFE5484D.toInt())
                c.drawPath(Path().apply { moveTo(0.41f * s, y0 - 0.02f * s); lineTo(0.59f * s, y0 - 0.02f * s); lineTo(0.5f * s, y0 + 0.045f * s); close() }, p)
            }
            "bombero" -> {
                shirt(c, s, 0xFF3B4048.toInt(), y0, bottom)
                fill(0xFFF2D04B.toInt()); c.drawRect(0f, Y(0.38f), s, Y(0.56f), p)
                fill(0xFFDDE2E8.toInt()); c.drawRect(0f, Y(0.45f), s, Y(0.49f), p)
                fill(0xFFF2D04B.toInt()); c.drawRect(0f, bottom - 0.04f * s, s, bottom - 0.02f * s, p)
                stroke(0xFF23272D.toInt(), 0.01f * s); c.drawLine(0.5f * s, y0, 0.5f * s, bottom, p)
                fill(0xFFC9CED6.toInt())
                for (f in floatArrayOf(0.15f, 0.7f)) c.drawRoundRect(RectF(0.475f * s, Y(f), 0.525f * s, Y(f) + 0.025f * s), 0.005f * s, 0.005f * s, p)
            }
            "pirata" -> {
                shirt(c, s, Color.WHITE, y0, bottom)
                fill(0xFF2A3550.toInt())
                var y = y0 + 0.012f * s
                while (y < bottom) { c.drawRect(0f, y, s, y + 0.02f * s, p); y += 0.04f * s }
                fill(0xFFC23A3A.toInt()); c.drawRect(0f, Y(0.5f), s, Y(0.7f), p)
                fill(0xFFE8C66A.toInt()); c.drawRoundRect(RectF(0.465f * s, Y(0.46f), 0.535f * s, Y(0.74f)), 0.008f * s, 0.008f * s, p)
                fill(0xFFC23A3A.toInt()); c.drawRoundRect(RectF(0.483f * s, Y(0.53f), 0.517f * s, Y(0.67f)), 0.004f * s, 0.004f * s, p)
            }
            "astronauta" -> {
                shirt(c, s, 0xFFE9ECF1.toInt(), y0 - 0.01f * s, bottom)
                fill(0xFFC9CED6.toInt()); c.drawRoundRect(RectF(0.42f * s, Y(0.25f), 0.58f * s, Y(0.7f)), 0.012f * s, 0.012f * s, p)
                fill(0xFFE5484D.toInt()); c.drawCircle(0.46f * s, Y(0.4f), 0.01f * s, p)
                fill(0xFF4FB7FF.toInt()); c.drawCircle(0.5f * s, Y(0.4f), 0.01f * s, p)
                fill(0xFF6FCF97.toInt()); c.drawCircle(0.54f * s, Y(0.4f), 0.01f * s, p)
                fill(0xFF8A919C.toInt()); c.drawRect(0.45f * s, Y(0.55f), 0.55f * s, Y(0.6f), p)
                fill(0xFF2F6FD6.toInt()); c.drawCircle(0.31f * s, Y(0.35f), 0.025f * s, p)
                fill(Color.WHITE); star(c, 0.31f * s, Y(0.35f), 0.014f * s)
                stroke(0xFFB7BEC9.toInt(), 0.025f * s); c.drawPath(neck(s, y0 - 0.01f * s), p)
                fill(0xFFB7BEC9.toInt()); c.drawRect(0f, bottom - 0.04f * s, s, bottom - 0.028f * s, p)
            }
            "mago" -> {
                shirt(c, s, 0xFF4B3A8F.toInt(), y0, bottom)
                fill(0xFFE8C66A.toInt())
                listOf(0.27f to 0.4f, 0.66f to 0.3f, 0.38f to 0.8f, 0.72f to 0.75f, 0.58f to 0.6f).forEach { (x, y) -> star(c, x * s, Y(y), 0.018f * s) }
                stroke(0xFFE8C66A.toInt(), 0.016f * s); c.drawLine(0.5f * s, y0, 0.5f * s, bottom, p)
                c.drawPath(neck(s, y0), p)
            }
            "heroe" -> {
                shirt(c, s, 0xFF2F6FD6.toInt(), y0, bottom)
                val ey = Y(0.38f); val r = 0.05f * s
                fill(0xFFF2D04B.toInt()); c.drawCircle(0.5f * s, ey, r, p)
                stroke(0xFFE03C3C.toInt(), 0.009f * s); c.drawCircle(0.5f * s, ey, r, p)
                fill(0xFFE03C3C.toInt())
                c.drawPath(Path().apply {
                    moveTo(0.515f * s, ey - 0.04f * s); lineTo(0.475f * s, ey + 0.006f * s); lineTo(0.5f * s, ey + 0.006f * s)
                    lineTo(0.48f * s, ey + 0.04f * s); lineTo(0.53f * s, ey - 0.012f * s); lineTo(0.505f * s, ey - 0.012f * s); close()
                }, p)
                fill(0xFFF2D04B.toInt()); c.drawRect(0f, Y(0.7f), s, Y(0.8f), p)
                fill(0xFFE03C3C.toInt()); c.drawRect(0f, Y(0.8f), s, s, p)
            }
            "realeza" -> {
                val path = shirtPath(s, y0)
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0.2f * s, y0, 0.8f * s, bottom, 0xFFC2334D.toInt(), 0xFF7A1026.toInt(), Shader.TileMode.CLAMP)
                c.drawPath(path, p); p.shader = null
                stroke(Color.WHITE, 0.05f * s); c.drawPath(neck(s, y0 + 0.012f * s), p)
                fill(Color.WHITE); c.drawRect(0.465f * s, y0, 0.535f * s, bottom, p)
                fill(0xFF15171B.toInt())
                for (k in 0..8) c.drawCircle((0.18f + k * 0.08f) * s, y0 + 0.018f * s - (if (k in 3..5) 0.012f else 0f) * s, 0.007f * s, p)
                for (f in floatArrayOf(0.45f, 0.65f, 0.85f)) c.drawCircle(0.5f * s, Y(f), 0.007f * s, p)
                stroke(0xFFE8C66A.toInt(), 0.01f * s)
                c.drawArc(RectF(0.33f * s, y0 - 0.1f * s, 0.67f * s, Y(0.55f)), 30f, 120f, false, p)
                fill(0xFFE8C66A.toInt()); c.drawCircle(0.5f * s, Y(0.55f), 0.025f * s, p)
                fill(0xFF2F6FD6.toInt()); c.drawCircle(0.5f * s, Y(0.55f), 0.012f * s, p)
                sparkle(c, 0.5f * s, Y(0.55f), 0.03f * s, t, 0f)
            }
            "dragon" -> {
                fill(0xFFF2D07B.toInt())
                c.drawOval(RectF(0.33f * s, y0 - 0.02f * s, 0.67f * s, bottom + 0.02f * s), p)
                stroke(0xFFC99F45.toInt(), 0.009f * s)
                for (k in 1..3) {
                    val y = y0 + k * h / 4f
                    c.drawArc(RectF(0.35f * s, y - 0.025f * s, 0.65f * s, y + 0.025f * s), 20f, 140f, false, p)
                }
            }
            "cosmico" -> {
                val cols = intArrayOf(0xFF1B1464.toInt(), 0xFF5B2C9F.toInt(), 0xFFB14FD6.toInt(), 0xFF4FB7FF.toInt(), 0xFF1B1464.toInt())
                val off = t * 0.8f * s
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(off, y0, off + 0.8f * s, bottom, cols, null, Shader.TileMode.MIRROR)
                c.drawPath(shirtPath(s, y0), p); p.shader = null
                val stars = listOf(0.24f to 0.4f, 0.4f to 0.7f, 0.63f to 0.3f, 0.72f to 0.75f, 0.33f to 0.9f, 0.55f to 0.55f, 0.2f to 0.7f, 0.8f to 0.5f)
                stars.forEachIndexed { i, (x, y) ->
                    val a = (0.5f + 0.5f * sin(t * TAU * 3 + i * 1.7f))
                    fill(argb((80 + 175 * a).toInt(), Color.WHITE))
                    if (i % 3 == 0) star(c, x * s, Y(y), 0.018f * s * (0.6f + 0.4f * a))
                    else c.drawCircle(x * s, Y(y), 0.006f * s, p)
                }
                stroke(argb(200, 0xFF9FE8FF.toInt()), 0.016f * s); c.drawPath(neck(s, y0), p)
            }
        }
        c.restore()
    }

    private fun shirtPath(s: Float, y0: Float) = Path().apply {
        moveTo(0f, y0 - 0.03f * s); quadTo(0.5f * s, y0 + 0.03f * s, s, y0 - 0.03f * s)
        lineTo(s, s); lineTo(0f, s); close()
    }

    /** Línea del cuello (sigue la curva de arriba de la camiseta). */
    private fun neck(s: Float, y0: Float) = Path().apply { moveTo(0f, y0 - 0.03f * s); quadTo(0.5f * s, y0 + 0.03f * s, s, y0 - 0.03f * s) }

    // ---------- Sobre la cara ----------
    /** Piezas de cabeza y cara (antes iban con cada conjunto). Devuelve true si el id es suyo. */
    fun head(c: Canvas, s: Float, id: String, bodyPath: Path, top: Float, cy: Float, eyeY: Float, ex: FloatArray, t: Float): Boolean {
        when (id) {
            "cinta" -> clipped(c, bodyPath) {
                fill(Color.WHITE); c.drawRect(0f, top + 0.035f * s, s, top + 0.075f * s, p)
                fill(0xFFE5484D.toInt()); c.drawRect(0f, top + 0.05f * s, s, top + 0.06f * s, p)
            }
            "gorro_quirofano" -> clipped(c, bodyPath) {
                fill(0xFF4FB3A9.toInt())
                c.drawPath(Path().apply {
                    moveTo(0f, top - 0.05f * s); lineTo(s, top - 0.05f * s); lineTo(s, top + 0.06f * s)
                    var x = s
                    while (x > 0f) { quadTo(x - 0.035f * s, top + 0.085f * s, x - 0.07f * s, top + 0.06f * s); x -= 0.07f * s }
                    close()
                }, p)
            }
            "gorro_dormir" -> {
                // Gorro de dormir caído
                fill(0xFF9DBEF2.toInt())
                c.drawPath(Path().apply {
                    moveTo(0.3f * s, top + 0.05f * s); quadTo(0.4f * s, top - 0.16f * s, 0.74f * s, top - 0.08f * s)
                    quadTo(0.84f * s, top - 0.02f * s, 0.86f * s, top + 0.1f * s)
                    quadTo(0.72f * s, top - 0.03f * s, 0.7f * s, top + 0.05f * s); close()
                }, p)
                fill(Color.WHITE); c.drawRoundRect(RectF(0.27f * s, top + 0.02f * s, 0.73f * s, top + 0.07f * s), 0.025f * s, 0.025f * s, p)
                c.drawCircle(0.86f * s, top + 0.11f * s, 0.032f * s, p)
            }
            "gorro_chef" -> {
                fill(Color.WHITE)
                c.drawCircle(0.38f * s, top - 0.07f * s, 0.075f * s, p)
                c.drawCircle(0.62f * s, top - 0.07f * s, 0.075f * s, p)
                c.drawCircle(0.5f * s, top - 0.12f * s, 0.09f * s, p)
                c.drawRect(0.33f * s, top - 0.06f * s, 0.67f * s, top + 0.05f * s, p)
                stroke(0xFFD5DAE1.toInt(), 0.01f * s)
                c.drawLine(0.33f * s, top + 0.0f * s, 0.67f * s, top + 0.0f * s, p)
                c.drawLine(0.44f * s, top - 0.05f * s, 0.44f * s, top - 0.0f * s, p); c.drawLine(0.56f * s, top - 0.05f * s, 0.56f * s, top - 0.0f * s, p)
            }
            "casco_bombero" -> {
                fill(0xFFD93A2B.toInt())
                c.drawArc(RectF(0.26f * s, top - 0.1f * s, 0.74f * s, top + 0.2f * s), 180f, 180f, true, p)
                fill(0xFFB52A1E.toInt())
                c.drawOval(RectF(0.16f * s, top + 0.02f * s, 0.84f * s, top + 0.085f * s), p)
                stroke(0xFFB52A1E.toInt(), 0.012f * s); c.drawLine(0.5f * s, top - 0.1f * s, 0.5f * s, top + 0.02f * s, p)
                fill(0xFFE8C66A.toInt())
                c.drawPath(Path().apply {
                    moveTo(0.5f * s, top - 0.06f * s); lineTo(0.55f * s, top - 0.04f * s); lineTo(0.54f * s, top + 0.02f * s)
                    lineTo(0.5f * s, top + 0.04f * s); lineTo(0.46f * s, top + 0.02f * s); lineTo(0.45f * s, top - 0.04f * s); close()
                }, p)
            }
            "panuelo" -> {
                clipped(c, bodyPath) {
                    fill(0xFFC23A3A.toInt()); c.drawRect(0f, top - 0.05f * s, s, top + 0.075f * s, p)
                    fill(argb(220, Color.WHITE))
                    for (k in 0..6) c.drawCircle((0.2f + k * 0.1f) * s, top + (if (k % 2 == 0) 0.02f else 0.05f) * s, 0.01f * s, p)
                }
                // Nudo
                fill(0xFFC23A3A.toInt())
                c.drawPath(Path().apply { moveTo(0.82f * s, top + 0.06f * s); lineTo(0.95f * s, top + 0.02f * s); lineTo(0.92f * s, top + 0.1f * s); close() }, p)
                c.drawPath(Path().apply { moveTo(0.82f * s, top + 0.06f * s); lineTo(0.93f * s, top + 0.14f * s); lineTo(0.86f * s, top + 0.16f * s); close() }, p)
                c.drawCircle(0.83f * s, top + 0.065f * s, 0.022f * s, p)
            }
            "parche" -> {
                stroke(0xFF15171B.toInt(), 0.01f * s)
                c.drawLine(0.2f * s, top + 0.1f * s, ex[0] + 0.05f * s, eyeY - 0.02f * s, p)
                fill(0xFF15171B.toInt()); c.drawOval(RectF(ex[0] - 0.06f * s, eyeY - 0.055f * s, ex[0] + 0.06f * s, eyeY + 0.06f * s), p)
            }
            "casco_espacial" -> {
                val r = 0.36f * s; val hx = 0.5f * s; val hy = cy - 0.05f * s
                fill(argb(38, 0xFFB8E4FF.toInt())); c.drawCircle(hx, hy, r, p)
                stroke(argb(190, 0xFFDDEFFF.toInt()), 0.02f * s); c.drawCircle(hx, hy, r, p)
                stroke(argb(170, Color.WHITE), 0.025f * s)
                c.drawArc(RectF(hx - r * 0.8f, hy - r * 0.8f, hx + r * 0.8f, hy + r * 0.8f), 200f, 50f, false, p)
                fill(argb(200, Color.WHITE)); c.drawCircle(hx + r * 0.55f, hy - r * 0.55f, 0.015f * s, p)
            }
            "sombrero_mago" -> {
                fill(0xFF4B3A8F.toInt())
                c.drawPath(Path().apply {
                    moveTo(0.3f * s, top + 0.04f * s); lineTo(0.7f * s, top + 0.04f * s)
                    quadTo(0.6f * s, top - 0.1f * s, 0.66f * s, top - 0.27f * s)
                    quadTo(0.42f * s, top - 0.12f * s, 0.3f * s, top + 0.04f * s); close()
                }, p)
                fill(0xFF3B2C75.toInt()); c.drawOval(RectF(0.2f * s, top + 0.0f * s, 0.8f * s, top + 0.075f * s), p)
                fill(0xFFE8C66A.toInt()); c.drawRect(0.33f * s, top - 0.0f * s, 0.68f * s, top + 0.025f * s, p)
                star(c, 0.52f * s, top - 0.1f * s, 0.035f * s)
                fill(0xFFF2D06B.toInt()); c.drawCircle(0.6f * s, top - 0.18f * s, 0.01f * s, p)
            }
            "antifaz" -> {
                val mask = Path().apply {
                    fillType = Path.FillType.EVEN_ODD
                    addRoundRect(RectF(0.25f * s, eyeY - 0.055f * s, 0.75f * s, eyeY + 0.05f * s), 0.05f * s, 0.05f * s, Path.Direction.CW)
                    for (x in ex) addOval(RectF(x - 0.058f * s, eyeY - 0.066f * s, x + 0.058f * s, eyeY + 0.066f * s), Path.Direction.CW)
                }
                fill(0xFFE03C3C.toInt()); c.drawPath(mask, p)
                // Cintas de la máscara
                c.drawPath(Path().apply { moveTo(0.25f * s, eyeY); lineTo(0.14f * s, eyeY - 0.05f * s); lineTo(0.16f * s, eyeY + 0.03f * s); close() }, p)
            }
            "corona_real" -> {
                val b = top + 0.05f * s
                p.style = Paint.Style.FILL; p.color = Color.WHITE
                p.shader = LinearGradient(0f, top - 0.14f * s, 0f, b, 0xFFFFE9A8.toInt(), 0xFFD9A63A.toInt(), Shader.TileMode.CLAMP)
                c.drawPath(Path().apply {
                    moveTo(0.3f * s, b); lineTo(0.28f * s, top - 0.08f * s); lineTo(0.37f * s, top - 0.02f * s)
                    lineTo(0.43f * s, top - 0.12f * s); lineTo(0.5f * s, top - 0.03f * s); lineTo(0.57f * s, top - 0.12f * s)
                    lineTo(0.63f * s, top - 0.02f * s); lineTo(0.72f * s, top - 0.08f * s); lineTo(0.7f * s, b); close()
                }, p); p.shader = null
                fill(0xFFC23A3A.toInt()); c.drawCircle(0.5f * s, top + 0.015f * s, 0.02f * s, p)
                fill(0xFF2F6FD6.toInt()); c.drawCircle(0.39f * s, top + 0.02f * s, 0.014f * s, p)
                fill(0xFF2E9D6B.toInt()); c.drawCircle(0.61f * s, top + 0.02f * s, 0.014f * s, p)
                fill(Color.WHITE)
                for (x in floatArrayOf(0.28f, 0.43f, 0.57f, 0.72f)) c.drawCircle(x * s, top - (if (x == 0.28f || x == 0.72f) 0.085f else 0.125f) * s, 0.012f * s, p)
                sparkle(c, 0.43f * s, top - 0.12f * s, 0.04f * s, t, 0.3f)
                sparkle(c, 0.72f * s, top - 0.08f * s, 0.03f * s, t, 0.7f)
            }
            "capucha_dragon" -> {
                clipped(c, bodyPath) {
                    fill(0xFF2E9D6B.toInt()); c.drawRect(0f, top - 0.05f * s, s, top + 0.08f * s, p)
                    fill(0xFF237A53.toInt())
                    for (k in 0..7) c.drawArc(RectF((0.12f + k * 0.1f) * s, top + 0.04f * s, (0.22f + k * 0.1f) * s, top + 0.12f * s), 0f, 180f, true, p)
                }
                fill(0xFF2E9D6B.toInt())
                for (k in 0..4) {
                    val x = (0.34f + k * 0.08f) * s
                    val h = (if (k == 2) 0.1f else if (k == 1 || k == 3) 0.08f else 0.06f) * (1f + 0.18f * sin(t * TAU * 3 + k * 1.2f))
                    c.drawPath(Path().apply { moveTo(x - 0.035f * s, top + 0.02f * s); lineTo(x, top - h * s); lineTo(x + 0.035f * s, top + 0.02f * s); close() }, p)
                }
                fill(0xFFF3E3C7.toInt())
                for (side in intArrayOf(-1, 1)) {
                    val hx = 0.5f * s + side * 0.2f * s
                    c.drawPath(Path().apply {
                        moveTo(hx - 0.03f * s, top + 0.04f * s); quadTo(hx + side * 0.02f * s, top - 0.06f * s, hx + side * 0.09f * s, top - 0.1f * s)
                        quadTo(hx + side * 0.05f * s, top - 0.0f * s, hx + 0.03f * s, top + 0.05f * s); close()
                    }, p)
                }
                sparkle(c, 0.5f * s - 0.29f * s, top - 0.1f * s, 0.035f * s, t, 0f)
                sparkle(c, 0.5f * s + 0.29f * s, top - 0.1f * s, 0.035f * s, t, 0.5f)
            }
            else -> return false
        }
        p.shader = null
        return true
    }

    private inline fun clipped(c: Canvas, path: Path, block: () -> Unit) {
        c.save(); c.clipPath(path); block(); c.restore()
    }

    /** Camiseta: color con sombreado y cuello curvo. */
    private fun shirt(c: Canvas, s: Float, col: Int, y0: Float, bottom: Float) {
        val path = shirtPath(s, y0)
        fill(col); c.drawPath(path, p)
        p.color = Color.WHITE
        p.shader = LinearGradient(0.2f * s, y0, 0.7f * s, bottom, Color.argb(45, 255, 255, 255), Color.argb(60, 0, 0, 0), Shader.TileMode.CLAMP)
        c.drawPath(path, p); p.shader = null
    }

    private fun number(c: Canvas, s: Float, text: String, x: Float, y: Float, size: Float, col: Int) {
        p.shader = null; p.style = Paint.Style.FILL; p.color = col
        p.textSize = size; p.textAlign = Paint.Align.CENTER; p.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        c.drawText(text, x, y, p)
        p.typeface = null
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float) {
        c.drawPath(Path().apply {
            for (i in 0 until 10) {
                val rr = if (i % 2 == 0) r else r * 0.45f
                val a = Math.toRadians(i * 36.0 - 90.0)
                val px = x + (rr * Math.cos(a)).toFloat(); val py = y + (rr * Math.sin(a)).toFloat()
                if (i == 0) moveTo(px, py) else lineTo(px, py)
            }
            close()
        }, p)
    }

    /** Destello que aparece y desaparece. */
    private fun sparkle(c: Canvas, x: Float, y: Float, r: Float, t: Float, off: Float) {
        val a = sin((t * 3f + off) * TAU).coerceAtLeast(0f)
        if (a <= 0.05f) return
        fill(argb((230 * a).toInt(), Color.WHITE))
        val rr = r * a
        c.drawPath(Path().apply {
            moveTo(x, y - rr); quadTo(x, y, x + rr, y); quadTo(x, y, x, y + rr); quadTo(x, y, x - rr, y); quadTo(x, y, x, y - rr); close()
        }, p)
    }

    private fun darker(c: Int, f: Float) = Color.rgb((Color.red(c) * (1 - f)).toInt(), (Color.green(c) * (1 - f)).toInt(), (Color.blue(c) * (1 - f)).toInt())
}
