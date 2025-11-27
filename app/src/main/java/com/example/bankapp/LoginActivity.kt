package com.example.bankapp

import android.content.Intent
import android.os.Bundle
import android.util.Patterns
import android.widget.*
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.example.bankapp.data.BankDatabase
import com.example.bankapp.util.PasswordUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class LoginActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            setDisplayShowTitleEnabled(false)
        }

        val titleText = findViewById<TextView>(R.id.toolbar_title)
        titleText.text = "TestBank"

        // Елементи
        val emailEdit = findViewById<EditText>(R.id.editTextEmail)
        val passwordEdit = findViewById<EditText>(R.id.editTextPassword)
        val errorText = findViewById<TextView>(R.id.textError)
        val loginButton = findViewById<Button>(R.id.buttonLogin)

        loginButton.setOnClickListener {
            errorText.text = ""

            val email = emailEdit.text.toString().trim()
            val password = passwordEdit.text.toString().trim()

            // Перевірки
            when {
                email.isEmpty() || password.isEmpty() -> {
                    errorText.text = "Не всі поля заповнені"
                }
                !Patterns.EMAIL_ADDRESS.matcher(email).matches() || !email.endsWith("@gmail.com") -> {
                    errorText.text = "Перевірте правильність вводу пошти"
                }
                password.length < 8 || password.length > 32 -> {
                    errorText.text = "Пароль має бути мінімум 8 та максимум 32 символів"
                }
                else -> {
                    lifecycleScope.launch {
                        handleLogin(email, password, errorText)
                    }
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    private suspend fun handleLogin(email: String, password: String, errorText: TextView) =
        withContext(Dispatchers.IO) {
            val db = BankDatabase.getDatabase(applicationContext)
            val dao = db.userDao()
            val user = dao.getUserByEmail(email)

            withContext(Dispatchers.Main) {
                when {
                    user == null -> {
                        errorText.text = "Перевірте правильність вводу пошти"
                    }

                    user.access == 0 -> {
                        Toast.makeText(
                            this@LoginActivity,
                            "Ваш акаунт заблоковано, зверніться у відділення банку",
                            Toast.LENGTH_LONG
                        ).show()
                    }

                    else -> {
                        val hashedPassword = PasswordUtils.hashPassword(password)

                        if (user.password == hashedPassword) {
                            // ✅ Успішна авторизація
                            lifecycleScope.launch(Dispatchers.IO) {
                                dao.resetFailedAttempts(user.id)
                            }

                            // Зберігаємо ID користувача в SharedPreferences
                            val prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
                            prefs.edit().putInt("current_user_id", user.id).apply()

                            Toast.makeText(
                                this@LoginActivity,
                                "Авторизація успішна!",
                                Toast.LENGTH_SHORT
                            ).show()

                            // Перехід у головне меню (очищаємо стек, щоб не можна було повернутись кнопкою «Назад»)
                            val intent = Intent(this@LoginActivity, MainMenuActivity::class.java)
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                            // finish()
                        } else {
                            // ❌ Невдалий пароль
                            lifecycleScope.launch(Dispatchers.IO) {
                                dao.increaseFailedAttempts(user.id)
                            }

                            val updatedUser = dao.getUserByEmail(email)
                            val remaining = 4 - (updatedUser?.failedAttempts ?: 0)

                            if (remaining > 0) {
                                errorText.text =
                                    "Перевірте правильність вводу паролю. У вас є ще $remaining спроб(и)"
                            } else {
                                lifecycleScope.launch(Dispatchers.IO) {
                                    dao.blockUser(user.id)
                                }

                                Toast.makeText(
                                    this@LoginActivity,
                                    "Ваш акаунт заблоковано, зверніться у відділення банку",
                                    Toast.LENGTH_LONG
                                ).show()
                            }
                        }
                    }
                }
            }
        }

}
