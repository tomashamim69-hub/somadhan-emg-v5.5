package com.example.data.repository

import android.util.Log
import com.example.data.database.AppDatabase
import com.example.data.entity.AdditionalChargeEntity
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
import com.example.data.security.PasswordHasher
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.FieldValue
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

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private val syncWriteDispatcher = Dispatchers.IO.limitedParallelism(1)
    private val syncWriteScope = CoroutineScope(syncWriteDispatcher + SupervisorJob())

    fun getProblemTimestamp(p: ProblemEntity): Long {
        return maxOf(
            p.lastActivityAt ?: 0L,
            p.createdAt,
            p.completedAt ?: 0L,
            p.disputedAt ?: 0L,
            p.disputeResolvedAt ?: 0L,
            p.disputeSettledAt ?: 0L,
            p.solverLiveUpdatedAt ?: 0L,
            p.arrivedAt ?: 0L,
            p.onWayAt ?: 0L,
            p.jobStartedAt ?: 0L,
            p.acceptedAt2 ?: 0L,
            p.releaseRequestedAt ?: 0L,
            p.pendingExtraAmountRequestedAt ?: 0L
        )
    }

    fun getUserTimestamp(u: UserEntity): Long {
        return maxOf(u.updatedAt, u.createdAt)
    }

    fun getEscrowTimestamp(e: EscrowEntity): Long {
        return maxOf(e.createdAt, e.releasedAt ?: 0L)
    }

    fun getAdditionalChargeTimestamp(c: AdditionalChargeEntity): Long {
        return maxOf(c.createdAt, c.respondedAt ?: 0L)
    }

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
    private var faqsListener: ListenerRegistration? = null
    private var typingListener: ListenerRegistration? = null

    private val _typingStatusMap = MutableStateFlow<Map<String, Long>>(emptyMap())
    val typingStatusMap: StateFlow<Map<String, Long>> = _typingStatusMap.asStateFlow()

    private var rawUsers = listOf<Map<String, Any?>>()
    private var rawProblems = listOf<Map<String, Any?>>()
    private var rawBids = listOf<Map<String, Any?>>()
    private var rawWithdrawals = listOf<Map<String, Any?>>()
    private var rawTransactions = listOf<Map<String, Any?>>()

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

    data class SyncResult(
        val isSuccess: Boolean,
        val usersCount: Int,
        val problemsCount: Int,
        val bidsCount: Int,
        val withdrawalsCount: Int,
        val message: String,
        val error: String? = null
    )

    /**
     * Proactively pulls all documents from Firebase Firestore collections into Room.
     */
    suspend fun pullAllCloudDataToLocal(): SyncResult {
        val db = requireDb() ?: return SyncResult(false, 0, 0, 0, 0, "Firebase প্রস্তুত নয়")
        val database = localDb ?: return SyncResult(false, 0, 0, 0, 0, "লোকাল ডাটাবেস প্রস্তুত নয়")

        var usersPulled = 0
        var problemsPulled = 0
        var bidsPulled = 0
        var withdrawalsPulled = 0
        var lastError: String? = null

        try {
            // 1. Pull Users (try "users" and "Users")
            try {
                val userDocs = db.collection("users").get().await()
                for (doc in userDocs.documents) {
                    val data = doc.data ?: continue
                    val user = mapToUserEntity(data, doc.id) ?: continue
                    val existing = database.userDao().getUserById(user.id)
                    if (existing != null && getUserTimestamp(existing) > getUserTimestamp(user)) {
                        continue
                    }
                    val userWithPass = if (existing != null && user.password.isBlank() && existing.password.isNotBlank()) {
                        user.copy(password = existing.password)
                    } else user
                    val finalUser = if (existing != null) {
                        userWithPass.copy(balance = existing.balance)
                    } else userWithPass
                    database.userDao().insertUser(finalUser)
                    usersPulled++
                }
                if (userDocs.isEmpty) {
                    val altUsers = db.collection("Users").get().await()
                    for (doc in altUsers.documents) {
                        val data = doc.data ?: continue
                        val user = mapToUserEntity(data, doc.id) ?: continue
                        val existing = database.userDao().getUserById(user.id)
                        if (existing != null && getUserTimestamp(existing) > getUserTimestamp(user)) {
                            continue
                        }
                        val userWithPass = if (existing != null && user.password.isBlank() && existing.password.isNotBlank()) {
                            user.copy(password = existing.password)
                        } else user
                        val finalUser = if (existing != null) {
                            userWithPass.copy(balance = existing.balance)
                        } else userWithPass
                        database.userDao().insertUser(finalUser)
                        usersPulled++
                    }
                }
                Log.d(TAG, "Pulled $usersPulled users from Firestore")
            } catch (e: Exception) {
                lastError = e.localizedMessage ?: e.message
                Log.w(TAG, "Pull users failed: ${e.message}")
            }

            // 2. Pull Problems (Posts)
            try {
                val problemDocs = db.collection("problems").get().await()
                for (doc in problemDocs.documents) {
                    val data = doc.data ?: continue
                    val problem = mapToProblemEntity(data, doc.id) ?: continue
                    val existing = database.problemDao().getProblemById(problem.id)
                    if (existing != null && getProblemTimestamp(existing) > getProblemTimestamp(problem)) {
                        continue
                    }
                    database.problemDao().insertProblem(problem)
                    problemsPulled++
                }
                if (problemDocs.isEmpty) {
                    val altProblems = db.collection("Problems").get().await()
                    for (doc in altProblems.documents) {
                        val data = doc.data ?: continue
                        val problem = mapToProblemEntity(data, doc.id) ?: continue
                        val existing = database.problemDao().getProblemById(problem.id)
                        if (existing != null && getProblemTimestamp(existing) > getProblemTimestamp(problem)) {
                            continue
                        }
                        database.problemDao().insertProblem(problem)
                        problemsPulled++
                    }
                }
                Log.d(TAG, "Pulled $problemsPulled problems/posts from Firestore")
            } catch (e: Exception) {
                if (lastError == null) lastError = e.localizedMessage ?: e.message
                Log.w(TAG, "Pull problems failed: ${e.message}")
            }

            // 3. Pull Bids
            try {
                val bidDocs = db.collection("bids").get().await()
                for (doc in bidDocs.documents) {
                    val data = doc.data ?: continue
                    val bid = mapToBidEntity(data, doc.id) ?: continue
                    database.bidDao().insertBid(bid)
                    bidsPulled++
                }
                Log.d(TAG, "Pulled $bidsPulled bids from Firestore")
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
                    withdrawalsPulled++
                }
                Log.d(TAG, "Pulled $withdrawalsPulled withdrawals from Firestore")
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
                    val existing = database.escrowDao().getByProblemId(escrow.problemId)
                    if (existing != null && getEscrowTimestamp(existing) > getEscrowTimestamp(escrow)) {
                        continue
                    }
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
                    val existing = database.additionalChargeDao().getChargeById(charge.id)
                    if (existing != null && getAdditionalChargeTimestamp(existing) > getAdditionalChargeTimestamp(charge)) {
                        continue
                    }
                    database.additionalChargeDao().insert(charge)
                }

                // Fallback reconciliation from transactions with extraAmount
                val allTxWithExtra = database.transactionDao().getAllTransactionsPage(1000, 0).filter { it.extraAmount > 0.0 }
                for (tx in allTxWithExtra) {
                    val existing = database.additionalChargeDao().getChargeById("EXTRA_${tx.id}")
                    if (existing == null) {
                        val reconciled = AdditionalChargeEntity(
                            id = "EXTRA_${tx.id}",
                            problemId = tx.problemId,
                            solverId = tx.solverId,
                            userId = tx.userId,
                            reason = "কাজের অতিরিক্ত বিল ও চার্জ",
                            amount = tx.extraAmount,
                            status = "ACCEPTED",
                            createdAt = tx.timestamp,
                            respondedAt = tx.timestamp
                        )
                        database.additionalChargeDao().insert(reconciled)
                    }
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

            // 13. Pull FAQs
            try {
                val faqDocs = db.collection("faqs").get().await()
                for (doc in faqDocs.documents) {
                    val data = doc.data ?: continue
                    val faq = mapToFaqEntity(data, doc.id) ?: continue
                    database.faqDao().insertFaq(faq)
                }
            } catch (e: Exception) {
                Log.w(TAG, "Pull faqs failed: ${e.message}")
            }

            val summaryMsg = "সিঙ্ক সফল: $usersPulled জন ব্যবহারকারী, $problemsPulled টি সমস্যা, $bidsPulled টি বিড লোড হয়েছে"
            return SyncResult(
                isSuccess = true,
                usersCount = usersPulled,
                problemsCount = problemsPulled,
                bidsCount = bidsPulled,
                withdrawalsCount = withdrawalsPulled,
                message = summaryMsg,
                error = lastError
            )
        } catch (e: Exception) {
            val err = e.localizedMessage ?: e.message ?: "সিঙ্ক ত্রুটি"
            Log.e(TAG, "Global pull from Firestore error: $err")
            return SyncResult(
                isSuccess = false,
                usersCount = usersPulled,
                problemsCount = problemsPulled,
                bidsCount = bidsPulled,
                withdrawalsCount = withdrawalsPulled,
                message = "ক্লাউড সিঙ্ক ব্যর্থ: $err",
                error = err
            )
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

    suspend fun fetchSolverByIdOrPhoneFromCloud(query: String): UserEntity? {
        val db = requireDb() ?: return null
        val clean = query.trim()
        if (clean.isBlank()) return null
        return try {
            withTimeoutOrNull(4000L) {
                // 1. Try document ID / UID directly
                val docById = db.collection("users").document(clean).get().await()
                if (docById.exists() && docById.data != null) {
                    val user = mapToUserEntity(docById.data ?: emptyMap(), docById.id)
                    if (user != null && user.role.equals("SOLVER", ignoreCase = true)) {
                        return@withTimeoutOrNull user
                    }
                }
                // 2. Try by phone - fetch matching docs and strictly prioritize SOLVER profile
                val byPhone = db.collection("users").whereEqualTo("phone", clean).limit(10).get().await()
                val usersByPhone = byPhone.documents.mapNotNull { mapToUserEntity(it.data ?: emptyMap(), it.id) }
                val solverByPhone = usersByPhone.find { it.role.equals("SOLVER", ignoreCase = true) }
                if (solverByPhone != null) {
                    return@withTimeoutOrNull solverByPhone
                }

                // 3. Try by displayUid - fetch matching docs and strictly prioritize SOLVER profile
                val byDisplayUid = db.collection("users").whereEqualTo("displayUid", clean).limit(10).get().await()
                val usersByUid = byDisplayUid.documents.mapNotNull { mapToUserEntity(it.data ?: emptyMap(), it.id) }
                val solverByUid = usersByUid.find { it.role.equals("SOLVER", ignoreCase = true) }
                if (solverByUid != null) {
                    return@withTimeoutOrNull solverByUid
                }

                // Fallback only if no explicit SOLVER role document was found
                if (docById.exists() && docById.data != null) {
                    val user = mapToUserEntity(docById.data ?: emptyMap(), docById.id)
                    if (user != null && user.hasSolverRole) return@withTimeoutOrNull user
                }

                usersByPhone.find { it.hasSolverRole } ?: usersByUid.find { it.hasSolverRole }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud solver lookup by ID/Phone failed: ${e.message}")
            null
        }
    }

    suspend fun fetchUserByIdOrPhoneFromCloud(query: String): UserEntity? {
        val db = requireDb() ?: return null
        val clean = query.trim()
        if (clean.isBlank()) return null
        return try {
            withTimeoutOrNull(4000L) {
                // 1. Try document ID / UID directly
                val docById = db.collection("users").document(clean).get().await()
                if (docById.exists() && docById.data != null) {
                    return@withTimeoutOrNull mapToUserEntity(docById.data ?: emptyMap(), docById.id)
                }
                // 2. Try by phone
                val byPhone = db.collection("users").whereEqualTo("phone", clean).limit(1).get().await()
                val docPhone = byPhone.documents.firstOrNull()
                if (docPhone != null) {
                    return@withTimeoutOrNull mapToUserEntity(docPhone.data ?: emptyMap(), docPhone.id)
                }
                // 3. Try by displayUid
                val byDisplayUid = db.collection("users").whereEqualTo("displayUid", clean).limit(1).get().await()
                val docUid = byDisplayUid.documents.firstOrNull()
                if (docUid != null) {
                    return@withTimeoutOrNull mapToUserEntity(docUid.data ?: emptyMap(), docUid.id)
                }
                null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Cloud user lookup by ID/Phone failed: ${e.message}")
            null
        }
    }

    // ---------------- ENTITY MAPPERS WITH ROBUST FALLBACKS ----------------

    fun mapToUserEntity(m: Map<String, Any?>, fallbackId: String = ""): UserEntity? {
        return try {
            val id = (m["id"] ?: m["uid"] ?: m["userId"] ?: m["user_id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            val rawRole = (m["role"] ?: m["userRole"] ?: m["type"] ?: m["accountType"] ?: "USER").toString()
            val role = if (rawRole.contains("solver", ignoreCase = true) || rawRole.contains("worker", ignoreCase = true) || rawRole.contains("provider", ignoreCase = true)) "SOLVER" else if (rawRole.contains("admin", ignoreCase = true)) "ADMIN" else "USER"
            val isSolver = role.equals("SOLVER", ignoreCase = true)
            val isKyc = (m["isKycVerified"] as? Boolean) ?: (m["kycVerified"] as? Boolean) ?: (m["is_verified"] as? Boolean) ?: false
            val phone = (m["phone"] ?: m["userPhone"] ?: m["phoneNumber"] ?: m["mobile"] ?: m["user_phone"] ?: m["contact"] ?: "").toString()
            val email = (m["email"] ?: m["userEmail"] ?: m["mail"] ?: m["user_email"] ?: "").toString()
            val rawName = (m["name"] ?: m["userName"] ?: m["fullName"] ?: m["displayName"] ?: m["user_name"] ?: m["display_name"] ?: "").toString()
            val name = rawName.ifBlank { if (phone.isNotBlank()) phone else if (email.isNotBlank()) email.substringBefore("@") else "ব্যবহারকারী-${id.take(5)}" }
            
            UserEntity(
                id = id,
                name = name,
                displayUid = m["displayUid"]?.toString() ?: id.take(8),
                phone = phone,
                email = email,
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
                freeJobsUsedThisMonth = (m["freeJobsUsedThisMonth"] as? Number)?.toInt()
                    ?: (m["free_jobs_used_this_month"] as? Number)?.toInt() ?: 0,
                freeJobsMonthKey = m["freeJobsMonthKey"]?.toString()
                    ?: m["free_jobs_month_key"]?.toString() ?: "",
                cycleJobCount = (m["cycleJobCount"] as? Number)?.toInt()
                    ?: (m["cycle_job_count"] as? Number)?.toInt() ?: 0,
                cycleMissCount = (m["cycleMissCount"] as? Number)?.toInt()
                    ?: (m["cycle_miss_count"] as? Number)?.toInt() ?: 0,
                instantJobNotificationsEnabled = (m["instantJobNotificationsEnabled"] as? Boolean)
                    ?: (m["instant_job_notifications_enabled"] as? Boolean) ?: true,
                lastReputationDecayCheckAt = (m["lastReputationDecayCheckAt"] as? Number)?.toLong()
                    ?: (m["last_reputation_decay_check_at"] as? Number)?.toLong()
                    ?: System.currentTimeMillis(),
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
                hasReleaseRequest = (m["hasReleaseRequest"] as? Boolean) ?: false,
                releaseRequestExtraAmount = (m["releaseRequestExtraAmount"] as? Number)?.toDouble()
                    ?: (m["releaseRequestExtraAmount"]?.toString()?.toDoubleOrNull()) ?: 0.0,
                releaseRequestNote = m["releaseRequestNote"]?.toString() ?: "",
                releaseRequestedAt = (m["releaseRequestedAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                isDisputed = (m["isDisputed"] as? Boolean) ?: false,
                disputeReason = m["disputeReason"]?.toString()?.takeIf { it.isNotBlank() },
                disputeInitiatorId = m["disputeInitiatorId"]?.toString()?.takeIf { it.isNotBlank() },
                disputeInitiatorRole = m["disputeInitiatorRole"]?.toString()?.takeIf { it.isNotBlank() },
                disputedAt = (m["disputedAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                isAdminInvolvedInChat = (m["isAdminInvolvedInChat"] as? Boolean) ?: false,
                adminAssistanceRequestedBy = m["adminAssistanceRequestedBy"]?.toString()?.takeIf { it.isNotBlank() },
                adminAssistanceRequestedAt = (m["adminAssistanceRequestedAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                createdAt = (m["createdAt"] as? Number)?.toLong()
                    ?: (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                completedAt = (m["completedAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                isDirectContract = (m["isDirectContract"] as? Boolean)
                    ?: (m["is_direct_contract"] as? Boolean)
                    ?: id.startsWith("PROB_DIR_"),
                isPublic = (m["isPublic"] as? Boolean)
                    ?: (m["is_public"] as? Boolean)
                    ?: (!((m["isDirectContract"] as? Boolean) ?: id.startsWith("PROB_DIR_"))),
                directContractStatus = m["directContractStatus"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["direct_contract_status"]?.toString()?.takeIf { it.isNotBlank() },
                deadline = m["deadline"]?.toString() ?: "",
                isUserDeleted = (m["isUserDeleted"] as? Boolean) ?: (m["is_user_deleted"] as? Boolean) ?: false,
                appliedCommissionRate = if ((m["status"]?.toString() ?: "OPEN") == "OPEN" && ((m["acceptedSolverId"] as? String)?.isBlank() != false)) {
                    null
                } else {
                    ((m["appliedCommissionRate"] as? Number)?.toDouble()
                        ?: (m["applied_commission_rate"] as? Number)?.toDouble()
                        ?: (m["appliedCommissionRate"]?.toString()?.toDoubleOrNull()))?.takeIf { it >= 0.0 }
                },
                lastActivityAt = (m["lastActivityAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                solverLastSeenAt = (m["solverLastSeenAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                userLastSeenAt = (m["userLastSeenAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                isInstantJob = (m["isInstantJob"] as? Boolean) ?: (m["is_instant_job"] as? Boolean) ?: false,
                jobStatus = m["jobStatus"]?.toString()?.takeIf { it.isNotBlank() } ?: m["job_status"]?.toString()?.takeIf { it.isNotBlank() },
                broadcastRadiusKm = (m["broadcastRadiusKm"] as? Number)?.toDouble() ?: (m["broadcast_radius_km"] as? Number)?.toDouble() ?: (m["broadcastRadiusKm"]?.toString()?.toDoubleOrNull()),
                acceptedAt2 = (m["acceptedAt2"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["accepted_at2"] as? Number)?.toLong()?.takeIf { it > 0L },
                onWayAt = (m["onWayAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["on_way_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                arrivedAt = (m["arrivedAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["arrived_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                jobStartedAt = (m["jobStartedAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["job_started_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                solverLiveLat = (m["solverLiveLat"] as? Number)?.toDouble() ?: (m["solver_live_lat"] as? Number)?.toDouble() ?: (m["solverLiveLat"]?.toString()?.toDoubleOrNull()),
                solverLiveLng = (m["solverLiveLng"] as? Number)?.toDouble() ?: (m["solver_live_lng"] as? Number)?.toDouble() ?: (m["solverLiveLng"]?.toString()?.toDoubleOrNull()),
                solverLiveUpdatedAt = (m["solverLiveUpdatedAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["solver_live_updated_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                userLiveLat = (m["userLiveLat"] as? Number)?.toDouble() ?: (m["user_live_lat"] as? Number)?.toDouble() ?: (m["userLiveLat"]?.toString()?.toDoubleOrNull()),
                userLiveLng = (m["userLiveLng"] as? Number)?.toDouble() ?: (m["user_live_lng"] as? Number)?.toDouble() ?: (m["userLiveLng"]?.toString()?.toDoubleOrNull()),
                pendingExtraAmount = (m["pendingExtraAmount"] as? Number)?.toDouble()?.takeIf { it > 0.0 } ?: (m["pending_extra_amount"] as? Number)?.toDouble()?.takeIf { it > 0.0 },
                pendingExtraAmountNote = m["pendingExtraAmountNote"]?.toString()?.takeIf { it.isNotBlank() } ?: m["pending_extra_amount_note"]?.toString()?.takeIf { it.isNotBlank() },
                pendingExtraAmountRequestedAt = (m["pendingExtraAmountRequestedAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["pending_extra_amount_requested_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                confirmedExtraAmountTotal = (m["confirmedExtraAmountTotal"] as? Number)?.toDouble() ?: (m["confirmed_extra_amount_total"] as? Number)?.toDouble() ?: 0.0,
                broadcastTimerStartedAt = (m["broadcastTimerStartedAt"] as? Number)?.toLong()?.takeIf { it > 0L } ?: (m["broadcast_timer_started_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                disputeResolutionDecision = m["disputeResolutionDecision"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["dispute_resolution_decision"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["resolutionDecision"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["decision"]?.toString()?.takeIf { it.isNotBlank() },
                disputeResolutionType = m["disputeResolutionType"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["dispute_resolution_type"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["resolutionType"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["resolution"]?.toString()?.takeIf { it.isNotBlank() },
                disputeResolutionNote = m["disputeResolutionNote"]?.toString()
                    ?: m["dispute_resolution_note"]?.toString()
                    ?: m["resolutionNote"]?.toString()
                    ?: m["adminDecisionNote"]?.toString()
                    ?: m["decisionNote"]?.toString(),
                disputeResolvedAt = (m["disputeResolvedAt"] as? Number)?.toLong()?.takeIf { it > 0L }
                    ?: (m["dispute_resolved_at"] as? Number)?.toLong()?.takeIf { it > 0L }
                    ?: (m["resolvedAt"] as? Number)?.toLong()?.takeIf { it > 0L },
                disputeResultSeenByUser = (m["disputeResultSeenByUser"] as? Boolean)
                    ?: (m["dispute_result_seen_by_user"] as? Boolean)
                    ?: (m["resultSeenByUser"] as? Boolean)
                    ?: false,
                disputeResultSeenBySolver = (m["disputeResultSeenBySolver"] as? Boolean)
                    ?: (m["dispute_result_seen_by_solver"] as? Boolean)
                    ?: (m["resultSeenBySolver"] as? Boolean)
                    ?: false,
                disputeProgressAtSettlement = (m["disputeProgressAtSettlement"] as? Number)?.toInt()?.takeIf { it > 0 }
                    ?: (m["dispute_progress_at_settlement"] as? Number)?.toInt()?.takeIf { it > 0 }
                    ?: (m["progressAtSettlement"] as? Number)?.toInt()?.takeIf { it > 0 },
                solverCancelledNotice = m["solverCancelledNotice"]?.toString()?.takeIf { it.isNotBlank() }
                    ?: m["solver_cancelled_notice"]?.toString()?.takeIf { it.isNotBlank() },
                disputeSettledAt = (m["disputeSettledAt"] as? Number)?.toLong()?.takeIf { it > 0L }
                    ?: (m["dispute_settled_at"] as? Number)?.toLong()?.takeIf { it > 0L },
                disputeSplitSolverPercent = (m["disputeSplitSolverPercent"] as? Number)?.toDouble()
                    ?: (m["dispute_split_solver_percent"] as? Number)?.toDouble()
                    ?: (m["splitSolverPercent"] as? Number)?.toDouble()
                    ?: (m["solverPercent"] as? Number)?.toDouble()
                    ?: (m["disputeSplitSolverPercent"]?.toString()?.toDoubleOrNull()),
                disputeProgressAtRaise = (m["disputeProgressAtRaise"] as? Number)?.toInt()?.takeIf { it > 0 }
                    ?: (m["dispute_progress_at_raise"] as? Number)?.toInt()?.takeIf { it > 0 }
                    ?: (m["progressAtRaise"] as? Number)?.toInt()?.takeIf { it > 0 },
                completionResultSeenByUser = (m["completionResultSeenByUser"] as? Boolean)
                    ?: (m["completion_result_seen_by_user"] as? Boolean)
                    ?: false,
                completionResultSeenBySolver = (m["completionResultSeenBySolver"] as? Boolean)
                    ?: (m["completion_result_seen_by_solver"] as? Boolean)
                    ?: false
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
                progressAtCancel = (m["progressAtCancel"] as? Number)?.toInt(),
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
                isActive = m["isActive"] as? Boolean ?: (m["is_active"] as? Boolean) ?: true,
                instantJobEnabled = (m["instantJobEnabled"] as? Boolean) ?: (m["instant_job_enabled"] as? Boolean) ?: false,
                instantJobRadiusKm = (m["instantJobRadiusKm"] as? Number)?.toDouble() ?: (m["instant_job_radius_km"] as? Number)?.toDouble() ?: 5.0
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
            val gross = (m["grossAmount"] as? Number)?.toDouble() ?: 0.0
            val commPercent = (m["commissionPercent"] as? Number)?.toDouble() ?: 10.0
            val commAmount = (m["commissionAmount"] as? Number)?.toDouble() ?: 0.0
            val net = (m["netAmount"] as? Number)?.toDouble() ?: 0.0
            val rawType = m["type"]?.toString()?.trim()
            val problemTitle = m["problemTitle"]?.toString() ?: ""

            val resolvedType = when {
                !rawType.isNullOrBlank() -> rawType
                // Legacy transactions that were saved without type field:
                // Refund transactions always have 0% commission, 0 commission amount, and gross == net
                commAmount == 0.0 && commPercent == 0.0 && gross > 0.0 && gross == net -> "REFUND"
                problemTitle.contains("বাতিল", ignoreCase = true) || problemTitle.contains("রিফান্ড", ignoreCase = true) -> "REFUND"
                else -> "PAYMENT"
            }

            TransactionEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                problemTitle = problemTitle,
                userId = m["userId"]?.toString() ?: "",
                solverId = m["solverId"]?.toString() ?: "",
                grossAmount = gross,
                commissionPercent = commPercent,
                commissionAmount = commAmount,
                netAmount = net,
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                baseAmount = (m["baseAmount"] as? Number)?.toDouble() ?: 0.0,
                extraAmount = (m["extraAmount"] as? Number)?.toDouble() ?: 0.0,
                baseCommissionAmount = (m["baseCommissionAmount"] as? Number)?.toDouble() ?: 0.0,
                extraCommissionAmount = (m["extraCommissionAmount"] as? Number)?.toDouble() ?: 0.0,
                extraCommissionApplied = m["extraCommissionApplied"] as? Boolean ?: false,
                wasFreeQuotaJob = m["wasFreeQuotaJob"] as? Boolean ?: false,
                type = resolvedType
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
            val senderName = m["senderName"]?.toString() ?: ""
            val senderId = m["senderId"]?.toString() ?: ""
            val rawIsAdmin = (m["isAdminMessage"] as? Boolean) ?: false
            val isAdmin = rawIsAdmin ||
                    senderName.contains("Support Manager", ignoreCase = true) ||
                    senderName.contains("সাপোর্ট ম্যানেজার", ignoreCase = true) ||
                    senderName.contains("অ্যাডমিন", ignoreCase = true) ||
                    senderName.contains("Admin", ignoreCase = true) ||
                    senderId.startsWith("ADMIN", ignoreCase = true) ||
                    senderId.equals("ADMIN_SYSTEM", ignoreCase = true) ||
                    senderId.equals("admin", ignoreCase = true)

            MessageEntity(
                id = id,
                problemId = m["problemId"]?.toString() ?: "",
                senderId = senderId,
                receiverId = m["receiverId"]?.toString() ?: "",
                senderName = senderName,
                content = m["content"]?.toString() ?: "",
                timestamp = (m["timestamp"] as? Number)?.toLong() ?: System.currentTimeMillis(),
                isRead = m["isRead"] as? Boolean ?: false,
                fileUrl = m["fileUrl"]?.toString()?.takeIf { it.isNotBlank() },
                fileName = m["fileName"]?.toString()?.takeIf { it.isNotBlank() },
                fileType = m["fileType"]?.toString()?.takeIf { it.isNotBlank() },
                isDirectContractProposal = m["isDirectContractProposal"] as? Boolean ?: false,
                directContractBudget = (m["directContractBudget"] as? Number)?.toDouble(),
                directContractDuration = m["directContractDuration"]?.toString()?.takeIf { it.isNotBlank() },
                isAdminMessage = isAdmin,
                isDisputeNotice = (m["isDisputeNotice"] as? Boolean) ?: false,
                isSystemEvent = (m["isSystemEvent"] as? Boolean) ?: false,
                systemEventType = m["systemEventType"]?.toString()?.takeIf { it.isNotBlank() }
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

    fun mapToFaqEntity(m: Map<String, Any?>, fallbackId: String = ""): FaqEntity? {
        return try {
            val id = (m["id"] ?: fallbackId)?.toString()?.takeIf { it.isNotBlank() } ?: return null
            FaqEntity(
                id = id,
                question = m["question"]?.toString() ?: m["title"]?.toString() ?: "",
                answer = m["answer"]?.toString() ?: m["desc"]?.toString() ?: "",
                targetAudience = m["targetAudience"]?.toString() ?: "USER",
                displayOrder = (m["displayOrder"] as? Number)?.toInt() ?: 0,
                isActive = (m["isActive"] as? Boolean) ?: true,
                createdAt = (m["createdAt"] as? Number)?.toLong() ?: System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.w(TAG, "Failed to map Firestore FAQ document: ${e.message}")
            null
        }
    }

    // ---------------- REALTIME SNAPSHOT LISTENERS ----------------

    suspend fun startRealtimeListeners() {
        val db = requireDb() ?: run {
            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = true,
                syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ"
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

                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.userDao().deleteUser(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingUser = mapToUserEntity(data, docId) ?: continue
                                    val localUser = database.userDao().getUserById(incomingUser.id)
                                    if (localUser != null && getUserTimestamp(localUser) > getUserTimestamp(incomingUser)) {
                                        // Stale snapshot event: local data is newer, skip overwriting
                                        continue
                                    }
                                    val userWithPass = if (localUser != null && incomingUser.password.isBlank() && localUser.password.isNotBlank()) {
                                        incomingUser.copy(password = localUser.password)
                                    } else incomingUser
                                    val finalUser = if (localUser != null) {
                                        userWithPass.copy(balance = localUser.balance)
                                    } else userWithPass
                                    database.userDao().insertUser(finalUser)
                                }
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

                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.problemDao().deleteProblem(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingProb = mapToProblemEntity(data, docId) ?: continue
                                    val localProb = database.problemDao().getProblemById(incomingProb.id)
                                    if (localProb != null && getProblemTimestamp(localProb) > getProblemTimestamp(incomingProb)) {
                                        // Stale snapshot event: local problem state is newer, skip overwriting
                                        continue
                                    }
                                    database.problemDao().insertProblem(incomingProb)
                                }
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

                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.bidDao().deleteBid(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingBid = mapToBidEntity(data, docId) ?: continue
                                    database.bidDao().insertBid(incomingBid)
                                }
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

                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.withdrawalDao().deleteWithdrawal(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingWith = mapToWithdrawalEntity(data, docId) ?: continue
                                    database.withdrawalDao().insertWithdrawal(incomingWith)
                                }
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
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.categoryDao().deleteCategory(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingCat = mapToCategoryEntity(data, docId) ?: continue
                                    database.categoryDao().insertCategory(incomingCat)
                                }
                            }
                        }
                    }
                }
            }

            // 6. Ratings real-time listener
            ratingsListener?.remove()
            ratingsListener = db.collection("ratings").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.ratingDao().deleteRating(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingRating = mapToRatingEntity(data, docId) ?: continue
                                    database.ratingDao().insertRating(incomingRating)
                                }
                            }
                        }
                    }
                }
            }

            // 7. Messages real-time listener
            messagesListener?.remove()
            messagesListener = db.collection("messages").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.messageDao().deleteMessage(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingMsg = mapToMessageEntity(data, docId) ?: continue
                                    val localMsg = database.messageDao().getMessageById(incomingMsg.id)
                                    // Preserve local read receipt if marked read locally
                                    val finalMsg = if (localMsg != null && localMsg.isRead && !incomingMsg.isRead) {
                                        incomingMsg.copy(isRead = true)
                                    } else incomingMsg
                                    database.messageDao().insertMessage(finalMsg)
                                }
                            }
                        }
                    }
                }
            }

            // 8. Transactions real-time listener
            transactionsListener?.remove()
            transactionsListener = db.collection("transactions").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    rawTransactions = snapshot.documents.mapNotNull { it.data }
                    recalculateMetrics()

                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.transactionDao().deleteTransaction(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingTrx = mapToTransactionEntity(data, docId) ?: continue
                                    database.transactionDao().insertTransaction(incomingTrx)
                                }
                            }
                        }
                    }
                }
            }

            // 9. Escrows real-time listener
            escrowsListener?.remove()
            escrowsListener = db.collection("escrows").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.escrowDao().deleteEscrow(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingEscrow = mapToEscrowEntity(data, docId) ?: continue
                                    val localEscrow = database.escrowDao().getByProblemId(incomingEscrow.problemId)
                                    if (localEscrow != null && getEscrowTimestamp(localEscrow) > getEscrowTimestamp(incomingEscrow)) {
                                        // Local escrow state is newer, skip stale cloud write
                                        continue
                                    }
                                    database.escrowDao().insertEscrow(incomingEscrow)
                                }
                            }
                        }
                    }
                }
            }

            // 10. Additional Charges real-time listener
            additionalChargesListener?.remove()
            additionalChargesListener = db.collection("additional_charges").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.additionalChargeDao().delete(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingCharge = mapToAdditionalChargeEntity(data, docId) ?: continue
                                    val localCharge = database.additionalChargeDao().getChargeById(incomingCharge.id)
                                    if (localCharge != null && getAdditionalChargeTimestamp(localCharge) > getAdditionalChargeTimestamp(incomingCharge)) {
                                        // Local charge state is newer, skip stale cloud write
                                        continue
                                    }
                                    database.additionalChargeDao().insert(incomingCharge)
                                }
                            }
                        }
                    }
                }
            }

            // 11. Reputation Events real-time listener
            reputationEventsListener?.remove()
            reputationEventsListener = db.collection("reputation_events").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.reputationEventDao().delete(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingEvent = mapToReputationEventEntity(data, docId) ?: continue
                                    database.reputationEventDao().insert(incomingEvent)
                                }
                            }
                        }
                    }
                }
            }

            // 12. Notifications real-time listener
            notificationsListener?.remove()
            notificationsListener = db.collection("notifications").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.notificationDao().deleteNotification(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingNotif = mapToNotificationEntity(data, docId) ?: continue
                                    database.notificationDao().insertNotification(incomingNotif)
                                }
                            }
                        }
                    }
                }
            }

            // 13. Platform Settings real-time listener
            platformSettingsListener?.remove()
            platformSettingsListener = db.collection("platform_settings").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.platformSettingDao().deleteSetting(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingSetting = mapToPlatformSettingEntity(data, docId) ?: continue
                                    database.platformSettingDao().insertSetting(incomingSetting)
                                }
                            }
                        }
                    }
                }
            }

            // 14. FAQs real-time listener
            faqsListener?.remove()
            faqsListener = db.collection("faqs").addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w(TAG, "FAQs snapshot listener error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot != null) {
                    val database = localDb ?: return@addSnapshotListener
                    syncWriteScope.launch {
                        for (change in snapshot.documentChanges) {
                            val docId = change.document.id
                            when (change.type) {
                                DocumentChange.Type.REMOVED -> {
                                    database.faqDao().deleteFaqById(docId)
                                }
                                DocumentChange.Type.ADDED, DocumentChange.Type.MODIFIED -> {
                                    val data = change.document.data
                                    val incomingFaq = mapToFaqEntity(data, docId) ?: continue
                                    database.faqDao().insertFaq(incomingFaq)
                                }
                            }
                        }
                    }
                }
            }

            // 15. Typing status real-time listener
            typingListener?.remove()
            typingListener = db.collection("typing_status").addSnapshotListener { snapshot, _ ->
                if (snapshot != null) {
                    val newMap = mutableMapOf<String, Long>()
                    val now = System.currentTimeMillis()
                    for (doc in snapshot.documents) {
                        val data = doc.data ?: continue
                        val isTyping = data["isTyping"] as? Boolean ?: false
                        val ts = (data["timestamp"] as? Number)?.toLong() ?: 0L
                        if (isTyping && (now - ts) < 8000L) {
                            newMap[doc.id] = ts
                        }
                    }
                    _typingStatusMap.value = newMap
                }
            }

            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = true,
                syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ",
                lastSyncTimestamp = System.currentTimeMillis()
            )
        } catch (e: Exception) {
            Log.e(TAG, "Snapshot listeners update: ${e.message}")
            _liveMetrics.value = _liveMetrics.value.copy(
                isConnected = true,
                syncStatusMessage = "Firestore ক্লাউড রিয়েল-টাইম লাইভ"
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

        val totalTransactionVolume = if (rawTransactions.isNotEmpty()) {
            rawTransactions.sumOf { (it["grossAmount"] as? Number)?.toDouble() ?: 0.0 }
        } else {
            rawProblems
                .filter { (it["status"] as? String)?.equals("COMPLETED", ignoreCase = true) == true }
                .sumOf { (it["acceptedAmount"] as? Number)?.toDouble() ?: 0.0 }
        }
        
        val platformRevenue = if (rawTransactions.isNotEmpty()) {
            rawTransactions.sumOf { (it["commissionAmount"] as? Number)?.toDouble() ?: 0.0 }
        } else {
            rawProblems
                .filter { (it["status"] as? String)?.equals("COMPLETED", ignoreCase = true) == true }
                .sumOf { p ->
                    val amount = (p["acceptedAmount"] as? Number)?.toDouble() ?: 0.0
                    val rate = (p["appliedCommissionRate"] as? Number)?.toDouble()
                        ?: (p["applied_commission_rate"] as? Number)?.toDouble()
                        ?: (p["appliedCommissionRate"]?.toString()?.toDoubleOrNull())
                        ?: 10.0
                    amount * (rate / 100.0)
                }
        }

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
                    "linkedAccountId" to (user.linkedAccountId ?: ""),
                    "solverCategories" to user.solverCategories,
                    "favoriteSolverIds" to user.favoriteSolverIds,
                    "skills" to user.solverCategories.split(",").filter { it.isNotBlank() },
                    "hasCompletedSolverSetup" to user.hasCompletedSolverSetup,
                    "hasUserRole" to user.hasUserRole,
                    "hasSolverRole" to user.hasSolverRole,
                    "reputationScore" to user.reputationScore,
                    "freeJobsUsedThisMonth" to user.freeJobsUsedThisMonth,
                    "freeJobsMonthKey" to user.freeJobsMonthKey,
                    "cycleJobCount" to user.cycleJobCount,
                    "cycleMissCount" to user.cycleMissCount,
                    "instantJobNotificationsEnabled" to user.instantJobNotificationsEnabled,
                    "lastReputationDecayCheckAt" to user.lastReputationDecayCheckAt,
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

    fun incrementUserBalance(userId: String, amount: Double) {
        if (userId.isBlank() || amount == 0.0) return
        syncScope.launch {
            try {
                val db = requireDb()
                if (db != null) {
                    try {
                        withTimeoutOrNull(3000L) {
                            db.collection("users").document(userId)
                                .update(
                                    "balance", FieldValue.increment(amount),
                                    "lastUpdated", System.currentTimeMillis()
                                ).await()
                        }
                    } catch (e: Exception) {
                        // If document doesn't have balance field or update fails, fetch and set with merge
                        val snap = withTimeoutOrNull(2500L) {
                            db.collection("users").document(userId).get().await()
                        }
                        val currentCloudBal = (snap?.get("balance") as? Number)?.toDouble() ?: 0.0
                        val newBal = currentCloudBal + amount
                        withTimeoutOrNull(2500L) {
                            db.collection("users").document(userId).set(
                                mapOf(
                                    "balance" to newBal,
                                    "lastUpdated" to System.currentTimeMillis()
                                ),
                                SetOptions.merge()
                            ).await()
                        }
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to increment user balance in cloud: ${e.message}")
            }
        }
    }

    fun syncProblem(problem: ProblemEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val problemMap = hashMapOf<String, Any?>(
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
                    "hasReleaseRequest" to problem.hasReleaseRequest,
                    "releaseRequestExtraAmount" to problem.releaseRequestExtraAmount,
                    "releaseRequestNote" to problem.releaseRequestNote,
                    "releaseRequestedAt" to (problem.releaseRequestedAt ?: 0L),
                    "isDirectContract" to problem.isDirectContract,
                    "isPublic" to problem.isPublic,
                    "directContractStatus" to (problem.directContractStatus ?: ""),
                    "deadline" to problem.deadline,
                    "isUserDeleted" to problem.isUserDeleted,
                    "appliedCommissionRate" to problem.appliedCommissionRate,
                    "isDisputed" to problem.isDisputed,
                    "disputeReason" to (problem.disputeReason ?: ""),
                    "disputeInitiatorId" to (problem.disputeInitiatorId ?: ""),
                    "disputeInitiatorRole" to (problem.disputeInitiatorRole ?: ""),
                    "disputedAt" to (problem.disputedAt ?: 0L),
                    "isAdminInvolvedInChat" to problem.isAdminInvolvedInChat,
                    "adminAssistanceRequestedBy" to (problem.adminAssistanceRequestedBy ?: ""),
                    "adminAssistanceRequestedAt" to (problem.adminAssistanceRequestedAt ?: 0L),
                    "bidsCount" to problem.bidsCount,
                    "createdAt" to problem.createdAt,
                    "completedAt" to (problem.completedAt ?: 0L),
                    "lastActivityAt" to (problem.lastActivityAt ?: 0L),
                    "solverLastSeenAt" to (problem.solverLastSeenAt ?: 0L),
                    "userLastSeenAt" to (problem.userLastSeenAt ?: 0L),
                    "isInstantJob" to problem.isInstantJob,
                    "jobStatus" to (problem.jobStatus ?: ""),
                    "broadcastRadiusKm" to problem.broadcastRadiusKm,
                    "acceptedAt2" to (problem.acceptedAt2 ?: 0L),
                    "onWayAt" to (problem.onWayAt ?: 0L),
                    "arrivedAt" to (problem.arrivedAt ?: 0L),
                    "jobStartedAt" to (problem.jobStartedAt ?: 0L),
                    "solverLiveLat" to problem.solverLiveLat,
                    "solverLiveLng" to problem.solverLiveLng,
                    "solverLiveUpdatedAt" to (problem.solverLiveUpdatedAt ?: 0L),
                    "userLiveLat" to problem.userLiveLat,
                    "userLiveLng" to problem.userLiveLng,
                    "pendingExtraAmount" to (problem.pendingExtraAmount ?: 0.0),
                    "pendingExtraAmountNote" to (problem.pendingExtraAmountNote ?: ""),
                    "pendingExtraAmountRequestedAt" to (problem.pendingExtraAmountRequestedAt ?: 0L),
                    "confirmedExtraAmountTotal" to problem.confirmedExtraAmountTotal,
                    "broadcastTimerStartedAt" to (problem.broadcastTimerStartedAt ?: 0L),
                    "disputeSettledAt" to (problem.disputeSettledAt ?: 0L),
                    "disputeResolutionDecision" to (problem.disputeResolutionDecision ?: ""),
                    "disputeResolutionType" to (problem.disputeResolutionType ?: ""),
                    "disputeResolutionNote" to (problem.disputeResolutionNote ?: ""),
                    "disputeResolvedAt" to (problem.disputeResolvedAt ?: 0L),
                    "disputeResultSeenByUser" to problem.disputeResultSeenByUser,
                    "disputeResultSeenBySolver" to problem.disputeResultSeenBySolver,
                    "disputeProgressAtSettlement" to (problem.disputeProgressAtSettlement ?: 0),
                    "solverCancelledNotice" to (problem.solverCancelledNotice ?: ""),
                    "disputeSplitSolverPercent" to (problem.disputeSplitSolverPercent ?: 0.0),
                    "disputeProgressAtRaise" to (problem.disputeProgressAtRaise ?: 0),
                    "completionResultSeenByUser" to problem.completionResultSeenByUser,
                    "completionResultSeenBySolver" to problem.completionResultSeenBySolver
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
                    "isActive" to category.isActive,
                    "instantJobEnabled" to category.instantJobEnabled,
                    "instantJobRadiusKm" to category.instantJobRadiusKm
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
                    "progressAtCancel" to (bid.progressAtCancel ?: 0),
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
                    "timestamp" to message.timestamp,
                    "isRead" to message.isRead,
                    "fileUrl" to (message.fileUrl ?: ""),
                    "fileName" to (message.fileName ?: ""),
                    "fileType" to (message.fileType ?: ""),
                    "isDirectContractProposal" to message.isDirectContractProposal,
                    "directContractBudget" to (message.directContractBudget ?: 0.0),
                    "directContractDuration" to (message.directContractDuration ?: ""),
                    "isAdminMessage" to message.isAdminMessage,
                    "isDisputeNotice" to message.isDisputeNotice
                )
                withTimeoutOrNull(2500L) {
                    db.collection("messages").document(message.id).set(msgMap, SetOptions.merge()).await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync message to Firestore: ${e.message}")
            }
        }
    }

    fun syncMessagesMarkRead(problemId: String, receiverId: String) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val unreadDocs = db.collection("messages")
                    .whereEqualTo("problemId", problemId)
                    .whereEqualTo("receiverId", receiverId)
                    .whereEqualTo("isRead", false)
                    .get()
                    .await()
                if (!unreadDocs.isEmpty) {
                    val batch = db.batch()
                    for (doc in unreadDocs.documents) {
                        batch.update(doc.reference, "isRead", true)
                    }
                    batch.commit().await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to mark messages as read in Firestore: ${e.message}")
            }
        }
    }

    fun syncNotificationsMarkAllRead(userId: String) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val unreadDocs = db.collection("notifications")
                    .whereEqualTo("userId", userId)
                    .whereEqualTo("isRead", false)
                    .get()
                    .await()
                if (!unreadDocs.isEmpty) {
                    val batch = db.batch()
                    for (doc in unreadDocs.documents) {
                        batch.update(doc.reference, "isRead", true)
                    }
                    batch.commit().await()
                }
            } catch (e: Exception) {
                Log.w(TAG, "Failed to mark notifications as read in Firestore: ${e.message}")
            }
        }
    }

    fun syncNotificationMarkRead(notificationId: String) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                db.collection("notifications").document(notificationId)
                    .update("isRead", true)
                    .await()
            } catch (e: Exception) {
                Log.w(TAG, "Failed to mark notification as read in Firestore: ${e.message}")
            }
        }
    }

    fun setTypingStatus(problemId: String, userId: String, isTyping: Boolean) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val docId = "${problemId}_${userId}"
                val map = hashMapOf(
                    "problemId" to problemId,
                    "userId" to userId,
                    "isTyping" to isTyping,
                    "timestamp" to System.currentTimeMillis()
                )
                db.collection("typing_status").document(docId).set(map, SetOptions.merge()).await()
            } catch (_: Exception) {}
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
                    "timestamp" to transaction.timestamp,
                    "baseAmount" to transaction.baseAmount,
                    "extraAmount" to transaction.extraAmount,
                    "baseCommissionAmount" to transaction.baseCommissionAmount,
                    "extraCommissionAmount" to transaction.extraCommissionAmount,
                    "extraCommissionApplied" to transaction.extraCommissionApplied,
                    "wasFreeQuotaJob" to transaction.wasFreeQuotaJob,
                    "type" to transaction.type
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

    fun syncFaq(faq: FaqEntity) {
        syncScope.launch {
            try {
                val db = requireDb() ?: return@launch
                val faqMap = mapOf(
                    "id" to faq.id,
                    "question" to faq.question,
                    "answer" to faq.answer,
                    "targetAudience" to faq.targetAudience,
                    "displayOrder" to faq.displayOrder,
                    "isActive" to faq.isActive,
                    "createdAt" to faq.createdAt
                )
                db.collection("faqs").document(faq.id).set(faqMap, SetOptions.merge()).await()
                Log.d(TAG, "FAQ synced to Firestore: ${faq.id}")
            } catch (e: Exception) {
                Log.w(TAG, "Failed to sync FAQ to Firestore: ${e.message}")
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

    suspend fun clearAllCloudData(context: android.content.Context? = null): Boolean {
        return try {
            val db = requireDb() ?: return false
            val collections = listOf(
                "users",
                "problems",
                "bids",
                "categories",
                "kycRequests",
                "withdrawals",
                "transactions",
                "escrows",
                "ratings",
                "reputation_events",
                "messages",
                "typing_status",
                "notifications",
                "platform_settings",
                "additional_charges",
                "reports",
                "admin_audit_logs",
                "faqs"
            )

            for (colName in collections) {
                try {
                    var hasMore = true
                    while (hasMore) {
                        val snapshot = db.collection(colName).limit(500).get().await()
                        if (snapshot.isEmpty) {
                            hasMore = false
                        } else {
                            val batch = db.batch()
                            for (doc in snapshot.documents) {
                                batch.delete(doc.reference)
                            }
                            batch.commit().await()
                            if (snapshot.size() < 500) {
                                hasMore = false
                            }
                        }
                    }
                    Log.d(TAG, "Cleared cloud collection: $colName")
                } catch (ce: Exception) {
                    Log.w(TAG, "Error clearing collection $colName: ${ce.message}")
                }
            }

            // Best effort Firebase Storage deletion
            try {
                val app = try { FirebaseApp.getInstance() } catch (_: Exception) { null }
                val storage = if (app != null) com.google.firebase.storage.FirebaseStorage.getInstance(app) else com.google.firebase.storage.FirebaseStorage.getInstance()
                val rootFolders = listOf("profile_images", "kyc_docs", "chat_attachments", "uploads")
                for (folder in rootFolders) {
                    try {
                        val folderRef = storage.reference.child(folder)
                        val listResult = folderRef.listAll().await()
                        for (item in listResult.items) {
                            try { item.delete().await() } catch (_: Exception) {}
                        }
                    } catch (_: Exception) {}
                }
            } catch (se: Exception) {
                Log.w(TAG, "Storage cleanup skipped/completed with warnings: ${se.message}")
            }

            // Local storage file cleanup
            if (context != null) {
                try {
                    val localDirs = listOf("kyc_docs", "chat_attachments", "profile_images")
                    for (dirName in localDirs) {
                        val dir = java.io.File(context.filesDir, dirName)
                        if (dir.exists()) {
                            dir.deleteRecursively()
                        }
                    }
                    context.cacheDir.deleteRecursively()
                } catch (fe: Exception) {
                    Log.w(TAG, "Local file cleanup warning: ${fe.message}")
                }
            }

            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to clear all cloud data: ${e.message}")
            false
        }
    }
}
