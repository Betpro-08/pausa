package com.pausa.app.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.pausa.app.logic.Island
import com.pausa.app.logic.Pet

/** Entrada para dinamic island. Protegida por POST_ISLAND: solo la isla (o Pausa) puede mandar. */
class IslandReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, i: Intent) {
        val app = ctx.applicationContext
        val pending = goAsync()
        Thread {
            try {
                when (i.action) {
                    Island.ACTION_ADD_STUDY -> {
                        val s = i.getLongExtra("start", 0L)
                        val e = i.getLongExtra("end", 0L)
                        if (s > 0 && e > s) Island.addStudy(app, s, e)
                        android.os.Handler(android.os.Looper.getMainLooper()).post { com.pausa.app.ui.Ui.bump() }
                    }
                    Island.ACTION_PET_REQUEST -> Island.sendPet(app, Pet.current(app, 60_000L), silent = true)
                }
            } catch (_: Exception) {
            } finally { pending.finish() }
        }.start()
    }
}
