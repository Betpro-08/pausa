package com.pausa.app.ui

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.R

/** Lo que queda detrás de la barra de cristal: el fondo de la app y la pantalla actual. */
class Backdrop(val back: GraphicsLayer, val content: GraphicsLayer) {
    private val changes = mutableIntStateOf(0)
    fun changed() = Snapshot.withoutReadObservation { changes.intValue++ }
    fun observe() = changes.intValue

    /** Copias en imagen, solo para lienzos sin aceleración, que no saben dibujar capas. */
    internal val soft = HashMap<GraphicsLayer, ImageBitmap>()

    /** Las listas mueven sus filas sin redibujar la pantalla: el desplazamiento avisa a la barra. */
    val scroll = object : NestedScrollConnection {
        override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset { changed(); return Offset.Zero }
        override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset { changed(); return Offset.Zero }
    }
}

val LocalBackdrop = staticCompositionLocalOf<Backdrop?> { null }

/** Hueco que deja cada pantalla al final para que la barra flotante no tape lo último. */
val LocalBarSpace = compositionLocalOf { 24.dp }

@Composable
fun screenPadding() = PaddingValues(start = 20.dp, end = 20.dp, top = 12.dp, bottom = LocalBarSpace.current)

// Capa propia aquí y en la barra: si compartieran capa, redibujar una redibujaría la otra sin parar
fun Modifier.recordInto(b: Backdrop, layer: GraphicsLayer) = graphicsLayer().drawWithContent {
    if (drawContext.canvas.nativeCanvas.isHardwareAccelerated) {
        layer.record { this@drawWithContent.drawContent() }
        drawLayer(layer)
    } else {
        val img = ImageBitmap(size.width.toInt().coerceAtLeast(1), size.height.toInt().coerceAtLeast(1))
        val screen = drawContext.canvas
        drawContext.canvas = Canvas(img)
        drawContent()
        drawContext.canvas = screen
        drawImage(img)
        b.soft[layer] = img
    }
    b.changed()
}

fun Modifier.backdropScroll(b: Backdrop) = nestedScroll(b.scroll)

class BarItem(val label: String, @DrawableRes val icon: Int)

/**
 * Barra de pestañas flotante de cristal: desenfoca lo que pasa por debajo y, desde Android 13, lo curva en
 * los bordes como una lente. Es el único elemento de cristal de la app, porque es lo único que flota.
 */
@Composable
fun GlassBar(items: List<BarItem>, selected: Int, backdrop: Backdrop, modifier: Modifier = Modifier, onSelect: (Int) -> Unit) {
    val c = P.c
    val blurred = rememberGraphicsLayer()
    var origin by remember { mutableStateOf(Offset.Zero) }
    val pos by animateFloatAsState(selected.toFloat(), tween(340, easing = CubicBezierEasing(0.2f, 0.9f, 0.2f, 1f)), label = "marca")
    var effectFor by remember { mutableStateOf(IntSize.Zero) }
    Row(
        modifier.height(64.dp).onGloballyPositioned { origin = it.positionInRoot() }.graphicsLayer().drawBehind {
            backdrop.observe()
            val radius = CornerRadius(size.height / 2)
            val shape = Path().apply { addRoundRect(RoundRect(size.toRect(), radius)) }
            val hardware = drawContext.canvas.nativeCanvas.isHardwareAccelerated
            val behind: DrawScope.() -> Unit = {
                translate(-origin.x, -origin.y) {
                    listOf(backdrop.back, backdrop.content).forEach { l ->
                        if (hardware) drawLayer(l) else backdrop.soft[l]?.let { drawImage(it) }
                    }
                }
            }
            clipPath(shape) {
                if (!hardware) { drawRect(c.bg); softBlur(c.bg, behind) }
                else if (Build.VERSION.SDK_INT >= 31) {
                    val px = IntSize(size.width.toInt(), size.height.toInt())
                    // El desenfoque se aclara en sus bordes: se hace con un margen que luego queda fuera de la barra
                    val pad = 42.dp.roundToPx()
                    if (effectFor != px) { blurred.renderEffect = glass(size, 14.dp.toPx(), 18.dp.toPx(), pad.toFloat()); effectFor = px }
                    blurred.record(size = IntSize(px.width + 2 * pad, px.height + 2 * pad)) {
                        drawRect(c.bg)
                        translate(pad.toFloat(), pad.toFloat()) { behind() }
                    }
                    drawRect(c.bg)
                    translate(-pad.toFloat(), -pad.toFloat()) { drawLayer(blurred) }
                } else drawRect(c.bg)
                // antes de Android 12 no hay desenfoque: la barra es casi opaca para que se lea
                val alpha = if (hardware && Build.VERSION.SDK_INT < 31) 0.94f else 0.72f // con un botón de color debajo, el texto sigue por encima de 4,5:1
                drawRect((if (c.dark) c.surface2 else c.surface).copy(alpha = alpha))
                val m = 6.dp.toPx(); val cell = (size.width - 2 * m) / items.size
                drawRoundRect((if (c.dark) Color.White else Color.Black).copy(alpha = if (c.dark) 0.14f else 0.08f),
                    Offset(m + cell * pos, m), Size(cell, size.height - 2 * m), radius)
            }
            // filo de luz, como el canto de un cristal
            val w = 1.dp.toPx()
            val edge = if (c.dark) Color.White else Color.Black
            drawRoundRect(Brush.verticalGradient(listOf(edge.copy(alpha = if (c.dark) 0.45f else 0.10f), edge.copy(alpha = 0.10f), edge.copy(alpha = 0.22f))),
                Offset(w / 2, w / 2), Size(size.width - w, size.height - w), radius, style = Stroke(w))
        }.padding(6.dp)
    ) {
        items.forEachIndexed { i, t ->
            val tint = if (i == selected) c.accent else c.text
            Column(
                Modifier.weight(1f).fillMaxHeight().clip(CircleShape).selectable(i == selected, role = Role.Tab) { onSelect(i) },
                verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(painterResource(t.icon), null, Modifier.size(24.dp), tint = tint)
                Text(t.label, color = c.text, fontSize = 12.sp, lineHeight = 15.sp, fontWeight = FontWeight.Medium, maxLines = 1, softWrap = false)
            }
        }
    }
}

