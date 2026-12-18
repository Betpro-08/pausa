package com.pausa.app.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import com.pausa.app.logic.Mood
import com.pausa.app.logic.PetLook
import com.pausa.app.logic.Skin

/** Dibuja a la mascota con el Canvas de Android (se usa en la app y en la isla flotante). */
object PetPainter {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)

    fun bitmap(sizePx: Int, mood: Mood, look: PetLook): Bitmap {
        val b = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        draw(Canvas(b), sizePx.toFloat(), sizePx.toFloat(), mood, look, 0.5f, false, 0f)
        return b
    }

    /** Color de una pintura en la posición pos (0..1). Si es animada, los colores fluyen con t (0..1). */
    fun skinColor(skin: Skin, pos: Float, t: Float): Int {
        val cs = skin.colors
        if (cs.size == 1) return cs[0]
        if (!skin.animated) {
            val f = pos.coerceIn(0f, 1f) * (cs.size - 1)
            val i = f.toInt().coerceAtMost(cs.size - 2)
            return blend(cs[i], cs[i + 1], f - i)
        }
        // Animada: recorre los colores en bucle (el último enlaza con el primero)
        var f = ((pos + t) % 1f + 1f) % 1f * cs.size
        val i = f.toInt().coerceAtMost(cs.size - 1)
        f -= i
        return blend(cs[i], cs[(i + 1) % cs.size], f)
    }

    private fun samples(skin: Skin, t: Float, n: Int = 5, span: Float = 1f, tint: (Int) -> Int = { it }) =
        IntArray(n) { tint(skinColor(skin, it / (n - 1f) * span, t)) }

    private fun blend(a: Int, b: Int, t: Float): Int = Color.argb(
        255,
        (Color.red(a) * (1 - t) + Color.red(b) * t).toInt(),
        (Color.green(a) * (1 - t) + Color.green(b) * t).toInt(),
        (Color.blue(a) * (1 - t) + Color.blue(b) * t).toInt(),
    )

    private fun alpha(c: Int, a: Int) = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))

    /**
     * @param bob 0..1 fase de la respiración
     * @param blink ojos cerrados un instante
     */
    @Synchronized
    fun draw(c: Canvas, w: Float, h: Float, mood: Mood, look: PetLook, bob: Float, blink: Boolean, t: Float = 0f) {
        val s = minOf(w, h)
        c.save()
        c.translate((w - s) / 2f, (h - s) / 2f)
        p.reset(); p.isAntiAlias = true

        val droop = when (mood) { Mood.SICK -> 0.07f; Mood.SAD -> 0.035f; else -> 0f }
        val energy = when (mood) { Mood.SICK -> 0.25f; Mood.SAD -> 0.5f; Mood.RADIANT -> 1.4f; else -> 1f }
        val lift = (bob - 0.5f) * 0.035f * s * energy
        val moodTint: (Int) -> Int = { col ->
            when (mood) {
                Mood.SICK -> blend(col, 0xFFA3AD9F.toInt(), 0.6f)
                Mood.SAD -> blend(col, 0xFF8E9AAF.toInt(), 0.3f)
                else -> col
            }
        }
        val multi = look.body.colors.size > 1
        val body = moodTint(skinColor(look.body, 0.5f, t))

        // Sombra
        p.style = Paint.Style.FILL
        p.color = Color.argb(50, 0, 0, 0)
        val sw = 0.26f * s * (1f - lift / s * 2f)
        c.drawOval(RectF(0.5f * s - sw, 0.885f * s, 0.5f * s + sw, 0.94f * s), p)

        c.save()
        c.translate(0f, -lift)
        val top = (0.24f + droop) * s
        val bottom = 0.87f * s
        val cy = (top + bottom) / 2f

        val light = blend(body, Color.WHITE, 0.32f)
        val shade = blend(body, Color.BLACK, 0.16f)
        val deep = blend(body, Color.BLACK, 0.32f)
        val bodyRect = RectF(0.14f * s, top, 0.86f * s, bottom)
        val earTilt = when (mood) { Mood.SICK -> 38f; Mood.SAD -> 30f; Mood.RADIANT -> 8f; else -> 16f }

        // Ropa por detrás (capa, alas)
        OutfitPainter.back(c, s, look.outfit, top, cy, bottom, t)
        // Mitad de atrás de los anillos (órbita, aureola…): queda detrás de las orejas y la cabeza
        WearPainter.ring(c, s, look.acc, top, t, front = false)
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL

        // Colita (detrás del cuerpo)
        p.style = Paint.Style.FILL
        p.color = Color.WHITE // opaco: el shader usa el alfa del color
        p.shader = RadialGradient(0.86f * s, cy + 0.12f * s, 0.07f * s, light, shade, Shader.TileMode.CLAMP)
        c.drawCircle(0.86f * s, cy + 0.12f * s, 0.062f * s, p)
        p.shader = null

        // Orejitas (detrás del cuerpo); se caen cuando está triste o malito
        for (side in intArrayOf(-1, 1)) {
            val ex0 = 0.5f * s + side * 0.2f * s
            val ey0 = top + 0.06f * s
            c.save()
            c.rotate(side * earTilt, ex0, ey0)
            p.color = shade
            c.drawOval(RectF(ex0 - 0.065f * s, ey0 - 0.13f * s, ex0 + 0.065f * s, ey0 + 0.04f * s), p)
            p.color = blend(body, 0xFFF4A6B8.toInt(), 0.55f)
            c.drawOval(RectF(ex0 - 0.035f * s, ey0 - 0.1f * s, ex0 + 0.035f * s, ey0 + 0.01f * s), p)
            c.restore()
        }

        // Pies con almohadillas
        p.color = shade
        c.drawOval(RectF(0.27f * s, 0.82f * s, 0.43f * s, 0.9f * s), p)
        c.drawOval(RectF(0.57f * s, 0.82f * s, 0.73f * s, 0.9f * s), p)
        p.color = blend(body, Color.WHITE, 0.45f)
        for (fx in floatArrayOf(0.35f, 0.65f)) {
            for (k in -1..1) c.drawCircle((fx + k * 0.025f) * s, 0.873f * s, 0.009f * s, p)
        }

        // Cuerpo: degradado de luz (arriba a la izquierda) a sombra (abajo)
        p.color = Color.WHITE
        if (multi) {
            // Pintura de varios colores (fluye si es animada) + sombreado encima
            p.shader = LinearGradient(0.14f * s, top, 0.86f * s, bottom,
                samples(look.body, t, 6, if (look.body.animated) 0.6f else 1f, moodTint), null, Shader.TileMode.CLAMP)
            c.drawRoundRect(bodyRect, 0.36f * s, 0.33f * s, p)
            p.shader = LinearGradient(0f, top, 0f, bottom, Color.argb(40, 255, 255, 255), Color.argb(55, 0, 0, 0), Shader.TileMode.CLAMP)
        } else {
            p.shader = LinearGradient(0.25f * s, top, 0.7f * s, bottom, light, shade, Shader.TileMode.CLAMP)
        }
        c.drawRoundRect(bodyRect, 0.36f * s, 0.33f * s, p)
        p.shader = null
        // Luz ambiental: halo suave en la parte superior
        p.shader = RadialGradient(0.4f * s, top + 0.12f * s, 0.3f * s,
            Color.argb(70, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP)
        c.drawRoundRect(bodyRect, 0.36f * s, 0.33f * s, p)
        p.shader = null

        val bodyPath = Path().apply { addRoundRect(bodyRect, 0.36f * s, 0.33f * s, Path.Direction.CW) }
        val marks = look.body.marks.map(moodTint)
        // Estampado (manchas, rayas…) recortado a la silueta
        if (look.body.pattern.isNotEmpty()) {
            c.save(); c.clipPath(bodyPath)
            PatternPainter.under(c, s, look.body.pattern, marks, body, top, cy, bottom, t)
            c.restore()
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL
        }

        // Barriguita más clara
        p.color = Color.WHITE
        p.shader = LinearGradient(0f, cy, 0f, bottom, blend(body, Color.WHITE, 0.55f), blend(body, Color.WHITE, 0.3f), Shader.TileMode.CLAMP)
        c.drawOval(RectF(0.29f * s, cy + 0.01f * s, 0.71f * s, bottom - 0.015f * s), p)
        p.shader = null

        // Ropa sobre el cuerpo
        OutfitPainter.body(c, s, look.outfit, bodyPath, top, cy, bottom, t)
        p.style = Paint.Style.FILL

        // Motitas en la cabeza
        p.color = alpha(deep, 90)
        c.drawCircle(0.6f * s, top + 0.07f * s, 0.016f * s, p)
        c.drawCircle(0.66f * s, top + 0.1f * s, 0.011f * s, p)
        c.drawCircle(0.555f * s, top + 0.105f * s, 0.009f * s, p)

        // Bracitos
        for (side in intArrayOf(-1, 1)) {
            val ax = 0.5f * s + side * 0.33f * s
            val ay = cy + 0.1f * s
            c.save()
            c.rotate(side * (if (mood == Mood.RADIANT) -35f else 20f), ax, ay)
            p.color = OutfitPainter.sleeve(look.outfit) ?: shade
            c.drawOval(RectF(ax - 0.04f * s, ay - 0.07f * s, ax + 0.04f * s, ay + 0.05f * s), p)
            c.restore()
        }

        // Contorno suave para dar definición
        p.style = Paint.Style.STROKE; p.strokeWidth = 0.012f * s; p.color = alpha(deep, 110)
        c.drawRoundRect(bodyRect, 0.36f * s, 0.33f * s, p)
        p.style = Paint.Style.FILL
        // Efectos por encima (purpurina, borde de neón, estrellas)
        if (look.body.pattern.isNotEmpty()) {
            c.save(); c.clipPath(bodyPath)
            PatternPainter.over(c, s, look.body.pattern, marks, top, cy, bottom, t)
            c.restore()
            PatternPainter.rim(c, s, look.body.pattern, marks, bodyRect, t)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL
        }

        // Brillo especular (recortado a la silueta para que no se salga)
        c.save(); c.clipPath(bodyPath)
        p.color = Color.argb(110, 255, 255, 255)
        c.drawOval(RectF(0.24f * s, top + 0.05f * s, 0.38f * s, top + 0.11f * s), p)
        p.color = Color.argb(140, 255, 255, 255)
        c.drawCircle(0.41f * s, top + 0.075f * s, 0.012f * s, p)
        c.restore()

        val eyeY = cy - 0.02f * s + (if (mood == Mood.SAD) 0.015f * s else 0f)
        val ex = floatArrayOf(0.38f * s, 0.62f * s)
        val mouthY = cy + 0.09f * s
        val hetero = look.eyes.pattern == "hetero" && look.eyes.colors.size > 1
        val eye = skinColor(look.eyes, 0.5f, t)
        val eyeMulti = look.eyes.colors.size > 1 && !hetero
        val stroke = 0.02f * s
        val dark = 0xFF15171B.toInt()

        fun strokeMode(color: Int, width: Float = stroke) {
            p.style = Paint.Style.STROKE; p.strokeWidth = width; p.strokeCap = Paint.Cap.ROUND; p.color = color
        }
        fun fillMode(color: Int) { p.style = Paint.Style.FILL; p.color = color }
        val line = if (eyeMulti) blend(eye, dark, 0.55f) else eye

        // Mejillas
        if (mood == Mood.RADIANT || mood == Mood.HAPPY) {
            fillMode(Color.argb(if (mood == Mood.RADIANT) 110 else 70, 244, 130, 150))
            c.drawOval(RectF(0.22f * s, eyeY + 0.045f * s, 0.32f * s, eyeY + 0.09f * s), p)
            c.drawOval(RectF(0.68f * s, eyeY + 0.045f * s, 0.78f * s, eyeY + 0.09f * s), p)
        }

        // Ojos
        val closed = blink && mood != Mood.RADIANT && mood != Mood.SICK
        for ((ei, x) in ex.withIndex()) {
            val eye = if (hetero) look.eyes.colors[ei] else eye
            when {
                mood == Mood.RADIANT -> {
                    strokeMode(line)
                    val path = Path().apply {
                        moveTo(x - 0.045f * s, eyeY + 0.012f * s)
                        quadTo(x, eyeY - 0.05f * s, x + 0.045f * s, eyeY + 0.012f * s)
                    }
                    c.drawPath(path, p)
                }
                mood == Mood.SICK -> {
                    fillMode(line)
                    c.drawArc(RectF(x - 0.04f * s, eyeY - 0.03f * s, x + 0.04f * s, eyeY + 0.04f * s), 0f, 180f, true, p)
                    strokeMode(blend(body, Color.BLACK, 0.45f), 0.016f * s)
                    c.drawLine(x - 0.05f * s, eyeY + 0.005f * s, x + 0.05f * s, eyeY + 0.005f * s, p)
                }
                closed -> {
                    strokeMode(line)
                    c.drawLine(x - 0.04f * s, eyeY, x + 0.04f * s, eyeY, p)
                }
                else -> {
                    // Iris del color elegido, pupila y dos brillos
                    val r = if (mood == Mood.SAD) 0.044f * s else 0.05f * s
                    val oval = RectF(x - r, eyeY - r * 1.2f, x + r, eyeY + r * 1.2f)
                    p.style = Paint.Style.FILL
                    p.color = Color.WHITE
                    p.shader = if (eyeMulti)
                        LinearGradient(oval.left, oval.top, oval.right, oval.bottom, samples(look.eyes, t + x / s * 0.3f, 4), null, Shader.TileMode.CLAMP)
                    else LinearGradient(0f, oval.top, 0f, oval.bottom, blend(eye, Color.WHITE, 0.25f), blend(eye, Color.BLACK, 0.35f), Shader.TileMode.CLAMP)
                    c.drawOval(oval, p)
                    p.shader = null
                    fillMode(if (eyeMulti) Color.argb(235, 18, 18, 24) else blend(eye, Color.BLACK, 0.7f))
                    when (look.eyes.pattern) {
                        "cat" -> c.drawPath(Path().apply {
                            moveTo(x, eyeY - r * 1.05f); quadTo(x + r * 0.32f, eyeY + r * 0.05f, x, eyeY + r * 1.1f)
                            quadTo(x - r * 0.32f, eyeY + r * 0.05f, x, eyeY - r * 1.05f); close()
                        }, p)
                        "heart" -> c.drawPath(Path().apply {
                            val hy = eyeY - r * 0.3f; val w = r * 0.8f
                            moveTo(x, eyeY + r * 0.95f)
                            cubicTo(x - w * 1.5f, hy + r * 0.15f, x - w * 0.9f, hy - r * 0.75f, x, hy - r * 0.05f)
                            cubicTo(x + w * 0.9f, hy - r * 0.75f, x + w * 1.5f, hy + r * 0.15f, x, eyeY + r * 0.95f); close()
                        }, p)
                        "star" -> c.drawPath(Path().apply {
                            for (i in 0 until 10) {
                                val rr = if (i % 2 == 0) r * 1.0f else r * 0.42f
                                val a = Math.toRadians(i * 36.0 - 90.0)
                                val px = x + (rr * Math.cos(a)).toFloat(); val py = eyeY + 0.05f * r + (rr * Math.sin(a)).toFloat()
                                if (i == 0) moveTo(px, py) else lineTo(px, py)
                            }
                            close()
                        }, p)
                        else -> c.drawOval(RectF(x - r * 0.5f, eyeY - r * 0.55f, x + r * 0.5f, eyeY + r * 0.65f), p)
                    }
                    fillMode(Color.WHITE)
                    if (look.eyes.pattern == "heart" || look.eyes.pattern == "star") c.drawCircle(x + r * 0.5f, eyeY - r * 0.65f, r * 0.2f, p)
                    else c.drawCircle(x + r * 0.3f, eyeY - r * 0.45f, r * 0.34f, p)
                    fillMode(Color.argb(200, 255, 255, 255))
                    c.drawCircle(x - r * 0.35f, eyeY + r * 0.5f, r * 0.15f, p)
                }
            }
        }

        // Cejas tristes
        if (mood == Mood.SAD) {
            strokeMode(blend(body, Color.BLACK, 0.5f), 0.016f * s)
            c.drawLine(0.32f * s, eyeY - 0.06f * s, 0.42f * s, eyeY - 0.085f * s, p)
            c.drawLine(0.68f * s, eyeY - 0.06f * s, 0.58f * s, eyeY - 0.085f * s, p)
        }

        // Boca
        when (mood) {
            Mood.RADIANT -> {
                fillMode(blend(eye, 0xFFE0607A.toInt(), 0.35f))
                c.drawArc(RectF(0.43f * s, mouthY - 0.05f * s, 0.57f * s, mouthY + 0.06f * s), 0f, 180f, true, p)
            }
            Mood.HAPPY -> {
                strokeMode(line)
                c.drawArc(RectF(0.44f * s, mouthY - 0.05f * s, 0.56f * s, mouthY + 0.03f * s), 20f, 140f, false, p)
            }
            Mood.CALM -> {
                strokeMode(line)
                c.drawLine(0.465f * s, mouthY, 0.535f * s, mouthY, p)
            }
            Mood.SAD -> {
                strokeMode(line)
                c.drawArc(RectF(0.44f * s, mouthY, 0.56f * s, mouthY + 0.07f * s), 200f, 140f, false, p)
                // Lágrima
                fillMode(0xFF8FC5F5.toInt())
                val tx = 0.355f * s; val ty = eyeY + 0.085f * s
                c.drawCircle(tx, ty, 0.018f * s, p)
                c.drawPath(Path().apply {
                    moveTo(tx - 0.017f * s, ty - 0.005f * s); lineTo(tx, ty - 0.04f * s); lineTo(tx + 0.017f * s, ty - 0.005f * s); close()
                }, p)
            }
            Mood.SICK -> {
                strokeMode(line, 0.016f * s)
                val path = Path().apply {
                    moveTo(0.44f * s, mouthY)
                    quadTo(0.47f * s, mouthY - 0.025f * s, 0.5f * s, mouthY)
                    quadTo(0.53f * s, mouthY + 0.025f * s, 0.56f * s, mouthY)
                }
                c.drawPath(path, p)
                // Tirita
                c.save()
                c.rotate(-30f, 0.7f * s, top + 0.07f * s)
                fillMode(0xFFF2D7B6.toInt())
                c.drawRoundRect(RectF(0.62f * s, top + 0.045f * s, 0.78f * s, top + 0.095f * s), 0.02f * s, 0.02f * s, p)
                fillMode(0xFFD9B48F.toInt())
                c.drawRect(RectF(0.68f * s, top + 0.045f * s, 0.72f * s, top + 0.095f * s), p)
                c.restore()
                // Gota de sudor
                fillMode(0xFF8FC5F5.toInt())
                c.drawCircle(0.2f * s, top + 0.12f * s, 0.016f * s, p)
            }
        }

        // Cuello, cara y cabeza: cada parte por separado, así todo se combina
        for (id in listOf(look.neck, look.face, look.acc)) {
            p.reset(); p.isAntiAlias = true
            if (!OutfitPainter.head(c, s, id, bodyPath, top, cy, eyeY, ex, t)) {
                p.reset(); p.isAntiAlias = true
                if (!WearPainter.draw(c, s, id, top, cy, eyeY, ex, t)) drawAccessory(c, s, id, top, cy, eyeY, ex, dark, t)
            }
        }
        c.restore()

        // Destellos de alegría (fuera del movimiento)
        if (mood == Mood.RADIANT) {
            fillMode(0xFFF2D06B.toInt())
            star(c, 0.12f * s, 0.3f * s, 0.035f * s)
            star(c, 0.88f * s, 0.22f * s, 0.045f * s)
            star(c, 0.83f * s, 0.5f * s, 0.025f * s)
        }
        c.restore()
    }

    private fun star(c: Canvas, x: Float, y: Float, r: Float) {
        c.drawPath(Path().apply {
            moveTo(x, y - r); quadTo(x, y, x + r, y); quadTo(x, y, x, y + r); quadTo(x, y, x - r, y); quadTo(x, y, x, y - r); close()
        }, p)
    }

    private val TAU = (2 * Math.PI).toFloat()
    private fun sin(x: Float) = kotlin.math.sin(x)

    /** Destello que aparece y desaparece (para los objetos animados). */
    private fun twinkle(c: Canvas, x: Float, y: Float, r: Float, t: Float, off: Float) {
        val a = sin((t * 3f + off) * TAU).coerceAtLeast(0f)
        if (a <= 0.05f) return
        p.shader = null; p.style = Paint.Style.FILL; p.color = Color.argb((235 * a).toInt(), 255, 255, 255)
        star(c, x, y, r * a)
    }

    private fun drawAccessory(c: Canvas, s: Float, acc: String, top: Float, cy: Float, eyeY: Float, ex: FloatArray, dark: Int, t: Float) {
        p.style = Paint.Style.FILL
        when (acc) {
            "brote" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 0.018f * s; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFF4CAF7D.toInt()
                c.drawLine(0.5f * s, top + 0.01f * s, 0.5f * s, top - 0.07f * s, p)
                p.style = Paint.Style.FILL; p.color = 0xFF6FCF97.toInt()
                c.save(); c.rotate(-35f, 0.5f * s, top - 0.07f * s)
                c.drawOval(RectF(0.5f * s - 0.09f * s, top - 0.1f * s, 0.5f * s, top - 0.05f * s), p); c.restore()
                c.save(); c.rotate(35f, 0.5f * s, top - 0.07f * s)
                c.drawOval(RectF(0.5f * s, top - 0.1f * s, 0.5f * s + 0.09f * s, top - 0.05f * s), p); c.restore()
            }
            "gorro" -> {
                p.color = 0xFFF08A7E.toInt()
                c.drawArc(RectF(0.24f * s, top - 0.1f * s, 0.76f * s, top + 0.26f * s), 180f, 180f, true, p)
                p.color = 0xFFD8705F.toInt()
                c.drawRoundRect(RectF(0.22f * s, top + 0.04f * s, 0.78f * s, top + 0.1f * s), 0.03f * s, 0.03f * s, p)
                p.color = Color.WHITE
                c.drawCircle(0.5f * s, top - 0.11f * s, 0.045f * s, p)
            }
            "gafas" -> {
                p.color = Color.argb(60, 255, 255, 255)
                for (x in ex) c.drawCircle(x, eyeY, 0.075f * s, p)
                p.style = Paint.Style.STROKE; p.strokeWidth = 0.014f * s; p.color = dark
                for (x in ex) c.drawCircle(x, eyeY, 0.075f * s, p)
                c.drawLine(ex[0] + 0.075f * s, eyeY, ex[1] - 0.075f * s, eyeY, p)
            }
            "bufanda" -> {
                p.color = 0xFFF08A7E.toInt()
                c.drawRoundRect(RectF(0.17f * s, 0.7f * s, 0.83f * s, 0.77f * s), 0.035f * s, 0.035f * s, p)
                p.color = 0xFFD8705F.toInt()
                c.drawRoundRect(RectF(0.6f * s, 0.73f * s, 0.68f * s, 0.86f * s), 0.02f * s, 0.02f * s, p)
            }
            "lazo" -> {
                p.color = 0xFFF4A6C0.toInt()
                val bx = 0.68f * s; val by = top + 0.05f * s
                c.drawPath(Path().apply { moveTo(bx, by); lineTo(bx - 0.08f * s, by - 0.05f * s); lineTo(bx - 0.08f * s, by + 0.05f * s); close() }, p)
                c.drawPath(Path().apply { moveTo(bx, by); lineTo(bx + 0.08f * s, by - 0.05f * s); lineTo(bx + 0.08f * s, by + 0.05f * s); close() }, p)
                p.color = 0xFFE27FA0.toInt()
                c.drawCircle(bx, by, 0.022f * s, p)
            }
            "flor" -> {
                val fx = 0.7f * s; val fy = top + 0.02f * s
                p.color = Color.WHITE
                for (i in 0 until 5) {
                    val a = Math.toRadians(i * 72.0 - 90.0)
                    c.drawCircle(fx + (0.04f * s * Math.cos(a)).toFloat(), fy + (0.04f * s * Math.sin(a)).toFloat(), 0.032f * s, p)
                }
                p.color = 0xFFF2D06B.toInt()
                c.drawCircle(fx, fy, 0.025f * s, p)
            }
            "auriculares" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 0.03f * s; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFF2A2E36.toInt()
                c.drawArc(RectF(0.13f * s, top - 0.06f * s, 0.87f * s, top + 0.5f * s), 195f, 150f, false, p)
                p.style = Paint.Style.FILL; p.color = 0xFF2A2E36.toInt()
                c.drawRoundRect(RectF(0.08f * s, cy - 0.11f * s, 0.18f * s, cy + 0.02f * s), 0.04f * s, 0.04f * s, p)
                c.drawRoundRect(RectF(0.82f * s, cy - 0.11f * s, 0.92f * s, cy + 0.02f * s), 0.04f * s, 0.04f * s, p)
                p.color = 0xFF9BE7C4.toInt()
                c.drawCircle(0.13f * s, cy - 0.045f * s, 0.015f * s, p)
                c.drawCircle(0.87f * s, cy - 0.045f * s, 0.015f * s, p)
            }
            "antenas" -> {
                p.style = Paint.Style.STROKE; p.strokeWidth = 0.014f * s; p.strokeCap = Paint.Cap.ROUND; p.color = 0xFF2A2E36.toInt()
                c.drawPath(Path().apply { moveTo(0.42f * s, top + 0.02f * s); quadTo(0.38f * s, top - 0.06f * s, 0.32f * s, top - 0.11f * s) }, p)
                c.drawPath(Path().apply { moveTo(0.58f * s, top + 0.02f * s); quadTo(0.62f * s, top - 0.06f * s, 0.68f * s, top - 0.11f * s) }, p)
                p.style = Paint.Style.FILL; p.color = 0xFFF08A7E.toInt()
                c.drawCircle(0.32f * s, top - 0.115f * s, 0.028f * s, p)
                c.drawCircle(0.68f * s, top - 0.115f * s, 0.028f * s, p)
                p.color = Color.argb(160, 255, 255, 255)
                c.drawCircle(0.312f * s, top - 0.125f * s, 0.009f * s, p)
                c.drawCircle(0.672f * s, top - 0.125f * s, 0.009f * s, p)
            }
            "copa" -> {
                c.save(); c.rotate(sin(t * TAU * 2) * 5f, 0.5f * s, top + 0.03f * s)
                p.color = 0xFF1E2128.toInt()
                c.drawRoundRect(RectF(0.25f * s, top + 0.0f * s, 0.75f * s, top + 0.05f * s), 0.025f * s, 0.025f * s, p)
                c.drawRoundRect(RectF(0.33f * s, top - 0.17f * s, 0.67f * s, top + 0.02f * s), 0.02f * s, 0.02f * s, p)
                p.color = 0xFFF08A7E.toInt()
                c.drawRect(RectF(0.33f * s, top - 0.04f * s, 0.67f * s, top - 0.005f * s), p)
                p.color = Color.argb(40, 255, 255, 255)
                c.drawRect(RectF(0.36f * s, top - 0.16f * s, 0.4f * s, top - 0.05f * s), p)
                c.restore()
                twinkle(c, 0.62f * s, top - 0.02f * s, 0.035f * s, t, 0f)
            }
            "estrella" -> {
                p.color = 0xFFF2D06B.toInt()
                val sx = 0.7f * s; val sy = top + 0.03f * s; val r = 0.055f * s
                c.drawPath(Path().apply {
                    for (i in 0 until 10) {
                        val rr = if (i % 2 == 0) r else r * 0.45f
                        val a = Math.toRadians(i * 36.0 - 90.0)
                        val x = sx + (rr * Math.cos(a)).toFloat(); val y = sy + (rr * Math.sin(a)).toFloat()
                        if (i == 0) moveTo(x, y) else lineTo(x, y)
                    }
                    close()
                }, p)
                p.color = Color.argb(150, 255, 255, 255)
                c.drawCircle(sx - r * 0.2f, sy - r * 0.15f, r * 0.15f, p)
            }
            "pajarita" -> {
                val bx = 0.5f * s; val by = 0.72f * s
                p.color = 0xFF7A4BD1.toInt()
                c.drawPath(Path().apply { moveTo(bx, by); lineTo(bx - 0.09f * s, by - 0.045f * s); lineTo(bx - 0.09f * s, by + 0.045f * s); close() }, p)
                c.drawPath(Path().apply { moveTo(bx, by); lineTo(bx + 0.09f * s, by - 0.045f * s); lineTo(bx + 0.09f * s, by + 0.045f * s); close() }, p)
                p.color = 0xFF5E36AE.toInt()
                c.drawRoundRect(RectF(bx - 0.022f * s, by - 0.025f * s, bx + 0.022f * s, by + 0.025f * s), 0.01f * s, 0.01f * s, p)
            }
            "cuernitos" -> {
                for (side in intArrayOf(-1, 1)) {
                    val hx = 0.5f * s + side * 0.14f * s
                    p.color = 0xFFF3E3C7.toInt()
                    c.drawPath(Path().apply {
                        moveTo(hx - 0.04f * s, top + 0.05f * s)
                        quadTo(hx - 0.035f * s, top - 0.03f * s, hx + side * 0.025f * s, top - 0.085f * s)
                        quadTo(hx + 0.035f * s, top - 0.03f * s, hx + 0.04f * s, top + 0.05f * s)
                        close()
                    }, p)
                }
            }
            "corona" -> {
                p.color = 0xFFE8C66A.toInt()
                val b = top + 0.04f * s
                c.drawPath(Path().apply {
                    moveTo(0.36f * s, b)
                    lineTo(0.36f * s, top - 0.06f * s); lineTo(0.43f * s, top - 0.01f * s)
                    lineTo(0.5f * s, top - 0.09f * s); lineTo(0.57f * s, top - 0.01f * s)
                    lineTo(0.64f * s, top - 0.06f * s); lineTo(0.64f * s, b); close()
                }, p)
                p.color = 0xFFF08A7E.toInt()
                c.drawCircle(0.5f * s, top + 0.005f * s, 0.016f * s, p)
                twinkle(c, 0.5f * s, top - 0.09f * s, 0.04f * s, t, 0f)
                twinkle(c, 0.36f * s, top - 0.06f * s, 0.03f * s, t, 0.33f)
                twinkle(c, 0.64f * s, top - 0.06f * s, 0.03f * s, t, 0.66f)
            }
        }
    }
}
