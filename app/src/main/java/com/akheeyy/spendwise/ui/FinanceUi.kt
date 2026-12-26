package com.akheeyy.spendwise.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.akheeyy.spendwise.data.*
import com.akheeyy.spendwise.domain.CategoryDefaults
import com.akheeyy.spendwise.domain.DailyLimit
import com.akheeyy.spendwise.domain.DateRange
import com.akheeyy.spendwise.domain.PaymentDefaults
import com.akheeyy.spendwise.domain.ReportBucket
import com.akheeyy.spendwise.domain.ReportPeriod
import com.akheeyy.spendwise.domain.Reports
import java.time.LocalDate
import java.time.YearMonth

// ---------------- Shared bits ----------------

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun FinanceDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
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
private fun FinanceSaveButton(text: String, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
        shape = RoundedCornerShape(20.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Brand)
    ) { Text(text, fontSize = 18.sp, fontWeight = FontWeight.Bold) }
}

@Composable
private fun WhiteCard(content: @Composable ColumnScope.() -> Unit) {
    Card(
        Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, fontSize = 19.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun ChipRow(items: List<Pair<String, String>>, selected: String, onSelect: (String) -> Unit) {
    Row(
        Modifier.horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items.forEach { (key, label) ->
            val sel = selected == key
            Box(
                Modifier.height(46.dp).clip(RoundedCornerShape(15.dp))
                    .background(if (sel) Brand else MaterialTheme.colorScheme.surface)
                    .border(1.dp, if (sel) Brand else MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(15.dp))
                    .semantics { this.selected = sel }
                    .clickable { onSelect(key) }
                    .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    label, maxLines = 1,
                    color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface,
                    fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
fun AmountDialogSimple(
    title: String,
    initialPaise: Long = 0,
    onDismiss: () -> Unit,
    onSubmit: (Long) -> Unit
) {
    var amount by remember { mutableStateOf(if (initialPaise > 0) paiseToInput(initialPaise) else "") }
    var error by remember { mutableStateOf("") }
    FinanceDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Monthly amount", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        AmountField(amount, { amount = it }, autofocus = true)
        if (error.isNotEmpty()) Text(error, color = ExpenseRed)
        FinanceSaveButton("Save") {
            val paise = DailyLimit.parseRupeesToPaise(amount)
            if (paise == null || paise < 0) error = "Enter a valid amount" else onSubmit(paise)
        }
        Text("Enter 0 to remove this budget.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
    }
}

@Composable
private fun BudgetProgress(spent: Long, budget: Long) {
    val frac = if (budget > 0) (spent.toFloat() / budget.toFloat()).coerceIn(0f, 1f) else 0f
    val animatedFrac by animateFloatAsState(targetValue = frac, animationSpec = tween(500), label = "budgetProgress")
    LinearProgressIndicator(
        progress = { animatedFrac },
        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
        color = if (spent > budget) ExpenseRed else Brand,
        trackColor = MaterialTheme.colorScheme.surfaceVariant
    )
}

// ---------------- Charts ----------------

@Composable
fun BarChart(buckets: List<ReportBucket>) {
    val maxVal = buckets.maxOfOrNull { maxOf(it.incomePaise, it.expensePaise) } ?: 0L
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (maxVal <= 0L) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                Text("No data for this period", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
        } else {
            var barAnim by remember { mutableStateOf(0f) }
            LaunchedEffect(Unit) { barAnim = 1f }
            val barProgress by animateFloatAsState(targetValue = barAnim, animationSpec = tween(600), label = "bars")
            val gridColor = MaterialTheme.colorScheme.outlineVariant
            Canvas(Modifier.fillMaxWidth().height(150.dp)) {
                val n = buckets.size
                val groupW = size.width / n
                val barW = (groupW * 0.28f).coerceIn(5f, 30f)
                val baseY = size.height - 6f
                val chartH = size.height - 18f
                drawLine(
                    color = gridColor, start = Offset(0f, baseY), end = Offset(size.width, baseY), strokeWidth = 2f
                )
                buckets.forEachIndexed { i, b ->
                    val cx = groupW * i + groupW / 2f
                    val incH = chartH * (b.incomePaise.toFloat() / maxVal.toFloat()) * barProgress
                    val expH = chartH * (b.expensePaise.toFloat() / maxVal.toFloat()) * barProgress
                    if (incH > 1f) drawRoundRect(
                        color = Brand,
                        topLeft = Offset(cx - barW - 2f, baseY - incH),
                        size = Size(barW, incH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                    if (expH > 1f) drawRoundRect(
                        color = ExpenseRed,
                        topLeft = Offset(cx + 2f, baseY - expH),
                        size = Size(barW, expH),
                        cornerRadius = CornerRadius(6f, 6f)
                    )
                }
            }
            val step = maxOf(1, (buckets.size + 5) / 6)
            Row(Modifier.fillMaxWidth()) {
                buckets.forEachIndexed { i, b ->
                    Text(
                        if (i % step == 0) b.label else "",
                        modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
                        fontSize = 10.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1
                    )
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(Brand))
                Spacer(Modifier.width(6.dp)); Text("Income", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(ExpenseRed))
                Spacer(Modifier.width(6.dp)); Text("Expenses", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
fun DonutChart(slices: List<Pair<String, Long>>, colors: List<Color>, total: Long) {
    var donutAnim by remember { mutableStateOf(0f) }
    LaunchedEffect(Unit) { donutAnim = 1f }
    val donutProgress by animateFloatAsState(targetValue = donutAnim, animationSpec = tween(700), label = "donut")
    Box(Modifier.size(168.dp), contentAlignment = Alignment.Center) {
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        Canvas(Modifier.fillMaxSize()) {
            val stroke = 34.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            if (total <= 0L || slices.isEmpty()) {
                drawArc(
                    color = trackColor, startAngle = 0f, sweepAngle = 360f, useCenter = false,
                    topLeft = Offset(inset, inset), size = arcSize,
                    style = Stroke(width = stroke)
                )
            } else {
                var start = -90f
                slices.forEachIndexed { idx, (_, value) ->
                    val sweep = 360f * value.toFloat() / total.toFloat()
                    drawArc(
                        color = colors.getOrElse(idx) { Color.Gray },
                        startAngle = start, sweepAngle = (sweep * donutProgress).coerceAtMost(359f), useCenter = false,
                        topLeft = Offset(inset, inset), size = arcSize,
                        style = Stroke(width = stroke)
                    )
                    start += sweep
                }
            }
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(DailyLimit.formatPaise(total), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Spent", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
        }
    }
}

@Composable
fun LineChart(values: List<Long>, labels: List<String>) {
    val maxVal = values.maxOrNull() ?: 0L
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (maxVal <= 0L || values.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(110.dp), contentAlignment = Alignment.Center) {
                Text("No spending in this period", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            }
            return@Column
        }
        var lineAnim by remember { mutableStateOf(0f) }
        LaunchedEffect(Unit) { lineAnim = 1f }
        val lineProgress by animateFloatAsState(targetValue = lineAnim, animationSpec = tween(700), label = "line")
        Canvas(Modifier.fillMaxWidth().height(140.dp)) {
            val padTop = 14f
            val padBottom = 10f
            val h = size.height - padTop - padBottom
            val points = values.mapIndexed { i, v ->
                val x = (if (values.size == 1) size.width / 2f else size.width * i / (values.size - 1)) * lineProgress
                val y = padTop + h * (1f - v.toFloat() / maxVal.toFloat())
                Offset(x, y)
            }
            val fillPath = Path().apply {
                moveTo(points.first().x, size.height - padBottom)
                points.forEach { lineTo(it.x, it.y) }
                lineTo(points.last().x, size.height - padBottom)
                close()
            }
            drawPath(fillPath, color = Brand.copy(alpha = 0.13f))
            val linePath = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            drawPath(linePath, color = Brand, style = Stroke(width = 3.dp.toPx(), join = androidx.compose.ui.graphics.StrokeJoin.Round))
            points.forEach { drawCircle(Brand, radius = 4.dp.toPx(), center = it) }
        }
        Row(Modifier.fillMaxWidth()) {
            val shown = listOf(labels.firstOrNull() ?: "", labels.getOrNull(labels.size / 2) ?: "", labels.lastOrNull() ?: "")
            shown.forEach { t ->
                Text(t, modifier = Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            }
        }
    }
}

// ---------------- Dashboard ----------------

@Composable
fun DashboardScreen(
    accounts: List<Account>,
    balances: Map<Long, Long>,
    txns: List<Txn>,
    categoriesById: Map<Long, Category>,
    accountsById: Map<Long, Account>,
    billsById: Map<Long, Bill>,
    budgets: List<Budget>,
    dateFormatKey: String,
    onAddExpense: () -> Unit,
    onAddIncome: () -> Unit,
    onAddAccount: () -> Unit,
    onAccountTap: (Account) -> Unit,
    onAddMoney: (Account) -> Unit,
    onSeeAllTransactions: () -> Unit,
    onTxnTap: (Txn) -> Unit,
    onOpenBudget: () -> Unit
) {
    val today = LocalDate.now()
    val thisMonth = YearMonth.from(today)
    val monthRange = DateRange(thisMonth.atDay(1), thisMonth.atEndOfMonth())
    val computed = remember(txns, budgets) {
        val incomeMonth = Reports.incomeIn(txns, monthRange)
        val expenseMonth = Reports.expenseIn(txns, monthRange)
        val spentToday = txns.filter { Reports.isExpense(it) && it.date == today }.sumOf { it.amountPaise }
        val totalBudget = budgets.firstOrNull { it.categoryId == 0L }?.amountPaise ?: 0L
        val monthBuckets = (5 downTo 0).map { offset ->
            val ym = thisMonth.minusMonths(offset.toLong())
            val r = DateRange(ym.atDay(1), ym.atEndOfMonth())
            ReportBucket(
                label = ym.format(java.time.format.DateTimeFormatter.ofPattern("MMM", java.util.Locale.ENGLISH)),
                incomePaise = Reports.incomeIn(txns, r),
                expensePaise = Reports.expenseIn(txns, r)
            )
        }
        val topCats = txns.filter { Reports.isExpense(it) && YearMonth.from(it.date) == thisMonth }
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val cat = catId?.let { categoriesById[it] }
                Triple(cat?.name ?: "Uncategorised", list.sumOf { it.amountPaise }, cat)
            }.sortedByDescending { it.second }.take(5)
        Triple(incomeMonth, expenseMonth, spentToday) to Triple(totalBudget, monthBuckets, topCats)
    }
    val (incomeMonth, expenseMonth, spentToday) = computed.first
    val (totalBudget, monthBuckets, topCats) = computed.second
    val totalBalance = accounts.sumOf { balances[it.id] ?: 0 }
    val recent = txns.filter { it.txnType == TxnType.EXPENSE || it.txnType == TxnType.INCOME || it.txnType == TxnType.TRANSFER }.take(5)
    val maxCat = topCats.maxOfOrNull { it.second }?.toFloat() ?: 1f

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            LogoImage(46)
            Spacer(Modifier.width(12.dp))
            Column {
                Text("Spend Wise", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                Text("Good ${if (today.dayOfMonth < 12) "morning" else if (today.dayOfMonth < 18) "afternoon" else "evening"} · ${Reports.formatDate(today, dateFormatKey)}", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
            }
        }

        Card(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(28.dp),
            colors = CardDefaults.cardColors(containerColor = Color.Transparent),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(
                Modifier.fillMaxWidth().background(Brush.verticalGradient(listOf(BrandBright, BrandDark))).padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text("TOTAL BALANCE", color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                Text(DailyLimit.formatPaise(totalBalance), color = Color.White, fontSize = 40.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.height(6.dp))
                Row(Modifier.fillMaxWidth()) {
                    Column(Modifier.weight(1f)) {
                        Text("Income (month)", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                        Text(DailyLimit.formatPaise(incomeMonth), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Expenses (month)", color = Color.White.copy(alpha = 0.8f), fontSize = 12.sp)
                        Text(DailyLimit.formatPaise(expenseMonth), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = onAddExpense, modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(20.dp), colors = ButtonDefaults.buttonColors(containerColor = Brand)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp)); Text("Add Expense", fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
            OutlinedButton(
                onClick = onAddIncome, modifier = Modifier.weight(1f).height(56.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(6.dp)); Text("Add Income", color = Brand, fontWeight = FontWeight.Bold, fontSize = 16.sp)
            }
        }

        Card(
            Modifier.fillMaxWidth(), shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.DateRange, contentDescription = null, tint = ExpenseRed, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Today's expenses", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Text(DailyLimit.formatPaise(spentToday), fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ExpenseRed)
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text("Net this month", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp)
                    Text(
                        DailyLimit.formatPaise(incomeMonth - expenseMonth), fontWeight = FontWeight.Bold, fontSize = 16.sp,
                        color = if (incomeMonth - expenseMonth >= 0) Brand else ExpenseRed
                    )
                }
            }
        }

        WhiteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Monthly summary", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                BarsIcon()
            }
            if (totalBudget > 0) {
                BudgetProgress(expenseMonth, totalBudget)
                Row(Modifier.fillMaxWidth()) {
                    Text("Spent ${DailyLimit.formatPaise(expenseMonth)} of ${DailyLimit.formatPaise(totalBudget)}", Modifier.weight(1f), fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    if (expenseMonth > totalBudget) {
                        Text("Over by ${DailyLimit.formatPaise(expenseMonth - totalBudget)}", color = ExpenseRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    } else {
                        Text("${DailyLimit.formatPaise(totalBudget - expenseMonth)} left", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            } else {
                Text("No monthly budget set yet. Set one to track remaining spending.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                TextButton(onClick = onOpenBudget) { Text("Set monthly budget", color = Brand, fontWeight = FontWeight.SemiBold) }
            }
        }

        WhiteCard {
            Text("Income vs expenses — last 6 months", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            BarChart(monthBuckets)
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
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                            ) { Icon(Icons.Filled.Add, contentDescription = "Add money to ${a.name}", tint = Brand) }
                        }
                    }
                }
            }
        }

        WhiteCard {
            Text("Monthly spending overview", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (topCats.isEmpty()) {
                Text("No expenses this month yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            } else {
                topCats.forEach { (name, amount, cat) ->
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (cat != null) CategoryBadge(cat, 36)
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row {
                                Text(name, Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                Text(DailyLimit.formatPaise(amount), fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                            }
                            LinearProgressIndicator(
                                progress = { (amount.toFloat() / maxCat).coerceIn(0f, 1f) },
                                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                                color = cat?.let { categoryColor(it) } ?: Color.Gray,
                                trackColor = MaterialTheme.colorScheme.surfaceVariant
                            )
                        }
                    }
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Recent transactions", fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = onSeeAllTransactions) { Text("See all", color = Brand, fontWeight = FontWeight.SemiBold) }
        }
        if (recent.isEmpty()) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.alpha(0.35f)) { LogoImage(56) }
                Text("No transactions yet. Tap Add Expense above to add your first expense.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp, textAlign = TextAlign.Center)
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                recent.forEach { t -> TxnRowSimple(t, accountsById, categoriesById, billsById, onClick = { onTxnTap(t) }) }
            }
        }
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun BarsIcon() {
    Icon(Icons.Filled.BarChart, contentDescription = null, tint = Brand, modifier = Modifier.size(22.dp))
}

// ---------------- Transactions (search/filter/sort) ----------------

private enum class TxnTypeFilter(val label: String) { ALL("All"), EXPENSE("Expenses"), INCOME("Income"), TRANSFER("Transfers") }
private enum class DateFilter(val label: String) { ALL("All dates"), TODAY("Today"), WEEK("This week"), MONTH("This month"), CUSTOM("Custom") }
private enum class SortMode(val label: String) { DATE_DESC("Date · newest first"), DATE_ASC("Date · oldest first"), AMOUNT_DESC("Amount · high to low"), AMOUNT_ASC("Amount · low to high") }

@Composable
fun TransactionsScreen(
    txns: List<Txn>,
    accountsById: Map<Long, Account>,
    categoriesById: Map<Long, Category>,
    billsById: Map<Long, Bill>,
    dateFormatKey: String,
    firstDayOfWeek: Int,
    onEdit: (Txn) -> Unit,
    onDelete: (Txn) -> Unit,
    onQuickAdd: () -> Unit = {}
) {
    var query by remember { mutableStateOf("") }
    var typeFilter by remember { mutableStateOf(TxnTypeFilter.ALL) }
    var dateFilter by remember { mutableStateOf(DateFilter.ALL) }
    var customFrom by remember { mutableStateOf(LocalDate.now().minusDays(30)) }
    var customTo by remember { mutableStateOf(LocalDate.now()) }
    var categoryFilterId by remember { mutableStateOf<Long?>(null) }
    var sortMode by remember { mutableStateOf(SortMode.DATE_DESC) }
    var showSort by remember { mutableStateOf(false) }

    val today = LocalDate.now()
    val filtered = remember(txns, query, typeFilter, dateFilter, customFrom, customTo, categoryFilterId, sortMode, firstDayOfWeek) {
        val q = query.trim().lowercase()
        val allCats = categoriesById.values.toList()
        val dateRange: DateRange? = when (dateFilter) {
            DateFilter.ALL -> null
            DateFilter.TODAY -> DateRange(today, today)
            DateFilter.WEEK -> Reports.rangeFor(ReportPeriod.WEEK, today, firstDayOfWeek)
            DateFilter.MONTH -> Reports.rangeFor(ReportPeriod.MONTH, today, firstDayOfWeek)
            DateFilter.CUSTOM -> DateRange(if (customFrom.isAfter(customTo)) customTo else customFrom, if (customFrom.isAfter(customTo)) customFrom else customTo)
        }
        txns.filter { t ->
            val typeOk = when (typeFilter) {
                TxnTypeFilter.ALL -> true
                TxnTypeFilter.EXPENSE -> Reports.isExpense(t)
                TxnTypeFilter.INCOME -> t.txnType == TxnType.INCOME
                TxnTypeFilter.TRANSFER -> t.txnType == TxnType.TRANSFER
            }
            val dateOk = dateRange == null || dateRange.contains(t.date)
            val catOk = categoryFilterId == null || t.categoryId == categoryFilterId
            val searchOk = if (q.isEmpty()) true else {
                val (title, sub) = txnTitle(t, accountsById, categoriesById, billsById)
                val hay = "$title $sub ${accountsById[t.accountId]?.name ?: ""} ${t.date} ${DailyLimit.formatPaise(t.amountPaise)}".lowercase()
                q in hay
            }
            @Suppress("UNUSED_EXPRESSION") allCats
            typeOk && dateOk && catOk && searchOk
        }.sortedWith(
            when (sortMode) {
                SortMode.DATE_DESC -> compareByDescending<Txn> { it.date }.thenByDescending { it.createdAt }
                SortMode.DATE_ASC -> compareBy<Txn> { it.date }.thenBy { it.createdAt }
                SortMode.AMOUNT_DESC -> compareByDescending<Txn> { it.amountPaise }
                SortMode.AMOUNT_ASC -> compareBy<Txn> { it.amountPaise }
            }
        )
    }
    val grouped = filtered.groupBy { it.date }.entries.toList()

    LazyColumn(
        Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Transactions", fontSize = 26.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                Button(
                    onClick = onQuickAdd,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Brand),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Add", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                }
            }
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(
                value = query, onValueChange = { query = it },
                placeholder = { Text("Search notes, categories, accounts…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = "Search") },
                trailingIcon = {
                    if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear search") }
                },
                singleLine = true, shape = RoundedCornerShape(18.dp), modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(12.dp))
            ChipRow(
                items = TxnTypeFilter.values().map { it.name to it.label },
                selected = typeFilter.name
            ) { typeFilter = TxnTypeFilter.valueOf(it) }
            Spacer(Modifier.height(10.dp))
            ChipRow(
                items = DateFilter.values().map { it.name to it.label },
                selected = dateFilter.name
            ) { dateFilter = DateFilter.valueOf(it) }
            if (dateFilter == DateFilter.CUSTOM) {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.weight(1f)) { DateField("From", customFrom) { customFrom = it } }
                    Box(Modifier.weight(1f)) { DateField("To", customTo) { customTo = it } }
                }
            }
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    ChipRow(
                        items = listOf("-1" to "All categories") + categoriesById.values
                            .filter { !it.isArchived }
                            .sortedBy { it.name.lowercase() }
                            .map { it.id.toString() to it.name },
                        selected = (categoryFilterId ?: -1L).toString()
                    ) { key ->
                        categoryFilterId = key.toLongOrNull()?.takeIf { it >= 0 }
                    }
                }
                IconButton(onClick = { showSort = true }) {
                    Icon(Icons.Filled.FilterList, contentDescription = "Sort: ${sortMode.label}")
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                "${filtered.size} transaction(s) · ${sortMode.label}",
                color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
            )
        }
        if (filtered.isEmpty()) {
            item {
                Spacer(Modifier.height(24.dp))
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(Modifier.alpha(0.35f)) { LogoImage(64) }
                    Text(
                        if (txns.isEmpty()) "No transactions yet.\nTap Add above to add your first expense or income."
                        else "No transactions found.\nTry a different search or filter.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 16.sp, lineHeight = 22.sp, textAlign = TextAlign.Center
                    )
                }
            }
        }
        grouped.forEach { (date, dayTxns) ->
            val label = when (date) {
                today -> "Today · ${Reports.formatDate(date, dateFormatKey)}"
                today.minusDays(1) -> "Yesterday · ${Reports.formatDate(date, dateFormatKey)}"
                else -> Reports.formatDate(date, dateFormatKey)
            }
            item(key = "h_$date") {
                Text(label, fontSize = 17.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 6.dp))
            }
            items(dayTxns, key = { "t_${it.id}" }) { t ->
                TxnRowSimple(t, accountsById, categoriesById, billsById,
                    onClick = { onEdit(t) }, onDelete = { onDelete(t) })
            }
        }
        item { Spacer(Modifier.height(16.dp)) }
    }

    if (showSort) {
        AlertDialog(
            onDismissRequest = { showSort = false },
            title = { Text("Sort by") },
            text = {
                Column {
                    SortMode.values().forEach { mode ->
                        Row(
                            Modifier.fillMaxWidth().clickable { sortMode = mode; showSort = false }.padding(vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(selected = sortMode == mode, onClick = { sortMode = mode; showSort = false }, colors = RadioButtonDefaults.colors(selectedColor = Brand))
                            Spacer(Modifier.width(8.dp))
                            Text(mode.label, fontSize = 16.sp)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showSort = false }) { Text("Close") } }
        )
    }
}

// ---------------- Budget ----------------

@Composable
fun BudgetScreen(
    budgets: List<Budget>,
    txns: List<Txn>,
    categories: List<Category>,
    onSetTotalBudget: (Long) -> Unit,
    onSetCategoryBudget: (Category, Long) -> Unit,
    onRemoveBudget: (Budget) -> Unit
) {
    var editingTotal by remember { mutableStateOf(false) }
    var editingBudget by remember { mutableStateOf<Budget?>(null) }
    var picking by remember { mutableStateOf(false) }
    var pendingCat by remember { mutableStateOf<Category?>(null) }

    val thisMonth = YearMonth.now()
    val spentMonth = remember(txns) { Reports.expenseIn(txns, DateRange(thisMonth.atDay(1), thisMonth.atEndOfMonth())) }
    val spentByCat = remember(txns) {
        txns.filter { Reports.isExpense(it) && YearMonth.from(it.date) == thisMonth }
            .groupBy { it.categoryId }.mapValues { (_, l) -> l.sumOf { it.amountPaise } }
    }
    val totalBudgetRow = budgets.firstOrNull { it.categoryId == 0L }
    val totalBudget = totalBudgetRow?.amountPaise ?: 0L
    val catBudgets = budgets.filter { it.categoryId != 0L }
    val budgetedCatIds = catBudgets.map { it.categoryId }.toSet()
    val categoriesById = remember(categories) { categories.associateBy { it.id } }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Budget", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text("Monthly budget · progress updates as you spend", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)

        WhiteCard {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Total monthly budget", fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { editingTotal = true }) {
                    Icon(Icons.Filled.Edit, contentDescription = "Edit total budget", tint = Brand)
                }
            }
            if (totalBudget > 0) {
                Text(DailyLimit.formatPaise(totalBudget), fontSize = 30.sp, fontWeight = FontWeight.Bold)
                BudgetProgress(spentMonth, totalBudget)
                Row(Modifier.fillMaxWidth()) {
                    Text("Spent ${DailyLimit.formatPaise(spentMonth)}", Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    if (spentMonth > totalBudget) {
                        Text("Over by ${DailyLimit.formatPaise(spentMonth - totalBudget)}", color = ExpenseRed, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    } else {
                        Text("${DailyLimit.formatPaise(totalBudget - spentMonth)} remaining", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                    }
                }
            } else {
                Text("No total budget yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
                Button(onClick = { editingTotal = true }, shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = Brand)) {
                    Text("Set monthly budget", fontWeight = FontWeight.SemiBold)
                }
            }
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Category budgets", fontSize = 19.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = { picking = true }) {
                Icon(Icons.Filled.Add, contentDescription = null, tint = Brand, modifier = Modifier.size(18.dp))
                Text(" Add", color = Brand, fontWeight = FontWeight.SemiBold)
            }
        }
        if (catBudgets.isEmpty()) {
            Text("No category budgets yet. Add one for Food, Travel, Shopping and more.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                catBudgets.forEach { b ->
                    val cat = categoriesById[b.categoryId]
                    val spent = spentByCat[b.categoryId] ?: 0L
                    Card(
                        Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                    ) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (cat != null) {
                                    CategoryBadge(cat, 42)
                                    Spacer(Modifier.width(12.dp))
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(cat?.name ?: "Category", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                                    Text(
                                        if (spent > b.amountPaise) "Over by ${DailyLimit.formatPaise(spent - b.amountPaise)}"
                                        else "${DailyLimit.formatPaise(b.amountPaise - spent)} remaining",
                                        color = if (spent > b.amountPaise) ExpenseRed else Brand,
                                        fontWeight = FontWeight.SemiBold, fontSize = 13.sp
                                    )
                                }
                                Text("${DailyLimit.formatPaise(spent)} / ${DailyLimit.formatPaise(b.amountPaise)}", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                IconButton(onClick = { editingBudget = b }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Edit budget", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                                }
                                IconButton(onClick = { onRemoveBudget(b) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Remove budget", tint = ExpenseRed, modifier = Modifier.size(20.dp))
                                }
                            }
                            BudgetProgress(spent, b.amountPaise)
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
    }

    if (editingTotal) {
        AmountDialogSimple(
            title = "Total monthly budget",
            initialPaise = totalBudget,
            onDismiss = { editingTotal = false },
            onSubmit = { amount -> onSetTotalBudget(amount); editingTotal = false }
        )
    }
    editingBudget?.let { b ->
        val cat = categoriesById[b.categoryId]
        AmountDialogSimple(
            title = if (cat != null) "Budget for ${cat.name}" else "Category budget",
            initialPaise = b.amountPaise,
            onDismiss = { editingBudget = null },
            onSubmit = { amount ->
                if (amount <= 0) onRemoveBudget(b)
                else if (cat != null) onSetCategoryBudget(cat, amount)
                editingBudget = null
            }
        )
    }
    if (picking) {
        FinanceDialog(onDismiss = { picking = false }) {
            Text("Add category budget", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text("Pick a category, then set its monthly amount.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            val available = categories.filter { it.id !in budgetedCatIds }
            if (available.isEmpty()) {
                Text("Every category already has a budget.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
            } else {
                available.forEach { cat ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant).clickable { pendingCat = cat; picking = false }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CategoryBadge(cat, 40)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(cat.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                            Text("${DailyLimit.formatPaise(spentByCat[cat.id] ?: 0)} spent this month", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                        Icon(Icons.Filled.Add, contentDescription = null, tint = Brand)
                    }
                }
            }
        }
    }
    pendingCat?.let { cat ->
        AmountDialogSimple(
            title = "Budget for ${cat.name}",
            initialPaise = 0,
            onDismiss = { pendingCat = null },
            onSubmit = { amount ->
                if (amount > 0) onSetCategoryBudget(cat, amount)
                pendingCat = null
            }
        )
    }
}

// ---------------- Reports ----------------

@Composable
fun ReportsScreen(
    txns: List<Txn>,
    categoriesById: Map<Long, Category>,
    savingsAccountsTotal: Long,
    dateFormatKey: String,
    firstDayOfWeek: Int
) {
    var period by remember { mutableStateOf(ReportPeriod.MONTH) }
    var anchor by remember { mutableStateOf(LocalDate.now()) }
    var customFrom by remember { mutableStateOf(LocalDate.now().minusDays(30)) }
    var customTo by remember { mutableStateOf(LocalDate.now()) }

    val today = LocalDate.now()
    val range = if (period == ReportPeriod.CUSTOM) {
        DateRange(if (customFrom.isAfter(customTo)) customTo else customFrom, if (customFrom.isAfter(customTo)) customFrom else customTo)
    } else Reports.rangeFor(period, anchor, firstDayOfWeek)

    val income = Reports.incomeIn(txns, range)
    val expense = Reports.expenseIn(txns, range)
    val buckets = Reports.buckets(txns, range, period)

    val slices = remember(txns, range) {
        val grouped = txns.filter { Reports.isExpense(it) && range.contains(it.date) }
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val cat = catId?.let { categoriesById[it] }
                Triple(cat?.name ?: "Uncategorised", list.sumOf { it.amountPaise }, cat?.let { categoryColor(it) } ?: Color.Gray)
            }.sortedByDescending { it.second }
        val top = grouped.take(6)
        val rest = grouped.drop(6).sumOf { it.second }
        if (grouped.size > 6 && rest > 0) top + Triple("Other categories", rest, Color(0xFF8A8F98)) else top
    }
    val sliceColors = slices.map { it.third }
    val slicePairs = slices.map { it.first to it.second }

    val thisMonth = YearMonth.from(today)
    val prevMonth = thisMonth.minusMonths(1)
    val thisMonthSpent = Reports.expenseIn(txns, DateRange(thisMonth.atDay(1), thisMonth.atEndOfMonth()))
    val prevMonthSpent = Reports.expenseIn(txns, DateRange(prevMonth.atDay(1), prevMonth.atEndOfMonth()))
    val monthChangePct = if (prevMonthSpent > 0) ((thisMonthSpent - prevMonthSpent).toDouble() / prevMonthSpent * 100).toInt() else null
    val totalIncomeAll = txns.filter { Reports.isIncome(it) }.sumOf { it.amountPaise }
    val totalExpenseAll = txns.filter { Reports.isExpense(it) }.sumOf { it.amountPaise }
    val netAllTime = totalIncomeAll - totalExpenseAll
    val avgDaily = if (range.days > 0) expense / range.days else 0

    val canNext = period != ReportPeriod.CUSTOM && range.endInclusive.isBefore(today)

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Reports", fontSize = 26.sp, fontWeight = FontWeight.Bold)

        ChipRow(
            items = listOf(
                ReportPeriod.DAY.name to "Daily",
                ReportPeriod.WEEK.name to "Weekly",
                ReportPeriod.MONTH.name to "Monthly",
                ReportPeriod.YEAR.name to "Yearly",
                ReportPeriod.CUSTOM.name to "Custom"
            ),
            selected = period.name
        ) { period = ReportPeriod.valueOf(it) }

        if (period == ReportPeriod.CUSTOM) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Box(Modifier.weight(1f)) { DateField("From", customFrom) { customFrom = it } }
                Box(Modifier.weight(1f)) { DateField("To", customTo) { customTo = it } }
            }
        } else {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { anchor = Reports.shift(period, anchor, -1) }, enabled = true) {
                    Icon(Icons.Filled.KeyboardArrowLeft, contentDescription = "Previous period")
                }
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(
                        when (period) {
                            ReportPeriod.DAY -> Reports.formatDate(range.start, dateFormatKey)
                            ReportPeriod.WEEK -> "${Reports.formatDate(range.start, dateFormatKey)} – ${Reports.formatDate(range.endInclusive, dateFormatKey)}"
                            ReportPeriod.MONTH -> range.start.format(java.time.format.DateTimeFormatter.ofPattern("MMMM yyyy", java.util.Locale.ENGLISH))
                            ReportPeriod.YEAR -> range.start.year.toString()
                            ReportPeriod.CUSTOM -> ""
                        },
                        fontWeight = FontWeight.Bold, fontSize = 17.sp, textAlign = TextAlign.Center
                    )
                    Text(
                        when (period) {
                            ReportPeriod.DAY -> "Day report"
                            ReportPeriod.WEEK -> "Week report"
                            ReportPeriod.MONTH -> "Month report"
                            ReportPeriod.YEAR -> "Year report"
                            ReportPeriod.CUSTOM -> "Custom range"
                        },
                        color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
                    )
                }
                IconButton(onClick = { anchor = Reports.shift(period, anchor, 1) }, enabled = canNext) {
                    Icon(
                        Icons.Filled.KeyboardArrowRight, contentDescription = "Next period",
                        tint = if (canNext) MaterialTheme.colorScheme.onSurface else Muted.copy(alpha = 0.4f)
                    )
                }
            }
        }

        WhiteCard {
            Row(Modifier.fillMaxWidth()) {
                Column(Modifier.weight(1f)) {
                    Text("Income", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Text(DailyLimit.formatPaise(income), color = Brand, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("Expenses", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Text(DailyLimit.formatPaise(expense), color = ExpenseRed, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                }
                Column(Modifier.weight(1f)) {
                    Text("Net", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    Text(
                        DailyLimit.formatPaise(income - expense), fontWeight = FontWeight.Bold, fontSize = 19.sp,
                        color = if (income - expense >= 0) Brand else ExpenseRed
                    )
                }
            }
        }

        WhiteCard {
            Text("Income vs expenses", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            BarChart(buckets)
        }

        WhiteCard {
            Text("Expenses by category", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            if (expense <= 0) {
                Text("No expenses in this period yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    DonutChart(slicePairs, sliceColors, expense)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        slices.forEach { (name, amount, color) ->
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(10.dp).clip(CircleShape).background(color))
                                Spacer(Modifier.width(8.dp))
                                Text(name, Modifier.weight(1f), fontSize = 13.sp, maxLines = 1)
                                Text(
                                    if (expense > 0) "${(amount * 100 / expense).toInt()}%" else "0%",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }
        }

        WhiteCard {
            Text("Spending trend", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            LineChart(buckets.map { it.expensePaise }, buckets.map { it.label })
        }

        WhiteCard {
            Text("Insights", fontSize = 18.sp, fontWeight = FontWeight.Bold)
            val highest = slices.firstOrNull()
            InsightRow("Highest spending category", if (highest != null) "${highest.first} · ${DailyLimit.formatPaise(highest.second)}" else "—")
            InsightRow(
                "This month vs last month",
                if (prevMonthSpent <= 0L) "${DailyLimit.formatPaise(thisMonthSpent)} this month"
                else "${DailyLimit.formatPaise(thisMonthSpent)} vs ${DailyLimit.formatPaise(prevMonthSpent)} last month (${if ((monthChangePct ?: 0) >= 0) "+" else ""}${monthChangePct ?: 0}%)"
            )
            InsightRow("Average daily spend (selected period)", DailyLimit.formatPaise(avgDaily))
            InsightRow("Total savings (income − expenses, all time)", DailyLimit.formatPaise(netAllTime))
            InsightRow("Savings accounts balance", DailyLimit.formatPaise(savingsAccountsTotal))
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun InsightRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, textAlign = TextAlign.End)
    }
}

// ---------------- Payment methods management ----------------

@Composable
fun PaymentMethodDialogSimple(
    title: String,
    submitText: String = "Save method",
    initialName: String = "",
    initialIcon: String = "dots",
    initialColor: Long = CategoryDefaults.FALLBACK_COLOR,
    existingNames: List<String>,
    onDismiss: () -> Unit,
    onSubmit: (name: String, iconKey: String, colorHex: Long) -> Unit,
    archiveLabel: String? = null,
    onArchiveToggle: (() -> Unit)? = null,
    deleteLabel: String? = null,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialName) }
    var iconKey by remember { mutableStateOf(initialIcon) }
    var color by remember { mutableStateOf(initialColor) }
    var error by remember { mutableStateOf("") }
    val preview = PaymentMethod(name = name.ifBlank { "New method" }, iconKey = iconKey, colorHex = color)

    FinanceDialog(onDismiss) {
        Text(title, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Row(verticalAlignment = Alignment.CenterVertically) {
            PaymentBadge(preview, 56)
            Spacer(Modifier.width(14.dp))
            Text(name.ifBlank { "New method" }, fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
        }
        TextField2("Method name", name, { name = it })
        Text("Icon", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            PaymentDefaults.ICON_KEYS.chunked(5).forEach { rowKeys ->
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
                            Icon(paymentIconVector(key), contentDescription = key, tint = if (selected) Color(color) else Muted, modifier = Modifier.size(24.dp))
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
        FinanceSaveButton(submitText) {
            val trimmed = name.trim()
            val duplicate = existingNames.any { it.equals(trimmed, ignoreCase = true) && !it.equals(initialName, ignoreCase = true) }
            when {
                trimmed.isBlank() -> error = "Enter a method name"
                duplicate -> error = "A method with this name already exists"
                else -> onSubmit(trimmed, iconKey, color)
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

@Composable
fun PaymentMethodsManageScreen(
    methods: List<PaymentMethod>,
    onBack: () -> Unit,
    onAdd: (name: String, iconKey: String, colorHex: Long) -> Unit,
    onUpdate: (method: PaymentMethod, name: String, iconKey: String, colorHex: Long) -> Unit,
    onArchive: (PaymentMethod) -> Unit,
    onRestore: (PaymentMethod) -> Unit,
    onDelete: (PaymentMethod) -> Unit
) {
    var creating by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PaymentMethod?>(null) }
    var pendingDelete by remember { mutableStateOf<PaymentMethod?>(null) }
    val active = methods.filter { !it.isArchived }
    val archived = methods.filter { it.isArchived }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Text("Payment methods", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        Text("Cash, UPI, cards and more. Tap a method to edit it. Archived methods hide from the pickers; history keeps the name.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)

        OutlinedButton(onClick = { creating = true }, Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(20.dp)) {
            Icon(Icons.Filled.Add, contentDescription = null, tint = Brand)
            Spacer(Modifier.width(6.dp))
            Text("Add payment method", color = Brand, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
        }

        @Composable
        fun methodRow(m: PaymentMethod) {
            Card(
                Modifier.fillMaxWidth().clickable { editing = m },
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
            ) {
                Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    PaymentBadge(m, 46)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(m.name, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, color = if (m.isArchived) Muted else MaterialTheme.colorScheme.onSurface)
                        Text(if (m.isArchived) "Hidden from pickers" else "Available", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                    }
                    Icon(Icons.Filled.Edit, contentDescription = "Edit ${m.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(20.dp))
                }
            }
        }

        active.forEach { methodRow(it) }
        if (archived.isNotEmpty()) {
            Text("Hidden methods", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 8.dp))
            archived.forEach { methodRow(it) }
        }
        Spacer(Modifier.height(12.dp))
    }

    if (creating) {
        PaymentMethodDialogSimple(
            title = "New payment method",
            submitText = "Add method",
            existingNames = methods.map { it.name },
            onDismiss = { creating = false },
            onSubmit = { name, icon, color -> onAdd(name, icon, color); creating = false }
        )
    }
    editing?.let { m ->
        PaymentMethodDialogSimple(
            title = "Edit payment method",
            initialName = m.name,
            initialIcon = m.iconKey,
            initialColor = if (m.colorHex == 0L) CategoryDefaults.FALLBACK_COLOR else m.colorHex,
            existingNames = methods.map { it.name },
            onDismiss = { editing = null },
            onSubmit = { name, icon, color -> onUpdate(m, name, icon, color); editing = null },
            archiveLabel = if (m.isArchived) "Restore method" else "Archive method",
            onArchiveToggle = {
                if (m.isArchived) onRestore(m) else onArchive(m)
                editing = null
            },
            deleteLabel = if (PaymentDefaults.LIST.any { it.name == m.name }) null else "Delete method",
            onDelete = { pendingDelete = m }
        )
    }
    pendingDelete?.let { m ->
        ConfirmDialog(
            title = "Delete '${m.name}'?",
            message = "This payment method will be removed. Past transactions keep its name, but you can't select it again.",
            confirmText = "Delete",
            onDismiss = { pendingDelete = null },
            onConfirm = {
                onDelete(m)
                pendingDelete = null
                editing = null
            }
        )
    }
}

// ---------------- Settings ----------------

@Composable
fun SettingsScreen(
    settings: Settings,
    accounts: List<Account>,
    balances: Map<Long, Long>,
    expenseCategories: List<Category>,
    txns: List<Txn>,
    paymentMethods: List<PaymentMethod>,
    currentVersion: String,
    checkingUpdate: Boolean,
    updateStatus: String?,
    onCheckUpdates: () -> Unit,
    onThemeMode: (String) -> Unit,
    onDateFormat: (String) -> Unit,
    onFirstDayOfWeek: (Int) -> Unit,
    onAddAccount: () -> Unit,
    onAccountTap: (Account) -> Unit,
    onAddCategory: (name: String, colorHex: Long, iconKey: String) -> Unit,
    onUpdateCategory: (cat: Category, name: String, colorHex: Long, iconKey: String) -> Unit,
    onArchiveCategory: (Category) -> Unit,
    onRestoreCategory: (Category) -> Unit,
    onDeleteCategory: (Category) -> Unit,
    onAddPayment: (name: String, iconKey: String, colorHex: Long) -> Unit,
    onUpdatePayment: (method: PaymentMethod, name: String, iconKey: String, colorHex: Long) -> Unit,
    onArchivePayment: (PaymentMethod) -> Unit,
    onRestorePayment: (PaymentMethod) -> Unit,
    onDeletePayment: (PaymentMethod) -> Unit,
    onExportBackup: () -> Unit,
    onRestoreClick: () -> Unit,
    onExportCsv: () -> Unit,
    onExportExcel: () -> Unit,
    onExportPdf: () -> Unit,
    onClearAllData: () -> Unit
) {
    var page by remember { mutableStateOf("main") }
    var showLanguageInfo by remember { mutableStateOf(false) }
    var showClear1 by remember { mutableStateOf(false) }
    var showClear2 by remember { mutableStateOf(false) }

    when (page) {
        "categories" -> {
            CategoriesManageScreen(
                categories = expenseCategories, txns = txns,
                onBack = { page = "main" },
                onAdd = onAddCategory, onUpdate = onUpdateCategory,
                onArchive = onArchiveCategory, onRestore = onRestoreCategory,
                onDeleteCategory = onDeleteCategory
            )
            return
        }
        "payments" -> {
            PaymentMethodsManageScreen(
                methods = paymentMethods,
                onBack = { page = "main" },
                onAdd = onAddPayment, onUpdate = onUpdatePayment,
                onArchive = onArchivePayment, onRestore = onRestorePayment, onDelete = onDeletePayment
            )
            return
        }
        "about" -> {
            SubPageShell("App information", onBack = { page = "main" }) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LogoImage(84)
                    Text("Spend Wise", fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text("Simple offline expense tracker", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 14.sp)
                }
                WhiteCard {
                    InfoRow("Version", currentVersion)
                    InfoRow("Package", "com.akheeyy.spendwise")
                    InfoRow("Currency", "Indian Rupee (₹ INR)")
                    InfoRow("Storage", "On this device only")
                    InfoRow("Made by", "Akheeyyy")
                }
            }
            return
        }
        "privacy" -> {
            SubPageShell("Privacy information", onBack = { page = "main" }) {
                WhiteCard {
                    Text("Your data stays here", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                    Text("• No login, no accounts, no cloud sync.\n• No ads, no tracking, no analytics.\n• Transactions, categories and budgets are stored only on this phone.\n• Internet is used only to check GitHub for a newer app version and to download that update.\n• Backups are files you create yourself — nothing is uploaded anywhere.", fontSize = 15.sp, lineHeight = 22.sp)
                }
            }
            return
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold)

        SectionLabel("Appearance")
        WhiteCard {
            Text("Theme", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("LIGHT" to "Light", "DARK" to "Dark", "SYSTEM" to "System").forEach { (key, label) ->
                    val sel = settings.themeMode == key
                    Box(
                        Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(16.dp))
                            .background(if (sel) Brand else MaterialTheme.colorScheme.primaryContainer)
                            .semantics { selected = sel }
                            .clickable { onThemeMode(key) },
                        contentAlignment = Alignment.Center
                    ) { Text(label, color = if (sel) Color.White else MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.SemiBold, fontSize = 15.sp) }
                }
            }
            Text("Language", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Row(Modifier.fillMaxWidth().clickable { showLanguageInfo = true }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("English", Modifier.weight(1f), fontSize = 15.sp)
                Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 22.sp)
            }
            Text("Date format", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            val today = LocalDate.now()
            ChipRow(
                items = listOf(
                    "DMY_TEXT" to Reports.formatDate(today, "DMY_TEXT"),
                    "DMY_SLASH" to Reports.formatDate(today, "DMY_SLASH"),
                    "YMD" to Reports.formatDate(today, "YMD")
                ),
                selected = settings.dateFormat
            ) { onDateFormat(it) }
            Text("First day of week", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            ChipRow(
                items = listOf("1" to "Monday", "7" to "Sunday"),
                selected = settings.firstDayOfWeek.toString()
            ) { onFirstDayOfWeek(it.toIntOrNull() ?: 1) }
        }

        SectionLabel("Backup & restore")
        WhiteCard {
            BackupRow("Export backup", "Full backup file (JSON) to share or save", onExportBackup)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BackupRow("Restore backup", "Import a backup — your current data will be replaced", onRestoreClick)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BackupRow("Export CSV", "All transactions as CSV", onExportCsv)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BackupRow("Export Excel", "All transactions as Excel (.xls)", onExportExcel)
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            BackupRow("Export PDF", "Printable transaction statement (PDF)", onExportPdf)
        }

        SectionLabel("Manage")
        WhiteCard {
            ManageRow("Expense categories", "${expenseCategories.count { !it.isArchived }} active") { page = "categories" }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ManageRow("Payment methods", "${paymentMethods.count { !it.isArchived }} available") { page = "payments" }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ManageRow("App information", "Version $currentVersion") { page = "about" }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            ManageRow("Privacy information", "Offline, no tracking") { page = "privacy" }
        }

        SectionLabel("Updates")
        Card(
            Modifier.fillMaxWidth().clickable { onCheckUpdates() },
            shape = RoundedCornerShape(22.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(
                    Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) { Icon(Icons.Filled.Refresh, contentDescription = "Check for updates", tint = Brand, modifier = Modifier.size(24.dp)) }
                Spacer(Modifier.width(14.dp))
                Column(Modifier.weight(1f)) {
                    Text("Check for updates", fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(updateStatus ?: "Latest version from GitHub · v$currentVersion", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                }
                if (checkingUpdate) CircularProgressIndicator(Modifier.size(22.dp), color = Brand, strokeWidth = 2.dp)
                else Text("›", fontSize = 26.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }

        SectionLabel("My accounts")
        if (accounts.isEmpty()) Text("No accounts yet.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            accounts.forEach { a ->
                Card(
                    Modifier.fillMaxWidth().clickable { onAccountTap(a) },
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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

        SectionLabel("Danger zone")
        OutlinedButton(
            onClick = { showClear1 = true },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, ExpenseRed)
        ) { Text("Clear all data", color = ExpenseRed, fontWeight = FontWeight.SemiBold, fontSize = 16.sp) }
        Text("Deletes every account, transaction, category and budget on this phone, then starts fresh.", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        Spacer(Modifier.height(16.dp))
        Text("With love for Sindu", Modifier.fillMaxWidth(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp, textAlign = TextAlign.Center)
        Spacer(Modifier.height(12.dp))
    }

    if (showLanguageInfo) {
        AlertDialog(
            onDismissRequest = { showLanguageInfo = false },
            title = { Text("Language") },
            text = { Text("English is available in this version. More languages are coming in a future update — your setting is saved as English for now.") },
            confirmButton = { Button(onClick = { showLanguageInfo = false }) { Text("OK") } }
        )
    }
    if (showClear1) {
        AlertDialog(
            onDismissRequest = { showClear1 = false },
            title = { Text("Clear all data?") },
            text = { Text("This permanently deletes every account, transaction, category, budget and payment method on this phone. Export a backup first if you might need this data. This cannot be undone.") },
            confirmButton = {
                Button(onClick = { showClear1 = false; showClear2 = true }, colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { showClear1 = false }) { Text("Cancel") } }
        )
    }
    if (showClear2) {
        AlertDialog(
            onDismissRequest = { showClear2 = false },
            title = { Text("Are you sure?") },
            text = { Text("Yes — delete everything and start fresh?") },
            confirmButton = {
                Button(onClick = { showClear2 = false; onClearAllData() }, colors = ButtonDefaults.buttonColors(containerColor = ExpenseRed)) { Text("Clear everything") }
            },
            dismissButton = { TextButton(onClick = { showClear2 = false }) { Text("Cancel") } }
        )
    }
}

@Composable
private fun SubPageShell(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back") }
            Text(title, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        content()
        Spacer(Modifier.height(10.dp))
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth()) {
        Text(label, Modifier.weight(1f), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 15.sp)
        Text(value, fontWeight = FontWeight.SemiBold, fontSize = 15.sp)
    }
}

@Composable
private fun BackupRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Icon(Icons.Filled.Share, contentDescription = null, tint = Brand, modifier = Modifier.size(20.dp))
    }
}

@Composable
private fun ManageRow(title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
        }
        Text("›", color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 24.sp)
    }
}
