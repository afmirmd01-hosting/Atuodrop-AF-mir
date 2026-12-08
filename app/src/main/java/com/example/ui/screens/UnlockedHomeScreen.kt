package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.compose.runtime.collectAsState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.example.ai.AiUiState
import com.example.overlay.FloatingTyperboardService
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GapOption
import com.example.data.model.KeyboardSettings
import com.example.data.model.PlanType
import com.example.data.model.UserProfileDto
import com.example.ui.components.AFMirBrandHeader
import com.example.ui.components.AFMirTextField
import com.example.ui.components.ErrorBanner
import com.example.ui.components.WhatsAppSupportButton
import com.example.ui.theme.AlertRed
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CardCarbon
import com.example.ui.theme.DarkOnGreen
import com.example.ui.theme.DeepCarbon
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.UiFeedbackState

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun UnlockedHomeScreen(
    profile: UserProfileDto,
    settings: KeyboardSettings,
    uiState: UiFeedbackState,
    aiUiState: AiUiState,
    onGenerateAiReply: (String) -> Unit,
    onGenerateAiShortcuts: (String) -> Unit,
    onToggleAutoDrop: () -> Unit,
    onToggleAutoNums: () -> Unit,
    onToggleAutoAlpha: () -> Unit,
    onToggleAutoWords: () -> Unit,
    onToggleAutoSymbols: () -> Unit,
    onToggleIphoneDrop: () -> Unit,
    onToggleIphoneEmoji: () -> Unit,
    onToggleSimpleType: () -> Unit,
    onSelectGap: (GapOption) -> Unit,
    onToggleHaptic: () -> Unit,
    onAddShortcut: (String) -> Unit,
    onRemoveShortcut: (String) -> Unit,
    onOpenAdminPanel: (() -> Unit)? = null,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    var testInput by remember { mutableStateOf("") }
    var sentHistory by remember { mutableStateOf<List<String>>(emptyList()) }
    var newShortcutText by remember { mutableStateOf("") }
    var aiTopicText by remember { mutableStateOf("") }
    var canDrawOverlays by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val isFloatingWindowRunning by FloatingTyperboardService.isRunning.collectAsState()

    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        canDrawOverlays = Settings.canDrawOverlays(context)
    }

    val plan = PlanType.fromDb(profile.plan)
    val selectedGap = GapOption.fromSeconds(settings.gapSeconds)

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                subtitle = "PRO UNLOCKED • ${plan.maxDevices} Mobile",
                trailingContent = {
                    Row {
                        if (onOpenAdminPanel != null &&
                            profile.email.trim().equals("atequnar1@gmail.com", ignoreCase = true)
                        ) {
                            IconButton(
                                onClick = onOpenAdminPanel,
                                modifier = Modifier.testTag("home_open_admin_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.AdminPanelSettings,
                                    contentDescription = "Admin Panel",
                                    tint = NeonGreen
                                )
                            }
                        }
                        IconButton(
                            onClick = onLogout,
                            modifier = Modifier.testTag("home_logout_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = "Logout",
                                tint = AlertRed
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                WhatsAppSupportButton(testTag = "home_whatsapp_btn")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 600.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // PRO Badge Card
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(DeepEmerald.copy(alpha = 0.6f))
                        .border(1.dp, NeonGreen.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.Verified,
                            contentDescription = "PRO Active",
                            tint = NeonGreen,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "PRO ACTIVE (${plan.dbValue.replace('_', ' ')})",
                                color = NeonGreen,
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = profile.email,
                                color = TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                    }
                    Text(
                        text = "99999 DIN",
                        color = DarkOnGreen,
                        fontFamily = JetBrainsMonoFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(NeonGreen)
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                // Real Android Keyboard Setup Card (Works in WhatsApp, TikTok, Facebook, Messenger)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Keyboard, contentDescription = null, tint = NeonGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Real Keyboard Chalu Karein",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "WhatsApp, TikTok, Facebook aur Messenger sab me chalane ke liye neeche 2 steps karein:",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = {
                                val intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(intent)
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isImeEnabled) DeepEmerald else NeonGreen,
                                contentColor = if (uiState.isImeEnabled) NeonGreen else DarkOnGreen
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("enable_ime_btn")
                        ) {
                            Icon(
                                imageVector = if (uiState.isImeEnabled) Icons.Filled.CheckCircle else Icons.Filled.Settings,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (uiState.isImeEnabled) "1. Enabled ✓" else "1. Enable Karo",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }

                        Button(
                            onClick = {
                                val imm = context.getSystemService(Context.INPUT_METHOD_SERVICE) as? InputMethodManager
                                imm?.showInputMethodPicker()
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (uiState.isImeSelected) DeepEmerald else NeonGreen,
                                contentColor = if (uiState.isImeSelected) NeonGreen else DarkOnGreen
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("select_ime_btn")
                        ) {
                            Text(
                                text = if (uiState.isImeSelected) "2. Selected ✓" else "2. Select Karo",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }

                // Floating Window Card (Overlay over Yalla, WhatsApp, TikTok, etc.)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Layers, contentDescription = null, tint = NeonGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Floating Window (Overlay)",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Yalla, WhatsApp ya kisi bhi app ke upar chota floating control box kholne ke liye neeche button dabayein:",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )

                    if (!canDrawOverlays) {
                        Button(
                            onClick = {
                                val intent = Intent(
                                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                    Uri.parse("package:${context.packageName}")
                                ).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                runCatching { context.startActivity(intent) }.onFailure {
                                    context.startActivity(
                                        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION).apply {
                                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                    )
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = DarkOnGreen
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("overlay_permission_btn")
                        ) {
                            Text(
                                text = "Display Over Apps Permission Do",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    } else {
                        Button(
                            onClick = {
                                if (isFloatingWindowRunning) {
                                    FloatingTyperboardService.stop(context)
                                } else {
                                    FloatingTyperboardService.start(context)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isFloatingWindowRunning) DeepEmerald else NeonGreen,
                                contentColor = if (isFloatingWindowRunning) NeonGreen else DarkOnGreen
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("floating_window_toggle_btn")
                        ) {
                            Text(
                                text = if (isFloatingWindowRunning) {
                                    "Floating Window Band Karo ✓"
                                } else {
                                    "Floating Window Chalu Karo"
                                },
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                // Live Test Playground right inside app
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Keyboard Live Test Box",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        androidx.compose.material3.OutlinedTextField(
                            value = testInput,
                            onValueChange = { testInput = it },
                            label = { Text("Yahan tap karke test karein") },
                            singleLine = true,
                            keyboardActions = androidx.compose.foundation.text.KeyboardActions(
                                onAny = {
                                    if (testInput.isNotBlank()) {
                                        sentHistory = (listOf(testInput) + sentHistory).take(5)
                                        testInput = ""
                                    }
                                }
                            ),
                            keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                imeAction = androidx.compose.ui.text.input.ImeAction.Send
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("keyboard_test_input")
                        )
                        IconButton(
                            onClick = {
                                if (testInput.isNotBlank()) {
                                    sentHistory = (listOf(testInput) + sentHistory).take(5)
                                    testInput = ""
                                }
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(NeonGreen)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = "Send Test",
                                tint = DarkOnGreen
                            )
                        }
                    }

                    if (sentHistory.isNotEmpty()) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            sentHistory.forEach { msg ->
                                Text(
                                    text = "Sent → $msg",
                                    color = NeonGreen,
                                    fontFamily = JetBrainsMonoFont,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // Auto Drop Controls (Synced with Real Keyboard)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Bolt, contentDescription = null, tint = NeonGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Auto Drop Control Center",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                            color = TextPrimary
                        )
                    }

                    SettingToggleRow(
                        title = "1. AUTO DROP (MASTER)",
                        subtitle = "ON ho tabhi Auto Nums/Alpha/Words kaam karenge",
                        checked = settings.autoDrop,
                        onCheckedChange = { onToggleAutoDrop() }
                    )
                    SettingToggleRow(
                        title = "2. AUTO NUMS",
                        subtitle = "Number dabate hi khud Send ho jaye",
                        checked = settings.autoNums,
                        onCheckedChange = { onToggleAutoNums() }
                    )
                    SettingToggleRow(
                        title = "3. AUTO ALPHA",
                        subtitle = "Letter dabate hi khud Send ho jaye",
                        checked = settings.autoAlpha,
                        onCheckedChange = { onToggleAutoAlpha() }
                    )
                    SettingToggleRow(
                        title = "4. AUTO WORDS",
                        subtitle = "Word likh kar SPACE dabate hi Send ho jaye",
                        checked = settings.autoWords,
                        onCheckedChange = { onToggleAutoWords() }
                    )
                    SettingToggleRow(
                        title = "AUTO SYMBOLS (SYM)",
                        subtitle = "Koi bhi Symbol (@ # ! ✦ , .) tap karte hi khud Send ho jaye",
                        checked = settings.autoSymbols,
                        onCheckedChange = { onToggleAutoSymbols() }
                    )
                    SettingToggleRow(
                        title = "5. iPhone Drop (✦ Text ✦)",
                        subtitle = "Send is stylish format me jaye: ✦ Text ✦",
                        checked = settings.iphoneDrop,
                        onCheckedChange = { onToggleIphoneDrop() }
                    )
                    SettingToggleRow(
                        title = "iPhone Emoji (✨ Quick Bar)",
                        subtitle = "Keyboard me iPhone Emoji strip + ✨ Auto Send",
                        checked = settings.iphoneEmoji,
                        onCheckedChange = { onToggleIphoneEmoji() }
                    )
                    SettingToggleRow(
                        title = "6. SIMPLE TYPE",
                        subtitle = "ON ho to Normal Typing ho (No Auto Send)",
                        checked = settings.simpleType,
                        onCheckedChange = { onToggleSimpleType() }
                    )
                    SettingToggleRow(
                        title = "Vibration / Haptic",
                        subtitle = "Key dabane par halka vibration",
                        checked = settings.hapticEnabled,
                        onCheckedChange = { onToggleHaptic() }
                    )

                    Text(
                        text = "7. GAP Speed (Default 0.1s Ultra Fast)",
                        color = TextPrimary,
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 14.sp
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        GapOption.entries.forEach { gap ->
                            val selected = selectedGap == gap
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (selected) NeonGreen else ElevatedCarbon)
                                    .border(
                                        1.dp,
                                        if (selected) NeonGreen else BorderSubtle,
                                        RoundedCornerShape(10.dp)
                                    )
                                    .clickable { onSelectGap(gap) }
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = if (gap == GapOption.GAP_0_1) "0.1s Ultra Fast" else gap.label,
                                    color = if (selected) DarkOnGreen else TextPrimary,
                                    fontFamily = JetBrainsMonoFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp
                                )
                            }
                        }
                    }
                }

                // Gemini AI Smart Reply & Shortcut Pack Generator
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, NeonGreen.copy(alpha = 0.4f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = NeonGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Gemini AI Smart Generator",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Kisi bhi topic par instant chat reply ya 5 smart shortcuts banwayein:",
                        color = TextSecondary,
                        fontSize = 12.sp
                    )

                    AFMirTextField(
                        value = aiTopicText,
                        onValueChange = { aiTopicText = it },
                        label = "Topic likhein (e.g. Yalla Ludo attitude, Salam)",
                        testTag = "ai_topic_input"
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onGenerateAiReply(aiTopicText) },
                            enabled = aiUiState !is AiUiState.Loading && aiUiState !is AiUiState.Streaming,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = DarkOnGreen
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ai_generate_reply_btn")
                        ) {
                            Text("AI Line Banao", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }

                        OutlinedButton(
                            onClick = { onGenerateAiShortcuts(aiTopicText) },
                            enabled = aiUiState !is AiUiState.Loading && aiUiState !is AiUiState.Streaming,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ai_generate_shortcuts_btn")
                        ) {
                            Text("5 Shortcuts Pack", color = NeonGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    when (aiUiState) {
                        is AiUiState.Idle -> Unit
                        is AiUiState.Loading -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Text("Gemini likh raha hai...", color = TextSecondary, fontSize = 12.sp)
                            }
                        }
                        is AiUiState.Streaming -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(DeepCarbon)
                                    .padding(12.dp)
                            ) {
                                Text(text = aiUiState.text, color = TextPrimary, fontSize = 13.sp)
                            }
                        }
                        is AiUiState.Error -> {
                            ErrorBanner(aiUiState.message)
                        }
                        is AiUiState.Success -> {
                            if (aiUiState.singleText.isNotBlank()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(DeepEmerald.copy(alpha = 0.5f))
                                        .border(1.dp, NeonGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(text = aiUiState.singleText, color = TextPrimary, fontSize = 14.sp)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Gemini Reply", aiUiState.singleText))
                                                Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
                                            },
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Copy", color = NeonGreen, fontSize = 12.sp)
                                        }
                                        Button(
                                            onClick = { onAddShortcut(aiUiState.singleText) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = NeonGreen,
                                                contentColor = DarkOnGreen
                                            ),
                                            modifier = Modifier.height(40.dp)
                                        ) {
                                            Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Shortcut Me Save", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                            if (aiUiState.shortcuts.isNotEmpty()) {
                                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    aiUiState.shortcuts.forEach { item ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(DeepCarbon)
                                                .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                                .padding(horizontal = 10.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = item,
                                                color = TextPrimary,
                                                fontSize = 13.sp,
                                                modifier = Modifier.weight(1f).padding(end = 8.dp)
                                            )
                                            IconButton(
                                                onClick = { onAddShortcut(item) },
                                                modifier = Modifier.size(36.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Add,
                                                    contentDescription = "Add AI Shortcut",
                                                    tint = NeonGreen
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // Shortcut System Manager
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Shortcut System",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AFMirTextField(
                            value = newShortcutText,
                            onValueChange = { newShortcutText = it },
                            label = "Naya Shortcut likhein",
                            modifier = Modifier.weight(1f),
                            testTag = "new_shortcut_input"
                        )
                        Button(
                            onClick = {
                                onAddShortcut(newShortcutText)
                                newShortcutText = ""
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = DarkOnGreen
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(52.dp)
                        ) {
                            Icon(Icons.Filled.Add, contentDescription = "Add Shortcut")
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        settings.shortcuts.forEach { shortcut ->
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(DeepCarbon)
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(10.dp))
                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(text = shortcut, color = TextPrimary, fontSize = 13.sp)
                                Spacer(Modifier.width(6.dp))
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Remove Shortcut",
                                    tint = AlertRed,
                                    modifier = Modifier
                                        .size(16.dp)
                                        .clickable { onRemoveShortcut(shortcut) }
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = onLogout,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = AlertRed)
                    Spacer(Modifier.width(8.dp))
                    Text("Logout Karein (Device Khali Karein)", color = AlertRed, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun SettingToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(ElevatedCarbon)
            .clickable { onCheckedChange() }
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(
                text = title,
                color = if (checked) NeonGreen else TextPrimary,
                fontFamily = SpaceGroteskFont,
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 12.sp
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onCheckedChange() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = DarkOnGreen,
                checkedTrackColor = NeonGreen,
                uncheckedThumbColor = TextSecondary,
                uncheckedTrackColor = DeepCarbon
            )
        )
    }
}
