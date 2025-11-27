    package com.example.bankapp
    
    import android.content.Intent
    import android.os.Bundle
    import android.view.LayoutInflater
    import android.view.View
    import android.widget.*
    import androidx.activity.OnBackPressedCallback
    import androidx.appcompat.widget.Toolbar
    import androidx.lifecycle.lifecycleScope
    import androidx.viewpager2.widget.ViewPager2
    import com.example.bankapp.adapters.CardPagerAdapter
    import com.example.bankapp.adapters.CardWithAccount
    import com.example.bankapp.data.BankDatabase
    import com.example.bankapp.model.Account
    import com.example.bankapp.model.Card
    import com.example.bankapp.util.IbanGenerator
    import android.widget.ArrayAdapter
    import com.example.bankapp.ExtraKeys
    import com.example.bankapp.adapters.TransactionAdapter
    import com.google.android.material.bottomsheet.BottomSheetDialog
    import com.google.android.material.button.MaterialButton
    import com.google.android.material.slider.Slider
    import com.google.android.material.textfield.TextInputEditText
    import com.tbuonomo.viewpagerdotsindicator.WormDotsIndicator
    import kotlinx.coroutines.Dispatchers
    import kotlinx.coroutines.launch
    import kotlinx.coroutines.withContext
    import java.text.NumberFormat
    import java.util.Locale
    import java.text.SimpleDateFormat
    import java.util.Calendar
    import java.util.Date
    import kotlin.math.abs
    import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
    import com.example.bankapp.adapters.TargetAccountAdapter
    import com.example.bankapp.adapters.TargetAccountItem
    
    
    
    class MainMenuActivity : BaseActivity() {
    
        private lateinit var viewPager: ViewPager2
        private lateinit var swipeRefresh: SwipeRefreshLayout
        private lateinit var dots: WormDotsIndicator
        private lateinit var dotsHost: FrameLayout
        private lateinit var dotsContainer: LinearLayout
        private lateinit var dotWorm: View
        private var totalPages: Int = 0
        private var currentPage: Int = 0
        private lateinit var balanceContainer: LinearLayout
        private lateinit var textBalanceMain: TextView
        private lateinit var textBalanceDetails: TextView
        private lateinit var adapter: CardPagerAdapter
        private lateinit var recyclerTransactions: androidx.recyclerview.widget.RecyclerView
        private lateinit var textEmptyTransactions: TextView
        private lateinit var buttonAllTransactions: TextView
        private lateinit var transactionsAdapter: TransactionAdapter
        private var currentAccountIdForHistory: Int? = null
        private var selectedSourceItem: TargetAccountItem? = null
    
    
    
        private val numberFormatter: NumberFormat by lazy {
            NumberFormat.getNumberInstance(Locale("uk", "UA")).apply {
                maximumFractionDigits = 2
                minimumFractionDigits = 2
            }
        }
    
        override fun onCreate(savedInstanceState: Bundle?) {
            super.onCreate(savedInstanceState)
            setContentView(R.layout.activity_main_menu)
    
            // Toolbar
            val toolbar = findViewById<Toolbar>(R.id.toolbar)
            setSupportActionBar(toolbar)
            supportActionBar?.setDisplayShowTitleEnabled(false)
    
            // UI refs
            balanceContainer = findViewById(R.id.balanceContainer)
            textBalanceMain = findViewById(R.id.textBalanceMain)
            textBalanceDetails = findViewById(R.id.textBalanceDetails)
            viewPager = findViewById(R.id.viewPagerCards)
            dots = findViewById(R.id.dotsIndicator)
            dotsHost = findViewById(R.id.dotsHost)
            dotsContainer = findViewById(R.id.dotsContainer)
            dotWorm = findViewById(R.id.dotWorm)
    
            // Кнопка налаштувань
            val settingsButton = findViewById<ImageButton>(R.id.buttonSettings)
            settingsButton.setOnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
            settingsButton.setOnLongClickListener {
                Toast.makeText(this, "Налаштування", Toast.LENGTH_SHORT).show(); true
            }
    
            // Кнопки дій (поки-заглушки)
            /* findViewById<Button>(R.id.buttonTransfer).setOnClickListener {
                Toast.makeText(this, "Переказ коштів (в розробці)", Toast.LENGTH_SHORT).show()
            } */
    
            findViewById<Button>(R.id.buttonTransfer).setOnClickListener {
                val selected = currentSelectedCardWithAccount()
                if (selected == null) {
                    Toast.makeText(this, "Оберіть картку для переказу", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
    
                val acc = selected.account
    
                // Забороняємо звичайні перекази з депозитної картки
                if (acc.type.equals("DEPOSIT", ignoreCase = true)) {
                    Toast.makeText(
                        this,
                        "Для депозитної картки перекази недоступні. Використайте закриття депозиту.",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }
    
                // Для кредитної беремо доступну суми з урахуванням ліміту,
                // для інших – просто баланс
                val fromBalance = if (acc.type.equals("CREDIT", ignoreCase = true)) {
                    // якщо є acc.isCredit() / totalAvailable(), краще так:
                    // acc.totalAvailable()
                    acc.totalAvailable()
                } else {
                    acc.balance
                }
    
                val fromAccountId = acc.id
                val fromCardMasked = maskCardNumber(selected.card.cardNumber)
    
                val intent = Intent(this, TransferToCardSearchActivity::class.java).apply {
                    putExtra(ExtraKeys.FROM_ACCOUNT_ID, fromAccountId)
                    putExtra(ExtraKeys.FROM_CARD_MASKED, fromCardMasked)
                    putExtra(ExtraKeys.FROM_CURRENCY, acc.currency)
                    putExtra(ExtraKeys.FROM_BALANCE, fromBalance)
                }
                startActivity(intent)
            }
    
    
            /*findViewById<Button>(R.id.buttonSupport).setOnClickListener {
                Toast.makeText(this, "Зв’язок зі службою підтримки", Toast.LENGTH_SHORT).show()
            }*/

            findViewById<Button>(R.id.buttonSupport).setOnClickListener {
                val intent = Intent(this, SupportActivity::class.java)
                startActivity(intent)
            }


            // Назад — вихід
            onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() = finishAffinity()
            })
    
            // Pager карток
            viewPager.setPadding(60, 0, 60, 0)
            viewPager.clipToPadding = false
            viewPager.clipChildren = false
            viewPager.offscreenPageLimit = 3
            viewPager.setPageTransformer { page, position ->
                val absPos = abs(position)
                page.translationX = -position * page.width * 0.12f
                page.scaleY = 1 - (0.3f * absPos)
                page.scaleX = 1 - (0.3f * absPos)
                page.alpha = 1 - (0.8f * absPos)
                page.translationZ = -absPos
            }
    
            // Оновлення балансу та індикатора при зміні сторінки
            viewPager.registerOnPageChangeCallback(object : ViewPager2.OnPageChangeCallback() {
    
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    currentPage = position  // фікс поточної сторінки
    
                    val cwa = adapter.getCardWithAccount(position)
                    if (cwa == null) {
                        // Сторінка “Відкрити картку”
                        balanceContainer.visibility = View.GONE
                        textEmptyTransactions.visibility = View.GONE
                        recyclerTransactions.visibility = View.GONE
                        buttonAllTransactions.visibility = View.GONE
                        currentAccountIdForHistory = null
                    } else {
                        balanceContainer.visibility = View.VISIBLE
                        showBalanceForAccount(cwa.account)
    
                        buttonAllTransactions.visibility = View.VISIBLE //
                        loadRecentTransactionsForAccount(cwa.account.id)
                    }
    
    
    
                    if (dotsHost.visibility == View.VISIBLE) {
                        updateDots(dotsContainer, totalPages, position)
                        positionWorm(position)
                    }
                }
    
                override fun onPageScrolled(position: Int, positionOffset: Float, positionOffsetPixels: Int) {
                    super.onPageScrolled(position, positionOffset, positionOffsetPixels)
                    if (dotsHost.visibility != View.VISIBLE || dotsContainer.childCount == 0) return
    
                    val windowSize = dotsContainer.childCount
                    val half = windowSize / 2
                    var start = position - half
                    start = start.coerceIn(0, totalPages - windowSize)
    
                    val i = (position - start).coerceIn(0, windowSize - 1)
                    val iNext = (i + 1).coerceIn(0, windowSize - 1)
    
                    val vStart = dotsContainer.getChildAt(i)
                    val vEnd   = dotsContainer.getChildAt(iNext)
    
                    val containerLeft = dotsContainer.left
    
                    // Центри активної та наступної крапок
                    val r  = vStart.width / 2f
                    val c1 = (vStart.left + containerLeft) + r
                    val c2 = (vEnd.left   + containerLeft) + r
                    val d  = (c2 - c1).toFloat()
    
                    val lp = dotWorm.layoutParams as FrameLayout.LayoutParams
    
    
                    if (positionOffset <= 0.5f) {
                        val t = positionOffset / 0.5f
                        val width = (2f * r) + d * t
                        lp.width = width.toInt()
                        lp.height = (2f * r).toInt()
                        lp.leftMargin = (c1 - r).toInt()
                        lp.marginStart = lp.leftMargin
                    } else {
                        val t = (positionOffset - 0.5f) / 0.5f
                        val width = (2f * r) + d * (1f - t)
                        lp.width = width.toInt()
                        lp.height = (2f * r).toInt()
                        val rightEdge = (c2 + r)
                        lp.leftMargin = (rightEdge - width).toInt()
                        lp.marginStart = lp.leftMargin
                    }
    
                    dotWorm.layoutParams = lp
                    dotWorm.requestLayout()
                }
    
                override fun onPageScrollStateChanged(state: Int) {
                    super.onPageScrollStateChanged(state)
    
                    if (::swipeRefresh.isInitialized) {
                        swipeRefresh.isEnabled = (state == ViewPager2.SCROLL_STATE_IDLE)
                    }
                }
    
            })
    
            // первинне завантаження
            reloadAccountsAndCards()
    
            // Історія транзакцій (короткий список)
            recyclerTransactions = findViewById(R.id.recyclerTransactions)
            textEmptyTransactions = findViewById(R.id.textEmptyTransactions)
            buttonAllTransactions = findViewById(R.id.buttonAllTransactions)
    
            buttonAllTransactions.setOnClickListener {
                val accId = currentAccountIdForHistory ?: return@setOnClickListener
    
                val intent = Intent(this, AllTransactionsActivity::class.java).apply {
                    putExtra(ExtraKeys.ACCOUNT_ID, accId)
                }
                startActivity(intent)
            }
    
    
            transactionsAdapter = TransactionAdapter(
                onItemClick = { tx ->
                    val accId = currentAccountIdForHistory ?: return@TransactionAdapter
                    val intent = Intent(this, TransactionDetailsActivity::class.java).apply {
                        putExtra(ExtraKeys.ACCOUNT_ID, accId)
                        putExtra(ExtraKeys.TRANSACTION_ID, tx.id)
                    }
                    startActivity(intent)
                }
            )
            recyclerTransactions.apply {
                layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this@MainMenuActivity)
                adapter = transactionsAdapter
                isNestedScrollingEnabled = false
            }
    
            swipeRefresh = findViewById(R.id.swipeRefresh)
    
            swipeRefresh.setOnRefreshListener {
                reloadAccountsAndCards(keepCurrentPosition = true)
            }
    
    
        }
    
        private fun currentSelectedCardWithAccount(): CardWithAccount? {
            if (!::adapter.isInitialized) return null
            val pos = viewPager.currentItem
            return adapter.getCardWithAccount(pos) // null, якщо сторінка “Відкрити картку”
        }
        private fun maskCardNumber(number: String): String {
            val digits = number.filter { it.isDigit() }
            return if (digits.length >= 8) {
                "${digits.take(4)} **** **** ${digits.takeLast(4)}"
            } else number
        }
    
    
        private fun reloadAccountsAndCards(keepCurrentPosition: Boolean = false) {
            loadUserAccountsAndCards(keepCurrentPosition)
        }
    
        private fun loadUserAccountsAndCards(keepCurrentPosition: Boolean) {
            val prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
            val userId = prefs.getInt("current_user_id", -1)
            if (userId == -1) {
                startActivity(Intent(this, StartActivity::class.java))
                finish()
                return
            }
    
            // 🔹 Запам’ятовуємо поточну сторінку ViewPager
            val prevPage = if (keepCurrentPosition && ::adapter.isInitialized) {
                viewPager.currentItem
            } else {
                0
            }
    
            lifecycleScope.launch {
                val db = BankDatabase.getDatabase(applicationContext)
                val accountDao = db.accountDao()
                val cardDao = db.cardDao()
    
                val accounts = withContext(Dispatchers.IO) { accountDao.getAccountsByUser(userId) }
    
                val items: List<CardWithAccount> = withContext(Dispatchers.IO) {
                    accounts.flatMap { acc ->
                        cardDao.getCardsByAccount(acc.id).map { card ->
                            CardWithAccount(card = card, account = acc)
                        }
                    }
                }
    
                withContext(Dispatchers.Main) {
                    adapter = CardPagerAdapter(
                        items,
                        onAddCardClick = { showOpenAccountBottomSheet() },
                        onCardClick = { cwa ->
                            val intent = Intent(this@MainMenuActivity, CardDetailsActivity::class.java).apply {
                                putExtra(ExtraKeys.CARD_ID, cwa.card.id)
                            }
                            startActivity(intent)
                        }
                    )
                    viewPager.adapter = adapter
    
                    totalPages = adapter.itemCount // картки + 1 ("Відкрити картку")
    
                    val targetPage = if (totalPages > 0) {
                        prevPage.coerceIn(0, totalPages - 1)
                    } else {
                        0
                    }
                    currentPage = targetPage
    
                    if (totalPages <= 5) {
                        dotsHost.visibility = View.GONE
                        dots.visibility = View.VISIBLE
                        dots.attachTo(viewPager)
                    } else {
                        dots.visibility = View.GONE
                        dotsHost.visibility = View.VISIBLE
                        setupDots(dotsContainer, totalPages)
                        updateDots(dotsContainer, totalPages, targetPage)
                        positionWorm(targetPage)
                    }
    
                    if (totalPages > 0) {
                        viewPager.setCurrentItem(targetPage, false)
                    }
    
                    val cwa = adapter.getCardWithAccount(targetPage)
                    if (cwa != null) {
                        balanceContainer.visibility = View.VISIBLE
                        showBalanceForAccount(cwa.account)
                        loadRecentTransactionsForAccount(cwa.account.id)
                    } else {
                        balanceContainer.visibility = View.GONE
                        currentAccountIdForHistory = null
                        if (::textEmptyTransactions.isInitialized && ::recyclerTransactions.isInitialized) {
                            textEmptyTransactions.visibility = View.GONE
                            recyclerTransactions.visibility = View.GONE
                        }
                    }
    
                    if (::swipeRefresh.isInitialized) {
                        swipeRefresh.isRefreshing = false
                    }
                }
            }
        }
    
    
        /** Створює (до 5) крапок у контейнері + кліки по точках */
        private fun setupDots(container: LinearLayout, totalPages: Int) {
            container.removeAllViews()
            val windowSize = minOf(totalPages, 5)
            repeat(windowSize) {
                val v = View(this)
                val lp = LinearLayout.LayoutParams(
                    resources.getDimensionPixelSize(R.dimen.dot_size),
                    resources.getDimensionPixelSize(R.dimen.dot_size)
                )
                val space = resources.getDimensionPixelSize(R.dimen.dot_spacing)
                lp.leftMargin = space
                lp.rightMargin = space
                v.layoutParams = lp
                v.setBackgroundResource(R.drawable.dot_inactive)
                container.addView(v)
            }
        }
    
        /** Зсуває “вікно” індикатора, підсвічує активну точку та навішує кліки */
        private fun updateDots(container: LinearLayout, totalPages: Int, currentPage: Int) {
            if (totalPages == 0 || container.childCount == 0) return
    
            val windowSize = container.childCount
            val half = windowSize / 2
            var start = currentPage - half
            start = start.coerceIn(0, totalPages - windowSize)
            val activeIndex = currentPage - start
    
            for (i in 0 until windowSize) {
                val dot = container.getChildAt(i)
                dot.alpha = if (i == activeIndex) 1f else 0.6f
                val pageIndex = start + i
                dot.setOnClickListener {
                    viewPager.setCurrentItem(pageIndex, true)
                }
                dot.tag = pageIndex
            }
        }
        private fun positionWorm(currentPage: Int) {
            if (dotsContainer.childCount == 0) return
            val windowSize = dotsContainer.childCount
            val half = windowSize / 2
            var start = currentPage - half
            start = start.coerceIn(0, totalPages - windowSize)
            val localIndex = (currentPage - start).coerceIn(0, windowSize - 1)
            val child = dotsContainer.getChildAt(localIndex)
    
            dotsHost.post {
                val containerLeft = dotsContainer.left
                val lp = dotWorm.layoutParams as FrameLayout.LayoutParams
                lp.width = child.width
                lp.height = child.height
                lp.leftMargin = child.left + containerLeft
                lp.marginStart = lp.leftMargin
                dotWorm.layoutParams = lp
                dotWorm.requestLayout()
            }
        }
    
        /** Bottom sheet “Відкрити картку/рахунок”. */
        private fun showOpenAccountBottomSheet() {
            val dialog = BottomSheetDialog(this, R.style.BottomSheetDialogTheme)
            val view = layoutInflater.inflate(R.layout.bottomsheet_open_account, null)
            dialog.setContentView(view)
    
            val groupType = view.findViewById<RadioGroup>(R.id.groupType)
            val rbDebit = view.findViewById<RadioButton>(R.id.rbDebit)
            val rbCredit = view.findViewById<RadioButton>(R.id.rbCredit)
            val rbDeposit = view.findViewById<RadioButton>(R.id.rbDeposit)
    
            val sectionCredit = view.findViewById<LinearLayout>(R.id.sectionCredit)
            val sectionDeposit = view.findViewById<LinearLayout>(R.id.sectionDeposit)
            val sliderCreditLimit = view.findViewById<Slider>(R.id.sliderCreditLimit)
            val textCreditLimitValue = view.findViewById<TextView>(R.id.textCreditLimitValue)
    
            val spinnerTerm = view.findViewById<Spinner>(R.id.spinnerTerm)
            val inputDepositAmount = view.findViewById<TextInputEditText>(R.id.inputDepositAmount)
    
            val btnCancel = view.findViewById<MaterialButton>(R.id.buttonCancel)
            val btnCreate = view.findViewById<MaterialButton>(R.id.buttonCreate)
    
            // Варіанти термінів з arrays.xml
            val labels = resources.getStringArray(R.array.deposit_terms_labels)
            val termAdapter = ArrayAdapter(
                this,
                android.R.layout.simple_spinner_dropdown_item,
                labels
            )
            spinnerTerm.adapter = termAdapter
    
            // Мапа: термін (міс) -> ставка (% річних)
            val termMonths = intArrayOf(3, 6, 12, 24)
            val termRates = doubleArrayOf(8.0, 10.0, 12.0, 13.0)
    
            fun updateSections() {
                when (groupType.checkedRadioButtonId) {
                    R.id.rbDebit -> {
                        sectionCredit.visibility = View.GONE
                        sectionDeposit.visibility = View.GONE
                    }
                    R.id.rbCredit -> {
                        sectionCredit.visibility = View.VISIBLE
                        sectionDeposit.visibility = View.GONE
                    }
                    R.id.rbDeposit -> {
                        sectionCredit.visibility = View.GONE
                        sectionDeposit.visibility = View.VISIBLE
                    }
                }
            }
    
            groupType.setOnCheckedChangeListener { _, _ -> updateSections() }
            updateSections()
    
            sliderCreditLimit.addOnChangeListener { _, value, _ ->
                textCreditLimitValue.text = String.format("%,.0f ₴", value.toDouble())
            }
    
            btnCancel.setOnClickListener { dialog.dismiss() }
    
            btnCreate.setOnClickListener {
                when (groupType.checkedRadioButtonId) {
                    // Відкрити дебетову
                    R.id.rbDebit -> {
                        dialog.dismiss()
                        openSimpleAccount("DEBIT", null)
                    }
    
                    // Відкрити кредитну
                    R.id.rbCredit -> {
                        val limit = sliderCreditLimit.value.toDouble()
                        dialog.dismiss()
                        openSimpleAccount("CREDIT", limit)
                    }
    
                    // Відкрити депозит
                    R.id.rbDeposit -> {
                        val amountStr = inputDepositAmount.text?.toString()?.trim()
                        val amount = amountStr
                            ?.replace(",", ".")
                            ?.toDoubleOrNull()
    
                        if (amount == null || amount <= 0.0) {
                            Toast.makeText(this, "Введіть суму депозиту", Toast.LENGTH_LONG).show()
                            return@setOnClickListener
                        }
    
                        val index = spinnerTerm.selectedItemPosition
                            .takeIf { it in termMonths.indices } ?: 0
                        val months = termMonths[index]
                        val rate = termRates[index]
    
                        dialog.dismiss()
                        showSelectSourceCardForDeposit(amount, months, rate)
                    }
                }
            }
    
            dialog.show()
        }
    
    
        // Завантаження останніх транзакцій для поточного рахунку
        private fun loadRecentTransactionsForAccount(accountId: Int) {
            currentAccountIdForHistory = accountId
    
            lifecycleScope.launch {
                val db = BankDatabase.getDatabase(applicationContext)
                val txDao = db.transactionDao()
                val txs = withContext(Dispatchers.IO) {
                    txDao.getRecentByAccount(accountId, 5) //
                }
    
                withContext(Dispatchers.Main) {
                    transactionsAdapter.updateForAccount(accountId, txs)
                    val empty = txs.isEmpty()
                    textEmptyTransactions.visibility = if (empty) View.VISIBLE else View.GONE
                    recyclerTransactions.visibility = if (empty) View.GONE else View.VISIBLE
                }
            }
        }
    
    
        private fun openSimpleAccount(type: String, creditLimit: Double?) {
            lifecycleScope.launch {
                val prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
                val userId = prefs.getInt("current_user_id", -1)
                if (userId == -1) {
                    Toast.makeText(this@MainMenuActivity, "Помилка авторизації", Toast.LENGTH_SHORT).show()
                    return@launch
                }
    
                val db = BankDatabase.getDatabase(applicationContext)
                val accountDao = db.accountDao()
                val cardDao = db.cardDao()
    
                val bankCode = "260000"
                val accountNumber = IbanGenerator.randomAccountNumber()
                val iban = IbanGenerator.generateIban(bankCode, accountNumber)
    
                val account = Account(
                    userId = userId,
                    iban = iban,
                    accountNumber = accountNumber,
                    bankCode = bankCode,
                    type = type,
                    balance = 0.0,
                    currency = "UAH",
                    creditLimit = if (type.equals("CREDIT", ignoreCase = true)) creditLimit else null
                )
    
                val accountId = withContext(Dispatchers.IO) {
                    accountDao.insertAccount(account)
                }.toInt()
    
                val card = Card(
                    accountId = accountId,
                    cardNumber = IbanGenerator.randomCardNumber("8888"),
                    expire = Card.generateExpiryDate(),
                    cvv = Card.generateCvv(),
                    cardType = "VISA",
                    isPrimary = 0
                )
                withContext(Dispatchers.IO) { cardDao.insertCard(card) }
    
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainMenuActivity, "Картку створено", Toast.LENGTH_SHORT).show()
                    reloadAccountsAndCards()
                }
            }
        }
    
        private fun showBalanceForAccount(account: Account) {
            val isCredit = account.type.equals("CREDIT", ignoreCase = true)
    
            if (!isCredit) {
                // Звичайний рахунок
                textBalanceMain.text = "${numberFormatter.format(account.balance)} ₴"
                textBalanceDetails.visibility = View.GONE
            } else {
                // Кредитний рахунок
                val own = account.ownFunds()
                val availableCredit = account.availableCredit()
                val totalAvailable = account.totalAvailable()
    
                textBalanceMain.text = "${numberFormatter.format(totalAvailable)} ₴"
    
                textBalanceDetails.visibility = View.VISIBLE
                textBalanceDetails.text =
                    "Власні: ${numberFormatter.format(own)} ₴   •   " +
                    "Кредитні: ${numberFormatter.format(availableCredit)} ₴"
            }
        }
    
    
        private fun openDepositFromAccount(
            sourceAccount: Account,
            amount: Double,
            termMonths: Int,
            rate: Double
        ) {
            lifecycleScope.launch {
                val db = BankDatabase.getDatabase(applicationContext)
    
                val result = withContext(Dispatchers.IO) {
                    try {
                        val accDao = db.accountDao()
                        val cardDao = db.cardDao()
    
                        // Оновлюємо дані джерела з БД
                        val freshSource = accDao.getAccountById(sourceAccount.id)
                            ?: return@withContext Result.failure<Unit>(
                                IllegalStateException("Рахунок-джерело не знайдено")
                            )
    
                        // Перевіряємо ВЛАСНІ кошти, а не totalAvailable()
                        if (freshSource.ownFunds() < amount) {
                            return@withContext Result.failure<Unit>(
                                IllegalStateException("Недостатньо власних коштів на вибраній картці")
                            )
                        }
    
                        // Створюємо депозитний рахунок (спочатку з балансом 0, гроші зайдуть переказом)
                        val bankCode = "260000"
                        val accountNumber = IbanGenerator.randomAccountNumber()
                        val iban = IbanGenerator.generateIban(bankCode, accountNumber)
    
                        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                        val now = Date()
                        val startStr = sdf.format(now)
                        val cal = Calendar.getInstance().apply {
                            time = now
                            add(Calendar.MONTH, termMonths)
                        }
                        val maturityStr = sdf.format(cal.time)
    
                        val depositAccount = Account(
                            userId = freshSource.userId,
                            iban = iban,
                            accountNumber = accountNumber,
                            bankCode = bankCode,
                            type = "DEPOSIT",
                            balance = 0.0,                      // спочатку 0
                            currency = freshSource.currency,
                            creditLimit = null,
                            depositRate = rate,
                            depositTermMonths = termMonths,
                            depositStart = startStr,
                            depositMaturity = maturityStr,
                            initialDepositAmount = amount,
                            isClosed = false
                        )
    
                        val depositAccountId = accDao.insertAccount(depositAccount).toInt()
    
                        // Картка для депозиту (щоб показувалась у ViewPager)
                        val depositCard = Card(
                            accountId = depositAccountId,
                            cardNumber = IbanGenerator.randomCardNumber("8888"),
                            expire = Card.generateExpiryDate(),
                            cvv = Card.generateCvv(),
                            cardType = "VISA",
                            isPrimary = 0
                        )
                        cardDao.insertCard(depositCard)
    
                        // Атомарний переказ ВЛАСНИХ коштів із джерела на депозит
                        val transferResult = db.performTransferByAccounts(
                            fromAccountId = freshSource.id,
                            toAccountId = depositAccountId,
                            amount = amount,
                            note = "Відкриття депозиту"
                        )
    
                        if (transferResult.isFailure) {
                            return@withContext Result.failure<Unit>(
                                transferResult.exceptionOrNull()
                                    ?: Exception("Помилка при переказі на депозит")
                            )
                        }
    
                        Result.success(Unit)
                    } catch (e: Exception) {
                        Result.failure<Unit>(e)
                    }
                }
    
                if (result.isSuccess) {
                    Toast.makeText(this@MainMenuActivity, "Депозит відкрито", Toast.LENGTH_LONG).show()
                    // Оновлюємо картки/рахунки, залишаючись на поточній позиції
                    reloadAccountsAndCards(keepCurrentPosition = true)
                } else {
                    Toast.makeText(
                        this@MainMenuActivity,
                        result.exceptionOrNull()?.message ?: "Помилка при відкритті депозиту",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        }
    
        private fun showSelectSourceCardForDeposit(
            amount: Double,
            termMonths: Int,
            rate: Double
        ) {
            val dialog = BottomSheetDialog(this, R.style.BottomSheetDialogTheme)
            val view = layoutInflater.inflate(R.layout.bottomsheet_select_target_card, null)
            dialog.setContentView(view)
    
            val textTitle = view.findViewById<TextView>(R.id.textTitle)
            val textAmountInfo = view.findViewById<TextView>(R.id.textAmountInfo)
            val recycler = view.findViewById<androidx.recyclerview.widget.RecyclerView>(R.id.recyclerTargetCards)
            val buttonCancel = view.findViewById<MaterialButton>(R.id.buttonCancel)
            val buttonOk = view.findViewById<MaterialButton>(R.id.buttonOk)
    
            textTitle.text = "З якої картки списати?"
            textAmountInfo.text = "Сума депозиту: ${formatMoney(amount)}"
    
            recycler.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(this)
    
            val prefs = getSharedPreferences("user_prefs", MODE_PRIVATE)
            val currentUserId = prefs.getInt("current_user_id", -1)
            if (currentUserId == -1) {
                Toast.makeText(this, "Помилка авторизації", Toast.LENGTH_SHORT).show()
                dialog.dismiss()
                return
            }
    
            lifecycleScope.launch {
                val db = BankDatabase.getDatabase(applicationContext)
                val items = withContext(Dispatchers.IO) {
                    val accDao = db.accountDao()
                    val cardDao = db.cardDao()
    
                    val userAccounts = accDao.getAccountsByUser(currentUserId)
                        // джерело не може бути депозитом і не має бути закритим
                        .filter { !it.type.equals("DEPOSIT", ignoreCase = true) && !it.isClosed }
    
                    userAccounts
                        .map { acc ->
                            val card = cardDao.getCardsByAccount(acc.id).firstOrNull()
                            TargetAccountItem(account = acc, card = card)
                        }
                        // тільки рахунки, де ВЛАСНИХ коштів вистачає
                        .filter { it.account.ownFunds() >= amount }
                }
    
                if (items.isEmpty()) {
                    textAmountInfo.text = "Немає карток з достатньою сумою для відкриття депозиту."
                }
    
                val adapter = TargetAccountAdapter(items) { selected ->
                    selectedSourceItem = selected
                }
                recycler.adapter = adapter
            }
    
            buttonCancel.setOnClickListener { dialog.dismiss() }
    
            buttonOk.setOnClickListener {
                val item = selectedSourceItem
                if (item == null) {
                    Toast.makeText(this, "Оберіть картку-джерело", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                dialog.dismiss()
                openDepositFromAccount(item.account, amount, termMonths, rate)
            }
    
            dialog.show()
        }
    
        private fun formatMoney(value: Double): String =
            "${numberFormatter.format(value)} ₴"
    
    
    
    
    
        override fun onResume() {
            super.onResume()
            reloadAccountsAndCards(keepCurrentPosition = true)
        }
    
    }
