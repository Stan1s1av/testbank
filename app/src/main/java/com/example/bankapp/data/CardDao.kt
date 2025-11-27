package com.example.bankapp.data

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import com.example.bankapp.model.Card

@Dao
interface CardDao {
    @Insert
    suspend fun insertCard(card: Card): Long

    @Query("SELECT * FROM cards WHERE accountId = :accountId")
    suspend fun getCardsByAccount(accountId: Int): List<Card>

    // знайти картку за номером
    @Query("SELECT * FROM cards WHERE REPLACE(cardNumber, ' ', '') = REPLACE(:cardNumber, ' ', '') LIMIT 1")
    suspend fun getCardByNumber(cardNumber: String): Card?

    // отримати картку за id
    @Query("SELECT * FROM cards WHERE id = :id LIMIT 1")
    suspend fun getCardById(id: Int): Card?

    @Query("DELETE FROM cards WHERE accountId = :accountId")
    suspend fun deleteCardsByAccount(accountId: Int)

}
