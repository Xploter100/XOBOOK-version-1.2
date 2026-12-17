package com.xobook.app.utils

import android.content.Context
import android.net.Uri
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Revisa la carpeta elegida cada 5 segundos, sin molestar al usuario. */
class FolderScanner(
    private val context: Context,
    private val onUpdated: (List<BookItem>) -> Unit
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var job: Job? = null
    private var folder: Uri? = null
    private var lastSignature: String? = null

    fun start(uri: Uri) {
        if (folder != uri) lastSignature = null
        folder = uri
        job?.cancel()
        job = scope.launch {
            while (isActive) {
                scanOnce(force = false)
                delay(5000L)
            }
        }
    }

    fun stop() {
        job?.cancel()
        job = null
    }

    /** Actualización manual: siempre refresca la lista. */
    fun scanNow() {
        scope.launch { scanOnce(force = true) }
    }

    private suspend fun scanOnce(force: Boolean) {
        val uri = folder ?: return
        val items = try {
            val dir = DocumentFile.fromTreeUri(context, uri) ?: return
            dir.listFiles()
                .filter { it.isFile && it.name?.endsWith(".pdf", ignoreCase = true) == true }
                .map { BookItem(it.uri, it.name ?: "Libro.pdf", it.length(), it.lastModified()) }
                .sortedBy { it.name.lowercase() }
        } catch (e: Exception) {
            return
        }
        val signature = items.joinToString("|") { it.uri.toString() + ":" + it.size }
        if (force || signature != lastSignature) {
            lastSignature = signature
            withContext(Dispatchers.Main) { onUpdated(items) }
        }
    }
}
