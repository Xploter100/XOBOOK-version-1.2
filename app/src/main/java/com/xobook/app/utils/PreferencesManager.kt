package com.xobook.app.utils

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("xobook_prefs", Context.MODE_PRIVATE)

    var isLoggedIn: Boolean
        get() = prefs.getBoolean("is_logged_in", false)
        set(value) = prefs.edit().putBoolean("is_logged_in", value).apply()

    var userEmail: String
        get() = prefs.getString("user_email", "") ?: ""
        set(value) = prefs.edit().putString("user_email", value).apply()

    var userName: String
        get() = prefs.getString("user_name", "") ?: ""
        set(value) = prefs.edit().putString("user_name", value).apply()

    var userHandle: String
        get() = prefs.getString("user_handle", "") ?: ""
        set(value) = prefs.edit().putString("user_handle", value).apply()

    var userAge: Int
        get() = prefs.getInt("user_age", 0)
        set(value) = prefs.edit().putInt("user_age", value).apply()

    var coins: Int
        get() = prefs.getInt("coins", 0)
        set(value) = prefs.edit().putInt("coins", value).apply()

    var folderUri: String?
        get() = prefs.getString("folder_uri", null)
        set(value) = prefs.edit().putString("folder_uri", value).apply()

    var selectedFont: String
        get() = prefs.getString("selected_font", "fast_sans") ?: "fast_sans"
        set(value) = prefs.edit().putString("selected_font", value).apply()

    var fastSansBoldCount: Int
        get() = prefs.getInt("fast_sans_bold", 2)
        set(value) = prefs.edit().putInt("fast_sans_bold", value.coerceIn(1, 3)).apply()

    var isDarkTheme: Boolean
        get() = prefs.getBoolean("dark_theme", false)
        set(value) = prefs.edit().putBoolean("dark_theme", value).apply()

    var isBlackAndWhite: Boolean
        get() = prefs.getBoolean("bw_mode", false)
        set(value) = prefs.edit().putBoolean("bw_mode", value).apply()

    var isGrainEnabled: Boolean
        get() = prefs.getBoolean("grain_enabled", true)
        set(value) = prefs.edit().putBoolean("grain_enabled", value).apply()

    var languageCode: String
        get() = prefs.getString("lang_code", "es") ?: "es"
        set(value) = prefs.edit().putString("lang_code", value).apply()

    var antiMotionEnabled: Boolean
        get() = prefs.getBoolean("anti_motion", false)
        set(value) = prefs.edit().putBoolean("anti_motion", value).apply()

    var colorBlindMode: String
        get() = prefs.getString("cb_mode", "NONE") ?: "NONE"
        set(value) = prefs.edit().putString("cb_mode", value).apply()

    var colorBlindIntensity: Int
        get() = prefs.getInt("cb_intensity", 50)
        set(value) = prefs.edit().putInt("cb_intensity", value.coerceIn(1, 100)).apply()

    var passwordHash: String
        get() = prefs.getString("password_hash", "") ?: ""
        set(value) = prefs.edit().putString("password_hash", value).apply()

    /** "original" = PDF tal cual, "text" = texto con la tipografía elegida. */
    var readerMode: String
        get() = prefs.getString("reader_mode", "original") ?: "original"
        set(value) = prefs.edit().putString("reader_mode", value).apply()

    fun getBookProgress(bookKey: String): Int =
        prefs.getInt("progress_$bookKey", 0)

    /** El progreso solo sube: es hasta dónde has llegado. Al llegar a 100% dan 5 monedas (una vez). */
    fun setBookProgress(bookKey: String, percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        val previous = getBookProgress(bookKey)
        if (clamped <= previous) return
        prefs.edit().putInt("progress_$bookKey", clamped).apply()
        if (clamped == 100 && previous < 100) {
            coins += 5
        }
    }

    fun getLastPage(bookKey: String): Int = prefs.getInt("lastpage_$bookKey", 0)

    fun setLastPage(bookKey: String, page: Int) {
        prefs.edit().putInt("lastpage_$bookKey", page).apply()
    }

    fun getBookAuthor(bookKey: String): String? = prefs.getString("author_$bookKey", null)

    fun setBookAuthor(bookKey: String, author: String) {
        prefs.edit().putString("author_$bookKey", author).apply()
    }

    fun getCustomInfo(bookKey: String): String? =
        prefs.getString("info_$bookKey", null)

    fun setCustomInfo(bookKey: String, info: String) {
        prefs.edit().putString("info_$bookKey", info).apply()
    }

    fun logout() {
        isLoggedIn = false
    }
}
