package com.akheeyy.spendwise

import android.app.DownloadManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.DailyLimit
import com.akheeyy.spendwise.ui.*
import com.akheeyy.spendwise.update.UpdateManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.YearMonth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            val db = remember { AppDatabase.get(this@MainActivity) }
            val themeSettings by db.settingsDao().observe().collectAsState(initial = null)
            val systemDark = isSystemInDarkTheme()
            // Synchronous mirror so the very first frame already uses the saved theme (no flip).
            val initialThemeMode = getSharedPreferences("theme_prefs", android.content.Context.MODE_PRIVATE)
                .getString("theme_mode", "SYSTEM") ?: "SYSTEM"
            val dark = when (themeSettings?.themeMode ?: initialThemeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> systemDark
            }
            val scheme = if (dark) darkColorScheme(
                primary = BrandBright,
                onPrimary = Color(0xFF00391F),
                primaryContainer = Color(0xFF1B4332),
                onPrimaryContainer = Color(0xFFCDEED8),
                secondaryContainer = Color(0xFF1E2B23),
                onSecondaryContainer = Color(0xFFD8E8DC),
                background = Color(0xFF0B1510),
                surface = Color(0xFF16241B),
                onSurface = Color(0xFFE6F1E9),
                surfaceVariant = Color(0xFF223528),
                onSurfaceVariant = Color(0xFFA9BCAE),
                outlineVariant = Color(0xFF33473A),
                error = Color(0xFFFF8A80),
                errorContainer = Color(0xFF4A1F1B),
                onErrorContainer = Color(0xFFFFDAD6)
            ) else lightColorScheme(
                primary = Brand,
                onPrimary = Color.White,
                primaryContainer = Color(0xFFDFF3E6),
                onPrimaryContainer = BrandDark,
                secondaryContainer = Color(0xFFEAF4EE),
                onSecondaryContainer = Ink,
                background = ScreenBg,
                surface = Color.White,
                onSurface = Ink,
                surfaceVariant = Color(0xFFE8EFEA),
                onSurfaceVariant = Color(0xFF5F6F66),
                outlineVariant = Color(0xFFC9D6CC),
                error = ExpenseRed,
                errorContainer = Color(0xFFFDECEA),
                onErrorContainer = Color(0xFF7A1F16)
            )
            // System bars follow the active theme (icon contrast + bar colors).
            val view = androidx.compose.ui.platform.LocalView.current
            SideEffect {
                val window = this@MainActivity.window
                window.statusBarColor = scheme.background.toArgb()
                window.navigationBarColor = scheme.surface.toArgb()
                androidx.core.view.WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !dark
                    isAppearanceLightNavigationBars = !dark
                }
            }
            MaterialTheme(colorScheme = scheme) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) { SpendWiseApp(db) }
            }
        }
    }
}

private enum class Tab(val label: String) {
    HOME("Home"), TRANSACTIONS("Transactions"), BUDGET("Budget"), REPORTS("Reports"), SETTINGS("Settings")
}

