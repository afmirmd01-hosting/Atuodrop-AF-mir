package com.example.data.remote

import com.example.BuildConfig
import com.example.data.model.AdminActionRpcResponse
import com.example.data.model.AuthResponseDto
import com.example.data.model.DeviceLockRpcResponse
import com.example.data.model.PaymentDto
import com.example.data.model.PlanType
import com.example.data.model.SupabaseErrorDto
import com.example.data.model.UserDeviceDto
import com.example.data.model.UserProfileDto
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

class SupabaseApiException(
    override val message: String,
    val statusCode: Int = 0
) : Exception(message)

class SupabaseClient {

    private val supabaseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    private val publishableKey: String
        get() = BuildConfig.SUPABASE_PUBLISHABLE_KEY.trim()

    val isConfigured: Boolean
        get() = supabaseUrl.startsWith("https://") &&
            !supabaseUrl.contains("YOUR_PROJECT_ID", ignoreCase = true) &&
            publishableKey.isNotBlank() &&
            !publishableKey.contains("YOUR_SUPABASE_PUBLISHABLE", ignoreCase = true)

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .build()

    private val moshi: Moshi = Moshi.Builder()
        .addLast(KotlinJsonAdapterFactory())
        .build()

    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    private fun ensureConfigured() {
        if (!isConfigured) {
            throw SupabaseApiException(
                "Supabase configured nahi hai. AI Studio Secrets me SUPABASE_URL aur SUPABASE_PUBLISHABLE_KEY set karein."
            )
        }
    }

    // ==================== AUTH ENDPOINTS ====================

