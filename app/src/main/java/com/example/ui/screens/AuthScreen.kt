package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.ui.auth.SUPPORTED_COUNTRIES
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.findActivity
import com.example.ui.auth.onGoogleSignInClicked
import com.example.ui.auth.signInWithPhoneCredential
import com.example.ui.auth.startPhoneVerification
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBorder
import com.example.ui.theme.ObsidianSurfaceHigh
import com.example.ui.theme.RoxyViolet
import com.example.ui.theme.RoxyVioletBright
import com.example.ui.theme.RoxyVioletDeep
import com.example.ui.theme.TextSecondaryDark
import com.example.ui.theme.VoidBlack
import com.google.firebase.auth.PhoneAuthProvider
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var selectedCountry by remember { mutableStateOf(SUPPORTED_COUNTRIES.first()) }
    var showCountryMenu by remember { mutableStateOf(false) }
    var phoneDigits by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var resendSeconds by remember { mutableIntStateOf(0) }

    var isSendingOtp by remember { mutableStateOf(false) }
    var isVerifying by remember { mutableStateOf(false) }
    var isGoogleLoading by remember { mutableStateOf(false) }
    var errorText by remember { mutableStateOf<String?>(null) }
    var infoText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = onAuthSuccess,
            onUnauthenticated = {},
            scope = scope,
        )
    }

    LaunchedEffect(resendSeconds) {
        if (resendSeconds > 0) {
            delay(1000L)
            resendSeconds--
        }
    }

    val fullE164 = "${selectedCountry.code}${phoneDigits.filter(Char::isDigit)}"

    fun sendOtp(forceResend: Boolean = false) {
        val cleanDigits = phoneDigits.filter(Char::isDigit)
        if (cleanDigits.length < 7) {
            errorText = "Enter a valid mobile number."
            return
        }
        val activity = context.findActivity()
        if (activity == null) {
            errorText = "Unable to launch phone verification without an active screen."
            return
        }
        errorText = null
        infoText = null
        isSendingOtp = true
        startPhoneVerification(
            activity = activity,
            e164PhoneNumber = fullE164,
            resendToken = if (forceResend) resendToken else null,
            onCodeSent = { verId, token ->
                isSendingOtp = false
                verificationId = verId
                resendToken = token
                resendSeconds = 60
                infoText = "OTP sent to $fullE164"
            },
            onAutoVerified = { credential ->
                isSendingOtp = false
                isVerifying = true
                scope.launch {
                    signInWithPhoneCredential(credential)
                        .onSuccess {
                            isVerifying = false
                            onAuthSuccess()
                        }
                        .onFailure {
                            isVerifying = false
                            errorText = it.localizedMessage ?: "Verification failed."
                        }
                }
            },
            onError = { msg ->
                isSendingOtp = false
                errorText = msg
            },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(VoidBlack),
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_auth_hero_1797807635085),
            contentDescription = null,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
                .align(Alignment.TopCenter),
            contentScale = ContentScale.Crop,
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.28f to ObsidianBg.copy(alpha = 0.78f),
                        0.50f to ObsidianBg,
                        1f to VoidBlack,
                    )
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp)
                .widthIn(max = 520.dp)
                .align(Alignment.Center),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Spacer(Modifier.height(24.dp))

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = ObsidianSurfaceHigh.copy(alpha = 0.85f),
                modifier = Modifier
                    .size(80.dp)
                    .border(
                        width = 1.dp,
                        brush = Brush.linearGradient(listOf(RoxyVioletBright, RoxyVioletDeep)),
                        shape = RoundedCornerShape(24.dp),
                    ),
            ) {
                Image(
                    painter = painterResource(id = R.drawable.roxy_icon_foreground_1797807635845),
                    contentDescription = "Roxy Chat logo",
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(RoundedCornerShape(24.dp)),
                    contentScale = ContentScale.Crop,
                )
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = "ROXY CHAT",
                style = MaterialTheme.typography.displayLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Your Chats. Your Privacy. Your ROXY CHAT.",
                style = MaterialTheme.typography.bodyMedium,
                color = RoxyVioletBright.copy(alpha = 0.92f),
                textAlign = TextAlign.Center,
            )

            Spacer(Modifier.height(28.dp))

            // Primary Phone OTP Card
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianBorder, RoundedCornerShape(22.dp)),
                shape = RoundedCornerShape(22.dp),
                color = ObsidianSurfaceHigh.copy(alpha = 0.9f),
            ) {
                AnimatedContent(
                    targetState = verificationId != null,
                    transitionSpec = { fadeIn() togetherWith fadeOut() },
                    label = "phone_auth_step",
                ) { codeSent ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                    ) {
                        if (!codeSent) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = RoxyVioletBright,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Sign in with Mobile OTP",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Select your country code and enter your mobile number to receive a 6-digit SMS code.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark,
                            )
                            Spacer(Modifier.height(16.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = ObsidianBg,
                                        modifier = Modifier
                                            .height(56.dp)
                                            .border(1.dp, ObsidianBorder, RoundedCornerShape(14.dp))
                                            .clickable { showCountryMenu = true }
                                            .padding(horizontal = 12.dp)
                                            .testTag("country_code_picker"),
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = "${selectedCountry.flag} ${selectedCountry.code}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = Color.White,
                                            )
                                            Icon(
                                                Icons.Rounded.ArrowDropDown,
                                                contentDescription = "Choose country code",
                                                tint = TextSecondaryDark,
                                            )
                                        }
                                    }
                                    DropdownMenu(
                                        expanded = showCountryMenu,
                                        onDismissRequest = { showCountryMenu = false },
                                    ) {
                                        SUPPORTED_COUNTRIES.forEach { country ->
                                            DropdownMenuItem(
                                                text = { Text("${country.flag}  ${country.label} (${country.code})") },
                                                onClick = {
                                                    selectedCountry = country
                                                    showCountryMenu = false
                                                },
                                            )
                                        }
                                    }
                                }

                                OutlinedTextField(
                                    value = phoneDigits,
                                    onValueChange = { input ->
                                        phoneDigits = input.filter(Char::isDigit).take(15)
                                        errorText = null
                                    },
                                    label = { Text("Mobile number") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedTextColor = Color.White,
                                        unfocusedTextColor = Color.White,
                                        focusedBorderColor = RoxyVioletBright,
                                        unfocusedBorderColor = ObsidianBorder,
                                        focusedLabelColor = RoxyVioletBright,
                                        unfocusedLabelColor = TextSecondaryDark,
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("phone_number_input"),
                                )
                            }

                            Spacer(Modifier.height(16.dp))

                            Button(
                                onClick = { sendOtp(forceResend = false) },
                                enabled = !isSendingOtp && !isVerifying && phoneDigits.length >= 7,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("send_otp_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoxyViolet,
                                    contentColor = Color.White,
                                ),
                            ) {
                                if (isSendingOtp) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(
                                        text = "Send OTP",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        } else {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = null,
                                    tint = RoxyVioletBright,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "Verify 6-Digit OTP",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Enter the verification code sent to $fullE164",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondaryDark,
                            )
                            Spacer(Modifier.height(16.dp))

                            OutlinedTextField(
                                value = otpCode,
                                onValueChange = { input ->
                                    otpCode = input.filter(Char::isDigit).take(6)
                                    errorText = null
                                },
                                label = { Text("6-digit OTP code") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                shape = RoundedCornerShape(14.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    focusedBorderColor = RoxyVioletBright,
                                    unfocusedBorderColor = ObsidianBorder,
                                    focusedLabelColor = RoxyVioletBright,
                                    unfocusedLabelColor = TextSecondaryDark,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("otp_code_input"),
                            )

                            Spacer(Modifier.height(14.dp))

                            Button(
                                onClick = {
                                    val verId = verificationId ?: return@Button
                                    if (otpCode.length != 6) {
                                        errorText = "Enter all 6 digits from your SMS."
                                        return@Button
                                    }
                                    errorText = null
                                    isVerifying = true
                                    val cred = PhoneAuthProvider.getCredential(verId, otpCode)
                                    scope.launch {
                                        signInWithPhoneCredential(cred)
                                            .onSuccess {
                                                isVerifying = false
                                                onAuthSuccess()
                                            }
                                            .onFailure {
                                                isVerifying = false
                                                errorText = it.localizedMessage ?: "Invalid OTP code."
                                            }
                                    }
                                },
                                enabled = !isVerifying && otpCode.length == 6,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(52.dp)
                                    .testTag("verify_otp_button"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = RoxyViolet,
                                    contentColor = Color.White,
                                ),
                            ) {
                                if (isVerifying) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(22.dp),
                                        color = Color.White,
                                        strokeWidth = 2.dp,
                                    )
                                } else {
                                    Text(
                                        text = "Verify & Continue",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                TextButton(onClick = {
                                    verificationId = null
                                    otpCode = ""
                                    errorText = null
                                    infoText = null
                                }) {
                                    Text("Change number", color = TextSecondaryDark)
                                }
                                TextButton(
                                    onClick = { sendOtp(forceResend = true) },
                                    enabled = resendSeconds == 0 && !isSendingOtp,
                                ) {
                                    Text(
                                        text = if (resendSeconds > 0) "Resend in ${resendSeconds}s" else "Resend OTP",
                                        color = if (resendSeconds > 0) TextSecondaryDark else RoxyVioletBright,
                                    )
                                }
                            }
                        }

                        AnimatedVisibility(visible = infoText != null && errorText == null) {
                            Text(
                                text = infoText.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color(0xFF34D399),
                                modifier = Modifier.padding(top = 10.dp),
                            )
                        }

                        AnimatedVisibility(visible = errorText != null) {
                            Surface(
                                color = MaterialTheme.colorScheme.error.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 12.dp),
                            ) {
                                Text(
                                    text = errorText.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Quick security badges
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.Lock, contentDescription = null, tint = RoxyVioletBright, modifier = Modifier.size(14.dp))
                Text("ECDH P-256 + AES-256-GCM", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
                Icon(Icons.Rounded.Shield, contentDescription = null, tint = RoxyVioletBright, modifier = Modifier.size(14.dp))
                Text("Zero plaintext stored", style = MaterialTheme.typography.labelSmall, color = TextSecondaryDark)
            }

            Spacer(Modifier.height(18.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), color = ObsidianBorder)
                Text(
                    text = "  OR  ",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondaryDark,
                )
                HorizontalDivider(modifier = Modifier.weight(1f), color = ObsidianBorder)
            }

            Spacer(Modifier.height(12.dp))

            // Required working fallback while Firebase Phone Auth console setup is pending
            OutlinedButton(
                onClick = {
                    errorText = null
                    isGoogleLoading = true
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isGoogleLoading = false
                            onAuthSuccess()
                        },
                        onAuthError = { msg ->
                            isGoogleLoading = false
                            errorText = msg
                        },
                        scope = scope,
                        onAuthCancelled = { isGoogleLoading = false },
                    )
                },
                enabled = !isGoogleLoading,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("google_sign_in_button"),
            ) {
                if (isGoogleLoading) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text(
                        text = "Use Google Sign-In (Backup)",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondaryDark,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))
            Text(
                text = "To activate live SMS OTP, enable Phone authentication in the Firebase Console.",
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondaryDark.copy(alpha = 0.78f),
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(16.dp))
        }
    }
}
