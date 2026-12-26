package com.akheeyy.spendwise.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.akheeyy.spendwise.R
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.DailyLimit
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---- Design tokens (sampled from the Spend Wise logo) ----
val Brand = Color(0xFF0E8A4D)
val BrandDark = Color(0xFF065F36)
val BrandBright = Color(0xFF35B26F)
val Ink = Color(0xFF0C2016)
val Muted = Color(0xFF68766D)
val ScreenBg = Color(0xFFF3F8F4)
val CardBorder = Color(0xFFE1ECE4)
val ExpenseRed = Color(0xFFC0392B)
val BankTint = Color(0xFFE1ECFB); val BankColor = Color(0xFF2F6BB3)
val SavingsTint = Color(0xFFFFEFD2); val SavingsColor = Color(0xFFB97900)
val CashTint = Color(0xFFDFF3E6); val CashColor = Color(0xFF065F36)

fun accountKindLabel(a: Account): String = when {
    a.isSavings -> "Savings"
    a.accountType == AccountType.CASH -> "Cash"
    else -> "Bank"
}

@Composable
fun AccountBadge(a: Account, size: Int = 52) {
    val (bg, fg, icon) = when {
        a.isSavings -> Triple(SavingsTint, SavingsColor, R.drawable.ic_savings)
        a.accountType == AccountType.CASH -> Triple(CashTint, CashColor, R.drawable.ic_cash)
        else -> Triple(BankTint, BankColor, R.drawable.ic_bank)
    }
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(bg),
        contentAlignment = Alignment.Center
    ) {
        Icon(painterResource(icon), contentDescription = accountKindLabel(a), tint = fg, modifier = Modifier.size((size * 0.52f).dp))
    }
}

@Composable
fun LogoImage(size: Int) {
    Image(
        painterResource(R.drawable.logo),
        contentDescription = "Spend Wise logo",
        modifier = Modifier.size(size.dp).clip(RoundedCornerShape((size * 0.28f).dp))
    )
}

@Composable
private fun SimpleDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(28.dp), color = Color.White, modifier = Modifier.fillMaxWidth()) {
            Column(
                Modifier.padding(22.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                content = content
            )
        }
    }
}

@Composable
private fun BigSaveButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().height(58.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand)
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
fun AmountField(value: String, onValueChange: (String) -> Unit, autofocus: Boolean = false) {
    val focus = remember { FocusRequester() }
    if (autofocus) LaunchedEffect(Unit) { runCatching { focus.requestFocus() } }
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter { it.isDigit() || it == '.' || it == ',' }) },
        prefix = { Text("₹ ", fontSize = 24.sp, fontWeight = FontWeight.Bold) },
        textStyle = LocalTextStyle.current.copy(fontSize = 30.sp, fontWeight = FontWeight.Bold),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        modifier = Modifier.fillMaxWidth().then(if (autofocus) Modifier.focusRequester(focus) else Modifier)
    )
}

@Composable
private fun AccountRadioRows(accounts: List<Account>, balances: Map<Long, Long>, selectedId: Long?, onSelect: (Long) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        accounts.forEach { a ->
            val selected = selectedId == a.id
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(18.dp))
                    .background(if (selected) Color(0xFFE4F3EA) else Color(0xFFF5F7F5))
                    .border(2.dp, if (selected) Brand else Color.Transparent, RoundedCornerShape(18.dp))
                    .clickable { onSelect(a.id) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccountBadge(a, 42)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(accountKindLabel(a), color = Muted, fontSize = 13.sp)
                }
                Text(DailyLimit.formatPaise(balances[a.id] ?: 0), fontWeight = FontWeight.SemiBold)
                if (selected) {
                    Spacer(Modifier.width(8.dp))
                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Brand)
                }
            }
        }
    }
}

private val presetLabels = listOf("Food", "Travel", "Shopping", "Bills", "Other")
private val seedNames = listOf("Food & Dining", "Groceries", "Travel", "Shopping", "Entertainment", "Health", "Education", "Other")

private fun presetFor(cat: Category): String? {
    val n = cat.name
    return presetLabels.firstOrNull { label ->
        n == label || n.startsWith("$label ") || n.startsWith("$label &") ||
            (label == "Food" && n.startsWith("Food"))
    }
}

