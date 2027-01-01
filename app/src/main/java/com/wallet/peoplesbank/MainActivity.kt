package com.wallet.peoplesbank

import android.Manifest
import android.app.Activity
import android.app.KeyguardManager
import android.app.UiModeManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.PersonAddAlt1
import androidx.compose.material.icons.rounded.PieChart
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.wallet.peoplesbank.data.LoanRecord
import com.wallet.peoplesbank.data.TransactionType
import com.wallet.peoplesbank.data.WalletTransaction
import com.wallet.peoplesbank.ui.WalletViewModel
import com.wallet.peoplesbank.ui.WalletViewModelFactory
import com.wallet.peoplesbank.ui.screens.AddEditLoanDialog
import com.wallet.peoplesbank.ui.screens.AddEditTransactionDialog
import com.wallet.peoplesbank.ui.screens.HistoryScreen
import com.wallet.peoplesbank.ui.screens.HomeScreen
import com.wallet.peoplesbank.ui.screens.LoansScreen
import com.wallet.peoplesbank.ui.screens.PermissionGateScreen
import com.wallet.peoplesbank.ui.screens.PinLockScreen
import com.wallet.peoplesbank.ui.screens.RepayLoanDialog
import com.wallet.peoplesbank.ui.screens.SummarySettingsScreen
import com.wallet.peoplesbank.ui.theme.AppLanguage
import com.wallet.peoplesbank.ui.theme.AppThemeStyle
import com.wallet.peoplesbank.ui.theme.PBWalletTheme
import com.wallet.peoplesbank.ui.theme.appStrings
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class AppTab(val icon: ImageVector) {
    HOME(Icons.Rounded.Home),
    HISTORY(Icons.Rounded.ReceiptLong),
    LOANS(Icons.Rounded.PersonAddAlt1),
    SUMMARY(Icons.Rounded.PieChart)
}

class MainActivity : ComponentActivity() {
    private val viewModel: WalletViewModel by viewModels {
        WalletViewModelFactory((application as PBWalletApp).repository)
    }

    private var onTouchCallback: (() -> Unit)? = null

    override fun onUserInteraction() {
        super.onUserInteraction()
        onTouchCallback?.invoke()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val fastPrefs = getSharedPreferences("pb_wallet_fast", Context.MODE_PRIVATE)
        val initialDark = fastPrefs.getBoolean("dark_mode", false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getSystemService(UiModeManager::class.java).setApplicationNightMode(
                if (initialDark) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
            )
        }
        val initialTheme = fastPrefs.getString("app_theme", "DEFAULT") ?: "DEFAULT"
        val bgColorInt = when {
            initialDark && initialTheme == "OCEAN" -> android.graphics.Color.parseColor("#070F24")
            initialDark && initialTheme == "PURPLE" -> android.graphics.Color.parseColor("#0F081F")
            initialDark && initialTheme == "SUNSET" -> android.graphics.Color.parseColor("#170B12")
            initialDark && initialTheme == "GOLD" -> android.graphics.Color.parseColor("#12100B")
            initialDark && initialTheme == "TEAL" -> android.graphics.Color.parseColor("#071716")
            initialDark -> android.graphics.Color.parseColor("#0F1714")
            initialTheme == "OCEAN" -> android.graphics.Color.parseColor("#EEF2FF")
            initialTheme == "PURPLE" -> android.graphics.Color.parseColor("#F5F3FF")
            initialTheme == "SUNSET" -> android.graphics.Color.parseColor("#FFF5F7")
            initialTheme == "GOLD" -> android.graphics.Color.parseColor("#FFFBEB")
            initialTheme == "TEAL" -> android.graphics.Color.parseColor("#F0FDFA")
            else -> android.graphics.Color.parseColor("#EEF3F0")
        }
        // Paint native Android window BEFORE Compose loads so there is ZERO white/light flash!
        window.setBackgroundDrawable(ColorDrawable(bgColorInt))
        @Suppress("DEPRECATION")
        window.statusBarColor = bgColorInt
        @Suppress("DEPRECATION")
        window.navigationBarColor = bgColorInt

        super.onCreate(savedInstanceState)
        setContent {
            val uiState by viewModel.uiState.collectAsState()
            val settings = uiState.settings
            LaunchedEffect(uiState.settingsLoaded, settings.darkMode) {
                if (uiState.settingsLoaded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    getSystemService(UiModeManager::class.java).setApplicationNightMode(
                        if (settings.darkMode) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO
                    )
                }
            }
            val selectedLang = runCatching { AppLanguage.valueOf(settings.appLanguage) }
                .getOrDefault(AppLanguage.SINHALA)
            val selectedTheme = runCatching { AppThemeStyle.valueOf(settings.appTheme) }
                .getOrDefault(AppThemeStyle.DEFAULT)
            PBWalletTheme(
                darkTheme = settings.darkMode,
                language = selectedLang,
                themeStyle = selectedTheme
            ) {
                val background = MaterialTheme.colorScheme.background
                val activityWindow = window
                SideEffect {
                    val color = background.toArgb()
                    activityWindow.setBackgroundDrawable(ColorDrawable(color))
                    @Suppress("DEPRECATION")
                    activityWindow.statusBarColor = color
                    @Suppress("DEPRECATION")
                    activityWindow.navigationBarColor = color
                    WindowCompat.getInsetsController(activityWindow, activityWindow.decorView).apply {
                        isAppearanceLightStatusBars = !settings.darkMode
                        isAppearanceLightNavigationBars = !settings.darkMode
                    }
                }
                WalletAppRoot(
                    viewModel = viewModel,
                    registerTouchCallback = { cb -> onTouchCallback = cb }
                )
            }
        }
    }
}

