package com.example.bankapp

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import com.example.bankapp.util.ThemeManager
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton

class SettingsActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        // 🔹 застосовуємо тему перед створенням UI
        ThemeManager.applyTheme(this)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        // Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            setDisplayShowTitleEnabled(false)
        }

        // 🔘 Кнопка вибору теми
        val themeOption = findViewById<LinearLayout>(R.id.optionTheme)
        themeOption.setOnClickListener { showThemeBottomSheet() }

        // 🔴 Кнопка виходу
        val logoutOption = findViewById<LinearLayout>(R.id.optionLogout)
        logoutOption.setOnClickListener { showLogoutBottomSheet() }
    }

    // 🌓 Вікно вибору теми
    private fun showThemeBottomSheet() {
        val dialog = BottomSheetDialog(this, R.style.BottomSheetDialogTheme)
        val view = layoutInflater.inflate(R.layout.bottomsheet_theme, null)

        // Кнопки вибору теми
        val light = view.findViewById<TextView>(R.id.optionLight)
        val dark = view.findViewById<TextView>(R.id.optionDark)
        val system = view.findViewById<TextView>(R.id.optionSystem)

        light.setOnClickListener {
            ThemeManager.setTheme(this, ThemeManager.ThemeMode.LIGHT)
            dialog.dismiss()
        }

        dark.setOnClickListener {
            ThemeManager.setTheme(this, ThemeManager.ThemeMode.DARK)
            dialog.dismiss()
        }

        system.setOnClickListener {
            ThemeManager.setTheme(this, ThemeManager.ThemeMode.SYSTEM)
            dialog.dismiss()
        }

        dialog.setContentView(view)
        dialog.show()
    }

    // 🚪 Вікно підтвердження виходу
    private fun showLogoutBottomSheet() {
        val dialog = BottomSheetDialog(this, R.style.BottomSheetDialogTheme)
        val view = layoutInflater.inflate(R.layout.bottomsheet_logout, null)

        val cancel = view.findViewById<MaterialButton>(R.id.buttonCancel)
        val exit = view.findViewById<MaterialButton>(R.id.buttonExit)

        cancel.setOnClickListener { dialog.dismiss() }
        exit.setOnClickListener {
            dialog.dismiss()
            // Очищення сесії і повернення на головний екран
            val intent = Intent(this, StartActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
        }

        dialog.setContentView(view)
        dialog.show()
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
