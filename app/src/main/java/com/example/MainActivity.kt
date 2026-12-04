package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.data.model.AppAuthDestination
import com.example.data.model.PlanType
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BlockedDeviceScreen
import com.example.ui.screens.ForgetPasswordScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PaymentLockScreen
import com.example.ui.screens.SignupScreen
import com.example.ui.screens.UnlockedHomeScreen
import com.example.ui.theme.AFMirTyperboardTheme
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.AppViewModel

object AppRoutes {
    const val ROUTE_LOGIN = "login"
    const val ROUTE_SIGNUP = "signup"
    const val ROUTE_FORGET_PASSWORD = "forget_password"
    const val ROUTE_ADMIN_LOGIN = "admin_login"
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AFMirTyperboardTheme {
                AFMirAppRoot()
            }
        }
    }
}

@Composable
fun AFMirAppRoot(viewModel: AppViewModel = viewModel()) {
    val destination by viewModel.destination.collectAsState()
    val uiState by viewModel.uiState.collectAsState()
    val keyboardSettings by viewModel.keyboardSettings.collectAsState()
    val adminData by viewModel.adminData.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshImeSystemStatus()
        if (destination is AppAuthDestination.PaymentLocked ||
            destination is AppAuthDestination.BlockedDeviceOrAccount
        ) {
            viewModel.refreshPaymentStatus()
        }
    }

    when (val dest = destination) {
        is AppAuthDestination.Loading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = NeonGreen)
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = "AF Mir Typerboard...",
                        color = TextPrimary,
                        fontFamily = SpaceGroteskFont
                    )
                }
            }
        }

        is AppAuthDestination.Login -> {
            val navController = rememberNavController()
            NavHost(
                navController = navController,
                startDestination = AppRoutes.ROUTE_LOGIN
            ) {
                composable(AppRoutes.ROUTE_LOGIN) {
                    LoginScreen(
                        uiState = uiState,
                        isSupabaseConfigured = viewModel.isSupabaseConfigured,
                        onLoginClick = { email, pass -> viewModel.login(email, pass) },
                        onNavigateToSignup = {
                            viewModel.clearMessages()
                            viewModel.resetSignupFlow()
                            navController.navigate(AppRoutes.ROUTE_SIGNUP)
                        },
                        onNavigateToForgetPassword = {
                            viewModel.clearMessages()
                            viewModel.resetForgetPasswordFlow()
                            navController.navigate(AppRoutes.ROUTE_FORGET_PASSWORD)
                        },
                        onNavigateToAdminLogin = {
                            viewModel.clearMessages()
                            navController.navigate(AppRoutes.ROUTE_ADMIN_LOGIN)
                        }
                    )
                }

                composable(AppRoutes.ROUTE_SIGNUP) {
                    SignupScreen(
                        uiState = uiState,
                        onSignupClick = { email, pass, confirm ->
                            viewModel.signUp(email, pass, confirm)
                        },
                        onVerifyOtpClick = { otp ->
                            viewModel.verifySignupOtp(otp) {
                                navController.popBackStack(AppRoutes.ROUTE_LOGIN, inclusive = false)
                            }
                        },
                        onResendOtpClick = { viewModel.resendSignupOtp() },
                        onBackToLogin = {
                            viewModel.resetSignupFlow()
                            navController.popBackStack(AppRoutes.ROUTE_LOGIN, inclusive = false)
                        }
                    )
                }

                composable(AppRoutes.ROUTE_FORGET_PASSWORD) {
                    ForgetPasswordScreen(
                        uiState = uiState,
                        onSendOtp = { email -> viewModel.sendForgetPasswordOtp(email) },
                        onVerifyAndSave = { otp, newPass, confirm ->
                            viewModel.verifyOtpAndSaveNewPassword(otp, newPass, confirm)
                        },
                        onBackToLogin = {
                            viewModel.resetForgetPasswordFlow()
                            navController.popBackStack(AppRoutes.ROUTE_LOGIN, inclusive = false)
                        }
                    )
                }

                composable(AppRoutes.ROUTE_ADMIN_LOGIN) {
                    AdminLoginScreen(
                        uiState = uiState,
                        onAdminLoginClick = { email, pass -> viewModel.loginAdmin(email, pass) },
                        onBackToLogin = {
                            viewModel.clearMessages()
                            navController.popBackStack(AppRoutes.ROUTE_LOGIN, inclusive = false)
                        }
                    )
                }
            }
        }

        is AppAuthDestination.PaymentLocked -> {
            PaymentLockScreen(
                profile = dest.profile,
                latestPayment = dest.latestPayment,
                uiState = uiState,
                onSubmitPayment = { plan, number, trx ->
                    viewModel.submitPayment(plan, number, trx)
                },
                onRefreshStatus = { viewModel.refreshPaymentStatus() },
                onLogout = { viewModel.logout() }
            )
        }

        is AppAuthDestination.BlockedDeviceOrAccount -> {
            BlockedDeviceScreen(
                message = dest.message,
                email = dest.email,
                isLoading = uiState.isLoading,
                onRefresh = { viewModel.refreshPaymentStatus() },
                onLogout = { viewModel.logout() }
            )
        }

        is AppAuthDestination.UnlockedHome -> {
            UnlockedHomeScreen(
                profile = dest.profile,
                settings = keyboardSettings,
                uiState = uiState,
                onToggleAutoDrop = { viewModel.toggleAutoDrop() },
                onToggleAutoNums = { viewModel.toggleAutoNums() },
                onToggleAutoAlpha = { viewModel.toggleAutoAlpha() },
                onToggleAutoWords = { viewModel.toggleAutoWords() },
                onToggleIphoneDrop = { viewModel.toggleIphoneDrop() },
                onToggleSimpleType = { viewModel.toggleSimpleType() },
                onSelectGap = { gap -> viewModel.selectGap(gap) },
                onToggleHaptic = { viewModel.toggleHaptic() },
                onAddShortcut = { text -> viewModel.addShortcut(text) },
                onRemoveShortcut = { text -> viewModel.removeShortcut(text) },
                onLogout = { viewModel.logout() }
            )
        }

        is AppAuthDestination.AdminDashboard -> {
            LaunchedEffect(Unit) {
                if (adminData == null) {
                    viewModel.loadAdminData()
                }
            }
            AdminPanelScreen(
                adminData = adminData,
                uiState = uiState,
                onRefresh = { viewModel.loadAdminData() },
                onApprovePayment = { id -> viewModel.adminApproveOrRejectPayment(id, approve = true) },
                onRejectPayment = { id -> viewModel.adminApproveOrRejectPayment(id, approve = false) },
                onTogglePro = { user ->
                    viewModel.adminUpdateUser(
                        userId = user.id,
                        isPro = !user.isPro,
                        isBlocked = user.isBlocked,
                        plan = PlanType.fromDb(user.plan)
                    )
                },
                onChangePlan = { user, newPlan ->
                    viewModel.adminUpdateUser(
                        userId = user.id,
                        isPro = user.isPro,
                        isBlocked = user.isBlocked,
                        plan = newPlan
                    )
                },
                onToggleBlock = { user ->
                    viewModel.adminUpdateUser(
                        userId = user.id,
                        isPro = user.isPro,
                        isBlocked = !user.isBlocked,
                        plan = PlanType.fromDb(user.plan)
                    )
                },
                onDeleteDevice = { deviceRowId -> viewModel.adminDeleteDevice(deviceRowId) },
                onResetPassword = { uid, email -> viewModel.adminResetPassword(uid, email) },
                onLogout = { viewModel.logout() }
            )
        }
    }
}
