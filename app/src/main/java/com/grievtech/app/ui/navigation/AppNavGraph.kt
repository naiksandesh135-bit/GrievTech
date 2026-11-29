package com.grievtech.app.ui.navigation

import android.Manifest
import android.os.Build
import android.util.Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavController
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.navArgument
import com.grievtech.app.data.model.UserRole
import com.grievtech.app.ui.admin.AdminViewModel
import com.grievtech.app.ui.admin.AnalyticsViewModel
import com.grievtech.app.ui.auth.AuthViewModel
import com.grievtech.app.ui.notifications.NotificationViewModel
import com.grievtech.app.ui.screens.AdminAnalyticsScreen
import com.grievtech.app.ui.screens.AdminComplaintDetailScreen
import com.grievtech.app.ui.screens.AdminFeedbackScreen
import com.grievtech.app.ui.screens.AdminHomeScreen
import com.grievtech.app.ui.screens.AdminMapScreen
import com.grievtech.app.ui.screens.CitizenHomeScreen
import com.grievtech.app.ui.screens.ComplaintDetailScreen
import com.grievtech.app.ui.screens.FeedbackScreen
import com.grievtech.app.ui.screens.LandingScreen
import com.grievtech.app.ui.screens.LoginScreen
import com.grievtech.app.ui.screens.NotificationsScreen
import com.grievtech.app.ui.screens.OnboardingScreen
import com.grievtech.app.ui.screens.RegisterScreen
import com.grievtech.app.ui.screens.SplashScreen
import com.grievtech.app.ui.screens.SubmitComplaintScreen
import com.grievtech.app.ui.screens.TrackComplaintScreen
import com.grievtech.app.ui.screens.TrackEntryScreen
import com.grievtech.app.ui.session.AuthState
import com.grievtech.app.ui.session.SessionViewModel
import com.grievtech.app.ui.submit.SubmitViewModel
import com.grievtech.app.util.LanguageManager

