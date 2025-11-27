package com.example.bankapp.model

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bankuser",
    indices = [Index(value = ["mail"], unique = true)] // <── Унікальний індекс по пошті
)
data class BankUser(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,                 // user.id (PK) int(10)
    val lname: String,               // Прізвище
    val fname: String,               // Ім’я
    val sname: String,               // По-батькові
    val mail: String,                // Пошта (унікальна)
    val password: String,            // Пароль (SHA-256 хеш)
    val access: Int = 1,             // 1 = доступ є, 0 = заблоковано
    val failedAttempts: Int = 0      // кількість невдалих спроб входу
)
