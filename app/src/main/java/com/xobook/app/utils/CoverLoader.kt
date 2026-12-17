package com.xobook.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/** Genera la portada de cada libro a partir de su primera página y la guarda en caché. */
object CoverLoader {
    private const val COVER_WIDTH = 360

    private val memory = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 10).toInt().coerceAtMost(24 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun load(context: Context, item: BookItem): Bitmap? = withContext(Dispatchers.IO) {
        val key = item.name + "_" + item.size
        memory.get(key)?.let { return@withContext it }

        val dir = File(context.cacheDir, "covers").apply { mkdirs() }
        val cached = File(dir, Hashing.shortKey(key) + ".jpg")
        if (cached.exists()) {
            BitmapFactory.decodeFile(cached.path)?.let {
                memory.put(key, it)
                return@withContext it
            }
        }

        try {
            val pfd = context.contentResolver.openFileDescriptor(item.uri, "r")
                ?: return@withContext null
            try {
                val renderer = PdfRenderer(pfd)
                try {
                    if (renderer.pageCount == 0) return@withContext null
                    val page = renderer.openPage(0)
                    try {
                        val scale = COVER_WIDTH / page.width.toFloat()
                        val h = (page.height * scale).toInt().coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(COVER_WIDTH, h, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        FileOutputStream(cached).use { bmp.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                        memory.put(key, bmp)
                        bmp
                    } finally {
                        page.close()
                    }
                } finally {
                    renderer.close()
                }
            } finally {
                pfd.close()
            }
        } catch (e: Throwable) {
            null
        }
    }
}
