package com.akheeyy.spendwise.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.DailyLimit
import java.io.File
import java.time.LocalDate
import java.time.YearMonth
import java.time.temporal.ChronoUnit

private val Green = Color(0xFF1B7A43)

// ---------------- History ----------------

private enum class HistoryFilter(val label: String) {
    ALL("All"), EXPENSE("Expenses"), INCOME("Income"), TRANSFER("Transfers"), BILL("Bills"), ADJUSTMENT("Corrections")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun HistoryScreen(
    txns: List<Txn>,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>,
    onEdit: (Txn) -> Unit,
    onDelete: (Txn) -> Unit
) {
    var filter by remember { mutableStateOf(HistoryFilter.ALL) }
    val filtered = txns.filter {
        when (filter) {
            HistoryFilter.ALL -> true
            HistoryFilter.EXPENSE -> it.txnType == TxnType.EXPENSE
            HistoryFilter.INCOME -> it.txnType == TxnType.INCOME
            HistoryFilter.TRANSFER -> it.txnType == TxnType.TRANSFER
            HistoryFilter.BILL -> it.txnType == TxnType.BILL_PAYMENT
            HistoryFilter.ADJUSTMENT -> it.txnType == TxnType.ADJUSTMENT
        }
    }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("History", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(8.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HistoryFilter.values().forEach { f ->
                FilterChip(selected = filter == f, onClick = { filter = f }, label = { Text(f.label) })
            }
        }
        Spacer(Modifier.height(12.dp))
        if (filtered.isEmpty()) {
            Text("Nothing here yet.", style = MaterialTheme.typography.bodyLarge)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(filtered, key = { "txn_${it.id}" }) { t ->
                    val accName = accountsById[t.accountId]?.displayName ?: "Account"
                    val catName = t.categoryId?.let { categoriesById[it]?.name }
                    val (title, subtitle, amountText, amountColor) = when (t.txnType) {
                        TxnType.EXPENSE -> HistoryRow(
                            catName ?: "Expense", listOf(accName, t.note).filter { it.isNotBlank() }.joinToString(" · "),
                            "−" + DailyLimit.formatPaise(t.amountPaise), MaterialTheme.colorScheme.error
                        )
                        TxnType.INCOME -> HistoryRow(
                            if (t.isSalary) "Salary" else (catName ?: "Income"),
                            listOf(accName, t.note).filter { it.isNotBlank() }.joinToString(" · "),
                            "+" + DailyLimit.formatPaise(t.amountPaise), Green
                        )
                        TxnType.TRANSFER -> HistoryRow(
                            "Transfer", "${accountsById[t.accountId]?.displayName ?: "?"} → ${t.toAccountId?.let { accountsById[it]?.displayName } ?: "?"}${if (t.note.isNotBlank()) " · ${t.note}" else ""}",
                            DailyLimit.formatPaise(t.amountPaise), MaterialTheme.colorScheme.primary
                        )
                        TxnType.BILL_PAYMENT -> HistoryRow(
                            t.billId?.let { billsById[it]?.name } ?: "Bill payment",
                            listOf(accName, t.note).filter { it.isNotBlank() }.joinToString(" · "),
                            "−" + DailyLimit.formatPaise(t.amountPaise), MaterialTheme.colorScheme.error
                        )
                        TxnType.ADJUSTMENT -> HistoryRow(
                            "Balance correction", listOf(accName, t.note).filter { it.isNotBlank() }.joinToString(" · "),
                            DailyLimit.formatPaise(t.amountPaise),
                            if (t.amountPaise >= 0) Green else MaterialTheme.colorScheme.error
                        )
                    }
                    Card(Modifier.fillMaxWidth().clickable { onEdit(t) }) {
                        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(title, fontWeight = FontWeight.SemiBold)
                                Text(subtitle, style = MaterialTheme.typography.bodySmall)
                                Text(t.date.toString(), style = MaterialTheme.typography.bodySmall)
                            }
                            Text(amountText, color = amountColor, fontWeight = FontWeight.Bold)
                            IconButton(onClick = { onDelete(t) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete")
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)); Text("Tap a row to edit. Transfers are not expenses.", style = MaterialTheme.typography.bodySmall) }
            }
        }
    }
}

