package com.akheeyy.spendwise.ui

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.akheeyy.spendwise.data.Account
import com.akheeyy.spendwise.data.AccountType
import com.akheeyy.spendwise.data.Category
import com.akheeyy.spendwise.domain.DailyLimit
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.util.Locale

// ---------- Submit payloads ----------

data class ExpenseSubmit(val amountPaise: Long, val categoryId: Long?, val accountId: Long, val note: String, val date: LocalDate)
data class IncomeSubmit(val amountPaise: Long, val accountId: Long, val categoryId: Long?, val note: String, val date: LocalDate, val isSalary: Boolean)
data class TransferSubmit(val amountPaise: Long, val fromId: Long, val toId: Long, val note: String, val date: LocalDate)
data class AccountSubmit(val name: String, val type: AccountType, val openingPaise: Long, val isSavings: Boolean)
data class BillSubmit(val name: String, val amountPaise: Long, val due: LocalDate, val repeatMonthly: Boolean, val reminderDays: Int, val accountId: Long?)
data class SalaryConfirmSubmit(val amountPaise: Long, val accountId: Long, val arrivalDate: LocalDate)

fun paiseToInput(paise: Long): String = String.format(Locale.US, "%.2f", paise / 100.0)

// ---------- Shared fields ----------

@Composable
fun MoneyField(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter { it.isDigit() || it == '.' || it == ',' || it == '-' }) },
        label = { Text(label) },
        prefix = { Text("₹ ") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Next),
        singleLine = true,
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun TextField2(label: String, value: String, onValueChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value, onValueChange = onValueChange, label = { Text(label) },
        singleLine = true, modifier = modifier.fillMaxWidth()
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AccountChips(label: String, accounts: List<Account>, selectedId: Long?, balances: Map<Long, Long>, onSelect: (Long) -> Unit) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            accounts.forEach { a ->
                FilterChip(
                    selected = selectedId == a.id,
                    onClick = { onSelect(a.id) },
                    label = { Text("${a.name} · ${DailyLimit.formatPaise(balances[a.id] ?: 0)}") }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryChips(label: String, categories: List<Category>, selectedId: Long?, onSelect: (Long) -> Unit, onAddNew: (() -> Unit)? = null) {
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            categories.forEach { c ->
                FilterChip(selected = selectedId == c.id, onClick = { onSelect(c.id) }, label = { Text(c.name) })
            }
            if (onAddNew != null) {
                FilterChip(selected = false, onClick = onAddNew, label = { Text("+ New") })
            }
        }
    }
}

@Composable
fun SwitchRow(label: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DateField(label: String, date: LocalDate, onChange: (LocalDate) -> Unit) {
    var show by remember { mutableStateOf(false) }
    Column {
        Text(label, style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(4.dp))
        OutlinedButton(onClick = { show = true }, Modifier.fillMaxWidth()) { Text(date.toString()) }
    }
    if (show) {
        val state = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        )
        DatePickerDialog(
            onDismissRequest = { show = false },
            confirmButton = {
                TextButton(onClick = {
                    state.selectedDateMillis?.let { ms ->
                        onChange(Instant.ofEpochMilli(ms).atZone(ZoneOffset.UTC).toLocalDate())
                    }
                    show = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { show = false }) { Text("Cancel") } }
        ) { DatePicker(state = state) }
    }
}

@Composable
private fun FormDialog(
    title: String,
    onDismiss: () -> Unit,
    onSubmit: () -> Unit,
    submitText: String = "Save",
    content: @Composable ColumnScope.() -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                content()
            }
        },
        confirmButton = { Button(onClick = onSubmit) { Text(submitText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

// ---------- Expense ----------

@Composable
fun ExpenseForm(
    title: String = "Add expense",
    accounts: List<Account>,
    balances: Map<Long, Long>,
    categories: List<Category>,
    initialAmountPaise: Long = 0,
    initialCategoryId: Long? = null,
    initialAccountId: Long?,
    initialNote: String = "",
    initialDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onCreateCategory: (String) -> Unit,
    onSubmit: (ExpenseSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var categoryId by remember { mutableStateOf(initialCategoryId ?: categories.firstOrNull()?.id) }
    var accountId by remember { mutableStateOf(initialAccountId ?: accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf(initialNote) }
    var date by remember { mutableStateOf(initialDate) }
    var error by remember { mutableStateOf("") }
    var showNewCat by remember { mutableStateOf(false) }
    var newCatName by remember { mutableStateOf("") }
    val focus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }

    FormDialog(title, onDismiss, onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        when {
            paise == null || paise <= 0 -> error = "Enter a valid amount"
            accountId == null -> error = "Choose an account"
            else -> onSubmit(ExpenseSubmit(paise, categoryId, accountId!!, note.trim(), date))
        }
    }) {
        OutlinedTextField(
            value = amount,
            onValueChange = { v -> amount = v.filter { it.isDigit() || it == '.' || it == ',' } },
            label = { Text("Amount") }, prefix = { Text("₹ ") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
            keyboardActions = KeyboardActions(onDone = { /* use Save */ }),
            singleLine = true, modifier = Modifier.fillMaxWidth().focusRequester(focus)
        )
        CategoryChips("Category", categories, categoryId, { categoryId = it }, onAddNew = { showNewCat = true })
        if (showNewCat) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(newCatName, { newCatName = it }, label = { Text("New category") }, singleLine = true, modifier = Modifier.weight(1f))
                Spacer(Modifier.width(8.dp))
                Button(onClick = {
                    if (newCatName.isNotBlank()) { onCreateCategory(newCatName.trim()); newCatName = ""; showNewCat = false }
                }) { Text("Add") }
            }
        }
        AccountChips("Paid from", accounts, accountId, balances) { accountId = it }
        TextField2("Note (optional)", note, { note = it })
        DateField("Date", date) { date = it }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Income ----------

@Composable
fun IncomeForm(
    title: String = "Add income",
    accounts: List<Account>,
    balances: Map<Long, Long>,
    categories: List<Category>,
    initialAmountPaise: Long = 0,
    initialAccountId: Long?,
    initialCategoryId: Long? = null,
    initialNote: String = "",
    initialDate: LocalDate = LocalDate.now(),
    initialIsSalary: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (IncomeSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var accountId by remember { mutableStateOf(initialAccountId ?: accounts.firstOrNull()?.id) }
    var categoryId by remember { mutableStateOf(initialCategoryId ?: categories.firstOrNull()?.id) }
    var note by remember { mutableStateOf(initialNote) }
    var date by remember { mutableStateOf(initialDate) }
    var isSalary by remember { mutableStateOf(initialIsSalary) }
    var error by remember { mutableStateOf("") }

    FormDialog(title, onDismiss, onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        when {
            paise == null || paise <= 0 -> error = "Enter a valid amount"
            accountId == null -> error = "Choose an account"
            else -> onSubmit(IncomeSubmit(paise, accountId!!, categoryId, note.trim(), date, isSalary))
        }
    }) {
        MoneyField("Amount", amount, { amount = it })
        AccountChips("Credit to", accounts, accountId, balances) { accountId = it }
        CategoryChips("Category", categories, categoryId, { categoryId = it })
        SwitchRow("This is salary (payday confirmation)", isSalary) { isSalary = it }
        TextField2("Note (optional)", note, { note = it })
        DateField("Date received", date) { date = it }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Salary confirmation ----------

@Composable
fun SalaryConfirmDialog(
    payday: LocalDate,
    accounts: List<Account>,
    balances: Map<Long, Long>,
    defaultAccountId: Long?,
    defaultAmountPaise: Long,
    onDismiss: () -> Unit,
    onConfirm: (SalaryConfirmSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (defaultAmountPaise > 0) paiseToInput(defaultAmountPaise) else "") }
    var accountId by remember { mutableStateOf(defaultAccountId ?: accounts.firstOrNull()?.id) }
    var arrival by remember { mutableStateOf(LocalDate.now()) }
    var error by remember { mutableStateOf("") }

    FormDialog("Confirm salary", onDismiss, submitText = "Confirm", onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        when {
            paise == null || paise <= 0 -> error = "Enter the salary amount received"
            accountId == null -> error = "Choose an account"
            else -> onConfirm(SalaryConfirmSubmit(paise, accountId!!, arrival))
        }
    }) {
        Text("Payday was $payday. Enter the amount that actually arrived — it is recorded on the arrival date, not backdated.")
        MoneyField("Salary amount", amount, { amount = it })
        AccountChips("Credit to", accounts, accountId, balances) { accountId = it }
        DateField("Date arrived", arrival) { arrival = it }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Transfer ----------

@Composable
fun TransferForm(
    title: String = "Transfer",
    accounts: List<Account>,
    balances: Map<Long, Long>,
    initialAmountPaise: Long = 0,
    initialFromId: Long?,
    initialToId: Long? = null,
    initialNote: String = "",
    initialDate: LocalDate = LocalDate.now(),
    onDismiss: () -> Unit,
    onSubmit: (TransferSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var fromId by remember { mutableStateOf(initialFromId ?: accounts.firstOrNull()?.id) }
    var toId by remember { mutableStateOf(initialToId ?: accounts.firstOrNull { it.id != fromId }?.id) }
    var note by remember { mutableStateOf(initialNote) }
    var date by remember { mutableStateOf(initialDate) }
    var error by remember { mutableStateOf("") }

    val fromAcc = accounts.firstOrNull { it.id == fromId }
    val toAcc = accounts.firstOrNull { it.id == toId }
    val isAtm = fromAcc?.accountType == AccountType.BANK && toAcc?.accountType == AccountType.CASH
    val isToSavings = toAcc?.isSavings == true

    FormDialog(title, onDismiss, onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        when {
            paise == null || paise <= 0 -> error = "Enter a valid amount"
            fromId == null || toId == null -> error = "Choose both accounts"
            fromId == toId -> error = "Source and destination must differ"
            else -> onSubmit(TransferSubmit(paise, fromId!!, toId!!, note.trim(), date))
        }
    }) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = isAtm, onClick = {
                val bank = accounts.firstOrNull { it.accountType == AccountType.BANK && !it.isSavings }
                val cash = accounts.firstOrNull { it.accountType == AccountType.CASH }
                if (bank != null && cash != null) { fromId = bank.id; toId = cash.id }
            }, label = { Text("ATM withdrawal") })
            FilterChip(selected = isToSavings, onClick = {
                val sav = accounts.firstOrNull { it.isSavings }
                val src = fromId ?: accounts.firstOrNull { it.id != sav?.id }?.id
                if (sav != null && src != null) { fromId = src; toId = sav.id }
            }, label = { Text("Move to savings") })
        }
        MoneyField("Amount", amount, { amount = it })
        AccountChips("From", accounts, fromId, balances) { fromId = it }
        AccountChips("To", accounts, toId, balances) { toId = it }
        TextField2("Note (optional)", note, { note = it })
        DateField("Date", date) { date = it }
        Text("Transfers are not expenses.", style = MaterialTheme.typography.bodySmall)
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Account ----------

@Composable
fun AccountFormDialog(
    title: String = "Add account",
    initialName: String = "",
    initialType: AccountType = AccountType.BANK,
    initialOpeningPaise: Long = 0,
    initialIsSavings: Boolean = false,
    showOpening: Boolean = true,
    onDismiss: () -> Unit,
    onSubmit: (AccountSubmit) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType) }
    var opening by remember { mutableStateOf(if (initialOpeningPaise != 0L) paiseToInput(initialOpeningPaise) else "") }
    var isSavings by remember { mutableStateOf(initialIsSavings) }
    var error by remember { mutableStateOf("") }

    FormDialog(title, onDismiss, onSubmit = {
        if (name.isBlank()) error = "Enter a name"
        else onSubmit(AccountSubmit(name.trim(), type, DailyLimit.parseRupeesToPaise(opening) ?: 0L, isSavings))
    }) {
        TextField2("Name (e.g. HDFC Salary, Wallet)", name, { name = it })
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            FilterChip(selected = type == AccountType.BANK, onClick = { type = AccountType.BANK }, label = { Text("Bank") })
            FilterChip(selected = type == AccountType.CASH, onClick = { type = AccountType.CASH }, label = { Text("Cash") })
        }
        if (showOpening) MoneyField("Starting balance (₹, optional)", opening, { opening = it })
        SwitchRow("This is a savings account", isSavings) { isSavings = it }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Correction ----------

@Composable
fun CorrectionDialog(
    accountName: String,
    currentBalancePaise: Long,
    onDismiss: () -> Unit,
    onSubmit: (correctToPaise: Long, note: String) -> Unit
) {
    var correctTo by remember { mutableStateOf(paiseToInput(currentBalancePaise)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    FormDialog("Correct balance", onDismiss, submitText = "Correct", onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(correctTo)
        if (paise == null) error = "Enter the correct balance" else onSubmit(paise, note.trim())
    }) {
        Text("$accountName — current balance ${DailyLimit.formatPaise(currentBalancePaise)}")
        MoneyField("Correct balance is", correctTo, { correctTo = it })
        TextField2("Note (optional)", note, { note = it })
        Text("Saved as a balance correction. Today's limit recalculates immediately.", style = MaterialTheme.typography.bodySmall)
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Bill ----------

@Composable
fun BillFormDialog(
    title: String,
    accounts: List<Account>,
    balances: Map<Long, Long>,
    initialName: String = "",
    initialAmountPaise: Long = 0,
    initialDue: LocalDate = LocalDate.now().plusDays(1),
    initialRepeat: Boolean = false,
    initialReminderDays: Int = 1,
    initialAccountId: Long? = null,
    onDismiss: () -> Unit,
    onSubmit: (BillSubmit) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var due by remember { mutableStateOf(initialDue) }
    var repeat by remember { mutableStateOf(initialRepeat) }
    var reminder by remember { mutableStateOf(initialReminderDays.toFloat()) }
    var accountId by remember { mutableStateOf(initialAccountId) }
    var error by remember { mutableStateOf("") }

    FormDialog(title, onDismiss, onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        when {
            name.isBlank() -> error = "Enter a bill name"
            paise == null || paise <= 0 -> error = "Enter a valid amount"
            else -> onSubmit(BillSubmit(name.trim(), paise, due, repeat, reminder.toInt(), accountId))
        }
    }) {
        TextField2("Bill name (e.g. Rent, Broadband)", name, { name = it })
        MoneyField("Amount", amount, { amount = it })
        DateField("Next due date", due) { due = it }
        SwitchRow("Repeat monthly", repeat) { repeat = it }
        Column {
            Text("Remind me ${reminder.toInt()} day(s) before", style = MaterialTheme.typography.labelLarge)
            Slider(value = reminder, onValueChange = { reminder = it }, valueRange = 0f..7f, steps = 6)
        }
        AccountChips("Usually paid from (optional)", accounts, accountId, balances) { accountId = it }
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun BillPayDialog(
    billName: String,
    amountPaise: Long,
    accounts: List<Account>,
    balances: Map<Long, Long>,
    defaultAccountId: Long?,
    onDismiss: () -> Unit,
    onPay: (amountPaise: Long, accountId: Long) -> Unit
) {
    var amount by remember { mutableStateOf(paiseToInput(amountPaise)) }
    var accountId by remember { mutableStateOf(defaultAccountId ?: accounts.firstOrNull()?.id) }
    var error by remember { mutableStateOf("") }
    FormDialog("Pay $billName", onDismiss, submitText = "Mark paid", onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        when {
            paise == null || paise <= 0 -> error = "Enter a valid amount"
            accountId == null -> error = "Choose an account"
            else -> onPay(paise, accountId!!)
        }
    }) {
        MoneyField("Amount paid", amount, { amount = it })
        AccountChips("Paid from", accounts, accountId, balances) { accountId = it }
        Text("Bill payments are not counted in “spent today”.", style = MaterialTheme.typography.bodySmall)
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

// ---------- Generic amount/note edit (bill payments, adjustments) ----------

@Composable
fun AmountNoteDialog(
    title: String,
    initialAmountPaise: Long,
    allowNegative: Boolean = false,
    onDismiss: () -> Unit,
    onSubmit: (amountPaise: Long, note: String) -> Unit
) {
    var amount by remember { mutableStateOf(paiseToInput(initialAmountPaise)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    FormDialog(title, onDismiss, onSubmit = {
        val paise = DailyLimit.parseRupeesToPaise(amount)
        if (paise == null || (!allowNegative && paise <= 0)) error = "Enter a valid amount" else onSubmit(paise, note.trim())
    }) {
        MoneyField("Amount", amount, { amount = it })
        TextField2("Note (optional)", note, { note = it })
        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
    }
}

@Composable
fun ConfirmDialog(title: String, message: String, confirmText: String = "Delete", onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message) },
        confirmButton = { Button(onClick = onConfirm, colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)) { Text(confirmText) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}
