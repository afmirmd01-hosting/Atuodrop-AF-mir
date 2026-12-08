package com.example.overlay

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Minimize
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.KeyboardSettings
import com.example.ui.theme.AlertRed
import com.example.ui.theme.DarkOnGreen
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber

private val OverlayCardBg = Color(0xEB151A22)
private val OverlayPillOffBg = Color(0xFF272E3B)
private val OverlayPillOnBg = Color(0xFF10D278)
private val OverlayPillOffText = Color(0xFF94A3B8)
private val OverlayBorder = Color(0x2EFFFFFF)
private val OverlayButtonBg = Color(0xFF232A36)

@Composable
fun FloatingTyperboardRoot(
    isUnlocked: Boolean,
    settings: KeyboardSettings,
    statusMessage: String?,
    onDragDelta: (Float, Float) -> Unit,
    onFocusNeeded: (Boolean) -> Unit,
    onToggleAutoDrop: () -> Unit,
    onToggleAutoNums: () -> Unit,
    onToggleAutoAlpha: () -> Unit,
    onToggleAutoWords: () -> Unit,
    onToggleAutoSymbols: () -> Unit,
    onToggleIphoneDrop: () -> Unit,
    onToggleIphoneEmoji: () -> Unit,
    onAddShortcut: (String) -> Unit,
    onRemoveShortcut: (String) -> Unit,
    onCopyShortcut: (String) -> Unit,
    onOpenApp: () -> Unit,
    onCloseWindow: () -> Unit
) {
    var isCollapsed by remember { mutableStateOf(false) }
    var showShortcuts by remember { mutableStateOf(false) }

    LaunchedEffect(isCollapsed, showShortcuts, isUnlocked) {
        onFocusNeeded(!isCollapsed && showShortcuts && isUnlocked)
    }

    if (isCollapsed) {
        FloatingBubble(
            isActive = isUnlocked && settings.autoDrop && !settings.simpleType,
            onDragDelta = onDragDelta,
            onExpand = { isCollapsed = false }
        )
        return
    }

    Box(
        modifier = Modifier
            .width(248.dp)
            .clip(RoundedCornerShape(22.dp))
            .background(OverlayCardBg)
            .border(1.dp, OverlayBorder, RoundedCornerShape(22.dp))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("floating_typerboard_card")
    ) {
        if (!isUnlocked) {
            LockedFloatingContent(
                onDragDelta = onDragDelta,
                onOpenApp = onOpenApp,
                onCloseWindow = onCloseWindow
            )
        } else if (showShortcuts) {
            ShortcutsFloatingContent(
                shortcuts = settings.shortcuts,
                statusMessage = statusMessage,
                onDragDelta = onDragDelta,
                onBack = { showShortcuts = false },
                onCloseWindow = onCloseWindow,
                onAddShortcut = onAddShortcut,
                onRemoveShortcut = onRemoveShortcut,
                onCopyShortcut = onCopyShortcut
            )
        } else {
            MainFloatingControls(
                settings = settings,
                onDragDelta = onDragDelta,
                onToggleAutoDrop = onToggleAutoDrop,
                onToggleAutoNums = onToggleAutoNums,
                onToggleAutoAlpha = onToggleAutoAlpha,
                onToggleAutoWords = onToggleAutoWords,
                onToggleAutoSymbols = onToggleAutoSymbols,
                onToggleIphoneDrop = onToggleIphoneDrop,
                onToggleIphoneEmoji = onToggleIphoneEmoji,
                onManageShortcuts = { showShortcuts = true },
                onMinimize = { isCollapsed = true },
                onCloseWindow = onCloseWindow
            )
        }
    }
}

@Composable
private fun FloatingBubble(
    isActive: Boolean,
    onDragDelta: (Float, Float) -> Unit,
    onExpand: () -> Unit
) {
    Row(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(OverlayCardBg)
            .border(1.5.dp, if (isActive) NeonGreen else OverlayBorder, RoundedCornerShape(50))
            .pointerInput(Unit) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    onDragDelta(dragAmount.x, dragAmount.y)
                }
            }
            .clickable { onExpand() }
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .testTag("floating_bubble_btn"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (isActive) OverlayPillOnBg else OverlayPillOffText)
        )
        Text(
            text = "AF",
            color = TextPrimary,
            fontFamily = SpaceGroteskFont,
            fontWeight = FontWeight.Bold,
            fontSize = 13.sp
        )
    }
}

