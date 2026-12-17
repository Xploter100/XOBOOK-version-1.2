package com.xobook.app.ui

import android.view.View
import androidx.viewpager2.widget.ViewPager2

/**
 * Efecto de pasar página: la hoja se levanta desde el lomo (izquierda) y gira
 * hacia la izquierda, dejando ver la siguiente hoja que ya estaba debajo.
 */
class BookFlipTransformer(private val density: Float) : ViewPager2.PageTransformer {

    override fun transformPage(page: View, position: Float) {
        page.cameraDistance = 14000f * density
        val w = page.width.toFloat()
        val h = page.height.toFloat()

        when {
            position <= -1f || position >= 1f -> {
                page.alpha = 0f
                page.rotationY = 0f
                page.translationX = 0f
                page.translationZ = 0f
                page.scaleX = 1f
                page.scaleY = 1f
            }
            position <= 0f -> {
                // Hoja que se levanta (sale al pasar, o regresa al volver)
                page.pivotX = 0f
                page.pivotY = h / 2f
                page.translationX = -position * w
                page.rotationY = 95f * position
                page.alpha = (1f - position * position).coerceIn(0f, 1f)
                page.translationZ = 2f
                page.scaleX = 1f
                page.scaleY = 1f
            }
            else -> {
                // Hoja de abajo: se queda quieta y crece un poco al quedar al descubierto
                page.pivotX = w / 2f
                page.pivotY = h / 2f
                page.translationX = -position * w
                page.rotationY = 0f
                page.alpha = 1f
                page.translationZ = 0f
                val s = 0.94f + 0.06f * (1f - position)
                page.scaleX = s
                page.scaleY = s
            }
        }
    }
}
