package com.akheeyy.spendwise.data

import android.content.Context
import androidx.room.*
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.akheeyy.spendwise.domain.CategoryDefaults
import com.akheeyy.spendwise.domain.DailyLimit
import kotlinx.coroutines.flow.Flow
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
    val lastExpenseCategoryId: Long = 0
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
    @Update suspend fun update(a: Account)
    @Delete suspend fun delete(a: Account)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name")
    fun observeAll(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY name") suspend fun getAll(): List<Category>

    @Query("SELECT COUNT(*) FROM categories") suspend fun count(): Int
    @Insert suspend fun insert(c: Category): Long
    @Update suspend fun update(c: Category)
    @Delete suspend fun delete(c: Category)
}

@Dao
interface TxnDao {
    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, createdAt DESC, id DESC")
    fun observeAll(): Flow<List<Txn>>

    @Query("SELECT * FROM transactions ORDER BY dateEpochDay DESC, createdAt DESC, id DESC")
    suspend fun getAll(): List<Txn>

    @Query("SELECT * FROM transactions WHERE id = :id") suspend fun getById(id: Long): Txn?
    @Insert suspend fun insert(t: Txn): Long
    @Update suspend fun update(t: Txn)
    @Delete suspend fun delete(t: Txn)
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
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1") fun observe(): Flow<Settings?>
    @Query("SELECT * FROM settings WHERE id = 1") suspend fun get(): Settings?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: Settings)
}

@Dao
interface SnapshotDao {
    @Query("SELECT * FROM limit_snapshots WHERE dateEpochDay = :day") suspend fun get(day: Long): LimitSnapshot?
    @Insert(onConflict = OnConflictStrategy.REPLACE) suspend fun upsert(s: LimitSnapshot)
    @Query("DELETE FROM limit_snapshots WHERE dateEpochDay = :day") suspend fun delete(day: Long)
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

@Database(
    entities = [Account::class, Category::class, Txn::class, Bill::class, Settings::class, LimitSnapshot::class],
    version = 2,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun categoryDao(): CategoryDao
    abstract fun txnDao(): TxnDao
    abstract fun billDao(): BillDao
    abstract fun settingsDao(): SettingsDao
    abstract fun snapshotDao(): SnapshotDao

    companion object {
        @Volatile private var INSTANCE: AppDatabase? = null
        fun get(context: Context): AppDatabase = INSTANCE ?: synchronized(this) {
            Room.databaseBuilder(context.applicationContext, AppDatabase::class.java, "spendwise.db")
                .addMigrations(MIGRATION_1_2)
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
