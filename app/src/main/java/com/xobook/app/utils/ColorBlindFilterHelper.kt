package com.xobook.app.utils

import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.view.View

enum class ColorBlindMode { NONE, PROTANOPIA, DEUTERANOPIA, TRITANOPIA, MONOCHROME }

object ColorBlindFilterHelper {

    private val identity = floatArrayOf(
        1f, 0f, 0f, 0f, 0f,
        0f, 1f, 0f, 0f, 0f,
        0f, 0f, 1f, 0f, 0f,
        0f, 0f, 0f, 1f, 0f
    )

    private fun target(mode: ColorBlindMode): FloatArray? = when (mode) {
        ColorBlindMode.PROTANOPIA -> floatArrayOf(
            0.567f, 0.433f, 0f, 0f, 0f,
            0.558f, 0.442f, 0f, 0f, 0f,
            0f, 0.242f, 0.758f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        ColorBlindMode.DEUTERANOPIA -> floatArrayOf(
            0.625f, 0.375f, 0f, 0f, 0f,
            0.700f, 0.300f, 0f, 0f, 0f,
            0f, 0.300f, 0.700f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        ColorBlindMode.TRITANOPIA -> floatArrayOf(
            0.950f, 0.050f, 0f, 0f, 0f,
            0f, 0.433f, 0.567f, 0f, 0f,
            0f, 0.475f, 0.525f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        ColorBlindMode.MONOCHROME -> floatArrayOf(
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0.299f, 0.587f, 0.114f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
        ColorBlindMode.NONE -> null
    }

    /** Aplica a toda la pantalla el filtro de daltonismo y/o el modo blanco y negro. */
    fun apply(view: View, mode: ColorBlindMode, intensityPercent: Int, blackAndWhite: Boolean) {
        val matrix = ColorMatrix()
        var active = false

        val tgt = target(mode)
        if (tgt != null && intensityPercent > 0) {
            val t = intensityPercent.coerceIn(1, 100) / 100f
            val blended = FloatArray(20) { i -> identity[i] * (1f - t) + tgt[i] * t }
            matrix.set(blended)
            active = true
        }
        if (blackAndWhite) {
            val gray = ColorMatrix()
            gray.setSaturation(0f)
            matrix.postConcat(gray)
            active = true
        }

        if (!active) {
            view.setLayerType(View.LAYER_TYPE_NONE, null)
            return
        }
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(matrix) }
        view.setLayerType(View.LAYER_TYPE_HARDWARE, paint)
    }
}
