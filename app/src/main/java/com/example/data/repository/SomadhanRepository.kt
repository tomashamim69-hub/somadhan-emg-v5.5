package com.example.data.repository

import android.util.Log
import com.example.data.database.AppDatabase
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
import com.example.data.security.PasswordHasher
import com.example.util.DistanceUtil
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.tasks.await
import java.util.UUID

class SomadhanRepository(private val db: AppDatabase) {

    private val userDao = db.userDao()
    private val categoryDao = db.categoryDao()
    private val problemDao = db.problemDao()
    private val bidDao = db.bidDao()
    private val messageDao = db.messageDao()
    private val ratingDao = db.ratingDao()
    private val notificationDao = db.notificationDao()
    private val withdrawalDao = db.withdrawalDao()
    private val transactionDao = db.transactionDao()
    private val platformSettingDao = db.platformSettingDao()
    private val escrowDao = db.escrowDao()
    private val additionalChargeDao = db.additionalChargeDao()
    private val reputationEventDao = db.reputationEventDao()
    private val adminAuditLogDao = db.adminAuditLogDao()
    private val faqDao = db.faqDao()

    val lastDebugInfo = MutableStateFlow<String?>(null)

    data class CommissionBreakdown(
        val rate: Double = 10.0,
        val baseCommission: Double,
        val extraCommission: Double,
        val totalCommission: Double,
        val netAmount: Double,
        val extraCommissionApplied: Boolean,
        val wasFreeQuotaJob: Boolean
    )

    suspend fun calculateCommissionBreakdown(
        problem: ProblemEntity,
        solverId: String,
        baseAmount: Double,
        extraAmount: Double
    ): CommissionBreakdown {
        val normalRate = problem.appliedCommissionRate
            ?: platformSettingDao.getSetting("commission_percent")?.toDoubleOrNull()
            ?: 10.0

        // এই জবটা কি accept করার সময় ফ্রি-কোটা হিসেবে লক হয়েছিল? (appliedCommissionRate == 0.0 মানে ফ্রি ছিল)
        val wasFreeQuotaJob = problem.appliedCommissionRate == 0.0

        val baseCommission = if (wasFreeQuotaJob) 0.0 else Math.round(baseAmount * (normalRate / 100.0)).toDouble()

        val extraToggleOn = platformSettingDao.getSetting("extra_amount_commission_enabled")?.toBooleanStrictOrNull() ?: true
        val discountPercent = platformSettingDao.getSetting("extra_amount_commission_discount_percent")?.toDoubleOrNull()
            ?: platformSettingDao.getSetting("extra_amount_commission_percent")?.toDoubleOrNull()
            ?: 50.0

        // অতিরিক্ত বিলে কমিশনের হিসাব (সংশোধিত ডিসকাউন্ট ফর্মুলা):
        // ১. সাধারণ প্ল্যাটফর্ম কমিশনের হার দিয়ে extra amount-এর স্বাভাবিক কমিশন হিসাব:
        //    val normalExtraCommission = extraAmount * (normalCommissionRate / 100.0)
        // ২. টগল চালু থাকলে সেই স্বাভাবিক কমিশনের উপর discountPercent% ছাড় (যেমন ৫০% ছাড়):
        //    val extraCommission = normalExtraCommission * (1.0 - (discountPercent / 100.0))
        // ৩. টগল বন্ধ থাকলে কোনো ছাড় নেই (পুরো normal rate-এ কমিশন হবে):
        //    val extraCommission = normalExtraCommission
        val normalExtraCommission = if (extraAmount > 0.0) extraAmount * (normalRate / 100.0) else 0.0
        val rawExtraCommission = if (extraAmount <= 0.0) {
            0.0
        } else if (extraToggleOn) {
            val clampedDiscount = discountPercent.coerceIn(0.0, 100.0)
            normalExtraCommission * (1.0 - (clampedDiscount / 100.0))
        } else {
            normalExtraCommission
        }
        val extraCommission = Math.round(rawExtraCommission).toDouble()

        val totalCommission = Math.round(baseCommission + extraCommission).toDouble()
        val grossAmount = Math.round(baseAmount + extraAmount).toDouble()
        val netAmount = Math.round(grossAmount - totalCommission).toDouble()

        return CommissionBreakdown(
            rate = if (wasFreeQuotaJob) 0.0 else normalRate,
            baseCommission = baseCommission,
            extraCommission = extraCommission,
            totalCommission = totalCommission,
            netAmount = netAmount,
            extraCommissionApplied = extraToggleOn && extraAmount > 0.0,
            wasFreeQuotaJob = wasFreeQuotaJob
        )
    }

    suspend fun previewCommissionBreakdown(
        problem: ProblemEntity,
        solverId: String,
        baseAmount: Double,
        extraAmount: Double
    ): CommissionBreakdown = calculateCommissionBreakdown(problem, solverId, baseAmount, extraAmount)

