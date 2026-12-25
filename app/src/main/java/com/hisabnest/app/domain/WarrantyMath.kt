package com.hisabnest.app.domain

import java.util.Calendar
import java.util.TimeZone

enum class WarrantyStatus { ACTIVE, EXPIRING_SOON, EXPIRED }

/**
 * Warranty expiry math. Purchase date is stored as epoch millis;
 * expiry is the same calendar day [months] later (Calendar clamps
 * month-end, e.g. 31 Jan + 1 month = 28/29 Feb). Days-left and
 * status are computed on calendar days, not raw millis, so the
 * time of day never flips the result.
 */
object WarrantyMath {

    const val EXPIRING_SOON_DAYS = 30

    /** Reminder offsets (days before expiry) used by the scheduler. */
    val REMINDER_OFFSETS_DAYS = listOf(30, 7, 0)

    fun expiryDate(
        purchaseMillis: Long,
        warrantyMonths: Int,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = purchaseMillis
        cal.add(Calendar.MONTH, warrantyMonths.coerceAtLeast(0))
        return cal.timeInMillis
    }

    /** Whole calendar days from [nowMillis]'s day to expiry day. */
    fun daysLeft(
        expiryMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val expiryDay = startOfDay(expiryMillis, timeZone)
        val today = startOfDay(nowMillis, timeZone)
        // Round instead of truncate so DST-shortened/lengthened
        // days still count as exactly one day.
        return Math.round((expiryDay - today) / 86_400_000.0)
    }