// ---------------- App shell ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpendWiseApp(db: AppDatabase) {
    val context = LocalContext.current
    val repo = remember(db) { Repository(db) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) { repo.ensureSeeded() }

    val accounts by repo.accounts.observeAll().collectAsState(initial = emptyList())
    val txns by repo.txns.observeAll().collectAsState(initial = emptyList())
    val bills by repo.bills.observeAll().collectAsState(initial = emptyList())
    val categories by repo.categories.observeAll().collectAsState(initial = emptyList())
    val budgets by repo.budgets.observeAll().collectAsState(initial = emptyList())
    val paymentMethods by repo.paymentMethods.observeAll().collectAsState(initial = emptyList())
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
    val activeIncomeCategories = categories.filter { it.kind == CategoryKind.INCOME.name && !it.isArchived }
        .sortedWith(compareBy({ it.sortOrder }, { it.name.lowercase() }))
    val activePaymentMethods = paymentMethods.filter { !it.isArchived }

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
    var showQuickAdd by remember { mutableStateOf(false) }
    var incomeOpen by remember { mutableStateOf(false) }
    var pendingRestore by remember { mutableStateOf<ParsedBackup?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }

    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            scope.launch {
                try {
                    val text = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: throw IllegalArgumentException("Couldn't read that file.")
                    }
                    pendingRestore = BackupManager.parseBackup(text)
                } catch (e: Exception) {
                    restoreError = e.message ?: "Invalid backup file."
                }
            }
        }
    }

    // ---------- GitHub in-app updates ----------
    val updatePrefs = remember { context.getSharedPreferences("updates", android.content.Context.MODE_PRIVATE) }
    val themePrefs = remember { context.getSharedPreferences("theme_prefs", android.content.Context.MODE_PRIVATE) }
    LaunchedEffect(settings?.themeMode) {
        settings?.themeMode?.let { mode ->
            if (themePrefs.getString("theme_mode", "") != mode) {
                themePrefs.edit().putString("theme_mode", mode).apply()
            }
        }
    }
    var updateAvailable by remember { mutableStateOf<UpdateManager.RemoteRelease?>(null) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateStatus by remember { mutableStateOf<String?>(null) }
    var downloadId by remember { mutableStateOf<Long?>(null) }
    var downloadFile by remember { mutableStateOf<java.io.File?>(null) }
    var downloadLabel by remember { mutableStateOf("") }
    var downloadProgress by remember { mutableStateOf<Float?>(null) }
    var downloadSizeText by remember { mutableStateOf("") }
    var downloadCancelled by remember { mutableStateOf(false) }
    var installReady by remember { mutableStateOf(false) }
    var updateError by remember { mutableStateOf<String?>(null) }
    val currentVersion = remember { UpdateManager.displayVersion(UpdateManager.currentVersionName(context)) }

    fun launchCheckUpdates(manual: Boolean) {
        if (checkingUpdate) return
        if (UpdateManager.isDebugVariant(context)) {
            if (manual) updateStatus = "Debug build — download updates from the GitHub releases page"
            return
        }
        scope.launch {
            checkingUpdate = true
            if (manual) updateStatus = "Checking GitHub…"
            try {
                val result = UpdateManager.fetchLatestResult()
                updatePrefs.edit().putLong("last_check_ms", System.currentTimeMillis()).apply()
                val curRaw = UpdateManager.currentVersionName(context)
                val cur = UpdateManager.displayVersion(curRaw)
                when (result) {
                    is UpdateManager.FetchResult.Found -> {
                        val remote = result.remote
                        val dismissed = updatePrefs.getString("dismissed_version", "")
                        if (UpdateManager.isNewer(remote.versionName, curRaw) && (manual || remote.versionName != dismissed)) {
                            updateAvailable = remote
                        } else if (manual) {
                            updateStatus = "You're up to date (v$cur)"
                        }
                    }
                    is UpdateManager.FetchResult.Error -> {
                        if (manual) updateStatus = "Couldn't check for updates: ${result.message}"
                    }
                }
            } catch (e: Exception) {
                if (manual) updateStatus = "Couldn't check for updates — check your internet connection"
            } finally {
                checkingUpdate = false
            }
        }
    }

    fun launchDownload(remote: UpdateManager.RemoteRelease) {
        val pair = UpdateManager.enqueueDownload(context, remote)
        if (pair == null) { updateError = "Couldn't start the download."; return }
        downloadCancelled = false
        downloadId = pair.first
        downloadFile = pair.second
        downloadLabel = remote.versionName.removePrefix("v")
        downloadProgress = null
        scope.launch {
            while (true) {
                if (downloadCancelled) break
                val q = UpdateManager.queryDownload(context, pair.first) ?: break
                val (status, bytes) = q
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> {
                        val err = UpdateManager.verifyDownloadedApk(context, pair.second)
                        downloadId = null; downloadProgress = null; downloadSizeText = ""
                        if (err == null) installReady = true else updateError = err
                        break
                    }
                    DownloadManager.STATUS_FAILED -> {
                        downloadId = null; downloadProgress = null; downloadSizeText = ""
                        if (!downloadCancelled) updateError = "Download failed. Try again from More → Check for updates."
                        break
                    }
                    else -> {
                        downloadProgress = if (bytes.second > 0)
                            (bytes.first.toFloat() / bytes.second.toFloat()).coerceIn(0f, 1f) else null
                        downloadSizeText = if (bytes.second > 0)
                            String.format(java.util.Locale.US, "%.1f MB of %.1f MB downloaded",
                                bytes.first / 1_000_000.0, bytes.second / 1_000_000.0)
                        else
                            String.format(java.util.Locale.US, "%.1f MB downloaded", bytes.first / 1_000_000.0)
                    }
                }
                delay(700)
            }
        }
    }

    LaunchedEffect(settings?.setupDone) {
        if (settings?.setupDone == true) {
            val last = updatePrefs.getLong("last_check_ms", 0)
            if (System.currentTimeMillis() - last > 24L * 3600 * 1000) launchCheckUpdates(false)
        }
    }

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

    fun toast(msg: String) { Toast.makeText(context, msg, Toast.LENGTH_SHORT).show() }

    fun updateSettings(transform: (Settings) -> Settings) {
        scope.launch {
            val cur = repo.settingsDao.get() ?: return@launch
            repo.settingsDao.upsert(transform(cur))
        }
    }

    fun insertIncome(
        amount: Long, note: String, categoryId: Long?, accountId: Long,
        date: LocalDate, paymentMethodId: Long?, paymentMethodName: String
    ) {
        scope.launch {
            repo.txns.insert(
                Txn(type = TxnType.INCOME.name, amountPaise = amount, accountId = accountId,
                    categoryId = categoryId, note = note, dateEpochDay = date.toEpochDay(),
                    paymentMethodId = paymentMethodId, paymentMethodName = paymentMethodName)
            )
            if (paymentMethodId != null) {
                val cur = repo.settingsDao.get()
                if (cur != null) repo.settingsDao.upsert(cur.copy(lastExpensePaymentMethodId = paymentMethodId))
            }
        }
    }

    fun shareFile(file: File, mime: String, title: String) {
        try {
            val uri = FileProvider.getUriForFile(context, "com.akheeyy.spendwise.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, title))
        } catch (e: Exception) {
            toast("Couldn't share the file")
        }
    }

    fun exportTextFile(name: String, content: String, mime: String, title: String) {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                File(dir, name).apply { writeText(content) }
            }
            shareFile(file, mime, title)
        }
    }

    fun exportBackupNow() {
        scope.launch {
            val json = withContext(Dispatchers.IO) {
                BackupManager.buildBackupJson(
                    repo.accounts.getAll(), repo.categories.getAll(), repo.txns.getAll(),
                    repo.budgets.getAll(), repo.paymentMethods.getAll(), repo.settingsDao.get()
                )
            }
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                File(dir, "spendwise-backup-$today.json").apply { writeText(json) }
            }
            shareFile(file, "application/json", "Spend Wise backup")
        }
    }

    fun exportPdfNow() {
        scope.launch {
            val file = withContext(Dispatchers.IO) {
                val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                val f = File(dir, "spendwise-statement-$today.pdf")
                val all = repo.txns.getAll()
                val incomeTotal = all.filter { it.txnType == TxnType.INCOME }.sumOf { it.amountPaise }
                val expenseTotal = all.filter { it.txnType == TxnType.EXPENSE || it.txnType == TxnType.BILL_PAYMENT }.sumOf { it.amountPaise }
                fun rs(paise: Long) = DailyLimit.formatPaise(paise).replace("₹", "Rs.")
                val lines = mutableListOf(
                    "Total income: ${rs(incomeTotal)}",
                    "Total expenses: ${rs(expenseTotal)}",
                    "Net: ${rs(incomeTotal - expenseTotal)}",
                    ""
                )
                all.sortedByDescending { it.date }.take(500).forEach { t ->
                    val (title, _) = txnTitle(t, accountsById, categoriesById, billsById)
                    val sign = when (t.txnType) {
                        TxnType.INCOME -> "+"
                        TxnType.EXPENSE, TxnType.BILL_PAYMENT -> "-"
                        else -> ""
                    }
                    lines.add("${t.date}  $title  $sign${rs(t.amountPaise)}")
                }
                BackupManager.writePdf(f, "Spend Wise statement · $today", lines)
                f
            }
            shareFile(file, "application/pdf", "Spend Wise statement")
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                Tab.values().forEach { t ->
                    val icon = when (t) {
                        Tab.HOME -> Icons.Filled.Home
                        Tab.TRANSACTIONS -> Icons.Filled.List
                        Tab.BUDGET -> Icons.Filled.AccountBalanceWallet
                        Tab.REPORTS -> Icons.Filled.BarChart
                        Tab.SETTINGS -> Icons.Filled.Settings
                    }
                    NavigationBarItem(
                        modifier = Modifier.weight(1f),
                        selected = tab == t,
                        onClick = { tab = t },
                        icon = { Icon(icon, contentDescription = t.label) },
                        label = { Text(t.label, maxLines = 1) },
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
          AnimatedContent(
            targetState = tab,
            transitionSpec = {
                fadeIn(animationSpec = androidx.compose.animation.core.tween(200)) togetherWith
                    fadeOut(animationSpec = androidx.compose.animation.core.tween(200))
            },
            label = "tab"
          ) { targetTab ->
            when (targetTab) {
                Tab.HOME -> DashboardScreen(
                    accounts = visibleAccounts, balances = balances, txns = txns,
                    categoriesById = categoriesById, accountsById = accountsById, billsById = billsById,
                    budgets = budgets, dateFormatKey = s.dateFormat,
                    onAddExpense = { expenseEdit = null; expenseOpen = true },
                    onAddIncome = { incomeOpen = true },
                    onAddAccount = { addAccountOpen = true },
                    onAccountTap = { detailAccountId = it.id },
                    onAddMoney = { addMoneyAccount = it },
                    onSeeAllTransactions = { tab = Tab.TRANSACTIONS },
                    onTxnTap = { openEdit(it) },
                    onOpenBudget = { tab = Tab.BUDGET }
                )
                Tab.TRANSACTIONS -> TransactionsScreen(
                    txns = txns,
                    accountsById = accountsById, categoriesById = categoriesById, billsById = billsById,
                    dateFormatKey = s.dateFormat, firstDayOfWeek = s.firstDayOfWeek,
                    onEdit = { openEdit(it) },
                    onDelete = { deleteTxn = it },
                    onQuickAdd = { showQuickAdd = true }
                )
                Tab.BUDGET -> BudgetScreen(
                    budgets = budgets, txns = txns, categories = expenseCategories,
                    onSetTotalBudget = { amount ->
                        scope.launch {
                            val existing = budgets.firstOrNull { it.categoryId == 0L }
                            if (amount <= 0) {
                                if (existing != null) repo.budgets.delete(existing)
                            } else if (existing != null) {
                                repo.budgets.update(existing.copy(amountPaise = amount))
                            } else {
                                repo.budgets.upsert(Budget(categoryId = 0L, amountPaise = amount))
                            }
                        }
                    },
                    onSetCategoryBudget = { cat, amount ->
                        scope.launch {
                            val existing = budgets.firstOrNull { it.categoryId == cat.id }
                            if (amount <= 0) {
                                if (existing != null) repo.budgets.delete(existing)
                            } else if (existing != null) {
                                repo.budgets.update(existing.copy(amountPaise = amount))
                            } else {
                                repo.budgets.upsert(Budget(categoryId = cat.id, amountPaise = amount))
                            }
                        }
                    },
                    onRemoveBudget = { b -> scope.launch { repo.budgets.delete(b) } }
                )
                Tab.REPORTS -> ReportsScreen(
                    txns = txns, categoriesById = categoriesById,
                    savingsAccountsTotal = visibleAccounts.filter { it.isSavings }.sumOf { balances[it.id] ?: 0 },
                    dateFormatKey = s.dateFormat, firstDayOfWeek = s.firstDayOfWeek
                )
                Tab.SETTINGS -> SettingsScreen(
                    settings = s,
                    accounts = accounts, balances = balances,
                    expenseCategories = expenseCategoriesAll, txns = txns,
                    paymentMethods = paymentMethods,
                    currentVersion = currentVersion,
                    checkingUpdate = checkingUpdate,
                    updateStatus = updateStatus,
                    onCheckUpdates = { launchCheckUpdates(true) },
                    onThemeMode = { mode -> updateSettings { it.copy(themeMode = mode) } },
                    onDateFormat = { fmt -> updateSettings { it.copy(dateFormat = fmt) } },
                    onFirstDayOfWeek = { dow -> updateSettings { it.copy(firstDayOfWeek = dow) } },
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
                    },
                    onDeleteCategory = { cat ->
                        scope.launch {
                            repo.txns.clearCategory(cat.id)
                            repo.categories.delete(cat)
                        }
                    },
                    onAddPayment = { name, icon, color ->
                        scope.launch {
                            repo.paymentMethods.insert(PaymentMethod(name = name, iconKey = icon,
                                colorHex = color, sortOrder = 1000 + paymentMethods.size))
                        }
                    },
                    onUpdatePayment = { method, name, icon, color ->
                        scope.launch { repo.paymentMethods.update(method.copy(name = name, iconKey = icon, colorHex = color)) }
                    },
                    onArchivePayment = { method ->
                        scope.launch { repo.paymentMethods.update(method.copy(isArchived = true)) }
                    },
                    onRestorePayment = { method ->
                        scope.launch { repo.paymentMethods.update(method.copy(isArchived = false)) }
                    },
                    onDeletePayment = { method ->
                        scope.launch {
                            repo.txns.clearPaymentMethod(method.id)
                            repo.paymentMethods.delete(method)
                        }
                    },
                    onExportBackup = { exportBackupNow() },
                    onRestoreClick = {
                        restoreLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onExportCsv = {
                        exportTextFile(
                            "spendwise-transactions-$today.csv",
                            BackupManager.buildCsv(txns, accountsById, categoriesById, billsById),
                            "text/csv", "Export CSV"
                        )
                    },
                    onExportExcel = {
                        exportTextFile(
                            "spendwise-transactions-$today.xls",
                            BackupManager.buildExcelXls(txns, accountsById, categoriesById, billsById),
                            "application/vnd.ms-excel", "Export Excel"
                        )
                    },
                    onExportPdf = { exportPdfNow() },
                    onClearAllData = {
                        scope.launch {
                            repo.clearAllData()
                            tab = Tab.HOME
                            toast("All data cleared")
                        }
                    }
                )
            }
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
            paymentMethods = activePaymentMethods,
            initialAmountPaise = editing?.amountPaise ?: 0,
            initialCategoryId = editing?.categoryId ?: s.lastExpenseCategoryId.takeIf { it in visibleCatIds },
            initialAccountId = editing?.accountId ?: s.lastExpenseAccountId.takeIf { it in validIds } ?: visibleAccounts.firstOrNull()?.id,
            initialPaymentMethodId = editing?.paymentMethodId ?: s.lastExpensePaymentMethodId.takeIf { id -> activePaymentMethods.any { it.id == id } },
            initialDate = editing?.date ?: today,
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
                            accountId = sub.accountId, note = sub.note, dateEpochDay = sub.date.toEpochDay(),
                            paymentMethodId = sub.paymentMethodId, paymentMethodName = sub.paymentMethodName))
                    } else {
                        repo.txns.insert(Txn(type = TxnType.EXPENSE.name, amountPaise = sub.amountPaise,
                            accountId = sub.accountId, categoryId = sub.categoryId, note = sub.note,
                            dateEpochDay = sub.date.toEpochDay(),
                            paymentMethodId = sub.paymentMethodId, paymentMethodName = sub.paymentMethodName))
                    }
                    val cur = repo.settingsDao.get()
                    if (cur != null) repo.settingsDao.upsert(cur.copy(
                        lastExpenseAccountId = sub.accountId,
                        lastExpenseCategoryId = sub.categoryId,
                        lastExpensePaymentMethodId = sub.paymentMethodId ?: 0L
                    ))
                }
                expenseOpen = false; expenseEdit = null
            }
        )
    }

    addMoneyAccount?.let { acc ->
        AddMoneyDialogSimple(
            title = "Add money", account = acc,
            categories = activeIncomeCategories,
            paymentMethods = activePaymentMethods,
            initialPaymentMethodId = s.lastExpensePaymentMethodId.takeIf { id -> activePaymentMethods.any { it.id == id } },
            onDismiss = { addMoneyAccount = null },
            onSubmit = { amount, note, catId, _, date, payId, payName ->
                insertIncome(amount, note, catId, acc.id, date, payId, payName)
                addMoneyAccount = null
            }
        )
    }

    if (incomeOpen) {
        val validIds = visibleAccounts.map { it.id }.toSet()
        AddMoneyDialogSimple(
            title = "Add income", account = null,
            accounts = visibleAccounts, balances = balances,
            categories = activeIncomeCategories,
            paymentMethods = activePaymentMethods,
            initialAccountId = s.salaryAccountId.takeIf { it in validIds } ?: visibleAccounts.firstOrNull()?.id,
            initialPaymentMethodId = s.lastExpensePaymentMethodId.takeIf { id -> activePaymentMethods.any { it.id == id } },
            onDismiss = { incomeOpen = false },
            onSubmit = { amount, note, catId, accountId, date, payId, payName ->
                insertIncome(amount, note, catId, accountId, date, payId, payName)
                incomeOpen = false
            }
        )
    }

    incomeEdit?.let { t ->
        AddMoneyDialogSimple(
            title = "Edit income", account = accountsById[t.accountId],
            categories = activeIncomeCategories,
            paymentMethods = activePaymentMethods,
            initialAmountPaise = t.amountPaise, initialNote = t.note,
            initialCategoryId = t.categoryId,
            initialPaymentMethodId = t.paymentMethodId,
            initialDate = t.date,
            onDismiss = { incomeEdit = null },
            onSubmit = { amount, note, catId, _, date, payId, payName ->
                scope.launch {
                    repo.txns.update(t.copy(amountPaise = amount, note = note, categoryId = catId,
                        dateEpochDay = date.toEpochDay(), paymentMethodId = payId, paymentMethodName = payName))
                }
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

    // ---------- Quick add (Transactions header "Add" button) ----------

    if (showQuickAdd) {
        ModalBottomSheet(
            onDismissRequest = { showQuickAdd = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .padding(horizontal = 22.dp, vertical = 6.dp)
                    .padding(bottom = 22.dp)
                    .navigationBarsPadding(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Text("Add", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("What do you want to add?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                Button(
                    onClick = { showQuickAdd = false; expenseEdit = null; expenseOpen = true },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(20.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add expense", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                OutlinedButton(
                    onClick = { showQuickAdd = false; incomeOpen = true },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Add income", color = Brand, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                OutlinedButton(
                    onClick = { showQuickAdd = false; transferEdit = null; transferFrom = null; transferOpen = true },
                    modifier = Modifier.fillMaxWidth().height(58.dp),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Icon(Icons.Filled.SwapHoriz, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Move money", color = Brand, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                }
                TextButton(onClick = { showQuickAdd = false }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text("Cancel")
                }
            }
        }
    }

    // ---------- Backup restore confirmation ----------

    pendingRestore?.let { parsed ->
        AlertDialog(
            onDismissRequest = { pendingRestore = null },
            title = { Text("Restore this backup?") },
            text = {
                Text(
                    "This backup contains ${parsed.accounts.size} account(s), ${parsed.txns.size} transaction(s), " +
                        "${parsed.categories.size} categories and ${parsed.budgets.size} budget(s).\n\n" +
                        "Restoring replaces ALL current data on this phone. This cannot be undone — export a backup first if unsure."
                )
            },
            confirmButton = {
                Button(onClick = {
                    scope.launch {
                        repo.restoreAll(parsed)
                        pendingRestore = null
                        tab = Tab.HOME
                        toast("Backup restored")
                    }
                }, colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)) { Text("Restore") }
            },
            dismissButton = { TextButton(onClick = { pendingRestore = null }) { Text("Cancel") } }
        )
    }

    restoreError?.let { msg ->
        AlertDialog(
            onDismissRequest = { restoreError = null },
            title = { Text("Couldn't restore") },
            text = { Text(msg) },
            confirmButton = { Button(onClick = { restoreError = null }) { Text("OK") } }
        )
    }

    // ---------- Update dialogs ----------

    updateAvailable?.let { remote ->
        fun dismissUpdate(save: Boolean) {
            if (save) updatePrefs.edit().putString("dismissed_version", remote.versionName).apply()
            updateAvailable = null
        }
        AlertDialog(
            onDismissRequest = { dismissUpdate(save = true) },
            title = { Text("New version available") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Spend Wise ${remote.versionName.removePrefix("v")}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    if (remote.notes.isNotBlank()) {
                        Text(remote.notes.take(800), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    }
                    Text("Downloaded from GitHub and verified before installing.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
            },
            confirmButton = {
                Button(onClick = { updateAvailable = null; launchDownload(remote) }) { Text("Update now") }
            },
            dismissButton = { TextButton(onClick = { dismissUpdate(save = true) }) { Text("Later") } }
        )
    }

    if (downloadId != null) {
        AlertDialog(
            onDismissRequest = { },
            title = { Text("Downloading Spend Wise v$downloadLabel") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val p = downloadProgress
                    if (p != null) LinearProgressIndicator(progress = { p }, Modifier.fillMaxWidth(), color = Brand)
                    else LinearProgressIndicator(Modifier.fillMaxWidth(), color = Brand)
                    if (downloadSizeText.isNotBlank()) {
                        Text(downloadSizeText, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                    }
                    Text("Please keep the app open while the update downloads. GitHub servers can be slow sometimes — the file is only about 2 MB.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            },
            confirmButton = { },
            dismissButton = {
                TextButton(onClick = {
                    downloadCancelled = true
                    downloadId?.let { UpdateManager.cancelDownload(context, it) }
                    downloadId = null
                    downloadProgress = null
                    downloadSizeText = ""
                }) { Text("Cancel") }
            }
        )
    }

    if (installReady) {
        downloadFile?.let { file ->
            AlertDialog(
                onDismissRequest = { installReady = false },
                title = { Text("Ready to install") },
                text = { Text("Spend Wise v$downloadLabel was downloaded and verified. Your accounts and history will be kept.") },
                confirmButton = {
                    Button(onClick = {
                        if (!UpdateManager.canRequestInstalls(context)) {
                            context.startActivity(UpdateManager.installPermissionIntent(context))
                            updateStatus = "Allow installs for Spend Wise, then tap Install again"
                        } else {
                            try {
                                context.startActivity(UpdateManager.installIntent(context, file))
                                installReady = false
                            } catch (e: Exception) {
                                updateError = "Couldn't open the installer. Try again, or download from the GitHub releases page."
                            }
                        }
                    }) { Text("Install") }
                },
                dismissButton = { TextButton(onClick = { installReady = false }) { Text("Later") } }
            )
        }
    }

    updateError?.let { msg ->
        AlertDialog(
            onDismissRequest = { updateError = null },
            title = { Text("Update problem") },
            text = { Text(msg) },
            confirmButton = { Button(onClick = { updateError = null }) { Text("OK") } }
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
            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp, lineHeight = 22.sp
        )

        Card(
            Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(26.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text("Your money places", fontSize = 19.sp, fontWeight = FontWeight.Bold)
                Text("Add the money you have now. You can change everything later.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)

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
                                Icon(Icons.Filled.Delete, contentDescription = "Remove", tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                TextButton(onClick = { rows.add(SetupRowState("", AccountType.BANK, false)) }) {
                    Icon(Icons.Filled.Add, contentDescription = null, tint = Brand, modifier = Modifier.size(18.dp))
                    Text(" Add another account", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
                }
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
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

        Text("No login. Your money stays on this phone.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.height(10.dp))
    }
}
