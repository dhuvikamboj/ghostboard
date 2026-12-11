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

    private val MONTHS = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")
    private val SHIFT = Regex("""(?i)^(?:today)?([+-])(\d+)([dwmy])$""")
    private val DAY_MONTH = Regex("""(?i)^(\d{1,2})([a-z]{3})[a-z]*$|^([a-z]{3})[a-z]*(\d{1,2})$""")

    /**
     * Date math after "=": "today", "today+30d", "+2w", "-1m", "+1y" give the date; "dec25", "25dec" or
     * "2027-01-15" give how far away it is. Null if [w] isn't one of those.
     */
    fun date(w: String, today: java.time.LocalDate = java.time.LocalDate.now()): String? {
        val day = java.time.format.DateTimeFormatter.ofPattern("EEE, d MMM yyyy", java.util.Locale.ENGLISH)
        if (w.equals("today", true)) return today.format(day)
        SHIFT.matchEntire(w)?.let { m ->
            val n = m.groupValues[2].toLong() * if (m.groupValues[1] == "-") -1 else 1
            val d = when (m.groupValues[3].lowercase()) {
                "d" -> today.plusDays(n); "w" -> today.plusWeeks(n); "m" -> today.plusMonths(n); else -> today.plusYears(n)
            }
            return d.format(day)
        }
        val target = runCatching { java.time.LocalDate.parse(w) }.getOrNull() ?: DAY_MONTH.matchEntire(w)?.let { m ->
            val g = m.groupValues
            val mon = MONTHS.indexOf((g[2].ifEmpty { g[3] }).lowercase()).takeIf { it >= 0 } ?: return null
            val dd = (g[1].ifEmpty { g[4] }).toInt()
            val d = runCatching { java.time.LocalDate.of(today.year, mon + 1, dd) }.getOrNull() ?: return null
            if (d.isBefore(today)) d.plusYears(1) else d  // "dec25" means the next one
        } ?: return null
        val n = java.time.temporal.ChronoUnit.DAYS.between(today, target)
        val dow = target.format(java.time.format.DateTimeFormatter.ofPattern("EEE", java.util.Locale.ENGLISH))
        return when {
            n == 0L -> "today ($dow)"
            n == 1L -> "tomorrow ($dow)"
            n > 0 -> "in $n days ($dow)"
            else -> "${-n} days ago ($dow)"
        }
    }

    private val DICE = Regex("""(?i)^(\d{0,2})d(\d{1,4})$""")

    /** After "=": "coin", "d6", "2d20", or a comma list like "pizza,dosa" to pick one. Null if [w] isn't one. */
    fun roll(w: String, rnd: java.util.Random = java.security.SecureRandom()): String? {
        if (w.equals("coin", true)) return if (rnd.nextBoolean()) "heads" else "tails"
        DICE.matchEntire(w)?.let { m ->
            val n = m.groupValues[1].ifEmpty { "1" }.toInt().coerceIn(1, 20)
            val sides = m.groupValues[2].toInt().takeIf { it > 1 } ?: return null
            val r = List(n) { 1 + rnd.nextInt(sides) }
            return if (n == 1) "${r[0]}" else "${r.sum()} (${r.joinToString("+")})"
        }
        val opts = w.split(',').map { it.trim() }.filter { it.isNotEmpty() }
        if (opts.size > 1 && opts.any { o -> o.any(Char::isLetter) }) return opts[rnd.nextInt(opts.size)]
        return null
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
