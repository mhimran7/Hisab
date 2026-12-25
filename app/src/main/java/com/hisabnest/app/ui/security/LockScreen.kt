package com.hisabnest.app.ui.security

import android.app.Activity
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.hisabnest.app.R
import com.hisabnest.app.domain.LockoutPolicy
import com.hisabnest.app.security.BiometricAvailability
import com.hisabnest.app.security.BiometricHelper
import com.hisabnest.app.security.BiometricResult
import com.hisabnest.app.ui.theme.emeraldAura
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen lock overlay (kit 5.21, Part 10 lock screen in the shared
 * design language). Opaque, so nothing underneath shows in recents or
 * to TalkBack. The PIN always works after any lockout wait, and
 * biometric failure always falls back to the PIN.
 */
@Composable
fun LockScreen(
    profileName: String = "",
    pinLength: Int,
    biometricEnabled: Boolean,
    deviceCredentialEnabled: Boolean,
    lockoutUntil: Long,
    onVerifyPin: (String) -> Boolean,
    onUnlocked: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    var entered by remember { mutableStateOf("") }
    var message by remember { mutableStateOf<String?>(null) }
    // Wrong-PIN feedback: red shaking dots held briefly, then cleared.
    var pinError by remember { mutableStateOf(false) }
    var shakeKey by remember { mutableIntStateOf(0) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var biometricTried by remember { mutableStateOf(false) }
    var biometricShowing by remember { mutableStateOf(false) }

    val lockoutRemaining = LockoutPolicy.remainingMillis(lockoutUntil, now)
    val lockedOut = lockoutRemaining > 0L

    LaunchedEffect(lockoutUntil) {
        while (LockoutPolicy.isLockedOut(
                lockoutUntil, System.currentTimeMillis()
            )
        ) {
            now = System.currentTimeMillis()
            delay(500L)
        }
        now = System.currentTimeMillis()
    }

    LaunchedEffect(pinError) {
        if (pinError) {
            delay(700L)
            entered = ""
            pinError = false
        }
    }

    val wrongPinMessage = stringResource(R.string.pin_wrong)
    val biometricLockedOutMessage =
        stringResource(R.string.biometric_locked_out)

    fun startBiometric(autoRetriesLeft: Int = 0) {
        if (biometricShowing) return
        val activity = context as? Activity ?: return
        when (val availability = BiometricHelper.availability(context)) {
            BiometricAvailability.AVAILABLE -> {
                biometricShowing = true
                BiometricHelper.authenticate(
                    activity = activity,
                    allowDeviceCredential = deviceCredentialEnabled
                ) { result ->
                    // A single failed read keeps the system prompt open;
                    // every other result closes it and PIN is the fallback.
                    if (result !is BiometricResult.Failed) {
                        biometricShowing = false
                    }
                    when (result) {
                        BiometricResult.Success -> onUnlocked()
                        BiometricResult.Cancelled,
                        BiometricResult.UsePin -> Unit
                        BiometricResult.SystemCancelled -> {
                            // Not a user choice: the system killed the
                            // prompt (seen on MIUI when it launches
                            // before the window is focused). Retry the
                            // auto-prompt a bounded number of times;
                            // after that PIN / fingerprint key remain.
                            if (autoRetriesLeft > 0) {
                                scope.launch {
                                    delay(700L)
                                    startBiometric(autoRetriesLeft - 1)
                                }
                            }
                        }
                        BiometricResult.LockedOut ->
                            message = biometricLockedOutMessage
                        is BiometricResult.Failed ->
                            message = context.getString(result.messageRes)
                    }
                }
            }
            else -> {
                message = context.getString(
                    BiometricHelper.availabilityMessageRes(availability)
                )
            }
        }
    }

    // Auto-prompt biometric once when the lock appears; the
    // fingerprint key on the pad can retry it. PIN entry stays
    // available throughout. Wait until the activity is RESUMED and
    // the window has had a moment to gain focus first: launching
    // during the startup-gate transition gets silently cancelled by
    // the system on some OEMs (MIUI), which looked like "fingerprint
    // only works when I tap the icon".
    LaunchedEffect(biometricEnabled) {
        if (biometricEnabled && !biometricTried) {
            biometricTried = true
            while (lifecycleOwner.lifecycle.currentState !=
                Lifecycle.State.RESUMED
            ) {
                delay(100L)
            }
            delay(450L)
            startBiometric(autoRetriesLeft = 2)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .emeraldAura()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { },
        contentAlignment = Alignment.Center
    ) {
        Column(
            // Scrollable so landscape / large-font heights never clip
            // the keypad; width capped so it stays centred on tablets.
            modifier = Modifier
                .widthIn(max = 480.dp)
                .fillMaxWidth()
                // Lock is outside the NavHost screen() wrapper:
                // inset by both bars so the keypad / forgot note
                // never sit under the navigation buttons on
                // short or landscape windows.
                .statusBarsPadding()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 32.dp, vertical = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            // No card/border around the lock content: the brand,
            // greeting and PIN groups sit directly on the aura
            // background, separated by spacing and type hierarchy
            // so they do not read as one merged block.
            Image(
                painter = painterResource(R.drawable.app_logo),
                contentDescription = null,
                modifier = Modifier
                    .size(72.dp)
                    .clip(RoundedCornerShape(20.dp))
            )
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.app_name),
                fontSize = 22.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 0.4.sp,
                color = MaterialTheme.colorScheme.primary,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(36.dp))
            Text(
                text = if (profileName.isBlank()) {
                    stringResource(R.string.welcome_back)
                } else {
                    stringResource(
                        R.string.welcome_back_name, profileName.trim()
                    )
                },
                fontSize = 28.sp,
                lineHeight = 34.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = stringResource(R.string.enter_pin),
                fontSize = 15.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(28.dp))
            PinDots(
                entered = entered.length,
                length = pinLength,
                error = pinError,
                shakeKey = shakeKey
            )
            PinMessage(
                text = when {
                    lockedOut -> stringResource(
                        R.string.pin_lockout_wait,
                        formatWait(lockoutRemaining)
                    )
                    else -> message
                }
            )
            PinKeypad(
                enabled = !lockedOut && !pinError,
                onDigit = { digit ->
                    if (!pinError && entered.length < pinLength) {
                        message = null
                        entered += digit
                        if (entered.length == pinLength) {
                            val pin = entered
                            if (onVerifyPin(pin)) {
                                entered = ""
                                onUnlocked()
                            } else {
                                // Keep the full dots on screen in red,
                                // shaking, with the message; the effect
                                // above clears them after a short delay.
                                // If this attempt triggered lockout, the
                                // countdown message takes over as before.
                                pinError = true
                                shakeKey++
                                message = wrongPinMessage
                                now = System.currentTimeMillis()
                            }
                        }
                    }
                },
                onBackspace = {
                    if (!pinError && entered.isNotEmpty()) {
                        entered = entered.dropLast(1)
                    }
                },
                onBiometric = if (biometricEnabled) {
                    { startBiometric() }
                } else {
                    null
                }
            )
            Spacer(Modifier.height(28.dp))
            Text(
                text = stringResource(R.string.lock_forgot_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun formatWait(millis: Long): String {
    val totalSeconds = (millis + 999L) / 1000L
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return if (minutes > 0) {
        "%d:%02d".format(minutes, seconds)
    } else {
        "${seconds}s"
    }
}
