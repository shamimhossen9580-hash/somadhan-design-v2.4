package com.example.data.repository

import android.util.Log
import com.example.data.database.AppDatabase
import com.example.data.entity.AdditionalChargeEntity
import com.example.data.entity.BidEntity
import com.example.data.entity.CategoryEntity
import com.example.data.entity.EscrowEntity
import com.example.data.entity.MessageEntity
import com.example.data.entity.NotificationEntity
import com.example.data.entity.PlatformSettingEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.RatingEntity
import com.example.data.entity.ReputationEventEntity
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import com.example.data.security.PasswordHasher
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Real-time Admin Metrics Model
 */
data class FirestoreAdminMetrics(
    val totalUsers: Int = 0,
    val totalSolvers: Int = 0,
    val totalClients: Int = 0,
    val totalProblems: Int = 0,
    val openProblems: Int = 0,
    val completedProblems: Int = 0,
    val inProgressProblems: Int = 0,
    val totalBids: Int = 0,
    val pendingBids: Int = 0,
    val acceptedBids: Int = 0,
    val totalTransactionVolume: Double = 0.0,
    val platformRevenue: Double = 0.0,
    val pendingWithdrawals: Int = 0,
    val completedWithdrawals: Double = 0.0,
    val isConnected: Boolean = true,
    val lastSyncTimestamp: Long = System.currentTimeMillis(),
    val syncStatusMessage: String = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
    val categoryProblemCounts: Map<String, Int> = emptyMap(),
    val categoryBidCounts: Map<String, Int> = emptyMap()
)

/**
 * FirebaseSyncManager
 * Bi-directionally synchronizes local Room database with Firebase Cloud Firestore in realtime.
 * All existing and newly created data (users, problems/posts, bids, withdrawals, categories, ratings, messages)
 * in Firestore is automatically pulled and cached into local Room database for instantaneous UI updates.
 */
object FirebaseSyncManager {
    private const val TAG = "FirebaseSyncManager"

    private val syncScope = CoroutineScope(Dispatchers.IO + SupervisorJob())

    private val firestore: FirebaseFirestore?
        get() {
            return try {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                if (app != null) {
                    FirebaseFirestore.getInstance(app)
                } else {
                    null
                }
            } catch (e: Exception) {
                Log.d(TAG, "Firestore not available: ${e.message}")
                null
            }
        }

    suspend fun requireDb(): FirebaseFirestore? {
        return firestore
    }

    suspend fun ensureFirestoreAuthReady() {
        // No-op: Direct connection
    }

    private val _liveMetrics = MutableStateFlow(FirestoreAdminMetrics())
    val liveMetrics: StateFlow<FirestoreAdminMetrics> = _liveMetrics.asStateFlow()

    private var usersListener: ListenerRegistration? = null
    private var problemsListener: ListenerRegistration? = null
    private var bidsListener: ListenerRegistration? = null
    private var withdrawalsListener: ListenerRegistration? = null
    private var categoriesListener: ListenerRegistration? = null
    private var ratingsListener: ListenerRegistration? = null
    private var messagesListener: ListenerRegistration? = null
    private var transactionsListener: ListenerRegistration? = null
    private var escrowsListener: ListenerRegistration? = null
    private var additionalChargesListener: ListenerRegistration? = null
    private var reputationEventsListener: ListenerRegistration? = null
    private var notificationsListener: ListenerRegistration? = null
    private var platformSettingsListener: ListenerRegistration? = null

    private var rawUsers = listOf<Map<String, Any?>>()
    private var rawProblems = listOf<Map<String, Any?>>()
    private var rawBids = listOf<Map<String, Any?>>()
    private var rawWithdrawals = listOf<Map<String, Any?>>()

    private var localDb: AppDatabase? = null

    init {
        syncScope.launch {
            startRealtimeListeners()
        }
    }

    /**
     * Attach the local AppDatabase instance so Firestore data can be saved into Room.
     */
    fun attachDatabase(database: AppDatabase) {
        localDb = database
        syncScope.launch {
            pullAllCloudDataToLocal()
            startRealtimeListeners()
        }
    }

    /** Legacy adapter */
    fun attachLocalUserDao(dao: com.example.data.dao.UserDao) {
        // Handled via attachDatabase
    }

