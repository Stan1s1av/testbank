package com.example.bankapp.data

import androidx.room.*
import com.example.bankapp.model.BankUser

@Dao
interface BankUserDao {
    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertUser(user: BankUser): Long   // <- повертає rowId

    @Query("SELECT * FROM bankuser WHERE mail = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): BankUser?

    @Query("UPDATE bankuser SET access = 0 WHERE id = :userId")
    suspend fun blockUser(userId: Int)

    @Query("SELECT COUNT(*) FROM bankuser WHERE mail = :email")
    suspend fun countByEmail(email: String): Int

    @Query("UPDATE bankuser SET failedAttempts = failedAttempts + 1 WHERE id = :userId")
    suspend fun increaseFailedAttempts(userId: Int)

    @Query("UPDATE bankuser SET failedAttempts = 0 WHERE id = :userId")
    suspend fun resetFailedAttempts(userId: Int)

    //дістати користувача за id
    @Query("SELECT * FROM bankuser WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: Int): BankUser?

}
