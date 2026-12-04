package com.example.ui.viewmodel

import android.app.Application
import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.SessionPreferences
import com.example.data.model.AppAuthDestination
import com.example.data.model.GapOption
import com.example.data.model.KeyboardSettings
import com.example.data.model.PaymentDto
import com.example.data.model.PlanType
import com.example.data.remote.SupabaseClient
import com.example.data.repository.AdminDashboardData
import com.example.data.repository.TyperboardRepository
import com.example.ime.AFMirInputMethodService
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class ForgetPasswordStep { EMAIL, OTP_AND_NEW_PASSWORD, COMPLETED }

data class UiFeedbackState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val signupOtpPendingEmail: String? = null,
    val forgetStep: ForgetPasswordStep = ForgetPasswordStep.EMAIL,
    val forgetEmail: String = "",
    val recoveryToken: String? = null,
    val latestSubmittedPayment: PaymentDto? = null,
    val isImeEnabled: Boolean = false,
    val isImeSelected: Boolean = false
)

class AppViewModel(application: Application) : AndroidViewModel(application) {

    private val prefs = SessionPreferences(application)
    private val supabase = SupabaseClient()
    val repository = TyperboardRepository(prefs, supabase)

    val isSupabaseConfigured: Boolean get() = repository.isSupabaseConfigured
    val keyboardSettings: StateFlow<KeyboardSettings> = repository.keyboardSettings

    private val _destination = MutableStateFlow<AppAuthDestination>(AppAuthDestination.Loading)
    val destination: StateFlow<AppAuthDestination> = _destination.asStateFlow()

    private val _uiState = MutableStateFlow(UiFeedbackState())
    val uiState: StateFlow<UiFeedbackState> = _uiState.asStateFlow()

    private val _adminData = MutableStateFlow<AdminDashboardData?>(null)
    val adminData: StateFlow<AdminDashboardData?> = _adminData.asStateFlow()

    init {
        refreshImeSystemStatus()
        bootstrapSession()
    }

