package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.dao.AdditionalChargeDao
import com.example.data.dao.AdminAuditLogDao
import com.example.data.dao.BidDao
import com.example.data.dao.CategoryDao
import com.example.data.dao.EscrowDao
import com.example.data.dao.FaqDao
import com.example.data.dao.MessageDao
import com.example.data.dao.NotificationDao
import com.example.data.dao.PlatformSettingDao
import com.example.data.dao.ProblemDao
import com.example.data.dao.RatingDao
import com.example.data.dao.ReputationEventDao
import com.example.data.dao.TransactionDao
import com.example.data.dao.UserDao
import com.example.data.dao.WithdrawalDao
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
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserEntity::class,
        CategoryEntity::class,
        ProblemEntity::class,
        BidEntity::class,
        MessageEntity::class,
        RatingEntity::class,
        NotificationEntity::class,
        WithdrawalEntity::class,
        TransactionEntity::class,
        PlatformSettingEntity::class,
        EscrowEntity::class,
        AdditionalChargeEntity::class,
        ReputationEventEntity::class,
        AdminAuditLogEntity::class,
        FaqEntity::class
    ],
    version = 37,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {

    abstract fun userDao(): UserDao
    abstract fun categoryDao(): CategoryDao
    abstract fun problemDao(): ProblemDao
    abstract fun bidDao(): BidDao
    abstract fun messageDao(): MessageDao
    abstract fun ratingDao(): RatingDao
    abstract fun notificationDao(): NotificationDao
    abstract fun withdrawalDao(): WithdrawalDao
    abstract fun transactionDao(): TransactionDao
    abstract fun platformSettingDao(): PlatformSettingDao
    abstract fun escrowDao(): EscrowDao
    abstract fun additionalChargeDao(): AdditionalChargeDao
    abstract fun reputationEventDao(): ReputationEventDao
    abstract fun adminAuditLogDao(): AdminAuditLogDao
    abstract fun faqDao(): FaqDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        val MIGRATION_12_13 = object : Migration(12, 13) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN lastReputationDecayCheckAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_13_14 = object : Migration(13, 14) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE withdrawals ADD COLUMN rejectionReason TEXT")
            }
        }

        val MIGRATION_14_15 = object : Migration(14, 15) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `faqs` (
                        `id` TEXT NOT NULL,
                        `question` TEXT NOT NULL,
                        `answer` TEXT NOT NULL,
                        `displayOrder` INTEGER NOT NULL DEFAULT 0,
                        `isActive` INTEGER NOT NULL DEFAULT 1,
                        `createdAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_15_16 = object : Migration(15, 16) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN favoriteSolverIds TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_16_17 = object : Migration(16, 17) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN hasReleaseRequest INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN releaseRequestExtraAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE problems ADD COLUMN releaseRequestNote TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE problems ADD COLUMN releaseRequestedAt INTEGER")
            }
        }

        val MIGRATION_17_18 = object : Migration(17, 18) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN fileUrl TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileName TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN fileType TEXT")
                db.execSQL("ALTER TABLE messages ADD COLUMN isDirectContractProposal INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN directContractBudget REAL")
                db.execSQL("ALTER TABLE messages ADD COLUMN directContractDuration TEXT")

                db.execSQL("ALTER TABLE problems ADD COLUMN isDirectContract INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN isPublic INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE problems ADD COLUMN directContractStatus TEXT")
                db.execSQL("ALTER TABLE problems ADD COLUMN deadline TEXT NOT NULL DEFAULT ''")
            }
        }

        val MIGRATION_18_19 = object : Migration(18, 19) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN lastActivityAt INTEGER")
                db.execSQL("ALTER TABLE problems ADD COLUMN solverLastSeenAt INTEGER")
                db.execSQL("ALTER TABLE problems ADD COLUMN userLastSeenAt INTEGER")
            }
        }

        val MIGRATION_19_20 = object : Migration(19, 20) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN isDisputed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeReason TEXT")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeInitiatorId TEXT")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeInitiatorRole TEXT")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputedAt INTEGER")
                db.execSQL("ALTER TABLE problems ADD COLUMN isAdminInvolvedInChat INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN adminAssistanceRequestedBy TEXT")
                db.execSQL("ALTER TABLE problems ADD COLUMN adminAssistanceRequestedAt INTEGER")

                db.execSQL("ALTER TABLE messages ADD COLUMN isAdminMessage INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN isDisputeNotice INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_20_21 = object : Migration(20, 21) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN isUserDeleted INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_21_22 = object : Migration(21, 22) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN appliedCommissionRate REAL")
            }
        }

        val MIGRATION_22_23 = object : Migration(22, 23) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE faqs ADD COLUMN targetAudience TEXT NOT NULL DEFAULT 'USER'")
            }
        }

        val MIGRATION_23_24 = object : Migration(23, 24) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE users ADD COLUMN freeJobsUsedThisMonth INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE users ADD COLUMN freeJobsMonthKey TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE users ADD COLUMN cycleJobCount INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE users ADD COLUMN cycleMissCount INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_24_25 = object : Migration(24, 25) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN baseAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN extraAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN baseCommissionAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN extraCommissionAmount REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN extraCommissionApplied INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE transactions ADD COLUMN wasFreeQuotaJob INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_25_26 = object : Migration(25, 26) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE categories ADD COLUMN instantJobEnabled INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE categories ADD COLUMN instantJobRadiusKm REAL NOT NULL DEFAULT 5.0")
                db.execSQL("ALTER TABLE users ADD COLUMN instantJobNotificationsEnabled INTEGER NOT NULL DEFAULT 1")
                db.execSQL("ALTER TABLE problems ADD COLUMN isInstantJob INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN jobStatus TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN broadcastRadiusKm REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN acceptedAt2 INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN onWayAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN arrivedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN jobStartedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN solverLiveLat REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN solverLiveLng REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN solverLiveUpdatedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN userLiveLat REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN userLiveLng REAL DEFAULT NULL")
            }
        }

        val MIGRATION_26_27 = object : Migration(26, 27) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN pendingExtraAmount REAL DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN pendingExtraAmountNote TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN pendingExtraAmountRequestedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN confirmedExtraAmountTotal REAL NOT NULL DEFAULT 0.0")
            }
        }

        val MIGRATION_27_28 = object : Migration(27, 28) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN broadcastTimerStartedAt INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_28_29 = object : Migration(28, 29) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeResolutionDecision TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeResolutionNote TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeResolvedAt INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeProgressAtSettlement INTEGER DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN solverCancelledNotice TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_29_30 = object : Migration(29, 30) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE messages ADD COLUMN isSystemEvent INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE messages ADD COLUMN systemEventType TEXT DEFAULT NULL")
            }
        }

        val MIGRATION_30_31 = object : Migration(30, 31) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeSettledAt INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_31_32 = object : Migration(31, 32) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeResolutionType TEXT DEFAULT NULL")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeResultSeenByUser INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeResultSeenBySolver INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_32_33 = object : Migration(32, 33) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeSplitSolverPercent REAL DEFAULT NULL")
            }
        }

        val MIGRATION_33_34 = object : Migration(33, 34) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN disputeProgressAtRaise INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_34_35 = object : Migration(34, 35) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE problems ADD COLUMN completionResultSeenByUser INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE problems ADD COLUMN completionResultSeenBySolver INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_35_36 = object : Migration(35, 36) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bids ADD COLUMN progressAtCancel INTEGER DEFAULT NULL")
            }
        }

        val MIGRATION_36_37 = object : Migration(36, 37) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE transactions ADD COLUMN type TEXT NOT NULL DEFAULT 'PAYMENT'")
            }
        }

        fun getDatabase(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "somadhan_database"
                )
                    .addMigrations(
                        MIGRATION_12_13, MIGRATION_13_14, MIGRATION_14_15, MIGRATION_15_16,
                        MIGRATION_16_17, MIGRATION_17_18, MIGRATION_18_19, MIGRATION_19_20,
                        MIGRATION_20_21, MIGRATION_21_22, MIGRATION_22_23, MIGRATION_23_24,
                        MIGRATION_24_25, MIGRATION_25_26, MIGRATION_26_27, MIGRATION_27_28,
                        MIGRATION_28_29, MIGRATION_29_30, MIGRATION_30_31, MIGRATION_31_32,
                        MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36,
                        MIGRATION_36_37
                    )
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .addCallback(object : Callback() {
                        override fun onCreate(db: SupportSQLiteDatabase) {
                            super.onCreate(db)
                            CoroutineScope(Dispatchers.IO).launch {
                                getDatabase(context).seedInitialData()
                            }
                        }
                    })
                    .build()
                INSTANCE = instance
                instance
            }
        }
    }

    suspend fun seedInitialData() {
        val categories = listOf(
            CategoryEntity(
                id = "CAT_ELEC",
                nameBangla = "ইলেকট্রিশিয়ান ও ওয়্যারিং",
                nameEnglish = "Electrician & Wiring",
                isPhysical = true,
                iconName = "Bolt",
                keywords = "কারেন্ট,ফ্যান,সুইচ,ওয়্যারিং,শর্ট সার্কিট,বাল্ব,বিদ্যুৎ,wiring,switch,fan,circuit,ac,light,fuse,meter,voltage",
                minBudget = 200.0,
                maxBudget = 2000.0
            ),
            CategoryEntity(
                id = "CAT_PLUMB",
                nameBangla = "প্লাম্বিং ও পাইপফিটিং",
                nameEnglish = "Plumbing & Pipefitting",
                isPhysical = true,
                iconName = "Plumbing",
                keywords = "পানি,ট্যাপ,পাইপ,বেসিন,প্লাম্বার,লিক,লাইল,pipe,leak,tap,basin,commode,faucet,drainage,water",
                minBudget = 250.0,
                maxBudget = 2500.0
            ),
            CategoryEntity(
                id = "CAT_TECH",
                nameBangla = "কম্পিউটার ও আইটি সাপোর্ট",
                nameEnglish = "Computer & IT Support",
                isPhysical = false,
                iconName = "Computer",
                keywords = "উইন্ডোজ,ল্যাপটপ,কম্পিউটার,পিসি,সফটওয়্যার,ইন্সটল,প্রিন্টার,windows,laptop,computer,pc,software,install,slow,ram,ssd,display,printer",
                minBudget = 300.0,
                maxBudget = 3000.0
            ),
            CategoryEntity(
                id = "CAT_AC",
                nameBangla = "এসি ও রেফ্রিজারেটর সার্ভিসিং",
                nameEnglish = "AC & Refrigerator Servicing",
                isPhysical = true,
                iconName = "AcUnit",
                keywords = "এসি,ফ্রিজ,গ্যাস,ঠান্ডা,কুলিং,সার্ভিসিং,ac,fridge,cooling,gas,repair,inverter",
                minBudget = 500.0,
                maxBudget = 5000.0
            ),
            CategoryEntity(
                id = "CAT_HOME",
                nameBangla = "গৃহস্থালি মেরামত ও শিফটিং",
                nameEnglish = "Home Repair & Shifting",
                isPhysical = true,
                iconName = "HomeRepairService",
                keywords = "শিফটিং,রং,ফার্নিচার,কাঠমিস্ত্রি,মেরামত,carpenter,paint,furniture,drill,shifting,door,lock",
                minBudget = 400.0,
                maxBudget = 4000.0
            ),
            CategoryEntity(
                id = "CAT_GRAPHIC",
                nameBangla = "গ্রাফিক ডিজাইন ও ফটো এডিট",
                nameEnglish = "Graphic Design & Photo Edit",
                isPhysical = false,
                iconName = "DesignServices",
                keywords = "লোগো,ব্যানার,পোস্টার,ছবি,এডিটিং,ডিজাইন,logo,banner,poster,photo,photoshop,illustrator,canva,thumbnail",
                minBudget = 200.0,
                maxBudget = 2500.0
            ),
            CategoryEntity(
                id = "CAT_WEB",
                nameBangla = "ওয়েব ডেভেলপমেন্ট ও কোডিং",
                nameEnglish = "Web Development & Coding",
                isPhysical = false,
                iconName = "Code",
                keywords = "ওয়েবসাইট,কোডিং,প্রোগ্রামিং,ওয়েব,এইচটিএমএল,website,web,html,css,javascript,react,wordpress,backend,database,app",
                minBudget = 500.0,
                maxBudget = 10000.0
            ),
            CategoryEntity(
                id = "CAT_TUTOR",
                nameBangla = "হোম ও অনলাইন টিউশন",
                nameEnglish = "Home & Online Tuition",
                isPhysical = true,
                iconName = "School",
                keywords = "টিউশন,পড়ানো,টিচার,ইংরেজি,গণিত,টিউটর,tuition,teacher,math,english,science,physics,study",
                minBudget = 500.0,
                maxBudget = 6000.0
            )
        )
        categoryDao().insertCategories(categories)

        // Seed default platform settings
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "commission_percent", value = "10.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "min_withdrawal", value = "100.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "urgency_levels", value = "সাধারণ,জরুরি,খুব জরুরি"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "maintenance_mode", value = "false"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "maintenance_message", value = "অ্যাপটি বর্তমানে রক্ষণাবেক্ষণের জন্য বন্ধ আছে। কিছুক্ষণ পর আবার চেষ্টা করুন।"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "min_app_version", value = "1"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "physical_category_radius_km", value = "10"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_amount_commission_enabled", value = "true"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_amount_commission_discount_percent", value = "50.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_amount_commission_percent", value = "50.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "free_quota_enabled", value = "true"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "free_quota_reputation_threshold", value = "80.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "free_quota_job_count", value = "10"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_bill_reputation_cap_per_problem", value = "10.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_payment_miss_rule_enabled", value = "true"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_payment_miss_cycle_size", value = "10"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_payment_miss_threshold", value = "3"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "extra_payment_miss_penalty", value = "5.0"))
        // Dynamic Reputation Engine Defaults
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_score_bid_won", value = "0.5"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_cap_daily_bid_won", value = "2.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_score_job_completed", value = "0.5"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_cap_daily_job_completed", value = "2.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_rate_withdrawal_per_100", value = "0.1"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_cap_daily_withdrawal", value = "2.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_score_problem_posted", value = "0.2"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_cap_daily_problem_posted", value = "2.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_score_rating_5_star", value = "1.5"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_score_rating_4_star", value = "0.5"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_cap_daily_rating", value = "2.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_score_kyc_verified", value = "5.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_rating_bad", value = "1.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_job_cancelled", value = "3.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_release_timeout", value = "10.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_inactive_7d", value = "2.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_inactive_30d", value = "5.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_restricted", value = "10.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "rep_penalty_banned", value = "25.0"))
        // Instant Job Defaults
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "instant_job_feature_enabled", value = "true"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "instant_job_default_radius_km", value = "5.0"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "instant_job_broadcast_timeout_seconds", value = "300"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "instant_job_arrival_radius_meters", value = "200"))
        platformSettingDao().insertSetting(PlatformSettingEntity(key = "instant_job_max_active_per_solver", value = "1"))

        // Seed default demo user & solver for instant out-of-the-box readiness
        val demoUser = UserEntity(
            id = "USER_DEMO_01",
            displayUid = "847291053",
            name = "শামীম হোসেন",
            phone = "01700000001",
            email = "shamim@gmail.com",
            password = PasswordHasher.hash("123"),
            role = "USER",
            latitude = 23.8103,
            longitude = 90.4125,
            address = "মিরপুর-১০, ঢাকা",
            isKycVerified = true,
            kycStatus = "verified",
            hasUserRole = true,
            hasSolverRole = false,
            balance = 0.0
        )
        val demoSolver = UserEntity(
            id = "SOLVER_DEMO_01",
            displayUid = "928374165",
            name = "রাকিবুল ইসলাম (সলভার)",
            phone = "01700000002",
            email = "rakib.solver@gmail.com",
            password = PasswordHasher.hash("123"),
            role = "SOLVER",
            latitude = 23.7465,
            longitude = 90.3855,
            address = "ধানমন্ডি, ঢাকা",
            isKycVerified = true,
            kycStatus = "verified",
            hasCompletedSolverSetup = true,
            solverCategories = "CAT_ELEC,CAT_AC,CAT_TECH",
            hasUserRole = true,
            hasSolverRole = true,
            balance = 3450.0
        )
        userDao().insertUser(demoUser)
        userDao().insertUser(demoSolver)

        // Seed sample problem
        val sampleProblem = ProblemEntity(
            id = "PROB_DEMO_01",
            userId = "USER_DEMO_01",
            userName = "শামীম হোসেন",
            userPhone = "01700000001",
            categoryId = "CAT_ELEC",
            categoryName = "ইলেকট্রিশিয়ান ও ওয়্যারিং",
            isPhysical = true,
            title = "ড্রয়িং রুমের ফ্যান ও লাইটের মেইন সুইচ পুড়ে গেছে",
            description = "গত রাতে হঠাৎ স্পার্ক করে সুইচবোর্ড কালো হয়ে গেছে। জরুরি ভিত্তিতে নতুন সুইচ পরিবর্তন ও ওয়্যারিং চেক করা দরকার।",
            latitude = 23.8103,
            longitude = 90.4125,
            userAddress = "মিরপুর-১০, ঢাকা",
            minBudget = 300.0,
            maxBudget = 500.0,
            urgency = "জরুরি",
            bidsCount = 1,
            status = "OPEN"
        )
        problemDao().insertProblem(sampleProblem)

        // Seed sample bid
        val sampleBid = BidEntity(
            id = "BID_DEMO_01",
            problemId = "PROB_DEMO_01",
            solverId = "SOLVER_DEMO_01",
            solverName = "রাকিবুল ইসলাম (সলভার)",
            solverPhone = "01700000002",
            solverRating = 4.9,
            amount = 400.0,
            message = "আমি মিরপুরেই আছি, প্রয়োজনীয় টুলস ও মাল্টিমিটার নিয়ে ৩০ মিনিটের মধ্যে এসে কাজ ঠিক করে দিতে পারব।",
            estimatedTime = "১ ঘণ্টা",
            status = "PENDING"
        )
        bidDao().insertBid(sampleBid)

        // Seed initial FAQ data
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
        faqDao().insertFaqs(defaultFaqs)
    }
}
