package com.pausa.app.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.graphics.drawable.toBitmap

data class AppInfo(val pkg: String, val label: String)

/** Nombres, iconos y lista de apps instaladas. */
object Apps {
    private val labels = HashMap<String, String>()
    private val icons = HashMap<String, ImageBitmap?>()
    private var ignoredCache: Set<String>? = null
    private var launchableCache: List<AppInfo>? = null

    /** Ventanas del sistema que salen encima de una app sin que salgas de ella: permisos, compartir, elegir foto. */
    fun isHelper(pkg: String) = pkg == "com.android.systemui" || pkg == "android" || pkg == "com.android.intentresolver" ||
        "permissioncontroller" in pkg || "packageinstaller" in pkg || "providers.media" in pkg

    /** Apps que nunca cuentan como uso (launcher, interfaz del sistema, la propia Pausa). */
    fun ignored(ctx: Context): Set<String> {
        ignoredCache?.let { return it }
        val pm = ctx.packageManager
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val launchers = pm.queryIntentActivities(home, PackageManager.MATCH_ALL).map { it.activityInfo.packageName }
        val s = (launchers + listOf(ctx.packageName, "com.android.systemui", "android")).toSet()
        ignoredCache = s
        return s
    }

    fun label(ctx: Context, pkg: String): String = synchronized(labels) {
        labels.getOrPut(pkg) {
            try {
                val pm = ctx.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            } catch (_: Exception) {
                pkg.substringAfterLast('.').replaceFirstChar { it.uppercase() }
            }
        }
    }

    fun icon(ctx: Context, pkg: String): ImageBitmap? = synchronized(icons) {
        icons.getOrPut(pkg) {
            try {
                ctx.packageManager.getApplicationIcon(pkg).toBitmap(96, 96).asImageBitmap()
            } catch (_: Exception) { null }
        }
    }

    /** Apps que aparecen en el cajón de aplicaciones (las que se pueden bloquear). */
    fun launchable(ctx: Context): List<AppInfo> {
        launchableCache?.let { return it }
        val pm = ctx.packageManager
        val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val ignore = ignored(ctx)
        val list = pm.queryIntentActivities(i, 0)
            .map { it.activityInfo.packageName }
            .distinct()
            .filter { it !in ignore }
            .map { AppInfo(it, label(ctx, it)) }
            .sortedBy { it.label.lowercase() }
        launchableCache = list
        return list
    }

    /** Sugerencias de apps que suelen distraer, si están instaladas. */
    val commonDistracting = listOf(
        "com.instagram.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill",
        "com.facebook.katana", "com.twitter.android", "com.reddit.frontpage",
        "com.google.android.youtube", "com.snapchat.android", "com.pinterest",
        "tv.twitch.android.app", "com.netflix.mediaclient", "com.facebook.orca",
        "com.whatsapp", "org.telegram.messenger", "com.discord", "com.linkedin.android",
        "com.instagram.barcelona", "com.bereal.ft", "com.tinder", "com.spotify.music",
    )
}
