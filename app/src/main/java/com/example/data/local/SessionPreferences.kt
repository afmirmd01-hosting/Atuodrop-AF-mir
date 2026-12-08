package com.example.data.local

import android.annotation.SuppressLint
import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import com.example.data.model.KeyboardSettings
import com.example.data.model.UserProfileDto
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.UUID

class SessionPreferences(context: Context) {

    private val appContext = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _keyboardSettings = MutableStateFlow(readKeyboardSettings())
    val keyboardSettings: StateFlow<KeyboardSettings> = _keyboardSettings.asStateFlow()

    private val _isKeyboardUnlocked = MutableStateFlow(computeIsKeyboardUnlocked())
    val isKeyboardUnlocked: StateFlow<Boolean> = _isKeyboardUnlocked.asStateFlow()

    private val listener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        _keyboardSettings.value = readKeyboardSettings()
        _isKeyboardUnlocked.value = computeIsKeyboardUnlocked()
    }

    init {
        prefs.registerOnSharedPreferenceChangeListener(listener)
    }

    @SuppressLint("HardwareIds")
    fun getDeviceId(): String {
        val existing = prefs.getString(KEY_DEVICE_ID, null)
        if (!existing.isNullOrBlank()) return existing

        val androidId = runCatching {
            Settings.Secure.getString(appContext.contentResolver, Settings.Secure.ANDROID_ID)
        }.getOrNull()

        val generated = if (!androidId.isNullOrBlank() && androidId != "9774d56d682e549c") {
            "android_$androidId"
        } else {
            "dev_${UUID.randomUUID()}"
        }
        prefs.edit().putString(KEY_DEVICE_ID, generated).apply()
        return generated
    }

    fun getDeviceName(): String {
        val manufacturer = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return listOf(manufacturer, model)
            .filter { it.isNotBlank() }
            .distinct()
            .joinToString(" ")
            .ifBlank { "Android Mobile" }
            .take(100)
    }

    fun updateCachedAccessStatus(profile: UserProfileDto, deviceVerified: Boolean) {
        val uid = profile.userId.ifBlank { profile.id }
        prefs.edit()
            .putString(KEY_USER_ID, uid)
            .putString(KEY_USER_EMAIL, profile.email)
            .putBoolean(KEY_CACHED_IS_PRO, profile.pro)
            .putBoolean(KEY_CACHED_IS_BLOCKED, profile.blocked)
            .putBoolean(KEY_CACHED_IS_ADMIN, profile.admin)
            .putString(KEY_CACHED_PLAN, profile.plan)
            .putInt(KEY_CACHED_MAX_DEVICES, profile.maxDevicesInt)
            .putBoolean(KEY_CACHED_DEVICE_VERIFIED, deviceVerified)
            .apply()
        _isKeyboardUnlocked.value = computeIsKeyboardUnlocked()
    }

    fun clearSession() {
        prefs.edit()
            .remove(KEY_USER_ID)
            .remove(KEY_USER_EMAIL)
            .remove(KEY_CACHED_IS_PRO)
            .remove(KEY_CACHED_IS_BLOCKED)
            .remove(KEY_CACHED_IS_ADMIN)
            .remove(KEY_CACHED_PLAN)
            .remove(KEY_CACHED_MAX_DEVICES)
            .remove(KEY_CACHED_DEVICE_VERIFIED)
            .apply()
        _isKeyboardUnlocked.value = false
    }

    fun computeIsKeyboardUnlocked(): Boolean {
        val currentFirebaseUid = runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
        val cachedUid = prefs.getString(KEY_USER_ID, null)
        val hasMatchingSession = !currentFirebaseUid.isNullOrBlank() && currentFirebaseUid == cachedUid
        val isPro = prefs.getBoolean(KEY_CACHED_IS_PRO, false)
        val isBlocked = prefs.getBoolean(KEY_CACHED_IS_BLOCKED, false)
        val deviceVerified = prefs.getBoolean(KEY_CACHED_DEVICE_VERIFIED, false)
        return hasMatchingSession && isPro && !isBlocked && deviceVerified
    }

    fun getCachedProfileIfUnlocked(uid: String): UserProfileDto? {
        val cachedUid = prefs.getString(KEY_USER_ID, null)
        if (cachedUid != uid) return null
        val isPro = prefs.getBoolean(KEY_CACHED_IS_PRO, false)
        val isBlocked = prefs.getBoolean(KEY_CACHED_IS_BLOCKED, false)
        val deviceVerified = prefs.getBoolean(KEY_CACHED_DEVICE_VERIFIED, false)
        if (!isPro || isBlocked || !deviceVerified) return null
        val cachedEmail = prefs.getString(KEY_USER_EMAIL, "") ?: ""
        return UserProfileDto(
            id = uid,
            userId = uid,
            email = cachedEmail,
            pro = true,
            blocked = false,
            admin = prefs.getBoolean(KEY_CACHED_IS_ADMIN, false) &&
                cachedEmail.trim().equals("atequnar1@gmail.com", ignoreCase = true),
            plan = prefs.getString(KEY_CACHED_PLAN, "1_MOBILE") ?: "1_MOBILE",
            maxDevices = prefs.getInt(KEY_CACHED_MAX_DEVICES, 1).toLong()
        )
    }

    fun getCachedEmail(): String = prefs.getString(KEY_USER_EMAIL, "") ?: ""

    fun isCachedAdmin(): Boolean =
        prefs.getBoolean(KEY_CACHED_IS_ADMIN, false) &&
            getCachedEmail().trim().equals("atequnar1@gmail.com", ignoreCase = true)

    fun readKeyboardSettings(): KeyboardSettings {
        val rawShortcuts = prefs.getString(KEY_SHORTCUTS, null)
        val shortcuts = if (rawShortcuts == null) {
            KeyboardSettings().shortcuts
        } else {
            rawShortcuts.split(SHORTCUT_DELIMITER).filter { it.isNotBlank() }
        }
        return KeyboardSettings(
            autoDrop = prefs.getBoolean(KEY_AUTO_DROP, false),
            autoNums = prefs.getBoolean(KEY_AUTO_NUMS, false),
            autoAlpha = prefs.getBoolean(KEY_AUTO_ALPHA, false),
            autoWords = prefs.getBoolean(KEY_AUTO_WORDS, false),
            autoSymbols = prefs.getBoolean(KEY_AUTO_SYMBOLS, true),
            iphoneDrop = prefs.getBoolean(KEY_IPHONE_DROP, false),
            iphoneEmoji = prefs.getBoolean(KEY_IPHONE_EMOJI, false),
            simpleType = prefs.getBoolean(KEY_SIMPLE_TYPE, false),
            gapSeconds = prefs.getFloat(KEY_GAP_SECONDS, 0.1f),
            shortcuts = shortcuts,
            hapticEnabled = prefs.getBoolean(KEY_HAPTIC_ENABLED, true)
        )
    }

    fun updateKeyboardSettings(transform: (KeyboardSettings) -> KeyboardSettings) {
        val updated = transform(readKeyboardSettings())
        prefs.edit()
            .putBoolean(KEY_AUTO_DROP, updated.autoDrop)
            .putBoolean(KEY_AUTO_NUMS, updated.autoNums)
            .putBoolean(KEY_AUTO_ALPHA, updated.autoAlpha)
            .putBoolean(KEY_AUTO_WORDS, updated.autoWords)
            .putBoolean(KEY_AUTO_SYMBOLS, updated.autoSymbols)
            .putBoolean(KEY_IPHONE_DROP, updated.iphoneDrop)
            .putBoolean(KEY_IPHONE_EMOJI, updated.iphoneEmoji)
            .putBoolean(KEY_SIMPLE_TYPE, updated.simpleType)
            .putFloat(KEY_GAP_SECONDS, updated.gapSeconds)
            .putString(KEY_SHORTCUTS, updated.shortcuts.joinToString(SHORTCUT_DELIMITER))
            .putBoolean(KEY_HAPTIC_ENABLED, updated.hapticEnabled)
            .apply()
        _keyboardSettings.value = updated
    }

    companion object {
        private const val PREFS_NAME = "af_mir_typerboard_prefs"
        private const val SHORTCUT_DELIMITER = "\u001F"

        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_USER_ID = "user_id"
        private const val KEY_USER_EMAIL = "user_email"
        private const val KEY_CACHED_IS_PRO = "cached_is_pro"
        private const val KEY_CACHED_IS_BLOCKED = "cached_is_blocked"
        private const val KEY_CACHED_IS_ADMIN = "cached_is_admin"
        private const val KEY_CACHED_PLAN = "cached_plan"
        private const val KEY_CACHED_MAX_DEVICES = "cached_max_devices"
        private const val KEY_CACHED_DEVICE_VERIFIED = "cached_device_verified"

        private const val KEY_AUTO_DROP = "kb_auto_drop"
        private const val KEY_AUTO_NUMS = "kb_auto_nums"
        private const val KEY_AUTO_ALPHA = "kb_auto_alpha"
        private const val KEY_AUTO_WORDS = "kb_auto_words"
        private const val KEY_AUTO_SYMBOLS = "kb_auto_symbols"
        private const val KEY_IPHONE_DROP = "kb_iphone_drop"
        private const val KEY_IPHONE_EMOJI = "kb_iphone_emoji"
        private const val KEY_SIMPLE_TYPE = "kb_simple_type"
        private const val KEY_GAP_SECONDS = "kb_gap_seconds"
        private const val KEY_SHORTCUTS = "kb_shortcuts"
        private const val KEY_HAPTIC_ENABLED = "kb_haptic_enabled"
    }
}
