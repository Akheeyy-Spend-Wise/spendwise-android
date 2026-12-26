package com.akheeyy.spendwise

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.DailyLimit
import com.akheeyy.spendwise.ui.*
import com.akheeyy.spendwise.work.ReminderScheduler
import kotlinx.coroutines.launch
import java.time.LocalDate

private val BrandGreen = Color(0xFF1B7A43)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = BrandGreen,
                    onPrimary = Color.White,
                    secondary = Color(0xFF8A6D00),
                    error = Color(0xFFB3261E),
                    surface = Color(0xFFF7F8F7)
                )
            ) {
                Surface(Modifier.fillMaxSize()) { SpendWiseApp() }
            }
        }
    }
}

private enum class Tab(val label: String) {
    HOME("Home"), HISTORY("History"), BILLS("Bills"), SUMMARY("Summary"), ACCOUNTS("Accounts")
}

@OptIn(ExperimentalMaterial3Api::class)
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
    val expenseCategories = categories.filter { it.kind == CategoryKind.EXPENSE.name }
    val incomeCategories = categories.filter { it.kind == CategoryKind.INCOME.name }

    var snapshot by remember { mutableStateOf<LimitSnapshot?>(null) }
    LaunchedEffect(settings, accounts, txns, bills) {
        val s = settings
        if (s != null && s.setupDone && accounts.isNotEmpty()) {
            snapshot = repo.ensureTodaySnapshot(accounts, txns, bills, s, today)
        }
    }

    fun recalcNow() {
        scope.launch {
            val s = repo.settingsDao.get() ?: return@launch
            snapshot = repo.recalculateTodaySnapshot(
                repo.accounts.getAll(), repo.txns.getAll(), repo.bills.getAll(), s, LocalDate.now()
            )
        }
    }

    // Dialog states
    var tab by remember { mutableStateOf(Tab.HOME) }
    var showExpense by remember { mutableStateOf<Txn?>(null) }
    var expenseOpen by remember { mutableStateOf(false) }
    var incomeEdit by remember { mutableStateOf<Txn?>(null) }
    var incomeOpen by remember { mutableStateOf(false) }
    var transferEdit by remember { mutableStateOf<Txn?>(null) }
    var transferOpen by remember { mutableStateOf(false) }
    var salaryConfirmOpen by remember { mutableStateOf(false) }
    var addAccountOpen by remember { mutableStateOf(false) }
    var editAccount by remember { mutableStateOf<Account?>(null) }
    var correctAccount by remember { mutableStateOf<Account?>(null) }
    var addBillOpen by remember { mutableStateOf(false) }
    var editBill by remember { mutableStateOf<Bill?>(null) }
    var payBill by remember { mutableStateOf<Bill?>(null) }
    var genericEdit by remember { mutableStateOf<Txn?>(null) }
    var deleteTxn by remember { mutableStateOf<Txn?>(null) }
    var deleteBill by remember { mutableStateOf<Bill?>(null) }

    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* granted or not, reminders just stay silent */ }

    fun maybeRequestNotifications() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val s = settings
    if (s == null) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        return
    }

    if (!s.setupDone) {
        SetupScreen(
            accounts = accounts, balances = balances, bills = bills,
            initialPaydayDay = s.paydayDay,
            onAddAccount = { sub ->
                scope.launch {
                    repo.accounts.upsert(
                        Account(name = sub.name, type = sub.type.name, isSavings = sub.isSavings,
                            openingPaise = sub.openingPaise, sortOrder = accounts.size)
                    )
                }
            },
            onAddBill = { sub ->
                scope.launch {
                    repo.bills.insert(
                        Bill(name = sub.name, amountPaise = sub.amountPaise, nextDueEpochDay = sub.due.toEpochDay(),
                            repeatMonthly = sub.repeatMonthly, anchorDay = sub.due.dayOfMonth,
                            reminderDaysBefore = sub.reminderDays, accountId = sub.accountId)
                    )
                }
            },
            onFinish = { paydayDay, targetPaise, salaryAccountId ->
                scope.launch {
                    val cur = repo.settingsDao.get() ?: Settings()
                    repo.settingsDao.upsert(
                        cur.copy(
                            setupDone = true, paydayDay = paydayDay, savingsTargetPaise = targetPaise,
                            salaryAccountId = salaryAccountId,
                            lastConfirmedPaydayEpochDay = DailyLimit.latestPaydayOnOrBefore(LocalDate.now(), paydayDay).toEpochDay()
                        )
                    )
                    ReminderScheduler.schedule(context)
                }
                maybeRequestNotifications()
            }
        )
        return
    }

    val pendingPayday = repo.pendingPayday(s, today)
    val spentToday = repo.spentTodayNonBill(txns, today)
    val reserved = repo.reservedBills(bills, s, today)
    val nonSavingsTotal = visibleAccounts.filter { !it.isSavings }.sumOf { balances[it.id] ?: 0 }
    val savingsTotal = visibleAccounts.filter { it.isSavings }.sumOf { balances[it.id] ?: 0 }

    Scaffold(
        topBar = { TopAppBar(title = { Text("Spend Wise") }) },
        bottomBar = {
            NavigationBar {
                Tab.values().forEach { t ->
                    val icon = when (t) {
                        Tab.HOME -> Icons.Filled.Home
                        Tab.HISTORY -> Icons.Filled.List
                        Tab.BILLS -> Icons.Filled.DateRange
                        Tab.SUMMARY -> Icons.Filled.Star
                        Tab.ACCOUNTS -> Icons.Filled.AccountCircle
                    }
                    NavigationBarItem(
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(icon, contentDescription = t.label) },
                        label = { Text(t.label) }
                    )
                }
            }
        }
    ) { padding ->
        Box(Modifier.padding(padding).fillMaxSize()) {
            when (tab) {
                Tab.HOME -> HomeScreen(
                    accounts = visibleAccounts, balances = balances, settings = s,
                    snapshot = snapshot, spentToday = spentToday,
                    nonSavingsTotal = nonSavingsTotal, savingsTotal = savingsTotal,
                    pendingPayday = pendingPayday,
                    onAddExpense = { showExpense = null; expenseOpen = true },
                    onAddIncome = { incomeEdit = null; incomeOpen = true },
                    onAddTransfer = { transferEdit = null; transferOpen = true },
                    onConfirmSalary = { salaryConfirmOpen = true }
                )
                Tab.HISTORY -> HistoryScreen(
                    txns = txns, accountsById = accountsById, categoriesById = categoriesById, billsById = billsById,
                    onEdit = { t ->
                        when (t.txnType) {
                            TxnType.EXPENSE -> { showExpense = t; expenseOpen = true }
                            TxnType.INCOME -> { incomeEdit = t; incomeOpen = true }
                            TxnType.TRANSFER -> { transferEdit = t; transferOpen = true }
                            else -> genericEdit = t
                        }
                    },
                    onDelete = { deleteTxn = it }
                )
                Tab.BILLS -> BillsScreen(
                    bills = bills, reservedPaise = reserved, today = today,
                    onAdd = { addBillOpen = true },
                    onEdit = { editBill = it },
                    onDelete = { deleteBill = it },
                    onPay = { payBill = it }
                )
                Tab.SUMMARY -> SummaryScreen(
                    txns = txns, accountsById = accountsById, categoriesById = categoriesById, billsById = billsById
                )
                Tab.ACCOUNTS -> AccountsScreen(
                    accounts = accounts, balances = balances, settings = s,
                    onAdd = { addAccountOpen = true },
                    onRename = { editAccount = it },
                    onCorrect = { correctAccount = it },
                    onToggleSavings = { acc, v -> scope.launch { repo.accounts.update(acc.copy(isSavings = v)) } },
                    onToggleHidden = { acc -> scope.launch { repo.accounts.update(acc.copy(isHidden = !acc.isHidden)) } },
                    onSetSalary = { acc ->
                        scope.launch {
                            val cur = repo.settingsDao.get() ?: return@launch
                            repo.settingsDao.upsert(cur.copy(salaryAccountId = acc.id))
                        }
                    },
                    onSavePaydayDay = { day ->
                        scope.launch {
                            val cur = repo.settingsDao.get() ?: return@launch
                            repo.settingsDao.upsert(cur.copy(paydayDay = day))
                        }
                    },
                    onSaveSavingsTarget = { target ->
                        scope.launch {
                            val cur = repo.settingsDao.get() ?: return@launch
                            repo.settingsDao.upsert(cur.copy(savingsTargetPaise = target))
                        }
                    }
                )
            }
        }
    }

    // ---------- Dialogs ----------

    fun defaultExpenseAccount(): Long? {
        val validIds = visibleAccounts.map { it.id }.toSet()
        return when {
            s.lastExpenseAccountId in validIds -> s.lastExpenseAccountId
            s.salaryAccountId in validIds -> s.salaryAccountId
            else -> visibleAccounts.firstOrNull()?.id
        }
    }

    if (expenseOpen) {
        val editing = showExpense
        ExpenseForm(
            title = if (editing != null) "Edit expense" else "Add expense",
            accounts = visibleAccounts, balances = balances, categories = expenseCategories,
            initialAmountPaise = editing?.amountPaise ?: 0,
            initialCategoryId = editing?.categoryId,
            initialAccountId = editing?.accountId ?: defaultExpenseAccount(),
            initialNote = editing?.note ?: "",
            initialDate = editing?.date ?: today,
            onDismiss = { expenseOpen = false; showExpense = null },
            onCreateCategory = { name -> scope.launch { repo.categories.insert(Category(name = name)) } },
            onSubmit = { sub ->
                scope.launch {
                    if (editing != null) {
                        repo.txns.update(editing.copy(amountPaise = sub.amountPaise, categoryId = sub.categoryId,
                            accountId = sub.accountId, note = sub.note, dateEpochDay = sub.date.toEpochDay()))
                    } else {
                        repo.txns.insert(Txn(type = TxnType.EXPENSE.name, amountPaise = sub.amountPaise,
                            accountId = sub.accountId, categoryId = sub.categoryId, note = sub.note,
                            dateEpochDay = sub.date.toEpochDay()))
                    }
                    val cur = repo.settingsDao.get()
                    if (cur != null) repo.settingsDao.upsert(cur.copy(lastExpenseAccountId = sub.accountId))
                }
                expenseOpen = false; showExpense = null
            }
        )
    }

    if (incomeOpen) {
        val editing = incomeEdit
        IncomeForm(
            title = if (editing != null) "Edit income" else "Add income",
            accounts = visibleAccounts, balances = balances, categories = incomeCategories,
            initialAmountPaise = editing?.amountPaise ?: 0,
            initialAccountId = editing?.accountId ?: s.salaryAccountId.takeIf { it != 0L },
            initialCategoryId = editing?.categoryId,
            initialNote = editing?.note ?: "",
            initialDate = editing?.date ?: today,
            initialIsSalary = editing?.isSalary ?: false,
            onDismiss = { incomeOpen = false; incomeEdit = null },
            onSubmit = { sub ->
                scope.launch {
                    if (editing != null) {
                        repo.txns.update(editing.copy(amountPaise = sub.amountPaise, accountId = sub.accountId,
                            categoryId = sub.categoryId, note = sub.note, dateEpochDay = sub.date.toEpochDay(),
                            isSalary = sub.isSalary))
                    } else {
                        repo.txns.insert(Txn(type = TxnType.INCOME.name, amountPaise = sub.amountPaise,
                            accountId = sub.accountId, categoryId = sub.categoryId, note = sub.note,
                            dateEpochDay = sub.date.toEpochDay(), isSalary = sub.isSalary))
                    }
                    if (sub.isSalary) {
                        val cur = repo.settingsDao.get()
                        if (cur != null) {
                            val confirmed = repo.pendingPayday(cur, LocalDate.now())
                                ?: DailyLimit.latestPaydayOnOrBefore(LocalDate.now(), cur.paydayDay)
                            repo.settingsDao.upsert(cur.copy(
                                lastConfirmedPaydayEpochDay = confirmed.toEpochDay(),
                                lastSalaryPaise = sub.amountPaise,
                                salaryAccountId = sub.accountId
                            ))
                        }
                        recalcNow()
                    }
                }
                incomeOpen = false; incomeEdit = null
            }
        )
    }

    if (salaryConfirmOpen && pendingPayday != null) {
        val salaryCategoryId = incomeCategories.firstOrNull { it.name == "Salary" }?.id
        SalaryConfirmDialog(
            payday = pendingPayday, accounts = visibleAccounts, balances = balances,
            defaultAccountId = s.salaryAccountId.takeIf { it != 0L },
            defaultAmountPaise = s.lastSalaryPaise,
            onDismiss = { salaryConfirmOpen = false },
            onConfirm = { sub ->
                scope.launch {
                    repo.txns.insert(Txn(type = TxnType.INCOME.name, amountPaise = sub.amountPaise,
                        accountId = sub.accountId, categoryId = salaryCategoryId, note = "Salary",
                        dateEpochDay = sub.arrivalDate.toEpochDay(), isSalary = true))
                    val cur = repo.settingsDao.get()
                    if (cur != null) repo.settingsDao.upsert(cur.copy(
                        lastConfirmedPaydayEpochDay = pendingPayday.toEpochDay(),
                        lastSalaryPaise = sub.amountPaise, salaryAccountId = sub.accountId))
                    recalcNow()
                }
                salaryConfirmOpen = false
            }
        )
    }

    if (transferOpen) {
        val editing = transferEdit
        TransferForm(
            title = if (editing != null) "Edit transfer" else "Transfer",
            accounts = visibleAccounts, balances = balances,
            initialAmountPaise = editing?.amountPaise ?: 0,
            initialFromId = editing?.accountId ?: s.salaryAccountId.takeIf { it != 0L },
            initialToId = editing?.toAccountId,
            initialNote = editing?.note ?: "",
            initialDate = editing?.date ?: today,
            onDismiss = { transferOpen = false; transferEdit = null },
            onSubmit = { sub ->
                scope.launch {
                    if (editing != null) {
                        repo.txns.update(editing.copy(amountPaise = sub.amountPaise, accountId = sub.fromId,
                            toAccountId = sub.toId, note = sub.note, dateEpochDay = sub.date.toEpochDay()))
                    } else {
                        repo.txns.insert(Txn(type = TxnType.TRANSFER.name, amountPaise = sub.amountPaise,
                            accountId = sub.fromId, toAccountId = sub.toId, note = sub.note,
                            dateEpochDay = sub.date.toEpochDay()))
                    }
                }
                transferOpen = false; transferEdit = null
            }
        )
    }

    if (addAccountOpen) {
        AccountFormDialog(onDismiss = { addAccountOpen = false }, onSubmit = { sub ->
            scope.launch {
                repo.accounts.upsert(Account(name = sub.name, type = sub.type.name, isSavings = sub.isSavings,
                    openingPaise = sub.openingPaise, sortOrder = accounts.size))
            }
            addAccountOpen = false
        })
    }

    editAccount?.let { acc ->
        AccountFormDialog(
            title = "Edit account", initialName = acc.name, initialType = acc.accountType,
            initialIsSavings = acc.isSavings, showOpening = false,
            onDismiss = { editAccount = null },
            onSubmit = { sub ->
                scope.launch { repo.accounts.update(acc.copy(name = sub.name, type = sub.type.name, isSavings = sub.isSavings)) }
                editAccount = null
            }
        )
    }

    correctAccount?.let { acc ->
        CorrectionDialog(
            accountName = acc.displayName, currentBalancePaise = balances[acc.id] ?: 0,
            onDismiss = { correctAccount = null },
            onSubmit = { correctTo, note ->
                scope.launch {
                    val freshBalances = repo.balances(repo.accounts.getAll(), repo.txns.getAll())
                    val delta = correctTo - (freshBalances[acc.id] ?: 0)
                    if (delta != 0L) {
                        repo.txns.insert(Txn(type = TxnType.ADJUSTMENT.name, amountPaise = delta,
                            accountId = acc.id, note = note.ifBlank { "Balance correction" },
                            dateEpochDay = LocalDate.now().toEpochDay()))
                    }
                    correctAccount = null
                    recalcNow()
                }
            }
        )
    }

    if (addBillOpen) {
        BillFormDialog(
            title = "Add bill", accounts = visibleAccounts, balances = balances,
            onDismiss = { addBillOpen = false },
            onSubmit = { sub ->
                scope.launch {
                    repo.bills.insert(Bill(name = sub.name, amountPaise = sub.amountPaise,
                        nextDueEpochDay = sub.due.toEpochDay(), repeatMonthly = sub.repeatMonthly,
                        anchorDay = sub.due.dayOfMonth, reminderDaysBefore = sub.reminderDays, accountId = sub.accountId))
                }
                addBillOpen = false
            }
        )
    }

    editBill?.let { bill ->
        BillFormDialog(
            title = "Edit bill", accounts = visibleAccounts, balances = balances,
            initialName = bill.name, initialAmountPaise = bill.amountPaise, initialDue = bill.nextDue,
            initialRepeat = bill.repeatMonthly, initialReminderDays = bill.reminderDaysBefore,
            initialAccountId = bill.accountId,
            onDismiss = { editBill = null },
            onSubmit = { sub ->
                scope.launch {
                    repo.bills.update(bill.copy(name = sub.name, amountPaise = sub.amountPaise,
                        nextDueEpochDay = sub.due.toEpochDay(), repeatMonthly = sub.repeatMonthly,
                        anchorDay = sub.due.dayOfMonth, reminderDaysBefore = sub.reminderDays, accountId = sub.accountId))
                }
                editBill = null
            }
        )
    }

    payBill?.let { bill ->
        BillPayDialog(
            billName = bill.name, amountPaise = bill.amountPaise,
            accounts = visibleAccounts, balances = balances,
            defaultAccountId = bill.accountId ?: s.salaryAccountId.takeIf { it != 0L },
            onDismiss = { payBill = null },
            onPay = { amount, accountId ->
                scope.launch {
                    repo.txns.insert(Txn(type = TxnType.BILL_PAYMENT.name, amountPaise = amount,
                        accountId = accountId, note = bill.name, dateEpochDay = LocalDate.now().toEpochDay(),
                        billId = bill.id))
                    if (bill.repeatMonthly) {
                        val next = DailyLimit.advanceMonthly(bill.nextDue, bill.anchorDay)
                        repo.bills.update(bill.copy(nextDueEpochDay = next.toEpochDay(), active = true))
                    } else {
                        repo.bills.update(bill.copy(active = false))
                    }
                }
                payBill = null
            }
        )
    }

    genericEdit?.let { t ->
        AmountNoteDialog(
            title = if (t.txnType == TxnType.ADJUSTMENT) "Edit correction" else "Edit bill payment",
            initialAmountPaise = t.amountPaise,
            allowNegative = t.txnType == TxnType.ADJUSTMENT,
            onDismiss = { genericEdit = null },
            onSubmit = { amount, note ->
                scope.launch {
                    repo.txns.update(t.copy(amountPaise = amount, note = note))
                    if (t.txnType == TxnType.ADJUSTMENT && t.date == LocalDate.now()) recalcNow()
                }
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
                scope.launch {
                    repo.txns.delete(t)
                    if ((t.txnType == TxnType.ADJUSTMENT || t.isSalary) && t.date == LocalDate.now()) recalcNow()
                }
                deleteTxn = null
            }
        )
    }

    deleteBill?.let { bill ->
        ConfirmDialog(
            title = "Delete bill?",
            message = "${bill.name} will no longer be reserved. Past payments stay in History.",
            confirmText = "Delete",
            onDismiss = { deleteBill = null },
            onConfirm = {
                scope.launch { repo.bills.delete(bill) }
                deleteBill = null
            }
        )
    }
}

