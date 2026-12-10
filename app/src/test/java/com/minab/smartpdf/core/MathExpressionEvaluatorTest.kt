package com.minab.smartpdf.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class MathExpressionEvaluatorTest {

    @Test
    fun evaluatesArithmeticPrecedenceAndFunctions() {
        val v1 = MathExpressionEvaluator.evaluate("2 + 3 * 4 ^ 2", 0.0)
        assertEquals(50.0, v1, 1e-6)

        val v2 = MathExpressionEvaluator.evaluate("sin(pi / 2) + cos(0) - sqrt(9)", 0.0)
        assertEquals(-1.0, v2, 1e-6)

        val v3 = MathExpressionEvaluator.evaluate("-x^2 + 2*x + 1", 3.0)
        assertEquals(-2.0, v3, 1e-6)
    }

    @Test
    fun sampleFunction_handlesDivisionByZeroGracefully() {
        val pts = MathExpressionEvaluator.sampleFunction("1 / x", -1.0, 1.0, steps = 10)
        assertEquals(11, pts.size)
        val zeroPt = pts.first { kotlin.math.abs(it.x) < 1e-9 }
        assertEquals(null, zeroPt.y)
        assertTrue(pts.first().y!! < 0.0)
        assertTrue(pts.last().y!! > 0.0)
    }

    @Test
    fun evaluatesConstants() {
        assertEquals(PI, MathExpressionEvaluator.evaluate("pi", 0.0), 1e-6)
        assertEquals(Math.E, MathExpressionEvaluator.evaluate("e", 0.0), 1e-6)
    }
}
