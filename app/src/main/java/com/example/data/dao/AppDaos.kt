package com.example.data.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.example.data.entity.AdditionalChargeEntity
import com.example.data.entity.AdminAuditLogEntity
import com.example.data.entity.BidEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.EscrowEntity
import com.example.data.entity.FaqEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.NotificationEntity
import com.example.data.entity.PlatformSettingEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.RatingEntity
import com.example.data.entity.ReputationEventEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface UserDao {
    @Query("SELECT * FROM users WHERE phone = :phone LIMIT 1")
    suspend fun getUserByPhone(phone: String): UserEntity?

    @Query("SELECT * FROM users WHERE email = :email LIMIT 1")
    suspend fun getUserByEmail(email: String): UserEntity?

    @Query("SELECT * FROM users WHERE phone = :phone OR email = :email LIMIT 1")
    suspend fun getUserByPhoneOrEmail(phone: String, email: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    suspend fun getUserById(id: String): UserEntity?

    @Query("SELECT * FROM users WHERE id = :id LIMIT 1")
    fun getUserByIdFlow(id: String): Flow<UserEntity?>

    @Query("SELECT * FROM users ORDER BY createdAt DESC")
    fun getAllUsers(): Flow<List<UserEntity>>

    @Query("SELECT * FROM users WHERE (linkedAccountId = :linkedId OR id = :linkedId) AND role = :role LIMIT 1")
    suspend fun getLinkedUserByRole(linkedId: String, role: String): UserEntity?

    @Query("SELECT * FROM users WHERE (phone = :phone OR email = :email) AND role = :role LIMIT 1")
    suspend fun getUserByContactAndRole(phone: String, email: String, role: String): UserEntity?

    @Query("SELECT * FROM users WHERE linkedAccountId = :linkedId OR id = :linkedId")
    suspend fun getLinkedAccounts(linkedId: String): List<UserEntity>

    @Query("SELECT * FROM users WHERE role = :role")
    suspend fun getUsersByRole(role: String): List<UserEntity>

    @Query("SELECT * FROM users")
    suspend fun getAllUsersList(): List<UserEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUser(user: UserEntity)

    @Update
    suspend fun updateUser(user: UserEntity)

    // Used by FirebaseSyncManager to pull down role changes made remotely
    // (e.g. from Firestore Console) into the local Room database, so that
    // in-app admin access (which is gated on the local `role` field) stays
    // in sync with the cloud.
    @Query("UPDATE users SET role = :role WHERE id = :id")
    suspend fun updateUserRole(id: String, role: String)

    @Query("UPDATE users SET balance = balance + :amount, updatedAt = :timestamp WHERE id = :userId")
    suspend fun addBalance(userId: String, amount: Double, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET balance = balance - :amount, updatedAt = :timestamp WHERE id = :userId")
    suspend fun deductBalance(userId: String, amount: Double, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET isBanned = :banned, updatedAt = :timestamp WHERE id = :userId")
    suspend fun setBannedStatus(userId: String, banned: Boolean, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET isRestricted = :restricted, updatedAt = :timestamp WHERE id = :userId")
    suspend fun setRestrictedStatus(userId: String, restricted: Boolean, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET isVerifiedBadge = :verified WHERE id = :userId")
    suspend fun setVerifiedBadge(userId: String, verified: Boolean)

    @Query("UPDATE users SET password = :hashedPassword, updatedAt = :timestamp WHERE id = :userId")
    suspend fun resetPassword(userId: String, hashedPassword: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET isKycVerified = 0, kycStatus = 'rejected', kycRejectReason = :reason, updatedAt = :timestamp WHERE id = :userId")
    suspend fun revokeKyc(userId: String, reason: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET kycDocumentNumber = :docNumber, kycFirstName = :firstName, kycLastName = :lastName, kycAddress = :address WHERE id = :userId")
    suspend fun updateKycInfo(userId: String, docNumber: String, firstName: String, lastName: String, address: String)

    @Query("UPDATE users SET kycStatus = 'pending', kycRejectReason = '', updatedAt = :timestamp WHERE id = :userId")
    suspend fun resetKycToPending(userId: String, timestamp: Long = System.currentTimeMillis())

    @Query("UPDATE users SET favoriteSolverIds = :favoriteSolverIds, updatedAt = :timestamp WHERE id = :userId")
    suspend fun updateFavoriteSolverIds(userId: String, favoriteSolverIds: String, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM users WHERE id = :userId")
    suspend fun deleteUser(userId: String)
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: String): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity)

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("UPDATE categories SET isActive = :isActive WHERE id = :id")
    suspend fun setCategoryActive(id: String, isActive: Boolean)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategory(id: String)
}

@Dao
interface ProblemDao {
    @Query("SELECT * FROM problems ORDER BY createdAt DESC")
    fun getAllProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE status = 'OPEN' ORDER BY createdAt DESC")
    fun getOpenProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedProblems(): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE userId = :userId AND status = 'OPEN' ORDER BY createdAt DESC")
    fun getActiveProblemsByUserId(userId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE userId = :userId AND status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedProblemsByUserId(userId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE userId = :userId ORDER BY createdAt DESC")
    fun getProblemsByUserId(userId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE acceptedSolverId = :solverId AND status = 'COMPLETED' ORDER BY completedAt DESC")
    fun getCompletedProblemsBySolver(solverId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE acceptedSolverId = :solverId ORDER BY createdAt DESC")
    fun getProblemsBySolver(solverId: String): Flow<List<ProblemEntity>>

    @Query("SELECT * FROM problems WHERE id = :id LIMIT 1")
    suspend fun getProblemById(id: String): ProblemEntity?

    @Query("SELECT * FROM problems WHERE id = :id LIMIT 1")
    fun getProblemByIdFlow(id: String): Flow<ProblemEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertProblem(problem: ProblemEntity)

    @Update
    suspend fun updateProblem(problem: ProblemEntity)

    @Query("UPDATE problems SET status = :status WHERE id = :problemId")
    suspend fun adminUpdateStatus(problemId: String, status: String)

    @Query("UPDATE problems SET minBudget = :minBudget, maxBudget = :maxBudget WHERE id = :problemId")
    suspend fun adminUpdateBudget(problemId: String, minBudget: Double, maxBudget: Double)

    @Query("UPDATE problems SET acceptedSolverId = :solverId, acceptedSolverName = :solverName WHERE id = :problemId")
    suspend fun adminReassignSolver(problemId: String, solverId: String, solverName: String)

    @Query("SELECT * FROM problems WHERE userId = :userId AND acceptedSolverId = :solverId AND status = 'COMPLETED'")
    suspend fun getCompletedProblemsBetween(userId: String, solverId: String): List<ProblemEntity>

    @Query("DELETE FROM problems WHERE id = :id")
    suspend fun deleteProblem(id: String)
}

@Dao
interface BidDao {
    @Query("SELECT * FROM bids WHERE problemId = :problemId ORDER BY createdAt DESC")
    fun getBidsForProblem(problemId: String): Flow<List<BidEntity>>

    @Query("SELECT * FROM bids WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getBidsBySolver(solverId: String): Flow<List<BidEntity>>

    @Query("SELECT * FROM bids ORDER BY createdAt DESC")
    fun getAllBids(): Flow<List<BidEntity>>

    @Query("SELECT * FROM bids WHERE id = :id LIMIT 1")
    suspend fun getBidById(id: String): BidEntity?

    @Query("SELECT * FROM bids WHERE problemId = :problemId")
    suspend fun getBidsForProblemSync(problemId: String): List<BidEntity>

    @Query("SELECT * FROM bids WHERE status = 'CANCELLED' ORDER BY createdAt DESC")
    fun getAllCancelledBids(): Flow<List<BidEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBid(bid: BidEntity)

    @Update
    suspend fun updateBid(bid: BidEntity)

    @Query("UPDATE bids SET status = 'REJECTED' WHERE problemId = :problemId AND id != :acceptedBidId")
    suspend fun rejectOtherBids(problemId: String, acceptedBidId: String)

    @Query("UPDATE bids SET status = 'REJECTED' WHERE id = :bidId")
    suspend fun adminRejectBid(bidId: String)

    @Query("DELETE FROM bids WHERE id = :id")
    suspend fun deleteBid(id: String)
}

@Dao
interface MessageDao {
    @Query("SELECT * FROM messages WHERE problemId = :problemId ORDER BY timestamp ASC")
    fun getMessagesForProblem(problemId: String): Flow<List<MessageEntity>>

    @Query("SELECT * FROM messages WHERE senderId = :userId OR receiverId = :userId ORDER BY timestamp DESC")
    fun getAllUserMessages(userId: String): Flow<List<MessageEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMessage(message: MessageEntity)

    @Query("DELETE FROM messages WHERE id = :messageId")
    suspend fun deleteMessage(messageId: String)
}

@Dao
interface RatingDao {
    @Query("SELECT * FROM ratings WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getRatingsForSolver(solverId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE userId = :userId ORDER BY createdAt DESC")
    fun getRatingsByUserId(userId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE solverId = :solverId AND raterRole = 'USER' ORDER BY createdAt DESC")
    fun getRatingsReceivedBySolver(solverId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE userId = :userId AND raterRole = 'SOLVER' ORDER BY createdAt DESC")
    fun getRatingsReceivedByUser(userId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE userId = :userId AND raterRole = 'USER' ORDER BY createdAt DESC")
    fun getRatingsGivenByUser(userId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE solverId = :solverId AND raterRole = 'SOLVER' ORDER BY createdAt DESC")
    fun getRatingsGivenBySolver(solverId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings WHERE (solverId = :personId AND raterRole = 'USER') OR (userId = :personId AND raterRole = 'SOLVER') ORDER BY createdAt DESC")
    fun getAllRatingsReceivedByPerson(personId: String): Flow<List<RatingEntity>>

    @Query("SELECT * FROM ratings ORDER BY createdAt DESC")
    fun getAllRatings(): Flow<List<RatingEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRating(rating: RatingEntity)

    @Query("DELETE FROM ratings WHERE id = :ratingId")
    suspend fun deleteRating(ratingId: String)
}

@Dao
interface NotificationDao {
    @Query("SELECT * FROM notifications WHERE userId = :userId AND (scheduledFor IS NULL OR scheduledFor <= :now) ORDER BY timestamp DESC")
    fun getNotificationsForUser(userId: String, now: Long = System.currentTimeMillis()): Flow<List<NotificationEntity>>

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND isRead = 0 AND (scheduledFor IS NULL OR scheduledFor <= :now)")
    fun getUnreadCount(userId: String, now: Long = System.currentTimeMillis()): Flow<Int>

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND targetType = 'problem' AND isRead = 0 AND (scheduledFor IS NULL OR scheduledFor <= :now)")
    suspend fun getUnreadCountForUser(userId: String, now: Long = System.currentTimeMillis()): Int

    @Query("SELECT COUNT(*) FROM notifications WHERE userId = :userId AND targetType = 'problem' AND isRead = 0 AND (scheduledFor IS NULL OR scheduledFor <= :now)")
    fun getUnreadProblemNotificationsFlow(userId: String, now: Long = System.currentTimeMillis()): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotification(notification: NotificationEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertNotifications(notifications: List<NotificationEntity>)

    @Query("SELECT * FROM notifications ORDER BY timestamp DESC")
    fun getAllNotificationsFlow(): Flow<List<NotificationEntity>>

    @Query("UPDATE notifications SET isRead = 1 WHERE userId = :userId")
    suspend fun markAllAsRead(userId: String)

    @Query("UPDATE notifications SET isRead = 1 WHERE id = :id")
    suspend fun markAsRead(id: String)

    @Query("DELETE FROM notifications WHERE id = :id")
    suspend fun deleteNotification(id: String)

    @Query("DELETE FROM notifications WHERE title = :title AND timestamp = :timestamp")
    suspend fun deleteNotificationGroup(title: String, timestamp: Long)

    @Query("DELETE FROM notifications WHERE title = :title AND scheduledFor = :scheduledFor")
    suspend fun deleteScheduledNotificationGroup(title: String, scheduledFor: Long)
}

@Dao
interface WithdrawalDao {
    @Query("SELECT * FROM withdrawals WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getWithdrawalsForSolver(solverId: String): Flow<List<WithdrawalEntity>>

    @Query("SELECT * FROM withdrawals ORDER BY createdAt DESC")
    fun getAllWithdrawals(): Flow<List<WithdrawalEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWithdrawal(withdrawal: WithdrawalEntity)

    @Update
    suspend fun updateWithdrawal(withdrawal: WithdrawalEntity)

    @Query("DELETE FROM withdrawals WHERE id = :id")
    suspend fun deleteWithdrawal(id: String)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE userId = :userId ORDER BY timestamp DESC")
    fun getTransactionsForUser(userId: String): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE solverId = :solverId ORDER BY timestamp DESC")
    fun getTransactionsForSolver(solverId: String): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity)

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransaction(id: String)
}

@Dao
interface PlatformSettingDao {
    @Query("SELECT * FROM platform_settings")
    fun getAllSettings(): Flow<List<PlatformSettingEntity>>

    @Query("SELECT value FROM platform_settings WHERE key = :key LIMIT 1")
    suspend fun getSetting(key: String): String?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSetting(setting: PlatformSettingEntity)

    @Query("DELETE FROM platform_settings WHERE key = :key")
    suspend fun deleteSetting(key: String)
}

@Dao
interface EscrowDao {
    @Query("SELECT * FROM escrows WHERE problemId = :problemId LIMIT 1")
    suspend fun getByProblemId(problemId: String): EscrowEntity?

    @Query("SELECT * FROM escrows WHERE problemId = :problemId LIMIT 1")
    suspend fun getEscrowByProblemId(problemId: String): EscrowEntity?

    @Query("SELECT * FROM escrows WHERE problemId = :problemId LIMIT 1")
    fun getEscrowByProblemIdFlow(problemId: String): Flow<EscrowEntity?>

    @Query("SELECT * FROM escrows WHERE userId = :userId ORDER BY createdAt DESC")
    fun getEscrowsForUser(userId: String): Flow<List<EscrowEntity>>

    @Query("SELECT * FROM escrows WHERE solverId = :solverId ORDER BY createdAt DESC")
    fun getEscrowsForSolver(solverId: String): Flow<List<EscrowEntity>>

    @Query("SELECT * FROM escrows ORDER BY createdAt DESC")
    fun getAllEscrows(): Flow<List<EscrowEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(escrow: EscrowEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertEscrow(escrow: EscrowEntity)

    @Update
    suspend fun updateEscrow(escrow: EscrowEntity)

    @Query("UPDATE escrows SET extraAmount = extraAmount + :amount WHERE problemId = :problemId")
    suspend fun addExtraAmount(problemId: String, amount: Double)

    @Query("UPDATE escrows SET status = :status, releasedAt = :releasedAt WHERE problemId = :problemId")
    suspend fun updateStatus(problemId: String, status: String, releasedAt: Long)

    @Query("UPDATE escrows SET status = 'RELEASED', releasedAt = :timestamp WHERE id = :escrowId")
    suspend fun releaseEscrow(escrowId: String, timestamp: Long)

    @Query("UPDATE escrows SET status = 'REFUNDED', releasedAt = :timestamp WHERE id = :escrowId")
    suspend fun refundEscrow(escrowId: String, timestamp: Long)

    @Query("SELECT * FROM escrows WHERE status = 'HELD' ORDER BY createdAt ASC")
    fun getAllHeldEscrows(): Flow<List<EscrowEntity>>

    @Query("SELECT * FROM escrows WHERE status = 'REFUNDED' ORDER BY createdAt DESC")
    fun getAllRefundedEscrows(): Flow<List<EscrowEntity>>

    @Query("SELECT COALESCE(SUM(baseAmount + extraAmount), 0.0) FROM escrows WHERE status = 'HELD'")
    fun getTotalHeldAmount(): Flow<Double>

    @Query("DELETE FROM escrows WHERE id = :id")
    suspend fun deleteEscrow(id: String)
}

@Dao
interface AdditionalChargeDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(charge: AdditionalChargeEntity)

    @Query("UPDATE additional_charges SET status = :status, respondedAt = :respondedAt WHERE id = :id")
    suspend fun updateStatus(id: String, status: String, respondedAt: Long)

    @Query("SELECT * FROM additional_charges WHERE problemId = :problemId AND status = 'PENDING' ORDER BY createdAt DESC")
    fun getPendingByProblemId(problemId: String): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges WHERE problemId = :problemId ORDER BY createdAt DESC")
    fun getAllByProblemId(problemId: String): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges ORDER BY createdAt DESC")
    fun getAllCharges(): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges ORDER BY createdAt DESC")
    fun getAllAdditionalCharges(): Flow<List<AdditionalChargeEntity>>

    @Query("SELECT * FROM additional_charges WHERE id = :id LIMIT 1")
    suspend fun getChargeById(id: String): AdditionalChargeEntity?

    @Query("DELETE FROM additional_charges WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface ReputationEventDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(event: ReputationEventEntity)

    @Query("SELECT * FROM reputation_events WHERE userId = :userId ORDER BY createdAt DESC LIMIT :limit")
    fun getRecentByUserId(userId: String, limit: Int = 20): Flow<List<ReputationEventEntity>>

    @Query("SELECT COALESCE(SUM(scoreChange), 0.0) FROM reputation_events WHERE userId = :userId AND eventType IN (:eventTypes) AND createdAt >= :sinceTimestamp")
    suspend fun getSumScoreChangeSince(userId: String, eventTypes: List<String>, sinceTimestamp: Long): Double

    @Query("DELETE FROM reputation_events WHERE id = :id")
    suspend fun delete(id: String)
}

@Dao
interface AdminAuditLogDao {
    @Query("SELECT * FROM admin_audit_logs ORDER BY timestamp DESC LIMIT 200")
    fun getRecentLogs(): Flow<List<AdminAuditLogEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertLog(log: AdminAuditLogEntity)
}

@Dao
interface FaqDao {
    @Query("SELECT * FROM faqs WHERE isActive = 1 ORDER BY displayOrder ASC, createdAt ASC")
    fun getActiveFaqs(): Flow<List<FaqEntity>>

    @Query("SELECT * FROM faqs ORDER BY displayOrder ASC, createdAt ASC")
    fun getAllFaqs(): Flow<List<FaqEntity>>

    @Query("SELECT * FROM faqs WHERE id = :id LIMIT 1")
    suspend fun getFaqById(id: String): FaqEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaq(faq: FaqEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFaqs(faqs: List<FaqEntity>)

    @Update
    suspend fun updateFaq(faq: FaqEntity)

    @Delete
    suspend fun deleteFaq(faq: FaqEntity)

    @Query("DELETE FROM faqs WHERE id = :id")
    suspend fun deleteFaqById(id: String)
}

