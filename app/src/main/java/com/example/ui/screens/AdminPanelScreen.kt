package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Keyboard
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults.SecondaryIndicator
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.data.model.PaymentDto
import com.example.util.decodeBase64ToImageBitmap
import com.example.data.model.PlanType
import com.example.data.model.UserDeviceDto
import com.example.data.model.UserProfileDto
import com.example.data.repository.AdminDashboardData
import com.example.ui.components.AFMirBrandHeader
import com.example.ui.components.AFMirTextField
import com.example.ui.components.ErrorBanner
import com.example.ui.components.SuccessBanner
import com.example.ui.components.WhatsAppSupportButton
import com.example.ui.components.formatFirestoreTimestamp
import com.example.ui.theme.AlertRed
import com.example.ui.theme.AlertRedContainer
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
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.UiFeedbackState

@Composable
fun AdminPanelScreen(
    adminData: AdminDashboardData?,
    uiState: UiFeedbackState,
    onRefresh: () -> Unit,
    onApprovePayment: (String) -> Unit,
    onRejectPayment: (String) -> Unit,
    onTogglePro: (UserProfileDto) -> Unit,
    onChangePlan: (UserProfileDto, PlanType) -> Unit,
    onToggleBlock: (UserProfileDto) -> Unit,
    onDeleteDevice: (String) -> Unit,
    onSwitchToKeyboard: () -> Unit,
    onLogout: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }

    val pendingPayments = adminData?.pendingPayments.orEmpty()
    val filteredUsers = remember(adminData, searchQuery) {
        val list = adminData?.profiles.orEmpty()
        if (searchQuery.isBlank()) list
        else list.filter {
            it.email.contains(searchQuery.trim(), ignoreCase = true) ||
                it.displayName.contains(searchQuery.trim(), ignoreCase = true)
        }
    }
    val devicesByUser = remember(adminData) {
        adminData?.devices.orEmpty().groupBy { it.userId }
    }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                subtitle = "ADMIN PANEL • Ateeq Rahman",
                trailingContent = {
                    Row {
                        IconButton(
                            onClick = onSwitchToKeyboard,
                            modifier = Modifier.testTag("admin_keyboard_btn")
                        ) {
                            Icon(Icons.Filled.Keyboard, contentDescription = "Open Keyboard", tint = NeonGreen)
                        }
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("admin_refresh_btn")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = NeonGreen)
                        }
                        IconButton(
                            onClick = onLogout,
                            modifier = Modifier.testTag("admin_logout_btn")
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
                WhatsAppSupportButton(testTag = "admin_whatsapp_btn")
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 700.dp)
                    .fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (uiState.isLoading) {
                    LinearProgressIndicator(
                        color = NeonGreen,
                        trackColor = CardCarbon,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                ErrorBanner(uiState.errorMessage)
                SuccessBanner(uiState.successMessage)

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AdminStatCard(
                        title = "Total Users",
                        value = (adminData?.totalUsers ?: 0).toString(),
                        accent = TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    AdminStatCard(
                        title = "Pending Payments",
                        value = pendingPayments.size.toString(),
                        accent = WarningAmber,
                        modifier = Modifier.weight(1f)
                    )
                    AdminStatCard(
                        title = "PRO Users",
                        value = (adminData?.proUsersCount ?: 0).toString(),
                        accent = NeonGreen,
                        modifier = Modifier.weight(1f)
                    )
                }

                TabRow(
                    selectedTabIndex = selectedTab,
                    containerColor = DeepCarbon,
                    contentColor = NeonGreen,
                    indicator = { tabPositions ->
                        SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                            color = NeonGreen
                        )
                    }
                ) {
                    Tab(
                        selected = selectedTab == 0,
                        onClick = { selectedTab = 0 },
                        text = {
                            Text(
                                "Pending Payments (${pendingPayments.size})",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    )
                    Tab(
                        selected = selectedTab == 1,
                        onClick = { selectedTab = 1 },
                        text = {
                            Text(
                                "All Users (${filteredUsers.size})",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                        }
                    )
                }

                if (selectedTab == 0) {
                    if (pendingPayments.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Abhi koi Pending Payment nahi hai ✓",
                                color = TextSecondary,
                                fontFamily = SpaceGroteskFont
                            )
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(pendingPayments, key = { it.id }) { payment ->
                                PendingPaymentCard(
                                    payment = payment,
                                    isLoading = uiState.isLoading,
                                    onApprove = { onApprovePayment(payment.id) },
                                    onReject = { onRejectPayment(payment.id) }
                                )
                            }
                        }
                    }
                } else {
                    AFMirTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        label = "Email se User search karein",
                        testTag = "admin_search_users_input"
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(filteredUsers, key = { it.id }) { user ->
                            AdminUserCard(
                                user = user,
                                devices = devicesByUser[user.id].orEmpty(),
                                isLoading = uiState.isLoading,
                                onTogglePro = { onTogglePro(user) },
                                onChangePlan = { plan -> onChangePlan(user, plan) },
                                onToggleBlock = { onToggleBlock(user) },
                                onDeleteDevice = onDeleteDevice
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AdminStatCard(
    title: String,
    value: String,
    accent: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(CardCarbon)
            .border(1.dp, BorderSubtle, RoundedCornerShape(14.dp))
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            color = accent,
            fontFamily = SpaceGroteskFont,
            fontWeight = FontWeight.Bold,
            fontSize = 22.sp
        )
        Text(
            text = title,
            color = TextSecondary,
            fontSize = 11.sp,
            maxLines = 1
        )
    }
}

@Composable
private fun PendingPaymentCard(
    payment: PaymentDto,
    isLoading: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardCarbon)
            .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = payment.userEmail,
            color = NeonGreen,
            fontFamily = SpaceGroteskFont,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp
        )
        Text(text = "Plan: ${PlanType.fromDb(payment.plan).title}", color = TextPrimary, fontSize = 13.sp)
        Text(text = "Method: ${payment.paymentMethod} | Rs.${payment.amount}", color = TextSecondary, fontSize = 13.sp)
        Text(text = "Sender Number: ${payment.senderNumber}", color = TextPrimary, fontFamily = JetBrainsMonoFont, fontSize = 13.sp)
        Text(text = "Trx ID: ${payment.trxId}", color = NeonGreen, fontFamily = JetBrainsMonoFont, fontWeight = FontWeight.Bold, fontSize = 13.sp)
        Text(text = "Date: ${formatFirestoreTimestamp(payment.createdAt)}", color = TextSecondary, fontSize = 12.sp)

        val screenshotBitmap = remember(payment.screenshotBase64) {
            decodeBase64ToImageBitmap(payment.screenshotBase64)
        }
        var showFullScreenshot by remember { mutableStateOf(false) }

        if (screenshotBitmap != null) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Payment Screenshot (Tap karke Zoom karein):",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Image(
                    bitmap = screenshotBitmap,
                    contentDescription = "User Payment Screenshot",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .border(1.dp, NeonGreen.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                        .clickable { showFullScreenshot = true }
                        .testTag("admin_payment_screenshot_${payment.id}")
                )
            }
            if (showFullScreenshot) {
                Dialog(onDismissRequest = { showFullScreenshot = false }) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(DeepCarbon)
                            .border(1.dp, NeonGreen.copy(alpha = 0.6f), RoundedCornerShape(18.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Trx: ${payment.trxId}",
                                color = NeonGreen,
                                fontFamily = JetBrainsMonoFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            IconButton(onClick = { showFullScreenshot = false }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Close Preview",
                                    tint = TextPrimary
                                )
                            }
                        }
                        Image(
                            bitmap = screenshotBitmap,
                            contentDescription = "Full Payment Screenshot",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(420.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(4.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = onApprove,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = NeonGreen,
                    contentColor = DarkOnGreen
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1.4f).height(48.dp)
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("✅ APPROVE - PRO ON", fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = onReject,
                enabled = !isLoading,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(0.9f).height(48.dp)
            ) {
                Icon(Icons.Filled.Close, contentDescription = null, tint = AlertRed, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("❌ REJECT", color = AlertRed, fontSize = 12.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AdminUserCard(
    user: UserProfileDto,
    devices: List<UserDeviceDto>,
    isLoading: Boolean,
    onTogglePro: () -> Unit,
    onChangePlan: (PlanType) -> Unit,
    onToggleBlock: () -> Unit,
    onDeleteDevice: (String) -> Unit
) {
    val currentPlan = PlanType.fromDb(user.plan)
    val nextPlan = if (currentPlan == PlanType.ONE_MOBILE) PlanType.FOUR_MOBILE else PlanType.ONE_MOBILE

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(CardCarbon)
            .border(
                1.dp,
                when {
                    user.blocked -> AlertRed
                    user.pro -> NeonGreen.copy(alpha = 0.5f)
                    else -> BorderSubtle
                },
                RoundedCornerShape(16.dp)
            )
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = user.email,
                    color = TextPrimary,
                    fontFamily = SpaceGroteskFont,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp
                )
                Text(
                    text = "Plan: ${user.plan} • Devices: ${devices.size}/${user.maxDevicesInt}",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
            }
            Text(
                text = when {
                    user.blocked -> "BLOCKED"
                    user.pro -> "PRO ON"
                    else -> "PRO OFF"
                },
                color = when {
                    user.blocked -> AlertRed
                    user.pro -> DarkOnGreen
                    else -> TextSecondary
                },
                fontFamily = JetBrainsMonoFont,
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(
                        when {
                            user.blocked -> AlertRedContainer
                            user.pro -> NeonGreen
                            else -> ElevatedCarbon
                        }
                    )
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        if (devices.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .background(DeepCarbon)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                devices.forEach { dev ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.PhoneAndroid,
                                contentDescription = null,
                                tint = NeonGreen,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = dev.deviceName.ifBlank { dev.deviceId.take(12) },
                                color = TextPrimary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(
                            onClick = { onDeleteDevice(dev.id) },
                            enabled = !isLoading,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                Icons.Filled.Delete,
                                contentDescription = "Delete Device",
                                tint = AlertRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Button(
                onClick = onTogglePro,
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (user.pro) ElevatedCarbon else NeonGreen,
                    contentColor = if (user.pro) TextPrimary else DarkOnGreen
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(42.dp)
            ) {
                Text(if (user.pro) "PRO OFF" else "PRO ON", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }

            Button(
                onClick = { onChangePlan(nextPlan) },
                enabled = !isLoading,
                colors = ButtonDefaults.buttonColors(
                    containerColor = DeepEmerald,
                    contentColor = NeonGreen
                ),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(42.dp)
            ) {
                Icon(Icons.Filled.SwapHoriz, contentDescription = null, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(3.dp))
                Text(if (nextPlan == PlanType.FOUR_MOBILE) "4 Mob" else "1 Mob", fontSize = 11.sp)
            }

            OutlinedButton(
                onClick = onToggleBlock,
                enabled = !isLoading,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.weight(1f).height(42.dp)
            ) {
                Icon(Icons.Filled.Block, contentDescription = null, tint = AlertRed, modifier = Modifier.size(14.dp))
                Spacer(Modifier.width(4.dp))
                Text(
                    if (user.blocked) "UNBLOCK" else "BLOCK",
                    color = AlertRed,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}
