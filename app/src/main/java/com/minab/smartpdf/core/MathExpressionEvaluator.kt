package com.minab.smartpdf.core

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

data class PlotPoint(val x: Double, val y: Double?)

/**
 * Pure Kotlin recursive-descent math expression evaluator so function charts
 * are calculated deterministically inside the app rather than trusting AI-hallucinated coordinates.
 */
object MathExpressionEvaluator {

    fun sampleFunction(
        expression: String,
        xMin: Double = -10.0,
        xMax: Double = 10.0,
        steps: Int = 160
    ): List<PlotPoint> {
        val safeSteps = steps.coerceIn(10, 500)
        val minVal = minOf(xMin, xMax)
        val maxVal = if (xMin == xMax) xMin + 10.0 else maxOf(xMin, xMax)
        val dx = (maxVal - minVal) / safeSteps
        return (0..safeSteps).map { i ->
            val x = minVal + i * dx
            val y = runCatching { evaluate(expression, x) }
                .getOrNull()
                ?.takeIf { it.isFinite() && abs(it) < 1e6 }
            PlotPoint(x = x, y = y)
        }
    }

    fun evaluate(expression: String, xValue: Double): Double {
        val cleaned = expression.trim()
        require(cleaned.isNotEmpty()) { "Empty math expression" }
        return Parser(cleaned, xValue).parse()
    }

    private class Parser(private val str: String, private val xValue: Double) {
        private var pos = -1
        private var ch = 0

        fun parse(): Double {
            nextChar()
            val result = parseExpression()
            if (pos < str.length) {
                throw IllegalArgumentException("Unexpected character '${ch.toChar()}' at position $pos")
            }
            return result
        }

        private fun nextChar() {
            pos++
            ch = if (pos < str.length) str[pos].code else -1
        }

        private fun eat(charToEat: Int): Boolean {
            while (ch == ' '.code || ch == '\t'.code) nextChar()
            if (ch == charToEat) {
                nextChar()
                return true
            }
            return false
        }

        private fun parseExpression(): Double {
            var x = parseTerm()
            while (true) {
                when {
                    eat('+'.code) -> x += parseTerm()
                    eat('-'.code) -> x -= parseTerm()
                    else -> return x
                }
            }
        }

        private fun parseTerm(): Double {
            var x = parseFactor()
            while (true) {
                when {
                    eat('*'.code) -> x *= parseFactor()
                    eat('/'.code) -> x /= parseFactor()
                    else -> return x
                }
            }
        }

        private fun parseFactor(): Double {
            if (eat('+'.code)) return parseFactor()
            if (eat('-'.code)) return -parseFactor()

            var x: Double
            val startPos = pos
            if (eat('('.code)) {
                x = parseExpression()
                if (!eat(')'.code)) throw IllegalArgumentException("Missing closing parenthesis")
            } else if ((ch in '0'.code..'9'.code) || ch == '.'.code) {
                while ((ch in '0'.code..'9'.code) || ch == '.'.code) nextChar()
                x = str.substring(startPos, pos).toDouble()
            } else if ((ch in 'a'.code..'z'.code) || (ch in 'A'.code..'Z'.code)) {
                while ((ch in 'a'.code..'z'.code) || (ch in 'A'.code..'Z'.code) || (ch in '0'.code..'9'.code)) nextChar()
                val name = str.substring(startPos, pos).lowercase()
                x = when (name) {
                    "x" -> xValue
                    "pi" -> PI
                    "e" -> Math.E
                    else -> {
                        if (!eat('('.code)) throw IllegalArgumentException("Unknown identifier: $name")
                        val arg = parseExpression()
                        if (!eat(')'.code)) throw IllegalArgumentException("Missing ')' after $name")
                        when (name) {
                            "sin" -> sin(arg)
                            "cos" -> cos(arg)
                            "tan" -> tan(arg)
                            "asin" -> asin(arg)
                            "acos" -> acos(arg)
                            "atan" -> atan(arg)
                            "sqrt" -> sqrt(arg)
                            "abs" -> abs(arg)
                            "ln" -> ln(arg)
                            "log" -> log10(arg)
                            "exp" -> exp(arg)
                            else -> throw IllegalArgumentException("Unsupported function: $name")
                        }
                    }
                }
            } else {
                throw IllegalArgumentException("Unexpected token '${ch.toChar()}'")
            }

            if (eat('^'.code)) {
                x = x.pow(parseFactor())
            }
            return x
        }
    }
}