@Composable
private fun WalletAppRoot(
    viewModel: WalletViewModel,
    registerTouchCallback: ((() -> Unit) -> Unit)
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val uiState by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(AppTab.HOME) }
    var showAddTxDialog by remember { mutableStateOf(false) }
    var addDialogType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var editingTx by remember { mutableStateOf<WalletTransaction?>(null) }

    var showLoanDialog by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var repayingLoan by remember { mutableStateOf<LoanRecord?>(null) }

    // ===== App Lock + Auto-Lock (starts locked instantly if cached enabled) =====
    var isUnlocked by remember { mutableStateOf(false) }
    LaunchedEffect(uiState.settingsLoaded, uiState.settings.appLockEnabled) {
        if (uiState.settingsLoaded && !uiState.settings.appLockEnabled) {
            isUnlocked = true
        }
    }
    var lastActiveTime by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var stoppedAt by remember { mutableLongStateOf(0L) }

    DisposableEffect(Unit) {
        registerTouchCallback {
            lastActiveTime = System.currentTimeMillis()
        }
        onDispose { }
    }

    // Idle check while app is open untouched for selected auto-lock time
    val autoLockMinutes = uiState.settings.autoLockMinutes
    val timeoutMs = if (autoLockMinutes <= 0) 0L else autoLockMinutes * 60_000L

    LaunchedEffect(isUnlocked, uiState.settings.appLockEnabled, autoLockMinutes) {
        if (isUnlocked &&
            uiState.settings.appLockEnabled &&
            uiState.settings.appLockPinHash.isNotEmpty() &&
            timeoutMs > 0L
        ) {
            while (true) {
                delay(10_000L)
                if (System.currentTimeMillis() - lastActiveTime >= timeoutMs) {
                    isUnlocked = false
                    break
                }
            }
        }
    }

    // ===== Permissions Gate =====
    fun checkSmsPermission(): Boolean {
        val read = ContextCompat.checkSelfPermission(context, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED
        val recv = ContextCompat.checkSelfPermission(context, Manifest.permission.RECEIVE_SMS) == PackageManager.PERMISSION_GRANTED
        return read && recv
    }

    var hasSmsPermission by remember { mutableStateOf(checkSmsPermission()) }
    var showSettingsHint by remember { mutableStateOf(false) }
    var hasAutoScannedOnce by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val granted = (results[Manifest.permission.READ_SMS] == true) &&
            (results[Manifest.permission.RECEIVE_SMS] == true)
        hasSmsPermission = granted
        if (granted) {
            showSettingsHint = false
            if (!hasAutoScannedOnce) {
                hasAutoScannedOnce = true
                viewModel.scanExistingSms(context)
            }
        } else {
            showSettingsHint = true
        }
    }

    fun requestPermissions() {
        val perms = buildList {
            add(Manifest.permission.READ_SMS)
            add(Manifest.permission.RECEIVE_SMS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }.toTypedArray()
        permissionLauncher.launch(perms)
    }

    fun openAppSettings() {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
        }
        context.startActivity(intent)
    }

    // Re-check permission & auto-lock background timeout on ON_RESUME / ON_PAUSE
    DisposableEffect(lifecycleOwner, uiState.settings.appLockEnabled, autoLockMinutes) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_STOP -> {
                    stoppedAt = android.os.SystemClock.elapsedRealtime()
                    if (uiState.settings.appLockEnabled &&
                        uiState.settings.appLockPinHash.isNotEmpty() &&
                        timeoutMs == 0L
                    ) {
                        isUnlocked = false
                    }
                }
                Lifecycle.Event.ON_RESUME -> {
                    val grantedNow = checkSmsPermission()
                    if (grantedNow && !hasSmsPermission) {
                        hasSmsPermission = true
                        showSettingsHint = false
                        if (!hasAutoScannedOnce) {
                            hasAutoScannedOnce = true
                            viewModel.scanExistingSms(context)
                        }
                    } else {
                        hasSmsPermission = grantedNow
                    }

                    if (uiState.settings.appLockEnabled &&
                        uiState.settings.appLockPinHash.isNotEmpty() &&
                        stoppedAt != 0L && timeoutMs > 0L &&
                        android.os.SystemClock.elapsedRealtime() - stoppedAt >= timeoutMs
                    ) {
                        isUnlocked = false
                    }
                    stoppedAt = 0L
                    lastActiveTime = System.currentTimeMillis()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // JSON Backup & Restore launchers (Storage Access Framework)
    val backupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val json = viewModel.buildJsonBackup()
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(json.toByteArray(Charsets.UTF_8))
                }
                snackbarHostState.showSnackbar("Backup saved successfully!")
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                if (!text.isNullOrBlank()) {
                    viewModel.restoreFromJson(text)
                }
            }
        }
    }

    LaunchedEffect(uiState.statusMessage) {
        val msg = uiState.statusMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearStatusMessage()
    }

    // Keep wallet content hidden until persisted security settings have loaded.
    if (!uiState.settingsLoaded) return

    // 1. Mandatory Permission Gate on startup before entering app
    if (!hasSmsPermission) {
        PermissionGateScreen(
            hasSmsPermission = hasSmsPermission,
            showSettingsHint = showSettingsHint,
            onSelectLanguage = { lang -> viewModel.setAppLanguage(lang.name) },
            onRequestPermissions = ::requestPermissions,
            onOpenAppSettings = ::openAppSettings
        )
        return
    }

    // Forgot PIN recovery using Phone Screen Lock (PIN / Pattern / Password / Fingerprint)
    val s = appStrings()
    val deviceLockLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.disableAppLock()
            isUnlocked = true
            lastActiveTime = System.currentTimeMillis()
            scope.launch { snackbarHostState.showSnackbar(s.pinResetSuccessMsg) }
        }
    }

    fun launchForgotPinWithPhoneLock() {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (!km.isDeviceSecure) {
            scope.launch { snackbarHostState.showSnackbar(s.noDeviceLockMsg) }
            return
        }
        @Suppress("DEPRECATION")
        val intent = km.createConfirmDeviceCredentialIntent(s.forgotPinTitle, s.forgotPinDesc)
        if (intent != null) {
            deviceLockLauncher.launch(intent)
        } else {
            scope.launch { snackbarHostState.showSnackbar(s.noDeviceLockMsg) }
        }
    }

    // Instant lock screen switch — zero double-composition overhead on low-end phones
    if (uiState.settings.appLockEnabled && !isUnlocked) {
        PinLockScreen(
            onVerifyPin = viewModel::verifyPin,
            onForgotPin = ::launchForgotPinWithPhoneLock,
            onUnlocked = {
                lastActiveTime = System.currentTimeMillis()
                isUnlocked = true
            }
        )
        return
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        floatingActionButton = {
            if (currentTab != AppTab.SUMMARY) {
                FloatingActionButton(
                    onClick = {
                        if (currentTab == AppTab.LOANS) {
                            editingLoan = null
                            showLoanDialog = true
                        } else {
                            editingTx = null
                            addDialogType = TransactionType.EXPENSE
                            showAddTxDialog = true
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.primary
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = "Add")
                }
            }
        },
        bottomBar = {
            val s = appStrings()
            NavigationBar {
                AppTab.entries.forEach { tab ->
                    val label = when (tab) {
                        AppTab.HOME -> s.tabHome
                        AppTab.HISTORY -> s.tabHistory
                        AppTab.LOANS -> s.tabLoans
                        AppTab.SUMMARY -> s.tabSettings
                    }
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = { Icon(tab.icon, contentDescription = label) },
                        label = { Text(label) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(modifier = Modifier.padding(innerPadding)) {
            when (currentTab) {
                AppTab.HOME -> HomeScreen(
                    uiState = uiState,
                    hasSmsPermission = hasSmsPermission,
                    onToggleDarkMode = { viewModel.setDarkMode(!uiState.settings.darkMode) },
                    onToggleAutoSms = { viewModel.setAutoSmsEnabled(!uiState.settings.autoSmsEnabled) },
                    onRequestSmsPermission = ::requestPermissions,
                    onScanSms = {
                        if (hasSmsPermission) viewModel.scanExistingSms(context) else requestPermissions()
                    },
                    onQuickAdd = { type ->
                        editingTx = null
                        addDialogType = type
                        showAddTxDialog = true
                    },
                    onAddLoanClick = {
                        editingLoan = null
                        showLoanDialog = true
                    },
                    onOpenLoansTab = { currentTab = AppTab.LOANS },
                    onEditTransaction = { tx ->
                        editingTx = tx
                        showAddTxDialog = true
                    },
                    onSeeAllClick = { currentTab = AppTab.HISTORY }
                )

                AppTab.HISTORY -> HistoryScreen(
                    uiState = uiState,
                    onEditTransaction = { tx ->
                        editingTx = tx
                        showAddTxDialog = true
                    }
                )

                AppTab.LOANS -> LoansScreen(
                    uiState = uiState,
                    onAddClick = {
                        editingLoan = null
                        showLoanDialog = true
                    },
                    onEditLoan = { loan ->
                        editingLoan = loan
                        showLoanDialog = true
                    },
                    onRepayLoan = { loan ->
                        repayingLoan = loan
                    }
                )

                AppTab.SUMMARY -> SummarySettingsScreen(
                    uiState = uiState,
                    onToggleAutoSms = viewModel::setAutoSmsEnabled,
                    onTogglePreferSmsBalance = viewModel::setPreferLatestSmsBalance,
                    onToggleDarkMode = viewModel::setDarkMode,
                    onSelectLanguage = { lang -> viewModel.setAppLanguage(lang.name) },
                    onSelectTheme = { style -> viewModel.setAppTheme(style.name) },
                    onSaveOpeningBalance = viewModel::setOpeningBalance,
                    onSaveSenders = viewModel::setCustomSenders,
                    onEnableAppLock = { pin ->
                        viewModel.enableAppLock(pin)
                        lastActiveTime = System.currentTimeMillis()
                        isUnlocked = true
                    },
                    onDisableAppLock = {
                        viewModel.disableAppLock()
                        isUnlocked = true
                    },
                    onSetAutoLockMinutes = viewModel::setAutoLockMinutes,
                    onLockNow = { isUnlocked = false },
                    onScanSms = {
                        if (hasSmsPermission) viewModel.scanExistingSms(context) else requestPermissions()
                    },
                    onTestParseSms = viewModel::testParseSms,
                    onBackupJson = {
                        val dateTag = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
                        backupLauncher.launch("pb-wallet-backup-$dateTag.json")
                    },
                    onRestoreJson = {
                        restoreLauncher.launch(arrayOf("application/json", "*/*"))
                    },
                    onExportCsv = { viewModel.shareCsvExport(context) },
                    onClearAll = viewModel::clearAllData
                )
            }
        }
    }

    if (showAddTxDialog) {
        AddEditTransactionDialog(
            initialType = addDialogType,
            existing = editingTx,
            customIncomeCategories = uiState.settings.customIncomeCategories,
            customExpenseCategories = uiState.settings.customExpenseCategories,
            onAddCustomCategory = viewModel::addCustomCategory,
            onRemoveCustomCategory = viewModel::removeCustomCategory,
            onDismiss = {
                showAddTxDialog = false
                editingTx = null
            },
            onSave = { type, amount, category, note ->
                val current = editingTx
                if (current == null) {
                    viewModel.addManualTransaction(type, amount, category, note)
                } else {
                    viewModel.updateTransaction(
                        current.copy(type = type, amount = amount, category = category, note = note.ifBlank { category })
                    )
                }
                showAddTxDialog = false
                editingTx = null
            },
            onDelete = { tx ->
                viewModel.deleteTransaction(tx)
                showAddTxDialog = false
                editingTx = null
            }
        )
    }

    if (showLoanDialog) {
        AddEditLoanDialog(
            existing = editingLoan,
            onDismiss = {
                showLoanDialog = false
                editingLoan = null
            },
            onSave = { type, person, amount, dueDate, note, alsoRecordTx ->
                val current = editingLoan
                if (current == null) {
                    viewModel.addLoan(type, person, amount, dueDate, note, alsoRecordTx)
                } else {
                    viewModel.updateLoan(
                        current.copy(type = type, person = person, amount = amount, dueDate = dueDate, note = note)
                    )
                }
                showLoanDialog = false
                editingLoan = null
            },
            onDelete = { loan ->
                viewModel.deleteLoan(loan)
                showLoanDialog = false
                editingLoan = null
            }
        )
    }

    repayingLoan?.let { loan ->
        RepayLoanDialog(
            loan = loan,
            onDismiss = { repayingLoan = null },
            onConfirm = { amount, alsoRecordTx ->
                viewModel.recordLoanRepayment(loan, amount, alsoRecordTx)
                repayingLoan = null
            }
        )
    }
}
