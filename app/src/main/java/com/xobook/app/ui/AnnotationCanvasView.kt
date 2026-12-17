package com.xobook.app.ui

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import com.xobook.app.utils.NoteData
import com.xobook.app.utils.PageAnnotations
import com.xobook.app.utils.StrokeData
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Capa de anotaciones de UNA página: lápiz, subrayador, post-its y goma.
 * Las coordenadas se guardan de 0 a 1, así se ven igual en cualquier pantalla.
 */
class AnnotationCanvasView @JvmOverloads constructor(
    context: Context, attrs: AttributeSet? = null
) : View(context, attrs) {

    enum class Tool { NONE, PEN, HIGHLIGHT, NOTE, ERASER }

    var tool: Tool = Tool.NONE
    var penColor: Int = Color.BLACK
    var data: PageAnnotations = PageAnnotations()
        private set

    /** Se llama al terminar cada cambio, para guardar solo. */
    var onChanged: ((PageAnnotations) -> Unit)? = null
    /** Se pide mostrar el cuadro de texto de un post-it (nuevo si note == null). */
    var onNoteRequest: ((NoteData?, Float, Float) -> Unit)? = null

    private val d = resources.displayMetrics.density
    private val slop = ViewConfiguration.get(context).scaledTouchSlop
    private var current: StrokeData? = null
    private var downX = 0f
    private var downY = 0f
    private var moved = false
    private var erasedAny = false

    private val path = Path()
    private val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }
    private val notePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(255, 238, 120) }
    private val foldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(60, 0, 0, 0) }
    private val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(40, 0, 0, 0) }
    private val textPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.rgb(50, 44, 20)
        textSize = 12f * d
    }

    private val noteW get() = 104f * d
    private val noteH get() = 84f * d

    fun bind(annotations: PageAnnotations) {
        data = annotations
        current = null
        invalidate()
    }

    fun addNote(nx: Float, ny: Float, text: String) {
        data.notes.add(NoteData(nx, ny, text))
        changed()
    }

    fun updateNote(note: NoteData, text: String) {
        if (text.isBlank()) data.notes.remove(note) else note.text = text
        changed()
    }

    fun removeNote(note: NoteData) {
        data.notes.remove(note)
        changed()
    }

    private fun changed() {
        invalidate()
        onChanged?.invoke(data)
    }

    private fun noteRect(n: NoteData): RectF {
        val left = min(n.x * width, max(0f, width - noteW))
        val top = min(n.y * height, max(0f, height - noteH))
        return RectF(left, top, left + noteW, top + noteH)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (tool == Tool.NONE || width == 0 || height == 0) return false

        val nx = (event.x / width).coerceIn(0f, 1f)
        val ny = (event.y / height).coerceIn(0f, 1f)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                downX = event.x
                downY = event.y
                moved = false
                when (tool) {
                    Tool.PEN, Tool.HIGHLIGHT -> {
                        val highlight = tool == Tool.HIGHLIGHT
                        val s = StrokeData(
                            kind = if (highlight) 1 else 0,
                            color = if (highlight) Color.argb(105, 255, 226, 40) else penColor,
                            width = (if (highlight) 16f * d else 2.6f * d) / width
                        )
                        s.pts.add(nx); s.pts.add(ny)
                        data.strokes.add(s)
                        current = s
                    }
                    Tool.ERASER -> erase(event.x, event.y)
                    else -> {}
                }
                invalidate()
            }
            MotionEvent.ACTION_MOVE -> {
                if (hypot(event.x - downX, event.y - downY) > slop) moved = true
                when (tool) {
                    Tool.PEN, Tool.HIGHLIGHT -> {
                        current?.let { it.pts.add(nx); it.pts.add(ny) }
                    }
                    Tool.ERASER -> erase(event.x, event.y)
                    else -> {}
                }
                invalidate()
            }
            MotionEvent.ACTION_UP -> {
                when (tool) {
                    Tool.PEN, Tool.HIGHLIGHT -> {
                        current = null
                        changed()
                    }
                    Tool.ERASER -> if (erasedAny) {
                        erasedAny = false
                        changed()
                    }
                    Tool.NOTE -> if (!moved) handleNoteTap(event.x, event.y, nx, ny)
                    else -> {}
                }
            }
            MotionEvent.ACTION_CANCEL -> {
                if (current != null) { current = null; changed() }
            }
        }
        return true
    }

    private fun handleNoteTap(px: Float, py: Float, nx: Float, ny: Float) {
        val hit = data.notes.lastOrNull { noteRect(it).contains(px, py) }
        onNoteRequest?.invoke(hit, nx, ny)
    }

    private fun erase(px: Float, py: Float) {
        val radius = 20f * d
        val before = data.strokes.size + data.notes.size
        data.strokes.removeAll { strokeNear(it, px, py, radius + it.width * width / 2f) }
        data.notes.removeAll { noteRect(it).contains(px, py) }
        if (data.strokes.size + data.notes.size != before) erasedAny = true
    }

    private fun strokeNear(s: StrokeData, px: Float, py: Float, radius: Float): Boolean {
        val p = s.pts
        if (p.size < 2) return false
        var ax = p[0] * width
        var ay = p[1] * height
        if (hypot(px - ax, py - ay) <= radius) return true
        var i = 2
        while (i + 1 < p.size) {
            val bx = p[i] * width
            val by = p[i + 1] * height
            if (distToSegment(px, py, ax, ay, bx, by) <= radius) return true
            ax = bx; ay = by
            i += 2
        }
        return false
    }

    private fun distToSegment(px: Float, py: Float, ax: Float, ay: Float, bx: Float, by: Float): Float {
        val dx = bx - ax
        val dy = by - ay
        val len2 = dx * dx + dy * dy
        if (len2 == 0f) return hypot(px - ax, py - ay)
        val t = (((px - ax) * dx + (py - ay) * dy) / len2).coerceIn(0f, 1f)
        return hypot(px - (ax + t * dx), py - (ay + t * dy))
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        for (s in data.strokes) drawStroke(canvas, s)
        for (n in data.notes) drawNote(canvas, n)
    }

    private fun drawStroke(canvas: Canvas, s: StrokeData) {
        val p = s.pts
        if (p.size < 2) return
        strokePaint.color = s.color
        strokePaint.strokeWidth = s.width * width
        path.reset()
        path.moveTo(p[0] * width, p[1] * height)
        if (p.size == 2) path.lineTo(p[0] * width + 0.1f, p[1] * height)
        var i = 2
        while (i + 1 < p.size) {
            path.lineTo(p[i] * width, p[i + 1] * height)
            i += 2
        }
        canvas.drawPath(path, strokePaint)
    }

    private fun drawNote(canvas: Canvas, n: NoteData) {
        val r = noteRect(n)
        canvas.drawRoundRect(r.left + 2f * d, r.top + 3f * d, r.right + 2f * d, r.bottom + 3f * d, 3f * d, 3f * d, shadowPaint)
        canvas.drawRoundRect(r, 3f * d, 3f * d, notePaint)
        val fold = 14f * d
        val fp = Path().apply {
            moveTo(r.right - fold, r.bottom)
            lineTo(r.right, r.bottom - fold)
            lineTo(r.right, r.bottom)
            close()
        }
        canvas.drawPath(fp, foldPaint)

        val inner = (noteW - 14f * d).toInt()
        if (inner > 0 && n.text.isNotEmpty()) {
            val layout = StaticLayout.Builder
                .obtain(n.text, 0, n.text.length, textPaint, inner)
                .setMaxLines(4)
                .setEllipsize(TextUtils.TruncateAt.END)
                .build()
            canvas.save()
            canvas.translate(r.left + 7f * d, r.top + 6f * d)
            layout.draw(canvas)
            canvas.restore()
        }
    }
}
