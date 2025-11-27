package com.example.bankapp

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.widget.Toolbar
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.bankapp.adapters.CardWithAccount
import com.example.bankapp.data.BankDatabase
import com.example.bankapp.model.Account
import com.example.bankapp.model.Card
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.button.MaterialButton
import com.google.android.material.radiobutton.MaterialRadioButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class CardDetailsActivity : BaseActivity() {

    private var cardId: Int = -1

    private lateinit var textCardNumber: TextView
    private lateinit var textExpire: TextView
    private lateinit var textCvvValue: TextView
    private lateinit var textCvvToggle: TextView
    private lateinit var textIban: TextView
    private lateinit var textCardType: TextView
    private lateinit var textAccountNumber: TextView
    private lateinit var textCurrency: TextView
    private lateinit var buttonCloseCard: MaterialButton

    // 🔹 Параметри депозиту (видимі тільки для DEPOSIT)
    private lateinit var textDepositHeader: TextView
    private lateinit var textDepositTerm: TextView
    private lateinit var textDepositRate: TextView
    private lateinit var textDepositDates: TextView
    private lateinit var textDepositAccrued: TextView

    private var realCvv: String = ""
    private var isCvvVisible = false

    private var currentCard: Card? = null
    private var currentAccount: Account? = null

    private val nf: NumberFormat by lazy {
        NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
            minimumFractionDigits = 2
            maximumFractionDigits = 2
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_card_details)

        cardId = intent.getIntExtra(ExtraKeys.CARD_ID, -1)
        if (cardId == -1) {
            Toast.makeText(this, "Помилка даних картки", Toast.LENGTH_LONG).show()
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

        textCardNumber = findViewById(R.id.textCardNumberValue)
        textExpire = findViewById(R.id.textExpireValue)
        textCvvValue = findViewById(R.id.textCvvValue)
        textCvvToggle = findViewById(R.id.textCvvToggle)
        textIban = findViewById(R.id.textIbanValue)
        textCardType = findViewById(R.id.textCardTypeValue)
        textAccountNumber = findViewById(R.id.textAccountNumberValue)
        textCurrency = findViewById(R.id.textCurrencyValue)
        buttonCloseCard = findViewById(R.id.buttonCloseCard)

        // 🔹 Депозитні поля
        textDepositHeader = findViewById(R.id.textDepositHeader)
        textDepositTerm = findViewById(R.id.textDepositTerm)
        textDepositRate = findViewById(R.id.textDepositRate)
        textDepositDates = findViewById(R.id.textDepositDates)
        textDepositAccrued = findViewById(R.id.textDepositAccrued)

        hideDepositSection()

        // копіювання номеру по довгому тапу
        textCardNumber.setOnLongClickListener {
            val value = textCardNumber.text.toString()
            copyToClipboard("Номер картки", value)
            true
        }

        // копіювання IBAN по довгому тапу
        textIban.setOnLongClickListener {
            val value = textIban.text.toString()
            if (value.isNotBlank()) {
                copyToClipboard("IBAN", value)
            }
            true
        }

        // показ/приховування CVV
        textCvvToggle.setOnClickListener { toggleCvvVisibility() }
        textCvvValue.setOnClickListener { toggleCvvVisibility() }

        // натискання на "Закрити картку / депозит"
        buttonCloseCard.setOnClickListener {
            val acc = currentAccount ?: return@setOnClickListener

            if (acc.type.equals("DEPOSIT", ignoreCase = true)) {
                showCloseDepositBottomSheet(acc)
            } else {
                onCloseCardClicked()
            }
        }

        loadCardData()
    }

    private fun loadCardData() {
        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val cardDao = db.cardDao()
            val accountDao = db.accountDao()

            val card = withContext(Dispatchers.IO) { cardDao.getCardById(cardId) }
            if (card == null) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@CardDetailsActivity,
                        "Картку не знайдено",
                        Toast.LENGTH_LONG
                    ).show()
                    finish()
                }
                return@launch
            }

            val account = withContext(Dispatchers.IO) {
                accountDao.getAccountById(card.accountId)
            }

            realCvv = card.cvv
            currentCard = card
            currentAccount = account

            withContext(Dispatchers.Main) {
                // номер картки (гарно з пробілами)
                textCardNumber.text = formatCardNumber(card.cardNumber)

                // термін дії
                textExpire.text = card.expire

                // CVV спочатку схований
                isCvvVisible = false
                textCvvValue.text = "•••"
                textCvvToggle.text = "Показати"

                // IBAN та інша інфа з рахунку
                textIban.text = account?.iban ?: "—"
                textAccountNumber.text = account?.accountNumber ?: "—"
                textCurrency.text = account?.currency ?: "UAH"

                // Тип рахунку (DEBIT/CREDIT/DEPOSIT) в людиночитному вигляді
                val accTypeLabel = when (account?.type?.uppercase()) {
                    "DEBIT" -> getString(R.string.card_type_debit)
                    "CREDIT" -> getString(R.string.card_type_credit)
                    "DEPOSIT" -> getString(R.string.card_type_deposit)
                    else -> account?.type ?: card.cardType
                }
                textCardType.text = accTypeLabel

                val acc = account

                if (acc != null && acc.type.equals("DEPOSIT", ignoreCase = true)) {
                    // Депозит: показуємо параметри та кнопку "Закрити депозит"
                    showDepositInfo(acc)
                    buttonCloseCard.visibility = if (!acc.isClosed) View.VISIBLE else View.GONE
                    buttonCloseCard.text = "Закрити депозит"
                } else {
                    // Звичайна картка: ховаємо блок депозиту
                    hideDepositSection()
                    val closable = acc != null &&
                            (acc.type.equals("DEBIT", true) ||
                                    acc.type.equals("CREDIT", true))
                    buttonCloseCard.visibility = if (closable) View.VISIBLE else View.GONE
                    buttonCloseCard.text = "Закрити картку"
                }
            }
        }
    }

    // --- ДЕПОЗИТНИЙ БЛОК -----------------------------------------------------

    private fun showDepositInfo(acc: Account) {
        textDepositHeader.visibility = View.VISIBLE
        textDepositTerm.visibility = View.VISIBLE
        textDepositRate.visibility = View.VISIBLE
        textDepositDates.visibility = View.VISIBLE
        textDepositAccrued.visibility = View.VISIBLE

        val months = acc.depositTermMonths ?: 0
        textDepositTerm.text = if (months > 0) {
            "Строк: $months міс."
        } else {
            "Строк: —"
        }

        val rate = acc.depositRate ?: 0.0
        textDepositRate.text = "Ставка: ${rate}% річних"

        val startText = formatShortDate(acc.depositStart)
        val maturityText = formatShortDate(acc.depositMaturity)
        textDepositDates.text = "Період: $startText — $maturityText"

        val interest = calcAccruedDepositInterest(acc)
        textDepositAccrued.text = "Нараховано відсотків: ${nf.format(interest)} ₴"
    }

    private fun hideDepositSection() {
        if (!::textDepositHeader.isInitialized) return
        textDepositHeader.visibility = View.GONE
        textDepositTerm.visibility = View.GONE
        textDepositRate.visibility = View.GONE
        textDepositDates.visibility = View.GONE
        textDepositAccrued.visibility = View.GONE
    }

    private fun formatShortDate(dateStr: String?): String {
        if (dateStr.isNullOrBlank()) return "-"
        return try {
            val sdfIn = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            val sdfOut = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())
            val d = sdfIn.parse(dateStr)
            if (d != null) sdfOut.format(d) else dateStr
        } catch (e: Exception) {
            dateStr
        }
    }

    /**
     * Нарахування відсотків ТІЛЬКИ за ПОВНІ дні, так само як у BankDatabase.closeDepositToTarget().
     *
     * interest = principal * rate% * (days / 365),
     * де days — ціла кількість днів між startDate і min(now, maturity).
     */
    private fun calcAccruedDepositInterest(acc: Account): Double {
        val principal = acc.initialDepositAmount ?: acc.balance
        val rate = acc.depositRate ?: 0.0
        val startStr = acc.depositStart ?: return 0.0

        if (principal <= 0.0 || rate <= 0.0) return 0.0

        return try {
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
            val startDate = sdf.parse(startStr) ?: return 0.0
            val now = Date()

            val maturityDate = acc.depositMaturity?.let { maturityStr ->
                try { sdf.parse(maturityStr) } catch (e: Exception) { null }
            }

            // Відсотки рахуємо до min(сьогодні, дата завершення), якщо вона є
            val endForInterest = if (maturityDate != null && maturityDate.before(now)) {
                maturityDate
            } else {
                now
            }

            val diffMs = (endForInterest.time - startDate.time).coerceAtLeast(0L)
            val days = diffMs / (1000L * 60L * 60L * 24L)  // ТІЛЬКИ ПОВНІ ДНІ

            if (days <= 0L) return 0.0

            val interest = principal * (rate / 100.0) * (days.toDouble() / 365.0)
            if (interest < 0.0) 0.0 else interest
        } catch (e: Exception) {
            0.0
        }
    }

    // --- ЗАГАЛЬНІ ФІЧІ КАРТКИ ------------------------------------------------

    private fun toggleCvvVisibility() {
        if (realCvv.isEmpty()) return

        isCvvVisible = !isCvvVisible
        if (isCvvVisible) {
            textCvvValue.text = realCvv
            textCvvToggle.text = "Сховати"
        } else {
            textCvvValue.text = "•••"
            textCvvToggle.text = "Показати"
        }
    }

    private fun copyToClipboard(label: String, value: String) {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        val clip = ClipData.newPlainText(label, value)
        clipboard.setPrimaryClip(clip)
        Toast.makeText(this, "$label скопійовано", Toast.LENGTH_SHORT).show()
    }

    private fun formatCardNumber(number: String): String {
        val d = number.filter { it.isDigit() }
        return d.chunked(4).joinToString(" ")
    }

    // натиснули "Закрити картку" (DEBIT/CREDIT)
    private fun onCloseCardClicked() {
        val account = currentAccount ?: return

        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val accountDao = db.accountDao()
            val cardDao = db.cardDao()

            // оновлюємо рахунок з БД
            val freshAccount = withContext(Dispatchers.IO) {
                accountDao.getAccountById(account.id)
            } ?: return@launch

            val balance = freshAccount.balance

            // якщо це CREDIT і баланс < 0 — ліміт використаний, не даємо закрити
            if (freshAccount.type.equals("CREDIT", true) && balance < 0.0) {
                Toast.makeText(
                    this@CardDetailsActivity,
                    "Неможливо закрити кредитну картку, поки використано кредитний ліміт. " +
                            "Погасіть заборгованість.",
                    Toast.LENGTH_LONG
                ).show()
                return@launch
            }

            val prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
            val userId = prefs.getInt("current_user_id", -1)
            if (userId == -1) {
                Toast.makeText(
                    this@CardDetailsActivity,
                    "Помилка авторизації",
                    Toast.LENGTH_SHORT
                ).show()
                return@launch
            }

            if (balance > 0.0) {
                // Є гроші → пропонуємо переказати на іншу свою DEBIT/CREDIT картку
                val targets: List<CardWithAccount> = withContext(Dispatchers.IO) {
                    val all = accountDao.getAccountsByUser(userId)
                    val otherAccounts = all.filter {
                        it.id != freshAccount.id &&
                                (it.type.equals("DEBIT", true) ||
                                        it.type.equals("CREDIT", true))
                    }
                    val list = mutableListOf<CardWithAccount>()
                    for (acc in otherAccounts) {
                        val firstCard = cardDao.getCardsByAccount(acc.id).firstOrNull()
                        if (firstCard != null) {
                            list.add(
                                CardWithAccount(
                                    card = firstCard,
                                    account = acc
                                )
                            )
                        }
                    }
                    list.toList()
                }

                if (targets.isEmpty()) {
                    Toast.makeText(
                        this@CardDetailsActivity,
                        "На цій картці є кошти, але немає іншої картки для переказу.\n" +
                                "Створіть нову картку або виведіть кошти.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }

                showSelectTargetAndClose(freshAccount, targets, balance)
            } else {
                // Баланс 0 → просто підтвердження
                showConfirmCloseWithoutBalance(freshAccount)
            }
        }
    }

    private fun showConfirmCloseWithoutBalance(account: Account) {
        AlertDialog.Builder(this)
            .setTitle("Закрити картку")
            .setMessage("Баланс 0 ₴. Закрити рахунок і видалити картку?")
            .setNegativeButton("Скасувати", null)
            .setPositiveButton("Закрити") { _, _ ->
                lifecycleScope.launch {
                    val db = BankDatabase.getDatabase(applicationContext)
                    val accountDao = db.accountDao()
                    val cardDao = db.cardDao()

                    withContext(Dispatchers.IO) {
                        cardDao.deleteCardsByAccount(account.id)
                        accountDao.deleteAccountById(account.id)
                    }

                    Toast.makeText(
                        this@CardDetailsActivity,
                        "Картку закрито",
                        Toast.LENGTH_SHORT
                    ).show()
                    finish()
                }
            }
            .show()
    }

    /**
     * BottomSheet з **списком карток** (RecyclerView) для закриття DEBIT/CREDIT.
     */
    private fun showSelectTargetAndClose(
        fromAccount: Account,
        targets: List<CardWithAccount>,
        balance: Double
    ) {
        val dialog = BottomSheetDialog(this, R.style.BottomSheetDialogTheme)
        val view = layoutInflater.inflate(R.layout.bottomsheet_select_target_card, null)

        val textAmountInfo = view.findViewById<TextView>(R.id.textAmountInfo)
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerTargetCards)
        val btnCancel = view.findViewById<MaterialButton>(R.id.buttonCancel)
        val btnOk = view.findViewById<MaterialButton>(R.id.buttonOk)

        textAmountInfo.text = "Сума до переказу: ${nf.format(balance)} ₴"

        var selectedIndex = 0

        val adapter = TargetCardAdapter(
            items = targets,
            onItemClick = { _, position ->
                selectedIndex = position
            }
        )

        recycler.layoutManager = LinearLayoutManager(this)
        recycler.adapter = adapter

        btnCancel.setOnClickListener { dialog.dismiss() }

        btnOk.setOnClickListener {
            val targetAccount = targets.getOrNull(selectedIndex)?.account
                ?: return@setOnClickListener

            lifecycleScope.launch {
                val db = BankDatabase.getDatabase(applicationContext)

                // 1) Переказуємо залишок
                val transferResult = withContext(Dispatchers.IO) {
                    db.performTransferByAccounts(
                        fromAccountId = fromAccount.id,
                        toAccountId = targetAccount.id,
                        amount = balance,
                        note = "Закриття картки"
                    )
                }

                if (transferResult.isSuccess) {
                    // 2) Видаляємо картку + рахунок
                    withContext(Dispatchers.IO) {
                        val accountDao = db.accountDao()
                        val cardDao = db.cardDao()
                        cardDao.deleteCardsByAccount(fromAccount.id)
                        accountDao.deleteAccountById(fromAccount.id)
                    }
                    Toast.makeText(
                        this@CardDetailsActivity,
                        "Залишок переказано, картку закрито",
                        Toast.LENGTH_LONG
                    ).show()
                    dialog.dismiss()
                    finish()
                } else {
                    Toast.makeText(
                        this@CardDetailsActivity,
                        transferResult.exceptionOrNull()?.message
                            ?: "Помилка при переказі коштів",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }

        dialog.setContentView(view)
        dialog.show()
    }

    // --- ЗАКРИТТЯ ДЕПОЗИТУ ---------------------------------------------------

    private fun showCloseDepositBottomSheet(depositAccount: Account) {
        val dialog = BottomSheetDialog(this, R.style.BottomSheetDialogTheme)
        val view = layoutInflater.inflate(R.layout.bottomsheet_select_target_card, null)
        dialog.setContentView(view)

        val textTitle = view.findViewById<TextView>(R.id.textTitle)
        val textAmountInfo = view.findViewById<TextView>(R.id.textAmountInfo)
        val recycler = view.findViewById<RecyclerView>(R.id.recyclerTargetCards)
        val buttonCancel = view.findViewById<MaterialButton>(R.id.buttonCancel)
        val buttonOk = view.findViewById<MaterialButton>(R.id.buttonOk)

        val principal = depositAccount.initialDepositAmount ?: depositAccount.balance
        val interest = calcAccruedDepositInterest(depositAccount)
        val total = principal + interest

        textTitle.text = "Куди вивести депозит?"
        textAmountInfo.text =
            "Сума до переказу: ${nf.format(total)} ₴ (у т.ч. відсотки ${nf.format(interest)} ₴)"

        recycler.layoutManager = LinearLayoutManager(this)

        var targets: List<CardWithAccount> = emptyList()
        var selectedIndex = 0

        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val items = withContext(Dispatchers.IO) {
                val accDao = db.accountDao()
                val cardDao = db.cardDao()
                val allAcc = accDao.getAccountsByUser(depositAccount.userId)
                val otherAcc = allAcc.filter {
                    it.id != depositAccount.id &&
                            !it.type.equals("DEPOSIT", ignoreCase = true) &&
                            !it.isClosed
                }
                val list = mutableListOf<CardWithAccount>()
                for (acc in otherAcc) {
                    val firstCard = cardDao.getCardsByAccount(acc.id).firstOrNull()
                    if (firstCard != null) {
                        list.add(CardWithAccount(card = firstCard, account = acc))
                    }
                }
                list.toList()
            }

            if (items.isEmpty()) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(
                        this@CardDetailsActivity,
                        "Немає іншої картки для зарахування депозиту.\nСтворіть нову картку.",
                        Toast.LENGTH_LONG
                    ).show()
                    dialog.dismiss()
                }
                return@launch
            }

            targets = items

            val adapter = TargetCardAdapter(
                items = targets,
                onItemClick = { _, position ->
                    selectedIndex = position
                }
            )
            recycler.adapter = adapter
        }

        buttonCancel.setOnClickListener { dialog.dismiss() }

        buttonOk.setOnClickListener {
            val targetAccount = targets.getOrNull(selectedIndex)?.account
            if (targetAccount == null) {
                Toast.makeText(this, "Оберіть картку для зарахування", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            dialog.dismiss()
            closeDepositToTarget(depositAccount, targetAccount)
        }

        dialog.show()
    }

    /**
     * Закриваємо депозит через BankDatabase.closeDepositToTarget()
     *  - там рахується principal + interest (за ПОВНІ дні),
     *  - депозит позначається isClosed = true, balance = 0,
     *  - створюється запис у Transaction.
     *  Після цього МИ додатково:
     *  - видаляємо картку депозиту з CardDao, щоб вона зникла з каруселі.
     */
    private fun closeDepositToTarget(depositAccount: Account, targetAccount: Account) {
        lifecycleScope.launch {
            val db = BankDatabase.getDatabase(applicationContext)
            val result = withContext(Dispatchers.IO) {
                db.closeDepositToTarget(depositAccount.id, targetAccount.id)
            }

            if (result.isSuccess) {
                // 🧹 Видаляємо карту депозиту (рахунок залишається для історії транзакцій)
                withContext(Dispatchers.IO) {
                    val cardDao = db.cardDao()
                    cardDao.deleteCardsByAccount(depositAccount.id)
                }

                Toast.makeText(
                    this@CardDetailsActivity,
                    "Депозит закрито, кошти зараховано",
                    Toast.LENGTH_LONG
                ).show()
                finish()
            } else {
                Toast.makeText(
                    this@CardDetailsActivity,
                    result.exceptionOrNull()?.message ?: "Помилка при закритті депозиту",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    // --- ADAPTER для списку карток у bottom sheet ----------------------------

    private class TargetCardAdapter(
        private val items: List<CardWithAccount>,
        private val onItemClick: (CardWithAccount, Int) -> Unit
    ) : RecyclerView.Adapter<TargetCardAdapter.TargetCardViewHolder>() {

        private var selectedIndex: Int = 0

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TargetCardViewHolder {
            val v = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_target_card, parent, false)
            return TargetCardViewHolder(v)
        }

        override fun onBindViewHolder(holder: TargetCardViewHolder, position: Int) {
            val item = items[position]
            holder.bind(item, position == selectedIndex)

            holder.itemView.setOnClickListener {
                val adapterPos = holder.bindingAdapterPosition
                if (adapterPos == RecyclerView.NO_POSITION) return@setOnClickListener

                val clickedItem = items[adapterPos]

                val oldSelected = selectedIndex
                selectedIndex = adapterPos

                if (oldSelected != RecyclerView.NO_POSITION && oldSelected != adapterPos) {
                    notifyItemChanged(oldSelected)
                }
                notifyItemChanged(adapterPos)

                onItemClick(clickedItem, adapterPos)
            }
        }

        override fun getItemCount(): Int = items.size

        class TargetCardViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {

            private val nf: NumberFormat =
                NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
                    minimumFractionDigits = 2
                    maximumFractionDigits = 2
                }

            private val textTitle: TextView = itemView.findViewById(R.id.textCardTitle)
            private val textSubtitle: TextView = itemView.findViewById(R.id.textCardSubtitle)
            private val radio: MaterialRadioButton? =
                itemView.findViewById(R.id.radioSelected)

            fun bind(cwa: CardWithAccount, isSelected: Boolean) {
                val acc = cwa.account
                val card = cwa.card

                val masked = maskCardNumber(card.cardNumber)

                val typeLabel = when {
                    acc.isCredit() ->
                        itemView.context.getString(R.string.card_type_credit)
                    acc.type.equals("DEBIT", ignoreCase = true) ->
                        itemView.context.getString(R.string.card_type_debit)
                    acc.type.equals("DEPOSIT", ignoreCase = true) ->
                        itemView.context.getString(R.string.card_type_deposit)
                    else -> acc.type
                }

                val balanceStr = nf.format(acc.balance) + " ₴"

                val subtitle = if (acc.isCredit()) {
                    val totalWithCredit = acc.totalAvailable()
                    "$typeLabel • Баланс: $balanceStr (з кредитними: ${nf.format(totalWithCredit)} ₴)"
                } else {
                    "$typeLabel • Баланс: $balanceStr"
                }

                textTitle.text = masked
                textSubtitle.text = subtitle

                radio?.isChecked = isSelected
                itemView.isSelected = isSelected
            }

            private fun maskCardNumber(number: String): String {
                val digits = number.filter { it.isDigit() }
                return if (digits.length >= 8) {
                    "${digits.take(4)} **** **** ${digits.takeLast(4)}"
                } else number
            }
        }
    }

    private val Int.dp: Int
        get() = (this * resources.displayMetrics.density).toInt()

    override fun onSupportNavigateUp(): Boolean {
        onBackPressedDispatcher.onBackPressed()
        return true
    }
}
