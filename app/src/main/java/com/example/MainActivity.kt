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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.auth.clearCredentialAndFirebaseAuth
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.ai.configureAppCheck
import com.example.data.local.SessionPreferences
import com.example.data.model.AppAuthDestination
import com.example.data.model.PlanType
import com.example.data.repository.TyperboardRepository
import com.example.overlay.FloatingTyperboardService
import com.example.ui.screens.AdminLoginScreen
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.BlockedDeviceScreen
import com.example.ui.screens.LoginScreen
import com.example.ui.screens.PaymentLockScreen
import com.example.ui.screens.UnlockedHomeScreen
import com.example.ui.theme.AFMirTyperboardTheme
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.viewmodel.AppViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch

object AppRoutes {
    const val ROUTE_LOGIN = "login"
    const val ROUTE_ADMIN_LOGIN = "admin_login"
}

internal fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            AFMirTyperboardTheme {
                AppNavigation()
            }
        }
    }
}

@Composable
fun AppNavigation(auth: FirebaseAuth = Firebase.auth) {
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    var preferAdminOnSignIn by remember { mutableStateOf(false) }
    var authErrorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val user = currentUser
    if (user == null) {
        val navController = rememberNavController()
        NavHost(
            navController = navController,
            startDestination = AppRoutes.ROUTE_LOGIN
        ) {
            composable(AppRoutes.ROUTE_LOGIN) {
                LoginScreen(
                    authErrorMessage = authErrorMessage,
                    onAuthSuccess = {
                        preferAdminOnSignIn = false
                        authErrorMessage = null
                    },
                    onAuthError = { msg -> authErrorMessage = msg },
                    onNavigateToAdminLogin = {
                        authErrorMessage = null
                        navController.navigate(AppRoutes.ROUTE_ADMIN_LOGIN)
                    }
                )
            }
            composable(AppRoutes.ROUTE_ADMIN_LOGIN) {
                AdminLoginScreen(
                    authErrorMessage = authErrorMessage,
                    onAdminAuthSuccess = {
                        val signedIn = auth.currentUser
                        val isAllowedOwner = signedIn != null &&
                            signedIn.isEmailVerified &&
                            signedIn.email?.trim().equals(TyperboardRepository.OWNER_ADMIN_EMAIL, ignoreCase = true)
                        if (isAllowedOwner) {
                            preferAdminOnSignIn = true
                            authErrorMessage = null
                        } else {
                            preferAdminOnSignIn = false
                            authErrorMessage = "Sirf ${TyperboardRepository.OWNER_ADMIN_EMAIL} se hi Admin Panel open ho sakta hai."
                            scope.launch {
                                clearCredentialAndFirebaseAuth(credentialManager)
                            }
                        }
                    },
                    onAuthError = { msg -> authErrorMessage = msg },
                    onBackToLogin = {
                        authErrorMessage = null
                        navController.popBackStack(AppRoutes.ROUTE_LOGIN, inclusive = false)
                    }
                )
            }
        }
    } else {
        key(user.uid) {
            AuthenticatedAppRoot(
                currentUserId = user.uid,
                preferAdminMode = preferAdminOnSignIn,
                onResetAdminFlag = { preferAdminOnSignIn = false }
            )
        }
    }
}

