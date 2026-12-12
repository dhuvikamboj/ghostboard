package dev.ghostboard

import java.time.LocalTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

/** The 🧰 tab's text utilities. Pure, unit-tested. */
object Utils {
    // ---- lines ----

    private fun lines(t: String) = t.split('\n')
    private val BULLET = Regex("""^\s*(?:[•\-*]|\d+[.)])\s+""")

    val LINE_OPS: List<Pair<String, (String) -> String>> = listOf(
        "Sort A–Z" to { t -> lines(t).sortedWith(String.CASE_INSENSITIVE_ORDER).joinToString("\n") },
        "Sort Z–A" to { t -> lines(t).sortedWith(String.CASE_INSENSITIVE_ORDER.reversed()).joinToString("\n") },
        "Number" to { t -> lines(t).filter { it.isNotBlank() }.mapIndexed { i, l -> "${i + 1}. ${l.replace(BULLET, "")}" }.joinToString("\n") },
        "Bullets" to { t -> lines(t).filter { it.isNotBlank() }.joinToString("\n") { "• " + it.replace(BULLET, "") } },
        "Unlist" to { t -> lines(t).joinToString("\n") { it.replace(BULLET, "") } },
        "Dedupe" to { t -> lines(t).distinctBy { it.trim().lowercase() }.joinToString("\n") },
        "Reverse" to { t -> lines(t).reversed().joinToString("\n") },
        "Join" to { t -> lines(t).map { it.trim() }.filter { it.isNotEmpty() }.joinToString(" ") },
        "Split" to { t -> t.split(Regex("""\s*[,;]\s*""")).filter { it.isNotBlank() }.joinToString("\n") },
        "No blanks" to { t -> lines(t).filter { it.isNotBlank() }.joinToString("\n") },
    )

    /** 83450 ms -> "01:23.45"; an hour or more -> "1:02:03.45". */
    fun stopwatch(ms: Long): String {
        val t = ms.coerceAtLeast(0); val cs = t / 10 % 100; val s = t / 1000 % 60; val m = t / 60_000 % 60; val h = t / 3_600_000
        return if (h > 0) String.format(Locale.US, "%d:%02d:%02d.%02d", h, m, s, cs) else String.format(Locale.US, "%02d:%02d.%02d", m, s, cs)
    }

    // ---- text stats ----

    private val STOP = setOf("the", "a", "an", "and", "or", "to", "of", "in", "on", "is", "it", "i", "you", "for", "that",
        "this", "with", "be", "are", "was", "at", "as", "my", "me", "we", "so", "but", "not", "do", "have", "will")

    fun stats(t: String): String {
        val words = Regex("""[\p{L}\p{N}'’]+""").findAll(t).map { it.value }.toList()
        val sentences = t.split(Regex("""[.!?।]+(\s|$)""")).count { it.any(Char::isLetterOrDigit) }
        val paras = t.split(Regex("""\n\s*\n""")).count { it.isNotBlank() }
        fun mins(wpm: Int) = (words.size * 60.0 / wpm).roundToInt().let { s -> if (s < 60) "${s}s" else "${s / 60}m ${s % 60}s" }
        val top = words.map { it.lowercase() }.filter { it.length > 2 && it !in STOP }
            .groupingBy { it }.eachCount().filter { it.value > 1 }.entries.sortedByDescending { it.value }.take(5)
        return buildString {
            append("${words.size} words · ${t.length} characters (${t.count { !it.isWhitespace() }} without spaces)\n")
            append("$sentences sentence${if (sentences == 1) "" else "s"} · $paras paragraph${if (paras == 1) "" else "s"}\n")
            append("Reading ${mins(230)} · speaking ${mins(140)}")
            if (top.isNotEmpty()) append("\n\nMost used: " + top.joinToString(", ") { "${it.key} ×${it.value}" })
        }
    }

    // ---- tip and split ----

    private fun money(d: Double) = String.format(Locale.US, "%,.2f", d).removeSuffix(".00")