/** Tiles shown: the 5 presets plus any custom (non-seed) categories. */
private fun categoryTiles(categories: List<Category>): List<String> {
    val extras = categories.filter { c ->
        c.name !in seedNames && presetFor(c) == null
    }.map { it.name }
    return presetLabels + extras
}

data class SimpleExpenseSubmit(val amountPaise: Long, val categoryName: String, val accountId: Long, val note: String)

// ---------------- Expense dialog ----------------

@Composable
fun ExpenseDialogSimple(
    title: String = "Add expense",
    accounts: List<Account>,
    balances: Map<Long, Long>,
    categories: List<Category>,
    initialAmountPaise: Long = 0,
    initialCategoryName: String? = null,
    initialAccountId: Long?,
    initialNote: String = "",
    onDismiss: () -> Unit,
    onSubmit: (SimpleExpenseSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var categoryName by remember {
        mutableStateOf(
            initialCategoryName
                ?: categories.firstOrNull { presetFor(it) == "Food" }?.let { "Food" }
                ?: "Food"
        )
    }
    var accountId by remember { mutableStateOf(initialAccountId ?: accounts.firstOrNull()?.id) }
    var note by remember { mutableStateOf(initialNote) }
    var showNote by remember { mutableStateOf(initialNote.isNotBlank()) }
    var error by remember { mutableStateOf("") }

    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("How much?", color = Muted, fontSize = 15.sp)
        AmountField(amount, { amount = it }, autofocus = true)

        Text("Category", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        val tiles = categoryTiles(categories)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            tiles.chunked(2).forEach { rowTiles ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowTiles.forEach { label ->
                        val selected = categoryName == label
                        Box(
                            Modifier.weight(1f).height(56.dp).clip(RoundedCornerShape(18.dp))
                                .background(if (selected) Brand else Color(0xFFEAF4EE))
                                .clickable { categoryName = label },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, color = if (selected) Color.White else Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        }
                    }
                    if (rowTiles.size == 1) Spacer(Modifier.weight(1f))
                }
            }
        }

        Text("Paid from", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        AccountRadioRows(accounts, balances, accountId) { accountId = it }

        if (showNote) {
            OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true,
                shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        } else {
            TextButton(onClick = { showNote = true }) { Text("Add a note (optional)") }
        }
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton("Save") {
            val paise = DailyLimit.parseRupeesToPaise(amount)
            when {
                paise == null || paise <= 0 -> error = "Enter the amount"
                accountId == null -> error = "Choose where you paid from"
                else -> onSubmit(SimpleExpenseSubmit(paise, categoryName, accountId!!, note.trim()))
            }
        }
    }
}

// ---------------- Add money dialog ----------------

@Composable
fun AddMoneyDialogSimple(
    title: String,
    account: Account?,
    initialAmountPaise: Long = 0,
    initialNote: String = "",
    onDismiss: () -> Unit,
    onSubmit: (amountPaise: Long, note: String) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var note by remember { mutableStateOf(initialNote) }
    var error by remember { mutableStateOf("") }
    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (account != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountBadge(account, 44)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(account.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(accountKindLabel(account), color = Muted, fontSize = 14.sp)
                }
            }
        }
        Text("How much?", color = Muted, fontSize = 15.sp)
        AmountField(amount, { amount = it }, autofocus = true)
        OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton("Save") {
            val paise = DailyLimit.parseRupeesToPaise(amount)
            if (paise == null || paise <= 0) error = "Enter the amount"
            else onSubmit(paise, note.trim())
        }
    }
}

// ---------------- Move money (transfer) dialog ----------------

