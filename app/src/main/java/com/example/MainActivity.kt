package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.SomadhanOrange
import com.example.ui.theme.SomadhanTextPrimary
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.ui.platform.LocalContext
import com.example.ui.components.NoInternetOverlay
import com.example.ui.components.SomadhanActionBanner
import com.example.ui.navigation.Screen
import com.example.util.LocationHelper
import com.example.util.NetworkConnectivityObserver
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AllOpenProblemsScreen
import com.example.ui.screens.BidManagementScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DisputeResultScreen
import com.example.ui.screens.FaqScreen
import com.example.ui.screens.FavoriteSolversScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.InstantJobHistoryScreen
import com.example.ui.screens.InstantJobsScreen
import com.example.ui.screens.JobTrackingScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.MaintenanceScreen
import com.example.ui.screens.MessagesScreen
import com.example.ui.screens.NotificationDetailScreen
import com.example.ui.screens.PostProblemScreen
import com.example.ui.screens.ProblemDetailScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.PublicProfileReviewsScreen
import com.example.ui.screens.PublicProfileScreen
import com.example.ui.screens.RegisterScreen
import com.example.ui.screens.ReputationDetailScreen
import com.example.ui.screens.SolverBalanceWithdrawScreen
import com.example.ui.screens.SolverCategoryPostsScreen
import com.example.ui.screens.SolverCompletedJobsScreen
import com.example.ui.screens.SolverKycScreen
import com.example.ui.screens.SolverMyBidsScreen
import com.example.ui.screens.SolverProblemsScreen
import com.example.ui.screens.SolverReviewsScreen
import com.example.ui.screens.SolverSkillsScreen
import com.example.ui.screens.SomadhanStandardPlaceholderScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SupportCenterScreen
import com.example.ui.screens.TransactionHistoryScreen
import com.example.ui.screens.UserInfoScreen
import com.example.ui.screens.UserProblemsScreen
import com.example.ui.screens.UserReviewsScreen
import com.example.ui.screens.UserWalletScreen
import com.example.ui.screens.WithdrawalHistoryScreen
import com.example.data.entity.ProblemEntity
import com.example.data.entity.UserEntity
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.SomadhanBg
import com.example.ui.theme.SomadhanOrangeLight
import com.example.ui.viewmodel.SomadhanViewModel

fun findUnseenResult(problems: List<ProblemEntity>, user: UserEntity?, dismissedIds: Set<String> = emptySet()): ProblemEntity? {
    if (user == null) return null
    val isSolver = user.role.equals("SOLVER", ignoreCase = true)
    
    // Priority 1: Unseen resolved dispute
    val unseenDispute = problems.firstOrNull { prob ->
        !dismissedIds.contains(prob.id) &&
        prob.isInstantJob && prob.disputeResolvedAt != null &&
        ((isSolver && prob.acceptedSolverId == user.id && !prob.disputeResultSeenBySolver) ||
         (!isSolver && prob.userId == user.id && !prob.disputeResultSeenByUser))
    }
    if (unseenDispute != null) return unseenDispute

    // Priority 2: Unseen normal completion (non-dispute)
    return problems.firstOrNull { prob ->
        !dismissedIds.contains(prob.id) &&
        prob.isInstantJob &&
        (prob.status == "COMPLETED" || prob.jobStatus == "JOB_COMPLETED" || prob.jobStatus == "COMPLETED") &&
        !prob.isDisputed && prob.disputeResolvedAt == null &&
        ((isSolver && prob.acceptedSolverId == user.id && !prob.completionResultSeenBySolver) ||
         (!isSolver && prob.userId == user.id && !prob.completionResultSeenByUser))
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            MyApplicationTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = SomadhanBg
                ) {
                    SomadhanAppNavigation()
                }
            }
        }
    }
}

