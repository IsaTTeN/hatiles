package io.github.isatten.hatiles

import android.app.KeyguardManager
import android.content.Context
import android.hardware.biometrics.BiometricManager.Authenticators
import android.hardware.biometrics.BiometricPrompt
import android.os.CancellationSignal

/** Asks who holds the phone for the fingerprint, the face or the PIN that unlock it. */
object PhoneLock {
    /** Shows the prompt and answers whether it was passed. Replaced by the tests. */
    internal var ask: (Context, String, CancellationSignal, (Boolean) -> Unit) -> Unit = ::prompt

    /** Without a screen lock there is nothing to ask for. */
    fun isSet(context: Context) = context.getSystemService(KeyguardManager::class.java).isDeviceSecure

    private fun prompt(context: Context, title: String, cancel: CancellationSignal, onAnswer: (Boolean) -> Unit) {
        val callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) = onAnswer(true)
            // Also when the user goes back. A finger that is not recognised can try again.
            override fun onAuthenticationError(code: Int, message: CharSequence) = onAnswer(false)
        }
        BiometricPrompt.Builder(context).setTitle(title)
            .setAllowedAuthenticators(Authenticators.BIOMETRIC_WEAK or Authenticators.DEVICE_CREDENTIAL)
            .build().authenticate(cancel, context.mainExecutor, callback)
    }
}
