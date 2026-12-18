package com.pausa.app.work

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Build
import android.widget.RemoteViews
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.pausa.app.R
import com.pausa.app.data.Store
import com.pausa.app.logic.Mood
import com.pausa.app.logic.Pet
import com.pausa.app.logic.PetState
import com.pausa.app.ui.MainActivity
import com.pausa.app.ui.PetPainter

/** Notificación permanente con la imagen de la mascota, su ánimo y su salud. */
object PetNotification {
    private const val CHANNEL = "pet"
    const val ID = 77

    /** Color de la barra según la salud. */
    fun healthColor(h: Int): Int = when {
        h >= 55 -> 0xFF5FCFA0.toInt()
        h >= 35 -> 0xFFF2C46D.toInt()
        else -> 0xFFF08A7E.toInt()
    }

    /**
     * Pone o actualiza la notificación. Solo la vuelve a publicar si algo ha cambiado
     * (o si el usuario la ha quitado), para no gastar batería.
     */
    fun update(ctx: Context, state: PetState? = null, force: Boolean = false) {
        val st = Store.get(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
        if (!st.petNotif || !Notifier.canNotify(ctx)) {
            if (lastKey != null) { nm.cancel(ID); lastKey = null }
            return
        }
        val s = state ?: try { Pet.current(ctx, 20_000L) } catch (_: Exception) { return }
        val look = Pet.look(ctx)
        val key = "${s.mood}|${s.health}|$look|${st.petName}"
        val showing = try { nm.activeNotifications.any { it.id == ID } } catch (_: Exception) { false }
        if (!force && showing && key == lastKey) return
        lastKey = key
        try { NotificationManagerCompat.from(ctx).notify(ID, build(ctx, s)) } catch (_: SecurityException) {}
    }

    fun cancel(ctx: Context) {
        ctx.getSystemService(NotificationManager::class.java)?.cancel(ID)
        lastKey = null
    }

    @Volatile private var lastKey: String? = null

    /** Vistas de la notificación (pequeña y desplegada). */
    fun views(ctx: Context, s: PetState): Pair<RemoteViews, RemoteViews> = parts(ctx, s).let { it.collapsed to it.expanded }

    fun build(ctx: Context, s: PetState): Notification {
        val (collapsed, expanded, color, title, sub) = parts(ctx, s)
        val pi = PendingIntent.getActivity(ctx, 77, Intent(ctx, MainActivity::class.java)
            .putExtra("tab", "pet")
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        return NotificationCompat.Builder(ctx, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setColor(color)
            .setContentTitle(title)
            .setContentText(sub)
            .setCustomContentView(collapsed)
            .setCustomBigContentView(expanded)
            .setStyle(NotificationCompat.DecoratedCustomViewStyle())
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setSilent(true)
            .setShowWhen(false)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setContentIntent(pi)
            .build()
    }

    private data class Parts(val collapsed: RemoteViews, val expanded: RemoteViews, val color: Int, val title: String, val sub: String)

    private fun parts(ctx: Context, s: PetState): Parts {
        val st = Store.get(ctx)
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Estado de ${st.petName}", NotificationManager.IMPORTANCE_LOW).apply {
            description = "Notificación fija con el ánimo y la salud de tu mascota"
            setShowBadge(false)
        })
        val look = Pet.look(ctx)
        val density = ctx.resources.displayMetrics.density
        val big = PetPainter.bitmap((104 * density).toInt().coerceAtMost(420), s.mood, look)
        val small = PetPainter.bitmap((48 * density).toInt().coerceAtMost(200), s.mood, look)
        val title = "${st.petName} ${s.mood.verb}"
        val pct = "${s.health} %"
        val color = healthColor(s.health)
        val sub = "Salud ${s.health} % · " + when (s.mood) {
            Mood.RADIANT -> "en plena forma"
            Mood.HAPPY -> "muy bien"
            Mood.CALM -> "bien"
            Mood.SAD -> "necesita un descanso"
            Mood.SICK -> "deja el móvil un rato"
        }

        fun views(layout: Int, bmp: android.graphics.Bitmap) = RemoteViews(ctx.packageName, layout).apply {
            setImageViewBitmap(R.id.n_pet, bmp)
            setTextViewText(R.id.n_title, title)
            setTextViewText(R.id.n_pct, pct)
            setProgressBar(R.id.n_bar, 100, s.health, false)
            if (Build.VERSION.SDK_INT >= 31) {
                setColorStateList(R.id.n_bar, "setProgressTintList", ColorStateList.valueOf(color))
            }
        }
        val collapsed = views(R.layout.notif_pet, small)
        val expanded = views(R.layout.notif_pet_big, big).apply {
            setTextViewText(R.id.n_phrase, s.mood.phrase)
            setTextViewText(R.id.n_sub, if (s.goalMs > 0) "Tiempo de pantalla hoy: ${com.pausa.app.logic.fmtDur(s.usedMs)} de ${com.pausa.app.logic.fmtDur(s.goalMs)}" else "")
        }
        return Parts(collapsed, expanded, color, title, sub)
    }
}
