package com.example.bankapp.model

import androidx.room.Entity
import androidx.room.PrimaryKey
import java.text.SimpleDateFormat
import java.util.*

@Entity(tableName = "cards")
data class Card(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val accountId: Int,      // FK -> accounts.id
    val cardNumber: String,  // формат "8888 1234 5678 9012"
    val expire: String,      // "MM/yy"
    val cvv: String,         // 3 цифри, наприклад "123"
    val cardType: String = "VISA",
    val isPrimary: Int = 0,     // 1 = основна картка, 0 = додаткова
    val createdAt: String = getCurrentDateTime() // наприклад "01:00:00 01.11.2025"
) {
    companion object {
        /**
         * Генерує строку дії картки у форматі MM/yy — поточний місяць + 5 років
         */
        fun generateExpiryDate(): String {
            val calendar = Calendar.getInstance()
            calendar.add(Calendar.YEAR, 5) // +5 років
            val format = SimpleDateFormat("MM/yy", Locale.getDefault())
            return format.format(calendar.time)
        }

        /** Генерує CVV (3 цифри) */
        fun generateCvv(): String {
            return (100..999).random().toString()
        }
        /** Поточна дата у форматі HH:mm:ss dd.MM.yyyy */
        fun getCurrentDateTime(): String {
            val format = SimpleDateFormat("HH:mm:ss dd.MM.yyyy", Locale.getDefault())
            return format.format(Date())
        }
    }
}
