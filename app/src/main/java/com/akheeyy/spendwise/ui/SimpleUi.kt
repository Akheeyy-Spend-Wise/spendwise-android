package com.akheeyy.spendwise.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akheeyy.spendwise.R
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.CategoryDefaults
import com.akheeyy.spendwise.domain.DailyLimit
import java.time.LocalDate
import java.time.YearMonth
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

// ---------------- Category visuals ----------------

fun categoryIconVector(iconKey: String): ImageVector = when (iconKey) {
    "restaurant" -> Icons.Filled.Restaurant
    "cart" -> Icons.Filled.ShoppingCart
    "car" -> Icons.Filled.DirectionsCar
    "flight" -> Icons.Filled.Flight
    "laptop" -> Icons.Filled.LaptopMac
    "chart" -> Icons.Filled.TrendingUp
    "bag" -> Icons.Filled.ShoppingBag
    "receipt" -> Icons.Filled.ReceiptLong
    "heart" -> Icons.Filled.Favorite
    "book" -> Icons.Filled.MenuBook
    "movie" -> Icons.Filled.Movie
    "home" -> Icons.Filled.Home
    "fuel" -> Icons.Filled.LocalGasStation
    "gift" -> Icons.Filled.CardGiftcard
    "people" -> Icons.Filled.People
    "cut" -> Icons.Filled.ContentCut
    "card" -> Icons.Filled.CreditCard
    "star" -> Icons.Filled.Star
    else -> Icons.Filled.MoreHoriz
}

fun categoryColor(cat: Category): Color =
    Color(if (cat.colorHex == 0L) CategoryDefaults.FALLBACK_COLOR else cat.colorHex)

@Composable
fun CategoryBadge(cat: Category, size: Int = 48, solid: Boolean = false) {
    val color = categoryColor(cat)
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(if (solid) color else color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            categoryIconVector(cat.iconKey),
            contentDescription = cat.name,
            tint = if (solid) Color.White else color,
            modifier = Modifier.size((size * 0.52f).dp)
        )
    }
}

// ---------------- Shared dialog scaffolding ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SimpleDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            Modifier.fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 6.dp)
                .padding(bottom = 22.dp)
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content
        )
    }
}

