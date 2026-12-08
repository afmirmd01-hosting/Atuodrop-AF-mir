package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.PaymentDto
import com.example.data.model.PlanType
import com.example.data.model.UserProfileDto
import com.example.util.decodeBase64ToImageBitmap
import com.example.util.encodeScreenshotToBase64
import kotlinx.coroutines.launch
import com.example.ui.components.AFMirBrandHeader
import com.example.ui.components.AFMirTextField
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SuccessBanner
import com.example.ui.components.WhatsAppSupportButton
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CardCarbon
import com.example.ui.theme.DarkOnGreen
import com.example.ui.theme.DeepEmerald
import com.example.ui.theme.ElevatedCarbon
import com.example.ui.theme.JetBrainsMonoFont
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.WarningAmber
import com.example.ui.theme.WarningAmberContainer
import com.example.ui.viewmodel.UiFeedbackState

@Composable
fun PaymentLockScreen(
    profile: UserProfileDto,
    latestPayment: PaymentDto?,
    uiState: UiFeedbackState,
    onSubmitPayment: (PlanType, String, String, String) -> Unit,
    onRefreshStatus: () -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedPlan by remember { mutableStateOf(PlanType.ONE_MOBILE) }
    var senderNumber by remember { mutableStateOf("") }
    var trxId by remember { mutableStateOf("") }
    var screenshotBase64 by remember { mutableStateOf("") }
    var screenshotProcessing by remember { mutableStateOf(false) }
    var screenshotError by remember { mutableStateOf<String?>(null) }

    val screenshotPreview = remember(screenshotBase64) {
        decodeBase64ToImageBitmap(screenshotBase64)
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        screenshotError = null
        screenshotProcessing = true
        scope.launch {
            encodeScreenshotToBase64(context, uri)
                .onSuccess { encoded ->
                    screenshotBase64 = encoded
                    screenshotProcessing = false
                }
                .onFailure { err ->
                    screenshotProcessing = false
                    screenshotError = err.message ?: "Screenshot select karne me masla aaya"
                }
        }
    }

    val activePayment = uiState.latestSubmittedPayment ?: latestPayment

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                subtitle = profile.email,
                trailingContent = {
                    IconButton(
                        onClick = onLogout,
                        modifier = Modifier.testTag("payment_logout_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = "Logout",
                            tint = AlertRed
                        )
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
                WhatsAppSupportButton(
                    label = "Payment Ke Baad Yahan Click Karo",
                    testTag = "payment_whatsapp_btn"
                )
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
                modifier = Modifier.widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Exact Required Lock Banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(AlertRedContainer)
                        .border(1.5.dp, AlertRed, RoundedCornerShape(16.dp))
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = "Locked",
                        tint = AlertRed,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "🔒 APP LOCK HAI - PAYMENT KARO TABHI KHULEGA",
                        color = TextPrimary,
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }

                // Pending / Rejected status box
                if (activePayment?.status == "pending") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(WarningAmberContainer)
                            .border(1.dp, WarningAmber, RoundedCornerShape(16.dp))
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.HourglassTop,
                                contentDescription = "Waiting",
                                tint = WarningAmber
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "WAIT KARO - Ateeq Rahman Payment Check Kar Rahe Hain",
                                color = WarningAmber,
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                        Text(
                            text = "Plan: ${PlanType.fromDb(activePayment.plan).title}\nNumber: ${activePayment.senderNumber} | Trx ID: ${activePayment.trxId}",
                            color = TextPrimary,
                            fontSize = 12.sp
                        )
                        val pendingShot = remember(activePayment.screenshotBase64) {
                            decodeBase64ToImageBitmap(activePayment.screenshotBase64)
                        }
                        if (pendingShot != null) {
                            Image(
                                bitmap = pendingShot,
                                contentDescription = "Submitted Payment Screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, BorderSubtle, RoundedCornerShape(12.dp))
                            )
                        }
                        OutlinedButton(
                            onClick = onRefreshStatus,
                            enabled = !uiState.isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("payment_refresh_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, tint = NeonGreen)
                            Spacer(Modifier.width(6.dp))
                            Text("Approval Status Check Karein", color = NeonGreen, fontWeight = FontWeight.Bold)
                        }
                    }
                } else if (activePayment?.status == "rejected") {
                    ErrorBanner("Pichli Payment (${activePayment.trxId}) Reject hui hai. Sahi Trx ID dubara submit karein ya WhatsApp par rabta karein.")
                }

                // Plans Selection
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
                        text = "Apna Plan Select Karein",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = TextPrimary
                    )

                    PlanType.entries.forEach { plan ->
                        val isSelected = selectedPlan == plan
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (isSelected) DeepEmerald else ElevatedCarbon)
                                .border(
                                    1.5.dp,
                                    if (isSelected) NeonGreen else BorderSubtle,
                                    RoundedCornerShape(14.dp)
                                )
                                .clickable { selectedPlan = plan }
                                .padding(horizontal = 12.dp, vertical = 12.dp)
                                .testTag("plan_${plan.dbValue}"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isSelected,
                                onClick = { selectedPlan = plan },
                                colors = RadioButtonDefaults.colors(
                                    selectedColor = NeonGreen,
                                    unselectedColor = TextSecondary
                                )
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = plan.title,
                                    color = if (isSelected) NeonGreen else TextPrimary,
                                    fontFamily = SpaceGroteskFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp
                                )
                                Text(
                                    text = "Full Real Keyboard • Auto Drop • iPhone Style • ${plan.maxDevices} Device Lock",
                                    color = TextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                        }
                    }
                }

                // JazzCash Account Details Box
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(DeepEmerald.copy(alpha = 0.55f))
                        .border(1.dp, NeonGreen.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Filled.AccountBalanceWallet,
                            contentDescription = "JazzCash",
                            tint = NeonGreen
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "JazzCash Payment Account",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            color = NeonGreen,
                            fontSize = 15.sp
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "JazzCash: 03701849710 - Ateeq Rahman",
                                color = TextPrimary,
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                            Text(
                                text = "Selected Amount: Rs.${selectedPlan.priceRs}",
                                color = NeonGreen,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        IconButton(
                            onClick = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("JazzCash", "03701849710"))
                                Toast.makeText(context, "03701849710 Copied!", Toast.LENGTH_SHORT).show()
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ContentCopy,
                                contentDescription = "Copy JazzCash Number",
                                tint = NeonGreen
                            )
                        }
                    }
                }

                // Payment Submission Form
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(18.dp))
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Payment Details Likhein",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = TextPrimary
                    )

                    AFMirTextField(
                        value = senderNumber,
                        onValueChange = { senderNumber = it },
                        label = "Apna Number (e.g. 03001234567)",
                        keyboardType = KeyboardType.Phone,
                        testTag = "payment_sender_number_input"
                    )

                    AFMirTextField(
                        value = trxId,
                        onValueChange = { trxId = it },
                        label = "Trx ID (Transaction ID)",
                        keyboardType = KeyboardType.Text,
                        testTag = "payment_trx_id_input"
                    )

                    // Payment Screenshot Picker & Preview
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ElevatedCarbon)
                            .border(
                                1.dp,
                                if (screenshotPreview != null) NeonGreen.copy(alpha = 0.6f) else BorderSubtle,
                                RoundedCornerShape(14.dp)
                            )
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = if (screenshotPreview != null) Icons.Filled.CheckCircle else Icons.Filled.Image,
                                    contentDescription = null,
                                    tint = if (screenshotPreview != null) NeonGreen else TextSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (screenshotPreview != null) "Screenshot Attached ✓" else "Payment Screenshot (Zaroori)",
                                    color = if (screenshotPreview != null) NeonGreen else TextPrimary,
                                    fontFamily = SpaceGroteskFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                            if (screenshotPreview != null) {
                                IconButton(
                                    onClick = { screenshotBase64 = "" },
                                    modifier = Modifier
                                        .size(32.dp)
                                        .testTag("payment_remove_screenshot_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = "Remove Screenshot",
                                        tint = AlertRed,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }

                        if (screenshotPreview != null) {
                            Image(
                                bitmap = screenshotPreview,
                                contentDescription = "Selected Payment Screenshot",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(170.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .border(1.dp, NeonGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                photoPickerLauncher.launch(
                                    androidx.activity.result.PickVisualMediaRequest(
                                        ActivityResultContracts.PickVisualMedia.ImageOnly
                                    )
                                )
                            },
                            enabled = !screenshotProcessing && !uiState.isLoading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("payment_pick_screenshot_btn")
                        ) {
                            if (screenshotProcessing) {
                                CircularProgressIndicator(color = NeonGreen, modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                                Text("Screenshot tayar ho raha hai...", color = NeonGreen, fontSize = 13.sp)
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.AddPhotoAlternate,
                                    contentDescription = null,
                                    tint = NeonGreen,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (screenshotPreview != null) "Screenshot Badlein" else "Gallery Se Screenshot Lagayein",
                                    color = NeonGreen,
                                    fontFamily = SpaceGroteskFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }

                    ErrorBanner(screenshotError ?: uiState.errorMessage)
                    SuccessBanner(uiState.successMessage)

                    Button(
                        onClick = {
                            if (screenshotBase64.isBlank()) {
                                screenshotError = "Pehle JazzCash payment ka screenshot gallery se select karein"
                            } else {
                                screenshotError = null
                                onSubmitPayment(selectedPlan, senderNumber, trxId, screenshotBase64)
                            }
                        },
                        enabled = !uiState.isLoading && !screenshotProcessing,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = DarkOnGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("payment_pay_btn")
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(color = DarkOnGreen, modifier = Modifier.size(22.dp))
                        } else {
                            Text(
                                text = "PAY",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun BlockedDeviceScreen(
    message: String,
    email: String,
    isLoading: Boolean,
    onRefresh: () -> Unit,
    onLogout: () -> Unit
) {
    Scaffold(
        containerColor = ObsidianBlack,
        topBar = { AFMirBrandHeader(subtitle = email) },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianBlack)
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                WhatsAppSupportButton(testTag = "blocked_whatsapp_btn")
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(20.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(22.dp))
                    .background(CardCarbon)
                    .border(1.5.dp, AlertRed, RoundedCornerShape(22.dp))
                    .padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.PhoneAndroid,
                    contentDescription = "Device Blocked",
                    tint = AlertRed,
                    modifier = Modifier.size(48.dp)
                )
                Text(
                    text = "ACCESS BLOCK HAI",
                    color = AlertRed,
                    fontFamily = SpaceGroteskFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp
                )
                Text(
                    text = message,
                    color = TextPrimary,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Agar aapne doosre mobile me login kiya tha to pehle us mobile se Logout karein ya Admin Ateeq Rahman se Device Delete karwayein.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                Button(
                    onClick = onRefresh,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = DarkOnGreen
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text(
                        text = "Dobara Check Karein",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold
                    )
                }

                OutlinedButton(
                    onClick = onLogout,
                    enabled = !isLoading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth().height(50.dp)
                ) {
                    Text("Logout Karein", color = AlertRed, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
