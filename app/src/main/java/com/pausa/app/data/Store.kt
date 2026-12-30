package com.pausa.app.data

import android.content.Context
import android.content.SharedPreferences
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** Almacenamiento local sencillo (SharedPreferences + JSON). Todo se queda en el móvil. */
class Store private constructor(ctx: Context) {
    private val p: SharedPreferences = ctx.getSharedPreferences("pausa", Context.MODE_PRIVATE)

    companion object {
        @Volatile private var inst: Store? = null
        fun get(ctx: Context): Store = inst ?: synchronized(this) {
            inst ?: Store(ctx.applicationContext).also { inst = it }
        }
        /** Se incrementa con cada cambio para que la UI se refresque. */
        @Volatile var version = 0L
    }

    private fun changed() { version++ }

    // ---------- Ajustes ----------
    var onboarded: Boolean
        get() = p.getBoolean("onboarded", false)
        set(v) { p.edit().putBoolean("onboarded", v).apply(); changed() }
    var name: String
        get() = p.getString("name", "") ?: ""
        set(v) { p.edit().putString("name", v).apply(); changed() }
    /** Segundos de espera en la pantalla de aperturas antes de poder entrar (0 = sin espera). */
    var gateWait: Int
        get() = p.getInt("gateWait", 10)
        set(v) { p.edit().putInt("gateWait", v).apply(); changed() }
    var goalMinutes: Int
        get() = p.getInt("goal", 180)
        set(v) { p.edit().putInt("goal", v).apply(); changed() }
    var pickupGoal: Int
        get() = p.getInt("pickupGoal", 60)
        set(v) { p.edit().putInt("pickupGoal", v).apply(); changed() }
    var theme: String // dark | light | system
        get() = p.getString("theme", "dark") ?: "dark"
        set(v) { p.edit().putString("theme", v).apply(); changed() }
    var notifLimits: Boolean
        get() = p.getBoolean("notifLimits", true)
        set(v) { p.edit().putBoolean("notifLimits", v).apply(); changed() }
    var notifDaily: Boolean
        get() = p.getBoolean("notifDaily", true)
        set(v) { p.edit().putBoolean("notifDaily", v).apply(); changed() }
    var allowSnooze: Boolean
        get() = p.getBoolean("allowSnooze", true)
        set(v) { p.edit().putBoolean("allowSnooze", v).apply(); changed() }
    var distracting: Set<String>
        get() = p.getStringSet("distracting", emptySet())?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("distracting", v).apply(); changed() }

    val goalMs get() = goalMinutes * 60_000L

    // ---------- Límites ----------
    var limits: List<AppLimit>
        get() {
            val today = LocalDate.now().toString()
            val raw = arr("limits").map {
                AppLimit(it.getString("pkg"), it.getInt("min"), it.optInt("opens", 0), it.optInt("per", 0),
                    if (it.has("nopens")) it.getInt("nopens") else null, it.optString("nfrom").ifEmpty { null })
            }
            // Los cambios de aperturas guardados ayer (o antes) entran en vigor hoy.
            if (raw.none { it.nextOpens != null && (it.nextFrom ?: "") <= today }) return raw
            val out = raw.mapNotNull { l ->
                if (l.nextOpens == null || (l.nextFrom ?: "") > today) l
                else l.copy(opens = l.nextOpens, perOpen = if (l.nextOpens > 0) l.perOpen else 0, nextOpens = null, nextFrom = null)
                    .takeIf { it.minutes > 0 || it.opens > 0 }
            }
            saveLimits(out)
            return out
        }
        set(v) = saveLimits(v)

    private fun saveLimits(v: List<AppLimit>) = putArr("limits", v.map {
        JSONObject().put("pkg", it.pkg).put("min", it.minutes).put("opens", it.opens).put("per", it.perOpen).apply {
            if (it.nextOpens != null) put("nopens", it.nextOpens).put("nfrom", it.nextFrom)
        }
    })

    private fun tomorrow() = LocalDate.now().plusDays(1).toString()

    fun limitFor(pkg: String) = limits.firstOrNull { it.pkg == pkg }

    /** Las aperturas máximas de un límite que ya existía solo cambian a partir de mañana;
     *  el tiempo total y el tiempo por apertura se aplican al momento. */
    fun setLimit(l: AppLimit) {
        val old = limitFor(l.pkg)
        val v = when {
            old == null || old.opens == 0 -> l.copy(nextOpens = null, nextFrom = null)
            l.opens == old.opens -> l.copy(nextOpens = null, nextFrom = null)
            else -> l.copy(opens = old.opens, perOpen = if (l.opens > 0) l.perOpen else old.perOpen,
                nextOpens = l.opens, nextFrom = tomorrow())
        }
        limits = limits.filter { it.pkg != l.pkg } + v
    }

    /** Quitar un límite con aperturas lo deja hasta mañana con las aperturas de hoy. */
    fun removeLimit(pkg: String) {
        val old = limitFor(pkg)
        limits = if (old != null && old.opens > 0)
            limits.filter { it.pkg != pkg } + old.copy(minutes = 0, nextOpens = 0, nextFrom = tomorrow())
        else limits.filter { it.pkg != pkg }
    }

    // ---------- Mascota ----------
    var petName: String
        get() = (p.getString("petName", "Loomy") ?: "Loomy").let { if (it == "Lumo") "Loomy" else it }
        set(v) { p.edit().putString("petName", v).apply(); changed() }
    var petBody: String
        get() = p.getString("petBody", "menta") ?: "menta"
        set(v) { p.edit().putString("petBody", v).apply(); changed() }
    var petEyes: String
        get() = p.getString("petEyes", "noche") ?: "noche"
        set(v) { p.edit().putString("petEyes", v).apply(); changed() }
    var petAcc: String
        get() = p.getString("petAcc", "ninguno") ?: "ninguno"
        set(v) { p.edit().putString("petAcc", v).apply(); changed() }
    var petFace: String
        get() = p.getString("petFace", "sin_cara") ?: "sin_cara"
        set(v) { p.edit().putString("petFace", v).apply(); changed() }
    var petNeck: String
        get() = p.getString("petNeck", "sin_cuello") ?: "sin_cuello"
        set(v) { p.edit().putString("petNeck", v).apply(); changed() }
    var petOutfit: String
        get() = p.getString("petOutfit", "ninguna") ?: "ninguna"
        set(v) { p.edit().putString("petOutfit", v).apply(); changed() }
    /** Cofres sin abrir: "madera" | "plata" | "oro". */
    var chests: List<String>
        get() = (p.getString("chests", "") ?: "").split(",").filter { it.isNotBlank() }
        set(v) { p.edit().putString("chests", v.joinToString(",")).apply(); changed() }
    var appBg: String
        get() = p.getString("appBg", "bg_noche") ?: "bg_noche"
        set(v) { p.edit().putString("appBg", v).apply(); changed() }
    /** Semillas: la moneda de la tienda. */
    var coins: Int
        get() = p.getInt("coins", 0)
        set(v) { p.edit().putInt("coins", maxOf(0, v)).apply(); changed() }
    /** Cosméticos comprados. */
    var owned: Set<String>
        get() = p.getStringSet("owned", emptySet())?.toSet() ?: emptySet()
        set(v) { p.edit().putStringSet("owned", v).apply(); changed() }
    /** Notificación fija con la mascota y su salud. */
    var petNotif: Boolean
        get() = p.getBoolean("petNotif", true)
        set(v) { p.edit().putBoolean("petNotif", v).apply(); changed() }
    var petIsland: Boolean
        get() = p.getBoolean("petIsland", true)
        set(v) { p.edit().putBoolean("petIsland", v).apply(); changed() }
    /** Último ánimo mostrado (-1 = aún ninguno). */
    var petMood: Int
        get() = p.getInt("petMood", -1)
        set(v) { p.edit().putInt("petMood", v).apply() }
    fun requestIslandTest() { p.edit().putBoolean("islandTest", true).apply() }
    fun consumeIslandTest(): Boolean {
        val v = p.getBoolean("islandTest", false)
        if (v) p.edit().putBoolean("islandTest", false).apply()
        return v
    }

    // ---------- Aperturas con permiso ----------
    /** Aperturas concedidas hoy desde la pantalla de Pausa. */
    fun grantedToday(pkg: String): Int = p.getInt("granted_${LocalDate.now()}_$pkg", 0)
    fun sessionUntil(pkg: String): Long = p.getLong("sess_$pkg", 0L)
    fun setSessionUntil(pkg: String, until: Long) { p.edit().putLong("sess_$pkg", until).apply(); changed() }
    /** Cuándo saliste de la app con la apertura en curso (0 = sigues dentro). */
    fun leftAt(pkg: String): Long = p.getLong("left_$pkg", 0L)
    fun setLeftAt(pkg: String, t: Long) { p.edit().putLong("left_$pkg", t).apply() }
    fun resume(pkg: String, until: Long) { p.edit().putLong("sess_$pkg", until).remove("left_$pkg").apply() }
    fun grantOpen(pkg: String, until: Long) {
        p.edit().putInt("granted_${LocalDate.now()}_$pkg", grantedToday(pkg) + 1).putLong("sess_$pkg", until).remove("left_$pkg").apply()
        changed()
    }

    // ---------- Horarios ----------
    var schedules: List<Schedule>
        get() = arr("schedules").map {
            Schedule(
                it.getString("id"), it.getString("name"), it.getInt("s"), it.getInt("e"),
                it.getJSONArray("days").ints().toSet(), it.getJSONArray("pkgs").strings().toSet(),
                it.optBoolean("on", true), it.optBoolean("strict", false),
            )
        }
        set(v) = putArr("schedules", v.map {
            JSONObject().put("id", it.id).put("name", it.name).put("s", it.startMin).put("e", it.endMin)
                .put("days", JSONArray(it.days.toList())).put("pkgs", JSONArray(it.pkgs.toList()))
                .put("on", it.enabled).put("strict", it.strict)
        })

    fun saveSchedule(s: Schedule) { schedules = schedules.filter { it.id != s.id } + s }
    fun removeSchedule(id: String) { schedules = schedules.filter { it.id != id } }

    // ---------- Enfoque ----------
    var focus: Focus?
        get() = p.getString("focus", null)?.let {
            val o = JSONObject(it)
            Focus(o.getLong("s"), o.getLong("e"), o.getJSONArray("pkgs").strings().toSet(), o.getBoolean("strict"), o.optBoolean("done", false))
        }
        set(v) {
            if (v == null) p.edit().remove("focus").apply()
            else p.edit().putString("focus", JSONObject().put("s", v.startAt).put("e", v.endAt)
                .put("pkgs", JSONArray(v.pkgs.toList())).put("strict", v.strict).put("done", v.completed).toString()).apply()
            changed()
        }

    // ---------- Estudio (desde dinamic island) ----------
    var studies: List<Study>
        get() = arr("studies").map { Study(it.getString("id"), it.getLong("s"), it.getLong("e"), it.getJSONArray("pkgs").strings().toSet()) }
        set(v) = putArr("studies", v.sortedBy { it.startAt }.map {
            JSONObject().put("id", it.id).put("s", it.startAt).put("e", it.endAt).put("pkgs", JSONArray(it.pkgs.toList()))
        }).also { changed() }

    /** Añade un intervalo con las apps que distraen de ahora (o, si no hay, las que tienen límite). */
    fun addStudy(startAt: Long, endAt: Long): Study? {
        if (endAt <= startAt || endAt <= System.currentTimeMillis()) return null
        val pkgs = distracting.ifEmpty { limits.map { it.pkg }.toSet() }
        val s = Study("st_$startAt-$endAt", startAt, endAt, pkgs)
        studies = studies.filter { it.id != s.id } + s
        return s
    }

    fun removeStudy(id: String) { studies = studies.filter { it.id != id } }

    /** Registro de sesiones de enfoque completadas: [inicio, minutos]. */
    var focusLog: List<Pair<Long, Int>>
        get() = arr("focusLog").map { it.getLong("t") to it.getInt("m") }
        set(v) = putArr("focusLog", v.takeLast(500).map { JSONObject().put("t", it.first).put("m", it.second) })

    // ---------- "5 minutos más" ----------
    fun snoozeUntil(pkg: String): Long = p.getLong("snooze_$pkg", 0L)
    fun setSnooze(pkg: String, until: Long) { p.edit().putLong("snooze_$pkg", until).apply(); changed() }
    fun snoozesToday(): Int = p.getInt("snoozes_${LocalDate.now()}", 0)
    fun addSnoozeToday() { p.edit().putInt("snoozes_${LocalDate.now()}", snoozesToday() + 1).apply() }

    // ---------- Gamificación ----------
    var points: Int
        get() = p.getInt("points", 0)
        set(v) { p.edit().putInt("points", maxOf(0, v)).apply(); changed() }
    var streak: Int
        get() = p.getInt("streak", 0)
        set(v) { p.edit().putInt("streak", v).apply(); changed() }
    var bestStreak: Int
        get() = p.getInt("bestStreak", 0)
        set(v) { p.edit().putInt("bestStreak", v).apply(); changed() }
    var lastEvaluated: String?
        get() = p.getString("lastEval", null)
        set(v) { p.edit().putString("lastEval", v).apply() }

    var achievements: Map<String, Long>
        get() = p.getString("ach", null)?.let { s ->
            val o = JSONObject(s); o.keys().asSequence().associateWith { o.getLong(it) }
        } ?: emptyMap()
        set(v) { p.edit().putString("ach", JSONObject(v).toString()).apply(); changed() }

    var challenges: List<ActiveChallenge>
        get() = arr("challenges").map { ActiveChallenge(it.getString("id"), it.getString("start"), it.getString("status")) }
        set(v) = putArr("challenges", v.map { JSONObject().put("id", it.id).put("start", it.startDate).put("status", it.status) })

    var celebrations: List<Celebration>
        get() = arr("celeb").map { Celebration(it.getString("e"), it.getString("t"), it.getString("m")) }
        set(v) = putArr("celeb", v.map { JSONObject().put("e", it.emoji).put("t", it.title).put("m", it.message) })

    fun celebrate(c: Celebration, notify: Boolean = true) {
        celebrations = celebrations + c
        if (notify) pendingNotify = pendingNotify + c
    }

    var pendingNotify: List<Celebration>
        get() = arr("pendNotif").map { Celebration(it.getString("e"), it.getString("t"), it.getString("m")) }
        set(v) = putArr("pendNotif", v.map { JSONObject().put("e", it.emoji).put("t", it.title).put("m", it.message) })

    // ---------- Histórico diario ----------
    fun saveDay(date: String, s: DayStats, goalMs: Long) {
        val apps = JSONObject()
        s.apps.take(25).forEach { apps.put(it.pkg, JSONArray().put(it.ms).put(it.opens)) }
        val o = JSONObject().put("t", s.totalMs).put("p", s.pickups).put("o", s.opens).put("g", goalMs)
            .put("h", JSONArray(s.hourly.toList())).put("a", apps).put("f", s.firstPickupAt ?: 0L)
        p.edit().putString("day_$date", o.toString()).apply()
    }

    fun loadDay(date: String, dayStart: Long): DayStats? {
        val o = p.getString("day_$date", null)?.let { JSONObject(it) } ?: return null
        val a = o.getJSONObject("a")
        val apps = a.keys().asSequence().map { k ->
            val v = a.getJSONArray(k); AppStat(k, v.getLong(0), v.getInt(1))
        }.sortedByDescending { it.ms }.toList()
        val h = o.getJSONArray("h")
        val f = o.optLong("f", 0L)
        return DayStats(dayStart, o.getLong("t"), o.getInt("p"), o.getInt("o"), apps,
            LongArray(24) { if (it < h.length()) h.getLong(it) else 0L }, if (f > 0) f else null)
    }

    fun dayGoal(date: String): Long? = p.getString("day_$date", null)?.let { JSONObject(it).optLong("g", goalMs) }

    fun flag(key: String): Boolean = p.getBoolean("flag_$key", false)
    fun setFlag(key: String) { p.edit().putBoolean("flag_$key", true).apply() }

    fun resetAll() { p.edit().clear().apply(); changed() }

    // ---------- utilidades JSON ----------
    private fun arr(key: String): List<JSONObject> {
        val s = p.getString(key, null) ?: return emptyList()
        val a = JSONArray(s)
        return (0 until a.length()).map { a.getJSONObject(it) }
    }

    private fun putArr(key: String, list: List<JSONObject>) {
        p.edit().putString(key, JSONArray(list).toString()).apply(); changed()
    }
}

fun JSONArray.ints() = (0 until length()).map { getInt(it) }
fun JSONArray.strings() = (0 until length()).map { getString(it) }
