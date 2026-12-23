package com.mailchat.util

import android.app.Activity
import android.app.KeyguardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity

/**
 * Device-lock helper for the security features "device lock for the app" and "device lock for
 * the settings". It shows the system device-lock prompt (biometrics when enrolled, otherwise the
 * device credential: PIN / pattern / password) and reports the result via callbacks.
 *
 * The prompt is shown with [BiometricPrompt] using
 * [BiometricManager.Authenticators.BIOMETRIC_STRONG] or
 * [BiometricManager.Authenticators.DEVICE_CREDENTIAL], so the user can unlock with a fingerprint
 * / face (biometrics) or fall back to the device PIN / pattern / password.
 */
object DeviceLock {

    /** True when the device has a lock screen set up (PIN / pattern / password / biometrics). */
    fun isDeviceSecure(context: Context): Boolean {
        val km = context.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        return km.isDeviceSecure
    }

    /**
     * Shows the device-lock prompt on [activity].
     *
     * @param title Title of the prompt.
     * @param description Subtitle of the prompt.
     * @param onSuccess Called when the user unlocked successfully.
     * @param onCancel Called when the user cancelled or the prompt failed for any other reason.
     *
     * When the device has no lock screen set up, [onSuccess] is called directly (the lock is a
     * no-op) so the caller is never blocked.
     */
    fun showLockPrompt(
        activity: FragmentActivity,
        title: String,
        description: String,
        onSuccess: () -> Unit,
        onCancel: () -> Unit
    ) {
        if (!isDeviceSecure(activity)) {
            // No device lock set up: nothing to verify, just proceed.
            onSuccess()
            return
        }
        if (Build.VERSION.SDK_INT < 28) {
            showDeviceCredentialPrompt(activity, title, description, onSuccess, onCancel)
            return
        }
        val prompt = BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    android.util.Log.i("Mailchat", "DeviceLock: authentication succeeded")
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    // Any error (user cancel, negative button, timeout, …) is treated as a cancel
                    // so the protected content is never shown without a successful unlock.
                    android.util.Log.w("Mailchat", "DeviceLock: authentication error code=$errorCode msg=$errString")
                    onCancel()
                }
            }
        )
        // No negative (cancel) button: it is not allowed when device credential
        // authentication is enabled (the system provides its own cancel / back).
        val builder = BiometricPrompt.PromptInfo.Builder()
            .setTitle(title)
            .setSubtitle(description)
        if (Build.VERSION.SDK_INT >= 30) {
            // API 30+: allow biometrics and the device credential (PIN / pattern / password).
            builder.setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
        } else {
            // API 28-29: setAllowedAuthenticators with DEVICE_CREDENTIAL is not supported;
            // use the deprecated setDeviceCredentialAllowed instead.
            @Suppress("DEPRECATION")
            builder.setDeviceCredentialAllowed(true)
        }
        prompt.authenticate(builder.build())
    }

    /** API 26/27 fallback using Android's own device-credential confirmation activity. */
    private fun showDeviceCredentialPrompt(
        activity: FragmentActivity,
        title: String,
        description: String,
        onSuccess: () -> Unit,
        onCancel: () -> Unit
    ) {
        val manager = activity.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        val intent = try {
            manager.createConfirmDeviceCredentialIntent(title, description)
        } catch (e: Exception) {
            onCancel()
            return
        }
        if (intent == null) {
            onCancel()
            return
        }
        val requestKey = "mailchat_device_credential_${System.nanoTime()}"
        var launcher: ActivityResultLauncher<Intent>? = null
        try {
            launcher = activity.activityResultRegistry.register(
                requestKey,
                activity,
                ActivityResultContracts.StartActivityForResult()
            ) { result ->
                launcher?.unregister()
                if (result.resultCode == Activity.RESULT_OK) onSuccess() else onCancel()
            }
            launcher.launch(intent)
        } catch (e: Exception) {
            launcher?.unregister()
            onCancel()
        }
    }
}