@Composable
fun AppNavGraph(
    navController: NavHostController,
    languageManager: LanguageManager,
    modifier: Modifier = Modifier,
    sessionViewModel: SessionViewModel = hiltViewModel()
) {
    val authState by sessionViewModel.authState.collectAsState()
    val hasSeenOnboarding by languageManager.hasSeenOnboarding.collectAsState(initial = true)

    // AdminDiag Navigation Audit
    DisposableEffect(navController) {
        val listener = NavController.OnDestinationChangedListener { _, destination, _ ->
            val currentRoute = destination.route ?: "unknown"
            Log.d("AdminDiag", "nav -> $currentRoute")
        }
        navController.addOnDestinationChangedListener(listener)
        onDispose {
            navController.removeOnDestinationChangedListener(listener)
        }
    }

    // Explicit Logout Listener (Triggers navigation to Landing ONLY on user sign-out)
    LaunchedEffect(Unit) {
        sessionViewModel.signOutEvent.collect {
            navController.navigate(Screen.Landing.route) {
                popUpTo(0) { inclusive = true }
                launchSingleTop = true
            }
        }
    }

    NavHost(
        navController = navController,
        startDestination = Screen.Splash.route,
        modifier = modifier
    ) {
        composable(Screen.Splash.route) {
            SplashScreen(
                sessionViewModel = sessionViewModel,
                onNavigateNext = { state ->
                    if (!hasSeenOnboarding) {
                        navController.navigate(Screen.Onboarding.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    } else {
                        when (state) {
                            is AuthState.Citizen -> {
                                navController.navigate(Screen.CitizenHome.route) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                            is AuthState.Admin -> {
                                navController.navigate(Screen.AdminHome.route) {
                                    popUpTo(navController.graph.id) { inclusive = true }
                                    launchSingleTop = true
                                }
                            }
                            is AuthState.Unauthenticated -> {
                                navController.navigate(Screen.Landing.route) {
                                    popUpTo(Screen.Splash.route) { inclusive = true }
                                }
                            }
                            is AuthState.Loading -> {}
                        }
                    }
                }
            )
        }

        composable(Screen.Onboarding.route) {
            OnboardingScreen(
                languageManager = languageManager,
                onOnboardingFinished = {
                    val destination = when (authState) {
                        is AuthState.Citizen -> Screen.CitizenHome.route
                        is AuthState.Admin -> Screen.AdminHome.route
                        else -> Screen.Landing.route
                    }
                    navController.navigate(destination) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            )
        }

        composable(Screen.Landing.route) {
            LandingScreen(
                languageManager = languageManager,
                onNavigateToLogin = { role ->
                    navController.navigate("${Screen.Login.route}?role=$role")
                },
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onNavigateToTrack = {
                    navController.navigate(Screen.TrackEntry.route)
                }
            )
        }

        composable(
            route = "${Screen.Login.route}?role={role}",
            arguments = listOf(navArgument("role") { defaultValue = "CITIZEN" })
        ) { backStackEntry ->
            val role = backStackEntry.arguments?.getString("role") ?: "CITIZEN"
            val authViewModel: AuthViewModel = hiltViewModel()
            LoginScreen(
                initialRole = role,
                viewModel = authViewModel,
                onLoginSuccess = { userRole ->
                    sessionViewModel.fetchProfile()
                    val destination = if (userRole == UserRole.ADMIN) Screen.AdminHome.route else Screen.CitizenHome.route
                    navController.navigate(destination) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToRegister = {
                    navController.navigate(Screen.Register.route)
                },
                onBackClick = { navController.navigateUp() }
            )
        }

        composable(Screen.Register.route) {
            val authViewModel: AuthViewModel = hiltViewModel()
            RegisterScreen(
                viewModel = authViewModel,
                onRegisterSuccess = {
                    sessionViewModel.fetchProfile()
                    navController.navigate(Screen.CitizenHome.route) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                },
                onNavigateToLogin = {
                    navController.navigate(Screen.Login.route)
                }
            )
        }

        composable(Screen.TrackEntry.route) {
            TrackEntryScreen(
                languageManager = languageManager,
                onTrackSubmitted = { trackingId ->
                    navController.navigate(Screen.TrackComplaint.createRoute(trackingId))
                },
                onBackClick = { navController.navigateUp() }
            )
        }

        composable(Screen.CitizenHome.route) {
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { _ -> }

            LaunchedEffect(Unit) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
            }

            when (authState) {
                is AuthState.Admin -> {
                    LaunchedEffect(authState) {
                        navController.navigate(Screen.AdminHome.route) {
                            popUpTo(Screen.CitizenHome.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                is AuthState.Citizen -> {
                    val profile = (authState as AuthState.Citizen).profile
                    CitizenHomeScreen(
                        userProfile = profile,
                        onLogoutClick = {
                            sessionViewModel.signOut()
                        },
                        onSubmitComplaintClick = {
                            navController.navigate(Screen.SubmitComplaint.route)
                        },
                        onTrackComplaintsClick = {
                            navController.navigate(Screen.TrackEntry.route)
                        },
                        onComplaintClick = { id -> navController.navigate(Screen.ComplaintDetail.createRoute(id)) },
                        onFeedbackClick = { navController.navigate(Screen.Feedback.route) },
                        onNotificationClick = { navController.navigate(Screen.Notifications.route) },
                        onChatClick = { navController.navigate(Screen.Chat.route) }
                    )
                }
                else -> {
                    val profile = (authState as? AuthState.Citizen)?.profile
                    CitizenHomeScreen(
                        userProfile = profile,
                        onLogoutClick = {
                            sessionViewModel.signOut()
                        },
                        onSubmitComplaintClick = {
                            navController.navigate(Screen.SubmitComplaint.route)
                        },
                        onTrackComplaintsClick = {
                            navController.navigate(Screen.TrackEntry.route)
                        },
                        onComplaintClick = { id -> navController.navigate(Screen.ComplaintDetail.createRoute(id)) },
                        onFeedbackClick = { navController.navigate(Screen.Feedback.route) },
                        onNotificationClick = { navController.navigate(Screen.Notifications.route) },
                        onChatClick = { navController.navigate(Screen.Chat.route) }
                    )
                }
            }
        }

        composable(Screen.SubmitComplaint.route) {
            val submitViewModel: SubmitViewModel = hiltViewModel()
            SubmitComplaintScreen(
                viewModel = submitViewModel,
                languageManager = languageManager,
                onNavigateToTrack = { trackingId ->
                    navController.navigate(Screen.TrackComplaint.createRoute(trackingId)) {
                        popUpTo(Screen.CitizenHome.route)
                    }
                },
                onBackClick = { navController.navigateUp() },
                onNavigateHome = {
                    navController.navigate(Screen.CitizenHome.route) {
                        popUpTo(Screen.CitizenHome.route) { inclusive = true }
                    }
                }
            )
        }

        composable(
            route = Screen.TrackComplaint.route,
            arguments = listOf(navArgument("trackingId") { type = NavType.StringType; defaultValue = "GT-000000" })
        ) { backStackEntry ->
            val trackingId = backStackEntry.arguments?.getString("trackingId") ?: "GT-000000"
            TrackComplaintScreen(
                trackingId = trackingId,
                onBackClick = { navController.navigateUp() }
            )
        }

        composable(
            route = Screen.ComplaintDetail.route,
            arguments = listOf(navArgument("complaintId") { type = NavType.StringType })
        ) { backStackEntry ->
            val complaintId = backStackEntry.arguments?.getString("complaintId") ?: ""
            ComplaintDetailScreen(
                complaintId = complaintId,
                onBackClick = { navController.navigateUp() }
            )
        }

        composable(Screen.AdminHome.route) { backStackEntry ->
            val adminViewModel: AdminViewModel = hiltViewModel(backStackEntry)
            when (authState) {
                is AuthState.Citizen -> {
                    LaunchedEffect(authState) {
                        navController.navigate(Screen.CitizenHome.route) {
                            popUpTo(Screen.AdminHome.route) { inclusive = true }
                            launchSingleTop = true
                        }
                    }
                }
                is AuthState.Admin -> {
                    val profile = (authState as AuthState.Admin).profile
                    AdminHomeScreen(
                        userProfile = profile,
                        viewModel = adminViewModel,
                        onLogoutClick = {
                            sessionViewModel.signOut()
                        },
                        onNavigateToAnalytics = {
                            navController.navigate(Screen.AdminAnalytics.route) {
                                launchSingleTop = true
                            }
                        },
                        onComplaintClick = { id ->
                            navController.navigate(Screen.AdminComplaintDetail.createRoute(id))
                        },
                        onBackClick = { navController.navigateUp() },
                        onNavigateToFeedback = {
                            navController.navigate(Screen.AdminFeedback.route)
                        },
                        languageManager = languageManager
                    )
                }
                else -> {
                    val profile = (authState as? AuthState.Admin)?.profile
                    AdminHomeScreen(
                        userProfile = profile,
                        viewModel = adminViewModel,
                        onLogoutClick = {
                            sessionViewModel.signOut()
                        },
                        onNavigateToAnalytics = {
                            navController.navigate(Screen.AdminAnalytics.route) {
                                launchSingleTop = true
                            }
                        },
                        onComplaintClick = { id ->
                            navController.navigate(Screen.AdminComplaintDetail.createRoute(id))
                        },
                        onBackClick = { navController.navigateUp() },
                        onNavigateToFeedback = {
                            navController.navigate(Screen.AdminFeedback.route)
                        },
                        languageManager = languageManager
                    )
                }
            }
        }

        composable(
            route = Screen.AdminComplaintDetail.route,
            arguments = listOf(navArgument("complaintId") { type = NavType.StringType })
        ) { backStackEntry ->
            val complaintId = backStackEntry.arguments?.getString("complaintId") ?: ""
            AdminComplaintDetailScreen(
                complaintId = complaintId,
                onBackClick = { navController.navigateUp() }
            )
        }

        composable(Screen.AdminAnalytics.route) { backStackEntry ->
            val analyticsViewModel: AnalyticsViewModel = hiltViewModel(backStackEntry)
            AdminAnalyticsScreen(
                viewModel = analyticsViewModel,
                languageManager = languageManager,
                onBackClick = { navController.popBackStack() },
                onOpenFullMapClick = { navController.navigate(Screen.AdminMap.route) { launchSingleTop = true } },
                onComplaintClick = { id -> navController.navigate(Screen.AdminComplaintDetail.createRoute(id)) }
            )
        }

        composable(Screen.AdminMap.route) { backStackEntry ->
            val analyticsViewModel: AnalyticsViewModel = hiltViewModel(backStackEntry)
            AdminMapScreen(
                viewModel = analyticsViewModel,
                onBackClick = { navController.popBackStack() },
                onComplaintClick = { id -> navController.navigate(Screen.AdminComplaintDetail.createRoute(id)) }
            )
        }

        composable(Screen.Feedback.route) {
            FeedbackScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.AdminFeedback.route) {
            AdminFeedbackScreen(
                onBackClick = { navController.popBackStack() }
            )
        }

        composable(Screen.Notifications.route) {
            NotificationsScreen(
                onBackClick = { navController.popBackStack() },
                onNavigateToTrack = { trackingId ->
                    navController.navigate(Screen.TrackComplaint.createRoute(trackingId))
                }
            )
        }

        composable(Screen.Chat.route) {
            com.grievtech.app.ui.screens.ChatScreen(
                onBackClick = { navController.popBackStack() },
                onNavigateToTrack = { trackingId ->
                    navController.navigate(Screen.TrackComplaint.createRoute(trackingId))
                }
            )
        }
    }
}
