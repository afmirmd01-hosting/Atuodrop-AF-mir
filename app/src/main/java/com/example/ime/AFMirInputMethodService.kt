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
import com.example.data.remote.SupabaseClient
import com.example.data.repository.TyperboardRepository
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

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var autoDropJob: Job? = null
    private var bannerJob: Job? = null
    private var statusBannerState by mutableStateOf<String?>(null)

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)
        prefs = SessionPreferences(applicationContext)
        repository = TyperboardRepository(prefs, SupabaseClient())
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
                    val canSwitchIme = runCatching { shouldOfferSwitchingToNextInputMethod() }.getOrDefault(true)

                    AFMirImeKeyboardRoot(
                        isUnlocked = isUnlocked,
                        settings = settings,
                        statusBanner = statusBannerState,
                        showSwitchImeKey = canSwitchIme,
                        onOpenApp = { openMainApp() },
                        onSwitchIme = { switchKeyboard() },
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
                            prefs.updateKeyboardSettings { it.copy(autoNums = !it.autoNums) }
                        },
                        onToggleAutoAlpha = {
                            hapticTick()
                            prefs.updateKeyboardSettings { it.copy(autoAlpha = !it.autoAlpha) }
                        },
                        onToggleAutoWords = {
                            hapticTick()
                            prefs.updateKeyboardSettings { it.copy(autoWords = !it.autoWords) }
                        },
                        onToggleIphoneDrop = {
                            hapticTick()
                            prefs.updateKeyboardSettings {
                                val next = !it.iphoneDrop
                                it.copy(
                                    iphoneDrop = next,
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
                        onShortcutClick = { shortcut -> handleShortcut(shortcut) },
                        onRestartClick = { handleRestart() },
                        onLogoutClick = { handleLogout() },
                        onSendClick = { handleManualSend() },
                        onCharKey = { ch -> handleCharInput(ch) },
                        onBackspace = { handleBackspace() },
                        onSpace = { handleSpaceInput() }
                    )
                }
            }
        }
    }

    override fun onStartInputView(editorInfo: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(editorInfo, restarting)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        // Verify latest Supabase PRO / Block / Device status in background
        serviceScope.launch {
            repository.syncImeUnlockState()
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        autoDropJob?.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        super.onFinishInputView(finishingInput)
    }

    override fun onDestroy() {
        autoDropJob?.cancel()
        bannerJob?.cancel()
        serviceScope.cancel()
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        super.onDestroy()
    }

    // ==================== INPUT & AUTO DROP ENGINE ====================

    private fun handleCharInput(rawChar: String) {
        if (!prefs.computeIsKeyboardUnlocked()) return
        val ic = currentInputConnection ?: return
        hapticTick()

        val settings = prefs.readKeyboardSettings()
        val isDigit = rawChar.length == 1 && rawChar[0].isDigit()
        val isLetter = rawChar.length == 1 && rawChar[0].isLetter()

        val shouldAutoSend = !settings.simpleType && settings.autoDrop && (
            (isDigit && settings.autoNums) ||
                (isLetter && settings.autoAlpha)
            )

        if (!shouldAutoSend) {
            ic.commitText(rawChar, 1)
            return
        }

        val textToCommit = if (settings.iphoneDrop) {
            formatIphoneStyle(rawChar)
        } else {
            rawChar
        }

        ic.commitText(textToCommit, 1)
        scheduleSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
    }

    private fun handleSpaceInput() {
        if (!prefs.computeIsKeyboardUnlocked()) return
        val ic = currentInputConnection ?: return
        hapticTick()

        val settings = prefs.readKeyboardSettings()
        if (!settings.simpleType && settings.autoDrop && settings.autoWords) {
            val beforeCursor = ic.getTextBeforeCursor(600, 0)?.toString().orEmpty()
            val trimmed = beforeCursor.trim()
            if (trimmed.isNotEmpty()) {
                if (settings.iphoneDrop && !isAlreadyIphoneStyled(trimmed)) {
                    ic.deleteSurroundingText(beforeCursor.length, 0)
                    ic.commitText(formatIphoneStyle(trimmed), 1)
                }
                scheduleSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
                return
            }
        }

        ic.commitText(" ", 1)
    }

    private fun handleManualSend() {
        if (!prefs.computeIsKeyboardUnlocked()) return
        val ic = currentInputConnection ?: return
        hapticTick()
        autoDropJob?.cancel()

        val settings = prefs.readKeyboardSettings()
        if (!settings.simpleType && settings.iphoneDrop) {
            val beforeCursor = ic.getTextBeforeCursor(1000, 0)?.toString().orEmpty()
            val trimmed = beforeCursor.trim()
            if (trimmed.isNotEmpty() && !isAlreadyIphoneStyled(trimmed)) {
                ic.deleteSurroundingText(beforeCursor.length, 0)
                ic.commitText(formatIphoneStyle(trimmed), 1)
            }
        }
        performSendAction(ic, currentInputEditorInfo)
    }

    private fun handleShortcut(shortcutText: String) {
        if (!prefs.computeIsKeyboardUnlocked()) return
        val ic = currentInputConnection ?: return
        hapticTick()

        val settings = prefs.readKeyboardSettings()
        val textToCommit = if (!settings.simpleType && settings.iphoneDrop && !isAlreadyIphoneStyled(shortcutText)) {
            formatIphoneStyle(shortcutText)
        } else {
            shortcutText
        }

        ic.commitText(textToCommit, 1)
        if (!settings.simpleType && settings.autoDrop) {
            scheduleSend(GapOption.fromSeconds(settings.gapSeconds).delayMs)
        }
    }

    private fun handleBackspace() {
        if (!prefs.computeIsKeyboardUnlocked()) return
        val ic = currentInputConnection ?: return
        hapticTick()
        autoDropJob?.cancel()

        val selected = ic.getSelectedText(0)
        if (!selected.isNullOrEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    private fun handleRestart() {
        hapticTick()
        autoDropJob?.cancel()
        currentInputConnection?.finishComposingText()
        showBanner("Keyboard Restarted ✓")
        serviceScope.launch {
            repository.syncImeUnlockState()
        }
    }

    private fun handleLogout() {
        hapticTick()
        autoDropJob?.cancel()
        serviceScope.launch {
            repository.logout()
            showBanner("Logged Out • Device Freed")
        }
    }

    private fun scheduleSend(delayMs: Long) {
        autoDropJob?.cancel()
        autoDropJob = serviceScope.launch {
            delay(delayMs.coerceAtLeast(30L))
            val ic = currentInputConnection ?: return@launch
            performSendAction(ic, currentInputEditorInfo)
        }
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

    private fun formatIphoneStyle(text: String): String = "✦ ${text.trim()} ✦"

    private fun isAlreadyIphoneStyled(text: String): Boolean {
        val t = text.trim()
        return t.startsWith("✦") && t.endsWith("✦") && t.length >= 2
    }

    private fun switchKeyboard() {
        val switched = runCatching { switchToNextInputMethod(false) }.getOrDefault(false)
        if (!switched) {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as? android.view.inputmethod.InputMethodManager
            imm?.showInputMethodPicker()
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
            delay(1500L)
            statusBannerState = null
        }
    }

    @Suppress("DEPRECATION")
    private fun hapticTick() {
        if (!prefs.readKeyboardSettings().hapticEnabled) return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vm = getSystemService(VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vm?.defaultVibrator?.vibrate(
                    VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                val v = getSystemService(VIBRATOR_SERVICE) as? Vibrator
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    v?.vibrate(VibrationEffect.createOneShot(14L, VibrationEffect.DEFAULT_AMPLITUDE))
                } else {
                    v?.vibrate(14L)
                }
            }
        }
    }
}