@Composable
fun SomadhanAppNavigation(
    viewModel: SomadhanViewModel = viewModel()
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val toastMessage by viewModel.uiToast.collectAsStateWithLifecycle()

    // Automatic runtime location permission launcher
    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            viewModel.refreshLiveLocation(showToast = false)
            viewModel.startContinuousLocationTracking()
        }
    }

    LaunchedEffect(Unit) {
        if (!LocationHelper.hasLocationPermission(context)) {
            try {
                locationPermissionLauncher.launch(
                    arrayOf(
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION
                    )
                )
            } catch (_: Throwable) {}
        } else {
            viewModel.refreshLiveLocation(showToast = false)
            viewModel.startContinuousLocationTracking()
        }
    }

        // Real-time network connectivity monitoring
        val connectivityObserver = remember(context) { NetworkConnectivityObserver(context) }
        val isNetworkConnected by connectivityObserver.isConnectedFlow.collectAsStateWithLifecycle(
            initialValue = remember { connectivityObserver.isCurrentlyConnected() }
        )

    var manualOverrideConnected by remember { mutableStateOf<Boolean?>(null) }
    LaunchedEffect(isNetworkConnected) {
        // Reset manual override whenever real-time callback emits a change
        manualOverrideConnected = null
    }

    val isOnline = manualOverrideConnected ?: isNetworkConnected

    val currentUser by viewModel.currentUser.collectAsStateWithLifecycle()
    val allProblems by viewModel.allProblems.collectAsStateWithLifecycle()
    val dismissedDisputeIds by viewModel.dismissedDisputeIds.collectAsStateWithLifecycle()
    val isMaintenanceMode by viewModel.isMaintenanceMode.collectAsStateWithLifecycle()
    val maintenanceMessage by viewModel.maintenanceMessage.collectAsStateWithLifecycle()

    // Phase Y & AD: Automatic Cold-Start & Background Result Check (restricted to Instant Job screens only)
    LaunchedEffect(allProblems, currentUser, dismissedDisputeIds) {
        val user = currentUser
        if (user != null) {
            val unseenProblem = findUnseenResult(allProblems, user, dismissedDisputeIds)
            if (unseenProblem != null) {
                val currentBackStack = navController.currentBackStackEntry
                val currentRoute = currentBackStack?.destination?.route
                val isAuthScreen = currentRoute == null ||
                        currentRoute == Screen.Splash.route ||
                        currentRoute == Screen.Login.route ||
                        currentRoute == Screen.Register.route

                val isInstantJobRelatedScreen = currentRoute != null && (
                        currentRoute.startsWith("instant_jobs") ||
                        currentRoute.startsWith("job_tracking") ||
                        (currentRoute.startsWith("post_problem") && currentRoute.contains("instant=true"))
                )

                val isDispute = unseenProblem.disputeResolvedAt != null
                val targetRoute = if (isDispute) {
                    Screen.DisputeResult.createRoute(unseenProblem.id)
                } else {
                    Screen.JobTracking.createRoute(unseenProblem.id)
                }

                val isAlreadyOnTargetScreen = if (isDispute) {
                    currentRoute?.startsWith("dispute_result") == true &&
                            (currentBackStack.arguments?.getString("problemId") == unseenProblem.id ||
                             currentRoute == targetRoute)
                } else {
                    currentRoute?.startsWith("job_tracking") == true &&
                            (currentBackStack.arguments?.getString("problemId") == unseenProblem.id ||
                             currentRoute == targetRoute)
                }

                if (isInstantJobRelatedScreen && !isAuthScreen && !isAlreadyOnTargetScreen) {
                    navController.navigate(targetRoute) {
                        launchSingleTop = true
                    }
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (currentUser != null && isMaintenanceMode && !currentUser?.role.equals("ADMIN", ignoreCase = true)) {
            MaintenanceScreen(
                maintenanceMessage = maintenanceMessage,
                currentUser = currentUser,
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        } else {
            NavHost(
                navController = navController,
                startDestination = Screen.Splash.route
            ) {
        // 1. Splash Screen
        composable(Screen.Splash.route) {
            SplashScreen(
                isSessionRestored = viewModel.isSessionRestored.collectAsState().value,
                onNavigateNext = {
                    val destination = if (viewModel.currentUser.value != null) {
                        Screen.Home.route
                    } else {
                        Screen.Login.route
                    }
                    navController.navigate(destination) {
                        popUpTo(Screen.Splash.route) { inclusive = true }
                    }
                }
            )
        }

        // 2. Login Screen
        composable(Screen.Login.route) {
            LoginScreen(
                viewModel = viewModel,
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onLoginSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                },
                onAdminLoginSuccess = {
                    navController.navigate(Screen.AdminPanel.route) {
                        popUpTo(Screen.Login.route) { inclusive = true }
                    }
                }
            )
        }

        // 3. Register Screen
        composable(Screen.Register.route) {
            RegisterScreen(
                viewModel = viewModel,
                onNavigateToLogin = {
                    navController.popBackStack()
                },
                onRegisterSuccess = {
                    navController.navigate(Screen.Home.route) {
                        popUpTo(Screen.Register.route) { inclusive = true }
                    }
                }
            )
        }

        val navigateBottomTab: (String) -> Unit = { route ->
            if (route == Screen.Home.route) {
                navController.navigate(Screen.Home.route) {
                    popUpTo(Screen.Home.route) {
                        inclusive = false
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            } else {
                navController.navigate(route) {
                    popUpTo(Screen.Home.route) {
                        saveState = true
                    }
                    launchSingleTop = true
                    restoreState = true
                }
            }
        }

        val bottomNavRoutes = setOf("home", "dashboard", "wallet", "user_wallet", "messages", "profile", "solver_all_posts", "instant_jobs")
        val handleNavigation: (String) -> Unit = { route ->
            if (route == "instant_hub" || route == "instant_jobs" || route == Screen.InstantJobs.route) {
                val user = viewModel.currentUser.value
                val isSolver = user?.role.equals("SOLVER", ignoreCase = true)
                val unseenProblem = findUnseenResult(viewModel.allProblems.value, user)
                if (unseenProblem != null) {
                    val currentBackStack = navController.currentBackStackEntry
                    val currentRoute = currentBackStack?.destination?.route
                    val isDispute = unseenProblem.disputeResolvedAt != null
                    val targetRoute = if (isDispute) {
                        Screen.DisputeResult.createRoute(unseenProblem.id)
                    } else {
                        Screen.JobTracking.createRoute(unseenProblem.id)
                    }
                    val isAlreadyOnTargetScreen = if (isDispute) {
                        currentRoute?.startsWith("dispute_result") == true &&
                                (currentBackStack.arguments?.getString("problemId") == unseenProblem.id || currentRoute == targetRoute)
                    } else {
                        currentRoute?.startsWith("job_tracking") == true &&
                                (currentBackStack.arguments?.getString("problemId") == unseenProblem.id || currentRoute == targetRoute)
                    }
                    if (!isAlreadyOnTargetScreen) {
                        navController.navigate(targetRoute) {
                            launchSingleTop = true
                        }
                    }
                } else if (isSolver) {
                    navigateBottomTab(Screen.InstantJobs.route)
                } else {
                    val activeJob = viewModel.activeInstantJobForUser.value
                        ?: viewModel.allProblems.value.firstOrNull { prob ->
                            prob.isInstantJob &&
                            prob.userId == user?.id &&
                            prob.jobStatus != null &&
                            prob.jobStatus !in listOf("JOB_COMPLETED", "COMPLETED", "CANCELLED") &&
                            prob.status !in listOf("COMPLETED", "CANCELLED")
                        }
                    if (activeJob != null) {
                        navController.navigate(Screen.JobTracking.createRoute(activeJob.id))
                    } else {
                        navController.navigate(Screen.PostProblem.createRoute(instant = true))
                    }
                }
            } else if (bottomNavRoutes.contains(route)) {
                navigateBottomTab(route)
            } else {
                navController.navigate(route)
            }
        }

        // 4. Home Screen (Bottom Nav: "home")
        composable(Screen.Home.route) {
            HomeScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                onPostProblemClick = {
                    navController.navigate(Screen.PostProblem.createRoute(instant = false))
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 5. Post Problem Screen (supports normal mode and emergency instant mode)
        composable(
            route = Screen.PostProblem.route,
            arguments = listOf(
                navArgument("instant") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val isInstant = backStackEntry.arguments?.getBoolean("instant") ?: false
            PostProblemScreen(
                viewModel = viewModel,
                isInstantMode = isInstant,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onHistoryClick = {
                    navController.navigate(Screen.InstantJobHistory.route)
                },
                onProblemCreated = { createdProblemId ->
                    if (isInstant && !createdProblemId.isNullOrBlank()) {
                        navController.navigate(Screen.JobTracking.createRoute(createdProblemId)) {
                            popUpTo(Screen.Home.route) { inclusive = false }
                        }
                    } else {
                        navController.popBackStack()
                    }
                }
            )
        }

        // 5.1 Instant Jobs Screen (Solver side - On/Off Toggle & Live Nearby Broadcast Feed)
        composable(Screen.InstantJobs.route) {
            InstantJobsScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onNavigateBack = { navController.popBackStack() },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 5.1.1 Instant Job History Screen (Completed / Cancelled / Disputed tabs)
        composable(Screen.InstantJobHistory.route) {
            InstantJobHistoryScreen(
                viewModel = viewModel,
                onNavigate = { route -> navController.navigate(route) },
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 5.2 Job Tracking Screen (Live Tracking)
        composable(
            route = Screen.JobTracking.route,
            arguments = listOf(
                navArgument("problemId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val problemId = backStackEntry.arguments?.getString("problemId") ?: ""
            JobTrackingScreen(
                problemId = problemId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigate = { route -> navController.navigate(route) }
            )
        }

        // 5.3 Dispute Result Screen (Mandatory Full-Screen Result)
        composable(
            route = Screen.DisputeResult.route,
            arguments = listOf(
                navArgument("problemId") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val problemId = backStackEntry.arguments?.getString("problemId") ?: ""
            DisputeResultScreen(
                problemId = problemId,
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 6. Problem Detail Screen
        composable(
            route = Screen.ProblemDetail.route,
            arguments = listOf(
                navArgument("problemId") { type = NavType.StringType },
                navArgument("readOnly") {
                    type = NavType.BoolType
                    defaultValue = false
                }
            )
        ) { backStackEntry ->
            val problemId = backStackEntry.arguments?.getString("problemId") ?: ""
            val readOnly = backStackEntry.arguments?.getBoolean("readOnly") ?: false
            ProblemDetailScreen(
                problemId = problemId,
                readOnly = readOnly,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onOpenChat = { chatId ->
                    navController.navigate(Screen.Chat.createRoute(chatId))
                },
                onNavigateToKyc = {
                    navController.navigate(Screen.SolverKyc.route)
                },
                onNavigate = { route ->
                    navController.navigate(route)
                }
            )
        }

        // 7. Messages Screen (Bottom Nav: "messages")
        composable(Screen.Messages.route) {
            MessagesScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onOpenChat = { problemId ->
                    navController.navigate(Screen.Chat.createRoute(problemId))
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 8. Chat Screen
        composable(
            route = Screen.Chat.route,
            arguments = listOf(navArgument("problemId") { type = NavType.StringType })
        ) { backStackEntry ->
            val problemId = backStackEntry.arguments?.getString("problemId") ?: ""
            ChatScreen(
                problemId = problemId,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 9. Dashboard Screen (Bottom Nav: "dashboard")
        composable(Screen.Dashboard.route) {
            DashboardScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onNavigateToCompletedJobs = {
                    navController.navigate(Screen.SolverCompletedJobs.route)
                },
                onNavigateToWithdraw = {
                    navController.navigate(Screen.SolverBalanceWithdraw.route)
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 10. Solver Completed Jobs Screen
        composable(Screen.SolverCompletedJobs.route) {
            SolverCompletedJobsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 10b. Solver All Posts Screen
        composable(Screen.SolverAllPosts.route) {
            com.example.ui.screens.SolverAllPostsScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 10b2. Solver Category Posts Screen
        composable(
            route = Screen.SolverCategoryPosts.route,
            arguments = listOf(navArgument("categoryId") { type = NavType.StringType })
        ) { backStackEntry ->
            val categoryId = backStackEntry.arguments?.getString("categoryId") ?: ""
            SolverCategoryPostsScreen(
                categoryId = categoryId,
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 10c. Solver Active Jobs Screen
        composable(Screen.SolverActiveJobs.route) {
            SolverProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                initialTab = 0
            )
        }

        // 10d. Solver Own Completed Jobs Screen
        composable(Screen.SolverOwnCompletedJobs.route) {
            SolverProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                initialTab = 1
            )
        }

        // 10e. Solver My Bids Screen
        composable(Screen.SolverMyBids.route) {
            SolverMyBidsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 11. Profile Screen (Bottom Nav: "profile")
        composable(Screen.Profile.route) {
            ProfileScreen(
                viewModel = viewModel,
                onNavigate = handleNavigation,
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                },
                onAdminClick = {
                    navController.navigate(Screen.AdminPanel.route)
                }
            )
        }

        // 12. User Info Screen
        composable(Screen.UserInfo.route) {
            UserInfoScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 13. User Problems Screen
        composable(Screen.UserProblems.route) {
            UserProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 13b. User Active Problems Screen
        composable(Screen.UserActiveProblems.route) {
            UserProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                initialTab = 0
            )
        }

        // 13c. User Completed Problems Screen
        composable(Screen.UserCompletedProblems.route) {
            UserProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                },
                initialTab = 1
            )
        }

        // 14. User Reviews Screen
        composable(Screen.UserReviews.route) {
            UserReviewsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 15. Solver Skills Screen
        composable(Screen.SolverSkills.route) {
            SolverSkillsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 16. Solver KYC Screen
        composable(Screen.SolverKyc.route) {
            SolverKycScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 17. Solver Balance & Withdraw Screen
        composable(Screen.SolverBalanceWithdraw.route) {
            SolverBalanceWithdrawScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigate = handleNavigation
            )
        }

        // 18. Solver Reviews Screen
        composable(Screen.SolverReviews.route) {
            SolverReviewsScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 19. Admin Panel Screen
        composable(Screen.AdminPanel.route) {
            AdminPanelScreen(
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onNavigate = { route ->
                    navController.navigate(route)
                },
                onLogout = {
                    viewModel.logout()
                    navController.navigate(Screen.Login.route) {
                        popUpTo(0) { inclusive = true }
                    }
                }
            )
        }

        // 20. Public Profile Screen
        composable(
            route = Screen.PublicProfile.route,
            arguments = listOf(
                navArgument("userId") { type = NavType.StringType },
                navArgument("role") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: ""
            val role = backStackEntry.arguments?.getString("role")
            PublicProfileScreen(
                userId = userId,
                profileRole = role,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onSeeAllReviewsClick = {
                    navController.navigate(Screen.PublicProfileReviews.createRoute(userId, role))
                },
                onNavigate = { route ->
                    navController.navigate(route)
                }
            )
        }

        // 21. Public Profile Reviews Screen
        composable(
            route = Screen.PublicProfileReviews.route,
            arguments = listOf(
                navArgument("userId") { type = NavType.StringType },
                navArgument("role") {
                    type = NavType.StringType
                    nullable = true
                    defaultValue = null
                }
            )
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: ""
            val role = backStackEntry.arguments?.getString("role")
            PublicProfileReviewsScreen(
                userId = userId,
                profileRole = role,
                viewModel = viewModel,
                onNavigateBack = {
                    navController.popBackStack()
                },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                }
            )
        }

        // 22. Reputation Detail Screen
        composable(
            route = Screen.ReputationDetail.route,
            arguments = listOf(navArgument("userId") { type = NavType.StringType })
        ) { backStackEntry ->
            val userId = backStackEntry.arguments?.getString("userId") ?: ""
            val isOwnProfile = userId == viewModel.currentUser.value?.id
            ReputationDetailScreen(
                viewModel = viewModel,
                userId = userId,
                isOwnProfile = isOwnProfile,
                onNavigateBack = {
                    navController.popBackStack()
                }
            )
        }

        // 23. Notification Detail Screen
        composable(
            route = Screen.NotificationDetail.route,
            arguments = listOf(navArgument("notificationId") { type = NavType.StringType })
        ) { backStackEntry ->
            val notificationId = backStackEntry.arguments?.getString("notificationId") ?: ""
            NotificationDetailScreen(
                viewModel = viewModel,
                notificationId = notificationId,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 24. All Open Problems Screen
        composable(Screen.AllOpenProblems.route) {
            AllOpenProblemsScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onProblemClick = { problemId ->
                    navController.navigate(Screen.ProblemDetail.createRoute(problemId, readOnly = true))
                }
            )
        }

        // 25. Bid Management Screen
        composable(Screen.BidManagement.route) {
            BidManagementScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToChat = { problemId ->
                    navController.navigate(Screen.Chat.createRoute(problemId))
                },
                onNavigateToProblemDetail = { problemId ->
                    val problem = viewModel.allProblems.value.find { it.id == problemId }
                    if (problem?.isInstantJob == true) {
                        navController.navigate(Screen.JobTracking.createRoute(problemId))
                    } else {
                        navController.navigate(Screen.ProblemDetail.createRoute(problemId))
                    }
                }
            )
        }

        // 26. Favorite Solvers Screen
        composable(Screen.FavoriteSolvers.route) {
            FavoriteSolversScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigateToProfile = { userId ->
                    navController.navigate(Screen.PublicProfile.createRoute(userId, "SOLVER"))
                },
                onOpenChat = { problemId ->
                    navController.navigate(Screen.Chat.createRoute(problemId))
                }
            )
        }

        // 27. FAQ Screen
        composable(Screen.FAQ.route) {
            FaqScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onSupportClick = { navController.navigate(Screen.SupportCenter.route) }
            )
        }

        // 28. Support Center Screen
        composable(Screen.SupportCenter.route) {
            SupportCenterScreen(
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 29. Wallet Screen (Bottom Nav: "wallet" & "user_wallet")
        composable(Screen.Wallet.route) {
            UserWalletScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigate = handleNavigation,
                onNavigateToSupport = { navController.navigate(Screen.SupportCenter.route) }
            )
        }
        composable(Screen.UserWallet.route) {
            UserWalletScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() },
                onNavigate = handleNavigation,
                onNavigateToSupport = { navController.navigate(Screen.SupportCenter.route) }
            )
        }

        // 30. Transaction History Screen (Paginated: 10 items/page)
        composable(Screen.TransactionHistory.route) {
            TransactionHistoryScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }

        // 31. Withdrawal History Screen (Paginated: 10 items/page)
        composable(Screen.WithdrawalHistory.route) {
            WithdrawalHistoryScreen(
                viewModel = viewModel,
                onNavigateBack = { navController.popBackStack() }
            )
        }
    }
        }

        SomadhanActionBanner(
            message = toastMessage,
            onDismiss = { viewModel.clearToast() }
        )

        // Real-time No Internet Overlay across entire application
        val isSolver = currentUser?.role == "SOLVER"
        NoInternetOverlay(
            isVisible = !isOnline,
            isSolver = isSolver,
            onDismissOffline = {
                manualOverrideConnected = true
            },
            onRetry = {
                val connected = connectivityObserver.isCurrentlyConnected()
                manualOverrideConnected = connected
                connected
            }
        )
    }
}
