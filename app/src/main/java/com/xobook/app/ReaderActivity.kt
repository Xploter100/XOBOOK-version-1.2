package com.xobook.app

import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.viewpager2.widget.ViewPager2
import com.google.android.material.button.MaterialButton
import com.xobook.app.ui.AnnotationCanvasView
import com.xobook.app.ui.AnnotationCanvasView.Tool
import com.xobook.app.ui.AntiMotionSicknessView
import com.xobook.app.ui.BookFlipTransformer
import com.xobook.app.ui.EInkGrainView
import com.xobook.app.utils.AnnotationStore
import com.xobook.app.utils.BionicTextFormatter
import com.xobook.app.utils.BookCache
import com.xobook.app.utils.ColorBlindFilterHelper
import com.xobook.app.utils.ColorBlindMode
import com.xobook.app.utils.NoteData
import com.xobook.app.utils.PdfPageSource
import com.xobook.app.utils.PreferencesManager
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

class ReaderActivity : AppCompatActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var pager: ViewPager2
    private lateinit var slider: SeekBar
    private lateinit var tvPage: TextView
    private lateinit var loadingView: View
    private lateinit var tvLoading: TextView
    private lateinit var btnMode: MaterialButton
    private lateinit var store: AnnotationStore

    private lateinit var toolButtons: Map<Tool, ImageButton>
    private lateinit var btnColor: ImageButton

    private var source: PdfPageSource? = null
    private var adapter: ReaderPageAdapter? = null
    private var bookName = "Libro.pdf"
    private var tool = Tool.NONE
    private var textMode = false

    private val penColors = intArrayOf(Color.BLACK, Color.rgb(200, 30, 30), Color.rgb(30, 70, 200), Color.rgb(20, 130, 60))
    private var penColorIndex = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_reader)

        prefs = PreferencesManager(this)
        val uriStr = intent.getStringExtra("book_uri")
        if (uriStr == null) {
            finish()
            return
        }
        bookName = intent.getStringExtra("book_name") ?: "Libro.pdf"
        store = AnnotationStore(this, bookName)
        textMode = prefs.readerMode == "text"

        pager = findViewById(R.id.readerPager)
        slider = findViewById(R.id.pageSlider)
        tvPage = findViewById(R.id.tvPage)
        loadingView = findViewById(R.id.loadingView)
        tvLoading = findViewById(R.id.tvLoading)
        btnMode = findViewById(R.id.btnMode)
        btnColor = findViewById(R.id.btnColor)

        findViewById<TextView>(R.id.tvBookTitle).text =
            bookName.removeSuffix(".pdf").removeSuffix(".PDF").replace('_', ' ')
        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        toolButtons = mapOf(
            Tool.PEN to findViewById<ImageButton>(R.id.btnPen),
            Tool.HIGHLIGHT to findViewById<ImageButton>(R.id.btnHighlight),
            Tool.NOTE to findViewById<ImageButton>(R.id.btnNote),
            Tool.ERASER to findViewById<ImageButton>(R.id.btnEraser)
        )
        for ((t, b) in toolButtons) b.setOnClickListener { selectTool(t) }

        btnColor.setOnClickListener {
            penColorIndex = (penColorIndex + 1) % penColors.size
            updateColorDot()
            adapter?.setPenColor(penColors[penColorIndex])
        }
        updateColorDot()
        updateModeButton()
        btnMode.setOnClickListener { toggleMode() }

        applyVisualEffects()
        openBook(Uri.parse(uriStr))
    }

    private fun applyVisualEffects() {
        findViewById<EInkGrainView>(R.id.readerGrainOverlay).configure(prefs.isGrainEnabled)
        findViewById<AntiMotionSicknessView>(R.id.antiMotionView).setEnabledMode(prefs.antiMotionEnabled)
        val mode = try {
            ColorBlindMode.valueOf(prefs.colorBlindMode)
        } catch (_: Exception) {
            ColorBlindMode.NONE
        }
        ColorBlindFilterHelper.apply(
            findViewById(R.id.rootReader), mode, prefs.colorBlindIntensity, prefs.isBlackAndWhite
        )
    }

    // ---------- Abrir el libro ----------

    private fun openBook(uri: Uri) {
        lifecycleScope.launch {
            try {
                val file = BookCache.prepare(applicationContext, uri)
                val src = withContext(Dispatchers.IO) { PdfPageSource(applicationContext, file) }
                source = src
                if (src.pageCount == 0) throw IllegalStateException("PDF vacío")

                pager.doOnLayout {
                    setupPager(src, pager.width, pager.height)
                }
            } catch (e: Throwable) {
                showError()
            }
        }
    }

    private fun showError() {
        findViewById<View>(R.id.progress).visibility = View.GONE
        tvLoading.setText(R.string.err_open)
        loadingView.visibility = View.VISIBLE
    }

    private fun setupPager(src: PdfPageSource, paneW: Int, paneH: Int) {
        val ad = ReaderPageAdapter(
            context = this,
            source = src,
            scope = lifecycleScope,
            store = store,
            prefs = prefs,
            paneW = paneW,
            paneH = paneH,
            textMode = textMode,
            penColor = penColors[penColorIndex],
            onNoteRequest = { canvas, note, nx, ny -> showNoteDialog(canvas, note, nx, ny) }
        )
        adapter = ad
        pager.offscreenPageLimit = 1
        pager.setPageTransformer(BookFlipTransformer(resources.displayMetrics.density))
        pager.adapter = ad

        val total = src.pageCount
        slider.max = (total - 1).coerceAtLeast(0)
        slider.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                if (fromUser) tvPage.text = getString(R.string.page_fmt, progress + 1, total)
            }
            override fun onStartTrackingTouch(sb: SeekBar?) {}
            override fun onStopTrackingTouch(sb: SeekBar?) {
                pager.setCurrentItem(slider.progress, false)
            }
        })

        pager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
            override fun onPageSelected(position: Int) = onPageShown(position, total)
        })

        val last = prefs.getLastPage(bookName).coerceIn(0, total - 1)
        if (last > 0) pager.setCurrentItem(last, false)
        onPageShown(last, total)

        loadingView.visibility = View.GONE
    }

    private fun onPageShown(position: Int, total: Int) {
        tvPage.text = getString(R.string.page_fmt, position + 1, total)
        slider.progress = position
        prefs.setLastPage(bookName, position)
        prefs.setBookProgress(bookName, (position + 1) * 100 / total)
    }

    // ---------- Herramientas de anotación ----------

    private fun selectTool(t: Tool) {
        if (textMode) {
            Toast.makeText(this, R.string.annotations_original_only, Toast.LENGTH_SHORT).show()
            return
        }
        tool = if (tool == t) Tool.NONE else t
        for ((k, b) in toolButtons) b.isSelected = k == tool
        adapter?.setTool(tool)
        // Con una herramienta activa, deslizar dibuja en vez de pasar página.
        pager.isUserInputEnabled = tool == Tool.NONE
    }

    private fun updateColorDot() {
        btnColor.backgroundTintList = ColorStateList.valueOf(penColors[penColorIndex])
    }

    private fun showNoteDialog(canvas: AnnotationCanvasView, existing: NoteData?, nx: Float, ny: Float) {
        val d = resources.displayMetrics.density
        val input = EditText(this).apply {
            setText(existing?.text ?: "")
            hint = getString(R.string.note_hint)
            minLines = 3
            gravity = android.view.Gravity.TOP
        }
        val box = FrameLayout(this).apply {
            val p = (20 * d).toInt()
            setPadding(p, (8 * d).toInt(), p, 0)
            addView(input)
        }
        val builder = AlertDialog.Builder(this)
            .setTitle(R.string.note_title)
            .setView(box)
            .setPositiveButton(R.string.btn_save) { _, _ ->
                val text = input.text.toString().trim()
                if (existing != null) canvas.updateNote(existing, text)
                else if (text.isNotEmpty()) canvas.addNote(nx, ny, text)
            }
            .setNegativeButton(R.string.btn_cancel, null)
        if (existing != null) {
            builder.setNeutralButton(R.string.btn_delete) { _, _ -> canvas.removeNote(existing) }
        }
        builder.show()
    }

    // ---------- Modo PDF original / modo texto con tipografía ----------

    private fun toggleMode() {
        val ad = adapter ?: return
        textMode = !textMode
        prefs.readerMode = if (textMode) "text" else "original"
        if (textMode) {
            tool = Tool.NONE // en modo texto no hay herramientas activas
            for (b in toolButtons.values) b.isSelected = false
        }
        pager.isUserInputEnabled = true
        ad.setTextMode(textMode)
        updateModeButton()
        Toast.makeText(
            this,
            if (textMode) R.string.mode_text_on else R.string.mode_original_on,
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun updateModeButton() {
        // Muestra a qué modo cambiarás al tocarlo
        btnMode.text = if (textMode) "PDF" else "Aa"
    }

    override fun onDestroy() {
        super.onDestroy()
        source?.close()
        source = null
    }
}

class ReaderPageAdapter(
    private val context: android.content.Context,
    private val source: PdfPageSource,
    private val scope: CoroutineScope,
    private val store: AnnotationStore,
    private val prefs: PreferencesManager,
    private val paneW: Int,
    private val paneH: Int,
    private var textMode: Boolean,
    private var penColor: Int,
    private val onNoteRequest: (AnnotationCanvasView, NoteData?, Float, Float) -> Unit
) : RecyclerView.Adapter<ReaderPageAdapter.VH>() {

    private var tool = Tool.NONE
    private val attached = mutableSetOf<VH>()

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val frame: View = v.findViewById(R.id.pageFrame)
        val image: ImageView = v.findViewById(R.id.pageImage)
        val canvas: AnnotationCanvasView = v.findViewById(R.id.pageCanvas)
        val scroll: ScrollView = v.findViewById(R.id.textScroll)
        val text: TextView = v.findViewById(R.id.pageText)
        var job: Job? = null
    }

    fun setTool(t: Tool) {
        tool = t
        attached.forEach { it.canvas.tool = t }
    }

    fun setPenColor(c: Int) {
        penColor = c
        attached.forEach { it.canvas.penColor = c }
    }

    fun setTextMode(enabled: Boolean) {
        textMode = enabled
        tool = Tool.NONE
        notifyDataSetChanged()
    }

    override fun getItemCount() = source.pageCount

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_reader_page, parent, false))

    override fun onBindViewHolder(h: VH, position: Int) {
        h.job?.cancel()

        if (textMode) {
            h.frame.visibility = View.GONE
            h.scroll.visibility = View.VISIBLE
            h.scroll.scrollTo(0, 0)
            h.text.text = ""
            h.job = scope.launch {
                val raw = source.text(position)
                applyTextStyle(h.text, raw)
            }
        } else {
            h.scroll.visibility = View.GONE
            h.frame.visibility = View.VISIBLE
            h.image.setImageDrawable(null)
            h.canvas.tool = tool
            h.canvas.penColor = penColor
            h.canvas.bind(store.load(position))
            h.canvas.onChanged = { data -> store.save(position, data) }
            h.canvas.onNoteRequest = { note, nx, ny -> onNoteRequest(h.canvas, note, nx, ny) }
            h.job = scope.launch {
                val bmp = source.render(position, paneW, paneH)
                if (bmp != null) h.image.setImageBitmap(bmp)
            }
        }
    }

    private fun applyTextStyle(tv: TextView, raw: String) {
        if (raw.isBlank()) {
            tv.typeface = Typeface.SANS_SERIF
            tv.text = context.getString(R.string.text_empty_page)
            return
        }
        when (prefs.selectedFont) {
            "times" -> {
                tv.typeface = Typeface.SERIF
                tv.text = raw
            }
            "arial" -> {
                tv.typeface = Typeface.SANS_SERIF
                tv.text = raw
            }
            else -> {
                tv.typeface = Typeface.SANS_SERIF
                tv.text = BionicTextFormatter.format(raw, prefs.fastSansBoldCount)
            }
        }
    }

    override fun onViewAttachedToWindow(h: VH) {
        super.onViewAttachedToWindow(h)
        attached.add(h)
    }

    override fun onViewDetachedFromWindow(h: VH) {
        attached.remove(h)
        super.onViewDetachedFromWindow(h)
    }

    override fun onViewRecycled(h: VH) {
        h.job?.cancel()
        super.onViewRecycled(h)
    }
}
