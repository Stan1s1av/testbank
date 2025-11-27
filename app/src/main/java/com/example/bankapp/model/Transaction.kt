package com.example.bankapp.model

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.bankapp.util.getCurrentDateTime

@Entity(
    tableName = "transactions",
    foreignKeys = [
        ForeignKey(
            entity = Account::class,
            parentColumns = ["id"],
            childColumns = ["fromAccountId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = Account::class,
            parentColumns = ["id"],
            childColumns = ["toAccountId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["fromAccountId"]),
        Index(value = ["toAccountId"])
    ]
)
data class Transaction(
    @PrimaryKey(autoGenerate = true)
    val id: Int = 0,
    val fromAccountId: Int,
    val toAccountId: Int,
    val amount: Double,
    val currency: String = "UAH",
    val status: String = "SUCCESS", // SUCCESS / CANCELED / PENDING
    val note: String? = null,
    val createdAt: String = getCurrentDateTime()
)

