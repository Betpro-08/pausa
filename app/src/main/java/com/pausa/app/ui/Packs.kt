package com.pausa.app.ui

import android.graphics.Typeface
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.pausa.app.data.Store
import com.pausa.app.logic.ChestResult
import com.pausa.app.logic.ChestTier
import com.pausa.app.logic.Mood
import com.pausa.app.logic.Pet
import com.pausa.app.logic.PetLook
import com.pausa.app.logic.Rarity
import com.pausa.app.logic.Shop
import com.pausa.app.logic.ShopItem
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.sin

// =====================================================================
//  Sobres
// =====================================================================

/** Estilo de cada sobre: lámina metálica, color del logo y del texto. */
private class PackStyle(val foil: List<Color>, val logo: List<Color>, val disc: Color, val text: Color, val name: String)

private fun packStyle(t: ChestTier) = when (t) {
    ChestTier.MADERA -> PackStyle(
        listOf(Color(0xFF5A2E15), Color(0xFFB8733F), Color(0xFFF2C095), Color(0xFFC27C45), Color(0xFF6A3719), Color(0xFFD69361), Color(0xFF7A4220)),
        listOf(Color(0xFFFFE3C4), Color(0xFFF2B98A)), Color(0xFF241510), Color(0xFFFFEBD6), "BRONCE")
    ChestTier.PLATA -> PackStyle(
        listOf(Color(0xFF59626F), Color(0xFFB9C3CF), Color(0xFFFFFFFF), Color(0xFFA9B4C2), Color(0xFF5E6876), Color(0xFFDCE3EC), Color(0xFF7B8594)),
        listOf(Color(0xFF9BE7C4), Color(0xFF5FCFA0)), Color(0xFF12161C), Color(0xFF232830), "PLATA")
    ChestTier.ORO -> PackStyle(
        listOf(Color(0xFF7A4E0C), Color(0xFFDDAA3A), Color(0xFFFFF3BE), Color(0xFFE8B946), Color(0xFF8E5B10), Color(0xFFF6D677), Color(0xFFA16A16)),
        listOf(Color(0xFFFFF6D2), Color(0xFFFFD25E)), Color(0xFF2A1A06), Color(0xFF4A2E05), "ORO")
    ChestTier.DIAMANTE -> PackStyle(
        listOf(Color(0xFF8FE9FF), Color(0xFFE2D6FF), Color(0xFFFFFFFF), Color(0xFFFFC8EC), Color(0xFFA6D9FF), Color(0xFFC6FFEC), Color(0xFFD9C9FF)),
        listOf(Color(0xFF6BE3FF), Color(0xFFB98CFF), Color(0xFFFF8FD0)), Color(0xFF121528), Color(0xFF2B2F52), "DIAMANTE")
}

private val textPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)

private fun DrawScope.text(s: String, x: Float, y: Float, size: Float, color: Color, bold: Boolean = true, spacing: Float = 0f, shadow: Boolean = false) {
    textPaint.textSize = size
    textPaint.color = color.toArgb()
    textPaint.textAlign = android.graphics.Paint.Align.CENTER
    textPaint.typeface = Typeface.create(Typeface.DEFAULT, if (bold) Typeface.BOLD else Typeface.NORMAL)
    textPaint.letterSpacing = spacing
    if (shadow) textPaint.setShadowLayer(size * 0.15f, 0f, size * 0.06f, android.graphics.Color.argb(90, 0, 0, 0)) else textPaint.clearShadowLayer()
    drawContext.canvas.nativeCanvas.drawText(s, x, y, textPaint)
}

/** Logo de Pausa: anillo con el símbolo de pausa. */
fun DrawScope.drawPausaLogo(center: Offset, r: Float, brush: Brush) {
    drawCircle(brush, r * 0.92f, center, style = Stroke(r * 0.16f))
    val bw = r * 0.3f; val bh = r * 0.82f; val gap = r * 0.18f
    drawRoundRect(brush, Offset(center.x - gap / 2 - bw, center.y - bh / 2), Size(bw, bh), CornerRadius(r * 0.05f))
    drawRoundRect(brush, Offset(center.x + gap / 2, center.y - bh / 2), Size(bw, bh), CornerRadius(r * 0.05f))
}

