package com.example.data.repository

import com.example.data.local.SessionPreferences
import com.example.data.model.AppAuthDestination
import com.example.data.model.PaymentDto
import com.example.data.model.PlanType
import com.example.data.model.UserDeviceDto
import com.example.data.model.UserProfileDto
import com.example.data.model.UserSession
import com.example.data.remote.SupabaseApiException
import com.example.data.remote.SupabaseClient
import kotlinx.coroutines.flow.StateFlow

data class AdminDashboardData(
    val profiles: List<UserProfileDto>,
    val payments: List<PaymentDto>,
    val devices: List<UserDeviceDto>
) {
    val totalUsers: Int get() = profiles.size
    val pendingPayments: List<PaymentDto> get() = payments.filter { it.status == "pending" }
    val proUsersCount: Int get() = profiles.count { it.isPro && !it.isBlocked }
}

class TyperboardRepository(
    val prefs: SessionPreferences,
    val supabase: SupabaseClient
) {
    val keyboardSettings = prefs.keyboardSettings
    val isKeyboardUnlocked: StateFlow<Boolean> = prefs.isKeyboardUnlocked

    val isSupabaseConfigured: Boolean
        get() = supabase.isConfigured

    suspend fun resolveCurrentDestination(): AppAuthDestination {
        val session = prefs.getSession() ?: return AppAuthDestination.Login
        if (!supabase.isConfigured) {
            prefs.clearSession()
            return AppAuthDestination.Login
        }
        return try {
            val activeSession = ensureFreshSession(session)
            evaluateUserAccess(activeSession)
        } catch (e: SupabaseApiException) {
            if (e.statusCode == 401 || e.statusCode == 403) {
                prefs.clearSession()
                AppAuthDestination.Login
            } else {
                // If temporary network issue and cached unlock was verified, keep safe fallback
                if (prefs.computeIsKeyboardUnlocked()) {
                    AppAuthDestination.UnlockedHome(
                        UserProfileDto(
                            id = session.userId,
                            email = session.email,
                            isAdmin = prefs.isCachedAdmin(),
                            isPro = true
                        )
                    )
                } else {
                    AppAuthDestination.Login
                }
            }
        } catch (_: Exception) {
            AppAuthDestination.Login
        }
    }

    private suspend fun ensureFreshSession(session: UserSession): UserSession {
        return try {
            supabase.fetchOrCreateProfile(session.accessToken, session.userId, session.email)
            session
        } catch (e: SupabaseApiException) {
            if (e.statusCode == 401 && session.refreshToken.isNotBlank()) {
                val refreshed = supabase.refreshSession(session.refreshToken)
                val newSession = UserSession(
                    accessToken = refreshed.accessToken
                        ?: throw SupabaseApiException("Session expired", 401),
                    refreshToken = refreshed.refreshToken ?: session.refreshToken,
                    userId = refreshed.user?.id ?: session.userId,
                    email = refreshed.user?.email ?: session.email
                )
                prefs.saveSession(newSession)
                newSession
            } else {
                throw e
            }
        }
    }

    suspend fun loginUser(email: String, password: String): AppAuthDestination {
        val auth = supabase.signInWithPassword(email, password)
        val accessToken = auth.accessToken ?: throw SupabaseApiException("Login token missing")
        val user = auth.user ?: throw SupabaseApiException("User data missing")
        val session = UserSession(
            accessToken = accessToken,
            refreshToken = auth.refreshToken.orEmpty(),
            userId = user.id,
            email = user.email ?: email.trim()
        )
        prefs.saveSession(session)
        return evaluateUserAccess(session)
    }

    suspend fun loginAdmin(email: String, password: String): AppAuthDestination {
        val auth = supabase.signInWithPassword(email, password)
        val accessToken = auth.accessToken ?: throw SupabaseApiException("Login token missing")
        val user = auth.user ?: throw SupabaseApiException("User data missing")
        val session = UserSession(
            accessToken = accessToken,
            refreshToken = auth.refreshToken.orEmpty(),
            userId = user.id,
            email = user.email ?: email.trim()
        )
        val profile = supabase.fetchOrCreateProfile(accessToken, user.id, session.email)
        if (!profile.isAdmin) {
            supabase.signOut(accessToken)
            prefs.clearSession()
            throw SupabaseApiException("Ye Admin Account nahi hai. Sirf Ateeq Rahman Admin login kar sakte hain.")
        }
        prefs.saveSession(session)
        prefs.updateCachedAccessStatus(profile, deviceVerified = true)
        return AppAuthDestination.AdminDashboard
    }

    private suspend fun evaluateUserAccess(session: UserSession): AppAuthDestination {
        val profile = supabase.fetchOrCreateProfile(session.accessToken, session.userId, session.email)
        if (profile.isBlocked) {
            prefs.updateCachedAccessStatus(profile, deviceVerified = false)
            return AppAuthDestination.BlockedDeviceOrAccount(
                message = "Aapka Account BLOCK hai. Ateeq Rahman se rabta karein.",
                email = profile.email
            )
        }
        if (!profile.isPro) {
            prefs.updateCachedAccessStatus(profile, deviceVerified = false)
            val payments = supabase.fetchUserPayments(session.accessToken, session.userId)
            return AppAuthDestination.PaymentLocked(
                profile = profile,
                latestPayment = payments.firstOrNull()
            )
        }

        // PRO is ON -> Verify/Register Device Lock (1 Mobile or 4 Mobile)
        val deviceCheck = supabase.registerDevice(
            accessToken = session.accessToken,
            deviceId = prefs.getDeviceId(),
            deviceName = prefs.getDeviceName()
        )
        return if (deviceCheck.allowed) {
            prefs.updateCachedAccessStatus(profile, deviceVerified = true)
            AppAuthDestination.UnlockedHome(profile)
        } else {
            prefs.updateCachedAccessStatus(profile, deviceVerified = false)
            AppAuthDestination.BlockedDeviceOrAccount(
                message = deviceCheck.message.ifBlank {
                    "Ye Account pehle se ${profile.maxDevices} Mobile me open hai"
                },
                email = profile.email
            )
        }
    }

    suspend fun signUp(email: String, password: String) {
        supabase.signUpWithOtp(email, password)
    }

    suspend fun verifySignupOtp(email: String, otp: String): AppAuthDestination {
        val auth = supabase.verifyOtp(email, otp, type = "signup")
        val accessToken = auth.accessToken
        val user = auth.user
        if (accessToken != null && user != null) {
            val session = UserSession(
                accessToken = accessToken,
                refreshToken = auth.refreshToken.orEmpty(),
                userId = user.id,
                email = user.email ?: email.trim()
            )
            prefs.saveSession(session)
            return evaluateUserAccess(session)
        }
        return AppAuthDestination.Login
    }

    suspend fun resendSignupOtp(email: String) {
        supabase.resendSignupOtp(email)
    }

    suspend fun sendForgetPasswordOtp(email: String) {
        supabase.sendPasswordResetOtp(email)
    }

    suspend fun verifyRecoveryOtp(email: String, otp: String): String {
        val auth = supabase.verifyOtp(email, otp, type = "recovery")
        return auth.accessToken ?: throw SupabaseApiException("Recovery verify fail ho gaya")
    }

    suspend fun saveNewPassword(recoveryAccessToken: String, newPassword: String) {
        supabase.updatePassword(recoveryAccessToken, newPassword)
        supabase.signOut(recoveryAccessToken)
    }

    suspend fun submitPayment(plan: PlanType, senderNumber: String, trxId: String): PaymentDto {
        val session = prefs.getSession() ?: throw SupabaseApiException("Session expired. Dobara Login karein.")
        val active = ensureFreshSession(session)
        return supabase.submitPayment(
            accessToken = active.accessToken,
            userId = active.userId,
            email = active.email,
            plan = plan,
            senderNumber = senderNumber,
            trxId = trxId
        )
    }

    suspend fun refreshPaymentStatus(): AppAuthDestination {
        return resolveCurrentDestination()
    }

    suspend fun logout() {
        val session = prefs.getSession()
        if (session != null) {
            runCatching {
                supabase.removeDevice(session.accessToken, session.userId, prefs.getDeviceId())
            }
            runCatching {
                supabase.signOut(session.accessToken)
            }
        }
        prefs.clearSession()
    }

    /**
     * Fast background verification called by the IME Service to confirm the user is still PRO & not blocked.
     */
    suspend fun syncImeUnlockState(): Boolean {
        val session = prefs.getSession() ?: return false
        if (!supabase.isConfigured) return false
        return try {
            val active = ensureFreshSession(session)
            val profile = supabase.fetchOrCreateProfile(active.accessToken, active.userId, active.email)
            if (profile.isBlocked || !profile.isPro) {
                prefs.updateCachedAccessStatus(profile, deviceVerified = false)
                false
            } else {
                val deviceCheck = supabase.registerDevice(
                    accessToken = active.accessToken,
                    deviceId = prefs.getDeviceId(),
                    deviceName = prefs.getDeviceName()
                )
                prefs.updateCachedAccessStatus(profile, deviceVerified = deviceCheck.allowed)
                deviceCheck.allowed
            }
        } catch (_: Exception) {
            prefs.computeIsKeyboardUnlocked()
        }
    }

    // ==================== ADMIN OPERATIONS ====================

    suspend fun loadAdminDashboard(): AdminDashboardData {
        val session = prefs.getSession() ?: throw SupabaseApiException("Admin login zaroori hai")
        val active = ensureFreshSession(session)
        val profiles = supabase.adminFetchAllProfiles(active.accessToken)
        val payments = supabase.adminFetchAllPayments(active.accessToken)
        val devices = supabase.adminFetchAllDevices(active.accessToken)
        return AdminDashboardData(profiles = profiles, payments = payments, devices = devices)
    }

    suspend fun adminProcessPayment(paymentId: String, approve: Boolean) {
        val session = prefs.getSession() ?: throw SupabaseApiException("Admin session missing")
        val active = ensureFreshSession(session)
        supabase.adminProcessPayment(active.accessToken, paymentId, approve)
    }

    suspend fun adminUpdateUser(
        userId: String,
        isPro: Boolean,
        isBlocked: Boolean,
        plan: PlanType
    ) {
        val session = prefs.getSession() ?: throw SupabaseApiException("Admin session missing")
        val active = ensureFreshSession(session)
        supabase.adminUpdateUserProfile(active.accessToken, userId, isPro, isBlocked, plan)
    }

    suspend fun adminDeleteDevice(deviceRowId: String) {
        val session = prefs.getSession() ?: throw SupabaseApiException("Admin session missing")
        val active = ensureFreshSession(session)
        supabase.adminDeleteDeviceRow(active.accessToken, deviceRowId)
    }

    suspend fun adminResetUserPassword(userId: String, email: String) {
        val session = prefs.getSession() ?: throw SupabaseApiException("Admin session missing")
        val active = ensureFreshSession(session)
        supabase.adminTriggerUserPasswordReset(active.accessToken, userId, email)
    }
}
