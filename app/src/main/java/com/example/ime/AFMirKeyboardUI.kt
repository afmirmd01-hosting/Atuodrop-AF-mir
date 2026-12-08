package com.example.ime

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.KeyboardReturn
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.North
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.KeyboardSettings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CardCarbon
import com.example.ui.theme.DarkOnGreen
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.KeySpecialSurface
import com.example.ui.theme.KeySurface
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class ShiftMode { OFF, SINGLE, CAPS_LOCK }

private val DIGIT_KEYS = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
private val ROW1_KEYS = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
private val ROW2_KEYS = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
private val ROW3_KEYS = listOf("z", "x", "c", "v", "b", "n", "m")
private val QUICK_PUNCT_KEYS = listOf("!", "?", "#", "&", "@", ":")
private val IPHONE_EMOJIS = listOf("✨", "🔥", "❤️", "😂", "💀", "🤍", "👑", "🦋", "⚡", "💎", "🌹", "🫶", "🥺", "😎", "🎉", "🥂")
private val KEY_SHAPE = RoundedCornerShape(8.dp)

@Composable
fun AFMirImeKeyboardRoot(
    isUnlocked: Boolean,
    settings: KeyboardSettings,
    isFloatingWindowRunning: Boolean,
    statusBanner: String?,
    showSwitchImeKey: Boolean,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit,
    onToggleWindow: () -> Unit,
    onEmojiKey: (String) -> Unit,
    onSendClick: () -> Unit,
    onCharKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onSpace: () -> Unit
) {
    Surface(
        color = ObsidianBlack,
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
    ) {
        if (!isUnlocked) {
            LockedKeyboardOverlay(
                showSwitchImeKey = showSwitchImeKey,
                onOpenApp = onOpenApp,
                onSwitchIme = onSwitchIme
            )
        } else {
            UnlockedKeyboardLayout(
                settings = settings,
                isFloatingWindowRunning = isFloatingWindowRunning,
                statusBanner = statusBanner,
                showSwitchImeKey = showSwitchImeKey,
                onSwitchIme = onSwitchIme,
                onToggleWindow = onToggleWindow,
                onEmojiKey = onEmojiKey,
                onSendClick = onSendClick,
                onCharKey = onCharKey,
                onBackspace = onBackspace,
                onSpace = onSpace
            )
        }
    }
}

@Composable
private fun LockedKeyboardOverlay(
    showSwitchImeKey: Boolean,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "App Locked",
                tint = AlertRed,
                modifier = Modifier.size(22.dp)
            )
            Text(
                text = "AF Mir Typerboard",
                color = TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .background(AlertRedContainer)
                .border(1.dp, AlertRed.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                .padding(14.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "🔒 APP LOCK HAI - PAYMENT KARO TABHI KHULEGA",
                color = TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 13.sp
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showSwitchImeKey) {
                Button(
                    onClick = onSwitchIme,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = CardCarbon,
                        contentColor = TextPrimary
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("ime_locked_switch_btn")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = "Switch Keyboard",
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Keyboard Badlo", fontSize = 12.sp)
                }
            }
            Button(
                onClick = onOpenApp,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonGreen,
                    contentColor = DarkOnGreen
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .weight(1.4f)
                    .height(48.dp)
                    .testTag("ime_locked_open_app_btn")
            ) {
                Text(
                    text = "App Kholo / Unlock",
                    fontFamily = SpaceGroteskFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
            }
        }
    }
}