    /** "1240 10 3": bill, tip %, people. Without a tip, offers 0, 5, 10, 15 and 20%. Null if there's no bill. */
    fun tip(input: String): List<String>? {
        val n = Regex("""\d+(?:\.\d+)?""").findAll(input.replace(",", "")).map { it.value.toDouble() }.toList()
        val bill = n.getOrNull(0)?.takeIf { it > 0 } ?: return null
        val people = n.getOrNull(2)?.toInt()?.coerceAtLeast(1) ?: 1
        val pcts = n.getOrNull(1)?.let { listOf(it) } ?: listOf(0.0, 5.0, 10.0, 15.0, 20.0)
        return pcts.map { p ->
            val total = bill * (1 + p / 100)
            val pct = Calc.fmt(p)
            (if (p == 0.0) money(bill) else "${money(bill)} + $pct% = ${money(total)}") +
                if (people > 1) ", ${money(total / people)} each for $people" else ""
        }
    }

    // ---- unit converter ----

    private class Unit(val names: List<String>, val label: String, val toBase: (Double) -> Double, val fromBase: (Double) -> Double)
    private fun lin(label: String, factor: Double, vararg names: String) = Unit(names.toList(), label, { it * factor }, { it / factor })

    private val GROUPS: List<List<Unit>> = listOf(
        listOf(lin("mm", 0.001, "mm"), lin("cm", 0.01, "cm"), lin("m", 1.0, "m", "metre", "meter", "metres", "meters"),
            lin("km", 1000.0, "km"), lin("in", 0.0254, "in", "inch", "inches", "\""), lin("ft", 0.3048, "ft", "foot", "feet", "'"),
            lin("yd", 0.9144, "yd", "yard", "yards"), lin("mi", 1609.344, "mi", "mile", "miles")),
        listOf(lin("g", 1.0, "g", "gram", "grams"), lin("kg", 1000.0, "kg", "kilo", "kilos"), lin("oz", 28.349523, "oz"),
            lin("lb", 453.59237, "lb", "lbs", "pound", "pounds"), lin("st", 6350.29318, "st", "stone")),
        listOf(Unit(listOf("c", "°c", "celsius"), "°C", { it }, { it }),
            Unit(listOf("f", "°f", "fahrenheit"), "°F", { (it - 32) * 5 / 9 }, { it * 9 / 5 + 32 }),
            Unit(listOf("k", "kelvin"), "K", { it - 273.15 }, { it + 273.15 })),
        listOf(lin("km/h", 1 / 3.6, "km/h", "kmh", "kph"), lin("mph", 0.44704, "mph"), lin("m/s", 1.0, "m/s"),
            lin("knots", 0.514444, "kn", "knot", "knots")),
        listOf(lin("ml", 0.001, "ml"), lin("l", 1.0, "l", "litre", "liter", "litres", "liters"),
            lin("cup", 0.2365882, "cup", "cups"), lin("fl oz", 0.0295735, "floz"), lin("gal", 3.785412, "gal", "gallon", "gallons")),
        listOf(lin("B", 1.0, "b", "byte", "bytes"), lin("KB", 1e3, "kb"), lin("MB", 1e6, "mb"), lin("GB", 1e9, "gb"),
            lin("TB", 1e12, "tb"), lin("Mbit", 125_000.0, "mbit", "mbps")),
        listOf(lin("m²", 1.0, "m2", "sqm"), lin("ft²", 0.09290304, "ft2", "sqft"), lin("acre", 4046.8564, "acre", "acres"),
            lin("hectare", 10_000.0, "ha", "hectare", "hectares"), lin("km²", 1e6, "km2")),
        listOf(lin("s", 1.0, "s", "sec", "secs", "second", "seconds"), lin("min", 60.0, "min", "mins", "minute", "minutes"),
            lin("h", 3600.0, "h", "hr", "hrs", "hour", "hours"), lin("days", 86_400.0, "d", "day", "days"),
            lin("weeks", 604_800.0, "w", "wk", "week", "weeks")),
    )
    private val AMOUNT = Regex("""^\s*(-?\d+(?:[.,]\d+)?)\s*([a-z°²/'"]+[a-z0-9/]*)\s*$""", RegexOption.IGNORE_CASE)

    /** "5 km" -> every other length it equals. Null if the unit isn't known. */
    fun convert(input: String): List<String>? {
        val m = AMOUNT.matchEntire(input.trim()) ?: return null
        val v = m.groupValues[1].replace(',', '.').toDouble()
        val name = m.groupValues[2].lowercase()
        val group = GROUPS.firstOrNull { g -> g.any { name in it.names } } ?: return null
        val from = group.first { name in it.names }
        val base = from.toBase(v)
        return group.filter { it !== from }.map { u ->
            val r = u.fromBase(base)
            Calc.fmt(r, if (Math.abs(r) >= 1) 6 else 4) + if (u.label.startsWith("°")) u.label else " " + u.label
        }
    }

