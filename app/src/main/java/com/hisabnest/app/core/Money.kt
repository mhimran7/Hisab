package com.hisabnest.app.core

import java.math.BigDecimal
import java.math.RoundingMode
import java.util.Locale

/** Minor units (paisa, cents, ...) as a distinct type so major/minor never mix. */
@JvmInline
value class Minor(val v: Long)

data class CurrencyInfo(
    val code: String,
    val symbol: String,
    val minorUnits: Int,
    val displayName: String
)

object Currencies {
    val all: List<CurrencyInfo> = listOf(
        CurrencyInfo("BDT", "৳", 2, "Bangladeshi taka"),
        CurrencyInfo("USD", "$", 2, "US dollar"),
        CurrencyInfo("EUR", "€", 2, "Euro"),
        CurrencyInfo("GBP", "£", 2, "British pound"),
        CurrencyInfo("INR", "₹", 2, "Indian rupee"),
        CurrencyInfo("PKR", "Rs ", 2, "Pakistani rupee"),
        CurrencyInfo("NPR", "Rs ", 2, "Nepalese rupee"),
        CurrencyInfo("LKR", "Rs ", 2, "Sri Lankan rupee"),
        CurrencyInfo("JPY", "¥", 0, "Japanese yen"),
        CurrencyInfo("CNY", "¥", 2, "Chinese yuan"),
        CurrencyInfo("KRW", "₩", 0, "South Korean won"),
        CurrencyInfo("AUD", "A$", 2, "Australian dollar"),
        CurrencyInfo("CAD", "C$", 2, "Canadian dollar"),
        CurrencyInfo("SGD", "S$", 2, "Singapore dollar"),
        CurrencyInfo("MYR", "RM ", 2, "Malaysian ringgit"),
        CurrencyInfo("THB", "฿", 2, "Thai baht"),
        CurrencyInfo("IDR", "Rp ", 2, "Indonesian rupiah"),
        CurrencyInfo("PHP", "₱", 2, "Philippine peso"),
        CurrencyInfo("VND", "₫", 0, "Vietnamese dong"),
        CurrencyInfo("AED", "د.إ ", 2, "UAE dirham"),
        CurrencyInfo("SAR", "ر.س ", 2, "Saudi riyal"),
        CurrencyInfo("QAR", "ر.ق ", 2, "Qatari riyal"),
        CurrencyInfo("KWD", "د.ك ", 3, "Kuwaiti dinar"),
        CurrencyInfo("OMR", "ر.ع. ", 3, "Omani rial"),
        CurrencyInfo("BHD", "د.ب ", 3, "Bahraini dinar"),
        CurrencyInfo("TRY", "₺", 2, "Turkish lira"),
        CurrencyInfo("RUB", "₽", 2, "Russian ruble"),
        CurrencyInfo("CHF", "CHF ", 2, "Swiss franc"),
        CurrencyInfo("SEK", "kr ", 2, "Swedish krona"),
        CurrencyInfo("NOK", "kr ", 2, "Norwegian krone"),
        CurrencyInfo("DKK", "kr ", 2, "Danish krone"),
        CurrencyInfo("PLN", "zł ", 2, "Polish zloty"),
        CurrencyInfo("ZAR", "R ", 2, "South African rand"),
        CurrencyInfo("NGN", "₦", 2, "Nigerian naira"),
        CurrencyInfo("KES", "KSh ", 2, "Kenyan shilling"),
        CurrencyInfo("EGP", "E£ ", 2, "Egyptian pound"),
        CurrencyInfo("BRL", "R$ ", 2, "Brazilian real"),
        CurrencyInfo("MXN", "Mex$ ", 2, "Mexican peso"),
        CurrencyInfo("ARS", "AR$ ", 2, "Argentine peso"),
        CurrencyInfo("CLP", "CL$ ", 0, "Chilean peso"),
        CurrencyInfo("COP", "CO$ ", 2, "Colombian peso"),
        CurrencyInfo("PEN", "S/ ", 2, "Peruvian sol"),
        CurrencyInfo("NZD", "NZ$ ", 2, "New Zealand dollar"),
        CurrencyInfo("HKD", "HK$ ", 2, "Hong Kong dollar"),
        CurrencyInfo("TWD", "NT$ ", 2, "Taiwan dollar"),
        CurrencyInfo("MMK", "K ", 2, "Myanmar kyat"),
        CurrencyInfo("KHR", "៛", 2, "Cambodian riel"),
        CurrencyInfo("AFN", "؋", 2, "Afghan afghani"),
        CurrencyInfo("ILS", "₪", 2, "Israeli shekel"),
        CurrencyInfo("GHS", "GH₵ ", 2, "Ghanaian cedi"),
        CurrencyInfo("UGX", "USh ", 0, "Ugandan shilling"),
        CurrencyInfo("TZS", "TSh ", 2, "Tanzanian shilling"),
        CurrencyInfo("ETB", "Br ", 2, "Ethiopian birr"),
        CurrencyInfo("MAD", "د.م. ", 2, "Moroccan dirham"),
        CurrencyInfo("TND", "د.ت ", 3, "Tunisian dinar"),
        CurrencyInfo("IQD", "ع.د ", 3, "Iraqi dinar"),
        CurrencyInfo("JOD", "د.ا ", 3, "Jordanian dinar")
    )

