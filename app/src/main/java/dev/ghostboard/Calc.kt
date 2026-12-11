package dev.ghostboard

import java.math.BigDecimal
import java.math.MathContext
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.round

/** "=12*4+3" -> 51, "5km" -> 3.11 mi. Pure, unit-tested. */
object Calc {
    /** + - * / ^ ( ), x or × for times, ÷, and a trailing % for percent. Null if it isn't a sum. */
    fun eval(s: String): Double? = runCatching {
        P(s.replace('×', '*').replace('x', '*').replace('÷', '/').filterNot(Char::isWhitespace)).run()
    }.getOrNull()?.takeIf { it.isFinite() }

    private class P(val s: String) {
        var i = 0
        fun run() = sum().also { require(i == s.length) }
        fun sum(): Double {
            var v = prod()
            while (i < s.length && s[i] in "+-") { val o = s[i++]; val r = prod(); v = if (o == '+') v + r else v - r }
            return v
        }
        fun prod(): Double {
            var v = unary()
            while (i < s.length && s[i] in "*/") { val o = s[i++]; val r = unary(); v = if (o == '*') v * r else v / r }
            return v
        }
        fun unary(): Double = if (s[i] == '-') { i++; -unary() } else pow()
        fun pow(): Double { val b = atom(); return if (i < s.length && s[i] == '^') { i++; b.pow(unary()) } else b }
        fun atom(): Double {
            var v = if (s[i] == '(') { i++; sum().also { require(s[i++] == ')') } } else {
                val st = i
                while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
                s.substring(st, i).toDouble()
            }
            if (i < s.length && s[i] == '%') { i++; v /= 100 }
            return v
        }
    }

    private val UNIT = Regex("(-?\\d+(?:\\.\\d+)?)(km|mi|kg|lbs?|cm|in|m|ft|l|gal|°?c|°?f)", RegexOption.IGNORE_CASE)
    private val TO: Map<String, Pair<String, (Double) -> Double>> = mapOf(
        "km" to ("mi" to { v -> v * 0.621371 }), "mi" to ("km" to { v -> v * 1.609344 }),
        "kg" to ("lb" to { v -> v * 2.204623 }), "lb" to ("kg" to { v -> v * 0.453592 }),
        "lbs" to ("kg" to { v -> v * 0.453592 }), "cm" to ("in" to { v -> v / 2.54 }),
        "in" to ("cm" to { v -> v * 2.54 }), "m" to ("ft" to { v -> v * 3.28084 }),
        "ft" to ("m" to { v -> v * 0.3048 }), "l" to ("gal" to { v -> v * 0.264172 }),
        "gal" to ("l" to { v -> v * 3.785412 }),
        "c" to ("°F" to { v -> v * 9 / 5 + 32 }), "f" to ("°C" to { v -> (v - 32) * 5 / 9 }),
    )

    /** "5km" -> "3.11 mi", or null. */
    fun convert(w: String): String? {
        val m = UNIT.matchEntire(w) ?: return null
        val (to, f) = TO[m.groupValues[2].lowercase().removePrefix("°")] ?: return null
        return fmt(f(m.groupValues[1].toDouble()), 3) + (if (to.startsWith("°")) "" else " ") + to
    }

    fun fmt(d: Double, digits: Int = 10): String =
        if (d == round(d) && abs(d) < 1e15) d.toLong().toString()
        else BigDecimal(d).round(MathContext(digits)).stripTrailingZeros().toPlainString()
}

/** lower -> Title -> UPPER -> lower, for the toolbar's case button. */
fun nextCase(s: String): String {
    val title = s.lowercase().split(' ').joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
    return when (s) {
        s.lowercase() -> title
        title -> s.uppercase()
        else -> s.lowercase()
    }
}
