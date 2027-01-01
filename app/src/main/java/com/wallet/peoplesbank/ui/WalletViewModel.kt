package com.wallet.peoplesbank.ui

import android.content.Context
import android.content.Intent
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.wallet.peoplesbank.data.LoanRecord
import com.wallet.peoplesbank.data.LoanType
import com.wallet.peoplesbank.data.TransactionSource
import com.wallet.peoplesbank.data.TransactionType
import com.wallet.peoplesbank.data.WalletRepository
import com.wallet.peoplesbank.data.WalletSettings
import com.wallet.peoplesbank.data.WalletTransaction
import com.wallet.peoplesbank.sms.ParsedBankSms
import com.wallet.peoplesbank.sms.PeoplesBankSmsParser
import com.wallet.peoplesbank.sms.SmsInboxScanner
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class CategorySummary(
    val category: String,
    val total: Double,
    val percentage: Float
)

data class WalletUiState(
    val settingsLoaded: Boolean = false,
    val transactions: List<WalletTransaction> = emptyList(),
    val loans: List<LoanRecord> = emptyList(),
    val settings: WalletSettings = WalletSettings(),
    val calculatedBalance: Double = 0.0,
    val latestBankSmsBalance: Double? = null,
    val latestBankSmsTime: Long? = null,
    val displayBalance: Double = 0.0,
    val isUsingSmsBalance: Boolean = false,
    val totalReceivable: Double = 0.0,
    val totalPayable: Double = 0.0,
    /** Bank Balance + Enna Thiyana (Pending Loans Given). Borrowed loans are NOT auto-subtracted. */
    val totalWalletNet: Double = 0.0,
    val pendingGivenCount: Int = 0,
    val pendingGivenLoans: List<LoanRecord> = emptyList(),
    val monthIncome: Double = 0.0,
    val monthExpense: Double = 0.0,
    val totalIncome: Double = 0.0,
    val totalExpense: Double = 0.0,
    val expenseByCategory: List<CategorySummary> = emptyList(),
    val isScanningSms: Boolean = false,
    val statusMessage: String? = null
)

class WalletViewModel(private val repository: WalletRepository) : ViewModel() {

    private val isScanning = MutableStateFlow(false)
    private val message = MutableStateFlow<String?>(null)

    val uiState: StateFlow<WalletUiState> = combine(
        repository.transactions,
        repository.loans,
        repository.settings,
        isScanning,
        message
    ) { transactions, loans, settings, scanning, statusMsg ->
        val totalIncome = transactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val totalExpense = transactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val calculatedBalance = settings.openingBalance + totalIncome - totalExpense

        val latestSmsWithBalance = transactions
            .filter { it.source == TransactionSource.SMS && it.bankBalanceAfter != null }
            .maxByOrNull { it.timestamp }

        val useSmsBalance = settings.preferLatestSmsBalance && latestSmsWithBalance != null
        val displayBalance = if (useSmsBalance) {
            latestSmsWithBalance!!.bankBalanceAfter!!
        } else {
            calculatedBalance
        }

        val pendingGiven = loans.filter { it.type == LoanType.GIVEN && !it.isSettled }
        val pendingBorrowed = loans.filter { it.type == LoanType.BORROWED && !it.isSettled }
        val totalReceivable = pendingGiven.sumOf { it.remaining }
        val totalPayable = pendingBorrowed.sumOf { it.remaining }
        val totalWalletNet = displayBalance + totalReceivable

        val nowCal = Calendar.getInstance()
        val currentMonth = nowCal.get(Calendar.MONTH)
        val currentYear = nowCal.get(Calendar.YEAR)

        val thisMonthTx = transactions.filter { tx ->
            val cal = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            cal.get(Calendar.MONTH) == currentMonth && cal.get(Calendar.YEAR) == currentYear
        }

        val monthIncome = thisMonthTx.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
        val monthExpense = thisMonthTx.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

        val expenseGroups = thisMonthTx
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.category }
            .map { (cat, list) ->
                val sum = list.sumOf { it.amount }
                CategorySummary(
                    category = cat,
                    total = sum,
                    percentage = if (monthExpense > 0) (sum / monthExpense).toFloat() else 0f
                )
            }
            .sortedByDescending { it.total }