// ---------------- Home ----------------

@Composable
private fun HomeScreen(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    settings: Settings,
    snapshot: LimitSnapshot?,
    spentToday: Long,
    nonSavingsTotal: Long,
    savingsTotal: Long,
    pendingPayday: LocalDate?,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onAddTransfer: () -> Unit,
    onConfirmSalary: () -> Unit
) {
    val limit = snapshot?.limitPaise ?: 0
    val leftToday = DailyLimit.leftTodayPaise(limit, spentToday)
    val baseMoneyLeft = snapshot?.baseMoneyLeftPaise ?: 0

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (pendingPayday != null) {
            Card(
                Modifier.fillMaxWidth().clickable { onConfirmSalary() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("Salary not confirmed", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text("Payday was $pendingPayday. Tap to confirm the salary that arrived.")
                }
            }
        }

        Card(Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = BrandGreen)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Left today", color = Color.White, style = MaterialTheme.typography.labelLarge)
                Text(
                    DailyLimit.formatPaise(leftToday),
                    color = if (leftToday < 0) Color(0xFFFFDAD6) else Color.White,
                    style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold
                )
                Text(
                    "Today's limit ${DailyLimit.formatPaise(limit)} · spent ${DailyLimit.formatPaise(spentToday)}",
                    color = Color.White
                )
                if (baseMoneyLeft < 0) {
                    Text("Overspent by ${DailyLimit.formatPaise(-baseMoneyLeft)} before today's budget.", color = Color(0xFFFFDAD6), fontWeight = FontWeight.Bold)
                } else if (leftToday < 0) {
                    Text("You have gone ${DailyLimit.formatPaise(-leftToday)} over today's limit.", color = Color(0xFFFFDAD6), fontWeight = FontWeight.Bold)
                }
                Text(
                    "Limit spread over the next ${snapshot?.daysRemainingInclusive ?: 0} day(s) until payday. Bill payments don't count as spent today.",
                    color = Color.White, style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(onClick = onAddExpense, Modifier.weight(1f)) {
                Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Expense")
            }
            OutlinedButton(onClick = onAddIncome, Modifier.weight(1f)) { Text("Income") }
            OutlinedButton(onClick = onAddTransfer, Modifier.weight(1f)) { Text("Transfer") }
        }

        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Your money", style = MaterialTheme.typography.titleLarge)
                accounts.forEach { a ->
                    Row(Modifier.fillMaxWidth()) {
                        Text(
                            buildString {
                                append(a.name)
                                append(" · ")
                                append(if (a.accountType == AccountType.CASH) "Cash" else "Bank")
                                if (a.isSavings) append(" · Savings")
                                if (settings.salaryAccountId == a.id) append(" · Salary")
                            },
                            Modifier.weight(1f)
                        )
                        Text(DailyLimit.formatPaise(balances[a.id] ?: 0), fontWeight = FontWeight.SemiBold)
                    }
                }
                HorizontalDivider()
                Row(Modifier.fillMaxWidth()) {
                    Text("Spendable (excl. savings)", Modifier.weight(1f), fontWeight = FontWeight.Bold)
                    Text(DailyLimit.formatPaise(nonSavingsTotal), fontWeight = FontWeight.Bold)
                }
                Row(Modifier.fillMaxWidth()) {
                    Text("Savings", Modifier.weight(1f))
                    Text(DailyLimit.formatPaise(savingsTotal))
                }
                Row(Modifier.fillMaxWidth()) {
                    Text("Total", Modifier.weight(1f))
                    Text(DailyLimit.formatPaise(nonSavingsTotal + savingsTotal))
                }
                Text("Adding an expense takes two taps: amount, then Save with your usual category and account preselected.", style = MaterialTheme.typography.bodySmall)
            }
        }
    }
}