    fun status(
        expiryMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WarrantyStatus {
        val left = daysLeft(expiryMillis, nowMillis, timeZone)
        return when {
            left < 0 -> WarrantyStatus.EXPIRED
            left <= EXPIRING_SOON_DAYS -> WarrantyStatus.EXPIRING_SOON
            else -> WarrantyStatus.ACTIVE
        }
    }

    /**
     * Percent of the warranty period still remaining, 0..100, for
     * progress bars: 100 on the purchase day, 0 on/after expiry.
     * A zero-length period (0 months) is 0 once bought.
     */
    fun remainingPercent(
        purchaseMillis: Long,
        expiryMillis: Long,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Double {
        val totalDays = daysLeft(expiryMillis, purchaseMillis, timeZone)
        if (totalDays <= 0L) return 0.0
        val left = daysLeft(expiryMillis, nowMillis, timeZone)
        return (left.toDouble() / totalDays.toDouble() * 100.0)
            .coerceIn(0.0, 100.0)
    }

    fun startOfDay(millis: Long, timeZone: TimeZone): Long {
        val cal = Calendar.getInstance(timeZone)
        cal.timeInMillis = millis
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal.timeInMillis
    }

    // ---- Smart warranty helpers (pure, unit-tested) ----

    /** Offsets the user may pick for expiry reminders (days before). */
    val ALLOWED_REMINDER_OFFSETS_DAYS = listOf(90, 60, 30, 14, 7, 3, 1, 0)

    /**
     * Parses a stored "90,30,7,0" offset list. Unknown values are
     * dropped, duplicates removed, result sorted largest first.
     * Blank/invalid input falls back to the classic 30/7/0 so an
     * upgrade or a damaged preference can never silence reminders;
     * turning reminders off is the per-warranty toggle's job.
     */
    fun parseReminderOffsets(raw: String?): List<Int> {
        val parsed = raw.orEmpty().split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in ALLOWED_REMINDER_OFFSETS_DAYS }
            .distinct()
            .sortedDescending()
        return parsed.ifEmpty { REMINDER_OFFSETS_DAYS }
    }

    fun formatReminderOffsets(offsets: List<Int>): String =
        offsets.filter { it in ALLOWED_REMINDER_OFFSETS_DAYS }
            .distinct().sortedDescending()
            .ifEmpty { REMINDER_OFFSETS_DAYS }
            .joinToString(",")

    /**
     * Receipt dates from the AI parser are UTC-midnight epoch millis
     * for a calendar date. Re-anchor that calendar date at local noon
     * so the purchase day never shifts in timezones behind UTC and
     * expiry math stays on the intended day.
     */
    fun normalizeReceiptDate(
        utcMidnightMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val utc = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        utc.timeInMillis = utcMidnightMillis
        val local = Calendar.getInstance(timeZone)
        local.clear()
        local.set(
            utc.get(Calendar.YEAR),
            utc.get(Calendar.MONTH),
            utc.get(Calendar.DAY_OF_MONTH),
            12, 0, 0
        )
        return local.timeInMillis
    }

    /**
     * Lowercase alphanumeric-only key for duplicate/match checks.
     * Combining marks are kept: Bangla vowel signs are marks, not
     * letters, and dropping them would make different Bangla
     * product/shop names collapse onto the same key.
     */
    fun normalizeKey(text: String): String =
        text.lowercase().filter {
            it.isLetterOrDigit() ||
                it.category == CharCategory.NON_SPACING_MARK ||
                it.category == CharCategory.COMBINING_SPACING_MARK
        }

    /**
     * True when two warranties look like the same purchase entered
     * twice: same product plus same serial, or same product plus
     * same shop bought the same calendar day, or same serial plus
     * same shop. Blank serial/shop never counts as a match.
     */
    fun isLikelyDuplicate(
        productA: String, serialA: String, shopA: String, purchaseA: Long,
        productB: String, serialB: String, shopB: String, purchaseB: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val sameProduct = normalizeKey(productA).isNotEmpty() &&
            normalizeKey(productA) == normalizeKey(productB)
        val sameSerial = normalizeKey(serialA).isNotEmpty() &&
            normalizeKey(serialA) == normalizeKey(serialB)
        val sameShop = normalizeKey(shopA).isNotEmpty() &&
            normalizeKey(shopA) == normalizeKey(shopB)
        val sameDay = startOfDay(purchaseA, timeZone) ==
            startOfDay(purchaseB, timeZone)
        return (sameProduct && sameSerial) ||
            (sameProduct && sameShop && sameDay) ||
            (sameSerial && sameShop)
    }

    /** One receipt line as the smart filler needs it. */
    data class ReceiptLine(val name: String, val priceMinor: Long?)

    /** Fields suggested from a scanned receipt; user confirms/edits. */
    data class WarrantySuggestion(
        val productName: String?,
        val shopName: String?,
        val purchaseDateMillis: Long?,
        val priceMinor: Long?,
        val currency: String?
    )

    /**
     * Builds a warranty suggestion from parsed receipt data. The
     * product is the most expensive line (the item worth a warranty),
     * its line price is preferred over the receipt total when other
     * items inflate the total; a single-item receipt uses the total
     * when the line has no price. Nothing is saved by this — the
     * editor only prefills fields for manual confirmation.
     */
    fun suggestionFromReceipt(
        merchant: String?,
        dateMillis: Long?,
        currency: String?,
        totalMinor: Long?,
        items: List<ReceiptLine>,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WarrantySuggestion {
        val named = items.filter { it.name.isNotBlank() }
        val main = named.maxByOrNull { it.priceMinor ?: -1L }
        val price = when {
            main?.priceMinor != null && named.size > 1 -> main.priceMinor
            totalMinor != null -> totalMinor
            else -> main?.priceMinor
        }
        return WarrantySuggestion(
            productName = main?.name?.trim()?.ifBlank { null },
            shopName = merchant?.trim()?.ifBlank { null },
            purchaseDateMillis = dateMillis?.let {
                normalizeReceiptDate(it, timeZone)
            },
            priceMinor = price?.takeIf { it > 0L },
            currency = currency?.uppercase()?.ifBlank { null }
        )
    }

    /** Minimal record facts for link auto-suggestion scoring. */
    data class RecordMatchInput(
        val recordId: String,
        val amountMinor: Long,
        val currency: String,
        val dateTime: Long,
        val note: String,
        val contactName: String? = null,
        val placeName: String? = null
    )

    data class RecordMatch(
        val recordId: String,
        val score: Int,
        val amountMatch: Boolean,
        val dateMatch: Boolean,
        val shopMatch: Boolean
    )

    /**
     * Scores expense records as the likely purchase behind a
     * warranty: exact amount (same currency) is strongest, then
     * purchase-day closeness, then shop/product words appearing in
     * the record note, contact or place. Only believable matches
     * (score >= 35) are returned, best first, at most [limit].
     */
    fun suggestRecords(
        priceMinor: Long?,
        currency: String,
        purchaseDate: Long,
        shopName: String,
        productName: String,
        records: List<RecordMatchInput>,
        limit: Int = 3,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<RecordMatch> {
        val shopKey = normalizeKey(shopName)
        val productKey = normalizeKey(productName)
        return records.map { record ->
            var score = 0
            var amountMatch = false
            var dateMatch = false
            var shopMatch = false
            if (priceMinor != null && priceMinor > 0L &&
                record.currency.equals(currency, ignoreCase = true)
            ) {
                when {
                    record.amountMinor == priceMinor -> {
                        score += 50; amountMatch = true
                    }
                    priceMinor >= 100L &&
                        kotlin.math.abs(record.amountMinor - priceMinor) *
                        100L <= priceMinor -> {
                        score += 25; amountMatch = true
                    }
                }
            }
            val dayGap = kotlin.math.abs(
                daysLeft(record.dateTime, purchaseDate, timeZone)
            )
            when {
                dayGap == 0L -> { score += 30; dateMatch = true }
                dayGap <= 7L -> { score += 15; dateMatch = true }
                dayGap <= 30L -> score += 5
            }
            val haystack = normalizeKey(
                listOfNotNull(
                    record.note, record.contactName, record.placeName
                ).joinToString(" ")
            )
            if (shopKey.length >= 3 && haystack.contains(shopKey)) {
                score += 30; shopMatch = true
            }
            if (productKey.length >= 4 && haystack.contains(productKey)) {
                score += 20
            }
            RecordMatch(record.recordId, score, amountMatch, dateMatch, shopMatch)
        }.filter { it.score >= 35 }
            .sortedByDescending { it.score }
            .take(limit)
    }

    /** Minimal warranty facts for the protected-value summary. */
    data class SummaryInput(
        val expiryMillis: Long,
        val priceMinor: Long?,
        val currency: String
    )

    data class WarrantySummary(
        val activeCount: Int,
        val expiringSoonCount: Int,
        val expiredCount: Int,
        /** Sum of prices still under warranty, per currency. */
        val protectedByCurrency: Map<String, Long>,
        /** Sum of prices expiring within [EXPIRING_SOON_DAYS] days. */
        val expiringByCurrency: Map<String, Long>
    )

    fun summarize(
        items: List<SummaryInput>,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): WarrantySummary {
        var active = 0
        var expiring = 0
        var expired = 0
        val protected = mutableMapOf<String, Long>()
        val expiringValue = mutableMapOf<String, Long>()
        for (item in items) {
            when (status(item.expiryMillis, nowMillis, timeZone)) {
                WarrantyStatus.ACTIVE -> {
                    active++
                    item.priceMinor?.let {
                        protected[item.currency] =
                            (protected[item.currency] ?: 0L) + it
                    }
                }
                WarrantyStatus.EXPIRING_SOON -> {
                    active++
                    expiring++
                    item.priceMinor?.let {
                        protected[item.currency] =
                            (protected[item.currency] ?: 0L) + it
                        expiringValue[item.currency] =
                            (expiringValue[item.currency] ?: 0L) + it
                    }
                }
                WarrantyStatus.EXPIRED -> expired++
            }
        }
        return WarrantySummary(
            active, expiring, expired, protected, expiringValue
        )
    }
}
