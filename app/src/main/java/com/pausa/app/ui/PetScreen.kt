package com.pausa.app.ui

import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pausa.app.data.Store
import com.pausa.app.logic.Gamification
import com.pausa.app.logic.Mood
import com.pausa.app.logic.Pet
import com.pausa.app.logic.Shop
import com.pausa.app.logic.ShopItem
import com.pausa.app.logic.Rarity
import com.pausa.app.logic.ChestTier
import com.pausa.app.logic.ChestResult
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import com.pausa.app.logic.DailyMission
import com.pausa.app.logic.PetLook
import com.pausa.app.logic.PetState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.random.Random

/** La mascota animada: respira, parpadea y, si su pintura es animada, sus colores fluyen. */
@Composable
fun PetView(mood: Mood, look: PetLook, size: Dp, modifier: Modifier = Modifier, animate: Boolean = true) {
    val t = rememberInfiniteTransition(label = "pet")
    val bob by if (animate) t.animateFloat(0f, 1f, infiniteRepeatable(tween(1800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "bob")
    else remember { mutableFloatStateOf(0.5f) }
    val flowing = animate && look.moving
    val time by rememberFrameTime(flowing)
    var blink by remember { mutableStateOf(false) }
    if (animate) LaunchedEffect(Unit) {
        while (true) { delay(2500L + Random.nextLong(2500L)); blink = true; delay(140); blink = false }
    }
    Canvas(modifier.size(size)) {
        val phase = (time / 6f) % 1f
        drawIntoCanvas { PetPainter.draw(it.nativeCanvas, this.size.width, this.size.height, mood, look, bob, blink, phase) }
    }
}

@Composable
fun rememberPetState(): State<PetState?> {
    val ctx = LocalContext.current
    return produceState<PetState?>(null, Ui.tick) { value = withContext(Dispatchers.IO) { Pet.current(ctx, 5_000L) } }
}

/** Contador de semillas. */
@Composable
fun CoinPill(coins: Int, modifier: Modifier = Modifier) {
    Row(
        modifier.clip(CircleShape).background(P.c.surface2).padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text("🌱", fontSize = 14.sp)
        Spacer(Modifier.width(6.dp))
        Text("$coins", color = P.c.text, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PetScreen(initialSection: Int = 0) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    var section by rememberSaveable { mutableIntStateOf(initialSection) }
    val coins = remember(tick) { st.coins }

    // Al salir de la tienda se quita cualquier prueba
    DisposableEffect(Unit) { onDispose { Ui.previewBg = null } }
    LaunchedEffect(section) { if (section != 1) Ui.previewBg = null }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(start = 22.dp, end = 18.dp, top = 20.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(remember(tick) { st.petName }, style = MaterialTheme.typography.headlineMedium, color = P.c.text, modifier = Modifier.weight(1f))
            val nChests = remember(tick) { st.chests.size }
            if (nChests > 0) {
                Row(Modifier.clip(CircleShape).background(P.c.surface2).clickable { section = 2 }.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically) {
                    Text("🎴", fontSize = 14.sp); Spacer(Modifier.width(6.dp)); Text("$nChests", color = P.c.text, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.width(8.dp))
            }
            CoinPill(coins)
        }
        Row(
            Modifier.padding(horizontal = 18.dp).fillMaxWidth().clip(CircleShape).background(P.c.surface).padding(4.dp)
        ) {
            listOf("Mascota", "Tienda", "Misiones").forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).clip(CircleShape).background(if (section == i) P.c.surface2 else Color.Transparent)
                        .clickable { section = i }.padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(label, color = if (section == i) P.c.text else P.c.muted, fontWeight = if (section == i) FontWeight.SemiBold else FontWeight.Normal)
                }
            }
        }
        when (section) {
            0 -> PetHome()
            1 -> ShopSection()
            else -> MissionsSection()
        }
    }
}

@Composable
private fun PetHome() {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val state by rememberPetState()
    val look = remember(tick) { Pet.look(ctx) }
    var rename by remember { mutableStateOf(false) }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            val s = state
            Panel(padding = 22.dp) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    PetView(s?.mood ?: Mood.CALM, look, 210.dp)
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                    Text(st.petName, style = MaterialTheme.typography.titleLarge, color = P.c.text)
                    IconButton({ rename = true }) { Icon(Icons.Default.Edit, "Cambiar nombre", tint = P.c.muted, modifier = Modifier.size(18.dp)) }
                }
                if (s != null) {
                    Text(s.mood.label, color = moodColor(s.mood), fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Text(s.mood.phrase, color = P.c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(18.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("SALUD", style = MaterialTheme.typography.labelMedium, color = P.c.muted, modifier = Modifier.weight(1f))
                        Text("${s.health} / 100", color = P.c.text, fontWeight = FontWeight.Medium)
                    }
                    Spacer(Modifier.height(8.dp))
                    Bar(s.health / 100f, moodColor(s.mood), height = 8.dp)
                    Spacer(Modifier.height(10.dp))
                    Text("Baja cuanto más te acercas a tu objetivo de tiempo de hoy y sube con cada día seguido que lo cumples (racha actual: ${st.streak}).",
                        color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }

        item {
            SectionTitle("Estados de ánimo")
            Panel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Mood.entries.reversed().forEach { m ->
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.weight(1f)) {
                            val on = state?.mood == m
                            Box(Modifier.clip(CircleShape).background(if (on) P.c.surface2 else Color.Transparent).padding(2.dp)) {
                                PetView(m, look, 54.dp, animate = false)
                            }
                            Text(m.label, fontSize = 11.sp, color = if (on) P.c.text else P.c.muted, textAlign = TextAlign.Center, lineHeight = 13.sp)
                        }
                    }
                }
            }
        }

        item {
            SectionTitle("Notificación fija")
            Panel {
                val notifLauncher = androidx.activity.compose.rememberLauncherForActivityResult(
                    androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
                ) { ok ->
                    if (ok) { st.petNotif = true; com.pausa.app.work.PetNotification.update(ctx, force = true) }
                    Ui.bump()
                }
                val allowed = remember(tick) { com.pausa.app.work.Notifier.canNotify(ctx) }
                SwitchRow("Mostrar a ${st.petName} en las notificaciones", "Una notificación que no se quita con su imagen, cómo se encuentra y su porcentaje de salud. Se actualiza sola.",
                    remember(tick) { st.petNotif && allowed }) { on ->
                    if (on && !com.pausa.app.work.Notifier.canNotify(ctx) && android.os.Build.VERSION.SDK_INT >= 33) {
                        notifLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                    } else {
                        st.petNotif = on
                        if (on) com.pausa.app.work.PetNotification.update(ctx, force = true) else com.pausa.app.work.PetNotification.cancel(ctx)
                        Ui.bump()
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }

        item {
            SectionTitle("Isla flotante")
            Panel {
                val inIsland = remember(tick) { com.pausa.app.logic.Island.connected(ctx) }
                SwitchRow("Avisar cuando cambie de ánimo",
                    if (inIsland) "Sale en dinamic island, con su salud. Necesita el bloqueo (accesibilidad) activado."
                    else "Aparece arriba, encima de la app que estés usando. Necesita el bloqueo (accesibilidad) activado.",
                    remember(tick) { st.petIsland }) { st.petIsland = it; Ui.bump() }
                Spacer(Modifier.height(12.dp))
                var sent by remember { mutableStateOf(false) }
                PrimaryButton(if (sent) "Sal de Pausa y la verás en unos segundos" else "Probar la isla", {
                    st.requestIslandTest(); sent = true
                }, enabled = !sent)
            }
            Spacer(Modifier.height(24.dp))
        }
    }

    if (rename) {
        var name by remember { mutableStateOf(st.petName) }
        AlertDialog(
            onDismissRequest = { rename = false },
            containerColor = P.c.surface,
            title = { Text("Nombre de tu mascota", color = P.c.text) },
            text = { OutlinedTextField(name, { name = it.take(16) }, singleLine = true, shape = RoundedCornerShape(16.dp)) },
            confirmButton = { TextButton({ st.petName = name.trim().ifEmpty { "Loomy" }; rename = false; Ui.bump() }) { Text("Guardar", color = P.c.accent) } },
            dismissButton = { TextButton({ rename = false }) { Text("Cancelar", color = P.c.muted) } },
        )
    }
}

private fun withItem(base: PetLook, item: ShopItem): PetLook = when (item.kind) {
    "body" -> base.copy(body = item.skin!!)
    "eyes" -> base.copy(eyes = item.skin!!)
    "acc" -> base.copy(acc = item.id)
    "face" -> base.copy(face = item.id)
    "neck" -> base.copy(neck = item.id)
    "outfit" -> base.copy(outfit = item.id)
    else -> base
}

private val shopKinds = listOf("body" to "Cuerpo", "eyes" to "Ojos", "acc" to "Cabeza", "face" to "Cara", "neck" to "Cuello", "outfit" to "Ropa", "bg" to "Fondos")

@Composable
fun ShopSection(initialKind: Int = 0, initialTry: String? = null) {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val look = remember(tick) { Pet.look(ctx) }
    var kindIdx by rememberSaveable { mutableIntStateOf(initialKind) }
    var trying by rememberSaveable { mutableStateOf(initialTry) }
    val kind = shopKinds[kindIdx].first
    val tryItem = trying?.let { Shop.item(it) }?.takeIf { it.kind == kind }
    val coins = remember(tick) { st.coins }
    LaunchedEffect(trying) { Ui.previewBg = tryItem?.takeIf { it.kind == "bg" }?.id }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            // Probador
            Panel(padding = 18.dp) {
                val shown = tryItem?.let { withItem(look, it) } ?: look
                Box(Modifier.fillMaxWidth().height(170.dp), contentAlignment = Alignment.Center) {
                    if (kind == "bg") {
                        val def = (tryItem ?: Shop.item(st.appBg))?.bg ?: Shop.currentBg(st)
                        Box(Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))) {
                            AppBackground(def, Modifier.fillMaxSize(), dark = P.c.dark)
                        }
                    }
                    PetView(Mood.HAPPY, shown, 150.dp)
                }
                Spacer(Modifier.height(10.dp))
                if (tryItem == null) {
                    Text("Toca cualquier objeto para probártelo", color = P.c.muted, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                    if (kind == "bg") Text("Los fondos se ven en toda la app mientras los pruebas", color = P.c.muted,
                        style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth())
                } else {
                    val owned = Shop.owns(st, tryItem.id)
                    val equipped = Shop.equippedId(st, tryItem.kind) == tryItem.id
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(tryItem.name, color = P.c.text, style = MaterialTheme.typography.titleLarge)
                            Text(listOf(Shop.kindName(tryItem.kind), tryItem.tag).filter { it.isNotEmpty() }.joinToString(" · "),
                                color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                            RarityLabel(tryItem.rarity)
                        }
                        if (!owned) Text("🌱 ${tryItem.price}", color = P.c.text, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))
                    when {
                        equipped -> PrimaryButton("Equipado", {}, enabled = false)
                        owned -> PrimaryButton("Equipar", { Shop.equip(st, tryItem); trying = null; Ui.bump() })
                        coins >= tryItem.price -> PrimaryButton("Comprar por ${tryItem.price} semillas", {
                            if (Shop.buy(st, tryItem)) {
                                st.celebrate(com.pausa.app.data.Celebration("🛍️", "¡Nuevo para ${st.petName}!",
                                    "Has conseguido ${tryItem.name} (${Shop.kindName(tryItem.kind).lowercase()}). Ya lo llevas puesto."), notify = false)
                                trying = null; Ui.bump()
                            }
                        })
                        else -> PrimaryButton("Te faltan ${tryItem.price - coins} semillas", {}, enabled = false)
                    }
                    GhostButton("Quitar prueba", { trying = null })
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                shopKinds.forEachIndexed { i, (_, label) -> Chip(label, kindIdx == i, { kindIdx = i; trying = null }) }
            }
            Spacer(Modifier.height(12.dp))
        }
        val cols = if (kind == "bg") 3 else 4
        // Ordenados por rareza, de común a mítico
        Rarity.entries.forEach { r ->
            val list = Shop.items.filter { it.kind == kind && it.rarity == r }
            if (list.isEmpty()) return@forEach
            item(key = "h_${kind}_$r") {
                Row(Modifier.padding(top = 10.dp, bottom = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(10.dp).clip(CircleShape).background(Color(r.color)))
                    Spacer(Modifier.width(8.dp))
                    Text(r.label.uppercase(), color = Color(r.color), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.width(8.dp))
                    Text(if (r == Rarity.MITICO) "Solo en la tienda · nunca sale en sobres" else "${list.count { Shop.owns(st, it.id) }}/${list.size}",
                        color = P.c.muted, fontSize = 12.sp)
                }
            }
            items(list.chunked(cols), key = { row -> "r_" + row.first().id }) { row ->
                Row(Modifier.fillMaxWidth().padding(bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    row.forEach { item ->
                        ShopTile(item, look, Shop.owns(st, item.id), Shop.equippedId(st, item.kind) == item.id, item.id == trying, Modifier.weight(1f)) {
                            trying = if (trying == item.id) null else item.id
                        }
                    }
                    repeat(cols - row.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
fun RarityLabel(r: Rarity) {
    Text(r.label, color = Color(r.color), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodyMedium)
}

@Composable
private fun ShopTile(item: ShopItem, look: PetLook, owned: Boolean, equipped: Boolean, trying: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val border = when { trying -> P.c.text; equipped -> P.c.accent; else -> Color(item.rarity.color).copy(alpha = 0.35f) }
    val glow = Color(item.rarity.color).copy(alpha = if (item.rarity == Rarity.COMUN) 0f else 0.14f)
    Column(
        modifier.clip(RoundedCornerShape(18.dp)).background(P.c.surface)
            .background(Brush.verticalGradient(listOf(glow, Color.Transparent)))
            .border(2.dp, border, RoundedCornerShape(18.dp))
            .clickable(onClick = onClick).padding(vertical = 10.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (item.kind == "bg") {
            Box(Modifier.fillMaxWidth().height(86.dp).clip(RoundedCornerShape(12.dp))) {
                AppBackground(item.bg!!, Modifier.fillMaxSize(), dark = P.c.dark, animate = trying)
            }
        } else {
            PetView(Mood.HAPPY, withItem(look, item), 52.dp, animate = false)
        }
        Spacer(Modifier.height(4.dp))
        Text(item.name, fontSize = 12.sp, color = P.c.text, maxLines = 1)
        Text(
            when { equipped -> "Puesto"; owned -> "Tuyo"; else -> "🌱 ${item.price}" },
            fontSize = 11.sp, color = when { equipped -> P.c.accent; owned -> P.c.text; else -> P.c.muted }, maxLines = 1,
            fontWeight = FontWeight.Medium,
        )
    }
}

@Composable
private fun MissionsSection() {
    val ctx = LocalContext.current
    val st = Store.get(ctx)
    val tick = Ui.tick
    val achievements = remember(tick) { st.achievements }
    val daily = remember { Shop.dailyMissions() }
    val done by produceState(emptyMap<String, Boolean>(), tick) {
        value = withContext(Dispatchers.IO) { daily.associate { it.id to (try { Shop.dailyDone(ctx, it) } catch (_: Exception) { false }) } }
    }
    val chestNow by produceState(emptyMap<String, Pair<Float?, ChestTier?>>(), tick) {
        value = withContext(Dispatchers.IO) {
            daily.filter { it.chest }.associate { it.id to (try { Shop.chestStatus(ctx, it) } catch (_: Exception) { null to null }) }
        }
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(horizontal = 18.dp, vertical = 12.dp)) {
        item {
            Text("Las misiones dan sobres 🎴 con cartas (y alguna, unas semillas 🌱): cuanto más mejores, mejor sobre.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 4.dp))
            SectionTitle("Tus sobres")
            PacksPanel()
            SectionTitle("Misiones de hoy")
        }
        items(daily, key = { "d" + it.id }) { m ->
            val claimed = remember(tick) { Shop.claimed(st, m) }
            val ok = done[m.id] == true
            Panel(Modifier.padding(bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Shop.dailyTitle(st, m), color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        if (m.chest) {
                            val (imp, tier) = chestNow[m.id] ?: (null to null)
                            Text(when {
                                tier != null -> "🎴 Te toca: ${tier.label.lowercase()}"
                                imp != null && m.id != "c_focus" -> "🎴 Sobre · ahora vas un ${kotlin.math.abs((imp * 100).toInt())} % ${if (imp >= 0) "mejor" else "peor"} que tu media"
                                else -> "🎴 Sobre de cartas"
                            }, color = if (tier != null || claimed) P.c.accent else P.c.muted, style = MaterialTheme.typography.bodyMedium)
                            Text(m.hint, color = P.c.muted, fontSize = 11.sp, lineHeight = 14.sp)
                        } else {
                            Text(m.pack?.let { "🎴 ${it.label}" } ?: "🌱 ${m.coins} semillas", color = if (claimed) P.c.accent else P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                    Spacer(Modifier.width(10.dp))
                    when {
                        claimed -> Text(if (m.chest || m.pack != null) "Sobre ✓" else "Cobrada ✓", color = P.c.accent, fontWeight = FontWeight.Medium)
                        ok -> Button({ if (Shop.claim(ctx, m)) Ui.bump() }, shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = P.c.accent, contentColor = P.c.onAccent)) { Text("Reclamar") }
                        else -> Text("Pendiente", color = P.c.muted)
                    }
                }
            }
        }
        item { Text("Se renuevan cada día a medianoche.", color = P.c.muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp)) }

        item { SectionTitle("Logros · ${achievements.size}/${Gamification.achievements.size}") }
        val list = Gamification.achievements.sortedBy { it.id in achievements }
        items(list, key = { "a" + it.id }) { a ->
            val got = a.id in achievements
            val prog = remember(tick) { Pet.progress(ctx, a.id) }
            Panel(Modifier.padding(bottom = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(46.dp).clip(RoundedCornerShape(14.dp)).background(P.c.surface2), contentAlignment = Alignment.Center) {
                        Text(a.emoji, fontSize = 22.sp, modifier = Modifier.alpha(if (got) 1f else 0.45f))
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.desc, color = P.c.text, style = MaterialTheme.typography.titleMedium)
                        Text(if (got) "Conseguido · ${Shop.packFor(a.id).label.lowercase()}" else "Premio: 🎴 ${Shop.packFor(a.id).label.lowercase()}",
                            color = if (got) P.c.accent else P.c.muted, style = MaterialTheme.typography.bodyMedium)
                        if (!got && prog > 0f) { Spacer(Modifier.height(6.dp)); Bar(prog, P.c.accent, height = 4.dp) }
                    }
                }
            }
        }
        item {
            Text("Además: un ${Shop.PACK_CHALLENGE.label.lowercase()} por cada reto superado y un ${Shop.PACK_LEVEL.label.lowercase()} al subir de nivel.",
                color = P.c.muted, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp))
            Spacer(Modifier.height(20.dp))
        }
    }
}

@Composable
fun moodColor(m: Mood): Color = when (m) {
    Mood.RADIANT, Mood.HAPPY -> P.c.accent
    Mood.CALM -> P.c.text
    Mood.SAD -> P.c.warn
    Mood.SICK -> P.c.danger
}

/** Tarjeta pequeña de la mascota para la pantalla Hoy. */
@Composable
fun PetCard(onClick: () -> Unit) {
    val ctx = LocalContext.current
    val state by rememberPetState()
    val look = remember(Ui.tick) { Pet.look(ctx) }
    val s = state ?: return
    Panel(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PetView(s.mood, look, 76.dp)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text("${Store.get(ctx).petName} · ${s.mood.label}", color = P.c.text, style = MaterialTheme.typography.titleMedium)
                Text(s.mood.phrase, color = P.c.muted, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(8.dp))
                Bar(s.health / 100f, moodColor(s.mood), height = 5.dp)
            }
        }
    }
}

