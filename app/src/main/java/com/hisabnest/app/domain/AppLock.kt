package com.hisabnest.app.domain

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * M7 app-lock logic (kit 5.21). Pure and unit-tested; storage lives in
 * SecureStore (Keystore-encrypted) and the UI in ui/security.
 *
 * A PIN is never stored or logged in plain form. Only a PBKDF2-HmacSHA256
 * hash with a random per-PIN salt is kept, and that record itself is
 * encrypted with the Android Keystore key before it touches disk.
 */
object PinHasher {

    const val ITERATIONS = 120_000
    private const val SALT_BYTES = 16
    private const val KEY_BITS = 256

    /** Serialized form: iterations:saltBase64:hashBase64 */
    fun createRecord(pin: String): String {
        require(pin.length == 4 || pin.length == 6) { "PIN must be 4 or 6 digits" }
        require(pin.all { it.isDigit() }) { "PIN must be digits only" }
        val salt = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }
        val hash = derive(pin, salt, ITERATIONS)
        val encoder = Base64.getEncoder()
        return listOf(
            ITERATIONS.toString(),
            encoder.encodeToString(salt),
            encoder.encodeToString(hash)
        ).joinToString(":")
    }

    fun verify(pin: String, record: String?): Boolean {
        if (record.isNullOrBlank() || pin.isEmpty()) return false
        val parts = record.split(":")
        if (parts.size != 3) return false
        val iterations = parts[0].toIntOrNull() ?: return false
        if (iterations <= 0) return false
        val decoder = Base64.getDecoder()
        val salt = runCatching { decoder.decode(parts[1]) }.getOrNull() ?: return false
        val expected = runCatching { decoder.decode(parts[2]) }.getOrNull() ?: return false
        val actual = derive(pin, salt, iterations)
        // Constant-time comparison so timing cannot leak the hash.
        return MessageDigest.isEqual(expected, actual)
    }

    private fun derive(pin: String, salt: ByteArray, iterations: Int): ByteArray {
        val spec = PBEKeySpec(pin.toCharArray(), salt, iterations, KEY_BITS)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }
}

/**
 * Exponential lockout after repeated wrong PINs (kit 5.21).
 * Attempts 1-4 are free (typing mistakes), then the wait doubles:
 * 30s, 1m, 2m, 4m, 8m, capped at 15 minutes. The correct PIN always
 * works once the wait is over, so the owner can never be locked out
 * permanently.
 */
object LockoutPolicy {

    const val FREE_ATTEMPTS = 4
    const val MAX_LOCKOUT_MILLIS = 15 * 60 * 1000L

    /** Wait imposed after [failedAttempts] consecutive failures. */
    fun lockoutMillis(failedAttempts: Int): Long {
        if (failedAttempts <= FREE_ATTEMPTS) return 0L
        val exponent = failedAttempts - FREE_ATTEMPTS - 1
        var wait = 30_000L
        repeat(exponent.coerceAtMost(10)) {
            wait = (wait * 2).coerceAtMost(MAX_LOCKOUT_MILLIS)
        }
        return wait.coerceAtMost(MAX_LOCKOUT_MILLIS)
    }

    fun remainingMillis(lockoutUntil: Long, now: Long): Long =
        (lockoutUntil - now).coerceAtLeast(0L)

    fun isLockedOut(lockoutUntil: Long, now: Long): Boolean =
        remainingMillis(lockoutUntil, now) > 0L
}

/** When returning from the background should demand the PIN again. */
object LockTimeoutPolicy {

    val CHOICES_SECONDS = listOf(0, 30, 60, 300)

    fun shouldLock(
        lockEnabled: Boolean,
        hasPin: Boolean,
        backgroundedAt: Long,
        now: Long,
        timeoutSeconds: Int
    ): Boolean {
        if (!lockEnabled || !hasPin) return false
        if (backgroundedAt <= 0L) return false
        if (timeoutSeconds <= 0) return true
        return now - backgroundedAt >= timeoutSeconds * 1000L
    }
}

/**
 * Onboarding is only for a genuinely fresh install. Anyone who already
 * has a wallet (every M1-M6 user who added one) skips it entirely, and
 * the app marks onboarding done for them so deleting wallets later can
 * never bring it back.
 */
object OnboardingPolicy {

    fun shouldShowOnboarding(onboardingDone: Boolean, walletCount: Int): Boolean =
        !onboardingDone && walletCount == 0

    fun shouldMarkDoneForExistingUser(
        onboardingDone: Boolean,
        walletCount: Int
    ): Boolean = !onboardingDone && walletCount > 0
}

/** Pure aggregation behind the balance widget (kit 5.20). */
object WidgetMath {

    data class WalletSlice(
        val currency: String,
        val balanceMinor: Long,
        val includeInTotal: Boolean,
        val hidden: Boolean
    )

    /**
     * Currency the widget totals in: the main currency when a visible
     * included wallet uses it, otherwise the first such wallet's
     * currency, otherwise the main currency itself.
     */
    fun widgetCurrency(wallets: List<WalletSlice>, mainCurrency: String): String {
        val included = wallets.filter { it.includeInTotal && !it.hidden }
        return when {
            included.any { it.currency == mainCurrency } -> mainCurrency
            included.isNotEmpty() -> included.first().currency
            else -> mainCurrency
        }
    }

    fun totalBalanceMinor(wallets: List<WalletSlice>, currency: String): Long =
        wallets
            .filter { it.includeInTotal && !it.hidden && it.currency == currency }
            .sumOf { it.balanceMinor }

    /** Expense total for [dayStartMillis, dayEndExclusiveMillis). */
    fun todaySpentMinor(
        expenses: List<Pair<Long, Long>>,
        dayStartMillis: Long,
        dayEndExclusiveMillis: Long
    ): Long = expenses
        .filter { (dateTime, _) -> dateTime in dayStartMillis until dayEndExclusiveMillis }
        .sumOf { (_, amountMinor) -> amountMinor }
}
