package com.example.overlay

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.app.NotificationCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.example.MainActivity
import com.example.R
import com.example.data.local.SessionPreferences
import com.example.ui.theme.AFMirTyperboardTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class FloatingTyperboardService :
    Service(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var prefs: SessionPreferences
    private var windowManager: WindowManager? = null
    private var overlayView: ComposeView? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var statusJob: Job? = null
    private var statusMessageState by mutableStateOf<String?>(null)

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        prefs = SessionPreferences(applicationContext)
        windowManager = getSystemService(WINDOW_SERVICE) as? WindowManager
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!Settings.canDrawOverlays(this)) {
            _isRunning.value = false
            stopSelf()
            return START_NOT_STICKY
        }

        promoteToForegroundSafely()
        attachOverlayIfNeeded()
        _isRunning.value = true
        return START_STICKY
    }

    private fun promoteToForegroundSafely() {
        runCatching {
            val nm = getSystemService(NOTIFICATION_SERVICE) as? NotificationManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && nm != null) {
                val channel = NotificationChannel(
                    CHANNEL_ID,
                    "Floating Typerboard Window",
                    NotificationManager.IMPORTANCE_LOW
                ).apply {
                    description = "Keeps AF Mir Typerboard floating control window active"
                    setShowBadge(false)
                }
                nm.createNotificationChannel(channel)
            }

            val openAppIntent = PendingIntent.getActivity(
                this,
                0,
                Intent(this, MainActivity::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val stopIntent = PendingIntent.getService(
                this,
                1,
                Intent(this, FloatingTyperboardService::class.java).apply { action = ACTION_STOP },
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(this, CHANNEL_ID)
                .setSmallIcon(R.mipmap.ic_launcher)
                .setContentTitle("AF Mir Typerboard Window")
                .setContentText("Floating controls active")
                .setOngoing(true)
                .setContentIntent(openAppIntent)
                .addAction(0, "Close", stopIntent)
                .build()

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
        }
    }

    private fun attachOverlayIfNeeded() {
        val wm = windowManager ?: return
        if (overlayView != null) return

        val metrics = resources.displayMetrics
        val defaultX = (metrics.widthPixels * 0.16f).roundToInt()
        val defaultY = (metrics.heightPixels * 0.24f).roundToInt()

        val windowType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            windowType,
            DEFAULT_FLAGS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = defaultX
            y = defaultY
        }
        layoutParams = params

        val view = ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@FloatingTyperboardService)
            setViewTreeViewModelStoreOwner(this@FloatingTyperboardService)
            setViewTreeSavedStateRegistryOwner(this@FloatingTyperboardService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                AFMirTyperboardTheme {
                    val isUnlocked by prefs.isKeyboardUnlocked.collectAsState()
                    val settings by prefs.keyboardSettings.collectAsState()

                    FloatingTyperboardRoot(
                        isUnlocked = isUnlocked,
                        settings = settings,
                        statusMessage = statusMessageState,
                        onDragDelta = { dx, dy -> updateWindowPosition(dx, dy) },
                        onFocusNeeded = { needsFocus -> updateFocusable(needsFocus) },
                        onToggleAutoDrop = {
                            prefs.updateKeyboardSettings {
                                val next = !it.autoDrop
                                it.copy(autoDrop = next, simpleType = if (next) false else it.simpleType)
                            }
                        },
                        onToggleAutoNums = {
                            prefs.updateKeyboardSettings {
                                val next = !it.autoNums
                                it.copy(
                                    autoNums = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onToggleAutoAlpha = {
                            prefs.updateKeyboardSettings {
                                val next = !it.autoAlpha
                                it.copy(
                                    autoAlpha = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onToggleAutoWords = {
                            prefs.updateKeyboardSettings {
                                val next = !it.autoWords
                                it.copy(
                                    autoWords = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onToggleAutoSymbols = {
                            prefs.updateKeyboardSettings {
                                val next = !it.autoSymbols
                                it.copy(
                                    autoSymbols = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onToggleIphoneDrop = {
                            prefs.updateKeyboardSettings {
                                val next = !it.iphoneDrop
                                it.copy(
                                    iphoneDrop = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onToggleIphoneEmoji = {
                            prefs.updateKeyboardSettings {
                                val next = !it.iphoneEmoji
                                it.copy(
                                    iphoneEmoji = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onAddShortcut = { text ->
                            val clean = text.trim()
                            if (clean.isNotEmpty()) {
                                prefs.updateKeyboardSettings { current ->
                                    if (current.shortcuts.contains(clean)) current
                                    else current.copy(shortcuts = current.shortcuts + clean)
                                }
                                showStatus("Shortcut Added ✓")
                            }
                        },
                        onRemoveShortcut = { text ->
                            prefs.updateKeyboardSettings { current ->
                                current.copy(shortcuts = current.shortcuts.filterNot { it == text })
                            }
                        },
                        onCopyShortcut = { text ->
                            val cm = getSystemService(CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("AF Mir Shortcut", text))
                            showStatus("Copied ✓ Paste in Chat")
                        },
                        onOpenApp = {
                            val openIntent = Intent(this@FloatingTyperboardService, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                            startActivity(openIntent)
                        },
                        onCloseWindow = { stopSelf() }
                    )
                }
            }
        }

        runCatching {
            wm.addView(view, params)
            overlayView = view
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }.onFailure {
            overlayView = null
            stopSelf()
        }
    }

    private fun updateWindowPosition(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return
        val metrics = resources.displayMetrics
        val maxX = (metrics.widthPixels - 80).coerceAtLeast(100)
        val maxY = (metrics.heightPixels - 100).coerceAtLeast(100)
        params.x = (params.x + dx.roundToInt()).coerceIn(0, maxX)
        params.y = (params.y + dy.roundToInt()).coerceIn(0, maxY)
        runCatching { wm.updateViewLayout(view, params) }
    }

    private fun updateFocusable(needsFocus: Boolean) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val wm = windowManager ?: return
        val targetFlags = if (needsFocus) FOCUSABLE_FLAGS else DEFAULT_FLAGS
        if (params.flags != targetFlags) {
            params.flags = targetFlags
            runCatching { wm.updateViewLayout(view, params) }
        }
    }

    private fun showStatus(message: String) {
        statusJob?.cancel()
        statusMessageState = message
        statusJob = serviceScope.launch {
            delay(1500L)
            statusMessageState = null
        }
    }

    override fun onDestroy() {
        _isRunning.value = false
        statusJob?.cancel()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        overlayView?.let { view ->
            runCatching { windowManager?.removeViewImmediate(view) }
        }
        overlayView = null
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    companion object {
        private const val CHANNEL_ID = "af_mir_floating_window"
        private const val NOTIFICATION_ID = 4102
        private const val ACTION_STOP = "com.example.overlay.STOP_FLOATING"

        private const val DEFAULT_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        private const val FOCUSABLE_FLAGS =
            WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        fun start(context: Context) {
            val appCtx = context.applicationContext
            if (!Settings.canDrawOverlays(appCtx)) return
            val intent = Intent(appCtx, FloatingTyperboardService::class.java)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                appCtx.startForegroundService(intent)
            } else {
                appCtx.startService(intent)
            }
        }

        fun stop(context: Context) {
            val appCtx = context.applicationContext
            appCtx.stopService(Intent(appCtx, FloatingTyperboardService::class.java))
            _isRunning.value = false
        }
    }
}