private data class HistoryRow(val title: String, val subtitle: String, val amount: String, val color: Color)

@Composable
private fun AccountCard(
    a: Account,
    balancePaise: Long,
    isSalaryBank: Boolean,
    onCorrect: (Account) -> Unit,
    onRename: (Account) -> Unit,
    onToggleSavings: (Account, Boolean) -> Unit,
    onToggleHidden: (Account) -> Unit,
    onSetSalary: (Account) -> Unit
) {
    Card(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(a.displayName, fontWeight = FontWeight.SemiBold)
                    Text(
                        buildString {
                            append(if (a.accountType == AccountType.CASH) "Cash" else "Bank")
                            if (a.isSavings) append(" · Savings")
                            if (isSalaryBank) append(" · Salary bank")
                            if (a.isHidden) append(" · Hidden")
                        },
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                Text(DailyLimit.formatPaise(balancePaise), fontWeight = FontWeight.Bold)
            }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("Savings", Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                Switch(checked = a.isSavings, onCheckedChange = { onToggleSavings(a, it) })
            }
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = { onCorrect(a) }) { Text("Correct") }
                TextButton(onClick = { onRename(a) }) { Text("Rename") }
                if (a.accountType == AccountType.BANK && !a.isSavings && !isSalaryBank) {
                    TextButton(onClick = { onSetSalary(a) }) { Text("Salary bank") }
                }
                if (isSalaryBank) {
                    TextButton(onClick = {}, enabled = false) {
                        Icon(Icons.Filled.Check, contentDescription = null); Text(" Salary")
                    }
                }
                TextButton(onClick = { onToggleHidden(a) }) { Text(if (a.isHidden) "Unhide" else "Hide") }
            }
        }
    }
}

// ---------------- Accounts ----------------

