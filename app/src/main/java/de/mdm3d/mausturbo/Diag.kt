package de.mdm3d.mausturbo

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.view.InputDevice
import android.view.MotionEvent
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Kleine Diagnose, damit man auf dem Tablet sieht, was im Dienst passiert. */
object Diag {
    private const val FILE = "maus_turbo_diag"
    private var count = 0L
    private var lastWrite = 0L

    private fun sp(ctx: Context) = ctx.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    private fun now() = SimpleDateFormat("HH:mm:ss", Locale.GERMANY).format(Date())

    fun reset(ctx: Context) {
        count = 0
        sp(ctx).edit().clear()
            .putString("connected", now())
            .apply()
    }

    fun error(ctx: Context, msg: String) {
        sp(ctx).edit().putString("error", now() + " " + msg).apply()
    }

    fun bars(ctx: Context, hidden: Boolean) {
        sp(ctx).edit().putString("bars", (if (hidden) "ausgeblendet (Randschutz aktiv)" else "sichtbar") + " seit " + now()).apply()
    }

    fun front(ctx: Context, pkg: String, paused: Boolean) {
        sp(ctx).edit().putString("front", (if (pkg.isEmpty()) "-" else pkg) + if (paused) " (Turbo pausiert)" else "").apply()
    }

    private var lastWin = ""
    fun windows(ctx: Context, n: Int, names: String) {
        val t = "$n: $names"
        if (t == lastWin) return
        lastWin = t
        sp(ctx).edit().putString("windows", t).apply()
    }

    fun click(ctx: Context, x: Float, y: Float, result: String) {
        sp(ctx).edit().putString("click", "%s bei %.0f/%.0f: %s".format(now(), x, y, result)).apply()
    }

    fun sources(ctx: Context, wanted: Int, readBack: Int) {
        sp(ctx).edit()
            .putString("sources", "gewünscht 0x%X, bestätigt 0x%X um %s".format(wanted, readBack, now()))
            .apply()
    }

    fun event(ctx: Context, e: MotionEvent) {
        count++
        val t = SystemClock.uptimeMillis()
        if (t - lastWrite < 300) return
        lastWrite = t
        val dev = InputDevice.getDevice(e.deviceId)
        val name = dev?.name ?: "unbekannt"
        sp(ctx).edit()
            .putLong("count", count)
            .putString(
                "last",
                "%s, %s, Quelle 0x%X, relX %.1f, Gerät \"%s\"".format(
                    now(), MotionEvent.actionToString(e.actionMasked), e.source,
                    e.getAxisValue(MotionEvent.AXIS_RELATIVE_X), name
                )
            )
            .apply()
    }

    fun text(ctx: Context): String {
        val s = sp(ctx)
        val sb = StringBuilder()
        sb.append("Android ").append(Build.VERSION.RELEASE).append(" (API ").append(Build.VERSION.SDK_INT)
            .append("), ").append(Build.MODEL).append('\n')
        sb.append("Dienst gestartet: ").append(s.getString("connected", "noch nie")).append('\n')
        sb.append("Quellen: ").append(s.getString("sources", "-")).append('\n')
        sb.append("App vorne: ").append(s.getString("front", "-")).append('\n')
        sb.append("Fenster: ").append(s.getString("windows", "-")).append('\n')
        sb.append("Letzter Klick: ").append(s.getString("click", "-")).append('\n')
        sb.append("Mausereignisse empfangen: ").append(s.getLong("count", 0)).append('\n')
        sb.append("Letztes: ").append(s.getString("last", "-")).append('\n')
        s.getString("error", null)?.let { sb.append("Fehler: ").append(it).append('\n') }
        sb.append("Eingabegeräte:\n")
        for (id in InputDevice.getDeviceIds()) {
            val d = InputDevice.getDevice(id) ?: continue
            if (d.isVirtual) continue
            sb.append("  • ").append(d.name).append(" (0x%X)".format(d.sources)).append('\n')
        }
        return sb.toString()
    }
}