@Composable
private fun MainFloatingControls(
    settings: KeyboardSettings,
    onDragDelta: (Float, Float) -> Unit,
    onToggleAutoDrop: () -> Unit,
    onToggleAutoNums: () -> Unit,
    onToggleAutoAlpha: () -> Unit,
    onToggleAutoWords: () -> Unit,
    onToggleAutoSymbols: () -> Unit,
    onToggleIphoneDrop: () -> Unit,
    onToggleIphoneEmoji: () -> Unit,
    onManageShortcuts: () -> Unit,
    onMinimize: () -> Unit,
    onCloseWindow: () -> Unit
) {
    val activeMaster = settings.autoDrop && !settings.simpleType

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Draggable Header matching screenshot: green dot + Typerboard + minimize + close
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                }
                .padding(bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(if (activeMaster) OverlayPillOnBg else OverlayPillOffText)
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = "Typerboard",
                color = TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onMinimize() }
                    .testTag("floating_minimize_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Minimize,
                    contentDescription = "Minimize Window",
                    tint = TextSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onCloseWindow() }
                    .testTag("floating_close_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Window",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        FloatingToggleRow(
            label = "Auto Drop",
            isOn = activeMaster,
            testTag = "floating_toggle_auto_drop",
            onToggle = onToggleAutoDrop
        )
        FloatingToggleRow(
            label = "Auto Nums",
            isOn = settings.autoNums && !settings.simpleType,
            testTag = "floating_toggle_auto_nums",
            onToggle = onToggleAutoNums
        )
        FloatingToggleRow(
            label = "Auto Alpha",
            isOn = settings.autoAlpha && !settings.simpleType,
            testTag = "floating_toggle_auto_alpha",
            onToggle = onToggleAutoAlpha
        )
        FloatingToggleRow(
            label = "Auto Words",
            isOn = settings.autoWords && !settings.simpleType,
            testTag = "floating_toggle_auto_words",
            onToggle = onToggleAutoWords
        )
        FloatingToggleRow(
            label = "Auto Sym",
            isOn = settings.autoSymbols && !settings.simpleType,
            testTag = "floating_toggle_auto_sym",
            onToggle = onToggleAutoSymbols
        )
        FloatingToggleRow(
            label = "iPhone Drop",
            isOn = settings.iphoneDrop && !settings.simpleType,
            testTag = "floating_toggle_iphone_drop",
            onToggle = onToggleIphoneDrop
        )
        FloatingToggleRow(
            label = "iPhone Emoji",
            isOn = settings.iphoneEmoji && !settings.simpleType,
            testTag = "floating_toggle_iphone_emoji",
            onToggle = onToggleIphoneEmoji
        )

        Spacer(Modifier.height(2.dp))

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(OverlayButtonBg)
                .border(1.dp, OverlayBorder, RoundedCornerShape(14.dp))
                .clickable { onManageShortcuts() }
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("floating_manage_shortcuts_btn"),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Bolt,
                contentDescription = null,
                tint = WarningAmber,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Manage shortcuts",
                color = OverlayPillOnBg,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp
            )
        }
    }
}

@Composable
private fun FloatingToggleRow(
    label: String,
    isOn: Boolean,
    testTag: String,
    onToggle: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle() }
            .padding(vertical = 1.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = TextPrimary,
            fontFamily = SpaceGroteskFont,
            fontWeight = FontWeight.Medium,
            fontSize = 13.5.sp
        )
        Box(
            modifier = Modifier
                .width(66.dp)
                .height(30.dp)
                .clip(RoundedCornerShape(50))
                .background(if (isOn) OverlayPillOnBg else OverlayPillOffBg),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isOn) "ON" else "OFF",
                color = if (isOn) DarkOnGreen else OverlayPillOffText,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp
            )
        }
    }
}

@Composable
private fun ShortcutsFloatingContent(
    shortcuts: List<String>,
    statusMessage: String?,
    onDragDelta: (Float, Float) -> Unit,
    onBack: () -> Unit,
    onCloseWindow: () -> Unit,
    onAddShortcut: (String) -> Unit,
    onRemoveShortcut: (String) -> Unit,
    onCopyShortcut: (String) -> Unit
) {
    var draft by remember { mutableStateOf("") }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onBack() }
                    .testTag("floating_shortcuts_back_btn"),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = TextPrimary,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(Modifier.width(6.dp))
            Text(
                text = "Shortcuts",
                color = TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 15.sp,
                modifier = Modifier.weight(1f)
            )
            Box(
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .clickable { onCloseWindow() },
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = "Close Window",
                    tint = TextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (!statusMessage.isNullOrBlank()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(DeepEmerald)
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = statusMessage,
                    color = NeonGreen,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            OutlinedTextField(
                value = draft,
                onValueChange = { draft = it },
                placeholder = { Text("Naya shortcut...", fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NeonGreen,
                    unfocusedBorderColor = OverlayBorder,
                    focusedTextColor = TextPrimary,
                    unfocusedTextColor = TextPrimary
                ),
                modifier = Modifier
                    .weight(1f)
                    .testTag("floating_shortcut_input")
            )
            IconButton(
                onClick = {
                    val clean = draft.trim()
                    if (clean.isNotEmpty()) {
                        onAddShortcut(clean)
                        draft = ""
                    }
                },
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(OverlayPillOnBg)
                    .testTag("floating_shortcut_add_btn")
            ) {
                Icon(
                    imageVector = Icons.Filled.Add,
                    contentDescription = "Add Shortcut",
                    tint = DarkOnGreen
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 180.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (shortcuts.isEmpty()) {
                Text(
                    text = "Koi shortcut nahi hai",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            } else {
                shortcuts.forEach { item ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(OverlayButtonBg)
                            .clickable { onCopyShortcut(item) }
                            .padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = item,
                            color = TextPrimary,
                            fontSize = 12.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = "Copy Shortcut",
                            tint = NeonGreen,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Delete Shortcut",
                            tint = AlertRed,
                            modifier = Modifier
                                .size(15.dp)
                                .clickable { onRemoveShortcut(item) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LockedFloatingContent(
    onDragDelta: (Float, Float) -> Unit,
    onOpenApp: () -> Unit,
    onCloseWindow: () -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(Unit) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        onDragDelta(dragAmount.x, dragAmount.y)
                    }
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = "Locked",
                tint = AlertRed,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = "AF Mir Typerboard",
                color = TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Close",
                tint = TextSecondary,
                modifier = Modifier
                    .size(18.dp)
                    .clickable { onCloseWindow() }
            )
        }
        Text(
            text = "🔒 APP LOCK HAI - PEHLE UNLOCK KAREIN",
            color = AlertRed,
            fontSize = 12.sp,
            fontWeight = FontWeight.Bold
        )
        Button(
            onClick = onOpenApp,
            colors = ButtonDefaults.buttonColors(
                containerColor = NeonGreen,
                contentColor = DarkOnGreen
            ),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Text("App Kholo", fontWeight = FontWeight.Bold, fontSize = 13.sp)
        }
    }
}
