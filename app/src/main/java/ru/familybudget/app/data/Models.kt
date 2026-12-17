package ru.familybudget.app.data

import android.content.Context
import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Entity
import androidx.room.Index
import androidx.room.OnConflictStrategy
import androidx.room.Insert
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.flow.Flow
import java.util.UUID

/** Типы операций совпадают с теми, что использует Google-таблица. */
object OpType {
    const val EXPENSE = "Расход"
    const val INCOME = "Доход"
    const val TRANSFER = "Перевод"
    val all = listOf(EXPENSE, INCOME, TRANSFER)
}

@Entity(
    tableName = "categories",
    indices = [Index(value = ["name"], unique = true)]
)
data class Category(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val isIncome: Boolean = false,
    /** Месячный лимит в копейках (0 = без лимита). Только для расходов. */
    val limitCents: Long = 0
)

@Entity(
    tableName = "accounts",
    indices = [Index(value = ["name"], unique = true)]
)
data class Account(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    @ColumnInfo(collate = ColumnInfo.NOCASE) val name: String,
    val initialCents: Long = 0
)

/** Обязательный ежемесячный платёж (аренда, связь, интернет...). endDay > day задаёт окно оплаты (например, с 5 по 10 число). */
@Entity(tableName = "mandatory")
data class Mandatory(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val day: Int = 1,
    val amountCents: Long,
    val category: String = "",
    val endDay: Int = 0
)

/** План расходов на конкретный месяц: сколько запланировано на категорию. ym в формате «2026-11». */
@Entity(tableName = "plans", indices = [Index(value = ["ym", "category"], unique = true)])
data class PlanItem(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ym: String,
    val category: String,
    val amountCents: Long
)

/** Вклад или накопительный счёт. principalCents — сумма на момент baselineYm (месяц «ГГГГ-ММ»). */
@Entity(tableName = "deposits")
data class Deposit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val kind: String = "Вклад",
    val principalCents: Long,
    val baselineYm: String,
    val ratePercent: Double,
    /** 0 — ставка годовая, 1 — ставка в месяц. */
    val ratePeriod: Int = 0,
    /** true — проценты прибавляются к сумме и сами приносят проценты. */
    val compound: Boolean = true,
    /** День месяца (1–31), когда начисляются проценты по вкладу/счёту. */
    val payoutDay: Int = 1
)

/** Проценты, пришедшие по вкладу за месяц. manual = true, если сумму поправил человек. */
@Entity(tableName = "interest_entries", indices = [Index(value = ["depositId", "ym"], unique = true)])
data class InterestEntry(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val depositId: Long,
    val ym: String,
    val amountCents: Long,
    val manual: Boolean = false
)

@Entity(
    tableName = "operations",
    indices = [
        Index("date"),
        Index(value = ["uid"], unique = true),
        Index("mandatoryId"),
        Index("synced"),
        Index(value = ["deleted", "date"]),
        Index(value = ["mandatoryId", "deleted", "date"])
    ]
)
data class Operation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val uid: String = UUID.randomUUID().toString(),
    /** День в формате LocalDate.toEpochDay(). */
    val date: Long,
    val amountCents: Long,
    val type: String,
    val category: String,
    val comment: String = "",
    val person: String = "",
    /** Счёт операции; для перевода — счёт-отправитель. */
    val account: String = "",
    /** Только для перевода — счёт-получатель. */
    val destAccount: String = "",
    /** Если операция создана галочкой «обязательный платёж». */
    val mandatoryId: Long? = null,
    val synced: Boolean = false,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val deleted: Boolean = false
)

@Dao
interface BudgetDao {
    // --- операции
    @Query("SELECT * FROM operations WHERE deleted = 0 ORDER BY date DESC, id DESC")
    fun operations(): Flow<List<Operation>>

    @Insert
    suspend fun insertOperation(op: Operation): Long

    @Update
    suspend fun updateOperation(op: Operation)

    @Delete
    suspend fun deleteOperation(op: Operation)

    @Query("SELECT COUNT(*) FROM operations WHERE synced = 0")
    fun unsyncedCount(): Flow<Int>

    @Query("SELECT * FROM operations WHERE id = :id LIMIT 1")
    suspend fun operationById(id: Long): Operation?

    @Query("SELECT * FROM operations WHERE uid = :uid LIMIT 1")
    suspend fun operationByUid(uid: String): Operation?

    @Query("UPDATE operations SET deleted = 1, synced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun softDeleteOperation(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE operations SET deleted = 1, synced = 0, updatedAt = :updatedAt WHERE id = :id AND deleted = 0")
    suspend fun softDeleteOperationIfActive(id: Long, updatedAt: Long = System.currentTimeMillis()): Int

