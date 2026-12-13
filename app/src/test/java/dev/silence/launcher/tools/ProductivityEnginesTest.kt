package dev.silence.launcher.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProductivityEnginesTest {
    @Test fun evaluatesOperatorPrecedence() {
        assertEquals(14.0, RetroCalculator.evaluate("2+3*4").getOrThrow(), 0.000001)
    }

    @Test fun evaluatesParenthesesAndUnaryMinus() {
        assertEquals(-10.0, RetroCalculator.evaluate("-(2+3)*2").getOrThrow(), 0.000001)
    }

    @Test fun rejectsDivisionByZero() {
        assertTrue(RetroCalculator.evaluate("8/0").isFailure)
    }

    @Test fun rejectsTrailingTokens() {
        assertFalse(RetroCalculator.evaluate("1+2abc").isSuccess)
    }
}
