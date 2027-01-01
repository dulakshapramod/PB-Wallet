package com.wallet.peoplesbank.sms

import com.wallet.peoplesbank.data.TransactionSource
import com.wallet.peoplesbank.data.TransactionType
import com.wallet.peoplesbank.data.WalletTransaction
import java.security.MessageDigest
import java.util.Locale

data class ParsedBankSms(
    val type: TransactionType,
    val amount: Double,
    val availableBalance: Double?,
    val accountHint: String?,
    val category: String,
    val note: String
)

object PeoplesBankSmsParser {

    private val IGNORE_KEYWORDS = listOf(
        "otp",
        "one time password",
        "verification code",
        "passcode",
        "pin is",
        "login alert",
        "logged in",
        "do not share",
        "promotion",
        "offer",
        "win ",
        "discount"
    )

    private val INCOME_KEYWORDS = listOf(
        "credited",
        "credit of",
        "credit alert",
        "deposited",
        "deposit of",
        "cash deposit",
        "received",
        "salary",
        "interest credited",
        "refund",
        "reversed",
        "reversal",
        "inward",
        "cr."
    )

    private val EXPENSE_KEYWORDS = listOf(
        "debited",
        "debit of",
        "debit alert",
        "withdrawn",
        "withdrawal",
        "atm",
        "purchase",
        "pos ",
        "paid",
        "payment",
        "spent",
        "used for",
        "charged",
        "fee",
        "outward",
        "transfer to",
        "cefts",
        "qr ",
        "bill ",
        "dr."
    )