@Composable
fun TransferDialogSimple(
    title: String = "Move money",
    accounts: List<Account>,
    balances: Map<Long, Long>,
    initialFromId: Long?,
    initialToId: Long? = null,
    initialAmountPaise: Long = 0,
    initialNote: String = "",
    onDismiss: () -> Unit,
    onSubmit: (TransferSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var fromId by remember { mutableStateOf(initialFromId ?: accounts.firstOrNull()?.id) }
    var toId by remember { mutableStateOf(initialToId ?: accounts.firstOrNull { it.id != fromId }?.id) }
    var note by remember { mutableStateOf(initialNote) }
    var error by remember { mutableStateOf("") }

    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Transfers are not expenses.", color = Muted, fontSize = 14.sp)
        AmountField(amount, { amount = it }, autofocus = true)
        Text("From", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        AccountRadioRows(accounts, balances, fromId) { fid ->
            fromId = fid
            if (toId == fid) toId = accounts.firstOrNull { it.id != fid }?.id
        }
        Text("To", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        AccountRadioRows(accounts.filter { it.id != fromId }, balances, toId) { toId = it }
        OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton("Save") {
            val paise = DailyLimit.parseRupeesToPaise(amount)
            when {
                paise == null || paise <= 0 -> error = "Enter the amount"
                fromId == null || toId == null -> error = "Choose both accounts"
                fromId == toId -> error = "Source and destination must be different"
                else -> onSubmit(TransferSubmit(paise, fromId!!, toId!!, note.trim(), LocalDate.now()))
            }
        }
    }
}

// ---------------- Account form (add / edit) ----------------

@Composable
fun AccountDialogSimple(
    title: String,
    initialName: String = "",
    initialType: AccountType = AccountType.BANK,
    initialIsSavings: Boolean = false,
    showTypePicker: Boolean = true,
    showOpening: Boolean = true,
    onDismiss: () -> Unit,
    onSubmit: (AccountSubmit) -> Unit
) {
    var name by remember { mutableStateOf(initialName) }
    var type by remember { mutableStateOf(initialType) }
    var opening by remember { mutableStateOf("") }
    var isSavings by remember { mutableStateOf(initialIsSavings) }
    var error by remember { mutableStateOf("") }

    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        TextField2("Name", name, { name = it })
        if (showTypePicker) {
            Text("Type", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(AccountType.BANK to "Bank", AccountType.CASH to "Cash").forEach { (t, label) ->
                    val selected = type == t
                    Box(
                        Modifier.weight(1f).height(54.dp).clip(RoundedCornerShape(18.dp))
                            .background(if (selected) Brand else Color(0xFFEAF4EE))
                            .clickable { type = t },
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = if (selected) Color.White else Ink, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
                }
            }
        }
        if (showOpening) {
            Text("Balance now (optional)", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            AmountField(opening, { opening = it })
        }
        SwitchRow("This is savings", isSavings) { isSavings = it }
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton("Save") {
            if (name.isBlank()) error = "Enter a name"
            else onSubmit(AccountSubmit(name.trim(), type, DailyLimit.parseRupeesToPaise(opening) ?: 0L, isSavings))
        }
    }
}

// ---------------- Fix balance ----------------

@Composable
fun FixBalanceDialogSimple(
    account: Account,
    currentBalancePaise: Long,
    onDismiss: () -> Unit,
    onSubmit: (correctToPaise: Long, note: String) -> Unit
) {
    var correctTo by remember { mutableStateOf(paiseToInput(currentBalancePaise)) }
    var note by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    SimpleDialog(onDismiss) {
        Text("Fix balance", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountBadge(account, 44)
            Spacer(Modifier.width(12.dp))
            Column {
                Text(account.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                Text("Now: ${DailyLimit.formatPaise(currentBalancePaise)}", color = Muted, fontSize = 14.sp)
            }
        }
        Text("What is the correct balance?", color = Muted, fontSize = 15.sp)
        AmountField(correctTo, { correctTo = it })
        OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton("Fix it") {
            val paise = DailyLimit.parseRupeesToPaise(correctTo)
            if (paise == null) error = "Enter the correct balance" else onSubmit(paise, note.trim())
        }
    }
}

// ---------------- Account detail ----------------

@Composable
fun AccountDetailDialog(
    account: Account,
    balancePaise: Long,
    onDismiss: () -> Unit,
    onAddMoney: () -> Unit,
    onMoveMoney: () -> Unit,
    onRename: () -> Unit,
    onFixBalance: () -> Unit,
    onToggleSavings: (Boolean) -> Unit,
    onToggleHidden: () -> Unit
) {
    SimpleDialog(onDismiss) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            AccountBadge(account, 52)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(account.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                Text(accountKindLabel(account) + if (account.isHidden) " · Hidden" else "", color = Muted, fontSize = 14.sp)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
        Text(DailyLimit.formatPaise(balancePaise), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = Ink)
        BigSaveButton("Add money") { onAddMoney() }
        OutlinedButton(onClick = onMoveMoney, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(20.dp)) {
            Text("Move money", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Brand)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onFixBalance, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(18.dp)) {
                Text("Fix balance", color = Ink)
            }
            OutlinedButton(onClick = onRename, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(18.dp)) {
                Text("Rename", color = Ink)
            }
        }
        SwitchRow("This is savings", account.isSavings) { onToggleSavings(it) }
        TextButton(onClick = onToggleHidden, Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (account.isHidden) "Unhide account" else "Hide account", color = Muted)
        }
    }
}

// ---------------- Shared transaction row ----------------

fun txnTitle(t: Txn, accountsById: Map<Long, Account>, categoriesById: Map<Long, Category>, billsById: Map<Long, Bill>): Pair<String, String> {
    val acc = accountsById[t.accountId]?.name ?: "Account"
    val cat = t.categoryId?.let { categoriesById[it]?.name }
    return when (t.txnType) {
        TxnType.EXPENSE -> (cat ?: "Expense") to listOf(acc, t.note).filter { it.isNotBlank() }.joinToString(" · ")
        TxnType.INCOME -> (if (t.isSalary) "Salary" else (cat ?: "Income")) to listOf(acc, t.note).filter { it.isNotBlank() }.joinToString(" · ")
        TxnType.TRANSFER -> "Moved money" to "${accountsById[t.accountId]?.name ?: "?"} → ${t.toAccountId?.let { accountsById[it]?.name } ?: "?"}${if (t.note.isNotBlank()) " · ${t.note}" else ""}"
        TxnType.BILL_PAYMENT -> (t.billId?.let { billsById[it]?.name } ?: "Bill payment") to listOf(acc, t.note).filter { it.isNotBlank() }.joinToString(" · ")
        TxnType.ADJUSTMENT -> "Balance fixed" to listOf(acc, t.note).filter { it.isNotBlank() }.joinToString(" · ")
    }
}

@Composable
fun TxnRowSimple(
    t: Txn,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>,
    onClick: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null
) {
    val (title, subtitle) = txnTitle(t, accountsById, categoriesById, billsById)
    val (amountText, amountColor) = when (t.txnType) {
        TxnType.EXPENSE, TxnType.BILL_PAYMENT -> ("−" + DailyLimit.formatPaise(t.amountPaise)) to ExpenseRed
        TxnType.INCOME -> ("+" + DailyLimit.formatPaise(t.amountPaise)) to Brand
        TxnType.TRANSFER -> DailyLimit.formatPaise(t.amountPaise) to Ink
        TxnType.ADJUSTMENT -> DailyLimit.formatPaise(t.amountPaise) to if (t.amountPaise >= 0) Brand else ExpenseRed
    }
    Card(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                if (subtitle.isNotEmpty()) Text(subtitle, color = Muted, fontSize = 13.sp)
            }
            Text(amountText, color = amountColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (onDelete != null) {
                IconButton(onClick = onDelete, modifier = Modifier.size(40.dp)) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Muted, modifier = Modifier.size(20.dp))
                }
            }
        }
    }
}

