package com.pausa.app.logic

import android.content.Context
import com.pausa.app.data.Celebration
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId

/**
 * Pintura de la mascota: 1 color = liso, 2+ = degradado; animated = se mueve.
 * pattern: estampado encima del color (manchas, rayas, lunares, purpurina, neón…) con los colores de marks.
 * En los ojos: "hetero" (cada ojo de un color), "heart" / "star" / "cat" (forma de la pupila).
 */
data class Skin(val colors: List<Int>, val animated: Boolean = false, val pattern: String = "", val marks: List<Int> = emptyList()) {
    val base: Int get() = colors.first()
    companion object { fun solid(c: Long) = Skin(listOf(c.toInt())) }
}

/** Fondo de la app: tipo de animación y sus colores. */
data class BgDef(val type: String, val colors: List<Int>, val accent: Int)

/** Rareza de un cosmético. MITICO se muestra como «Legendario» (la más alta, solo en la tienda) y LEGENDARIO como «Mítico». */
enum class Rarity(val label: String, val color: Long) {
    COMUN("Común", 0xFFA3A9B3),
    RARO("Raro", 0xFF5BA8F5),
    EPICO("Épico", 0xFFB57BF5),
    LEGENDARIO("Mítico", 0xFFFF5E8A),
    MITICO("Legendario", 0xFFF2C04D);

    companion object {
        fun fromPrice(p: Int) = when {
            p <= 90 -> COMUN
            p <= 220 -> RARO
            p <= 350 -> EPICO
            else -> LEGENDARIO
        }
    }
}

/** Cofres de la suerte: cuanto mejor el cofre, más probable que salga algo raro. */
enum class ChestTier(val id: String, val label: String, val odds: IntArray, val fallbackCoins: Int) {
    MADERA("madera", "Sobre de bronce", intArrayOf(70, 25, 5, 0), 60),
    PLATA("plata", "Sobre de plata", intArrayOf(35, 42, 19, 4), 120),
    ORO("oro", "Sobre de oro", intArrayOf(8, 37, 37, 18), 250),
    DIAMANTE("diamante", "Sobre de diamante", intArrayOf(0, 15, 45, 40), 400);

    companion object { fun of(id: String) = entries.firstOrNull { it.id == id } }
}

data class ChestResult(val tier: ChestTier, val item: ShopItem?, val rarity: Rarity, val coins: Int)

data class ShopItem(
    val id: String,
    val kind: String, // body | eyes | acc (cabeza) | face | neck | outfit | bg
    val name: String,
    val price: Int,
    val skin: Skin? = null,
    val bg: BgDef? = null,
    val tag: String = "", // Liso | Degradado | Animado | Estampado | Conjunto
    val rarity: Rarity = Rarity.fromPrice(price),
)

/**
 * Misión diaria: da un sobre fijo (pack), unas pocas semillas (coins)
 * o, si chest = true, un sobre que mejora cuanto más mejores.
 */
data class DailyMission(val id: String, val title: String, val coins: Int, val chest: Boolean = false, val hint: String = "", val pack: ChestTier? = null)

/** Tienda, semillas (moneda) y misiones diarias. */
object Shop {
    const val WELCOME = 150
    /** Premios en sobres: reto superado y subida de nivel. */
    val PACK_CHALLENGE = ChestTier.ORO
    val PACK_LEVEL = ChestTier.PLATA

    private fun c(v: Long) = v.toInt()
    private fun solid(id: String, kind: String, name: String, price: Int, v: Long) =
        ShopItem(id, kind, name, price, skin = Skin(listOf(c(v))), tag = "Liso")
    private fun grad(id: String, kind: String, name: String, price: Int, vararg v: Long) =
        ShopItem(id, kind, name, price, skin = Skin(v.map { c(it) }), tag = "Degradado")
    private fun anim(id: String, kind: String, name: String, price: Int, vararg v: Long) =
        ShopItem(id, kind, name, price, skin = Skin(v.map { c(it) }, animated = true), tag = "Animado")
    private fun myth(id: String, kind: String, name: String, price: Int, vararg v: Long) =
        ShopItem(id, kind, name, price, skin = Skin(v.map { c(it) }, animated = true), tag = "Animado", rarity = Rarity.MITICO)
    private fun pat(id: String, kind: String, name: String, price: Int, pattern: String, base: Long, vararg marks: Long, animated: Boolean = false, rarity: Rarity = Rarity.fromPrice(price)) =
        ShopItem(id, kind, name, price, skin = Skin(listOf(c(base)), animated, pattern, marks.map { c(it) }), tag = if (animated) "Animado" else "Estampado", rarity = rarity)
    private fun patG(id: String, kind: String, name: String, price: Int, pattern: String, colors: LongArray, vararg marks: Long, animated: Boolean = false, rarity: Rarity = Rarity.fromPrice(price)) =
        ShopItem(id, kind, name, price, skin = Skin(colors.map { c(it) }, animated, pattern, marks.map { c(it) }), tag = if (animated) "Animado" else "Estampado", rarity = rarity)
    private fun wear(id: String, kind: String, name: String, price: Int, animated: Boolean = false, rarity: Rarity = Rarity.fromPrice(price)) =
        ShopItem(id, kind, name, price, tag = if (animated) "Animado" else "", rarity = rarity)
    private fun outfit(id: String, name: String, price: Int, rarity: Rarity = Rarity.fromPrice(price)) =
        ShopItem(id, "outfit", name, price, rarity = rarity)
    private fun bg(id: String, name: String, price: Int, type: String, accent: Long, vararg v: Long, tag: String) =
        ShopItem(id, "bg", name, price, bg = BgDef(type, v.map { c(it) }, c(accent)), tag = tag)

