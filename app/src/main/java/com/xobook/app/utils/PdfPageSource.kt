package com.xobook.app.utils

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Entrega las páginas del PDF bajo demanda, una por una:
 *  - render(): la página como imagen (PdfRenderer nativo de Android, muy ligero).
 *  - text(): el texto de una sola página (PDFBox), solo cuando se usa el modo texto.
 */
class PdfPageSource(context: Context, private val file: File) {

    private val appContext = context.applicationContext
    private val fd: ParcelFileDescriptor =
        ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer: PdfRenderer = try {
        PdfRenderer(fd)
    } catch (e: Exception) {
        fd.close()
        throw e
    }

    val pageCount: Int = renderer.pageCount

    private val renderMutex = Mutex()
    private val textMutex = Mutex()
    private var pdDoc: PDDocument? = null
    private val textCache = HashMap<Int, String>()

    private val bitmapCache = object : LruCache<String, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 1024 / 6).toInt().coerceAtMost(64 * 1024)
    ) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun render(index: Int, boxW: Int, boxH: Int): Bitmap? = withContext(Dispatchers.IO) {
        val key = "$index-$boxW-$boxH"
        bitmapCache.get(key)?.let { return@withContext it }
        renderMutex.withLock {
            bitmapCache.get(key)?.let { return@withLock it }
            val page = renderer.openPage(index)
            try {
                val scale = minOf(boxW / page.width.toFloat(), boxH / page.height.toFloat())
                val w = (page.width * scale).toInt().coerceAtLeast(1)
                val h = (page.height * scale).toInt().coerceAtLeast(1)
                val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
                bmp.eraseColor(Color.WHITE)
                page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                bitmapCache.put(key, bmp)
                bmp
            } finally {
                page.close()
            }
        }
    }

    suspend fun text(index: Int): String = withContext(Dispatchers.IO) {
        synchronized(textCache) { textCache[index] }?.let { return@withContext it }
        textMutex.withLock {
            try {
                PDFBoxResourceLoader.init(appContext)
                val doc = pdDoc ?: PDDocument.load(file).also { pdDoc = it }
                val stripper = PDFTextStripper()
                stripper.startPage = index + 1
                stripper.endPage = index + 1
                val clean = TextReflow.reflow(stripper.getText(doc))
                synchronized(textCache) { textCache[index] = clean }
                clean
            } catch (e: Throwable) {
                ""
            }
        }
    }

    fun close() {
        try { renderer.close() } catch (_: Exception) {}
        try { fd.close() } catch (_: Exception) {}
        try { pdDoc?.close() } catch (_: Exception) {}
        pdDoc = null
        bitmapCache.evictAll()
    }
}
