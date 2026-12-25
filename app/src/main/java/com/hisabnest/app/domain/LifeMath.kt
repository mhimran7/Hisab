package com.hisabnest.app.domain

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * M10 pure math (kit 5.11-5.14): consumables, investments, shopping,
 * invoices and hand-drawn barcodes.
 *
 * Exact decimal handling (documented decision): money is always Long
 * minor units. Quantities are scaled integers, never Double:
 *  - consumable / shopping / invoice / order quantity: milli-units
 *    (1000 = 1 cup / piece / litre / item), so 2.5 L = 2500.
 *  - investment holding quantity: micro-units (1_000_000 = 1 share or
 *    coin), so 0.001 BTC = 1000.
 * Prices are minor units per whole unit. Every multiplication rounds
 * half-up exactly once, at the line/total level, via BigDecimal so
 * large quantity x price products cannot overflow Long.
 */
object ScaledDecimal {
    const val MILLI_DIGITS = 3
    const val MICRO_DIGITS = 6

    private val banglaDigits = "০১২৩৪৫৬৭৮৯"

    /**
     * Parses a typed decimal ("2.5", "1,200", Bangla digits) into a
     * scaled Long with [scaleDigits] fractional digits, rounding
     * half-up beyond the scale. Null when invalid or out of range.
     */
    fun parse(text: String, scaleDigits: Int): Long? {
        var cleaned = text.trim()
        if (cleaned.isEmpty()) return null
        cleaned = cleaned.map { ch ->
            val index = banglaDigits.indexOf(ch)
            if (index >= 0) '0' + index else ch
        }.joinToString("")
        cleaned = cleaned.replace(",", "").replace(" ", "")
        if (cleaned.count { it == '.' } > 1) return null
        val body = cleaned.removePrefix("+").removePrefix("-")
        if (body.isEmpty() || body.any { !it.isDigit() && it != '.' }) {
            return null
        }
        if (body.none { it.isDigit() }) return null
        return runCatching {
            BigDecimal(cleaned)
                .setScale(scaleDigits, RoundingMode.HALF_UP)
                .movePointRight(scaleDigits)
                .longValueExact()
        }.getOrNull()
    }

    /** Formats a scaled Long back to a plain decimal, trimming zeros. */
    fun format(scaled: Long, scaleDigits: Int): String {
        val decimal = BigDecimal.valueOf(scaled, scaleDigits)
            .stripTrailingZeros()
        return decimal.toPlainString()
    }

    /**
     * round(quantityScaled * priceMinor / 10^scaleDigits), half-up.
     * This is the one rounding step for every line total.
     */
    fun amountMinor(
        quantityScaled: Long,
        scaleDigits: Int,
        priceMinor: Long
    ): Long {
        val product = BigDecimal.valueOf(quantityScaled)
            .multiply(BigDecimal.valueOf(priceMinor))
        return product
            .divide(
                BigDecimal.TEN.pow(scaleDigits),
                0,
                RoundingMode.HALF_UP
            )
            .longValueExact()
    }
}

/** Consumables (kit 4.4 / 5.12). Quantities are milli-units. */
object ConsumableMath {

    fun logTotalMinor(quantityMilli: Long, unitPriceMinor: Long): Long =
        ScaledDecimal.amountMinor(
            quantityMilli, ScaledDecimal.MILLI_DIGITS, unitPriceMinor
        )

    /** Percent of a quantity limit used; null when no limit is set. */
    fun limitPercent(usedMilli: Long, limitMilli: Long?): Double? {
        if (limitMilli == null || limitMilli <= 0L) return null
        return usedMilli.toDouble() / limitMilli.toDouble() * 100.0
    }

    fun isOverLimit(usedMilli: Long, limitMilli: Long?): Boolean =
        limitMilli != null && limitMilli > 0L && usedMilli > limitMilli

    /** Warning band: at or above 80% of the limit but not over it. */
    fun isNearLimit(usedMilli: Long, limitMilli: Long?): Boolean {
        val percent = limitPercent(usedMilli, limitMilli) ?: return false
        return percent >= 80.0 && !isOverLimit(usedMilli, limitMilli)
    }