@Composable
fun AccountsScreen(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    settings: Settings?,
    onAdd: () -> Unit,
    onRename: (Account) -> Unit,
    onCorrect: (Account) -> Unit,
    onToggleSavings: (Account, Boolean) -> Unit,
    onToggleHidden: (Account) -> Unit,
    onSetSalary: (Account) -> Unit,
    onSavePaydayDay: (Int) -> Unit,
    onSaveSavingsTarget: (Long) -> Unit
) {
    var paydayDay by remember(settings?.paydayDay) { mutableStateOf((settings?.paydayDay ?: 1).toFloat()) }
    var targetText by remember(settings?.savingsTargetPaise) {
        mutableStateOf(if ((settings?.savingsTargetPaise ?: 0) > 0) paiseToInput(settings!!.savingsTargetPaise) else "")
    }
    var targetError by remember { mutableStateOf("") }

    LazyColumn(
        Modifier.fillMaxSize().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Accounts", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                Button(onClick = onAdd) {
                    Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Add")
                }
            }
        }
        val visible = accounts.filter { !it.isHidden }
        val hidden = accounts.filter { it.isHidden }
        if (visible.isEmpty()) item { Text("No accounts yet. Add a bank or cash.") }
        items(visible, key = { "acc_${it.id}" }) { a ->
            AccountCard(a, balances[a.id] ?: 0, settings?.salaryAccountId == a.id,
                onCorrect, onRename, onToggleSavings, onToggleHidden, onSetSalary)
        }
        if (hidden.isNotEmpty()) {
            item { Text("Hidden (history kept, excluded from totals)", style = MaterialTheme.typography.titleSmall) }
            items(hidden, key = { "accH_${it.id}" }) { a ->
                AccountCard(a, balances[a.id] ?: 0, settings?.salaryAccountId == a.id,
                    onCorrect, onRename, onToggleSavings, onToggleHidden, onSetSalary)
            }
        }
        item {
            Spacer(Modifier.height(8.dp))
            Text("Payday & savings", style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(8.dp))
            Text("Payday is day ${paydayDay.toInt()} of every month (last day if the month is shorter).")
            Slider(value = paydayDay, onValueChange = { paydayDay = it }, valueRange = 1f..31f, steps = 29)
            Button(onClick = { onSavePaydayDay(paydayDay.toInt()) }) { Text("Save payday") }
            Spacer(Modifier.height(14.dp))
            MoneyField("Savings target per pay period (₹)", targetText, { targetText = it })
            if (targetError.isNotEmpty()) Text(targetError, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(8.dp))
            Button(onClick = {
                val p = DailyLimit.parseRupeesToPaise(targetText)
                if (p == null || p < 0) targetError = "Enter a valid amount (0 allowed)" else { targetError = ""; onSaveSavingsTarget(p) }
            }) { Text("Save savings target") }
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---------------- Bills ----------------

@Composable
fun BillsScreen(
    bills: List<Bill>,
    reservedPaise: Long,
    today: LocalDate,
    onAdd: () -> Unit,
    onEdit: (Bill) -> Unit,
    onDelete: (Bill) -> Unit,
    onPay: (Bill) -> Unit
) {
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Bills", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
            Button(onClick = onAdd) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Add")
            }
        }
        Spacer(Modifier.height(8.dp))
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(12.dp)) {
                Text("Reserved for bills before payday", style = MaterialTheme.typography.labelLarge)
                Text(DailyLimit.formatPaise(reservedPaise), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                Text("Overdue unpaid bills stay reserved until paid or deleted.", style = MaterialTheme.typography.bodySmall)
            }
        }
        Spacer(Modifier.height(12.dp))
        val active = bills.filter { it.active }
        if (active.isEmpty()) {
            Text("No upcoming bills. Add rent, broadband, etc. and Spend Wise will reserve money for them before payday.", style = MaterialTheme.typography.bodyLarge)
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                items(active, key = { "bill_${it.id}" }) { b ->
                    val days = ChronoUnit.DAYS.between(today, b.nextDue)
                    val dueLabel = when {
                        days < 0 -> "Overdue by ${-days} day(s) · due ${b.nextDue}"
                        days == 0L -> "Due today"
                        days == 1L -> "Due tomorrow (${b.nextDue})"
                        else -> "Due in $days days (${b.nextDue})"
                    }
                    val dueColor = if (days <= 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(b.name, fontWeight = FontWeight.SemiBold)
                                    Text(dueLabel, color = dueColor, style = MaterialTheme.typography.bodyMedium)
                                    Text(
                                        buildString {
                                            append(DailyLimit.formatPaise(b.amountPaise))
                                            if (b.repeatMonthly) append(" · monthly")
                                            append(" · reminder ${b.reminderDaysBefore}d before")
                                        },
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(onClick = { onPay(b) }) { Text("Mark paid") }
                                TextButton(onClick = { onEdit(b) }) {
                                    Icon(Icons.Filled.Edit, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Edit")
                                }
                                TextButton(onClick = { onDelete(b) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Delete")
                                }
                            }
                        }
                    }
                }
                item { Spacer(Modifier.height(8.dp)) }
            }
        }
    }
}

// ---------------- Summary ----------------

