package com.example.bankapp

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.Toolbar
import com.google.android.material.button.MaterialButton

class SupportActivity : BaseActivity() {

    private lateinit var textPhone: TextView
    private lateinit var textEmail: TextView
    private lateinit var buttonWriteEmail: MaterialButton

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_support)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            setDisplayShowTitleEnabled(false)
        }
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        textPhone = findViewById(R.id.textSupportPhoneValue)
        textEmail = findViewById(R.id.textSupportEmailValue)
        buttonWriteEmail = findViewById(R.id.buttonWriteEmail)

        // Натиск на телефон – відкриваємо dialer
        textPhone.setOnClickListener {
            val raw = textPhone.text.toString()
            val number = raw.replace(" ", "")
            val intent = Intent(Intent.ACTION_DIAL).apply {
                data = Uri.parse("tel:$number")
            }
            try {
                startActivity(intent)
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "Не вдалося відкрити телефон", Toast.LENGTH_SHORT).show()
            }
        }

        // Натиск на email або кнопку – відкриваємо email-клієнт
        val emailClick: (android.view.View) -> Unit = {
            val email = textEmail.text.toString()
            val intent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:$email")
                putExtra(Intent.EXTRA_SUBJECT, "Підтримка мобільного банку")
                putExtra(Intent.EXTRA_TEXT, "Добрий день! Описую свою проблему:\n")
            }
            try {
                startActivity(Intent.createChooser(intent, "Обрати поштовий клієнт"))
            } catch (e: ActivityNotFoundException) {
                Toast.makeText(this, "Не знайдено поштовий клієнт", Toast.LENGTH_SHORT).show()
            }
        }

        textEmail.setOnClickListener(emailClick)
        buttonWriteEmail.setOnClickListener(emailClick)
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
