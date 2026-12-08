package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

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
    val autoSymbols: Boolean = true,
    val iphoneDrop: Boolean = false,
    val iphoneEmoji: Boolean = false,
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

@Keep
@IgnoreExtraProperties
data class UserProfileDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val pro: Boolean = false,
    val blocked: Boolean = false,
    val admin: Boolean = false,
    val plan: String = "NONE",
    val maxDevices: Long = 1L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val maxDevicesInt: Int
        get() = maxDevices.toInt().coerceIn(1, 4)
}

@Keep
@IgnoreExtraProperties
data class PaymentDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val userEmail: String = "",
    val plan: String = "1_MOBILE",
    val amount: Long = 1500L,
    val paymentMethod: String = "JazzCash",
    val senderNumber: String = "",
    val trxId: String = "",
    val screenshotBase64: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserDeviceDto(
    @DocumentId val id: String = "",
    val userId: String = "",
    val deviceId: String = "",
    val deviceName: String = "",
    val slot: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface AppAuthDestination {
    data object Loading : AppAuthDestination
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

    data class AdminDashboard(
        val profile: UserProfileDto
    ) : AppAuthDestination
}
