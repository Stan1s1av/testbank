package com.example.bankapp

import android.os.Bundle
import android.util.TypedValue
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.AttrRes
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import com.example.bankapp.data.BankDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.util.Locale

class TransactionDetailsActivity : BaseActivity() {

    private var accountId: Int = -1
    private var transactionId: Int = -1

    private lateinit var textCounterpartyLabel: TextView
    private lateinit var textCounterpartyName: TextView
    private lateinit var textOperationType: TextView
    private lateinit var textDateTime: TextView
    private lateinit var textAmount: TextView
    private lateinit var layoutNote: View
    private lateinit var textNote: TextView

    private val nf: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_transaction_details)

        accountId = intent.getIntExtra(ExtraKeys.ACCOUNT_ID, -1)
        transactionId = intent.getIntExtra(ExtraKeys.TRANSACTION_ID, -1)

        if (accountId == -1 || transactionId == -1) {
            Toast.makeText(this, "Помилка даних транзакції", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        val toolbar = findViewById<Toolbar>(R.id.toolbar)
        setSupportActionBar(toolbar)
        supportActionBar?.apply {
            setDisplayHomeAsUpEnabled(true)
            setHomeAsUpIndicator(R.drawable.ic_arrow_back)
            setDisplayShowTitleEnabled(false)
        }
        toolbar.setNavigationOnClickListener { onBackPressedDispatcher.onBackPressed() }

        textCounterpartyLabel = findViewById(R.id.textCounterpartyLabel)
        textCounterpartyName = findViewById(R.id.textCounterpartyName)
        textOperationType = findViewById(R.id.textOperationType)
        textDateTime = findViewById(R.id.textDateTime)
        textAmount = findViewById(R.id.textAmount)
        layoutNote = findViewById(R.id.layoutNote)
        textNote = findViewById(R.id.textNote)

        loadTransaction()
    }

    private fun loadTransaction() {
        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val txDao = db.transactionDao()
            val accountDao = db.accountDao()
            val userDao = db.userDao()

            val tx = withContext(Dispatchers.IO) { txDao.getById(transactionId) }
            if (tx == null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@TransactionDetailsActivity, "Транзакцію не знайдено", Toast.LENGTH_LONG).show()
                    finish()
                }
                return@launch
            }

            val isOutgoing = tx.fromAccountId == accountId
            val isIncoming = tx.toAccountId == accountId

            // Знаходимо контрагента
            val counterpartyAccountId = when {
                isOutgoing -> tx.toAccountId
                isIncoming -> tx.fromAccountId
                else -> null
            }

            var counterpartyName: String? = null
            if (counterpartyAccountId != null) {
                val counterpartyAccount = withContext(Dispatchers.IO) {
                    accountDao.getAccountById(counterpartyAccountId)
                }
                if (counterpartyAccount != null) {
                    val user = withContext(Dispatchers.IO) {
                        userDao.getUserById(counterpartyAccount.userId)
                    }
                    if (user != null) {
                        counterpartyName = "${user.lname} ${user.fname}"
                    }
                }
            }

            withContext(Dispatchers.Main) {
                // Хто
                if (isOutgoing) {
                    textCounterpartyLabel.text = "Отримувач"
                    textOperationType.text = "Переказ на картку"
                    textAmount.text = "- ${nf.format(tx.amount)} ₴"
                    textAmount.setTextColor(getColorFromAttr(R.attr.colorTransactionNegative))
                } else if (isIncoming) {
                    textCounterpartyLabel.text = "Відправник"
                    textOperationType.text = "Поповнення картки"
                    textAmount.text = "+ ${nf.format(tx.amount)} ₴"
                    textAmount.setTextColor(getColorFromAttr(R.attr.colorTransactionPositive))
                } else {
                    textCounterpartyLabel.text = "Сторона операції"
                    textOperationType.text = "Операція"
                    textAmount.text = "${nf.format(tx.amount)} ₴"
                }

                textCounterpartyName.text = counterpartyName ?: "Невідомо"

                // Дата/час — беремо як збережено в createdAt
                textDateTime.text = tx.createdAt

                // Коментар
                if (tx.note.isNullOrBlank()) {
                    layoutNote.visibility = View.GONE
                } else {
                    layoutNote.visibility = View.VISIBLE
                    textNote.text = tx.note
                }
            }
        }
    }

    private fun getColorFromAttr(@AttrRes attrRes: Int): Int {
        val typedValue = TypedValue()
        theme.resolveAttribute(attrRes, typedValue, true)
        return typedValue.data
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
