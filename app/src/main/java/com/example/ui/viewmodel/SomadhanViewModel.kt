package com.example.ui.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.firebase.FirebaseApp
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.tasks.await
import com.example.data.database.AppDatabase
import com.example.data.local.SolverReminderPrefs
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
import com.example.data.entity.TransactionEntity
import com.example.data.entity.UserEntity
import com.example.data.entity.WithdrawalEntity
import com.example.data.repository.FirebaseSyncManager
import com.example.data.repository.FirestoreAdminMetrics
import com.example.data.repository.SomadhanRepository
import com.example.data.security.PasswordHasher
import com.example.util.AiMatcherUtil
import com.example.util.DistanceUtil
import com.example.util.LocationFetchResult
import com.example.util.LocationHelper
import com.example.util.LocationResult
import com.example.util.OtpSendResult
import com.example.util.OtpService
import com.example.util.OtpVerifyResult
import com.example.worker.ScheduledNotificationWorker
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class BidBlockReason {
    NOT_SOLVER,
    POST_OWNER,
    BANNED,
    RESTRICTED,
    POST_NOT_OPEN,
    CATEGORY_MISMATCH,
    LOCATION_UNAVAILABLE,
    TOO_FAR,
    KYC_REQUIRED,
    ALREADY_BID,
    INVALID_BUDGET
}

data class BidEligibility(
    val canBid: Boolean,
    val reason: BidBlockReason? = null,
    val calculatedDistanceKm: Double? = null
)

class SomadhanViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = SomadhanRepository(AppDatabase.getDatabase(application))
    private val sharedPrefs = application.getSharedPreferences("somadhan_session", Context.MODE_PRIVATE)

    private var userDataJobs: MutableList<Job> = mutableListOf()

    // Current User Session
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    // Session restore state
    private val _isSessionRestored = MutableStateFlow(false)
    val isSessionRestored: StateFlow<Boolean> = _isSessionRestored.asStateFlow()

    // Real-time user GPS location
    private val _liveLocation = MutableStateFlow<LocationResult>(
        LocationHelper.BD_DEFAULT_LOCATIONS.first()
    )
    val liveLocation: StateFlow<LocationResult> = _liveLocation.asStateFlow()

    // Real-time location updating indicator for 10-second ticker & manual refresh
    private val _isLocationUpdating = MutableStateFlow(false)
    val isLocationUpdating: StateFlow<Boolean> = _isLocationUpdating.asStateFlow()

    // Refreshing state
    private val _isRefreshing = MutableStateFlow(false)
    val isRefreshing: StateFlow<Boolean> = _isRefreshing.asStateFlow()

    // Categories (Unfiltered for Admin and system lookup)
    val allCategories: StateFlow<List<CategoryEntity>> = repository.getAllCategories()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active Categories (only isActive == true)
    val activeCategories: StateFlow<List<CategoryEntity>> = allCategories.map { list ->
        list.filter { it.isActive }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Set of Active Category IDs for fast filtering
    val activeCategoryIds: StateFlow<Set<String>> = activeCategories.map { list ->
        list.map { it.id }.toSet()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptySet())

    // Platform Settings
    val allPlatformSettings: StateFlow<List<PlatformSettingEntity>> = repository.getAllSettings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Maintenance Mode StateFlow
    val isMaintenanceMode: StateFlow<Boolean> = allPlatformSettings.map { list ->
        list.find { it.key == "maintenance_mode" }?.value == "true"
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    // Maintenance Notice Message StateFlow
    val maintenanceMessage: StateFlow<String> = allPlatformSettings.map { list ->
        list.find { it.key == "maintenance_message" }?.value?.takeIf { it.isNotBlank() }
            ?: "অ্যাপটির রক্ষণাবেক্ষণ ও সার্ভার আপগ্রেডের কাজ চলছে। শীঘ্রই স্বাভাবিক সেবা চালু হবে। আপনার সহযোগিতার জন্য ধন্যবাদ।"
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        "অ্যাপটির রক্ষণাবেক্ষণ ও সার্ভার আপগ্রেডের কাজ চলছে। শীঘ্রই স্বাভাবিক সেবা চালু হবে। আপনার সহযোগিতার জন্য ধন্যবাদ।"
    )

    // Physical Category Radius Range in KM (Admin controlled)
    val physicalCategoryRadiusKm: StateFlow<Double> = allPlatformSettings.map { list ->
        list.find { it.key == "physical_category_radius_km" }?.value?.toDoubleOrNull() ?: 10.0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10.0)

    // Platform Commission Percent (Admin controlled)
    val platformCommissionPercent: StateFlow<Double> = allPlatformSettings.map { list ->
        list.find { it.key == "commission_percent" }?.value?.toDoubleOrNull() ?: 10.0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 10.0)

    // Minimum Withdrawal Amount in Taka (Admin controlled)
    val minWithdrawalAmount: StateFlow<Double> = allPlatformSettings.map { list ->
        list.find { it.key == "min_withdrawal" }?.value?.toDoubleOrNull() ?: 100.0
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 100.0)

    // Platform Urgency Levels (Admin controlled)
    val platformUrgencyLevels: StateFlow<List<String>> = allPlatformSettings.map { list ->
        list.find { it.key == "urgency_levels" }?.value?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }
            ?.takeIf { it.isNotEmpty() }
            ?: listOf("সাধারণ", "জরুরি", "খুব জরুরি")
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), listOf("সাধারণ", "জরুরি", "খুব জরুরি"))

    // All Problems (Unfiltered for Admin and owner history)
    val allProblems: StateFlow<List<ProblemEntity>> = repository.getAllProblems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Active FAQs for Users/Solvers (isActive = 1, sorted by displayOrder ASC)
    val activeFaqs: StateFlow<List<FaqEntity>> = repository.getActiveFaqs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // All FAQs for Admin management
    val allFaqsForAdmin: StateFlow<List<FaqEntity>> = repository.getAllFaqsForAdmin()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Open Problems (Filtered by activeCategoryIds so inactive categories are automatically hidden from all public & solver feeds)
    val openProblems: StateFlow<List<ProblemEntity>> = combine(
        repository.getOpenProblems(),
        activeCategoryIds
    ) { problems, activeIds ->
        problems.filter { activeIds.contains(it.categoryId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Completed Problems (Filtered by activeCategoryIds for public/solver feeds)
    val completedProblems: StateFlow<List<ProblemEntity>> = combine(
        repository.getCompletedProblems(),
        activeCategoryIds
    ) { problems, activeIds ->
        problems.filter { activeIds.contains(it.categoryId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User Home Category Filter (Single-select category filter for User Home)
    private val _userFilterCategory = MutableStateFlow<String?>(null)
    val userFilterCategory: StateFlow<String?> = _userFilterCategory.asStateFlow()

    // Solver Search Query
    private val _solverSearchQuery = MutableStateFlow("")
    val solverSearchQuery: StateFlow<String> = _solverSearchQuery.asStateFlow()

    // Solver All-Posts Feed Filter Category
    private val _solverFeedFilterCategory = MutableStateFlow<String?>(null)
    val solverFeedFilterCategory: StateFlow<String?> = _solverFeedFilterCategory.asStateFlow()

    // Solver Matched Categories set
    val solverSelectedCategoryIds: StateFlow<List<String>> = _currentUser.combine(allCategories) { user, _ ->
        user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() } ?: emptyList()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    /**
     * Shared helper function to verify if an active problem is visible to a solver.
     * Criteria:
     * - Status must be OPEN or IN_PROGRESS (eligible active work)
     * - If physical: distance from solver's location <= radiusKm (Admin dynamic setting)
     * - If virtual: no distance restriction (visible nationwide across Bangladesh)
     */
    fun isProblemVisibleToSolver(
        problem: ProblemEntity,
        solverLat: Double,
        solverLon: Double,
        radiusKm: Double = physicalCategoryRadiusKm.value
    ): Boolean {
        if (problem.status != "OPEN" && problem.status != "IN_PROGRESS") return false
        if (!problem.isPhysical) return true
        if (solverLat == 0.0 && solverLon == 0.0) return false
        val distance = DistanceUtil.calculateDistanceKm(
            lat1 = solverLat,
            lon1 = solverLon,
            lat2 = problem.latitude,
            lon2 = problem.longitude
        )
        return distance <= radiusKm
    }

    // Real-time Active Post Counts per Category (Admin radius physical / Nationwide virtual for Solvers, Nationwide for regular Users, active categories only)
    val categoryActivePostCounts: StateFlow<Map<String, Int>> = combine(
        _currentUser,
        _liveLocation,
        openProblems,
        physicalCategoryRadiusKm
    ) { user, liveLoc, problems, radiusKm ->
        val isSolver = user?.role == "SOLVER"
        val solverLat = if (liveLoc.latitude != 0.0) liveLoc.latitude else (user?.latitude ?: 0.0)
        val solverLon = if (liveLoc.longitude != 0.0) liveLoc.longitude else (user?.longitude ?: 0.0)

        problems
            .filter { problem ->
                if (isSolver) {
                    isProblemVisibleToSolver(problem, solverLat, solverLon, radiusKm)
                } else {
                    // Regular users see all active problems nationwide without distance restriction
                    true
                }
            }
            .groupingBy { it.categoryId }
            .eachCount()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())

    // Solver Matched Active Problems (Admin dynamic radius real-time distance matching for physical jobs)
    val solverMatchedProblems: StateFlow<List<ProblemEntity>> = combine(
        combine(_currentUser, _liveLocation, physicalCategoryRadiusKm) { user, liveLoc, radiusKm ->
            Triple(user, liveLoc, radiusKm)
        },
        openProblems,
        _solverSearchQuery,
        allCategories
    ) { (user, liveLoc, radiusKm), problems, searchQuery, categories ->
        if (user == null || user.role != "SOLVER") return@combine emptyList()

        val selectedCatIds = user.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        if (selectedCatIds.isEmpty()) return@combine emptyList()

        val categoryMatched = problems.filter { selectedCatIds.contains(it.categoryId) }

        // Use latest real-time GPS coordinates; fallback to user's saved DB coordinates
        val solverLat = if (liveLoc.latitude != 0.0) liveLoc.latitude else user.latitude
        val solverLon = if (liveLoc.longitude != 0.0) liveLoc.longitude else user.longitude

        val locationFiltered = categoryMatched.filter { post ->
            if (post.isPhysical) {
                val distance = DistanceUtil.calculateDistanceKm(
                    lat1 = solverLat,
                    lon1 = solverLon,
                    lat2 = post.latitude,
                    lon2 = post.longitude
                )
                distance <= radiusKm
            } else {
                true
            }
        }

        if (searchQuery.isNotBlank()) {
            AiMatcherUtil.searchSimilarProblems(searchQuery, locationFiltered, categories)
        } else {
            locationFiltered
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Alias for solver matched problems feed
    val solverFilteredProblems: StateFlow<List<ProblemEntity>> = solverMatchedProblems

    // Solver Matched Completed Problems (Rule 6.1 & 6.2)
    val solverMatchedCompletedProblems: StateFlow<List<ProblemEntity>> = combine(
        _currentUser,
        completedProblems
    ) { user, compList ->
        if (user == null || user.role != "SOLVER") return@combine emptyList()
        val selectedCatIds = user.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }.toSet()
        compList.filter { selectedCatIds.contains(it.categoryId) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Solver All Posts Feed: Admin dynamic KM logic for physical jobs, nationwide for virtual, ALL categories, sorted by recent first
    val solverAllPostsFeed: StateFlow<List<ProblemEntity>> = combine(
        combine(openProblems, _solverFeedFilterCategory, _solverSearchQuery) { probs, filterCat, searchQuery ->
            Triple(probs, filterCat, searchQuery)
        },
        combine(allCategories, _currentUser, _liveLocation, physicalCategoryRadiusKm) { cats, user, liveLoc, radiusKm ->
            object {
                val categories = cats
                val user = user
                val liveLoc = liveLoc
                val radiusKm = radiusKm
            }
        }
    ) { feedQuery, feedEnv ->
        val problems = feedQuery.first
        val filterCat = feedQuery.second
        val searchQuery = feedQuery.third
        val categories = feedEnv.categories
        val user = feedEnv.user
        val liveLoc = feedEnv.liveLoc
        val radiusKm = feedEnv.radiusKm

        val solverLat = if (liveLoc.latitude != 0.0) liveLoc.latitude else (user?.latitude ?: 0.0)
        val solverLon = if (liveLoc.longitude != 0.0) liveLoc.longitude else (user?.longitude ?: 0.0)

        // Dynamic KM for physical jobs within radius, nationwide for virtual jobs
        var list = problems.filter { problem ->
            if (!problem.isPhysical) {
                true
            } else if (solverLat != 0.0 && solverLon != 0.0 && problem.latitude != 0.0 && problem.longitude != 0.0) {
                DistanceUtil.calculateDistanceKm(solverLat, solverLon, problem.latitude, problem.longitude) <= radiusKm
            } else {
                true
            }
        }

        // Category filter (if solver selects a specific category from dropdown/filter)
        if (!filterCat.isNullOrBlank()) {
            list = list.filter { it.categoryId == filterCat }
        }

        if (searchQuery.isNotBlank()) {
            list = AiMatcherUtil.searchSimilarProblems(searchQuery, list, categories)
        }

        // Recent posts first
        list.sortedByDescending { it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // User Filtered Open Problems
    val userFilteredProblems: StateFlow<List<ProblemEntity>> = combine(
        openProblems,
        _userFilterCategory
    ) { problems, filterCat ->
        if (filterCat.isNullOrBlank()) {
            problems
        } else {
            problems.filter { it.categoryId == filterCat }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Notifications
    private val _notifications = MutableStateFlow<List<NotificationEntity>>(emptyList())
    val notifications: StateFlow<List<NotificationEntity>> = _notifications.asStateFlow()

    val allAdminNotifications: StateFlow<List<NotificationEntity>> = repository.getAllNotifications()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _unreadNotificationCount = MutableStateFlow(0)
    val unreadNotificationCount: StateFlow<Int> = _unreadNotificationCount.asStateFlow()

    private val _unreadProblemNotificationCount = MutableStateFlow(0)
    val unreadProblemNotificationCount: StateFlow<Int> = _unreadProblemNotificationCount.asStateFlow()

    // Active problem & detail
    private val _selectedProblem = MutableStateFlow<ProblemEntity?>(null)
    val selectedProblem: StateFlow<ProblemEntity?> = _selectedProblem.asStateFlow()

    private val _problemBids = MutableStateFlow<List<BidEntity>>(emptyList())
    val problemBids: StateFlow<List<BidEntity>> = _problemBids.asStateFlow()

    private val _problemMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val problemMessages: StateFlow<List<MessageEntity>> = _problemMessages.asStateFlow()

    // All messages for conversation list
    private val _userConversations = MutableStateFlow<List<MessageEntity>>(emptyList())
    val userConversations: StateFlow<List<MessageEntity>> = _userConversations.asStateFlow()

    // Reviews given by User
    private val _userGivenReviews = MutableStateFlow<List<RatingEntity>>(emptyList())
    val userGivenReviews: StateFlow<List<RatingEntity>> = _userGivenReviews.asStateFlow()

    private val _userReceivedReviews = MutableStateFlow<List<RatingEntity>>(emptyList())
    val userReceivedReviews: StateFlow<List<RatingEntity>> = _userReceivedReviews.asStateFlow()

    private val _dismissedReminderIds = MutableStateFlow<Set<String>>(emptySet())
    val dismissedReminderIds: StateFlow<Set<String>> = _dismissedReminderIds.asStateFlow()

    // Reviews received by Solver
    private val _solverReceivedReviews = MutableStateFlow<List<RatingEntity>>(emptyList())
    val solverReceivedReviews: StateFlow<List<RatingEntity>> = _solverReceivedReviews.asStateFlow()

    // Reviews given by Solver
    private val _solverGivenReviews = MutableStateFlow<List<RatingEntity>>(emptyList())
    val solverGivenReviews: StateFlow<List<RatingEntity>> = _solverGivenReviews.asStateFlow()

    // Completed jobs by Solver
    private val _solverCompletedJobs = MutableStateFlow<List<ProblemEntity>>(emptyList())
    val solverCompletedJobs: StateFlow<List<ProblemEntity>> = _solverCompletedJobs.asStateFlow()

    // Platform Recent Completed Jobs (matching solver skills/categories, top 3)
    val platformRecentCompletedJobs: StateFlow<List<ProblemEntity>> = combine(
        completedProblems,
        _currentUser
    ) { problems: List<ProblemEntity>, user: UserEntity? ->
        val myCats = user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        problems.filter { problem ->
            problem.status == "COMPLETED" && (myCats.isEmpty() || problem.categoryId in myCats)
        }
            .sortedByDescending { it.completedAt ?: it.createdAt }
            .take(3)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Platform Matched Completed Jobs (all completed jobs in solver's categories)
    val platformMatchedCompletedJobs: StateFlow<List<ProblemEntity>> = combine(
        completedProblems,
        _currentUser
    ) { problems: List<ProblemEntity>, user: UserEntity? ->
        val myCats = user?.solverCategories?.split(",")?.map { it.trim() }?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
        problems.filter { problem ->
            problem.status == "COMPLETED" && (myCats.isEmpty() || problem.categoryId in myCats)
        }
            .sortedByDescending { it.completedAt ?: it.createdAt }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Solver Bids
    private val _solverBids = MutableStateFlow<List<BidEntity>>(emptyList())
    val solverBids: StateFlow<List<BidEntity>> = _solverBids.asStateFlow()

    // Solver Withdrawals
    private val _solverWithdrawals = MutableStateFlow<List<WithdrawalEntity>>(emptyList())
    val solverWithdrawals: StateFlow<List<WithdrawalEntity>> = _solverWithdrawals.asStateFlow()

    // User Escrows
    private val _userEscrows = MutableStateFlow<List<EscrowEntity>>(emptyList())
    val userEscrows: StateFlow<List<EscrowEntity>> = _userEscrows.asStateFlow()

    // User Transactions
    private val _userTransactions = MutableStateFlow<List<TransactionEntity>>(emptyList())
    val userTransactions: StateFlow<List<TransactionEntity>> = _userTransactions.asStateFlow()

    // Admin Withdrawals
    val allWithdrawals: StateFlow<List<WithdrawalEntity>> = repository.getAllWithdrawals()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Users List
    val allUsers: StateFlow<List<UserEntity>> = repository.getAllUsers()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Transactions List
    val allTransactions: StateFlow<List<TransactionEntity>> = repository.getAllTransactions()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin All Bids
    val allBids: StateFlow<List<BidEntity>> = repository.getAllBids()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Cancelled Bids
    val allCancelledBids: StateFlow<List<BidEntity>> = repository.getAllCancelledBids()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allHeldEscrows: StateFlow<List<EscrowEntity>> = repository.getAllHeldEscrows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allRefundedEscrows: StateFlow<List<EscrowEntity>> = repository.getAllRefundedEscrows()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val allAdditionalCharges: StateFlow<List<AdditionalChargeEntity>> = repository.getAllAdditionalCharges()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin All Ratings
    val allRatings: StateFlow<List<RatingEntity>> = repository.getAllRatings()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Admin Audit Logs
    val recentAuditLogs: StateFlow<List<AdminAuditLogEntity>> = repository.getRecentAuditLogs()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // Real-time Firestore Admin Metrics (Dynamically updating without manual reload)
    val firestoreAdminMetrics: StateFlow<FirestoreAdminMetrics> = combine(
        FirebaseSyncManager.liveMetrics,
        combine(allUsers, allProblems, allBids) { users, probs, bids ->
            Triple(users, probs, bids)
        },
        allWithdrawals,
        platformCommissionPercent
    ) { live, localData, localWithdrawals, commissionPct ->
        val localUsers = localData.first
        val localProblems = localData.second
        val localBids = localData.third
        if (live.totalUsers > 0 || live.totalProblems > 0 || live.totalBids > 0) {
            live
        } else {
            val totalUsers = localUsers.size
            val totalSolvers = localUsers.count { it.role == "SOLVER" }
            val totalProblems = localProblems.size
            val openProblems = localProblems.count { it.status == "OPEN" }
            val completedProblems = localProblems.count { it.status == "COMPLETED" }
            val inProgressProblems = localProblems.count { it.status == "IN_PROGRESS" }
            val totalBids = localBids.size
            val pendingBids = localBids.count { it.status == "PENDING" }
            val acceptedBids = localBids.count { it.status == "ACCEPTED" }
            val totalVolume = localProblems.filter { it.status == "COMPLETED" }.sumOf { it.acceptedAmount ?: 0.0 }
            val platformRev = totalVolume * (commissionPct / 100.0)
            val pendingWith = localWithdrawals.count { it.status == "PENDING" }
            val compWith = localWithdrawals.filter { it.status == "COMPLETED" }.sumOf { it.amount }

            val catProbCounts = mutableMapOf<String, Int>()
            localProblems.forEach { p ->
                val name = p.categoryName.ifBlank { "অন্যান্য" }
                catProbCounts[name] = (catProbCounts[name] ?: 0) + 1
            }

            val catBidCounts = mutableMapOf<String, Int>()
            localBids.forEach { b ->
                val prob = localProblems.find { it.id == b.problemId }
                val name = prob?.categoryName?.ifBlank { "সাধারণ" } ?: "সাধারণ"
                catBidCounts[name] = (catBidCounts[name] ?: 0) + 1
            }

            FirestoreAdminMetrics(
                totalUsers = totalUsers,
                totalSolvers = totalSolvers,
                totalClients = totalUsers - totalSolvers,
                totalProblems = totalProblems,
                openProblems = openProblems,
                completedProblems = completedProblems,
                inProgressProblems = inProgressProblems,
                totalBids = totalBids,
                pendingBids = pendingBids,
                acceptedBids = acceptedBids,
                totalTransactionVolume = totalVolume,
                platformRevenue = platformRev,
                pendingWithdrawals = pendingWith,
                completedWithdrawals = compWith,
                isConnected = live.isConnected,
                lastSyncTimestamp = System.currentTimeMillis(),
                syncStatusMessage = if (live.isConnected) "Firestore ক্লাউড রিয়েল-টাইম লাইভ" else "লোকাল সিঙ্ক সক্রিয়",
                categoryProblemCounts = catProbCounts,
                categoryBidCounts = catBidCounts
            )
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), FirestoreAdminMetrics())

    // UI Message / Toast state
    private val _uiToast = MutableStateFlow<String?>(null)
    val uiToast: StateFlow<String?> = _uiToast.asStateFlow()

    private var locationTrackingJob: Job? = null

    init {
        viewModelScope.launch {
            repository.ensureCategoriesSeeded()
            repository.ensureFaqsSeeded()
        }
        restoreSession()
        startContinuousLocationTracking()
    }

    /**
     * Starts continuous, lifecycle-aware, 10-second real-time GPS tracking.
     * Continuously collects GPS updates every 10 seconds,
     * updates liveLocation StateFlow, and automatically syncs new coordinates into
     * the logged-in UserEntity in Room database on Dispatchers.IO.
     */
    fun startContinuousLocationTracking() {
        locationTrackingJob?.cancel()
        locationTrackingJob = viewModelScope.launch {
            try {
                // Immediate fetch on startup without popup toast
                _isLocationUpdating.value = true
                val initialRes = LocationHelper.getCurrentLocation(getApplication())
                if (initialRes is LocationFetchResult.Success) {
                    val initialLoc = initialRes.location
                    _liveLocation.value = initialLoc
                    syncUserLocationToDb(initialLoc)
                }
            } catch (_: Throwable) {
            } finally {
                delay(1000)
                _isLocationUpdating.value = false
            }

            try {
                LocationHelper.observeRealtimeLocation(getApplication())
                    .collect { loc ->
                        // 10-second automatic ticker: visually shows "আপডেট হচ্ছে..." and updates data everywhere without popup toast
                        _isLocationUpdating.value = true
                        _liveLocation.value = loc
                        syncUserLocationToDb(loc)
                        delay(1200)
                        _isLocationUpdating.value = false
                    }
            } catch (_: Throwable) {}
        }
    }

    private suspend fun syncUserLocationToDb(loc: LocationResult) {
        val user = _currentUser.value ?: return
        val distKm = if (user.latitude != 0.0 && user.longitude != 0.0) {
            DistanceUtil.calculateDistanceKm(user.latitude, user.longitude, loc.latitude, loc.longitude)
        } else {
            1.0 // Force initial update if not set yet
        }

        // Update user in Room DB if location coordinates or address changed
        if (distKm >= 0.01 || user.latitude == 0.0 || user.longitude == 0.0 || user.address != loc.address) {
            withContext(Dispatchers.IO) {
                val updatedUser = user.copy(
                    latitude = loc.latitude,
                    longitude = loc.longitude,
                    address = loc.address,
                    updatedAt = System.currentTimeMillis()
                )
                repository.updateUser(updatedUser)
                withContext(Dispatchers.Main) {
                    _currentUser.value = updatedUser
                }
                try {
                    FirebaseSyncManager.syncUser(updatedUser)
                } catch (_: Throwable) {}
            }
        }
    }

    fun stopContinuousLocationTracking() {
        locationTrackingJob?.cancel()
        locationTrackingJob = null
    }

    fun refreshLiveLocation(showToast: Boolean = true) {
        viewModelScope.launch {
            _isLocationUpdating.value = true
            try {
                val res = LocationHelper.getCurrentLocation(getApplication())
                if (res is LocationFetchResult.Success) {
                    val loc = res.location
                    _liveLocation.value = loc
                    syncUserLocationToDb(loc)
                    if (showToast) {
                        _uiToast.value = "📍 বর্তমান অবস্থান: ${loc.address}"
                    }
                } else if (res is LocationFetchResult.PermissionDenied && showToast) {
                    _uiToast.value = "অনুগ্রহ করে ডিভাইসের লোকেশন পারমিশন চালু করুন"
                }
            } catch (_: Throwable) {
                if (showToast) {
                    _uiToast.value = "লোকেশন রিফ্রেশ করা যায়নি"
                }
            } finally {
                delay(1200)
                _isLocationUpdating.value = false
            }
        }
    }

    fun setManualLocation(loc: LocationResult) {
        viewModelScope.launch {
            _liveLocation.value = loc
            syncUserLocationToDb(loc)
            _uiToast.value = "📍 লোকেশন সেট করা হয়েছে: ${loc.address}"
        }
    }

    private fun restoreSession() {
        viewModelScope.launch {
            try {
                val savedUserId = sharedPrefs.getString("saved_user_id", null)
                if (!savedUserId.isNullOrBlank()) {
                    val user = repository.getUserById(savedUserId)
                    if (user != null) {
                        _currentUser.value = user
                        observeUserData(user.id)
                    }
                }
            } catch (_: Throwable) {
            } finally {
                _isSessionRestored.value = true
            }
        }
    }

    fun refreshData() {
        viewModelScope.launch {
            _isRefreshing.value = true
            try {
                // 1. Proactively pull latest data from Firestore cloud into Room
                FirebaseSyncManager.pullAllCloudDataToLocal()

                // 2. Reload current user from local database if logged in
                val userId = _currentUser.value?.id
                if (userId != null) {
                    val freshUser = repository.getUserById(userId)
                    if (freshUser != null) {
                        _currentUser.value = freshUser
                    }
                }

                // 3. Reload selected problem if currently viewing
                _selectedProblem.value?.id?.let { probId ->
                    selectProblem(probId)
                }

                // Minimal delay for smooth visual feedback
                delay(300)
                showToast("ডেটা রিফ্রেশ সম্পন্ন হয়েছে।")
            } catch (e: Exception) {
                Log.e("SomadhanViewModel", "Refresh data failed: ${e.message}", e)
                showToast("রিফ্রেশ করতে সমস্যা হয়েছে, ইন্টারনেট সংযোগ পরীক্ষা করুন।")
            } finally {
                _isRefreshing.value = false
            }
        }
    }

    fun clearToast() {
        _uiToast.value = null
    }

    fun showToast(message: String) {
        _uiToast.value = message
    }

    fun triggerCloudSync() {
        viewModelScope.launch {
            _isRefreshing.value = true
            // 1. Pull latest data from Firestore cloud into Room
            FirebaseSyncManager.pullAllCloudDataToLocal()

            // 2. Sync local changes to cloud
            val users = repository.getAllUsers().firstOrNull() ?: emptyList()
            val problems = repository.getAllProblems().firstOrNull() ?: emptyList()
            val bids = repository.getAllBids().firstOrNull() ?: emptyList()
            val withdrawals = repository.getAllWithdrawals().firstOrNull() ?: emptyList()

            FirebaseSyncManager.syncAllLocalToFirestore(users, problems, bids, withdrawals)
            FirebaseSyncManager.startRealtimeListeners()
            _isRefreshing.value = false
            showToast("ক্লাউড সিঙ্ক সফলভাবে সম্পন্ন হয়েছে!")
        }
    }

    fun setUserFilterCategory(categoryId: String?) {
        _userFilterCategory.value = categoryId
    }

    fun setSolverFeedFilterCategory(categoryId: String?) {
        _solverFeedFilterCategory.value = categoryId
    }

    fun setSolverSearchQuery(query: String) {
        _solverSearchQuery.value = query
    }

    // ---------------- AUTH METHODS ----------------

    /**
     * Checks [enteredPass] against the user's stored password, which may be
     * either a bcrypt hash (new accounts) or plaintext (legacy accounts
     * created before hashing was introduced). On a successful legacy match,
     * transparently re-saves the password as a bcrypt hash — locally and in
     * Firestore — so the account is migrated the moment the owner proves
     * they know the password.
     */
    private suspend fun verifyPassword(user: UserEntity, enteredPass: String): Boolean {
        return if (PasswordHasher.isHashed(user.password)) {
            PasswordHasher.verify(enteredPass, user.password)
        } else {
            val matches = user.password == enteredPass
            if (matches) {
                repository.migrateLegacyPlaintextPassword(user, enteredPass)
            }
            matches
        }
    }

    /**
     * Step 1: Validate login credentials (phone/password) without creating a session.
     * Returns the user entity if credentials are valid so the caller can send OTP.
     * Checks local Room DB first, and falls back to Firestore if the user registered on another device.
     */
    fun validateLoginCredentials(
        phone: String,
        pass: String,
        onSuccess: (UserEntity) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            // 1. Fast path: check this device's local database first.
            var user = repository.getUserByPhone(phone.trim())

            // 2. Not found locally — this account may have been created on a
            // different device. Check Firestore before giving up.
            if (user == null) {
                val cloudUser = FirebaseSyncManager.fetchUserByCredentialFromCloud(phone.trim(), "")
                if (cloudUser != null) {
                    // Cache it locally so this device can log in offline next time.
                    repository.cacheUserLocally(cloudUser)
                    user = cloudUser
                }
            }

            if (user == null) {
                onError("এই ফোন নম্বরে কোনো অ্যাকাউন্ট পাওয়া যায়নি। অনুগ্রহ করে রেজিস্ট্রেশন করুন।")
                return@launch
            }
            if (!verifyPassword(user, pass)) {
                onError("পাসওয়ার্ড সঠিক নয়। আবার চেষ্টা করুন।")
                return@launch
            }
            if (user.isBanned) {
                onError("আপনার অ্যাকাউন্টটি সাময়িকভাবে স্থগিত করা হয়েছে। অ্যাডমিনের সাথে যোগাযোগ করুন।")
                return@launch
            }
            onSuccess(user)
        }
    }

    /**
     * Step 2: Complete login session creation after OTP is verified successfully.
     * Saves user ID to SharedPreferences for persistent session across app restarts.
     */
    fun completeLoginAfterOtp(
        user: UserEntity,
        onSuccess: () -> Unit
    ) {
        _currentUser.value = user
        sharedPrefs.edit().putString("saved_user_id", user.id).apply()
        observeUserData(user.id)
        startContinuousLocationTracking()
        clearOtp(user.phone)
        onSuccess()
    }

    fun register(
        name: String,
        phone: String,
        email: String,
        pass: String,
        role: String,
        lat: Double,
        lon: Double,
        address: String,
        solverCategories: List<String>,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            if (name.isBlank() || phone.isBlank() || email.isBlank() || pass.isBlank() || address.isBlank()) {
                onError("সকল তথ্য প্রদান করা আবশ্যক।")
                return@launch
            }
            if (role == "SOLVER" && (solverCategories.isEmpty() || solverCategories.size > 3)) {
                onError("সমাধানকারী হিসেবে সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে হবে।")
                return@launch
            }

            val result = repository.registerUser(
                name = name,
                phone = phone,
                email = email,
                password = pass,
                role = role,
                latitude = lat,
                longitude = lon,
                address = address,
                solverCategories = solverCategories
            )

            result.onSuccess { user ->
                _currentUser.value = user
                sharedPrefs.edit().putString("saved_user_id", user.id).apply()
                observeUserData(user.id)
                startContinuousLocationTracking()
                onSuccess()
            }.onFailure {
                onError(it.message ?: "রেজিস্ট্রেশন ব্যর্থ হয়েছে।")
            }
        }
    }

    fun logout() {
        userDataJobs.forEach { it.cancel() }
        userDataJobs.clear()
        stopContinuousLocationTracking()
        sharedPrefs.edit().remove("saved_user_id").apply()
        _currentUser.value = null
        _selectedProblem.value = null
        _problemBids.value = emptyList()
        _problemMessages.value = emptyList()
        _dismissedReminderIds.value = emptySet()
        _userEscrows.value = emptyList()
        _userTransactions.value = emptyList()
        _solverWithdrawals.value = emptyList()
    }

    fun dismissSolverRatingReminder(context: Context, problemId: String) {
        val solverId = _currentUser.value?.id ?: return
        viewModelScope.launch {
            SolverReminderPrefs.markDismissed(context, solverId, problemId)
            _dismissedReminderIds.value = _dismissedReminderIds.value + problemId
        }
    }

    private fun observeUserData(userId: String) {
        userDataJobs.forEach { it.cancel() }
        userDataJobs.clear()

        viewModelScope.launch {
            _dismissedReminderIds.value = SolverReminderPrefs.getDismissedJobIds(getApplication(), userId)
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getUserByIdFlow(userId).collect { user ->
                if (user != null) {
                    _currentUser.value = user
                }
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getNotificationsForUser(userId).collect {
                _notifications.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getUnreadNotificationCount(userId).collect {
                _unreadNotificationCount.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getUnreadProblemNotificationCount(userId).collect {
                _unreadProblemNotificationCount.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getAllUserMessages(userId).collect {
                _userConversations.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getRatingsGivenByUser(userId).collect {
                _userGivenReviews.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getRatingsReceivedByUser(userId).collect {
                _userReceivedReviews.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getRatingsReceivedBySolver(userId).collect {
                _solverReceivedReviews.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getRatingsGivenBySolver(userId).collect {
                _solverGivenReviews.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getCompletedProblemsBySolver(userId).collect {
                _solverCompletedJobs.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getBidsBySolver(userId).collect {
                _solverBids.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getWithdrawalsForSolver(userId).collect {
                _solverWithdrawals.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getEscrowsForUser(userId).collect {
                _userEscrows.value = it
            }
        }.also { userDataJobs.add(it) }

        viewModelScope.launch {
            repository.getTransactionsForUser(userId).collect {
                _userTransactions.value = it
            }
        }.also { userDataJobs.add(it) }
    }

    // ---------------- ROLE SWITCHING ----------------

    fun requestSwitchRole(
        onShowCategoryPicker: () -> Unit,
        onSuccess: () -> Unit,
        onError: (String) -> Unit = {}
    ) {
        val user = _currentUser.value ?: return
        if (user.role == "SOLVER") {
            // Currently Solver -> Switch to User directly
            switchRoleToUser(onSuccess = onSuccess)
        } else {
            // Currently User -> Check if solver setup was already completed once
            viewModelScope.launch {
                val hasExisting = repository.hasExistingSolverProfile(user)
                if (hasExisting) {
                    // Already configured categories in the past -> switch directly without asking!
                    switchRoleToSolver(
                        newCategories = emptyList(),
                        onSuccess = onSuccess,
                        onError = {
                            showToast(it)
                            onError(it)
                        }
                    )
                } else {
                    // Very first time switching to Solver -> prompt category selection
                    onShowCategoryPicker()
                }
            }
        }
    }

    fun switchRoleToSolver(newCategories: List<String>, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val hasExistingSolver = repository.hasExistingSolverProfile(user)
            if (!hasExistingSolver && (newCategories.isEmpty() || newCategories.size > 3)) {
                onError("Solver হতে সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে হবে।")
                return@launch
            }
            if (newCategories.isNotEmpty() && newCategories.size > 3) {
                onError("সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে পারবেন।")
                return@launch
            }

            val updated = repository.switchRole(user, "SOLVER", newCategories)
            _currentUser.value = updated
            sharedPrefs.edit().putString("saved_user_id", updated.id).apply()
            observeUserData(updated.id)
            showToast("আপনার রোল সফলভাবে 'সমাধানকারী' তে পরিবর্তিত হয়েছে।")
            onSuccess()
        }
    }

    fun switchRoleToUser(onSuccess: () -> Unit) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = repository.switchRole(user, "USER")
            _currentUser.value = updated
            sharedPrefs.edit().putString("saved_user_id", updated.id).apply()
            observeUserData(updated.id)
            showToast("আপনার রোল সফলভাবে 'ইউজার' এ পরিবর্তিত হয়েছে।")
            onSuccess()
        }
    }

    fun updateSolverSkills(newCategories: List<String>, onSuccess: () -> Unit, onError: (String) -> Unit) {
        val user = _currentUser.value ?: return
        if (newCategories.isEmpty() || newCategories.size > 3) {
            onError("সর্বনিম্ন ১টি এবং সর্বোচ্চ ৩টি ক্যাটাগরি বাছাই করতে হবে।")
            return
        }

        viewModelScope.launch {
            val updated = user.copy(
                solverCategories = newCategories.joinToString(","),
                updatedAt = System.currentTimeMillis()
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            showToast("ক্যাটাগরি সফলভাবে আপডেট করা হয়েছে।")
            onSuccess()
        }
    }

    fun updatePhoneNumber(newPhone: String, onSuccess: () -> Unit, onError: (String) -> Unit) {
        viewModelScope.launch {
            val user = _currentUser.value ?: return@launch
            val existing = repository.getUserByPhoneOrEmail(newPhone.trim(), "")
            if (existing != null && existing.id != user.id) {
                onError("এই নম্বরে ইতোমধ্যে অন্য একটি অ্যাকাউন্ট আছে।")
                return@launch
            }
            val updated = user.copy(phone = newPhone.trim(), updatedAt = System.currentTimeMillis())
            repository.updateUser(updated)
            FirebaseSyncManager.syncUser(updated)
            _currentUser.value = updated
            showToast("মোবাইল নম্বর সফলভাবে পরিবর্তন হয়েছে ✅")
            onSuccess()
        }
    }

    fun updateProfile(
        name: String,
        email: String,
        address: String,
        lat: Double? = null,
        lon: Double? = null,
        profileImage: String? = null,
        onSuccess: () -> Unit
    ) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = user.copy(
                name = name.trim(),
                email = email.trim(),
                address = address.trim(),
                latitude = lat ?: user.latitude,
                longitude = lon ?: user.longitude,
                profileImageUri = profileImage ?: user.profileImageUri,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            showToast("প্রোফাইল তথ্য আপডেট সম্পন্ন হয়েছে।")
            onSuccess()
        }
    }

    fun toggleFavoriteSolver(solverId: String, onResult: (Boolean) -> Unit = {}) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val isNowFav = repository.toggleFavoriteSolver(user.id, solverId)
            val freshUser = repository.getUserById(user.id)
            if (freshUser != null) {
                _currentUser.value = freshUser
            }
            if (isNowFav) {
                showToast("পছন্দের তালিকায় যুক্ত হয়েছে ❤️")
            } else {
                showToast("পছন্দের তালিকা থেকে বাদ দেওয়া হয়েছে")
            }
            onResult(isNowFav)
        }
    }

    suspend fun canFavoriteSolver(solverId: String): Boolean {
        val userId = _currentUser.value?.id ?: return false
        return repository.canFavoriteSolver(userId, solverId)
    }

    suspend fun getCompletedProblemsCountBetween(solverId: String): Int {
        val userId = _currentUser.value?.id ?: return 0
        return repository.getCompletedProblemsBetween(userId, solverId).size
    }

    suspend fun getFavoriteSolvers(): List<UserEntity> {
        val userId = _currentUser.value?.id ?: return emptyList()
        return repository.getFavoriteSolvers(userId)
    }

    // Profile photo upload loading state
    private val _isUploadingProfileImage = MutableStateFlow(false)
    val isUploadingProfileImage: StateFlow<Boolean> = _isUploadingProfileImage.asStateFlow()

    suspend fun uploadProfileImageToFirebase(uri: Uri, userId: String): Result<String> {
        return try {
            val downloadUrl = kotlinx.coroutines.withTimeoutOrNull(2500L) {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                val storage = if (app != null) FirebaseStorage.getInstance(app) else FirebaseStorage.getInstance()
                val storageRef = storage.reference.child("profile_images/${userId}.jpg")
                
                // Upload to Firebase Storage
                storageRef.putFile(uri).await()
                storageRef.downloadUrl.await().toString()
            }
            if (!downloadUrl.isNullOrBlank()) {
                Result.success(downloadUrl)
            } else {
                Result.success(uri.toString())
            }
        } catch (e: Exception) {
            Log.w("SomadhanViewModel", "Fallback to local image URI: ${e.message}")
            Result.success(uri.toString())
        }
    }

    fun uploadAndSaveProfileImage(
        uri: Uri,
        onSuccess: (String) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        val user = _currentUser.value
        if (user == null) {
            val err = "অনুগ্রহ করে প্রথমে লগইন করুন।"
            showToast(err)
            onError(err)
            return
        }

        _isUploadingProfileImage.value = true
        viewModelScope.launch {
            val result = uploadProfileImageToFirebase(uri, user.id)
            _isUploadingProfileImage.value = false
            result.onSuccess { downloadUrl ->
                updateProfileImage(downloadUrl)
                onSuccess(downloadUrl)
            }.onFailure { error ->
                val msg = "ছবি আপলোড ব্যর্থ হয়েছে: ${error.localizedMessage ?: "নেটওয়ার্ক বা ফায়ারবেস সমস্যা"}"
                showToast(msg)
                onError(msg)
            }
        }
    }

    fun updateProfileImage(imageUri: String) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            val updated = user.copy(
                profileImageUri = imageUri,
                updatedAt = System.currentTimeMillis()
            )
            repository.updateUser(updated)
            _currentUser.value = updated
            showToast("প্রোফাইল ছবি সফলভাবে আপডেট করা হয়েছে!")
        }
    }

    // ---------------- PROBLEM CREATION & DETAILS ----------------

    fun createProblem(
        title: String,
        description: String,
        category: CategoryEntity,
        latitude: Double,
        longitude: Double,
        address: String,
        minBudget: Double,
        maxBudget: Double,
        urgency: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value
        if (user == null) {
            onError("অনুগ্রহ করে প্রথমে লগইন করুন।")
            return
        }
        if (user.isBanned) {
            onError("আপনার অ্যাকাউন্টটি ব্যান করা হয়েছে।")
            return
        }
        if (user.isRestricted) {
            onError("আপনার অ্যাকাউন্টটি সাময়িকভাবে রেস্ট্রিক্ট (সীমিত) করা হয়েছে। আপনি নতুন কোনো সমস্যা পোস্ট করতে পারবেন না।")
            return
        }
        if (title.isBlank() || description.isBlank() || address.isBlank()) {
            onError("সকল ফিল্ড পূরণ করা বাধ্যতামূলক।")
            return
        }
        if (minBudget <= 0 || maxBudget < minBudget) {
            onError("সঠিক বাজেট রেঞ্জ প্রদান করুন। (সর্বোচ্চ বাজেট সর্বনিম্ন বাজেটের সমান বা বেশি হতে হবে)")
            return
        }

        viewModelScope.launch {
            repository.createProblem(
                user = user,
                title = title,
                description = description,
                category = category,
                latitude = latitude,
                longitude = longitude,
                address = address,
                minBudget = minBudget,
                maxBudget = maxBudget,
                urgency = urgency
            )
            showToast("সমস্যা সফলভাবে পোস্ট করা হয়েছে!")
            onSuccess()
        }
    }

    fun selectProblem(problemId: String) {
        val cleanId = problemId.trim()
        if (cleanId.isBlank()) {
            _selectedProblem.value = null
            return
        }

        // 1. Immediately populate from in-memory cached problems if available
        val cached = allProblems.value.find { 
            it.id.trim() == cleanId || it.id.equals(cleanId, ignoreCase = true) 
        }
        if (cached != null) {
            _selectedProblem.value = cached
        }

        // 2. Observe local database in real-time
        viewModelScope.launch {
            repository.getProblemByIdFlow(cleanId).collect { problem ->
                if (problem != null) {
                    _selectedProblem.value = problem
                } else if (_selectedProblem.value == null) {
                    val fallback = allProblems.value.find { 
                        it.id.trim() == cleanId || it.id.contains(cleanId) || cleanId.contains(it.id)
                    }
                    if (fallback != null) {
                        _selectedProblem.value = fallback
                    }
                }
            }
        }

        viewModelScope.launch {
            repository.getBidsForProblem(cleanId).collect {
                _problemBids.value = it
            }
        }
        viewModelScope.launch {
            repository.getMessagesForProblem(cleanId).collect {
                _problemMessages.value = it
            }
        }
    }

    /**
     * Authoritative Bid Eligibility validator shared between UI and placeBid() business logic.
     * Evaluates Solver Role, Ownership, Banned/Restricted Status, Post OPEN Status,
     * Category Match, Physical Dynamic Radius KM Distance / Virtual Nationwide, KYC, and Duplicate Bid.
     */
    fun checkBidEligibility(
        problem: ProblemEntity,
        solver: UserEntity?,
        solverLat: Double?,
        solverLon: Double?,
        userBid: BidEntity? = null,
        radiusKm: Double = physicalCategoryRadiusKm.value
    ): BidEligibility {
        if (solver == null || solver.role != "SOLVER") {
            return BidEligibility(canBid = false, reason = BidBlockReason.NOT_SOLVER)
        }
        if (solver.id == problem.userId) {
            return BidEligibility(canBid = false, reason = BidBlockReason.POST_OWNER)
        }
        if (solver.isBanned) {
            return BidEligibility(canBid = false, reason = BidBlockReason.BANNED)
        }
        if (solver.isRestricted) {
            return BidEligibility(canBid = false, reason = BidBlockReason.RESTRICTED)
        }
        if (problem.status != "OPEN") {
            return BidEligibility(canBid = false, reason = BidBlockReason.POST_NOT_OPEN)
        }

        // Category match validation: Solver can only bid if the problem category is in their selected profile categories
        val solverCategories = solver.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }
        if (!solverCategories.contains(problem.categoryId)) {
            return BidEligibility(canBid = false, reason = BidBlockReason.CATEGORY_MISMATCH)
        }

        // Physical job distance validation (<= radiusKm threshold)
        if (problem.isPhysical) {
            val effectiveLat = if (solverLat != null && solverLat != 0.0) solverLat else solver.latitude
            val effectiveLon = if (solverLon != null && solverLon != 0.0) solverLon else solver.longitude
            if (effectiveLat == 0.0 && effectiveLon == 0.0) {
                return BidEligibility(canBid = false, reason = BidBlockReason.LOCATION_UNAVAILABLE)
            }
            val distance = DistanceUtil.calculateDistanceKm(
                lat1 = effectiveLat,
                lon1 = effectiveLon,
                lat2 = problem.latitude,
                lon2 = problem.longitude
            )
            if (distance > radiusKm) {
                return BidEligibility(canBid = false, reason = BidBlockReason.TOO_FAR, calculatedDistanceKm = distance)
            }
        }

        // KYC verification validation
        if (!solver.isKycVerified) {
            return BidEligibility(canBid = false, reason = BidBlockReason.KYC_REQUIRED)
        }

        // Duplicate bid validation
        if (userBid != null) {
            return BidEligibility(canBid = false, reason = BidBlockReason.ALREADY_BID)
        }

        val finalDist = if (problem.isPhysical) {
            val effectiveLat = if (solverLat != null && solverLat != 0.0) solverLat else solver.latitude
            val effectiveLon = if (solverLon != null && solverLon != 0.0) solverLon else solver.longitude
            if (effectiveLat != 0.0 || effectiveLon != 0.0) {
                DistanceUtil.calculateDistanceKm(effectiveLat, effectiveLon, problem.latitude, problem.longitude)
            } else null
        } else null

        return BidEligibility(canBid = true, reason = null, calculatedDistanceKm = finalDist)
    }

    fun placeBid(
        problem: ProblemEntity,
        amount: Double,
        message: String,
        estimatedTime: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val solver = _currentUser.value
        if (solver == null || solver.role != "SOLVER") {
            onError("শুধুমাত্র সমাধানকারীরা বিড করতে পারেন।")
            return
        }

        val liveLoc = _liveLocation.value
        val solverLat = if (liveLoc.latitude != 0.0) liveLoc.latitude else solver.latitude
        val solverLon = if (liveLoc.longitude != 0.0) liveLoc.longitude else solver.longitude

        val existingBids = _problemBids.value
        val existingUserBid = existingBids.find { it.solverId == solver.id }

        val eligibility = checkBidEligibility(
            problem = problem,
            solver = solver,
            solverLat = solverLat,
            solverLon = solverLon,
            userBid = existingUserBid,
            radiusKm = physicalCategoryRadiusKm.value
        )

        if (!eligibility.canBid) {
            val errorMessage = when (eligibility.reason) {
                BidBlockReason.NOT_SOLVER -> "শুধুমাত্র সমাধানকারীরা বিড করতে পারেন।"
                BidBlockReason.POST_OWNER -> "নিজের পোস্টে বিড করা যাবে না।"
                BidBlockReason.BANNED -> "আপনার অ্যাকাউন্টটি ব্যান করা হয়েছে।"
                BidBlockReason.RESTRICTED -> "আপনার অ্যাকাউন্টটি সাময়িকভাবে রেস্ট্রিক্ট করা হয়েছে। আপনি কোনো বিড বা সমাধান প্রস্তাব পাঠাতে পারবেন না।"
                BidBlockReason.POST_NOT_OPEN -> "কাজটি বর্তমানে বিড করার জন্য উন্মুক্ত নয়।"
                BidBlockReason.CATEGORY_MISMATCH -> "এই পোস্টটি আপনার নির্বাচিত স্কিল ক্যাটাগরির সাথে মিলে না। আপনি আপনার প্রোফাইলে নির্বাচিত স্কিল ক্যাটাগরির কাজেই বিড করতে পারবেন।"
                BidBlockReason.LOCATION_UNAVAILABLE -> "আপনার অবস্থান নির্ধারণ করা যাচ্ছে না। ফিজিক্যাল কাজের জন্য বিড করতে লোকেশন প্রয়োজন।"
                BidBlockReason.TOO_FAR -> "এই কাজটি আপনার বর্তমান অবস্থান থেকে ১০ কিমি দূরত্বের বাইরে। ফিজিক্যাল কাজে সর্বোচ্চ ১০ কিমি দূরত্বের মধ্যে বিড করা যাবে।"
                BidBlockReason.KYC_REQUIRED -> "বিড করার পূর্বে KYC ভেরিফিকেশন সম্পন্ন করা আবশ্যক।"
                BidBlockReason.ALREADY_BID -> "আপনি ইতোমধ্যে এই কাজে বিড জমা দিয়েছেন।"
                BidBlockReason.INVALID_BUDGET, null -> "বিড জমা দেওয়া সম্ভব হচ্ছে না।"
            }
            onError(errorMessage)
            return
        }

        if (amount <= 0 || message.isBlank() || estimatedTime.isBlank()) {
            onError("সঠিক মূল্য, আনুমানিক সময় ও বার্তা লিখুন।")
            return
        }

        viewModelScope.launch {
            val result = repository.placeBid(
                problem = problem,
                solver = solver,
                amount = amount,
                message = message,
                estimatedTime = estimatedTime
            )
            result.onSuccess {
                showToast("বিড সফলভাবে জমা দেওয়া হয়েছে!")
                onSuccess()
            }.onFailure {
                onError(it.message ?: "বিড জমা দিতে সমস্যা হয়েছে।")
            }
        }
    }

    fun acceptBid(problem: ProblemEntity, bid: BidEntity, onSuccess: () -> Unit) {
        viewModelScope.launch {
            repository.acceptBid(problem, bid)
            val updated = repository.getProblemById(problem.id)
            _selectedProblem.value = updated
            showToast("${bid.solverName}-এর বিড গ্রহণ করা হয়েছে!")
            onSuccess()
        }
    }

    fun withdrawBid(bid: BidEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.withdrawBid(bid)
            showToast("বিড প্রত্যাহার করা হয়েছে।")
            onSuccess()
        }
    }

    fun solverCancelAcceptedJob(problem: ProblemEntity, bid: BidEntity, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.solverCancelAcceptedJob(problem, bid)
            val updated = repository.getProblemById(problem.id)
            _selectedProblem.value = updated
            showToast("কাজটি বাতিল করা হয়েছে এবং গ্রাহককে রিফান্ড পাঠানো হয়েছে।")
            onSuccess()
        }
    }

    fun markProblemCompleted(
        problem: ProblemEntity,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            repository.markProblemCompleted(problem)
            val updated = repository.getProblemById(problem.id)
            _selectedProblem.value = updated
            showToast("কাজটি সম্পন্ন হিসেবে চিহ্নিত হয়েছে এবং পেমেন্ট সলভারের ব্যালেন্সে যোগ হয়েছে!")
            onSuccess()
        }
    }

    fun markProblemCompleted(
        problem: ProblemEntity,
        stars: Int,
        reviewComment: String,
        onSuccess: () -> Unit
    ) {
        markProblemCompleted(problem) {
            if (stars > 0) {
                submitUserRatingForSolver(problem, stars, reviewComment)
            }
            onSuccess()
        }
    }

    fun submitSolverRatingForUser(problem: ProblemEntity, stars: Int, comment: String) {
        viewModelScope.launch {
            repository.submitSolverRatingForUser(problem, stars, comment)
            showToast("ইউজারকে রেটিং দেওয়া হয়েছে ✅")
        }
    }

    fun submitUserRatingForSolver(problem: ProblemEntity, stars: Int, comment: String) {
        viewModelScope.launch {
            repository.submitUserRatingForSolver(problem, stars, comment)
            showToast("সমাধানকারীকে রেটিং দেওয়া হয়েছে ✅")
        }
    }

    fun sendMessage(problemId: String, receiverId: String, content: String) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.sendMessage(
                problemId = problemId,
                senderId = user.id,
                receiverId = receiverId,
                senderName = user.name,
                content = content
            )
        }
    }

    // ---------------- KYC SUBMISSION (RULE 10.1 - 10.3) ----------------

    fun submitKyc(
        documentType: String,
        documentNumber: String,
        docFrontUri: String,
        docBackUri: String,
        selfieUri: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: run {
            onError("অনুগ্রহ করে প্রথমে লগইন করুন।")
            return
        }
        if (documentNumber.isBlank()) {
            onError("ডকুমেন্ট নম্বর পূরণ করা বাধ্যতামূলক।")
            return
        }
        if (docFrontUri.isBlank() || docBackUri.isBlank() || selfieUri.isBlank()) {
            onError("ডকুমেন্টের সামনের ছবি, পেছনের ছবি এবং সেলফি - তিনটি ছবিই আপলোড করতে হবে।")
            return
        }

        viewModelScope.launch {
            repository.submitKyc(
                user = user,
                firstName = user.name.split(" ").firstOrNull() ?: user.name,
                lastName = user.name.split(" ").drop(1).joinToString(" ").ifBlank { "N/A" },
                address = user.address,
                documentType = documentType,
                documentNumber = documentNumber,
                docFrontUri = docFrontUri,
                docBackUri = docBackUri,
                selfieUri = selfieUri
            )
            showToast("KYC আবেদন পর্যালোচনার জন্য সফলভাবে জমা হয়েছে!")
            onSuccess()
        }
    }

    fun submitKyc(
        documentType: String,
        documentNumber: String,
        documentImage: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: return
        if (documentNumber.isBlank()) {
            onError("ডকুমেন্ট নম্বর পূরণ করা বাধ্যতামূলক।")
            return
        }

        viewModelScope.launch {
            repository.submitKyc(
                user = user,
                firstName = user.name.split(" ").firstOrNull() ?: user.name,
                lastName = user.name.split(" ").drop(1).joinToString(" ").ifBlank { "N/A" },
                address = user.address,
                documentType = documentType,
                documentNumber = documentNumber,
                docFrontUri = documentImage ?: "default_doc_front.png",
                docBackUri = "default_doc_back.png",
                selfieUri = user.profileImageUri ?: "default_selfie.png"
            )
            showToast("KYC আবেদন পর্যালোচনার জন্য সফলভাবে জমা হয়েছে!")
            onSuccess()
        }
    }

    fun submitKyc(
        firstName: String,
        lastName: String,
        address: String,
        documentType: String,
        documentNumber: String,
        docFrontUri: String,
        docBackUri: String,
        selfieUri: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: return
        if (firstName.isBlank() || lastName.isBlank() || address.isBlank() || documentNumber.isBlank()) {
            onError("সকল ফিল্ড পূরণ করা বাধ্যতামূলক।")
            return
        }
        if (docFrontUri.isBlank() || docBackUri.isBlank() || selfieUri.isBlank()) {
            onError("ডকুমেন্টের সামনের ছবি, পেছনের ছবি এবং সেলফি - তিনটি ছবিই আপলোড করতে হবে।")
            return
        }

        viewModelScope.launch {
            repository.submitKyc(
                user = user,
                firstName = firstName,
                lastName = lastName,
                address = address,
                documentType = documentType,
                documentNumber = documentNumber,
                docFrontUri = docFrontUri,
                docBackUri = docBackUri,
                selfieUri = selfieUri
            )
            showToast("KYC আবেদন পর্যালোচনার জন্য সফলভাবে জমা হয়েছে!")
            onSuccess()
        }
    }

    // ---------------- OTP & PASSWORD RESET ----------------

    private val _otpTarget = MutableStateFlow<String?>(null)
    val otpTarget: StateFlow<String?> = _otpTarget.asStateFlow()

    private val _isSendingOtp = MutableStateFlow(false)
    val isSendingOtp: StateFlow<Boolean> = _isSendingOtp.asStateFlow()

    /**
     * Send real SMS/Email OTP to target with 60s cooldown and 5-min expiry.
     * Never exposes OTP code in client UI state.
     */
    fun sendOtp(
        target: String,
        purpose: String = "verification",
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        if (target.isBlank()) {
            onError("সঠিক মোবাইল নম্বর বা ইমেইল প্রদান করুন।")
            return
        }

        viewModelScope.launch {
            _isSendingOtp.value = true
            when (val result = OtpService.requestOtp(target, purpose)) {
                is OtpSendResult.Success -> {
                    _otpTarget.value = target
                    _isSendingOtp.value = false
                    showToast(result.message)
                    onSuccess(result.message)
                }
                is OtpSendResult.RateLimited -> {
                    _isSendingOtp.value = false
                    onError(result.message)
                }
                is OtpSendResult.Error -> {
                    _isSendingOtp.value = false
                    onError(result.message)
                }
            }
        }
    }

    /**
     * Verify the user-entered OTP against the stored challenge without UI leak.
     */
    fun verifyOtp(
        target: String,
        enteredOtp: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (enteredOtp.isBlank() || enteredOtp.length < 6) {
            onError("৬ ডিজিটের সঠিক OTP প্রদান করুন।")
            return
        }

        when (val result = OtpService.verifyOtp(target, enteredOtp)) {
            is OtpVerifyResult.Success -> {
                onSuccess()
            }
            is OtpVerifyResult.InvalidCode -> {
                onError(result.message)
            }
            is OtpVerifyResult.Expired -> {
                onError(result.message)
            }
            is OtpVerifyResult.TooManyAttempts -> {
                onError(result.message)
            }
            is OtpVerifyResult.NotFound -> {
                onError(result.message)
            }
        }
    }

    /**
     * Helper to initiate password recovery OTP flow after checking account existence
     */
    fun sendForgotPasswordOtp(
        phoneOrEmail: String,
        onSuccess: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.getUserByPhoneOrEmail(phoneOrEmail.trim(), phoneOrEmail.trim())
            if (user == null) {
                onError("এই ফোন নম্বর বা ইমেইলে কোনো অ্যাকাউন্ট পাওয়া যায়নি।")
                return@launch
            }
            sendOtp(
                target = phoneOrEmail,
                purpose = "password_reset",
                onSuccess = onSuccess,
                onError = onError
            )
        }
    }

    fun clearOtp(target: String? = null) {
        if (target != null) {
            OtpService.clearOtp(target)
        }
        _otpTarget.value = null
    }

    fun resetPassword(
        phoneOrEmail: String,
        newPass: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        viewModelScope.launch {
            val user = repository.getUserByPhoneOrEmail(phoneOrEmail.trim(), phoneOrEmail.trim())
            if (user == null) {
                onError("এই ফোন নম্বর বা ইমেইলে কোনো অ্যাকাউন্ট পাওয়া যায়নি।")
                return@launch
            }
            repository.updateUserPassword(user.id, newPass)
            clearOtp(phoneOrEmail)
            showToast("পাসওয়ার্ড সফলভাবে পরিবর্তন করা হয়েছে! নতুন পাসওয়ার্ড দিয়ে লগইন করুন।")
            onSuccess()
        }
    }

    // ---------------- WITHDRAWALS ----------------

    fun requestWithdrawal(
        amount: Double,
        method: String,
        accountNumber: String,
        bankName: String? = null,
        branchName: String? = null,
        accountHolderName: String? = null,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        val user = _currentUser.value ?: return
        if (accountNumber.isBlank()) {
            onError("অ্যাকাউন্ট নম্বর আবশ্যক।")
            return
        }
        if (method == "ব্যাংক" && (bankName.isNullOrBlank() || branchName.isNullOrBlank() || accountHolderName.isNullOrBlank())) {
            onError("ব্যাংকের সকল তথ্য পূরণ করুন।")
            return
        }

        viewModelScope.launch {
            val result = repository.requestWithdrawal(
                solver = user,
                amount = amount,
                method = method,
                accountNumber = accountNumber,
                bankName = bankName,
                branchName = branchName,
                accountHolderName = accountHolderName
            )
            result.onSuccess {
                showToast("উইথড্র রিকোয়েস্ট সফলভাবে জমা দেওয়া হয়েছে!")
                onSuccess()
            }.onFailure {
                onError(it.message ?: "উইথড্র ব্যর্থ হয়েছে।")
            }
        }
    }

    fun markAllNotificationsRead() {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            repository.markAllNotificationsAsRead(user.id)
        }
    }

    fun markNotificationRead(notificationId: String) {
        viewModelScope.launch {
            repository.markNotificationAsRead(notificationId)
        }
    }

    // ---------------- ADMIN CONTROLS ----------------

    fun adminApproveKyc(userId: String) {
        viewModelScope.launch {
            repository.adminApproveKyc(userId)
            showToast("KYC অনুমোদিত হয়েছে ✅ (+৫ Reputation)")
        }
    }

    fun adminRejectKyc(userId: String, reason: String) {
        viewModelScope.launch {
            repository.adminRejectKyc(userId, reason)
            showToast("সলভারের KYC আবেদন বাতিল করা হয়েছে।")
        }
    }

    fun adminRevokeKyc(userId: String, reason: String) {
        viewModelScope.launch {
            repository.adminRevokeKyc(userId, reason)
            showToast("KYC ভেরিফিকেশন বাতিল করা হয়েছে")
        }
    }

    fun adminUpdateKycInfo(
        userId: String,
        docNumber: String,
        firstName: String,
        lastName: String,
        address: String
    ) {
        viewModelScope.launch {
            repository.adminUpdateKycInfo(userId, docNumber, firstName, lastName, address)
            showToast("KYC তথ্য আপডেট হয়েছে")
        }
    }

    fun adminBulkApproveKyc(userIds: List<String>) {
        viewModelScope.launch {
            userIds.forEach { repository.adminApproveKyc(it) }
            showToast("${userIds.size}টি আবেদন অনুমোদিত হয়েছে")
        }
    }

    fun adminResetKycToPending(userId: String) {
        viewModelScope.launch {
            repository.adminResetKycToPending(userId)
            showToast("আবেদন পুনরায় পেন্ডিং তালিকায় নেওয়া হয়েছে")
        }
    }

    fun adminUpdateWithdrawalStatus(withdrawal: WithdrawalEntity, status: String, trxId: String? = null) {
        viewModelScope.launch {
            repository.updateWithdrawalStatus(withdrawal, status, trxId)
            showToast("উইথড্র স্ট্যাটাস আপডেট হয়েছে: $status")
        }
    }

    fun adminDeleteProblem(problemId: String) {
        viewModelScope.launch {
            repository.deleteProblem(problemId)
            showToast("সমস্যাটি মুছে ফেলা হয়েছে।")
        }
    }

    fun adminDeleteUser(userId: String) {
        viewModelScope.launch {
            repository.deleteUser(userId)
            showToast("ব্যবহারকারী মুছে ফেলা হয়েছে।")
        }
    }

    fun adminSetBanned(userId: String, banned: Boolean) {
        viewModelScope.launch {
            repository.adminSetBanned(userId, banned)
            showToast(if (banned) "ব্যবহারকারীকে ব্যান করা হয়েছে।" else "ব্যবহারকারীর ব্যান প্রত্যাহার করা হয়েছে।")
        }
    }

    fun adminSetRestricted(userId: String, restricted: Boolean) {
        viewModelScope.launch {
            repository.adminSetRestricted(userId, restricted)
            showToast(if (restricted) "ব্যবহারকারীকে রেস্ট্রিক্ট করা হয়েছে।" else "ব্যবহারকারীর রেস্ট্রিকশন প্রত্যাহার করা হয়েছে।")
        }
    }

    fun adminSetVerifiedBadge(userId: String, verified: Boolean) {
        viewModelScope.launch {
            repository.adminSetVerifiedBadge(userId, verified)
            showToast(if (verified) "ভেরিফাইড ব্যাজ প্রদান করা হয়েছে।" else "ভেরিফাইড ব্যাজ সরানো হয়েছে।")
        }
    }

    fun adminAdjustBalance(userId: String, amount: Double, isAddition: Boolean, reason: String) {
        viewModelScope.launch {
            repository.adminAdjustBalance(userId, amount, isAddition, reason)
            showToast("ব্যালেন্স সফলভাবে সমন্বয় করা হয়েছে।")
        }
    }

    fun adminChangeRole(userId: String, newRole: String) {
        viewModelScope.launch {
            repository.adminChangeRole(userId, newRole)
            showToast("রোল পরিবর্তন সম্পন্ন হয়েছে: $newRole")
        }
    }

    fun adminResetUserPassword(userId: String, newPlainPassword: String) {
        viewModelScope.launch {
            repository.adminResetUserPassword(userId, newPlainPassword)
            showToast("পাসওয়ার্ড সফলভাবে রিসেট করা হয়েছে।")
        }
    }

    fun adminAdjustReputation(userId: String, scoreChange: Double, note: String) {
        viewModelScope.launch {
            repository.adminAdjustReputation(userId, scoreChange, note)
            showToast("রেপুটেশন স্কোর সমন্বয় সম্পন্ন হয়েছে।")
        }
    }

    fun adminUpdateProblemStatus(problemId: String, status: String) {
        viewModelScope.launch {
            repository.adminUpdateProblemStatus(problemId, status)
            showToast("সমস্যার স্ট্যাটাস আপডেট করা হয়েছে: $status")
        }
    }

    fun adminUpdateProblemBudget(problemId: String, minBudget: Double, maxBudget: Double) {
        viewModelScope.launch {
            repository.adminUpdateProblemBudget(problemId, minBudget, maxBudget)
            showToast("সমস্যার বাজেট সফলভাবে আপডেট করা হয়েছে।")
        }
    }

    fun adminReassignSolver(problemId: String, solverId: String, solverName: String) {
        viewModelScope.launch {
            repository.adminReassignSolver(problemId, solverId, solverName)
            showToast("সমাধানকারী পরিবর্তন সম্পন্ন হয়েছে: $solverName")
        }
    }

    fun adminRejectBid(bidId: String) {
        viewModelScope.launch {
            repository.adminRejectBid(bidId)
            showToast("বিড বাতিল (Rejected) করা হয়েছে।")
        }
    }

    fun getBidsForProblem(problemId: String): Flow<List<BidEntity>> =
        repository.getBidsForProblem(problemId)

    fun getMessagesForProblem(problemId: String): Flow<List<MessageEntity>> =
        repository.getMessagesForProblem(problemId)

    fun adminDeleteRating(ratingId: String) {
        viewModelScope.launch {
            repository.adminDeleteRating(ratingId)
            showToast("রিভিউ মুছে ফেলা হয়েছে।")
        }
    }

    fun adminDeleteMessage(messageId: String) {
        viewModelScope.launch {
            repository.adminDeleteMessage(messageId)
            showToast("মেসেজ মুছে ফেলা হয়েছে।")
        }
    }

    fun adminAddCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.insertCategory(category)
            showToast("নতুন ক্যাটাগরি যুক্ত হয়েছে।")
        }
    }

    fun adminUpdateCategory(category: CategoryEntity) {
        viewModelScope.launch {
            repository.adminUpdateCategory(category)
            showToast("ক্যাটাগরি আপডেট করা হয়েছে।")
        }
    }

    fun adminToggleCategoryActive(categoryId: String, isActive: Boolean) {
        viewModelScope.launch {
            repository.adminToggleCategoryActive(categoryId, isActive)
            showToast(if (isActive) "ক্যাটাগরি সক্রিয় করা হয়েছে" else "ক্যাটাগরি নিষ্ক্রিয় করা হয়েছে")
        }
    }

    fun adminDeleteCategory(categoryId: String) {
        viewModelScope.launch {
            repository.deleteCategory(categoryId)
            showToast("ক্যাটাগরি মুছে ফেলা হয়েছে এবং সম্পর্কিত সলভারদের আপডেট করা হয়েছে।")
        }
    }

    fun adminAddFaq(
        question: String,
        answer: String,
        displayOrder: Int = 0,
        isActive: Boolean = true,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.addFaq(
                question = question,
                answer = answer,
                displayOrder = displayOrder,
                isActive = isActive
            )
            showToast("নতুন FAQ সফলভাবে যুক্ত হয়েছে।")
            onSuccess()
        }
    }

    fun adminUpdateFaq(
        faq: FaqEntity,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.updateFaq(faq)
            showToast("FAQ আপডেট সম্পন্ন হয়েছে।")
            onSuccess()
        }
    }

    fun adminDeleteFaq(
        faqId: String,
        onSuccess: () -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.deleteFaqById(faqId)
            showToast("FAQ মুছে ফেলা হয়েছে।")
            onSuccess()
        }
    }

    fun adminSendManualNotification(
        targetRole: String, // "ALL", "USER", "SOLVER"
        title: String,
        message: String,
        targetType: String = "general",
        scheduledFor: Long? = null,
        onSuccess: (Int) -> Unit = {},
        onError: (String) -> Unit = {}
    ) {
        if (title.isBlank()) {
            onError("বিজ্ঞপ্তির শিরোনাম লিখুন।")
            return
        }
        if (message.isBlank()) {
            onError("বিজ্ঞপ্তির বার্তা লিখুন।")
            return
        }
        val isScheduled = scheduledFor != null && scheduledFor > System.currentTimeMillis()
        viewModelScope.launch {
            try {
                val count = repository.sendManualNotification(
                    targetRole = targetRole,
                    title = title,
                    message = message,
                    targetType = targetType,
                    scheduledFor = if (isScheduled) scheduledFor else null
                )
                if (count > 0) {
                    val roleLabel = when (targetRole.uppercase()) {
                        "USER" -> "সকল গ্রাহক ($count জন)"
                        "SOLVER" -> "সকল সমাধানকারী ($count জন)"
                        else -> "সকল অ্যাকাউন্ট ($count জন)"
                    }
                    if (isScheduled && scheduledFor != null) {
                        val delayMs = (scheduledFor - System.currentTimeMillis()).coerceAtLeast(0L)
                        val workTag = "scheduled_notif_${title.trim().hashCode()}_$scheduledFor"
                        val inputData = workDataOf(
                            ScheduledNotificationWorker.KEY_TITLE to title.trim(),
                            ScheduledNotificationWorker.KEY_MESSAGE to message.trim(),
                            ScheduledNotificationWorker.KEY_ROLE to targetRole,
                            ScheduledNotificationWorker.KEY_TYPE to targetType,
                            ScheduledNotificationWorker.KEY_SCHEDULED_FOR to scheduledFor
                        )
                        val workRequest = OneTimeWorkRequestBuilder<ScheduledNotificationWorker>()
                            .setInitialDelay(delayMs, TimeUnit.MILLISECONDS)
                            .setInputData(inputData)
                            .addTag(workTag)
                            .addTag("scheduled_notification")
                            .build()
                        WorkManager.getInstance(getApplication()).enqueue(workRequest)

                        showToast("$roleLabel-এর জন্য বিজ্ঞপ্তি শিডিউল করা হয়েছে!")
                    } else {
                        showToast("$roleLabel-এর কাছে সফলভাবে বিজ্ঞপ্তি পাঠানো হয়েছে!")
                    }
                    onSuccess(count)
                } else {
                    onError("কোনো প্রাপক অ্যাকাউন্ট পাওয়া যায়নি।")
                }
            } catch (e: Exception) {
                onError(e.message ?: "বিজ্ঞপ্তি প্রেরণ ব্যর্থ হয়েছে।")
            }
        }
    }

    fun adminCancelScheduledNotification(title: String, scheduledFor: Long?, timestamp: Long) {
        viewModelScope.launch {
            try {
                repository.deleteScheduledNotification(title, scheduledFor, timestamp)
                if (scheduledFor != null) {
                    val workTag = "scheduled_notif_${title.trim().hashCode()}_$scheduledFor"
                    WorkManager.getInstance(getApplication()).cancelAllWorkByTag(workTag)
                }
                showToast("শিডিউল করা বিজ্ঞপ্তিটি বাতিল করা হয়েছে।")
            } catch (e: Exception) {
                showToast("বিজ্ঞপ্তি বাতিল করতে সমস্যা হয়েছে: ${e.message}")
            }
        }
    }

    fun adminDeleteManualNotification(title: String, timestamp: Long) {
        viewModelScope.launch {
            try {
                repository.deleteNotificationGroup(title, timestamp)
                showToast("বিজ্ঞপ্তি হিস্ট্রি থেকে মুছে ফেলা হয়েছে।")
            } catch (e: Exception) {
                showToast("মুছে ফেলতে সমস্যা হয়েছে: ${e.message}")
            }
        }
    }

    fun adminUpdateCredentials(
        newPhone: String,
        currentPassword: String,
        newPassword: String,
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        val app = getApplication<Application>()
        viewModelScope.launch {
            try {
                // 1. Verify current password
                val isCurrentPassValid = com.example.data.security.AdminCredentials.verifyAdminPassword(app, currentPassword)
                if (!isCurrentPassValid) {
                    onResult(false, "বর্তমান পাসওয়ার্ড সঠিক নয়।")
                    return@launch
                }

                // 2. Validate new phone (if provided)
                val trimmedPhone = newPhone.trim()
                if (trimmedPhone.isNotBlank() && trimmedPhone.length < 11) {
                    onResult(false, "সঠিক ১১ ডিজিটের ফোন নম্বর লিখুন।")
                    return@launch
                }

                // 3. Validate new password (if changing password)
                val trimmedNewPassword = newPassword.trim()
                if (trimmedNewPassword.isNotBlank() && trimmedNewPassword.length < 8) {
                    onResult(false, "নতুন পাসওয়ার্ড কমপক্ষে ৮ অক্ষরের হতে হবে।")
                    return@launch
                }

                // 4. Update credentials in DataStore
                com.example.data.security.AdminCredentials.updateCredentials(
                    context = app,
                    newPhone = if (trimmedPhone.isNotBlank()) trimmedPhone else null,
                    newRawPassword = if (trimmedNewPassword.isNotBlank()) trimmedNewPassword else null
                )

                showToast("অ্যাডমিন ক্রেডেনশিয়াল সফলভাবে পরিবর্তন করা হয়েছে।")
                onResult(true, "ক্রেডেনশিয়াল সফলভাবে আপডেট করা হয়েছে।")
            } catch (e: Exception) {
                onResult(false, e.message ?: "ক্রেডেনশিয়াল আপডেট ব্যর্থ হয়েছে।")
            }
        }
    }

    fun adminWipeAllDatabase(
        onResult: (success: Boolean, message: String) -> Unit
    ) {
        viewModelScope.launch {
            try {
                _isRefreshing.value = true
                repository.clearAllDatabaseAndReset()
                // Reset logged in user state
                _currentUser.value = null
                _isRefreshing.value = false
                showToast("সমস্ত ডেটা সফলভাবে মুছে অ্যাপ রিসেট করা হয়েছে!")
                onResult(true, "সফলভাবে সমস্ত ডেটাবেস এবং ক্লাউড Firestore মুছে ফেলা হয়েছে।")
            } catch (e: Exception) {
                _isRefreshing.value = false
                onResult(false, e.message ?: "ডেটাবেস রিসেট ব্যর্থ হয়েছে।")
            }
        }
    }

    fun adminUpdatePlatformSetting(key: String, value: String) {
        viewModelScope.launch {
            try {
                repository.updatePlatformSetting(key, value)
                showToast("সেটিংস সফলভাবে আপডেট করা হয়েছে")
            } catch (e: Exception) {
                showToast(e.message ?: "সেটিংস আপডেট ব্যর্থ হয়েছে")
            }
        }
    }

    // ---------------- PUBLIC PROFILE ----------------

    fun getPublicUserFlow(userId: String): Flow<UserEntity?> {
        return repository.getAllUsers().map { users -> users.find { it.id == userId } }
    }

    fun getUserByIdFlow(userId: String): Flow<UserEntity?> = repository.getUserByIdFlow(userId)

    fun getRatingsForUserFlow(userId: String): Flow<List<RatingEntity>> {
        return repository.getAllRatingsReceivedByPerson(userId)
    }

    fun getRatingsGivenBySolverFlow(solverId: String): Flow<List<RatingEntity>> {
        return repository.getRatingsGivenBySolver(solverId)
    }

    suspend fun getPublicUserById(userId: String): UserEntity? {
        return repository.getUserById(userId)
    }

    // ---------------- ESCROW ----------------

    fun getEscrowForProblem(problemId: String): Flow<EscrowEntity?> {
        return repository.getEscrowForProblem(problemId)
    }

    fun adminReleaseEscrow(escrow: EscrowEntity) {
        viewModelScope.launch {
            try {
                repository.adminReleaseEscrow(escrow)
                val totalAmount = (escrow.baseAmount + escrow.extraAmount).toInt()
                showToast("টাকা সফলভাবে ছেড়ে দেওয়া হয়েছে (৳$totalAmount)!")
            } catch (e: Exception) {
                showToast(e.message ?: "এসক্রো রিলিজ ব্যর্থ হয়েছে")
            }
        }
    }

    fun adminRefundEscrow(escrow: EscrowEntity) {
        viewModelScope.launch {
            try {
                repository.adminRefundEscrow(escrow)
                val totalAmount = (escrow.baseAmount + escrow.extraAmount).toInt()
                showToast("টাকা সফলভাবে ফেরত দেওয়া হয়েছে (৳$totalAmount)!")
            } catch (e: Exception) {
                showToast(e.message ?: "এসক্রো রিফান্ড ব্যর্থ হয়েছে")
            }
        }
    }

    // ---------------- ADDITIONAL CHARGES ----------------

    fun requestAdditionalCharge(problem: ProblemEntity, reason: String, amount: Double) {
        val solverId = _currentUser.value?.id ?: return
        viewModelScope.launch {
            repository.requestAdditionalCharge(problem, solverId, reason, amount)
        }
    }

    fun respondToAdditionalCharge(charge: AdditionalChargeEntity, accept: Boolean) {
        viewModelScope.launch {
            repository.respondToAdditionalCharge(charge, accept)
        }
    }

    fun getPendingAdditionalCharges(problemId: String): Flow<List<AdditionalChargeEntity>> =
        repository.getPendingAdditionalCharges(problemId)

    fun getAllAdditionalCharges(problemId: String): Flow<List<AdditionalChargeEntity>> =
        repository.getAllAdditionalCharges(problemId)

    // ---------------- REPUTATION EVENTS ----------------

    fun getRecentReputationEvents(userId: String, limit: Int = 20): Flow<List<com.example.data.entity.ReputationEventEntity>> =
        repository.getRecentReputationEvents(userId, limit)

    fun getReputationHistory(userId: String): Flow<List<com.example.data.entity.ReputationEventEntity>> =
        repository.getReputationHistory(userId)
}
