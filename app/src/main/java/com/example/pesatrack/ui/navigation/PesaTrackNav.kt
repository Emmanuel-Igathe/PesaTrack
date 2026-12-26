package com.example.pesatrack.ui.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.pesatrack.ui.screens.*
import com.example.pesatrack.ui.viewmodel.MainViewModel
import com.example.pesatrack.util.AppTranslations
import com.example.pesatrack.util.LocalAppLanguage
import com.example.pesatrack.util.LocalAppStrings

sealed class Screen(val route: String, val title: String, val icon: ImageVector) {
    object Dashboard : Screen("dashboard", "Home", Icons.Default.Home)
    object Transactions : Screen("transactions", "History", Icons.AutoMirrored.Filled.ReceiptLong)
    object Goals : Screen("goals", "Goals", Icons.Default.Stars)
    object Reports : Screen("reports", "Reports", Icons.Default.BarChart)
    object Advisor : Screen("advisor", "Advisor", Icons.Default.AutoAwesome)
    object Customization : Screen("customization", "Budget", Icons.Default.Tune)
}

@Composable
fun RootNavigation(viewModel: MainViewModel) {
    val isRegistered by viewModel.isRegistered.collectAsState()
    val isLoggedIn by viewModel.isLoggedIn.collectAsState()
    val userProfile by viewModel.userProfile.collectAsState()
    val appLanguage by viewModel.appLanguage.collectAsState()
    val strings = remember(appLanguage.code) { AppTranslations.forCode(appLanguage.code) }
    val layoutDir = if (appLanguage.isRtl) LayoutDirection.Rtl else LayoutDirection.Ltr

    var showSplash by remember { mutableStateOf(true) }
    var currentAuthView by remember(isRegistered) {
        mutableStateOf(if (isRegistered) "LOGIN" else "REGISTER")
    }

    CompositionLocalProvider(
        LocalAppLanguage provides appLanguage,
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDir
    ) {
        Crossfade(
            targetState = Quadruple(showSplash, isRegistered, isLoggedIn, currentAuthView),
            label = "AuthNavigation"
        ) { (splash, registered, loggedIn, authView) ->
            when {
                // 1. Initial Splash Screen
                splash -> {
                    SplashScreen(
                        onSplashFinished = {
                            showSplash = false
                        }
                    )
                }
                // 2. Fully authenticated -> Main App Screens
                registered && loggedIn -> {
                    PesaTrackAppScreen(viewModel = viewModel)
                }
                // 3. Forgot Password Screen
                authView == "FORGOT_PASSWORD" -> {
                    ForgotPasswordScreen(
                        registeredEmail = userProfile.email,
                        onBackToLogin = {
                            // No account on this phone yet -> there is nothing to log in to, go to Register
                            currentAuthView = if (registered) "LOGIN" else "REGISTER"
                        }
                    )
                }
                // 4. User selected Register / Not yet registered
                authView == "REGISTER" -> {
                    RegisterScreen(
                        onRegisterSuccess = { name, phone, email, country, pass ->
                            viewModel.register(name, phone, email, country, pass)
                        },
                        onNavigateToLogin = {
                            currentAuthView = "LOGIN"
                        }
                    )
                }
                // 5. User selected Login / Registered but locked
                else -> {
                    LoginScreen(
                        registeredUsername = userProfile.fullName,
                        registeredEmail = userProfile.email,
                        onLogin = { identifier, pass ->
                            viewModel.login(identifier, pass)
                        },
                        onNavigateToRegister = {
                            currentAuthView = "REGISTER"
                        },
                        onNavigateToForgotPassword = {
                            currentAuthView = "FORGOT_PASSWORD"
                        }
                    )
                }
            }
        }
    }
}

data class Quadruple<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)


@Composable
fun PesaTrackAppScreen(viewModel: MainViewModel) {
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val strings = LocalAppStrings.current
    val currencyInfo by viewModel.currentCurrencyInfo.collectAsState()
    val voiceReaderEnabled by viewModel.voiceReaderEnabled.collectAsState()
    val autoReadBotEnabled by viewModel.autoReadBotEnabled.collectAsState()
    val isVoiceSpeaking by viewModel.isVoiceSpeaking.collectAsState()

    val screens = listOf(
        Screen.Dashboard,
        Screen.Transactions,
        Screen.Goals,
        Screen.Reports,
        Screen.Advisor,
        Screen.Customization
    )

    Scaffold(
        bottomBar = {
            NavigationBar {
                screens.forEach { screen ->
                    val localizedTitle = when (screen) {
                        Screen.Dashboard -> strings.navHome
                        Screen.Transactions -> strings.navHistory
                        Screen.Goals -> strings.navGoals
                        Screen.Reports -> strings.navReports
                        Screen.Advisor -> strings.navAdvisor
                        Screen.Customization -> strings.navBudget
                    }
                    val selected = currentDestination?.route == screen.route
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = localizedTitle) },
                        label = { Text(localizedTitle, maxLines = 1) },
                        selected = selected,
                        onClick = {
                            if (!selected) {
                                navController.navigate(screen.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Dashboard.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Dashboard.route) {
                DashboardScreen(
                    viewModel = viewModel,
                    onNavigateToGoals = {
                        navController.navigate(Screen.Goals.route)
                    },
                    onNavigateToTransactions = {
                        navController.navigate(Screen.Transactions.route)
                    },
                    onOpenProfile = {
                        navController.navigate("profile")
                    }
                )
            }
            // My Profile: opened from the avatar on Home, not a bottom-bar tab
            composable("profile") {
                ProfileScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() },
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            // Settings: opened from My Profile or the gear on the Budget tab
            composable("settings") {
                SettingsScreen(
                    viewModel = viewModel,
                    onBack = { navController.popBackStack() }
                )
            }
            composable(Screen.Transactions.route) {
                TransactionsScreen(viewModel = viewModel)
            }
            composable(Screen.Goals.route) {
                GoalsScreen(viewModel = viewModel)
            }
            composable(Screen.Reports.route) {
                ReportsScreen(viewModel = viewModel)
            }
            composable(Screen.Customization.route) {
                BudgetCustomizationScreen(
                    viewModel = viewModel,
                    onOpenSettings = { navController.navigate("settings") }
                )
            }
            composable(Screen.Advisor.route) {
                val context = androidx.compose.ui.platform.LocalContext.current
                val app = context.applicationContext as com.example.pesatrack.PesaTrackApp
                val chatViewModel = remember(currencyInfo.code) {
                    com.example.pesatrack.viewmodel.ChatViewModel(
                        repository = app.repository,
                        currencySymbol = currencyInfo.symbol
                    )
                }
                ChatScreen(
                    viewModel = chatViewModel,
                    voiceReaderEnabled = voiceReaderEnabled,
                    autoReadReplies = autoReadBotEnabled,
                    isSpeaking = isVoiceSpeaking,
                    onSpeakText = { text -> viewModel.speakText(text) },
                    onStopSpeaking = { viewModel.stopSpeaking() }
                )
            }
        }
    }
}
