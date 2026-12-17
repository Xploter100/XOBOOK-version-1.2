package com.xobook.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import kotlin.math.sin

/**
 * Círculos suaves en los costados: se mueven un poco de derecha a izquierda
 * y luego de arriba a abajo, sin tapar el texto.
 */
class AntiMotionSicknessView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private val d = resources.displayMetrics.density
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.argb(120, 95, 95, 95)
        style = Paint.Style.FILL
    }

    private var phase = 0f
    private var active = false

    init {
        visibility = GONE
        isClickable = false
        isFocusable = false
    }

    fun setEnabledMode(enabled: Boolean) {
        active = enabled
        visibility = if (enabled) VISIBLE else GONE
        if (enabled) invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!active) return

        val radius = 6f * d
        val margin = 12f * d
        val amp = 8f * d
        val cycle = phase % 200f

        val dx = if (cycle < 100f) sin(cycle * 0.0628f) * amp else 0f
        val dy = if (cycle >= 100f) sin((cycle - 100f) * 0.0628f) * amp else 0f

        for (fy in listOf(0.22f, 0.40f, 0.60f, 0.78f)) {
            val y = height * fy
            canvas.drawCircle(margin + dx, y + dy, radius, paint)
            canvas.drawCircle(width - margin + dx, y + dy, radius, paint)
        }

        phase += 1.2f
        postInvalidateDelayed(32)
    }
}
