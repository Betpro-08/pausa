package com.pausa.app.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.util.SizeF
import android.widget.RemoteViews
import com.pausa.app.R
import com.pausa.app.data.DayStats
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Pet
import com.pausa.app.logic.PetState
import com.pausa.app.logic.fmtDur
import com.pausa.app.ui.MainActivity
import com.pausa.app.ui.PetPainter
import com.pausa.app.work.PetNotification

/**
 * Widget de la pantalla de inicio. Empieza en 2x1 con el tiempo de hoy;
 * si se hace más grande aparece también la mascota con cómo se encuentra.
 */
class PausaWidget : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager, ids: IntArray) = refreshAsync(ctx)

    override fun onAppWidgetOptionsChanged(ctx: Context, mgr: AppWidgetManager, id: Int, options: Bundle) = refreshAsync(ctx)

    private fun refreshAsync(ctx: Context) {
        val pending = goAsync()
        Thread {
            try { lastKey = ""; updateAll(ctx, UsageRepo.today(ctx)) } catch (_: Exception) {} finally { pending.finish() }
        }.start()
    }

    enum class Kind { SMALL, WIDE, TALL, BIG }

    companion object {
        @Volatile private var lastKey = ""

        /** Actualiza el widget si ha cambiado algo de lo que se ve (barato: se puede llamar a menudo). */
        fun refresh(ctx: Context) {
            try { updateAll(ctx, UsageRepo.today(ctx)) } catch (_: Exception) {}
        }

        /** Qué diseño toca para un tamaño (en dp). */
        fun kindFor(widthDp: Float, heightDp: Float): Kind = when {
            widthDp >= 180f && heightDp >= 100f -> Kind.BIG
            widthDp >= 180f -> Kind.WIDE
            heightDp >= 100f -> Kind.TALL
            else -> Kind.SMALL
        }

        fun updateAll(ctx: Context, s: DayStats) {
            val mgr = AppWidgetManager.getInstance(ctx)
            val ids = mgr.getAppWidgetIds(ComponentName(ctx, PausaWidget::class.java))
            if (ids.isEmpty()) return
            val st = Store.get(ctx)
            val pet = Pet.current(ctx)
            val key = "${s.totalMs / 60_000}|${st.goalMs}|${pet.mood}|${pet.health}|${Pet.look(ctx)}|${st.petName}|${ids.joinToString()}|" +
                ids.joinToString { id -> mgr.getAppWidgetOptions(id).let { o -> "${o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH)}x${o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT)}" } }
            if (key == lastKey) return
            lastKey = key
            val small = views(ctx, Kind.SMALL, s, pet)
            val wide = views(ctx, Kind.WIDE, s, pet)
            val tall = views(ctx, Kind.TALL, s, pet)
            val big = views(ctx, Kind.BIG, s, pet)
            for (id in ids) {
                val rv = if (Build.VERSION.SDK_INT >= 31) {
                    // El sistema elige el diseño según el tamaño real del widget
                    RemoteViews(mapOf(
                        SizeF(100f, 30f) to small,
                        SizeF(100f, 100f) to tall,
                        SizeF(180f, 30f) to wide,
                        SizeF(180f, 100f) to big,
                    ))
                } else {
                    val o = mgr.getAppWidgetOptions(id)
                    // En vertical el ancho real es el mínimo y el alto, el máximo
                    when (kindFor(o.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH).toFloat(), o.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT).toFloat())) {
                        Kind.SMALL -> small; Kind.WIDE -> wide; Kind.TALL -> tall; Kind.BIG -> big
                    }
                }
                mgr.updateAppWidget(id, rv)
            }
        }

        /** Construye uno de los tres diseños. */
        fun views(ctx: Context, kind: Kind, s: DayStats, pet: PetState): RemoteViews {
            val st = Store.get(ctx)
            val goal = st.goalMs
            val pct = if (goal > 0) ((s.totalMs * 100) / goal).toInt().coerceIn(0, 100) else 0
            val layout = when (kind) { Kind.SMALL -> R.layout.widget; Kind.WIDE, Kind.BIG -> R.layout.widget_wide; Kind.TALL -> R.layout.widget_tall }
            val v = RemoteViews(ctx.packageName, layout)
            v.setTextViewText(R.id.w_time, if (s.totalMs < 60_000L) "0 min" else fmtDur(s.totalMs))
            v.setTextViewText(R.id.w_goal, "de ${fmtDur(goal)}")
            v.setProgressBar(R.id.w_progress, 100, pct, false)
            if (kind != Kind.SMALL) {
                val color = PetNotification.healthColor(pet.health)
                v.setImageViewBitmap(R.id.w_pet, PetPainter.bitmap(260, pet.mood, Pet.look(ctx)))
                v.setTextViewText(R.id.w_mood, "${st.petName} ${pet.mood.verb}")
                v.setTextColor(R.id.w_mood, color)
                if (kind == Kind.BIG) {
                    val streak = if (st.streak > 0) ", racha de ${st.streak}" else ""
                    v.setTextViewText(R.id.w_sub, "Salud ${pet.health} %$streak")
                } else if (kind == Kind.WIDE) {
                    // En 4x1 no cabe una línea más
                    v.setViewVisibility(R.id.w_sub, android.view.View.GONE)
                }
            }
            val open = Intent(ctx, MainActivity::class.java).apply {
                if (kind != Kind.SMALL) putExtra("tab", "pet")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            }
            val pi = PendingIntent.getActivity(ctx, 10 + kind.ordinal, open, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
            v.setOnClickPendingIntent(R.id.widget_root, pi)
            return v
        }
    }
}