private fun frac(x: Float) = x - floor(x)

/** Dibuja el sobre completo (sin recortes). t: tiempo para el brillo que recorre la lámina. */
private fun DrawScope.drawPackFull(tier: ChestTier, t: Float) {
    val st = packStyle(tier)
    val w = size.width; val h = size.height
    val seal = h * 0.075f
    val amp = h * 0.012f
    val teeth = 16
    // Silueta: sellos dentados arriba y abajo, cuerpo un poco abombado
    val shape = Path().apply {
        moveTo(0f, amp)
        for (i in 0 until teeth) {
            val x0 = w * i / teeth
            lineTo(x0 + w / teeth / 2, 0f); lineTo(x0 + w / teeth, amp)
        }
        lineTo(w, seal)
        lineTo(w * 0.975f, seal + h * 0.01f)
        quadraticTo(w * 0.995f, h / 2, w * 0.975f, h - seal - h * 0.01f)
        lineTo(w, h - seal)
        lineTo(w, h - amp)
        for (i in teeth - 1 downTo 0) {
            val x0 = w * i / teeth
            lineTo(x0 + w / teeth / 2, h); lineTo(x0, h - amp)
        }
        lineTo(0f, h - seal)
        lineTo(w * 0.025f, h - seal - h * 0.01f)
        quadraticTo(w * 0.005f, h / 2, w * 0.025f, seal + h * 0.01f)
        lineTo(0f, seal)
        close()
    }
    // Lámina metálica
    drawPath(shape, Brush.linearGradient(st.foil, Offset(0f, 0f), Offset(w * 1.1f, h * 0.9f)))
    clipPath(shape) {
        if (tier == ChestTier.DIAMANTE) {
            // Facetas de diamante
            val cell = w / 7f
            var row = 0
            var y = seal
            while (y < h - seal) {
                var col = 0
                var x = if (row % 2 == 0) 0f else -cell / 2
                while (x < w) {
                    val tri = Path().apply { moveTo(x, y); lineTo(x + cell, y); lineTo(x + cell / 2, y + cell * 0.8f); close() }
                    drawPath(tri, if ((row + col) % 2 == 0) Color.White.copy(alpha = 0.14f) else Color(0xFF6B5BD6).copy(alpha = 0.06f))
                    x += cell; col++
                }
                y += cell * 0.8f; row++
            }
            // Destello arcoíris
            drawRect(Brush.linearGradient(listOf(Color(0x00FFFFFF), Color(0x55FF9AD5), Color(0x5580E6FF), Color(0x55C7FF9A), Color(0x00FFFFFF)),
                Offset(w * (frac(t / 5f) * 2f - 0.8f), 0f), Offset(w * (frac(t / 5f) * 2f + 0.2f), h)))
        }
        // Volumen: bordes más oscuros, centro con luz
        drawRect(Brush.horizontalGradient(0f to Color.Black.copy(alpha = 0.38f), 0.16f to Color.Transparent, 0.42f to Color.White.copy(alpha = 0.1f),
            0.62f to Color.Transparent, 0.85f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.42f)))
        drawRect(Brush.verticalGradient(0f to Color.Transparent, (seal / h) to Color.Transparent, (seal / h + 0.001f) to Color.Black.copy(alpha = 0.28f),
            (seal / h + 0.07f) to Color.Transparent, (1f - seal / h - 0.07f) to Color.Transparent, (1f - seal / h - 0.001f) to Color.Black.copy(alpha = 0.3f),
            (1f - seal / h) to Color.Transparent))
        // Arrugas del plástico
        val crease = { x1: Float, y1: Float, x2: Float, y2: Float ->
            drawLine(Color.White.copy(alpha = 0.22f), Offset(x1, y1), Offset(x2, y2), w * 0.006f, StrokeCap.Round)
            drawLine(Color.Black.copy(alpha = 0.14f), Offset(x1 + w * 0.008f, y1 + w * 0.004f), Offset(x2 + w * 0.008f, y2 + w * 0.004f), w * 0.006f, StrokeCap.Round)
        }
        crease(w * 0.06f, h * 0.2f, w * 0.18f, h * 0.13f)
        crease(w * 0.82f, h * 0.88f, w * 0.95f, h * 0.8f)
        crease(w * 0.05f, h * 0.74f, w * 0.14f, h * 0.84f)
        crease(w * 0.88f, h * 0.16f, w * 0.95f, h * 0.27f)
        // Sellos con estrías
        for (yy in listOf(0f to seal, (h - seal) to h)) {
            drawRect(Color.Black.copy(alpha = 0.08f), Offset(0f, yy.first), Size(w, yy.second - yy.first))
            var x = w * 0.01f
            while (x < w) {
                drawLine(Color.White.copy(alpha = 0.18f), Offset(x, yy.first + h * 0.012f), Offset(x, yy.second - h * 0.008f), w * 0.004f)
                drawLine(Color.Black.copy(alpha = 0.12f), Offset(x + w * 0.006f, yy.first + h * 0.012f), Offset(x + w * 0.006f, yy.second - h * 0.008f), w * 0.004f)
                x += w * 0.022f
            }
        }
        // Brillo que recorre la lámina
        val p = frac(t / 3.6f) * 2.4f - 0.7f
        drawRect(Brush.linearGradient(listOf(Color.Transparent, Color.White.copy(alpha = 0.32f), Color.Transparent),
            Offset(w * p, h * 0.0f), Offset(w * (p + 0.35f), h * 0.35f)))
    }
    // Línea para rasgar
    val tearY = seal + h * 0.05f
    var x = w * 0.06f
    while (x < w * 0.94f) {
        drawLine(st.text.copy(alpha = 0.45f), Offset(x, tearY), Offset(x + w * 0.025f, tearY), w * 0.006f)
        x += w * 0.045f
    }
    for (side in listOf(0f, w)) {
        val dir = if (side == 0f) 1f else -1f
        drawPath(Path().apply { moveTo(side, tearY - h * 0.012f); lineTo(side + dir * w * 0.03f, tearY); lineTo(side, tearY + h * 0.012f); close() }, Color.Black.copy(alpha = 0.55f))
    }
    // Textos
    text("PAUSA", w / 2, seal + h * 0.13f, w * 0.07f, st.text, spacing = 0.45f)
    // Emblema central con el logo
    val c = Offset(w / 2, h * 0.47f)
    val R = w * 0.25f
    drawCircle(Color.Black.copy(alpha = 0.25f), R * 1.12f, c + Offset(0f, R * 0.06f))
    drawCircle(Brush.linearGradient(listOf(st.foil[2], st.foil[0], st.foil[5]), c - Offset(R, R), c + Offset(R, R)), R * 1.1f, c)
    drawCircle(Brush.radialGradient(listOf(st.disc.copy(alpha = 0.92f), st.disc), c, R), R, c)
    drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.12f), Color.Transparent), c - Offset(R * 0.3f, R * 0.4f), R * 0.8f), R, c)
    val logoBrush = if (st.logo.size > 2) Brush.sweepGradient(st.logo + st.logo.first(), c) else Brush.verticalGradient(st.logo, c.y - R, c.y + R)
    drawPausaLogo(c, R * 0.6f, logoBrush)
    text("SOBRE DE ${st.name}", w / 2, h * 0.78f, w * 0.075f, st.text, spacing = 0.12f)
    text("1 CARTA · COSMÉTICO", w / 2, h * 0.835f, w * 0.045f, st.text.copy(alpha = 0.75f), bold = false, spacing = 0.18f)
    // Contorno
    drawPath(shape, Color.Black.copy(alpha = 0.35f), style = Stroke(w * 0.006f))
}

