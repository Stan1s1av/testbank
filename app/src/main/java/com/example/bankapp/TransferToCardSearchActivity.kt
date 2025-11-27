package com.example.bankapp

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.TextView
import android.widget.Toast
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.example.bankapp.data.BankDatabase
import com.example.bankapp.model.Card
import com.example.bankapp.ExtraKeys
import com.google.android.material.card.MaterialCardView
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TransferToCardSearchActivity : AppCompatActivity() {

    private var fromAccountId: Int = -1
    private var fromBalance: Double = 0.0
    private lateinit var inputCard: TextInputEditText
    private lateinit var foundContainer: View
    private lateinit var foundUserName: TextView
    private lateinit var itemFoundUser: MaterialCardView
    private lateinit var foundUserAvatarLetter: TextView

    private var foundToCard: Card? = null
    private var foundToAccountId: Int? = null
    private var foundUserShortName: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_transfer_to_card_search)

        fromAccountId = intent.getIntExtra(ExtraKeys.FROM_ACCOUNT_ID, -1)
        fromBalance = intent.getDoubleExtra(ExtraKeys.FROM_BALANCE, 0.0)

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            title = null
        }
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        inputCard = findViewById(R.id.inputCardNumber)
        foundContainer = findViewById(R.id.foundContainer)
        foundUserName = findViewById(R.id.textFoundUserName)
        itemFoundUser = findViewById(R.id.itemFoundUser)
        foundUserAvatarLetter = findViewById(R.id.textAvatarLetter)

        inputCard.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { /* no-op */ }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) { /* no-op */ }
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val raw = s?.toString().orEmpty()
                val formatted = formatAsCard(raw)
                if (raw != formatted) {
                    inputCard.removeTextChangedListener(this)
                    inputCard.setText(formatted)
                    inputCard.setSelection(formatted.length)
                    inputCard.addTextChangedListener(this)
                }
                // Шукаємо, коли є щонайменше 16 цифр
                val digits = formatted.filter { it.isDigit() }
                if (digits.length >= 16) searchRecipient(formatted) else showFound(false)
            }
        })

        itemFoundUser.setOnClickListener {
            val toAccId = foundToAccountId
            val toCard = foundToCard
            if (toAccId == null || toCard == null) {
                Toast.makeText(this, "Не знайдено отримувача", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            val intent = android.content.Intent(this, TransferToCardAmountActivity::class.java).apply {
                putExtra(ExtraKeys.FROM_ACCOUNT_ID, fromAccountId)
                putExtra(ExtraKeys.TO_ACCOUNT_ID, toAccId)
                putExtra(ExtraKeys.RECIPIENT_SHORT, foundUserShortName)
                putExtra(ExtraKeys.FROM_BALANCE, fromBalance)
            }
            startActivity(intent)
        }
    }

    private fun showFound(visible: Boolean, name: String = "") {
        foundContainer.visibility = if (visible) View.VISIBLE else View.GONE
        if (visible) foundUserName.text = name
    }

    private fun formatAsCard(input: String): String {
        val d = input.filter { it.isDigit() }.take(16)
        return d.chunked(4).joinToString(" ")
    }

    private fun shortName(lname: String, fname: String): String {
        val initial = if (fname.isNotBlank()) "${fname.trim().first()}." else ""
        return "${lname.trim()} $initial"
    }

    private fun searchRecipient(cardNumber: String) {
        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val cardDao = db.cardDao()
            val accountDao = db.accountDao()
            val userDao = db.userDao()

            val card = withContext(Dispatchers.IO) { cardDao.getCardByNumber(cardNumber) }
            if (card == null) {
                showFound(false)
                foundToCard = null
                foundToAccountId = null
                return@launch
            }

            val acc = withContext(Dispatchers.IO) { accountDao.getAccountById(card.accountId) }
            if (acc == null) {
                showFound(false)
                return@launch
            }

            // 🔒 Забороняємо перекази НА депозитні рахунки
            if (acc.type.equals("DEPOSIT", ignoreCase = true)) {
                showFound(false)
                foundToCard = null
                foundToAccountId = null
                Toast.makeText(
                    this@TransferToCardSearchActivity,
                    "Перекази на депозитні картки недоступні.\nПоповнення депозиту відбувається лише при його відкритті.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            val user = withContext(Dispatchers.IO) { userDao.getUserById(acc.userId) }
            if (user == null) {
                showFound(false)
                return@launch
            }

            foundUserShortName = shortName(user.lname, user.fname)
            foundToCard = card
            foundToAccountId = acc.id
            val letter = user.lname.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "?"
            foundUserAvatarLetter.text = letter
            showFound(true, foundUserShortName)
        }
    }

}
