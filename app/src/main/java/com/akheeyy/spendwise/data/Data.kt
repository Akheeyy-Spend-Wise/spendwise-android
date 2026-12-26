package com.akheeyy.spendwise.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.akheeyy.spendwise.domain.CategoryDefaults
import com.akheeyy.spendwise.domain.DailyLimit
import com.akheeyy.spendwise.domain.PaymentDefaults
import kotlinx.coroutines.flow.Flow
import androidx.room.withTransaction
import java.time.LocalDate

// ---------------- Entities ----------------

enum class AccountType { BANK, CASH }
enum class TxnType { INCOME, EXPENSE, TRANSFER, BILL_PAYMENT, ADJUSTMENT }
enum class CategoryKind { EXPENSE, INCOME }

@Entity(tableName = "accounts")
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String = AccountType.BANK.name,
    val isSavings: Boolean = false,
    val isHidden: Boolean = false,
    val openingPaise: Long = 0,
    val sortOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    val accountType: AccountType get() = runCatching { AccountType.valueOf(type) }.getOrDefault(AccountType.BANK)
    val displayName: String get() = if (accountType == AccountType.CASH) "$name (Cash)" else name
}

@Entity(tableName = "categories")
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String = CategoryKind.EXPENSE.name,
    /** ARGB color; 0 = unset (UI falls back to grey). */
    val colorHex: Long = 0,
    val iconKey: String = "dots",
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(tableName = "transactions")
data class Txn(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    /** Positive magnitude, except ADJUSTMENT where this is the signed delta. */
    val amountPaise: Long,
    val accountId: Long,
    val toAccountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val dateEpochDay: Long,
    val billId: Long? = null,
    val isSalary: Boolean = false,
    /** Payment method snapshot; name kept even if the method is later deleted. */
    val paymentMethodId: Long? = null,
    val paymentMethodName: String = "",
    val createdAt: Long = System.currentTimeMillis()
) {
    val txnType: TxnType get() = TxnType.valueOf(type)
    val date: LocalDate get() = LocalDate.ofEpochDay(dateEpochDay)
}

@Entity(tableName = "bills")
data class Bill(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val amountPaise: Long,
    val nextDueEpochDay: Long,
    val repeatMonthly: Boolean = false,
    val anchorDay: Int = 1,
    val active: Boolean = true,
    val reminderDaysBefore: Int = 1,
    val accountId: Long? = null,
    val createdAt: Long = System.currentTimeMillis()
) {
    val nextDue: LocalDate get() = LocalDate.ofEpochDay(nextDueEpochDay)
}

@Entity(tableName = "settings")
data class Settings(
    @PrimaryKey val id: Int = 1,
    val setupDone: Boolean = false,
    val paydayDay: Int = 1,
    val salaryAccountId: Long = 0,
    val savingsTargetPaise: Long = 0,
    val lastSalaryPaise: Long = 0,
    val lastConfirmedPaydayEpochDay: Long = -1,
    val lastExpenseAccountId: Long = 0,
    val lastExpenseCategoryId: Long = 0,
    val lastExpensePaymentMethodId: Long = 0,
    /** LIGHT | DARK | SYSTEM */
    val themeMode: String = "SYSTEM",
    /** DMY_TEXT | DMY_SLASH | YMD */
    val dateFormat: String = "DMY_TEXT",
    /** 1 = Monday .. 7 = Sunday */
    val firstDayOfWeek: Int = 1,
    val language: String = "en"
)

/** Monthly budget. categoryId = 0 means the total monthly budget; otherwise per-category. Applies every month. */
@Entity(tableName = "budgets")
data class Budget(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long = 0,
    val amountPaise: Long = 0
)

@Entity(tableName = "payment_methods")
data class PaymentMethod(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconKey: String = "dots",
    val colorHex: Long = 0,
    val isArchived: Boolean = false,
    val sortOrder: Int = 0
)

@Entity(tableName = "limit_snapshots", primaryKeys = ["dateEpochDay"])
data class LimitSnapshot(
    val dateEpochDay: Long,
    val baseMoneyLeftPaise: Long,
    val daysRemainingInclusive: Long,
    val limitPaise: Long
)