/**
 * Sobre. tear: 0..1 cuánto se ha rasgado la tira de arriba. fly: 0..1 la tira sale volando.
 */
@Composable
fun PackArt(tier: ChestTier, width: Dp, modifier: Modifier = Modifier, tear: Float = 0f, fly: Float = 0f, animate: Boolean = true) {
    val time by rememberFrameTime(animate)
    Canvas(modifier.size(width, width * 1.5f)) {
        val w = size.width; val h = size.height
        val tearY = h * 0.075f + h * 0.05f
        val cut = tear.coerceIn(0f, 1f) * w
        // Borde rasgado irregular
        val jag = Path().apply {
            moveTo(0f, tearY)
            var x = 0f; var i = 0
            while (x < cut) {
                x = minOf(cut, x + w * 0.03f)
                lineTo(x, tearY + (if (i % 2 == 0) 1 else -1) * h * (0.004f + 0.004f * abs(sin(i * 2.3f))))
                i++
            }
        }
        val body = Path().apply {
            addPath(jag)
            lineTo(cut, tearY); lineTo(w, tearY); lineTo(w, h); lineTo(0f, h); close()
        }
        clipPath(body) { drawPackFull(tier, time) }
        if (tear > 0f) drawLine(Color.Black.copy(alpha = 0.35f), Offset(0f, tearY), Offset(cut, tearY), w * 0.008f)
        if (fly < 1f) {
            withTransform({
                translate(fly * w * 0.7f, -fly * h * 0.6f)
                rotate(fly * 50f, Offset(w / 2, tearY))
            }) {
                // Parte aún pegada
                clipRect(cut, -h, w, tearY + 1f) { drawPackFull(tier, time) }
                // Parte arrancada: se levanta desde el punto del corte
                if (cut > 0f) {
                    val strip = Path().apply {
                        moveTo(0f, -h); lineTo(cut, -h); lineTo(cut, tearY)
                        val pts = mutableListOf<Offset>()
                        var x = 0f; var i = 0
                        pts += Offset(0f, tearY)
                        while (x < cut) {
                            x = minOf(cut, x + w * 0.03f)
                            pts += Offset(x, tearY + (if (i % 2 == 0) 1 else -1) * h * (0.004f + 0.004f * abs(sin(i * 2.3f)))); i++
                        }
                        pts.reversed().forEach { lineTo(it.x, it.y) }
                        close()
                    }
                    rotate(-14f * minOf(1f, tear * 2.5f), Offset(cut, tearY)) {
                        clipPath(strip) { drawPackFull(tier, time) }
                    }
                }
            }
        }
    }
}

