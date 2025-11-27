package com.example.bankapp

import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.example.bankapp.data.BankDatabase
import com.example.bankapp.ExtraKeys
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

class TransferToCardAmountActivity : AppCompatActivity() {

    private var fromAccountId: Int = -1
    private var toAccountId: Int = -1
    private var fromBalance: Double = 0.0

    private lateinit var textRecipient: TextView
    private lateinit var textFromBalance: TextView
    private lateinit var inputAmountBig: TextView
    private lateinit var inputNote: TextInputEditText
    private lateinit var buttonSend: MaterialButton
    private var fromAccountType: String = "DEBIT"
    private var fromCreditLimit: Double = 0.0

    private val nf: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_transfer_to_card_amount)

        fromAccountId = intent.getIntExtra(ExtraKeys.FROM_ACCOUNT_ID, -1)
        toAccountId = intent.getIntExtra(ExtraKeys.TO_ACCOUNT_ID, -1)
        fromBalance = intent.getDoubleExtra(ExtraKeys.FROM_BALANCE, 0.0)
        val recipientShort = intent.getStringExtra(ExtraKeys.RECIPIENT_SHORT) ?: ""

        // Захист від некоректних даних
        if (fromAccountId == -1 || toAccountId == -1) {
            Toast.makeText(this, "Помилка даних переказу", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            title = null
        }
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        textRecipient = findViewById(R.id.textRecipient)
        textFromBalance = findViewById(R.id.textFromBalance)
        inputAmountBig = findViewById(R.id.inputAmountBig)
        inputNote = findViewById(R.id.inputNote)
        buttonSend = findViewById(R.id.buttonSend)

        textRecipient.text = recipientShort
        textFromBalance.text = "Баланс картки: ${nf.format(fromBalance)} ₴"
        inputAmountBig.text = "0 ₴"
        buttonSend.isEnabled = false
        buttonSend.setBackgroundColor(getColor(android.R.color.darker_gray))

        inputAmountBig.setOnClickListener { showAmountInput() }
        inputAmountBig.setOnLongClickListener {
            showAmountInput(); true
        }

        buttonSend.setOnClickListener {
            val amount = parseAmount(inputAmountBig.text.toString())
            if (amount == null || amount < 0.01 || amount > 99_999_999) {
                Toast.makeText(this, "Невірна сума", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (amount > fromBalance) {
                Toast.makeText(this, "Недостатньо коштів", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            lifecycleScope.launch {
                val db = BankDatabase.getDatabase(applicationContext)
                val res = withContext(Dispatchers.IO) {
                    db.performTransferByAccounts(fromAccountId, toAccountId, amount, inputNote.text?.toString())
                }
                if (res.isSuccess) {
                    Toast.makeText(this@TransferToCardAmountActivity, "Переказ виконано", Toast.LENGTH_SHORT).show()
                    finish() // назад до пошуку або головного меню
                } else {
                    Toast.makeText(this@TransferToCardAmountActivity, res.exceptionOrNull()?.message ?: "Помилка", Toast.LENGTH_LONG).show()
                }
            }
        }
        loadCurrentBalanceFromDb()
    }


    private fun loadCurrentBalanceFromDb() {
        if (fromAccountId <= 0) return

        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val accountDao = db.accountDao()
            val account = withContext(Dispatchers.IO) {
                accountDao.getAccountById(fromAccountId)
            }

            if (account != null) {
                fromAccountType = account.type
                fromCreditLimit = account.creditLimit ?: 0.0

                fromBalance = if (fromAccountType.equals("CREDIT", ignoreCase = true)) {
                    account.totalAvailable()
                } else {
                    account.balance
                }

                textFromBalance.text =
                    if (fromAccountType.equals("CREDIT", ignoreCase = true)) {
                        "Доступно: ${nf.format(fromBalance)} ₴ (ліміт ${nf.format(fromCreditLimit)} ₴)"
                    } else {
                        "Баланс картки: ${nf.format(fromBalance)} ₴"
                    }

                updateSendState()
            }
        }
    }


    private fun showAmountInput() {
        // невеликий діалог із TextInputEditText (numeric + decimals).
        val dialog = com.google.android.material.bottomsheet.BottomSheetDialog(this)
        val wrap = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setPadding(32, 32, 32, 32)
        }
        val edit = TextInputEditText(this).apply {
            hint = "0.00"
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
        }
        val btn = MaterialButton(this).apply { text = "Готово" }
        wrap.addView(edit)
        wrap.addView(btn)
        dialog.setContentView(wrap)
        btn.setOnClickListener {
            val amount = edit.text?.toString()?.trim()?.toDoubleOrNull()
            if (amount == null) {
                Toast.makeText(this, "Введіть суму", Toast.LENGTH_SHORT).show()
            } else {
                // Оновлюємо велике поле, валідуємо і вмикаємо кнопку
                inputAmountBig.text = "${nf.format(amount)} ₴"
                updateSendState()
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun updateSendState() {
        val amount = parseAmount(inputAmountBig.text.toString()) ?: 0.0
        val ok = amount in 0.01..99_999_999.0 && amount <= fromBalance
        buttonSend.isEnabled = ok
        buttonSend.setBackgroundColor(getColor(if (ok) android.R.color.holo_red_dark else android.R.color.darker_gray))
    }

    private fun parseAmount(text: String): Double? {
        val t = text.replace("₴", "").replace(" ", "").replace(",", ".").trim()
        val cleaned = text
            .replace(Regex("[^0-9,\\.]"), "")  // лишаємо тільки цифри, ',' і '.'
            .replace(",", ".")                 // кому міняємо на крапку
            .trim()

        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()
    }
}
