package com.aveonix.app.ui.lock

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.aveonix.app.R

/** Whether the phone has a PIN, pattern or password at all. */
fun phoneIsSecured(context: Context): Boolean =
    context.getSystemService(KeyguardManager::class.java).isDeviceSecure

/** Asks with the phone's own screen: fingerprint or face, or the phone's PIN, pattern or password. */
@Composable
fun rememberPhoneUnlock(onResult: (Boolean) -> Unit): () -> Unit {
    val context = LocalContext.current
    val title = stringResource(R.string.lock_title)
    val result by rememberUpdatedState(onResult)
    // Android 9 and older cannot offer the phone password inside the fingerprint prompt.
    val older = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {
        result(it.resultCode == Activity.RESULT_OK)
    }
    return {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val executor = context.mainExecutor
            val builder = BiometricPrompt.Builder(context).setTitle(title)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or BiometricManager.Authenticators.DEVICE_CREDENTIAL,
                )
            } else {
                @Suppress("DEPRECATION")
                builder.setDeviceCredentialAllowed(true)
            }
            builder.build().authenticate(
                CancellationSignal(),
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(r: BiometricPrompt.AuthenticationResult) = result(true)
                    override fun onAuthenticationError(code: Int, message: CharSequence) = result(false)
                },
            )
        } else {
            @Suppress("DEPRECATION")
            val intent = context.getSystemService(KeyguardManager::class.java).createConfirmDeviceCredentialIntent(title, null)
            if (intent != null) older.launch(intent) else result(false)
        }
    }
}