// =====================================================================
//  Cartas
// =====================================================================

private fun Color.mix(o: Color, f: Float) = Color(red + (o.red - red) * f, green + (o.green - green) * f, blue + (o.blue - blue) * f, alpha)

private fun gems(r: Rarity) = when (r) { Rarity.COMUN -> 1; Rarity.RARO -> 2; Rarity.EPICO -> 3; Rarity.LEGENDARIO -> 4; Rarity.MITICO -> 5 }

/** Carta de un cosmético, con marco del color de su rareza. */
@Composable
fun ItemCard(item: ShopItem, look: PetLook, width: Dp, modifier: Modifier = Modifier, animate: Boolean = true) {
    val rc = Color(item.rarity.color)
    val time by rememberFrameTime(animate && item.rarity >= Rarity.EPICO)
    val number = remember(item.id) { Shop.items.filter { it.price > 0 }.indexOfFirst { it.id == item.id } + 1 }
    val total = remember { Shop.items.count { it.price > 0 } }
    val shown = when (item.kind) {
        "body" -> look.copy(body = item.skin!!); "eyes" -> look.copy(eyes = item.skin!!)
        "acc" -> look.copy(acc = item.id); "face" -> look.copy(face = item.id); "neck" -> look.copy(neck = item.id); "outfit" -> look.copy(outfit = item.id); else -> look
    }
    val frame = when (item.rarity) {
        Rarity.LEGENDARIO -> Brush.sweepGradient(listOf(Color(0xFFFF5E8A), Color(0xFFFFC75E), Color(0xFF6BE3FF), Color(0xFFB98CFF), Color(0xFFFF5E8A)))
        Rarity.MITICO -> Brush.linearGradient(listOf(Color(0xFFFFF3BE), Color(0xFFD9A43A), Color(0xFF8E5B10), Color(0xFFF6D677), Color(0xFFB07A1C)))
        else -> Brush.linearGradient(listOf(rc.mix(Color.White, 0.5f), rc, rc.mix(Color.Black, 0.45f), rc.mix(Color.White, 0.2f)))
    }
    Box(modifier.size(width, width * 1.42f).clip(RoundedCornerShape(width * 0.08f)).background(frame).padding(width * 0.03f)) {
        Column(
            Modifier.fillMaxSize().clip(RoundedCornerShape(width * 0.06f))
                .background(Brush.verticalGradient(listOf(Color(0xFF1E222B), Color(0xFF0E1015))))
                .padding(width * 0.05f)
        ) {
            // Cabecera: nombre y gemas de rareza
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(item.name, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (width.value * 0.085f).sp, maxLines = 1, modifier = Modifier.weight(1f))
                Canvas(Modifier.size(width * 0.045f * gems(item.rarity) + width * 0.01f, width * 0.06f)) {
                    val g = size.height * 0.75f
                    repeat(gems(item.rarity)) { i ->
                        val cx = g * 0.55f + i * size.width / gems(item.rarity).coerceAtLeast(1)
                        val cy = size.height / 2
                        drawPath(Path().apply { moveTo(cx, cy - g / 2); lineTo(cx + g / 2.4f, cy); lineTo(cx, cy + g / 2); lineTo(cx - g / 2.4f, cy); close() },
                            Brush.verticalGradient(listOf(rc.mix(Color.White, 0.6f), rc), cy - g / 2, cy + g / 2))
                    }
                }
            }
            Spacer(Modifier.height(width * 0.035f))
            // Ventana con la ilustración
            Box(
                Modifier.fillMaxWidth().weight(1f).clip(RoundedCornerShape(width * 0.045f))
                    .background(Brush.radialGradient(listOf(rc.copy(alpha = 0.5f), Color(0xFF13161C)), radius = width.value * 2.2f))
                    .border(1.dp, rc.copy(alpha = 0.6f), RoundedCornerShape(width * 0.045f)),
                contentAlignment = Alignment.Center
            ) {
                if (item.kind == "bg") {
                    AppBackground(item.bg!!, Modifier.fillMaxSize(), animate = animate)
                } else {
                    // Rayos suaves detrás
                    Canvas(Modifier.fillMaxSize()) {
                        val c = Offset(size.width / 2, size.height * 0.55f)
                        rotate(time * 8f, c) {
                            for (i in 0 until 12) {
                                val a = Math.toRadians(i * 30.0).toFloat()
                                val r = size.maxDimension
                                drawPath(Path().apply {
                                    moveTo(c.x, c.y)
                                    lineTo(c.x + kotlin.math.cos(a - 0.09f) * r, c.y + sin(a - 0.09f) * r)
                                    lineTo(c.x + kotlin.math.cos(a + 0.09f) * r, c.y + sin(a + 0.09f) * r); close()
                                }, rc.copy(alpha = 0.08f))
                            }
                        }
                    }
                    PetView(Mood.HAPPY, shown, width * 0.62f, animate = animate)
                }
            }
            Spacer(Modifier.height(width * 0.035f))
            Text(listOf(Shop.kindName(item.kind), item.tag).filter { it.isNotEmpty() }.joinToString(", "),
                color = Color.White.copy(alpha = 0.6f), fontSize = (width.value * 0.055f).sp, maxLines = 1)
            Spacer(Modifier.height(width * 0.025f))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.clip(CircleShape).background(Brush.horizontalGradient(listOf(rc.mix(Color.White, 0.25f), rc))).padding(horizontal = width * 0.04f, vertical = width * 0.012f)) {
                    Text(item.rarity.label, color = Color(0xFF101216), fontWeight = FontWeight.Bold, fontSize = (width.value * 0.05f).sp, letterSpacing = 0.8.sp)
                }
                Spacer(Modifier.weight(1f))
                Canvas(Modifier.size(width * 0.07f)) {
                    drawPausaLogo(center, size.minDimension / 2, Brush.linearGradient(listOf(Color(0xFF9BE7C4), Color(0xFF5FCFA0))))
                }
                Spacer(Modifier.width(width * 0.02f))
                Text("${"%03d".format(number)}/$total", color = Color.White.copy(alpha = 0.45f), fontSize = (width.value * 0.045f).sp)
            }
        }
        // Lámina holográfica para épicas o mejores
        if (item.rarity >= Rarity.EPICO) {
            Canvas(Modifier.fillMaxSize()) {
                val p = frac(time / 3f) * 2.6f - 0.8f
                val colors = if (item.rarity == Rarity.EPICO) listOf(Color.Transparent, Color.White.copy(alpha = 0.18f), Color.Transparent)
                else listOf(Color.Transparent, Color(0x33FF9AD5), Color(0x3380E6FF), Color(0x33FFF59A), Color.Transparent)
                drawRect(Brush.linearGradient(colors, Offset(size.width * p, 0f), Offset(size.width * (p + 0.6f), size.height * 0.6f)))
            }
        }
    }
}