/** Cerca del borde se muestrea hacia dentro: la imagen se curva como en el canto de una lente. */
private const val LENS = """
    uniform shader src;
    uniform float2 size;
    uniform float edge;
    uniform float pad;
    half4 main(float2 q) {
        float2 p = q - pad;
        float r = size.y * 0.5;
        float2 c = float2(clamp(p.x, r, size.x - r), r);
        float2 v = p - c;
        float d = length(v);
        float t = clamp((d - (r - edge)) / edge, 0.0, 1.0);
        float2 n = d > 0.001 ? v / d : float2(0.0);
        return src.eval(q - n * t * t * edge * 1.4);
    }
"""

@androidx.annotation.RequiresApi(31)
private fun glass(size: Size, blur: Float, edge: Float, pad: Float): androidx.compose.ui.graphics.RenderEffect {
    val b = RenderEffect.createBlurEffect(blur, blur, Shader.TileMode.CLAMP)
    if (Build.VERSION.SDK_INT < 33) return b.asComposeRenderEffect()
    // si el móvil no admite la lente, queda el desenfoque solo
    val s = try { RuntimeShader(LENS) } catch (_: IllegalArgumentException) { return b.asComposeRenderEffect() }
    s.setFloatUniform("size", size.width, size.height)
    s.setFloatUniform("edge", edge)
    s.setFloatUniform("pad", pad)
    return RenderEffect.createChainEffect(RenderEffect.createRuntimeShaderEffect(s, "src"), b).asComposeRenderEffect()
}

/** Lienzo sin aceleración (capturas): desenfoque a mano reduciendo la imagen. */
private fun DrawScope.softBlur(bg: Color, behind: DrawScope.() -> Unit) {
    val k = 6
    val w = (size.width / k).toInt() + 1; val h = (size.height / k).toInt() + 1
    val img = ImageBitmap(w, h)
    CanvasDrawScope().draw(this, layoutDirection, Canvas(img), Size(w.toFloat(), h.toFloat())) { drawRect(bg); scale(1f / k, 1f / k, Offset.Zero) { behind() } }
    val bmp = img.asAndroidBitmap()
    var px = IntArray(w * h).also { bmp.getPixels(it, 0, w, 0, 0, w, h) }
    repeat(4) { pass ->
        val src = px; px = IntArray(w * h)
        for (y in 0 until h) for (x in 0 until w) {
            var r = 0; var g = 0; var b = 0
            for (d in -3..3) {
                val p = if (pass % 2 == 0) src[y * w + (x + d).coerceIn(0, w - 1)] else src[(y + d).coerceIn(0, h - 1) * w + x]
                r += p shr 16 and 255; g += p shr 8 and 255; b += p and 255
            }
            px[y * w + x] = android.graphics.Color.rgb(r / 7, g / 7, b / 7)
        }
    }
    bmp.setPixels(px, 0, w, 0, 0, w, h)
    drawImage(img, dstSize = IntSize(w * k, h * k), filterQuality = FilterQuality.Medium)
}

/** Icono del juego propio de Pausa. */
@Composable
fun Glyph(@DrawableRes icon: Int, size: Dp = 24.dp, tint: Color = P.c.text, desc: String? = null, modifier: Modifier = Modifier) =
    Icon(painterResource(icon), desc, modifier.size(size), tint = tint)

/** Los logros, retos y felicitaciones se guardan con un símbolo: aquí se traduce al icono dibujado. */
@DrawableRes
fun glyphOf(symbol: String): Int = when (symbol.removeSuffix("\uFE0F")) {
    "🌱" -> R.drawable.g_semilla; "🔥" -> R.drawable.g_fuego; "⚡" -> R.drawable.g_rayo; "🌙" -> R.drawable.g_luna
    "🏔" -> R.drawable.g_montana; "🕊", "🍃" -> R.drawable.g_hoja; "🤲" -> R.drawable.g_movil; "😴" -> R.drawable.g_dormir
    "☀" -> R.drawable.g_manana; "🎯" -> R.drawable.g_diana; "🧘", "💪" -> R.drawable.g_calma; "⏳" -> R.drawable.g_arena
    "🛡" -> R.drawable.g_escudo; "🚪" -> R.drawable.g_puerta; "🏅" -> R.drawable.g_medalla; "🌳", "✨" -> R.drawable.g_arbol
    "⏱" -> R.drawable.g_reloj; "📚" -> R.drawable.g_libro; "🛍" -> R.drawable.g_bolsa; "🎴" -> R.drawable.g_carta
    else -> R.drawable.g_copa
}
