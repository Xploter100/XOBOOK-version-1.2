package com.xobook.app.ui

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import kotlin.random.Random

/** Capa de grano/ruido que imita la textura de un Kindle. No intercepta toques. */
class EInkGrainView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    private var grainBitmap: Bitmap? = null
    private val grainPaint = Paint().apply { alpha = 26 }
    private val tintPaint = Paint().apply { color = Color.argb(10, 224, 222, 214) }
    private val edgePaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var grainActive = false

    init {
        visibility = GONE
        isClickable = false
        isFocusable = false
    }

    fun configure(grainEnabled: Boolean) {
        grainActive = grainEnabled
        visibility = if (grainEnabled) VISIBLE else GONE

        if (grainEnabled && grainBitmap == null) {
            val size = 128
            val pixels = IntArray(size * size) {
                val v = 100 + Random.nextInt(130)
                Color.argb(255, v, v, v)
            }
            val bmp = Bitmap.createBitmap(pixels, size, size, Bitmap.Config.ARGB_8888)
            grainBitmap = bmp
            grainPaint.shader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT)
        }
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (!grainActive || grainBitmap == null) return
        val w = width.toFloat()
        val h = height.toFloat()

        canvas.drawRect(0f, 0f, w, h, tintPaint)
        canvas.drawRect(0f, 0f, w, h, grainPaint)

        val edge = 22f * resources.displayMetrics.density
        edgePaint.shader = LinearGradient(
            0f, 0f, edge, 0f, Color.argb(28, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(0f, 0f, edge, h, edgePaint)
        edgePaint.shader = LinearGradient(
            w, 0f, w - edge, 0f, Color.argb(28, 0, 0, 0), Color.TRANSPARENT, Shader.TileMode.CLAMP
        )
        canvas.drawRect(w - edge, 0f, w, h, edgePaint)
    }
}
