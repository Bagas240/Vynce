package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.model.AppSettings

@Database(
    entities = [
        WalletCardEntity::class,
        TransactionEntity::class,
        SavingPotEntity::class,
        PotTransactionEntity::class,
        DebtRecordEntity::class,
        NotificationEntity::class,
        CustomCategoryEntity::class,
        UserProfileEntity::class,
        AppSettingsEntity::class,
        SubscriptionEntity::class
    ],
    version = 11,
    exportSchema = false
)
abstract class VynceDatabase : RoomDatabase() {
    abstract fun vynceDao(): VynceDao

    companion object {
        @Volatile
        private var instance: VynceDatabase? = null

        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS subscriptions (
                        id TEXT NOT NULL PRIMARY KEY,
                        createdAt INTEGER NOT NULL,
                        sortOrder INTEGER NOT NULL DEFAULT 0,
                        name TEXT NOT NULL,
                        brandKey TEXT NOT NULL,
                        planLabel TEXT NOT NULL,
                        amount REAL NOT NULL,
                        cycle TEXT NOT NULL,
                        subscribedDate TEXT NOT NULL,
                        expiryDate TEXT NOT NULL,
                        walletCardId TEXT NOT NULL,
                        color TEXT NOT NULL,
                        autoRenew INTEGER NOT NULL DEFAULT 1,
                        active INTEGER NOT NULL DEFAULT 1,
                        notes TEXT NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_subscriptions_sortOrder ON subscriptions(sortOrder)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_subscriptions_expiryDate ON subscriptions(expiryDate)"
                )
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE user_profile ADD COLUMN lastStreakTxAtMillis INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE saving_pots ADD COLUMN sortOrder INTEGER NOT NULL DEFAULT 0"
                )
                db.execSQL(
                    "ALTER TABLE saving_pots ADD COLUMN autoSaveSourceCardId TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    "ALTER TABLE saving_pots ADD COLUMN lastAutoSaveYearMonth TEXT NOT NULL DEFAULT ''"
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS pot_transactions (
                        id TEXT NOT NULL PRIMARY KEY,
                        potId TEXT NOT NULL,
                        createdAt INTEGER NOT NULL,
                        amount REAL NOT NULL,
                        title TEXT NOT NULL,
                        sourceCardId TEXT NOT NULL DEFAULT '',
                        sourceLabel TEXT NOT NULL DEFAULT '',
                        isAutoSave INTEGER NOT NULL DEFAULT 0,
                        timestamp TEXT NOT NULL DEFAULT ''
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_pot_transactions_potId_createdAt ON pot_transactions(potId, createdAt)"
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS index_pot_transactions_createdAt ON pot_transactions(createdAt)"
                )
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "ALTER TABLE app_settings ADD COLUMN autoRecordReceiptScan INTEGER NOT NULL DEFAULT 1"
                )
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS index_wallet_cards_sortOrder ON wallet_cards(sortOrder)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_createdAt ON transactions(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_cardId_createdAt ON transactions(cardId, createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_transactions_toCardId ON transactions(toCardId)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_saving_pots_createdAt ON saving_pots(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_debt_records_createdAt ON debt_records(createdAt)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_notifications_createdAt ON notifications(createdAt)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE wallet_cards ADD COLUMN customColorHex TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS custom_categories (
                        id TEXT NOT NULL PRIMARY KEY,
                        kind TEXT NOT NULL,
                        name TEXT NOT NULL,
                        icon TEXT NOT NULL,
                        createdAt INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    "UPDATE app_settings SET githubRepo = 'Bagas240/Vynce' WHERE githubRepo = 'Bagas240/hhhhhhhhhhhhhhh' OR githubRepo = ''"
                )
                db.execSQL("UPDATE wallet_cards SET category = 'E-Money' WHERE category = 'E-Money NFC'")
                db.execSQL("UPDATE wallet_cards SET title = 'E-Money' WHERE title = 'E-Money NFC'")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE wallet_cards ADD COLUMN customImagePath TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE wallet_cards ADD COLUMN nfcUidHex TEXT NOT NULL DEFAULT ''")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE notifications ADD COLUMN actionUrl TEXT")
                db.execSQL("ALTER TABLE notifications ADD COLUMN actionLabel TEXT")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS app_settings_new (
                        id INTEGER NOT NULL PRIMARY KEY,
                        theme TEXT NOT NULL,
                        primaryCurrency TEXT NOT NULL,
                        transactionAlerts INTEGER NOT NULL,
                        weeklyDigest INTEGER NOT NULL,
                        debtSavingsReminders INTEGER NOT NULL,
                        privacyMode INTEGER NOT NULL,
                        hapticFeedback INTEGER NOT NULL,
                        autoCheckUpdates INTEGER NOT NULL,
                        githubRepo TEXT NOT NULL,
                        lastUpdateCheckMs INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    INSERT INTO app_settings_new (
                        id, theme, primaryCurrency, transactionAlerts,
                        weeklyDigest, debtSavingsReminders, privacyMode, hapticFeedback,
                        autoCheckUpdates, githubRepo, lastUpdateCheckMs
                    )
                    SELECT
                        id, theme, primaryCurrency, transactionAlerts,
                        weeklyDigest, debtSavingsReminders, privacyMode, hapticFeedback,
                        1, '${AppSettings.DEFAULT_GITHUB_REPO}', 0
                    FROM app_settings
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE app_settings")
                db.execSQL("ALTER TABLE app_settings_new RENAME TO app_settings")
            }
        }

        fun getInstance(context: Context): VynceDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    VynceDatabase::class.java,
                    "vynce.db"
                )
                    .addMigrations(
                        MIGRATION_3_4,
                        MIGRATION_4_5,
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11
                    )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