    val items: List<ShopItem> = listOf(
        // ---------- Cuerpo ----------
        solid("menta", "body", "Menta", 0, 0xFF9BE7C4),
        solid("cielo", "body", "Cielo", 60, 0xFF9CCBF2),
        solid("lavanda", "body", "Lavanda", 60, 0xFFC7B8F5),
        solid("limon", "body", "Limón", 60, 0xFFEDE58A),
        solid("melocoton", "body", "Melocotón", 60, 0xFFF7C59F),
        solid("rosa", "body", "Rosa", 60, 0xFFF4B6C8),
        solid("coral", "body", "Coral", 70, 0xFFF29E8E),
        solid("turquesa", "body", "Turquesa", 70, 0xFF7FDBDA),
        solid("lila", "body", "Lila", 70, 0xFFE0B3F0),
        solid("arena", "body", "Arena", 70, 0xFFE8D5B0),
        solid("nube", "body", "Nube", 80, 0xFFE9ECF2),
        solid("grafito", "body", "Grafito", 90, 0xFF6B7280),
        solid("cereza", "body", "Cereza", 90, 0xFFE5697A),
        solid("oliva", "body", "Oliva", 80, 0xFFB5C98A),
        solid("mandarina", "body", "Mandarina", 80, 0xFFF8B26A),
        solid("indigo", "body", "Índigo", 90, 0xFF8E9BF5),
        grad("amanecer", "body", "Amanecer", 180, 0xFFFFD3A5, 0xFFF59EB3),
        grad("algodon", "body", "Algodón", 180, 0xFFF9C6DF, 0xFFA9D6F5),
        grad("bosque_g", "body", "Bosque", 180, 0xFFB9F2CF, 0xFF5FB98A),
        grad("atardecer", "body", "Atardecer", 200, 0xFFFFC077, 0xFFB98AE8),
        grad("hielo", "body", "Hielo", 200, 0xFFE8F7FF, 0xFF8EC9F0),
        grad("uva", "body", "Uva", 200, 0xFFD7B8FF, 0xFF8A6FD9),
        grad("limamenta", "body", "Lima menta", 180, 0xFFF0F59A, 0xFF8BE3C0),
        grad("fuego_g", "body", "Brasa", 220, 0xFFFFD166, 0xFFEF6F6C),
        // Nuevos colores
        solid("matcha", "body", "Matcha", 70, 0xFFB4CF8E),
        solid("terracota", "body", "Terracota", 70, 0xFFDE9878),
        solid("salvia", "body", "Salvia", 70, 0xFFB9CDB4),
        solid("chicle", "body", "Chicle", 80, 0xFFFFA6D5),
        solid("mostaza", "body", "Mostaza", 80, 0xFFE6C35C),
        solid("petroleo", "body", "Petróleo", 90, 0xFF5E9CA3),
        solid("berenjena", "body", "Berenjena", 90, 0xFF9B7BBE),
        solid("electrico", "body", "Azul eléctrico", 90, 0xFF6F9DFF),
        grad("pomelo", "body", "Pomelo", 190, 0xFFFFB3A7, 0xFFFF8A5B),
        grad("tornasol", "body", "Tornasol", 220, 0xFF9EF0E6, 0xFFF6B3E8, 0xFFFFE9A3),
        grad("abismo_g", "body", "Abismo", 200, 0xFF8FE3E8, 0xFF3D6FB6),
        grad("melon", "body", "Melón y menta", 190, 0xFFFFD0A6, 0xFFA8EBC8),
        // Estampados
        pat("dalmata", "body", "Dálmata", 160, "spots", 0xFFF3F4F6, 0xFF2A2E36),
        pat("vaca", "body", "Vaquita", 160, "cow", 0xFFF6F2EA, 0xFF4A3F3A),
        pat("lunares", "body", "Lunares", 150, "dots", 0xFFF29EB5, 0xFFFFF4F7),
        pat("tigre", "body", "Tigre", 220, "stripes", 0xFFF5A45A, 0xFF3A2A22),
        pat("cebra", "body", "Cebra", 220, "stripes", 0xFFF4F4F6, 0xFF22252B),
        pat("sandia", "body", "Sandía", 200, "vstripes", 0xFF8ED58A, 0xFF4E9A55),
        pat("caramelo", "body", "Caramelo", 200, "candy", 0xFFFFF1F5, 0xFFF27A9A),
        pat("arlequin", "body", "Arlequín", 240, "split", 0xFF9CCBF2, 0xFFF4B6C8),
        pat("camuflaje", "body", "Camuflaje", 240, "camo", 0xFFA7B58A, 0xFF6F7F55, 0xFF4E5A3C),
        pat("marmol", "body", "Mármol", 300, "marble", 0xFFF1F1F4, 0xFF9AA0AC),
        pat("jirafa", "body", "Jirafa", 260, "giraffe", 0xFFF6D58E, 0xFFB86F35),
        patG("cromo", "body", "Cromo", 380, "chrome", longArrayOf(0xFFE8EDF3, 0xFF9AA5B4, 0xFFF7FAFC, 0xFF7C8796), animated = true),
        pat("purpurina", "body", "Purpurina", 420, "glitter", 0xFFF7B6D9, 0xFFFFFFFF, 0xFFFFE08A, animated = true),
        pat("neon", "body", "Neón", 460, "neon", 0xFF3A2D6E, 0xFF3BF0C8, 0xFFFF5EC8, animated = true),
        pat("noche_estrellada", "body", "Constelación", 480, "starry", 0xFF2E3A78, 0xFFFFFFFF, 0xFFFFE08A, animated = true),
        anim("arcoiris", "body", "Arcoíris", 450, 0xFFFF9AA2, 0xFFFFDAC1, 0xFFE2F0CB, 0xFFB5EAD7, 0xFFC7CEEA),
        anim("aurora", "body", "Aurora", 320, 0xFF9BE7C4, 0xFF8EC9F0, 0xFFB79CF2),
        anim("lava", "body", "Lava", 320, 0xFFFF7B54, 0xFFFFB26B, 0xFFFFD56F),
        anim("galaxia", "body", "Galaxia", 500, 0xFF6C63FF, 0xFFB15EFF, 0xFFFF7EB6),
        anim("sirena", "body", "Sirena", 340, 0xFF6EE7D8, 0xFF6EA8FF, 0xFFC9A7FF),
        anim("holo", "body", "Holográfico", 550, 0xFFFFD1F7, 0xFFC7F9FF, 0xFFFFF5C2, 0xFFD6FFD9),
        myth("oro", "body", "Oro líquido", 1200, 0xFFFFE08A, 0xFFE8A93B, 0xFFFFF4C9, 0xFFC98A1E),
        myth("nebulosa", "body", "Nebulosa", 1400, 0xFF3A2C8F, 0xFFB14FD6, 0xFFFF7EB6, 0xFF4FB7FF),

        // ---------- Ojos ----------
        solid("noche", "eyes", "Noche", 0, 0xFF15171B),
        solid("oceano", "eyes", "Océano", 40, 0xFF2F6FD6),
        solid("bosque", "eyes", "Bosque", 40, 0xFF1F7A55),
        solid("violeta", "eyes", "Violeta", 40, 0xFF7A4BD1),
        solid("ambar", "eyes", "Ámbar", 40, 0xFFB9770E),
        solid("rubi", "eyes", "Rubí", 50, 0xFFC0392B),
        solid("turquesa_o", "eyes", "Turquesa", 50, 0xFF159A9C),
        solid("miel", "eyes", "Miel", 50, 0xFFD4A017),
        solid("rosa_o", "eyes", "Fucsia", 50, 0xFFD6336C),
        solid("plata", "eyes", "Plata", 60, 0xFF8A94A6),
        solid("esmeralda", "eyes", "Esmeralda", 60, 0xFF12A36B),
        solid("cobre", "eyes", "Cobre", 60, 0xFFB5651D),
        solid("lila_o", "eyes", "Lila", 60, 0xFFA77BE0),
        ShopItem("hetero", "eyes", "Heterocromía", 180, skin = Skin(listOf(c(0xFF2F8FE0), c(0xFFD9A017)), pattern = "hetero"), tag = "Estampado"),
        ShopItem("hetero2", "eyes", "Bicolor", 180, skin = Skin(listOf(c(0xFF12A36B), c(0xFF7A4BD1)), pattern = "hetero"), tag = "Estampado"),
        pat("gato_o", "eyes", "Ojos de gato", 160, "cat", 0xFF9BCF3A),
        pat("corazon_o", "eyes", "Corazones", 220, "heart", 0xFFE5487A),
        pat("estrella_o", "eyes", "Estrellas", 240, "star", 0xFFE0A21B),
        grad("galaxia_o", "eyes", "Galaxia", 120, 0xFF7B61FF, 0xFF1B1464),
        grad("fuego_o", "eyes", "Fuego", 120, 0xFFFFB347, 0xFFD7263D),
        grad("hielo_o", "eyes", "Hielo", 120, 0xFFA0E9FF, 0xFF1E6091),
        grad("hoja_o", "eyes", "Hoja", 120, 0xFFB8F2A0, 0xFF1F7A55),
        anim("arcoiris_o", "eyes", "Arcoíris", 260, 0xFFFF5F6D, 0xFFFFC371, 0xFF47CF73, 0xFF3A7BD5, 0xFF9D50BB),
        anim("prisma_o", "eyes", "Prisma", 380, 0xFF00C9FF, 0xFF92FE9D, 0xFFF78CA0),
        myth("estelar_o", "eyes", "Estelar", 1000, 0xFFFFFFFF, 0xFFFFD86B, 0xFF6BE3FF, 0xFFB98CFF),

        // ---------- Cabeza ----------
        ShopItem("ninguno", "acc", "Nada", 0),
        ShopItem("brote", "acc", "Brote", 0),
        ShopItem("lazo", "acc", "Lazo", 80),
        ShopItem("gorro", "acc", "Gorro", 120),
        ShopItem("flor", "acc", "Flor", 120),
        ShopItem("estrella", "acc", "Estrella", 140),
        wear("gorra", "acc", "Gorra", 90),
        wear("boina", "acc", "Boina", 100),
        wear("gorro_dormir", "acc", "Gorro de dormir", 60),
        wear("cinta", "acc", "Cinta deportiva", 70),
        wear("gorro_quirofano", "acc", "Gorro de quirófano", 90),
        wear("gorro_chef", "acc", "Gorro de chef", 110),
        wear("casco_bombero", "acc", "Casco de bombero", 180),
        wear("panuelo", "acc", "Pañuelo pirata", 160),
        wear("casco_espacial", "acc", "Casco espacial", 300),
        wear("sombrero_mago", "acc", "Sombrero de mago", 300),
        wear("corona_real", "acc", "Corona real", 700, animated = true, rarity = Rarity.MITICO),
        wear("capucha_dragon", "acc", "Capucha de dragón", 700, animated = true, rarity = Rarity.MITICO),
        wear("orbita", "acc", "Órbita cósmica", 800, animated = true, rarity = Rarity.MITICO),
        ShopItem("antenas", "acc", "Antenas", 240),
        ShopItem("cuernitos", "acc", "Cuernitos", 260),
        ShopItem("auriculares", "acc", "Auriculares", 280),
        ShopItem("copa", "acc", "Chistera", 400, tag = "Animado"),
        ShopItem("aureola", "acc", "Aureola", 450, tag = "Animado"),
        ShopItem("corona", "acc", "Corona", 550, tag = "Animado"),
        ShopItem("halo_fuego", "acc", "Halo de fuego", 1200, tag = "Animado", rarity = Rarity.MITICO),

        // ---------- Cara ----------
        wear("sin_cara", "face", "Nada", 0),
        wear("gafas", "face", "Gafas", 80),
        wear("pecas", "face", "Pecas", 60),
        wear("gafas_sol", "face", "Gafas de sol", 140),
        wear("gafas_corazon", "face", "Gafas amor", 180),
        wear("monoculo", "face", "Monóculo", 200),
        wear("parche", "face", "Parche pirata", 120),
        wear("antifaz", "face", "Antifaz", 200),
        wear("visor", "face", "Visor neón", 420, animated = true),

        // ---------- Cuello ----------
        wear("sin_cuello", "neck", "Nada", 0),
        wear("bufanda", "neck", "Bufanda", 120),
        wear("pajarita", "neck", "Pajarita", 120),
        wear("bandana", "neck", "Bandana", 90),
        wear("corbata", "neck", "Corbata", 110),
        wear("cascabel", "neck", "Cascabel", 150),
        wear("collar_perlas", "neck", "Collar de perlas", 240),
        wear("collar_flores", "neck", "Collar de flores", 260),
        wear("medalla", "neck", "Medalla de oro", 380, animated = true),

        // ---------- Ropa (solo el cuerpo: se combina con lo de cabeza, cara y cuello) ----------
        outfit("ninguna", "Sin ropa", 0),
        outfit("pijama", "Pijama", 60),
        outfit("chandal", "Chándal", 90),
        outfit("futbol", "Futbolista", 160),
        outfit("basket", "Baloncesto", 130),
        outfit("medico", "Médico", 140),
        outfit("chef", "Chef", 140),
        outfit("bombero", "Bombero", 220),
        outfit("pirata", "Pirata", 200),
        outfit("astronauta", "Astronauta", 320),
        outfit("mago", "Mago", 320),
        outfit("heroe", "Superhéroe", 340),
        outfit("realeza", "Realeza", 1000, Rarity.MITICO),
        outfit("dragon", "Dragón", 1100, Rarity.MITICO),
        outfit("cosmico", "Cósmico", 1200, Rarity.MITICO),

        // ---------- Fondos ----------
        bg("bg_noche", "Noche", 0, "solid", 0xFF9BE7C4, 0xFF0D0E11, tag = "Liso"),
        bg("bg_grafito", "Grafito", 40, "solid", 0xFF9BE7C4, 0xFF1A1C21, tag = "Liso"),
        bg("bg_medianoche", "Medianoche", 50, "solid", 0xFF8EC9F0, 0xFF0B1426, tag = "Liso"),
        bg("bg_pino", "Pino", 50, "solid", 0xFF9BE7C4, 0xFF0C1A14, tag = "Liso"),
        bg("bg_ciruela", "Ciruela", 50, "solid", 0xFFC7B8F5, 0xFF1A1024, tag = "Liso"),
        bg("bg_vino", "Vino", 50, "solid", 0xFFF4B6C8, 0xFF220E14, tag = "Liso"),
        bg("bg_cafe", "Café", 50, "solid", 0xFFE8D5B0, 0xFF1C1510, tag = "Liso"),
        bg("bg_oceano", "Abismo", 60, "solid", 0xFF7FDBDA, 0xFF06181C, tag = "Liso"),
        bg("bg_g_crepusculo", "Crepúsculo", 130, "gradient", 0xFFF59EB3, 0xFF1B1030, 0xFF0D0E11, tag = "Degradado"),
        bg("bg_g_mar", "Mar profundo", 130, "gradient", 0xFF8EC9F0, 0xFF0A2236, 0xFF06090F, tag = "Degradado"),
        bg("bg_g_selva", "Selva", 130, "gradient", 0xFF9BE7C4, 0xFF0E2A1E, 0xFF070C0A, tag = "Degradado"),
        bg("bg_g_brasas", "Brasas", 140, "gradient", 0xFFFFB26B, 0xFF2A120A, 0xFF0D0908, tag = "Degradado"),
        bg("bg_g_lila", "Niebla lila", 140, "gradient", 0xFFC7B8F5, 0xFF231C38, 0xFF0D0E11, tag = "Degradado"),
        bg("bg_aurora", "Aurora boreal", 350, "aurora", 0xFF9BE7C4, 0xFF06100F, 0xFF3BE8B0, 0xFF5B8CFF, 0xFFB16CF5, tag = "Animado"),
        bg("bg_hojas", "Hojas al viento", 250, "leaves", 0xFF9BE7C4, 0xFF0C1410, 0xFF6FCF97, 0xFFB5C98A, 0xFFE8C66A, tag = "Animado"),
        bg("bg_nieve", "Nevada", 220, "snow", 0xFFFFFFFF, 0xFF0B1220, 0xFFFFFFFF, tag = "Animado"),
        bg("bg_lluvia", "Lluvia", 220, "rain", 0xFF8EC9F0, 0xFF0A0F16, 0xFF8EC9F0, tag = "Animado"),
        bg("bg_estrellas", "Cielo estrellado", 250, "stars", 0xFFF2D06B, 0xFF070914, 0xFFFFFFFF, 0xFFF2D06B, tag = "Animado"),
        bg("bg_burbujas", "Burbujas", 250, "bubbles", 0xFF7FDBDA, 0xFF061519, 0xFF7FDBDA, tag = "Animado"),
        bg("bg_luciernagas", "Luciérnagas", 300, "fireflies", 0xFFF2E36B, 0xFF0A120C, 0xFFF2E36B, tag = "Animado"),
        bg("bg_circuito", "Circuito", 400, "circuit", 0xFF3BE8B0, 0xFF06100D, 0xFF3BE8B0, tag = "Animado"),
        bg("bg_circuito_azul", "Circuito neón", 420, "circuit", 0xFF5BC8FF, 0xFF050A14, 0xFF5BC8FF, tag = "Animado"),
        bg("bg_confeti", "Confeti", 280, "confetti", 0xFFF4B6C8, 0xFF0D0E11, 0xFF9BE7C4, 0xFFF4B6C8, 0xFFF2D06B, 0xFF8EC9F0, tag = "Animado"),
        bg("bg_olas", "Olas", 280, "waves", 0xFF7FDBDA, 0xFF07131A, 0xFF7FDBDA, 0xFF5B8CFF, tag = "Animado"),
        bg("bg_petalos", "Pétalos", 300, "petals", 0xFFF4B6C8, 0xFF140C12, 0xFFF4B6C8, 0xFFFFD1E3, tag = "Animado"),
        bg("bg_geometria", "Geometría", 300, "geo", 0xFFC7B8F5, 0xFF0E0D16, 0xFFC7B8F5, 0xFF9BE7C4, 0xFFF2D06B, tag = "Animado"),
        bg("bg_datos", "Lluvia de datos", 350, "matrix", 0xFF3BE8B0, 0xFF030806, 0xFF3BE8B0, tag = "Animado"),
        bg("bg_corazones", "Corazones", 260, "hearts", 0xFFF29E8E, 0xFF140B0D, 0xFFF29E8E, 0xFFF4B6C8, tag = "Animado"),
        ShopItem("bg_galaxia", "bg", "Galaxia espiral", 1500, bg = BgDef("galaxy", listOf(c(0xFF05040E), c(0xFFB79CFF), c(0xFFFF7EB6), c(0xFF6BE3FF)), c(0xFFB79CFF)), tag = "Animado", rarity = Rarity.MITICO),
        ShopItem("bg_oro", "bg", "Polvo de oro", 1200, bg = BgDef("fireflies", listOf(c(0xFF0F0B04), c(0xFFFFD86B)), c(0xFFFFD86B)), tag = "Animado", rarity = Rarity.MITICO),
    )

