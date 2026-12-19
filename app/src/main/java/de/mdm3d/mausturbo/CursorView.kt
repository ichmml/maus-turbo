package de.mdm3d.mausturbo

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Vollflächige, nicht berührbare Ebene, die nur den eigenen Mauszeiger malt. */
class CursorView(context: Context) : View(context) {

    var cursorX = 0f
        private set
    var cursorY = 0f
        private set
    var pressed = false
        set(v) { field = v; invalidate() }

    private var scale = 1.5f
    private val arrow = Path()
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFFFFFFF.toInt()
    }
    private val pressedFill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = 0xFFE8501A.toInt()
    }
    private val outline = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        color = 0xFF111111.toInt()
        strokeJoin = Paint.Join.ROUND
    }
    private val loc = IntArray(2)

    init {
        setSize(scale)
    }

    fun setSize(factor: Float) {
        scale = factor
        val d = resources.displayMetrics.density * scale
        // Klassischer Pfeil, Spitze bei (0,0)
        arrow.reset()
        arrow.moveTo(0f, 0f)
        arrow.lineTo(0f, 17f * d)
        arrow.lineTo(4.2f * d, 13.2f * d)
        arrow.lineTo(7.2f * d, 20f * d)
        arrow.lineTo(10f * d, 18.8f * d)
        arrow.lineTo(7.1f * d, 12.2f * d)
        arrow.lineTo(12.5f * d, 12.2f * d)
        arrow.close()
        outline.strokeWidth = 1.4f * d
        invalidate()
    }

    fun moveTo(x: Float, y: Float) {
        cursorX = x
        cursorY = y
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        getLocationOnScreen(loc)
        canvas.save()
        canvas.translate(cursorX - loc[0], cursorY - loc[1])
        canvas.drawPath(arrow, if (pressed) pressedFill else fill)
        canvas.drawPath(arrow, outline)
        canvas.restore()
    }
}
