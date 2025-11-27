package com.example.bankapp

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SplashActivity : BaseActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        supportActionBar?.hide()

        val logo = findViewById<ImageView>(R.id.logoImage)

        // Початково робимо логотип прозорим
        logo.alpha = 0f

        // --- 1. Анімація появи (fade-in + рух вгору) ---
        val fadeIn = ObjectAnimator.ofFloat(logo, "alpha", 0f, 1f)
        fadeIn.duration = 1000

        // Рух логотипу вгору на 150 пікселів
        val moveUp = ObjectAnimator.ofFloat(logo, "translationY", 0f, -150f)
        moveUp.duration = 1000

        // Об’єднуємо анімації
        val animationSet = AnimatorSet()
        animationSet.playTogether(fadeIn, moveUp)
        animationSet.start()

        // --- 2. Після анімації затримка та перехід ---
        lifecycleScope.launch {
            delay(2500)
            startActivity(Intent(this@SplashActivity, StartActivity::class.java))
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()
        }
    }
}
