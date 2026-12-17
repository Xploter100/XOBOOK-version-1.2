package com.xobook.app

import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.doOnLayout
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.xobook.app.ui.EInkGrainView
import com.xobook.app.ui.ProgressBadgeView
import com.xobook.app.utils.BookItem
import com.xobook.app.utils.BookMetadataFetcher
import com.xobook.app.utils.ColorBlindFilterHelper
import com.xobook.app.utils.ColorBlindMode
import com.xobook.app.utils.CoverLoader
import com.xobook.app.utils.FolderScanner
import com.xobook.app.utils.PreferencesManager
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var scanner: FolderScanner
    private lateinit var adapter: ShelfAdapter
    private lateinit var swipe: SwipeRefreshLayout
    private lateinit var emptyState: View
    private lateinit var tvCoins: TextView

    private lateinit var detailOverlay: View
    private lateinit var detailPanel: View
    private lateinit var detailCoverCard: MaterialCardView
    private lateinit var ivDetailCover: ImageView
    private lateinit var tvDetailCoverTitle: TextView
    private lateinit var tvDetailTitle: TextView
    private lateinit var tvDetailAuthor: TextView
    private lateinit var tvDetailProgress: TextView
    private lateinit var tvDetailInfo: TextView

    private var currentItem: BookItem? = null
    private var opening = false

    private val backCallback = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = hideDetail()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        onBackPressedDispatcher.addCallback(this, backCallback)

        prefs = PreferencesManager(this)
        tvCoins = findViewById(R.id.tvCoins)
        emptyState = findViewById(R.id.emptyState)
        swipe = findViewById(R.id.swipe)
        swipe.setColorSchemeResources(R.color.xo_accent)

        detailOverlay = findViewById(R.id.detailOverlay)
        detailPanel = findViewById(R.id.detailPanel)
        detailCoverCard = findViewById(R.id.detailCoverCard)
        ivDetailCover = findViewById(R.id.ivDetailCover)
        tvDetailCoverTitle = findViewById(R.id.tvDetailCoverTitle)
        tvDetailTitle = findViewById(R.id.tvDetailTitle)
        tvDetailAuthor = findViewById(R.id.tvDetailAuthor)
        tvDetailProgress = findViewById(R.id.tvDetailProgress)
        tvDetailInfo = findViewById(R.id.tvDetailInfo)

        val span = when {
            resources.configuration.screenWidthDp >= 840 -> 5
            resources.configuration.screenWidthDp >= 600 -> 4
            else -> 3
        }
        adapter = ShelfAdapter(prefs, lifecycleScope) { item, cover -> showDetail(item, cover) }
        val rv = findViewById<RecyclerView>(R.id.rvShelf)
        rv.layoutManager = GridLayoutManager(this, span)
        rv.adapter = adapter

        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<MaterialButton>(R.id.btnChooseFolder).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        scanner = FolderScanner(this) { books ->
            swipe.isRefreshing = false
            adapter.submit(books)
            showEmptyIfNeeded(books.isEmpty())
        }
        swipe.setOnRefreshListener {
            if (prefs.folderUri == null) swipe.isRefreshing = false else scanner.scanNow()
        }

        findViewById<View>(R.id.btnCloseDetail).setOnClickListener { hideDetail() }
        findViewById<View>(R.id.btnEditInfo).setOnClickListener { showEditInfoDialog() }
        detailOverlay.setOnClickListener { hideDetail() }
        detailCoverCard.setOnClickListener { openBook() }
    }

    override fun onResume() {
        super.onResume()
        tvCoins.text = prefs.coins.toString()
        applyVisualEffects()
        resetDetailAfterReader()
        adapter.notifyDataSetChanged()

        val folder = prefs.folderUri
        if (folder == null) {
            showEmptyIfNeeded(true)
        } else {
            scanner.start(Uri.parse(folder))
            scanner.scanNow()
        }
    }

    override fun onPause() {
        super.onPause()
        scanner.stop()
    }

    private fun showEmptyIfNeeded(empty: Boolean) {
        emptyState.visibility = if (empty) View.VISIBLE else View.GONE
        if (!empty) return
        val noFolder = prefs.folderUri == null
        findViewById<TextView>(R.id.tvEmptyTitle).setText(
            if (noFolder) R.string.empty_no_folder_title else R.string.empty_no_books_title
        )
        findViewById<TextView>(R.id.tvEmptyMsg).setText(
            if (noFolder) R.string.empty_no_folder_msg else R.string.empty_no_books_msg
        )
        findViewById<View>(R.id.btnChooseFolder).visibility = View.VISIBLE
    }

    private fun applyVisualEffects() {
        findViewById<EInkGrainView>(R.id.grainOverlay).configure(prefs.isGrainEnabled)
        val mode = try {
            ColorBlindMode.valueOf(prefs.colorBlindMode)
        } catch (_: Exception) {
            ColorBlindMode.NONE
        }
        ColorBlindFilterHelper.apply(
            findViewById(R.id.rootMain), mode, prefs.colorBlindIntensity, prefs.isBlackAndWhite
        )
    }

    // ---------- Detalle del libro (lo "saca" de la estantería) ----------

    private fun showDetail(item: BookItem, cover: Bitmap?) {
        currentItem = item
        val d = resources.displayMetrics.density

        tvDetailTitle.text = item.title
        tvDetailProgress.text = getString(R.string.progress_fmt, prefs.getBookProgress(item.name))
        ivDetailCover.setImageBitmap(cover)
        tvDetailCoverTitle.text = item.title
        tvDetailCoverTitle.visibility = if (cover == null) View.VISIBLE else View.GONE
        tvDetailCoverTitle.setBackgroundColor(coverColorFor(item.name))
        renderInfo(item)

        backCallback.isEnabled = true
        detailOverlay.visibility = View.VISIBLE
        detailOverlay.alpha = 0f
        detailOverlay.animate().alpha(1f).setDuration(200).start()

        detailPanel.alpha = 0f
        detailPanel.translationY = 28f * d
        detailPanel.animate().alpha(1f).translationY(0f).setDuration(260).start()

        detailCoverCard.doOnLayout { card ->
            card.animate().cancel()
            card.pivotX = card.width / 2f
            card.pivotY = card.height / 2f
            card.rotationY = 0f
            card.alpha = 0f
            card.scaleX = 0.55f
            card.scaleY = 0.55f
            card.translationY = 90f * d
            card.animate()
                .alpha(1f).scaleX(1f).scaleY(1f).translationY(0f)
                .setInterpolator(OvershootInterpolator(0.9f))
                .setDuration(420)
                .start()
        }

        if (prefs.getCustomInfo(item.name) == null) {
            lifecycleScope.launch {
                val info = BookMetadataFetcher.fetch(item.name)
                if (info != null) {
                    info.description?.let { prefs.setCustomInfo(item.name, it) }
                    info.author?.let { prefs.setBookAuthor(item.name, it) }
                }
                if (currentItem?.uri == item.uri) {
                    renderInfo(item, searchedAndFoundNothing = true)
                }
            }
        }
    }

    private fun renderInfo(item: BookItem, searchedAndFoundNothing: Boolean = false) {
        val info = prefs.getCustomInfo(item.name)
        val author = prefs.getBookAuthor(item.name)
        tvDetailAuthor.text = author ?: ""
        tvDetailAuthor.visibility = if (author.isNullOrBlank()) View.GONE else View.VISIBLE
        tvDetailInfo.text = when {
            info != null -> info
            searchedAndFoundNothing -> getString(R.string.synopsis_none)
            else -> getString(R.string.synopsis_searching)
        }
    }

    private fun showEditInfoDialog() {
        val item = currentItem ?: return
        val d = resources.displayMetrics.density
        val input = EditText(this).apply {
            setText(prefs.getCustomInfo(item.name) ?: "")
            hint = getString(R.string.edit_info_hint)
            minLines = 4
            gravity = android.view.Gravity.TOP
        }
        val box = FrameLayout(this).apply {
            val p = (20 * d).toInt()
            setPadding(p, (8 * d).toInt(), p, 0)
            addView(input)
        }
        AlertDialog.Builder(this)
            .setTitle(R.string.edit_info_title)
            .setView(box)
            .setPositiveButton(R.string.btn_save) { _, _ ->
                prefs.setCustomInfo(item.name, input.text.toString().trim())
                renderInfo(item)
            }
            .setNegativeButton(R.string.btn_cancel, null)
            .show()
    }

    private fun hideDetail() {
        backCallback.isEnabled = false
        if (detailOverlay.visibility != View.VISIBLE) return
        detailOverlay.animate().alpha(0f).setDuration(160).withEndAction {
            detailOverlay.visibility = View.GONE
        }.start()
        currentItem = null
    }

    /** Animación de abrir el libro: la tapa gira desde el lomo y entra al lector. */
    private fun openBook() {
        val item = currentItem ?: return
        if (opening) return
        opening = true
        val d = resources.displayMetrics.density

        detailCoverCard.cameraDistance = 9000f * d
        detailCoverCard.pivotX = 0f
        detailCoverCard.pivotY = detailCoverCard.height / 2f
        detailPanel.animate().alpha(0f).setDuration(260).start()
        detailCoverCard.animate()
            .rotationY(-100f).scaleX(1.12f).scaleY(1.12f).alpha(0.15f)
            .setDuration(460)
            .withEndAction {
                startActivity(Intent(this, ReaderActivity::class.java).apply {
                    putExtra("book_uri", item.uri.toString())
                    putExtra("book_name", item.name)
                })
                @Suppress("DEPRECATION")
                overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            }
            .start()
    }

    private fun resetDetailAfterReader() {
        if (!opening) return
        opening = false
        detailOverlay.animate().cancel()
        detailCoverCard.animate().cancel()
        detailPanel.animate().cancel()
        detailOverlay.visibility = View.GONE
        detailCoverCard.rotationY = 0f
        detailCoverCard.scaleX = 1f
        detailCoverCard.scaleY = 1f
        detailCoverCard.alpha = 1f
        detailPanel.alpha = 1f
        backCallback.isEnabled = false
        currentItem = null
    }
}

