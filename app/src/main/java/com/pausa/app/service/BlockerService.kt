package com.pausa.app.service

import android.accessibilityservice.AccessibilityService
import android.content.Context
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Intent
import android.content.IntentFilter
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.PowerManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.animation.OvershootInterpolator
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.pausa.app.logic.Pet
import com.pausa.app.ui.PetPainter
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import android.view.inputmethod.InputMethodManager
import com.pausa.app.data.Apps
import com.pausa.app.data.Store
import com.pausa.app.data.UsageRepo
import com.pausa.app.logic.Blocker
import com.pausa.app.logic.Gamification
import com.pausa.app.ui.BlockActivity
import com.pausa.app.ui.GateActivity
import com.pausa.app.work.Notifier
import java.util.concurrent.Executors

/**
 * Servicio de accesibilidad: solo escucha qué app pasa a primer plano y, según tus reglas,
 * muestra la pantalla de aperturas o la de pausa.
 */
class BlockerService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private val exec = Executors.newSingleThreadExecutor()
    @Volatile private var current: String? = null
    private var lastShownPkg: String? = null
    private var lastShownAt = 0L
    /** Última vez que una ventana de Pausa pasó a primer plano. */
    @Volatile private var ownShownAt = 0L
    private var imes: Set<String> = emptySet()

    private val tick = object : Runnable {
        override fun run() {
            exec.execute {
                try {
                    if (Gamification.checkFocus(this@BlockerService)) Notifier.flush(this@BlockerService)
                    if (inUse()) current?.let { evaluate(it) }
                    checkPet()
                } catch (_: Exception) {}
            }
            handler.postDelayed(this, 5_000L)
        }
    }

    /** Pantalla encendida y desbloqueada: a oscuras no se enseña ninguna pantalla. */
    private fun inUse() = getSystemService(PowerManager::class.java)?.isInteractive != false &&
        getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != true

    /** Apagar la pantalla es salir de la app; al desbloquear se mira si la apertura sigue valiendo. */
    private val screen = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) {
            val pkg = current ?: return
            if (i.action == Intent.ACTION_SCREEN_OFF) Blocker.left(this@BlockerService, pkg)
            else if (inUse()) exec.execute { evaluate(pkg) }
        }
    }

    /** ¿Es una pantalla de verdad? Los avisos flotantes, menús y teclados de otras apps no son «abrir» esa app. */
    private fun isScreen(pkg: String, cls: String?): Boolean {
        if (cls == null || !cls.startsWith("android.")) return true
        return try { packageManager.getActivityInfo(android.content.ComponentName(pkg, cls), 0); true } catch (_: Exception) { false }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        registerReceiver(screen, IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT)
        })
        imes = try {
            getSystemService(InputMethodManager::class.java).enabledInputMethodList.map { it.packageName }.toSet()
        } catch (_: Exception) { emptySet() }
        handler.post(tick)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return
        if (pkg in imes || Apps.isHelper(pkg)) return
        val prev = current
        if (pkg != prev && !isScreen(pkg, event.className?.toString())) return
        current = pkg
        if (pkg == packageName) ownShownAt = System.currentTimeMillis()
        // Has ido a otro sitio: si vuelves a la de antes, su pantalla tiene que salir al momento.
        else if (pkg != lastShownPkg) lastShownPkg = null
        if (prev != null && prev != pkg) Blocker.left(this, prev)

        if (pkg == packageName || pkg in Apps.ignored(this)) return
        exec.execute { evaluate(pkg) }
    }

    /** Al acabarse el temporizador la pantalla sale en ese momento, sin esperar a la siguiente revisión. */
    private val ended = Runnable { val pkg = current; if (pkg != null && inUse()) exec.execute { evaluate(pkg) } }
    private fun watchEnd(pkg: String) {
        handler.removeCallbacks(ended)
        val left = Store.get(this).sessionUntil(pkg) - System.currentTimeMillis()
        if (left in 1..3_600_000L) handler.postDelayed(ended, left + 50)
    }

    private fun evaluate(pkg: String) {
        if (pkg == packageName || pkg in Apps.ignored(this)) return
        val reason = try {
            Blocker.check(this, pkg) { UsageRepo.today(this, 20_000L) }
        } catch (_: Exception) { null }
        if (reason != null) {
            show(pkg, Intent(this, BlockActivity::class.java).apply {
                putExtra("pkg", pkg)
                putExtra("kind", reason.kind)
                putExtra("title", reason.title)
                putExtra("detail", reason.detail)
                putExtra("strict", reason.strict)
            })
            return
        }
        val gate = try { Blocker.gate(this, pkg) } catch (_: Exception) { return }
        if (gate == null) { if (current == pkg) { Blocker.back(this, pkg); watchEnd(pkg) }; return }
        show(pkg, Intent(this, GateActivity::class.java).apply {
            putExtra("pkg", pkg)
            putExtra("left", gate.left)
            putExtra("max", gate.max)
            putExtra("per", gate.perOpen)
            putExtra("expired", gate.expired)
        })
    }

    /**
     * Pone la pantalla de aperturas (o la de pausa) encima de la app.
     * Antes se pulsaba "Inicio" y luego se abría la pantalla, pero Android retrasa o cancela
     * las aperturas justo después de pulsar Inicio, y a veces te quedabas en el escritorio sin la pantalla.
     * Ahora se abre directamente encima y, si no aparece, se vuelve a intentar.
     */
    private fun show(pkg: String, intent: Intent, attempt: Int = 0) {
        handler.post {
            if (current != pkg || com.pausa.app.ui.OverlayState.visible) return@post
            val now = System.currentTimeMillis()
            if (attempt == 0) {
                // Ya la estamos enseñando (eventos repetidos de la misma app al abrirse)
                if (lastShownPkg == pkg && now - lastShownAt < 3000) return@post
                lastShownPkg = pkg; lastShownAt = now
            }
            try {
                startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK))
            } catch (_: Exception) {}
            // Si nuestra pantalla no llega a verse, otro intento (máximo 3)
            if (attempt < 2) handler.postDelayed({
                if (current == pkg && ownShownAt < now && !com.pausa.app.ui.OverlayState.visible) show(pkg, intent, attempt + 1)
            }, 900L)
        }
    }

    // ---------- Mascota: isla flotante ----------

    private var island: View? = null

    /** Si el ánimo de la mascota cambió, lo enseña en una isla flotante encima de la app actual. */
    private fun checkPet() {
        val st = Store.get(this)
        val state = Pet.current(this, 20_000L)
        com.pausa.app.work.PetNotification.update(this, state)
        com.pausa.app.widget.PausaWidget.refresh(this)
        syncIslandPet(state)
        val test = st.consumeIslandTest()
        val last = st.petMood
        val changed = last != -1 && last != state.mood.ordinal
        if (last != state.mood.ordinal) st.petMood = state.mood.ordinal
        if (!test && !(changed && st.petIsland)) return
        val screenOn = getSystemService(PowerManager::class.java)?.isInteractive ?: true
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked ?: false
        if (!screenOn || locked) {
            if (test) st.requestIslandTest() // lo intentamos de nuevo al desbloquear
            return
        }
        // Con dinamic island conectada, Loomy sale en esa isla (con su salud) en vez de en la nuestra
        if (com.pausa.app.logic.Island.connected(this) && com.pausa.app.logic.Island.sendPet(this, state, silent = false)) return
        val (title, sub) = Pet.islandText(this, state)
        val look = Pet.look(this)
        handler.post { showIsland(state.mood, look, title, sub) }
    }

    private var islandPetKey: String? = null

    /** La tarjeta de estudio de la isla enseña a Loomy: le mandamos su imagen cuando cambia (sin mostrar nada). */
    private fun syncIslandPet(state: com.pausa.app.logic.PetState) {
        val key = "${state.mood}|${Pet.look(this)}"
        if (key == islandPetKey) return
        if (com.pausa.app.logic.Island.sendPet(this, state, silent = true)) islandPetKey = key
    }

    private fun dp(v: Float) = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, v, resources.displayMetrics)

    private fun showIsland(mood: com.pausa.app.logic.Mood, look: com.pausa.app.logic.PetLook, title: String, sub: String) {
        removeIsland()
        val wm = getSystemService(WindowManager::class.java) ?: return
        val petPx = dp(52f).toInt()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8f).toInt(), dp(6f).toInt(), dp(22f).toInt(), dp(6f).toInt())
            background = GradientDrawable().apply { setColor(0xF5000000.toInt()); cornerRadius = dp(40f) }
            elevation = dp(8f)
        }
        root.addView(ImageView(this).apply {
            setImageBitmap(PetPainter.bitmap(petPx, mood, look))
        }, LinearLayout.LayoutParams(petPx, petPx))
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = title; setTextColor(0xFFECEDEF.toInt()); textSize = 15f
            typeface = android.graphics.Typeface.DEFAULT_BOLD; maxLines = 1
        })
        col.addView(TextView(this).apply {
            text = sub; setTextColor(0xFF9BA1AA.toInt()); textSize = 13f; maxLines = 2
        })
        root.addView(col, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
            marginStart = dp(10f).toInt()
        })
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT, WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            y = dp(34f).toInt()
        }
        root.setOnClickListener { hideIsland(root) }
        try { wm.addView(root, lp) } catch (_: Exception) { return }
        island = root
        root.alpha = 0f; root.scaleX = 0.4f; root.scaleY = 0.6f
        root.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(420).setInterpolator(OvershootInterpolator(1.2f)).start()
        handler.postDelayed({ hideIsland(root) }, 5_000L)
    }

    private fun hideIsland(v: View) {
        if (island !== v) return
        v.animate().alpha(0f).scaleX(0.5f).scaleY(0.6f).setDuration(220).withEndAction { removeIsland() }.start()
    }

    private fun removeIsland() {
        val v = island ?: return
        island = null
        try { getSystemService(WindowManager::class.java)?.removeView(v) } catch (_: Exception) {}
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        current?.let { Blocker.left(this, it) }
        handler.removeCallbacksAndMessages(null)
        try { unregisterReceiver(screen) } catch (_: Exception) {}
        removeIsland()
        exec.shutdown()
        super.onDestroy()
    }

    companion object {
        fun isEnabled(ctx: Context): Boolean {
            val s = Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES) ?: return false
            return s.split(':').any { it.startsWith(ctx.packageName + "/") }
        }
    }
}
