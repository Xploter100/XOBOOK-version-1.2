package com.xobook.app

import android.content.Intent
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.widget.ImageButton
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.chip.ChipGroup
import com.google.android.material.materialswitch.MaterialSwitch
import com.xobook.app.utils.BionicTextFormatter
import com.xobook.app.utils.ColorBlindFilterHelper
import com.xobook.app.utils.ColorBlindMode
import com.xobook.app.utils.PreferencesManager

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: PreferencesManager
    private lateinit var tvPreview: TextView
    private lateinit var tvFolder: TextView
    private var sampleIndex = 0

    private val folderPicker = registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
            }
            prefs.folderUri = uri.toString()
            Toast.makeText(this, R.string.folder_linked, Toast.LENGTH_SHORT).show()
            updateFolderLabel()
        }
    }

    private val chipModes = mapOf(
        R.id.chipCbNone to ColorBlindMode.NONE,
        R.id.chipCbProto to ColorBlindMode.PROTANOPIA,
        R.id.chipCbDeutero to ColorBlindMode.DEUTERANOPIA,
        R.id.chipCbTritan to ColorBlindMode.TRITANOPIA,
        R.id.chipCbMono to ColorBlindMode.MONOCHROME
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        prefs = PreferencesManager(this)

        tvPreview = findViewById(R.id.tvFontPreview)
        tvFolder = findViewById(R.id.tvFolder)

        findViewById<ImageButton>(R.id.btnBack).setOnClickListener { finish() }

        // ---- Cuenta ----
        findViewById<TextView>(R.id.tvAccountName).text =
            prefs.userName + if (prefs.userHandle.isNotEmpty()) "  @" + prefs.userHandle else ""
        findViewById<TextView>(R.id.tvAccountEmail).text = prefs.userEmail
        findViewById<MaterialButton>(R.id.btnLogout).setOnClickListener {
            prefs.logout()
            val intent = Intent(this, OnboardingActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

        // ---- Importación ----
        updateFolderLabel()
        findViewById<MaterialButton>(R.id.btnPickFolder).setOnClickListener { folderPicker.launch(null) }
        findViewById<MaterialButton>(R.id.btnImportNow).setOnClickListener {
            // La estantería hace una revisión completa al volver a mostrarse.
            Toast.makeText(this, R.string.btn_import_now, Toast.LENGTH_SHORT).show()
            finish()
        }

        // ---- Tipografía ----
        val toggleFont = findViewById<MaterialButtonToggleGroup>(R.id.toggleFont)
        toggleFont.check(
            when (prefs.selectedFont) {
                "arial" -> R.id.btnFontArial
                "times" -> R.id.btnFontTimes
                else -> R.id.btnFontFast
            }
        )
        toggleFont.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            prefs.selectedFont = when (id) {
                R.id.btnFontArial -> "arial"
                R.id.btnFontTimes -> "times"
                else -> "fast_sans"
            }
            updatePreview()
        }

        val tvBold = findViewById<TextView>(R.id.tvBoldLabel)
        val sbBold = findViewById<SeekBar>(R.id.sbBold)
        sbBold.progress = prefs.fastSansBoldCount - 1
        tvBold.text = getString(R.string.bold_letters_fmt, prefs.fastSansBoldCount)
        sbBold.setOnSeekBarChangeListener(simpleSeek { progress ->
            prefs.fastSansBoldCount = progress + 1
            tvBold.text = getString(R.string.bold_letters_fmt, progress + 1)
            updatePreview()
        })

        findViewById<MaterialButton>(R.id.btnNewSample).setOnClickListener {
            sampleIndex++
            updatePreview()
        }
        sampleIndex = (System.currentTimeMillis() % 4).toInt()
        updatePreview()

        // ---- Tema ----
        val toggleTheme = findViewById<MaterialButtonToggleGroup>(R.id.toggleTheme)
        toggleTheme.check(if (prefs.isDarkTheme) R.id.btnThemeDark else R.id.btnThemeLight)
        toggleTheme.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val dark = id == R.id.btnThemeDark
            if (dark == prefs.isDarkTheme) return@addOnButtonCheckedListener
            prefs.isDarkTheme = dark
            AppCompatDelegate.setDefaultNightMode(
                if (dark) AppCompatDelegate.MODE_NIGHT_YES else AppCompatDelegate.MODE_NIGHT_NO
            )
        }

        // ---- Visual ----
        val swBw = findViewById<MaterialSwitch>(R.id.swBw)
        val swGrain = findViewById<MaterialSwitch>(R.id.swGrain)
        swBw.isChecked = prefs.isBlackAndWhite
        swGrain.isChecked = prefs.isGrainEnabled
        swBw.setOnCheckedChangeListener { _, checked ->
            prefs.isBlackAndWhite = checked
            applyVisuals()
        }
        swGrain.setOnCheckedChangeListener { _, checked -> prefs.isGrainEnabled = checked }

        // ---- Idioma ----
        val toggleLang = findViewById<MaterialButtonToggleGroup>(R.id.toggleLang)
        toggleLang.check(if (prefs.languageCode == "en") R.id.btnLangEn else R.id.btnLangEs)
        toggleLang.addOnButtonCheckedListener { _, id, checked ->
            if (!checked) return@addOnButtonCheckedListener
            val code = if (id == R.id.btnLangEn) "en" else "es"
            if (code == prefs.languageCode) return@addOnButtonCheckedListener
            prefs.languageCode = code
            AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
        }

        // ---- Ayuda: antimareo y daltonismo ----
        val swAnti = findViewById<MaterialSwitch>(R.id.swAntiMotion)
        swAnti.isChecked = prefs.antiMotionEnabled
        swAnti.setOnCheckedChangeListener { _, checked -> prefs.antiMotionEnabled = checked }

        val chipGroup = findViewById<ChipGroup>(R.id.chipGroupCb)
        val savedMode = try {
            ColorBlindMode.valueOf(prefs.colorBlindMode)
        } catch (_: Exception) {
            ColorBlindMode.NONE
        }
        chipGroup.check(chipModes.entries.first { it.value == savedMode }.key)
        chipGroup.setOnCheckedStateChangeListener { _, ids ->
            val mode = ids.firstOrNull()?.let { chipModes[it] } ?: ColorBlindMode.NONE
            prefs.colorBlindMode = mode.name
            applyVisuals()
        }

        val tvCb = findViewById<TextView>(R.id.tvCbIntensity)
        val sbCb = findViewById<SeekBar>(R.id.sbColorBlind)
        sbCb.progress = prefs.colorBlindIntensity
        tvCb.text = getString(R.string.cb_intensity_fmt, prefs.colorBlindIntensity)
        sbCb.setOnSeekBarChangeListener(simpleSeek { progress ->
            val v = progress.coerceAtLeast(1)
            prefs.colorBlindIntensity = v
            tvCb.text = getString(R.string.cb_intensity_fmt, v)
            applyVisuals()
        })

        applyVisuals()
    }

    private fun simpleSeek(onChange: (Int) -> Unit) = object : SeekBar.OnSeekBarChangeListener {
        override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
            if (fromUser) onChange(progress)
        }
        override fun onStartTrackingTouch(seekBar: SeekBar?) {}
        override fun onStopTrackingTouch(seekBar: SeekBar?) {}
    }

    private fun updateFolderLabel() {
        val folder = prefs.folderUri
        tvFolder.text = if (folder == null) {
            getString(R.string.import_folder_none)
        } else {
            val readable = Uri.decode(Uri.parse(folder).lastPathSegment ?: folder)
            getString(R.string.import_folder_fmt, readable)
        }
    }

    private fun updatePreview() {
        val samples = resources.getStringArray(R.array.font_samples)
        val text = samples[sampleIndex % samples.size]
        when (prefs.selectedFont) {
            "times" -> {
                tvPreview.typeface = Typeface.SERIF
                tvPreview.text = text
            }
            "arial" -> {
                tvPreview.typeface = Typeface.SANS_SERIF
                tvPreview.text = text
            }
            else -> {
                tvPreview.typeface = Typeface.SANS_SERIF
                tvPreview.text = BionicTextFormatter.format(text, prefs.fastSansBoldCount)
            }
        }
    }

    private fun applyVisuals() {
        val mode = try {
            ColorBlindMode.valueOf(prefs.colorBlindMode)
        } catch (_: Exception) {
            ColorBlindMode.NONE
        }
        ColorBlindFilterHelper.apply(
            findViewById(R.id.rootSettings), mode, prefs.colorBlindIntensity, prefs.isBlackAndWhite
        )
    }
}
