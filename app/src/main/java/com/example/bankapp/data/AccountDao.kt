package com.example.bankapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.example.bankapp.model.Account

@Dao
interface AccountDao {
    @Insert
    suspend fun insertAccount(account: Account): Long

    @Query("SELECT * FROM accounts WHERE userId = :userId")
    suspend fun getAccountsByUser(userId: Int): List<Account>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: Int): Account?

    // Повертає перший DEBIT-рахунок користувача (як primary)
    @Query("SELECT * FROM accounts WHERE userId = :userId AND type = 'DEBIT' LIMIT 1")
    suspend fun getPrimaryDebitAccount(userId: Int): Account?

    // Сумарний баланс по всіх рахунках користувача
    @Query("SELECT IFNULL(SUM(balance), 0) FROM accounts WHERE userId = :userId")
    suspend fun getTotalBalance(userId: Int): Double

    @Query("""
        UPDATE accounts
        SET balance = balance - :amount
        WHERE id = :accountId AND balance - :amount >= :minBalance
    """)
    suspend fun decreaseBalance(
        accountId: Int,
        amount: Double,
        minBalance: Double
    ): Int

    @Query("UPDATE accounts SET balance = balance + :amount WHERE id = :accountId")
    suspend fun increaseBalance(accountId: Int, amount: Double): Int

    @Query("DELETE FROM accounts WHERE id = :accountId")
    suspend fun deleteAccountById(accountId: Int)

    @Update
    suspend fun updateAccount(account: Account)
}
