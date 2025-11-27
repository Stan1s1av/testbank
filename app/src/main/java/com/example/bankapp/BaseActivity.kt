package com.example.bankapp

import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.bankapp.util.ThemeManager

/**
 * Базовий клас для всіх Activity у застосунку.
 * Автоматично застосовує тему (світлу/темну/системну)
 * перед ініціалізацією інтерфейсу.
 */
open class BaseActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemeManager.applyTheme(this)
        super.onCreate(savedInstanceState)
    }
}
