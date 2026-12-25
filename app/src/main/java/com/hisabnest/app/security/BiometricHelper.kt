package com.hisabnest.app.security

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.os.Build
import android.os.CancellationSignal
import androidx.annotation.RequiresApi
import com.hisabnest.app.R
import java.util.concurrent.Executor

/**
 * Platform biometric prompt (kit 5.21). androidx.biometric is not in the
 * pinned version catalog, so this uses android.hardware.biometrics
 * directly and adds no dependency.
 *
 * Availability is reported as a typed result so every edge case gets its
 * own clear message: no hardware, nothing enrolled, cancelled, failed,
 * locked out. The PIN always remains as the fallback, so a biometric
 * problem can never lock the owner out.
 */
enum class BiometricAvailability {
    AVAILABLE,
    NO_HARDWARE,
    NONE_ENROLLED,
    UNAVAILABLE,
    UNSUPPORTED_ANDROID
}

sealed interface BiometricResult {
    data object Success : BiometricResult
    data object Cancelled : BiometricResult
    /** System cancelled the prompt (e.g. window not focused yet on
     *  some OEMs when launched at startup) - not a user choice, so
     *  the auto-prompt may retry it a bounded number of times. */
    data object SystemCancelled : BiometricResult
    data object UsePin : BiometricResult
    data object LockedOut : BiometricResult
    data class Failed(val messageRes: Int) : BiometricResult
}

object BiometricHelper {

    fun availability(context: Context): BiometricAvailability {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return BiometricAvailability.UNSUPPORTED_ANDROID
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val manager = context.getSystemService(BiometricManager::class.java)
                ?: return BiometricAvailability.UNAVAILABLE
            // canAuthenticate(authenticators) exists only on API 30+;
            // API 29 has the no-arg form. Calling the wrong one would
            // crash on Android 10, so the guard matters.
            val result = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                manager.canAuthenticate(
                    BiometricManager.Authenticators.BIOMETRIC_WEAK
                )
            } else {
                @Suppress("DEPRECATION")
                manager.canAuthenticate()
            }
            return when (result) {
                BiometricManager.BIOMETRIC_SUCCESS ->
                    BiometricAvailability.AVAILABLE
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ->
                    BiometricAvailability.NO_HARDWARE
                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED ->
                    BiometricAvailability.NONE_ENROLLED
                else -> BiometricAvailability.UNAVAILABLE
            }
        }
        // Android 9: no BiometricManager, fall back to the feature flag.
        val hasFingerprint = context.packageManager.hasSystemFeature(
            PackageManager.FEATURE_FINGERPRINT
        )
        return if (hasFingerprint) {
            BiometricAvailability.AVAILABLE
        } else {
            BiometricAvailability.NO_HARDWARE
        }
    }

    fun availabilityMessageRes(availability: BiometricAvailability): Int =
        when (availability) {
            BiometricAvailability.AVAILABLE -> R.string.biometric_available
            BiometricAvailability.NO_HARDWARE -> R.string.biometric_no_hardware
            BiometricAvailability.NONE_ENROLLED ->
                R.string.biometric_none_enrolled
            BiometricAvailability.UNAVAILABLE -> R.string.biometric_unavailable
            BiometricAvailability.UNSUPPORTED_ANDROID ->
                R.string.biometric_unsupported_android
        }

    /**
     * Shows the system prompt. [allowDeviceCredential] lets the phone's
     * own PIN/pattern/password unlock as well; otherwise the negative
     * button returns to the app PIN.
     */
    fun authenticate(
        activity: Activity,
        allowDeviceCredential: Boolean,
        onResult: (BiometricResult) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onResult(BiometricResult.Failed(R.string.biometric_unsupported_android))
            return
        }
        authenticateApi28(activity, allowDeviceCredential, onResult)
    }

    @RequiresApi(Build.VERSION_CODES.P)
    private fun authenticateApi28(
        activity: Activity,
        allowDeviceCredential: Boolean,
        onResult: (BiometricResult) -> Unit
    ) {
        val executor = Executor { command -> activity.runOnUiThread(command) }
        val prompt = BiometricPrompt.Builder(activity)
            .setTitle(activity.getString(R.string.unlock_hisabnest))
            .setSubtitle(activity.getString(R.string.biometric_subtitle))
            .apply {
                when {
                    allowDeviceCredential &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.R -> {
                        setAllowedAuthenticators(
                            BiometricManager.Authenticators.BIOMETRIC_WEAK or
                                BiometricManager.Authenticators.DEVICE_CREDENTIAL
                        )
                    }
                    allowDeviceCredential &&
                        Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q -> {
                        @Suppress("DEPRECATION")
                        setDeviceCredentialAllowed(true)
                    }
                    else -> {
                        setNegativeButton(
                            activity.getString(R.string.use_pin),
                            executor
                        ) { _, _ -> onResult(BiometricResult.UsePin) }
                    }
                }
            }
            .build()

        prompt.authenticate(
            CancellationSignal(),
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(
                    result: BiometricPrompt.AuthenticationResult?
                ) {
                    onResult(BiometricResult.Success)
                }

                override fun onAuthenticationFailed() {
                    // One bad read; the system prompt stays open and the
                    // user can try again or fall back to the PIN.
                    onResult(BiometricResult.Failed(R.string.biometric_failed))
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence?
                ) {
                    onResult(
                        when (errorCode) {
                            BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED ->
                                BiometricResult.Cancelled
                            BiometricPrompt.BIOMETRIC_ERROR_CANCELED ->
                                BiometricResult.SystemCancelled
                            // 13 = negative button; the platform class
                            // has no named constant for it.
                            13 -> BiometricResult.UsePin
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT,
                            BiometricPrompt.BIOMETRIC_ERROR_LOCKOUT_PERMANENT ->
                                BiometricResult.LockedOut
                            BiometricPrompt.BIOMETRIC_ERROR_NO_BIOMETRICS ->
                                BiometricResult.Failed(
                                    R.string.biometric_none_enrolled
                                )
                            BiometricPrompt.BIOMETRIC_ERROR_HW_NOT_PRESENT ->
                                BiometricResult.Failed(
                                    R.string.biometric_no_hardware
                                )
                            BiometricPrompt.BIOMETRIC_ERROR_HW_UNAVAILABLE ->
                                BiometricResult.Failed(
                                    R.string.biometric_unavailable
                                )
                            BiometricPrompt.BIOMETRIC_ERROR_NO_DEVICE_CREDENTIAL ->
                                BiometricResult.Failed(
                                    R.string.biometric_no_device_credential
                                )
                            else -> BiometricResult.Failed(
                                R.string.biometric_failed
                            )
                        }
                    )
                }
            }
        )
    }
}