        WalletUiState(
            settingsLoaded = true,
            transactions = transactions,
            loans = loans,
            settings = settings,
            calculatedBalance = calculatedBalance,
            latestBankSmsBalance = latestSmsWithBalance?.bankBalanceAfter,
            latestBankSmsTime = latestSmsWithBalance?.timestamp,
            displayBalance = displayBalance,
            isUsingSmsBalance = useSmsBalance,
            totalReceivable = totalReceivable,
            totalPayable = totalPayable,
            totalWalletNet = totalWalletNet,
            pendingGivenCount = pendingGiven.size,
            pendingGivenLoans = pendingGiven,
            monthIncome = monthIncome,
            monthExpense = monthExpense,
            totalIncome = totalIncome,
            totalExpense = totalExpense,
            expenseByCategory = expenseGroups,
            isScanningSms = scanning,
            statusMessage = statusMsg
        )
    }.flowOn(Dispatchers.Default)
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = WalletUiState(settings = repository.preferences.readInitialSettings())
    )

    fun clearStatusMessage() {
        message.value = null
    }

    // ===== Transactions =====
    fun addManualTransaction(
        type: TransactionType,
        amount: Double,
        category: String,
        note: String,
        timestamp: Long = System.currentTimeMillis()
    ) {
        viewModelScope.launch {
            repository.addTransaction(
                WalletTransaction(
                    type = type,
                    amount = amount,
                    category = category,
                    note = note.ifBlank { category },
                    timestamp = timestamp,
                    source = TransactionSource.MANUAL
                )
            )
            message.value = if (type == TransactionType.INCOME) {
                "ආදායම එක් කරන ලදී!"
            } else {
                "වියදම එක් කරන ලදී!"
            }
        }
    }

    fun updateTransaction(tx: WalletTransaction) {
        viewModelScope.launch {
            repository.updateTransaction(tx)
            message.value = "යාවත්කාලීන කරන ලදී"
        }
    }

    fun deleteTransaction(tx: WalletTransaction) {
        viewModelScope.launch {
            repository.deleteTransaction(tx)
            message.value = "මකා දමන ලදී"
        }
    }

    // ===== Custom Categories =====
    fun addCustomCategory(type: TransactionType, rawName: String) {
        val name = rawName.trim()
        if (name.isEmpty()) return
        viewModelScope.launch {
            val s = uiState.value.settings
            if (type == TransactionType.INCOME) {
                if (s.customIncomeCategories.none { it.equals(name, ignoreCase = true) }) {
                    repository.preferences.setCustomIncomeCategories(s.customIncomeCategories + name)
                }
            } else {
                if (s.customExpenseCategories.none { it.equals(name, ignoreCase = true) }) {
                    repository.preferences.setCustomExpenseCategories(s.customExpenseCategories + name)
                }
            }
            message.value = "\"$name\" කාණ්ඩය එක් කරන ලදී!"
        }
    }

    fun removeCustomCategory(type: TransactionType, name: String) {
        viewModelScope.launch {
            val s = uiState.value.settings
            if (type == TransactionType.INCOME) {
                repository.preferences.setCustomIncomeCategories(s.customIncomeCategories.filterNot { it == name })
            } else {
                repository.preferences.setCustomExpenseCategories(s.customExpenseCategories.filterNot { it == name })
            }
        }
    }

    // ===== Loans / Naya =====
    fun addLoan(
        type: LoanType,
        person: String,
        amount: Double,
        dueDate: String,
        note: String,
        alsoRecordTransaction: Boolean
    ) {
        viewModelScope.launch {
            repository.addLoan(
                LoanRecord(
                    type = type,
                    person = person.trim(),
                    amount = amount,
                    paidAmount = 0.0,
                    dueDate = dueDate.trim(),
                    note = note.trim(),
                    timestamp = System.currentTimeMillis()
                )
            )
            if (alsoRecordTransaction) {
                repository.addTransaction(
                    WalletTransaction(
                        type = if (type == LoanType.GIVEN) TransactionType.EXPENSE else TransactionType.INCOME,
                        amount = amount,
                        category = if (type == LoanType.GIVEN) "Loan Given" else "Loan Received",
                        note = if (type == LoanType.GIVEN) "ණය දුන්නා: $person" else "ණය ගත්තා: $person",
                        timestamp = System.currentTimeMillis(),
                        source = TransactionSource.MANUAL
                    )
                )
            }
            message.value = if (type == LoanType.GIVEN) "ණය දුන්නා: $person" else "ණය ගත්තා: $person"
        }
    }

    fun updateLoan(loan: LoanRecord) {
        viewModelScope.launch {
            repository.updateLoan(loan)
            message.value = "ණය වාර්තාව යාවත්කාලීන කරන ලදී"
        }
    }

    fun deleteLoan(loan: LoanRecord) {
        viewModelScope.launch {
            repository.deleteLoan(loan)
            message.value = "ණය වාර්තාව මකා දමන ලදී"
        }
    }

    fun recordLoanRepayment(loan: LoanRecord, payAmount: Double, alsoRecordTransaction: Boolean) {
        viewModelScope.launch {
            val applied = payAmount.coerceIn(0.0, loan.remaining)
            if (applied <= 0.0) return@launch
            val updated = loan.copy(paidAmount = loan.paidAmount + applied)
            repository.updateLoan(updated)
            if (alsoRecordTransaction) {
                repository.addTransaction(
                    WalletTransaction(
                        type = if (loan.type == LoanType.GIVEN) TransactionType.INCOME else TransactionType.EXPENSE,
                        amount = applied,
                        category = if (loan.type == LoanType.GIVEN) "Loan Repaid" else "Loan Paid",
                        note = if (loan.type == LoanType.GIVEN) "${loan.person} ගෙන් ණය ලැබුණා" else "${loan.person} ට ණය ගෙවුවා",
                        timestamp = System.currentTimeMillis(),
                        source = TransactionSource.MANUAL
                    )
                )
            }
            message.value = if (updated.isSettled) "${loan.person} ගේ ණය පියවා අවසන්! ✓" else "ගෙවීම සටහන් කරන ලදී"
        }
    }

    // ===== SMS Scanning & Testing =====
    fun scanExistingSms(context: Context) {
        if (isScanning.value) return
        viewModelScope.launch {
            isScanning.value = true
            try {
                val senders = uiState.value.settings.customSenders
                val result = SmsInboxScanner.scanInbox(context, repository, senders)
                message.value = "SMS ${result.scannedCount} ක් පරීක්ෂා කළා • PB ${result.matchedCount} • අලුතින් ${result.addedCount} ක් එක් කළා"
            } catch (e: SecurityException) {
                message.value = "SMS අවසරය අවශ්‍යයි"
            } catch (e: Exception) {
                message.value = "Scan error: ${e.message}"
            } finally {
                isScanning.value = false
            }
        }
    }

    fun testParseSms(rawText: String): ParsedBankSms? = PeoplesBankSmsParser.parse(rawText)

    // ===== Settings =====
    fun setAutoSmsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.preferences.setAutoSmsEnabled(enabled)
            message.value = if (enabled) "SMS ස්වයංක්‍රීයව එක් කිරීම සක්‍රියයි" else "අතින් එක් කරන මාදිලිය (SMS අක්‍රියයි)"
        }
    }

    fun setOpeningBalance(amount: Double) {
        viewModelScope.launch {
            repository.preferences.setOpeningBalance(amount)
            message.value = "Opening balance updated"
        }
    }

    fun setPreferLatestSmsBalance(prefer: Boolean) {
        viewModelScope.launch { repository.preferences.setPreferLatestSmsBalance(prefer) }
    }

    fun setDarkMode(enabled: Boolean) {
        viewModelScope.launch { repository.preferences.setDarkMode(enabled) }
    }

    fun setCustomSenders(senders: String) {
        viewModelScope.launch {
            repository.preferences.setCustomSenders(senders)
            message.value = "Bank sender IDs saved"
        }
    }

    // ===== App Lock (4-digit PIN with salted PBKDF2-HMAC-SHA256) =====
    fun enableAppLock(pin: String) {
        viewModelScope.launch {
            repository.preferences.setAppLock(true, hashPinSalted(pin))
            message.value = "App Lock සක්‍රියයි! PIN සුරැකුණා."
        }
    }

    fun disableAppLock() {
        viewModelScope.launch {
            repository.preferences.setAppLock(false, "")
            message.value = "App Lock අක්‍රිය කරන ලදී"
        }
    }

    fun setAutoLockMinutes(minutes: Int) {
        viewModelScope.launch {
            repository.preferences.setAutoLockMinutes(minutes)
            message.value = if (minutes == 0) "ස්වයං අගුළු: එසැණින්" else "ස්වයං අගුළු: මිනිත්තු $minutes"
        }
    }

    fun setAppLanguage(languageCode: String) {
        viewModelScope.launch {
            repository.preferences.setAppLanguage(languageCode)
        }
    }

    fun setAppTheme(themeCode: String) {
        viewModelScope.launch {
            repository.preferences.setAppTheme(themeCode)
        }
    }

    fun verifyPin(pin: String): Boolean {
        val stored = uiState.value.settings.appLockPinHash
        if (stored.isBlank()) return false
        return if (stored.contains(":")) {
            val parts = stored.split(":", limit = 2)
            if (parts.size != 2) return false
            val salt = hexToBytes(parts[0])
            val expected = hexToBytes(parts[1])
            val actual = pbkdf2(pin, salt)
            MessageDigest.isEqual(expected, actual)
        } else {
            // Backwards compatibility for legacy unsalted SHA-256 hash
            MessageDigest.isEqual(
                stored.toByteArray(Charsets.UTF_8),
                legacySha256(pin).toByteArray(Charsets.UTF_8)
            )
        }
    }

    private fun hashPinSalted(pin: String): String {
        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)
        val derived = pbkdf2(pin, salt)
        return "${salt.toHex()}:${derived.toHex()}"
    }

    private fun pbkdf2(pin: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, 65_536, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec)
            .encoded
    }

    private fun legacySha256(pin: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("pbwallet_v1:$pin".toByteArray(Charsets.UTF_8))
        return digest.toHex()
    }

    private fun ByteArray.toHex(): String = joinToString("") { "%02x".format(it) }

    private fun hexToBytes(hex: String): ByteArray {
        val len = hex.length
        val out = ByteArray(len / 2)
        var i = 0
        while (i < len) {
            out[i / 2] = ((Character.digit(hex[i], 16) shl 4) + Character.digit(hex[i + 1], 16)).toByte()
            i += 2
        }
        return out
    }

    fun clearAllData() {
        viewModelScope.launch {
            repository.clearAll()
            message.value = "සියලු දත්ත Rs. 0.00 ලෙස මකා දමන ලදී!"
        }
    }

    // ===== Backup & Export =====
    fun shareCsvExport(context: Context) {
        viewModelScope.launch {
            val all = repository.getAllOnce()
            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
            val sb = StringBuilder()
            sb.appendLine("Date,Type,Amount (LKR),Category,Source,Bank Balance,Note")
            for (tx in all) {
                val safeNote = tx.note.replace("\"", "\"\"")
                sb.appendLine(
                    "\"${sdf.format(Date(tx.timestamp))}\",${tx.type.name},${tx.amount},\"${tx.category}\",${tx.source.name},${tx.bankBalanceAfter ?: ""},\"$safeNote\""
                )
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_SUBJECT, "PB Wallet Transactions CSV")
                putExtra(Intent.EXTRA_TEXT, sb.toString())
            }
            context.startActivity(Intent.createChooser(intent, "Export Transactions CSV"))
        }
    }

    suspend fun buildJsonBackup(): String {
        val allTx = repository.getAllOnce()
        val allLoans = repository.getAllLoansOnce()
        val s = uiState.value.settings
        val root = JSONObject()
        root.put("app", "PB Wallet")
        root.put("version", 2)
        root.put("exportedAt", SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).format(Date()))

        val settingsObj = JSONObject().apply {
            put("autoSmsEnabled", s.autoSmsEnabled)
            put("openingBalance", s.openingBalance)
            put("customSenders", s.customSenders)
            put("preferLatestSmsBalance", s.preferLatestSmsBalance)
            put("darkMode", s.darkMode)
            put("customIncomeCategories", JSONArray(s.customIncomeCategories))
            put("customExpenseCategories", JSONArray(s.customExpenseCategories))
        }
        root.put("settings", settingsObj)

        val txArr = JSONArray()
        allTx.forEach { t ->
            txArr.put(
                JSONObject().apply {
                    put("type", t.type.name)
                    put("amount", t.amount)
                    put("category", t.category)
                    put("note", t.note)
                    put("timestamp", t.timestamp)
                    put("source", t.source.name)
                    if (t.bankBalanceAfter != null) put("bankBalanceAfter", t.bankBalanceAfter)
                    if (t.accountHint != null) put("accountHint", t.accountHint)
                    if (t.smsSender != null) put("smsSender", t.smsSender)
                    if (t.rawSms != null) put("rawSms", t.rawSms)
                    if (t.smsHash != null) put("smsHash", t.smsHash)
                }
            )
        }
        root.put("transactions", txArr)

        val loanArr = JSONArray()
        allLoans.forEach { l ->
            loanArr.put(
                JSONObject().apply {
                    put("type", l.type.name)
                    put("person", l.person)
                    put("amount", l.amount)
                    put("paidAmount", l.paidAmount)
                    put("dueDate", l.dueDate)
                    put("note", l.note)
                    put("timestamp", l.timestamp)
                }
            )
        }
        root.put("loans", loanArr)

        return root.toString(2)
    }

    fun restoreFromJson(jsonText: String) {
        viewModelScope.launch {
            try {
                val root = JSONObject(jsonText)
                val txArr = root.getJSONArray("transactions")
                val loanArr = root.optJSONArray("loans") ?: JSONArray()

                repository.clearAll()

                root.optJSONObject("settings")?.let { s ->
                    repository.preferences.setAutoSmsEnabled(s.optBoolean("autoSmsEnabled", true))
                    repository.preferences.setOpeningBalance(s.optDouble("openingBalance", 0.0))
                    repository.preferences.setCustomSenders(
                        s.optString("customSenders", "PEOPLES,PB,PBL,PBANK,PEOPLESBANK")
                    )
                    repository.preferences.setPreferLatestSmsBalance(s.optBoolean("preferLatestSmsBalance", true))
                    repository.preferences.setDarkMode(s.optBoolean("darkMode", false))
                    s.optJSONArray("customIncomeCategories")?.let { arr ->
                        repository.preferences.setCustomIncomeCategories(List(arr.length()) { arr.optString(it) })
                    }
                    s.optJSONArray("customExpenseCategories")?.let { arr ->
                        repository.preferences.setCustomExpenseCategories(List(arr.length()) { arr.optString(it) })
                    }
                }

                for (i in 0 until txArr.length()) {
                    val o = txArr.getJSONObject(i)
                    val typeStr = o.optString("type", "EXPENSE")
                    val sourceStr = o.optString("source", "MANUAL")
                    repository.addTransaction(
                        WalletTransaction(
                            type = runCatching { TransactionType.valueOf(typeStr) }.getOrDefault(TransactionType.EXPENSE),
                            amount = o.optDouble("amount", 0.0),
                            category = o.optString("category", "Other"),
                            note = o.optString("note", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis()),
                            source = runCatching { TransactionSource.valueOf(sourceStr) }.getOrDefault(TransactionSource.MANUAL),
                            bankBalanceAfter = if (o.has("bankBalanceAfter") && !o.isNull("bankBalanceAfter")) o.optDouble("bankBalanceAfter") else null,
                            accountHint = o.optString("accountHint").takeIf { it.isNotBlank() },
                            smsSender = o.optString("smsSender").takeIf { it.isNotBlank() },
                            rawSms = o.optString("rawSms").takeIf { it.isNotBlank() },
                            smsHash = o.optString("smsHash").takeIf { it.isNotBlank() }
                        )
                    )
                }

                for (i in 0 until loanArr.length()) {
                    val o = loanArr.getJSONObject(i)
                    val typeStr = o.optString("type", "GIVEN")
                    repository.addLoan(
                        LoanRecord(
                            type = runCatching { LoanType.valueOf(typeStr) }.getOrDefault(LoanType.GIVEN),
                            person = o.optString("person", "Unknown"),
                            amount = o.optDouble("amount", 0.0),
                            paidAmount = o.optDouble("paidAmount", 0.0),
                            dueDate = o.optString("dueDate", ""),
                            note = o.optString("note", ""),
                            timestamp = o.optLong("timestamp", System.currentTimeMillis())
                        )
                    )
                }

                message.value = "Backup restored! (${txArr.length()} tx, ${loanArr.length()} naya)"
            } catch (e: Exception) {
                message.value = "Invalid backup file: ${e.message}"
            }
        }
    }
}

class WalletViewModelFactory(private val repository: WalletRepository) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(WalletViewModel::class.java)) {
            return WalletViewModel(repository) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
