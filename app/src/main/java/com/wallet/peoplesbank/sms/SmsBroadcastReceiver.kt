package com.wallet.peoplesbank.sms

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.provider.Telephony
import com.wallet.peoplesbank.PBWalletApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SmsBroadcastReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_RECEIVED_ACTION) return

        val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
        if (messages.isEmpty()) return

        // Group multi-part SMS messages from the same sender
        val sender = messages.firstOrNull()?.displayOriginatingAddress.orEmpty()
        val body = messages.joinToString(separator = "") { it.displayMessageBody.orEmpty() }
        val timestamp = messages.firstOrNull()?.timestampMillis ?: System.currentTimeMillis()

        val pendingResult = goAsync()
        val app = context.applicationContext as PBWalletApp

        CoroutineScope(Dispatchers.IO).launch {
            try {
                val settings = app.repository.settings.first()
                if (!settings.autoSmsEnabled) return@launch

                if (!PeoplesBankSmsParser.isPeoplesBankSender(sender, body, settings.customSenders)) {
                    return@launch
                }

                val tx = PeoplesBankSmsParser.toTransaction(sender, body, timestamp) ?: return@launch
                val rowId = app.repository.addTransaction(tx)
                if (rowId != -1L) {
                    NotificationHelper.showTransactionAdded(context, tx)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
