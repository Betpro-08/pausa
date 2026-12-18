package com.pausa.app.logic

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import com.pausa.app.data.Store
import com.pausa.app.ui.PetPainter
import com.pausa.app.work.PetNotification
import java.io.ByteArrayOutputStream

/**
 * Conexión con dinamic island (otra app, otra firma). La isla define el permiso POST_ISLAND como
 * knownSigner con la huella de Pausa: solo estas dos apps pueden mandarse cosas.
 *
 * - Pausa → isla: avisos de Loomy (y su imagen, para la tarjeta de estudio).
 * - Isla → Pausa: intervalos de estudio y peticiones de la imagen de Loomy ([com.pausa.app.service.IslandReceiver]).
 */
object Island {
    const val PKG = "com.dinamicisland.app"
    const val PERM = "com.dinamicisland.app.permission.POST_ISLAND"
    const val ACTION_POST = "com.dinamicisland.app.action.POST"
    const val ACTION_ADD_STUDY = "com.pausa.app.action.ADD_STUDY"
    const val ACTION_PET_REQUEST = "com.pausa.app.action.PET_REQUEST"

    fun installed(ctx: Context) = runCatching { ctx.packageManager.getPackageInfo(PKG, 0) }.isSuccess

    /** La isla está instalada y Pausa tiene su permiso (hay que instalar la isla 2.8 antes que esta Pausa). */
    fun connected(ctx: Context) = installed(ctx) && ctx.checkSelfPermission(PERM) == PackageManager.PERMISSION_GRANTED

    /**
     * Manda a Loomy a la isla. Con [silent] solo actualiza su imagen (para la tarjeta de estudio)
     * sin enseñar nada. Devuelve false si la isla no está conectada.
     */
    fun sendPet(ctx: Context, state: PetState, silent: Boolean): Boolean {
        if (!connected(ctx)) return false
        val (title, sub) = Pet.islandText(ctx, state)
        val i = Intent(ACTION_POST).setPackage(PKG)
            .putExtra("kind", "pet")
            .putExtra("key", "pausa:pet")
            .putExtra("title", title)
            .putExtra("text", sub)
            .putExtra("health", state.health)
            .putExtra("color", PetNotification.healthColor(state.health))
            .putExtra("silent", silent)
            .putExtra("icon", PetPainter.bitmap(192, state.mood, Pet.look(ctx)).let { b ->
                ByteArrayOutputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it); it.toByteArray() }
            })
        return runCatching { ctx.sendBroadcast(i, PERM) }.isSuccess
    }

    /** Lo que se ha elegido en la isla: guardarlo como estudio. */
    fun addStudy(ctx: Context, start: Long, end: Long) = Store.get(ctx).addStudy(start, end)
}