// ---------------- Home ----------------

@Composable
fun HomeScreenSimple(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    totalMoney: Long,
    spentToday: Long,
    spentThisMonth: Long,
    todayTxns: List<Txn>,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>,
    onAddAccount: () -> Unit,
    onAddExpense: () -> Unit,
    onAccountTap: (Account) -> Unit,
    onAddMoney: (Account) -> Unit,
    onSeeAll: () -> Unit,
    onTxnTap: (Txn) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoImage(46)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Spend Wise", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Bank · Savings · Cash", color = Muted, fontSize = 13.sp)
            }
        }

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(BrandBright, BrandDark))).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("TOTAL MONEY", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(DailyLimit.formatPaise(totalMoney), color = Color.White, fontSize = 42.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Text("Spent today  ${DailyLimit.formatPaise(spentToday)}", color = Color.White, fontSize = 15.sp)
                Text("Spent this month  ${DailyLimit.formatPaise(spentThisMonth)}", color = Color.White.copy(alpha = 0.85f), fontSize = 15.sp)
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("My money", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onAddAccount) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Brand, modifier = Modifier.size(18.dp))
                Text(" Add account", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
            }
        }

        if (accounts.isEmpty()) {
            Text("No accounts shown. Add a bank, savings or cash account.", color = Muted, fontSize = 15.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { a ->
                    Card(
                        Modifier.fillMaxWidth().clickable { onAccountTap(a) },
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        border = BorderStroke(1.dp, CardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AccountBadge(a, 52)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Text(accountKindLabel(a), color = Muted, fontSize = 13.sp)
                            }
                            Text(DailyLimit.formatPaise(balances[a.id] ?: 0), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(Color(0xFFE4F3EA)).clickable { onAddMoney(a) },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Add money to ${a.name}", tint = Brand)
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = onAddExpense,
            modifier = Modifier.fillMaxWidth().height(66.dp),
            shape = RoundedCornerShape(24.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand)
        ) {
            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(24.dp))
            Spacer(Modifier.width(6.dp))
            Text("Add Expense", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Today", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (todayTxns.isNotEmpty()) TextButton(onClick = onSeeAll) { Text("See all", color = Brand, fontWeight = FontWeight.SemiBold) }
        }
        if (todayTxns.isEmpty()) {
            Text("No expenses today yet. Tap Add Expense to start.", color = Muted, fontSize = 15.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                todayTxns.take(6).forEach { t ->
                    TxnRowSimple(t, accountsById, categoriesById, billsById, onClick = { onTxnTap(t) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}

// ---------------- History ----------------

@Composable
fun HistoryScreenSimple(
    txns: List<Txn>,
    spentThisMonth: Long,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>,
    onEdit: (Txn) -> Unit,
    onDelete: (Txn) -> Unit
) {
    val today = LocalDate.now()
    val groups = txns.groupBy { it.date }.entries.sortedByDescending { it.key }
    val fmt = remember { DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH) }
    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Text("History", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Spent this month  ${DailyLimit.formatPaise(spentThisMonth)}", color = Muted, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
        }
        if (groups.isEmpty()) {
            item { Text("No entries yet.", color = Muted, fontSize = 16.sp) }
        }
        groups.forEach { (date, dayTxns) ->
            val label = when (date) {
                today -> "Today"
                today.minusDays(1) -> "Yesterday"
                else -> date.format(fmt)
            }
            item(key = "h_$date") {
                Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
            items(dayTxns, key = { "t_${it.id}" }) { t ->
                TxnRowSimple(t, accountsById, categoriesById, billsById,
                    onClick = { onEdit(t) }, onDelete = { onDelete(t) })
            }
        }
        item {
            Text("Tap an entry to edit it. Transfers between your accounts are not expenses.", color = Muted, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---------------- More ----------------

@Composable
fun MoreScreenSimple(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    onAddAccount: () -> Unit,
    onAccountTap: (Account) -> Unit
) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("More", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("My accounts", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        if (accounts.isEmpty()) Text("No accounts yet.", color = Muted, fontSize = 15.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            accounts.forEach { a ->
                Card(
                    Modifier.fillMaxWidth().clickable { onAccountTap(a) },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        AccountBadge(a, 48)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(accountKindLabel(a) + if (a.isHidden) " · Hidden" else "", color = Muted, fontSize = 13.sp)
                        }
                        Text(DailyLimit.formatPaise(balances[a.id] ?: 0), fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }
                }
            }
        }
        OutlinedButton(onClick = onAddAccount, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(20.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Brand)
            Spacer(Modifier.width(6.dp))
            Text("Add account", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }
        Spacer(Modifier.height(6.dp))
        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xFFEAF4EE)),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                LogoImage(44)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Spend Wise", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Your money stays on this phone.\nWorks offline — no login, no ads.", color = Muted, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}