    /**
     * Proactively pulls all documents from Firebase Firestore collections into Room.
     */
    suspend fun pullAllCloudDataToLocal() {
        val db = requireDb() ?: return
        val database = localDb ?: return

        try {
            // 1. Pull Users
            try {
                val userDocs = db.collection("users").get().await()
                for (doc in userDocs.documents) {
                    val data = doc.data ?: continue
                    val user = mapToUserEntity(data, doc.id) ?: continue
                    val existing = database.userDao().getUserById(user.id)
                    // If local exists with password and remote has empty/blank password, retain local password
                    val finalUser = if (existing != null && user.password.isBlank() && existing.password.isNotBlank()) {
                        user.copy(password = existing.password)
                    } else user
                    database.userDao().insertUser(finalUser)
                }
                Log.d(TAG, "Pulled ${userDocs.size()} users from Firestore")
            } catch (e: Exception) {
                Log.w(TAG, "Pull users failed: ${e.message}")
            }

            // 2. Pull Problems (Posts)
            try {
                val problemDocs = db.collection("problems").get().await()
                for (doc in problemDocs.documents) {
                    val data = doc.data ?: continue
                    val problem = mapToProblemEntity(data, doc.id) ?: continue
                    database.problemDao().insertProblem(problem)
                }
                Log.d(TAG, "Pulled ${problemDocs.size()} problems/posts from Firestore")
            } catch (e: Exception) {
                Log.w(TAG, "Pull problems failed: ${e.message}")
            }

            // 3. Pull Bids
            try {
                val bidDocs = db.collection("bids").get().await()
                for (doc in bidDocs.documents) {
                    val data = doc.data ?: continue
                    val bid = mapToBidEntity(data, doc.id) ?: continue
                    database.bidDao().insertBid(bid)
                }
                Log.d(TAG, "Pulled ${bidDocs.size()} bids from Firestore")
            } catch (e: Exception) {
                Log.w(TAG, "Pull bids failed: ${e.message}")
            }

            // 4. Pull Withdrawals
            try {
                val withDocs = db.collection("withdrawals").get().await()
                for (doc in withDocs.documents) {
                    val data = doc.data ?: continue
                    val withdrawal = mapToWithdrawalEntity(data, doc.id) ?: continue
                    database.withdrawalDao().insertWithdrawal(withdrawal)
                }
                Log.d(TAG, "Pulled ${withDocs.size()} withdrawals from Firestore")
            } catch (e: Exception) {
                Log.w(TAG, "Pull withdrawals failed: ${e.message}")
            }

            // 5. Pull Categories
            try {
                val catDocs = db.collection("categories").get().await()
                for (doc in catDocs.documents) {
                    val data = doc.data ?: continue
                    val cat = mapToCategoryEntity(data, doc.id) ?: continue
                    database.categoryDao().insertCategory(cat)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pull categories failed: ${e.message}")
            }

            // 6. Pull Ratings
            try {
                val ratingDocs = db.collection("ratings").get().await()
                for (doc in ratingDocs.documents) {
                    val data = doc.data ?: continue
                    val rating = mapToRatingEntity(data, doc.id) ?: continue
                    database.ratingDao().insertRating(rating)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pull ratings failed: ${e.message}")
            }

            // 7. Pull Transactions
            try {
                val trxDocs = db.collection("transactions").get().await()
                for (doc in trxDocs.documents) {
                    val data = doc.data ?: continue
                    val trx = mapToTransactionEntity(data, doc.id) ?: continue
                    database.transactionDao().insertTransaction(trx)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pull transactions failed: ${e.message}")
            }

            // 8. Pull Escrows
            try {
                val escrowDocs = db.collection("escrows").get().await()
                for (doc in escrowDocs.documents) {
                    val data = doc.data ?: continue
                    val escrow = mapToEscrowEntity(data, doc.id) ?: continue
                    database.escrowDao().insertEscrow(escrow)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pull escrows failed: ${e.message}")
            }

            // 9. Pull Additional Charges
            try {
                val chargeDocs = db.collection("additional_charges").get().await()
                for (doc in chargeDocs.documents) {
                    val data = doc.data ?: continue
                    val charge = mapToAdditionalChargeEntity(data, doc.id) ?: continue
                    database.additionalChargeDao().insert(charge)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pull additional charges failed: ${e.message}")
            }

            // 10. Pull Reputation Events
            try {
                val repDocs = db.collection("reputation_events").get().await()
                for (doc in repDocs.documents) {
                    val data = doc.data ?: continue
                    val event = mapToReputationEventEntity(data, doc.id) ?: continue
                    database.reputationEventDao().insert(event)
                }
                Log.d(TAG, "Pulled ${repDocs.size()} reputation events from Firestore")
            } catch (e: Exception) {
                Log.w(TAG, "Pull reputation events failed: ${e.message}")
            }

            // 11. Pull Notifications
            try {
                val notifDocs = db.collection("notifications").get().await()
                for (doc in notifDocs.documents) {
                    val data = doc.data ?: continue
                    val notif = mapToNotificationEntity(data, doc.id) ?: continue
                    database.notificationDao().insertNotification(notif)
                }
                Log.d(TAG, "Pulled ${notifDocs.size()} notifications from Firestore")
            } catch (e: Exception) {
                Log.w(TAG, "Pull notifications failed: ${e.message}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Global pull from Firestore error: ${e.message}")
        }
    }

    /**
     * Looks up a user in Firestore by phone or email as fallback during login.
     */
    suspend fun fetchUserByCredentialFromCloud(phone: String, email: String): UserEntity? {
        val db = requireDb() ?: return null
        return try {
            withTimeoutOrNull(4000L) {
                val byPhone = if (phone.isNotBlank()) {
                    db.collection("users").whereEqualTo("phone", phone).limit(1).get().await()
                } else null
                val doc = byPhone?.documents?.firstOrNull()
                    ?: if (email.isNotBlank()) {
                        db.collection("users").whereEqualTo("email", email).limit(1).get().await()
                            .documents.firstOrNull()
                    } else null
                doc?.let { mapToUserEntity(it.data ?: emptyMap(), it.id) }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud user lookup failed: ${e.message}")
            null
        }
    }

    // ---------------- ENTITY MAPPERS WITH ROBUST FALLBACKS ----------------

    fun mapToUserEntity(m: Map<String, Any?>, fallbackId: String = ""): UserEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            val role = m["role"]?.toString()?.takeIf { it.isNotBlank() } ?: "USER"
            val isSolver = role.equals("SOLVER", ignoreCase = true)
            val isKyc = m["isKycVerified"] as? Boolean ?: (m["kycVerified"] as? Boolean) ?: false
            
            UserEntity(
                id = id,
                name = m["name"]?.toString() ?: m["userName"]?.toString() ?: "",
                displayUid = m["displayUid"]?.toString() ?: "",
                phone = m["phone"]?.toString() ?: m["userPhone"]?.toString() ?: "",
                email = m["email"]?.toString() ?: "",
                password = m["password"]?.toString() ?: "",
                role = role,
                latitude = (m["latitude"] as? Number)?.toDouble()
                    ?: (m["latitude"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                longitude = (m["longitude"] as? Number)?.toDouble()
                    ?: (m["longitude"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                address = m["address"]?.toString() ?: m["location"]?.toString() ?: "",
                profileImageUri = m["profileImageUri"]?.toString()?.takeIf { it.isNotBlank() },
                isKycVerified = isKyc,
                kycStatus = m["kycStatus"]?.toString() ?: if (isKyc) "verified" else "none",
                kycDocumentType = m["kycDocumentType"]?.toString()?.takeIf { it.isNotBlank() },
                kycDocumentNumber = m["kycDocumentNumber"]?.toString() ?: m["nidNumber"]?.toString()?.takeIf { it.isNotBlank() },
                kycDocumentImage = m["kycDocumentImage"]?.toString()?.takeIf { it.isNotBlank() },
                kycDocumentFrontImage = m["kycDocumentFrontImage"]?.toString() ?: m["nidFrontImg"]?.toString()?.takeIf { it.isNotBlank() },
                kycDocumentBackImage = m["kycDocumentBackImage"]?.toString() ?: m["nidBackImg"]?.toString()?.takeIf { it.isNotBlank() },
                kycSelfieImage = m["kycSelfieImage"]?.toString() ?: m["selfieImg"]?.toString()?.takeIf { it.isNotBlank() },
                kycFirstName = m["kycFirstName"]?.toString()?.takeIf { it.isNotBlank() },
                kycLastName = m["kycLastName"]?.toString()?.takeIf { it.isNotBlank() },
                kycAddress = m["kycAddress"]?.toString()?.takeIf { it.isNotBlank() },
                kycSubmissionDate = (m["kycSubmissionDate"] as? Number)?.toLong()?.takeIf { it > 0L }
                    ?: (m["timestamp"] as? Number)?.toLong()?.takeIf { it > 0L },
                kycRejectReason = m["kycRejectReason"]?.toString()?.takeIf { it.isNotBlank() },
                hasCompletedSolverSetup = m["hasCompletedSolverSetup"] as? Boolean ?: isSolver,
                solverCategories = m["solverCategories"]?.toString()
                    ?: (m["skills"] as? List<*>)?.joinToString(",") { it.toString() } ?: "",
                favoriteSolverIds = m["favoriteSolverIds"]?.toString() ?: "",
                balance = (m["balance"] as? Number)?.toDouble()
                    ?: (m["balance"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                isVerifiedBadge = m["isVerifiedBadge"] as? Boolean ?: true,
                isBanned = m["isBanned"] as? Boolean ?: false,
                isRestricted = m["isRestricted"] as? Boolean ?: false,
                hasUserRole = m["hasUserRole"] as? Boolean ?: true,
                hasSolverRole = m["hasSolverRole"] as? Boolean ?: isSolver,
                linkedAccountId = m["linkedAccountId"]?.toString()?.takeIf { it.isNotBlank() },
                reputationScore = (m["reputationScore"] as? Number)?.toDouble()
                    ?: (m["reputationScore"]?.toString()?.toDoubleOrNull()) ?: 50.0,
                updatedAt = (m["updatedAt"] as? Number)?.toLong()
                    ?: (m["lastUpdated"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore user document: ${e.message}")
            null
        }
    }

    fun mapToProblemEntity(m: Map<String, Any?>, fallbackId: String = ""): ProblemEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            val title = m["title"]?.toString() ?: m["problemTitle"]?.toString() ?: m["postTitle"]?.toString() ?: ""
            if (title.isBlank() && m["description"] == null) return null

            ProblemEntity(
                id = id,
                userId = m["userId"]?.toString() ?: m["user_id"]?.toString() ?: "",
                userName = m["userName"]?.toString() ?: m["name"]?.toString() ?: "",
                userPhone = m["userPhone"]?.toString() ?: m["phone"]?.toString() ?: "",
                userAddress = m["userAddress"]?.toString() ?: m["address"]?.toString() ?: m["location"]?.toString() ?: "ঢাকা",
                title = title,
                description = m["description"]?.toString() ?: m["details"]?.toString() ?: "",
                categoryId = m["categoryId"]?.toString() ?: m["category_id"]?.toString() ?: "CAT_OTHER",
                categoryName = m["categoryName"]?.toString() ?: m["category_name"]?.toString() ?: "অন্যান্য",
                isPhysical = m["isPhysical"] as? Boolean ?: (m["is_physical"] as? Boolean) ?: true,
                latitude = (m["latitude"] as? Number)?.toDouble()
                    ?: (m["lat"] as? Number)?.toDouble()
                    ?: (m["latitude"]?.toString()?.toDoubleOrNull()) ?: 23.8103,
                longitude = (m["longitude"] as? Number)?.toDouble()
                    ?: (m["lon"] as? Number)?.toDouble()
                    ?: (m["longitude"]?.toString()?.toDoubleOrNull()) ?: 90.4125,
                minBudget = (m["minBudget"] as? Number)?.toDouble()
                    ?: (m["min_budget"] as? Number)?.toDouble()
                    ?: (m["budget"] as? Number)?.toDouble()
                    ?: (m["minBudget"]?.toString()?.toDoubleOrNull()) ?: 200.0,
                maxBudget = (m["maxBudget"] as? Number)?.toDouble()
                    ?: (m["max_budget"] as? Number)?.toDouble()
                    ?: (m["maxBudget"]?.toString()?.toDoubleOrNull()) ?: 2000.0,
                urgency = m["urgency"]?.toString() ?: "সাধারণ",
                status = m["status"]?.toString() ?: "OPEN",
                bidsCount = (m["bidsCount"] as? Number)?.toInt()
                    ?: (m["bids_count"] as? Number)?.toInt() ?: 0,
                acceptedBidId = m["acceptedBidId"]?.toString()?.takeIf { it.isNotBlank() },
                acceptedSolverId = m["acceptedSolverId"]?.toString()?.takeIf { it.isNotBlank() },
                acceptedSolverName = m["acceptedSolverName"]?.toString()?.takeIf { it.isNotBlank() },
                acceptedAmount = (m["acceptedAmount"] as? Number)?.toDouble()
                    ?: (m["acceptedAmount"]?.toString()?.toDoubleOrNull()),
                createdAt = (m["createdAt"] as? Number)?.toLong()
                    ?: (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                completedAt = (m["completedAt"] as? Number)?.toLong()?.takeIf { it > 0L }
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore problem document: ${e.message}")
            null
        }
    }

    fun mapToBidEntity(m: Map<String, Any?>, fallbackId: String = ""): BidEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            val problemId = m["problemId"]?.toString() ?: m["problem_id"]?.toString() ?: return null

            BidEntity(
                id = id,
                problemId = problemId,
                solverId = m["solverId"]?.toString() ?: m["solver_id"]?.toString() ?: "",
                solverName = m["solverName"]?.toString() ?: m["solver_name"]?.toString() ?: m["name"]?.toString() ?: "",
                solverPhone = m["solverPhone"]?.toString() ?: m["solver_phone"]?.toString() ?: m["phone"]?.toString() ?: "",
                solverRating = (m["solverRating"] as? Number)?.toDouble()
                    ?: (m["rating"] as? Number)?.toDouble() ?: 5.0,
                amount = (m["amount"] as? Number)?.toDouble()
                    ?: (m["bidAmount"] as? Number)?.toDouble()
                    ?: (m["amount"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                message = m["message"]?.toString() ?: m["proposal"]?.toString() ?: "",
                estimatedTime = m["estimatedTime"]?.toString() ?: m["time"]?.toString() ?: "১ দিন",
                status = m["status"]?.toString() ?: "PENDING",
                createdAt = (m["createdAt"] as? Number)?.toLong()
                    ?: (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore bid document: ${e.message}")
            null
        }
    }

    fun mapToWithdrawalEntity(m: Map<String, Any?>, fallbackId: String = ""): WithdrawalEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null

            WithdrawalEntity(
                id = id,
                solverId = m["solverId"]?.toString() ?: m["solver_id"]?.toString() ?: "",
                solverName = m["solverName"]?.toString() ?: m["solver_name"]?.toString() ?: "",
                amount = (m["amount"] as? Number)?.toDouble()
                    ?: (m["amount"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                method = m["method"]?.toString() ?: "বিকাশ",
                accountNumber = m["accountNumber"]?.toString() ?: m["account_number"]?.toString() ?: "",
                bankName = m["bankName"]?.toString()?.takeIf { it.isNotBlank() },
                branchName = m["branchName"]?.toString()?.takeIf { it.isNotBlank() },
                accountHolderName = m["accountHolderName"]?.toString()?.takeIf { it.isNotBlank() },
                status = m["status"]?.toString() ?: "PENDING",
                trxId = m["trxId"]?.toString()?.takeIf { it.isNotBlank() },
                rejectionReason = m["rejectionReason"]?.toString()?.takeIf { it.isNotBlank() },
                createdAt = (m["createdAt"] as? Number)?.toLong()
                    ?: (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore withdrawal document: ${e.message}")
            null
        }
    }

    fun mapToCategoryEntity(m: Map<String, Any?>, fallbackId: String = ""): CategoryEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null

            CategoryEntity(
                id = id,
                nameBangla = m["nameBangla"]?.toString() ?: m["name_bangla"]?.toString() ?: m["name"]?.toString() ?: "",
                nameEnglish = m["nameEnglish"]?.toString() ?: m["name_english"]?.toString() ?: "",
                isPhysical = m["isPhysical"] as? Boolean ?: (m["is_physical"] as? Boolean) ?: true,
                iconName = m["iconName"]?.toString() ?: m["icon"]?.toString() ?: "Bolt",
                keywords = m["keywords"]?.toString() ?: "",
                minBudget = (m["minBudget"] as? Number)?.toDouble() ?: 200.0,
                maxBudget = (m["maxBudget"] as? Number)?.toDouble() ?: 2000.0,
                isActive = m["isActive"] as? Boolean ?: (m["is_active"] as? Boolean) ?: true
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToRatingEntity(m: Map<String, Any?>, fallbackId: String = ""): RatingEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null

            RatingEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                problemTitle = m["problemTitle"]?.toString() ?: "",
                userId = m["userId"]?.toString() ?: "",
                userName = m["userName"]?.toString() ?: "",
                solverId = m["solverId"]?.toString() ?: "",
                solverName = m["solverName"]?.toString() ?: "",
                stars = (m["stars"] as? Number)?.toInt() ?: (m["rating"] as? Number)?.toInt() ?: 5,
                comment = m["comment"]?.toString() ?: "",
                raterRole = m["raterRole"]?.toString() ?: "USER",
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToPlatformSettingEntity(m: Map<String, Any?>, fallbackId: String = ""): PlatformSettingEntity? {
        return try {
            val key = (m["key"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            PlatformSettingEntity(
                key = key,
                value = m["value"]?.toString() ?: ""
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToNotificationEntity(m: Map<String, Any?>, fallbackId: String = ""): NotificationEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            NotificationEntity(
                id = id,
                userId = m["userId"]?.toString() ?: "",
                title = m["title"]?.toString() ?: "",
                message = m["message"]?.toString() ?: "",
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                isRead = m["isRead"] as? Boolean ?: false,
                relatedProblemId = m["relatedProblemId"]?.toString(),
                targetType = m["targetType"]?.toString() ?: "problem",
                targetId = m["targetId"]?.toString(),
                scheduledFor = (m["scheduledFor"] as? Number)?.toLong()
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToTransactionEntity(m: Map<String, Any?>, fallbackId: String = ""): TransactionEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null

            TransactionEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                problemTitle = m["problemTitle"]?.toString() ?: "",
                userId = m["userId"]?.toString() ?: "",
                solverId = m["solverId"]?.toString() ?: "",
                grossAmount = (m["grossAmount"] as? Number)?.toDouble() ?: 0.0,
                commissionPercent = (m["commissionPercent"] as? Number)?.toDouble() ?: 10.0,
                commissionAmount = (m["commissionAmount"] as? Number)?.toDouble() ?: 0.0,
                netAmount = (m["netAmount"] as? Number)?.toDouble() ?: 0.0,
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToEscrowEntity(m: Map<String, Any?>, fallbackId: String = ""): EscrowEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            EscrowEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                problemTitle = m["problemTitle"]?.toString() ?: "",
                userId = m["userId"]?.toString() ?: "",
                solverId = m["solverId"]?.toString() ?: "",
                baseAmount = (m["baseAmount"] as? Number)?.toDouble() ?: 0.0,
                extraAmount = (m["extraAmount"] as? Number)?.toDouble() ?: 0.0,
                status = m["status"]?.toString() ?: "HELD",
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                releasedAt = (m["releasedAt"] as? Number)?.toLong()
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToAdditionalChargeEntity(m: Map<String, Any?>, fallbackId: String = ""): AdditionalChargeEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            AdditionalChargeEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                solverId = m["solverId"]?.toString() ?: "",
                userId = m["userId"]?.toString() ?: "",
                reason = m["reason"]?.toString() ?: "",
                amount = (m["amount"] as? Number)?.toDouble() ?: 0.0,
                status = m["status"]?.toString() ?: "PENDING",
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                respondedAt = (m["respondedAt"] as? Number)?.toLong()
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToMessageEntity(m: Map<String, Any?>, fallbackId: String = ""): MessageEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null

            MessageEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                senderId = m["senderId"]?.toString() ?: "",
                receiverId = m["receiverId"]?.toString() ?: "",
                senderName = m["senderName"]?.toString() ?: "",
                content = m["content"]?.toString() ?: "",
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                isRead = m["isRead"] as? Boolean ?: false
            )
        } catch (e: Exception) {
            null
        }
    }

    fun mapToReputationEventEntity(m: Map<String, Any?>, fallbackId: String = ""): ReputationEventEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null

            ReputationEventEntity(
                id = id,
                userId = m["userId"]?.toString() ?: "",
                eventType = m["eventType"]?.toString() ?: "UNKNOWN",
                problemId = m["problemId"]?.toString()?.takeIf { it.isNotBlank() },
                scoreChange = (m["scoreChange"] as? Number)?.toDouble()
                    ?: (m["scoreChange"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                scoreAfter = (m["scoreAfter"] as? Number)?.toDouble()
                    ?: (m["scoreAfter"]?.toString()?.toDoubleOrNull()) ?: 50.0,
                note = m["note"]?.toString() ?: "",
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore reputation event document: ${e.message}")
            null
        }
    }

    // ---------------- REALTIME SNAPSHOT LISTENERS ----------------

    suspend fun startRealtimeListeners() {
        val db = requireDb() ?: run {
            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = false,
                syncStatusMessage = "অফলাইন ক্যাশ সক্রিয় (লোকাল ডেটাবেস প্রস্তুত)"
            )
            return
        }

        try {
            // 1. Users real-time listener: pull and cache to Room
            usersListener?.remove()
            usersListener = db.collection("users").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Users listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawUsers = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()

                    val database = localDb
                    if (database != null) {
                        syncScope.launch {
                            for (change in snapshot.documentChanges) {
                                if (change.type == DocumentChange.Type.REMOVED) {
                                    database.userDao().deleteUser(change.document.id)
                                }
                            }
                            for (doc in snapshot.documents) {
                                val data = doc.data ?: continue
                                val user = mapToUserEntity(data, doc.id) ?: continue
                                val local = database.userDao().getUserById(user.id)
                                val finalUser = if (local != null && user.password.isBlank() && local.password.isNotBlank()) {
                                    user.copy(password = local.password)
                                } else user
                                database.userDao().insertUser(finalUser)
                            }
                        }
                    }
                }
            }

            // 2. Problems real-time listener: pull and cache to Room
            problemsListener?.remove()
            problemsListener = db.collection("problems").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Problems listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawProblems = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()

                    val database = localDb
                    if (database != null) {
                        syncScope.launch {
                            for (change in snapshot.documentChanges) {
                                if (change.type == DocumentChange.Type.REMOVED) {
                                    database.problemDao().deleteProblem(change.document.id)
                                }
                            }
                            for (doc in snapshot.documents) {
                                val data = doc.data ?: continue
                                val problem = mapToProblemEntity(data, doc.id) ?: continue
                                database.problemDao().insertProblem(problem)
                            }
                        }
                    }
                }
            }

            // 3. Bids real-time listener: pull and cache to Room
            bidsListener?.remove()
            bidsListener = db.collection("bids").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Bids listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawBids = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()

                    val database = localDb
                    if (database != null) {
                        syncScope.launch {
                            for (change in snapshot.documentChanges) {
                                if (change.type == DocumentChange.Type.REMOVED) {
                                    database.bidDao().deleteBid(change.document.id)
                                }
                            }
                            for (doc in snapshot.documents) {
                                val data = doc.data ?: continue
                                val bid = mapToBidEntity(data, doc.id) ?: continue
                                database.bidDao().insertBid(bid)
                            }
                        }
                    }
                }
            }

            // 4. Withdrawals real-time listener: pull and cache to Room
            withdrawalsListener?.remove()
            withdrawalsListener = db.collection("withdrawals").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "Withdrawals listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    rawWithdrawals = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()

                    val database = localDb
                    if (database != null) {
                        syncScope.launch {
                            for (change in snapshot.documentChanges) {
                                if (change.type == DocumentChange.Type.REMOVED) {
                                    database.withdrawalDao().deleteWithdrawal(change.document.id)
                                }
                            }
                            for (doc in snapshot.documents) {
                                val data = doc.data ?: continue
                                val withdrawal = mapToWithdrawalEntity(data, doc.id) ?: continue
                                database.withdrawalDao().insertWithdrawal(withdrawal)
                            }
                        }
                    }
                }
            }

            // 5. Categories real-time listener
            categoriesListener?.remove()
            categoriesListener = db.collection("categories").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.categoryDao().deleteCategory(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val cat = mapToCategoryEntity(data, doc.id) ?: continue
                            database.categoryDao().insertCategory(cat)
                        }
                    }
                }
            }

            // 6. Ratings real-time listener
            ratingsListener?.remove()
            ratingsListener = db.collection("ratings").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.ratingDao().deleteRating(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val rating = mapToRatingEntity(data, doc.id) ?: continue
                            database.ratingDao().insertRating(rating)
                        }
                    }
                }
            }

            // 7. Messages real-time listener
            messagesListener?.remove()
            messagesListener = db.collection("messages").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.messageDao().deleteMessage(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val msg = mapToMessageEntity(data, doc.id) ?: continue
                            database.messageDao().insertMessage(msg)
                        }
                    }
                }
            }

            // 8. Transactions real-time listener
            transactionsListener?.remove()
            transactionsListener = db.collection("transactions").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.transactionDao().deleteTransaction(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val trx = mapToTransactionEntity(data, doc.id) ?: continue
                            database.transactionDao().insertTransaction(trx)
                        }
                    }
                }
            }

            // 9. Escrows real-time listener
            escrowsListener?.remove()
            escrowsListener = db.collection("escrows").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.escrowDao().deleteEscrow(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val escrow = mapToEscrowEntity(data, doc.id) ?: continue
                            database.escrowDao().insertEscrow(escrow)
                        }
                    }
                }
            }

            // 10. Additional Charges real-time listener
            additionalChargesListener?.remove()
            additionalChargesListener = db.collection("additional_charges").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.additionalChargeDao().delete(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val charge = mapToAdditionalChargeEntity(data, doc.id) ?: continue
                            database.additionalChargeDao().insert(charge)
                        }
                    }
                }
            }

            // 11. Reputation Events real-time listener
            reputationEventsListener?.remove()
            reputationEventsListener = db.collection("reputation_events").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.reputationEventDao().delete(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val event = mapToReputationEventEntity(data, doc.id) ?: continue
                            database.reputationEventDao().insert(event)
                        }
                    }
                }
            }

            // 12. Notifications real-time listener
            notificationsListener?.remove()
            notificationsListener = db.collection("notifications").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.notificationDao().deleteNotification(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val notif = mapToNotificationEntity(data, doc.id) ?: continue
                            database.notificationDao().insertNotification(notif)
                        }
                    }
                }
            }

            // 13. Platform Settings real-time listener
            platformSettingsListener?.remove()
            platformSettingsListener = db.collection("platform_settings").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncScope.launch {
                        for (change in snapshot.documentChanges) {
                            if (change.type == DocumentChange.Type.REMOVED) {
                                database.platformSettingDao().deleteSetting(change.document.id)
                            }
                        }
                        for (doc in snapshot.documents) {
                            val data = doc.data ?: continue
                            val setting = mapToPlatformSettingEntity(data, doc.id) ?: continue
                            database.platformSettingDao().insertSetting(setting)
                        }
                    }
                }
            }

            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = true,
                syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
                lastSyncTimestamp = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start snapshot listeners: ${e.message}")
            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = false,
                syncStatusMessage = "অফলাইন ক্যাশ সক্রিয়"
            )
        }
    }

    private fun recalculateMetrics() {
        val totalUsers = rawUsers.size
        val totalSolvers = rawUsers.count { (it["role"] as? String)?.equals("SOLVER", ignoreCase = true) == true }
        val totalClients = totalUsers - totalSolvers

        val totalProblems = rawProblems.size
        val openProblems = rawProblems.count { (it["status"] as? String)?.equals("OPEN", ignoreCase = true) == true }
        val completedProblems = rawProblems.count { (it["status"] as? String)?.equals("COMPLETED", ignoreCase = true) == true }
        val inProgressProblems = rawProblems.count { (it["status"] as? String)?.equals("IN_PROGRESS", ignoreCase = true) == true }

        val totalBids = rawBids.size
        val pendingBids = rawBids.count { (it["status"] as? String)?.equals("PENDING", ignoreCase = true) == true }
        val acceptedBids = rawBids.count { (it["status"] as? String)?.equals("ACCEPTED", ignoreCase = true) == true }

        val totalTransactionVolume = rawProblems
            .filter { (it["status"] as? String)?.equals("COMPLETED", ignoreCase = true) == true }
            .sumOf { (it["acceptedAmount"] as? Number)?.toDouble() ?: 0.0 }
        
        val platformRevenue = totalTransactionVolume * 0.10

        val pendingWithdrawals = rawWithdrawals.count { (it["status"] as? String)?.equals("PENDING", ignoreCase = true) == true }
        val completedWithdrawals = rawWithdrawals
            .filter { (it["status"] as? String)?.equals("COMPLETED", ignoreCase = true) == true }
            .sumOf { (it["amount"] as? Number)?.toDouble() ?: 0.0 }

        val categoryProblemCounts = mutableMapOf<String, Int>()
        rawProblems.forEach { p ->
            val catName = (p["categoryName"] as? String)?.takeIf { it.isNotBlank() } ?: "অন্যান্য"
            categoryProblemCounts[catName] = (categoryProblemCounts[catName] ?: 0) + 1
        }

        val categoryBidCounts = mutableMapOf<String, Int>()
        rawBids.forEach { b ->
            val probId = b["problemId"] as? String
            val matchedProblem = rawProblems.find { it["id"] == probId }
            val catName = (matchedProblem?.get("categoryName") as? String)?.takeIf { it.isNotBlank() } ?: "সাধারণ"
            categoryBidCounts[catName] = (categoryBidCounts[catName] ?: 0) + 1
        }

        _liveMetrics.value = FirestoreAdminMetrics(
            totalUsers = totalUsers,
            totalSolvers = totalSolvers,
            totalClients = totalClients,
            totalProblems = totalProblems,
            openProblems = openProblems,
            completedProblems = completedProblems,
            inProgressProblems = inProgressProblems,
            totalBids = totalBids,
            pendingBids = pendingBids,
            acceptedBids = acceptedBids,
            totalTransactionVolume = totalTransactionVolume,
            platformRevenue = platformRevenue,
            pendingWithdrawals = pendingWithdrawals,
            completedWithdrawals = completedWithdrawals,
            isConnected = true,
            lastSyncTimestamp = System.currentTimeMillis(),
            syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
            categoryProblemCounts = categoryProblemCounts,
            categoryBidCounts = categoryBidCounts
        )
    }

    // ---------------- LOCAL TO CLOUD WRITE SYNC METHODS ----------------

    fun syncUser(user: UserEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val safePassword = if (PasswordHasher.isHashed(user.password)) {
                    user.password
                } else if (user.password.isNotBlank()) {
                    PasswordHasher.hash(user.password)
                } else {
                    ""
                }
                val userMap = hashMapOf(
                    "id" to user.id,
                    "name" to user.name,
                    "displayUid" to user.displayUid,
                    "phone" to user.phone,
                    "email" to user.email,
                    "password" to safePassword,
                    "role" to user.role,
                    "latitude" to user.latitude,
                    "longitude" to user.longitude,
                    "address" to user.address,
                    "profileImageUri" to (user.profileImageUri ?: ""),
                    "isKycVerified" to user.isKycVerified,
                    "kycStatus" to user.kycStatus,
                    "isVerifiedBadge" to user.isVerifiedBadge,
                    "isBanned" to user.isBanned,
                    "isRestricted" to user.isRestricted,
                    "balance" to user.balance,
                    "linkedAccountId" to (user.linkedAccountId ?: ""),
                    "solverCategories" to user.solverCategories,
                    "favoriteSolverIds" to user.favoriteSolverIds,
                    "skills" to user.solverCategories.split(",").filter { it.isNotBlank() },
                    "hasCompletedSolverSetup" to user.hasCompletedSolverSetup,
                    "hasUserRole" to user.hasUserRole,
                    "hasSolverRole" to user.hasSolverRole,
                    "reputationScore" to user.reputationScore,
                    "kycDocumentType" to (user.kycDocumentType ?: ""),
                    "kycDocumentNumber" to (user.kycDocumentNumber ?: ""),
                    "kycDocumentImage" to (user.kycDocumentImage ?: user.kycDocumentFrontImage ?: ""),
                    "kycDocumentFrontImage" to (user.kycDocumentFrontImage ?: user.kycDocumentImage ?: ""),
                    "kycDocumentBackImage" to (user.kycDocumentBackImage ?: ""),
                    "kycSelfieImage" to (user.kycSelfieImage ?: ""),
                    "kycSubmissionDate" to (user.kycSubmissionDate ?: 0L),
                    "createdAt" to user.createdAt,
                    "lastUpdated" to System.currentTimeMillis()
                )
                withTimeoutOrNull(2500L) {
                    db.collection("users").document(user.id).set(userMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "User synced to Firestore: ${user.id}")

                if (user.role == "SOLVER" && !user.kycDocumentNumber.isNullOrBlank()) {
                    val kycMap = hashMapOf(
                        "id" to user.id,
                        "userId" to user.id,
                        "userName" to user.name,
                        "phone" to user.phone,
                        "nidNumber" to (user.kycDocumentNumber ?: ""),
                        "category" to user.solverCategories,
                        "address" to user.address,
                        "nidFrontImg" to (user.kycDocumentFrontImage ?: user.kycDocumentImage ?: ""),
                        "nidBackImg" to (user.kycDocumentBackImage ?: ""),
                        "selfieImg" to (user.kycSelfieImage ?: ""),
                        "status" to if (user.isKycVerified) "APPROVED" else "PENDING",
                        "date" to "লাইভ অ্যাপ থেকে জমা",
                        "timestamp" to (user.kycSubmissionDate ?: System.currentTimeMillis())
                    )
                    withTimeoutOrNull(2500L) {
                        db.collection("kycRequests").document(user.id).set(kycMap, SetOptions.merge()).await()
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync user to Firestore: ${e.message}")
            }
        }
    }

    fun syncProblem(problem: ProblemEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val problemMap = hashMapOf(
                    "id" to problem.id,
                    "userId" to problem.userId,
                    "userName" to problem.userName,
                    "userPhone" to problem.userPhone,
                    "userAddress" to problem.userAddress,
                    "title" to problem.title,
                    "description" to problem.description,
                    "categoryId" to problem.categoryId,
                    "categoryName" to problem.categoryName,
                    "isPhysical" to problem.isPhysical,
                    "latitude" to problem.latitude,
                    "longitude" to problem.longitude,
                    "minBudget" to problem.minBudget,
                    "maxBudget" to problem.maxBudget,
                    "urgency" to problem.urgency,
                    "status" to problem.status,
                    "acceptedBidId" to (problem.acceptedBidId ?: ""),
                    "acceptedSolverId" to (problem.acceptedSolverId ?: ""),
                    "acceptedSolverName" to (problem.acceptedSolverName ?: ""),
                    "acceptedAmount" to (problem.acceptedAmount ?: 0.0),
                    "bidsCount" to problem.bidsCount,
                    "createdAt" to problem.createdAt,
                    "completedAt" to (problem.completedAt ?: 0L)
                )
                withTimeoutOrNull(2500L) {
                    db.collection("problems").document(problem.id).set(problemMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Problem synced to Firestore: ${problem.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync problem to Firestore: ${e.message}")
            }
        }
    }

    fun syncCategory(category: CategoryEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val catMap = hashMapOf(
                    "id" to category.id,
                    "nameBangla" to category.nameBangla,
                    "nameEnglish" to category.nameEnglish,
                    "isPhysical" to category.isPhysical,
                    "iconName" to category.iconName,
                    "keywords" to category.keywords,
                    "minBudget" to category.minBudget,
                    "maxBudget" to category.maxBudget,
                    "isActive" to category.isActive
                )
                withTimeoutOrNull(2500L) {
                    db.collection("categories").document(category.id).set(catMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Category synced to Firestore: ${category.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync category to Firestore: ${e.message}")
            }
        }
    }

    fun syncPlatformSetting(setting: PlatformSettingEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val settingMap = hashMapOf(
                    "key" to setting.key,
                    "value" to setting.value
                )
                withTimeoutOrNull(2500L) {
                    db.collection("platform_settings").document(setting.key).set(settingMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Platform setting synced to Firestore: ${setting.key}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync platform setting to Firestore: ${e.message}")
            }
        }
    }

    fun syncBid(bid: BidEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val bidMap = hashMapOf(
                    "id" to bid.id,
                    "problemId" to bid.problemId,
                    "solverId" to bid.solverId,
                    "solverName" to bid.solverName,
                    "solverPhone" to bid.solverPhone,
                    "amount" to bid.amount,
                    "message" to bid.message,
                    "estimatedTime" to bid.estimatedTime,
                    "status" to bid.status,
                    "createdAt" to bid.createdAt
                )
                withTimeoutOrNull(2500L) {
                    db.collection("bids").document(bid.id).set(bidMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Bid synced to Firestore: ${bid.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync bid to Firestore: ${e.message}")
            }
        }
    }

    fun syncWithdrawal(withdrawal: WithdrawalEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val withdrawalMap = hashMapOf(
                    "id" to withdrawal.id,
                    "solverId" to withdrawal.solverId,
                    "solverName" to withdrawal.solverName,
                    "amount" to withdrawal.amount,
                    "method" to withdrawal.method,
                    "accountNumber" to withdrawal.accountNumber,
                    "bankName" to (withdrawal.bankName ?: ""),
                    "branchName" to (withdrawal.branchName ?: ""),
                    "accountHolderName" to (withdrawal.accountHolderName ?: ""),
                    "status" to withdrawal.status,
                    "trxId" to (withdrawal.trxId ?: ""),
                    "rejectionReason" to (withdrawal.rejectionReason ?: ""),
                    "createdAt" to withdrawal.createdAt
                )
                withTimeoutOrNull(2500L) {
                    db.collection("withdrawals").document(withdrawal.id).set(withdrawalMap, SetOptions.merge()).await()
                }
                Log.d(TAG, "Withdrawal synced to Firestore: ${withdrawal.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync withdrawal to Firestore: ${e.message}")
            }
        }
    }

    fun syncMessage(message: MessageEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val msgMap = hashMapOf(
                    "id" to message.id,
                    "problemId" to message.problemId,
                    "senderId" to message.senderId,
                    "receiverId" to message.receiverId,
                    "senderName" to message.senderName,
                    "content" to message.content,
                    "timestamp" to message.timestamp
                )
                withTimeoutOrNull(2500L) {
                    db.collection("messages").document(message.id).set(msgMap, SetOptions.merge()).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync message to Firestore: ${e.message}")
            }
        }
    }

    fun syncNotification(notification: NotificationEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val notifMap = mapOf(
                    "id" to notification.id,
                    "userId" to notification.userId,
                    "title" to notification.title,
                    "message" to notification.message,
                    "timestamp" to notification.timestamp,
                    "isRead" to notification.isRead,
                    "relatedProblemId" to notification.relatedProblemId,
                    "targetType" to notification.targetType,
                    "targetId" to notification.targetId,
                    "scheduledFor" to notification.scheduledFor
                )
                db.collection("notifications").document(notification.id).set(notifMap, SetOptions.merge()).await()
                Log.d(TAG, "Notification synced to Firestore: ${notification.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync notification to Firestore: ${e.message}")
            }
        }
    }

    fun syncRating(rating: RatingEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val ratingMap = mapOf(
                    "id" to rating.id,
                    "problemId" to rating.problemId,
                    "problemTitle" to rating.problemTitle,
                    "userId" to rating.userId,
                    "userName" to rating.userName,
                    "solverId" to rating.solverId,
                    "solverName" to rating.solverName,
                    "stars" to rating.stars,
                    "comment" to rating.comment,
                    "raterRole" to rating.raterRole,
                    "createdAt" to rating.createdAt
                )
                db.collection("ratings").document(rating.id).set(ratingMap, SetOptions.merge()).await()
                Log.d(TAG, "Rating synced to Firestore: ${rating.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync rating to Firestore: ${e.message}")
            }
        }
    }

    fun syncTransaction(transaction: TransactionEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val trxMap = mapOf(
                    "id" to transaction.id,
                    "problemId" to transaction.problemId,
                    "problemTitle" to transaction.problemTitle,
                    "userId" to transaction.userId,
                    "solverId" to transaction.solverId,
                    "grossAmount" to transaction.grossAmount,
                    "commissionPercent" to transaction.commissionPercent,
                    "commissionAmount" to transaction.commissionAmount,
                    "netAmount" to transaction.netAmount,
                    "timestamp" to transaction.timestamp
                )
                db.collection("transactions").document(transaction.id).set(trxMap, SetOptions.merge()).await()
                Log.d(TAG, "Transaction synced to Firestore: ${transaction.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync transaction to Firestore: ${e.message}")
            }
        }
    }

    fun syncEscrow(escrow: EscrowEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val escrowMap = mapOf(
                    "id" to escrow.id,
                    "problemId" to escrow.problemId,
                    "problemTitle" to escrow.problemTitle,
                    "userId" to escrow.userId,
                    "solverId" to escrow.solverId,
                    "baseAmount" to escrow.baseAmount,
                    "extraAmount" to escrow.extraAmount,
                    "status" to escrow.status,
                    "createdAt" to escrow.createdAt,
                    "releasedAt" to escrow.releasedAt
                )
                db.collection("escrows").document(escrow.id).set(escrowMap, SetOptions.merge()).await()
                Log.d(TAG, "Escrow synced to Firestore: ${escrow.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync escrow to Firestore: ${e.message}")
            }
        }
    }

    fun syncAdditionalCharge(charge: AdditionalChargeEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val chargeMap = mapOf(
                    "id" to charge.id,
                    "problemId" to charge.problemId,
                    "solverId" to charge.solverId,
                    "userId" to charge.userId,
                    "reason" to charge.reason,
                    "amount" to charge.amount,
                    "status" to charge.status,
                    "createdAt" to charge.createdAt,
                    "respondedAt" to charge.respondedAt
                )
                db.collection("additional_charges").document(charge.id).set(chargeMap, SetOptions.merge()).await()
                Log.d(TAG, "Additional charge synced to Firestore: ${charge.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync additional charge to Firestore: ${e.message}")
            }
        }
    }

    fun syncReputationEvent(event: ReputationEventEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val eventMap = mapOf(
                    "id" to event.id,
                    "userId" to event.userId,
                    "eventType" to event.eventType,
                    "problemId" to event.problemId,
                    "scoreChange" to event.scoreChange,
                    "scoreAfter" to event.scoreAfter,
                    "note" to event.note,
                    "createdAt" to event.createdAt
                )
                db.collection("reputation_events").document(event.id).set(eventMap, SetOptions.merge()).await()
                Log.d(TAG, "Reputation event synced to Firestore: ${event.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync reputation event to Firestore: ${e.message}")
            }
        }
    }

    fun deleteFromCloud(collection: String, documentId: String) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                withTimeoutOrNull(2500L) {
                    db.collection(collection).document(documentId).delete().await()
                }
                Log.d(TAG, "Deleted from Firestore: $collection/$documentId")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to delete $collection/$documentId from Firestore: ${e.message}")
            }
        }
    }

    /**
     * একাধিক শর্তে ম্যাচ করা ডকুমেন্ট খুঁজে ব্যাচে ডিলিট করে (যেমন নোটিফিকেশন গ্রুপ, যেটার কোনো
     * একটাই ফিক্সড ডকুমেন্ট আইডি নেই, বরং title+timestamp দিয়ে খুঁজে বের করতে হয়)
     */
    suspend fun deleteMatchingFromCloud(collection: String, field: String, value: Any) {
        try {
            val db = requireDb() ?: return
            withTimeoutOrNull(3000L) {
                val snapshot = db.collection(collection).whereEqualTo(field, value).get().await()
                if (!snapshot.isEmpty) {
                    val batch = db.batch()
                    for (doc in snapshot.documents) {
                        batch.delete(doc.reference)
                    }
                    batch.commit().await()
                }
            }
            Log.d(TAG, "Deleted matching docs from $collection where $field=$value")
        } catch (e: Exception) {
            Log.w(TAG, "Failed to delete matching docs from $collection: ${e.message}")
        }
    }

    fun syncAllLocalToFirestore(
        users: List<UserEntity>,
        problems: List<ProblemEntity>,
        bids: List<BidEntity>,
        withdrawals: List<WithdrawalEntity>
    ) {
        syncScope.launch {
            try {
                users.forEach { syncUser(it) }
                problems.forEach { syncProblem(it) }
                bids.forEach { syncBid(it) }
                withdrawals.forEach { syncWithdrawal(it) }
                Log.d(TAG, "Batch sync of all local data to Firestore initiated.")
            } catch (e: Exception) {
                Log.w(TAG, "Batch sync failed: ${e.message}")
            }
        }
    }

    suspend fun clearAllCloudData(): Boolean {
        return try {
            val db = requireDb() ?: return false
            val collections = listOf(
                "users",
                "problems",
                "bids",
                "withdrawals",
                "messages",
                "notifications",
                "categories",
                "ratings",
                "transactions",
                "escrows",
                "additional_charges",
                "reputation_events",
                "reports"
            )

            for (colName in collections) {
                try {
                    val snapshot = db.collection(colName).get().await()
                    if (!snapshot.isEmpty) {
                        val batch = db.batch()
                        for (doc in snapshot.documents) {
                            batch.delete(doc.reference)
                        }
                        batch.commit().await()
                    }
                    Log.d(TAG, "Cleared cloud collection: $colName")
                } catch (ce: Exception) {
                    Log.w(TAG, "Error clearing collection $colName: ${ce.message}")
                }
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear all cloud data: ${e.message}")
            false
        }
    }
}
