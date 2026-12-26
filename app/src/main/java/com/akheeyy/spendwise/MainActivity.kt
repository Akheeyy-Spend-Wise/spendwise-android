package com.akheeyy.spendwise

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.List
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.DailyLimit
import com.akheeyy.spendwise.ui.*
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Brand,
                    onPrimary = Color.White,
                    background = ScreenBg,
                    surface = Color.White,
                    onSurface = Ink,
                    error = ExpenseRed
                )
            ) {
                Surface(Modifier.fillMaxSize(), color = ScreenBg) { SpendWiseApp() }
            }
        }
    }
}

private enum class Tab(val label: String) { HOME("Home"), HISTORY("History"), MORE("More") }

// ---------------- App shell ----------------

@Composable
private fun SpendWiseApp() {
    val context = LocalContext.current
    val db = remember { AppDatabase.get(context) }
    val repo = remember { Repository(db) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { repo.ensureSeeded() }

    val accounts by repo.accounts.observeAll().collectAsState(initial = emptyList())
    val txns by repo.txns.observeAll().collectAsState(initial = emptyList())
    val bills by repo.bills.observeAll().collectAsState(initial = emptyList())
    val categories by repo.categories.observeAll().collectAsState(initial = emptyList())
    val settings by repo.settingsDao.observe().collectAsState(initial = null)

    val today = LocalDate.now()
    val balances = remember(accounts, txns) { repo.balances(accounts, txns) }
    val accountsById = remember(accounts) { accounts.associateBy { it.id } }
    val categoriesById = remember(categories) { categories.associateBy { it.id } }
    val billsById = remember(bills) { bills.associateBy { it.id } }
    val visibleAccounts = accounts.filter { !it.isHidden }
    val expenseCategoriesAll = categories.filter { it.kind == CategoryKind.EXPENSE.name }
        .sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
    val expenseCategories = expenseCategoriesAll.filter { !it.isArchived }

    var tab by remember { mutableStateOf(Tab.HOME) }
    var expenseOpen by remember { mutableStateOf(false) }
    var expenseEdit by remember { mutableStateOf<Txn?>(null) }
    var addMoneyAccount by remember { mutableStateOf<Account?>(null) }
    var incomeEdit by remember { mutableStateOf<Txn?>(null) }
    var transferEdit by remember { mutableStateOf<Txn?>(null) }
    var transferFrom by remember { mutableStateOf<Account?>(null) }
    var transferOpen by remember { mutableStateOf(false) }
    var detailAccountId by remember { mutableStateOf<Long?>(null) }
    var addAccountOpen by remember { mutableStateOf(false) }
    var editAccountId by remember { mutableStateOf<Long?>(null) }
    var fixAccountId by remember { mutableStateOf<Long?>(null) }
    var genericEdit by remember { mutableStateOf<Txn?>(null) }
    var deleteTxn by remember { mutableStateOf<Txn?>(null) }

    val s = settings
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Brand) }
        return
    }

    if (!s.setupDone) {
        SetupSimple(
            onFinish = { rows ->
                scope.launch {
                    var order = 0
                    var salaryId = 0L
                    for ((sub, opening) in rows) {
                        val id = repo.accounts.upsert(
                            Account(name = sub.name, type = sub.type.name, isSavings = sub.isSavings,
                                openingPaise = opening, sortOrder = order++)
                        )
                        if (salaryId == 0L && sub.type == AccountType.BANK && !sub.isSavings) salaryId = id
                    }
                    val cur = repo.settingsDao.get() ?: Settings()
                    repo.settingsDao.upsert(
                        cur.copy(
                            setupDone = true,
                            salaryAccountId = if (salaryId != 0L) salaryId else cur.salaryAccountId,
                            lastConfirmedPaydayEpochDay = DailyLimit.latestPaydayOnOrBefore(LocalDate.now(), cur.paydayDay).toEpochDay()
                        )
                    )
                }
            }
        )
        return
    }

    val spentToday = repo.spentTodayNonBill(txns, today)
    val thisMonth = YearMonth.now()
    val spentThisMonth = txns.filter { it.txnType == TxnType.EXPENSE && YearMonth.from(it.date) == thisMonth }.sumOf { it.amountPaise }
    val totalMoney = visibleAccounts.sumOf { balances[it.id] ?: 0 }
    val todayTxns = txns.filter { it.date == today }

    fun openEdit(t: Txn) {
        when (t.txnType) {
            TxnType.EXPENSE -> { expenseEdit = t; expenseOpen = true }
            TxnType.INCOME -> incomeEdit = t
            TxnType.TRANSFER -> { transferEdit = t; transferFrom = null; transferOpen = true }
            else -> genericEdit = t
        }
    }

    Scaffold(
        containerColor = ScreenBg,
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Tab.values().forEach { t ->
                    val icon = when (t) {
                        Tab.HOME -> Icons.Filled.Home
                        Tab.HISTORY -> Icons.Filled.List
                        Tab.MORE -> Icons.Filled.Menu
                    }
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(icon, contentDescription = t.label) },
                        label = { Text(t.label) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Brand,
                            selectedTextColor = Brand,
                            indicatorColor = Color(0xFFE4F3EA)
                        )
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                Tab.HOME -> HomeScreenSimple(
                    accounts = visibleAccounts, balances = balances, totalMoney = totalMoney,
                    spentToday = spentToday, spentThisMonth = spentThisMonth, todayTxns = todayTxns,
                    accountsById = accountsById, categoriesById = categoriesById, billsById = billsById,
                    onAddAccount = { addAccountOpen = true },
                    onAddExpense = { expenseEdit = null; expenseOpen = true },
                    onAccountTap = { detailAccountId = it.id },
                    onAddMoney = { addMoneyAccount = it },
                    onSeeAll = { tab = Tab.HISTORY },
                    onTxnTap = { openEdit(it) }
                )
                Tab.HISTORY -> HistoryScreenSimple(
                    txns = txns, spentThisMonth = spentThisMonth,
                    accountsById = accountsById, categoriesById = categoriesById, billsById = billsById,
                    onEdit = { openEdit(it) },
                    onDelete = { deleteTxn = it }
                )
                Tab.MORE -> MoreScreenSimple(
                    accounts = accounts, balances = balances,
                    expenseCategories = expenseCategoriesAll, txns = txns,
                    onAddAccount = { addAccountOpen = true },
                    onAccountTap = { detailAccountId = it.id },
                    onAddCategory = { name, color, icon ->
                        scope.launch {
                            repo.categories.insert(Category(name = name, kind = CategoryKind.EXPENSE.name,
                                colorHex = color, iconKey = icon, sortOrder = 1000 + expenseCategoriesAll.size))
                        }
                    },
                    onUpdateCategory = { cat, name, color, icon ->
                        scope.launch { repo.categories.update(cat.copy(name = name, colorHex = color, iconKey = icon)) }
                    },
                    onArchiveCategory = { cat ->
                        scope.launch { repo.categories.update(cat.copy(isArchived = true)) }
                    },
                    onRestoreCategory = { cat ->
                        scope.launch { repo.categories.update(cat.copy(isArchived = false)) }
                    }
                )
            }
        }
    }

    // ---------- Dialogs ----------

    if (expenseOpen) {
        val editing = expenseEdit
        val validIds = visibleAccounts.map { it.id }.toSet()
        val visibleCatIds = expenseCategories.map { it.id }.toSet()
        ExpenseDialogSimple(
            title = if (editing != null) "Edit expense" else "Add expense",
            accounts = visibleAccounts, balances = balances, categories = expenseCategories,
            initialAmountPaise = editing?.amountPaise ?: 0,
            initialCategoryId = editing?.categoryId ?: s.lastExpenseCategoryId.takeIf { it in visibleCatIds },
            initialAccountId = editing?.accountId ?: s.lastExpenseAccountId.takeIf { it in validIds } ?: visibleAccounts.firstOrNull()?.id,
            initialNote = editing?.note ?: "",
            onDismiss = { expenseOpen = false; expenseEdit = null },
            onCreateCategory = { name, color, icon ->
                scope.launch {
                    repo.categories.insert(Category(name = name, kind = CategoryKind.EXPENSE.name,
                        colorHex = color, iconKey = icon, sortOrder = 1000 + expenseCategoriesAll.size))
                }
            },
            onSubmit = { sub ->
                scope.launch {
                    if (editing != null) {
                        repo.txns.update(editing.copy(amountPaise = sub.amountPaise, categoryId = sub.categoryId,
                            accountId = sub.accountId, note = sub.note))
                    } else {
                        repo.txns.insert(Txn(type = TxnType.EXPENSE.name, amountPaise = sub.amountPaise,
                            accountId = sub.accountId, categoryId = sub.categoryId, note = sub.note,
                            dateEpochDay = LocalDate.now().toEpochDay()))
                    }
                    val cur = repo.settingsDao.get()
                    if (cur != null) repo.settingsDao.upsert(cur.copy(
                        lastExpenseAccountId = sub.accountId,
                        lastExpenseCategoryId = sub.categoryId
                    ))
                }
                expenseOpen = false; expenseEdit = null
            }
        )
    }

    addMoneyAccount?.let { acc ->
        AddMoneyDialogSimple(
            title = "Add money", account = acc,
            onDismiss = { addMoneyAccount = null },
            onSubmit = { amount, note ->
                scope.launch {
                    repo.txns.insert(Txn(type = TxnType.INCOME.name, amountPaise = amount,
                        accountId = acc.id, note = note, dateEpochDay = LocalDate.now().toEpochDay()))
                }
                addMoneyAccount = null
            }
        )
    }

    incomeEdit?.let { t ->
        AddMoneyDialogSimple(
            title = "Edit income", account = accountsById[t.accountId],
            initialAmountPaise = t.amountPaise, initialNote = t.note,
            onDismiss = { incomeEdit = null },
            onSubmit = { amount, note ->
                scope.launch { repo.txns.update(t.copy(amountPaise = amount, note = note)) }
                incomeEdit = null
            }
        )
    }

    if (transferOpen) {
        val editing = transferEdit
        TransferDialogSimple(
            title = if (editing != null) "Edit transfer" else "Move money",
            accounts = visibleAccounts, balances = balances,
            initialFromId = editing?.accountId ?: transferFrom?.id ?: visibleAccounts.firstOrNull()?.id,
            initialToId = editing?.toAccountId,
            initialAmountPaise = editing?.amountPaise ?: 0,
            initialNote = editing?.note ?: "",
            onDismiss = { transferOpen = false; transferEdit = null; transferFrom = null },
            onSubmit = { sub ->
                scope.launch {
                    if (editing != null) {
                        repo.txns.update(editing.copy(amountPaise = sub.amountPaise, accountId = sub.fromId,
                            toAccountId = sub.toId, note = sub.note))
                    } else {
                        repo.txns.insert(Txn(type = TxnType.TRANSFER.name, amountPaise = sub.amountPaise,
                            accountId = sub.fromId, toAccountId = sub.toId, note = sub.note,
                            dateEpochDay = LocalDate.now().toEpochDay()))
                    }
                }
                transferOpen = false; transferEdit = null; transferFrom = null
            }
        )
    }

    detailAccountId?.let { id ->
        accountsById[id]?.let { acc ->
            AccountDetailDialog(
                account = acc, balancePaise = balances[acc.id] ?: 0,
                onDismiss = { detailAccountId = null },
                onAddMoney = { detailAccountId = null; addMoneyAccount = acc },
                onMoveMoney = { detailAccountId = null; transferEdit = null; transferFrom = acc; transferOpen = true },
                onRename = { detailAccountId = null; editAccountId = acc.id },
                onFixBalance = { detailAccountId = null; fixAccountId = acc.id },
                onToggleSavings = { v -> scope.launch { repo.accounts.update(acc.copy(isSavings = v)) } },
                onToggleHidden = { scope.launch { repo.accounts.update(acc.copy(isHidden = !acc.isHidden)) } }
            )
        }
    }

    if (addAccountOpen) {
        AccountDialogSimple(
            title = "Add account",
            onDismiss = { addAccountOpen = false },
            onSubmit = { sub ->
                scope.launch {
                    repo.accounts.upsert(Account(name = sub.name, type = sub.type.name, isSavings = sub.isSavings,
                        openingPaise = sub.openingPaise, sortOrder = accounts.size))
                }
                addAccountOpen = false
            }
        )
    }

    editAccountId?.let { id ->
        accountsById[id]?.let { acc ->
            AccountDialogSimple(
                title = "Edit account", initialName = acc.name, initialType = acc.accountType,
                initialIsSavings = acc.isSavings, showTypePicker = false, showOpening = false,
                onDismiss = { editAccountId = null },
                onSubmit = { sub ->
                    scope.launch { repo.accounts.update(acc.copy(name = sub.name, isSavings = sub.isSavings)) }
                    editAccountId = null
                }
            )
        }
    }

    fixAccountId?.let { id ->
        accountsById[id]?.let { acc ->
            FixBalanceDialogSimple(
                account = acc, currentBalancePaise = balances[acc.id] ?: 0,
                onDismiss = { fixAccountId = null },
                onSubmit = { correctTo, note ->
                    scope.launch {
                        val fresh = repo.balances(repo.accounts.getAll(), repo.txns.getAll())
                        val delta = correctTo - (fresh[acc.id] ?: 0)
                        if (delta != 0L) {
                            repo.txns.insert(Txn(type = TxnType.ADJUSTMENT.name, amountPaise = delta,
                                accountId = acc.id, note = note.ifBlank { "Balance fixed" },
                                dateEpochDay = LocalDate.now().toEpochDay()))
                        }
                    }
                    fixAccountId = null
                }
            )
        }
    }

    genericEdit?.let { t ->
        AmountNoteDialog(
            title = if (t.txnType == TxnType.ADJUSTMENT) "Edit balance fix" else "Edit bill payment",
            initialAmountPaise = t.amountPaise,
            allowNegative = t.txnType == TxnType.ADJUSTMENT,
            onDismiss = { genericEdit = null },
            onSubmit = { amount, note ->
                scope.launch { repo.txns.update(t.copy(amountPaise = amount, note = note)) }
                genericEdit = null
            }
        )
    }

    deleteTxn?.let { t ->
        ConfirmDialog(
            title = "Delete this entry?",
            message = "This cannot be undone. Balances will update immediately.",
            onDismiss = { deleteTxn = null },
            onConfirm = {
                scope.launch { repo.txns.delete(t) }
                deleteTxn = null
            }
        )
    }
}

