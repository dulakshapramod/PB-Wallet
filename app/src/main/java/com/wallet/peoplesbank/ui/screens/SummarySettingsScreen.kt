package com.wallet.peoplesbank.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.res.painterResource
import com.wallet.peoplesbank.R
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.wallet.peoplesbank.data.TransactionType
import com.wallet.peoplesbank.sms.ParsedBankSms
import com.wallet.peoplesbank.ui.WalletUiState
import com.wallet.peoplesbank.ui.theme.AppLanguage
import com.wallet.peoplesbank.ui.theme.AppThemeStyle
import com.wallet.peoplesbank.ui.theme.ExpenseRed
import com.wallet.peoplesbank.ui.theme.IncomeGreen
import com.wallet.peoplesbank.ui.theme.LocalAppLanguage
import com.wallet.peoplesbank.ui.theme.appStrings
import com.wallet.peoplesbank.ui.theme.currentThemeStyle
import com.wallet.peoplesbank.ui.theme.formatLkr

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummarySettingsScreen(
    uiState: WalletUiState,
    onToggleAutoSms: (Boolean) -> Unit,
    onTogglePreferSmsBalance: (Boolean) -> Unit,
    onToggleDarkMode: (Boolean) -> Unit,
    onSelectLanguage: (AppLanguage) -> Unit,
    onSelectTheme: (AppThemeStyle) -> Unit,
    onSaveOpeningBalance: (Double) -> Unit,
    onSaveSenders: (String) -> Unit,
    onEnableAppLock: (String) -> Unit,
    onDisableAppLock: () -> Unit,
    onSetAutoLockMinutes: (Int) -> Unit,
    onLockNow: () -> Unit,
    onScanSms: () -> Unit,
    onTestParseSms: (String) -> ParsedBankSms?,
    onBackupJson: () -> Unit,
    onRestoreJson: () -> Unit,
    onExportCsv: () -> Unit,
    onClearAll: () -> Unit
) {
    val s = appStrings()
    val currentLang = LocalAppLanguage.current
    val activeTheme = currentThemeStyle()
    var showOpeningBalanceDialog by remember { mutableStateOf(false) }
    var showSendersDialog by remember { mutableStateOf(false) }
    var showTestSmsDialog by remember { mutableStateOf(false) }
    var showPinDialog by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val netMonth = uiState.monthIncome - uiState.monthExpense

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Text(s.settingsTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(s.settingsSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        // Language Selector Card (English / Singlish / සිංහල)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.languageTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            FilterChip(
                                selected = currentLang == lang,
                                onClick = { onSelectLanguage(lang) },
                                label = { Text(lang.label, maxLines = 1) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // App Theme Style Card (Default / Liquid Glass / Ocean / Sunset)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.themeStyleTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        AppThemeStyle.entries.forEach { style ->
                            FilterChip(
                                selected = activeTheme == style,
                                onClick = { onSelectTheme(style) },
                                label = { Text(style.label, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        }

        // Monthly Net Summary
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.monthSummaryTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.income)
                        Text(formatLkr(uiState.monthIncome), color = IncomeGreen, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.expense)
                        Text(formatLkr(uiState.monthExpense), color = ExpenseRed, fontWeight = FontWeight.Bold)
                    }
                    val maxTotal = maxOf(uiState.monthIncome, uiState.monthExpense, 1.0)
                    Text(s.ratioLabel, style = MaterialTheme.typography.labelSmall)
                    LinearProgressIndicator(
                        progress = { (uiState.monthIncome / maxTotal).toFloat().coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(8.dp)),
                        color = IncomeGreen,
                        trackColor = ExpenseRed.copy(alpha = 0.2f),
                        drawStopIndicator = {},
                        gapSize = 0.dp
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(s.netSavings, fontWeight = FontWeight.SemiBold)
                        Text(
                            formatLkr(netMonth),
                            fontWeight = FontWeight.ExtraBold,
                            color = if (netMonth >= 0) IncomeGreen else ExpenseRed
                        )
                    }
                }
            }
        }

        // Category breakdown
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.spendingByCategory, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    if (uiState.expenseByCategory.isEmpty()) {
                        Text(
                            s.noExpensesMonth,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        uiState.expenseByCategory.forEach { cat ->
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(cat.category, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        "${formatLkr(cat.total)} (${(cat.percentage * 100).toInt()}%)",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                LinearProgressIndicator(
                                    progress = { cat.percentage.coerceIn(0f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(6.dp)),
                                    color = ExpenseRed.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // People's Bank SMS & Theme Settings
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(s.smsSettingsTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)

                    SettingSwitchRow(
                        title = s.autoSmsTitle,
                        subtitle = s.autoSmsDesc,
                        checked = uiState.settings.autoSmsEnabled,
                        onCheckedChange = onToggleAutoSms
                    )
                    SettingSwitchRow(
                        title = s.preferSmsBalTitle,
                        subtitle = s.preferSmsBalDesc,
                        checked = uiState.settings.preferLatestSmsBalance,
                        onCheckedChange = onTogglePreferSmsBalance
                    )
                    SettingSwitchRow(
                        title = s.darkModeTitle,
                        subtitle = s.darkModeDesc,
                        checked = uiState.settings.darkMode,
                        onCheckedChange = onToggleDarkMode
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.openingBalTitle, fontWeight = FontWeight.SemiBold)
                            Text(
                                formatLkr(uiState.settings.openingBalance),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        OutlinedButton(onClick = { showOpeningBalanceDialog = true }) { Text(s.setBtn) }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(s.senderIdsTitle, fontWeight = FontWeight.SemiBold)
                            Text(
                                uiState.settings.customSenders,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        OutlinedButton(onClick = { showSendersDialog = true }) { Text(s.edit) }
                    }

                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onScanSms, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.Sync, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.scanSmsBtn)
                        }
                        OutlinedButton(onClick = { showTestSmsDialog = true }, modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.BugReport, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(s.testSmsBtn)
                        }
                    }
                }
            }
        }

        // Security & App Lock
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.securityTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    SettingSwitchRow(
                        title = s.pinLockTitle,
                        subtitle = if (uiState.settings.appLockEnabled) s.pinLockOnDesc else s.pinLockOffDesc,
                        checked = uiState.settings.appLockEnabled,
                        onCheckedChange = { wantOn ->
                            if (wantOn) showPinDialog = true else onDisableAppLock()
                        }
                    )
                    if (uiState.settings.appLockEnabled) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = s.autoLockTimeLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val options = listOf(0, 1, 2, 5, 10, 30)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                options.forEach { mins ->
                                    FilterChip(
                                        selected = uiState.settings.autoLockMinutes == mins,
                                        onClick = { onSetAutoLockMinutes(mins) },
                                        label = { Text(if (mins == 0) s.lockNowLabel else s.minLabel(mins)) }
                                    )
                                }
                            }
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(onClick = { showPinDialog = true }, modifier = Modifier.weight(1f)) {
                                Text(s.changePinBtn)
                            }
                            Button(onClick = onLockNow, modifier = Modifier.weight(1f)) {
                                Icon(Icons.Rounded.Lock, contentDescription = null)
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(s.lockNowBtn)
                            }
                        }
                    }
                }
            }
        }

        // Data Backup & Restore
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.backupTitle, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(s.backupDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Button(onClick = onBackupJson, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.downloadBackupBtn)
                    }
                    OutlinedButton(onClick = onRestoreJson, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Upload, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.restoreBackupBtn)
                    }
                    OutlinedButton(onClick = onExportCsv, modifier = Modifier.fillMaxWidth()) {
                        Icon(Icons.Rounded.Download, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.exportCsvBtn)
                    }
                    OutlinedButton(
                        onClick = { showClearConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = ExpenseRed)
                    ) {
                        Icon(Icons.Rounded.DeleteForever, contentDescription = null)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(s.clearAllBtn)
                    }
                }
            }
        }

        // About Developer Card
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.pb_wallet_logo),
                        contentDescription = "PB Wallet",
                        modifier = Modifier
                            .size(64.dp)
                            .clip(RoundedCornerShape(16.dp))
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(text = s.aboutTitle, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                }
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showOpeningBalanceDialog) {
        var text by remember { mutableStateOf(uiState.settings.openingBalance.toString()) }
        AlertDialog(
            onDismissRequest = { showOpeningBalanceDialog = false },
            title = { Text(s.openingDialogTitle) },
            text = {
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it.filter { ch -> ch.isDigit() || ch == '.' || ch == '-' } },
                    label = { Text(s.openingInputLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true
                )
            },
            confirmButton = {
                Button(onClick = {
                    onSaveOpeningBalance(text.toDoubleOrNull() ?: 0.0)
                    showOpeningBalanceDialog = false
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showOpeningBalanceDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showSendersDialog) {
        var text by remember { mutableStateOf(uiState.settings.customSenders) }
        AlertDialog(
            onDismissRequest = { showSendersDialog = false },
            title = { Text(s.sendersDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(s.sendersHint, style = MaterialTheme.typography.bodySmall)
                    OutlinedTextField(value = text, onValueChange = { text = it }, label = { Text("Sender IDs") })
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSaveSenders(text.trim())
                    showSendersDialog = false
                }) { Text(s.save) }
            },
            dismissButton = { TextButton(onClick = { showSendersDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showPinDialog) {
        var p1 by remember { mutableStateOf("") }
        var p2 by remember { mutableStateOf("") }
        var err by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { showPinDialog = false },
            title = { Text(if (uiState.settings.appLockEnabled) s.pinChangeTitle else s.pinSetTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = p1,
                        onValueChange = { if (it.length <= 4) p1 = it.filter(Char::isDigit); err = null },
                        label = { Text(s.pinNewLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = p2,
                        onValueChange = { if (it.length <= 4) p2 = it.filter(Char::isDigit); err = null },
                        label = { Text(s.pinConfirmLabel) },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true
                    )
                    if (err != null) {
                        Text(err!!, color = ExpenseRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    when {
                        p1.length != 4 -> err = s.pinErrLength
                        p1 != p2 -> err = s.pinErrMismatch
                        else -> {
                            onEnableAppLock(p1)
                            showPinDialog = false
                        }
                    }
                }) { Text(s.savePinBtn) }
            },
            dismissButton = { TextButton(onClick = { showPinDialog = false }) { Text(s.cancel) } }
        )
    }

    if (showTestSmsDialog) {
        var sample by remember {
            mutableStateOf("Your A/C XXXXX1234 has been credited with LKR 25,000.00 on 26/12/2026. Avail Bal: LKR 75,450.00")
        }
        val parsed = remember(sample) { onTestParseSms(sample) }
        AlertDialog(
            onDismissRequest = { showTestSmsDialog = false },
            title = { Text(s.testSmsDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = sample, onValueChange = { sample = it }, label = { Text(s.testSmsInputLabel) }, minLines = 3)
                    if (parsed != null) {
                        Text(
                            text = "✓ ${if (parsed.type == TransactionType.INCOME) s.income else s.expense}\n${formatLkr(parsed.amount)}\n${parsed.availableBalance?.let { formatLkr(it) } ?: "—"}\n${parsed.category} • ${parsed.note}",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (parsed.type == TransactionType.INCOME) IncomeGreen else ExpenseRed
                        )
                    } else {
                        Text(s.testSmsFailed, style = MaterialTheme.typography.bodySmall, color = ExpenseRed)
                    }
                }
            },
            confirmButton = { Button(onClick = { showTestSmsDialog = false }) { Text(s.ok) } }
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text(s.clearConfirmTitle) },
            text = { Text(s.clearConfirmDesc) },
            confirmButton = {
                Button(
                    onClick = {
                        onClearAll()
                        showClearConfirm = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)
                ) { Text(s.resetAllBtn) }
            },
            dismissButton = { TextButton(onClick = { showClearConfirm = false }) { Text(s.cancel) } }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}