    @Query("UPDATE operations SET deleted = 0, synced = 0, updatedAt = :updatedAt WHERE id = :id")
    suspend fun restoreOperation(id: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE operations SET deleted = 0, synced = 0, updatedAt = :updatedAt WHERE id = :id AND deleted = 1")
    suspend fun restoreOperationIfDeleted(id: Long, updatedAt: Long = System.currentTimeMillis()): Int

    @Query("SELECT * FROM operations WHERE synced = 0 ORDER BY date, id")
    suspend fun unsynced(): List<Operation>

    @Query("SELECT * FROM operations WHERE deleted = 0")
    suspend fun operationsOnce(): List<Operation>

    @Query("SELECT * FROM operations")
    suspend fun allOperationsIncludingDeleted(): List<Operation>

    /** Операции по списку uid (для pull: не грузим всю таблицу в память). */
    @Query("SELECT * FROM operations WHERE uid IN (:uids)")
    suspend fun operationsByUids(uids: List<String>): List<Operation>

    @Query("UPDATE operations SET synced = 1 WHERE id = :id")
    suspend fun markSynced(id: Long)

    @Query("UPDATE operations SET synced = 1 WHERE id = :id AND updatedAt = :expectedUpdatedAt AND deleted = 0")
    suspend fun markSyncedIfUnchanged(id: Long, expectedUpdatedAt: Long): Int

    @Query("DELETE FROM operations WHERE id = :id AND updatedAt = :expectedUpdatedAt AND deleted = 1")
    suspend fun hardDeleteIfUnchanged(id: Long, expectedUpdatedAt: Long): Int

    @Query("UPDATE operations SET synced = 1 WHERE id IN (:ids)")
    suspend fun markSyncedBatch(ids: List<Long>)

    @Query("UPDATE operations SET synced = 0 WHERE deleted = 0")
    suspend fun markAllUnsynced()

    @Query("SELECT * FROM operations WHERE mandatoryId = :mandatoryId AND deleted = 0 AND date >= :fromDay AND date <= :toDay")
    suspend fun findMandatoryOperationsInRange(mandatoryId: Long, fromDay: Long, toDay: Long): List<Operation>

    @Query("UPDATE operations SET deleted = 1, synced = 0, updatedAt = :updatedAt WHERE mandatoryId = :mandatoryId AND deleted = 0 AND date >= :fromDay AND date <= :toDay")
    suspend fun softDeleteMandatoryInRange(mandatoryId: Long, fromDay: Long, toDay: Long, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE operations SET category = :newName, synced = 0, updatedAt = :updatedAt WHERE category = :oldName")
    suspend fun renameCategoryInOperations(oldName: String, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE mandatory SET category = :newName WHERE category = :oldName")
    suspend fun renameCategoryInMandatory(oldName: String, newName: String)

    @Query("UPDATE operations SET account = :newName, synced = 0, updatedAt = :updatedAt WHERE account = :oldName")
    suspend fun renameAccountInOperations(oldName: String, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("UPDATE operations SET destAccount = :newName, synced = 0, updatedAt = :updatedAt WHERE destAccount = :oldName")
    suspend fun renameDestAccountInOperations(oldName: String, newName: String, updatedAt: Long = System.currentTimeMillis())

    @Query("DELETE FROM operations")
    suspend fun clearOperations()

    @Query("DELETE FROM categories")
    suspend fun clearCategories()

    @Query("DELETE FROM accounts")
    suspend fun clearAccounts()

    @Query("DELETE FROM mandatory")
    suspend fun clearMandatory()

    // --- планы по месяцам
    @Query("SELECT * FROM plans")
    fun plans(): Flow<List<PlanItem>>

    @Query("SELECT * FROM plans")
    suspend fun plansOnce(): List<PlanItem>

    @Query("DELETE FROM plans WHERE ym = :ym")
    suspend fun clearPlan(ym: String)

    @Query("DELETE FROM plans WHERE category = :category")
    suspend fun deletePlanCategory(category: String)

    @Query("DELETE FROM plans")
    suspend fun clearAllPlans()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlans(list: List<PlanItem>)

    @Query("DELETE FROM plans WHERE category = :oldName AND EXISTS (SELECT 1 FROM plans p2 WHERE p2.ym = plans.ym AND p2.category = :newName)")
    suspend fun deleteConflictingPlans(oldName: String, newName: String)

    @Query("UPDATE plans SET category = :newName WHERE category = :oldName")
    suspend fun renameCategoryInPlans(oldName: String, newName: String)

    @Query("DELETE FROM plans WHERE ym = :ym AND category = :category")
    suspend fun deletePlanItem(ym: String, category: String)

    // --- вклады и проценты
    @Query("SELECT * FROM deposits ORDER BY id")
    fun deposits(): Flow<List<Deposit>>

    @Query("SELECT * FROM deposits ORDER BY id")
    suspend fun depositsOnce(): List<Deposit>

    @Query("SELECT * FROM deposits WHERE id = :id LIMIT 1")
    suspend fun depositById(id: Long): Deposit?

    @Insert
    suspend fun insertDeposit(d: Deposit): Long

    @Update
    suspend fun updateDeposit(d: Deposit)

    @Delete
    suspend fun deleteDeposit(d: Deposit)

    @Query("DELETE FROM deposits")
    suspend fun clearDeposits()

    @Query("SELECT * FROM interest_entries ORDER BY ym")
    fun interest(): Flow<List<InterestEntry>>

    @Query("SELECT * FROM interest_entries ORDER BY ym")
    suspend fun interestOnce(): List<InterestEntry>

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertInterest(list: List<InterestEntry>)

    @Update
    suspend fun updateInterest(e: InterestEntry)

    @Query("DELETE FROM interest_entries WHERE depositId = :depositId")
    suspend fun clearInterest(depositId: Long)

    @Query("DELETE FROM interest_entries WHERE depositId = :depositId AND manual = 0")
    suspend fun clearAutoInterest(depositId: Long)

    @Query("DELETE FROM interest_entries WHERE depositId = :depositId AND manual = 0 AND ym > :baselineYm")
    suspend fun clearAutoInterestAfter(depositId: Long, baselineYm: String)

    @Query("DELETE FROM interest_entries")
    suspend fun clearAllInterest()

    // --- категории
    @Query("SELECT * FROM categories ORDER BY id")
    fun categories(): Flow<List<Category>>

    @Query("SELECT * FROM categories ORDER BY id")
    suspend fun categoriesOnce(): List<Category>

    @Query("SELECT * FROM mandatory ORDER BY id")
    suspend fun mandatoryOnce(): List<Mandatory>

    @Query("SELECT * FROM accounts ORDER BY id")
    suspend fun accountsOnce(): List<Account>

    @Query("SELECT COUNT(*) FROM categories")
    suspend fun categoryCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategory(c: Category): Long

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertCategories(list: List<Category>)

    @Update
    suspend fun updateCategory(c: Category)

    @Delete
    suspend fun deleteCategory(c: Category)

    // --- счета
    @Query("SELECT * FROM accounts ORDER BY id")
    fun accounts(): Flow<List<Account>>

    @Query("SELECT COUNT(*) FROM accounts")
    suspend fun accountCount(): Int

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertAccount(a: Account): Long

    @Update
    suspend fun updateAccount(a: Account)

    @Delete
    suspend fun deleteAccount(a: Account)

    // --- обязательные платежи
    @Query("SELECT * FROM mandatory ORDER BY day, id")
    fun mandatory(): Flow<List<Mandatory>>

    @Insert
    suspend fun insertMandatory(m: Mandatory): Long

    @Update
    suspend fun updateMandatory(m: Mandatory)

    @Delete
    suspend fun deleteMandatory(m: Mandatory)
}

@Database(
    entities = [
        Category::class, Account::class, Mandatory::class, Operation::class, PlanItem::class,
        Deposit::class, InterestEntry::class
    ],
    version = 7,
    exportSchema = true
)
abstract class BudgetDb : RoomDatabase() {
    abstract fun dao(): BudgetDao

    companion object {
        @Volatile
        private var instance: BudgetDb? = null

        fun get(context: Context): BudgetDb =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext, BudgetDb::class.java, "budget.db"
                ).addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7)
                    .build().also { instance = it }
            }
    }
}

/** Версия 1 → 2: добавлена таблица планов по месяцам. Данные пользователя не затрагиваются. */
val MIGRATION_1_2 = object : Migration(1, 2) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `plans` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`ym` TEXT NOT NULL, `category` TEXT NOT NULL, `amountCents` INTEGER NOT NULL)"
        )
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_plans_ym_category` ON `plans` (`ym`, `category`)")
    }
}

/** Версия 2 → 3: вклады и начисленные проценты. */
val MIGRATION_2_3 = object : Migration(2, 3) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `deposits` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL, `kind` TEXT NOT NULL, `principalCents` INTEGER NOT NULL, " +
                "`baselineYm` TEXT NOT NULL, `ratePercent` REAL NOT NULL, `ratePeriod` INTEGER NOT NULL, " +
                "`compound` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `interest_entries` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`depositId` INTEGER NOT NULL, `ym` TEXT NOT NULL, `amountCents` INTEGER NOT NULL, " +
                "`manual` INTEGER NOT NULL)"
        )
        db.execSQL(
            "CREATE UNIQUE INDEX IF NOT EXISTS `index_interest_entries_depositId_ym` " +
                "ON `interest_entries` (`depositId`, `ym`)"
        )
    }
}

/** Версия 3 → 4: окно дат оплаты (endDay) для обязательных платежей. */
val MIGRATION_3_4 = object : Migration(3, 4) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `mandatory` ADD COLUMN `endDay` INTEGER NOT NULL DEFAULT 0")
    }
}

/**
 * Версия 4 → 5:
 * - Operation: createdAt, updatedAt, deleted (tombstone) + индексы mandatoryId и synced;
 * - Очистка устаревших имён категорий («Коммуналка», «Развлечения и досуг»);
 * - Дедупликация categories и accounts без учёта регистра + уникальные индексы COLLATE NOCASE.
 */
val MIGRATION_4_5 = object : Migration(4, 5) {
    override fun migrate(db: SupportSQLiteDatabase) {
        // 1. Новые колонки и индексы в operations
        db.execSQL("ALTER TABLE `operations` ADD COLUMN `createdAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `operations` ADD COLUMN `updatedAt` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE `operations` ADD COLUMN `deleted` INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_operations_mandatoryId` ON `operations` (`mandatoryId`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_operations_synced` ON `operations` (`synced`)")

        // 2. Перенос устаревших имён категорий
        val renames = listOf(
            "Коммуналка" to "Коммунальные платежи",
            "Развлечения и досуг" to "Развлечения"
        )
        for ((oldName, newName) in renames) {
            db.execSQL("UPDATE `operations` SET `category` = ? WHERE `category` = ?", arrayOf(newName, oldName))
            db.execSQL("UPDATE `mandatory` SET `category` = ? WHERE `category` = ?", arrayOf(newName, oldName))
            db.execSQL("DELETE FROM `plans` WHERE `category` = ? AND EXISTS (SELECT 1 FROM `plans` p2 WHERE p2.`ym` = `plans`.`ym` AND p2.`category` = ?)", arrayOf(oldName, newName))
            db.execSQL("UPDATE `plans` SET `category` = ? WHERE `category` = ?", arrayOf(newName, oldName))
            db.execSQL("DELETE FROM `categories` WHERE `name` = ? AND EXISTS (SELECT 1 FROM `categories` c2 WHERE LOWER(c2.`name`) = LOWER(?))", arrayOf(oldName, newName))
            db.execSQL("UPDATE `categories` SET `name` = ? WHERE `name` = ?", arrayOf(newName, oldName))
        }

        // 3. Пересоздание categories с COLLATE NOCASE и уникальным индексом (дедупликация по LOWER(name))
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `categories_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL COLLATE NOCASE, " +
                "`isIncome` INTEGER NOT NULL, " +
                "`limitCents` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT OR IGNORE INTO `categories_new` (`id`, `name`, `isIncome`, `limitCents`) " +
                "SELECT MIN(`id`), `name`, `isIncome`, MAX(`limitCents`) FROM `categories` GROUP BY LOWER(`name`)"
        )
        db.execSQL("DROP TABLE `categories`")
        db.execSQL("ALTER TABLE `categories_new` RENAME TO `categories`")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_categories_name` ON `categories` (`name`)")

        // 4. Пересоздание accounts с COLLATE NOCASE и уникальным индексом (дедупликация по LOWER(name))
        db.execSQL(
            "CREATE TABLE IF NOT EXISTS `accounts_new` (" +
                "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, " +
                "`name` TEXT NOT NULL COLLATE NOCASE, " +
                "`initialCents` INTEGER NOT NULL)"
        )
        db.execSQL(
            "INSERT OR IGNORE INTO `accounts_new` (`id`, `name`, `initialCents`) " +
                "SELECT MIN(`id`), `name`, MAX(`initialCents`) FROM `accounts` GROUP BY LOWER(`name`)"
        )
        db.execSQL("DROP TABLE `accounts`")
        db.execSQL("ALTER TABLE `accounts_new` RENAME TO `accounts`")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS `index_accounts_name` ON `accounts` (`name`)")
    }
}

/** Версия 5 → 6: добавлен день начисления процентов (payoutDay) в deposits. */
val MIGRATION_5_6 = object : Migration(5, 6) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE `deposits` ADD COLUMN `payoutDay` INTEGER NOT NULL DEFAULT 1")
    }
}

/** Версия 6 → 7: составные индексы для ускорения выборок активных операций и обязательных платежей. */
val MIGRATION_6_7 = object : Migration(6, 7) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_operations_deleted_date` ON `operations` (`deleted`, `date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_operations_mandatoryId_deleted_date` ON `operations` (`mandatoryId`, `deleted`, `date`)")
    }
}
