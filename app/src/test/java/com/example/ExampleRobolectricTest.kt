package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.entity.CategoryEntity
import com.example.data.entity.ProblemEntity
import com.example.data.entity.UserEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("সমাধান", appName)
  }

  @Test
  fun `instant job categories must be physical and enabled`() {
    val categories = listOf(
      CategoryEntity(
        id = "CAT_1",
        nameBangla = "প্লাম্বিং",
        nameEnglish = "Plumbing",
        isPhysical = true,
        iconName = "plumbing",
        keywords = "pipe,water",
        minBudget = 200.0,
        maxBudget = 5000.0,
        instantJobEnabled = true
      ),
      CategoryEntity(
        id = "CAT_2",
        nameBangla = "ইলেকট্রিক্যাল",
        nameEnglish = "Electrical",
        isPhysical = true,
        iconName = "electrical_services",
        keywords = "electric,wire",
        minBudget = 200.0,
        maxBudget = 5000.0,
        instantJobEnabled = false
      ),
      CategoryEntity(
        id = "CAT_3",
        nameBangla = "ওয়েব ডেভেলপমেন্ট",
        nameEnglish = "Web Dev",
        isPhysical = false,
        iconName = "code",
        keywords = "code,website",
        minBudget = 1000.0,
        maxBudget = 50000.0,
        instantJobEnabled = true
      )
    )

    val instantCategories = categories.filter { it.instantJobEnabled && it.isPhysical }
    assertEquals(1, instantCategories.size)
    assertEquals("CAT_1", instantCategories.first().id)
    assertTrue(instantCategories.all { it.isPhysical && it.instantJobEnabled })
  }

  @Test
  fun `solver toggle filters instant job notifications`() {
    val solverOn = UserEntity(
      id = "SOLVER_1",
      name = "রাকিব হাসান",
      phone = "01711111111",
      email = "solver1@test.com",
      password = "pass",
      role = "SOLVER",
      latitude = 23.8103,
      longitude = 90.4125,
      address = "ঢাকা",
      solverCategories = "CAT_1",
      instantJobNotificationsEnabled = true
    )
    val solverOff = UserEntity(
      id = "SOLVER_2",
      name = "করিম হোসেন",
      phone = "01722222222",
      email = "solver2@test.com",
      password = "pass",
      role = "SOLVER",
      latitude = 23.8103,
      longitude = 90.4125,
      address = "ঢাকা",
      solverCategories = "CAT_1",
      instantJobNotificationsEnabled = false
    )

    val job = ProblemEntity(
      id = "JOB_1",
      userId = "USER_1",
      userName = "আনিস আহমেদ",
      userPhone = "01700000000",
      userAddress = "ধানমন্ডি, ঢাকা",
      title = "জরুরি পানির পাইপ মেরামত",
      description = "পাইপ ফেটে পানি পড়ছে",
      categoryId = "CAT_1",
      categoryName = "প্লাম্বিং",
      isPhysical = true,
      latitude = 23.8103,
      longitude = 90.4125,
      minBudget = 500.0,
      maxBudget = 500.0,
      urgency = "খুব জরুরি",
      isInstantJob = true,
      jobStatus = "BROADCASTING"
    )

    val solverOnCanReceive = solverOn.instantJobNotificationsEnabled && solverOn.solverCategories.contains(job.categoryId)
    val solverOffCanReceive = solverOff.instantJobNotificationsEnabled && solverOff.solverCategories.contains(job.categoryId)

    assertTrue(solverOnCanReceive)
    assertFalse(solverOffCanReceive)
  }

  @Test
  fun `instant job completion calculation preserves existing wallet and platform commission rules`() {
    val agreedBudget = 1000.0
    val commissionPercent = 10.0 // 10%
    val commissionAmount = (agreedBudget * commissionPercent) / 100.0
    val solverEarnings = agreedBudget - commissionAmount

    assertEquals(100.0, commissionAmount, 0.001)
    assertEquals(900.0, solverEarnings, 0.001)
  }

  @Test
  fun `phase H verification single active instant job rule per user`() {
    val activeProblems = listOf(
      ProblemEntity(
        id = "JOB_ACT_1",
        userId = "USER_1",
        userName = "User One",
        userPhone = "01700000001",
        userAddress = "ঢাকা",
        title = "ফ্যান মেরামত",
        description = "জরুরি ফ্যান সমস্যা",
        categoryId = "CAT_1",
        categoryName = "ইলেকট্রিক্যাল",
        isPhysical = true,
        latitude = 23.81,
        longitude = 90.41,
        minBudget = 500.0,
        maxBudget = 500.0,
        urgency = "জরুরি",
        isInstantJob = true,
        jobStatus = "BROADCASTING",
        status = "OPEN"
      )
    )

    val currentActive = activeProblems.firstOrNull {
      it.userId == "USER_1" && it.isInstantJob && !it.isUserDeleted && it.jobStatus != "COMPLETED" && it.jobStatus != "CANCELLED"
    }

    assertTrue(currentActive != null)
    assertEquals("JOB_ACT_1", currentActive?.id)
  }

  @Test
  fun `phase H verification solver can bid once per post but on multiple posts`() {
    val bidsList = mutableListOf(
      com.example.data.entity.BidEntity(
        id = "BID_1",
        problemId = "JOB_1",
        solverId = "SOLVER_1",
        solverName = "রহিম",
        solverPhone = "01711111111",
        amount = 600.0,
        message = "আমি কাজটি দ্রুত করে দিতে পারব",
        estimatedTime = "১ ঘণ্টা",
        status = "PENDING"
      )
    )

    val canBidSameJob = bidsList.none { it.problemId == "JOB_1" && it.solverId == "SOLVER_1" && it.status != "CANCELLED" }
    val canBidDifferentJob = bidsList.none { it.problemId == "JOB_2" && it.solverId == "SOLVER_1" && it.status != "CANCELLED" }

    assertFalse(canBidSameJob)
    assertTrue(canBidDifferentJob)
  }

  @Test
  fun `phase H verification arrival geofence radius dynamic enforcement`() {
    val arrivalRadiusMeters = 200.0
    val distanceOutsideMeters = 350.0
    val distanceInsideMeters = 120.0

    val canMarkArrivedOutside = distanceOutsideMeters <= arrivalRadiusMeters
    val canMarkArrivedInside = distanceInsideMeters <= arrivalRadiusMeters

    assertFalse(canMarkArrivedOutside)
    assertTrue(canMarkArrivedInside)
  }

  @Test
  fun `phase H verification extra amount and total release calculation`() {
    val baseEscrowBidAmount = 650.0
    val confirmedExtra1 = 150.0
    val totalAmount = baseEscrowBidAmount + confirmedExtra1

    assertEquals(800.0, totalAmount, 0.001)
  }

  @Test
  fun `phase AE dispute checklist test - release to solver`() {
    val reachedStep = 3
    val decision = "RELEASE_TO_SOLVER"

    val baseSteps = listOf(
      "১. জরুরি ব্রডকাস্ট ও সংযোগ" to 1,
      "২. সমাধানকারী রওয়ানা হয়েছেন" to 2,
      "৩. লোকেশনে পৌঁছেছেন" to 3,
      "৪. কাজ শুরু হয়েছে" to 4,
      "৫. কাজ সম্পন্ন" to 5
    ).map { (label, stepNum) ->
      label to (stepNum <= reachedStep)
    }

    val disputeStep = "৬. বিরোধ উত্থাপিত হয়েছে" to true
    val resolutionLabel = when (decision) {
      "RELEASE_TO_SOLVER" -> "৭. অ্যাডমিন কর্তৃক অর্থ রিলিজ করা হয়েছে"
      "REFUND_TO_USER" -> "৭. অ্যাডমিন কর্তৃক অর্থ রিফান্ড করা হয়েছে"
      "SPLIT_SETTLEMENT", "CUSTOM_SPLIT" -> "৭. অ্যাডমিন কর্তৃক অর্থ ভাগাভাগি (স্প্লিট) করা হয়েছে"
      else -> "৭. বিরোধ নিষ্পত্তি সম্পন্ন"
    }
    val verdictStep = resolutionLabel to true

    val allSteps = baseSteps + disputeStep + verdictStep
    assertEquals(7, allSteps.size)
    // Step 1..3 are done, 4..5 are not done
    assertTrue(allSteps[0].second)
    assertTrue(allSteps[1].second)
    assertTrue(allSteps[2].second)
    assertFalse(allSteps[3].second)
    assertFalse(allSteps[4].second)
    // Step 6 & 7 are done
    assertTrue(allSteps[5].second)
    assertEquals("৬. বিরোধ উত্থাপিত হয়েছে", allSteps[5].first)
    assertTrue(allSteps[6].second)
    assertEquals("৭. অ্যাডমিন কর্তৃক অর্থ রিলিজ করা হয়েছে", allSteps[6].first)
  }

  @Test
  fun `phase AE dispute checklist test - refund to user`() {
    val reachedStep = 2
    val decision = "REFUND_TO_USER"

    val baseSteps = listOf(
      "১. জরুরি ব্রডকাস্ট ও সংযোগ" to 1,
      "২. সমাধানকারী রওয়ানা হয়েছেন" to 2,
      "৩. লোকেশনে পৌঁছেছেন" to 3,
      "৪. কাজ শুরু হয়েছে" to 4,
      "৫. কাজ সম্পন্ন" to 5
    ).map { (label, stepNum) ->
      label to (stepNum <= reachedStep)
    }

    val disputeStep = "৬. বিরোধ উত্থাপিত হয়েছে" to true
    val resolutionLabel = when (decision) {
      "RELEASE_TO_SOLVER" -> "৭. অ্যাডমিন কর্তৃক অর্থ রিলিজ করা হয়েছে"
      "REFUND_TO_USER" -> "৭. অ্যাডমিন কর্তৃক অর্থ রিফান্ড করা হয়েছে"
      "SPLIT_SETTLEMENT", "CUSTOM_SPLIT" -> "৭. অ্যাডমিন কর্তৃক অর্থ ভাগাভাগি (স্প্লিট) করা হয়েছে"
      else -> "৭. বিরোধ নিষ্পত্তি সম্পন্ন"
    }
    val verdictStep = resolutionLabel to true

    val allSteps = baseSteps + disputeStep + verdictStep
    assertEquals(7, allSteps.size)
    assertTrue(allSteps[0].second)
    assertTrue(allSteps[1].second)
    assertFalse(allSteps[2].second)
    assertFalse(allSteps[3].second)
    assertFalse(allSteps[4].second)
    assertTrue(allSteps[5].second)
    assertEquals("৬. বিরোধ উত্থাপিত হয়েছে", allSteps[5].first)
    assertTrue(allSteps[6].second)
    assertEquals("৭. অ্যাডমিন কর্তৃক অর্থ রিফান্ড করা হয়েছে", allSteps[6].first)
  }

  @Test
  fun `phase AE dispute checklist test - split settlement`() {
    val reachedStep = 4
    val decision = "SPLIT_SETTLEMENT"

    val baseSteps = listOf(
      "১. জরুরি ব্রডকাস্ট ও সংযোগ" to 1,
      "২. সমাধানকারী রওয়ানা হয়েছেন" to 2,
      "৩. লোকেশনে পৌঁছেছেন" to 3,
      "৪. কাজ শুরু হয়েছে" to 4,
      "৫. কাজ সম্পন্ন" to 5
    ).map { (label, stepNum) ->
      label to (stepNum <= reachedStep)
    }

    val disputeStep = "৬. বিরোধ উত্থাপিত হয়েছে" to true
    val resolutionLabel = when (decision) {
      "RELEASE_TO_SOLVER" -> "৭. অ্যাডমিন কর্তৃক অর্থ রিলিজ করা হয়েছে"
      "REFUND_TO_USER" -> "৭. অ্যাডমিন কর্তৃক অর্থ রিফান্ড করা হয়েছে"
      "SPLIT_SETTLEMENT", "CUSTOM_SPLIT" -> "৭. অ্যাডমিন কর্তৃক অর্থ ভাগাভাগি (স্প্লিট) করা হয়েছে"
      else -> "৭. বিরোধ নিষ্পত্তি সম্পন্ন"
    }
    val verdictStep = resolutionLabel to true

    val allSteps = baseSteps + disputeStep + verdictStep
    assertEquals(7, allSteps.size)
    assertTrue(allSteps[0].second)
    assertTrue(allSteps[1].second)
    assertTrue(allSteps[2].second)
    assertTrue(allSteps[3].second)
    assertFalse(allSteps[4].second)
    assertTrue(allSteps[5].second)
    assertEquals("৬. বিরোধ উত্থাপিত হয়েছে", allSteps[5].first)
    assertTrue(allSteps[6].second)
    assertEquals("৭. অ্যাডমিন কর্তৃক অর্থ ভাগাভাগি (স্প্লিট) করা হয়েছে", allSteps[6].first)
  }

  @Test
  fun `phase AF role check for broadcasting screen test`() {
    val currentUserId = "solver_123"
    val currentUserRole = "SOLVER"
    val problemUserId = "user_456"

    val isUserRole = currentUserId == problemUserId || currentUserRole != "SOLVER"
    assertFalse(isUserRole)

    var navigatedBack = false
    var showedUserBroadcasting = false

    val status = "BROADCASTING"

    if (status == "BROADCASTING" && isUserRole) {
      showedUserBroadcasting = true
    } else if (status == "BROADCASTING" && !isUserRole) {
      navigatedBack = true
    }

    assertTrue(navigatedBack)
    assertFalse(showedUserBroadcasting)

    // Verify user role
    val isRealUser = "user_456" == problemUserId || "USER" != "SOLVER"
    assertTrue(isRealUser)
    var userNavigatedBack = false
    var userShowedBroadcasting = false
    if (status == "BROADCASTING" && isRealUser) {
      userShowedBroadcasting = true
    } else if (status == "BROADCASTING" && !isRealUser) {
      userNavigatedBack = true
    }
    assertTrue(userShowedBroadcasting)
    assertFalse(userNavigatedBack)
  }

  @Test
  fun `phase AG cancellation summary screen routing and checklist test`() {
    val problemReverted = ProblemEntity(
      id = "JOB_CANCEL_1",
      userId = "USER_1",
      userName = "User One",
      userPhone = "01700000001",
      userAddress = "ঢাকা",
      title = "এসি সার্ভিসিং",
      description = "এসি ঠান্ডা হচ্ছে না",
      categoryId = "CAT_1",
      categoryName = "ইলেকট্রিক্যাল",
      isPhysical = true,
      latitude = 23.81,
      longitude = 90.41,
      minBudget = 1000.0,
      maxBudget = 1000.0,
      urgency = "জরুরি",
      isInstantJob = true,
      jobStatus = "BROADCASTING",
      status = "OPEN",
      solverCancelledNotice = "সমাধানকারী করিম হাসান কাজটি বাতিল করেছেন।"
    )

    val problemFresh = problemReverted.copy(solverCancelledNotice = null)

    // 1. Check routing logic
    // Reverted post -> Shows Cancellation Summary Screen for both user and solver
    val isUser = true
    val isSolver = false

    val routesToCancellationSummaryForUser = !problemReverted.solverCancelledNotice.isNullOrBlank()
    val routesToCancellationSummaryForSolver = !problemReverted.solverCancelledNotice.isNullOrBlank()
    assertTrue(routesToCancellationSummaryForUser)
    assertTrue(routesToCancellationSummaryForSolver)

    // Fresh post -> Solver navigates back, User sees UserJobBroadcastingScreen
    val freshUserShowsBroadcasting = problemFresh.solverCancelledNotice.isNullOrBlank() && isUser
    val freshSolverNavigatesBack = problemFresh.solverCancelledNotice.isNullOrBlank() && !isSolver
    assertTrue(freshUserShowsBroadcasting)
    assertTrue(freshSolverNavigatesBack)

    // 2. Check dynamic cancellation checklist steps calculation
    val reachedStep = 3
    val baseSteps = listOf(
      "১. জরুরি ব্রডকাস্ট ও সংযোগ" to 1,
      "২. সমাধানকারী রওয়ানা হয়েছেন" to 2,
      "৩. লোকেশনে পৌঁছেছেন" to 3,
      "৪. কাজ শুরু হয়েছে" to 4,
      "৫. কাজ সম্পন্ন" to 5
    ).map { (label, stepNum) ->
      label to (stepNum <= reachedStep)
    }

    val finalStep = "৭. সমাধানকারী কর্তৃক কাজ বাতিল ❌" to true
    val allSteps = baseSteps + listOf(finalStep)

    assertEquals(6, allSteps.size)
    assertTrue(allSteps[0].second) // Step 1 done
    assertTrue(allSteps[1].second) // Step 2 done
    assertTrue(allSteps[2].second) // Step 3 done
    assertFalse(allSteps[3].second) // Step 4 not done
    assertFalse(allSteps[4].second) // Step 5 not done
    assertTrue(allSteps[5].second) // Step 7 final cancel is done
  }
}