    fun item(id: String) = items.firstOrNull { it.id == id }
    fun kindName(kind: String) = when (kind) {
        "body" -> "Cuerpo"; "eyes" -> "Ojos"; "acc" -> "Cabeza"; "face" -> "Cara"; "neck" -> "Cuello"; "outfit" -> "Ropa"; else -> "Fondo"
    }

    /** Objetos que se mueven solos (para animar a la mascota aunque esté quieta). */
    val animatedAcc = setOf("halo_fuego", "orbita", "visor", "copa", "aureola", "corona", "corona_real", "capucha_dragon", "medalla")
    val animatedOutfits = setOf("realeza", "dragon", "cosmico")

    /** Piezas de cabeza y cara que antes venían pegadas a cada conjunto de ropa. */
    private val outfitParts = mapOf(
        "pijama" to listOf("gorro_dormir"), "basket" to listOf("cinta"), "medico" to listOf("gorro_quirofano"),
        "chef" to listOf("gorro_chef"), "bombero" to listOf("casco_bombero"), "pirata" to listOf("panuelo", "parche"),
        "astronauta" to listOf("casco_espacial"), "mago" to listOf("sombrero_mago"), "heroe" to listOf("antifaz"),
        "realeza" to listOf("corona_real"), "dragon" to listOf("capucha_dragon"), "cosmico" to listOf("orbita"),
    )

