package com.wallet.peoplesbank.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore by preferencesDataStore(name = "pb_wallet_prefs")

data class WalletSettings(
    val autoSmsEnabled: Boolean = true,
    val openingBalance: Double = 0.0,
    val customSenders: String = "PEOPLES,PB,PBL,PBANK,PEOPLESBANK",
    val preferLatestSmsBalance: Boolean = true,
    val darkMode: Boolean = false,
    val customIncomeCategories: List<String> = emptyList(),
    val customExpenseCategories: List<String> = emptyList(),
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val autoLockMinutes: Int = 5,
    val appLanguage: String = "SINHALA",
    val appTheme: String = "DEFAULT"
)

class WalletPreferences(private val context: Context) {
    /** Fast synchronous cache so dark mode, language & lock state never flash on startup. */
    private val fastPrefs = context.getSharedPreferences("pb_wallet_fast", Context.MODE_PRIVATE)

    private object Keys {
        val AUTO_SMS_ENABLED = booleanPreferencesKey("auto_sms_enabled")
        val OPENING_BALANCE = doublePreferencesKey("opening_balance")
        val CUSTOM_SENDERS = stringPreferencesKey("custom_senders")
        val PREFER_LATEST_SMS_BALANCE = booleanPreferencesKey("prefer_latest_sms_balance")
        val DARK_MODE = booleanPreferencesKey("dark_mode")
        val CUSTOM_INCOME_CATS = stringPreferencesKey("custom_income_cats")
        val CUSTOM_EXPENSE_CATS = stringPreferencesKey("custom_expense_cats")
        val APP_LOCK_ENABLED = booleanPreferencesKey("app_lock_enabled")
        val APP_LOCK_PIN_HASH = stringPreferencesKey("app_lock_pin_hash")
        val AUTO_LOCK_MINUTES = intPreferencesKey("auto_lock_minutes")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val APP_THEME = stringPreferencesKey("app_theme")
    }

    fun readInitialSettings(): WalletSettings = WalletSettings(
        darkMode = fastPrefs.getBoolean("dark_mode", false),
        appLanguage = fastPrefs.getString("app_language", "SINHALA") ?: "SINHALA",
        appLockEnabled = fastPrefs.getBoolean("app_lock_enabled", false),
        autoLockMinutes = fastPrefs.getInt("auto_lock_minutes", 5),
        appTheme = fastPrefs.getString("app_theme", "DEFAULT") ?: "DEFAULT"
    )

    val settings: Flow<WalletSettings> = context.dataStore.data.map { prefs ->
        val dark = prefs[Keys.DARK_MODE] ?: fastPrefs.getBoolean("dark_mode", false)
        val lang = prefs[Keys.APP_LANGUAGE] ?: (fastPrefs.getString("app_language", "SINHALA") ?: "SINHALA")
        val lockOn = prefs[Keys.APP_LOCK_ENABLED] ?: fastPrefs.getBoolean("app_lock_enabled", false)
        val lockMins = prefs[Keys.AUTO_LOCK_MINUTES] ?: fastPrefs.getInt("auto_lock_minutes", 5)
        val theme = prefs[Keys.APP_THEME] ?: (fastPrefs.getString("app_theme", "DEFAULT") ?: "DEFAULT")

        // Keep fast cache synced on upgrades too
        fastPrefs.edit()
            .putBoolean("dark_mode", dark)
            .putString("app_language", lang)
            .putBoolean("app_lock_enabled", lockOn)
            .putInt("auto_lock_minutes", lockMins)
            .putString("app_theme", theme)
            .apply()

        WalletSettings(
            autoSmsEnabled = prefs[Keys.AUTO_SMS_ENABLED] ?: true,
            openingBalance = prefs[Keys.OPENING_BALANCE] ?: 0.0,
            customSenders = prefs[Keys.CUSTOM_SENDERS] ?: "PEOPLES,PB,PBL,PBANK,PEOPLESBANK",
            preferLatestSmsBalance = prefs[Keys.PREFER_LATEST_SMS_BALANCE] ?: true,
            darkMode = dark,
            customIncomeCategories = decodeList(prefs[Keys.CUSTOM_INCOME_CATS]),
            customExpenseCategories = decodeList(prefs[Keys.CUSTOM_EXPENSE_CATS]),
            appLockEnabled = lockOn,
            appLockPinHash = prefs[Keys.APP_LOCK_PIN_HASH] ?: "",
            autoLockMinutes = lockMins,
            appLanguage = lang,
            appTheme = theme
        )
    }

    suspend fun setAutoSmsEnabled(enabled: Boolean) {
        context.dataStore.edit { it[Keys.AUTO_SMS_ENABLED] = enabled }
    }

    suspend fun setOpeningBalance(amount: Double) {
        context.dataStore.edit { it[Keys.OPENING_BALANCE] = amount }
    }

    suspend fun setCustomSenders(senders: String) {
        context.dataStore.edit { it[Keys.CUSTOM_SENDERS] = senders }
    }

    suspend fun setPreferLatestSmsBalance(prefer: Boolean) {
        context.dataStore.edit { it[Keys.PREFER_LATEST_SMS_BALANCE] = prefer }
    }

    suspend fun setDarkMode(enabled: Boolean) {
        fastPrefs.edit().putBoolean("dark_mode", enabled).apply()
        context.dataStore.edit { it[Keys.DARK_MODE] = enabled }
    }

    suspend fun setCustomIncomeCategories(list: List<String>) {
        context.dataStore.edit { it[Keys.CUSTOM_INCOME_CATS] = encodeList(list) }
    }

    suspend fun setCustomExpenseCategories(list: List<String>) {
        context.dataStore.edit { it[Keys.CUSTOM_EXPENSE_CATS] = encodeList(list) }
    }

    suspend fun setAppLock(enabled: Boolean, pinHash: String) {
        fastPrefs.edit().putBoolean("app_lock_enabled", enabled).apply()
        context.dataStore.edit {
            it[Keys.APP_LOCK_ENABLED] = enabled
            it[Keys.APP_LOCK_PIN_HASH] = pinHash
        }
    }

    suspend fun setAutoLockMinutes(minutes: Int) {
        fastPrefs.edit().putInt("auto_lock_minutes", minutes).apply()
        context.dataStore.edit { it[Keys.AUTO_LOCK_MINUTES] = minutes }
    }

    suspend fun setAppLanguage(languageCode: String) {
        fastPrefs.edit().putString("app_language", languageCode).apply()
        context.dataStore.edit { it[Keys.APP_LANGUAGE] = languageCode }
    }

    suspend fun setAppTheme(themeCode: String) {
        fastPrefs.edit().putString("app_theme", themeCode).apply()
        context.dataStore.edit { it[Keys.APP_THEME] = themeCode }
    }

    private fun encodeList(list: List<String>): String =
        list.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString("||")

    private fun decodeList(raw: String?): List<String> =
        raw?.split("||")?.map { it.trim() }?.filter { it.isNotEmpty() } ?: emptyList()
}
