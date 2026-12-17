package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.DirectionsBoat
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pets
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AbyssalDeep
import com.example.ui.theme.AmberTorch
import com.example.ui.theme.DangerCoral
import com.example.ui.theme.LagoonElevated
import com.example.ui.theme.LagoonSurface
import com.example.ui.theme.MistMuted
import com.example.ui.theme.SandParchment
import com.example.ui.theme.TealBeacon
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.concurrent.TimeUnit

private tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

fun formatPhoneE164(countryCode: String, localNumber: String): String? {
    val cleanCode = countryCode.filter { it.isDigit() }
    val cleanNum = localNumber.filter { it.isDigit() }
    if (cleanCode.isEmpty() || cleanNum.length < 6) return null
    val fullDigits = cleanCode + cleanNum
    if (fullDigits.length !in 7..15) return null
    return "+$fullDigits"
}

private fun sendPhoneVerificationCode(
    context: Context,
    phoneE164: String,
    resendToken: PhoneAuthProvider.ForceResendingToken?,
    scope: CoroutineScope,
    onCodeSent: (String, PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: () -> Unit,
    onError: (String) -> Unit
) {
    val activity = context.findActivity() ?: run {
        onError("Unable to start phone verification without an Activity context.")
        return
    }
    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            scope.launch {
                try {
                    Firebase.auth.signInWithCredential(credential).await()
                    onAutoVerified()
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.e("PhoneAuth", "Auto verification sign-in failed", e)
                    onError(mapPhoneAuthError(e))
                }
            }
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.e("PhoneAuth", "Phone verification failed", e)
            onError(mapPhoneAuthError(e))
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(Firebase.auth)
        .setPhoneNumber(phoneE164)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

private fun verifyOtpCode(
    verificationId: String,
    otpCode: String,
    scope: CoroutineScope,
    onAuthSuccess: () -> Unit,
    onError: (String) -> Unit
) {
    val cleanCode = otpCode.filter { it.isDigit() }
    if (cleanCode.length != 6) {
        onError("Enter the 6-digit verification code sent via SMS.")
        return
    }
    val credential = PhoneAuthProvider.getCredential(verificationId, cleanCode)
    scope.launch {
        try {
            Firebase.auth.signInWithCredential(credential).await()
            onAuthSuccess()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("PhoneAuth", "OTP verification failed", e)
            onError(mapPhoneAuthError(e))
        }
    }
}

private fun mapPhoneAuthError(e: Exception): String {
    val code = (e as? FirebaseAuthException)?.errorCode
    return when {
        code == "ERROR_OPERATION_NOT_ALLOWED" ||
            e.message?.contains("OPERATION_NOT_ALLOWED", ignoreCase = true) == true ||
            e.message?.contains("not allowed", ignoreCase = true) == true ->
            "Phone sign-in is not enabled yet in Firebase Console. Enable Phone under Authentication -> Sign-in method, then try again."
        code == "ERROR_INVALID_PHONE_NUMBER" ->
            "Invalid phone number format. Include your country code (e.g. +1 or +977)."
        code == "ERROR_INVALID_VERIFICATION_CODE" ->
            "Incorrect verification code. Double-check the 6-digit SMS code and try again."
        code == "ERROR_SESSION_EXPIRED" ->
            "Verification code expired. Tap Resend Code for a new SMS."
        code == "ERROR_TOO_MANY_REQUESTS" || code == "ERROR_QUOTA_EXCEEDED" ->
            "Too many verification requests. Please wait a moment before retrying."
        else -> e.localizedMessage ?: "Phone verification failed. Please try again."
    }
}

fun signOutUser(
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                Firebase.auth.signOut()
            } finally {
                onSignOutComplete()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AuthScreen(onAuthSuccess: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var countryCode by remember { mutableStateOf("+1") }
    var phoneNumber by remember { mutableStateOf("") }
    var otpCode by remember { mutableStateOf("") }
    var verificationId by remember { mutableStateOf<String?>(null) }
    var resendToken by remember { mutableStateOf<PhoneAuthProvider.ForceResendingToken?>(null) }
    var verifiedPhoneDisplay by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedTextColor = SandParchment,
        unfocusedTextColor = SandParchment,
        focusedBorderColor = TealBeacon,
        unfocusedBorderColor = MistMuted.copy(alpha = 0.5f),
        focusedLabelColor = TealBeacon,
        unfocusedLabelColor = MistMuted,
        cursorColor = AmberTorch,
        focusedContainerColor = LagoonSurface.copy(alpha = 0.78f),
        unfocusedContainerColor = LagoonSurface.copy(alpha = 0.65f)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AbyssalDeep)
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_hero_frontier),
            contentDescription = "Lost Island tropical frontier vista",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            AbyssalDeep.copy(alpha = 0.35f),
                            AbyssalDeep.copy(alpha = 0.72f),
                            AbyssalDeep.copy(alpha = 0.97f)
                        )
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier.widthIn(max = 540.dp),
                horizontalAlignment = Alignment.Start
            ) {
                Surface(
                    color = AmberTorch.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(99.dp),
                    modifier = Modifier.border(1.dp, AmberTorch.copy(alpha = 0.5f), RoundedCornerShape(99.dp))
                ) {
                    Text(
                        text = "OPEN-WORLD 3D SURVIVAL EXPEDITION",
                        style = MaterialTheme.typography.labelSmall,
                        color = AmberTorch,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    )
                }

                Spacer(Modifier.height(12.dp))

                Text(
                    text = "LOST ISLAND",
                    style = MaterialTheme.typography.displayLarge,
                    color = SandParchment
                )
                Text(
                    text = stringResource(R.string.game_subtitle),
                    style = MaterialTheme.typography.titleLarge,
                    color = TealBeacon
                )

                Spacer(Modifier.height(10.dp))

                Text(
                    text = stringResource(R.string.sign_in_tagline),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MistMuted
                )

                Spacer(Modifier.height(16.dp))

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FeatureChip(Icons.Default.Explore, "9 Uncharted Islands")
                    FeatureChip(Icons.Default.Groups, "8 Companion Allies")
                    FeatureChip(Icons.Default.Pets, "6 Tameable Pets")
                    FeatureChip(Icons.Default.DirectionsBoat, "Boats, Jeeps & Choppers")
                    FeatureChip(Icons.Default.CloudDone, "Cloud Save & Co-Op")
                }

                Spacer(Modifier.height(20.dp))

                if (errorMessage != null) {
                    Surface(
                        color = DangerCoral.copy(alpha = 0.22f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Text(
                            text = errorMessage ?: "",
                            color = SandParchment,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }

                val activeVerificationId = verificationId
                if (activeVerificationId == null) {
                    // Step 1: Enter Phone Number (No Gmail/Password required)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        listOf("+1", "+977", "+91", "+44").forEach { code ->
                            FilterChip(
                                selected = countryCode == code,
                                onClick = { countryCode = code },
                                label = { Text(code, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = countryCode,
                            onValueChange = { raw ->
                                val cleaned = "+" + raw.filter { it.isDigit() }.take(4)
                                countryCode = cleaned
                            },
                            label = { Text("Code") },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Next
                            ),
                            modifier = Modifier
                                .width(104.dp)
                                .testTag("country_code_input")
                        )

                        OutlinedTextField(
                            value = phoneNumber,
                            onValueChange = { raw ->
                                phoneNumber = raw.filter { it.isDigit() }.take(14)
                            },
                            label = { Text("Phone Number") },
                            placeholder = { Text("98XXXXXXXX") },
                            leadingIcon = {
                                Icon(Icons.Default.Phone, contentDescription = null, tint = TealBeacon)
                            },
                            singleLine = true,
                            colors = fieldColors,
                            keyboardOptions = KeyboardOptions(
                                keyboardType = KeyboardType.Phone,
                                imeAction = ImeAction.Done
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("phone_number_input")
                        )
                    }

                    Spacer(Modifier.height(14.dp))

                    Button(
                        onClick = {
                            val e164 = formatPhoneE164(countryCode, phoneNumber)
                            if (e164 == null) {
                                errorMessage = "Enter a valid country code and phone number (e.g. +977 98XXXXXXXX)."
                                return@Button
                            }
                            errorMessage = null
                            isLoading = true
                            verifiedPhoneDisplay = e164
                            sendPhoneVerificationCode(
                                context = context,
                                phoneE164 = e164,
                                resendToken = null,
                                scope = scope,
                                onCodeSent = { vId, token ->
                                    verificationId = vId
                                    resendToken = token
                                    isLoading = false
                                },
                                onAutoVerified = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                }
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberTorch,
                            contentColor = AbyssalDeep
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("send_otp_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = AbyssalDeep,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "SENDING SMS CODE...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Icon(Icons.Default.Phone, contentDescription = null, modifier = Modifier.size(20.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.sign_in_phone),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                } else {
                    // Step 2: Enter 6-Digit SMS Verification Code
                    Surface(
                        color = LagoonElevated.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "SMS verification code sent to $verifiedPhoneDisplay",
                            style = MaterialTheme.typography.labelLarge,
                            color = TealBeacon,
                            modifier = Modifier.padding(12.dp)
                        )
                    }

                    Spacer(Modifier.height(10.dp))

                    OutlinedTextField(
                        value = otpCode,
                        onValueChange = { raw ->
                            otpCode = raw.filter { it.isDigit() }.take(6)
                        },
                        label = { Text("6-Digit SMS Code") },
                        placeholder = { Text("123456") },
                        leadingIcon = {
                            Icon(Icons.Default.Lock, contentDescription = null, tint = AmberTorch)
                        },
                        singleLine = true,
                        colors = fieldColors,
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Number,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("otp_code_input")
                    )

                    Spacer(Modifier.height(12.dp))

                    Button(
                        onClick = {
                            errorMessage = null
                            isLoading = true
                            verifyOtpCode(
                                verificationId = activeVerificationId,
                                otpCode = otpCode,
                                scope = scope,
                                onAuthSuccess = {
                                    isLoading = false
                                    onAuthSuccess()
                                },
                                onError = { msg ->
                                    isLoading = false
                                    errorMessage = msg
                                }
                            )
                        },
                        enabled = !isLoading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberTorch,
                            contentColor = AbyssalDeep
                        ),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(56.dp)
                            .testTag("verify_otp_button")
                    ) {
                        if (isLoading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(22.dp),
                                color = AbyssalDeep,
                                strokeWidth = 2.5.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(
                                text = "VERIFYING CODE...",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        } else {
                            Text(
                                text = "Verify & Enter Frontier",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                errorMessage = null
                                isLoading = true
                                sendPhoneVerificationCode(
                                    context = context,
                                    phoneE164 = verifiedPhoneDisplay,
                                    resendToken = resendToken,
                                    scope = scope,
                                    onCodeSent = { vId, token ->
                                        verificationId = vId
                                        resendToken = token
                                        isLoading = false
                                    },
                                    onAutoVerified = {
                                        isLoading = false
                                        onAuthSuccess()
                                    },
                                    onError = { msg ->
                                        isLoading = false
                                        errorMessage = msg
                                    }
                                )
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("resend_otp_button")
                        ) {
                            Text("Resend Code", color = TealBeacon)
                        }

                        TextButton(
                            onClick = {
                                verificationId = null
                                otpCode = ""
                                errorMessage = null
                            },
                            enabled = !isLoading,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("change_number_button")
                        ) {
                            Text("Change Number", color = MistMuted)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeatureChip(icon: ImageVector, label: String) {
    Surface(
        color = LagoonSurface.copy(alpha = 0.85f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.clip(RoundedCornerShape(12.dp))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = TealBeacon,
                modifier = Modifier.size(16.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = SandParchment
            )
        }
    }
}
