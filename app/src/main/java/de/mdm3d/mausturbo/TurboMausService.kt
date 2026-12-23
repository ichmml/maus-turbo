package de.mdm3d.mausturbo

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityService.GestureResultCallback
import android.accessibilityservice.GestureDescription
import android.accessibilityservice.GestureDescription.StrokeDescription
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.Path
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Fängt die Maus ab (ab Android 14 per setMotionEventSources), bewegt einen eigenen
 * Zeiger mit Faktor "speed" und spielt Klicks, Ziehen und Mausrad als Touch-Gesten ab.
 */
class TurboMausService : AccessibilityService(),
    SharedPreferences.OnSharedPreferenceChangeListener {

    companion object {
        /** Maus, Touchpad und Trackball abfangen */
        val SOURCES = InputDevice.SOURCE_MOUSE or InputDevice.SOURCE_TOUCHPAD or
            InputDevice.SOURCE_TRACKBALL

        /** Bei diesen Systemfenstern macht der Turbo Pause, dort läuft die normale Maus */
        val PAUSE_PKGS = setOf(
            "com.android.systemui",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.samsung.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller"
        )
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var wm: WindowManager
    private var cursor: CursorView? = null

    private var active = false
    private var speed = Prefs.SPEED_DEFAULT

    private var screenW = 1f
    private var screenH = 1f
    private var x = 0f
    private var y = 0f
    private var lastAbsX = Float.NaN
    private var lastAbsY = Float.NaN

    // Linke Taste / Ziehen
    private var pressed = false
    private var downX = 0f
    private var downY = 0f
    private var downTime = 0L
    private var stroke: StrokeDescription? = null
    private var inFlight = false
    private var wantRelease = false
    private var sentX = 0f
    private var sentY = 0f

    // Mausrad
    private var scrollV = 0f
    private var scrollH = 0f

    private var edgeGuard = true
    private var floatBtn: FloatButton? = null

    /** Randschutz: oben und unten ein paar Pixel Abstand, damit keine Leisten aufklappen */
    /** Wie weit man schon gegen den Rand gedrückt hat; reicht es, darf man durch */
    private var pushTop = 0f
    private var pushBottom = 0f
    private val edgePx get() =
        if (edgeGuard) 8f * resources.displayMetrics.density else 0f

    /** Systemfenster vorne: Turbo pausiert */
    private var paused = false
    private val poll = object : Runnable {
        override fun run() {
            checkForeground()
            handler.postDelayed(this, 1000)
        }
    }
    private fun minY() = edgePx
    private fun maxY() = screenH - 1f - edgePx

    private val slopPx get() = 12f * resources.displayMetrics.density

    private val hideCursor = Runnable { cursor?.visibility = View.INVISIBLE }
    private val longPressStart = Runnable {
        if (pressed && stroke == null) startStroke(downX, downY)
    }
    private val flushScroll = Runnable { doScroll() }

    // ---------------------------------------------------------------- Lebenszyklus

    override fun onServiceConnected() {
        super.onServiceConnected()
        wm = getSystemService(WindowManager::class.java)
        updateBounds()
        x = screenW / 2f
        y = screenH / 2f
        Diag.reset(this)
        Prefs.get(this).registerOnSharedPreferenceChangeListener(this)
        try {
            addOverlay()
        } catch (t: Throwable) {
            Diag.error(this, "Overlay: " + t)
        }
        try {
            applyPrefs()
        } catch (t: Throwable) {
            Diag.error(this, "Quellen: " + t)
        }
        handler.post(poll)
        // Zur Kontrolle den Pfeil kurz in der Mitte zeigen
        if (active) showCursor()
    }

    override fun onDestroy() {
        Prefs.get(this).unregisterOnSharedPreferenceChangeListener(this)
        handler.removeCallbacks(poll)
        runCatching { setSources(0) }
        cursor?.let { runCatching { wm.removeView(it) } }
        cursor = null
        floatBtn?.hide()
        floatBtn = null
        super.onDestroy()
    }

    override fun onSharedPreferenceChanged(sp: SharedPreferences?, key: String?) {
        applyPrefs()
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        updateBounds()
        x = x.coerceIn(0f, screenW - 1f)
        y = y.coerceIn(0f, screenH - 1f)
        floatBtn?.clampToScreen()
        cursor?.moveTo(x, y)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        checkForeground()
    }

    /** Schaut, ob gerade ein Systemfenster (Installer, Benachrichtigungen, Rechte-Dialog) vorne ist */
    private fun checkForeground() {
        val ws = runCatching { windows }.getOrNull() ?: return
        val screenArea = screenW * screenH
        var pause = false
        var front = ""
        val seen = StringBuilder()
        for (w in ws) {
            val pkg = runCatching { w.root?.packageName?.toString() }.getOrNull() ?: continue
            if (seen.length < 300) seen.append(pkg.substringAfterLast('.')).append(' ')
            if (pkg == packageName) continue
            val r = android.graphics.Rect()
            w.getBoundsInScreen(r)
            val big = r.width().toFloat() * r.height() > screenArea * 0.3f
            if (w.isActive || w.isFocused) front = pkg
            if (pkg in PAUSE_PKGS && (w.isActive || w.isFocused || big)) pause = true
        }
        Diag.front(this, front, pause)
        Diag.windows(this, ws.size, seen.toString())
        if (pause != paused) {
            paused = pause
            updateSources()
        }
    }

    private fun updateSources() {
        val intercept = active && !paused
        setSources(if (intercept) SOURCES else 0)
        if (!intercept) {
            releaseEverything()
            handler.removeCallbacks(hideCursor)
            cursor?.visibility = View.INVISIBLE
        }
    }
    override fun onInterrupt() {}

    private fun applyPrefs() {
        speed = Prefs.speed(this).coerceIn(Prefs.SPEED_MIN, Prefs.SPEED_MAX)
        cursor?.setSize(Prefs.size(this))
        edgeGuard = Prefs.edgeGuard(this)
        if (Prefs.floatButton(this)) {
            if (floatBtn == null) {
                floatBtn = FloatButton(this, wm).also { it.show() }
                // Zeiger wieder ganz nach oben legen, damit er über dem Knopf liegt
                cursor?.let { c ->
                    runCatching {
                        val lp = c.layoutParams
                        wm.removeView(c)
                        wm.addView(c, lp)
                    }
                }
            }
        } else {
            floatBtn?.hide()
            floatBtn = null
        }
        floatBtn?.setOn(Prefs.enabled(this))
        val on = Prefs.enabled(this)
        if (on != active) {
            active = on
            updateSources()
        }
    }

    private fun setSources(mask: Int) {
        val info = serviceInfo
        if (info == null) {
            Diag.error(this, "serviceInfo ist null")
            return
        }
        info.motionEventSources = mask
        serviceInfo = info
        Diag.sources(this, mask, serviceInfo?.motionEventSources ?: -1)
    }

    private fun updateBounds() {
        val b = wm.currentWindowMetrics.bounds
        screenW = b.width().toFloat()
        screenH = b.height().toFloat()
    }

    private fun addOverlay() {
        val v = CursorView(this)
        v.setSize(Prefs.size(this))
        v.moveTo(x, y)
        v.visibility = View.INVISIBLE
        val lp = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_TOUCHABLE or
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            fitInsetsTypes = 0
        }
        wm.addView(v, lp)
        cursor = v
    }

    // ---------------------------------------------------------------- Mausereignisse

    override fun onMotionEvent(event: MotionEvent) {
        Diag.event(this, event)
        if (!active) return
        when (event.actionMasked) {
            MotionEvent.ACTION_HOVER_ENTER,
            MotionEvent.ACTION_HOVER_MOVE,
            MotionEvent.ACTION_MOVE -> handleMove(event)

            MotionEvent.ACTION_DOWN -> {
                handleMove(event)
                if (event.buttonState and MotionEvent.BUTTON_PRIMARY != 0) primaryDown()
            }
            MotionEvent.ACTION_UP -> {
                handleMove(event)
                if (pressed) primaryUp()
            }
            MotionEvent.ACTION_BUTTON_PRESS -> when (event.actionButton) {
                MotionEvent.BUTTON_PRIMARY -> primaryDown()
            }
            MotionEvent.ACTION_BUTTON_RELEASE -> when (event.actionButton) {
                MotionEvent.BUTTON_PRIMARY -> if (pressed) primaryUp()
                MotionEvent.BUTTON_SECONDARY -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
                MotionEvent.BUTTON_TERTIARY -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_HOME)
                MotionEvent.BUTTON_BACK -> performGlobalAction(AccessibilityService.GLOBAL_ACTION_BACK)
            }
            MotionEvent.ACTION_SCROLL -> {
                scrollV += event.getAxisValue(MotionEvent.AXIS_VSCROLL)
                scrollH += event.getAxisValue(MotionEvent.AXIS_HSCROLL)
                handler.removeCallbacks(flushScroll)
                handler.postDelayed(flushScroll, 60)
                showCursor()
            }
        }
    }

    private fun handleMove(e: MotionEvent) {
        var dx = 0f
        var dy = 0f
        for (h in 0 until e.historySize) {
            dx += e.getHistoricalAxisValue(MotionEvent.AXIS_RELATIVE_X, 0, h)
            dy += e.getHistoricalAxisValue(MotionEvent.AXIS_RELATIVE_Y, 0, h)
        }
        dx += e.getAxisValue(MotionEvent.AXIS_RELATIVE_X)
        dy += e.getAxisValue(MotionEvent.AXIS_RELATIVE_Y)

        val ax = e.rawX
        val ay = e.rawY
        // Ersatzweg, falls ein Gerät keine Relativwerte liefert
        if (dx == 0f && dy == 0f && !lastAbsX.isNaN()) {
            dx = ax - lastAbsX
            dy = ay - lastAbsY
        }
        lastAbsX = ax
        lastAbsY = ay
        if (dx == 0f && dy == 0f) return

        x = (x + dx * speed).coerceIn(0f, screenW - 1f)
        y = moveY(y, dy * speed)
        cursor?.moveTo(x, y)
        showCursor()
        onDragMove()
    }

    /** Senkrechte Bewegung mit Randschutz: kurz gegen den Rand drücken lässt einen durch */
    private fun moveY(cur: Float, d: Float): Float {
        val lo = minY()
        val hi = maxY()
        val want = cur + d
        val release = screenH * (if (edgeGuard) 0.15f else 0.03f)
        if (want < lo) {
            val before = pushTop
            pushTop += lo - want
            pushBottom = 0f
            if (before <= release && pushTop > release) revealBars()
            return if (pushTop > release) want.coerceAtLeast(0f) else lo
        }
        if (want > hi) {
            val before = pushBottom
            pushBottom += want - hi
            pushTop = 0f
            if (before <= release && pushBottom > release) revealBars()
            return if (pushBottom > release) want.coerceAtMost(screenH - 1f) else hi
        }
        // Weg vom Rand: Zähler zurücksetzen
        if (want in lo..hi) {
            pushTop = 0f
            pushBottom = 0f
        }
        return want.coerceIn(0f, screenH - 1f)
    }

    /** Vollbild heißt: oben liegt kein schmales Systemfenster, also keine Statusleiste */
    private fun isFullscreen(): Boolean {
        val ws = runCatching { windows }.getOrNull() ?: return false
        if (ws.isEmpty()) return false
        val r = android.graphics.Rect()
        return ws.none { w ->
            w.getBoundsInScreen(r)
            w.type == android.view.accessibility.AccessibilityWindowInfo.TYPE_SYSTEM &&
                r.top <= 0 && r.height() in 1..(screenH * 0.15f).toInt() &&
                r.width() > screenW * 0.5f
        }
    }

    private var lastReveal = 0L

    /**
     * Im Vollbild reagiert Android nur auf die echte Maus oder ein Wischen vom Rand. Der
     * gezeichnete Zeiger zählt nicht, deshalb wischt die App hier selbst. Ein Wischen von
     * oben blendet Status- und Navigationsleiste zusammen ein.
     */
    private fun revealBars() {
        val t = SystemClock.uptimeMillis()
        if (pressed || stroke != null || inFlight || t - lastReveal < 1500) return
        if (!isFullscreen()) {
            Diag.reveal("nicht nötig, Leisten sind sichtbar")
            return
        }
        lastReveal = t
        val p = Path().apply {
            moveTo(screenW / 2f, 1f)
            lineTo(screenW / 2f, screenH * 0.2f)
        }
        val ok = dispatchGesture(
            GestureDescription.Builder().addStroke(StrokeDescription(p, 0, 150)).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) = Diag.reveal("Wischen ausgeführt")
                override fun onCancelled(g: GestureDescription?) = Diag.reveal("Wischen abgebrochen")
            },
            handler
        )
        if (!ok) Diag.reveal("Wischen abgelehnt")
    }

    private fun showCursor() {
        cursor?.visibility = View.VISIBLE
        handler.removeCallbacks(hideCursor)
        handler.postDelayed(hideCursor, 6000)
    }

    // ---------------------------------------------------------------- Klicken & Ziehen

    private fun primaryDown() {
        if (pressed) return
        pressed = true
        downX = x
        downY = y
        downTime = SystemClock.uptimeMillis()
        cursor?.isDown = true
        handler.removeCallbacks(longPressStart)
        handler.postDelayed(longPressStart, 350)
    }

    private fun primaryUp() {
        pressed = false
        cursor?.isDown = false
        handler.removeCallbacks(longPressStart)
        if (stroke != null) {
            wantRelease = true
            pump()
        } else if (floatBtn?.contains(downX, downY) == true) {
            floatBtn?.toggle()
        } else {
            tap(downX, downY)
        }
    }

    private fun onDragMove() {
        if (!pressed) return
        if (stroke == null) {
            if (hypot(x - downX, y - downY) > slopPx) startStroke(downX, downY)
        } else {
            pump()
        }
    }

    private fun startStroke(px: Float, py: Float) {
        handler.removeCallbacks(longPressStart)
        val p = Path().apply { moveTo(px, py) }
        val s = StrokeDescription(p, 0, 20, true)
        stroke = s
        sentX = px
        sentY = py
        send(s)
    }

    /** Schickt das nächste Stück der laufenden Ziehbewegung, sobald das vorige fertig ist. */
    private fun pump() {
        val current = stroke ?: return
        if (inFlight) return
        val end = wantRelease
        if (!end && abs(x - sentX) < 1f && abs(y - sentY) < 1f) return
        val p = Path().apply {
            moveTo(sentX, sentY)
            lineTo(x, y)
        }
        val next = current.continueStroke(p, 0, 16, !end)
        sentX = x
        sentY = y
        if (end) {
            stroke = null
            wantRelease = false
        } else {
            stroke = next
        }
        send(next)
    }

    private fun send(s: StrokeDescription) {
        inFlight = true
        val ok = dispatchGesture(
            GestureDescription.Builder().addStroke(s).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) {
                    inFlight = false
                    pump()
                }
                override fun onCancelled(g: GestureDescription?) {
                    inFlight = false
                    stroke = null
                    wantRelease = false
                }
            },
            handler
        )
        if (!ok) {
            inFlight = false
            stroke = null
            wantRelease = false
        }
    }

    private fun tap(px: Float, py: Float) {
        // Ganz oben auf der Statusleiste: wie ein Mausklick dort, Benachrichtigungen bzw. Schnelleinstellungen öffnen
        val barPx = 28f * resources.displayMetrics.density
        if (py < barPx) {
            val quick = px > screenW * 0.7f
            val ok = performGlobalAction(
                if (quick) AccessibilityService.GLOBAL_ACTION_QUICK_SETTINGS
                else AccessibilityService.GLOBAL_ACTION_NOTIFICATIONS
            )
            Diag.click(this, px, py, if (ok) "Leiste geöffnet" else "Leiste öffnen abgelehnt")
            return
        }
        val p = Path().apply { moveTo(px, py) }
        val ok = dispatchGesture(
            GestureDescription.Builder().addStroke(StrokeDescription(p, 0, 60)).build(),
            object : GestureResultCallback() {
                override fun onCompleted(g: GestureDescription?) {
                    Diag.click(this@TurboMausService, px, py, "ausgeführt")
                }
                override fun onCancelled(g: GestureDescription?) {
                    Diag.click(this@TurboMausService, px, py, "vom System abgebrochen")
                }
            },
            handler
        )
        if (!ok) Diag.click(this, px, py, "vom System abgelehnt")
    }

    private fun releaseEverything() {
        handler.removeCallbacks(longPressStart)
        if (stroke != null) {
            wantRelease = true
            pump()
        }
        pressed = false
        cursor?.isDown = false
    }

    // ---------------------------------------------------------------- Mausrad

    private fun doScroll() {
        val v = scrollV
        val h = scrollH
        scrollV = 0f
        scrollH = 0f
        if (stroke != null || (v == 0f && h == 0f)) return
        val step = 0.12f
        // Rad nach oben (v > 0) = Finger nach unten wischen
        val dy = (v * screenH * step).coerceIn(-screenH * 0.6f, screenH * 0.6f)
        val dx = (-h * screenW * step).coerceIn(-screenW * 0.6f, screenW * 0.6f)
        val sx = x.coerceIn(screenW * 0.05f, screenW * 0.95f)
        val sy = if (edgeGuard) y.coerceIn(screenH * 0.2f, screenH * 0.8f)
            else y.coerceIn(screenH * 0.05f, screenH * 0.95f)
        val ex = (sx + dx).coerceIn(1f, screenW - 2f)
        val ey = if (edgeGuard) (sy + dy).coerceIn(screenH * 0.12f, screenH * 0.88f)
            else (sy + dy).coerceIn(1f, screenH - 2f)
        val p = Path().apply {
            moveTo(sx, sy)
            lineTo(ex, ey)
        }
        dispatchGesture(
            GestureDescription.Builder().addStroke(StrokeDescription(p, 0, 220)).build(),
            null, null
        )
    }
}