@Composable
private fun BigSaveButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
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
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                    .border(2.dp, if (selected) Brand else Color.Transparent, RoundedCornerShape(18.dp))
                    .clickable { onSelect(a.id) }
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AccountBadge(a, 42)
                Spacer(Modifier.width(12.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(accountKindLabel(a), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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

data class SimpleExpenseSubmit(
    val amountPaise: Long,
    val categoryId: Long,
    val accountId: Long,
    val note: String,
    val date: LocalDate = LocalDate.now(),
    val paymentMethodId: Long? = null,
    val paymentMethodName: String = ""
)

// ---------------- Payment methods visuals ----------------

fun paymentIconVector(iconKey: String): ImageVector = when (iconKey) {
    "cash" -> Icons.Filled.AttachMoney
    "upi" -> Icons.Filled.PhoneAndroid
    "card" -> Icons.Filled.CreditCard
    "bank" -> Icons.Filled.AccountBalance
    "transfer" -> Icons.Filled.SwapHoriz
    "wallet" -> Icons.Filled.AccountBalanceWallet
    else -> Icons.Filled.MoreHoriz
}

@Composable
fun PaymentBadge(method: PaymentMethod, size: Int = 44) {
    val color = Color(if (method.colorHex == 0L) CategoryDefaults.FALLBACK_COLOR else method.colorHex)
    Box(
        Modifier.size(size.dp).clip(CircleShape).background(color.copy(alpha = 0.16f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(paymentIconVector(method.iconKey), contentDescription = method.name, tint = color, modifier = Modifier.size((size * 0.52f).dp))
    }
}

@Composable
fun PaymentMethodChips(methods: List<PaymentMethod>, selectedId: Long?, onSelect: (Long) -> Unit) {
    if (methods.isEmpty()) return
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        methods.forEach { m ->
            val selected = selectedId == m.id
            Row(
                Modifier.height(48.dp).clip(RoundedCornerShape(16.dp))
                    .background(if (selected) Brand else MaterialTheme.colorScheme.primaryContainer)
                    .semantics { this.selected = selected }
                    .clickable { onSelect(m.id) }
                    .padding(horizontal = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    paymentIconVector(m.iconKey), contentDescription = null,
                    tint = if (selected) Color.White else Color(if (m.colorHex == 0L) CategoryDefaults.FALLBACK_COLOR else m.colorHex),
                    modifier = Modifier.size(20.dp)
                )
                Text(m.name, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun LabelChipsRow(label: String, items: List<Pair<Long, String>>, selectedId: Long?, onSelect: (Long) -> Unit) {
    if (items.isEmpty()) return
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items.forEach { (id, name) ->
                val selected = selectedId == id
                Box(
                    Modifier.height(48.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (selected) Brand else MaterialTheme.colorScheme.primaryContainer)
                        .clickable { onSelect(id) }
                        .padding(horizontal = 16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(name, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                }
            }
        }
    }
}

// ---------------- Category create / edit dialog ----------------

@Composable
fun CategoryDialogSimple(
    title: String,
    submitText: String = "Save category",
    initialName: String = "",
    initialColor: Long = CategoryDefaults.FALLBACK_COLOR,
    initialIcon: String = "dots",
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onSubmit: (name: String, colorHex: Long, iconKey: String) -> Unit,
    archiveLabel: String? = null,
    onArchiveToggle: (() -> Unit)? = null,
    deleteLabel: String? = null,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialName) }
    var color by remember { mutableStateOf(initialColor) }
    var iconKey by remember { mutableStateOf(initialIcon) }
    var error by remember { mutableStateOf("") }

    val previewCat = Category(name = name.ifBlank { "New category" }, colorHex = color, iconKey = iconKey)

    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            CategoryBadge(previewCat, 56)
            Spacer(Modifier.width(14.dp))
            Text(name.ifBlank { "New category" }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        TextField2("Category name", name, { name = it })

        Text("Icon", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryDefaults.ICON_KEYS.chunked(5).forEach { rowKeys ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowKeys.forEach { key ->
                        val selected = iconKey == key
                        Box(
                            Modifier.size(48.dp).clip(CircleShape)
                                .background(if (selected) Color(color).copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant)
                                .border(2.dp, if (selected) Brand else Color.Transparent, CircleShape)
                                .clickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(categoryIconVector(key), contentDescription = key, tint = if (selected) Color(color) else Muted, modifier = Modifier.size(24.dp))
                        }
                    }
                }
            }
        }

        Text("Color", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            CategoryDefaults.COLOR_SWATCHES.chunked(8).forEach { rowColors ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowColors.forEach { c ->
                        val selected = color == c
                        Box(
                            Modifier.size(38.dp).clip(CircleShape).background(Color(c))
                                .border(3.dp, if (selected) Brand else Color.Transparent, CircleShape)
                                .clickable { color = c },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) Icon(Icons.Filled.Check, contentDescription = "Selected color", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }
                }
            }
        }

        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton(submitText) {
            val trimmed = name.trim()
            val duplicate = existingNames.any { it.equals(trimmed, ignoreCase = true) && !it.equals(initialName, ignoreCase = true) }
            when {
                trimmed.isBlank() -> error = "Enter a category name"
                duplicate -> error = "A category with this name already exists"
                else -> onSubmit(trimmed, color, iconKey)
            }
        }
        if (archiveLabel != null && onArchiveToggle != null) {
            TextButton(onClick = onArchiveToggle, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(archiveLabel, color = if (archiveLabel.contains("Archive")) ExpenseRed else Brand, fontWeight = FontWeight.SemiBold)
            }
        }
        if (deleteLabel != null && onDelete != null) {
            TextButton(onClick = onDelete, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(deleteLabel, color = ExpenseRed, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

// ---------------- Expense dialog ----------------

@Composable
fun ExpenseDialogSimple(
    title: String = "Add expense",
    accounts: List<Account>,
    balances: Map<Long, Long>,
    categories: List<Category>,
    paymentMethods: List<PaymentMethod> = emptyList(),
    initialAmountPaise: Long = 0,
    initialCategoryId: Long? = null,
    initialAccountId: Long?,
    initialPaymentMethodId: Long? = null,
    initialDate: LocalDate = LocalDate.now(),
    initialNote: String = "",
    onDismiss: () -> Unit,
    onCreateCategory: (name: String, colorHex: Long, iconKey: String) -> Unit,
    onSubmit: (SimpleExpenseSubmit) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var categoryId by remember {
        mutableStateOf(
            initialCategoryId?.takeIf { id -> categories.any { it.id == id } }
                ?: categories.firstOrNull()?.id
        )
    }
    var accountId by remember { mutableStateOf(initialAccountId ?: accounts.firstOrNull()?.id) }
    var paymentMethodId by remember {
        mutableStateOf(
            initialPaymentMethodId?.takeIf { id -> paymentMethods.any { it.id == id } }
                ?: paymentMethods.firstOrNull()?.id
        )
    }
    var date by remember { mutableStateOf(initialDate) }
    var note by remember { mutableStateOf(initialNote) }
    var showNote by remember { mutableStateOf(initialNote.isNotBlank()) }
    var showAllCats by remember { mutableStateOf(false) }
    var showCreate by remember { mutableStateOf(false) }
    var pendingNewName by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf("") }

    LaunchedEffect(categories) {
        val pending = pendingNewName
        if (pending != null) {
            categories.firstOrNull { it.name.equals(pending, ignoreCase = true) }?.let {
                categoryId = it.id
                pendingNewName = null
            }
        }
    }

    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("How much?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        AmountField(amount, { amount = it }, autofocus = true)

        Text("Category", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        val tiles = if (showAllCats) categories else categories.take(8)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            val cells: List<Category?> = tiles + listOf(null) // null = "+ New" tile
            cells.chunked(3).forEach { rowCells ->
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    rowCells.forEach { cat ->
                        if (cat == null) {
                            Column(
                                Modifier.weight(1f).height(92.dp).clip(RoundedCornerShape(20.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant).clickable { showCreate = true }
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "New category", tint = Brand, modifier = Modifier.size(26.dp))
                                Text("New", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = Brand, textAlign = TextAlign.Center)
                            }
                        } else {
                            val selected = categoryId == cat.id
                            Column(
                                Modifier.weight(1f).height(92.dp).clip(RoundedCornerShape(20.dp))
                                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant)
                                    .border(2.dp, if (selected) Brand else Color.Transparent, RoundedCornerShape(20.dp))
                                    .semantics { this.selected = selected }
                                    .clickable { categoryId = cat.id }
                                    .padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Box(contentAlignment = Alignment.TopEnd) {
                                    CategoryBadge(cat, 44, solid = selected)
                                    if (selected) {
                                        Box(
                                            Modifier.size(18.dp).clip(CircleShape).background(Brand),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(Icons.Filled.Check, contentDescription = "Selected", tint = Color.White, modifier = Modifier.size(12.dp))
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    cat.name, fontSize = 13.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface, textAlign = TextAlign.Center, maxLines = 2
                                )
                            }
                        }
                    }
                    repeat(3 - rowCells.size) { Spacer(Modifier.weight(1f)) }
                }
            }
        }
        if (categories.size > 8) {
            TextButton(onClick = { showAllCats = !showAllCats }, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                Text(if (showAllCats) "Show fewer categories" else "More categories", color = Brand, fontWeight = FontWeight.SemiBold)
            }
        }

        Text("Paid from", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        AccountRadioRows(accounts, balances, accountId) { accountId = it }

        if (paymentMethods.isNotEmpty()) {
            Text("Payment method", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            PaymentMethodChips(paymentMethods, paymentMethodId) { paymentMethodId = it }
        }
        DateField("Date", date) { date = it }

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
                categoryId == null -> error = "Choose a category (or tap New)"
                accountId == null -> error = "Choose where you paid from"
                else -> onSubmit(
                    SimpleExpenseSubmit(
                        amountPaise = paise,
                        categoryId = categoryId!!,
                        accountId = accountId!!,
                        note = note.trim(),
                        date = date,
                        paymentMethodId = paymentMethodId,
                        paymentMethodName = paymentMethods.firstOrNull { it.id == paymentMethodId }?.name ?: ""
                    )
                )
            }
        }
    }

    if (showCreate) {
        CategoryDialogSimple(
            title = "New category",
            submitText = "Add category",
            existingNames = categories.map { it.name },
            onDismiss = { showCreate = false },
            onSubmit = { name, color, icon ->
                pendingNewName = name
                showAllCats = true
                onCreateCategory(name, color, icon)
                showCreate = false
            }
        )
    }
}

// ---------------- Add money dialog ----------------

@Composable
fun AddMoneyDialogSimple(
    title: String,
    account: Account?,
    accounts: List<Account> = emptyList(),
    balances: Map<Long, Long> = emptyMap(),
    categories: List<Category> = emptyList(),
    paymentMethods: List<PaymentMethod> = emptyList(),
    initialAmountPaise: Long = 0,
    initialAccountId: Long? = null,
    initialCategoryId: Long? = null,
    initialPaymentMethodId: Long? = null,
    initialDate: LocalDate = LocalDate.now(),
    initialNote: String = "",
    onDismiss: () -> Unit,
    onSubmit: (amountPaise: Long, note: String, categoryId: Long?, accountId: Long, date: LocalDate, paymentMethodId: Long?, paymentMethodName: String) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialAmountPaise > 0) paiseToInput(initialAmountPaise) else "") }
    var note by remember { mutableStateOf(initialNote) }
    var accountId by remember { mutableStateOf(initialAccountId ?: account?.id ?: accounts.firstOrNull()?.id) }
    var categoryId by remember {
        mutableStateOf(initialCategoryId?.takeIf { id -> categories.any { it.id == id } } ?: categories.firstOrNull()?.id)
    }
    var paymentMethodId by remember {
        mutableStateOf(
            initialPaymentMethodId?.takeIf { id -> paymentMethods.any { it.id == id } }
                ?: paymentMethods.firstOrNull()?.id
        )
    }
    var date by remember { mutableStateOf(initialDate) }
    var error by remember { mutableStateOf("") }
    SimpleDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        if (account != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AccountBadge(account, 44)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(account.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                    Text(accountKindLabel(account), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            }
        }
        Text("How much?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        AmountField(amount, { amount = it }, autofocus = true)
        if (accounts.isNotEmpty()) {
            Text("Credit to", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            AccountRadioRows(accounts, balances, accountId) { accountId = it }
        }
        if (categories.isNotEmpty()) {
            LabelChipsRow(
                label = "Category",
                items = categories.map { it.id to it.name },
                selectedId = categoryId
            ) { categoryId = it }
        }
        if (paymentMethods.isNotEmpty()) {
            Text("Payment method", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            PaymentMethodChips(paymentMethods, paymentMethodId) { paymentMethodId = it }
        }
        DateField("Date", date) { date = it }
        OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, singleLine = true,
            shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth())
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        BigSaveButton("Save") {
            val paise = DailyLimit.parseRupeesToPaise(amount)
            when {
                paise == null || paise <= 0 -> error = "Enter the amount"
                accountId == null -> error = "Choose an account"
                else -> onSubmit(
                    paise, note.trim(), categoryId, accountId!!, date, paymentMethodId,
                    paymentMethods.firstOrNull { it.id == paymentMethodId }?.name ?: ""
                )
            }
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
        Text("Transfers are not expenses.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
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
                            .background(if (selected) Brand else MaterialTheme.colorScheme.primaryContainer)
                            .clickable { type = t },
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.Bold, fontSize = 16.sp) }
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
                Text("Now: ${DailyLimit.formatPaise(currentBalancePaise)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
        }
        Text("What is the correct balance?", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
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
                Text(accountKindLabel(account) + if (account.isHidden) " · Hidden" else "", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            IconButton(onClick = onDismiss) { Icon(Icons.Filled.Close, contentDescription = "Close") }
        }
        Text(DailyLimit.formatPaise(balancePaise), fontSize = 34.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        BigSaveButton("Add money") { onAddMoney() }
        OutlinedButton(onClick = onMoveMoney, Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(20.dp)) {
            Text("Move money", fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Brand)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(onClick = onFixBalance, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(18.dp)) {
                Text("Fix balance", color = MaterialTheme.colorScheme.onSurface)
            }
            OutlinedButton(onClick = onRename, Modifier.weight(1f).height(50.dp), shape = RoundedCornerShape(18.dp)) {
                Text("Rename", color = MaterialTheme.colorScheme.onSurface)
            }
        }
        SwitchRow("This is savings", account.isSavings) { onToggleSavings(it) }
        TextButton(onClick = onToggleHidden, Modifier.align(Alignment.CenterHorizontally)) {
            Text(if (account.isHidden) "Unhide account" else "Hide account", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

// ---------------- Shared transaction row ----------------

fun txnTitle(t: Txn, accountsById: Map<Long, Account>, categoriesById: Map<Long, Category>, billsById: Map<Long, Bill>): Pair<String, String> {
    val acc = accountsById[t.accountId]?.name ?: "Account"
    val cat = t.categoryId?.let { categoriesById[it]?.name }
    return when (t.txnType) {
        TxnType.EXPENSE -> (cat ?: "Expense") to listOf(acc, t.paymentMethodName, t.note).filter { it.isNotBlank() }.joinToString(" · ")
        TxnType.INCOME -> (if (t.isSalary) "Salary" else (cat ?: "Income")) to listOf(acc, t.paymentMethodName, t.note).filter { it.isNotBlank() }.joinToString(" · ")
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
        TxnType.TRANSFER -> DailyLimit.formatPaise(t.amountPaise) to MaterialTheme.colorScheme.onSurface
        TxnType.ADJUSTMENT -> DailyLimit.formatPaise(t.amountPaise) to if (t.amountPaise >= 0) Brand else ExpenseRed
    }
    val expenseCat = if (t.txnType == TxnType.EXPENSE) t.categoryId?.let { categoriesById[it] } else null
    Card(
        Modifier.fillMaxWidth().then(if (onClick != null) Modifier.clickable { onClick() } else Modifier),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, CardBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(Modifier.padding(horizontal = 16.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            if (expenseCat != null) {
                CategoryBadge(expenseCat, 40)
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                if (subtitle.isNotEmpty()) Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
            Text(amountText, color = amountColor, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            if (onDelete != null) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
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
                Text("Bank · Savings · Cash", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
            Text("No accounts shown. Add a bank, savings or cash account.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                accounts.forEach { a ->
                    Card(
                        Modifier.fillMaxWidth().clickable { onAccountTap(a) },
                        shape = RoundedCornerShape(22.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, CardBorder),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                            AccountBadge(a, 52)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f)) {
                                Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 17.sp)
                                Text(accountKindLabel(a), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                            }
                            Text(DailyLimit.formatPaise(balances[a.id] ?: 0), fontWeight = FontWeight.Bold, fontSize = 18.sp)
                            Spacer(Modifier.width(10.dp))
                            Box(
                                Modifier.size(42.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer).clickable { onAddMoney(a) },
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
            Text("No expenses today yet. Tap Add Expense to start.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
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
            Text("Spent this month  ${DailyLimit.formatPaise(spentThisMonth)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            Spacer(Modifier.height(6.dp))
        }
        if (groups.isEmpty()) {
            item { Text("No entries yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp) }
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
            Text("Tap an entry to edit it. Transfers between your accounts are not expenses.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            Spacer(Modifier.height(16.dp))
        }
    }
}

// ---------------- Categories management ----------------

@Composable
fun CategoriesManageScreen(
    categories: List<Category>,
    txns: List<Txn>,
    onBack: () -> Unit,
    onAdd: (name: String, colorHex: Long, iconKey: String) -> Unit,
    onUpdate: (cat: Category, name: String, colorHex: Long, iconKey: String) -> Unit,
    onArchive: (Category) -> Unit,
    onRestore: (Category) -> Unit,
    onDeleteCategory: (Category) -> Unit = {}
) {
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var pendingDelete by remember { mutableStateOf<Category?>(null) }
    val thisMonth = YearMonth.now()
    val spentByCat = remember(txns) {
        txns.filter { it.txnType == TxnType.EXPENSE && YearMonth.from(it.date) == thisMonth }
            .groupBy { it.categoryId }.mapValues { (_, list) -> list.sumOf { it.amountPaise } }
    }
    val active = categories.filter { !it.isArchived }
    val archived = categories.filter { it.isArchived }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Text("Categories", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Text("Defaults are included. Tap a category to change its name, color or icon. Archive hides it from Add Expense — history stays safe.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)

        OutlinedButton(onClick = { creating = true }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(20.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Brand)
            Spacer(Modifier.width(6.dp))
            Text("Add category", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }

        @Composable
        fun catRow(cat: Category) {
            Card(
                Modifier.fillMaxWidth().clickable { editing = cat },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, CardBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    CategoryBadge(cat, 46)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(cat.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = if (cat.isArchived) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                        val spent = spentByCat[cat.id] ?: 0L
                        Text(
                            if (cat.isArchived) "Hidden from picker" else if (spent > 0) "${DailyLimit.formatPaise(spent)} this month" else "No spends this month",
                            color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
                        )
                    }
                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${cat.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }

        active.forEach { catRow(it) }

        if (archived.isNotEmpty()) {
            Text("Hidden categories", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            archived.forEach { catRow(it) }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (creating) {
        CategoryDialogSimple(
            title = "New category",
            submitText = "Add category",
            existingNames = categories.map { it.name },
            onDismiss = { creating = false },
            onSubmit = { name, color, icon -> onAdd(name, color, icon); creating = false }
        )
    }
    editing?.let { cat ->
        CategoryDialogSimple(
            title = "Edit category",
            initialName = cat.name,
            initialColor = if (cat.colorHex == 0L) CategoryDefaults.FALLBACK_COLOR else cat.colorHex,
            initialIcon = cat.iconKey,
            existingNames = categories.map { it.name },
            onDismiss = { editing = null },
            onSubmit = { name, color, icon -> onUpdate(cat, name, color, icon); editing = null },
            archiveLabel = if (cat.isArchived) "Restore category" else "Archive category",
            onArchiveToggle = {
                if (cat.isArchived) onRestore(cat) else onArchive(cat)
                editing = null
            },
            deleteLabel = if (CategoryDefaults.LIST.any { it.name == cat.name }) null else "Delete category",
            onDelete = { pendingDelete = cat }
        )
    }
    pendingDelete?.let { cat ->
        ConfirmDialog(
            title = "Delete '${cat.name}'?",
            message = "This category will be removed. Its past expenses will show as Uncategorised. This cannot be undone.",
            confirmText = "Delete",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                onDeleteCategory(cat)
                pendingDelete = null
                editing = null
            }
        )
    }
}

// ---------------- More ----------------

@Composable
fun MoreScreenSimple(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    expenseCategories: List<Category>,
    txns: List<Txn>,
    currentVersion: String,
    checkingUpdate: Boolean,
    updateStatus: String?,
    onCheckUpdates: () -> Unit,
    onAddAccount: () -> Unit,
    onAccountTap: (Account) -> Unit,
    onAddCategory: (name: String, colorHex: Long, iconKey: String) -> Unit,
    onUpdateCategory: (cat: Category, name: String, colorHex: Long, iconKey: String) -> Unit,
    onArchiveCategory: (Category) -> Unit,
    onRestoreCategory: (Category) -> Unit
) {
    var showCategories by remember { mutableStateOf(false) }
    if (showCategories) {
        CategoriesManageScreen(
            categories = expenseCategories, txns = txns,
            onBack = { showCategories = false },
            onAdd = onAddCategory, onUpdate = onUpdateCategory,
            onArchive = onArchiveCategory, onRestore = onRestoreCategory
        )
        return
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("More", fontSize = 26.sp, fontWeight = FontWeight.Bold)

        Text("Categories", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Card(
            Modifier.fillMaxWidth().clickable { showCategories = true },
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, CardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                CategoryBadge(Category(name = "Categories", colorHex = BrandDarkHex, iconKey = "dots"), 48)
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Expense categories", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(
                        "${expenseCategories.count { !it.isArchived }} active · add, edit, hide",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
                    )
                }
                Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        Text("Updates", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Card(
            Modifier.fillMaxWidth().clickable { onCheckUpdates() },
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, CardBorder),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Check for updates", tint = Brand, modifier = Modifier.size(24.dp))
                }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Check for updates", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(
                        updateStatus ?: "Latest version from GitHub · v$currentVersion",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
                    )
                }
                if (checkingUpdate) {
                    CircularProgressIndicator(Modifier.size(22.dp), color = Brand, strokeWidth = 2.dp)
                } else {
                    Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        Text("My accounts", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        if (accounts.isEmpty()) Text("No accounts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            accounts.forEach { a ->
                Card(
                    Modifier.fillMaxWidth().clickable { onAccountTap(a) },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, CardBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                ) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        AccountBadge(a, 48)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(a.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text(accountKindLabel(a) + if (a.isHidden) " · Hidden" else "", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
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
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                LogoImage(44)
                Spacer(Modifier.width(14.dp))
                Column {
                    Text("Spend Wise", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text("Your money stays on this phone.\nWorks offline — no login, no ads.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

private const val BrandDarkHex: Long = 0xFF065F36
