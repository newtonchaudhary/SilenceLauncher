package dev.silence.launcher.tools

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

object RetroCalculator {
    fun evaluate(expression: String): Result<Double> = runCatching {
        val cleaned = expression.replace(" ", "").replace("×", "*").replace("÷", "/")
        require(cleaned.isNotEmpty()) { "Empty expression" }
        Parser(cleaned).parse()
    }

    private class Parser(private val input: String) {
        private var pos = 0

        fun parse(): Double {
            val value = parseExpression()
            require(pos == input.length) { "Unexpected token at ${pos + 1}" }
            require(!value.isNaN() && !value.isInfinite()) { "Math error" }
            return value
        }

        private fun parseExpression(): Double {
            var left = parseTerm()
            while (pos < input.length) {
                when (input[pos]) {
                    '+' -> { pos++; left += parseTerm() }
                    '-' -> { pos++; left -= parseTerm() }
                    else -> return left
                }
            }
            return left
        }

        private fun parseTerm(): Double {
            var left = parseFactor()
            while (pos < input.length) {
                when (input[pos]) {
                    '*' -> { pos++; left *= parseFactor() }
                    '/' -> {
                        pos++
                        val divisor = parseFactor()
                        require(divisor != 0.0) { "Division by zero" }
                        left /= divisor
                    }
                    else -> return left
                }
            }
            return left
        }

        private fun parseFactor(): Double {
            if (pos < input.length && input[pos] == '+') {
                pos++
                return parseFactor()
            }
            if (pos < input.length && input[pos] == '-') {
                pos++
                return -parseFactor()
            }
            if (pos < input.length && input[pos] == '(') {
                pos++
                val inside = parseExpression()
                require(pos < input.length && input[pos] == ')') { "Missing ')'" }
                pos++
                return inside
            }
            val start = pos
            while (pos < input.length && (input[pos].isDigit() || input[pos] == '.')) {
                pos++
            }
            require(start < pos) { "Expected number" }
            return input.substring(start, pos).toDouble()
        }
    }
}

enum class UnitCategory(val label: String, val units: List<String>) {
    LENGTH("LENGTH", listOf("m", "km", "cm", "in", "ft", "mi")),
    MASS("MASS", listOf("kg", "g", "lb", "oz")),
    TEMP("TEMP", listOf("C", "F", "K")),
    VOLUME("VOLUME", listOf("L", "mL", "gal", "floz"))
}

object UnitConverterEngine {
    fun convert(value: Double, from: String, to: String, category: UnitCategory): Double {
        if (from == to) return value
        return when (category) {
            UnitCategory.TEMP -> convertTemp(value, from, to)
            UnitCategory.LENGTH -> {
                val meters = when (from) {
                    "m" -> value
                    "km" -> value * 1000.0
                    "cm" -> value * 0.01
                    "in" -> value * 0.0254
                    "ft" -> value * 0.3048
                    "mi" -> value * 1609.344
                    else -> value
                }
                when (to) {
                    "m" -> meters
                    "km" -> meters / 1000.0
                    "cm" -> meters / 0.01
                    "in" -> meters / 0.0254
                    "ft" -> meters / 0.3048
                    "mi" -> meters / 1609.344
                    else -> meters
                }
            }
            UnitCategory.MASS -> {
                val kg = when (from) {
                    "kg" -> value
                    "g" -> value * 0.001
                    "lb" -> value * 0.45359237
                    "oz" -> value * 0.028349523125
                    else -> value
                }
                when (to) {
                    "kg" -> kg
                    "g" -> kg / 0.001
                    "lb" -> kg / 0.45359237
                    "oz" -> kg / 0.028349523125
                    else -> kg
                }
            }
            UnitCategory.VOLUME -> {
                val liters = when (from) {
                    "L" -> value
                    "mL" -> value * 0.001
                    "gal" -> value * 3.785411784
                    "floz" -> value * 0.0295735295625
                    else -> value
                }
                when (to) {
                    "L" -> liters
                    "mL" -> liters / 0.001
                    "gal" -> liters / 3.785411784
                    "floz" -> liters / 0.0295735295625
                    else -> liters
                }
            }
        }
    }

    private fun convertTemp(v: Double, from: String, to: String): Double {
        val celsius = when (from) {
            "C" -> v
            "F" -> (v - 32.0) * 5.0 / 9.0
            "K" -> v - 273.15
            else -> v
        }
        return when (to) {
            "C" -> celsius
            "F" -> celsius * 9.0 / 5.0 + 32.0
            "K" -> celsius + 273.15
            else -> celsius
        }
    }
}

data class CachedRates(
    val base: String,
    val rates: Map<String, Double>,
    val fetchedAtMillis: Long
)

object CurrencyRatesClient {
    val SupportedCodes = listOf("USD", "EUR", "GBP", "INR", "JPY", "CAD", "AUD", "CHF")

    suspend fun fetchLatestUsdRates(): Result<CachedRates> = withContext(Dispatchers.IO) {
        runCatching {
            val symbols = SupportedCodes.filter { it != "USD" }.joinToString(",")
            val url = URL("https://api.frankfurter.dev/v1/latest?base=USD&symbols=$symbols")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
            }
            try {
                val code = conn.responseCode
                require(code in 200..299) { "HTTP $code" }
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                val ratesObj = json.getJSONObject("rates")
                val map = mutableMapOf("USD" to 1.0)
                for (sym in SupportedCodes) {
                    if (ratesObj.has(sym)) {
                        map[sym] = ratesObj.getDouble(sym)
                    }
                }
                CachedRates(
                    base = "USD",
                    rates = map,
                    fetchedAtMillis = System.currentTimeMillis()
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    fun convertViaUsd(amount: Double, from: String, to: String, rates: Map<String, Double>): Double? {
        val rFrom = rates[from] ?: return null
        val rTo = rates[to] ?: return null
        if (rFrom == 0.0) return null
        return (amount / rFrom) * rTo
    }
}