    /**
     * Ropa por partes (cabeza, cara, cuello y ropa por separado). A quien ya tenía un conjunto
     * se le regalan sus piezas y, si lo llevaba puesto, se las pone para que se vea igual.
     */
    fun migrateSlots(st: Store) {
        if (st.flag("slots_v2")) return
        st.setFlag("slots_v2")
        val owned = st.owned
        st.owned = owned + owned.flatMap { outfitParts[it] ?: emptyList() }
        when (st.petAcc) {
            "gafas" -> { st.petFace = "gafas"; st.petAcc = "ninguno" }
            "bufanda", "pajarita" -> { st.petNeck = st.petAcc; st.petAcc = "ninguno" }
        }
        outfitParts[st.petOutfit]?.forEach { id ->
            when (item(id)?.kind) {
                "acc" -> if (st.petAcc == "ninguno" || st.petAcc == "brote") st.petAcc = id
                "face" -> if (st.petFace == "sin_cara") st.petFace = id
            }
        }
    }

    private val freeIds = items.filter { it.price == 0 }.map { it.id }.toSet()

    fun owns(st: Store, id: String) = id in freeIds || id in st.owned

    fun equippedId(st: Store, kind: String) = when (kind) {
        "body" -> st.petBody; "eyes" -> st.petEyes; "acc" -> st.petAcc; "face" -> st.petFace; "neck" -> st.petNeck
        "outfit" -> st.petOutfit; else -> st.appBg
    }

