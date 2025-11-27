package com.example.bankapp.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.withTransaction
import com.example.bankapp.model.Account
import com.example.bankapp.model.BankUser
import com.example.bankapp.model.Card
import com.example.bankapp.model.Transaction
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Database(
    entities = [BankUser::class, Account::class, Card::class, Transaction::class],
    version = 10
)
abstract class BankDatabase : RoomDatabase() {

    abstract fun userDao(): BankUserDao
    abstract fun accountDao(): AccountDao
    abstract fun cardDao(): CardDao
    abstract fun transactionDao(): TransactionDao


    suspend fun performTransferByAccounts(
        fromAccountId: Int,
        toAccountId: Int,
        amount: Double,
        note: String?
    ): Result<Unit> = withTransaction {
        val accountDao = accountDao()
        val txDao = transactionDao()

        if (amount <= 0.0) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Сума переказу має бути більшою за 0")
            )
        }

        if (fromAccountId == toAccountId) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Неможливо переказати кошти на той самий рахунок")
            )
        }

        val from = accountDao.getAccountById(fromAccountId)
            ?: return@withTransaction Result.failure(
                IllegalArgumentException("Рахунок-відправник не знайдено")
            )

        val to = accountDao.getAccountById(toAccountId)
            ?: return@withTransaction Result.failure(
                IllegalArgumentException("Рахунок-одержувач не знайдено")
            )

        if (!from.currency.equals(to.currency, ignoreCase = true)) {
            return@withTransaction Result.failure(
                IllegalStateException("Валюта рахунків не збігається")
            )
        }

        // 🔒 Забороняємо звичайні перекази з депозиту
        if (from.type.equals("DEPOSIT", ignoreCase = true)) {
            return@withTransaction Result.failure(
                IllegalStateException("З депозитного рахунку неможливо робити звичайні перекази")
            )
        }

        val newFromBalance: Double = if (from.isCredit()) {
            val limit = from.creditLimit ?: 0.0
            val newBalance = from.balance - amount

            if (newBalance < -limit) {
                return@withTransaction Result.failure(
                    IllegalStateException("Недостатньо коштів з урахуванням кредитного ліміту")
                )
            }
            newBalance
        } else {
            if (from.balance < amount) {
                return@withTransaction Result.failure(
                    IllegalStateException("Недостатньо власних коштів")
                )
            }
            from.balance - amount
        }

        val newToBalance = to.balance + amount

        // 🔁 Оновлюємо баланси
        accountDao.updateAccount(from.copy(balance = newFromBalance))
        accountDao.updateAccount(to.copy(balance = newToBalance))

        // 🧾 Логіруємо операцію в таблицю transactions
        txDao.insert(
            Transaction(
                fromAccountId = from.id,
                toAccountId = to.id,
                amount = amount,
                currency = from.currency,
                status = "SUCCESS",
                note = note
            )
        )

        Result.success(Unit)
    }

    suspend fun closeDepositToTarget(
        depositAccountId: Int,
        targetAccountId: Int
    ): Result<Unit> = withTransaction {
        val accountDao = accountDao()
        val txDao = transactionDao()

        if (depositAccountId == targetAccountId) {
            return@withTransaction Result.failure(
                IllegalArgumentException("Неможливо переказати депозит на той самий рахунок")
            )
        }

        val deposit = accountDao.getAccountById(depositAccountId)
            ?: return@withTransaction Result.failure(
                IllegalArgumentException("Депозитний рахунок не знайдено")
            )

        val target = accountDao.getAccountById(targetAccountId)
            ?: return@withTransaction Result.failure(
                IllegalArgumentException("Рахунок для зарахування не знайдено")
            )

        if (!deposit.type.equals("DEPOSIT", ignoreCase = true)) {
            return@withTransaction Result.failure(
                IllegalStateException("Обраний рахунок не є депозитним")
            )
        }

        if (deposit.isClosed) {
            return@withTransaction Result.failure(
                IllegalStateException("Депозит вже закритий")
            )
        }

        if (!(target.type.equals("DEBIT", ignoreCase = true)
                    || target.type.equals("CREDIT", ignoreCase = true))
        ) {
            return@withTransaction Result.failure(
                IllegalStateException("Кошти можна зарахувати лише на дебетову чи кредитну картку")
            )
        }

        if (!deposit.currency.equals(target.currency, ignoreCase = true)) {
            return@withTransaction Result.failure(
                IllegalStateException("Валюта депозиту і картки для зарахування не збігається")
            )
        }

        // 📌 Початкова сума депозиту
        val principal = (deposit.initialDepositAmount ?: deposit.balance).coerceAtLeast(0.0)
        if (principal <= 0.0) {
            // Нема що виплачувати – просто закриваємо депозит
            accountDao.updateAccount(
                deposit.copy(
                    balance = 0.0,
                    isClosed = true
                )
            )
            return@withTransaction Result.success(Unit)
        }

        val rate = deposit.depositRate ?: 0.0
        val startStr = deposit.depositStart

        // 🧮 Розрахунок відсотків
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val now = Date()

        val maturityDate = deposit.depositMaturity?.let {
            try { sdf.parse(it) } catch (e: Exception) { null }
        }

        val startDate = startStr?.let {
            try { sdf.parse(it) } catch (e: Exception) { null }
        } ?: now

        // Відсотки нараховуємо тільки до min(сьогодні, дата завершення), якщо maturity є
        val endForInterest = if (maturityDate != null && maturityDate.before(now)) {
            maturityDate
        } else {
            now
        }

        val diffMs = (endForInterest.time - startDate.time).coerceAtLeast(0L)
        val days = diffMs / (1000L * 60L * 60L * 24L)

        val interest = principal * (rate / 100.0) * (days.toDouble() / 365.0)
        val payout = principal + interest

        // 🔁 Оновлюємо депозит і таргет-рахунок
        val updatedDeposit = deposit.copy(
            balance = 0.0,
            isClosed = true
        )

        val updatedTarget = target.copy(
            balance = target.balance + payout
        )

        accountDao.updateAccount(updatedDeposit)
        accountDao.updateAccount(updatedTarget)

        // 🧾 Логіруємо операцію як транзакцію
        txDao.insert(
            Transaction(
                fromAccountId = deposit.id,
                toAccountId = target.id,
                amount = payout,
                currency = deposit.currency,
                status = "SUCCESS",
                note = "Закриття депозиту"
            )
        )

        Result.success(Unit)
    }

    companion object {
        @Volatile private var INSTANCE: BankDatabase? = null

        fun getDatabase(context: Context): BankDatabase =
            INSTANCE ?: synchronized(this) {
                Room.databaseBuilder(
                    context.applicationContext,
                    BankDatabase::class.java,
                    "bank_database"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
    }
}
