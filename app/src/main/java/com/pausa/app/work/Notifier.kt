package com.pausa.app.work

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.pausa.app.R
import com.pausa.app.data.Store
import com.pausa.app.ui.MainActivity

object Notifier {
    private const val CH_GENERAL = "general"
    private const val CH_LIMITS = "limits"

    fun createChannels(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH_GENERAL, "Logros y resúmenes", NotificationManager.IMPORTANCE_DEFAULT))
        nm.createNotificationChannel(NotificationChannel(CH_LIMITS, "Avisos de tiempo", NotificationManager.IMPORTANCE_DEFAULT))
    }

    fun canNotify(ctx: Context): Boolean =
        Build.VERSION.SDK_INT < 33 ||
            ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    fun show(ctx: Context, id: Int, title: String, text: String, limits: Boolean = false) {
        if (!canNotify(ctx)) return
        createChannels(ctx)
        val pi = PendingIntent.getActivity(ctx, 0, Intent(ctx, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP), PendingIntent.FLAG_IMMUTABLE)
        val n = NotificationCompat.Builder(ctx, if (limits) CH_LIMITS else CH_GENERAL)
            .setSmallIcon(R.drawable.ic_launcher_fg)
            .setColor(0xFF9BE7C4.toInt())
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi)
            .setAutoCancel(true)
            .build()
        try { NotificationManagerCompat.from(ctx).notify(id, n) } catch (_: SecurityException) {}
    }

    /** Envía como notificación las felicitaciones pendientes. */
    fun flush(ctx: Context) {
        val st = Store.get(ctx)
        val list = st.pendingNotify
        if (list.isEmpty()) return
        st.pendingNotify = emptyList()
        list.takeLast(3).forEachIndexed { i, c ->
            show(ctx, 2000 + (System.currentTimeMillis() % 1000).toInt() + i, "${c.emoji} ${c.title}", c.message)
        }
    }
}
