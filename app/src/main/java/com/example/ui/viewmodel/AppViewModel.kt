package com.example.ui.viewmodel

import android.content.ComponentName
import android.content.Context
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiUiState
import com.example.ai.TyperboardAiAssistant
import com.example.data.model.AppAuthDestination
import com.example.data.model.GapOption
import com.example.data.model.KeyboardSettings
import com.example.data.model.PaymentDto
import com.example.data.model.PlanType
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.repository.AdminDashboardData
import com.example.data.repository.TyperboardRepository
import com.example.ime.AFMirInputMethodService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class UiFeedbackState(
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val latestSubmittedPayment: PaymentDto? = null,
    val isImeEnabled: Boolean = false,
    val isImeSelected: Boolean = false
)

class AppViewModel(
    private val repository: TyperboardRepository,
    private val currentUserId: String,
    initialAdminMode: Boolean
) : ViewModel() {

    private var preferAdminMode: Boolean = initialAdminMode

    val keyboardSettings: StateFlow<KeyboardSettings> = repository.keyboardSettings

    private val _destination = MutableStateFlow<AppAuthDestination>(AppAuthDestination.Loading)
    val destination: StateFlow<AppAuthDestination> = _destination.asStateFlow()

    private val _uiState = MutableStateFlow(UiFeedbackState())
    val uiState: StateFlow<UiFeedbackState> = _uiState.asStateFlow()

    private val aiAssistant = TyperboardAiAssistant()

    private val _aiUiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiUiState: StateFlow<AiUiState> = _aiUiState.asStateFlow()

    private val _adminData = MutableStateFlow<AdminDashboardData?>(null)
    val adminData: StateFlow<AdminDashboardData?> = _adminData.asStateFlow()

    init {
        bootstrapSession()
    }

    fun refreshImeSystemStatus(context: Context) {
        val ctx = context.applicationContext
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
            if (!preferAdminMode) {
                val instant = repository.getInstantCachedDestination(currentUserId)
                if (instant != null) {
                    _destination.value = instant
                }
            }
            val dest = repository.resolveCurrentDestination(preferAdminDashboard = preferAdminMode)
            if (dest is AppAuthDestination.PaymentLocked) {
                _uiState.value = _uiState.value.copy(latestSubmittedPayment = dest.latestPayment)
            }
            _destination.value = dest
            if (dest is AppAuthDestination.AdminDashboard) {
                loadAdminData()
            }
        }
    }

    fun switchToAdminMode() {
        preferAdminMode = true
        bootstrapSession()
    }

    fun switchToKeyboardHome() {
        preferAdminMode = false
        bootstrapSession()
    }

    // ==================== PAYMENT & LOCK ====================

    fun submitPayment(plan: PlanType, senderNumber: String, trxId: String, screenshotBase64: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            val result = repository.submitPayment(plan, senderNumber, trxId, screenshotBase64)
            result.onSuccess { submitted ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    latestSubmittedPayment = submitted,
                    successMessage = "WAIT KARO - Ateeq Rahman Payment Check Kar Rahe Hain"
                )
            }.onFailure { error ->
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    errorMessage = friendlyFirestoreMessage(error, "Payment submit nahi ho saki")
                )
            }
        }
    }

    fun refreshPaymentStatus() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            val dest = repository.resolveCurrentDestination(preferAdminDashboard = preferAdminMode)
            if (dest is AppAuthDestination.PaymentLocked) {
                _uiState.value = _uiState.value.copy(
                    isLoading = false,
                    latestSubmittedPayment = dest.latestPayment
                )
            } else {
                _uiState.value = _uiState.value.copy(isLoading = false)
            }
            _destination.value = dest
        }
    }

    fun logout(credentialManager: CredentialManager) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            repository.logout(credentialManager)
            _adminData.value = null
            _uiState.value = UiFeedbackState(
                isImeEnabled = _uiState.value.isImeEnabled,
                isImeSelected = _uiState.value.isImeSelected
            )
        }
    }

    // ==================== KEYBOARD SETTINGS ====================

    fun toggleAutoDrop() = repository.prefs.updateKeyboardSettings {
        val next = !it.autoDrop
        it.copy(autoDrop = next, simpleType = if (next) false else it.simpleType)
    }

    fun toggleAutoNums() = repository.prefs.updateKeyboardSettings {
        val next = !it.autoNums
        it.copy(
            autoNums = next,
            autoDrop = if (next) true else it.autoDrop,
            simpleType = if (next) false else it.simpleType
        )
    }

    fun toggleAutoAlpha() = repository.prefs.updateKeyboardSettings {
        val next = !it.autoAlpha
        it.copy(
            autoAlpha = next,
            autoDrop = if (next) true else it.autoDrop,
            simpleType = if (next) false else it.simpleType
        )
    }

    fun toggleAutoWords() = repository.prefs.updateKeyboardSettings {
        val next = !it.autoWords
        it.copy(
            autoWords = next,
            autoDrop = if (next) true else it.autoDrop,
            simpleType = if (next) false else it.simpleType
        )
    }

    fun toggleAutoSymbols() = repository.prefs.updateKeyboardSettings {
        val next = !it.autoSymbols
        it.copy(
            autoSymbols = next,
            autoDrop = if (next) true else it.autoDrop,
            simpleType = if (next) false else it.simpleType
        )
    }

    fun toggleIphoneDrop() = repository.prefs.updateKeyboardSettings {
        val next = !it.iphoneDrop
        it.copy(
            iphoneDrop = next,
            autoDrop = if (next) true else it.autoDrop,
            simpleType = if (next) false else it.simpleType
        )
    }

    fun toggleIphoneEmoji() = repository.prefs.updateKeyboardSettings {
        val next = !it.iphoneEmoji
        it.copy(
            iphoneEmoji = next,
            autoDrop = if (next) true else it.autoDrop,
            simpleType = if (next) false else it.simpleType
        )
    }

    fun toggleSimpleType() = repository.prefs.updateKeyboardSettings {
        val next = !it.simpleType
        it.copy(simpleType = next, autoDrop = if (next) false else it.autoDrop)
    }

    fun selectGap(gap: GapOption) = repository.prefs.updateKeyboardSettings { it.copy(gapSeconds = gap.seconds) }

    fun toggleHaptic() = repository.prefs.updateKeyboardSettings { it.copy(hapticEnabled = !it.hapticEnabled) }

    fun addShortcut(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        repository.prefs.updateKeyboardSettings { current ->
            if (current.shortcuts.contains(clean)) current
            else current.copy(shortcuts = current.shortcuts + clean)
        }
    }

    fun removeShortcut(text: String) {
        repository.prefs.updateKeyboardSettings { current ->
            current.copy(shortcuts = current.shortcuts.filterNot { it == text })
        }
    }

    // ==================== GEMINI AI ASSISTANT ====================

    fun generateAiReply(prompt: String) {
        viewModelScope.launch {
            _aiUiState.value = AiUiState.Loading
            try {
                val result = aiAssistant.streamSingleLine(
                    prompt = prompt,
                    onLoading = { _aiUiState.value = AiUiState.Loading },
                    onChunk = { partial -> _aiUiState.value = AiUiState.Streaming(partial) }
                )
                result.onSuccess { finalLine ->
                    _aiUiState.value = AiUiState.Success(singleText = finalLine)
                }.onFailure { err ->
                    _aiUiState.value = AiUiState.Error(
                        err.localizedMessage ?: "Gemini response generate nahi ho saka."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    fun generateAiShortcuts(topic: String) {
        viewModelScope.launch {
            _aiUiState.value = AiUiState.Loading
            try {
                aiAssistant.generateShortcutPack(topic)
                    .onSuccess { items ->
                        _aiUiState.value = AiUiState.Success(shortcuts = items)
                    }
                    .onFailure { err ->
                        _aiUiState.value = AiUiState.Error(
                            err.localizedMessage ?: "AI shortcuts generate nahi ho sake."
                        )
                    }
            } catch (e: CancellationException) {
                throw e
            }
        }
    }

    // ==================== ADMIN PANEL ====================

    fun loadAdminData() {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null)
            repository.loadAdminDashboard()
                .onSuccess { data ->
                    _adminData.value = data
                    _uiState.value = _uiState.value.copy(isLoading = false)
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = friendlyFirestoreMessage(error, "Admin data load nahi hua")
                    )
                }
        }
    }

    fun adminApproveOrRejectPayment(paymentId: String, approve: Boolean) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            repository.adminProcessPayment(paymentId, approve)
                .onSuccess {
                    val refreshed = repository.loadAdminDashboard().getOrNull()
                    if (refreshed != null) _adminData.value = refreshed
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = if (approve) "Approved! User PRO ON ho gaya" else "Payment Reject kar di gayi"
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = friendlyFirestoreMessage(error, "Action fail ho gaya")
                    )
                }
        }
    }

    fun adminUpdateUser(userId: String, pro: Boolean, blocked: Boolean, plan: PlanType) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            repository.adminUpdateUser(userId, pro, blocked, plan)
                .onSuccess {
                    val refreshed = repository.loadAdminDashboard().getOrNull()
                    if (refreshed != null) _adminData.value = refreshed
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "User update ho gaya"
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = friendlyFirestoreMessage(error, "User update nahi hua")
                    )
                }
        }
    }

    fun adminDeleteDevice(deviceRowId: String) {
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(isLoading = true, errorMessage = null, successMessage = null)
            repository.adminDeleteDevice(deviceRowId)
                .onSuccess {
                    val refreshed = repository.loadAdminDashboard().getOrNull()
                    if (refreshed != null) _adminData.value = refreshed
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        successMessage = "Device delete ho gaya"
                    )
                }
                .onFailure { error ->
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        errorMessage = friendlyFirestoreMessage(error, "Device delete nahi hua")
                    )
                }
        }
    }
}