    /**
     * Whole calendar days since the last cigarette log day, by epoch
     * day so DST and time-of-day cannot skew it. Logged today = 0,
     * yesterday = 1. Null when never logged.
     */
    fun daysSinceLast(lastLogEpochDay: Long?, todayEpochDay: Long): Long? {
        if (lastLogEpochDay == null) return null
        return (todayEpochDay - lastLogEpochDay).coerceAtLeast(0L)
    }
}

/** Investments (kit 5.11). Tracking only; quantities are micro-units. */
object InvestmentMath {

    fun holdingValueMinor(quantityMicro: Long, priceMinor: Long): Long =
        ScaledDecimal.amountMinor(
            quantityMicro, ScaledDecimal.MICRO_DIGITS, priceMinor
        )

    /** Current price falls back to average cost when never updated. */
    fun effectivePriceMinor(avgCostMinor: Long, lastPriceMinor: Long?): Long =
        lastPriceMinor ?: avgCostMinor

    data class HoldingFigures(
        val valueMinor: Long,
        val costMinor: Long,
        val profitMinor: Long,
        /** Null when cost is zero (percent would be meaningless). */
        val profitPercent: Double?
    )

    fun holdingFigures(
        quantityMicro: Long,
        avgCostMinor: Long,
        lastPriceMinor: Long?
    ): HoldingFigures {
        val cost = holdingValueMinor(quantityMicro, avgCostMinor)
        val value = holdingValueMinor(
            quantityMicro,
            effectivePriceMinor(avgCostMinor, lastPriceMinor)
        )
        return HoldingFigures(
            valueMinor = value,
            costMinor = cost,
            profitMinor = value - cost,
            profitPercent = if (cost == 0L) {
                null
            } else {
                (value - cost).toDouble() / cost.toDouble() * 100.0
            }
        )
    }

    data class AccountFigures(
        val holdingsValueMinor: Long,
        val costMinor: Long,
        val cashMinor: Long,
        val totalValueMinor: Long,
        val profitMinor: Long,
        val profitPercent: Double?
    )

    fun accountFigures(
        holdings: List<HoldingFigures>,
        cashMinor: Long
    ): AccountFigures {
        val value = holdings.sumOf { it.valueMinor }
        val cost = holdings.sumOf { it.costMinor }
        return AccountFigures(
            holdingsValueMinor = value,
            costMinor = cost,
            cashMinor = cashMinor,
            totalValueMinor = value + cashMinor,
            profitMinor = value - cost,
            profitPercent = if (cost == 0L) {
                null
            } else {
                (value - cost).toDouble() / cost.toDouble() * 100.0
            }
        )
    }

    /**
     * Allocation shares in permille (parts per 1000) for the donut,
     * in input order. All zeros when the total is not positive.
     */
    fun allocationPermille(valuesMinor: List<Long>): List<Int> {
        val total = valuesMinor.sum()
        if (total <= 0L) return valuesMinor.map { 0 }
        return valuesMinor.map { value ->
            if (value <= 0L) {
                0
            } else {
                (BigDecimal.valueOf(value)
                    .multiply(BigDecimal.valueOf(1000L))
                    .divide(
                        BigDecimal.valueOf(total),
                        0,
                        RoundingMode.HALF_UP
                    )
                    .toInt())
            }
        }
    }
}

/** Shopping lists (kit 5.13). Quantities are milli-units. */
object ShoppingMath {

    fun itemEstimateMinor(quantityMilli: Long, estPriceMinor: Long): Long =
        ScaledDecimal.amountMinor(
            quantityMilli, ScaledDecimal.MILLI_DIGITS, estPriceMinor
        )

    data class Totals(
        val allMinor: Long,
        val checkedMinor: Long,
        val uncheckedMinor: Long,
        val checkedCount: Int,
        val totalCount: Int
    )

    /** items: (quantityMilli, estPriceMinor, checked) triples. */
    fun totals(items: List<Triple<Long, Long, Boolean>>): Totals {
        var all = 0L
        var checked = 0L
        var checkedCount = 0
        for ((quantityMilli, estPriceMinor, isChecked) in items) {
            val estimate = itemEstimateMinor(quantityMilli, estPriceMinor)
            all += estimate
            if (isChecked) {
                checked += estimate
                checkedCount++
            }
        }
        return Totals(
            allMinor = all,
            checkedMinor = checked,
            uncheckedMinor = all - checked,
            checkedCount = checkedCount,
            totalCount = items.size
        )
    }
}

