package com.wallet.peoplesbank.data

import androidx.room.Entity
import androidx.room.PrimaryKey

enum class LoanType {
    GIVEN,
    BORROWED
}

@Entity(tableName = "loans")
data class LoanRecord(
    @PrimaryKey(autoGenerate = true)
    val id: Long = 0,
    val type: LoanType,
    val person: String,
    val amount: Double,
    val paidAmount: Double = 0.0,
    val dueDate: String = "",
    val note: String = "",
    val timestamp: Long = System.currentTimeMillis()
) {
    val remaining: Double
        get() = (amount - paidAmount).coerceAtLeast(0.0)

    val isSettled: Boolean
        get() = remaining <= 0.009
}
