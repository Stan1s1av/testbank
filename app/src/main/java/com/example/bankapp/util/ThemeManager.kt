package com.example.bankapp.util

import android.app.Activity
import android.content.Context
import android.view.View
import android.view.animation.AlphaAnimation
import androidx.appcompat.app.AppCompatDelegate

object ThemeManager {
    private const val PREFS_NAME = "app_theme_prefs"
    private const val KEY_THEME_MODE = "theme_mode"

    enum class ThemeMode(val value: Int) {
        LIGHT(AppCompatDelegate.MODE_NIGHT_NO),
        DARK(AppCompatDelegate.MODE_NIGHT_YES),
        SYSTEM(AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM)
    }

    fun applyTheme(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.value)
        AppCompatDelegate.setDefaultNightMode(mode)
    }

    fun setTheme(activity: Activity, mode: ThemeMode) {
        val prefs = activity.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putInt(KEY_THEME_MODE, mode.value).apply()

        // 🔹 Плавна анімація зміни теми
        val rootView = activity.window.decorView.findViewById<View>(android.R.id.content)
        val fadeOut = AlphaAnimation(1f, 0f).apply { duration = 150 }
        val fadeIn = AlphaAnimation(0f, 1f).apply { duration = 250 }

        fadeOut.setAnimationListener(object : android.view.animation.Animation.AnimationListener {
            override fun onAnimationStart(animation: android.view.animation.Animation?) {}
            override fun onAnimationRepeat(animation: android.view.animation.Animation?) {}
            override fun onAnimationEnd(animation: android.view.animation.Animation?) {
                AppCompatDelegate.setDefaultNightMode(mode.value)
                rootView.startAnimation(fadeIn)
            }
        })

        rootView.startAnimation(fadeOut)
    }

    fun getCurrentTheme(context: Context): ThemeMode {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val mode = prefs.getInt(KEY_THEME_MODE, ThemeMode.SYSTEM.value)
        return ThemeMode.values().first { it.value == mode }
    }
}