    fun equip(st: Store, item: ShopItem) {
        if (!owns(st, item.id)) return
        when (item.kind) {
            "body" -> st.petBody = item.id; "eyes" -> st.petEyes = item.id
            "acc" -> st.petAcc = item.id; "face" -> st.petFace = item.id; "neck" -> st.petNeck = item.id
            "outfit" -> st.petOutfit = item.id; else -> st.appBg = item.id
        }
    }

    /** Compra: descuenta las semillas, lo añade a tu colección y lo equipa. */
    fun buy(st: Store, item: ShopItem): Boolean {
        if (owns(st, item.id)) { equip(st, item); return true }
        if (st.coins < item.price) return false
        st.coins = st.coins - item.price
        st.owned = st.owned + item.id
        equip(st, item)
        return true
    }

    fun currentBg(st: Store): BgDef = (item(st.appBg)?.takeIf { owns(st, it.id) } ?: item("bg_noche")!!).bg!!

    fun earn(st: Store, coins: Int) { if (coins > 0) st.coins = st.coins + coins }

    /** Sobre por logro: mejor cuanto más difícil. */
    fun packFor(achievementId: String): ChestTier = when (achievementId) {
        "first_goal", "first_limit", "gate_1", "focus_1" -> ChestTier.MADERA
        "streak_3", "under_1h", "pickups_30", "night", "morning" -> ChestTier.PLATA
        "streak_7", "focus_10", "challenge_1", "level_5", "streak_14", "focus_600" -> ChestTier.ORO
        "streak_30" -> ChestTier.DIAMANTE
        else -> ChestTier.PLATA
    }