// ---------------- Setup ----------------

private class SetupRowState(name: String, val type: AccountType, val isSavings: Boolean) {
    var name by mutableStateOf(name)
    var amount by mutableStateOf("")
}

@Composable
private fun SetupSimple(onFinish: (List<Pair<AccountSubmit, Long>>) -> Unit) {
    val rows = remember {
        mutableStateListOf(
            SetupRowState("Bank", AccountType.BANK, false),
            SetupRowState("Savings", AccountType.BANK, true),
            SetupRowState("Cash", AccountType.CASH, false)
        )
    }
    var error by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp, vertical = 28.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        LogoImage(92)
        Text("Spend Wise", fontSize = 32.sp, fontWeight = FontWeight.Bold)
        Text(
            "Your bank, savings and cash\nin one simple place.",
            color = Muted, fontSize = 16.sp, lineHeight = 22.sp
        )

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = Color.White),
            border = BorderStroke(1.dp, CardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Your money places", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Add the money you have now. You can change everything later.", color = Muted, fontSize = 14.sp)

                rows.forEachIndexed { idx, row ->
                    Row(verticalAlignment = Alignment.Top) {
                        AccountBadge(Account(name = row.name.ifBlank { "?" }, type = row.type.name, isSavings = row.isSavings), 50)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            TextField2("Name", row.name, { row.name = it })
                            MoneyField("Balance (optional)", row.amount, { row.amount = it })
                        }
                        if (rows.size > 1) {
                            IconButton(onClick = { rows.removeAt(idx) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = Muted)
                            }
                        }
                    }
                }

                TextButton(onClick = { rows.add(SetupRowState("", AccountType.BANK, false)) }) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Brand, modifier = Modifier.size(18.dp))
                    Text(" Add another account", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                if (error.isNotEmpty()) Text(error, color = ExpenseRed)
            }
        }

        Button(
            onClick = {
                val subs = rows.filter { it.name.isNotBlank() }
                if (subs.isEmpty()) {
                    error = "Give at least one account a name"
                } else {
                    val payload = subs.map { row ->
                        AccountSubmit(row.name.trim(), row.type, DailyLimit.parseRupeesToPaise(row.amount) ?: 0L, row.isSavings) to
                            (DailyLimit.parseRupeesToPaise(row.amount) ?: 0L)
                    }
                    onFinish(payload)
                }
            },
            modifier = Modifier.fillMaxWidth().height(62.dp),
            shape = RoundedCornerShape(22.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Brand)
        ) { Text("Start", fontSize = 19.sp, fontWeight = FontWeight.Bold) }

        Text("No login. Your money stays on this phone.", color = Muted, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
    }
}
