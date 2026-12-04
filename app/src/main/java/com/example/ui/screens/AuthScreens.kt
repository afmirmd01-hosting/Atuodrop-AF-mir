package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.MarkEmailRead
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.components.AFMirBrandHeader
import com.example.ui.components.AFMirTextField
import com.example.ui.components.ErrorBanner
import com.example.ui.components.PasswordFieldWithEye
import com.example.ui.components.SuccessBanner
import com.example.ui.components.SupabaseConfigWarningBanner
import com.example.ui.components.WhatsAppSupportButton
import com.example.ui.theme.BorderSubtle
import com.example.ui.theme.CardCarbon
import com.example.ui.theme.DarkOnGreen
import com.example.ui.theme.NeonGreen
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.SpaceGroteskFont
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.ForgetPasswordStep
import com.example.ui.viewmodel.UiFeedbackState

@Composable
fun LoginScreen(
    uiState: UiFeedbackState,
    isSupabaseConfigured: Boolean,
    onLoginClick: (String, String) -> Unit,
    onNavigateToSignup: () -> Unit,
    onNavigateToForgetPassword: () -> Unit,
    onNavigateToAdminLogin: () -> Unit
) {
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                trailingContent = {
                    TextButton(
                        onClick = onNavigateToAdminLogin,
                        modifier = Modifier.testTag("open_admin_login_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = "Admin Login",
                            tint = NeonGreen,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = "Admin",
                            color = NeonGreen,
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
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
                    label = "WhatsApp: 03701849710",
                    testTag = "login_whatsapp_btn"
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
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 520.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SupabaseConfigWarningBanner(isSupabaseConfigured)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(20.dp))
                        .background(CardCarbon)
                        .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Text(
                        text = "Account Login",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = TextPrimary
                    )
                    Text(
                        text = "Apna Email aur Password daal kar Login karein",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )

                    AFMirTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email",
                        keyboardType = KeyboardType.Email,
                        testTag = "login_email_input"
                    )

                    PasswordFieldWithEye(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password",
                        testTag = "login_password_input",
                        eyeTestTag = "login_password_eye"
                    )

                    ErrorBanner(uiState.errorMessage)
                    SuccessBanner(uiState.successMessage)

                    Button(
                        onClick = { onLoginClick(email, password) },
                        enabled = !uiState.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = DarkOnGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("login_submit_btn")
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(
                                color = DarkOnGreen,
                                modifier = Modifier.size(22.dp),
                                strokeWidth = 2.5.dp
                            )
                        } else {
                            Text(
                                text = "LOGIN",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp
                            )
                        }
                    }

                    // 2 Required Links below LOGIN
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Naya Account Banao - SIGNUP",
                            color = NeonGreen,
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigateToSignup() }
                                .padding(vertical = 8.dp, horizontal = 12.dp)
                                .testTag("goto_signup_link")
                        )

                        Text(
                            text = "Password Bhool Gaye? - FORGET PASSWORD",
                            color = TextSecondary,
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable { onNavigateToForgetPassword() }
                                .padding(vertical = 8.dp, horizontal = 12.dp)
                                .testTag("goto_forget_password_link")
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SignupScreen(
    uiState: UiFeedbackState,
    onSignupClick: (String, String, String) -> Unit,
    onVerifyOtpClick: (String) -> Unit,
    onResendOtpClick: () -> Unit,
    onBackToLogin: () -> Unit
) {
    BackHandler { onBackToLogin() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                subtitle = "Naya Account - SIGNUP",
                trailingContent = {
                    IconButton(onClick = onBackToLogin) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back to Login",
                            tint = TextPrimary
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
                WhatsAppSupportButton(testTag = "signup_whatsapp_btn")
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
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardCarbon)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (uiState.signupOtpPendingEmail == null) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.PersonAdd, contentDescription = null, tint = NeonGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Naya Account Banao",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "Password kam se kam 6 letters ka rakhein. Signup dabate hi Email par 6 Digit OTP jayega.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )

                    AFMirTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = "Email",
                        keyboardType = KeyboardType.Email,
                        testTag = "signup_email_input"
                    )

                    PasswordFieldWithEye(
                        value = password,
                        onValueChange = { password = it },
                        label = "Password (Min 6 letters)",
                        testTag = "signup_password_input",
                        eyeTestTag = "signup_password_eye"
                    )

                    PasswordFieldWithEye(
                        value = confirmPassword,
                        onValueChange = { confirmPassword = it },
                        label = "Confirm Password",
                        testTag = "signup_confirm_password_input",
                        eyeTestTag = "signup_confirm_eye"
                    )

                    ErrorBanner(uiState.errorMessage)
                    SuccessBanner(uiState.successMessage)

                    Button(
                        onClick = { onSignupClick(email, password, confirmPassword) },
                        enabled = !uiState.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = DarkOnGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("signup_submit_btn")
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(color = DarkOnGreen, modifier = Modifier.size(22.dp))
                        } else {
                            Text(
                                text = "SIGNUP - SEND OTP",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                } else {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MarkEmailRead, contentDescription = null, tint = NeonGreen)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "6 Digit OTP Verify Karein",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = TextPrimary
                        )
                    }
                    Text(
                        text = "${uiState.signupOtpPendingEmail} par bheja gaya 6 digit OTP likhein:",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )

                    AFMirTextField(
                        value = otpCode,
                        onValueChange = { if (it.length <= 6) otpCode = it.filter(Char::isDigit) },
                        label = "6 Digit OTP",
                        keyboardType = KeyboardType.Number,
                        testTag = "signup_otp_input"
                    )

                    ErrorBanner(uiState.errorMessage)
                    SuccessBanner(uiState.successMessage)

                    Button(
                        onClick = { onVerifyOtpClick(otpCode) },
                        enabled = !uiState.isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = NeonGreen,
                            contentColor = DarkOnGreen
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("signup_verify_otp_btn")
                    ) {
                        if (uiState.isLoading) {
                            CircularProgressIndicator(color = DarkOnGreen, modifier = Modifier.size(22.dp))
                        } else {
                            Text(
                                text = "VERIFY OTP & CREATE ACCOUNT",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onResendOtpClick,
                        enabled = !uiState.isLoading,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Dobara OTP Bhejein", color = NeonGreen)
                    }
                }

                TextButton(
                    onClick = onBackToLogin,
                    modifier = Modifier.align(Alignment.CenterHorizontally)
                ) {
                    Text("Wapas Login par jayein", color = TextSecondary)
                }
            }
        }
    }
}