// ---------------- DAOs ----------------

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    fun observeAll(): Flow<List<Account>>

    @Query("SELECT * FROM accounts ORDER BY sortOrder, id")
    suspend fun getAll(): List<Account>

    @Query("SELECT * FROM accounts WHERE id = :id")
    suspend fun getById(id: Long): Account?

    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(a: Account): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<Account>)
    @Update suspend fun update(a: Account)
    @Delete suspend fun delete(a: Account)
    @Query("DELETE FROM accounts") suspend fun deleteAll()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name")
    fun observeAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY name") suspend fun getAll(): List<Category>

    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Insert suspend fun insert(c: Category): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<Category>)
    @Update suspend fun update(c: Category)
    @Delete suspend fun delete(c: Category)
    @Query("DELETE FROM categories") suspend fun deleteAll()
}

@Dao
interface TxnDao {
    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Txn>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, createdAt DESC, id DESC")
    suspend fun getAll(): List<Txn>

    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun getById(id: Long): Txn?
    @Insert suspend fun insert(t: Txn): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<Txn>)
    @Update suspend fun update(t: Txn)
    @Delete suspend fun delete(t: Txn)
    @Query("DELETE FROM transactions") suspend fun deleteAll()
    @Query("UPDATE transactions SET categoryId = NULL WHERE categoryId = :categoryId")
    suspend fun clearCategory(categoryId: Long)
    @Query("UPDATE transactions SET paymentMethodId = NULL WHERE paymentMethodId = :methodId")
    suspend fun clearPaymentMethod(methodId: Long)
}

@Dao
interface BillDao {
    @Query("SELECT * FROM bills ORDER BY nextDueEpochDay, id")
    fun observeAll(): Flow<List<Bill>>

    @Query("SELECT * FROM bills ORDER BY nextDueEpochDay, id") suspend fun getAll(): List<Bill>

    @Query("SELECT * FROM bills WHERE id = :id") suspend fun getById(id: Long): Bill?
    @Insert suspend fun insert(b: Bill): Long
    @Update suspend fun update(b: Bill)
    @Delete suspend fun delete(b: Bill)
    @Query("DELETE FROM bills") suspend fun deleteAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1") fun observe(): Flow<Settings?>
    @Query("SELECT * FROM settings WHERE id = 1") suspend fun get(): Settings?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: Settings)
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets ORDER BY categoryId, id") fun observeAll(): Flow<List<Budget>>
    @Query("SELECT * FROM budgets ORDER BY categoryId, id") suspend fun getAll(): List<Budget>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(b: Budget): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<Budget>)
    @Update suspend fun update(b: Budget)
    @Delete suspend fun delete(b: Budget)
    @Query("DELETE FROM budgets WHERE categoryId = :categoryId") suspend fun deleteByCategory(categoryId: Long)
    @Query("DELETE FROM budgets") suspend fun deleteAll()
}

@Dao
interface PaymentMethodDao {
    @Query("SELECT * FROM payment_methods ORDER BY sortOrder, id") fun observeAll(): Flow<List<PaymentMethod>>
    @Query("SELECT * FROM payment_methods ORDER BY sortOrder, id") suspend fun getAll(): List<PaymentMethod>
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insert(p: PaymentMethod): Long
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun insertAll(items: List<PaymentMethod>)
    @Update suspend fun update(p: PaymentMethod)
    @Delete suspend fun delete(p: PaymentMethod)
    @Query("DELETE FROM payment_methods") suspend fun deleteAll()
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM limit_snapshots WHERE dateEpochDay = :day") suspend fun get(day: Long): LimitSnapshot?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: LimitSnapshot)
    @Query("DELETE FROM limit_snapshots WHERE dateEpochDay = :day") suspend fun delete(day: Long)
    @Query("DELETE FROM limit_snapshots") suspend fun deleteAll()
}

// ---------------- Database ----------------

