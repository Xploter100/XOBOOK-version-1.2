package com.xobook.app.utils

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Copia el PDF elegido (que vive detrás de un content:// de Android) a un archivo
 * normal de la caché. Así PdfRenderer y PDFBox pueden leerlo con acceso aleatorio,
 * sin cargar todo el libro en memoria.
 */
object BookCache {
    suspend fun prepare(context: Context, uri: Uri): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "books").apply { mkdirs() }
        val doc = DocumentFile.fromSingleUri(context, uri)
        val size = doc?.length() ?: 0L
        val stamp = doc?.lastModified() ?: 0L
        val name = "book_" + Hashing.shortKey(uri.toString()) + "_" + size + "_" + stamp + ".pdf"
        val target = File(dir, name)

        if (target.exists() && target.length() > 0 && (size == 0L || target.length() == size)) {
            return@withContext target
        }

        dir.listFiles()?.forEach { it.delete() }
        val tmp = File(dir, "$name.part")
        val input = context.contentResolver.openInputStream(uri)
            ?: throw IOException("No se pudo abrir el archivo")
        input.use { src ->
            tmp.outputStream().use { out -> src.copyTo(out, 64 * 1024) }
        }
        if (!tmp.renameTo(target)) throw IOException("No se pudo preparar el archivo")
        target
    }
}