    fun refreshImeSystemStatus() {
        val ctx = getApplication<Application>()
        val myService = ComponentName(ctx, AFMirInputMethodService::class.java)
        val imm = ctx.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
        val enabledByImm = imm?.enabledInputMethodList?.any { it.component == myService } == true

        val enabledSetting = runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.ENABLED_INPUT_METHODS)
        }.getOrNull().orEmpty()
        val isEnabled = enabledByImm || enabledSetting.contains(myService.flattenToShortString())

        val defaultIme = runCatching {
            Settings.Secure.getString(ctx.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
        }.getOrNull().orEmpty()
        val isSelected = defaultIme == myService.flattenToShortString() ||
            defaultIme == myService.flattenToString()

        _uiState.value = _uiState.value.copy(
            isImeEnabled = isEnabled,
            isImeSelected = isSelected
        )
    }

    fun clearMessages() {
        _uiState.value = _uiState.value.copy(errorMessage = null, successMessage = null)
    }

    fun bootstrapSession() {
        viewModelScope.launch {
            _destination.value = AppAuthDestination.Loading
            val dest = repository.resolveCurrentDestination()
            if (dest is AppAuthDestination.UnlockedHome && dest.profile.isAdmin) {
                // Keep UnlockedHome for regular use, admin uses dedicated Admin Login
            }
            if (dest is AppAuthDestination.PaymentLocked) {
                _uiState.value = _uiState.value.copy(latestSubmittedPayment = dest.latestPayment)
            }
            _destination.value = dest
        }
    }

    // ==================== LOGIN & SIGNUP ====================

    fun login(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Email aur Password dono likhein")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                val dest = repository.loginUser(email, password)
                if (dest is AppAuthDestination.PaymentLocked) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        latestSubmittedPayment = dest.latestPayment
                    )
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
                _destination.value = dest
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Login fail ho gaya"
                )
            }
        }
    }

    fun signUp(email: String, password: String, confirmPassword: String) {
        if (email.isBlank() || !email.contains("@")) {
            _uiState.value = _uiState.value.copy(errorMessage = "Sahi Email address likhein")
            return
        }
        if (password.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Password kam se kam 6 letters ka hona chahiye")
            return
        }
        if (password != confirmPassword) {
            _uiState.value = _uiState.value.copy(errorMessage = "Password aur Confirm Password match nahi kar rahe")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                repository.signUp(email, password)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    signupOtpPendingEmail = email.trim(),
                    successMessage = "6 Digit OTP aapke Email par bhej diya gaya hai"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Signup fail ho gaya"
                )
            }
        }
    }

    fun verifySignupOtp(otp: String, onSuccessNeedLogin: () -> Unit) {
        val email = _uiState.value.signupOtpPendingEmail ?: return
        if (otp.trim().length != 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "6 Digit OTP likhein")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val dest = repository.verifySignupOtp(email, otp.trim())
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    signupOtpPendingEmail = null,
                    successMessage = "Account ban gaya!"
                )
                if (dest is AppAuthDestination.Login) {
                    onSuccessNeedLogin()
                } else {
                    if (dest is AppAuthDestination.PaymentLocked) {
                        _uiState.value = _uiState.value.copy(latestSubmittedPayment = dest.latestPayment)
                    }
                    _destination.value = dest
                }
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "OTP verify nahi hua"
                )
            }
        }
    }

    fun resendSignupOtp() {
        val email = _uiState.value.signupOtpPendingEmail ?: return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                repository.resendSignupOtp(email)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = "Naya OTP dubara Email par bhej diya hai"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun resetSignupFlow() {
        _uiState.value = _uiState.value.copy(
            signupOtpPendingEmail = null,
            errorMessage = null,
            successMessage = null
        )
    }

    // ==================== FORGET PASSWORD ====================

    fun sendForgetPasswordOtp(email: String) {
        if (email.isBlank() || !email.contains("@")) {
            _uiState.value = _uiState.value.copy(errorMessage = "Sahi Email address likhein")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                repository.sendForgetPasswordOtp(email)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    forgetStep = ForgetPasswordStep.OTP_AND_NEW_PASSWORD,
                    forgetEmail = email.trim(),
                    successMessage = "OTP aapke Email par bhej diya gaya hai"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "OTP bhejne me masla aaya"
                )
            }
        }
    }

    fun verifyOtpAndSaveNewPassword(otp: String, newPassword: String, confirmPassword: String) {
        val email = _uiState.value.forgetEmail
        if (otp.trim().length != 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "6 Digit OTP likhein")
            return
        }
        if (newPassword.length < 6) {
            _uiState.value = _uiState.value.copy(errorMessage = "Naya Password kam se kam 6 letters ka ho")
            return
        }
        if (newPassword != confirmPassword) {
            _uiState.value = _uiState.value.copy(errorMessage = "Password match nahi kar raha")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                val recoveryToken = _uiState.value.recoveryToken
                    ?: repository.verifyRecoveryOtp(email, otp.trim())
                repository.saveNewPassword(recoveryToken, newPassword)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    forgetStep = ForgetPasswordStep.COMPLETED,
                    recoveryToken = null,
                    successMessage = "Password Change Ho Gaya, Ab Login Karo"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Password change nahi ho saka"
                )
            }
        }
    }

    fun resetForgetPasswordFlow() {
        _uiState.value = _uiState.value.copy(
            forgetStep = ForgetPasswordStep.EMAIL,
            forgetEmail = "",
            recoveryToken = null,
            errorMessage = null,
            successMessage = null
        )
    }

    // ==================== PAYMENT & LOCK ====================

    fun submitPayment(plan: PlanType, senderNumber: String, trxId: String) {
        if (senderNumber.trim().length < 10) {
            _uiState.value = _uiState.value.copy(errorMessage = "Apna sahi JazzCash/Mobile number likhein")
            return
        }
        if (trxId.trim().length < 5) {
            _uiState.value = _uiState.value.copy(errorMessage = "Sahi Trx ID likhein")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                val submitted = repository.submitPayment(plan, senderNumber, trxId)
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    latestSubmittedPayment = submitted,
                    successMessage = "WAIT KARO - Ateeq Rahman Payment Check Kar Rahe Hain"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Payment submit nahi ho saki"
                )
            }
        }
    }

    fun refreshPaymentStatus() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                val dest = repository.refreshPaymentStatus()
                if (dest is AppAuthDestination.PaymentLocked) {
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        latestSubmittedPayment = dest.latestPayment
                    )
                } else {
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
                _destination.value = dest
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun logout() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            repository.logout()
            _adminData.value = null
            _uiState.value = UiFeedbackState(
                isImeEnabled = _uiState.value.isImeEnabled,
                isImeSelected = _uiState.value.isImeSelected
            )
            _destination.value = AppAuthDestination.Login
        }
    }

    // ==================== KEYBOARD SETTINGS ====================

    fun toggleAutoDrop() = prefs.updateKeyboardSettings {
        val next = !it.autoDrop
        it.copy(autoDrop = next, simpleType = if (next) false else it.simpleType)
    }

    fun toggleAutoNums() = prefs.updateKeyboardSettings { it.copy(autoNums = !it.autoNums) }
    fun toggleAutoAlpha() = prefs.updateKeyboardSettings { it.copy(autoAlpha = !it.autoAlpha) }
    fun toggleAutoWords() = prefs.updateKeyboardSettings { it.copy(autoWords = !it.autoWords) }
    fun toggleIphoneDrop() = prefs.updateKeyboardSettings {
        val next = !it.iphoneDrop
        it.copy(iphoneDrop = next, simpleType = if (next) false else it.simpleType)
    }

    fun toggleSimpleType() = prefs.updateKeyboardSettings {
        val next = !it.simpleType
        it.copy(simpleType = next, autoDrop = if (next) false else it.autoDrop)
    }

    fun selectGap(gap: GapOption) = prefs.updateKeyboardSettings { it.copy(gapSeconds = gap.seconds) }

    fun toggleHaptic() = prefs.updateKeyboardSettings { it.copy(hapticEnabled = !it.hapticEnabled) }

    fun addShortcut(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        prefs.updateKeyboardSettings { current ->
            if (current.shortcuts.contains(clean)) current
            else current.copy(shortcuts = current.shortcuts + clean)
        }
    }

    fun removeShortcut(text: String) {
        prefs.updateKeyboardSettings { current ->
            current.copy(shortcuts = current.shortcuts.filterNot { it == text })
        }
    }

    // ==================== ADMIN PANEL ====================

    fun loginAdmin(email: String, password: String) {
        if (email.isBlank() || password.isBlank()) {
            _uiState.value = _uiState.value.copy(errorMessage = "Admin Email aur Password likhein")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                val dest = repository.loginAdmin(email, password)
                _destination.value = dest
                _uiState.value = _uiState.value.copy(isLoading = false)
                loadAdminData()
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Admin Login fail"
                )
            }
        }
    }

    fun loadAdminData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            try {
                _adminData.value = repository.loadAdminDashboard()
                _uiState.value = _uiState.value.copy(isLoading = false)
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = e.message ?: "Admin data load nahi hua"
                )
            }
        }
    }

    fun adminApproveOrRejectPayment(paymentId: String, approve: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                repository.adminProcessPayment(paymentId, approve)
                _adminData.value = repository.loadAdminDashboard()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = if (approve) "Approved! User PRO ON ho gaya" else "Payment Reject kar di gayi"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun adminUpdateUser(userId: String, isPro: Boolean, isBlocked: Boolean, plan: PlanType) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                repository.adminUpdateUser(userId, isPro, isBlocked, plan)
                _adminData.value = repository.loadAdminDashboard()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = "User update ho gaya"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun adminDeleteDevice(deviceRowId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                repository.adminDeleteDevice(deviceRowId)
                _adminData.value = repository.loadAdminDashboard()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = "Device delete ho gaya"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.message)
            }
        }
    }

    fun adminResetPassword(userId: String, email: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            try {
                repository.adminResetUserPassword(userId, email)
                _adminData.value = repository.loadAdminDashboard()
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    successMessage = "$email ko Password Reset OTP bhej diya gaya"
                )
            } catch (e: Exception) {
                _uiState.value = _uiState.value.copy(isLoading = false, errorMessage = e.message)
            }
        }
    }
}
