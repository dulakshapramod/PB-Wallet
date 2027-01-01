package com.wallet.peoplesbank.sms

import android.content.Context
import android.provider.Telephony
import com.wallet.peoplesbank.data.WalletRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

data class SmsScanResult(
    val scannedCount: Int,
    val matchedCount: Int,
    val addedCount: Int
)

object SmsInboxScanner {
    suspend fun scanInbox(
        context: Context,
        repository: WalletRepository,
        configuredSendersCsv: String
    ): SmsScanResult = withContext(Dispatchers.IO) {
        var scanned = 0
        var matched = 0
        var added = 0

        val projection = arrayOf(
            Telephony.Sms.ADDRESS,
            Telephony.Sms.BODY,
            Telephony.Sms.DATE
        )

        context.contentResolver.query(
            Telephony.Sms.Inbox.CONTENT_URI,
            projection,
            null,
            null,
            "${Telephony.Sms.DATE} DESC"
        )?.use { cursor ->
            val addrIdx = cursor.getColumnIndex(Telephony.Sms.ADDRESS)
            val bodyIdx = cursor.getColumnIndex(Telephony.Sms.BODY)
            val dateIdx = cursor.getColumnIndex(Telephony.Sms.DATE)

            while (cursor.moveToNext()) {
                scanned++
                val sender = if (addrIdx >= 0) cursor.getString(addrIdx).orEmpty() else ""
                val body = if (bodyIdx >= 0) cursor.getString(bodyIdx).orEmpty() else ""
                val date = if (dateIdx >= 0) cursor.getLong(dateIdx) else System.currentTimeMillis()

                if (!PeoplesBankSmsParser.isPeoplesBankSender(sender, body, configuredSendersCsv)) {
                    continue
                }

                val tx = PeoplesBankSmsParser.toTransaction(sender, body, date) ?: continue
                matched++
                val rowId = repository.addTransaction(tx)
                if (rowId != -1L) {
                    added++
                }
            }
        }

        SmsScanResult(scannedCount = scanned, matchedCount = matched, addedCount = added)
    }
}
