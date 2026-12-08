package com.example.data.repository

import android.content.Context
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.clearCredentialAndFirebaseAuth
import com.example.data.local.SessionPreferences
import com.example.data.model.AppAuthDestination
import com.example.data.model.PaymentDto
import com.example.data.model.PlanType
import com.example.data.model.UserDeviceDto
import com.example.data.model.UserProfileDto
import com.example.data.remote.OperationType
import com.example.data.remote.friendlyFirestoreMessage
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

data class AdminDashboardData(
    val profiles: List<UserProfileDto>,
    val payments: List<PaymentDto>,
    val devices: List<UserDeviceDto>
) {
    val totalUsers: Int get() = profiles.size
    val pendingPayments: List<PaymentDto> get() = payments.filter { it.status == "pending" }
    val proUsersCount: Int get() = profiles.count { it.pro && !it.blocked }
}

class TyperboardRepository(
    private val db: FirebaseFirestore,
    val prefs: SessionPreferences,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context, prefs: SessionPreferences = SessionPreferences(context)) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        prefs = prefs
    )

    val keyboardSettings = prefs.keyboardSettings
    val isKeyboardUnlocked: StateFlow<Boolean> = prefs.isKeyboardUnlocked

    @Volatile
    private var lastImeSyncAtMs: Long = 0L

    fun isBootstrappedAdmin(user: FirebaseUser?): Boolean {
        return user != null &&
            user.isEmailVerified &&
            user.email?.trim().equals(OWNER_ADMIN_EMAIL, ignoreCase = true)
    }

    private fun requireCurrentUser(): FirebaseUser {
        return auth.currentUser
            ?: throw IllegalStateException("Google Sign-In zaroori hai.")
    }

    fun getInstantCachedDestination(currentUserId: String): AppAuthDestination? {
        val cached = prefs.getCachedProfileIfUnlocked(currentUserId) ?: return null
        return AppAuthDestination.UnlockedHome(cached)
    }

    suspend fun resolveCurrentDestination(preferAdminDashboard: Boolean = false): AppAuthDestination {
        val user = auth.currentUser ?: run {
            prefs.clearSession()
            return AppAuthDestination.BlockedDeviceOrAccount(
                message = "Session khatam ho gaya hai. Dobara Google Login karein.",
                email = ""
            )
        }
        return try {
            val profile = fetchOrCreateProfile(user)
            evaluateUserAccess(user, profile, preferAdminDashboard)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val cached = prefs.getCachedProfileIfUnlocked(user.uid)
            if (cached != null && !preferAdminDashboard) {
                AppAuthDestination.UnlockedHome(cached)
            } else {
                AppAuthDestination.BlockedDeviceOrAccount(
                    message = friendlyFirestoreMessage(e, "Account load karne me masla aaya."),
                    email = user.email.orEmpty()
                )
            }
        }
    }

    suspend fun fetchOrCreateProfile(user: FirebaseUser): UserProfileDto {
        val uid = user.uid
        val docPath = "users/$uid"
        val docRef = db.collection("users").document(uid)
        val snapshot = try {
            docRef.get().await()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            throw e
        }

        val email = user.email.orEmpty().ifBlank { "$uid@google.user" }.take(254)
        val displayName = user.displayName.orEmpty().take(100)

        if (!snapshot.exists()) {
            val createPayload = mapOf(
                "userId" to uid,
                "email" to email,
                "displayName" to displayName,
                "pro" to false,
                "blocked" to false,
                "admin" to false,
                "plan" to "NONE",
                "maxDevices" to 1L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            try {
                docRef.set(createPayload).await()
                if (isBootstrappedAdmin(user)) {
                    docRef.update(
                        mapOf(
                            "pro" to true,
                            "admin" to true,
                            "plan" to PlanType.FOUR_MOBILE.dbValue,
                            "maxDevices" to 4L,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.CREATE, docPath)
                throw e
            }
            val fresh = docRef.get().await()
            return fresh.toObject(
                UserProfileDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: UserProfileDto(id = uid, userId = uid, email = email, displayName = displayName)
        }

        val profile = snapshot.toObject(
            UserProfileDto::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
        ) ?: UserProfileDto(id = uid, userId = uid, email = email, displayName = displayName)

        if (isBootstrappedAdmin(user) && (!profile.admin || !profile.pro)) {
            runCatching {
                docRef.update(
                    mapOf(
                        "pro" to true,
                        "admin" to true,
                        "plan" to PlanType.FOUR_MOBILE.dbValue,
                        "maxDevices" to 4L,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }.onFailure {
                handleFirestoreError(it, OperationType.UPDATE, docPath)
            }
            val refreshed = docRef.get().await()
            return refreshed.toObject(
                UserProfileDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: profile.copy(pro = true, admin = true, plan = PlanType.FOUR_MOBILE.dbValue, maxDevices = 4L)
        }

        return if (isBootstrappedAdmin(user)) profile else profile.copy(admin = false)
    }

    private suspend fun evaluateUserAccess(
        user: FirebaseUser,
        profile: UserProfileDto,
        preferAdminDashboard: Boolean
    ): AppAuthDestination {
        val isAdminUser = isBootstrappedAdmin(user)
        if (preferAdminDashboard) {
            if (!isAdminUser) {
                prefs.clearSession()
                throw IllegalStateException("Sirf atequnar1@gmail.com se hi Admin Panel open ho sakta hai.")
            }
            prefs.updateCachedAccessStatus(profile.copy(admin = true), deviceVerified = true)
            return AppAuthDestination.AdminDashboard(profile.copy(admin = true))
        }

        if (profile.blocked) {
            prefs.updateCachedAccessStatus(profile, deviceVerified = false)
            return AppAuthDestination.BlockedDeviceOrAccount(
                message = "Aapka Account BLOCK hai. Ateeq Rahman se rabta karein.",
                email = profile.email
            )
        }

        if (!profile.pro) {
            prefs.updateCachedAccessStatus(profile, deviceVerified = false)
            val latestPayment = fetchLatestUserPayment(user.uid)
            return AppAuthDestination.PaymentLocked(
                profile = profile,
                latestPayment = latestPayment
            )
        }

        val deviceAllowed = registerOrVerifyDeviceSlot(user.uid, profile.maxDevicesInt)
        return if (deviceAllowed) {
            prefs.updateCachedAccessStatus(profile, deviceVerified = true)
            AppAuthDestination.UnlockedHome(profile)
        } else {
            prefs.updateCachedAccessStatus(profile, deviceVerified = false)
            AppAuthDestination.BlockedDeviceOrAccount(
                message = "Ye Account pehle se ${profile.maxDevicesInt} Mobile me open hai",
                email = profile.email
            )
        }
    }

    private suspend fun fetchLatestUserPayment(uid: String): PaymentDto? {
        val path = "payments"
        return try {
            val snap = db.collection(path)
                .whereEqualTo("userId", uid)
                .get()
                .await()
            snap.toObjects(PaymentDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                .firstOrNull()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, path)
            null
        }
    }

    fun observeUserPayments(uid: String): Flow<List<PaymentDto>> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(emptyList())
            return@flow
        }
        val path = "payments"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(PaymentDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    private suspend fun registerOrVerifyDeviceSlot(uid: String, maxDevices: Int): Boolean {
        val deviceId = prefs.getDeviceId().take(128)
        val deviceName = prefs.getDeviceName().take(100)
        val devicesPath = "devices"
        val existingDevices = try {
            db.collection(devicesPath)
                .whereEqualTo("userId", uid)
                .get()
                .await()
                .toObjects(UserDeviceDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, devicesPath)
            throw e
        }

        val allowedLimit = maxDevices.coerceIn(1, 4)
        val matchingDevice = existingDevices.firstOrNull { it.deviceId == deviceId && it.slot.toInt() < allowedLimit }
        if (matchingDevice != null) {
            val docId = matchingDevice.id.ifBlank { "${uid}_slot_${matchingDevice.slot}" }
            return try {
                db.collection(devicesPath).document(docId)
                    .update(
                        mapOf(
                            "deviceName" to deviceName,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                    .await()
                true
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                handleFirestoreError(e, OperationType.UPDATE, "$devicesPath/$docId")
                true
            }
        }

        val usedSlots = existingDevices.map { it.slot.toInt() }.toSet()
        val freeSlot = (0 until allowedLimit).firstOrNull { it !in usedSlots } ?: return false
        val docId = "${uid}_slot_$freeSlot"
        val payload = mapOf(
            "userId" to uid,
            "deviceId" to deviceId,
            "deviceName" to deviceName,
            "slot" to freeSlot.toLong(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            db.collection(devicesPath).document(docId).set(payload).await()
            true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$devicesPath/$docId")
            false
        }
    }

    suspend fun submitPayment(
        plan: PlanType,
        senderNumber: String,
        trxId: String,
        screenshotBase64: String
    ): Result<PaymentDto> {
        val cleanSender = senderNumber.trim().take(25)
        val cleanTrx = trxId.trim().take(64)
        val cleanShot = screenshotBase64.trim()
        if (cleanSender.length < 7) {
            return Result.failure(IllegalArgumentException("Apna sahi JazzCash/Mobile number likhein"))
        }
        if (cleanTrx.length < 4) {
            return Result.failure(IllegalArgumentException("Sahi Trx ID likhein"))
        }
        if (cleanShot.length < 50 || cleanShot.length > 280_000) {
            return Result.failure(IllegalArgumentException("Payment ka screenshot select karein"))
        }
        val uid = auth.currentUser?.uid
            ?: return Result.failure(IllegalStateException("Google Login zaroori hai"))
        val email = auth.currentUser?.email.orEmpty().ifBlank { "$uid@google.user" }.take(254)
        val docRef = db.collection("payments").document()
        val docPath = docRef.path
        val payload = mapOf(
            "userId" to uid,
            "userEmail" to email,
            "plan" to plan.dbValue,
            "amount" to plan.priceRs.toLong(),
            "paymentMethod" to "JazzCash",
            "senderNumber" to cleanSender,
            "trxId" to cleanTrx,
            "screenshotBase64" to cleanShot,
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        return try {
            docRef.set(payload).await()
            val saved = docRef.get().await().toObject(
                PaymentDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: PaymentDto(
                id = docRef.id,
                userId = uid,
                userEmail = email,
                plan = plan.dbValue,
                amount = plan.priceRs.toLong(),
                paymentMethod = "JazzCash",
                senderNumber = cleanSender,
                trxId = cleanTrx,
                screenshotBase64 = cleanShot,
                status = "pending",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            Result.success(saved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logout(credentialManager: CredentialManager? = null) {
        withContext(NonCancellable) {
            val uid = auth.currentUser?.uid
            val deviceId = prefs.getDeviceId()
            lastImeSyncAtMs = 0L
            if (!uid.isNullOrBlank()) {
                runCatching {
                    val docs = db.collection("devices")
                        .whereEqualTo("userId", uid)
                        .get()
                        .await()
                    docs.documents.forEach { doc ->
                        if (doc.getString("deviceId") == deviceId) {
                            doc.reference.delete().await()
                        }
                    }
                }.onFailure {
                    handleFirestoreError(it, OperationType.DELETE, "devices")
                }
            }
            prefs.clearSession()
            clearCredentialAndFirebaseAuth(credentialManager)
        }
    }

    suspend fun syncImeUnlockState(force: Boolean = false): Boolean {
        val now = System.currentTimeMillis()
        if (!force && (now - lastImeSyncAtMs) < 30_000L) {
            return prefs.computeIsKeyboardUnlocked()
        }
        val user = auth.currentUser ?: run {
            prefs.clearSession()
            return false
        }
        lastImeSyncAtMs = now
        return try {
            val profile = fetchOrCreateProfile(user)
            if (profile.blocked || !profile.pro) {
                prefs.updateCachedAccessStatus(profile, deviceVerified = false)
                false
            } else {
                val allowed = registerOrVerifyDeviceSlot(user.uid, profile.maxDevicesInt)
                prefs.updateCachedAccessStatus(profile, deviceVerified = allowed)
                allowed
            }
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            prefs.computeIsKeyboardUnlocked()
        }
    }

    // ==================== ADMIN OPERATIONS ====================

    suspend fun loadAdminDashboard(): Result<AdminDashboardData> = coroutineScope {
        val user = auth.currentUser
            ?: return@coroutineScope Result.failure(IllegalStateException("Admin login zaroori hai"))
        if (!isBootstrappedAdmin(user)) {
            return@coroutineScope Result.failure(IllegalStateException("Sirf Admin ($OWNER_ADMIN_EMAIL) data dekh sakte hain."))
        }
        try {
            val usersDeferred = async {
                db.collection("users").get().await()
                    .toObjects(UserProfileDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            val paymentsDeferred = async {
                db.collection("payments").get().await()
                    .toObjects(PaymentDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
            }
            val devicesDeferred = async {
                db.collection("devices").get().await()
                    .toObjects(UserDeviceDto::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
            }
            Result.success(
                AdminDashboardData(
                    profiles = usersDeferred.await(),
                    payments = paymentsDeferred.await(),
                    devices = devicesDeferred.await()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "admin_dashboard")
            Result.failure(e)
        }
    }

    suspend fun adminProcessPayment(paymentId: String, approve: Boolean): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session missing"))
        if (!isBootstrappedAdmin(user)) {
            return Result.failure(IllegalStateException("Admin access required"))
        }
        val payRef = db.collection("payments").document(paymentId)
        return try {
            val snap = payRef.get().await()
            val payment = snap.toObject(
                PaymentDto::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            ) ?: return Result.failure(IllegalStateException("Payment record nahi mila"))

            val batch = db.batch()
            batch.update(
                payRef,
                mapOf(
                    "status" to if (approve) "approved" else "rejected",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (approve && payment.userId.isNotBlank()) {
                val planType = PlanType.fromDb(payment.plan)
                val userRef = db.collection("users").document(payment.userId)
                batch.update(
                    userRef,
                    mapOf(
                        "pro" to true,
                        "blocked" to false,
                        "plan" to planType.dbValue,
                        "maxDevices" to planType.maxDevices.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "payments/$paymentId")
            Result.failure(e)
        }
    }

    suspend fun adminUpdateUser(
        userId: String,
        pro: Boolean,
        blocked: Boolean,
        plan: PlanType
    ): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session missing"))
        if (!isBootstrappedAdmin(user)) {
            return Result.failure(IllegalStateException("Admin access required"))
        }
        val docPath = "users/$userId"
        return try {
            db.collection("users").document(userId)
                .update(
                    mapOf(
                        "pro" to pro,
                        "blocked" to blocked,
                        "plan" to plan.dbValue,
                        "maxDevices" to plan.maxDevices.toLong(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun adminDeleteDevice(deviceDocId: String): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Admin session missing"))
        if (!isBootstrappedAdmin(user)) {
            return Result.failure(IllegalStateException("Admin access required"))
        }
        val docPath = "devices/$deviceDocId"
        return try {
            db.collection("devices").document(deviceDocId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    companion object {
        const val OWNER_ADMIN_EMAIL = "atequnar1@gmail.com"
    }
}
