package com.hisabnest.app.core

import java.math.BigDecimal
import org.junit.Assert.assertEquals
import org.junit.Test

class CalculatorParserTest {

    private fun assertEvaluates(expected: String, expression: String) {
        assertEquals(
            0,
            BigDecimal(expected).compareTo(CalculatorParser.evaluate(expression))
        )
    }

    @Test
    fun `basic operations and precedence`() {
        assertEvaluates("1900", "1200+350*2")
        assertEvaluates("20", "2+3*6")
        assertEvaluates("30", "(2+3)*6")
        assertEvaluates("2.5", "10/4")
        assertEvaluates("-5", "5-10")
    }

    @Test
    fun `keypad symbols are accepted`() {
        assertEvaluates("42", "6×7")
        assertEvaluates("4", "8÷2")
        assertEvaluates("7", "10−3")
    }

    @Test
    fun `decimals percent and grouping commas`() {
        assertEvaluates("1850.50", "1,850.50")
        assertEvaluates("0.15", "15%")
        assertEvaluates("115", "100+15%*100")
    }

    @Test
    fun `unary minus and nested brackets`() {
        assertEvaluates("5", "-(-5)")
        assertEvaluates("9", "((1+2)*(4-1))")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `divide by zero is rejected`() {
        CalculatorParser.evaluate("10/0")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `garbage input is rejected`() {
        CalculatorParser.evaluate("12+abc")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `empty input is rejected`() {
        CalculatorParser.evaluate("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `unclosed bracket is rejected`() {
        CalculatorParser.evaluate("(1+2")
    }
}
