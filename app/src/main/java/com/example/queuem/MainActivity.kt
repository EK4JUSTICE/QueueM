package com.example.queuem

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Queue
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import androidx.compose.runtime.collectAsState
import com.example.queuem.data.model.QueueRequest
import com.example.queuem.ui.auth.AuthViewModel
import com.example.queuem.ui.theme.auth.LoginScreen
import com.example.queuem.ui.theme.auth.RegisterScreen
import com.example.queuem.ui.theme.Institute.LocationSelectionScreen
import com.example.queuem.ui.theme.Notification.NotificationHelper
import com.example.queuem.ui.theme.Notification.NotificationScreen
import com.example.queuem.ui.theme.QueueMTheme
import com.example.queuem.ui.theme.Service.ServiceSelectionScreen
import com.example.queuem.ui.theme.Status.QueueStatusScreen
import com.example.queuem.ui.theme.WaitingRoom.WaitingRoomScreen
import com.example.queuem.ui.theme.home.DashboardScreen
import com.example.queuem.ui.theme.queue.JoinQueueScreen
import com.example.queuem.ui.theme.splashscreen.SplashScreen

sealed class BottomBarScreen(
    val route: String,
    val title: String,
    val icon: ImageVector
) {
    object Home : BottomBarScreen("home", "Home", Icons.Default.Home)
    object Status : BottomBarScreen("status", "Status", Icons.Default.Queue)
    object Notifications : BottomBarScreen("notifications", "Alerts", Icons.Default.Notifications)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        
        // Initialize Notification Channel
        NotificationHelper.createNotificationChannel(this)

        setContent {
            QueueMTheme {
                val context = LocalContext.current
                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestPermission()
                ) { isGranted ->
                    // Handle permission result if needed
                }

                LaunchedEffect(Unit) {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                context,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) != PackageManager.PERMISSION_GRANTED
                        ) {
                            permissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    }
                }

                val navController = rememberNavController()
                val authViewModel: AuthViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
                val queueViewModel: com.example.queuem.ui.queue.QueueViewModel = androidx.lifecycle.viewmodel.compose.viewModel()

                val screens = listOf(
                    BottomBarScreen.Home,
                    BottomBarScreen.Status,
                    BottomBarScreen.Notifications
                )
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentDestination = navBackStackEntry?.destination

                // Determine if bottom bar should be visible
                val showBottomBar = screens.any { it.route == currentDestination?.route }

                Scaffold(
                    bottomBar = {
                        if (showBottomBar) {
                            NavigationBar {
                                screens.forEach { screen ->
                                    NavigationBarItem(
                                        icon = { Icon(screen.icon, contentDescription = null) },
                                        label = { Text(screen.title) },
                                        selected = currentDestination?.hierarchy?.any { it.route == screen.route } == true,
                                        onClick = {
                                            navController.navigate(screen.route) {
                                                popUpTo(navController.graph.findStartDestination().id) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                ) { innerPadding ->
                    NavHost(
                        navController = navController,
                        startDestination = "splash",
                        modifier = Modifier.padding(innerPadding)
                    ) {
                        composable("splash") {
                            SplashScreen(onTimeout = {
                                if (authViewModel.isUserLoggedIn()) {
                                    navController.navigate(BottomBarScreen.Home.route) {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                } else {
                                    navController.navigate("register") {
                                        popUpTo("splash") { inclusive = true }
                                    }
                                }
                            })
                        }
                        composable("register") {
                            RegisterScreen(
                                onRegisterSuccess = {
                                    navController.navigate("login")
                                },
                                onNavigateToLogin = {
                                    navController.navigate("login")
                                }
                            )
                        }
                        composable("login") {
                            LoginScreen(
                                onLoginSuccess = {
                                    navController.navigate(BottomBarScreen.Home.route) {
                                        popUpTo("login") { inclusive = true }
                                        popUpTo("register") { inclusive = true }
                                    }
                                },
                                onNavigateToRegister = {
                                    navController.navigate("register")
                                }
                            )
                        }
                        composable("location_selection") {
                            val activeRequest by queueViewModel.activeRequest.collectAsState()
                            LocationSelectionScreen(
                                onInstitutionSelected = { institution ->
                                    navController.navigate("service_selection/${institution.id}/${institution.name}")
                                },
                                onActiveRequestDetected = {
                                    if (activeRequest?.ticketNumber == null) {
                                        navController.navigate("waiting_room/${activeRequest?.locationName}/${activeRequest?.serviceName}") {
                                            popUpTo("location_selection") { inclusive = true }
                                        }
                                    } else {
                                        navController.navigate(BottomBarScreen.Home.route) {
                                            popUpTo("location_selection") { inclusive = true }
                                        }
                                    }
                                }
                            )
                        }
                        composable(BottomBarScreen.Home.route) {
                            val activeRequest = queueViewModel.activeRequest.collectAsState().value
                            val user by authViewModel.currentUser.collectAsState()
                            var userName by remember { mutableStateOf("User") }
                            
                            LaunchedEffect(user) {
                                user?.let { firebaseUser ->
                                    userName = firebaseUser.displayName ?: "User"
                                    val result = authViewModel.getUserDetails(firebaseUser.uid)
                                    if (result.isSuccess) {
                                        val name = result.getOrNull()?.get("name") as? String
                                        if (!name.isNullOrBlank()) userName = name
                                    }
                                }
                            }

                            DashboardScreen(
                                activeRequest = activeRequest,
                                userName = userName,
                                onNavigateToSearch = {
                                    navController.navigate("location_selection")
                                },
                                onNavigateToStatus = {
                                    navController.navigate(BottomBarScreen.Status.route)
                                },
                                onLeaveQueue = {
                                    activeRequest?.id?.let { id ->
                                        queueViewModel.leaveQueue(id)
                                    }
                                }
                            )
                        }
                        composable(BottomBarScreen.Status.route) {
                            val activeRequest = queueViewModel.activeRequest.collectAsState().value
                            QueueStatusScreen(
                                activeRequest = activeRequest,
                                onLeaveQueue = {
                                    activeRequest?.id?.let { id ->
                                        queueViewModel.leaveQueue(id)
                                    }
                                    navController.navigate("location_selection") {
                                        popUpTo(BottomBarScreen.Home.route) { inclusive = true }
                                    }
                                },
                                onViewDashboard = {
                                    navController.navigate(BottomBarScreen.Home.route)
                                }
                            )
                        }
                        composable(BottomBarScreen.Notifications.route) {
                            NotificationScreen(
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = "service_selection/{institutionId}/{institutionName}",
                            arguments = listOf(
                                navArgument("institutionId") { type = NavType.StringType },
                                navArgument("institutionName") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val institutionId = backStackEntry.arguments?.getString("institutionId") ?: ""
                            val institutionName = backStackEntry.arguments?.getString("institutionName") ?: ""
                            ServiceSelectionScreen(
                                institutionId = institutionId,
                                institutionName = institutionName,
                                onServiceSelected = { service ->
                                    navController.navigate("join_queue/$institutionName/${service.name}")
                                },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = "join_queue/{locationName}/{serviceName}",
                            arguments = listOf(
                                navArgument("locationName") { type = NavType.StringType },
                                navArgument("serviceName") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val locationName = backStackEntry.arguments?.getString("locationName") ?: ""
                            val serviceName = backStackEntry.arguments?.getString("serviceName") ?: ""
                            JoinQueueScreen(
                                locationName = locationName,
                                serviceName = serviceName,
                                onJoinQueueClick = { location ->
                                    queueViewModel.joinQueue(
                                        locationName = locationName,
                                        serviceName = serviceName,
                                        currentLocation = location,
                                        onSuccess = {
                                            navController.navigate("waiting_room/$locationName/$serviceName") {
                                                popUpTo("location_selection") { inclusive = true }
                                            }
                                        },
                                        onError = { message ->
                                            android.widget.Toast.makeText(context, "Error: $message", android.widget.Toast.LENGTH_LONG).show()
                                        }
                                    )
                                },
                                onBackClick = { navController.popBackStack() }
                            )
                        }
                        composable(
                            route = "waiting_room/{locationName}/{serviceName}",
                            arguments = listOf(
                                navArgument("locationName") { type = NavType.StringType },
                                navArgument("serviceName") { type = NavType.StringType }
                            )
                        ) { backStackEntry ->
                            val locationName = backStackEntry.arguments?.getString("locationName") ?: ""
                            val serviceName = backStackEntry.arguments?.getString("serviceName") ?: ""
                            
                            val activeRequest by queueViewModel.activeRequest.collectAsState()
                            var hasNavigatedAway by remember { mutableStateOf(false) }
                            
                            LaunchedEffect(activeRequest?.ticketNumber) {
                                val ticket = activeRequest?.ticketNumber
                                if (!hasNavigatedAway && ticket != null && ticket.isNotBlank()) {
                                    android.util.Log.d("MainActivity", "Approval detected! Navigating to Dashboard once.")
                                    hasNavigatedAway = true
                                    
                                    NotificationHelper.showSystemNotification(
                                        context,
                                        "Approved!",
                                        "Your request at ${activeRequest?.locationName ?: locationName} has been approved. Ticket: $ticket"
                                    )

                                    navController.navigate(BottomBarScreen.Home.route) {
                                        popUpTo("waiting_room/{locationName}/{serviceName}") { inclusive = true }
                                        launchSingleTop = true
                                    }
                                }
                            }

                            WaitingRoomScreen(
                                locationName = activeRequest?.locationName ?: locationName,
                                serviceName = activeRequest?.serviceName ?: serviceName,
                                status = activeRequest?.status ?: "pending",
                                ticketNumber = activeRequest?.ticketNumber,
                                requestId = activeRequest?.id,
                                onLeaveQueue = {
                                    activeRequest?.id?.let { id ->
                                        queueViewModel.leaveQueue(id)
                                    }
                                    navController.popBackStack("location_selection", inclusive = false)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
