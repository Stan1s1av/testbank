package com.example.bankapp.model

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.bankapp.util.getCurrentDateTime
import kotlin.math.max
import java.text.SimpleDateFormat
import java.util.*

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["iban"], unique = true), Index(value = ["userId"])]
)
data class Account(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val userId: Int,
    val iban: String,
    val accountNumber: String,
    val bankCode: String,
    val type: String = "DEBIT",  // DEBIT | CREDIT | DEPOSIT
    val balance: Double = 0.0,
    val currency: String = "UAH",
    val createdAt: String = getCurrentDateTime(),

    // --- Для CREDIT:
    val creditLimit: Double? = null,   // напр. 5000..100000

    // --- Для DEPOSIT:
    val depositRate: Double? = null,         // ставка, % річних
    val depositTermMonths: Int? = null,      // строк депозиту в місяцях
    val depositStart: String? = null,        // "yyyy-MM-dd HH:mm"
    val depositMaturity: String? = null,     // запланована дата закінчення
    val initialDepositAmount: Double? = null,// початкова сума депозиту
    val isClosed: Boolean = false            // чи закритий рахунок (актуально для депозитів)
){

    /** Це кредитний рахунок? */
    fun isCredit(): Boolean = type.equals("CREDIT", ignoreCase = true)

    /** Це депозитний рахунок? */
    fun isDeposit(): Boolean = type.equals("DEPOSIT", ignoreCase = true)

    /** Це дебетовий рахунок? */
    fun isDebit(): Boolean = type.equals("DEBIT", ignoreCase = true)

    /** Власні кошти користувача на рахунку */
    fun ownFunds(): Double =
        if (!isCredit()) balance.coerceAtLeast(0.0) else max(balance, 0.0)

    /** Борг по кредиту (якщо balance < 0) */
    fun creditDebt(): Double =
        if (isCredit() && balance < 0.0) -balance else 0.0

    /** Доступні кредитні кошти (ще можна “влізти” в мінус) */
    fun availableCredit(): Double {
        val limit = creditLimit ?: 0.0
        val used = creditDebt()
        return (limit - used).coerceAtLeast(0.0)
    }

    /** Сумарно доступно до витрати: власні + ще вільний кредит */
    fun totalAvailable(): Double =
        if (!isCredit()) balance.coerceAtLeast(0.0)
        else ownFunds() + availableCredit()

    /**
     * Розрахунок нарахованих відсотків на поточний момент для депозиту.
     * Проста модель: лінійно від початку до кінця строку.
     */
    fun accruedDepositInterest(now: Date = Date()): Double {
        if (!isDeposit()) return 0.0

        val rate = depositRate ?: return 0.0
        val termMonths = depositTermMonths ?: return 0.0
        val startStr = depositStart ?: return 0.0
        if (termMonths <= 0) return 0.0

        // Формат повинен відповідати тому, як ти записуєш depositStart/depositMaturity
        val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        val start = sdf.parse(startStr) ?: return 0.0

        // Обчислюємо планову дату закінчення
        val cal = Calendar.getInstance().apply {
            time = start
            add(Calendar.MONTH, termMonths)
        }
        val maturity = cal.time

        // Обмежуємо now в діапазоні [start; maturity]
        val clampedNow = Date(now.time.coerceIn(start.time, maturity.time))

        val totalMs = maturity.time - start.time
        val passedMs = clampedNow.time - start.time
        if (totalMs <= 0L || passedMs <= 0L) return 0.0

        // Беремо “тіло” депозиту: або initialDepositAmount, або поточний баланс
        val principal = (initialDepositAmount ?: balance).coerceAtLeast(0.0)
        if (principal <= 0.0) return 0.0

        // Скільки відсотків мало би нарахуватись за весь строк
        val totalInterest = principal * (rate / 100.0) * (termMonths / 12.0)

        // Частка пройденого часу
        val part = passedMs.toDouble() / totalMs.toDouble()
        return totalInterest * part
    }
}