    private val MONEY = Regex("""^\s*(\d+(?:\.\d+)?)\s*([a-z]{3})\s+(?:to|in|>)?\s*([a-z]{3})(?:\s+(?:at|@)\s*(\d+(?:\.\d+)?))?\s*$""", RegexOption.IGNORE_CASE)

    /** "100 usd to inr [at 83.2]" -> (amount, FROM, TO, rate or null). */
    fun money(input: String): Money? = MONEY.matchEntire(input)?.groupValues?.let { g ->
        Money(g[1].toDouble(), g[2].uppercase(), g[3].uppercase(), g[4].toDoubleOrNull())
    }
    data class Money(val amount: Double, val from: String, val to: String, val rate: Double?) {
        fun at(r: Double) = "${money(amount)} $from = ${money(amount * r)} $to"
    }

    // ---- world clock ----

    val CITIES = listOf(
        "Delhi" to "Asia/Kolkata", "London" to "Europe/London", "New York" to "America/New_York",
        "San Francisco" to "America/Los_Angeles", "Toronto" to "America/Toronto", "Dubai" to "Asia/Dubai",
        "Singapore" to "Asia/Singapore", "Sydney" to "Australia/Sydney", "Tokyo" to "Asia/Tokyo",
        "Berlin" to "Europe/Berlin", "Paris" to "Europe/Paris", "Chicago" to "America/Chicago",
        "Karachi" to "Asia/Karachi", "Dhaka" to "Asia/Dhaka", "Kathmandu" to "Asia/Kathmandu",
        "Hong Kong" to "Asia/Hong_Kong", "Johannesburg" to "Africa/Johannesburg", "São Paulo" to "America/Sao_Paulo",
        "Auckland" to "Pacific/Auckland", "Vancouver" to "America/Vancouver",
    )
    private val ZONES = mapOf(
        "ist" to "Asia/Kolkata", "utc" to "UTC", "gmt" to "UTC", "bst" to "Europe/London", "uk" to "Europe/London",
        "cet" to "Europe/Paris", "cest" to "Europe/Paris", "est" to "America/New_York", "edt" to "America/New_York",
        "et" to "America/New_York", "cst" to "America/Chicago", "cdt" to "America/Chicago", "mst" to "America/Denver",
        "pst" to "America/Los_Angeles", "pdt" to "America/Los_Angeles", "pt" to "America/Los_Angeles",
        "jst" to "Asia/Tokyo", "sgt" to "Asia/Singapore", "aest" to "Australia/Sydney", "aedt" to "Australia/Sydney",
        "gst" to "Asia/Dubai", "pkt" to "Asia/Karachi", "nzst" to "Pacific/Auckland", "hkt" to "Asia/Hong_Kong",
    ) + CITIES.associate { (c, z) -> c.lowercase() to z }
    private val CLOCK = Regex("""^\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm)?\s+(?:in\s+)?([a-z ]+?)\s*$""", RegexOption.IGNORE_CASE)
    private val HM = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH)
    private fun hm(t: ZonedDateTime) = t.format(HM).lowercase()
    private fun dayNote(t: ZonedDateTime, ref: ZonedDateTime) = when (t.toLocalDate().compareTo(ref.toLocalDate())) {
        0 -> ""; in 1..Int.MAX_VALUE -> " tomorrow"; else -> " yesterday"
    }

    /**
     * Blank: the time in every city. A city ("london"): the time there. A time and zone ("5pm IST", "9:30 london"):
     * that time here and in a few other places. Null if it's none of those.
     */
    fun clock(q: String, now: ZonedDateTime): List<String>? {
        val s = q.trim()
        if (s.isEmpty()) return CITIES.map { (c, z) -> now.withZoneSameInstant(ZoneId.of(z)).let { "${hm(it)}${dayNote(it, now)} in $c" } }
        ZONES[s.lowercase()]?.let { z ->
            val t = now.withZoneSameInstant(ZoneId.of(z))
            return listOf("${hm(t)}${dayNote(t, now)} in ${CITIES.firstOrNull { it.second == z }?.first ?: s.uppercase()}")
        }
        val m = CLOCK.matchEntire(s) ?: return null
        val zone = ZONES[m.groupValues[4].lowercase()] ?: return null
        var h = m.groupValues[1].toInt()
        val ap = m.groupValues[3].lowercase()
        if (ap == "pm" && h < 12) h += 12
        if (ap == "am" && h == 12) h = 0
        if (h > 23) return null
        val at = ZonedDateTime.of(now.withZoneSameInstant(ZoneId.of(zone)).toLocalDate(),
            LocalTime.of(h, m.groupValues[2].ifEmpty { "0" }.toInt()), ZoneId.of(zone))
        val src = "${hm(at)} ${m.groupValues[4].trim().let { if (it.length <= 4) it.uppercase() else it.replaceFirstChar(Char::uppercase) }}"
        val here = at.withZoneSameInstant(now.zone)
        val others = listOf("Asia/Kolkata", "Europe/London", "America/New_York", "America/Los_Angeles")
            .filter { it != zone && ZoneId.of(it).rules != now.zone.rules }
            .map { z -> at.withZoneSameInstant(ZoneId.of(z)).let { "$src = ${hm(it)}${dayNote(it, at)} in ${CITIES.first { c -> c.second == z }.first}" } }
        return listOf("$src = ${hm(here)}${dayNote(here, at)} your time") + others
    }

    // ---- colours ----

    fun hex(c: Int) = String.format("#%06X", c and 0xFFFFFF)

    /** A colour as hex, rgb() and hsl(). */
    fun colorFormats(c: Int): List<String> {
        val r = (c shr 16) and 255; val g = (c shr 8) and 255; val b = c and 255
        val mx = maxOf(r, g, b) / 255.0; val mn = minOf(r, g, b) / 255.0
        val l = (mx + mn) / 2; val d = mx - mn
        val s = if (d == 0.0) 0.0 else d / (1 - Math.abs(2 * l - 1))
        val h = when {
            d == 0.0 -> 0.0
            mx == r / 255.0 -> 60 * (((g - b) / 255.0 / d) % 6)
            mx == g / 255.0 -> 60 * ((b - r) / 255.0 / d + 2)
            else -> 60 * ((r - g) / 255.0 / d + 4)
        }.let { if (it < 0) it + 360 else it }
        return listOf(hex(c), "rgb($r, $g, $b)", "hsl(${h.roundToInt()}, ${(s * 100).roundToInt()}%, ${(l * 100).roundToInt()}%)")
    }

    /** "#f80", "#ff8800" or "ff8800" -> the colour. */
    fun parseHex(t: String): Int? {
        val h = t.trim().removePrefix("#")
        if (!h.matches(Regex("[0-9a-fA-F]{3}|[0-9a-fA-F]{6}"))) return null
        val full = if (h.length == 3) h.map { "$it$it" }.joinToString("") else h
        return full.toInt(16)
    }

    /** Swatches for the picker: rows from dark to light, columns around the colour wheel, then greys. */
    val PALETTE: List<List<Int>> by lazy { listOf(0.30f, 0.45f, 0.60f, 0.78f).map { l ->
        (0 until 8).map { i -> android.graphics.Color.HSVToColor(floatArrayOf(i * 45f, if (l > 0.7f) 0.45f else 0.85f, if (l > 0.7f) 1f else l + 0.25f)) }
    } + listOf((0 until 8).map { i -> (0xFF shl 24) or (i * 36 * 0x010101).coerceAtMost(0xFFFFFF) }) }

    // ---- random ----

    private val rnd = java.security.SecureRandom()

    /** "1-100", "50", "" (1–100). */
    fun number(range: String, r: java.util.Random = rnd): String? {
        val n = Regex("""\d+""").findAll(range).map { it.value.toLong() }.toList()  // ponytail: no negative numbers
        val (lo, hi) = when (n.size) { 0 -> 1L to 100L; 1 -> 1L to n[0]; else -> minOf(n[0], n[1]) to maxOf(n[0], n[1]) }
        if (hi < lo || hi - lo > Int.MAX_VALUE) return null
        return (lo + r.nextInt((hi - lo + 1).toInt())).toString()
    }

    /** Lines, or comma-separated items, of [t]. */
    fun items(t: String) = (if ('\n' in t.trim()) t.split('\n') else t.split(',')).map { it.trim().replace(BULLET, "") }.filter { it.isNotEmpty() }

    fun shuffle(t: String, r: java.util.Random = rnd) = t.split('\n').shuffled(r).joinToString("\n")
}