/**
 * Invoices and orders (kit 5.13). Quantities are milli-units, rates
 * are minor units per whole unit, tax is percent x100 (1500 = 15%).
 * Order of operations, documented: line totals (each rounded
 * half-up) -> subtotal -> minus discount (clamped to subtotal) ->
 * tax on the discounted amount (rounded half-up) -> grand total.
 */
object InvoiceMath {

    fun lineTotalMinor(quantityMilli: Long, rateMinor: Long): Long =
        ScaledDecimal.amountMinor(
            quantityMilli, ScaledDecimal.MILLI_DIGITS, rateMinor
        )

    data class Totals(
        val subtotalMinor: Long,
        val discountMinor: Long,
        val taxableMinor: Long,
        val taxMinor: Long,
        val totalMinor: Long,
        val paidMinor: Long,
        val balanceMinor: Long
    )

    /** lines: (quantityMilli, rateMinor) pairs. */
    fun totals(
        lines: List<Pair<Long, Long>>,
        taxPercentX100: Int,
        discountMinor: Long,
        paidMinor: Long
    ): Totals {
        val subtotal = lines.sumOf { (quantityMilli, rateMinor) ->
            lineTotalMinor(quantityMilli, rateMinor)
        }
        val discount = discountMinor.coerceIn(0L, subtotal.coerceAtLeast(0L))
        val taxable = subtotal - discount
        val tax = if (taxPercentX100 <= 0 || taxable <= 0L) {
            0L
        } else {
            BigDecimal.valueOf(taxable)
                .multiply(BigDecimal.valueOf(taxPercentX100.toLong()))
                .divide(BigDecimal.valueOf(10_000L), 0, RoundingMode.HALF_UP)
                .longValueExact()
        }
        val total = taxable + tax
        val paid = paidMinor.coerceAtLeast(0L)
        return Totals(
            subtotalMinor = subtotal,
            discountMinor = discount,
            taxableMinor = taxable,
            taxMinor = tax,
            totalMinor = total,
            paidMinor = paid,
            balanceMinor = (total - paid).coerceAtLeast(0L)
        )
    }

    /**
     * Display status derived from the stored status and payments:
     * DRAFT, SENT, PARTIAL, PAID, OVERDUE, CANCELLED.
     */
    fun displayStatus(
        storedStatus: String,
        totalMinor: Long,
        paidMinor: Long,
        dueDateMillis: Long?,
        nowMillis: Long
    ): String = when {
        storedStatus == "CANCELLED" -> "CANCELLED"
        totalMinor > 0L && paidMinor >= totalMinor -> "PAID"
        paidMinor > 0L -> "PARTIAL"
        dueDateMillis != null && dueDateMillis < nowMillis &&
            storedStatus == "SENT" -> "OVERDUE"
        else -> storedStatus
    }
}

/**
 * Hand-drawn barcodes (kit 5.13): Code 128 (subsets B and C) and
 * EAN-13, encoded as module strings of '1' (bar) and '0' (space)
 * without quiet zones; the UI adds quiet zones when drawing.
 * QR/other formats render via ZXing and scanning uses CameraX +
 * bundled ML Kit (see LoyaltyScanScreen); these two formats keep
 * this hand-drawn renderer unchanged.
 */
object BarcodeMath {

    // Code 128 bar/space width patterns for values 0..106.
    // Each symbol is 11 modules; the stop symbol (106) is 13.
    private val code128Widths = listOf(
        "212222", "222122", "222221", "121223", "121322", "131222",
        "122213", "122312", "132212", "221213", "221312", "231212",
        "112232", "122132", "122231", "113222", "123122", "123221",
        "223211", "221132", "221231", "213212", "223112", "312131",
        "311222", "321122", "321221", "312212", "322112", "322211",
        "212123", "212321", "232121", "111323", "131123", "131321",
        "112313", "132113", "132311", "211313", "231113", "231311",
        "112133", "112331", "132131", "113123", "113321", "133121",
        "313121", "211331", "231131", "213113", "213311", "213131",
        "311123", "311321", "331121", "312113", "312311", "332111",
        "314111", "221411", "431111", "111224", "111422", "121124",
        "121421", "141122", "141221", "112214", "112412", "122114",
        "122411", "142112", "142211", "241211", "221114", "413111",
        "241112", "134111", "111242", "121142", "121241", "114212",
        "124112", "124211", "411212", "421112", "421211", "212141",
        "214121", "412121", "111143", "111341", "131141", "114113",
        "114311", "411113", "411311", "113141", "114131", "311141",
        "411131", "211412", "211214", "211232", "2331112"
    )

