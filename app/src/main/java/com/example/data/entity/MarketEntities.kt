package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "messages")
data class MessageEntity(
    @PrimaryKey val id: String,
    val problemId: String,
    val senderId: String,
    val receiverId: String,
    val senderName: String,
    val content: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false
)

@Entity(tableName = "ratings")
data class RatingEntity(
    @PrimaryKey val id: String,
    val problemId: String,
    val problemTitle: String,
    val userId: String,
    val userName: String,
    val solverId: String,
    val solverName: String,
    val stars: Int,
    val comment: String,
    val raterRole: String = "USER", // "USER" মানে User→Solver রেটিং (আগের মতোই ডিফল্ট), "SOLVER" মানে Solver→User রেটিং (নতুন)
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "notifications")
data class NotificationEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val title: String,
    val message: String,
    val timestamp: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val relatedProblemId: String? = null,
    val targetType: String = "problem", // "problem", "kyc", "balance", "role", "category"
    val targetId: String? = null,
    val scheduledFor: Long? = null
)

@Entity(tableName = "withdrawals")
data class WithdrawalEntity(
    @PrimaryKey val id: String,
    val solverId: String,
    val solverName: String,
    val amount: Double,
    val method: String, // "বিকাশ", "নগদ", "রকেট", "ব্যাংক"
    val accountNumber: String,
    val bankName: String? = null,
    val branchName: String? = null,
    val accountHolderName: String? = null,
    val status: String = "PENDING", // "PENDING", "COMPLETED", "REJECTED"
    val trxId: String? = null,
    val rejectionReason: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey val id: String,
    val problemId: String,
    val problemTitle: String,
    val userId: String,
    val solverId: String,
    val grossAmount: Double,
    val commissionPercent: Double,
    val commissionAmount: Double,
    val netAmount: Double,
    val timestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "platform_settings")
data class PlatformSettingEntity(
    @PrimaryKey val key: String,
    val value: String
)

@Entity(tableName = "escrows")
data class EscrowEntity(
    @PrimaryKey val id: String,
    val problemId: String,
    val problemTitle: String = "",
    val userId: String,
    val solverId: String,
    val baseAmount: Double,
    val extraAmount: Double = 0.0,
    val status: String = "HELD", // "HELD", "RELEASED", "REFUNDED"
    val createdAt: Long = System.currentTimeMillis(),
    val releasedAt: Long? = null
)

@Entity(tableName = "additional_charges")
data class AdditionalChargeEntity(
    @PrimaryKey val id: String,
    val problemId: String,
    val solverId: String,
    val userId: String,
    val reason: String,
    val amount: Double,
    val status: String = "PENDING", // "PENDING", "ACCEPTED", "REJECTED"
    val createdAt: Long = System.currentTimeMillis(),
    val respondedAt: Long? = null
)

@Entity(tableName = "reputation_events")
data class ReputationEventEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val eventType: String,
    val problemId: String? = null,
    val scoreChange: Double,
    val scoreAfter: Double,
    val note: String,
    val createdAt: Long = System.currentTimeMillis()
)