    suspend fun signUpWithOtp(email: String, password: String): AuthResponseDto {
        ensureConfigured()
        val body = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/auth/v1/signup",
            jsonBody = body
        )
        return moshi.adapter(AuthResponseDto::class.java).fromJson(raw) ?: AuthResponseDto()
    }

    suspend fun verifyOtp(email: String, otpCode: String, type: String): AuthResponseDto {
        ensureConfigured()
        val body = JSONObject()
            .put("email", email.trim())
            .put("token", otpCode.trim())
            .put("type", type)
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/auth/v1/verify",
            jsonBody = body
        )
        return moshi.adapter(AuthResponseDto::class.java).fromJson(raw) ?: AuthResponseDto()
    }

    suspend fun resendSignupOtp(email: String) {
        ensureConfigured()
        val body = JSONObject()
            .put("email", email.trim())
            .put("type", "signup")
            .toString()
        executeRequest(
            method = "POST",
            path = "/auth/v1/resend",
            jsonBody = body
        )
    }

    suspend fun signInWithPassword(email: String, password: String): AuthResponseDto {
        ensureConfigured()
        val body = JSONObject()
            .put("email", email.trim())
            .put("password", password)
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/auth/v1/token?grant_type=password",
            jsonBody = body,
            isPasswordLogin = true
        )
        return moshi.adapter(AuthResponseDto::class.java).fromJson(raw)
            ?: throw SupabaseApiException("Login response empty aaya")
    }

    suspend fun sendPasswordResetOtp(email: String) {
        ensureConfigured()
        val body = JSONObject()
            .put("email", email.trim())
            .toString()
        executeRequest(
            method = "POST",
            path = "/auth/v1/recover",
            jsonBody = body
        )
    }

    suspend fun updatePassword(accessToken: String, newPassword: String) {
        ensureConfigured()
        val body = JSONObject()
            .put("password", newPassword)
            .toString()
        executeRequest(
            method = "PUT",
            path = "/auth/v1/user",
            jsonBody = body,
            bearerToken = accessToken
        )
    }

    suspend fun refreshSession(refreshToken: String): AuthResponseDto {
        ensureConfigured()
        val body = JSONObject()
            .put("refresh_token", refreshToken)
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/auth/v1/token?grant_type=refresh_token",
            jsonBody = body
        )
        return moshi.adapter(AuthResponseDto::class.java).fromJson(raw)
            ?: throw SupabaseApiException("Session refresh failed")
    }

    suspend fun signOut(accessToken: String) {
        if (!isConfigured) return
        runCatching {
            executeRequest(
                method = "POST",
                path = "/auth/v1/logout",
                jsonBody = "{}",
                bearerToken = accessToken
            )
        }
    }

    // ==================== USER PROFILE / DEVICE LOCK / PAYMENTS ====================

    suspend fun fetchOrCreateProfile(
        accessToken: String,
        userId: String,
        email: String
    ): UserProfileDto {
        ensureConfigured()
        val encodedUid = encodeParam(userId)
        val raw = executeRequest(
            method = "GET",
            path = "/rest/v1/profiles?id=eq.$encodedUid&select=*",
            bearerToken = accessToken
        )
        val listType = Types.newParameterizedType(List::class.java, UserProfileDto::class.java)
        val adapter = moshi.adapter<List<UserProfileDto>>(listType)
        val existing = adapter.fromJson(raw).orEmpty().firstOrNull()
        if (existing != null) return existing

        val insertBody = JSONObject()
            .put("id", userId)
            .put("email", email.trim())
            .toString()
        val insertedRaw = executeRequest(
            method = "POST",
            path = "/rest/v1/profiles",
            jsonBody = insertBody,
            bearerToken = accessToken,
            preferHeader = "resolution=merge-duplicates,return=representation"
        )
        return adapter.fromJson(insertedRaw).orEmpty().firstOrNull()
            ?: UserProfileDto(id = userId, email = email)
    }

    suspend fun registerDevice(
        accessToken: String,
        deviceId: String,
        deviceName: String
    ): DeviceLockRpcResponse {
        ensureConfigured()
        val body = JSONObject()
            .put("p_device_id", deviceId)
            .put("p_device_name", deviceName)
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/rest/v1/rpc/register_user_device",
            jsonBody = body,
            bearerToken = accessToken
        )
        return moshi.adapter(DeviceLockRpcResponse::class.java).fromJson(raw)
            ?: DeviceLockRpcResponse(allowed = false, reason = "ERROR", message = "Device verify nahi ho saka")
    }

    suspend fun removeDevice(accessToken: String, userId: String, deviceId: String) {
        if (!isConfigured) return
        val encodedUid = encodeParam(userId)
        val encodedDid = encodeParam(deviceId)
        executeRequest(
            method = "DELETE",
            path = "/rest/v1/user_devices?user_id=eq.$encodedUid&device_id=eq.$encodedDid",
            bearerToken = accessToken
        )
    }

    suspend fun fetchUserPayments(accessToken: String, userId: String): List<PaymentDto> {
        ensureConfigured()
        val encodedUid = encodeParam(userId)
        val raw = executeRequest(
            method = "GET",
            path = "/rest/v1/payments?user_id=eq.$encodedUid&order=created_at.desc&select=*",
            bearerToken = accessToken
        )
        val listType = Types.newParameterizedType(List::class.java, PaymentDto::class.java)
        return moshi.adapter<List<PaymentDto>>(listType).fromJson(raw).orEmpty()
    }

    suspend fun submitPayment(
        accessToken: String,
        userId: String,
        email: String,
        plan: PlanType,
        senderNumber: String,
        trxId: String
    ): PaymentDto {
        ensureConfigured()
        val body = JSONObject()
            .put("user_id", userId)
            .put("user_email", email.trim())
            .put("plan", plan.dbValue)
            .put("amount", plan.priceRs)
            .put("payment_method", "JazzCash")
            .put("sender_number", senderNumber.trim())
            .put("trx_id", trxId.trim())
            .put("status", "pending")
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/rest/v1/payments",
            jsonBody = body,
            bearerToken = accessToken,
            preferHeader = "return=representation"
        )
        val listType = Types.newParameterizedType(List::class.java, PaymentDto::class.java)
        return moshi.adapter<List<PaymentDto>>(listType).fromJson(raw).orEmpty().firstOrNull()
            ?: throw SupabaseApiException("Payment submit nahi ho saki")
    }

    // ==================== ADMIN ENDPOINTS ====================

    suspend fun adminFetchAllProfiles(accessToken: String): List<UserProfileDto> {
        ensureConfigured()
        val raw = executeRequest(
            method = "GET",
            path = "/rest/v1/profiles?order=created_at.desc&select=*",
            bearerToken = accessToken
        )
        val listType = Types.newParameterizedType(List::class.java, UserProfileDto::class.java)
        return moshi.adapter<List<UserProfileDto>>(listType).fromJson(raw).orEmpty()
    }

    suspend fun adminFetchAllPayments(accessToken: String): List<PaymentDto> {
        ensureConfigured()
        val raw = executeRequest(
            method = "GET",
            path = "/rest/v1/payments?order=created_at.desc&select=*",
            bearerToken = accessToken
        )
        val listType = Types.newParameterizedType(List::class.java, PaymentDto::class.java)
        return moshi.adapter<List<PaymentDto>>(listType).fromJson(raw).orEmpty()
    }

    suspend fun adminFetchAllDevices(accessToken: String): List<UserDeviceDto> {
        ensureConfigured()
        val raw = executeRequest(
            method = "GET",
            path = "/rest/v1/user_devices?order=created_at.desc&select=*",
            bearerToken = accessToken
        )
        val listType = Types.newParameterizedType(List::class.java, UserDeviceDto::class.java)
        return moshi.adapter<List<UserDeviceDto>>(listType).fromJson(raw).orEmpty()
    }

    suspend fun adminProcessPayment(
        accessToken: String,
        paymentId: String,
        approve: Boolean
    ): AdminActionRpcResponse {
        ensureConfigured()
        val body = JSONObject()
            .put("p_payment_id", paymentId)
            .put("p_action", if (approve) "approve" else "reject")
            .toString()
        val raw = executeRequest(
            method = "POST",
            path = "/rest/v1/rpc/admin_process_payment",
            jsonBody = body,
            bearerToken = accessToken
        )
        return moshi.adapter(AdminActionRpcResponse::class.java).fromJson(raw)
            ?: AdminActionRpcResponse(success = true, message = "Updated")
    }

    suspend fun adminUpdateUserProfile(
        accessToken: String,
        userId: String,
        isPro: Boolean,
        isBlocked: Boolean,
        plan: PlanType
    ): UserProfileDto? {
        ensureConfigured()
        val encodedUid = encodeParam(userId)
        val body = JSONObject()
            .put("is_pro", isPro)
            .put("is_blocked", isBlocked)
            .put("plan", plan.dbValue)
            .put("max_devices", plan.maxDevices)
            .toString()
        val raw = executeRequest(
            method = "PATCH",
            path = "/rest/v1/profiles?id=eq.$encodedUid",
            jsonBody = body,
            bearerToken = accessToken,
            preferHeader = "return=representation"
        )
        val listType = Types.newParameterizedType(List::class.java, UserProfileDto::class.java)
        return moshi.adapter<List<UserProfileDto>>(listType).fromJson(raw).orEmpty().firstOrNull()
    }

    suspend fun adminDeleteDeviceRow(accessToken: String, deviceRowId: String) {
        ensureConfigured()
        val encodedId = encodeParam(deviceRowId)
        executeRequest(
            method = "DELETE",
            path = "/rest/v1/user_devices?id=eq.$encodedId",
            bearerToken = accessToken
        )
    }

    suspend fun adminTriggerUserPasswordReset(accessToken: String, userId: String, email: String) {
        ensureConfigured()
        sendPasswordResetOtp(email)
        val encodedUid = encodeParam(userId)
        val body = JSONObject()
            .put("password_reset_requested_at", java.time.Instant.now().toString())
            .toString()
        runCatching {
            executeRequest(
                method = "PATCH",
                path = "/rest/v1/profiles?id=eq.$encodedUid",
                jsonBody = body,
                bearerToken = accessToken
            )
        }
    }

    // ==================== INTERNAL HTTP HELPER ====================

    private suspend fun executeRequest(
        method: String,
        path: String,
        jsonBody: String? = null,
        bearerToken: String? = null,
        preferHeader: String? = null,
        isPasswordLogin: Boolean = false
    ): String = withContext(Dispatchers.IO) {
        val url = "$supabaseUrl$path"
        val builder = Request.Builder()
            .url(url)
            .header("apikey", publishableKey)
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")

        val token = bearerToken?.takeIf { it.isNotBlank() } ?: publishableKey
        builder.header("Authorization", "Bearer $token")

        if (!preferHeader.isNullOrBlank()) {
            builder.header("Prefer", preferHeader)
        }

        val requestBody = jsonBody?.toRequestBody(jsonMediaType)
        when (method.uppercase()) {
            "GET" -> builder.get()
            "POST" -> builder.post(requestBody ?: "{}".toRequestBody(jsonMediaType))
            "PUT" -> builder.put(requestBody ?: "{}".toRequestBody(jsonMediaType))
            "PATCH" -> builder.patch(requestBody ?: "{}".toRequestBody(jsonMediaType))
            "DELETE" -> if (requestBody != null) builder.delete(requestBody) else builder.delete()
            else -> builder.method(method, requestBody)
        }

        httpClient.newCall(builder.build()).execute().use { response ->
            val responseText = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val parsedMsg = parseErrorMessage(responseText, response.code, isPasswordLogin)
                throw SupabaseApiException(parsedMsg, response.code)
            }
            responseText
        }
    }

    private fun parseErrorMessage(raw: String, code: Int, isPasswordLogin: Boolean): String {
        val dto = runCatching {
            moshi.adapter(SupabaseErrorDto::class.java).fromJson(raw)
        }.getOrNull()

        val combined = listOfNotNull(
            dto?.errorDescription,
            dto?.msg,
            dto?.message,
            dto?.error
        ).joinToString(" ").trim()

        if (isPasswordLogin && (
                combined.contains("invalid login credentials", ignoreCase = true) ||
                    combined.contains("invalid_credentials", ignoreCase = true) ||
                    code == 400
                ) && !combined.contains("confirm", ignoreCase = true)
        ) {
            return "Password Galat Hai"
        }
        if (combined.contains("email not confirmed", ignoreCase = true)) {
            return "Email Verify nahi hui. OTP verify karein."
        }
        if (combined.contains("already registered", ignoreCase = true)) {
            return "Ye Email pehle se registered hai. Login karein."
        }
        if (combined.contains("token has expired", ignoreCase = true) ||
            combined.contains("otp_expired", ignoreCase = true) ||
            combined.contains("invalid token", ignoreCase = true)
        ) {
            return "OTP galat ya expire ho gaya hai."
        }
        return combined.ifBlank { "Server error ($code)" }
    }

    private fun encodeParam(value: String): String =
        URLEncoder.encode(value, Charsets.UTF_8.name())
}