private val coverPalette = intArrayOf(
    0xFF7A3B2E.toInt(), 0xFF2F4B5C.toInt(), 0xFF4A5D3A.toInt(), 0xFF5B3A5E.toInt(),
    0xFF8A6A2C.toInt(), 0xFF3A3F5C.toInt(), 0xFF6B2D3C.toInt(), 0xFF2E5A55.toInt()
)

fun coverColorFor(name: String): Int =
    coverPalette[(name.hashCode() and 0x7FFFFFFF) % coverPalette.size]

class ShelfAdapter(
    private val prefs: PreferencesManager,
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val onClick: (BookItem, Bitmap?) -> Unit
) : RecyclerView.Adapter<ShelfAdapter.VH>() {

    private var items: List<BookItem> = emptyList()

    fun submit(list: List<BookItem>) {
        items = list
        notifyDataSetChanged()
    }

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val cover: ImageView = v.findViewById(R.id.ivCover)
        val title: TextView = v.findViewById(R.id.tvCoverTitle)
        val badge: ProgressBadgeView = v.findViewById(R.id.badge)
        val box: View = v.findViewById(R.id.coverBox)
        var job: Job? = null
        var bitmap: Bitmap? = null
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH =
        VH(LayoutInflater.from(parent.context).inflate(R.layout.item_book, parent, false))

    override fun getItemCount() = items.size

    override fun onBindViewHolder(h: VH, position: Int) {
        val item = items[position]
        h.job?.cancel()
        h.bitmap = null
        h.cover.setImageDrawable(null)
        h.title.text = item.title
        h.title.setBackgroundColor(coverColorFor(item.name))
        h.title.visibility = View.VISIBLE
        h.badge.percent = prefs.getBookProgress(item.name)

        h.job = scope.launch {
            val bmp = CoverLoader.load(h.itemView.context, item)
            if (bmp != null) {
                h.bitmap = bmp
                h.cover.setImageBitmap(bmp)
                h.title.visibility = View.GONE
            }
        }

        h.box.setOnClickListener { v ->
            v.animate().scaleX(1.05f).scaleY(1.05f).translationY(-10f).setDuration(120).withEndAction {
                v.animate().scaleX(1f).scaleY(1f).translationY(0f).setDuration(120).start()
                onClick(item, h.bitmap)
            }.start()
        }
    }

    override fun onViewRecycled(h: VH) {
        h.job?.cancel()
        super.onViewRecycled(h)
    }
}
