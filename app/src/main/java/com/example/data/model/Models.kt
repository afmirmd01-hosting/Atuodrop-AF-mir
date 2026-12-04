package com.example.data.model

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

enum class PlanType(
    val dbValue: String,
    val title: String,
    val priceRs: Int,
    val days: Int,
    val maxDevices: Int
) {
    ONE_MOBILE(
        dbValue = "1_MOBILE",
        title = "1 MOBILE = Rs.1500 - 99999 DIN",
        priceRs = 1500,
        days = 99999,
        maxDevices = 1
    ),
    FOUR_MOBILE(
        dbValue = "4_MOBILE",
        title = "4 MOBILE = Rs.5000 - 99999 DIN",
        priceRs = 5000,
        days = 99999,
        maxDevices = 4
    );

    companion object {
        fun fromDb(value: String?): PlanType {
            return entries.firstOrNull { it.dbValue == value } ?: ONE_MOBILE
        }
    }
}

enum class GapOption(val seconds: Float, val delayMs: Long, val label: String) {
    GAP_0_1(0.1f, 100L, "0.1s"),
    GAP_0_2(0.2f, 200L, "0.2s"),
    GAP_0_3(0.3f, 300L, "0.3s"),
    GAP_0_5(0.5f, 500L, "0.5s"),
    GAP_0_9(0.9f, 900L, "0.9s"),
    GAP_1_0(1.0f, 1000L, "1.0s");

    companion object {
        fun fromSeconds(value: Float): GapOption {
            return entries.minByOrNull { kotlin.math.abs(it.seconds - value) } ?: GAP_0_1
        }
    }
}

data class KeyboardSettings(
    val autoDrop: Boolean = false,
    val autoNums: Boolean = false,
    val autoAlpha: Boolean = false,
    val autoWords: Boolean = false,
    val iphoneDrop: Boolean = false,
    val simpleType: Boolean = false,
    val gapSeconds: Float = 0.1f,
    val shortcuts: List<String> = listOf(
        "Salam",
        "Assalam o Alaikum",
        "JazakAllah Khair",
        "AF Mir Typerboard",
        "Ok Done",
        "Wait Karo"
    ),
    val hapticEnabled: Boolean = true
)

@JsonClass(generateAdapter = true)
data class AuthUserDto(
    @Json(name = "id") val id: String,
    @Json(name = "email") val email: String? = null
)

@JsonClass(generateAdapter = true)
data class AuthResponseDto(
    @Json(name = "access_token") val accessToken: String? = null,
    @Json(name = "refresh_token") val refreshToken: String? = null,
    @Json(name = "user") val user: AuthUserDto? = null
)

@JsonClass(generateAdapter = true)
data class SupabaseErrorDto(
    @Json(name = "error") val error: String? = null,
    @Json(name = "error_description") val errorDescription: String? = null,
    @Json(name = "msg") val msg: String? = null,
    @Json(name = "message") val message: String? = null,
    @Json(name = "error_code") val errorCode: String? = null
)

@JsonClass(generateAdapter = true)
data class UserProfileDto(
    @Json(name = "id") val id: String,
    @Json(name = "email") val email: String = "",
    @Json(name = "is_admin") val isAdmin: Boolean = false,
    @Json(name = "is_pro") val isPro: Boolean = false,
    @Json(name = "is_blocked") val isBlocked: Boolean = false,
    @Json(name = "plan") val plan: String = "NONE",
    @Json(name = "max_devices") val maxDevices: Int = 1,
    @Json(name = "pro_expires_at") val proExpiresAt: String? = null,
    @Json(name = "password_reset_requested_at") val passwordResetRequestedAt: String? = null,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class PaymentDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "user_email") val userEmail: String = "",
    @Json(name = "plan") val plan: String = "1_MOBILE",
    @Json(name = "amount") val amount: Int = 1500,
    @Json(name = "payment_method") val paymentMethod: String = "JazzCash",
    @Json(name = "sender_number") val senderNumber: String = "",
    @Json(name = "trx_id") val trxId: String = "",
    @Json(name = "status") val status: String = "pending",
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class UserDeviceDto(
    @Json(name = "id") val id: String = "",
    @Json(name = "user_id") val userId: String = "",
    @Json(name = "device_id") val deviceId: String = "",
    @Json(name = "device_name") val deviceName: String = "",
    @Json(name = "last_active_at") val lastActiveAt: String? = null,
    @Json(name = "created_at") val createdAt: String? = null
)

@JsonClass(generateAdapter = true)
data class DeviceLockRpcResponse(
    @Json(name = "allowed") val allowed: Boolean = false,
    @Json(name = "reason") val reason: String = "",
    @Json(name = "message") val message: String = "",
    @Json(name = "max_devices") val maxDevices: Int? = null
)

@JsonClass(generateAdapter = true)
data class AdminActionRpcResponse(
    @Json(name = "success") val success: Boolean = false,
    @Json(name = "message") val message: String = ""
)

data class UserSession(
    val accessToken: String,
    val refreshToken: String,
    val userId: String,
    val email: String
)

sealed interface AppAuthDestination {
    data object Loading : AppAuthDestination
    data object Login : AppAuthDestination
    data class PaymentLocked(
        val profile: UserProfileDto,
        val latestPayment: PaymentDto?
    ) : AppAuthDestination
    data class BlockedDeviceOrAccount(
        val message: String,
        val email: String
    ) : AppAuthDestination
    data class UnlockedHome(
        val profile: UserProfileDto
    ) : AppAuthDestination
    data object AdminDashboard : AppAuthDestination
}