/** Reverso de la carta. */
@Composable
fun CardBack(width: Dp, accent: Color, modifier: Modifier = Modifier) {
    Box(
        modifier.size(width, width * 1.42f).clip(RoundedCornerShape(width * 0.08f))
            .background(Brush.linearGradient(listOf(accent.mix(Color.White, 0.3f), accent.mix(Color.Black, 0.4f))))
            .padding(width * 0.03f)
    ) {
        Canvas(Modifier.fillMaxSize().clip(RoundedCornerShape(width * 0.06f))) {
            drawRect(Brush.verticalGradient(listOf(Color(0xFF1A1F33), Color(0xFF0D0F1A))))
            var x = -size.height
            while (x < size.width) {
                drawLine(accent.copy(alpha = 0.12f), Offset(x, 0f), Offset(x + size.height, size.height), size.width * 0.01f)
                x += size.width * 0.08f
            }
            drawCircle(Color(0xFF0D0E11), size.width * 0.26f, center)
            drawCircle(accent.copy(alpha = 0.6f), size.width * 0.26f, center, style = Stroke(size.width * 0.015f))
            drawPausaLogo(center, size.width * 0.16f, Brush.linearGradient(listOf(Color(0xFF9BE7C4), accent)))
            text("PAUSA", size.width / 2, size.height * 0.85f, size.width * 0.08f, Color.White.copy(alpha = 0.7f), spacing = 0.4f)
        }
    }
}