@Composable
fun SummaryScreen(
    txns: List<Txn>,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>
) {
    val context = LocalContext.current
    var month by remember { mutableStateOf(YearMonth.now()) }
    val inMonth = txns.filter { YearMonth.from(it.date) == month }

    val income = inMonth.filter { it.txnType == TxnType.INCOME }.sumOf { it.amountPaise }
    val expenses = inMonth.filter { it.txnType == TxnType.EXPENSE }
    val billPayments = inMonth.filter { it.txnType == TxnType.BILL_PAYMENT }
    val spent = expenses.sumOf { it.amountPaise } + billPayments.sumOf { it.amountPaise }

    val byCategory = mutableMapOf<String, Long>()
    expenses.forEach { t ->
        val name = t.categoryId?.let { categoriesById[it]?.name } ?: "Uncategorised"
        byCategory[name] = (byCategory[name] ?: 0) + t.amountPaise
    }
    if (billPayments.isNotEmpty()) {
        byCategory["Bills"] = (byCategory["Bills"] ?: 0) + billPayments.sumOf { it.amountPaise }
    }
    val sorted = byCategory.entries.sortedByDescending { it.value }
    val maxCat = sorted.firstOrNull()?.value?.toFloat() ?: 1f

    var savedNet = 0L
    for (t in inMonth) {
        when (t.txnType) {
            TxnType.TRANSFER -> {
                if (t.toAccountId?.let { accountsById[it]?.isSavings == true } == true) savedNet += t.amountPaise
                if (accountsById[t.accountId]?.isSavings == true) savedNet -= t.amountPaise
            }
            TxnType.INCOME -> if (accountsById[t.accountId]?.isSavings == true) savedNet += t.amountPaise
            TxnType.EXPENSE, TxnType.BILL_PAYMENT ->
                if (accountsById[t.accountId]?.isSavings == true) savedNet -= t.amountPaise
            TxnType.ADJUSTMENT -> Unit
        }
    }

    LazyColumn(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item {
            Text("Summary", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { month = month.minusMonths(1) }) { Text("‹ Prev") }
                Text(month.toString(), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                TextButton(onClick = { month = month.plusMonths(1) }) { Text("Next ›") }
            }
        }
        item {
            Card(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Income", style = MaterialTheme.typography.labelLarge)
                            Text(DailyLimit.formatPaise(income), color = Green, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Spent (incl. bills)", style = MaterialTheme.typography.labelLarge)
                            Text(DailyLimit.formatPaise(spent), color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.Bold)
                        }
                    }
                    Row(Modifier.fillMaxWidth()) {
                        Column(Modifier.weight(1f)) {
                            Text("Net moved to savings", style = MaterialTheme.typography.labelLarge)
                            Text(DailyLimit.formatPaise(savedNet), fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f)) {
                            Text("Net (income − spent)", style = MaterialTheme.typography.labelLarge)
                            Text(DailyLimit.formatPaise(income - spent), fontWeight = FontWeight.Bold)
                        }
                    }
                    Text("Transfers between your own accounts are not counted as spending.", style = MaterialTheme.typography.bodySmall)
                }
            }
        }
        item { Text("By category", style = MaterialTheme.typography.titleLarge) }
        if (sorted.isEmpty()) {
            item { Text("No spending this month.") }
        } else {
            items(sorted, key = { "cat_${it.key}" }) { (name, amount) ->
                Card(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row {
                            Text(name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold)
                            Text(DailyLimit.formatPaise(amount), fontWeight = FontWeight.Bold)
                        }
                        LinearProgressIndicator(progress = { (amount.toFloat() / maxCat).coerceIn(0f, 1f) }, Modifier.fillMaxWidth())
                    }
                }
            }
        }
        item {
            Button(onClick = {
                val csv = buildCsv(inMonth, accountsById, categoriesById, billsById)
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                val file = File(dir, "spendwise-$month.csv")
                file.writeText(csv)
                val uri = FileProvider.getUriForFile(context, "com.akheeyy.spendwise.fileprovider", file)
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/csv"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    putExtra(Intent.EXTRA_SUBJECT, "Spend Wise $month")
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Export CSV"))
            }, Modifier.fillMaxWidth()) { Text("Export this month as CSV") }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun csvEsc(s: String): String =
    if (s.contains(',') || s.contains('"') || s.contains('\n')) "\"" + s.replace("\"", "\"\"") + "\"" else s

private fun buildCsv(
    txns: List<Txn>,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>
): String {
    val sb = StringBuilder()
    sb.appendLine("date,type,amount_inr,account,to_account,category,bill,note")
    for (t in txns.sortedBy { it.date }) {
        val amountInr = String.format(java.util.Locale.US, "%.2f", t.amountPaise / 100.0)
        val row = listOf(
            t.date.toString(),
            t.txnType.name,
            amountInr,
            accountsById[t.accountId]?.displayName ?: "",
            t.toAccountId?.let { accountsById[it]?.displayName } ?: "",
            t.categoryId?.let { categoriesById[it]?.name } ?: "",
            t.billId?.let { billsById[it]?.name } ?: "",
            t.note
        ).joinToString(",") { csvEsc(it) }
        sb.appendLine(row)
    }
    return sb.toString()
}
