package com.xobook.app

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.textfield.TextInputEditText
import com.xobook.app.utils.Hashing
import com.xobook.app.utils.PreferencesManager

class OnboardingActivity : AppCompatActivity() {

    private lateinit var prefs: PreferencesManager
    private var registerMode = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        prefs = PreferencesManager(this)

        if (prefs.isLoggedIn) {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_onboarding)

        val etEmail = findViewById<TextInputEditText>(R.id.etEmail)
        val etPassword = findViewById<TextInputEditText>(R.id.etPassword)
        val etName = findViewById<TextInputEditText>(R.id.etName)
        val etAge = findViewById<TextInputEditText>(R.id.etAge)
        val etUsername = findViewById<TextInputEditText>(R.id.etUsername)
        val groupRegister = findViewById<View>(R.id.groupRegister)
        val btnContinue = findViewById<MaterialButton>(R.id.btnContinue)
        val toggle = findViewById<MaterialButtonToggleGroup>(R.id.toggleAuth)

        toggle.check(R.id.btnTabRegister)
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            registerMode = checkedId == R.id.btnTabRegister
            groupRegister.visibility = if (registerMode) View.VISIBLE else View.GONE
            btnContinue.setText(if (registerMode) R.string.btn_create_account else R.string.btn_login)
        }

        btnContinue.setOnClickListener {
            val email = etEmail.text.toString().trim()
            val password = etPassword.text.toString()

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
                toast(R.string.err_email); return@setOnClickListener
            }
            if (password.length < 6) {
                toast(R.string.err_password); return@setOnClickListener
            }
            val hash = Hashing.sha256(email.lowercase() + ":" + password)

            if (registerMode) {
                val name = etName.text.toString().trim()
                val username = etUsername.text.toString().trim()
                val age = etAge.text.toString().toIntOrNull() ?: 0
                if (name.isEmpty() || username.isEmpty()) {
                    toast(R.string.err_fields); return@setOnClickListener
                }
                if (age !in 3..120) {
                    toast(R.string.err_age); return@setOnClickListener
                }
                prefs.userEmail = email
                prefs.userName = name
                prefs.userHandle = username
                prefs.userAge = age
                prefs.passwordHash = hash
                prefs.isLoggedIn = true
                showWelcome(name)
            } else {
                if (prefs.userEmail.isEmpty() || !prefs.userEmail.equals(email, ignoreCase = true)) {
                    toast(R.string.err_no_account); return@setOnClickListener
                }
                if (prefs.passwordHash != hash) {
                    toast(R.string.err_wrong_password); return@setOnClickListener
                }
                prefs.isLoggedIn = true
                goToShelf()
            }
        }
    }

    private fun toast(res: Int) = Toast.makeText(this, res, Toast.LENGTH_SHORT).show()

    private fun showWelcome(name: String) {
        AlertDialog.Builder(this)
            .setTitle(getString(R.string.welcome_title, name))
            .setMessage(R.string.welcome_msg)
            .setPositiveButton(R.string.btn_tutorial_yes) { _, _ -> showQuickTutorial() }
            .setNegativeButton(R.string.btn_tutorial_no) { _, _ -> goToShelf() }
            .setCancelable(false)
            .show()
    }

    private fun showQuickTutorial() {
        AlertDialog.Builder(this)
            .setTitle(R.string.tutorial_title)
            .setMessage(R.string.tutorial_steps)
            .setPositiveButton(R.string.btn_understood) { _, _ -> goToShelf() }
            .setCancelable(false)
            .show()
    }

    private fun goToShelf() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}
