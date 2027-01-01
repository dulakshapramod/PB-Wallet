package com.wallet.peoplesbank.data

import kotlinx.coroutines.flow.Flow

class WalletRepository(
    private val dao: TransactionDao,
    private val loanDao: LoanDao,
    val preferences: WalletPreferences
) {
    val transactions: Flow<List<WalletTransaction>> = dao.observeAll()
    val loans: Flow<List<LoanRecord>> = loanDao.observeAll()
    val settings: Flow<WalletSettings> = preferences.settings

    suspend fun addTransaction(transaction: WalletTransaction): Long {
        return dao.insertIgnoreDuplicate(transaction)
    }

    suspend fun updateTransaction(transaction: WalletTransaction) {
        dao.update(transaction)
    }

    suspend fun deleteTransaction(transaction: WalletTransaction) {
        dao.delete(transaction)
    }

    suspend fun addLoan(loan: LoanRecord): Long = loanDao.insert(loan)

    suspend fun updateLoan(loan: LoanRecord) = loanDao.update(loan)

    suspend fun deleteLoan(loan: LoanRecord) = loanDao.delete(loan)

    suspend fun clearAll() {
        dao.deleteAll()
        loanDao.deleteAll()
        preferences.setOpeningBalance(0.0)
    }

    suspend fun getAllOnce(): List<WalletTransaction> = dao.getAllOnce()

    suspend fun getAllLoansOnce(): List<LoanRecord> = loanDao.getAllOnce()
}