    private val byCode: Map<String, CurrencyInfo> = all.associateBy { it.code }

    fun of(code: String): CurrencyInfo {
        val normalized = code.trim().uppercase(Locale.ROOT)
        return byCode[normalized]
            ?: CurrencyInfo(normalized, "$normalized ", 2, normalized)
    }

    val BDT: CurrencyInfo = of("BDT")
}

/**
 * Money is always integer minor units plus an ISO currency code.
 * Float/Double are never used for money anywhere in the app.
 */
data class Money(
    val minor: Long,
    val currency: String = "BDT"
) {
    init {
        require(currency.length == 3) { "Currency must be a 3-letter ISO code" }
        require(minor != Long.MIN_VALUE) { "Amount is out of range" }
    }

    val info: CurrencyInfo get() = Currencies.of(currency)
    val isZero: Boolean get() = minor == 0L
    val isNegative: Boolean get() = minor < 0L

    operator fun plus(other: Money): Money {
        requireSameCurrency(other)
        return Money(Math.addExact(minor, other.minor), currency)
    }

    operator fun minus(other: Money): Money {
        requireSameCurrency(other)
        return Money(Math.subtractExact(minor, other.minor), currency)
    }

    operator fun unaryMinus(): Money = Money(-minor, currency)

    fun toMajor(): BigDecimal = BigDecimal.valueOf(minor, info.minorUnits)

    /**
     * Formats with the currency symbol and grouped digits.
     * [southAsianGrouping] gives 12,34,567 style grouping used in Bangladesh.
     */
    fun format(
        showSymbol: Boolean = true,
        fractionDigits: Int = info.minorUnits,
        southAsianGrouping: Boolean = false
    ): String {
        val scale = pow10(info.minorUnits)
        val absolute = if (minor < 0) -minor else minor
        val majorPart = absolute / scale
        val fractionPart = absolute % scale

        val grouped = groupDigits(majorPart.toString(), southAsianGrouping)
        val fractionText = when {
            fractionDigits <= 0 -> ""
            info.minorUnits == 0 -> "." + "0".repeat(fractionDigits)
            else -> {
                val raw = fractionPart.toString().padStart(info.minorUnits, '0')
                val adjusted = if (fractionDigits >= raw.length) {
                    raw.padEnd(fractionDigits, '0')
                } else {
                    raw.take(fractionDigits)
                }
                ".$adjusted"
            }
        }
        val sign = if (minor < 0) "-" else ""
        val symbol = if (showSymbol) info.symbol else ""
        return sign + symbol + grouped + fractionText
    }

    private fun requireSameCurrency(other: Money) {
        require(currency == other.currency) {
            "Cannot combine $currency with ${other.currency} without conversion"
        }
    }

    companion object {
        fun zero(currency: String = "BDT"): Money = Money(0L, currency)

        fun fromMajor(amount: BigDecimal, currency: String = "BDT"): Money {
            val info = Currencies.of(currency)
            val minor = amount
                .setScale(info.minorUnits, RoundingMode.HALF_UP)
                .movePointRight(info.minorUnits)
                .longValueExact()
            return Money(minor, info.code)
        }

        /** Parses a typed amount or calculator expression such as "1200+350*2". */
        fun parse(text: String, currency: String = "BDT"): Money =
            fromMajor(CalculatorParser.evaluate(text), currency)

        private fun pow10(exponent: Int): Long {
            var result = 1L
            repeat(exponent) { result *= 10L }
            return result
        }

        private fun groupDigits(digits: String, southAsian: Boolean): String {
            if (digits.length <= 3) return digits
            if (!southAsian) {
                val first = digits.length % 3
                val parts = mutableListOf<String>()
                if (first > 0) parts += digits.substring(0, first)
                var index = first
                while (index < digits.length) {
                    parts += digits.substring(index, index + 3)
                    index += 3
                }
                return parts.joinToString(",")
            }
            // South Asian: last group of 3, then groups of 2 (12,34,567).
            val head = digits.dropLast(3)
            val tail = digits.takeLast(3)
            val parts = mutableListOf<String>()
            var end = head.length
            while (end > 0) {
                val start = maxOf(0, end - 2)
                parts += head.substring(start, end)
                end = start
            }
            parts.reverse()
            parts += tail
            return parts.joinToString(",")
        }
    }
}