    /** Semillas por logro (solo para la migración de la versión con semillas). */
    fun coinsFor(achievementId: String): Int = when (achievementId) {
        "first_goal", "first_limit", "gate_1", "focus_1" -> 60
        "streak_3", "under_1h", "pickups_30", "night", "morning" -> 100
        "streak_7", "focus_10", "challenge_1" -> 150
        "level_5", "streak_14", "focus_600" -> 250
        "streak_30" -> 400
        else -> 80
    }

    /** Primera vez con la tienda: regalo de bienvenida, semillas por los logros que ya tenías y lo ya desbloqueado. */
    fun migrate(st: Store) {
        migrateSlots(st)
        if (st.flag("shop_v1")) return
        st.setFlag("shop_v1")
        val fromAchievements = st.achievements.keys.sumOf { coinsFor(it) }
        st.coins = st.coins + WELCOME + fromAchievements
        // Lo que antes se desbloqueaba con logros pasa a tu colección.
        val legacy = mapOf(
            "first_limit" to "cielo", "under_1h" to "lavanda", "morning" to "limon", "level_5" to "melocoton",
            "focus_600" to "rosa", "first_goal" to "oceano", "pickups_30" to "bosque", "challenge_1" to "violeta",
            "streak_14" to "ambar", "focus_1" to "gorro", "gate_1" to "gafas", "streak_3" to "bufanda",
            "night" to "lazo", "streak_7" to "flor", "focus_10" to "auriculares", "streak_30" to "corona",
        )
        st.owned = st.owned + st.achievements.keys.mapNotNull { legacy[it] }
        st.celebrate(Celebration("🌱", "¡Abre la tienda!", "Tienes ${st.coins} semillas para personalizar a ${st.petName} y el fondo de la app. Gana más con las misiones."), notify = false)
    }