@Composable
private fun AuthenticatedAppRoot(
    currentUserId: String,
    preferAdminMode: Boolean,
    onResetAdminFlag: () -> Unit
) {
    val context = LocalContext.current
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: AppViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val prefs = SessionPreferences(app)
                val repository = TyperboardRepository(db = db, prefs = prefs)
                AppViewModel(
                    repository = repository,
                    currentUserId = currentUserId,
                    initialAdminMode = preferAdminMode
                )
            }
        }
    )

    val destination by viewModel.destination.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val keyboardSettings by viewModel.keyboardSettings.collectAsStateWithLifecycle()
    val adminData by viewModel.adminData.collectAsStateWithLifecycle()
    val aiUiState by viewModel.aiUiState.collectAsStateWithLifecycle()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refreshImeSystemStatus(context)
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

        is AppAuthDestination.PaymentLocked -> {
            FloatingTyperboardService.stop(context)
            PaymentLockScreen(
                profile = dest.profile,
                latestPayment = dest.latestPayment,
                uiState = uiState,
                onSubmitPayment = { plan, number, trx, screenshotBase64 ->
                    viewModel.submitPayment(plan, number, trx, screenshotBase64)
                },
                onRefreshStatus = { viewModel.refreshPaymentStatus() },
                onLogout = {
                    FloatingTyperboardService.stop(context)
                    onResetAdminFlag()
                    viewModel.logout(credentialManager)
                }
            )
        }

        is AppAuthDestination.BlockedDeviceOrAccount -> {
            FloatingTyperboardService.stop(context)
            BlockedDeviceScreen(
                message = dest.message,
                email = dest.email,
                isLoading = uiState.isLoading,
                onRefresh = { viewModel.refreshPaymentStatus() },
                onLogout = {
                    FloatingTyperboardService.stop(context)
                    onResetAdminFlag()
                    viewModel.logout(credentialManager)
                }
            )
        }

        is AppAuthDestination.UnlockedHome -> {
            val isOwnerEmail = dest.profile.email.trim()
                .equals(TyperboardRepository.OWNER_ADMIN_EMAIL, ignoreCase = true)
            UnlockedHomeScreen(
                profile = dest.profile,
                settings = keyboardSettings,
                uiState = uiState,
                aiUiState = aiUiState,
                onGenerateAiReply = { prompt -> viewModel.generateAiReply(prompt) },
                onGenerateAiShortcuts = { topic -> viewModel.generateAiShortcuts(topic) },
                onToggleAutoDrop = { viewModel.toggleAutoDrop() },
                onToggleAutoNums = { viewModel.toggleAutoNums() },
                onToggleAutoAlpha = { viewModel.toggleAutoAlpha() },
                onToggleAutoWords = { viewModel.toggleAutoWords() },
                onToggleAutoSymbols = { viewModel.toggleAutoSymbols() },
                onToggleIphoneDrop = { viewModel.toggleIphoneDrop() },
                onToggleIphoneEmoji = { viewModel.toggleIphoneEmoji() },
                onToggleSimpleType = { viewModel.toggleSimpleType() },
                onSelectGap = { gap -> viewModel.selectGap(gap) },
                onToggleHaptic = { viewModel.toggleHaptic() },
                onAddShortcut = { text -> viewModel.addShortcut(text) },
                onRemoveShortcut = { text -> viewModel.removeShortcut(text) },
                onOpenAdminPanel = if (isOwnerEmail) {
                    { viewModel.switchToAdminMode() }
                } else {
                    null
                },
                onLogout = {
                    FloatingTyperboardService.stop(context)
                    onResetAdminFlag()
                    viewModel.logout(credentialManager)
                }
            )
        }

        is AppAuthDestination.AdminDashboard -> {
            val currentEmail = Firebase.auth.currentUser?.email.orEmpty().trim()
            val isAuthorizedAdmin = currentEmail.equals(TyperboardRepository.OWNER_ADMIN_EMAIL, ignoreCase = true) &&
                dest.profile.email.trim().equals(TyperboardRepository.OWNER_ADMIN_EMAIL, ignoreCase = true)
            if (!isAuthorizedAdmin) {
                BlockedDeviceScreen(
                    message = "Sirf ${TyperboardRepository.OWNER_ADMIN_EMAIL} se hi Admin Panel open ho sakta hai.",
                    email = currentEmail.ifBlank { dest.profile.email },
                    isLoading = uiState.isLoading,
                    onRefresh = { viewModel.refreshPaymentStatus() },
                    onLogout = {
                        FloatingTyperboardService.stop(context)
                        onResetAdminFlag()
                        viewModel.logout(credentialManager)
                    }
                )
            } else {
                AdminPanelScreen(
                    adminData = adminData,
                    uiState = uiState,
                    onRefresh = { viewModel.loadAdminData() },
                    onApprovePayment = { id -> viewModel.adminApproveOrRejectPayment(id, approve = true) },
                    onRejectPayment = { id -> viewModel.adminApproveOrRejectPayment(id, approve = false) },
                    onTogglePro = { user ->
                        viewModel.adminUpdateUser(
                            userId = user.id,
                            pro = !user.pro,
                            blocked = user.blocked,
                            plan = PlanType.fromDb(user.plan)
                        )
                    },
                    onChangePlan = { user, newPlan ->
                        viewModel.adminUpdateUser(
                            userId = user.id,
                            pro = user.pro,
                            blocked = user.blocked,
                            plan = newPlan
                        )
                    },
                    onToggleBlock = { user ->
                        viewModel.adminUpdateUser(
                            userId = user.id,
                            pro = user.pro,
                            blocked = !user.blocked,
                            plan = PlanType.fromDb(user.plan)
                        )
                    },
                    onDeleteDevice = { deviceRowId -> viewModel.adminDeleteDevice(deviceRowId) },
                    onSwitchToKeyboard = {
                        onResetAdminFlag()
                        viewModel.switchToKeyboardHome()
                    },
                    onLogout = {
                        FloatingTyperboardService.stop(context)
                        onResetAdminFlag()
                        viewModel.logout(credentialManager)
                    }
                )
            }
        }
    }
}
