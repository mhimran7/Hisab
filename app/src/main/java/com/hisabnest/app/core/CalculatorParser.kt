package com.hisabnest.app.core

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Safe recursive-descent parser for amount expressions such as "1200+350*2",
 * "(500+250)/3" or "15%". There is no eval anywhere; unknown input is rejected.
 */
object CalculatorParser {

    fun evaluate(expression: String): BigDecimal {
        val cleaned = expression.trim().map { ch ->
            when (ch) {
                in '\u09E6'..'\u09EF' -> '0' + (ch - '\u09E6')
                in '\u0660'..'\u0669' -> '0' + (ch - '\u0660')
                else -> ch
            }
        }.joinToString("")
        require(cleaned.isNotEmpty()) { "Expression is empty" }
        val parser = Parser(cleaned)
        val result = parser.parseExpression()
        parser.skipSpaces()
        require(parser.atEnd()) { "Invalid expression" }
        return result
    }

    private class Parser(private val text: String) {
        private var pos = 0

        fun atEnd(): Boolean = pos >= text.length

        fun skipSpaces() {
            while (pos < text.length && text[pos].isWhitespace()) pos++
        }

        fun parseExpression(): BigDecimal {
            var value = parseTerm()
            while (true) {
                skipSpaces()
                when (peek()) {
                    '+', '−' -> {
                        val isMinus = peek() == '−'
                        pos++
                        val next = parseTerm()
                        value = if (isMinus) value - next else value + next
                    }
                    '-' -> {
                        pos++
                        value -= parseTerm()
                    }
                    else -> return value
                }
            }
        }

        private fun parseTerm(): BigDecimal {
            var value = parseFactor()
            while (true) {
                skipSpaces()
                when (peek()) {
                    '*', '×' -> {
                        pos++
                        value = value.multiply(parseFactor())
                    }
                    '/', '÷' -> {
                        pos++
                        val divisor = parseFactor()
                        require(divisor.compareTo(BigDecimal.ZERO) != 0) {
                            "Cannot divide by zero"
                        }
                        value = value.divide(divisor, 10, RoundingMode.HALF_UP)
                    }
                    else -> return value
                }
            }
        }

        private fun parseFactor(): BigDecimal {
            skipSpaces()
            var value = when (peek()) {
                '+' -> {
                    pos++
                    parseFactor()
                }
                '-', '−' -> {
                    pos++
                    parseFactor().negate()
                }
                '(' -> {
                    pos++
                    val inner = parseExpression()
                    skipSpaces()
                    require(peek() == ')') { "Missing closing bracket" }
                    pos++
                    inner
                }
                else -> parseNumber()
            }
            skipSpaces()
            if (peek() == '%') {
                pos++
                value = value.divide(BigDecimal(100), 10, RoundingMode.HALF_UP)
            }
            return value
        }

        private fun parseNumber(): BigDecimal {
            skipSpaces()
            val start = pos
            var sawDigit = false
            var sawDot = false
            while (pos < text.length) {
                val c = text[pos]
                when {
                    c.isDigit() -> {
                        sawDigit = true
                        pos++
                    }
                    c == '.' && !sawDot -> {
                        sawDot = true
                        pos++
                    }
                    c == ',' -> pos++ // tolerate grouping commas while typing
                    else -> break
                }
            }
            require(sawDigit) { "Expected a number" }
            val raw = text.substring(start, pos).replace(",", "")
            return try {
                BigDecimal(raw)
            } catch (e: NumberFormatException) {
                throw IllegalArgumentException("Invalid number", e)
            }
        }

        private fun peek(): Char? = if (pos < text.length) text[pos] else null
    }
}
