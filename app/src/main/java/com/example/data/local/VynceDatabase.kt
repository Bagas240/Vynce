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
        DebtRecordEntity::class,
        NotificationEntity::class,
        UserProfileEntity::class,
        AppSettingsEntity::class
    ],
    version = 6,
    exportSchema = false
)
abstract class VynceDatabase : RoomDatabase() {
    abstract fun vynceDao(): VynceDao

    companion object {
        @Volatile
        private var instance: VynceDatabase? = null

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
                    .addMigrations(MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6)
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