// =====================================================================
//  Abrir un sobre
// =====================================================================

private fun tierAccent(t: ChestTier) = when (t) {
    ChestTier.MADERA -> Color(0xFFD69361); ChestTier.PLATA -> Color(0xFFC9D1DB)
    ChestTier.ORO -> Color(0xFFF2C04D); ChestTier.DIAMANTE -> Color(0xFF9FD8FF)
}

/**
 * Apertura de un sobre: se desliza el dedo por la línea de puntos para rasgarlo,
 * sale la carta boca abajo y se da la vuelta.
 * previewTear / preset: solo para vistas previas.
 */
@Composable
fun PackReveal(tier: ChestTier, onClose: () -> Unit, previewTear: Float? = null, preset: ChestResult? = null) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val density = LocalDensity.current
    var result by remember { mutableStateOf(preset) }
    val tear = remember { Animatable(previewTear ?: if (preset != null) 1f else 0f) }
    val fly = remember { Animatable(if (preset != null) 1f else 0f) }
    val rise = remember { Animatable(if (preset != null) 1f else 0f) }
    val flip = remember { Animatable(if (preset != null) 1f else 0f) }
    val scope = rememberCoroutineScope()
    var opening by remember { mutableStateOf(false) }
    val look = remember { Pet.look(ctx) }
    val packW = 210.dp
    val cardW = 176.dp

    fun finish() {
        if (opening || result != null) return
        opening = true
        scope.launch {
            tear.animateTo(1f, tween(180))
            result = Shop.openChest(st, tier)
            Ui.bump()
            launch { fly.animateTo(1f, tween(450, easing = FastOutSlowInEasing)) }
            rise.animateTo(1f, tween(1100, easing = FastOutSlowInEasing))
            flip.animateTo(1f, tween(650, easing = FastOutSlowInEasing))
        }
    }

    Column(
        Modifier.clip(RoundedCornerShape(28.dp)).background(P.c.surface).padding(vertical = 22.dp, horizontal = 18.dp).fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val r = result
        val revealed = r != null && flip.value > 0.5f
        Text(
            when { !revealed -> tier.label; r?.item != null -> "¡${r.rarity.label}!"; else -> "¡Colección completa!" },
            style = MaterialTheme.typography.headlineMedium,
            color = if (revealed && r != null) Color(r.rarity.color) else P.c.text
        )
        Spacer(Modifier.height(8.dp))
        Box(Modifier.size(300.dp, 400.dp), contentAlignment = Alignment.BottomCenter) {
            // Resplandor de la rareza
            if (revealed && r != null) {
                val glow = Color(r.rarity.color)
                Canvas(Modifier.fillMaxSize()) {
                    val c = Offset(size.width / 2, size.height * 0.45f)
                    drawCircle(Brush.radialGradient(listOf(glow.copy(alpha = 0.55f), Color.Transparent), c, size.width * 0.6f), size.width * 0.6f, c)
                }
            }
            // Carta: sale del sobre y se da la vuelta
            val riseUp = with(density) { (-150).dp.toPx() }
            val settle = with(density) { (-40).dp.toPx() }
            Box(
                Modifier.padding(bottom = 30.dp).graphicsLayer {
                    translationY = if (flip.value > 0f) riseUp + (settle - riseUp) * flip.value else riseUp * rise.value
                    rotationY = 180f * (1f - flip.value)
                    cameraDistance = 14f * density.density
                    val sc = 1f + 0.12f * flip.value
                    scaleX = sc; scaleY = sc
                }
            ) {
                if (flip.value < 0.5f || r == null) CardBack(cardW, tierAccent(tier))
                else if (r.item != null) ItemCard(r.item, look, cardW)
                else CardBack(cardW, Color(0xFF9BE7C4))
            }
            // Sobre (delante de la carta); al salir la carta se va hacia abajo
            val dropPx = with(density) { 260.dp.toPx() }
            PackArt(
                tier, packW,
                Modifier.graphicsLayer {
                    translationY = dropPx * ((rise.value - 0.45f) / 0.55f).coerceIn(0f, 1f)
                    alpha = 1f - ((rise.value - 0.55f) / 0.45f).coerceIn(0f, 1f)
                }.pointerInput(Unit) {
                    detectHorizontalDragGestures { _, dx ->
                        if (previewTear != null || opening) return@detectHorizontalDragGestures
                        val v = (tear.value + dx / size.width).coerceIn(tear.value, 1f)
                        scope.launch { tear.snapTo(v) }
                        if (v > 0.9f) finish()
                    }
                },
                tear = tear.value, fly = fly.value,
            )
            // Pista: dedo que recorre la línea
            if (result == null && tear.value < 0.05f && previewTear == null) {
                val inf = rememberInfiniteTransition(label = "hint")
                val hx by inf.animateFloat(0f, 1f, infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing)), label = "hx")
                Box(
                    Modifier.align(Alignment.TopCenter).padding(top = 113.dp)
                        .offset(x = (packW * (hx - 0.5f) * 0.85f)).alpha(1f - hx * 0.6f)
                        .size(22.dp).clip(CircleShape).background(Color.White.copy(alpha = 0.85f))
                        .border(3.dp, P.c.accent, CircleShape)
                )
            }
        }
        Spacer(Modifier.height(10.dp))
        if (r == null) {
            Text("Desliza el dedo por la línea de puntos para abrirlo", color = P.c.muted, textAlign = TextAlign.Center)
            Spacer(Modifier.height(4.dp))
            Text("Abrir sin deslizar", color = P.c.accent, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { finish() }.padding(14.dp))
        } else if (revealed) {
            if (r.item != null) {
                Text("${Shop.kindName(r.item.kind)}. Ya es tuyo", color = P.c.muted)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Equipar", { Shop.equip(st, r.item); Ui.bump(); onClose() })
                GhostButton("Guardar", onClose)
            } else {
                Text("Ya tienes todo lo de esta rareza: te llevas ${r.coins} semillas.", color = P.c.muted, textAlign = TextAlign.Center)
                Spacer(Modifier.height(12.dp))
                PrimaryButton("Guardar las semillas", onClose)
            }
        } else {
            Spacer(Modifier.height(120.dp))
        }
    }
}

