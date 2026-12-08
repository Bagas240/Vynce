package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VynceDao {
    @Query("SELECT * FROM wallet_cards ORDER BY sortOrder ASC")
    fun observeCards(): Flow<List<WalletCardEntity>>

    @Query("SELECT * FROM wallet_cards ORDER BY sortOrder ASC")
    suspend fun getCardsOnce(): List<WalletCardEntity>

    @Query("SELECT COUNT(*) FROM wallet_cards")
    suspend fun getCardCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCard(card: WalletCardEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCards(cards: List<WalletCardEntity>)

    @Query("DELETE FROM wallet_cards WHERE id = :id")
    suspend fun deleteCardById(id: String)

    @Query("DELETE FROM wallet_cards")
    suspend fun clearCards()

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC")
    fun observeTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY createdAt DESC")
    suspend fun getTransactionsOnce(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: String): TransactionEntity?

    @Query("SELECT * FROM transactions WHERE cardId = :cardId ORDER BY createdAt DESC LIMIT 10")
    suspend fun getRecentTransactionsForCard(cardId: String): List<TransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransaction(tx: TransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTransactions(txs: List<TransactionEntity>)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: String)

    @Query("DELETE FROM transactions")
    suspend fun clearTransactions()

    @Query("SELECT * FROM saving_pots ORDER BY sortOrder ASC, createdAt DESC")
    fun observePots(): Flow<List<SavingPotEntity>>

    @Query("SELECT * FROM saving_pots ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getPotsOnce(): List<SavingPotEntity>

    @Query("SELECT COUNT(*) FROM saving_pots")
    suspend fun getPotCount(): Int

    @Query("SELECT * FROM saving_pots WHERE id = :id LIMIT 1")
    suspend fun getPotById(id: String): SavingPotEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPot(pot: SavingPotEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPots(pots: List<SavingPotEntity>)

    @Query("DELETE FROM saving_pots WHERE id = :id")
    suspend fun deletePotById(id: String)

    @Query("DELETE FROM saving_pots")
    suspend fun clearPots()

    @Query("SELECT * FROM pot_transactions ORDER BY createdAt DESC")
    fun observePotTransactions(): Flow<List<PotTransactionEntity>>

    @Query("SELECT * FROM pot_transactions ORDER BY createdAt DESC")
    suspend fun getPotTransactionsOnce(): List<PotTransactionEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPotTransaction(tx: PotTransactionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertPotTransactions(txs: List<PotTransactionEntity>)

    @Query("DELETE FROM pot_transactions WHERE potId = :potId")
    suspend fun deletePotTransactionsForPot(potId: String)

    @Query("DELETE FROM pot_transactions")
    suspend fun clearPotTransactions()

    @Query("SELECT * FROM debt_records ORDER BY createdAt DESC")
    fun observeDebts(): Flow<List<DebtRecordEntity>>

    @Query("SELECT * FROM debt_records WHERE id = :id LIMIT 1")
    suspend fun getDebtById(id: String): DebtRecordEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebt(debt: DebtRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertDebts(debts: List<DebtRecordEntity>)

    @Query("DELETE FROM debt_records WHERE id = :id")
    suspend fun deleteDebtById(id: String)

    @Query("DELETE FROM debt_records")
    suspend fun clearDebts()

    @Query("SELECT * FROM notifications ORDER BY createdAt DESC")
    fun observeNotifications(): Flow<List<NotificationEntity>>

    @Query("SELECT * FROM notifications WHERE id = :id LIMIT 1")
    suspend fun getNotificationById(id: String): NotificationEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotifications(notifications: List<NotificationEntity>)

    @Query("UPDATE notifications SET read = 1")
    suspend fun markAllNotificationsRead()

    @Query("UPDATE notifications SET read = 1 WHERE id = :id")
    suspend fun markNotificationRead(id: String)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteNotificationById(id: String)

    @Query("DELETE FROM notifications")
    suspend fun clearNotifications()

    @Query("SELECT * FROM custom_categories ORDER BY createdAt ASC")
    fun observeCustomCategories(): Flow<List<CustomCategoryEntity>>

    @Query("SELECT * FROM custom_categories ORDER BY createdAt ASC")
    suspend fun getCustomCategoriesOnce(): List<CustomCategoryEntity>

    @Query("SELECT * FROM custom_categories WHERE id = :id LIMIT 1")
    suspend fun getCustomCategoryById(id: String): CustomCategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCategory(category: CustomCategoryEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCustomCategories(categories: List<CustomCategoryEntity>)

    @Query("DELETE FROM custom_categories WHERE id = :id")
    suspend fun deleteCustomCategoryById(id: String)

    @Query("DELETE FROM custom_categories")
    suspend fun clearCustomCategories()

    @Query("SELECT * FROM user_profile WHERE id = 1")
    fun observeProfile(): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profile WHERE id = 1 LIMIT 1")
    suspend fun getProfileOnce(): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("SELECT * FROM app_settings WHERE id = 1")
    fun observeSettings(): Flow<AppSettingsEntity?>

    @Query("SELECT * FROM app_settings WHERE id = 1 LIMIT 1")
    suspend fun getSettingsOnce(): AppSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(settings: AppSettingsEntity)

    @Query("SELECT * FROM subscriptions ORDER BY sortOrder ASC, createdAt DESC")
    fun observeSubscriptions(): Flow<List<SubscriptionEntity>>

    @Query("SELECT * FROM subscriptions ORDER BY sortOrder ASC, createdAt DESC")
    suspend fun getSubscriptionsOnce(): List<SubscriptionEntity>

    @Query("SELECT * FROM subscriptions WHERE id = :id LIMIT 1")
    suspend fun getSubscriptionById(id: String): SubscriptionEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscription(subscription: SubscriptionEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSubscriptions(subscriptions: List<SubscriptionEntity>)

    @Query("DELETE FROM subscriptions WHERE id = :id")
    suspend fun deleteSubscriptionById(id: String)

    @Query("DELETE FROM subscriptions")
    suspend fun clearSubscriptions()
}
