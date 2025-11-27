package com.example.bankapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.bankapp.model.Transaction

@Dao
interface TransactionDao {

    @Insert
    suspend fun insert(tx: Transaction): Long

    @Query("""
        SELECT * FROM transactions
        WHERE fromAccountId = :accountId OR toAccountId = :accountId
        ORDER BY createdAt DESC
    """)
    suspend fun getByAccount(accountId: Int): List<Transaction>

    @Query("""
        SELECT * FROM transactions
        WHERE fromAccountId = :accountId OR toAccountId = :accountId
        ORDER BY createdAt DESC
        LIMIT :limit
    """)
    suspend fun getRecentByAccount(accountId: Int, limit: Int): List<Transaction>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getById(id: Int): Transaction?
}