    // ---------- Misiones diarias ----------

    private val dailyPool = listOf(
        DailyMission("d_focus", "Completa una sesión de enfoque", 0, pack = ChestTier.MADERA),
        DailyMission("d_focus45", "Suma 45 min de enfoque hoy", 0, pack = ChestTier.PLATA),
        DailyMission("d_yesterday", "Haber cumplido tu objetivo ayer", 0, pack = ChestTier.MADERA),
        DailyMission("d_happy", "Ten a Loomy feliz o radiante", 20),
        DailyMission("d_half18", "Llega a las 18:00 con menos de la mitad de tu objetivo", 0, pack = ChestTier.PLATA),
        DailyMission("d_pickups20", "Llega a las 20:00 sin pasar el 60 % de tus desbloqueos", 0, pack = ChestTier.MADERA),
        DailyMission("d_morning", "Menos de 10 min de móvil antes de las 10:00", 0, pack = ChestTier.MADERA),
        DailyMission("d_gate", "Renuncia a una apertura: pulsa «Volver al inicio» en la pantalla de aperturas", 20),
    )

    /** Misiones con cofre: el cofre es mejor cuanto más mejoras. */
    private val chestPool = listOf(
        DailyMission("c_yesterday", "Que ayer usaras el móvil menos que tu media de la semana", 0, true,
            "Si mejoras menos del 10 %, bronce; hasta el 25 %, plata; hasta el 40 %, oro; más, diamante"),
        DailyMission("c_today20", "Llega a las 20:00 con menos tiempo que tu media a esa hora", 0, true,
            "Si mejoras menos del 10 %, bronce; hasta el 25 %, plata; hasta el 40 %, oro; más, diamante"),
        DailyMission("c_focus", "Suma al menos 30 min de enfoque hoy", 0, true,
            "Con 30 min, bronce; 60, plata; 90, oro; 120, diamante"),
        DailyMission("c_pickups", "Desbloquea el móvil menos veces que tu media de la semana (cuenta a partir de las 20:00)", 0, true,
            "Si mejoras menos del 10 %, bronce; hasta el 25 %, plata; hasta el 40 %, oro; más, diamante"),
    )

    /** Tres misiones del día, elegidas a partir de la fecha: dos normales (sobre o semillas) y una de sobre que mejora. */
    fun dailyMissions(date: LocalDate = LocalDate.now()): List<DailyMission> {
        val r = java.util.Random(date.toEpochDay() * 7919L)
        return dailyPool.shuffled(r).take(2) + chestPool.shuffled(r).first()
    }

    fun dailyTitle(st: Store, m: DailyMission) = m.title.replace("Loomy", st.petName)

    private fun tierFor(improvement: Float): ChestTier? = when {
        improvement <= 0f -> null
        improvement < 0.10f -> ChestTier.MADERA
        improvement < 0.25f -> ChestTier.PLATA
        improvement < 0.40f -> ChestTier.ORO
        else -> ChestTier.DIAMANTE
    }

    /** Media de los 7 días anteriores a [before] (solo días con datos). */
    private fun weekAvg(ctx: Context, before: LocalDate, f: (com.pausa.app.data.DayStats) -> Long): Float? {
        val vals = (1..7).map { UsageRepo.day(ctx, before.minusDays(it.toLong())) }.filter { it.totalMs > 0 }.map { f(it) }
        return if (vals.isEmpty()) null else vals.average().toFloat()
    }