@Composable
fun ForgetPasswordScreen(
    uiState: UiFeedbackState,
    onSendOtp: (String) -> Unit,
    onVerifyAndSave: (String, String, String) -> Unit,
    onBackToLogin: () -> Unit
) {
    BackHandler { onBackToLogin() }

    var email by remember { mutableStateOf("") }
    var otp by remember { mutableStateOf("") }
    var newPassword by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                subtitle = "FORGET PASSWORD",
                trailingContent = {
                    IconButton(onClick = onBackToLogin) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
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
                WhatsAppSupportButton(testTag = "forget_whatsapp_btn")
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
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardCarbon)
                    .border(1.dp, BorderSubtle, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.LockReset, contentDescription = null, tint = NeonGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Password Reset Karein",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 20.sp,
                        color = TextPrimary
                    )
                }

                when (uiState.forgetStep) {
                    ForgetPasswordStep.EMAIL -> {
                        Text(
                            text = "Apna registered Email likhein, hum 6 Digit OTP bhejenge.",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        AFMirTextField(
                            value = email,
                            onValueChange = { email = it },
                            label = "Email",
                            keyboardType = KeyboardType.Email,
                            testTag = "forget_email_input"
                        )
                        ErrorBanner(uiState.errorMessage)
                        Button(
                            onClick = { onSendOtp(email) },
                            enabled = !uiState.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = DarkOnGreen
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("forget_send_otp_btn")
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(color = DarkOnGreen, modifier = Modifier.size(22.dp))
                            } else {
                                Text(
                                    text = "SEND OTP",
                                    fontFamily = SpaceGroteskFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    ForgetPasswordStep.OTP_AND_NEW_PASSWORD -> {
                        Text(
                            text = "${uiState.forgetEmail} par bheja OTP aur Naya Password likhein:",
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                        AFMirTextField(
                            value = otp,
                            onValueChange = { if (it.length <= 6) otp = it.filter(Char::isDigit) },
                            label = "6 Digit OTP",
                            keyboardType = KeyboardType.Number,
                            testTag = "forget_otp_input"
                        )
                        PasswordFieldWithEye(
                            value = newPassword,
                            onValueChange = { newPassword = it },
                            label = "Naya Password (Min 6 letters)",
                            testTag = "forget_new_password_input",
                            eyeTestTag = "forget_new_password_eye"
                        )
                        PasswordFieldWithEye(
                            value = confirmPassword,
                            onValueChange = { confirmPassword = it },
                            label = "Confirm Password",
                            testTag = "forget_confirm_password_input",
                            eyeTestTag = "forget_confirm_password_eye"
                        )
                        ErrorBanner(uiState.errorMessage)
                        SuccessBanner(uiState.successMessage)

                        Button(
                            onClick = { onVerifyAndSave(otp, newPassword, confirmPassword) },
                            enabled = !uiState.isLoading,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = DarkOnGreen
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("forget_save_btn")
                        ) {
                            if (uiState.isLoading) {
                                CircularProgressIndicator(color = DarkOnGreen, modifier = Modifier.size(22.dp))
                            } else {
                                Text(
                                    text = "SAVE",
                                    fontFamily = SpaceGroteskFont,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp
                                )
                            }
                        }
                    }

                    ForgetPasswordStep.COMPLETED -> {
                        SuccessBanner("Password Change Ho Gaya, Ab Login Karo")
                        Button(
                            onClick = onBackToLogin,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonGreen,
                                contentColor = DarkOnGreen
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(52.dp)
                                .testTag("forget_done_login_btn")
                        ) {
                            Text(
                                text = "LOGIN KARO",
                                fontFamily = SpaceGroteskFont,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AdminLoginScreen(
    uiState: UiFeedbackState,
    onAdminLoginClick: (String, String) -> Unit,
    onBackToLogin: () -> Unit
) {
    BackHandler { onBackToLogin() }

    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    Scaffold(
        containerColor = ObsidianBlack,
        topBar = {
            AFMirBrandHeader(
                subtitle = "Admin Portal • Ateeq Rahman",
                trailingContent = {
                    IconButton(onClick = onBackToLogin) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = TextPrimary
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
                WhatsAppSupportButton(testTag = "admin_login_whatsapp_btn")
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
                modifier = Modifier
                    .widthIn(max = 520.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(CardCarbon)
                    .border(1.dp, NeonGreen.copy(alpha = 0.4f), RoundedCornerShape(20.dp))
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = NeonGreen)
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "Admin Login",
                        fontFamily = SpaceGroteskFont,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = TextPrimary
                    )
                }
                Text(
                    text = "Sirf Admin (Ateeq Rahman) ke Email aur Password se khulega.",
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                AFMirTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = "Admin Email",
                    keyboardType = KeyboardType.Email,
                    testTag = "admin_email_input"
                )

                PasswordFieldWithEye(
                    value = password,
                    onValueChange = { password = it },
                    label = "Admin Password",
                    testTag = "admin_password_input",
                    eyeTestTag = "admin_password_eye"
                )

                ErrorBanner(uiState.errorMessage)

                Button(
                    onClick = { onAdminLoginClick(email, password) },
                    enabled = !uiState.isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = NeonGreen,
                        contentColor = DarkOnGreen
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("admin_login_submit_btn")
                ) {
                    if (uiState.isLoading) {
                        CircularProgressIndicator(color = DarkOnGreen, modifier = Modifier.size(22.dp))
                    } else {
                        Text(
                            text = "ADMIN LOGIN",
                            fontFamily = SpaceGroteskFont,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp
                        )
                    }
                }
            }
        }
    }
}