    private const val CODE128_START_B = 104
    private const val CODE128_START_C = 105
    private const val CODE128_STOP = 106

    /** Symbol values (start, data, checksum, stop) or null if invalid. */
    fun code128Symbols(value: String): List<Int>? {
        if (value.isEmpty()) return null
        val symbols = mutableListOf<Int>()
        if (value.all { it.isDigit() } && value.length % 2 == 0) {
            // Subset C packs two digits per symbol.
            symbols += CODE128_START_C
            var index = 0
            while (index < value.length) {
                symbols += value.substring(index, index + 2).toInt()
                index += 2
            }
        } else {
            if (value.any { it.code !in 32..126 }) return null
            symbols += CODE128_START_B
            for (ch in value) symbols += ch.code - 32
        }
        var checksum = symbols.first()
        for (position in 1 until symbols.size) {
            checksum += position * symbols[position]
        }
        symbols += checksum % 103
        symbols += CODE128_STOP
        return symbols
    }

    fun code128Modules(value: String): String? {
        val symbols = code128Symbols(value) ?: return null
        val builder = StringBuilder()
        for (symbol in symbols) {
            val widths = code128Widths[symbol]
            var bar = true
            for (digit in widths) {
                repeat(digit - '0') { builder.append(if (bar) '1' else '0') }
                bar = !bar
            }
        }
        return builder.toString()
    }

    /** EAN-13 check digit for the first 12 digits, or null. */
    fun ean13CheckDigit(firstTwelve: String): Int? {
        if (firstTwelve.length != 12 || !firstTwelve.all { it.isDigit() }) {
            return null
        }
        var sum = 0
        for (index in firstTwelve.indices) {
            val digit = firstTwelve[index] - '0'
            // 1-based odd positions weigh 1, even positions weigh 3.
            sum += if (index % 2 == 0) digit else digit * 3
        }
        return (10 - sum % 10) % 10
    }

    fun isValidEan13(value: String): Boolean {
        if (value.length != 13 || !value.all { it.isDigit() }) return false
        return ean13CheckDigit(value.substring(0, 12)) == value[12] - '0'
    }

    /** Accepts 12 digits (check digit appended) or a valid 13. */
    fun normalizeEan13(value: String): String? {
        val digits = value.filter { it.isDigit() }
        return when {
            digits.length == 12 ->
                ean13CheckDigit(digits)?.let { digits + it }
            digits.length == 13 && isValidEan13(digits) -> digits
            else -> null
        }
    }

    private val eanL = listOf(
        "0001101", "0011001", "0010011", "0111101", "0100011",
        "0110001", "0101111", "0111011", "0110111", "0001011"
    )
    private val eanG = listOf(
        "0100111", "0110011", "0011011", "0100001", "0011101",
        "0111001", "0000101", "0010001", "0001001", "0010111"
    )
    private val eanR = listOf(
        "1110010", "1100110", "1101100", "1000010", "1011100",
        "1001110", "1010000", "1000100", "1001000", "1110100"
    )
    private val eanParity = listOf(
        "LLLLLL", "LLGLGG", "LLGGLG", "LLGGGL", "LGLLGG",
        "LGGLLG", "LGGGLL", "LGLGLG", "LGLGGL", "LGGLGL"
    )

    /** 95-module EAN-13 pattern for a valid 13-digit value. */
    fun ean13Modules(value: String): String? {
        if (!isValidEan13(value)) return null
        val builder = StringBuilder()
        builder.append("101")
        val parity = eanParity[value[0] - '0']
        for (index in 1..6) {
            val digit = value[index] - '0'
            builder.append(
                if (parity[index - 1] == 'L') eanL[digit] else eanG[digit]
            )
        }
        builder.append("01010")
        for (index in 7..12) {
            builder.append(eanR[value[index] - '0'])
        }
        builder.append("101")
        return builder.toString()
    }
}
