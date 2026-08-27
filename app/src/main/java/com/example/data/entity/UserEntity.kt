package com.example.data.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val id: String,
    val name: String,
    val displayUid: String = "",
    val phone: String,
    val email: String,
    val password: String,
    val role: String, // "USER", "SOLVER", "ADMIN"
    val latitude: Double,
    val longitude: Double,
    val address: String,
    val profileImageUri: String? = null,
    val isKycVerified: Boolean = false,
    val kycStatus: String = "none", // "none", "pending", "verified", "rejected"
    val kycDocumentType: String? = null,
    val kycDocumentNumber: String? = null,
    val kycDocumentImage: String? = null,
    val kycDocumentFrontImage: String? = null,
    val kycDocumentBackImage: String? = null,
    val kycSelfieImage: String? = null,
    val kycFirstName: String? = null,
    val kycLastName: String? = null,
    val kycAddress: String? = null,
    val kycSubmissionDate: Long? = null,
    val kycRejectReason: String? = null,
    val hasCompletedSolverSetup: Boolean = false,
    val solverCategories: String = "", // comma-separated category IDs e.g. "CAT_ELEC,CAT_PLUMB"
    val favoriteSolverIds: String = "", // comma-separated solver user IDs
    val balance: Double = 0.0,
    val isVerifiedBadge: Boolean = true,
    val isBanned: Boolean = false,
    val isRestricted: Boolean = false,
    val hasUserRole: Boolean = true,
    val hasSolverRole: Boolean = false,
    val linkedAccountId: String? = null,
    val reputationScore: Double = 50.0,
    val freeJobsUsedThisMonth: Int = 0,
    val freeJobsMonthKey: String = "", // format: "yyyy-MM", e.g. "2026-08"
    val cycleJobCount: Int = 0,        // বর্তমান ১০-কাজের সাইকেলে এখন পর্যন্ত সম্পন্ন কাজের সংখ্যা
    val cycleMissCount: Int = 0,       // ঐ সাইকেলে কতটাতে extra bill নিতে পারেনি
    val instantJobNotificationsEnabled: Boolean = true,
    val lastReputationDecayCheckAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis()
)