    /** Mejora (0.18 = un 18 % mejor que tu media) y el cofre que te toca ahora mismo. */
    fun chestStatus(ctx: Context, m: DailyMission): Pair<Float?, ChestTier?> {
        val today = LocalDate.now()
        val now = LocalTime.now()
        return when (m.id) {
            "c_yesterday" -> {
                val y = today.minusDays(1)
                val ys = UsageRepo.day(ctx, y)
                val avg = weekAvg(ctx, y) { it.totalMs }
                if (ys.totalMs <= 0 || avg == null || avg <= 0f) null to null
                else (1f - ys.totalMs / avg).let { it to tierFor(it) }
            }
            "c_today20" -> {
                val t = UsageRepo.today(ctx, 15_000L)
                val avg = weekAvg(ctx, today) { it.hourly.take(20).sum() }
                if (avg == null || avg <= 0f) null to null
                else {
                    val imp = 1f - t.hourly.take(20).sum() / avg
                    imp to (if (now.hour >= 20) tierFor(imp) else null)
                }
            }
            "c_pickups" -> {
                val t = UsageRepo.today(ctx, 15_000L)
                val avg = weekAvg(ctx, today) { it.pickups.toLong() }
                if (avg == null || avg <= 0f) null to null
                else {
                    val imp = 1f - t.pickups / avg
                    imp to (if (now.hour >= 20) tierFor(imp) else null)
                }
            }
            "c_focus" -> {
                val st = Store.get(ctx)
                val start = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                val min = st.focusLog.filter { it.first >= start }.sumOf { it.second }
                (min / 120f) to when { min >= 120 -> ChestTier.DIAMANTE; min >= 90 -> ChestTier.ORO; min >= 60 -> ChestTier.PLATA; min >= 30 -> ChestTier.MADERA; else -> null }
            }
            else -> null to null
        }
    }

    fun dailyDone(ctx: Context, m: DailyMission): Boolean {
        if (m.chest) return chestStatus(ctx, m).second != null
        val st = Store.get(ctx)
        val zone = ZoneId.systemDefault()
        val todayStart = LocalDate.now().atStartOfDay(zone).toInstant().toEpochMilli()
        val focusToday = st.focusLog.filter { it.first >= todayStart }
        val t = UsageRepo.today(ctx, 15_000L)
        val now = LocalTime.now()
        return when (m.id) {
            "d_focus" -> focusToday.isNotEmpty()
            "d_focus45" -> focusToday.sumOf { it.second } >= 45
            "d_yesterday" -> {
                val y = LocalDate.now().minusDays(1)
                val s = UsageRepo.day(ctx, y)
                s.totalMs > 0 && s.totalMs <= (st.dayGoal(y.toString()) ?: st.goalMs)
            }
            "d_happy" -> Pet.current(ctx, 15_000L).mood >= Mood.HAPPY
            "d_half18" -> now.hour >= 18 && t.totalMs < st.goalMs / 2
            "d_pickups20" -> now.hour >= 20 && t.pickups <= st.pickupGoal * 6 / 10
            "d_morning" -> now.hour >= 10 && t.hourly.take(10).sum() < 10 * 60_000L
            "d_gate" -> st.flag("gate_back_${LocalDate.now()}")
            else -> false
        }
    }

    fun claimed(st: Store, m: DailyMission) = st.flag("claim_${LocalDate.now()}_${m.id}")

    fun claim(ctx: Context, m: DailyMission): Boolean {
        val st = Store.get(ctx)
        if (claimed(st, m) || !dailyDone(ctx, m)) return false
        if (m.chest) {
            val tier = chestStatus(ctx, m).second ?: return false
            st.setFlag("claim_${LocalDate.now()}_${m.id}")
            st.chests = st.chests + tier.id
        } else {
            st.setFlag("claim_${LocalDate.now()}_${m.id}")
            if (m.pack != null) st.chests = st.chests + m.pack.id else earn(st, m.coins)
        }
        return true
    }

    // ---------- Cofres ----------

    /** Abre un cofre: sortea la rareza y te da un objeto que aún no tienes (nunca mítico). */
    fun openChest(st: Store, tier: ChestTier, rnd: kotlin.random.Random = kotlin.random.Random.Default): ChestResult? {
        val list = st.chests.toMutableList()
        if (!list.remove(tier.id)) return null
        st.chests = list
        val order = listOf(Rarity.COMUN, Rarity.RARO, Rarity.EPICO, Rarity.LEGENDARIO)
        var roll = rnd.nextInt(100)
        var idx = 0
        while (idx < 3 && roll >= tier.odds[idx]) { roll -= tier.odds[idx]; idx++ }
        fun pool(r: Rarity) = items.filter { it.rarity == r && it.price > 0 && !owns(st, it.id) }
        // Si ya tienes todo lo de esa rareza, prueba hacia arriba y luego hacia abajo
        val tryOrder = (idx until order.size).map { order[it] } + (idx - 1 downTo 0).map { order[it] }
        for (r in tryOrder) {
            val p = pool(r)
            if (p.isNotEmpty()) {
                val item = p[rnd.nextInt(p.size)]
                st.owned = st.owned + item.id
                return ChestResult(tier, item, r, 0)
            }
        }
        earn(st, tier.fallbackCoins)
        return ChestResult(tier, null, order[idx], tier.fallbackCoins)
    }
}
