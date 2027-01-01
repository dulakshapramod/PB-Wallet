package com.wallet.peoplesbank.sms

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.wallet.peoplesbank.MainActivity
import com.wallet.peoplesbank.R
import com.wallet.peoplesbank.data.TransactionType
import com.wallet.peoplesbank.data.WalletTransaction
import com.wallet.peoplesbank.ui.theme.formatLkr

object NotificationHelper {
    private const val CHANNEL_ID = "pb_wallet_bank_alerts"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = context.getString(R.string.notification_channel_desc)
            }
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    fun showTransactionAdded(context: Context, tx: WalletTransaction) {
        ensureChannel(context)
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            tx.timestamp.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (tx.type == TransactionType.INCOME) {
            "Income Added: +${formatLkr(tx.amount)}"
        } else {
            "Expense Added: -${formatLkr(tx.amount)}"
        }
        val content = buildString {
            append(tx.note)
            if (tx.bankBalanceAfter != null) {
                append(" • Bank Bal: ")
                append(formatLkr(tx.bankBalanceAfter))
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle(title)
            .setContentText(content)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        try {
            manager.notify((System.currentTimeMillis() and 0x7FFFFFFF).toInt(), notification)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS permission not granted on Android 13+; ignore safely.
        }
    }
}