    /**
     * Estimates commission rate for a solver without mutating their free quota counters (Phase M).
     */
    suspend fun estimateCommissionRate(solverId: String): Double {
        val normalRate = platformSettingDao.getSetting("commission_percent")?.toDoubleOrNull() ?: 10.0
        val isFreeQuotaEnabled = platformSettingDao.getSetting("free_quota_enabled")?.let { it != "false" } ?: true
        if (!isFreeQuotaEnabled) return normalRate

        val threshold = platformSettingDao.getSetting("free_quota_reputation_threshold")?.toDoubleOrNull() ?: 80.0
        val quotaLimit = platformSettingDao.getSetting("free_quota_job_count")?.toIntOrNull() ?: 10

        val solver = userDao.getUserById(solverId) ?: return normalRate
        if (solver.reputationScore < threshold) return normalRate

        val currentMonthKey = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
            .format(java.util.Date())

        val storedUsed = if (solver.freeJobsMonthKey == currentMonthKey) solver.freeJobsUsedThisMonth else 0
        val actualMonthlyFreeTrx = transactionDao.getAllTransactionsList().count { trx ->
            trx.solverId == solverId &&
            (trx.wasFreeQuotaJob || (trx.baseCommissionAmount == 0.0 && trx.commissionPercent == 0.0 && trx.grossAmount > 0.0)) &&
            java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date(trx.timestamp)) == currentMonthKey
        }
        val actualActiveFreeProblems = problemDao.getAllProblemsList().count { prob ->
            prob.acceptedSolverId == solverId &&
            prob.status == "IN_PROGRESS" &&
            prob.appliedCommissionRate == 0.0 &&
            java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date(prob.lastActivityAt ?: prob.createdAt)) == currentMonthKey
        }
        val usedCount = maxOf(storedUsed, actualMonthlyFreeTrx + actualActiveFreeProblems)

        return if (usedCount < quotaLimit) 0.0 else normalRate
    }

    private suspend fun resolveCommissionRateForNewJob(solverId: String): Double {
        val normalRate = platformSettingDao.getSetting("commission_percent")?.toDoubleOrNull() ?: 10.0
        val isFreeQuotaEnabled = platformSettingDao.getSetting("free_quota_enabled")?.let { it != "false" } ?: true
        if (!isFreeQuotaEnabled) return normalRate

        val threshold = platformSettingDao.getSetting("free_quota_reputation_threshold")?.toDoubleOrNull() ?: 80.0
        val quotaLimit = platformSettingDao.getSetting("free_quota_job_count")?.toIntOrNull() ?: 10

        val solver = userDao.getUserById(solverId) ?: return normalRate
        if (solver.reputationScore < threshold) return normalRate

        val currentMonthKey = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US)
            .format(java.util.Date())

        val storedUsed = if (solver.freeJobsMonthKey == currentMonthKey) solver.freeJobsUsedThisMonth else 0
        val actualMonthlyFreeTrx = transactionDao.getAllTransactionsList().count { trx ->
            trx.solverId == solverId &&
            (trx.wasFreeQuotaJob || (trx.baseCommissionAmount == 0.0 && trx.commissionPercent == 0.0 && trx.grossAmount > 0.0)) &&
            java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date(trx.timestamp)) == currentMonthKey
        }
        val actualActiveFreeProblems = problemDao.getAllProblemsList().count { prob ->
            prob.acceptedSolverId == solverId &&
            prob.status == "IN_PROGRESS" &&
            prob.appliedCommissionRate == 0.0 &&
            java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date(prob.lastActivityAt ?: prob.createdAt)) == currentMonthKey
        }
        val usedCount = maxOf(storedUsed, actualMonthlyFreeTrx + actualActiveFreeProblems)

        return if (usedCount < quotaLimit) {
            // ফ্রি স্লট ব্যবহার হচ্ছে — কাউন্টার +১ করে সেভ করো
            val updatedUser = solver.copy(
                freeJobsUsedThisMonth = usedCount + 1,
                freeJobsMonthKey = currentMonthKey,
                updatedAt = System.currentTimeMillis()
            )
            userDao.updateUser(updatedUser)
            FirebaseSyncManager.syncUser(updatedUser)
            0.0 // কমিশন-ফ্রি
        } else {
            // কোটা শেষ — স্বাভাবিক কমিশন প্রযোজ্য
            if (solver.freeJobsMonthKey != currentMonthKey || solver.freeJobsUsedThisMonth != usedCount) {
                val updatedUser = solver.copy(
                    freeJobsUsedThisMonth = usedCount,
                    freeJobsMonthKey = currentMonthKey,
                    updatedAt = System.currentTimeMillis()
                )
                userDao.updateUser(updatedUser)
                FirebaseSyncManager.syncUser(updatedUser)
            }
            normalRate
        }
    }

    fun getRecentAuditLogs() = adminAuditLogDao.getRecentLogs()

    suspend fun adminLogChatView(
        problemId: String,
        problemTitle: String,
        details: String = ""
    ) {
        logAdminAction(
            actionType = "VIEW_CHAT",
            targetId = problemId,
            targetName = problemTitle,
            details = details
        )
    }

    suspend fun logAdminCustomAction(
        actionType: String,
        targetId: String,
        targetName: String,
        details: String = ""
    ) {
        logAdminAction(
            actionType = actionType,
            targetId = targetId,
            targetName = targetName,
            details = details
        )
    }

    private suspend fun logAdminAction(
        actionType: String,
        targetId: String,
        targetName: String,
        details: String = ""
    ) {
        try {
            val log = AdminAuditLogEntity(
                id = "LOG_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}",
                actionType = actionType,
                targetId = targetId,
                targetName = targetName,
                details = details,
                timestamp = System.currentTimeMillis()
            )
            adminAuditLogDao.insertLog(log)
        } catch (_: Exception) {
            // Fail-safe
        }
    }

    init {
        // Attach the Room database so all remote Firestore collections (users, posts, bids,
        // withdrawals, categories, ratings, messages) are automatically synced and cached into Room in real time.
        FirebaseSyncManager.attachDatabase(db)
    }

    // ---------------- AUTH & USERS ----------------

    suspend fun getUserByPhone(phone: String): UserEntity? = userDao.getUserByPhone(phone)

    suspend fun getUserByEmail(email: String): UserEntity? = userDao.getUserByEmail(email)

    suspend fun getUserByPhoneOrEmail(phone: String, email: String): UserEntity? = userDao.getUserByPhoneOrEmail(phone, email)

    suspend fun getUserById(id: String): UserEntity? = userDao.getUserById(id)

    fun getUserByIdFlow(id: String): Flow<UserEntity?> = userDao.getUserByIdFlow(id)

    // Caches a user profile fetched from Firestore into the local Room
    // database — used when logging in on a device that doesn't already
    // have this account locally (see cross-device login in the ViewModel).
    suspend fun cacheUserLocally(user: UserEntity) {
        val existing = userDao.getUserById(user.id)
        val finalUser = if (existing != null) user.copy(balance = existing.balance) else user
        userDao.insertUser(finalUser)
    }

    fun getAllUsers(): Flow<List<UserEntity>> = userDao.getAllUsers()
    suspend fun getAllUsersPage(limit: Int, offset: Int): List<UserEntity> =
        userDao.getAllUsersPage(limit, offset)
    suspend fun getUsersByRolePage(role: String, limit: Int, offset: Int): List<UserEntity> =
        userDao.getUsersByRolePage(role, limit, offset)

    suspend fun updateUser(user: UserEntity, syncLinkedProfiles: Boolean = true) {
        val updated = user.copy(updatedAt = System.currentTimeMillis())
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        // Keep linked account (User <-> Solver) basic profile info & photo synchronized
        if (syncLinkedProfiles) {
            val rootId = user.linkedAccountId?.takeIf { it.isNotBlank() } ?: user.id
            val linkedList = userDao.getLinkedAccounts(rootId).filter { it.id != user.id }
            val samePhoneEmailList = userDao.getAllUsersList().filter { 
                it.id != user.id && (it.phone == user.phone || (it.email.isNotBlank() && it.email == user.email)) 
            }
            val allLinkedToSync = (linkedList + samePhoneEmailList).distinctBy { it.id }

            for (linked in allLinkedToSync) {
                val syncedLinked = linked.copy(
                    name = user.name,
                    displayUid = if (user.displayUid.isNotBlank()) user.displayUid else linked.displayUid,
                    phone = user.phone,
                    email = user.email,
                    address = user.address,
                    latitude = user.latitude,
                    longitude = user.longitude,
                    profileImageUri = user.profileImageUri,
                    password = user.password,
                    isVerifiedBadge = user.isVerifiedBadge,
                    linkedAccountId = rootId,
                    updatedAt = System.currentTimeMillis()
                )
                userDao.updateUser(syncedLinked)
                FirebaseSyncManager.syncUser(syncedLinked)
            }
        }
    }

    suspend fun updateUserPassword(userId: String, newPass: String) {
        val user = userDao.getUserById(userId) ?: return
        updateUser(user.copy(password = PasswordHasher.hash(newPass)))
    }

    // One-time, transparent migration for accounts created before password
    // hashing was introduced. Called right after a successful legacy
    // (plaintext) login so the stored password becomes a bcrypt hash going
    // forward, locally and in Firestore. The user never notices this happen.
    suspend fun migrateLegacyPlaintextPassword(user: UserEntity, plainPassword: String) {
        updateUser(user.copy(password = PasswordHasher.hash(plainPassword)))
    }

    suspend fun hasExistingSolverProfile(user: UserEntity): Boolean {
        if (user.role == "SOLVER" && user.hasCompletedSolverSetup && user.solverCategories.isNotBlank()) {
            return true
        }
        val rootAccountId = user.linkedAccountId?.takeIf { it.isNotBlank() } ?: user.id
        val solverAcc = userDao.getLinkedUserByRole(rootAccountId, "SOLVER")
            ?: userDao.getUserByContactAndRole(user.phone, user.email, "SOLVER")
        return solverAcc != null && (solverAcc.hasCompletedSolverSetup || solverAcc.solverCategories.isNotBlank())
    }

    suspend fun registerUser(
        name: String,
        phone: String,
        email: String,
        password: String,
        role: String,
        latitude: Double,
        longitude: Double,
        address: String,
        solverCategories: List<String>
    ): Result<UserEntity> {
        val existing = userDao.getUserByPhoneOrEmail(phone.trim(), email.trim())
        if (existing != null) {
            return Result.failure(Exception("এই মোবাইল নম্বর বা ইমেইল দিয়ে ইতোমধ্যে অ্যাকাউন্ট রয়েছে। অনুগ্রহ করে লগইন করুন।"))
        }
        // Also check the cloud in case this phone/email was registered on a
        // different device — without this, a second device could create a
        // duplicate account with the same phone number.
        val existingInCloud = FirebaseSyncManager.fetchUserByCredentialFromCloud(phone.trim(), email.trim())
        if (existingInCloud != null) {
            cacheUserLocally(existingInCloud)
            return Result.failure(Exception("এই মোবাইল নম্বর বা ইমেইল দিয়ে ইতোমধ্যে অ্যাকাউন্ট রয়েছে। অনুগ্রহ করে লগইন করুন।"))
        }

        val newUser = UserEntity(
            id = "USER_${UUID.randomUUID().toString().take(8)}",
            displayUid = (100000000L + (Math.random() * 899999999L).toLong()).toString(),
            name = name.trim(),
            phone = phone.trim(),
            email = email.trim(),
            password = PasswordHasher.hash(password),
            role = role,
            latitude = latitude,
            longitude = longitude,
            address = address.trim(),
            isKycVerified = false,
            kycStatus = "none",
            hasCompletedSolverSetup = role == "SOLVER",
            solverCategories = solverCategories.joinToString(","),
            hasUserRole = true,
            hasSolverRole = role == "SOLVER",
            balance = 0.0,
            updatedAt = System.currentTimeMillis()
        )
        userDao.insertUser(newUser)
        FirebaseSyncManager.syncUser(newUser)

        // Add welcome notification
        val welcomeNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = newUser.id,
            title = "সমাধান প্ল্যাটফর্মে স্বাগতম!",
            message = if (role == "SOLVER") "আপনার অ্যাকাউন্ট তৈরি হয়েছে। কাজ শুরু করতে প্রোফাইল থেকে KYC সম্পন্ন করুন।"
                      else "আপনার অ্যাকাউন্ট সফলভাবে তৈরি হয়েছে। যেকোনো সমস্যা পোস্ট করুন মুহূর্তেই!",
            targetType = if (role == "SOLVER") "kyc" else "role",
            targetId = newUser.id
        )
        notificationDao.insertNotification(welcomeNotif)

        return Result.success(newUser)
    }

    suspend fun switchRole(user: UserEntity, newRole: String, newCategories: List<String> = emptyList()): UserEntity {
        val rootAccountId = user.linkedAccountId?.takeIf { it.isNotBlank() } ?: user.id

        // Ensure original record retains the common linkedAccountId and synced info
        val updatedOriginal = user.copy(
            linkedAccountId = rootAccountId,
            hasUserRole = true,
            hasSolverRole = if (newRole == "SOLVER" || user.role == "SOLVER") true else user.hasSolverRole,
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updatedOriginal)
        FirebaseSyncManager.syncUser(updatedOriginal)

        // Check if an existing linked account for this person already exists in the target role
        val existingLinked = userDao.getLinkedUserByRole(rootAccountId, newRole)
            ?: userDao.getUserByContactAndRole(user.phone, user.email, newRole)

        val resultUser: UserEntity = if (existingLinked != null) {
            val finalCategories = if (newRole == "SOLVER") {
                if (newCategories.isNotEmpty()) newCategories.joinToString(",")
                else if (existingLinked.solverCategories.isNotBlank()) existingLinked.solverCategories
                else user.solverCategories
            } else existingLinked.solverCategories

            val updatedLinked = existingLinked.copy(
                name = user.name,
                phone = user.phone,
                email = user.email,
                password = user.password,
                address = user.address,
                latitude = user.latitude,
                longitude = user.longitude,
                profileImageUri = user.profileImageUri,
                isVerifiedBadge = user.isVerifiedBadge,
                linkedAccountId = rootAccountId,
                hasUserRole = true,
                hasSolverRole = true,
                hasCompletedSolverSetup = if (newRole == "SOLVER") true else existingLinked.hasCompletedSolverSetup,
                solverCategories = finalCategories,
                updatedAt = System.currentTimeMillis()
            )
            userDao.updateUser(updatedLinked)
            FirebaseSyncManager.syncUser(updatedLinked)
            updatedLinked
        } else {
            // Create a brand new distinct UserEntity record linked via linkedAccountId
            val newId = if (newRole == "SOLVER") "SOLVER_${UUID.randomUUID().toString().take(8)}" else "USER_${UUID.randomUUID().toString().take(8)}"
            val categoriesToUse = if (newRole == "SOLVER") {
                if (newCategories.isNotEmpty()) newCategories.joinToString(",") else user.solverCategories
            } else ""

            val newEntry = UserEntity(
                id = newId,
                displayUid = if (user.displayUid.isNotBlank()) user.displayUid else (100000000L + (Math.random() * 899999999L).toLong()).toString(),
                name = user.name,
                phone = user.phone,
                email = user.email,
                password = user.password,
                role = newRole,
                latitude = user.latitude,
                longitude = user.longitude,
                address = user.address,
                profileImageUri = user.profileImageUri,
                isKycVerified = if (newRole == "SOLVER") user.isKycVerified else false,
                kycStatus = if (newRole == "SOLVER") user.kycStatus else "none",
                kycDocumentType = user.kycDocumentType,
                kycDocumentNumber = user.kycDocumentNumber,
                kycDocumentImage = user.kycDocumentImage,
                kycDocumentFrontImage = user.kycDocumentFrontImage,
                kycDocumentBackImage = user.kycDocumentBackImage,
                kycSelfieImage = user.kycSelfieImage,
                kycFirstName = user.kycFirstName,
                kycLastName = user.kycLastName,
                kycAddress = user.kycAddress,
                kycSubmissionDate = user.kycSubmissionDate,
                kycRejectReason = user.kycRejectReason,
                hasCompletedSolverSetup = if (newRole == "SOLVER") (categoriesToUse.isNotBlank()) else true,
                solverCategories = categoriesToUse,
                balance = 0.0,
                isVerifiedBadge = user.isVerifiedBadge,
                isBanned = false,
                isRestricted = false,
                hasUserRole = true,
                hasSolverRole = true,
                linkedAccountId = rootAccountId,
                createdAt = System.currentTimeMillis(),
                updatedAt = System.currentTimeMillis()
            )
            userDao.insertUser(newEntry)
            FirebaseSyncManager.syncUser(newEntry)
            newEntry
        }

        // Send role change notification to the switched profile
        val roleNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = resultUser.id,
            title = "অ্যাকাউন্ট রোল পরিবর্তন",
            message = "আপনার অ্যাকাউন্ট সফলভাবে ${if (newRole == "SOLVER") "সমাধানকারী (Solver)" else "ইউজার (User)"} মোডে পরিবর্তিত হয়েছে।",
            targetType = "profile",
            targetId = resultUser.id
        )
        notificationDao.insertNotification(roleNotif)

        return resultUser
    }

    // ---------------- CATEGORIES ----------------

    fun getAllCategories(): Flow<List<CategoryEntity>> = categoryDao.getAllCategories()

    suspend fun getCategoryById(id: String): CategoryEntity? = categoryDao.getCategoryById(id)

    suspend fun updateCategory(category: CategoryEntity) = adminUpdateCategory(category)

    suspend fun insertCategory(category: CategoryEntity) {
        categoryDao.insertCategory(category)
        FirebaseSyncManager.syncCategory(category)
        logAdminAction(
            actionType = "ADD_CATEGORY",
            targetId = category.id,
            targetName = category.nameBangla,
            details = "নতুন ক্যাটাগরি যুক্ত করা হয়েছে (${category.nameEnglish})"
        )
    }

    suspend fun adminUpdateCategory(category: CategoryEntity) {
        categoryDao.updateCategory(category)
        FirebaseSyncManager.syncCategory(category)
        logAdminAction(
            actionType = "UPDATE_CATEGORY",
            targetId = category.id,
            targetName = category.nameBangla,
            details = "বাজেট: ৳${category.minBudget.toInt()} - ৳${category.maxBudget.toInt()}"
        )
    }

    suspend fun adminToggleCategoryActive(categoryId: String, isActive: Boolean) {
        categoryDao.setCategoryActive(categoryId, isActive)
        val updatedCategory = categoryDao.getAllCategories().firstOrNull()?.find { it.id == categoryId }
        if (updatedCategory != null) {
            FirebaseSyncManager.syncCategory(updatedCategory)
        }
        logAdminAction(
            actionType = if (isActive) "ENABLE_CATEGORY" else "DISABLE_CATEGORY",
            targetId = categoryId,
            targetName = categoryId,
            details = if (isActive) "ক্যাটাগরি সক্রিয় করা হয়েছে" else "ক্যাটাগরি নিষ্ক্রিয় করা হয়েছে"
        )
    }

    suspend fun deleteCategory(categoryId: String) {
        categoryDao.deleteCategory(categoryId)
        FirebaseSyncManager.deleteFromCloud("categories", categoryId)
        logAdminAction(
            actionType = "DELETE_CATEGORY",
            targetId = categoryId,
            targetName = categoryId,
            details = "ক্যাটাগরি এবং সলভারের সংশ্লিষ্ট স্কিল মুছে ফেলা হয়েছে"
        )

        // Cascade removal from Solvers' selected categories and send notification
        val users = userDao.getAllUsers().firstOrNull() ?: emptyList()
        users.forEach { user ->
            if (user.solverCategories.isNotBlank()) {
                val catList = user.solverCategories.split(",").map { it.trim() }.filter { it.isNotBlank() }
                if (catList.contains(categoryId)) {
                    val updatedCats = catList.filter { it != categoryId }.joinToString(",")
                    userDao.updateUser(user.copy(solverCategories = updatedCats, updatedAt = System.currentTimeMillis()))

                    val notif = NotificationEntity(
                        id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                        userId = user.id,
                        title = "স্কিল ক্যাটাগরি আপডেট",
                        message = "আপনার নির্বাচিত একটি স্কিল ক্যাটাগরি প্ল্যাটফর্ম অ্যাডমিন কর্তৃক অপসারিত হয়েছে।",
                        targetType = "solver_skills",
                        targetId = user.id
                    )
                    notificationDao.insertNotification(notif)
                }
            }
        }
    }

    suspend fun canFavoriteSolver(userId: String, solverId: String): Boolean {
        if (userId.isBlank() || solverId.isBlank() || userId == solverId) return false
        val completedVirtualJobs = problemDao.getCompletedProblemsBetween(userId, solverId)
        return completedVirtualJobs.any { !it.isPhysical }
    }

    suspend fun getCompletedProblemsBetween(userId: String, solverId: String): List<ProblemEntity> {
        return problemDao.getCompletedProblemsBetween(userId, solverId)
    }

    suspend fun toggleFavoriteSolver(userId: String, solverId: String): Boolean {
        val user = userDao.getUserById(userId) ?: return false
        val currentList = user.favoriteSolverIds.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        val isNowFavorite: Boolean
        if (currentList.contains(solverId)) {
            currentList.remove(solverId)
            isNowFavorite = false
        } else {
            currentList.add(solverId)
            isNowFavorite = true
        }
        val updatedString = currentList.joinToString(",")
        val updatedUser = user.copy(favoriteSolverIds = updatedString, updatedAt = System.currentTimeMillis())
        userDao.updateFavoriteSolverIds(userId, updatedString, updatedUser.updatedAt)
        FirebaseSyncManager.syncUser(updatedUser)
        return isNowFavorite
    }

    suspend fun addFavoriteSolver(userId: String, solverId: String): Boolean {
        val user = userDao.getUserById(userId) ?: return false
        val currentList = user.favoriteSolverIds.split(",").map { it.trim() }.filter { it.isNotBlank() }.toMutableList()
        if (currentList.contains(solverId)) {
            return false // Already added
        }
        currentList.add(solverId)
        val updatedString = currentList.joinToString(",")
        val updatedUser = user.copy(favoriteSolverIds = updatedString, updatedAt = System.currentTimeMillis())
        userDao.updateFavoriteSolverIds(userId, updatedString, updatedUser.updatedAt)
        FirebaseSyncManager.syncUser(updatedUser)
        return true
    }

    suspend fun getFavoriteSolvers(userId: String): List<UserEntity> {
        val user = userDao.getUserById(userId) ?: return emptyList()
        val ids = user.favoriteSolverIds.split(",").map { it.trim() }.filter { it.isNotBlank() }
        return ids.mapNotNull { userDao.getUserById(it) }
    }

    suspend fun ensureCategoriesSeeded() {
        val existing = categoryDao.getAllCategories().firstOrNull() ?: emptyList()
        if (existing.isEmpty()) {
            val defaultCategories = listOf(
                CategoryEntity(
                    id = "CAT_ELEC",
                    nameBangla = "ইলেকট্রিশিয়ান ও ওয়্যারিং",
                    nameEnglish = "Electrician & Wiring",
                    isPhysical = true,
                    iconName = "Bolt",
                    keywords = "কারেন্ট,ফ্যান,সুইচ,ওয়্যারিং,শর্ট সার্কিট,বাল্ব,বিদ্যুৎ,wiring,switch,fan,circuit,ac,light,fuse,meter,voltage",
                    minBudget = 200.0,
                    maxBudget = 2000.0,
                    instantJobEnabled = true,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_PLUMB",
                    nameBangla = "প্লাম্বিং ও পাইপফিটিং",
                    nameEnglish = "Plumbing & Pipefitting",
                    isPhysical = true,
                    iconName = "Plumbing",
                    keywords = "পানি,ট্যাপ,পাইপ,বেসিন,প্লাম্বার,লিক,লাইল,pipe,leak,tap,basin,commode,faucet,drainage,water",
                    minBudget = 250.0,
                    maxBudget = 2500.0,
                    instantJobEnabled = true,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_TECH",
                    nameBangla = "কম্পিউটার ও আইটি সাপোর্ট",
                    nameEnglish = "Computer & IT Support",
                    isPhysical = false,
                    iconName = "Computer",
                    keywords = "উইন্ডোজ,ল্যাপটপ,কম্পিউটার,পিসি,সফটওয়্যার,ইন্সটল,প্রিন্টার,windows,laptop,computer,pc,software,install,slow,ram,ssd,display,printer",
                    minBudget = 300.0,
                    maxBudget = 3000.0,
                    instantJobEnabled = false,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_AC",
                    nameBangla = "এসি ও রেফ্রিজারেটর সার্ভিসিং",
                    nameEnglish = "AC & Refrigerator Servicing",
                    isPhysical = true,
                    iconName = "AcUnit",
                    keywords = "এসি,ফ্রিজ,গ্যাস,ঠান্ডা,কুলিং,সার্ভিসিং,ac,fridge,cooling,gas,repair,inverter",
                    minBudget = 500.0,
                    maxBudget = 5000.0,
                    instantJobEnabled = true,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_HOME",
                    nameBangla = "গৃহস্থালি মেরামত ও শিফটিং",
                    nameEnglish = "Home Repair & Shifting",
                    isPhysical = true,
                    iconName = "HomeRepairService",
                    keywords = "শিফটিং,রং,ফার্নিচার,কাঠমিস্ত্রি,মেরামত,carpenter,paint,furniture,drill,shifting,door,lock",
                    minBudget = 400.0,
                    maxBudget = 4000.0,
                    instantJobEnabled = true,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_GRAPHIC",
                    nameBangla = "গ্রাফিক ডিজাইন ও ফটো এডিট",
                    nameEnglish = "Graphic Design & Photo Edit",
                    isPhysical = false,
                    iconName = "DesignServices",
                    keywords = "লোগো,ব্যানার,পোস্টার,ছবি,এডিটিং,ডিজাইন,logo,banner,poster,photo,photoshop,illustrator,canva,thumbnail",
                    minBudget = 200.0,
                    maxBudget = 2500.0,
                    instantJobEnabled = false,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_WEB",
                    nameBangla = "ওয়েব ডেভেলপমেন্ট ও কোডিং",
                    nameEnglish = "Web Development & Coding",
                    isPhysical = false,
                    iconName = "Code",
                    keywords = "ওয়েবসাইট,কোডিং,প্রোগ্রামিং,ওয়েব,এইচটিএমএল,website,web,html,css,javascript,react,wordpress,backend,database,app",
                    minBudget = 500.0,
                    maxBudget = 10000.0,
                    instantJobEnabled = false,
                    instantJobRadiusKm = 5.0
                ),
                CategoryEntity(
                    id = "CAT_TUTOR",
                    nameBangla = "হোম ও অনলাইন টিউশন",
                    nameEnglish = "Home & Online Tuition",
                    isPhysical = true,
                    iconName = "School",
                    keywords = "টিউশন,পড়ানো,টিচার,ইংরেজি,গণিত,টিউটর,tuition,teacher,math,english,science,physics,study",
                    minBudget = 500.0,
                    maxBudget = 6000.0,
                    instantJobEnabled = true,
                    instantJobRadiusKm = 5.0
                )
            )
            categoryDao.insertCategories(defaultCategories)
        } else {
            // Auto-heal existing categories if none are flagged for instant jobs
            if (existing.none { it.instantJobEnabled }) {
                existing.forEach { cat ->
                    if (cat.isPhysical) {
                        categoryDao.updateCategory(cat.copy(instantJobEnabled = true))
                    }
                }
            }
        }
    }

    // ---------------- FAQ (Frequently Asked Questions) ----------------

    fun getActiveFaqs(): Flow<List<FaqEntity>> = faqDao.getActiveFaqs()

    fun getActiveFaqsForAudience(audience: String): Flow<List<FaqEntity>> = faqDao.getActiveFaqsForAudience(audience)

    fun getAllFaqsForAdmin(): Flow<List<FaqEntity>> = faqDao.getAllFaqs()

    fun getAllFaqsForAudience(audience: String): Flow<List<FaqEntity>> = faqDao.getAllFaqsForAudience(audience)

    suspend fun getFaqById(id: String): FaqEntity? = faqDao.getFaqById(id)

    suspend fun addFaq(
        question: String,
        answer: String,
        targetAudience: String = "USER",
        displayOrder: Int = 0,
        isActive: Boolean = true
    ): FaqEntity {
        val faq = FaqEntity(
            id = "FAQ_${UUID.randomUUID().toString().take(8)}",
            question = question.trim(),
            answer = answer.trim(),
            targetAudience = targetAudience,
            displayOrder = displayOrder,
            isActive = isActive,
            createdAt = System.currentTimeMillis()
        )
        faqDao.insertFaq(faq)
        FirebaseSyncManager.syncFaq(faq)
        logAdminAction("ADD_FAQ", faq.id, faq.question, "FAQ ($targetAudience) তৈরি করা হয়েছে")
        return faq
    }

    suspend fun updateFaq(faq: FaqEntity) {
        faqDao.updateFaq(faq)
        FirebaseSyncManager.syncFaq(faq)
        logAdminAction("UPDATE_FAQ", faq.id, faq.question, "FAQ আপডেট করা হয়েছে")
    }

    suspend fun deleteFaq(faq: FaqEntity) {
        faqDao.deleteFaq(faq)
        FirebaseSyncManager.deleteFromCloud("faqs", faq.id)
        logAdminAction("DELETE_FAQ", faq.id, faq.question, "FAQ মুছে ফেলা হয়েছে")
    }

    suspend fun deleteFaqById(id: String) {
        faqDao.deleteFaqById(id)
        FirebaseSyncManager.deleteFromCloud("faqs", id)
        logAdminAction("DELETE_FAQ", id, id, "FAQ আইডি দিয়ে মুছে ফেলা হয়েছে")
    }

    suspend fun ensureFaqsSeeded() {
        val existing = faqDao.getAllFaqs().firstOrNull() ?: emptyList()
        if (existing.isEmpty()) {
            val defaultFaqs = listOf(
                // User FAQs
                FaqEntity(
                    id = "FAQ_USER_01",
                    question = "কীভাবে সমস্যা পোস্ট করব?",
                    answer = "হোম স্ক্রিনের নিচে 'সমস্যা পোস্ট' বাটনে চাপ দিন। আপনার সমস্যার ক্যাটাগরি, বিস্তারিত বিবরণ, এলাকা/লোকেশন ও আনুমানিক বাজেট দিয়ে পোস্ট নিশ্চিত করুন।",
                    targetAudience = "USER",
                    displayOrder = 1,
                    isActive = true
                ),
                FaqEntity(
                    id = "FAQ_USER_02",
                    question = "টাকা কখন সলভারকে দেওয়া হয়?",
                    answer = "বিড গ্রহণের পর পেমেন্ট এসক্রোতে নিরাপদে জমা থাকে। কাজ সম্পূর্ণ সন্তোষজনকভাবে শেষ হওয়ার পর আপনার নিশ্চিতকরণ সাপেক্ষে সলভারের একাউন্টে টাকা পৌঁছায়।",
                    targetAudience = "USER",
                    displayOrder = 2,
                    isActive = true
                ),
                FaqEntity(
                    id = "FAQ_USER_03",
                    question = "বিড কীভাবে অ্যাকসেপ্ট করব?",
                    answer = "আপনার পোস্টের বিস্তারিত স্ক্রিনে গিয়ে সলভারদের দেওয়া অফার ও রেটিং দেখুন। পছন্দের বিডের পাশে 'অ্যাকসেপ্ট করুন' বোতামে চাপুন।",
                    targetAudience = "USER",
                    displayOrder = 3,
                    isActive = true
                ),
                FaqEntity(
                    id = "FAQ_USER_04",
                    question = "রিফান্ড কীভাবে পাব?",
                    answer = "সলভার কাজ না করলে বা কোনো অনাকাঙ্ক্ষিত জটিলতা তৈরি হলে সাপোর্ট সেন্টারে যোগাযোগ করে অথবা বিরোধ (Dispute) নিষ্পত্তির মাধ্যমে সরাসরি ওয়ালেটে রিফান্ড পেতে পারেন।",
                    targetAudience = "USER",
                    displayOrder = 4,
                    isActive = true
                ),
                // Solver FAQs
                FaqEntity(
                    id = "FAQ_SOLVER_01",
                    question = "সলভার হিসেবে কীভাবে কাজে বিড করব?",
                    answer = "হোম ফিডে উন্মুক্ত সমস্যাগুলো দেখুন। আপনার দক্ষতা অনুযায়ী কাজের বিস্তারিত পেজে গিয়ে প্রস্তাবিত মূল্য ও আনুমানিক সময় দিয়ে বিড সাবমিট করুন।",
                    targetAudience = "SOLVER",
                    displayOrder = 1,
                    isActive = true
                ),
                FaqEntity(
                    id = "FAQ_SOLVER_02",
                    question = "কাজের পেমেন্ট কীভাবে উইথড্র করব?",
                    answer = "কাজ সম্পন্ন হলে এবং গ্রাহক অনুমোদন দিলে কমিশন বাদে নিট অর্থ আপনার ওয়ালেটে জমা হবে। ওয়ালেট পেজ থেকে বিকাশ, নগদ বা রকেটের মাধ্যমে টাকা তোলার রিকোয়েস্ট পাঠাতে পারবেন।",
                    targetAudience = "SOLVER",
                    displayOrder = 2,
                    isActive = true
                ),
                FaqEntity(
                    id = "FAQ_SOLVER_03",
                    question = "বিড করার পর কি বাতিল করা যায়?",
                    answer = "গ্রাহক বিড গ্রহণ করার পূর্ব পর্যন্ত বিড প্রত্যাহার করা যাবে না। তবে গ্রাহক বিড গ্রহণ করে কাজ শুরু করার পর কোনো অনিবার্য কারণে সমস্যা হলে শর্তসাপেক্ষে কাজ বাতিলের ব্যবস্থা রয়েছে।",
                    targetAudience = "SOLVER",
                    displayOrder = 3,
                    isActive = true
                ),
                FaqEntity(
                    id = "FAQ_SOLVER_04",
                    question = "কমিশন কীভাবে কাটা হয়?",
                    answer = "প্ল্যাটফর্মের নির্ধারিত ফি কাজের মোট বাজেট থেকে স্বয়ংক্রিয়ভাবে কর্তন করে অবশিষ্ট সম্পূর্ণ টাকা সলভারের ওয়ালেটে জমা হয়।",
                    targetAudience = "SOLVER",
                    displayOrder = 4,
                    isActive = true
                )
            )
            faqDao.insertFaqs(defaultFaqs)
        }
    }

    // ---------------- PROBLEMS ----------------

    fun getAllProblems(): Flow<List<ProblemEntity>> = problemDao.getAllProblems()
    suspend fun getAllProblemsPage(limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getAllProblemsPage(limit, offset)

    fun getOpenProblems(): Flow<List<ProblemEntity>> = problemDao.getOpenProblems()
    suspend fun getOpenProblemsPage(limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getOpenProblemsPage(limit, offset)

    fun getCompletedProblems(): Flow<List<ProblemEntity>> = problemDao.getCompletedProblems()
    suspend fun getCompletedProblemsPage(limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getCompletedProblemsPage(limit, offset)

    suspend fun getAllDirectContractsPage(limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getAllDirectContractsPage(limit, offset)

    fun getActiveProblemsByUserId(userId: String): Flow<List<ProblemEntity>> = problemDao.getActiveProblemsByUserId(userId)
    suspend fun getActiveProblemsByUserIdPage(userId: String, limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getActiveProblemsByUserIdPage(userId, limit, offset)

    fun getCompletedProblemsByUserId(userId: String): Flow<List<ProblemEntity>> = problemDao.getCompletedProblemsByUserId(userId)
    suspend fun getCompletedProblemsByUserIdPage(userId: String, limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getCompletedProblemsByUserIdPage(userId, limit, offset)

    fun getProblemsByUserId(userId: String): Flow<List<ProblemEntity>> = problemDao.getProblemsByUserId(userId)
    suspend fun getProblemsByUserIdPage(userId: String, limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getProblemsByUserIdPage(userId, limit, offset)

    fun getCompletedProblemsBySolver(solverId: String): Flow<List<ProblemEntity>> = problemDao.getCompletedProblemsBySolver(solverId)
    suspend fun getCompletedProblemsBySolverPage(solverId: String, limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getCompletedProblemsBySolverPage(solverId, limit, offset)

    suspend fun getProblemsBySolverPage(solverId: String, limit: Int, offset: Int): List<ProblemEntity> =
        problemDao.getProblemsBySolverPage(solverId, limit, offset)

    suspend fun getProblemById(id: String): ProblemEntity? = problemDao.getProblemById(id)

    fun getProblemByIdFlow(id: String): Flow<ProblemEntity?> = problemDao.getProblemByIdFlow(id)

    suspend fun createProblem(
        user: UserEntity,
        title: String,
        description: String,
        category: CategoryEntity,
        latitude: Double,
        longitude: Double,
        address: String,
        minBudget: Double,
        maxBudget: Double,
        urgency: String
    ): ProblemEntity {
        val currentCommRate = platformSettingDao.getSetting("commission_percent")?.toDoubleOrNull() ?: 10.0
        val problem = ProblemEntity(
            id = "PROB_${UUID.randomUUID().toString().take(8)}",
            userId = user.id,
            userName = user.name,
            userPhone = user.phone,
            categoryId = category.id,
            categoryName = category.nameBangla,
            isPhysical = category.isPhysical,
            title = title.trim(),
            description = description.trim(),
            latitude = latitude,
            longitude = longitude,
            userAddress = address.trim(),
            minBudget = minBudget,
            maxBudget = maxBudget,
            urgency = urgency,
            status = "OPEN",
            appliedCommissionRate = null,
            createdAt = System.currentTimeMillis(),
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.insertProblem(problem)
        FirebaseSyncManager.syncProblem(problem)

        // Notification to user
        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = user.id,
                title = "সমস্যা পোস্ট নিশ্চিত হয়েছে",
                message = "\"$title\" সমস্যাটি সফলভাবে পোস্ট হয়েছে। শীঘ্রই সমাধানকারীরা বিড করবেন।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
        )

        val problemPostScore = platformSettingDao.getSetting("rep_score_problem_posted")?.toDoubleOrNull() ?: 0.2
        val problemPostCap = platformSettingDao.getSetting("rep_cap_daily_problem_posted")?.toDoubleOrNull() ?: 2.0
        applyCappedPerEventReputation(user.id, "PROBLEM_POSTED", problemPostScore, defaultDailyCap = problemPostCap, problemId = problem.id, note = "নতুন সমস্যা পোস্ট করেছেন")

        return problem
    }

    suspend fun createDirectContract(
        user: UserEntity,
        solver: UserEntity,
        title: String,
        description: String,
        category: CategoryEntity,
        budget: Double,
        durationDays: Int,
        address: String,
        latitude: Double,
        longitude: Double
    ): ProblemEntity {
        val problemId = "PROB_DIR_${UUID.randomUUID().toString().take(8)}"
        val problem = ProblemEntity(
            id = problemId,
            userId = user.id,
            userName = user.name,
            userPhone = user.phone,
            categoryId = category.id,
            categoryName = category.nameBangla,
            isPhysical = category.isPhysical,
            title = title.trim(),
            description = description.trim(),
            latitude = latitude,
            longitude = longitude,
            userAddress = address.trim(),
            minBudget = budget,
            maxBudget = budget,
            urgency = "সাধারণ",
            status = "OPEN",
            bidsCount = 1,
            acceptedSolverId = solver.id,
            acceptedSolverName = solver.name,
            acceptedAmount = budget,
            createdAt = System.currentTimeMillis(),
            lastActivityAt = System.currentTimeMillis(),
            isDirectContract = true,
            isPublic = false,
            directContractStatus = "PENDING_ACCEPTANCE",
            deadline = "$durationDays দিন"
        )
        problemDao.insertProblem(problem)
        FirebaseSyncManager.syncProblem(problem)

        sendMessage(
            problemId = problemId,
            senderId = user.id,
            receiverId = solver.id,
            senderName = user.name,
            content = "সরাসরি প্রজেক্ট প্রস্তাব: $title (বাজেট: ৳${DistanceUtil.toBengaliDigits(budget.toInt().toString())}, মেয়াদ: $durationDays দিন)",
            isDirectContractProposal = true,
            directContractBudget = budget,
            directContractDuration = "$durationDays দিন"
        )

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = solver.id,
            title = "নতুন সরাসরি কাজের প্রস্তাব! 🎯",
            message = "${user.name} আপনাকে সরাসরি \"$title\" কাজটি অফার করেছেন (বাজেট: ৳${DistanceUtil.toBengaliDigits(budget.toInt().toString())})। চ্যাটে বিস্তারিত দেখুন।",
            targetType = "problem",
            targetId = problemId,
            relatedProblemId = problemId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        return problem
    }

    suspend fun acceptDirectContractProposal(problemId: String, solverId: String): ProblemEntity? {
        val problem = problemDao.getProblemById(problemId) ?: return null
        if (!problem.isDirectContract || problem.acceptedSolverId != solverId) return null
        if (problem.directContractStatus != "PENDING_ACCEPTANCE") return problem

        val solverBeforeResolve = userDao.getUserById(solverId)
        val threshold = platformSettingDao.getSetting("free_quota_reputation_threshold")?.toDoubleOrNull() ?: 80.0
        val currentRate = resolveCommissionRateForNewJob(solverId)
        val solverAfterResolve = userDao.getUserById(solverId)

        val debugInfo = "🔍 DEBUG (Direct Contract):\n" +
            "reputationScore=${solverBeforeResolve?.reputationScore}\n" +
            "threshold=${threshold}\n" +
            "appliedCommissionRate(problem আগে)=${problem.appliedCommissionRate}\n" +
            "resolvedRate=${currentRate}\n" +
            "freeJobsUsedThisMonth(পরে)=${solverAfterResolve?.freeJobsUsedThisMonth}\n" +
            "freeJobsMonthKey(পরে)=${solverAfterResolve?.freeJobsMonthKey}"
        lastDebugInfo.value = debugInfo

        val updatedProblem = problem.copy(
            directContractStatus = "ACCEPTED",
            status = "IN_PROGRESS",
            appliedCommissionRate = currentRate,
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Open Escrow
        val contractBudget = problem.acceptedAmount ?: problem.minBudget
        val escrow = EscrowEntity(
            id = "ESCROW_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            solverId = solverId,
            baseAmount = contractBudget
        )
        escrowDao.insert(escrow)
        FirebaseSyncManager.syncEscrow(escrow)

        // Notification to User
        val userNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "সরাসরি কাজের প্রস্তাব গৃহীত হয়েছে! 🎉",
            message = "${problem.acceptedSolverName ?: "সমাধানকারী"} আপনার সরাসরি কাজের প্রস্তাব (\"${problem.title}\") গ্রহণ করেছেন। Escrow-তে বাজেট ৳${DistanceUtil.toBengaliDigits(contractBudget.toInt().toString())} সুরক্ষিত আছে এবং কাজ শুরু হয়েছে।",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(userNotif)
        FirebaseSyncManager.syncNotification(userNotif)

        // Send status confirmation in chat
        sendMessage(
            problemId = problemId,
            senderId = solverId,
            receiverId = problem.userId,
            senderName = problem.acceptedSolverName ?: "সমাধানকারী",
            content = "✅ আমি সরাসরি কাজের চুক্তি গ্রহণ করেছি। কাজ শুরু করা হলো।"
        )

        val bidScore = platformSettingDao.getSetting("rep_score_bid_won")?.toDoubleOrNull() ?: 0.5
        val bidCap = platformSettingDao.getSetting("rep_cap_daily_bid_won")?.toDoubleOrNull() ?: 2.0
        applyCappedPerEventReputation(solverId, "BID_WON", bidScore, defaultDailyCap = bidCap, problemId = problem.id, note = "সরাসরি প্রজেক্ট চুক্তি গ্রহণ করেছেন")
        return updatedProblem
    }

    suspend fun declineDirectContractProposal(problemId: String, solverId: String, reason: String = ""): ProblemEntity? {
        val problem = problemDao.getProblemById(problemId) ?: return null
        if (!problem.isDirectContract || problem.acceptedSolverId != solverId) return null
        if (problem.directContractStatus != "PENDING_ACCEPTANCE") return problem

        val updatedProblem = problem.copy(
            directContractStatus = "DECLINED",
            status = "CANCELLED",
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val reasonText = if (reason.isNotBlank()) " (কারণ: $reason)" else ""

        // Notification to User
        val userNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "সরাসরি কাজের প্রস্তাব প্রত্যাখ্যাত ❌",
            message = "${problem.acceptedSolverName ?: "সমাধানকারী"} আপনার সরাসরি কাজের প্রস্তাব (\"${problem.title}\") প্রত্যাখ্যান করেছেন$reasonText।",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(userNotif)
        FirebaseSyncManager.syncNotification(userNotif)

        // Send decline notice in chat
        sendMessage(
            problemId = problemId,
            senderId = solverId,
            receiverId = problem.userId,
            senderName = problem.acceptedSolverName ?: "সমাধানকারী",
            content = "❌ আমি আন্তরিকভাবে দুঃখিত, এই সরাসরি কাজের প্রস্তাবটি গ্রহণ করা সম্ভব হচ্ছে না$reasonText।"
        )

        return updatedProblem
    }

    suspend fun reportUser(reporterId: String, reportedUserId: String, reason: String, problemId: String? = null) {
        val reporter = userDao.getUserById(reporterId)
        val reported = userDao.getUserById(reportedUserId)
        logAdminAction(
            actionType = "REPORT_USER",
            targetId = reportedUserId,
            targetName = reported?.name ?: reportedUserId,
            details = "রিপোর্টকারী: ${reporter?.name ?: reporterId}, কারণ: $reason${if (problemId != null) ", রেফারেন্স: $problemId" else ""}"
        )
    }

    suspend fun deleteProblem(problemId: String) {
        val problem = problemDao.getProblemById(problemId)
        problemDao.deleteProblem(problemId)
        FirebaseSyncManager.deleteFromCloud("problems", problemId)
        logAdminAction(
            actionType = "DELETE_PROBLEM",
            targetId = problemId,
            targetName = problem?.title ?: problemId,
            details = "সমস্যাটি পার্মানেন্টলি ডিলিট করা হয়েছে"
        )
    }

    // ---------------- BIDS ----------------

    fun getBidsForProblem(problemId: String): Flow<List<BidEntity>> = bidDao.getBidsForProblem(problemId)
    suspend fun getBidsForProblemPage(problemId: String, limit: Int, offset: Int): List<BidEntity> =
        bidDao.getBidsForProblemPage(problemId, limit, offset)

    fun getActiveBidsForProblem(problemId: String): Flow<List<BidEntity>> = bidDao.getActiveBidsForProblem(problemId)
    suspend fun getActiveBidsForProblemPage(problemId: String, limit: Int, offset: Int): List<BidEntity> =
        bidDao.getActiveBidsForProblemPage(problemId, limit, offset)

    suspend fun countSolverBidsForProblem(problemId: String, solverId: String): Int = bidDao.countSolverBidsForProblem(problemId, solverId)

    fun getBidsBySolver(solverId: String): Flow<List<BidEntity>> = bidDao.getBidsBySolver(solverId)
    suspend fun getBidsBySolverPage(solverId: String, limit: Int, offset: Int): List<BidEntity> =
        bidDao.getBidsBySolverPage(solverId, limit, offset)

    fun getBidsForSolver(solverId: String): Flow<List<BidEntity>> = bidDao.getBidsForSolver(solverId)
    suspend fun getBidsForSolverPage(solverId: String, limit: Int, offset: Int): List<BidEntity> =
        bidDao.getBidsForSolverPage(solverId, limit, offset)

    fun getAllBids(): Flow<List<BidEntity>> = bidDao.getAllBids()
    suspend fun getAllBidsPage(limit: Int, offset: Int): List<BidEntity> =
        bidDao.getAllBidsPage(limit, offset)

    fun getAllCancelledBids(): Flow<List<BidEntity>> = bidDao.getAllCancelledBids()
    suspend fun getAllCancelledBidsPage(limit: Int, offset: Int): List<BidEntity> =
        bidDao.getAllCancelledBidsPage(limit, offset)

    suspend fun placeBid(
        problem: ProblemEntity,
        solver: UserEntity,
        amount: Double,
        message: String,
        estimatedTime: String
    ): Result<BidEntity> {
        if (problem.isDirectContract) {
            return Result.failure(Exception("সরাসরি চুক্তির কাজে সাধারণ বিড করা যায় না।"))
        }
        val existingBids = bidDao.getBidsForProblemSync(problem.id).filter { it.solverId == solver.id }
        if (existingBids.any { it.status == "CANCELLED" }) {
            return Result.failure(Exception("আপনি পূর্বে এই কাজ বাতিল করেছেন, তাই পুনরায় বিড করা সম্ভব নয়।"))
        }
        if (existingBids.any { it.status != "CANCELLED" }) {
            return Result.failure(Exception("আপনি ইতোমধ্যে এই কাজে বিড জমা দিয়েছেন।"))
        }
        val bid = BidEntity(
            id = "BID_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            solverId = solver.id,
            solverName = solver.name,
            solverPhone = solver.phone,
            solverRating = 5.0,
            amount = amount,
            message = message.trim(),
            estimatedTime = estimatedTime.trim(),
            status = "PENDING",
            createdAt = System.currentTimeMillis()
        )
        bidDao.insertBid(bid)
        FirebaseSyncManager.syncBid(bid)

        // Increment problem bids count
        val updatedProblem = problem.copy(
            bidsCount = problem.bidsCount + 1,
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Notify problem owner (User)
        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "নতুন বিড প্রস্তাব এসেছে!",
                message = "${solver.name} আপনার সমস্যা \"${problem.title}\"-এ ৳${amount.toInt()} প্রস্তাব করেছেন।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
        )

        return Result.success(bid)
    }

    suspend fun acceptBid(problem: ProblemEntity, bid: BidEntity): String {
        val now = System.currentTimeMillis()

        val solverBeforeResolve = userDao.getUserById(bid.solverId)
        val threshold = platformSettingDao.getSetting("free_quota_reputation_threshold")?.toDoubleOrNull() ?: 80.0
        val currentRate = resolveCommissionRateForNewJob(bid.solverId)
        val solverAfterResolve = userDao.getUserById(bid.solverId)

        val debugInfo = "🔍 DEBUG:\n" +
            "reputationScore=${solverBeforeResolve?.reputationScore}\n" +
            "threshold=${threshold}\n" +
            "appliedCommissionRate(problem আগে)=${problem.appliedCommissionRate}\n" +
            "resolvedRate=${currentRate}\n" +
            "freeJobsUsedThisMonth(পরে)=${solverAfterResolve?.freeJobsUsedThisMonth}\n" +
            "freeJobsMonthKey(পরে)=${solverAfterResolve?.freeJobsMonthKey}"
        lastDebugInfo.value = debugInfo

        // Deduct from user's wallet balance whatever amount is available up to bid.amount
        val user = userDao.getUserById(problem.userId)
        val userBalance = user?.balance ?: 0.0
        val walletDeduction = if (userBalance > 0.0) minOf(userBalance, bid.amount) else 0.0
        if (walletDeduction > 0.0) {
            FirebaseSyncManager.incrementUserBalance(problem.userId, -walletDeduction)
            userDao.deductBalance(problem.userId, walletDeduction, now)
            val updatedUser = userDao.getUserById(problem.userId)
            if (updatedUser != null) {
                FirebaseSyncManager.syncUser(updatedUser)
            }
        }

        // Update bid status
        val acceptedBid = bid.copy(status = "ACCEPTED")
        bidDao.updateBid(acceptedBid)

        // Keep all other bids in PENDING (waiting) status so they remain available in the list
        val otherBids = bidDao.getBidsForProblemSync(problem.id)
        otherBids.forEach { other ->
            if (other.id != bid.id && other.status != "CANCELLED") {
                val waitingBid = other.copy(status = "PENDING")
                bidDao.updateBid(waitingBid)
                FirebaseSyncManager.syncBid(waitingBid)
            }
        }

        // Update problem
        val updatedProblem = problem.copy(
            status = "IN_PROGRESS",
            jobStatus = if (problem.isInstantJob) "ACCEPTED" else problem.jobStatus,
            acceptedBidId = bid.id,
            acceptedSolverId = bid.solverId,
            acceptedSolverName = bid.solverName,
            acceptedAmount = bid.amount,
            appliedCommissionRate = currentRate,
            solverCancelledNotice = null,
            onWayAt = null,
            arrivedAt = null,
            jobStartedAt = null,
            completedAt = null,
            solverLiveLat = null,
            solverLiveLng = null,
            solverLiveUpdatedAt = null,
            hasReleaseRequest = false,
            releaseRequestExtraAmount = 0.0,
            releaseRequestNote = "",
            releaseRequestedAt = null,
            pendingExtraAmount = null,
            pendingExtraAmountNote = null,
            pendingExtraAmountRequestedAt = null,
            confirmedExtraAmountTotal = 0.0,
            isDisputed = false,
            disputeReason = null,
            disputeInitiatorId = null,
            disputeSettledAt = null,
            disputeResolutionDecision = null,
            disputeResolutionType = null,
            disputeResolutionNote = null,
            disputeResolvedAt = null,
            disputeProgressAtRaise = null,
            disputeProgressAtSettlement = null,
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)
        FirebaseSyncManager.syncBid(acceptedBid)

        // Open or update Escrow for this problem
        val existingEscrow = escrowDao.getByProblemId(problem.id)
        if (existingEscrow != null) {
            val updatedEscrow = existingEscrow.copy(
                solverId = bid.solverId,
                baseAmount = bid.amount,
                extraAmount = 0.0,
                status = "HELD",
                releasedAt = null
            )
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        } else {
            openEscrow(updatedProblem, acceptedBid)
        }
        val bidScore = platformSettingDao.getSetting("rep_score_bid_won")?.toDoubleOrNull() ?: 0.5
        val bidCap = platformSettingDao.getSetting("rep_cap_daily_bid_won")?.toDoubleOrNull() ?: 2.0
        applyCappedPerEventReputation(bid.solverId, "BID_WON", bidScore, defaultDailyCap = bidCap, problemId = problem.id, note = "বিড জিতে কাজ পেয়েছেন")

        // Trigger dynamic suggested events if enabled: FAST_RESPONSE_ACCEPTED & REPEAT_CLIENT_HIRE
        val timeToBid = bid.createdAt - problem.createdAt
        val timeToAccept = now - problem.createdAt
        if (timeToBid in 0..(30 * 60 * 1000L) || timeToAccept in 0..(30 * 60 * 1000L)) {
            triggerDynamicReputationEvent(
                userId = bid.solverId,
                eventType = "FAST_RESPONSE_ACCEPTED",
                problemId = problem.id,
                defaultScore = 0.5,
                defaultCap = 1.5,
                isPositive = true,
                customNote = "সমস্যা পোস্টের ৩০ মিনিটের মধ্যে দ্রুত সাড়া দিয়ে বিড গৃহীত হয়েছে"
            )
        }

        val priorJobsWithClient = problemDao.getAllProblems().firstOrNull()?.count {
            it.id != problem.id && it.status == "COMPLETED" && it.userId == problem.userId && it.acceptedSolverId == bid.solverId
        } ?: 0
        if (priorJobsWithClient > 0) {
            triggerDynamicReputationEvent(
                userId = bid.solverId,
                eventType = "REPEAT_CLIENT_HIRE",
                problemId = problem.id,
                defaultScore = 1.0,
                defaultCap = 2.0,
                isPositive = true,
                customNote = "পূর্ববর্তী সন্তুষ্ট ক্লায়েন্ট পুনরায় কাজ প্রদান করেছেন"
            )
        }

        // Notify Solver
        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = bid.solverId,
            title = "বিড গৃহীত হয়েছে! 🎉",
            message = "${problem.userName} আপনার ৳${bid.amount.toInt()} মূল্যের প্রস্তাব গ্রহণ করেছেন। কাজ শুরু করুন!",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        // Post chat message notice
        sendMessage(
            problemId = problem.id,
            senderId = problem.userId,
            receiverId = bid.solverId,
            senderName = problem.userName,
            content = "🎉 আমি আপনার ৳${bid.amount.toInt()} মূল্যের প্রস্তাব গ্রহণ করেছি। কাজ শুরু করুন!"
        )

        return debugInfo
    }

    suspend fun withdrawBid(bid: BidEntity) {
        val problem = problemDao.getProblemById(bid.problemId)
        val progressStep = problem?.calculateProgressStep() ?: 1
        val updated = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
        bidDao.updateBid(updated)
        FirebaseSyncManager.syncBid(updated)
    }

    private suspend fun applyCancellationPenalty(solverId: String, problemId: String) {
        val cancelPenalty = platformSettingDao.getSetting("rep_penalty_job_cancelled")?.toDoubleOrNull() ?: 3.0
        applyReputationChange(solverId, "JOB_CANCELLED_BY_SOLVER", -cancelPenalty, problemId, "কাজ অ্যাকসেপ্ট করার পর বাতিল করেছেন")
    }

    suspend fun solverCancelAcceptedJob(problem: ProblemEntity, bid: BidEntity) {
        val now = System.currentTimeMillis()
        val progressStep = problem.calculateProgressStep().coerceAtLeast(2)
        val updatedBid = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
        bidDao.insertBid(updatedBid)
        FirebaseSyncManager.syncBid(updatedBid)

        // 3. Mark cancelling bid as CANCELLED with progressAtCancel, and restore other active bids to PENDING
        val problemBids = bidDao.getBidsForProblemSync(problem.id)
        problemBids.forEach { b ->
            if (b.id == bid.id || b.id == problem.acceptedBidId || (b.solverId == problem.acceptedSolverId && (b.status == "ACCEPTED" || b.status == "CANCELLED"))) {
                val updated = b.copy(status = "CANCELLED", progressAtCancel = progressStep)
                bidDao.insertBid(updated)
                FirebaseSyncManager.syncBid(updated)
            } else if (b.status != "CANCELLED") {
                val restoredBid = b.copy(status = "PENDING")
                bidDao.insertBid(restoredBid)
                FirebaseSyncManager.syncBid(restoredBid)
            }
        }

        val updatedProblem = problem.copy(
            status = "OPEN",
            jobStatus = if (problem.isInstantJob) "BROADCASTING" else problem.jobStatus,
            broadcastTimerStartedAt = if (problem.isInstantJob) System.currentTimeMillis() else problem.broadcastTimerStartedAt,
            acceptedBidId = null,
            acceptedSolverId = null,
            acceptedSolverName = null,
            acceptedAmount = null,
            solverLiveLat = null,
            solverLiveLng = null,
            solverLiveUpdatedAt = null,
            arrivedAt = null,
            jobStartedAt = null,
            onWayAt = null,
            acceptedAt2 = null,
            hasReleaseRequest = false,
            releaseRequestExtraAmount = 0.0,
            releaseRequestNote = "",
            releaseRequestedAt = null,
            isDisputed = false,
            disputeReason = null,
            disputeInitiatorId = null,
            solverCancelledNotice = "সমাধানকারী আপনার পোস্টটির বিড বাতিল করেছেন। আপনি পুনরায় বিড নির্বাচন করুন।",
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Refund Escrow to User's Wallet Balance
        val escrow = escrowDao.getByProblemId(problem.id)
        val refundAmount = (escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0)) + (escrow?.extraAmount ?: 0.0)
        if (refundAmount > 0.0) {
            FirebaseSyncManager.incrementUserBalance(problem.userId, refundAmount)
            userDao.addBalance(problem.userId, refundAmount, now)
            val updatedUser = userDao.getUserById(problem.userId)
            if (updatedUser != null) {
                FirebaseSyncManager.syncUser(updatedUser)
            }
        }

        if (escrow != null) {
            val updatedEscrow = escrow.copy(status = "REFUNDED", releasedAt = now)
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        }

        // Record REFUND transaction for the user
        if (refundAmount > 0.0) {
            val refundTrx = TransactionEntity(
                id = "TRX_${UUID.randomUUID().toString().take(8)}",
                problemId = problem.id,
                problemTitle = problem.title,
                userId = problem.userId,
                solverId = bid.solverId,
                grossAmount = refundAmount,
                commissionPercent = 0.0,
                commissionAmount = 0.0,
                netAmount = refundAmount,
                timestamp = now,
                baseAmount = escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0),
                extraAmount = escrow?.extraAmount ?: 0.0,
                baseCommissionAmount = 0.0,
                extraCommissionAmount = 0.0,
                extraCommissionApplied = false,
                wasFreeQuotaJob = false,
                type = "REFUND"
            )
            transactionDao.insertTransaction(refundTrx)
            FirebaseSyncManager.syncTransaction(refundTrx)
        }

        applyCancellationPenalty(bid.solverId, problem.id)
        triggerDynamicReputationEvent(
            userId = bid.solverId,
            eventType = "FREQUENT_BID_WITHDRAWAL",
            problemId = problem.id,
            defaultScore = 2.0,
            defaultCap = 4.0,
            defaultPenalty = 2.0,
            isPositive = false,
            customNote = "বিড গ্রহণ করার পর কাজ বাতিল করার পেনাল্টি"
        )

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "সমাধানকারী কাজ বাতিল করেছেন ⚠️",
            message = "\"${problem.title}\" কাজটি ${bid.solverName} বাতিল করেছেন। এসক্রোর ৳${DistanceUtil.toBengaliDigits(refundAmount.toInt().toString())} আপনার ওয়ালেট ব্যালেন্সে রিফান্ড করা হয়েছে এবং সমস্যাটি পুনরায় চালু (OPEN) হয়েছে। আপনি চাইলে নতুন বা পুরনো যেকোনো বিড গ্রহণ করতে পারেন।",
            targetType = "balance",
            targetId = problem.userId,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        sendMessage(
            problemId = problem.id,
            senderId = bid.solverId,
            receiverId = problem.userId,
            senderName = bid.solverName,
            content = "❌ সমাধানকারী কাজটির কার্যক্রম বাতিল করেছেন। এসক্রোর অর্থ গ্রাহকের ওয়ালেটে রিফান্ড করা হয়েছে এবং সমস্যাটি পুনরায় উন্মুক্ত (OPEN) হয়েছে।"
        )
    }

    suspend fun requestJobRelease(problem: ProblemEntity, extraAmount: Double, note: String) {
        val now = System.currentTimeMillis()
        val safeExtra = if (extraAmount > 0.0) extraAmount else 0.0
        val updatedProblem = problem.copy(
            hasReleaseRequest = true,
            releaseRequestExtraAmount = safeExtra,
            releaseRequestNote = note.trim(),
            releaseRequestedAt = now,
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Update escrow extra amount if exists
        if (safeExtra > 0.0) {
            val escrow = escrowDao.getByProblemId(problem.id)
            if (escrow != null) {
                val updatedEscrow = escrow.copy(extraAmount = safeExtra)
                escrowDao.insert(updatedEscrow)
                FirebaseSyncManager.syncEscrow(updatedEscrow)
            }

            val chargeId = "EXTRA_${problem.id.takeLast(6)}_${now.toString().takeLast(4)}"
            val charge = AdditionalChargeEntity(
                id = chargeId,
                problemId = problem.id,
                solverId = problem.acceptedSolverId ?: "SOLVER",
                userId = problem.userId,
                reason = note.ifBlank { "কাজের অতিরিক্ত বিল রিকোয়েস্ট" },
                amount = safeExtra,
                status = "PENDING",
                createdAt = now
            )
            additionalChargeDao.insert(charge)
            FirebaseSyncManager.syncAdditionalCharge(charge)
        }

        // Notify problem owner (User)
        val solverName = problem.acceptedSolverName ?: "সমাধানকারী"
        val baseAmt = problem.acceptedAmount ?: 0.0
        val totalAmt = baseAmt + safeExtra
        val extraText = if (safeExtra > 0.0) " (মূল চুক্তি: ৳${DistanceUtil.toBengaliDigits(baseAmt.toInt().toString())} + অতিরিক্ত: ৳${DistanceUtil.toBengaliDigits(safeExtra.toInt().toString())})" else ""
        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "কাজ সম্পন্ন ও অর্থ রিলিজের অনুরোধ এসেছে! 🔔",
            message = "$solverName \"${problem.title}\" কাজটি সম্পন্ন করেছেন এবং ৳${DistanceUtil.toBengaliDigits(totalAmt.toInt().toString())} রিলিজের অনুরোধ পাঠিয়েছেন$extraText। অনুগ্রহ করে ৪৮ ঘণ্টার মধ্যে যাচাই করে পেমেন্ট রিলিজ করুন।",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        // Post chat message notice
        sendMessage(
            problemId = problem.id,
            senderId = problem.acceptedSolverId ?: "SOLVER",
            receiverId = problem.userId,
            senderName = solverName,
            content = "🚀 আমি কাজ সম্পন্ন করেছি এবং পেমেন্ট রিলিজের অনুরোধ পাঠিয়েছি$extraText। নোট: ${note.ifBlank { "সকল কাজ বুঝিয়ে দেওয়া হয়েছে।" }}"
        )
    }

    suspend fun cancelJobReleaseRequest(problem: ProblemEntity) {
        val wasDisputed = problem.isDisputed
        val updatedProblem = if (wasDisputed) {
            problem.copy(
                hasReleaseRequest = false,
                releaseRequestExtraAmount = 0.0,
                releaseRequestNote = "",
                releaseRequestedAt = null,
                isDisputed = false,
                disputeReason = null,
                disputeInitiatorId = null,
                disputeInitiatorRole = null,
                disputedAt = null,
                isAdminInvolvedInChat = false,
                adminAssistanceRequestedBy = null,
                adminAssistanceRequestedAt = null,
                lastActivityAt = System.currentTimeMillis()
            )
        } else {
            problem.copy(
                hasReleaseRequest = false,
                releaseRequestExtraAmount = 0.0,
                releaseRequestNote = "",
                releaseRequestedAt = null,
                lastActivityAt = System.currentTimeMillis()
            )
        }
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val notifTitle = if (wasDisputed) "বিরোধ বন্ধ ও রিলিজ অনুরোধ প্রত্যাহার" else "রিলিজের অনুরোধ প্রত্যাহার করা হয়েছে"
        val notifMsg = if (wasDisputed) {
            "${problem.acceptedSolverName ?: "সমাধানকারী"} \"${problem.title}\" কাজের বিরোধ বন্ধ করে রিলিজ অনুরোধ প্রত্যাহার করেছেন।"
        } else {
            "${problem.acceptedSolverName ?: "সমাধানকারী"} \"${problem.title}\" কাজের রিলিজ অনুরোধ সাময়িকভাবে প্রত্যাহার করেছেন।"
        }

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = notifTitle,
            message = notifMsg,
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        if (wasDisputed) {
            val solverId = problem.acceptedSolverId
            if (!solverId.isNullOrBlank()) {
                triggerDynamicReputationEvent(
                    userId = solverId,
                    eventType = "DISPUTE_SETTLED_FRIENDLY",
                    problemId = problem.id,
                    defaultScore = 1.0,
                    defaultCap = 2.0,
                    isPositive = true,
                    customNote = "পারস্পরিক সমঝোতায় বিরোধ প্রত্যাহার"
                )
            }
        }

        val chatContent = if (wasDisputed) {
            "ℹ️ বিরোধ বন্ধ করে রিলিজের অনুরোধটি প্রত্যাহার করা হয়েছে।"
        } else {
            "ℹ️ রিলিজের অনুরোধটি সাময়িকভাবে প্রত্যাহার করা হয়েছে।"
        }

        sendMessage(
            problemId = problem.id,
            senderId = problem.acceptedSolverId ?: "SOLVER",
            receiverId = problem.userId,
            senderName = problem.acceptedSolverName ?: "সমাধানকারী",
            content = chatContent
        )
    }

    suspend fun rejectJobReleaseRequest(problem: ProblemEntity, reason: String = "") {
        val updatedProblem = problem.copy(
            hasReleaseRequest = false,
            releaseRequestExtraAmount = 0.0,
            releaseRequestNote = "",
            releaseRequestedAt = null,
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Reset escrow extra amount if needed
        val escrow = escrowDao.getByProblemId(problem.id)
        if (escrow != null && escrow.extraAmount > 0.0) {
            val acceptedCharges = additionalChargeDao.getAllByProblemId(problem.id).firstOrNull()?.filter { it.status == "ACCEPTED" } ?: emptyList()
            val totalAcceptedExtra = acceptedCharges.sumOf { it.amount }
            val updatedEscrow = escrow.copy(extraAmount = totalAcceptedExtra)
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        }

        val reasonText = if (reason.isNotBlank()) " (কারণ: $reason)" else ""
        val solverId = problem.acceptedSolverId
        if (!solverId.isNullOrBlank()) {
            if (reason.contains("জাল") || reason.contains("ভুয়া") || reason.contains("fake", ignoreCase = true) || reason.contains("proof", ignoreCase = true)) {
                triggerDynamicReputationEvent(
                    userId = solverId,
                    eventType = "FAKE_PROOF_SUBMISSION",
                    problemId = problem.id,
                    defaultScore = 10.0,
                    defaultCap = 20.0,
                    defaultPenalty = 10.0,
                    isPositive = false,
                    customNote = "জাল বা ভুয়া প্রুফ সাবমিটের দায়ে পেনাল্টি"
                )
            }
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = solverId,
                title = "রিলিজের অনুরোধ প্রত্যাখ্যাত ❌",
                message = "${problem.userName} আপনার \"${problem.title}\" কাজের রিলিজ অনুরোধ প্রত্যাখ্যান করেছেন$reasonText। কাজটি সম্পন্ন বা সংশোধন করে পুনরায় অনুরোধ পাঠাতে পারবেন।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)

            sendMessage(
                problemId = problem.id,
                senderId = problem.userId,
                receiverId = solverId,
                senderName = problem.userName,
                content = "❌ রিলিজ অনুরোধ প্রত্যাখ্যান করা হয়েছে$reasonText। দয়া করে কাজটি সংশোধন করে পুনরায় জমা দিন।"
            )
        }
    }

    suspend fun raiseDispute(problem: ProblemEntity, userId: String, reason: String) {
        val now = System.currentTimeMillis()
        val isSolver = userId == problem.acceptedSolverId
        val role = if (isSolver) "SOLVER" else "USER"
        val initiatorName = if (isSolver) (problem.acceptedSolverName ?: "সমাধানকারী") else problem.userName
        val progressStep = problem.calculateProgressStep()
        val updatedProblem = problem.copy(
            isDisputed = true,
            disputeReason = reason.trim(),
            disputeInitiatorId = userId,
            disputeInitiatorRole = role,
            disputedAt = now,
            disputeSettledAt = null,
            disputeProgressAtRaise = progressStep,
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val targetUserId = if (isSolver) problem.userId else problem.acceptedSolverId
        if (!targetUserId.isNullOrBlank()) {
            val notifTitle = if (isSolver) "⚠️ সমাধানকারী বিরোধ (Dispute) উত্থাপন করেছেন" else "⚠️ কাজের রিলিজ নিয়ে বিরোধ/ডিসপিউট তোলা হয়েছে"
            val notifMsg = if (isSolver) {
                "${initiatorName} \"${problem.title}\" কাজের বিষয়ে বিরোধ (Dispute) তুলেছেন। কারণ: ${reason.trim()}। দয়া করে চ্যাটে আলোচনা করুন।"
            } else {
                "${initiatorName} \"${problem.title}\" কাজের রিলিজ নিয়ে বিরোধ (Dispute) তুলেছেন। কারণ: ${reason.trim()}। দয়া করে চ্যাটে আলোচনা করুন।"
            }
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = targetUserId,
                title = notifTitle,
                message = notifMsg,
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }

        // Send a dedicated dispute notice / system event in problem chat
        val receiverId = if (isSolver) problem.userId else (problem.acceptedSolverId ?: "")
        sendSystemEventMessage(
            problemId = problem.id,
            receiverId = receiverId,
            eventType = "DISPUTE_OPENED",
            content = "🚨 বিরোধ (Dispute) শুরু হয়েছে: ${reason.trim()}\nঅনুগ্রহ করে চ্যাটে আলোচনার মাধ্যমে বিষয়টি সমাধান করুন। প্রয়োজনে অ্যাডমিন সহায়তা যুক্ত করতে পারেন।"
        )

        val actorLabel = if (isSolver) "সমাধানকারী" else "গ্রাহক"
        logAdminAction(
            actionType = "DISPUTE_RAISED",
            targetId = problem.id,
            targetName = problem.title,
            details = "${actorLabel} (${initiatorName}) বিরোধ তুলেছেন। কারণ: ${reason.trim()}"
        )
    }

    suspend fun adminManuallyFlagDispute(problemId: String, reason: String) {
        val problem = getProblemById(problemId) ?: return
        if (problem.isDisputed) return
        val now = System.currentTimeMillis()
        val progressStep = problem.calculateProgressStep()
        val updated = problem.copy(
            isDisputed = true,
            disputeReason = reason.trim(),
            disputeInitiatorId = "ADMIN",
            disputeInitiatorRole = "ADMIN",
            disputedAt = now,
            disputeProgressAtRaise = progressStep,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        // কাস্টমার ও সমাধানকারী উভয়কেই নোটিফিকেশন পাঠাও
        val notifUser = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "⚠️ অ্যাডমিন দ্বারা বিরোধ (Dispute) ফ্ল্যাগ করা হয়েছে",
            message = "অ্যাডমিন \"${problem.title}\" কাজের বিষয়টি বিরোধ হিসেবে চিহ্নিত করেছেন। কারণ: ${reason.trim()}",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notifUser)
        FirebaseSyncManager.syncNotification(notifUser)

        if (!problem.acceptedSolverId.isNullOrBlank()) {
            val notifSolver = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.acceptedSolverId,
                title = "⚠️ অ্যাডমিন দ্বারা বিরোধ (Dispute) ফ্ল্যাগ করা হয়েছে",
                message = "অ্যাডমিন \"${problem.title}\" কাজের বিষয়টি বিরোধ হিসেবে চিহ্নিত করেছেন। কারণ: ${reason.trim()}",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notifSolver)
            FirebaseSyncManager.syncNotification(notifSolver)
        }

        // চ্যাটে সিস্টেম ইভেন্ট মেসেজ
        val receiverId = if (!problem.acceptedSolverId.isNullOrBlank()) problem.acceptedSolverId else problem.userId
        sendSystemEventMessage(
            problemId = problem.id,
            receiverId = receiverId,
            eventType = "ADMIN_FLAGGED_DISPUTE",
            content = "🚨 অ্যাডমিন এই কাজটি বিরোধ (Dispute) হিসেবে চিহ্নিত করেছেন: ${reason.trim()}"
        )

        logAdminAction(
            actionType = "ADMIN_MANUAL_DISPUTE_FLAG",
            targetId = problem.id,
            targetName = problem.title,
            details = "অ্যাডমিন ম্যানুয়ালি বিরোধ ফ্ল্যাগ করেছেন। কারণ: ${reason.trim()}"
        )
    }

    suspend fun sendSystemEventMessage(
        problemId: String,
        receiverId: String,
        eventType: String,
        content: String,
        senderId: String = "SYSTEM",
        senderName: String = "সিস্টেম"
    ) {
        val msg = MessageEntity(
            id = "MSG_${UUID.randomUUID().toString().take(8)}",
            problemId = problemId,
            senderId = senderId,
            receiverId = receiverId,
            senderName = senderName,
            content = content,
            timestamp = System.currentTimeMillis(),
            isRead = false,
            isAdminMessage = false,
            isSystemEvent = true,
            systemEventType = eventType
        )
        messageDao.insertMessage(msg)
        FirebaseSyncManager.syncMessage(msg)
        val prob = problemDao.getProblemById(problemId)
        if (prob != null) {
            val updatedProb = prob.copy(lastActivityAt = msg.timestamp)
            problemDao.updateProblem(updatedProb)
            FirebaseSyncManager.syncProblem(updatedProb)
        }
    }

    suspend fun withdrawDispute(problem: ProblemEntity, requesterId: String) {
        if (!problem.isDisputed) return
        // মূল ফিক্স: শুধু initiator-ই প্রত্যাহার করতে পারবে
        if (problem.disputeInitiatorId.isNullOrBlank() || problem.disputeInitiatorId != requesterId) return

        val isSolverInitiator = requesterId == problem.acceptedSolverId
        val initiatorLabel = if (isSolverInitiator) "সমাধানকারী" else "গ্রাহক"
        val otherPartyId = if (isSolverInitiator) problem.userId else (problem.acceptedSolverId ?: "")

        val now = System.currentTimeMillis()
        val updatedProblem = problem.copy(
            isDisputed = false,
            disputeReason = null,
            disputeInitiatorId = null,
            disputeInitiatorRole = null,
            disputedAt = null,
            isAdminInvolvedInChat = problem.isAdminInvolvedInChat, // অ্যাডমিন যুক্ত থাকলে সেটা রাখো, রিমুভ কোরো না
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // অপর পক্ষকে নোটিফিকেশন পাঠাও
        if (otherPartyId.isNotBlank()) {
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = otherPartyId,
                title = "বিরোধ প্রত্যাহার হয়েছে ✅",
                message = "${initiatorLabel} \"${problem.title}\" কাজের বিরোধ প্রত্যাহার করে নিয়েছেন এবং কাজটি পুনরায় স্বাভাবিকভাবে চলছে।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }

        // চ্যাটে একটা সিস্টেম মেসেজ পাঠাও
        sendSystemEventMessage(
            problemId = problem.id,
            receiverId = otherPartyId,
            eventType = "DISPUTE_WITHDRAWN",
            content = "🤝 ${initiatorLabel} বিরোধ প্রত্যাহার করেছেন। কাজটি পুনরায় স্বাভাবিক অবস্থায় ফিরে এসেছে।"
        )

        logAdminAction(
            actionType = if (isSolverInitiator) "SOLVER_WITHDRAW_DISPUTE" else "USER_WITHDRAW_DISPUTE",
            targetId = problem.id,
            targetName = problem.title,
            details = "${initiatorLabel} (${requesterId}) নিজে বিরোধ প্রত্যাহার করেছেন।"
        )
    }

    suspend fun settleDispute(problem: ProblemEntity, userId: String) {
        if (!problem.isDisputed && problem.disputeSettledAt != null) return
        val now = System.currentTimeMillis()
        val isSolver = userId == problem.acceptedSolverId
        val actorName = if (isSolver) (problem.acceptedSolverName ?: "সমাধানকারী") else problem.userName
        val otherPartyId = if (isSolver) problem.userId else (problem.acceptedSolverId ?: "")

        val updatedProblem = problem.copy(
            isDisputed = false,
            disputeSettledAt = now,
            disputeReason = null,
            disputeInitiatorId = null,
            disputeInitiatorRole = null,
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Send a dedicated dispute settled notice in problem chat
        sendSystemEventMessage(
            problemId = problem.id,
            receiverId = otherPartyId,
            eventType = "DISPUTE_SETTLED",
            content = "🤝 উভয় পক্ষ সমঝোতায় পৌঁছেছেন ($actorName দ্বারা নিশ্চিতকৃত)। কাজের প্রক্রিয়া পুনরায় স্বাভাবিকভাবে চলবে।"
        )

        // Notification to other party
        if (otherPartyId.isNotBlank()) {
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = otherPartyId,
                title = "সমঝোতা সম্পন্ন হয়েছে 🤝",
                message = "${actorName} \"${problem.title}\" কাজের বিরোধে সমঝোতা নিশ্চিত করেছেন। কাজের পরবর্তী ধাপগুলো পুনরায় সক্রিয় হয়েছে।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }

        logAdminAction(
            actionType = "DISPUTE_SETTLED",
            targetId = problem.id,
            targetName = problem.title,
            details = "উভয় পক্ষ সমঝোতায় পৌঁছেছেন ($actorName দ্বারা নিশ্চিতকৃত)"
        )
    }

    suspend fun requestAdminAssistance(problem: ProblemEntity, requesterId: String, requesterRole: String) {
        val now = System.currentTimeMillis()
        val updatedProblem = problem.copy(
            isAdminInvolvedInChat = true,
            adminAssistanceRequestedBy = requesterRole,
            adminAssistanceRequestedAt = now,
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val roleBangla = if (requesterRole.equals("USER", ignoreCase = true)) "গ্রাহক" else "সমাধানকারী"
        val receiverId = if (requesterRole.equals("USER", ignoreCase = true)) problem.acceptedSolverId ?: "" else problem.userId

        val adminNoticeMsg = MessageEntity(
            id = "MSG_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            senderId = requesterId,
            receiverId = receiverId,
            senderName = "অ্যাডমিন সাপোর্ট ডেস্ক 🛡️",
            content = "🛡️ $roleBangla অ্যাডমিন সহায়তা চেয়েছেন। অ্যাডমিন টিম দ্রুত এই বিরোধ/চ্যাট পর্যবেক্ষণ করে সহায়তা প্রদান করবেন।",
            timestamp = now,
            isRead = false,
            isAdminMessage = true
        )
        messageDao.insertMessage(adminNoticeMsg)
        FirebaseSyncManager.syncMessage(adminNoticeMsg)

        // Notify Admins
        val adminNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = "admin_broadcast",
            title = "🛡️ নতুন অ্যাডমিন সহায়তা অনুরোধ",
            message = "\"${problem.title}\" কাজে $roleBangla অ্যাডমিন সহায়তার অনুরোধ জানিয়েছেন।",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(adminNotif)
        FirebaseSyncManager.syncNotification(adminNotif)

        logAdminAction(
            actionType = "ADMIN_ASSISTANCE_REQUESTED",
            targetId = problem.id,
            targetName = problem.title,
            details = "$roleBangla চ্যাটে অ্যাডমিন সহায়তা চেয়েছেন।"
        )
    }

    suspend fun adminSendMessageToProblemChat(problemId: String, adminUser: UserEntity, content: String) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val now = System.currentTimeMillis()

        // Ensure problem marks admin involved
        val updatedProb = problem.copy(isAdminInvolvedInChat = true, lastActivityAt = now)
        problemDao.updateProblem(updatedProb)
        FirebaseSyncManager.syncProblem(updatedProb)

        val msg = MessageEntity(
            id = "MSG_${UUID.randomUUID().toString().take(8)}",
            problemId = problemId,
            senderId = adminUser.id,
            receiverId = problem.userId,
            senderName = "Support Manager 🛡️",
            content = content.trim(),
            timestamp = now,
            isRead = false,
            isAdminMessage = true
        )
        messageDao.insertMessage(msg)
        FirebaseSyncManager.syncMessage(msg)

        // Notify both User and Solver
        val notifUser = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "🛡️ সাপোর্ট ম্যানেজার বার্তা: ${problem.title}",
            message = "Support Manager: $content",
            targetType = "problem",
            targetId = problemId,
            relatedProblemId = problemId
        )
        notificationDao.insertNotification(notifUser)
        FirebaseSyncManager.syncNotification(notifUser)

        val solverId = problem.acceptedSolverId
        if (!solverId.isNullOrBlank()) {
            val notifSolver = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = solverId,
                title = "🛡️ সাপোর্ট ম্যানেজার বার্তা: ${problem.title}",
                message = "Support Manager: $content",
                targetType = "problem",
                targetId = problemId,
                relatedProblemId = problemId
            )
            notificationDao.insertNotification(notifSolver)
            FirebaseSyncManager.syncNotification(notifSolver)
        }

        logAdminAction(
            actionType = "ADMIN_CHAT_MESSAGE",
            targetId = problemId,
            targetName = problem.title,
            details = "অ্যাডমিন (${adminUser.name}) মেসেজ দিয়েছেন: $content"
        )
    }

    suspend fun adminResolveDispute(
        problemId: String,
        resolution: String,
        decisionNote: String,
        splitSolverPercent: Double = 50.0
    ) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val now = System.currentTimeMillis()

        val progressStep = problem.calculateProgressStep()

        when (resolution) {
            "RELEASE_TO_SOLVER" -> {
                val escrow = escrowDao.getByProblemId(problemId)
                val (_, resolvedExtra) = resolveSettlementAmounts(problem, escrow)
                confirmReleaseAndComplete(
                    problem,
                    includeExtraAmount = (resolvedExtra > 0.0 || problem.releaseRequestExtraAmount > 0.0 || problem.confirmedExtraAmountTotal > 0.0)
                )
                val resolvedProb = problemDao.getProblemById(problemId) ?: problem
                val updatedProb = resolvedProb.copy(
                    status = "COMPLETED",
                    jobStatus = "JOB_COMPLETED",
                    isDisputed = true,
                    disputeResolutionDecision = "RELEASE_TO_SOLVER",
                    disputeResolutionType = "RELEASE_TO_SOLVER",
                    disputeResolutionNote = decisionNote,
                    disputeResolvedAt = now,
                    disputeResultSeenByUser = false,
                    disputeResultSeenBySolver = false,
                    disputeProgressAtSettlement = progressStep,
                    lastActivityAt = now
                )
                problemDao.updateProblem(updatedProb)
                FirebaseSyncManager.syncProblem(updatedProb)

                sendSystemEventMessage(
                    problemId = problemId,
                    receiverId = problem.userId,
                    eventType = "ADMIN_RESOLVED_RELEASE",
                    content = "⚖️ অ্যাডমিন সিদ্ধান্ত: বিরোধ সমাধান করে কাজ সম্পন্ন ঘোষণা করা হয়েছে এবং সমাধানকারীকে অর্থ রিলিজ করা হয়েছে। নোট: $decisionNote"
                )
            }
            "SPLIT_SETTLEMENT", "SPLIT_50_50", "CUSTOM_SPLIT", "SETTLE" -> {
                val escrow = escrowDao.getByProblemId(problemId)
                val (baseAmt, extraAmt) = resolveSettlementAmounts(problem, escrow)
                val totalAmount = baseAmt + extraAmt

                val clampedPercent = splitSolverPercent.coerceIn(0.0, 100.0)
                val ratio = clampedPercent / 100.0
                val solverGrossBase = Math.round(baseAmt * ratio).toDouble()
                val solverGrossExtra = Math.round(extraAmt * ratio).toDouble()
                val solverGrossTotal = Math.round(totalAmount * ratio).toDouble()
                val userRefund = Math.round(totalAmount - solverGrossTotal).toDouble()

                val solverId = problem.acceptedSolverId
                
                // Centralized Commission Calculation for Solver's split share (respects promo/free quota and extra amount discount)
                val solverBreakdown = if (!solverId.isNullOrBlank() && solverGrossTotal > 0.0) {
                    calculateCommissionBreakdown(
                        problem = problem,
                        solverId = solverId,
                        baseAmount = solverGrossBase,
                        extraAmount = solverGrossExtra
                    )
                } else null

                val commissionAmount = solverBreakdown?.totalCommission ?: 0.0
                val solverNetAmount = solverBreakdown?.netAmount ?: solverGrossTotal
                val solverCommSetting = if (solverGrossTotal > 0.0) (commissionAmount / solverGrossTotal) * 100.0 else 0.0

                if (!solverId.isNullOrBlank() && solverNetAmount > 0.0) {
                    FirebaseSyncManager.incrementUserBalance(solverId, solverNetAmount)
                    userDao.addBalance(solverId, solverNetAmount, now)
                    val freshSolver = userDao.getUserById(solverId)
                    if (freshSolver != null) FirebaseSyncManager.syncUser(freshSolver)
                }

                if (userRefund > 0.0) {
                    FirebaseSyncManager.incrementUserBalance(problem.userId, userRefund)
                    userDao.addBalance(problem.userId, userRefund, now)
                    val freshUser = userDao.getUserById(problem.userId)
                    if (freshUser != null) FirebaseSyncManager.syncUser(freshUser)
                }

                if (escrow != null) {
                    val updatedEscrow = escrow.copy(
                        baseAmount = baseAmt,
                        extraAmount = extraAmt,
                        status = "RELEASED",
                        releasedAt = now
                    )
                    escrowDao.insert(updatedEscrow)
                    FirebaseSyncManager.syncEscrow(updatedEscrow)
                }

                val splitLabel = if (clampedPercent == 50.0) "৫০/৫০ সমঝোতা" else "কাস্টম ভাগাভাগি (${DistanceUtil.toBengaliDigits(clampedPercent.toInt().toString())}% সলভার / ${DistanceUtil.toBengaliDigits((100 - clampedPercent.toInt()).toString())}% ক্লায়েন্ট)"

                // Problem is COMPLETED with dispute resolution record
                val updatedProb = problem.copy(
                    status = "COMPLETED",
                    jobStatus = "JOB_COMPLETED",
                    completedAt = now,
                    isDisputed = true,
                    disputeResolutionDecision = if (clampedPercent == 50.0) "SPLIT_SETTLEMENT" else "CUSTOM_SPLIT",
                    disputeResolutionType = "SPLIT_SETTLEMENT",
                    disputeResolutionNote = "$splitLabel | $decisionNote",
                    disputeResolvedAt = now,
                    disputeResultSeenByUser = false,
                    disputeResultSeenBySolver = false,
                    disputeProgressAtSettlement = progressStep,
                    disputeSplitSolverPercent = clampedPercent,
                    lastActivityAt = now
                )
                problemDao.updateProblem(updatedProb)
                FirebaseSyncManager.syncProblem(updatedProb)

                // Record solver's earning transaction
                val trx = TransactionEntity(
                    id = "TRX_${UUID.randomUUID().toString().take(8)}",
                    problemId = problem.id,
                    problemTitle = problem.title,
                    userId = problem.userId,
                    solverId = solverId ?: "",
                    grossAmount = solverGrossTotal,
                    commissionPercent = solverCommSetting,
                    commissionAmount = commissionAmount,
                    netAmount = solverNetAmount,
                    timestamp = now,
                    baseAmount = solverGrossBase,
                    extraAmount = solverGrossExtra,
                    baseCommissionAmount = solverBreakdown?.baseCommission ?: 0.0,
                    extraCommissionAmount = solverBreakdown?.extraCommission ?: 0.0,
                    extraCommissionApplied = solverBreakdown?.extraCommissionApplied ?: false,
                    wasFreeQuotaJob = solverBreakdown?.wasFreeQuotaJob ?: false,
                    type = "PAYMENT"
                )
                transactionDao.insertTransaction(trx)
                FirebaseSyncManager.syncTransaction(trx)

                // If user received a refund portion in split settlement, record a REFUND transaction
                if (userRefund > 0.0) {
                    val userRefundTrx = TransactionEntity(
                        id = "TRX_${UUID.randomUUID().toString().take(8)}",
                        problemId = problem.id,
                        problemTitle = problem.title,
                        userId = problem.userId,
                        solverId = solverId ?: "",
                        grossAmount = userRefund,
                        commissionPercent = 0.0,
                        commissionAmount = 0.0,
                        netAmount = userRefund,
                        timestamp = now,
                        baseAmount = (baseAmt - solverGrossBase).coerceAtLeast(0.0),
                        extraAmount = (extraAmt - solverGrossExtra).coerceAtLeast(0.0),
                        baseCommissionAmount = 0.0,
                        extraCommissionAmount = 0.0,
                        extraCommissionApplied = false,
                        wasFreeQuotaJob = false,
                        type = "REFUND"
                    )
                    transactionDao.insertTransaction(userRefundTrx)
                    FirebaseSyncManager.syncTransaction(userRefundTrx)
                }

                if (!solverId.isNullOrBlank()) {
                    triggerDynamicReputationEvent(
                        userId = solverId,
                        eventType = "DISPUTE_SETTLED_FRIENDLY",
                        problemId = problemId,
                        defaultScore = 1.0,
                        defaultCap = 2.0,
                        isPositive = true,
                        customNote = "অ্যাডমিন মধ্যস্থতায় বিরোধ নিষ্পত্তি"
                    )
                }
                triggerDynamicReputationEvent(
                    userId = problem.userId,
                    eventType = "DISPUTE_SETTLED_FRIENDLY",
                    problemId = problemId,
                    defaultScore = 1.0,
                    defaultCap = 2.0,
                    isPositive = true,
                    customNote = "অ্যাডমিন মধ্যস্থতায় বিরোধ নিষ্পত্তি"
                )

                val solverPctBengali = DistanceUtil.toBengaliDigits(clampedPercent.toInt().toString())
                val clientPctBengali = DistanceUtil.toBengaliDigits((100 - clampedPercent.toInt()).toString())
                notificationDao.insertNotification(
                    NotificationEntity(
                        id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                        userId = problem.userId,
                        title = "বিরোধ মীমাংসা সম্পন্ন ⚖️",
                        message = "\"${problem.title}\" বিরোধে অ্যাডমিন মীমাংসা করেছেন ($clientPctBengali% ক্লায়েন্ট / $solverPctBengali% সলভার)। ৳${DistanceUtil.toBengaliDigits(userRefund.toInt().toString())} আপনার ওয়ালেটে ফেরত দেওয়া হয়েছে।",
                        targetType = "balance",
                        targetId = problem.userId,
                        relatedProblemId = problem.id
                    )
                )
                if (!solverId.isNullOrBlank()) {
                    val commText = if (commissionAmount > 0.0) " (প্ল্যাটফর্ম ফি বাদে নিট ৳${DistanceUtil.toBengaliDigits(solverNetAmount.toInt().toString())})" else ""
                    notificationDao.insertNotification(
                        NotificationEntity(
                            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                            userId = solverId,
                            title = "বিরোধ মীমাংসা সম্পন্ন ⚖️",
                            message = "\"${problem.title}\" বিরোধে অ্যাডমিন মীমাংসা করেছেন ($solverPctBengali% সলভার / $clientPctBengali% ক্লায়েন্ট)। ৳${DistanceUtil.toBengaliDigits(solverGrossTotal.toInt().toString())} অংশের মধ্যে$commText আপনার ব্যালেন্সে জমা হয়েছে।",
                            targetType = "balance",
                            targetId = solverId,
                            relatedProblemId = problem.id
                        )
                    )
                }

                sendSystemEventMessage(
                    problemId = problemId,
                    receiverId = problem.userId,
                    eventType = "ADMIN_RESOLVED_SPLIT",
                    content = "⚖️ অ্যাডমিন সিদ্ধান্ত: বিরোধ মীমাংসা করা হয়েছে ($splitLabel)। সলভার মোট অংশ: ৳${DistanceUtil.toBengaliDigits(solverGrossTotal.toInt().toString())}, ক্লায়েন্ট রিফান্ড: ৳${DistanceUtil.toBengaliDigits(userRefund.toInt().toString())}। নোট: $decisionNote"
                )
            }
            "REFUND_TO_USER" -> {
                val escrow = escrowDao.getByProblemId(problemId)
                val (baseAmt, extraAmt) = resolveSettlementAmounts(problem, escrow)
                val totalRefund = baseAmt + extraAmt

                if (totalRefund > 0.0) {
                    FirebaseSyncManager.incrementUserBalance(problem.userId, totalRefund)
                    userDao.addBalance(problem.userId, totalRefund, now)
                    val freshUser = userDao.getUserById(problem.userId)
                    if (freshUser != null) FirebaseSyncManager.syncUser(freshUser)
                }

                if (escrow != null) {
                    val updatedEscrow = escrow.copy(
                        baseAmount = baseAmt,
                        extraAmount = extraAmt,
                        status = "REFUNDED",
                        releasedAt = now
                    )
                    escrowDao.insert(updatedEscrow)
                    FirebaseSyncManager.syncEscrow(updatedEscrow)
                }

                // Record REFUND transaction for the user
                if (totalRefund > 0.0) {
                    val refundTrx = TransactionEntity(
                        id = "TRX_${UUID.randomUUID().toString().take(8)}",
                        problemId = problem.id,
                        problemTitle = problem.title,
                        userId = problem.userId,
                        solverId = problem.acceptedSolverId ?: "",
                        grossAmount = totalRefund,
                        commissionPercent = 0.0,
                        commissionAmount = 0.0,
                        netAmount = totalRefund,
                        timestamp = now,
                        baseAmount = baseAmt,
                        extraAmount = extraAmt,
                        baseCommissionAmount = 0.0,
                        extraCommissionAmount = 0.0,
                        extraCommissionApplied = false,
                        wasFreeQuotaJob = false,
                        type = "REFUND"
                    )
                    transactionDao.insertTransaction(refundTrx)
                    FirebaseSyncManager.syncTransaction(refundTrx)
                }

                // Problem is CANCELLED (or OPEN for non-instant jobs).
                // Keep acceptedSolverId intact so both user & solver can access the dispute resolution summary!
                val updatedProb = problem.copy(
                    status = if (problem.isInstantJob) "CANCELLED" else "OPEN",
                    jobStatus = if (problem.isInstantJob) "CANCELLED" else null,
                    hasReleaseRequest = false,
                    releaseRequestExtraAmount = 0.0,
                    releaseRequestNote = "",
                    releaseRequestedAt = null,
                    isDisputed = true,
                    disputeReason = problem.disputeReason,
                    disputeInitiatorId = problem.disputeInitiatorId,
                    disputeResolutionDecision = "REFUND_TO_USER",
                    disputeResolutionType = "REFUND_TO_USER",
                    disputeResolutionNote = decisionNote,
                    disputeResolvedAt = now,
                    disputeResultSeenByUser = false,
                    disputeResultSeenBySolver = false,
                    disputeProgressAtSettlement = progressStep,
                    solverCancelledNotice = null,
                    lastActivityAt = now
                )
                problemDao.updateProblem(updatedProb)
                FirebaseSyncManager.syncProblem(updatedProb)

                // Cancel accepted solver's bid, restore all other bids to PENDING
                val bids = bidDao.getBidsForProblemSync(problemId)
                val acceptedBidId = problem.acceptedBidId
                bids.forEach { b ->
                    if (b.id == acceptedBidId || (b.solverId == problem.acceptedSolverId && b.status == "ACCEPTED")) {
                        val cancelledBid = b.copy(status = "CANCELLED", progressAtCancel = progressStep)
                        bidDao.updateBid(cancelledBid)
                        FirebaseSyncManager.syncBid(cancelledBid)
                    } else if (b.status != "CANCELLED") {
                        val restoredBid = b.copy(status = "PENDING")
                        bidDao.updateBid(restoredBid)
                        FirebaseSyncManager.syncBid(restoredBid)
                    }
                }

                notificationDao.insertNotification(
                    NotificationEntity(
                        id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                        userId = problem.userId,
                        title = "রিফান্ড সম্পন্ন ও পোস্টটি পুনরায় উন্মুক্ত ↩️",
                        message = "অ্যাডমিন সিদ্ধান্তক্রমে \"${problem.title}\" কাজের ৳${DistanceUtil.toBengaliDigits(totalRefund.toInt().toString())} আপনার ব্যালেন্সে রিফান্ড করা হয়েছে এবং পোস্টটি পুনরায় সকল বিডের জন্য উন্মুক্ত (OPEN) রাখা হয়েছে।",
                        targetType = "balance",
                        targetId = problem.userId,
                        relatedProblemId = problem.id
                    )
                )

                val solverId = problem.acceptedSolverId
                if (!solverId.isNullOrBlank()) {
                    triggerDynamicReputationEvent(
                        userId = solverId,
                        eventType = "DISPUTE_LOST",
                        problemId = problemId,
                        defaultScore = 5.0,
                        defaultCap = 10.0,
                        defaultPenalty = 5.0,
                        isPositive = false,
                        customNote = "অ্যাডমিন তদন্তে বিবাদে দোষী সাব্যস্ত হওয়ার পেনাল্টি"
                    )
                    notificationDao.insertNotification(
                        NotificationEntity(
                            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                            userId = solverId,
                            title = "বিরোধ নিষ্পত্তি ও রিফান্ড ℹ️",
                            message = "অ্যাডমিন সিদ্ধান্ত অনুযায়ী \"${problem.title}\" কাজের অর্থ ক্লায়েন্টকে রিফান্ড করা হয়েছে।",
                            targetType = "problem",
                            targetId = problem.id,
                            relatedProblemId = problem.id
                        )
                    )
                }

                sendSystemEventMessage(
                    problemId = problemId,
                    receiverId = problem.userId,
                    eventType = "ADMIN_RESOLVED_REFUND",
                    content = "⚖️ অ্যাডমিন সিদ্ধান্ত: ক্লায়েন্টকে সম্পূর্ণ অর্থ রিফান্ড করা হয়েছে এবং সমস্যাটি পুনরায় উন্মুক্ত (OPEN) রাখা হয়েছে। নোট: $decisionNote"
                )
            }
        }

        logAdminAction(
            actionType = "ADMIN_RESOLVE_DISPUTE",
            targetId = problemId,
            targetName = problem.title,
            details = "রেজোলিউশন: $resolution, নোট: $decisionNote"
        )
    }

    suspend fun markDisputeResultSeen(problemId: String, isUser: Boolean) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val updated = if (isUser) {
            problem.copy(disputeResultSeenByUser = true)
        } else {
            problem.copy(disputeResultSeenBySolver = true)
        }
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)
    }

    suspend fun markCompletionResultSeen(problemId: String, isUser: Boolean) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val updated = if (isUser) {
            problem.copy(completionResultSeenByUser = true)
        } else {
            problem.copy(completionResultSeenBySolver = true)
        }
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)
    }

    suspend fun adminIssueWarningStrike(
        targetUserId: String,
        problemId: String,
        reason: String,
        penaltyReputation: Double = 5.0,
        customMessage: String = ""
    ) {
        val user = userDao.getUserById(targetUserId) ?: return
        val problem = problemDao.getProblemById(problemId)
        val now = System.currentTimeMillis()
        val penalty = penaltyReputation.coerceAtLeast(0.0)

        if (penalty > 0.0) {
            applyReputationChange(
                userId = targetUserId,
                eventType = "ADMIN_DISPUTE_STRIKE",
                scoreChange = -penalty,
                problemId = problemId,
                note = "বিরোধে অনিয়ম/অসদুপায়ের জন্য অ্যাডমিন সতর্কতা ও রেপুটেশন পেনাল্টি: $reason"
            )
        }

        val finalMsg = if (customMessage.isNotBlank()) customMessage else "বিরোধ কার্যক্রমে নিয়ম লঙ্ঘনের কারণে অ্যাডমিন আপনাকে আনুষ্ঠানিক সতর্কবার্তা (Warning Strike) প্রদান করেছেন। কারণ: $reason"
        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = targetUserId,
            title = "অ্যাডমিন সতর্কবার্তা ও পেনাল্টি 🚨",
            message = finalMsg,
            timestamp = now,
            targetType = "problem",
            targetId = problemId,
            relatedProblemId = problemId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        val strikeNoticeMsg = MessageEntity(
            id = "MSG_${UUID.randomUUID().toString().take(8)}",
            problemId = problemId,
            senderId = "ADMIN_SYSTEM",
            receiverId = targetUserId,
            senderName = "Support Manager 🛡️",
            content = "🚨 অ্যাডমিন নোটিশ: [${user.name}]-কে বিরোধ তদন্তের প্রেক্ষিতে আনুষ্ঠানিক সতর্কবার্তা (Warning Strike) ও ${DistanceUtil.toBengaliDigits(penalty.toInt().toString())} পয়েন্ট পেনাল্টি প্রদান করা হয়েছে। কারণ: $reason",
            timestamp = now,
            isRead = false,
            isAdminMessage = true
        )
        messageDao.insertMessage(strikeNoticeMsg)
        FirebaseSyncManager.syncMessage(strikeNoticeMsg)

        logAdminAction(
            actionType = "ADMIN_WARNING_STRIKE",
            targetId = targetUserId,
            targetName = user.name,
            details = "সমস্যা #${problemId}, কারণ: $reason, পেনাল্টি: -$penalty"
        )
    }

    suspend fun solverCancelJob(problemId: String, solverId: String, reason: String, reopenAsOpen: Boolean = true) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val now = System.currentTimeMillis()

        // 1. Mark problem cancelled / reset to OPEN if requested
        val updatedProblem = if (reopenAsOpen) {
            problem.copy(
                status = "OPEN",
                jobStatus = if (problem.isInstantJob) "BROADCASTING" else problem.jobStatus,
                broadcastTimerStartedAt = if (problem.isInstantJob) System.currentTimeMillis() else problem.broadcastTimerStartedAt,
                acceptedBidId = null,
                acceptedSolverId = null,
                acceptedSolverName = null,
                acceptedAmount = null,
                solverLiveLat = null,
                solverLiveLng = null,
                solverLiveUpdatedAt = null,
                arrivedAt = null,
                jobStartedAt = null,
                hasReleaseRequest = false,
                releaseRequestExtraAmount = 0.0,
                releaseRequestNote = "",
                releaseRequestedAt = null,
                isDisputed = false,
                disputeReason = null,
                disputeInitiatorId = null,
                solverCancelledNotice = "সমাধানকারী আপনার পোস্টটির বিড বাতিল করেছেন। আপনি পুনরায় বিড নির্বাচন করুন।",
                lastActivityAt = now
            )
        } else {
            problem.copy(
                status = "CANCELLED",
                jobStatus = if (problem.isInstantJob) "CANCELLED" else problem.jobStatus,
                hasReleaseRequest = false,
                releaseRequestExtraAmount = 0.0,
                releaseRequestNote = "",
                releaseRequestedAt = null,
                isDisputed = false,
                disputeReason = null,
                disputeInitiatorId = null,
                solverCancelledNotice = "সমাধানকারী আপনার পোস্টটির বিড বাতিল করেছেন।",
                lastActivityAt = now
            )
        }
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // 2. Refund Escrow to User's Wallet Balance
        val escrow = escrowDao.getByProblemId(problemId)
        val refundAmount = (escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0)) + (escrow?.extraAmount ?: 0.0)
        if (refundAmount > 0.0) {
            FirebaseSyncManager.incrementUserBalance(problem.userId, refundAmount)
            userDao.addBalance(problem.userId, refundAmount, now)
            val updatedUser = userDao.getUserById(problem.userId)
            if (updatedUser != null) {
                FirebaseSyncManager.syncUser(updatedUser)
            }
        }

        if (escrow != null) {
            val updatedEscrow = escrow.copy(status = "REFUNDED", releasedAt = now)
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        }

        // Record REFUND transaction for the user
        if (refundAmount > 0.0) {
            val refundTrx = TransactionEntity(
                id = "TRX_${UUID.randomUUID().toString().take(8)}",
                problemId = problem.id,
                problemTitle = problem.title,
                userId = problem.userId,
                solverId = solverId,
                grossAmount = refundAmount,
                commissionPercent = 0.0,
                commissionAmount = 0.0,
                netAmount = refundAmount,
                timestamp = now,
                baseAmount = escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0),
                extraAmount = escrow?.extraAmount ?: 0.0,
                baseCommissionAmount = 0.0,
                extraCommissionAmount = 0.0,
                extraCommissionApplied = false,
                wasFreeQuotaJob = false,
                type = "REFUND"
            )
            transactionDao.insertTransaction(refundTrx)
            FirebaseSyncManager.syncTransaction(refundTrx)
        }

        // 3. Mark the cancelling solver's accepted bid as CANCELLED, and restore all other bids to PENDING
        val bids = bidDao.getBidsForProblemSync(problemId)
        val acceptedBidId = problem.acceptedBidId
        val progressStep = problem.calculateProgressStep().coerceAtLeast(2)
        bids.forEach { bid ->
            if (bid.id == acceptedBidId || (bid.solverId == solverId && (bid.status == "ACCEPTED" || bid.status == "CANCELLED"))) {
                val updatedBid = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
                bidDao.insertBid(updatedBid)
                FirebaseSyncManager.syncBid(updatedBid)
            } else if (bid.status != "CANCELLED") {
                val restoredBid = bid.copy(status = "PENDING")
                bidDao.insertBid(restoredBid)
                FirebaseSyncManager.syncBid(restoredBid)
            }
        }

        // 4. Apply penalty to solver
        applyReputationChange(solverId, "JOB_CANCELLED_BY_SOLVER", -3.0, problemId, "কাজ অ্যাকসেপ্ট করার পর বাতিল করেছেন")

        // 5. Notify User
        val notifMessage = if (reopenAsOpen) {
            "সমাধানকারী আপনার পোস্টটির বিড বাতিল করেছেন। এসক্রোর ৳${DistanceUtil.toBengaliDigits(refundAmount.toInt().toString())} আপনার ওয়ালেট ব্যালেন্সে রিফান্ড করা হয়েছে এবং পোস্টটি পুনরায় উন্মুক্ত (OPEN) করা হয়েছে। আপনি পুনরায় বিড নির্বাচন করতে পারবেন।"
        } else {
            "সমাধানকারী আপনার পোস্টটির বিড বাতিল করেছেন। এসক্রোর ৳${DistanceUtil.toBengaliDigits(refundAmount.toInt().toString())} আপনার ওয়ালেট ব্যালেন্সে রিফান্ড করা হয়েছে।"
        }

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "সমাধানকারী আপনার পোস্টের বিড বাতিল করেছেন ⚠️",
            message = notifMessage,
            targetType = "balance",
            targetId = problem.userId,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        // 6. Send message in chat
        val chatContent = if (reopenAsOpen) {
            "❌ সমাধানকারী আপনার পোস্টটির বিড বাতিল করেছেন। এসক্রোর অর্থ ক্লায়েন্টের ওয়ালেটে রিফান্ড করা হয়েছে এবং পোস্টটি পুনরায় বিড নির্বাচনের জন্য উন্মুক্ত (OPEN) হয়েছে।"
        } else {
            "❌ সমাধানকারী কাজটির কার্যক্রম বাতিল করেছেন। এসক্রোর অর্থ গ্রাহকের ওয়ালেটে রিফান্ড করা হয়েছে।"
        }

        sendMessage(
            problemId = problemId,
            senderId = solverId.ifBlank { "SOLVER" },
            receiverId = problem.userId,
            senderName = problem.acceptedSolverName ?: "সমাধানকারী",
            content = chatContent
        )

        logAdminAction(
            actionType = "SOLVER_CANCEL_JOB",
            targetId = problemId,
            targetName = problem.title,
            details = "সমাধানকারী কাজ বাতিল করেছেন (কারণ: $reason), পোস্ট পুনরায় OPEN"
        )
    }

    suspend fun solverCancelAcceptedJob(
        problemId: String,
        solverId: String,
        reason: String = "সমাধানকারী কর্তৃক বাতিল",
        reopenAsOpen: Boolean = true
    ) {
        solverCancelJob(problemId, solverId, reason, reopenAsOpen)
    }

    suspend fun clearSolverCancelledNotice(problemId: String) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val now = System.currentTimeMillis()
        val updated = problem.copy(
            solverCancelledNotice = null,
            broadcastTimerStartedAt = now,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)
    }

    suspend fun userDeleteProblem(problemId: String, userId: String) {
        val problem = problemDao.getProblemById(problemId)
            ?: throw IllegalStateException("সমস্যাটি পাওয়া যায়নি।")

        if (problem.userId != userId) {
            throw IllegalStateException("আপনি শুধুমাত্র আপনার নিজের পোস্ট ডিলিট করতে পারবেন।")
        }

        if (problem.status != "OPEN" || problem.acceptedBidId != null || !problem.acceptedSolverId.isNullOrBlank()) {
            throw IllegalStateException("চলমান বা বিড গৃহীত হওয়া কাজ ডিলিট করা সম্ভব নয়।")
        }

        val now = System.currentTimeMillis()
        val updatedProblem = problem.copy(
            isUserDeleted = true,
            lastActivityAt = now
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        // Mark all bids for this problem as CANCELLED
        val bids = bidDao.getBidsForProblem(problemId).firstOrNull() ?: emptyList()
        val progressStep = problem.calculateProgressStep()
        bids.forEach { bid ->
            val updatedBid = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
            bidDao.insertBid(updatedBid)
            FirebaseSyncManager.syncBid(updatedBid)
        }

        logAdminAction(
            actionType = "USER_DELETE_PROBLEM",
            targetId = problemId,
            targetName = problem.title,
            details = "ইউজার $userId তার ওপেন পোস্টটি ডিলিট করেছেন।"
        )
    }

    suspend fun checkAndProcess48HourAutoReleases() {
        val now = System.currentTimeMillis()
        val allProbs = problemDao.getAllProblems().firstOrNull() ?: emptyList()
        val pendingAutoReleases = allProbs.filter { prob ->
            (prob.status == "IN_PROGRESS" || prob.status == "OPEN") &&
            !prob.acceptedSolverId.isNullOrBlank() &&
            prob.hasReleaseRequest &&
            prob.releaseRequestedAt != null &&
            !prob.isDisputed &&
            (now - (prob.releaseRequestedAt ?: 0L)) >= (48L * 60 * 60 * 1000L) // 48 Hours
        }

        for (prob in pendingAutoReleases) {
            try {
                // Auto-confirm release to solver
                confirmReleaseAndComplete(prob, includeExtraAmount = (prob.releaseRequestExtraAmount > 0.0))

                // Deduct reputation points from the user for negligence in responding within 48 hours
                val timeoutPenalty = platformSettingDao.getSetting("rep_penalty_release_timeout")?.toDoubleOrNull() ?: 10.0
                applyReputationChange(
                    userId = prob.userId,
                    eventType = "USER_RELEASE_TIMEOUT_PENALTY",
                    scoreChange = -timeoutPenalty,
                    problemId = prob.id,
                    note = "৪৮ ঘণ্টার মধ্যে রিলিজ রিকোয়েস্টে সাড়া না দেওয়ায় অবহেলার কারণে পেনাল্টি"
                )

                // Notify User
                val userNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = prob.userId,
                    title = "⏰ স্বয়ংক্রিয় রিলিজ ও রেপুটেশন পেনাল্টি (-১০)",
                    message = "\"${prob.title}\" কাজে সমাধানকারীর রিলিজ অনুরোধের পর ৪৮ ঘণ্টার মধ্যে কোনো সাড়া না দেওয়ায় অর্থ স্বয়ংক্রিয়ভাবে রিলিজ হয়েছে এবং অবহেলার কারণে আপনার রেপুটেশন থেকে ১০ পয়েন্ট কাটা হয়েছে।",
                    targetType = "problem",
                    targetId = prob.id,
                    relatedProblemId = prob.id
                )
                notificationDao.insertNotification(userNotif)
                FirebaseSyncManager.syncNotification(userNotif)

                // Notify Solver
                val solverId = prob.acceptedSolverId!!
                val solverNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = solverId,
                    title = "⏰ ৪৮ ঘণ্টা পর স্বয়ংক্রিয় পেমেন্ট রিলিজ সম্পন্ন! 🎉",
                    message = "\"${prob.title}\" কাজে গ্রাহক ৪৮ ঘণ্টা সাড়া না দেওয়ায় অর্থ স্বয়ংক্রিয়ভাবে আপনার ব্যালেন্সে জমা করা হয়েছে।",
                    targetType = "balance",
                    targetId = solverId,
                    relatedProblemId = prob.id
                )
                notificationDao.insertNotification(solverNotif)
                FirebaseSyncManager.syncNotification(solverNotif)

                logAdminAction(
                    actionType = "AUTO_RELEASE_48_HOURS",
                    targetId = prob.id,
                    targetName = prob.title,
                    details = "৪৮ ঘণ্টা সময় অতিক্রান্ত হওয়ায় স্বয়ংক্রিয় রিলিজ ও গ্রাহকের ১০ পয়েন্ট জরিমানা"
                )
            } catch (e: Exception) {
                Log.e("SomadhanRepo", "Auto-release failed for problem ${prob.id}: ${e.message}")
            }
        }
    }

    suspend fun confirmReleaseAndComplete(
        problem: ProblemEntity,
        includeExtraAmount: Boolean,
        stars: Int = 0,
        reviewComment: String = ""
    ) {
        val completedAt = System.currentTimeMillis()
        val escrow = escrowDao.getByProblemId(problem.id)
        val (calcBase, calcExtra) = resolveSettlementAmounts(problem, escrow)
        val extraAmt = if (includeExtraAmount) calcExtra else 0.0
        val baseAmt = calcBase
        val updatedProblem = problem.copy(
            status = "COMPLETED",
            completedAt = completedAt,
            hasReleaseRequest = true,
            releaseRequestExtraAmount = extraAmt,
            confirmedExtraAmountTotal = if (extraAmt > 0.0) extraAmt else problem.confirmedExtraAmountTotal,
            completionResultSeenByUser = false,
            completionResultSeenBySolver = false,
            lastActivityAt = completedAt
        )
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val solverId = problem.acceptedSolverId ?: return

        // Update or insert Additional Charge record as ACCEPTED if extra amount is involved
        if (extraAmt > 0.0) {
            val existingCharges = additionalChargeDao.getAllByProblemId(problem.id).firstOrNull() ?: emptyList()
            val pendingCharge = existingCharges.find { it.status == "PENDING" }
            if (pendingCharge != null) {
                val updatedCharge = pendingCharge.copy(status = "ACCEPTED", respondedAt = completedAt)
                additionalChargeDao.insert(updatedCharge)
                FirebaseSyncManager.syncAdditionalCharge(updatedCharge)
            } else if (existingCharges.none { it.status == "ACCEPTED" }) {
                val chargeId = "EXTRA_${problem.id.takeLast(6)}_${completedAt.toString().takeLast(4)}"
                val newCharge = AdditionalChargeEntity(
                    id = chargeId,
                    problemId = problem.id,
                    solverId = solverId,
                    userId = problem.userId,
                    reason = problem.releaseRequestNote.ifBlank { "অতিরিক্ত কাজের বিল পরিশোধিত" },
                    amount = extraAmt,
                    status = "ACCEPTED",
                    createdAt = problem.releaseRequestedAt ?: completedAt,
                    respondedAt = completedAt
                )
                additionalChargeDao.insert(newCharge)
                FirebaseSyncManager.syncAdditionalCharge(newCharge)
            }
        }

        val jobScore = platformSettingDao.getSetting("rep_score_job_completed")?.toDoubleOrNull() ?: 0.5
        val jobCap = platformSettingDao.getSetting("rep_cap_daily_job_completed")?.toDoubleOrNull() ?: 2.0
        applyCappedPerEventReputation(solverId, "JOB_COMPLETED", jobScore, defaultDailyCap = jobCap, problemId = problem.id, note = "কাজ সম্পন্ন করেছেন")
        applyCappedPerEventReputation(problem.userId, "JOB_COMPLETED", jobScore, defaultDailyCap = jobCap, problemId = problem.id, note = "কাজ শেষ পর্যন্ত সম্পন্ন করিয়েছেন")
        trackExtraPaymentMissCycle(solverId, extraAmt)

        // Trigger dynamic suggested events if enabled:
        // 1. FIRST_SOLVER_BADGE: First completed job in this category
        val priorCompletedInCat = problemDao.getAllProblems().firstOrNull()?.count {
            it.id != problem.id && it.status == "COMPLETED" && it.acceptedSolverId == solverId && it.categoryId == problem.categoryId
        } ?: 0
        if (priorCompletedInCat == 0) {
            triggerDynamicReputationEvent(
                userId = solverId,
                eventType = "FIRST_SOLVER_BADGE",
                problemId = problem.id,
                defaultScore = 0.5,
                defaultCap = 1.0,
                isPositive = true,
                customNote = "এই ক্যাটাগরিতে প্রথম কাজ সফলভাবে সম্পন্ন করার বোনাস"
            )
        }

        // 2. TIP_BONUS_RECEIVED: Client provided extra amount / tip
        if (extraAmt > 0.0) {
            triggerDynamicReputationEvent(
                userId = solverId,
                eventType = "TIP_BONUS_RECEIVED",
                problemId = problem.id,
                defaultScore = 0.5,
                defaultCap = 1.5,
                isPositive = true,
                customNote = "কাজে সন্তুষ্ট হয়ে ক্লায়েন্ট অতিরিক্ত অর্থ/টিপ প্রদান করেছেন"
            )
        }

        // 3. URGENT_SOS_HELP: Urgent SOS task completion
        if (problem.urgency == "জরুরি" || problem.urgency == "খুব জরুরি" || problem.urgency.equals("URGENT", ignoreCase = true)) {
            triggerDynamicReputationEvent(
                userId = solverId,
                eventType = "URGENT_SOS_HELP",
                problemId = problem.id,
                defaultScore = 1.5,
                defaultCap = 3.0,
                isPositive = true,
                customNote = "জরুরি SOS সমস্যা সফলভাবে সমাধান করেছেন"
            )
        }

        // 4. ZERO_DISPUTE_MILESTONE: Milestone of 10, 20, 30... completed jobs
        val totalCompletedForSolver = (problemDao.getAllProblems().firstOrNull()?.count {
            it.status == "COMPLETED" && it.acceptedSolverId == solverId
        } ?: 0) + 1
        if (totalCompletedForSolver > 0 && totalCompletedForSolver % 10 == 0) {
            triggerDynamicReputationEvent(
                userId = solverId,
                eventType = "ZERO_DISPUTE_MILESTONE",
                problemId = problem.id,
                defaultScore = 2.0,
                defaultCap = 2.0,
                isPositive = true,
                customNote = "ধারাবাহিক $totalCompletedForSolver টি সফল কাজ সম্পন্ন করার মাইলস্টোন"
            )
        }

        // 5. DISPUTE_SETTLED_FRIENDLY: Settled dispute mutually
        if (problem.isDisputed) {
            triggerDynamicReputationEvent(
                userId = solverId,
                eventType = "DISPUTE_SETTLED_FRIENDLY",
                problemId = problem.id,
                defaultScore = 1.0,
                defaultCap = 2.0,
                isPositive = true,
                customNote = "পারস্পরিক সমঝোতায় বিবাদ নিষ্পত্তি"
            )
            triggerDynamicReputationEvent(
                userId = problem.userId,
                eventType = "DISPUTE_SETTLED_FRIENDLY",
                problemId = problem.id,
                defaultScore = 1.0,
                defaultCap = 2.0,
                isPositive = true,
                customNote = "পারস্পরিক সমঝোতায় বিবাদ নিষ্পত্তি"
            )
        }

        // 6. LATE_DELIVERY: Excessive delay (>7 days)
        val timeTaken = completedAt - (problem.createdAt)
        if (timeTaken > 7L * 24 * 60 * 60 * 1000L) {
            triggerDynamicReputationEvent(
                userId = solverId,
                eventType = "LATE_DELIVERY",
                problemId = problem.id,
                defaultScore = 2.0,
                defaultCap = 4.0,
                defaultPenalty = 2.0,
                isPositive = false,
                customNote = "কাজে অতিরিক্ত বিলম্ব (Late Delivery) পেনাল্টি"
            )
        }

        val grossAmount = baseAmt + extraAmt

        // Centralized Commission Calculation
        val breakdown = calculateCommissionBreakdown(
            problem = problem,
            solverId = solverId,
            baseAmount = baseAmt,
            extraAmount = extraAmt
        )
        val commissionAmount = breakdown.totalCommission
        val netAmount = breakdown.netAmount
        val commSetting = if (grossAmount > 0.0) (commissionAmount / grossAmount) * 100.0 else 0.0

        // Add net earnings to Solver's balance (Atomic Cloud + Local)
        FirebaseSyncManager.incrementUserBalance(solverId, netAmount)
        userDao.addBalance(solverId, netAmount, completedAt)
        val freshSolver = userDao.getUserById(solverId)
        if (freshSolver != null) {
            FirebaseSyncManager.syncUser(freshSolver)
        }

        // Update Escrow
        if (escrow != null) {
            val updatedEscrow = escrow.copy(
                baseAmount = baseAmt,
                extraAmount = extraAmt,
                status = "RELEASED",
                releasedAt = completedAt
            )
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        } else {
            releaseEscrow(problem.id)
        }

        // Insert Transaction Record
        val trx = TransactionEntity(
            id = "TRX_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            solverId = solverId,
            grossAmount = grossAmount,
            commissionPercent = commSetting,
            commissionAmount = commissionAmount,
            netAmount = netAmount,
            timestamp = completedAt,
            baseAmount = baseAmt,
            extraAmount = extraAmt,
            baseCommissionAmount = breakdown.baseCommission,
            extraCommissionAmount = breakdown.extraCommission,
            extraCommissionApplied = breakdown.extraCommissionApplied,
            wasFreeQuotaJob = breakdown.wasFreeQuotaJob
        )
        transactionDao.insertTransaction(trx)
        FirebaseSyncManager.syncTransaction(trx)

        // Notify Solver of payment & completion
        val extraNoteText = if (extraAmt > 0.0) " (অতিরিক্ত বিল ৳${DistanceUtil.toBengaliDigits(extraAmt.toInt().toString())} সহ)" else if (problem.releaseRequestExtraAmount > 0.0 && !includeExtraAmount) " (গ্রাহক মূল চুক্তি ৳${DistanceUtil.toBengaliDigits(baseAmt.toInt().toString())} অনুমোদন করেছেন)" else ""
        val solverNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = solverId,
            title = "কাজ সম্পন্ন ও পেমেন্ট জমা! ৳${DistanceUtil.toBengaliDigits(netAmount.toInt().toString())}",
            message = "\"${problem.title}\" কাজটি সম্পন্ন হয়েছে$extraNoteText। প্ল্যাটফর্ম কমিশন (${DistanceUtil.toBengaliDigits(commSetting.toInt().toString())}%) বাদে ৳${DistanceUtil.toBengaliDigits(netAmount.toInt().toString())} আপনার ব্যালেন্সে যোগ হয়েছে।",
            targetType = "balance",
            targetId = solverId,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(solverNotif)
        FirebaseSyncManager.syncNotification(solverNotif)

        // Notify User of completion
        val userNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "কাজ সম্পন্ন নিশ্চিত ✅",
            message = "\"${problem.title}\" কাজটি সফলভাবে সম্পন্ন হয়েছে। সমাধান ব্যবহারের জন্য ধন্যবাদ!",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(userNotif)
        FirebaseSyncManager.syncNotification(userNotif)

        // Post chat message notice
        val releaseChatContent = if (extraAmt > 0.0) {
            "🎉 কাজ সম্পন্ন ও অনুমোদন করা হয়েছে! মূল চুক্তি ও অতিরিক্ত বিলসহ মোট ৳${DistanceUtil.toBengaliDigits(grossAmount.toInt().toString())} রিলিজ করা হলো।"
        } else {
            "🎉 কাজ সম্পন্ন ও অনুমোদন করা হয়েছে! মোট ৳${DistanceUtil.toBengaliDigits(grossAmount.toInt().toString())} রিলিজ করা হলো।"
        }
        sendMessage(
            problemId = problem.id,
            senderId = problem.userId,
            receiverId = solverId,
            senderName = problem.userName,
            content = releaseChatContent
        )

        if (stars > 0) {
            submitUserRatingForSolver(problem, stars, reviewComment)
        }
    }

    suspend fun markProblemCompleted(
        problem: ProblemEntity
    ) {
        confirmReleaseAndComplete(problem, includeExtraAmount = true)
    }

    suspend fun markProblemCompleted(problem: ProblemEntity, stars: Int, reviewComment: String) {
        confirmReleaseAndComplete(problem, includeExtraAmount = true, stars = stars, reviewComment = reviewComment)
    }

    suspend fun markProblemSeen(problemId: String, role: String) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val now = System.currentTimeMillis()
        val updatedProblem = if (role.equals("SOLVER", ignoreCase = true)) {
            problem.copy(solverLastSeenAt = now)
        } else {
            problem.copy(userLastSeenAt = now)
        }
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)
    }

    // ---------------- MESSAGING ----------------

    fun getMessagesForProblem(problemId: String): Flow<List<MessageEntity>> = messageDao.getMessagesForProblem(problemId)
    suspend fun getMessagesForProblemPage(problemId: String, limit: Int, offset: Int): List<MessageEntity> =
        messageDao.getMessagesForProblemPage(problemId, limit, offset)

    fun getAllUserMessages(userId: String): Flow<List<MessageEntity>> = messageDao.getAllUserMessages(userId)
    suspend fun getAllUserMessagesPage(userId: String, limit: Int, offset: Int): List<MessageEntity> =
        messageDao.getAllUserMessagesPage(userId, limit, offset)

    fun getAllMessagesFlow(): Flow<List<MessageEntity>> = messageDao.getAllMessagesFlow()
    suspend fun getAllMessagesFlowPage(limit: Int, offset: Int): List<MessageEntity> =
        messageDao.getAllMessagesFlowPage(limit, offset)

    fun getUnreadMessagesCount(userId: String): Flow<Int> = messageDao.getUnreadMessagesCountForUser(userId)

    fun getUnreadMessagesCountForProblem(problemId: String, userId: String): Flow<Int> =
        messageDao.getUnreadMessagesCountForProblem(problemId, userId)

    suspend fun markMessagesAsReadForProblem(problemId: String, userId: String) {
        messageDao.markMessagesAsReadForProblem(problemId, userId)
        FirebaseSyncManager.syncMessagesMarkRead(problemId, userId)
    }

    suspend fun sendMessage(
        problemId: String,
        senderId: String,
        receiverId: String,
        senderName: String,
        content: String,
        fileUrl: String? = null,
        fileName: String? = null,
        fileType: String? = null,
        isDirectContractProposal: Boolean = false,
        directContractBudget: Double? = null,
        directContractDuration: String? = null
    ): MessageEntity {
        val msg = MessageEntity(
            id = "MSG_${UUID.randomUUID().toString().take(8)}",
            problemId = problemId,
            senderId = senderId,
            receiverId = receiverId,
            senderName = senderName,
            content = content.trim(),
            timestamp = System.currentTimeMillis(),
            isRead = false,
            fileUrl = fileUrl,
            fileName = fileName,
            fileType = fileType,
            isDirectContractProposal = isDirectContractProposal,
            directContractBudget = directContractBudget,
            directContractDuration = directContractDuration
        )
        messageDao.insertMessage(msg)
        FirebaseSyncManager.syncMessage(msg)
        val prob = problemDao.getProblemById(problemId)
        if (prob != null) {
            val updatedProb = prob.copy(lastActivityAt = msg.timestamp)
            problemDao.updateProblem(updatedProb)
            FirebaseSyncManager.syncProblem(updatedProb)
        }
        return msg
    }

    fun setTypingStatus(problemId: String, userId: String, isTyping: Boolean) {
        FirebaseSyncManager.setTypingStatus(problemId, userId, isTyping)
    }

    val typingStatusMap = FirebaseSyncManager.typingStatusMap

    suspend fun adminDeleteMessage(messageId: String) {
        messageDao.deleteMessage(messageId)
        FirebaseSyncManager.deleteFromCloud("messages", messageId)
        logAdminAction(
            actionType = "DELETE_MESSAGE",
            targetId = messageId,
            targetName = "মেসেজ ($messageId)",
            details = "অ্যাডমিন কর্তৃক মেসেজ মুছে ফেলা হয়েছে"
        )
    }

    // ---------------- RATINGS ----------------

    fun getAllRatings(): Flow<List<RatingEntity>> = ratingDao.getAllRatings()
    suspend fun getAllRatingsPage(limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getAllRatingsPage(limit, offset)

    fun getRatingsForSolver(solverId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsForSolver(solverId)
    suspend fun getRatingsForSolverPage(solverId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getRatingsForSolverPage(solverId, limit, offset)

    fun getRatingsByUserId(userId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsByUserId(userId)
    suspend fun getRatingsByUserIdPage(userId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getRatingsByUserIdPage(userId, limit, offset)

    fun getRatingsReceivedBySolver(solverId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsReceivedBySolver(solverId)
    suspend fun getRatingsReceivedBySolverPage(solverId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getRatingsReceivedBySolverPage(solverId, limit, offset)

    fun getRatingsReceivedByUser(userId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsReceivedByUser(userId)
    suspend fun getRatingsReceivedByUserPage(userId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getRatingsReceivedByUserPage(userId, limit, offset)

    fun getRatingsGivenByUser(userId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsGivenByUser(userId)
    suspend fun getRatingsGivenByUserPage(userId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getRatingsGivenByUserPage(userId, limit, offset)

    fun getRatingsGivenBySolver(solverId: String): Flow<List<RatingEntity>> = ratingDao.getRatingsGivenBySolver(solverId)
    suspend fun getRatingsGivenBySolverPage(solverId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getRatingsGivenBySolverPage(solverId, limit, offset)

    fun getAllRatingsReceivedByPerson(personId: String): Flow<List<RatingEntity>> = ratingDao.getAllRatingsReceivedByPerson(personId)
    suspend fun getAllRatingsReceivedByPersonPage(personId: String, limit: Int, offset: Int): List<RatingEntity> =
        ratingDao.getAllRatingsReceivedByPersonPage(personId, limit, offset)

    suspend fun adminDeleteRating(ratingId: String) {
        ratingDao.deleteRating(ratingId)
        FirebaseSyncManager.deleteFromCloud("ratings", ratingId)
        logAdminAction(
            actionType = "DELETE_RATING",
            targetId = ratingId,
            targetName = "রিভিউ ($ratingId)",
            details = "অ্যাডমিন কর্তৃক রিভিউ মুছে ফেলা হয়েছে"
        )
    }

    suspend fun submitUserRatingForSolver(problem: ProblemEntity, stars: Int, comment: String) {
        val solverId = problem.acceptedSolverId ?: return
        val solverName = problem.acceptedSolverName ?: "সমাধানকারী"

        // Duplicate আটকাতে: এই problem-এ এই দিক থেকে আগে থেকেই রেটিং আছে কিনা চেক করো
        val existing = ratingDao.getRatingsForSolver(solverId).firstOrNull()
            ?.any { it.problemId == problem.id && it.raterRole == "USER" } ?: false
        if (existing) return

        val now = System.currentTimeMillis()
        val rating = RatingEntity(
            id = "RATING_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            userName = problem.userName,
            solverId = solverId,
            solverName = solverName,
            stars = stars,
            comment = comment.trim(),
            createdAt = now,
            raterRole = "USER"
        )
        ratingDao.insertRating(rating)
        FirebaseSyncManager.syncRating(rating)

        val prob = problemDao.getProblemById(problem.id)
        if (prob != null) {
            val updatedProb = prob.copy(lastActivityAt = now)
            problemDao.updateProblem(updatedProb)
            FirebaseSyncManager.syncProblem(updatedProb)
        }

        val fiveStarScore = platformSettingDao.getSetting("rep_score_rating_5_star")?.toDoubleOrNull() ?: 1.5
        val fourStarScore = platformSettingDao.getSetting("rep_score_rating_4_star")?.toDoubleOrNull() ?: 0.5
        val badRatingPenalty = platformSettingDao.getSetting("rep_penalty_rating_bad")?.toDoubleOrNull() ?: 1.0

        if (stars >= 4) {
            val starBonus = if (stars == 5) fiveStarScore else fourStarScore
            val ratingCap = platformSettingDao.getSetting("rep_cap_daily_rating")?.toDoubleOrNull() ?: 2.0
            applyCappedPerEventReputation(
                userId = solverId,
                eventType = "RATING_BONUS",
                defaultRawScore = starBonus,
                customScore = starBonus,
                defaultDailyCap = ratingCap,
                problemId = problem.id,
                note = "${stars} স্টার রেটিং পেয়েছেন"
            )
        } else {
            applyReputationChange(solverId, "RATING_PENALTY", -badRatingPenalty, problem.id, "${stars} স্টার রেটিং (নেতিবাচক রেটিং)")
        }
    }

    suspend fun submitSolverRatingForUser(problem: ProblemEntity, stars: Int, comment: String) {
        val solverId = problem.acceptedSolverId ?: return
        val solver = userDao.getUserById(solverId) ?: return

        // Duplicate আটকাতে: এই problem-এ এই দিক থেকে আগে থেকেই রেটিং আছে কিনা চেক করো
        val existing = ratingDao.getRatingsForSolver(solverId).firstOrNull()
            ?.any { it.problemId == problem.id && it.raterRole == "SOLVER" } ?: false
        if (existing) return

        val now = System.currentTimeMillis()
        val rating = RatingEntity(
            id = "RATING_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            userName = problem.userName,
            solverId = solverId,
            solverName = solver.name,
            stars = stars,
            comment = comment,
            raterRole = "SOLVER"
        )
        ratingDao.insertRating(rating)
        FirebaseSyncManager.syncRating(rating)

        val prob = problemDao.getProblemById(problem.id)
        if (prob != null) {
            val updatedProb = prob.copy(lastActivityAt = now)
            problemDao.updateProblem(updatedProb)
            FirebaseSyncManager.syncProblem(updatedProb)
        }
    }

    // ---------------- NOTIFICATIONS ----------------

    fun getNotificationsForUser(userId: String): Flow<List<NotificationEntity>> = notificationDao.getNotificationsForUser(userId)
    suspend fun getNotificationsForUserPage(userId: String, limit: Int, offset: Int, now: Long = System.currentTimeMillis()): List<NotificationEntity> =
        notificationDao.getNotificationsForUserPage(userId, limit, offset, now)

    fun getAllNotifications(): Flow<List<NotificationEntity>> = notificationDao.getAllNotificationsFlow()
    suspend fun getAllNotificationsFlowPage(limit: Int, offset: Int): List<NotificationEntity> =
        notificationDao.getAllNotificationsFlowPage(limit, offset)

    fun getUnreadNotificationCount(userId: String): Flow<Int> = notificationDao.getUnreadCount(userId)

    fun getUnreadProblemNotificationCount(userId: String): Flow<Int> = notificationDao.getUnreadProblemNotificationsFlow(userId)

    suspend fun getUnreadCountForUser(userId: String): Int = notificationDao.getUnreadCountForUser(userId)

    suspend fun markAllNotificationsAsRead(userId: String) {
        notificationDao.markAllAsRead(userId)
        FirebaseSyncManager.syncNotificationsMarkAllRead(userId)
    }

    suspend fun markNotificationAsRead(notificationId: String) {
        notificationDao.markAsRead(notificationId)
        FirebaseSyncManager.syncNotificationMarkRead(notificationId)
    }

    suspend fun sendManualNotification(
        targetRole: String, // "ALL", "USER", "SOLVER"
        title: String,
        message: String,
        targetType: String = "general",
        scheduledFor: Long? = null
    ): Int {
        val users = when (targetRole.uppercase()) {
            "USER" -> userDao.getUsersByRole("USER")
            "SOLVER" -> userDao.getUsersByRole("SOLVER")
            else -> userDao.getAllUsersList()
        }
        if (users.isEmpty()) return 0

        val timestamp = System.currentTimeMillis()
        val notifs = users.map { u ->
            NotificationEntity(
                id = "NOTIF_ADMIN_${UUID.randomUUID().toString().take(8)}",
                userId = u.id,
                title = title.trim(),
                message = message.trim(),
                timestamp = timestamp,
                isRead = false,
                targetType = targetType,
                targetId = null,
                relatedProblemId = null,
                scheduledFor = scheduledFor
            )
        }
        notificationDao.insertNotifications(notifs)
        notifs.forEach { FirebaseSyncManager.syncNotification(it) }
        logAdminAction(
            actionType = "SEND_NOTIFICATION",
            targetId = targetRole,
            targetName = "টার্গেট: $targetRole",
            details = "শিরোনাম: $title (${notifs.size} জনকে পাঠানো হয়েছে${if (scheduledFor != null) ", শিডিউল করা" else ""})"
        )
        return notifs.size
    }

    suspend fun deleteScheduledNotification(title: String, scheduledFor: Long?, timestamp: Long) {
        if (scheduledFor != null) {
            notificationDao.deleteScheduledNotificationGroup(title.trim(), scheduledFor)
        } else {
            notificationDao.deleteNotificationGroup(title.trim(), timestamp)
        }
        FirebaseSyncManager.deleteMatchingFromCloud("notifications", "title", title.trim())
        logAdminAction(
            actionType = "DELETE_NOTIFICATION",
            targetId = title,
            targetName = title,
            details = "বিজ্ঞপ্তি মুছে ফেলা/বাতিল করা হয়েছে"
        )
    }

    suspend fun deleteNotificationGroup(title: String, timestamp: Long) {
        notificationDao.deleteNotificationGroup(title.trim(), timestamp)
        FirebaseSyncManager.deleteMatchingFromCloud("notifications", "title", title.trim())
        logAdminAction(
            actionType = "DELETE_NOTIFICATION",
            targetId = title,
            targetName = title,
            details = "বিজ্ঞপ্তি মুছে ফেলা হয়েছে"
        )
    }

    // ---------------- KYC ----------------

    suspend fun submitKyc(
        user: UserEntity,
        firstName: String,
        lastName: String,
        address: String,
        documentType: String,
        documentNumber: String,
        docFrontUri: String,
        docBackUri: String,
        selfieUri: String
    ) {
        val updated = user.copy(
            kycFirstName = firstName.trim(),
            kycLastName = lastName.trim(),
            kycAddress = address.trim(),
            kycDocumentType = documentType.trim(),
            kycDocumentNumber = documentNumber.trim(),
            kycDocumentFrontImage = docFrontUri,
            kycDocumentBackImage = docBackUri,
            kycSelfieImage = selfieUri,
            kycStatus = "pending",
            isKycVerified = false, // Critical Rule 10.2: NEVER auto-verify!
            kycSubmissionDate = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = user.id,
                title = "KYC আবেদন গৃহীত হয়েছে",
                message = "আপনার KYC ভেরিফিকেশন আবেদন অ্যাডমিন পর্যালোচনার জন্য জমা হয়েছে। শীঘ্রই স্ট্যাটাস জানানো হবে।",
                targetType = "kyc",
                targetId = user.id
            )
        )
    }

    suspend fun adminApproveKyc(userId: String) {
        val user = userDao.getUserById(userId) ?: return
        val wasAlreadyVerified = user.isKycVerified
        val updated = user.copy(
            isKycVerified = true,
            kycStatus = "verified",
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            title = "KYC ভেরিফিকেশন সফল! ✅",
            message = "অভিনন্দন! আপনার KYC আবেদন অনুমোদিত হয়েছে এবং আপনার প্রোফাইল ভেরিফাইড হয়েছে। এখন সব পোস্টে বিড করতে পারবেন।",
            targetType = "kyc",
            targetId = userId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        if (!wasAlreadyVerified) {
            val kycBonus = platformSettingDao.getSetting("rep_score_kyc_verified")?.toDoubleOrNull() ?: 5.0
            applyReputationChange(userId, "KYC_VERIFIED", kycBonus, null, "KYC ভেরিফাই সম্পন্ন")
            
            // Trigger 100% profile completed event if all fields are filled
            if (user.name.isNotBlank() && user.phone.isNotBlank() && user.address.isNotBlank() && !user.profileImageUri.isNullOrBlank()) {
                triggerDynamicReputationEvent(
                    userId = userId,
                    eventType = "PROFILE_COMPLETED_100",
                    problemId = null,
                    defaultScore = 2.0,
                    defaultCap = 2.0,
                    isPositive = true,
                    customNote = "প্রোফাইল শতভাগ সম্পূর্ণকরণ বোনাস"
                )
            }
        }

        logAdminAction(
            actionType = "APPROVE_KYC",
            targetId = userId,
            targetName = user.name,
            details = "KYC অনুমোদন করা হয়েছে এবং একাউন্ট ভেরিফাই করা হয়েছে"
        )
    }

    suspend fun adminRejectKyc(userId: String, reason: String) {
        val user = userDao.getUserById(userId) ?: return
        val updated = user.copy(
            isKycVerified = false,
            kycStatus = "rejected",
            kycRejectReason = reason,
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            title = "KYC আবেদন বাতিল হয়েছে",
            message = "আপনার KYC আবেদন বাতিল হয়েছে। কারণ: $reason। অনুগ্রহ করে পুনরায় সঠিক তথ্য ও ছবি জমা দিন।",
            targetType = "kyc",
            targetId = userId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        logAdminAction(
            actionType = "REJECT_KYC",
            targetId = userId,
            targetName = user.name,
            details = "বাতিলের কারণ: $reason"
        )
    }

    suspend fun adminRevokeKyc(userId: String, reason: String) {
        val user = userDao.getUserById(userId) ?: return
        userDao.revokeKyc(userId, reason, System.currentTimeMillis())
        val updated = userDao.getUserById(userId)
        if (updated != null) {
            FirebaseSyncManager.syncUser(updated)
        }

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            title = "KYC ভেরিফিকেশন প্রত্যাহার করা হয়েছে",
            message = "আপনার KYC ভেরিফিকেশন প্রত্যাহার করা হয়েছে। কারণ: $reason",
            targetType = "kyc",
            targetId = userId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        logAdminAction(
            actionType = "REVOKE_KYC",
            targetId = userId,
            targetName = user.name,
            details = "ভেরিফিকেশন প্রত্যাহার: $reason"
        )
    }

    suspend fun adminUpdateKycInfo(
        userId: String,
        docNumber: String,
        firstName: String,
        lastName: String,
        address: String
    ) {
        val user = userDao.getUserById(userId) ?: return
        userDao.updateKycInfo(userId, docNumber, firstName, lastName, address)
        val updated = userDao.getUserById(userId)
        if (updated != null) {
            FirebaseSyncManager.syncUser(updated)
        }

        logAdminAction(
            actionType = "UPDATE_KYC_INFO",
            targetId = userId,
            targetName = user.name,
            details = "ডকুমেন্ট: $docNumber, নাম: $firstName $lastName, ঠিকানা: $address"
        )
    }

    suspend fun adminResetKycToPending(userId: String) {
        val user = userDao.getUserById(userId) ?: return
        userDao.resetKycToPending(userId, System.currentTimeMillis())
        val updated = userDao.getUserById(userId)
        if (updated != null) {
            FirebaseSyncManager.syncUser(updated)
        }

        logAdminAction(
            actionType = "RESET_KYC_PENDING",
            targetId = userId,
            targetName = user.name,
            details = "আবেদন পুনরায় বিবেচনা করতে পেন্ডিং তালিকায় নেওয়া হয়েছে"
        )
    }

    // ---------------- WITHDRAWALS ----------------

    fun getWithdrawalsForSolver(solverId: String): Flow<List<WithdrawalEntity>> = withdrawalDao.getWithdrawalsForSolver(solverId)
    suspend fun getWithdrawalsForSolverPage(solverId: String, limit: Int, offset: Int): List<WithdrawalEntity> =
        withdrawalDao.getWithdrawalsForSolverPage(solverId, limit, offset)

    fun getAllWithdrawals(): Flow<List<WithdrawalEntity>> = withdrawalDao.getAllWithdrawals()
    suspend fun getAllWithdrawalsPage(limit: Int, offset: Int): List<WithdrawalEntity> =
        withdrawalDao.getAllWithdrawalsPage(limit, offset)

    suspend fun requestWithdrawal(
        solver: UserEntity,
        amount: Double,
        method: String,
        accountNumber: String,
        bankName: String?,
        branchName: String?,
        accountHolderName: String?
    ): Result<WithdrawalEntity> {
        val minWithdrawal = platformSettingDao.getSetting("min_withdrawal")?.toDoubleOrNull() ?: 100.0
        if (amount < minWithdrawal) {
            return Result.failure(Exception("সর্বনিম্ন উত্তোলনের পরিমাণ ৳${DistanceUtil.toBengaliDigits(minWithdrawal.toInt().toString())}।"))
        }
        if (amount > solver.balance) {
            return Result.failure(Exception("আপনার অ্যাকাউন্টে পর্যাপ্ত ব্যালেন্স নেই। বর্তমান ব্যালেন্স: ৳${DistanceUtil.toBengaliDigits(solver.balance.toInt().toString())}"))
        }

        val withdrawId = "WID-${UUID.randomUUID().toString().replace("-", "").take(8).uppercase()}"
        val withdrawal = WithdrawalEntity(
            id = withdrawId,
            solverId = solver.id,
            solverName = solver.name,
            amount = amount,
            method = method,
            accountNumber = accountNumber,
            bankName = bankName,
            branchName = branchName,
            accountHolderName = accountHolderName,
            status = "PENDING",
            createdAt = System.currentTimeMillis()
        )
        withdrawalDao.insertWithdrawal(withdrawal)
        FirebaseSyncManager.syncWithdrawal(withdrawal)

        // Deduct balance
        FirebaseSyncManager.incrementUserBalance(solver.id, -amount)
        userDao.deductBalance(solver.id, amount)
        val freshSolver = userDao.getUserById(solver.id)
        if (freshSolver != null) {
            FirebaseSyncManager.syncUser(freshSolver)
        }

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = solver.id,
                title = "উইথড্র রিকোয়েস্ট জমা হয়েছে",
                message = "৳${DistanceUtil.toBengaliDigits(amount.toInt().toString())} উত্তোলনের আবেদন জমা হয়েছে ($method: $accountNumber, উইথড্র আইডি: $withdrawId)। অ্যাডমিন অনুমোদন সাপেক্ষে টাকা পাঠানো হবে।",
                targetType = "balance",
                targetId = solver.id
            )
        )

        return Result.success(withdrawal)
    }

    suspend fun updateWithdrawalStatus(withdrawal: WithdrawalEntity, status: String, trxId: String? = null) {
        val updated = if (status == "REJECTED") {
            withdrawal.copy(status = status, rejectionReason = trxId)
        } else {
            withdrawal.copy(status = status, trxId = trxId)
        }
        withdrawalDao.updateWithdrawal(updated)
        FirebaseSyncManager.syncWithdrawal(updated)

        if (status == "COMPLETED") {
            val ratePer100 = platformSettingDao.getSetting("rep_rate_withdrawal_per_100")?.toDoubleOrNull() ?: 0.1
            val withdrawalScore = (withdrawal.amount / 100.0) * ratePer100
            val withdrawalCap = platformSettingDao.getSetting("rep_cap_daily_withdrawal")?.toDoubleOrNull() ?: 2.0
            applyCappedPerEventReputation(
                userId = withdrawal.solverId,
                eventType = "WITHDRAWAL_COMPLETED",
                defaultRawScore = withdrawalScore,
                customScore = withdrawalScore,
                defaultDailyCap = withdrawalCap,
                problemId = null,
                note = "সফলভাবে উইথড্র সম্পন্ন করেছেন (৳${DistanceUtil.toBengaliDigits(withdrawal.amount.toInt().toString())})"
            )
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = withdrawal.solverId,
                    title = "টাকা পাঠানো সম্পন্ন! ৳${DistanceUtil.toBengaliDigits(withdrawal.amount.toInt().toString())} 💸",
                    message = "আপনার ৳${DistanceUtil.toBengaliDigits(withdrawal.amount.toInt().toString())} উত্তোলনের পেমেন্ট (${withdrawal.method}) সম্পন্ন হয়েছে। TrxID: ${trxId ?: "N/A"}",
                    targetType = "balance",
                    targetId = withdrawal.solverId
                )
            )
        } else if (status == "REJECTED") {
            // Refund balance
            FirebaseSyncManager.incrementUserBalance(withdrawal.solverId, withdrawal.amount)
            userDao.addBalance(withdrawal.solverId, withdrawal.amount)
            val freshSolver = userDao.getUserById(withdrawal.solverId)
            if (freshSolver != null) {
                FirebaseSyncManager.syncUser(freshSolver)
            }
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = withdrawal.solverId,
                    title = "উইথড্র আবেদন বাতিল ও ব্যালেন্স রিফান্ড",
                    message = "আপনার ৳${DistanceUtil.toBengaliDigits(withdrawal.amount.toInt().toString())} উত্তোলনের আবেদন বাতিল করা হয়েছে এবং অর্থ আপনার ব্যালেন্সে ফিরিয়ে দেওয়া হয়েছে।" +
                        (if (!trxId.isNullOrBlank()) " কারণ: $trxId" else ""),
                    targetType = "balance",
                    targetId = withdrawal.solverId
                )
            )
        }

        logAdminAction(
            actionType = "UPDATE_WITHDRAWAL_STATUS",
            targetId = withdrawal.id,
            targetName = withdrawal.solverName,
            details = "স্ট্যাটাস: $status, পরিমাণ: ৳${withdrawal.amount.toInt()}, মেথড: ${withdrawal.method}${if (trxId != null) (if (status == "REJECTED") ", কারণ: $trxId" else ", TrxID: $trxId") else ""}"
        )
    }

    suspend fun adminUpdateWithdrawalTrxId(withdrawalId: String, newTrxId: String) {
        val existing = withdrawalDao.getWithdrawalById(withdrawalId) ?: return
        val updated = existing.copy(trxId = newTrxId)
        withdrawalDao.updateWithdrawal(updated)
        FirebaseSyncManager.syncWithdrawal(updated)
        logAdminAction(
            actionType = "UPDATE_WITHDRAWAL_TRX_ID",
            targetId = updated.id,
            targetName = updated.solverName,
            details = "TrxID পরিবর্তিত: $newTrxId"
        )
    }

    suspend fun adminReopenWithdrawal(withdrawal: WithdrawalEntity) {
        if (withdrawal.status == "REJECTED") {
            val solver = userDao.getUserById(withdrawal.solverId)
            if (solver != null && solver.balance >= withdrawal.amount) {
                FirebaseSyncManager.incrementUserBalance(withdrawal.solverId, -withdrawal.amount)
                userDao.deductBalance(withdrawal.solverId, withdrawal.amount)
                val freshSolver = userDao.getUserById(withdrawal.solverId)
                if (freshSolver != null) {
                    FirebaseSyncManager.syncUser(freshSolver)
                }
            }
        }
        val updated = withdrawal.copy(status = "PENDING", rejectionReason = null)
        withdrawalDao.updateWithdrawal(updated)
        FirebaseSyncManager.syncWithdrawal(updated)
        logAdminAction(
            actionType = "REOPEN_WITHDRAWAL",
            targetId = updated.id,
            targetName = updated.solverName,
            details = "উইথড্র স্ট্যাটাস পুনরায় PENDING এ পরিবর্তন করা হয়েছে"
        )
    }

    // ---------------- TRANSACTIONS & SETTINGS ----------------

    fun getAllTransactions(): Flow<List<TransactionEntity>> = transactionDao.getAllTransactions()
    suspend fun getAllTransactionsPage(limit: Int, offset: Int): List<TransactionEntity> =
        transactionDao.getAllTransactionsPage(limit, offset)

    fun getTransactionsForUser(userId: String): Flow<List<TransactionEntity>> = transactionDao.getTransactionsForUser(userId)
    suspend fun getTransactionsForUserPage(userId: String, limit: Int, offset: Int): List<TransactionEntity> =
        transactionDao.getTransactionsForUserPage(userId, limit, offset)

    fun getTransactionsForSolver(solverId: String): Flow<List<TransactionEntity>> = transactionDao.getTransactionsForSolver(solverId)
    suspend fun getTransactionsForSolverPage(solverId: String, limit: Int, offset: Int): List<TransactionEntity> =
        transactionDao.getTransactionsForSolverPage(solverId, limit, offset)

    fun getEscrowsForUser(userId: String): Flow<List<EscrowEntity>> = escrowDao.getEscrowsForUser(userId)

    fun getEscrowsForSolver(solverId: String): Flow<List<EscrowEntity>> = escrowDao.getEscrowsForSolver(solverId)

    fun getAllEscrows(): Flow<List<EscrowEntity>> = escrowDao.getAllEscrows()

    fun getEscrowByProblemIdFlow(problemId: String): Flow<EscrowEntity?> = escrowDao.getEscrowByProblemIdFlow(problemId)

    fun getAllSettings(): Flow<List<PlatformSettingEntity>> = platformSettingDao.getAllSettings()

    suspend fun updateSetting(key: String, value: String) {
        val entity = PlatformSettingEntity(key, value)
        platformSettingDao.insertSetting(entity)
        FirebaseSyncManager.syncPlatformSetting(entity)
        logAdminAction(
            actionType = "UPDATE_SETTING",
            targetId = key,
            targetName = key,
            details = "মান পরিবর্তন: $value"
        )
    }

    suspend fun updatePlatformSetting(key: String, value: String) {
        val entity = PlatformSettingEntity(key, value)
        platformSettingDao.insertSetting(entity)
        FirebaseSyncManager.syncPlatformSetting(entity)
        logAdminAction(
            actionType = "UPDATE_SETTING",
            targetId = key,
            targetName = key,
            details = "মান পরিবর্তন: $value"
        )
    }

    suspend fun deleteUser(userId: String) {
        val user = userDao.getUserById(userId)
        userDao.deleteUser(userId)
        FirebaseSyncManager.deleteFromCloud("users", userId)
        logAdminAction(
            actionType = "DELETE_USER",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = "ইউজার অ্যাকাউন্ট স্থায়ীভাবে ডিলিট করা হয়েছে"
        )
    }

    suspend fun adminSetBanned(userId: String, banned: Boolean) {
        val now = System.currentTimeMillis()
        userDao.setBannedStatus(userId, banned, now)
        val user = userDao.getUserById(userId)
        if (user != null) {
            FirebaseSyncManager.syncUser(user)
            if (banned) {
                val banPenalty = platformSettingDao.getSetting("rep_penalty_banned")?.toDoubleOrNull() ?: 25.0
                applyReputationChange(userId, "ADMIN_BANNED", -banPenalty, null, "অ্যাডমিন কর্তৃক অ্যাকাউন্ট ব্যান হওয়ায় রেপুটেশন হ্রাস")
            }
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = if (banned) "অ্যাকাউন্ট স্থগিত (Banned) করা হয়েছে" else "অ্যাকাউন্ট সক্রিয় করা হয়েছে",
                message = if (banned) "আপনার অ্যাকাউন্টটি অ্যাডমিন কর্তৃক সাময়িকভাবে স্থগিত (Banned) করা হয়েছে।" else "আপনার অ্যাকাউন্টের স্থগিতাদেশ তুলে নেওয়া হয়েছে।",
                targetType = "role",
                targetId = userId
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }
        logAdminAction(
            actionType = if (banned) "BAN_USER" else "UNBAN_USER",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = if (banned) "ব্যবহারকারীকে ব্যান করা হয়েছে" else "ব্যবহারকারীর ব্যান প্রত্যাহার করা হয়েছে"
        )
    }

    suspend fun adminSetRestricted(userId: String, restricted: Boolean) {
        val now = System.currentTimeMillis()
        userDao.setRestrictedStatus(userId, restricted, now)
        val user = userDao.getUserById(userId)
        if (user != null) {
            FirebaseSyncManager.syncUser(user)
            if (restricted) {
                val restrictPenalty = platformSettingDao.getSetting("rep_penalty_restricted")?.toDoubleOrNull() ?: 10.0
                applyReputationChange(userId, "ADMIN_RESTRICTED", -restrictPenalty, null, "অ্যাডমিন কর্তৃক অ্যাকাউন্ট সীমাবদ্ধ (Restricted) হওয়ায় রেপুটেশন হ্রাস")
            }
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = if (restricted) "অ্যাকাউন্ট সীমাবদ্ধ (Restricted) করা হয়েছে" else "অ্যাকাউন্টের সীমাবদ্ধতা তুলে নেওয়া হয়েছে",
                message = if (restricted) "আপনার অ্যাকাউন্টটিতে রেস্ট্রিকশন দেওয়া হয়েছে। কিছু ফিচার সীমিত থাকতে পারে।" else "আপনার অ্যাকাউন্টের সীমাবদ্ধতা সফলভাবে প্রত্যাহার করা হয়েছে।",
                targetType = "role",
                targetId = userId
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }
        logAdminAction(
            actionType = if (restricted) "RESTRICT_USER" else "UNRESTRICT_USER",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = if (restricted) "ব্যবহারকারীকে সীমাবদ্ধ (Restricted) করা হয়েছে" else "সীমাবদ্ধতা প্রত্যাহার করা হয়েছে"
        )
    }

    suspend fun adminSetVerifiedBadge(userId: String, verified: Boolean) {
        userDao.setVerifiedBadge(userId, verified)
        val user = userDao.getUserById(userId)
        if (user != null) {
            FirebaseSyncManager.syncUser(user)
            if (verified) {
                triggerDynamicReputationEvent(
                    userId = userId,
                    eventType = "BADGE_EXPERT_VERIFIED",
                    problemId = null,
                    defaultScore = 3.0,
                    defaultCap = 3.0,
                    isPositive = true,
                    customNote = "ভেরিফাইড এক্সপার্ট ব্যাজ অর্জন"
                )
            }
        }
        logAdminAction(
            actionType = if (verified) "ADD_VERIFIED_BADGE" else "REMOVE_VERIFIED_BADGE",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = if (verified) "ভেরিফাইড ব্লু ব্যাজ প্রদান করা হয়েছে" else "ভেরিফাইড ব্যাজ অপসারণ করা হয়েছে"
        )
    }

    suspend fun adminAdjustBalance(userId: String, amount: Double, isAddition: Boolean, reason: String) {
        val now = System.currentTimeMillis()
        FirebaseSyncManager.incrementUserBalance(userId, if (isAddition) amount else -amount)
        if (isAddition) {
            userDao.addBalance(userId, amount, now)
        } else {
            userDao.deductBalance(userId, amount, now)
        }
        val user = userDao.getUserById(userId)
        if (user != null) {
            FirebaseSyncManager.syncUser(user)
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = if (isAddition) "ব্যালেন্স যোগ করা হয়েছে ৳${amount.toInt()}" else "ব্যালেন্স কর্তন করা হয়েছে ৳${amount.toInt()}",
                message = "অ্যাডমিন কর্তৃক আপনার ব্যালেন্স ${if (isAddition) "যোগ" else "কর্তন"} করা হয়েছে। কারণ: $reason",
                targetType = "balance",
                targetId = userId
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }
        logAdminAction(
            actionType = if (isAddition) "ADD_BALANCE" else "DEDUCT_BALANCE",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = "${if (isAddition) "যোগ" else "কর্তন"}: ৳${amount.toInt()}, কারণ: $reason"
        )
    }

    suspend fun adminChangeRole(userId: String, newRole: String) {
        val user = userDao.getUserById(userId) ?: return
        val updated = user.copy(
            role = newRole,
            hasUserRole = user.hasUserRole || newRole == "USER",
            hasSolverRole = user.hasSolverRole || newRole == "SOLVER",
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)
        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            title = "অ্যাকাউন্ট রোল পরিবর্তন",
            message = "আপনার অ্যাকাউন্ট রোল পরিবর্তন করে '$newRole' করা হয়েছে।",
            targetType = "role",
            targetId = userId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)
        logAdminAction(
            actionType = "CHANGE_ROLE",
            targetId = userId,
            targetName = user.name,
            details = "নতুন রোল: $newRole"
        )
    }

    suspend fun adminResetUserPassword(userId: String, newPlainPassword: String) {
        val hashedPassword = PasswordHasher.hash(newPlainPassword)
        val now = System.currentTimeMillis()
        userDao.resetPassword(userId, hashedPassword, now)
        val user = userDao.getUserById(userId)
        if (user != null) {
            FirebaseSyncManager.syncUser(user)
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = userId,
                title = "পাসওয়ার্ড রিসেট করা হয়েছে 🔒",
                message = "অ্যাডমিন কর্তৃক আপনার অ্যাকাউন্টের পাসওয়ার্ড রিসেট করা হয়েছে।",
                targetType = "role",
                targetId = userId
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }
        logAdminAction(
            actionType = "RESET_PASSWORD",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = "নতুন পাসওয়ার্ড সেট করা হয়েছে"
        )
    }

    suspend fun adminAdjustReputation(userId: String, scoreChange: Double, note: String) {
        applyReputationChange(
            userId = userId,
            eventType = "ADMIN_ADJUSTMENT",
            scoreChange = scoreChange,
            problemId = null,
            note = note.ifBlank { "অ্যাডমিন কর্তৃক রেপুটেশন সমন্বয়" }
        )
        val user = userDao.getUserById(userId)
        logAdminAction(
            actionType = "ADJUST_REPUTATION",
            targetId = userId,
            targetName = user?.name ?: userId,
            details = "স্কোর পরিবর্তন: ${if (scoreChange >= 0) "+$scoreChange" else "$scoreChange"}, নোট: $note"
        )
    }

    suspend fun adminUpdateProblemStatus(problemId: String, status: String) {
        problemDao.adminUpdateStatus(problemId, status)
        val problem = problemDao.getProblemById(problemId)
        if (problem != null) {
            FirebaseSyncManager.syncProblem(problem)
            val notif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "সমস্যার স্ট্যাটাস আপডেট",
                message = "\"${problem.title}\" সমস্যার স্ট্যাটাস পরিবর্তন করে '$status' করা হয়েছে।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notif)
            FirebaseSyncManager.syncNotification(notif)
        }
        logAdminAction(
            actionType = "UPDATE_PROBLEM_STATUS",
            targetId = problemId,
            targetName = problem?.title ?: problemId,
            details = "নতুন স্ট্যাটাস: $status"
        )
    }

    suspend fun adminUpdateProblemBudget(problemId: String, minBudget: Double, maxBudget: Double) {
        problemDao.adminUpdateBudget(problemId, minBudget, maxBudget)
        val problem = problemDao.getProblemById(problemId)
        if (problem != null) {
            FirebaseSyncManager.syncProblem(problem)
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = problem.userId,
                    title = "বাজেট পরিবর্তন করা হয়েছে",
                    message = "\"${problem.title}\" সমস্যার বাজেট ৳${minBudget.toInt()} - ৳${maxBudget.toInt()} হিসেবে পুনর্নির্ধারণ করা হয়েছে।",
                    targetType = "problem",
                    targetId = problem.id,
                    relatedProblemId = problem.id
                )
            )
        }
        logAdminAction(
            actionType = "UPDATE_PROBLEM_BUDGET",
            targetId = problemId,
            targetName = problem?.title ?: problemId,
            details = "বাজেট: ৳${minBudget.toInt()} - ৳${maxBudget.toInt()}"
        )
    }

    suspend fun adminReassignSolver(problemId: String, solverId: String, solverName: String) {
        problemDao.adminReassignSolver(problemId, solverId, solverName)
        val problem = problemDao.getProblemById(problemId)
        if (problem != null) {
            FirebaseSyncManager.syncProblem(problem)
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = solverId,
                    title = "নতুন সমস্যা অ্যাসাইন করা হয়েছে",
                    message = "অ্যাডমিন কর্তৃক আপনাকে \"${problem.title}\" সমস্যার দায়িত্ব দেওয়া হয়েছে।",
                    targetType = "problem",
                    targetId = problem.id,
                    relatedProblemId = problem.id
                )
            )
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = problem.userId,
                    title = "সমাধানকারী পরিবর্তন করা হয়েছে",
                    message = "আপনার সমস্যা \"${problem.title}\"-এ সমাধানকারী হিসেবে $solverName-কে নির্ধারণ করা হয়েছে।",
                    targetType = "problem",
                    targetId = problem.id,
                    relatedProblemId = problem.id
                )
            )
        }
        logAdminAction(
            actionType = "REASSIGN_SOLVER",
            targetId = problemId,
            targetName = problem?.title ?: problemId,
            details = "নতুন সমাধানকারী: $solverName ($solverId)"
        )
    }

    suspend fun adminRejectBid(bidId: String) {
        bidDao.adminRejectBid(bidId)
        val bid = bidDao.getBidById(bidId)
        if (bid != null) {
            FirebaseSyncManager.syncBid(bid.copy(status = "REJECTED"))
            notificationDao.insertNotification(
                NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = bid.solverId,
                    title = "বিড বাতিল (Rejected) করা হয়েছে",
                    message = "অ্যাডমিন কর্তৃক আপনার ৳${bid.amount.toInt()} মূল্যের বিডটি বাতিল করা হয়েছে।",
                    targetType = "bid",
                    targetId = bid.id,
                    relatedProblemId = bid.problemId
                )
            )
        }
        logAdminAction(
            actionType = "REJECT_BID",
            targetId = bidId,
            targetName = bid?.solverName ?: bidId,
            details = "বিড বাতিল করা হয়েছে (৳${bid?.amount?.toInt() ?: 0})"
        )
    }

    // ---------------- ESCROW ----------------

    suspend fun openEscrow(problem: ProblemEntity, bid: BidEntity): EscrowEntity {
        val escrow = EscrowEntity(
            id = "ESCROW_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            problemTitle = problem.title,
            userId = problem.userId,
            solverId = bid.solverId,
            baseAmount = bid.amount
        )
        escrowDao.insert(escrow)
        FirebaseSyncManager.syncEscrow(escrow)

        notificationDao.insertNotification(
            NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "Escrow-এ টাকা সুরক্ষিত হয়েছে 🔒",
                message = "${problem.title}-এর জন্য ৳${bid.amount.toInt()} Escrow-তে হোল্ড করা হয়েছে। কাজ সম্পন্ন হলে Solver-কে পরিশোধ করা হবে।",
                targetType = "escrow",
                targetId = escrow.id,
                relatedProblemId = problem.id
            )
        )
        return escrow
    }

    suspend fun addToEscrow(problemId: String, amount: Double) {
        escrowDao.addExtraAmount(problemId, amount)
        val updated = escrowDao.getByProblemId(problemId)
        if (updated != null) {
            FirebaseSyncManager.syncEscrow(updated)
        }
    }

    suspend fun releaseEscrow(problemId: String): EscrowEntity? {
        val escrow = escrowDao.getByProblemId(problemId) ?: return null
        val now = System.currentTimeMillis()
        escrowDao.updateStatus(problemId, "RELEASED", now)
        val updated = escrow.copy(status = "RELEASED", releasedAt = now)
        FirebaseSyncManager.syncEscrow(updated)
        return updated
    }

    suspend fun adminReleaseEscrow(escrow: EscrowEntity) {
        val now = System.currentTimeMillis()
        val totalGrossAmount = escrow.baseAmount + escrow.extraAmount
        val problem = problemDao.getProblemById(escrow.problemId)
        val dummyProblem = problem ?: ProblemEntity(
            id = escrow.problemId,
            userId = escrow.userId,
            userName = "",
            userPhone = "",
            userAddress = "",
            title = escrow.problemTitle,
            description = "",
            categoryId = "",
            categoryName = "",
            isPhysical = false,
            latitude = 0.0,
            longitude = 0.0,
            minBudget = escrow.baseAmount,
            maxBudget = escrow.baseAmount,
            urgency = "সাধারণ",
            acceptedAmount = escrow.baseAmount,
            appliedCommissionRate = platformSettingDao.getSetting("commission_percent")?.toDoubleOrNull() ?: 10.0
        )
        val breakdown = calculateCommissionBreakdown(
            problem = dummyProblem,
            solverId = escrow.solverId,
            baseAmount = escrow.baseAmount,
            extraAmount = escrow.extraAmount
        )
        val commissionAmount = breakdown.totalCommission
        val netPayout = breakdown.netAmount
        val activePlatformRate = if (totalGrossAmount > 0.0) (commissionAmount / totalGrossAmount) * 100.0 else 0.0

        escrowDao.releaseEscrow(escrow.id, now)
        FirebaseSyncManager.syncEscrow(escrow.copy(status = "RELEASED", releasedAt = now))

        FirebaseSyncManager.incrementUserBalance(escrow.solverId, netPayout)
        userDao.addBalance(escrow.solverId, netPayout, now)
        val freshSolver = userDao.getUserById(escrow.solverId)
        if (freshSolver != null) {
            FirebaseSyncManager.syncUser(freshSolver)
        }

        // Insert Transaction Record
        val trx = TransactionEntity(
            id = "TRX_${UUID.randomUUID().toString().take(8)}",
            problemId = escrow.problemId,
            problemTitle = escrow.problemTitle,
            userId = escrow.userId,
            solverId = escrow.solverId,
            grossAmount = totalGrossAmount,
            commissionPercent = activePlatformRate,
            commissionAmount = commissionAmount,
            netAmount = netPayout,
            timestamp = now,
            baseAmount = escrow.baseAmount,
            extraAmount = escrow.extraAmount,
            baseCommissionAmount = breakdown.baseCommission,
            extraCommissionAmount = breakdown.extraCommission,
            extraCommissionApplied = breakdown.extraCommissionApplied,
            wasFreeQuotaJob = breakdown.wasFreeQuotaJob
        )
        transactionDao.insertTransaction(trx)
        FirebaseSyncManager.syncTransaction(trx)

        val solverNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = escrow.solverId,
            title = "অ্যাডমিন কর্তৃক Escrow রিলিজ! ৳${netPayout.toInt()}",
            message = "${escrow.problemTitle}-এর Escrow থেকে প্ল্যাটফর্ম কমিশন (${DistanceUtil.toBengaliDigits(activePlatformRate.toInt().toString())}%) বাদে ৳${netPayout.toInt()} আপনার ব্যালেন্সে জমা করা হয়েছে।",
            targetType = "balance",
            targetId = escrow.solverId,
            relatedProblemId = escrow.problemId
        )
        notificationDao.insertNotification(solverNotif)
        FirebaseSyncManager.syncNotification(solverNotif)

        val userNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = escrow.userId,
            title = "Escrow পেমেন্ট প্রদান সম্পন্ন",
            message = "অ্যাডমিন প্যানেল থেকে ${escrow.problemTitle}-এর Escrow ৳${totalGrossAmount.toInt()} সমাধানকারীকে প্রদান করা হয়েছে (কমিশন কর্তনসহ)।",
            targetType = "escrow",
            targetId = escrow.id,
            relatedProblemId = escrow.problemId
        )
        notificationDao.insertNotification(userNotif)
        FirebaseSyncManager.syncNotification(userNotif)

        logAdminAction(
            actionType = "RELEASE_ESCROW",
            targetId = escrow.id,
            targetName = escrow.problemTitle,
            details = "মোট: ৳${totalGrossAmount.toInt()}, কমিশন: ৳${commissionAmount.toInt()}, পেআউট: ৳${netPayout.toInt()}"
        )
    }

    suspend fun adminRefundEscrow(escrow: EscrowEntity) {
        val now = System.currentTimeMillis()
        escrowDao.refundEscrow(escrow.id, now)
        FirebaseSyncManager.syncEscrow(escrow.copy(status = "REFUNDED", releasedAt = now))
        val totalAmount = escrow.baseAmount + escrow.extraAmount
        FirebaseSyncManager.incrementUserBalance(escrow.userId, totalAmount)
        userDao.addBalance(escrow.userId, totalAmount, now)
        val freshUser = userDao.getUserById(escrow.userId)
        if (freshUser != null) {
            FirebaseSyncManager.syncUser(freshUser)
        }

        // Record REFUND transaction for the user
        if (totalAmount > 0.0) {
            val refundTrx = TransactionEntity(
                id = "TRX_${UUID.randomUUID().toString().take(8)}",
                problemId = escrow.problemId,
                problemTitle = escrow.problemTitle,
                userId = escrow.userId,
                solverId = escrow.solverId,
                grossAmount = totalAmount,
                commissionPercent = 0.0,
                commissionAmount = 0.0,
                netAmount = totalAmount,
                timestamp = now,
                baseAmount = escrow.baseAmount,
                extraAmount = escrow.extraAmount,
                baseCommissionAmount = 0.0,
                extraCommissionAmount = 0.0,
                extraCommissionApplied = false,
                wasFreeQuotaJob = false,
                type = "REFUND"
            )
            transactionDao.insertTransaction(refundTrx)
            FirebaseSyncManager.syncTransaction(refundTrx)
        }

        // Reset problem to OPEN and clear accepted solver/bid details
        val problem = problemDao.getProblemById(escrow.problemId)
        if (problem != null) {
            val acceptedBidId = problem.acceptedBidId
            val updatedProblem = problem.copy(
                status = "OPEN",
                acceptedBidId = null,
                acceptedSolverId = null,
                acceptedSolverName = null,
                acceptedAmount = null,
                lastActivityAt = now
            )
            problemDao.updateProblem(updatedProblem)
            FirebaseSyncManager.syncProblem(updatedProblem)

            // Cancel the accepted bid if present
            val progressStep = problem?.calculateProgressStep() ?: 1
            if (!acceptedBidId.isNullOrBlank()) {
                val bid = bidDao.getBidById(acceptedBidId)
                if (bid != null && bid.status != "CANCELLED") {
                    val updatedBid = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
                    bidDao.updateBid(updatedBid)
                    FirebaseSyncManager.syncBid(updatedBid)
                }
            } else {
                val bids = bidDao.getBidsForProblemSync(escrow.problemId)
                bids.filter { it.solverId == escrow.solverId && it.status == "ACCEPTED" }.forEach { b ->
                    val updatedBid = b.copy(status = "CANCELLED", progressAtCancel = progressStep)
                    bidDao.updateBid(updatedBid)
                    FirebaseSyncManager.syncBid(updatedBid)
                }
            }
        }

        // Apply reputation penalty to solver for not completing / abandonment
        val cancelPenalty = platformSettingDao.getSetting("rep_penalty_job_cancelled")?.toDoubleOrNull() ?: 3.0
        applyReputationChange(
            userId = escrow.solverId,
            eventType = "JOB_CANCELLED_BY_SOLVER",
            scoreChange = -cancelPenalty,
            problemId = escrow.problemId,
            note = "কাজ অ্যাকসেপ্ট করার পর সলভার সাড়া দেননি, অ্যাডমিন কর্তৃক রিফান্ড"
        )

        val userNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = escrow.userId,
            title = "Escrow টাকা রিফান্ড সম্পন্ন! ৳${totalAmount.toInt()}",
            message = "${escrow.problemTitle}-এর Escrow থেকে ৳${totalAmount.toInt()} আপনার ওয়ালেটে ফেরত দেওয়া হয়েছে এবং সমস্যাটি পুনরায় OPEN করা হয়েছে।",
            targetType = "balance",
            targetId = escrow.userId,
            relatedProblemId = escrow.problemId
        )
        notificationDao.insertNotification(userNotif)
        FirebaseSyncManager.syncNotification(userNotif)

        val solverNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = escrow.solverId,
            title = "Escrow বাতিল ও রিফান্ড",
            message = "${escrow.problemTitle}-এর Escrow তহবিল গ্রাহককে রিফান্ড করা হয়েছে এবং কাজটি বাতিল করা হয়েছে।",
            targetType = "escrow",
            targetId = escrow.id,
            relatedProblemId = escrow.problemId
        )
        notificationDao.insertNotification(solverNotif)
        FirebaseSyncManager.syncNotification(solverNotif)

        logAdminAction(
            actionType = "REFUND_ESCROW",
            targetId = escrow.id,
            targetName = escrow.problemTitle,
            details = "মোট: ৳${totalAmount.toInt()} গ্রাহকের ব্যালেন্সে রিফান্ড করা হয়েছে, সমস্যা OPEN করা হয়েছে"
        )
    }

    fun getEscrowForProblem(problemId: String) = escrowDao.getEscrowByProblemIdFlow(problemId)
    fun getAllHeldEscrows() = escrowDao.getAllHeldEscrows()
    fun getAllReleasedEscrows() = escrowDao.getAllReleasedEscrows()
    fun getAllRefundedEscrows() = escrowDao.getAllRefundedEscrows()
    fun getTotalHeldEscrowAmount() = escrowDao.getTotalHeldAmount()
    fun getAllAdditionalCharges() = additionalChargeDao.getAllAdditionalCharges()
 
     // ---------------- ADDITIONAL CHARGES ----------------

    suspend fun requestAdditionalCharge(problem: ProblemEntity, solverId: String, reason: String, amount: Double) {
        val existingPending = additionalChargeDao.getPendingByProblemId(problem.id).firstOrNull() ?: emptyList()
        if (existingPending.any { it.solverId == solverId }) {
            throw IllegalStateException("ইতোমধ্যে একটি অতিরিক্ত বিলের অনুরোধ পর্যালোচনায় রয়েছে। ব্যবহারকারী সিদ্ধান্ত নিলে পুনরায় অনুরোধ করতে পারবেন।")
        }

        val now = System.currentTimeMillis()
        val charge = AdditionalChargeEntity(
            id = "EXTRA_${UUID.randomUUID().toString().take(8)}",
            problemId = problem.id,
            solverId = solverId,
            userId = problem.userId,
            reason = reason,
            amount = amount
        )
        additionalChargeDao.insert(charge)
        FirebaseSyncManager.syncAdditionalCharge(charge)

        val updatedProblem = problem.copy(lastActivityAt = now)
        problemDao.updateProblem(updatedProblem)
        FirebaseSyncManager.syncProblem(updatedProblem)

        val solverName = problem.acceptedSolverName ?: "সমাধানকারী"
        val formattedAmount = DistanceUtil.toBengaliDigits(amount.toInt().toString())

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "অতিরিক্ত বিল অনুরোধ",
            message = "${problem.title}-এর জন্য ৳$formattedAmount অতিরিক্ত বিল অনুরোধ করা হয়েছে। কারণ: $reason",
            targetType = "additional_charge",
            targetId = charge.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        // Post chat message notice
        sendMessage(
            problemId = problem.id,
            senderId = solverId,
            receiverId = problem.userId,
            senderName = solverName,
            content = "💰 আমি ৳$formattedAmount অতিরিক্ত বিলের অনুরোধ পাঠিয়েছি। কারণ: $reason"
        )
    }

    suspend fun respondToAdditionalCharge(charge: AdditionalChargeEntity, accept: Boolean) {
        val respondedAt = System.currentTimeMillis()
        val newStatus = if (accept) "ACCEPTED" else "REJECTED"
        additionalChargeDao.updateStatus(charge.id, newStatus, respondedAt)
        FirebaseSyncManager.syncAdditionalCharge(charge.copy(status = newStatus, respondedAt = respondedAt))

        val prob = problemDao.getProblemById(charge.problemId)
        if (prob != null) {
            val updatedProb = prob.copy(lastActivityAt = respondedAt)
            problemDao.updateProblem(updatedProb)
            FirebaseSyncManager.syncProblem(updatedProb)
        }

        if (accept) {
            val user = userDao.getUserById(charge.userId)
            val userBalance = user?.balance ?: 0.0
            val walletDeduction = if (userBalance > 0.0) minOf(userBalance, charge.amount) else 0.0
            if (walletDeduction > 0.0) {
                FirebaseSyncManager.incrementUserBalance(charge.userId, -walletDeduction)
                userDao.deductBalance(charge.userId, walletDeduction, respondedAt)
                val updatedUser = userDao.getUserById(charge.userId)
                if (updatedUser != null) {
                    FirebaseSyncManager.syncUser(updatedUser)
                }
            }
            addToEscrow(charge.problemId, charge.amount)
            applyCappedPerProblemReputation(
                userId = charge.solverId,
                eventType = "EXTRA_CHARGE_VIA_APP",
                rawChange = (1.0 + (charge.amount / 500.0 * 0.5)).coerceAtMost(3.0),
                problemId = charge.problemId,
                note = "App-এর মাধ্যমে অতিরিক্ত বিল আদায় করেছেন"
            )
            applyCappedPerProblemReputation(
                userId = charge.userId,
                eventType = "EXTRA_CHARGE_ACCEPTED",
                rawChange = 0.5,
                problemId = charge.problemId,
                note = "অতিরিক্ত বিল ন্যায্যভাবে গ্রহণ করেছেন"
            )
        }

        val formattedAmount = DistanceUtil.toBengaliDigits(charge.amount.toInt().toString())

        val notif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = charge.solverId,
            title = if (accept) "অতিরিক্ত বিল অনুরোধ গৃহীত হয়েছে ✅" else "অতিরিক্ত বিল অনুরোধ প্রত্যাখ্যান হয়েছে ❌",
            message = "৳$formattedAmount বিলের অনুরোধ ${if (accept) "গৃহীত" else "প্রত্যাখ্যান"} হয়েছে।",
            targetType = "additional_charge",
            targetId = charge.id,
            relatedProblemId = charge.problemId
        )
        notificationDao.insertNotification(notif)
        FirebaseSyncManager.syncNotification(notif)

        val userName = prob?.userName ?: "গ্রাহক"
        val chatMessageContent = if (accept) {
            "✅ আমি ৳$formattedAmount অতিরিক্ত বিল অনুমোদন করেছি।"
        } else {
            "❌ আমি ৳$formattedAmount অতিরিক্ত বিলের অনুরোধ প্রত্যাখ্যান করেছি।"
        }

        sendMessage(
            problemId = charge.problemId,
            senderId = charge.userId,
            receiverId = charge.solverId,
            senderName = userName,
            content = chatMessageContent
        )
    }

    fun getPendingAdditionalCharges(problemId: String) = additionalChargeDao.getPendingByProblemId(problemId)

    fun getAllAdditionalCharges(problemId: String) = additionalChargeDao.getAllByProblemId(problemId)

    fun getRecentReputationEvents(userId: String, limit: Int = 20) = reputationEventDao.getRecentByUserId(userId, limit)
    fun getReputationHistory(userId: String) = reputationEventDao.getRecentByUserId(userId, 20)
    suspend fun getSumScoreChangeForProblem(userId: String, eventTypes: List<String>, problemId: String): Double =
        reputationEventDao.getSumScoreChangeForProblem(userId, eventTypes, problemId)

    suspend fun clearAllDatabaseAndReset(context: android.content.Context? = null) {
        // Clear all Room tables
        db.clearAllTables()

        // Wipe Firestore collections & Storage
        FirebaseSyncManager.clearAllCloudData(context)

        // Re-seed default categories & base data
        db.seedInitialData()

        // Log critical audit entry
        try {
            logAdminAction(
                actionType = "FACTORY_RESET",
                targetId = "ALL_DATA",
                targetName = "SYSTEM",
                details = "অ্যাডমিন কর্তৃক সমস্ত ডেটাবেস এবং ক্লাউড Firestore ফ্যাক্টরি রিসেট করা হয়েছে।"
            )
        } catch (_: Exception) {}
    }

    suspend fun applyCappedPerEventReputation(
        userId: String,
        eventType: String,
        defaultRawScore: Double,
        customScore: Double? = null,
        defaultDailyCap: Double = 2.0,
        problemId: String? = null,
        note: String
    ) {
        val scoreSettingKey = when (eventType) {
            "BID_WON" -> "rep_score_bid_won"
            "JOB_COMPLETED" -> "rep_score_job_completed"
            "PROBLEM_POSTED" -> "rep_score_problem_posted"
            "WITHDRAWAL_COMPLETED" -> "rep_score_withdrawal_completed"
            "RATING_BONUS" -> "rep_score_rating_5_star"
            else -> "rep_score_${eventType.lowercase()}"
        }
        val configuredScore = customScore ?: platformSettingDao.getSetting(scoreSettingKey)?.toDoubleOrNull() ?: defaultRawScore

        val capSettingKey = when (eventType) {
            "BID_WON" -> "rep_cap_daily_bid_won"
            "JOB_COMPLETED" -> "rep_cap_daily_job_completed"
            "PROBLEM_POSTED" -> "rep_cap_daily_problem_posted"
            "WITHDRAWAL_COMPLETED" -> "rep_cap_daily_withdrawal"
            "RATING_BONUS" -> "rep_cap_daily_rating"
            else -> "rep_cap_daily_${eventType.lowercase()}"
        }
        val dailyCap = platformSettingDao.getSetting(capSettingKey)?.toDoubleOrNull() ?: defaultDailyCap

        if (configuredScore <= 0.0) return

        val since = System.currentTimeMillis() - (24L * 60 * 60 * 1000)
        // Per-event daily cap query: checks only this eventType for the user in the past 24 hours
        val todaysGain = reputationEventDao.getSumScoreChangeSince(userId, listOf(eventType), since)
        if (todaysGain >= dailyCap) return // Daily cap reached for this event category

        val allowedChange = configuredScore.coerceAtMost((dailyCap - todaysGain).coerceAtLeast(0.0))
        if (allowedChange <= 0.0) return

        applyReputationChange(userId, eventType, allowedChange, problemId, note)
    }

    private suspend fun applyCappedActivityReputation(
        userId: String,
        eventType: String,
        scoreChange: Double,
        problemId: String?,
        note: String
    ) {
        applyCappedPerEventReputation(
            userId = userId,
            eventType = eventType,
            defaultRawScore = scoreChange,
            defaultDailyCap = 2.0,
            problemId = problemId,
            note = note
        )
    }

    /**
     * Universal Dynamic Reputation Trigger:
     * Evaluates any custom or suggested event configured dynamically in Admin Panel.
     * Supports both positive (+) bonus events and negative (-) penalty events with independent daily caps.
     */
    suspend fun triggerDynamicReputationEvent(
        userId: String,
        eventType: String,
        problemId: String? = null,
        defaultScore: Double = 0.5,
        defaultCap: Double = 2.0,
        defaultPenalty: Double = 1.0,
        isPositive: Boolean = true,
        customNote: String? = null
    ) {
        val normalizedKey = eventType.trim().uppercase()
        val scoreKey = "rep_score_${normalizedKey.lowercase()}"
        val capKey = "rep_cap_daily_${normalizedKey.lowercase()}"
        val penaltyKey = "rep_penalty_${normalizedKey.lowercase()}"
        val titleKey = "rep_title_${normalizedKey.lowercase()}"
        val typeKey = "rep_type_${normalizedKey.lowercase()}"
        val isPosKey = "rep_is_positive_${normalizedKey.lowercase()}"
        val statusKey = "rep_status_${normalizedKey.lowercase()}"
        val enabledKey = "rep_enabled_${normalizedKey.lowercase()}"

        val status = platformSettingDao.getSetting(statusKey)
        val enabled = platformSettingDao.getSetting(enabledKey)?.toBooleanStrictOrNull()
        val customEventsList = platformSettingDao.getSetting("rep_custom_events_list") ?: ""
        val isRegisteredInList = customEventsList.split(",").map { it.trim().uppercase() }.contains(normalizedKey)

        if (status == "PAUSED" || status == "DISABLED" || status == "DELETED" || enabled == false) return

        val configuredScore = platformSettingDao.getSetting(scoreKey)?.toDoubleOrNull()
        val configuredPenalty = platformSettingDao.getSetting(penaltyKey)?.toDoubleOrNull()

        // Only trigger if enabled, registered in custom events list, or explicitly configured
        val isConfigured = enabled == true || isRegisteredInList || configuredScore != null || configuredPenalty != null
        if (!isConfigured) return

        val effectiveIsPositive = platformSettingDao.getSetting(typeKey)?.toBooleanStrictOrNull()
            ?: platformSettingDao.getSetting(isPosKey)?.toBooleanStrictOrNull()
            ?: isPositive

        val eventTitle = platformSettingDao.getSetting(titleKey) ?: normalizedKey
        val note = customNote ?: eventTitle

        if (effectiveIsPositive) {
            val scoreToApply = configuredScore ?: defaultScore
            val dailyCap = platformSettingDao.getSetting(capKey)?.toDoubleOrNull() ?: defaultCap
            if (scoreToApply <= 0.0) return

            val since = System.currentTimeMillis() - (24L * 60 * 60 * 1000)
            val todaysGain = reputationEventDao.getSumScoreChangeSince(userId, listOf(normalizedKey), since)
            if (todaysGain >= dailyCap) return

            val allowedGain = scoreToApply.coerceAtMost((dailyCap - todaysGain).coerceAtLeast(0.0))
            if (allowedGain > 0.0) {
                applyReputationChange(userId, normalizedKey, allowedGain, problemId, note)
            }
        } else {
            val penaltyToApply = configuredPenalty
                ?: configuredScore
                ?: defaultPenalty
            if (penaltyToApply <= 0.0) return

            val dailyCap = platformSettingDao.getSetting(capKey)?.toDoubleOrNull() ?: defaultCap
            val actualPenalty: Double
            if (dailyCap > 0.0) {
                val since = System.currentTimeMillis() - (24L * 60 * 60 * 1000)
                val todaysLoss = Math.abs(reputationEventDao.getSumScoreChangeSince(userId, listOf(normalizedKey), since))
                if (todaysLoss >= dailyCap) return
                actualPenalty = penaltyToApply.coerceAtMost((dailyCap - todaysLoss).coerceAtLeast(0.0))
            } else {
                actualPenalty = penaltyToApply
            }
            if (actualPenalty > 0.0) {
                applyReputationChange(userId, normalizedKey, -actualPenalty, problemId, note)
            }
        }
    }

    private suspend fun trackExtraPaymentMissCycle(solverId: String, extraAmt: Double) {
        val ruleEnabled = platformSettingDao.getSetting("extra_payment_miss_rule_enabled")?.toBooleanStrictOrNull() ?: true
        if (!ruleEnabled) return

        val cycleSize = platformSettingDao.getSetting("extra_payment_miss_cycle_size")?.toIntOrNull() ?: 10
        val threshold = platformSettingDao.getSetting("extra_payment_miss_threshold")?.toIntOrNull() ?: 3
        val penalty = platformSettingDao.getSetting("extra_payment_miss_penalty")?.toDoubleOrNull() ?: 5.0

        val solver = userDao.getUserById(solverId) ?: return
        val newJobCount = solver.cycleJobCount + 1
        val newMissCount = solver.cycleMissCount + if (extraAmt <= 0.0) 1 else 0

        if (newJobCount >= cycleSize) {
            // সাইকেল পূর্ণ — মূল্যায়ন করো, তারপর রিসেট করো
            val updatedSolver = solver.copy(
                cycleJobCount = 0,
                cycleMissCount = 0,
                updatedAt = System.currentTimeMillis()
            )
            userDao.updateUser(updatedSolver)
            FirebaseSyncManager.syncUser(updatedSolver)

            if (newMissCount >= threshold) {
                applyReputationChange(
                    solverId,
                    "EXTRA_PAYMENT_MISS_CYCLE_PENALTY",
                    -penalty,
                    null,
                    "সর্বশেষ ${cycleSize}টি কাজের মধ্যে ${newMissCount}টিতে অতিরিক্ত বিল আদায় করতে পারেননি"
                )
            }
        } else {
            // সাইকেল চলমান — শুধু কাউন্টার আপডেট করো
            val updatedSolver = solver.copy(
                cycleJobCount = newJobCount,
                cycleMissCount = newMissCount,
                updatedAt = System.currentTimeMillis()
            )
            userDao.updateUser(updatedSolver)
            FirebaseSyncManager.syncUser(updatedSolver)
        }
    }

    private suspend fun applyCappedPerProblemReputation(
        userId: String,
        eventType: String,
        rawChange: Double,
        problemId: String,
        note: String
    ) {
        val capSetting = platformSettingDao.getSetting("extra_bill_reputation_cap_per_problem")?.toDoubleOrNull() ?: 10.0
        val alreadyGained = reputationEventDao.getSumScoreChangeForProblem(
            userId,
            listOf("EXTRA_CHARGE_VIA_APP", "EXTRA_CHARGE_ACCEPTED"),
            problemId
        )
        val allowedChange = (capSetting - alreadyGained).coerceIn(0.0, rawChange.coerceAtLeast(0.0))
        if (allowedChange > 0.0) {
            applyReputationChange(userId, eventType, allowedChange, problemId, note)
        }
    }

    suspend fun applyReputationChange(
        userId: String,
        eventType: String,
        scoreChange: Double,
        problemId: String? = null,
        note: String
    ) {
        val user = userDao.getUserById(userId) ?: return
        val newScore = (user.reputationScore + scoreChange).coerceIn(0.0, 100.0)
        val updated = user.copy(reputationScore = newScore, updatedAt = System.currentTimeMillis())
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)

        val event = ReputationEventEntity(
            id = "REP_${UUID.randomUUID().toString().take(8)}",
            userId = userId,
            eventType = eventType,
            problemId = problemId,
            scoreChange = scoreChange,
            scoreAfter = newScore,
            note = note
        )
        reputationEventDao.insert(event)
        FirebaseSyncManager.syncReputationEvent(event)
    }

    suspend fun runMonthlyFreeQuotaReset() {
        val currentMonthKey = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
        val allUsers = userDao.getAllUsersOnce()
        allUsers.forEach { user ->
            val updated = user.copy(freeJobsUsedThisMonth = 0, freeJobsMonthKey = currentMonthKey, updatedAt = System.currentTimeMillis())
            userDao.updateUser(updated)
            FirebaseSyncManager.syncUser(updated)
        }
        logAdminAction(
            actionType = "RESET_MONTHLY_FREE_QUOTA",
            targetId = "GLOBAL",
            targetName = "All Solvers",
            details = "সকল সলভারের মাসিক ফ্রি কোটা সফলভাবে রিসেট করা হয়েছে ($currentMonthKey)"
        )
    }

    suspend fun adminResetSolverFreeQuota(solverId: String) {
        val currentMonthKey = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.US).format(java.util.Date())
        val user = userDao.getUserById(solverId) ?: return
        val updated = user.copy(
            freeJobsUsedThisMonth = 0,
            freeJobsMonthKey = currentMonthKey,
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)
        logAdminAction(
            actionType = "RESET_SOLVER_FREE_QUOTA",
            targetId = solverId,
            targetName = user.name,
            details = "সলভারের মাসিক ব্যবহৃত ফ্রি কোটা ০-এ রিসেট করা হয়েছে ($currentMonthKey)"
        )
    }

    suspend fun adminResetSolverMissCycle(solverId: String) {
        val user = userDao.getUserById(solverId) ?: return
        val updated = user.copy(
            cycleJobCount = 0,
            cycleMissCount = 0,
            updatedAt = System.currentTimeMillis()
        )
        userDao.updateUser(updated)
        FirebaseSyncManager.syncUser(updated)
        logAdminAction(
            actionType = "RESET_SOLVER_MISS_CYCLE",
            targetId = solverId,
            targetName = user.name,
            details = "সলভারের Extra Bill মিস-সাইকেল কাউন্টার রিসেট করা হয়েছে"
        )
    }

    suspend fun searchSolverDirectFromCloudOrLocal(query: String): UserEntity? {
        val clean = query.trim()
        if (clean.isBlank()) return null

        // 1. Try local Room first - specifically look for solver profile (role == "SOLVER")
        val allLocal = userDao.getAllUsersList()
        val localSolver = allLocal.find { u ->
            u.role.equals("SOLVER", ignoreCase = true) && (
                u.displayUid.equals(clean, ignoreCase = true) ||
                u.phone.equals(clean, ignoreCase = true) ||
                u.id.equals(clean, ignoreCase = true) ||
                u.name.contains(clean, ignoreCase = true)
            )
        } ?: allLocal.find { u ->
            (u.hasSolverRole && !u.role.equals("USER", ignoreCase = true)) && (
                u.displayUid.equals(clean, ignoreCase = true) ||
                u.phone.equals(clean, ignoreCase = true) ||
                u.id.equals(clean, ignoreCase = true) ||
                u.name.contains(clean, ignoreCase = true)
            )
        }

        // 2. Fetch from cloud to ensure freshest live solver data from Firebase
        try {
            val cloudSolver = FirebaseSyncManager.fetchSolverByIdOrPhoneFromCloud(clean)
            if (cloudSolver != null && (cloudSolver.role.equals("SOLVER", ignoreCase = true) || cloudSolver.hasSolverRole)) {
                userDao.insertUser(cloudSolver)
                return cloudSolver
            }
        } catch (_: Exception) {}

        return localSolver
    }

    suspend fun runInactivityReputationDecay() {
        val now = System.currentTimeMillis()
        val sevenDaysMs = 7L * 24 * 60 * 60 * 1000
        val thirtyDaysMs = 30L * 24 * 60 * 60 * 1000
        val allUsers = userDao.getAllUsersList()
        for (user in allUsers) {
            val inactiveDuration = now - user.updatedAt
            val alreadyChecked = now - user.lastReputationDecayCheckAt
            if (alreadyChecked < sevenDaysMs) continue // একই সপ্তাহে দুইবার চেক না করার জন্য

            val inact7Penalty = platformSettingDao.getSetting("rep_penalty_inactive_7d")?.toDoubleOrNull() ?: 2.0
            val inact30Penalty = platformSettingDao.getSetting("rep_penalty_inactive_30d")?.toDoubleOrNull() ?: 5.0

            if (inactiveDuration >= thirtyDaysMs) {
                applyReputationChange(user.id, "INACTIVE_30_DAYS", -inact30Penalty, null, "৩০ দিন নিষ্ক্রিয় থাকার কারণে রেপুটেশন হ্রাস")
            } else if (inactiveDuration >= sevenDaysMs) {
                applyReputationChange(user.id, "INACTIVE_7_DAYS", -inact7Penalty, null, "৭ দিন নিষ্ক্রিয় থাকার কারণে রেপুটেশন হ্রাস")
            }
            val updatedUser = userDao.getUserById(user.id)
            if (updatedUser != null) {
                val decayCheckedUser = updatedUser.copy(lastReputationDecayCheckAt = now)
                userDao.updateUser(decayCheckedUser)
                FirebaseSyncManager.syncUser(decayCheckedUser)
            }
        }

        // Trigger dynamic suggested event: UNRESPONSIVE_CHAT
        val allActiveProblems = problemDao.getAllProblems().firstOrNull()?.filter { it.status == "IN_PROGRESS" && !it.acceptedSolverId.isNullOrBlank() } ?: emptyList()
        val oneDayMs = 24L * 60 * 60 * 1000L
        for (prob in allActiveProblems) {
            val solverId = prob.acceptedSolverId ?: continue
            val lastSeen = prob.solverLastSeenAt ?: prob.lastActivityAt ?: prob.createdAt
            if (now - lastSeen >= oneDayMs) {
                triggerDynamicReputationEvent(
                    userId = solverId,
                    eventType = "UNRESPONSIVE_CHAT",
                    problemId = prob.id,
                    defaultScore = 1.0,
                    defaultCap = 2.0,
                    defaultPenalty = 1.0,
                    isPositive = false,
                    customNote = "চলমান কাজে চ্যাটে ২৪ ঘণ্টার বেশি নিষ্ক্রিয় থাকার দায়ে পেনাল্টি"
                )
            }
        }
    }

    suspend fun reportAbuse(
        reporterId: String,
        reportedUserId: String,
        reason: String,
        details: String = "",
        contextType: String? = null,
        relatedProblemId: String? = null
    ) {
        val reportedUser = userDao.getUserById(reportedUserId)
        val reporterUser = userDao.getUserById(reporterId)
        val ctx = if (!contextType.isNullOrBlank()) " [উৎস: $contextType]" else ""
        val det = if (details.isNotBlank()) ", বিবরণ: $details" else ""
        val prob = if (!relatedProblemId.isNullOrBlank()) ", সম্পর্কিত সমস্যা: $relatedProblemId" else ""
        logAdminAction(
            actionType = "USER_REPORT",
            targetId = reportedUserId,
            targetName = reportedUser?.name ?: reportedUserId,
            details = "অভিযোগকারী: ${reporterUser?.name ?: reporterId} ($reporterId), কারণ: $reason$det$ctx$prob"
        )

        // Dynamic suggested events: OFFLINE_PAYMENT_ATTEMPT & CLIENT_RUDE_BEHAVIOR
        if (reason.contains("offline", ignoreCase = true) || reason.contains("বাইরে") || reason.contains("নগদ লেনদেন") || details.contains("offline", ignoreCase = true) || details.contains("বাইরে")) {
            triggerDynamicReputationEvent(
                userId = reportedUserId,
                eventType = "OFFLINE_PAYMENT_ATTEMPT",
                problemId = relatedProblemId,
                defaultScore = 15.0,
                defaultCap = 30.0,
                defaultPenalty = 15.0,
                isPositive = false,
                customNote = "অ্যাপের বাইরে সরাসরি লেনদেনের চেষ্টার দায়ে পেনাল্টি"
            )
        }

        if (reason.contains("গালাগালি") || reason.contains("অসদাচরণ") || reason.contains("খারাপ ব্যবহার") || reason.contains("rude", ignoreCase = true) || reason.contains("harass", ignoreCase = true) || details.contains("গালাগালি") || details.contains("অসদাচরণ")) {
            triggerDynamicReputationEvent(
                userId = reportedUserId,
                eventType = "CLIENT_RUDE_BEHAVIOR",
                problemId = relatedProblemId,
                defaultScore = 3.0,
                defaultCap = 6.0,
                defaultPenalty = 3.0,
                isPositive = false,
                customNote = "চ্যাট বা কলে অসদাচরণের দায়ে পেনাল্টি"
            )
        }
    }

    suspend fun adminUpdateDirectContractStatus(problemId: String, status: String, directContractStatus: String) {
        val problem = problemDao.getProblemById(problemId) ?: return

        if (status == "COMPLETED" && problem.status != "COMPLETED") {
            // Automatically complete problem and credit solver wallet balance via escrow release
            confirmReleaseAndComplete(problem, includeExtraAmount = false)
            val completedProblem = problemDao.getProblemById(problemId) ?: problem
            val updated = completedProblem.copy(
                directContractStatus = directContractStatus,
                lastActivityAt = System.currentTimeMillis()
            )
            problemDao.updateProblem(updated)
            FirebaseSyncManager.syncProblem(updated)
        } else if (status == "CANCELLED" && problem.status != "CANCELLED") {
            adminCancelAndRefundDirectContract(problemId, "অ্যাডমিন কর্তৃক স্ট্যাটাস বাতিল করা হয়েছে")
            return
        } else {
            val updated = problem.copy(
                status = status,
                directContractStatus = directContractStatus,
                lastActivityAt = System.currentTimeMillis()
            )
            problemDao.updateProblem(updated)
            FirebaseSyncManager.syncProblem(updated)
        }

        val notifClient = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "ডাইরেক্ট চুক্তি স্ট্যাটাস আপডেট",
            message = "\"${problem.title}\" ডাইরেক্ট চুক্তির স্ট্যাটাস পরিবর্তন করে '$status' করা হয়েছে।",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notifClient)
        FirebaseSyncManager.syncNotification(notifClient)

        if (!problem.acceptedSolverId.isNullOrBlank()) {
            val notifSolver = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.acceptedSolverId,
                title = "ডাইরেক্ট চুক্তি স্ট্যাটাস আপডেট",
                message = "\"${problem.title}\" ডাইরেক্ট চুক্তির স্ট্যাটাস পরিবর্তন করে '$status' করা হয়েছে।",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notifSolver)
            FirebaseSyncManager.syncNotification(notifSolver)
        }

        logAdminAction(
            actionType = "UPDATE_DIRECT_CONTRACT_STATUS",
            targetId = problemId,
            targetName = problem.title,
            details = "নতুন সমস্যা স্ট্যাটাস: $status, চুক্তি স্ট্যাটাস: $directContractStatus"
        )
    }

    suspend fun adminCancelAndRefundDirectContract(problemId: String, reason: String) {
        val problem = problemDao.getProblemById(problemId) ?: return
        val updated = problem.copy(
            status = "CANCELLED",
            directContractStatus = "DECLINED",
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        // If escrow was held for this problem, refund it
        val escrow = escrowDao.getByProblemId(problemId)
        if (escrow != null && escrow.status == "HELD") {
            adminRefundEscrow(escrow)
        }

        val notifClient = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "ডাইরেক্ট চুক্তি বাতিল ও রিফান্ড",
            message = "\"${problem.title}\" চুক্তিটি অ্যাডমিন কর্তৃক বাতিল করা হয়েছে। কারণ: $reason",
            targetType = "problem",
            targetId = problem.id,
            relatedProblemId = problem.id
        )
        notificationDao.insertNotification(notifClient)
        FirebaseSyncManager.syncNotification(notifClient)

        if (!problem.acceptedSolverId.isNullOrBlank()) {
            val notifSolver = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.acceptedSolverId,
                title = "ডাইরেক্ট চুক্তি বাতিল",
                message = "\"${problem.title}\" চুক্তিটি অ্যাডমিন কর্তৃক বাতিল করা হয়েছে। কারণ: $reason",
                targetType = "problem",
                targetId = problem.id,
                relatedProblemId = problem.id
            )
            notificationDao.insertNotification(notifSolver)
            FirebaseSyncManager.syncNotification(notifSolver)
        }

        // Post chat message notice
        sendMessage(
            problemId = problemId,
            senderId = "ADMIN",
            receiverId = problem.userId,
            senderName = "অ্যাডমিন সিদ্ধান্ত 🛡️",
            content = "⚠️ অ্যাডমিন কর্তৃক সরাসরি চুক্তিটি বাতিল ও রিফান্ড করা হয়েছে। কারণ: $reason"
        )

        logAdminAction(
            actionType = "CANCEL_DIRECT_CONTRACT",
            targetId = problemId,
            targetName = problem.title,
            details = "চুক্তি বাতিল ও রিফান্ড। কারণ: $reason"
        )
    }

    suspend fun adminEscalateDirectContract(problemId: String, note: String) {
        val problem = problemDao.getProblemById(problemId) ?: return
        logAdminAction(
            actionType = "ESCALATE_DIRECT_CONTRACT",
            targetId = problemId,
            targetName = problem.title,
            details = "অ্যাডমিন তদন্ত ও এসকেলেশন নোট: $note"
        )
    }

    suspend fun getPlatformSetting(key: String): String? {
        return platformSettingDao.getSetting(key)
    }

    fun getActiveInstantJobForUser(userId: String): Flow<List<ProblemEntity>> {
        return problemDao.getActiveInstantJobForUser(userId)
    }

    suspend fun getActiveInstantJobForUserSync(userId: String): ProblemEntity? {
        return problemDao.getActiveInstantJobForUserSync(userId)
    }

    suspend fun createInstantJob(
        user: UserEntity,
        title: String,
        description: String,
        category: CategoryEntity,
        lat: Double,
        lng: Double,
        address: String,
        minBudget: Double,
        maxBudget: Double
    ): ProblemEntity {
        require(category.isPhysical) { "Instant job শুধু physical ক্যাটাগরির জন্য" }
        require(category.instantJobEnabled) { "এই ক্যাটাগরিতে জরুরি সার্ভিস বন্ধ আছে" }
        
        val activeJob = problemDao.getActiveInstantJobForUserSync(user.id)
            ?: problemDao.getActiveInstantJobForUser(user.id).firstOrNull()?.firstOrNull { prob ->
                prob.isInstantJob &&
                prob.jobStatus != null &&
                prob.jobStatus !in listOf("JOB_COMPLETED", "COMPLETED", "CANCELLED") &&
                prob.status !in listOf("COMPLETED", "CANCELLED")
            }
        if (activeJob != null) {
            throw Exception("আপনার ইতোমধ্যেই একটি সক্রিয় জরুরি জব চলমান রয়েছে।")
        }

        val problem = ProblemEntity(
            id = "PROB_${UUID.randomUUID().toString().take(8)}",
            userId = user.id,
            userName = user.name,
            userPhone = user.phone,
            userAddress = address,
            title = title,
            description = description,
            categoryId = category.id,
            categoryName = category.nameBangla,
            isPhysical = true,
            latitude = lat,
            longitude = lng,
            minBudget = minBudget,
            maxBudget = maxBudget,
            urgency = "খুব জরুরি",
            status = "OPEN",
            isInstantJob = true,
            jobStatus = "BROADCASTING",
            broadcastRadiusKm = category.instantJobRadiusKm,
            userLiveLat = lat,
            userLiveLng = lng,
            createdAt = System.currentTimeMillis(),
            broadcastTimerStartedAt = System.currentTimeMillis(),
            lastActivityAt = System.currentTimeMillis()
        )
        problemDao.insertProblem(problem)
        FirebaseSyncManager.syncProblem(problem)

        // 7.1 Notify matched solvers who have instantJobNotificationsEnabled == true
        try {
            val allUsers = userDao.getAllUsersList()
            val categoryIdLower = category.id.lowercase()
            val categoryNameLower = category.nameBangla.lowercase()
            val targetSolvers = allUsers.filter { u ->
                u.id != user.id &&
                (u.role.equals("SOLVER", ignoreCase = true) || u.hasSolverRole) &&
                u.instantJobNotificationsEnabled && // MUST be enabled: if off, skip completely
                (
                    u.solverCategories.isBlank() ||
                    u.solverCategories.split(",").any { cat ->
                        val c = cat.trim().lowercase()
                        c == categoryIdLower || c == categoryNameLower
                    }
                ) &&
                (
                    if (u.latitude != 0.0 && u.longitude != 0.0 && lat != 0.0 && lng != 0.0) {
                        DistanceUtil.calculateDistanceKm(u.latitude, u.longitude, lat, lng) <= category.instantJobRadiusKm
                    } else true
                )
            }

            val banglaBudget = if (minBudget == maxBudget) {
                "৳" + DistanceUtil.toBengaliDigits(minBudget.toInt().toString())
            } else {
                "৳" + DistanceUtil.toBengaliDigits(minBudget.toInt().toString()) + " – " + DistanceUtil.toBengaliDigits(maxBudget.toInt().toString())
            }
            targetSolvers.forEach { s ->
                val notif = NotificationEntity(
                    id = "NOTIF_INSTANT_${UUID.randomUUID().toString().take(8)}",
                    userId = s.id,
                    title = "নতুন জরুরি জব: ${category.nameBangla}",
                    message = "${user.name} একটি জরুরি কাজ পোস্ট করেছেন: ${title.take(40)} (বাজেট $banglaBudget)",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(notif)
                FirebaseSyncManager.syncNotification(notif)
            }
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to broadcast instant job notifications: ${e.message}")
        }

        return problem
    }

    suspend fun updateInstantJobToggle(userId: String, enabled: Boolean) {
        userDao.updateInstantJobToggle(userId, enabled)
        try {
            com.google.firebase.firestore.FirebaseFirestore.getInstance()
                .collection("users").document(userId)
                .update("instantJobNotificationsEnabled", enabled)
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to sync instantJobNotificationsEnabled: ${e.message}")
        }
    }

    fun getBroadcastingJobsByCategory(categoryId: String): Flow<List<ProblemEntity>> {
        return problemDao.getBroadcastingJobsByCategory(categoryId)
    }

    fun getActiveInstantJobForSolver(solverId: String): Flow<List<ProblemEntity>> {
        return problemDao.getActiveInstantJobForSolver(solverId)
    }

    suspend fun acceptInstantJobBid(
        problem: ProblemEntity,
        bid: BidEntity,
        userLiveLat: Double? = null,
        userLiveLng: Double? = null
    ): String {
        val result = acceptBid(problem, bid)
        val now = System.currentTimeMillis()
        val freshProblem = problemDao.getProblemById(problem.id) ?: problem
        val updated = freshProblem.copy(
            jobStatus = "ON_WAY",
            onWayAt = null,
            arrivedAt = null,
            jobStartedAt = null,
            completedAt = null,
            solverLiveLat = null,
            solverLiveLng = null,
            solverLiveUpdatedAt = null,
            hasReleaseRequest = false,
            releaseRequestExtraAmount = 0.0,
            releaseRequestNote = "",
            releaseRequestedAt = null,
            pendingExtraAmount = null,
            pendingExtraAmountNote = null,
            pendingExtraAmountRequestedAt = null,
            confirmedExtraAmountTotal = 0.0,
            isDisputed = false,
            disputeReason = null,
            disputeInitiatorId = null,
            disputeSettledAt = null,
            disputeResolutionDecision = null,
            disputeResolutionType = null,
            disputeResolutionNote = null,
            disputeResolvedAt = null,
            disputeProgressAtRaise = null,
            disputeProgressAtSettlement = null,
            solverCancelledNotice = null,
            userLiveLat = userLiveLat ?: freshProblem.userLiveLat ?: if (freshProblem.latitude != 0.0) freshProblem.latitude else null,
            userLiveLng = userLiveLng ?: freshProblem.userLiveLng ?: if (freshProblem.longitude != 0.0) freshProblem.longitude else null,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)
        return result
    }

    suspend fun markSolverOnWay(problemId: String) {
        val now = System.currentTimeMillis()
        val problem = problemDao.getProblemById(problemId) ?: return
        val updated = problem.copy(
            jobStatus = "ON_THE_WAY",
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        // 7.3 Status Change Notification: On the way
        try {
            val solverName = problem.acceptedSolverName ?: "সলভার"
            val userNotif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "সলভার রওয়ানা হয়েছেন 🚗",
                message = "$solverName আপনার লোকেশনের উদ্দেশ্যে রওয়ানা হয়েছেন।",
                relatedProblemId = problem.id,
                targetType = "problem",
                targetId = problem.id
            )
            notificationDao.insertNotification(userNotif)
            FirebaseSyncManager.syncNotification(userNotif)
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to notify on the way: ${e.message}")
        }
    }

    suspend fun markSolverArrived(problemId: String) {
        val now = System.currentTimeMillis()
        val problem = problemDao.getProblemById(problemId) ?: return
        val updated = problem.copy(
            jobStatus = "ARRIVED",
            arrivedAt = problem.arrivedAt ?: now,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        // 7.3 Status Change Notification: Arrived (Both Parties)
        try {
            val solverName = problem.acceptedSolverName ?: "সলভার"
            val userNotif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "সলভার পৌঁছে গেছেন 📍",
                message = "$solverName আপনার ঠিকানায় পৌঁছে গেছেন।",
                relatedProblemId = problem.id,
                targetType = "problem",
                targetId = problem.id
            )
            notificationDao.insertNotification(userNotif)
            FirebaseSyncManager.syncNotification(userNotif)

            problem.acceptedSolverId?.let { sId ->
                val solverNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = sId,
                    title = "আপনি লোকেশনে পৌঁছেছেন 📍",
                    message = "ক্লায়েন্টের সাথে দেখা করে কাজ শুরু করুন।",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(solverNotif)
                FirebaseSyncManager.syncNotification(solverNotif)
            }
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to notify arrived: ${e.message}")
        }
    }

    suspend fun markJobStarted(problemId: String) {
        val now = System.currentTimeMillis()
        val problem = problemDao.getProblemById(problemId) ?: return
        val updated = problem.copy(
            jobStatus = "IN_PROGRESS",
            status = "IN_PROGRESS",
            jobStartedAt = problem.jobStartedAt ?: now,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        // 7.3 Status Change Notification: Job Started (Both Parties)
        try {
            val solverName = problem.acceptedSolverName ?: "সলভার"
            val userNotif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "কাজ শুরু হয়েছে ⚡",
                message = "$solverName \"${problem.title}\" কাজটি শুরু করেছেন।",
                relatedProblemId = problem.id,
                targetType = "problem",
                targetId = problem.id
            )
            notificationDao.insertNotification(userNotif)
            FirebaseSyncManager.syncNotification(userNotif)

            problem.acceptedSolverId?.let { sId ->
                val solverNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = sId,
                    title = "কাজ চলমান ⚡",
                    message = "\"${problem.title}\" কাজটির সময় গণনা শুরু হয়েছে। মনোযোগ দিয়ে সম্পন্ন করুন।",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(solverNotif)
                FirebaseSyncManager.syncNotification(solverNotif)
            }
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to notify job started: ${e.message}")
        }
    }

    suspend fun cancelInstantJob(problemId: String, reason: String = "ইউজার কর্তৃক বাতিল") {
        val now = System.currentTimeMillis()
        val problem = problemDao.getProblemById(problemId) ?: return
        val progressStep = problem.calculateProgressStep().coerceAtLeast(1)
        val updated = problem.copy(
            jobStatus = "CANCELLED",
            status = "CANCELLED",
            hasReleaseRequest = false,
            releaseRequestExtraAmount = 0.0,
            releaseRequestNote = "",
            releaseRequestedAt = null,
            pendingExtraAmount = null,
            pendingExtraAmountNote = null,
            pendingExtraAmountRequestedAt = null,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        // Refund Escrow (Base Amount + Confirmed Extra Amount) to User's Wallet Balance
        val escrow = escrowDao.getByProblemId(problemId)
        val refundAmount = (escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0)) + (escrow?.extraAmount ?: problem.confirmedExtraAmountTotal)
        if (refundAmount > 0.0 && escrow?.status != "REFUNDED") {
            FirebaseSyncManager.incrementUserBalance(problem.userId, refundAmount)
            userDao.addBalance(problem.userId, refundAmount, now)
            val updatedUser = userDao.getUserById(problem.userId)
            if (updatedUser != null) {
                FirebaseSyncManager.syncUser(updatedUser)
            }
        }

        if (escrow != null && escrow.status != "REFUNDED") {
            val updatedEscrow = escrow.copy(status = "REFUNDED", releasedAt = now)
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        }

        // Record REFUND transaction for the user
        if (refundAmount > 0.0) {
            val refundTrx = TransactionEntity(
                id = "TRX_${UUID.randomUUID().toString().take(8)}",
                problemId = problem.id,
                problemTitle = problem.title,
                userId = problem.userId,
                solverId = problem.acceptedSolverId ?: "",
                grossAmount = refundAmount,
                commissionPercent = 0.0,
                commissionAmount = 0.0,
                netAmount = refundAmount,
                timestamp = now,
                baseAmount = escrow?.baseAmount ?: (problem.acceptedAmount ?: 0.0),
                extraAmount = escrow?.extraAmount ?: problem.confirmedExtraAmountTotal,
                baseCommissionAmount = 0.0,
                extraCommissionAmount = 0.0,
                extraCommissionApplied = false,
                wasFreeQuotaJob = false,
                type = "REFUND"
            )
            transactionDao.insertTransaction(refundTrx)
            FirebaseSyncManager.syncTransaction(refundTrx)
        }

        // Cancel all active bids with progressAtCancel
        val bids = bidDao.getBidsForProblemSync(problemId)
        bids.forEach { bid ->
            if (bid.status != "CANCELLED") {
                val updatedBid = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
                bidDao.insertBid(updatedBid)
                FirebaseSyncManager.syncBid(updatedBid)
            }
        }

        // 7.3 Status Change Notification: Cancelled (Both Parties)
        try {
            val refundText = if (refundAmount > 0.0) " এসক্রো বাবদ কাটা ৳${DistanceUtil.toBengaliDigits(refundAmount.toInt().toString())} আপনার ওয়ালেটে রিফান্ড করা হয়েছে।" else ""
            val userNotif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = problem.userId,
                title = "কাজ বাতিল নিশ্চিত ❌",
                message = "\"${problem.title}\" কাজটি সফলভাবে বাতিল করা হয়েছে।$refundText",
                relatedProblemId = problem.id,
                targetType = "problem",
                targetId = problem.id
            )
            notificationDao.insertNotification(userNotif)
            FirebaseSyncManager.syncNotification(userNotif)

            problem.acceptedSolverId?.let { sId ->
                val solverNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = sId,
                    title = "কাজটি বাতিল করা হয়েছে ❌",
                    message = "ক্লায়েন্ট \"${problem.title}\" কাজটি বাতিল করেছেন। কারণ: $reason",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(solverNotif)
                FirebaseSyncManager.syncNotification(solverNotif)
            }
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to notify cancel: ${e.message}")
        }
    }

    suspend fun updateSolverLiveLocation(problemId: String, lat: Double, lng: Double) {
        val now = System.currentTimeMillis()
        try {
            problemDao.updateSolverLiveLocation(problemId, lat, lng, now)
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to update local solver live location: ${e.message}")
        }
        try {
            FirebaseFirestore.getInstance().collection("problems").document(problemId)
                .update(
                    mapOf(
                        "solverLiveLat" to lat,
                        "solverLiveLng" to lng,
                        "solverLiveUpdatedAt" to now
                    )
                ).await()
        } catch (e: Exception) {
            Log.w("SomadhanRepo", "Failed to update remote solver live location: ${e.message}")
        }
    }

    suspend fun requestExtraAmount(problem: ProblemEntity, amount: Double, note: String) {
        val now = System.currentTimeMillis()
        val safeExtra = if (amount > 0.0) amount else 0.0
        val updated = problem.copy(
            pendingExtraAmount = safeExtra,
            pendingExtraAmountNote = note.trim(),
            pendingExtraAmountRequestedAt = now,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        val solverName = problem.acceptedSolverName ?: "সমাধানকারী"
        val userNotif = NotificationEntity(
            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
            userId = problem.userId,
            title = "অতিরিক্ত বিলের অনুরোধ এসেছে 🔔",
            message = "$solverName আপনার \"${problem.title}\" কাজের জন্য ৳${DistanceUtil.toBengaliDigits(safeExtra.toInt().toString())} অতিরিক্ত বিল অনুরোধ করেছেন।${if (note.isNotBlank()) " (নোট: ${note.trim()})" else ""}",
            relatedProblemId = problem.id,
            targetType = "problem",
            targetId = problem.id
        )
        notificationDao.insertNotification(userNotif)
        FirebaseSyncManager.syncNotification(userNotif)

        sendMessage(
            problemId = problem.id,
            senderId = problem.acceptedSolverId ?: "SOLVER",
            receiverId = problem.userId,
            senderName = solverName,
            content = "➕ কাজের জন্য ৳${DistanceUtil.toBengaliDigits(safeExtra.toInt().toString())} অতিরিক্ত বিল অনুরোধ করা হয়েছে। ${if (note.isNotBlank()) "নোট: ${note.trim()}" else ""}"
        )
    }

    suspend fun userConfirmExtraAmount(problem: ProblemEntity, walletDeducted: Double = 0.0) {
        val amt = problem.pendingExtraAmount ?: return
        val now = System.currentTimeMillis()

        if (walletDeducted > 0.0) {
            FirebaseSyncManager.incrementUserBalance(problem.userId, -walletDeducted)
            userDao.deductBalance(problem.userId, walletDeducted, now)
            val updatedUser = userDao.getUserById(problem.userId)
            if (updatedUser != null) {
                FirebaseSyncManager.syncUser(updatedUser)
            }
        }

        val escrow = escrowDao.getByProblemId(problem.id)
        if (escrow != null) {
            val updatedEscrow = escrow.copy(extraAmount = escrow.extraAmount + amt)
            escrowDao.insert(updatedEscrow)
            FirebaseSyncManager.syncEscrow(updatedEscrow)
        }

        val updated = problem.copy(
            confirmedExtraAmountTotal = problem.confirmedExtraAmountTotal + amt,
            pendingExtraAmount = null,
            pendingExtraAmountNote = null,
            pendingExtraAmountRequestedAt = null,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        problem.acceptedSolverId?.let { sId ->
            val solverNotif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = sId,
                title = "অতিরিক্ত বিল অনুমোদিত ✅",
                message = "ক্লায়েন্ট আপনার ৳${DistanceUtil.toBengaliDigits(amt.toInt().toString())} অতিরিক্ত বিলের অনুরোধ অনুমোদন করেছেন।",
                relatedProblemId = problem.id,
                targetType = "problem",
                targetId = problem.id
            )
            notificationDao.insertNotification(solverNotif)
            FirebaseSyncManager.syncNotification(solverNotif)
        }

        sendMessage(
            problemId = problem.id,
            senderId = problem.userId,
            receiverId = problem.acceptedSolverId ?: "",
            senderName = problem.userName,
            content = "✅ ৳${DistanceUtil.toBengaliDigits(amt.toInt().toString())} অতিরিক্ত বিল অনুমোদন করা হয়েছে।"
        )
    }

    suspend fun userRejectExtraAmount(problem: ProblemEntity) {
        val now = System.currentTimeMillis()
        val updated = problem.copy(
            pendingExtraAmount = null,
            pendingExtraAmountNote = null,
            pendingExtraAmountRequestedAt = null,
            lastActivityAt = now
        )
        problemDao.updateProblem(updated)
        FirebaseSyncManager.syncProblem(updated)

        problem.acceptedSolverId?.let { sId ->
            val solverNotif = NotificationEntity(
                id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                userId = sId,
                title = "অতিরিক্ত বিল প্রত্যাখ্যাত ❌",
                message = "ক্লায়েন্ট আপনার অতিরিক্ত বিলের অনুরোধ প্রত্যাখ্যান করেছেন।",
                relatedProblemId = problem.id,
                targetType = "problem",
                targetId = problem.id
            )
            notificationDao.insertNotification(solverNotif)
            FirebaseSyncManager.syncNotification(solverNotif)
        }

        sendMessage(
            problemId = problem.id,
            senderId = problem.userId,
            receiverId = problem.acceptedSolverId ?: "",
            senderName = problem.userName,
            content = "❌ অতিরিক্ত বিলের অনুরোধ প্রত্যাখ্যান করা হয়েছে।"
        )
    }

    suspend fun cleanupCorruptedCommissionRates(): Int {
        val allProblems = problemDao.getAllProblems().firstOrNull() ?: emptyList()
        var fixedCount = 0
        allProblems.forEach { problem ->
            // যেসব জব এখনো কোনো সলভার অ্যাক্সেপ্ট করেনি (status == "OPEN", acceptedSolverId == null),
            // কিন্তু appliedCommissionRate ইতিমধ্যে সেট হয়ে আছে — এগুলো null-এ ফিরিয়ে দেওয়া
            if (problem.status == "OPEN" && problem.acceptedSolverId == null && problem.appliedCommissionRate != null) {
                val fixed = problem.copy(appliedCommissionRate = null)
                problemDao.updateProblem(fixed)
                FirebaseSyncManager.syncProblem(fixed)
                fixedCount++
            }
        }
        return fixedCount
    }

    suspend fun adminForceCancelInstantJob(problemId: String, reason: String, targetAction: String = "CANCEL") {
        val problem = problemDao.getProblemById(problemId) ?: return
        val now = System.currentTimeMillis()

        when (targetAction) {
            "REBROADCAST" -> {
                val updated = problem.copy(
                    isInstantJob = true,
                    jobStatus = "BROADCASTING",
                    status = "PENDING",
                    acceptedSolverId = null,
                    acceptedSolverName = null,
                    solverLiveLat = null,
                    solverLiveLng = null,
                    solverLiveUpdatedAt = null,
                    arrivedAt = null,
                    jobStartedAt = null,
                    lastActivityAt = now
                )
                problemDao.updateProblem(updated)
                FirebaseSyncManager.syncProblem(updated)
                logAdminAction("INSTANT_JOB_REBROADCAST", problem.id, problem.title, "Reason: $reason")

                val userNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = problem.userId,
                    title = "জরুরি জব পুনরায় ব্রডকাস্ট করা হয়েছে ⚡",
                    message = "অ্যাডমিন কর্তৃক আপনার জরুরি জবটি নতুন করে ব্রডকাস্ট করা হয়েছে। কারণ: $reason",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(userNotif)
                FirebaseSyncManager.syncNotification(userNotif)
            }
            "TO_NORMAL_BIDDING" -> {
                val updated = problem.copy(
                    isInstantJob = false,
                    jobStatus = null,
                    status = "PENDING",
                    acceptedSolverId = null,
                    acceptedSolverName = null,
                    solverLiveLat = null,
                    solverLiveLng = null,
                    solverLiveUpdatedAt = null,
                    arrivedAt = null,
                    jobStartedAt = null,
                    lastActivityAt = now
                )
                problemDao.updateProblem(updated)
                FirebaseSyncManager.syncProblem(updated)
                logAdminAction("INSTANT_JOB_TO_NORMAL_BIDDING", problem.id, problem.title, "Converted to normal bidding. Reason: $reason")

                val userNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = problem.userId,
                    title = "কাজটি সাধারণ বিডিংয়ে রূপান্তর করা হয়েছে 📋",
                    message = "জরুরি জবটি সাধারণ বিডিং তালিকায় পাঠানো হয়েছে। কারণ: $reason",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(userNotif)
                FirebaseSyncManager.syncNotification(userNotif)
            }
            else -> { // CANCEL
                val updated = problem.copy(
                    status = "CANCELLED",
                    jobStatus = "CANCELLED",
                    lastActivityAt = now
                )
                problemDao.updateProblem(updated)
                FirebaseSyncManager.syncProblem(updated)
                logAdminAction("FORCE_CANCEL_INSTANT_JOB", problem.id, problem.title, "Reason: $reason")

                val userNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = problem.userId,
                    title = "জরুরি কাজ বাতিল (অ্যাডমিন) ❌",
                    message = "অ্যাডমিন কর্তৃক \"${problem.title}\" কাজটি বাতিল করা হয়েছে। কারণ: $reason",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(userNotif)
                FirebaseSyncManager.syncNotification(userNotif)

                problem.acceptedSolverId?.let { sId ->
                    val solverNotif = NotificationEntity(
                        id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                        userId = sId,
                        title = "জরুরি কাজ বাতিল (অ্যাডমিন) ❌",
                        message = "অ্যাডমিন কর্তৃক \"${problem.title}\" কাজটি বাতিল করা হয়েছে। কারণ: $reason",
                        relatedProblemId = problem.id,
                        targetType = "problem",
                        targetId = problem.id
                    )
                    notificationDao.insertNotification(solverNotif)
                    FirebaseSyncManager.syncNotification(solverNotif)
                }
            }
        }
    }

    suspend fun checkAndExpireInstantJobs(): Int {
        val timeoutSeconds = platformSettingDao.getSetting("instant_job_broadcast_timeout_seconds")?.toLongOrNull() ?: 300L
        val timeoutMillis = timeoutSeconds * 1000L
        val now = System.currentTimeMillis()

        val allProblems = problemDao.getAllProblemsList()
        val broadcastingJobs = allProblems.filter {
            it.isInstantJob && it.jobStatus == "BROADCASTING" && !it.isUserDeleted && it.status != "CANCELLED" && it.status != "COMPLETED" && it.solverCancelledNotice.isNullOrBlank()
        }

        var expiredCount = 0
        for (problem in broadcastingJobs) {
            val timerStart = problem.broadcastTimerStartedAt ?: problem.createdAt
            if (timerStart > 0L && (timerStart + timeoutMillis) <= now) {
                val updated = problem.copy(
                    jobStatus = "CANCELLED",
                    isUserDeleted = true,
                    status = "CANCELLED",
                    lastActivityAt = now
                )
                problemDao.updateProblem(updated)
                FirebaseSyncManager.syncProblem(updated)

                // Cancel all pending bids & notify solvers
                val problemBids = bidDao.getBidsForProblemSync(problem.id)
                val progressStep = problem.calculateProgressStep()
                for (bid in problemBids) {
                    if (bid.status == "PENDING") {
                        val updatedBid = bid.copy(status = "CANCELLED", progressAtCancel = progressStep)
                        bidDao.updateBid(updatedBid)
                        FirebaseSyncManager.syncBid(updatedBid)

                        val solverNotif = NotificationEntity(
                            id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                            userId = bid.solverId,
                            title = "জরুরি জবটি বাতিল হয়েছে ⏱️",
                            message = "\"${problem.title}\" কাজের সময়সীমা শেষ হওয়ায় পোস্টটি বাতিল হয়ে গেছে।",
                            relatedProblemId = problem.id,
                            targetType = "problem",
                            targetId = problem.id
                        )
                        notificationDao.insertNotification(solverNotif)
                        FirebaseSyncManager.syncNotification(solverNotif)
                    }
                }

                // F.2: User notification
                val userNotif = NotificationEntity(
                    id = "NOTIF_${UUID.randomUUID().toString().take(8)}",
                    userId = problem.userId,
                    title = "জরুরি পোস্ট বাতিল ⏱️",
                    message = "কোনো সলভার সময়মতো বিড না দেওয়ায় আপনার জরুরি পোস্টটি বাতিল হয়ে গেছে।",
                    relatedProblemId = problem.id,
                    targetType = "problem",
                    targetId = problem.id
                )
                notificationDao.insertNotification(userNotif)
                FirebaseSyncManager.syncNotification(userNotif)

                expiredCount++
            }
        }
        return expiredCount
    }

    companion object {
        fun resolveSettlementAmounts(problem: ProblemEntity, escrow: EscrowEntity?): Pair<Double, Double> {
            val baseAmount = escrow?.baseAmount?.takeIf { it > 0.0 }
                ?: problem.acceptedAmount?.takeIf { it > 0.0 }
                ?: problem.minBudget.takeIf { it > 0.0 }
                ?: 0.0
            val extraAmount = if (problem.releaseRequestExtraAmount > 0.0) {
                problem.releaseRequestExtraAmount
            } else if (problem.confirmedExtraAmountTotal > 0.0) {
                problem.confirmedExtraAmountTotal
            } else {
                escrow?.extraAmount ?: 0.0
            }
            return Pair(baseAmount, extraAmount)
        }
    }

    fun resolveSettlementAmounts(problem: ProblemEntity, escrow: EscrowEntity?): Pair<Double, Double> {
        return SomadhanRepository.resolveSettlementAmounts(problem, escrow)
    }
}


