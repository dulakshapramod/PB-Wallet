package com.wallet.peoplesbank.ui.screens

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wallet.peoplesbank.data.LoanRecord
import com.wallet.peoplesbank.data.LoanType
import com.wallet.peoplesbank.ui.WalletUiState
import com.wallet.peoplesbank.ui.theme.ExpenseRed
import com.wallet.peoplesbank.ui.theme.IncomeGreen
import com.wallet.peoplesbank.ui.theme.appStrings
import com.wallet.peoplesbank.ui.theme.formatLkr
import com.wallet.peoplesbank.ui.theme.formatShortDate

private val LoanAmber = Color(0xFFB45309)

private enum class LoanFilter {
    PENDING, GIVEN, BORROWED, SETTLED, ALL
}

@Composable
fun LoansScreen(
    uiState: WalletUiState,
    onAddClick: () -> Unit,
    onEditLoan: (LoanRecord) -> Unit,
    onRepayLoan: (LoanRecord) -> Unit
) {
    val s = appStrings()
    var activeFilter by remember { mutableStateOf(LoanFilter.PENDING) }

    val filtered = remember(uiState.loans, activeFilter) {
        uiState.loans.filter { l ->
            when (activeFilter) {
                LoanFilter.PENDING -> !l.isSettled
                LoanFilter.SETTLED -> l.isSettled
                LoanFilter.GIVEN -> l.type == LoanType.GIVEN
                LoanFilter.BORROWED -> l.type == LoanType.BORROWED
                LoanFilter.ALL -> true
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Text(text = s.loansTitle, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
            Text(text = s.loansSubtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(s.toReceiveTitle, style = MaterialTheme.typography.labelSmall, color = LoanAmber)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatLkr(uiState.totalReceivable),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = LoanAmber,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(s.toPayTitle, style = MaterialTheme.typography.labelSmall, color = ExpenseRed)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatLkr(uiState.totalPayable),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = ExpenseRed,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = onAddClick,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(s.addLoanButton, fontWeight = FontWeight.Bold)
            }
        }

        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LoanFilter.entries.forEach { f ->
                    val label = when (f) {
                        LoanFilter.PENDING -> s.filterPending
                        LoanFilter.GIVEN -> s.filterGiven
                        LoanFilter.BORROWED -> s.filterBorrowed
                        LoanFilter.SETTLED -> s.filterSettled
                        LoanFilter.ALL -> s.all
                    }
                    FilterChip(
                        selected = activeFilter == f,
                        onClick = { activeFilter = f },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(s.noLoanRecords, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(text = s.noLoanRecordsDesc, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            items(
                items = filtered,
                key = { it.id },
                contentType = { "loan_card" }
            ) { loan ->
                LoanItemCard(
                    loan = loan,
                    onEdit = { onEditLoan(loan) },
                    onRepay = { onRepayLoan(loan) }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }
}

@Composable
private fun LoanItemCard(
    loan: LoanRecord,
    onEdit: () -> Unit,
    onRepay: () -> Unit
) {
    val s = appStrings()
    val pct = if (loan.amount > 0) (loan.paidAmount / loan.amount).toFloat().coerceIn(0f, 1f) else 0f
    val badgeBg = when {
        loan.isSettled -> IncomeGreen.copy(alpha = 0.14f)
        loan.type == LoanType.GIVEN -> LoanAmber.copy(alpha = 0.14f)
        else -> ExpenseRed.copy(alpha = 0.14f)
    }
    val badgeColor = when {
        loan.isSettled -> IncomeGreen
        loan.type == LoanType.GIVEN -> LoanAmber
        else -> ExpenseRed
    }
    val badgeText = when {
        loan.isSettled -> s.settledBadge
        loan.type == LoanType.GIVEN -> s.filterGiven
        else -> s.filterBorrowed
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(loan.person, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Surface(shape = RoundedCornerShape(6.dp), color = badgeBg) {
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = badgeColor,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(formatShortDate(loan.timestamp))
                            if (loan.dueDate.isNotBlank()) append(" • Due: ${loan.dueDate}")
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (loan.note.isNotBlank()) {
                        Text(
                            text = loan.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = formatLkr(if (loan.isSettled) loan.amount else loan.remaining),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        color = badgeColor
                    )
                    Text(
                        text = "Total ${formatLkr(loan.amount)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (loan.paidAmount > 0 && !loan.isSettled) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${s.paidLabel}: ${formatLkr(loan.paidAmount)}", style = MaterialTheme.typography.labelSmall)
                        Text("${(pct * 100).toInt()}%", style = MaterialTheme.typography.labelSmall)
                    }
                    LinearProgressIndicator(
                        progress = { pct },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = IncomeGreen
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onEdit) { Text(s.edit) }
                if (!loan.isSettled) {
                    Button(onClick = onRepay, shape = RoundedCornerShape(10.dp)) {
                        Text(if (loan.type == LoanType.GIVEN) s.receiveBtn else s.payBtn)
                    }
                }
            }
        }
    }
}

@Composable
fun AddEditLoanDialog(
    existing: LoanRecord? = null,
    onDismiss: () -> Unit,
    onSave: (LoanType, String, Double, String, String, Boolean) -> Unit,
    onDelete: ((LoanRecord) -> Unit)? = null
) {
    val s = appStrings()
    var selectedType by remember(existing) { mutableStateOf(existing?.type ?: LoanType.GIVEN) }
    var person by remember(existing) { mutableStateOf(existing?.person ?: "") }
    var amountText by remember(existing) { mutableStateOf(existing?.amount?.toString() ?: "") }
    var dueDate by remember(existing) { mutableStateOf(existing?.dueDate ?: "") }
    var note by remember(existing) { mutableStateOf(existing?.note ?: "") }
    // Default FALSE so recording existing loans never reduces current Bank Balance!
    var alsoRecordTx by remember(existing) { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (existing == null) s.addLoanDialogTitle else s.editLoanDialogTitle, fontWeight = FontWeight.Bold)
                if (existing != null && onDelete != null) {
                    IconButton(onClick = { onDelete(existing) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = ExpenseRed)
                    }
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedType == LoanType.GIVEN,
                        onClick = { selectedType = LoanType.GIVEN },
                        label = { Text(s.filterGiven, maxLines = 1) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = LoanAmber.copy(alpha = 0.16f),
                            selectedLabelColor = LoanAmber
                        )
                    )
                    FilterChip(
                        selected = selectedType == LoanType.BORROWED,
                        onClick = { selectedType = LoanType.BORROWED },
                        label = { Text(s.filterBorrowed, maxLines = 1) },
                        modifier = Modifier.weight(1f),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ExpenseRed.copy(alpha = 0.16f),
                            selectedLabelColor = ExpenseRed
                        )
                    )
                }

                OutlinedTextField(
                    value = person,
                    onValueChange = { person = it },
                    label = { Text(s.personNameLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(s.amountLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dueDate,
                    onValueChange = { dueDate = it },
                    label = { Text(s.dueDateLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text(s.noteOptionalLabel) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                if (existing == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(checked = alsoRecordTx, onCheckedChange = { alsoRecordTx = it })
                        Text(
                            text = if (selectedType == LoanType.GIVEN) s.deductGivenHint else s.addBorrowedHint,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (person.isNotBlank() && amt != null && amt > 0.0) {
                    onSave(selectedType, person.trim(), amt, dueDate.trim(), note.trim(), alsoRecordTx)
                }
            }) { Text(if (existing == null) s.save else s.update) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}

@Composable
fun RepayLoanDialog(
    loan: LoanRecord,
    onDismiss: () -> Unit,
    onConfirm: (Double, Boolean) -> Unit
) {
    val s = appStrings()
    var amountText by remember(loan) { mutableStateOf("%.2f".format(loan.remaining)) }
    var alsoRecordTx by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (loan.type == LoanType.GIVEN) s.receivedFrom(loan.person) else s.payTo(loan.person),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("${s.remainingLabel}: ${formatLkr(loan.remaining)}", style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' } },
                    label = { Text(s.repayAmountLabel) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = alsoRecordTx, onCheckedChange = { alsoRecordTx = it })
                    Text(
                        text = if (loan.type == LoanType.GIVEN) s.repayIncomeHint else s.repayExpenseHint,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                val amt = amountText.toDoubleOrNull()
                if (amt != null && amt > 0.0) onConfirm(amt, alsoRecordTx)
            }) { Text(s.confirm) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel) }
        }
    )
}
