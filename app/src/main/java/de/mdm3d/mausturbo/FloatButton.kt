package de.mdm3d.mausturbo

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import kotlin.math.abs

/**
 * Schwebender Knopf über allen Apps: antippen schaltet den Turbo an/aus,
 * ziehen verschiebt ihn. Die Position wird gespeichert.
 */
class FloatButton(private val ctx: Context, private val wm: WindowManager) {

    private val d = ctx.resources.displayMetrics.density
    private val sizePx = (64 * d).toInt()
    private var on = true
    private var shown = false

    private val view = object : View(ctx) {
        private val bg = Paint(Paint.ANTI_ALIAS_FLAG)
        private val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 3 * d
            color = 0xFFFFFFFF.toInt()
        }
        private val arrow = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }
        private val slash = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = 4 * d
            strokeCap = Paint.Cap.ROUND
            color = 0xFFFFFFFF.toInt()
        }
        private val p = Path()

        override fun onDraw(c: Canvas) {
            val w = width.toFloat()
            val r = w / 2f
            bg.color = if (on) 0xE6E8501A.toInt() else 0xCC555555.toInt()
            c.drawCircle(r, r, r - 2 * d, bg)
            c.drawCircle(r, r, r - 3 * d, ring)
            // kleiner Pfeil in der Mitte
            val s = w / 64f
            p.reset()
            p.moveTo(24 * s, 16 * s)
            p.lineTo(24 * s, 46 * s)
            p.lineTo(31 * s, 39 * s)
            p.lineTo(36 * s, 50 * s)
            p.lineTo(41 * s, 48 * s)
            p.lineTo(36 * s, 37 * s)
            p.lineTo(45 * s, 37 * s)
            p.close()
            c.drawPath(p, arrow)
            if (!on) c.drawLine(16 * s, 16 * s, 48 * s, 48 * s, slash)
        }
    }

    private val lp = WindowManager.LayoutParams(
        sizePx, sizePx,
        WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
        PixelFormat.TRANSLUCENT
    ).apply {
        gravity = Gravity.TOP or Gravity.START
        val b = wm.currentWindowMetrics.bounds
        x = Prefs.floatX(ctx).takeIf { it >= 0 } ?: (b.width() - sizePx - (16 * d).toInt())
        y = Prefs.floatY(ctx).takeIf { it >= 0 } ?: (b.height() / 2 - sizePx / 2)
    }

    init {
        setupTouch()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun setupTouch() {
        var startX = 0f
        var startY = 0f
        var winX = 0
        var winY = 0
        var moved = false
        view.setOnTouchListener { _, e ->
            when (e.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = e.rawX; startY = e.rawY
                    winX = lp.x; winY = lp.y
                    moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = e.rawX - startX
                    val dy = e.rawY - startY
                    if (moved || abs(dx) > 12 * d || abs(dy) > 12 * d) {
                        moved = true
                        lp.x = winX + dx.toInt()
                        lp.y = winY + dy.toInt()
                        clampToScreen()
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) Prefs.setFloatPos(ctx, lp.x, lp.y) else toggle()
                }
            }
            true
        }
    }

    fun show() {
        if (shown) return
        runCatching { wm.addView(view, lp) }.onSuccess { shown = true }
    }

    fun hide() {
        if (!shown) return
        runCatching { wm.removeView(view) }
        shown = false
    }

    fun setOn(v: Boolean) {
        on = v
        view.invalidate()
    }

    fun toggle() {
        Prefs.setEnabled(ctx, !Prefs.enabled(ctx))
    }

    fun contains(px: Float, py: Float): Boolean {
        if (!shown) return false
        val loc = IntArray(2)
        view.getLocationOnScreen(loc)
        return px >= loc[0] && px <= loc[0] + view.width && py >= loc[1] && py <= loc[1] + view.height
    }

    fun clampToScreen() {
        val b = wm.currentWindowMetrics.bounds
        lp.x = lp.x.coerceIn(0, (b.width() - sizePx).coerceAtLeast(0))
        lp.y = lp.y.coerceIn(0, (b.height() - sizePx).coerceAtLeast(0))
        if (shown) runCatching { wm.updateViewLayout(view, lp) }
    }
}
