package com.example.bankapp

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.bankapp.adapters.TransactionAdapter
import com.example.bankapp.data.BankDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AllTransactionsActivity : BaseActivity() {

    private var accountId: Int = -1

    private lateinit var recycler: androidx.recyclerview.widget.RecyclerView
    private lateinit var textEmpty: TextView
    private lateinit var adapterTx: TransactionAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_all_transactions)

        accountId = intent.getIntExtra(ExtraKeys.ACCOUNT_ID, -1)
        if (accountId == -1) {
            Toast.makeText(this, "Помилка даних рахунку", Toast.LENGTH_LONG).show()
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

        recycler = findViewById(R.id.recyclerAllTransactions)
        textEmpty = findViewById(R.id.textEmptyAllTransactions)

        adapterTx = TransactionAdapter(
            onItemClick = { tx ->
                val intent = Intent(this, TransactionDetailsActivity::class.java).apply {
                    putExtra(ExtraKeys.ACCOUNT_ID, accountId)
                    putExtra(ExtraKeys.TRANSACTION_ID, tx.id)
                }
                startActivity(intent)
            }
        )
        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapterTx

        loadAllTransactions()
    }

    private fun loadAllTransactions() {
        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val txDao = db.transactionDao()
            val txs = withContext(Dispatchers.IO) {
                txDao.getByAccount(accountId)
            }

            withContext(Dispatchers.Main) {
                adapterTx.updateForAccount(accountId, txs)
                val empty = txs.isEmpty()
                textEmpty.visibility = if (empty) View.VISIBLE else View.GONE
                recycler.visibility = if (empty) View.GONE else View.VISIBLE
            }
        }
    }

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
