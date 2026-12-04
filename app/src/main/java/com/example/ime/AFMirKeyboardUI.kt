package com.example.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.KeyboardCapslock
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.North
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GapOption
import com.example.data.model.KeyboardSettings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CardCarbon
import com.example.ui.theme.DarkOnGreen
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.KeySpecialSurface
import com.example.ui.theme.KeySurface
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

enum class ShiftMode { OFF, SINGLE, CAPS_LOCK }

@Composable
fun AFMirImeKeyboardRoot(
    isUnlocked: Boolean,
    settings: KeyboardSettings,
    statusBanner: String?,
    showSwitchImeKey: Boolean,
    onOpenApp: () -> Unit,
    onSwitchIme: () -> Unit,
    onToggleAutoDrop: () -> Unit,
    onToggleAutoNums: () -> Unit,
    onToggleAutoAlpha: () -> Unit,
    onToggleAutoWords: () -> Unit,
    onToggleIphoneDrop: () -> Unit,
    onToggleSimpleType: () -> Unit,
    onSelectGap: (GapOption) -> Unit,
    onShortcutClick: (String) -> Unit,
    onRestartClick: () -> Unit,
    onLogoutClick: () -> Unit,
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
                statusBanner = statusBanner,
                showSwitchImeKey = showSwitchImeKey,
                onSwitchIme = onSwitchIme,
                onToggleAutoDrop = onToggleAutoDrop,
                onToggleAutoNums = onToggleAutoNums,
                onToggleAutoAlpha = onToggleAutoAlpha,
                onToggleAutoWords = onToggleAutoWords,
                onToggleIphoneDrop = onToggleIphoneDrop,
                onToggleSimpleType = onToggleSimpleType,
                onSelectGap = onSelectGap,
                onShortcutClick = onShortcutClick,
                onRestartClick = onRestartClick,
                onLogoutClick = onLogoutClick,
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
    statusBanner: String?,
    showSwitchImeKey: Boolean,
    onSwitchIme: () -> Unit,
    onToggleAutoDrop: () -> Unit,
    onToggleAutoNums: () -> Unit,
    onToggleAutoAlpha: () -> Unit,
    onToggleAutoWords: () -> Unit,
    onToggleIphoneDrop: () -> Unit,
    onToggleSimpleType: () -> Unit,
    onSelectGap: (GapOption) -> Unit,
    onShortcutClick: (String) -> Unit,
    onRestartClick: () -> Unit,
    onLogoutClick: () -> Unit,
    onSendClick: () -> Unit,
    onCharKey: (String) -> Unit,
    onBackspace: () -> Unit,
    onSpace: () -> Unit
) {
    var shiftMode by remember { mutableStateOf(ShiftMode.OFF) }
    var symbolLayer by remember { mutableStateOf(false) }
    var showShortcutsBar by remember { mutableStateOf(false) }
    val selectedGap = GapOption.fromSeconds(settings.gapSeconds)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianBlack)
            .padding(horizontal = 4.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        // Optional transient status toast inside keyboard
        AnimatedVisibility(visible = !statusBanner.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DeepEmerald)
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = statusBanner.orEmpty(),
                    color = NeonGreen,
                    fontFamily = JetBrainsMonoFont,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        // Control Row 1: AUTO DROP Master + Sub-modes + iPhone Drop + Simple Type
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(5.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ImeToggleChip(
                label = if (settings.autoDrop) "AUTO DROP ON" else "AUTO DROP",
                active = settings.autoDrop,
                activeColor = NeonGreen,
                onClick = onToggleAutoDrop,
                tag = "ime_toggle_auto_drop"
            )
            ImeToggleChip(
                label = "NUMS",
                active = settings.autoNums,
                dimmed = !settings.autoDrop || settings.simpleType,
                activeColor = NeonGreen,
                onClick = onToggleAutoNums,
                tag = "ime_toggle_auto_nums"
            )
            ImeToggleChip(
                label = "ALPHA",
                active = settings.autoAlpha,
                dimmed = !settings.autoDrop || settings.simpleType,
                activeColor = NeonGreen,
                onClick = onToggleAutoAlpha,
                tag = "ime_toggle_auto_alpha"
            )
            ImeToggleChip(
                label = "WORDS",
                active = settings.autoWords,
                dimmed = !settings.autoDrop || settings.simpleType,
                activeColor = NeonGreen,
                onClick = onToggleAutoWords,
                tag = "ime_toggle_auto_words"
            )
            ImeToggleChip(
                label = "✦ iPhone Drop",
                active = settings.iphoneDrop && !settings.simpleType,
                activeColor = NeonGreen,
                onClick = onToggleIphoneDrop,
                tag = "ime_toggle_iphone_drop"
            )
            ImeToggleChip(
                label = "SIMPLE TYPE",
                active = settings.simpleType,
                activeColor = NeonGreen,
                onClick = onToggleSimpleType,
                tag = "ime_toggle_simple_type"
            )
        }

        // Control Row 2: GAP speeds + Shortcuts + Restart + Logout + SEND
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            GapOption.entries.forEach { gap ->
                val isSelected = selectedGap == gap
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(if (isSelected) NeonGreen else DeepCarbon)
                        .border(
                            width = 1.dp,
                            color = if (isSelected) NeonGreen else BorderSubtle,
                            shape = RoundedCornerShape(8.dp)
                        )
                        .clickable { onSelectGap(gap) }
                        .padding(horizontal = 8.dp, vertical = 5.dp)
                        .testTag("ime_gap_${gap.label}"),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = gap.label,
                        color = if (isSelected) DarkOnGreen else TextSecondary,
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(Modifier.width(2.dp))

            // Shortcuts toggle chip
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(if (showShortcutsBar) DeepEmerald else CardCarbon)
                    .border(
                        1.dp,
                        if (showShortcutsBar) NeonGreen else BorderSubtle,
                        RoundedCornerShape(8.dp)
                    )
                    .clickable { showShortcutsBar = !showShortcutsBar }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("ime_shortcuts_toggle"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Shortcuts",
                        tint = NeonGreen,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "Shortcuts",
                        color = TextPrimary,
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 10.sp
                    )
                }
            }

            // Restart Button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(CardCarbon)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(8.dp))
                    .clickable { onRestartClick() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("ime_restart_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.Refresh,
                        contentDescription = "Restart Keyboard",
                        tint = TextPrimary,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "Restart",
                        color = TextPrimary,
                        fontFamily = SpaceGroteskFont,
                        fontSize = 10.sp
                    )
                }
            }

            // Logout Button
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(AlertRedContainer)
                    .border(1.dp, AlertRed.copy(alpha = 0.5f), RoundedCornerShape(8.dp))
                    .clickable { onLogoutClick() }
                    .padding(horizontal = 8.dp, vertical = 5.dp)
                    .testTag("ime_logout_btn"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Logout,
                        contentDescription = "Logout",
                        tint = AlertRed,
                        modifier = Modifier.size(13.dp)
                    )
                    Spacer(Modifier.width(2.dp))
                    Text(
                        text = "Logout",
                        color = AlertRed,
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp
                    )
                }
            }
        }

        // Expandable Shortcuts Drawer inside Keyboard
        AnimatedVisibility(visible = showShortcutsBar) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (settings.shortcuts.isEmpty()) {
                    Text(
                        text = "App me ja kar shortcuts add karein",
                        color = TextSecondary,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                } else {
                    settings.shortcuts.forEach { shortcut ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(DeepEmerald)
                                .border(1.dp, NeonGreen.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                                .clickable { onShortcutClick(shortcut) }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = shortcut,
                                color = TextPrimary,
                                fontSize = 12.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Permanent Number Row (1-0) for fast Auto Nums
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val digits = listOf("1", "2", "3", "4", "5", "6", "7", "8", "9", "0")
            digits.forEach { digit ->
                KeyCap(
                    label = digit,
                    modifier = Modifier.weight(1f),
                    height = 38.dp,
                    background = if (settings.autoDrop && settings.autoNums && !settings.simpleType) {
                        DeepEmerald
                    } else {
                        KeySurface
                    },
                    textColor = if (settings.autoDrop && settings.autoNums && !settings.simpleType) {
                        NeonGreen
                    } else {
                        TextPrimary
                    },
                    onClick = { onCharKey(digit) }
                )
            }
        }

        if (!symbolLayer) {
            // QWERTY Row 1
            val row1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row1.forEach { ch ->
                    val display = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    KeyCap(
                        label = display,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        onClick = {
                            onCharKey(display)
                            if (shiftMode == ShiftMode.SINGLE) shiftMode = ShiftMode.OFF
                        }
                    )
                }
            }

            // QWERTY Row 2
            val row2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                row2.forEach { ch ->
                    val display = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    KeyCap(
                        label = display,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        onClick = {
                            onCharKey(display)
                            if (shiftMode == ShiftMode.SINGLE) shiftMode = ShiftMode.OFF
                        }
                    )
                }
            }

            // QWERTY Row 3: Shift + Z..M + Backspace
            val row3 = listOf("z", "x", "c", "v", "b", "n", "m")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Shift / Caps Lock key
                SpecialIconKey(
                    modifier = Modifier.weight(1.45f),
                    height = 44.dp,
                    background = if (shiftMode != ShiftMode.OFF) DeepEmerald else KeySpecialSurface,
                    onClick = {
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

                row3.forEach { ch ->
                    val display = if (shiftMode != ShiftMode.OFF) ch.uppercase() else ch
                    KeyCap(
                        label = display,
                        modifier = Modifier.weight(1f),
                        height = 44.dp,
                        onClick = {
                            onCharKey(display)
                            if (shiftMode == ShiftMode.SINGLE) shiftMode = ShiftMode.OFF
                        }
                    )
                }

                // Backspace key
                SpecialIconKey(
                    modifier = Modifier.weight(1.45f),
                    height = 44.dp,
                    background = KeySpecialSurface,
                    onClick = onBackspace
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else {
            // Symbols Layer 1
            val sym1 = listOf("@", "#", "$", "_", "&", "-", "+", "(", ")", "/")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sym1.forEach { s ->
                    KeyCap(label = s, modifier = Modifier.weight(1f), height = 44.dp) { onCharKey(s) }
                }
            }
            // Symbols Layer 2
            val sym2 = listOf("*", "\"", "'", ":", ";", "!", "?", "~", "=")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                sym2.forEach { s ->
                    KeyCap(label = s, modifier = Modifier.weight(1f), height = 44.dp) { onCharKey(s) }
                }
            }
            // Symbols Layer 3
            val sym3 = listOf("✦", "%", "^", "[", "]", "{", "}")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                KeyCap(
                    label = "ABC",
                    modifier = Modifier.weight(1.45f),
                    height = 44.dp,
                    background = KeySpecialSurface,
                    fontSize = 12.sp
                ) { symbolLayer = false }

                sym3.forEach { s ->
                    KeyCap(label = s, modifier = Modifier.weight(1f), height = 44.dp) { onCharKey(s) }
                }

                SpecialIconKey(
                    modifier = Modifier.weight(1.45f),
                    height = 44.dp,
                    background = KeySpecialSurface,
                    onClick = onBackspace
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                        contentDescription = "Backspace",
                        tint = TextPrimary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Bottom Row: ?123 | Globe | , | SPACE (AF Mir Typerboard) | . | SEND
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KeyCap(
                label = if (symbolLayer) "ABC" else "?123",
                modifier = Modifier.weight(1.25f),
                height = 44.dp,
                background = KeySpecialSurface,
                fontSize = 12.sp
            ) { symbolLayer = !symbolLayer }

            if (showSwitchImeKey) {
                SpecialIconKey(
                    modifier = Modifier.weight(0.95f),
                    height = 44.dp,
                    background = KeySpecialSurface,
                    onClick = onSwitchIme
                ) {
                    Icon(
                        imageVector = Icons.Filled.Language,
                        contentDescription = "Switch Keyboard",
                        tint = TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            KeyCap(
                label = ",",
                modifier = Modifier.weight(0.8f),
                height = 44.dp,
                background = KeySpecialSurface
            ) { onCharKey(",") }

            // Spacebar
            KeyCap(
                label = if (settings.autoDrop && settings.autoWords && !settings.simpleType) {
                    "SPACE • AUTO SEND"
                } else {
                    "AF Mir Typerboard"
                },
                modifier = Modifier.weight(3.4f),
                height = 44.dp,
                background = if (settings.autoDrop && settings.autoWords && !settings.simpleType) {
                    DeepEmerald
                } else {
                    KeySurface
                },
                textColor = if (settings.autoDrop && settings.autoWords && !settings.simpleType) {
                    NeonGreen
                } else {
                    TextSecondary
                },
                fontSize = 11.sp,
                onClick = onSpace
            )

            KeyCap(
                label = ".",
                modifier = Modifier.weight(0.8f),
                height = 44.dp,
                background = KeySpecialSurface
            ) { onCharKey(".") }

            // Prominent Green SEND Button
            Box(
                modifier = Modifier
                    .weight(1.6f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(NeonGreen)
                    .clickable { onSendClick() }
                    .testTag("ime_send_btn"),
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
    }
}

@Composable
private fun ImeToggleChip(
    label: String,
    active: Boolean,
    activeColor: Color,
    onClick: () -> Unit,
    tag: String,
    dimmed: Boolean = false
) {
    val bgColor = when {
        active && !dimmed -> activeColor
        active && dimmed -> DeepEmerald.copy(alpha = 0.7f)
        else -> CardCarbon
    }
    val borderColor = when {
        active && !dimmed -> activeColor
        active && dimmed -> activeColor.copy(alpha = 0.4f)
        else -> BorderSubtle
    }
    val txtColor = when {
        active && !dimmed -> DarkOnGreen
        active && dimmed -> activeColor.copy(alpha = 0.75f)
        else -> TextSecondary
    }

    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(bgColor)
            .border(1.dp, borderColor, RoundedCornerShape(8.dp))
            .clickable { onClick() }
            .padding(horizontal = 9.dp, vertical = 6.dp)
            .testTag(tag),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            color = txtColor,
            fontFamily = SpaceGroteskFont,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun KeyCap(
    label: String,
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    background: Color = KeySurface,
    textColor: Color = TextPrimary,
    fontSize: androidx.compose.ui.unit.TextUnit = 17.sp,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) NeonGreen.copy(alpha = 0.28f) else background)
            .border(
                width = 0.7.dp,
                color = if (pressed) NeonGreen else BorderSubtle.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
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
private fun SpecialIconKey(
    modifier: Modifier = Modifier,
    height: Dp = 44.dp,
    background: Color = KeySpecialSurface,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    Box(
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(8.dp))
            .background(if (pressed) NeonGreen.copy(alpha = 0.25f) else background)
            .border(
                width = 0.7.dp,
                color = if (pressed) NeonGreen else BorderSubtle.copy(alpha = 0.6f),
                shape = RoundedCornerShape(8.dp)
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}
