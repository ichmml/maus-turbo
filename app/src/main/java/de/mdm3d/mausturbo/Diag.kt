package de.mdm3d.mausturbo

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kleine Diagnose. Liegt nur im Arbeitsspeicher und wird nirgends gespeichert. */
object Diag {
    private val mem = java.util.concurrent.ConcurrentHashMap<String, String>()
    private var count = 0L
    private var lastWrite = 0L

    private fun now() = SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date())

    fun reset(ctx: Context) {
        count = 0
        lastWin = ""
        mem.clear()
        mem["connected"] = now()
        // Altbestand früherer Versionen löschen
        ctx.deleteSharedPreferences("maus_turbo_diag")
    }

    fun error(ctx: Context, msg: String) {
        mem["error"] = now() + " " + msg
    }

    fun front(ctx: Context, pkg: String, paused: Boolean) {
        mem["front"] = (if (pkg.isEmpty()) "-" else pkg) + if (paused) " (Turbo pausiert)" else ""
    }

    private var lastWin = ""
    fun windows(ctx: Context, n: Int, names: String) {
        val t = "$n: $names"
        if (t == lastWin) return
        lastWin = t
        mem["windows"] = t
    }

    fun reveal(result: String) {
        mem["reveal"] = now() + " " + result
    }

    fun click(ctx: Context, x: Float, y: Float, result: String) {
        mem["click"] = "%s bei %.0f/%.0f: %s".format(now(), x, y, result)
    }

    fun sources(ctx: Context, wanted: Int, readBack: Int) {
        mem["sources"] = "gewünscht 0x%X, bestätigt 0x%X um %s".format(wanted, readBack, now())
    }

    fun event(ctx: Context, e: MotionEvent) {
        count++
        val t = SystemClock.uptimeMillis()
        if (t - lastWrite < 300) return
        lastWrite = t
        val dev = InputDevice.getDevice(e.deviceId)
        val name = dev?.name ?: "unbekannt"
        mem["last"] = "%s, %s, Quelle 0x%X, relX %.1f, Gerät \"%s\"".format(
            now(), MotionEvent.actionToString(e.actionMasked), e.source,
            e.getAxisValue(MotionEvent.AXIS_RELATIVE_X), name
        )
    }

    fun text(ctx: Context): String {
        val sb = StringBuilder()
        sb.append("Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT)
            .append("), ").append(Build.MODEL).append('\n')
        sb.append("Dienst gestartet: ").append((mem["connected"] ?: "noch nie")).append('\n')
        sb.append("Quellen: ").append((mem["sources"] ?: "-")).append('\n')
        sb.append("App vorne: ").append((mem["front"] ?: "-")).append('\n')
        sb.append("Fenster: ").append((mem["windows"] ?: "-")).append('\n')
        sb.append("Leisten im Vollbild: ").append((mem["reveal"] ?: "-")).append('\n')
        sb.append("Letzter Klick: ").append((mem["click"] ?: "-")).append('\n')
        sb.append("Mausereignisse empfangen: ").append(count).append('\n')
        sb.append("Letztes: ").append((mem["last"] ?: "-")).append('\n')
        mem["error"]?.let { sb.append("Fehler: ").append(it).append('\n') }
        sb.append("Eingabegeräte:\n")
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (d.isVirtual) continue
            sb.append("  • ").append(d.name).append(" (0x%X)".format(d.sources)).append('\n')
        }
        return sb.toString()
    }
}