    // Matches amounts like: LKR 12,345.67 | Rs. 5000 | Rs 1,250.50 | LKR12,000.00
    private val AMOUNT_REGEX = Regex(
        """(?i)(?:LKR|RS\.?|SLR)\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    // Matches balance phrases like: Avail Bal: LKR 45,000.00 | Avl Bal Rs.12,340.50 | Balance is LKR 5,000
    private val BALANCE_REGEX = Regex(
        """(?i)(?:avail(?:able)?\.?\s*bal(?:ance)?|avl\.?\s*bal(?:ance)?|bal(?:ance)?(?:\s+is)?|a\.?bal)\s*[:=\-]?\s*(?:LKR|RS\.?|SLR)?\s*([0-9][0-9,]*(?:\.[0-9]{1,2})?)"""
    )

    // Matches account/card hints like A/C XXXX1234, Acct 001-XXXX-1234, Card ending 4567
    private val ACCOUNT_REGEX = Regex(
        """(?i)(?:a/?c(?:\s*no\.?)?|acct(?:\s*no\.?)?|account(?:\s*no\.?)?|card(?:\s*ending)?)\s*[:\-]?\s*([xX*0-9\-]{4,20})"""
    )

    // Matches merchant/location after "at" or "to"
    private val MERCHANT_REGEX = Regex(
        """(?i)\b(?:at|to|from)\s+([A-Za-z0-9][A-Za-z0-9 &.,'/\-]{2,36}?)(?:\s+on\b|\s+via\b|\s+avail|\s+avl|\s+bal|\.|\n|$)"""
    )

    // All major Sri Lankan banks & wallets mapped to display names
    private val KNOWN_BANKS: List<Pair<String, List<String>>> = listOf(
        "People's Bank" to listOf("PEOPLESBANK", "PEOPLES", "PBANK", "PBL", "PB"),
        "BOC" to listOf("BANKOFCEYLON", "BOC"),
        "Commercial Bank" to listOf("COMBANK", "COMMERCIALBANK", "COMMERCIAL", "COMB"),
        "HNB" to listOf("HATTONNATIONAL", "HNB"),
        "Sampath Bank" to listOf("SAMPATHBANK", "SAMPATH", "VISHWA"),
        "NSB" to listOf("NATIONALSAVINGS", "NSB"),
        "Seylan Bank" to listOf("SEYLANBANK", "SEYLAN"),
        "NDB Bank" to listOf("NDBBANK", "NEOS", "NDB"),
        "NTB / FriMi" to listOf("NATIONSTRUST", "FRIMI", "NTB"),
        "DFCC Bank" to listOf("DFCCBANK", "DFCC"),
        "Pan Asia Bank" to listOf("PANASIABANK", "PANASIA", "PABC"),
        "Union Bank" to listOf("UNIONBANK", "UBGO"),
        "Amana Bank" to listOf("AMANABANK", "AMANA"),
        "Cargills Bank" to listOf("CARGILLSBANK", "CARGILLS"),
        "SDB Bank" to listOf("SDBBANK", "SANASA", "SDB"),
        "LOLC" to listOf("LOLCFINANCE", "LOLC"),
        "eZ Cash" to listOf("EZCASH"),
        "mCash" to listOf("MCASH")
    )

    fun detectBankName(sender: String, body: String): String {
        val normalizedSender = sender.uppercase(Locale.ROOT).replace("[^A-Z0-9]".toRegex(), "")
        val normalizedBody = body.uppercase(Locale.ROOT).replace("[^A-Z0-9]".toRegex(), "")

        for ((displayName, tokens) in KNOWN_BANKS) {
            if (tokens.any { token ->
                    normalizedSender == token ||
                        (token.length >= 3 && normalizedSender.contains(token)) ||
                        (token.length <= 2 && normalizedSender.startsWith(token))
                }
            ) {
                return displayName
            }
        }
        for ((displayName, tokens) in KNOWN_BANKS) {
            if (tokens.any { token -> token.length >= 4 && normalizedBody.contains(token) }) {
                return displayName
            }
        }
        return "Bank"
    }

    fun isPeoplesBankSender(sender: String, body: String, configuredSendersCsv: String): Boolean {
        val normalizedSender = sender.uppercase(Locale.ROOT).replace("[^A-Z0-9]".toRegex(), "")
        val normalizedBody = body.lowercase(Locale.ROOT)

        val senderTokens = configuredSendersCsv
            .split(",")
            .map { it.trim().uppercase(Locale.ROOT).replace("[^A-Z0-9]".toRegex(), "") }
            .filter { it.isNotEmpty() }

        val customMatches = senderTokens.any { token ->
            normalizedSender == token ||
                (normalizedSender.contains(token) && (token.length >= 4 || normalizedSender.startsWith(token)))
        }

        val knownBankMatches = detectBankName(sender, body) != "Bank"

        val bodyMentionsPeoples = normalizedBody.contains("people's bank") ||
            normalizedBody.contains("peoples bank") ||
            normalizedBody.contains("peoplesbank")

        return customMatches || knownBankMatches || bodyMentionsPeoples
    }

    fun parse(body: String, sender: String = ""): ParsedBankSms? {
        val lower = body.lowercase(Locale.ROOT)

        // Ignore OTPs, logins, promos unless it clearly looks like a balance transaction
        if (IGNORE_KEYWORDS.any { lower.contains(it) }) {
            return null
        }

        val isIncome = INCOME_KEYWORDS.any { lower.contains(it) } ||
            Regex("""(?i)\bCR\b""").containsMatchIn(body)
        val isExpense = EXPENSE_KEYWORDS.any { lower.contains(it) } ||
            Regex("""(?i)\bDR\b""").containsMatchIn(body)

        if (!isIncome && !isExpense) return null

        val type = when {
            isIncome && !isExpense -> TransactionType.INCOME
            isExpense && !isIncome -> TransactionType.EXPENSE
            else -> {
                // If both keywords appear (e.g., "debited ... reversal" or "credited from ATM"),
                // prefer whichever keyword appears first in the message.
                val firstIncome = INCOME_KEYWORDS.mapNotNull { kw -> lower.indexOf(kw).takeIf { it >= 0 } }.minOrNull() ?: Int.MAX_VALUE
                val firstExpense = EXPENSE_KEYWORDS.mapNotNull { kw -> lower.indexOf(kw).takeIf { it >= 0 } }.minOrNull() ?: Int.MAX_VALUE
                if (firstIncome < firstExpense) TransactionType.INCOME else TransactionType.EXPENSE
            }
        }

        val balanceMatch = BALANCE_REGEX.find(body)
        val availableBalance = balanceMatch?.groupValues?.getOrNull(1)?.toCleanAmount()

        // Find transaction amount: first currency match that isn't the balance match itself
        val amountMatch = AMOUNT_REGEX.findAll(body).firstOrNull { match ->
            balanceMatch == null || match.range.first < balanceMatch.range.first || match.range.last > balanceMatch.range.last
        } ?: AMOUNT_REGEX.find(body)

        val amount = amountMatch?.groupValues?.getOrNull(1)?.toCleanAmount() ?: return null
        if (amount <= 0.0) return null

        val rawAccount = ACCOUNT_REGEX.find(body)?.groupValues?.getOrNull(1)?.trim()
        val accountHint = rawAccount?.let {
            val digits = it.filter { ch -> ch.isDigit() }
            if (digits.length >= 4) "****${digits.takeLast(4)}" else it
        }

        val bankName = detectBankName(sender, body)
        val category = inferCategory(type, lower)
        val merchant = MERCHANT_REGEX.find(body)?.groupValues?.getOrNull(1)?.trim()
        val note = buildNote(bankName, type, category, merchant, accountHint)

        return ParsedBankSms(
            type = type,
            amount = amount,
            availableBalance = availableBalance,
            accountHint = accountHint,
            category = category,
            note = note
        )
    }

    fun toTransaction(
        sender: String,
        body: String,
        timestampMillis: Long
    ): WalletTransaction? {
        val parsed = parse(body, sender) ?: return null
        return WalletTransaction(
            type = parsed.type,
            amount = parsed.amount,
            category = parsed.category,
            note = parsed.note,
            timestamp = timestampMillis,
            source = TransactionSource.SMS,
            bankBalanceAfter = parsed.availableBalance,
            accountHint = parsed.accountHint,
            smsSender = sender,
            rawSms = body.trim(),
            smsHash = computeHash(sender, body, timestampMillis)
        )
    }

    private fun inferCategory(type: TransactionType, lower: String): String {
        return if (type == TransactionType.INCOME) {
            when {
                lower.contains("salary") -> "Salary"
                lower.contains("interest") -> "Interest"
                lower.contains("deposit") -> "Bank Deposit"
                lower.contains("transfer") || lower.contains("cefts") -> "Transfer In"
                else -> "Bank Deposit"
            }
        } else {
            when {
                lower.contains("atm") || lower.contains("withdraw") -> "ATM / Cash"
                lower.contains("pos") || lower.contains("purchase") || lower.contains("card") -> "Card Payment"
                lower.contains("bill") || lower.contains("electricity") || lower.contains("water") || lower.contains("ceb") -> "Bills"
                lower.contains("reload") || lower.contains("dialog") || lower.contains("mobitel") || lower.contains("hutch") || lower.contains("airtel") -> "Reload / Data"
                lower.contains("transfer") || lower.contains("cefts") || lower.contains("qr") -> "Transfer Out"
                lower.contains("food") || lower.contains("keells") || lower.contains("cargills") || lower.contains("arpico") || lower.contains("super") -> "Food"
                lower.contains("uber") || lower.contains("pickme") || lower.contains("fuel") || lower.contains("shed") -> "Transport"
                else -> "Other"
            }
        }
    }

    private fun buildNote(
        bankName: String,
        type: TransactionType,
        category: String,
        merchant: String?,
        accountHint: String?
    ): String {
        val base = when {
            !merchant.isNullOrBlank() && merchant.length <= 32 -> "$bankName • $merchant"
            type == TransactionType.INCOME -> "$bankName $category"
            else -> "$bankName $category"
        }
        return if (!accountHint.isNullOrBlank()) "$base ($accountHint)" else base
    }

    private fun String.toCleanAmount(): Double? {
        return this.replace(",", "").trim().toDoubleOrNull()
    }

    private fun computeHash(sender: String, body: String, timestampMillis: Long): String {
        // Bucket timestamp to the nearest 2 seconds so dual-broadcast/rescan never duplicates
        val bucket = timestampMillis / 2000L
        val raw = "${sender.trim().uppercase(Locale.ROOT)}|${body.trim()}|$bucket"
        val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