// ---------------- Setup ----------------

@Composable
private fun SetupScreen(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    bills: List<Bill>,
    initialPaydayDay: Int,
    onAddAccount: (AccountSubmit) -> Unit,
    onAddBill: (BillSubmit) -> Unit,
    onFinish: (paydayDay: Int, savingsTargetPaise: Long, salaryAccountId: Long) -> Unit
) {
    var paydayDay by remember { mutableStateOf(initialPaydayDay.toFloat()) }
    var targetText by remember { mutableStateOf("") }
    var salaryId by remember(accounts) {
        mutableStateOf(accounts.firstOrNull { it.accountType == AccountType.BANK }?.id)
    }
    var showAddAccount by remember { mutableStateOf(false) }
    var showAddBill by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Spend Wise", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text("Know how much you can spend today. Add an expense in two taps. Everything stays on your phone — no login, works offline.")
        HorizontalDivider()

        Text("1. Your banks and cash", style = MaterialTheme.typography.titleLarge)
        if (accounts.isEmpty()) {
            Text("Add at least one bank account with its current balance.")
        } else {
            accounts.forEach { a ->
                Row(Modifier.fillMaxWidth()) {
                    Text("${a.displayName}${if (a.isSavings) " · Savings" else ""}", Modifier.weight(1f))
                    Text(DailyLimit.formatPaise(balances[a.id] ?: a.openingPaise))
                }
            }
        }
        Button(onClick = { showAddAccount = true }) {
            Icon(Icons.Filled.Add, contentDescription = null); Spacer(Modifier.width(4.dp)); Text("Add account")
        }

        Text("2. Salary bank", style = MaterialTheme.typography.titleLarge)
        val banks = accounts.filter { it.accountType == AccountType.BANK }
        if (banks.isEmpty()) Text("Add a bank account first — salary will be credited there by default.")
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            banks.forEach { b ->
                FilterChip(
                    selected = salaryId == b.id, onClick = { salaryId = b.id },
                    label = { Text(b.name) }
                )
            }
        }

        Text("3. Payday & savings", style = MaterialTheme.typography.titleLarge)
        Text("Payday is day ${paydayDay.toInt()} of the month (last day if shorter).")
        Slider(value = paydayDay, onValueChange = { paydayDay = it }, valueRange = 1f..31f, steps = 29)
        MoneyField("Savings target per pay period (₹, optional)", targetText, { targetText = it })

        Text("4. Bills (optional, add later anytime)", style = MaterialTheme.typography.titleLarge)
        val activeBills = bills.filter { it.active }
        if (activeBills.isEmpty()) Text("No bills yet.")
        activeBills.forEach { b ->
            Row(Modifier.fillMaxWidth()) {
                Text("${b.name} · due ${b.nextDue}", Modifier.weight(1f))
                Text(DailyLimit.formatPaise(b.amountPaise))
            }
        }
        OutlinedButton(onClick = { showAddBill = true }) { Text("Add a bill") }

        if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(
            onClick = {
                when {
                    accounts.isEmpty() -> error = "Add at least one account first"
                    salaryId == null -> error = "Pick your salary bank"
                    else -> onFinish(paydayDay.toInt(), DailyLimit.parseRupeesToPaise(targetText) ?: 0L, salaryId!!)
                }
            },
            Modifier.fillMaxWidth()
        ) { Text("Start using Spend Wise") }
        Spacer(Modifier.height(16.dp))
    }

    if (showAddAccount) {
        AccountFormDialog(onDismiss = { showAddAccount = false }, onSubmit = { sub ->
            onAddAccount(sub); showAddAccount = false
        })
    }
    if (showAddBill) {
        BillFormDialog(
            title = "Add bill", accounts = accounts.filter { !it.isHidden }, balances = balances,
            onDismiss = { showAddBill = false },
            onSubmit = { sub -> onAddBill(sub); showAddBill = false }
        )
    }
}
