package com.wallet.peoplesbank

import android.app.Application
import com.wallet.peoplesbank.data.WalletDatabase
import com.wallet.peoplesbank.data.WalletPreferences
import com.wallet.peoplesbank.data.WalletRepository
import com.wallet.peoplesbank.sms.NotificationHelper

class PBWalletApp : Application() {
    lateinit var repository: WalletRepository
        private set

    override fun onCreate() {
        super.onCreate()
        val database = WalletDatabase.getInstance(this)
        val preferences = WalletPreferences(this)
        repository = WalletRepository(database.transactionDao(), database.loanDao(), preferences)
        NotificationHelper.ensureChannel(this)
    }
}
