package com.example.bankapp

import android.content.Intent
import android.database.sqlite.SQLiteConstraintException
import android.os.Bundle
import android.util.Patterns
import android.widget.*
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.example.bankapp.data.BankDatabase
import com.example.bankapp.model.BankUser
import com.example.bankapp.model.Account
import com.example.bankapp.model.Card
import com.example.bankapp.util.IbanGenerator
import com.example.bankapp.util.PasswordUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class RegisterActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)

        // Toolbar
        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            setDisplayShowTitleEnabled(false)
        }

        // Елементи
        val surnameEdit = findViewById<EditText>(R.id.editTextSurname)
        val nameEdit = findViewById<EditText>(R.id.editTextName)
        val patronymicEdit = findViewById<EditText>(R.id.editTextPatronymic)
        val emailEdit = findViewById<EditText>(R.id.editTextEmail)
        val passwordEdit = findViewById<EditText>(R.id.editTextPassword)
        val emailError = findViewById<TextView>(R.id.textEmailError)
        val passwordError = findViewById<TextView>(R.id.textPasswordError)
        val incompleteError = findViewById<TextView>(R.id.textIncompleteError)
        val registerButton = findViewById<Button>(R.id.buttonRegister)

        registerButton.setOnClickListener {
            emailError.text = ""
            passwordError.text = ""
            incompleteError.text = ""

            val surname = surnameEdit.text.toString().trim()
            val name = nameEdit.text.toString().trim()
            val patronymic = patronymicEdit.text.toString().trim()
            val email = emailEdit.text.toString().trim()
            val password = passwordEdit.text.toString().trim()

            var valid = true

            if (!Patterns.EMAIL_ADDRESS.matcher(email).matches() || !email.endsWith("@gmail.com")) {
                emailError.text = "Неправильно вказана пошта, приклад вводу: example@gmail.com"
                valid = false
            }

            if (password.length < 8 || password.length > 32) {
                passwordError.text = "Пароль має бути мінімум 8 та максимум 32 символів"
                valid = false
            }

            if (surname.isEmpty() || name.isEmpty() || patronymic.isEmpty() ||
                email.isEmpty() || password.isEmpty()) {
                incompleteError.text = "Не всі поля заповнені"
                valid = false
            }

            if (valid) {
                lifecycleScope.launch {
                    val result = saveToDatabase(surname, name, patronymic, email, password)
                    withContext(Dispatchers.Main) {
                        when (result) {
                            "exists" -> emailError.text = "Користувач із такою поштою вже існує!"
                            "success" -> {
                                Toast.makeText(
                                    this@RegisterActivity,
                                    "Успішна реєстрація! Тепер можете увійти",
                                    Toast.LENGTH_LONG
                                ).show()
                                startActivity(Intent(this@RegisterActivity, StartActivity::class.java))
                                finish()
                            }
                            else -> Toast.makeText(
                                this@RegisterActivity,
                                "Сталася помилка при збереженні. Спробуйте ще раз.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }

    private suspend fun saveToDatabase(
        surname: String,
        name: String,
        patronymic: String,
        email: String,
        password: String
    ): String = withContext(Dispatchers.IO) {
        try {
            val db = BankDatabase.getDatabase(applicationContext)
            val userDao = db.userDao()
            val accountDao = db.accountDao()
            val cardDao = db.cardDao()

            // Перевірка унікальності пошти
            if (userDao.countByEmail(email) > 0) return@withContext "exists"

            // Створення користувача
            val hashedPassword = PasswordUtils.hashPassword(password)
            val user = BankUser(
                lname = surname,
                fname = name,
                sname = patronymic,
                mail = email,
                password = hashedPassword,
                access = 1
            )
            val newUserId = userDao.insertUser(user).toInt()

            // Створення дефолтного DEBIT-рахунку
            val bankCode = "260000"
            val accountNumber = IbanGenerator.randomAccountNumber()
            val iban = IbanGenerator.generateIban(bankCode, accountNumber)

            val account = Account(
                userId = newUserId,
                iban = iban,
                accountNumber = accountNumber,
                bankCode = bankCode,
                type = "DEBIT",
                balance = 0.0,
                currency = "UAH"
            )
            val accountId = accountDao.insertAccount(account).toInt()

            // Створення банківської картки (основної)
            val card = Card(
                accountId = accountId,
                cardNumber = IbanGenerator.randomCardNumber("8888"),
                expire = Card.generateExpiryDate(),  // Поточна дата + 5 років
                cvv = Card.generateCvv(),
                cardType = "VISA",
                isPrimary = 1
            )
            cardDao.insertCard(card)

            return@withContext "success"
        } catch (e: SQLiteConstraintException) {
            return@withContext "exists"
        } catch (e: Exception) {
            e.printStackTrace()
            return@withContext "error"
        }
    }

}