@Composable
fun PackDialog(tier: ChestTier, onClose: () -> Unit) {
    Dialog(onDismissRequest = onClose) { PackReveal(tier, onClose) }
}

/** Panel con los sobres sin abrir y sus probabilidades. */
@Composable
fun PacksPanel() {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val packs = remember(Ui.tick) { st.chests }
    var opening by remember { mutableStateOf<ChestTier?>(null) }
    Panel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            ChestTier.entries.forEach { t ->
                val n = packs.count { it == t.id }
                Column(
                    Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).clickable(enabled = n > 0) { opening = t }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box {
                        PackArt(t, 58.dp, Modifier.padding(top = 6.dp, end = 6.dp).alpha(if (n > 0) 1f else 0.3f), animate = n > 0)
                        if (n > 0) Box(
                            Modifier.align(Alignment.TopEnd).clip(CircleShape).background(P.c.accent).padding(horizontal = 7.dp, vertical = 2.dp)
                        ) { Text("$n", color = P.c.onAccent, fontSize = 12.sp, fontWeight = FontWeight.Bold) }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(t.label.removePrefix("Sobre de ").replaceFirstChar { it.uppercase() }, color = if (n > 0) P.c.text else P.c.muted, fontSize = 13.sp)
                    Text(if (n > 0) "Abrir" else "Ninguno", color = if (n > 0) P.c.accent else P.c.muted, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        val names = listOf(Rarity.COMUN, Rarity.RARO, Rarity.EPICO, Rarity.LEGENDARIO)
        ChestTier.entries.forEach { t ->
            Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(t.label.removePrefix("Sobre de ").replaceFirstChar { it.uppercase() }, color = P.c.text, fontSize = 12.sp, modifier = Modifier.width(66.dp))
                Row(Modifier.weight(1f).height(8.dp).clip(CircleShape)) {
                    names.forEachIndexed { i, r ->
                        if (t.odds[i] > 0) Box(Modifier.weight(t.odds[i].toFloat()).fillMaxHeight().background(Color(r.color)))
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(names.indices.filter { t.odds[it] > 0 }.joinToString("  ") { "${t.odds[it]}\u00A0%" }, color = P.c.muted, fontSize = 11.sp, modifier = Modifier.width(112.dp))
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            names.forEach { r ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(8.dp).clip(CircleShape).background(Color(r.color))); Spacer(Modifier.width(4.dp))
                    Text(r.label, color = P.c.muted, fontSize = 11.sp)
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        Text("Los objetos legendarios nunca salen en sobres: solo se consiguen en la tienda.", color = rarityText(Rarity.MITICO), fontSize = 13.sp)
    }
    opening?.let { t -> PackDialog(t) { opening = null; Ui.bump() } }
}
