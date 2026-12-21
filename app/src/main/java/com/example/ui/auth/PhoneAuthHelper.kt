package com.example.ui.auth

import android.app.Activity
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseException
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthMissingActivityForRecaptchaException
import com.google.firebase.auth.PhoneAuthCredential
import com.google.firebase.auth.PhoneAuthOptions
import com.google.firebase.auth.PhoneAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.tasks.await
import java.util.concurrent.TimeUnit

data class CountryCodeOption(
    val code: String,
    val label: String,
    val flag: String,
)

val SUPPORTED_COUNTRIES = listOf(
    CountryCodeOption("+91", "India", "🇮🇳"),
    CountryCodeOption("+1", "USA / Canada", "🇺🇸"),
    CountryCodeOption("+44", "UK", "🇬🇧"),
    CountryCodeOption("+971", "UAE", "🇦🇪"),
    CountryCodeOption("+65", "Singapore", "🇸🇬"),
    CountryCodeOption("+61", "Australia", "🇦🇺"),
    CountryCodeOption("+49", "Germany", "🇩🇪"),
    CountryCodeOption("+33", "France", "🇫🇷"),
    CountryCodeOption("+81", "Japan", "🇯🇵"),
)

fun startPhoneVerification(
    activity: Activity,
    e164PhoneNumber: String,
    resendToken: PhoneAuthProvider.ForceResendingToken? = null,
    onCodeSent: (verificationId: String, token: PhoneAuthProvider.ForceResendingToken) -> Unit,
    onAutoVerified: (PhoneAuthCredential) -> Unit,
    onError: (String) -> Unit,
) {
    val auth = Firebase.auth
    val callbacks = object : PhoneAuthProvider.OnVerificationStateChangedCallbacks() {
        override fun onVerificationCompleted(credential: PhoneAuthCredential) {
            onAutoVerified(credential)
        }

        override fun onVerificationFailed(e: FirebaseException) {
            Log.w("PhoneAuth", "Phone verification failed: ${e.message}", e)
            val friendly = when {
                e is FirebaseAuthInvalidCredentialsException ->
                    "Invalid phone number format. Please include a valid mobile number."
                e is FirebaseAuthMissingActivityForRecaptchaException ->
                    "Verification requires an active screen for reCAPTCHA check. Please try again."
                e is FirebaseAuthException && e.errorCode == "ERROR_OPERATION_NOT_ALLOWED" ->
                    "Phone OTP is not enabled yet in Firebase Console. Enable Authentication → Sign-in method → Phone for project gen-lang-client-0612205581."
                e.message?.contains("billing", ignoreCase = true) == true ||
                    e.message?.contains("BILLING_NOT_ENABLED", ignoreCase = true) == true ->
                    "Live SMS OTP requires Firebase Blaze billing or Firebase Console test phone numbers."
                e.message?.contains("TOO_MANY_REQUESTS", ignoreCase = true) == true ||
                    e.message?.contains("quota", ignoreCase = true) == true ->
                    "Too many OTP requests. Please wait a minute and try again."
                else -> e.localizedMessage ?: "Failed to send OTP. Ensure Phone Auth is enabled in Firebase Console."
            }
            onError(friendly)
        }

        override fun onCodeSent(
            verificationId: String,
            token: PhoneAuthProvider.ForceResendingToken,
        ) {
            onCodeSent(verificationId, token)
        }
    }

    val builder = PhoneAuthOptions.newBuilder(auth)
        .setPhoneNumber(e164PhoneNumber)
        .setTimeout(60L, TimeUnit.SECONDS)
        .setActivity(activity)
        .setCallbacks(callbacks)
    if (resendToken != null) {
        builder.setForceResendingToken(resendToken)
    }
    PhoneAuthProvider.verifyPhoneNumber(builder.build())
}

suspend fun signInWithPhoneCredential(credential: PhoneAuthCredential): Result<Unit> {
    return try {
        Firebase.auth.signInWithCredential(credential).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: FirebaseAuthInvalidCredentialsException) {
        Result.failure(Exception("Incorrect OTP code. Please check the 6-digit code and try again."))
    } catch (e: Exception) {
        Log.e("PhoneAuth", "Credential sign-in failed", e)
        Result.failure(e)
    }
}

fun splitE164Phone(e164: String): Pair<String, String> {
    val trimmed = e164.trim()
    if (trimmed.isBlank()) return "+91" to ""
    val match = SUPPORTED_COUNTRIES.firstOrNull { trimmed.startsWith(it.code) }
    return if (match != null) {
        match.code to trimmed.removePrefix(match.code)
    } else {
        "+91" to trimmed
    }
}
