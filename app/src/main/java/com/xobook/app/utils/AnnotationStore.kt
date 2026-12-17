package com.xobook.app.utils

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.Executors

class StrokeData(
    val kind: Int,            // 0 = lápiz, 1 = subrayador
    val color: Int,
    val width: Float,         // relativo al ancho de la página
    val pts: MutableList<Float> = mutableListOf()  // x,y,x,y... de 0 a 1
)

class NoteData(var x: Float, var y: Float, var text: String)

class PageAnnotations(
    val strokes: MutableList<StrokeData> = mutableListOf(),
    val notes: MutableList<NoteData> = mutableListOf()
)

/** Guarda las anotaciones de cada página en un archivo, de forma automática. */
class AnnotationStore(context: Context, bookKey: String) {

    private val dir = File(context.filesDir, "annotations/" + Hashing.shortKey(bookKey))
        .apply { mkdirs() }

    private fun fileFor(page: Int) = File(dir, "p$page.json")

    fun load(page: Int): PageAnnotations {
        val f = fileFor(page)
        if (!f.exists()) return PageAnnotations()
        return try {
            val root = JSONObject(f.readText())
            val result = PageAnnotations()
            val strokes = root.optJSONArray("strokes") ?: JSONArray()
            for (i in 0 until strokes.length()) {
                val o = strokes.getJSONObject(i)
                val s = StrokeData(o.getInt("k"), o.getInt("c"), o.getDouble("w").toFloat())
                val p = o.getJSONArray("p")
                for (j in 0 until p.length()) s.pts.add(p.getDouble(j).toFloat())
                result.strokes.add(s)
            }
            val notes = root.optJSONArray("notes") ?: JSONArray()
            for (i in 0 until notes.length()) {
                val o = notes.getJSONObject(i)
                result.notes.add(
                    NoteData(o.getDouble("x").toFloat(), o.getDouble("y").toFloat(), o.getString("t"))
                )
            }
            result
        } catch (e: Exception) {
            PageAnnotations()
        }
    }

    fun save(page: Int, data: PageAnnotations) {
        if (data.strokes.isEmpty() && data.notes.isEmpty()) {
            executor.execute { fileFor(page).delete() }
            return
        }
        val root = JSONObject()
        val strokes = JSONArray()
        for (s in data.strokes) {
            val o = JSONObject()
            o.put("k", s.kind)
            o.put("c", s.color)
            o.put("w", s.width.toDouble())
            val p = JSONArray()
            for (v in s.pts) p.put(v.toDouble())
            o.put("p", p)
            strokes.put(o)
        }
        val notes = JSONArray()
        for (n in data.notes) {
            val o = JSONObject()
            o.put("x", n.x.toDouble())
            o.put("y", n.y.toDouble())
            o.put("t", n.text)
            notes.put(o)
        }
        root.put("strokes", strokes)
        root.put("notes", notes)
        val json = root.toString()
        executor.execute {
            val tmp = File(dir, "p$page.tmp")
            tmp.writeText(json)
            tmp.renameTo(fileFor(page))
        }
    }

    companion object {
        private val executor = Executors.newSingleThreadExecutor()
    }
}