/** v1 -> v2: category color/icon/archive/order + last-used category. Additive only, no data loss. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE categories ADD COLUMN colorHex INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE categories ADD COLUMN iconKey TEXT NOT NULL DEFAULT 'dots'")
        db.execSQL("ALTER TABLE categories ADD COLUMN isArchived INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE categories ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN lastExpenseCategoryId INTEGER NOT NULL DEFAULT 0")
    }
}

/** v2 -> v3: budgets + payment methods tables, txn payment fields, settings theme/date/language. Additive only. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `budgets` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `categoryId` INTEGER NOT NULL, `amountPaise` INTEGER NOT NULL)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `payment_methods` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `name` TEXT NOT NULL, `iconKey` TEXT NOT NULL, `colorHex` INTEGER NOT NULL, `isArchived` INTEGER NOT NULL, `sortOrder` INTEGER NOT NULL)")
        db.execSQL("ALTER TABLE transactions ADD COLUMN paymentMethodId INTEGER")
        db.execSQL("ALTER TABLE transactions ADD COLUMN paymentMethodName TEXT NOT NULL DEFAULT ''")
        db.execSQL("ALTER TABLE settings ADD COLUMN lastExpensePaymentMethodId INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE settings ADD COLUMN themeMode TEXT NOT NULL DEFAULT 'SYSTEM'")
        db.execSQL("ALTER TABLE settings ADD COLUMN dateFormat TEXT NOT NULL DEFAULT 'DMY_TEXT'")
        db.execSQL("ALTER TABLE settings ADD COLUMN firstDayOfWeek INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE settings ADD COLUMN language TEXT NOT NULL DEFAULT 'en'")
    }
}

@Database(
    entities = [Account::class, Category::class, Txn::class, Bill::class, Settings::class, LimitSnapshot::class, Budget::class, PaymentMethod::class],
    version = 3,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun txnDao(): TxnDao
    abstract fun billDao(): BillDao
    abstract fun settingsDao(): SettingsDao
    abstract fun snapshotDao(): SnapshotDao
    abstract fun budgetDao(): BudgetDao
    abstract fun paymentMethodDao(): PaymentMethodDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "spendwise.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3)
                .build().also { INSTANCE = it }
        }
    }
}

// ---------------- Repository / ledger math ----------------

class Repository(private val db: AppDatabase) {

    val accounts = db.accountDao()
    val categories = db.categoryDao()
    val txns = db.txnDao()
    val bills = db.billDao()
    val settingsDao = db.settingsDao()
    val snapshots = db.snapshotDao()
    val budgets = db.budgetDao()
    val paymentMethods = db.paymentMethodDao()

    suspend fun ensureSeeded() {
        if (db.settingsDao().get() == null) {
            db.settingsDao().upsert(Settings())
        }
        if (db.categoryDao().count() == 0) {
            val expense = listOf("Food & Dining", "Groceries", "Travel", "Shopping", "Entertainment", "Health", "Education", "Other")
            expense.forEach { db.categoryDao().insert(Category(name = it, kind = CategoryKind.EXPENSE.name)) }
            listOf("Salary", "Other income").forEach {
                db.categoryDao().insert(Category(name = it, kind = CategoryKind.INCOME.name))
            }
        }
        // Insert any missing default expense categories; backfill color/icon on known names.
        val existingExpense = db.categoryDao().getAll().filter { it.kind == CategoryKind.EXPENSE.name }
        CategoryDefaults.LIST.forEachIndexed { idx, def ->
            val match = existingExpense.firstOrNull { it.name == def.name }
            if (match == null) {
                db.categoryDao().insert(
                    Category(name = def.name, kind = CategoryKind.EXPENSE.name,
                        colorHex = def.colorHex, iconKey = def.iconKey, sortOrder = idx)
                )
            } else if (match.colorHex == 0L && match.iconKey == "dots") {
                db.categoryDao().update(match.copy(colorHex = def.colorHex, iconKey = def.iconKey, sortOrder = idx))
            }
        }
        // Default income categories (insert only if missing by name).
        val existingIncome = db.categoryDao().getAll().filter { it.kind == CategoryKind.INCOME.name }
        CategoryDefaults.INCOME_LIST.forEachIndexed { idx, def ->
            if (existingIncome.none { it.name == def.name }) {
                db.categoryDao().insert(
                    Category(name = def.name, kind = CategoryKind.INCOME.name,
                        colorHex = def.colorHex, iconKey = def.iconKey, sortOrder = idx)
                )
            }
        }
        // Default payment methods (insert only if missing by name).
        val existingMethods = db.paymentMethodDao().getAll()
        PaymentDefaults.LIST.forEachIndexed { idx, def ->
            if (existingMethods.none { it.name == def.name }) {
                db.paymentMethodDao().insert(
                    PaymentMethod(name = def.name, iconKey = def.iconKey, colorHex = def.colorHex, sortOrder = idx)
                )
            }
        }
    }

    /** Replaces all user data with a validated backup, preserving ids. Caller must confirm with the user first. */
    suspend fun restoreAll(parsed: ParsedBackup) {
        db.withTransaction {
            db.txnDao().deleteAll()
            db.budgetDao().deleteAll()
            db.accountDao().deleteAll()
            db.categoryDao().deleteAll()
            db.paymentMethodDao().deleteAll()
            db.billDao().deleteAll()
            db.snapshotDao().deleteAll()
            if (parsed.accounts.isNotEmpty()) db.accountDao().insertAll(parsed.accounts)
            if (parsed.categories.isNotEmpty()) db.categoryDao().insertAll(parsed.categories)
            if (parsed.txns.isNotEmpty()) db.txnDao().insertAll(parsed.txns)
            if (parsed.budgets.isNotEmpty()) db.budgetDao().insertAll(parsed.budgets)
            if (parsed.paymentMethods.isNotEmpty()) db.paymentMethodDao().insertAll(parsed.paymentMethods)
            val cur = db.settingsDao().get() ?: Settings()
            db.settingsDao().upsert(
                cur.copy(
                    setupDone = parsed.accounts.isNotEmpty(),
                    themeMode = parsed.themeMode ?: cur.themeMode,
                    dateFormat = parsed.dateFormat ?: cur.dateFormat,
                    firstDayOfWeek = parsed.firstDayOfWeek ?: cur.firstDayOfWeek,
                    language = parsed.language ?: cur.language
                )
            )
        }
    }

    /** Deletes all user data and re-seeds defaults. Caller must confirm with the user first. */
    suspend fun clearAllData() {
        db.withTransaction {
            db.txnDao().deleteAll()
            db.budgetDao().deleteAll()
            db.accountDao().deleteAll()
            db.categoryDao().deleteAll()
            db.paymentMethodDao().deleteAll()
            db.billDao().deleteAll()
            db.snapshotDao().deleteAll()
            db.settingsDao().upsert(Settings())
        }
        ensureSeeded()
    }

    /** Ledger-derived balances. ADJUSTMENT amount is signed. Hidden accounts still get a balance. */
    fun balances(accounts: List<Account>, txns: List<Txn>): Map<Long, Long> {
        val result = accounts.associate { it.id to it.openingPaise }.toMutableMap()
        for (t in txns) {
            when (t.txnType) {
                TxnType.INCOME -> result[t.accountId]?.let { result[t.accountId] = it + t.amountPaise }
                TxnType.EXPENSE, TxnType.BILL_PAYMENT ->
                    result[t.accountId]?.let { result[t.accountId] = it - t.amountPaise }
                TxnType.TRANSFER -> {
                    result[t.accountId]?.let { result[t.accountId] = it - t.amountPaise }
                    t.toAccountId?.let { to -> result[to]?.let { result[to] = it + t.amountPaise } }
                }
                TxnType.ADJUSTMENT ->
                    result[t.accountId]?.let { result[t.accountId] = it + t.amountPaise }
            }
        }
        return result
    }

    /** Net moved into savings accounts since [periodStart] (corrections excluded). */
    fun savingsMovedNet(txns: List<Txn>, accountsById: Map<Long, Account>, periodStart: LocalDate): Long {
        var moved = 0L
        for (t in txns) {
            if (t.date.isBefore(periodStart)) continue
            when (t.txnType) {
                TxnType.TRANSFER -> {
                    if (t.toAccountId?.let { accountsById[it]?.isSavings == true } == true) moved += t.amountPaise
                    if (accountsById[t.accountId]?.isSavings == true) moved -= t.amountPaise
                }
                TxnType.INCOME -> if (accountsById[t.accountId]?.isSavings == true) moved += t.amountPaise
                TxnType.EXPENSE, TxnType.BILL_PAYMENT ->
                    if (accountsById[t.accountId]?.isSavings == true) moved -= t.amountPaise
                TxnType.ADJUSTMENT -> Unit
            }
        }
        return moved
    }

    fun savingsStillToMove(
        settings: Settings, accounts: List<Account>, txns: List<Txn>, today: LocalDate
    ): Long {
        val byId = accounts.associateBy { it.id }
        val periodStart = DailyLimit.latestPaydayOnOrBefore(today, settings.paydayDay)
        val moved = savingsMovedNet(txns, byId, periodStart)
        return DailyLimit.savingsStillToMove(settings.savingsTargetPaise, moved)
    }

    fun reservedBills(bills: List<Bill>, settings: Settings, today: LocalDate): Long =
        DailyLimit.reservedBillsPaise(
            bills.filter { it.active }.map { it.nextDue to it.amountPaise },
            today, settings.paydayDay
        )

    /** Live money-left from current balances (used for new snapshots and recalculations). */
    fun moneyLeftNow(
        accounts: List<Account>, txns: List<Txn>, bills: List<Bill>, settings: Settings, today: LocalDate
    ): Long {
        val bal = balances(accounts, txns)
        val visible = accounts.filter { !it.isHidden }
        val nonSavings = visible.filter { !it.isSavings }.sumOf { bal[it.id] ?: 0L }
        return DailyLimit.moneyLeftPaise(
            nonSavingsBalancesPaise = nonSavings,
            savingsStillToMovePaise = savingsStillToMove(settings, accounts, txns, today),
            reservedBillsPaise = reservedBills(bills, settings, today)
        )
    }

    fun spentTodayNonBill(txns: List<Txn>, today: LocalDate): Long =
        txns.filter { it.txnType == TxnType.EXPENSE && it.date == today }.sumOf { it.amountPaise }

    fun pendingPayday(settings: Settings, today: LocalDate): LocalDate? {
        val latest = DailyLimit.latestPaydayOnOrBefore(today, settings.paydayDay)
        return if (latest.toEpochDay() > settings.lastConfirmedPaydayEpochDay) latest else null
    }

    /** Returns today's snapshot, creating it from current balances if missing. */
    suspend fun ensureTodaySnapshot(
        accounts: List<Account>, txns: List<Txn>, bills: List<Bill>, settings: Settings, today: LocalDate
    ): LimitSnapshot {
        val existing = db.snapshotDao().get(today.toEpochDay())
        if (existing != null) return existing
        val base = moneyLeftNow(accounts, txns, bills, settings, today)
        val days = DailyLimit.daysInclusive(today, DailyLimit.nextPaydayStrictlyAfter(today, settings.paydayDay))
        val snap = LimitSnapshot(
            dateEpochDay = today.toEpochDay(),
            baseMoneyLeftPaise = base,
            daysRemainingInclusive = days,
            limitPaise = DailyLimit.dailyLimitPaise(base, days)
        )
        db.snapshotDao().upsert(snap)
        return snap
    }

    /**
     * Recalculate today's limit immediately (salary confirmation / balance correction).
     * Base is recomputed from current money-left plus today's non-bill spending, so
     * today's expenses are not double-counted.
     */
    suspend fun recalculateTodaySnapshot(
        accounts: List<Account>, txns: List<Txn>, bills: List<Bill>, settings: Settings, today: LocalDate
    ): LimitSnapshot {
        val base = moneyLeftNow(accounts, txns, bills, settings, today) + spentTodayNonBill(txns, today)
        val days = DailyLimit.daysInclusive(today, DailyLimit.nextPaydayStrictlyAfter(today, settings.paydayDay))
        val snap = LimitSnapshot(
            dateEpochDay = today.toEpochDay(),
            baseMoneyLeftPaise = base,
            daysRemainingInclusive = days,
            limitPaise = DailyLimit.dailyLimitPaise(base, days)
        )
        db.snapshotDao().upsert(snap)
        return snap
    }
}
