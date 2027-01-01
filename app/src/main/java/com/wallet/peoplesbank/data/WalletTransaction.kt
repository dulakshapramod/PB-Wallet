package com.wallet.peoplesbank.data

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

enum class TransactionType {
    INCOME,
    EXPENSE
}

enum class TransactionSource {
    SMS,
    MANUAL
}

@Entity(
    tableName = "transactions",
    indices = [
        Index(value = ["smsHash"], unique = true)
    ]
)
data class WalletTransaction(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: TransactionType,
    val amount: Double,
    val category: String,
    val note: String,
    val timestamp: Long,
    val source: TransactionSource,
    val bankBalanceAfter: Double? = null,
    val accountHint: String? = null,
    val smsSender: String? = null,
    val rawSms: String? = null,
    /** Unique hash for SMS deduplication so scanning inbox twice won't duplicate entries. Null for manual entries. */
    val smsHash: String? = null
)

object WalletCategories {
    val income = listOf(
        "Salary",
        "Bank Deposit",
        "Transfer In",
        "Freelance",
        "Business",
        "Interest",
        "Other"
    )

    val expense = listOf(
        "Food",
        "Transport",
        "Bills",
        "ATM / Cash",
        "Shopping",
        "Transfer Out",
        "Card Payment",
        "Health",
        "Reload / Data",
        "Other"
    )
}
