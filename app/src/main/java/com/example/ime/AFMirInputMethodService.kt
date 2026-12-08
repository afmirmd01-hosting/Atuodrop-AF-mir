package com.example.ime

import android.content.Intent
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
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
import com.example.data.local.SessionPreferences
import com.example.data.model.GapOption
import com.example.data.repository.TyperboardRepository
import com.example.overlay.FloatingTyperboardService
import com.example.ui.theme.AFMirTyperboardTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class AFMirInputMethodService :
    InputMethodService(),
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
    private lateinit var repository: TyperboardRepository

    private var cachedVibrator: Vibrator? = null
    private var cachedImm: android.view.inputmethod.InputMethodManager? = null

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val pendingAutoSendJobs = mutableListOf<Job>()
    private var bannerJob: Job? = null
    private var statusBannerState by mutableStateOf<String?>(null)
    private var canSwitchImeState by mutableStateOf(true)

    @Suppress("DEPRECATION")
    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        prefs = SessionPreferences(applicationContext)
        repository = TyperboardRepository(applicationContext, prefs)

        cachedImm = getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
        cachedVibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            getSystemService(VIBRATOR_SERVICE) as? Vibrator
        }
    }

    override fun onEvaluateFullscreenMode(): Boolean = false

    override fun onCreateInputView(): View {
        val decorView = window?.window?.decorView
        if (decorView != null) {
            decorView.setViewTreeLifecycleOwner(this)
            decorView.setViewTreeViewModelStoreOwner(this)
            decorView.setViewTreeSavedStateRegistryOwner(this)
        }

        return ComposeView(this).apply {
            setViewTreeLifecycleOwner(this@AFMirInputMethodService)
            setViewTreeViewModelStoreOwner(this@AFMirInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@AFMirInputMethodService)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)

            setContent {
                AFMirTyperboardTheme {
                    val isUnlocked by repository.isKeyboardUnlocked.collectAsState()
                    val settings by repository.keyboardSettings.collectAsState()

                    AFMirImeKeyboardRoot(
                        isUnlocked = isUnlocked,
                        settings = settings,
                        statusBanner = statusBannerState,
                        showSwitchImeKey = canSwitchImeState,
                        onOpenApp = ::openMainApp,
                        onSwitchIme = ::switchKeyboard,
                        onToggleAutoDrop = {
                            hapticTick()
                            prefs.updateKeyboardSettings { current ->
                                val nextAutoDrop = !current.autoDrop
                                current.copy(
                                    autoDrop = nextAutoDrop,
                                    simpleType = if (nextAutoDrop) false else current.simpleType
                                )
                            }
                        },
                        onToggleAutoNums = {
                            hapticTick()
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
                            hapticTick()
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
                            hapticTick()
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
                            hapticTick()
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
                            hapticTick()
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
                            hapticTick()
                            prefs.updateKeyboardSettings {
                                val next = !it.iphoneEmoji
                                it.copy(
                                    iphoneEmoji = next,
                                    autoDrop = if (next) true else it.autoDrop,
                                    simpleType = if (next) false else it.simpleType
                                )
                            }
                        },
                        onToggleSimpleType = {
                            hapticTick()
                            prefs.updateKeyboardSettings { current ->
                                val nextSimple = !current.simpleType
                                current.copy(
                                    simpleType = nextSimple,
                                    autoDrop = if (nextSimple) false else current.autoDrop
                                )
                            }
                        },
                        onSelectGap = { gap: GapOption ->
                            hapticTick()
                            prefs.updateKeyboardSettings { it.copy(gapSeconds = gap.seconds) }
                            showBanner("GAP: ${gap.label}")
                        },
                        onShortcutClick = ::handleShortcut,
                        onEmojiKey = ::handleEmojiInput,
                        onRestartClick = ::handleRestart,
                        onLogoutClick = ::handleLogout,
                        onSendClick = ::handleManualSend,
                        onCharKey = ::handleCharInput,
                        onBackspace = ::handleBackspace,
                        onSpace = ::handleSpaceInput
                    )
                }
            }
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        canSwitchImeState = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { shouldOfferSwitchingToNextInputMethod() }.getOrDefault(true)
        } else {
            true
        }
        // Throttled background verification (at most once every 30s) so opening keyboard is instant
        serviceScope.launch {
            repository.syncImeUnlockState(force = false)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        cancelPendingAutoSends()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        cancelPendingAutoSends()
        bannerJob?.cancel()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    // ==================== INSTANT INPUT & AUTO DROP ENGINE ====================

    private fun handleCharInput(rawChar: String) {
        if (!repository.isKeyboardUnlocked.value) return
        val ic = currentInputConnection ?: return
        val settings = repository.keyboardSettings.value
        if (settings.hapticEnabled) hapticTick()

        val firstChar = if (rawChar.length == 1) rawChar[0] else '\u0000'
        val isDigit = firstChar in '0'..'9'
        val isLetter = firstChar.isLetter()
        val isSymbol = rawChar.isNotBlank() && !isDigit && !isLetter && !firstChar.isWhitespace()

        val shouldAutoSend = !settings.simpleType && settings.autoDrop && (
            (isDigit && settings.autoNums) ||
                (isLetter && settings.autoAlpha) ||
                (isSymbol && settings.autoSymbols)
            )

        if (!shouldAutoSend) {
            ic.commitText(rawChar, 1)
            return
        }

        val textToCommit = if (settings.iphoneDrop) {
            formatIphoneStyle(rawChar, settings.iphoneEmoji)
        } else {
            rawChar
        }

        ic.commitText(textToCommit, 1)
        scheduleAutoSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
    }

    private fun handleEmojiInput(emoji: String) {
        if (!repository.isKeyboardUnlocked.value) return
        val ic = currentInputConnection ?: return
        val settings = repository.keyboardSettings.value
        if (settings.hapticEnabled) hapticTick()

        ic.commitText(emoji, 1)
        if (!settings.simpleType && settings.autoDrop && settings.iphoneEmoji) {
            scheduleAutoSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
        }
    }

    private fun handleSpaceInput() {
        if (!repository.isKeyboardUnlocked.value) return
        val ic = currentInputConnection ?: return
        val settings = repository.keyboardSettings.value
        if (settings.hapticEnabled) hapticTick()

        if (!settings.simpleType && settings.autoDrop && settings.autoWords) {
            val beforeCursor = ic.getTextBeforeCursor(600, 0)?.toString().orEmpty()
            val trimmed = beforeCursor.trim()
            if (trimmed.isNotEmpty()) {
                if (settings.iphoneDrop && !isAlreadyIphoneStyled(trimmed)) {
                    ic.beginBatchEdit()
                    ic.deleteSurroundingText(beforeCursor.length, 0)
                    ic.commitText(formatIphoneStyle(trimmed, settings.iphoneEmoji), 1)
                    ic.endBatchEdit()
                }
                scheduleAutoSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
                return
            }
        }

        ic.commitText(" ", 1)
    }

    private fun handleManualSend() {
        if (!repository.isKeyboardUnlocked.value) return
        val ic = currentInputConnection ?: return
        val settings = repository.keyboardSettings.value
        if (settings.hapticEnabled) hapticTick()
        cancelPendingAutoSends()

        if (!settings.simpleType && settings.iphoneDrop) {
            val beforeCursor = ic.getTextBeforeCursor(1000, 0)?.toString().orEmpty()
            val trimmed = beforeCursor.trim()
            if (trimmed.isNotEmpty() && !isAlreadyIphoneStyled(trimmed)) {
                ic.beginBatchEdit()
                ic.deleteSurroundingText(beforeCursor.length, 0)
                ic.commitText(formatIphoneStyle(trimmed, settings.iphoneEmoji), 1)
                ic.endBatchEdit()
            }
        }
        performSendAction(ic, currentInputEditorInfo)
    }

    private fun handleShortcut(shortcutText: String) {
        if (!repository.isKeyboardUnlocked.value) return
        val ic = currentInputConnection ?: return
        val settings = repository.keyboardSettings.value
        if (settings.hapticEnabled) hapticTick()

        val textToCommit = if (!settings.simpleType && settings.iphoneDrop && !isAlreadyIphoneStyled(shortcutText)) {
            formatIphoneStyle(shortcutText, settings.iphoneEmoji)
        } else {
            shortcutText
        }

        ic.commitText(textToCommit, 1)
        if (!settings.simpleType && settings.autoDrop) {
            scheduleAutoSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
        }
    }

    private fun handleBackspace() {
        if (!repository.isKeyboardUnlocked.value) return
        val ic = currentInputConnection ?: return
        if (repository.keyboardSettings.value.hapticEnabled) hapticTick()
        cancelPendingAutoSends()

        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun handleRestart() {
        hapticTick()
        cancelPendingAutoSends()
        currentInputConnection?.finishComposingText()
        showBanner("Keyboard Restarted ✓")
        serviceScope.launch {
            repository.syncImeUnlockState(force = true)
        }
    }

    private fun handleLogout() {
        hapticTick()
        cancelPendingAutoSends()
        FloatingTyperboardService.stop(applicationContext)
        serviceScope.launch {
            repository.logout()
            showBanner("Logged Out • Device Freed")
        }
    }

    private fun scheduleAutoSend(delayMs: Long) {
        val job = serviceScope.launch {
            delay(delayMs.coerceAtLeast(30L))
            val ic = currentInputConnection ?: return@launch
            performSendAction(ic, currentInputEditorInfo)
        }
        pendingAutoSendJobs.add(job)
        job.invokeOnCompletion {
            pendingAutoSendJobs.remove(job)
        }
    }

    private fun cancelPendingAutoSends() {
        if (pendingAutoSendJobs.isEmpty()) return
        pendingAutoSendJobs.forEach { it.cancel() }
        pendingAutoSendJobs.clear()
    }

    private fun performSendAction(ic: InputConnection, editorInfo: EditorInfo?) {
        val action = (editorInfo?.imeOptions ?: 0) and EditorInfo.IME_MASK_ACTION
        val handled = when (action) {
            EditorInfo.IME_ACTION_SEND,
            EditorInfo.IME_ACTION_GO,
            EditorInfo.IME_ACTION_SEARCH,
            EditorInfo.IME_ACTION_DONE -> ic.performEditorAction(action)
            else -> ic.performEditorAction(EditorInfo.IME_ACTION_SEND)
        }
        if (!handled) {
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }
    }

    private fun formatIphoneStyle(text: String, useEmojiAccent: Boolean = false): String {
        val clean = text.trim()
        return if (useEmojiAccent) "✨ $clean ✨" else "✦ $clean ✦"
    }

    private fun isAlreadyIphoneStyled(text: String): Boolean {
        val t = text.trim()
        return ((t.startsWith("✦") && t.endsWith("✦")) || (t.startsWith("✨") && t.endsWith("✨"))) && t.length >= 2
    }

    private fun switchKeyboard() {
        val switched = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching { switchToNextInputMethod(false) }.getOrDefault(false)
        } else {
            false
        }
        if (!switched) {
            cachedImm?.showInputMethodPicker()
        }
    }

    private fun openMainApp() {
        val intent = Intent(this, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        startActivity(intent)
    }

    private fun showBanner(message: String) {
        bannerJob?.cancel()
        statusBannerState = message
        bannerJob = serviceScope.launch {
            delay(1200L)
            statusBannerState = null
        }
    }

    @Suppress("DEPRECATION")
    private fun hapticTick() {
        val vib = cachedVibrator ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(VibrationEffect.createOneShot(10L, VibrationEffect.DEFAULT_AMPLITUDE))
            } else {
                vib.vibrate(10L)
            }
        }
    }
}