@Composable
private fun UnlockedKeyboardLayout(
    settings: KeyboardSettings,
    isFloatingWindowRunning: Boolean,
    statusBanner: String?,
    showSwitchImeKey: Boolean,
    onSwitchIme: () -> Unit,
    onToggleWindow: () -> Unit,
    onEmojiKey: (String) -> Unit,
    onSendClick: () -> Unit,
    onCharKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onSpace: () -> Unit
) {
    var shiftMode by remember { mutableStateOf(ShiftMode.OFF) }
    var numpadLayer by remember { mutableStateOf(false) }
    var showQuickPunctuation by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        if (!statusBanner.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(KEY_SHAPE)
                    .background(DeepEmerald)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = statusBanner,
                    color = NeonGreen,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Top Bar: Only the Floating Window button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .clip(KEY_SHAPE)
                    .background(if (isFloatingWindowRunning) NeonGreen else CardCarbon)
                    .border(
                        width = 1.dp,
                        color = if (isFloatingWindowRunning) NeonGreen else BorderSubtle,
                        shape = KEY_SHAPE
                    )
                    .clickable(onClick = onToggleWindow)
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("ime_window_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Layers,
                        contentDescription = "Floating Window",
                        tint = if (isFloatingWindowRunning) DarkOnGreen else NeonGreen,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = if (isFloatingWindowRunning) "Window ON" else "Window",
                        color = if (isFloatingWindowRunning) DarkOnGreen else TextPrimary,
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        maxLines = 1
                    )
                }
            }
        }

        if (settings.iphoneEmoji && !settings.simpleType) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                IPHONE_EMOJIS.forEach { emoji ->
                    InstantKeyCap(
                        label = emoji,
                        modifier = Modifier.width(38.dp),
                        height = 36.dp,
                        background = DeepEmerald.copy(alpha = 0.75f),
                        fontSize = 18.sp,
                        onPressDown = { onEmojiKey(emoji) }
                    )
                }
            }
        }

        val numsActive = settings.autoDrop && settings.autoNums && !settings.simpleType
        val symsActive = settings.autoDrop && settings.autoSymbols && !settings.simpleType
        val wordsActive = settings.autoDrop && settings.autoWords && !settings.simpleType

        if (!numpadLayer) {
            // Permanent Number Row (1-0) - Instant Touch-Down
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                DIGIT_KEYS.forEach { digit ->
                    InstantKeyCap(
                        label = digit,
                        modifier = Modifier.weight(1f),
                        height = 38.dp,
                        background = if (numsActive) DeepEmerald else KeySurface,
                        textColor = if (numsActive) NeonGreen else TextPrimary,
                        onPressDown = { onCharKey(digit) }
                    )
                }
            }

            // QWERTY Row 1
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ROW1_KEYS.forEach { ch ->
                    val display = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    InstantKeyCap(
                        label = display,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        onPressDown = {
                            onCharKey(display)
                            if (shiftMode == ShiftMode.SINGLE) shiftMode = ShiftMode.OFF
                        }
                    )
                }
            }

            // QWERTY Row 2
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                ROW2_KEYS.forEach { ch ->
                    val display = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    InstantKeyCap(
                        label = display,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        onPressDown = {
                            onCharKey(display)
                            if (shiftMode == ShiftMode.SINGLE) shiftMode = ShiftMode.OFF
                        }
                    )
                }
            }

            // QWERTY Row 3: Shift + Z..M + Backspace (with hold-to-repeat)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                InstantIconKey(
                    modifier = Modifier.weight(1.45f),
                    height = 44.dp,
                    background = if (shiftMode != ShiftMode.OFF) DeepEmerald else KeySpecialSurface,
                    onPressDown = {
                        shiftMode = when (shiftMode) {
                            ShiftMode.OFF -> ShiftMode.SINGLE
                            ShiftMode.SINGLE -> ShiftMode.CAPS_LOCK
                            ShiftMode.CAPS_LOCK -> ShiftMode.OFF
                        }
                    }
                ) {
                    Icon(
                        imageVector = if (shiftMode == ShiftMode.CAPS_LOCK) {
                            Icons.Filled.KeyboardCapslock
                        } else {
                            Icons.Filled.North
                        },
                        contentDescription = "Shift",
                        tint = if (shiftMode != ShiftMode.OFF) NeonGreen else TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }

                ROW3_KEYS.forEach { ch ->
                    val display = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    InstantKeyCap(
                        label = display,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        onPressDown = {
                            onCharKey(display)
                            if (shiftMode == ShiftMode.SINGLE) shiftMode = ShiftMode.OFF
                        }
                    )
                }

                RepeatableIconKey(
                    modifier = Modifier.weight(1.45f),
                    height = 44.dp,
                    background = KeySpecialSurface,
                    onTick = onBackspace
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Bottom Row: ?123 | Globe | , | SPACE (AF Mir Typerboard) | . | Instant SEND / Enter
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InstantKeyCap(
                    label = "?123",
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("ime_numpad_toggle_btn"),
                    height = 44.dp,
                    background = KeySpecialSurface,
                    fontSize = 12.sp
                ) {
                    numpadLayer = true
                    showQuickPunctuation = false
                }

                if (showSwitchImeKey) {
                    InstantIconKey(
                        modifier = Modifier.weight(0.95f),
                        height = 44.dp,
                        background = KeySpecialSurface,
                        onPressDown = onSwitchIme
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Language,
                            contentDescription = "Switch Keyboard",
                            tint = TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                InstantKeyCap(
                    label = ",",
                    modifier = Modifier.weight(0.8f),
                    height = 44.dp,
                    background = KeySpecialSurface
                ) { onCharKey(",") }

                InstantKeyCap(
                    label = if (wordsActive) "SPACE • AUTO SEND" else "AF Mir Typerboard",
                    modifier = Modifier.weight(3.4f),
                    height = 44.dp,
                    background = if (wordsActive) DeepEmerald else KeySurface,
                    textColor = if (wordsActive) NeonGreen else TextSecondary,
                    fontSize = 11.sp,
                    onPressDown = onSpace
                )

                InstantKeyCap(
                    label = ".",
                    modifier = Modifier.weight(0.8f),
                    height = 44.dp,
                    background = KeySpecialSurface
                ) { onCharKey(".") }

                // Instant Zero-Delay Green SEND / Enter Button
                InstantSendKey(
                    modifier = Modifier
                        .weight(1.6f)
                        .testTag("ime_send_btn"),
                    onPressDown = onSendClick
                )
            }
        } else {
            // Optional single-row punctuation strip toggled via !?#&
            if (showQuickPunctuation) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    QUICK_PUNCT_KEYS.forEach { sym ->
                        InstantKeyCap(
                            label = sym,
                            modifier = Modifier.weight(1f),
                            height = 38.dp,
                            background = if (symsActive) DeepEmerald else KeySpecialSurface,
                            textColor = if (symsActive) NeonGreen else TextPrimary,
                            fontSize = 16.sp,
                            onPressDown = { onCharKey(sym) }
                        )
                    }
                }
            }

            val numBg = if (numsActive) DeepEmerald else KeySurface
            val numFg = if (numsActive) NeonGreen else TextPrimary
            val opBg = if (symsActive) DeepEmerald else KeySpecialSurface
            val opFg = if (symsActive) NeonGreen else TextPrimary
            val numpadKeyHeight = 48.dp

            // Numpad Row 1: ( | ) | 1 | 2 | 3 | %
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                InstantKeyCap(
                    label = "(",
                    modifier = Modifier.weight(1f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 18.sp
                ) { onCharKey("(") }
                InstantKeyCap(
                    label = ")",
                    modifier = Modifier.weight(1f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 18.sp
                ) { onCharKey(")") }
                InstantKeyCap(
                    label = "1",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("1") }
                InstantKeyCap(
                    label = "2",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("2") }
                InstantKeyCap(
                    label = "3",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("3") }
                InstantKeyCap(
                    label = "%",
                    modifier = Modifier.weight(1.25f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 18.sp
                ) { onCharKey("%") }
            }

            // Numpad Row 2: + | - | 4 | 5 | 6 | space
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                InstantKeyCap(
                    label = "+",
                    modifier = Modifier.weight(1f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 20.sp
                ) { onCharKey("+") }
                InstantKeyCap(
                    label = "-",
                    modifier = Modifier.weight(1f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 20.sp
                ) { onCharKey("-") }
                InstantKeyCap(
                    label = "4",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("4") }
                InstantKeyCap(
                    label = "5",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("5") }
                InstantKeyCap(
                    label = "6",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("6") }
                InstantKeyCap(
                    label = "space",
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("ime_numpad_space_btn"),
                    height = numpadKeyHeight,
                    background = if (wordsActive) DeepEmerald else KeySpecialSurface,
                    textColor = if (wordsActive) NeonGreen else TextPrimary,
                    fontSize = 13.sp,
                    onPressDown = onSpace
                )
            }

            // Numpad Row 3: * | / | 7 | 8 | 9 | Backspace
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                InstantKeyCap(
                    label = "*",
                    modifier = Modifier.weight(1f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 20.sp
                ) { onCharKey("*") }
                InstantKeyCap(
                    label = "/",
                    modifier = Modifier.weight(1f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 18.sp
                ) { onCharKey("/") }
                InstantKeyCap(
                    label = "7",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("7") }
                InstantKeyCap(
                    label = "8",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("8") }
                InstantKeyCap(
                    label = "9",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("9") }
                RepeatableIconKey(
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("ime_numpad_backspace_btn"),
                    height = numpadKeyHeight,
                    background = KeySpecialSurface,
                    onTick = onBackspace
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Numpad Row 4: ABC | , | !?#& | 0 | = | . | Enter/Send
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                InstantKeyCap(
                    label = "ABC",
                    modifier = Modifier
                        .weight(1.15f)
                        .testTag("ime_abc_btn"),
                    height = numpadKeyHeight,
                    background = KeySpecialSurface,
                    fontSize = 13.sp
                ) {
                    numpadLayer = false
                    showQuickPunctuation = false
                }
                InstantKeyCap(
                    label = ",",
                    modifier = Modifier.weight(0.85f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 20.sp
                ) { onCharKey(",") }
                InstantKeyCap(
                    label = "!?#&",
                    modifier = Modifier
                        .weight(1.65f)
                        .testTag("ime_quick_punct_btn"),
                    height = numpadKeyHeight,
                    background = if (showQuickPunctuation) DeepEmerald else KeySpecialSurface,
                    textColor = if (showQuickPunctuation) NeonGreen else TextPrimary,
                    fontSize = 14.sp
                ) { showQuickPunctuation = !showQuickPunctuation }
                InstantKeyCap(
                    label = "0",
                    modifier = Modifier.weight(1.65f),
                    height = numpadKeyHeight,
                    background = numBg,
                    textColor = numFg,
                    fontSize = 21.sp
                ) { onCharKey("0") }
                InstantKeyCap(
                    label = "=",
                    modifier = Modifier.weight(0.825f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 18.sp
                ) { onCharKey("=") }
                InstantKeyCap(
                    label = ".",
                    modifier = Modifier.weight(0.825f),
                    height = numpadKeyHeight,
                    background = opBg,
                    textColor = opFg,
                    fontSize = 20.sp
                ) { onCharKey(".") }
                InstantIconKey(
                    modifier = Modifier
                        .weight(1.25f)
                        .testTag("ime_numpad_send_btn"),
                    height = numpadKeyHeight,
                    background = NeonGreen,
                    onPressDown = onSendClick
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardReturn,
                        contentDescription = "Send",
                        tint = DarkOnGreen,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun InstantKeyCap(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    background: Color = KeySurface,
    textColor: Color = TextPrimary,
    fontSize: TextUnit = 17.sp,
    onPressDown: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnPressDown by rememberUpdatedState(onPressDown)

    Box(
        modifier = modifier
            .height(height)
            .clip(KEY_SHAPE)
            .background(if (pressed) NeonGreen.copy(alpha = 0.35f) else background)
            .border(
                width = 0.7.dp,
                color = if (pressed) NeonGreen else BorderSubtle.copy(alpha = 0.6f),
                shape = KEY_SHAPE
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestOnPressDown()
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = textColor,
            fontFamily = SpaceGroteskFont,
            fontWeight = FontWeight.SemiBold,
            fontSize = fontSize,
            maxLines = 1
        )
    }
}

@Composable
private fun InstantIconKey(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    background: Color = KeySpecialSurface,
    onPressDown: () -> Unit,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnPressDown by rememberUpdatedState(onPressDown)

    Box(
        modifier = modifier
            .height(height)
            .clip(KEY_SHAPE)
            .background(if (pressed) NeonGreen.copy(alpha = 0.32f) else background)
            .border(
                width = 0.7.dp,
                color = if (pressed) NeonGreen else BorderSubtle.copy(alpha = 0.6f),
                shape = KEY_SHAPE
            )
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestOnPressDown()
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun RepeatableIconKey(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    background: Color = KeySpecialSurface,
    onTick: () -> Unit,
    content: @Composable () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnTick by rememberUpdatedState(onTick)

    Box(
        modifier = modifier
            .height(height)
            .clip(KEY_SHAPE)
            .background(if (pressed) NeonGreen.copy(alpha = 0.32f) else background)
            .border(
                width = 0.7.dp,
                color = if (pressed) NeonGreen else BorderSubtle.copy(alpha = 0.6f),
                shape = KEY_SHAPE
            )
            .pointerInput(Unit) {
                coroutineScope {
                    awaitEachGesture {
                        awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        latestOnTick()
                        val repeatJob = launch {
                            delay(320L)
                            while (true) {
                                latestOnTick()
                                delay(45L)
                            }
                        }
                        waitForUpOrCancellation()
                        repeatJob.cancel()
                        pressed = false
                    }
                }
            },
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

@Composable
private fun InstantSendKey(
    modifier: Modifier = Modifier,
    onPressDown: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    val latestOnPressDown by rememberUpdatedState(onPressDown)

    Box(
        modifier = modifier
            .height(44.dp)
            .clip(KEY_SHAPE)
            .background(if (pressed) Color(0xFF69F0AE) else NeonGreen)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    latestOnPressDown()
                    waitForUpOrCancellation()
                    pressed = false
                }
            },
        contentAlignment = Alignment.Center
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Send,
                contentDescription = "Send",
                tint = DarkOnGreen,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = "SEND",
                color = DarkOnGreen,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}
