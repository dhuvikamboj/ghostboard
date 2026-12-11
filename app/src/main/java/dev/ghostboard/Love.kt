package dev.ghostboard

import java.time.LocalDate
import java.time.Period
import java.time.temporal.ChronoUnit

/** For couples: how long you've been together, and your next anniversary. Pure Kotlin so it can be unit-tested. */
object Love {
    const val KEY_FILE = "ourkey"  // our key: the couple's shared passphrase, Vault-encrypted
    val NOTES = listOf("Thinking of you ❤️", "Home soon 🏠", "Good night 🌙", "Miss you 🥺", "Love you ❤️")

    /** "3 years, 2 months, 5 days together ❤️". */
    fun together(start: LocalDate, today: LocalDate): String {
        if (start.isAfter(today)) return "Together from ${nice(start)} ❤️"
        if (start == today) return "Together from today ❤️"
        val p = Period.between(start, today)
        val parts = listOfNotNull(
            p.years.takeIf { it > 0 }?.let { plural(it, "year") },
            p.months.takeIf { it > 0 }?.let { plural(it, "month") },
            p.days.takeIf { it > 0 || (p.years == 0 && p.months == 0) }?.let { plural(it, "day") },
        )
        return parts.joinToString(", ") + " together ❤️"
    }

    /** Days until the next anniversary of [start]; 0 on the day. A 29 February anniversary falls on the 28th in other years. */
    fun daysToAnniversary(start: LocalDate, today: LocalDate): Long {
        var next = start.withYear(today.year)
        if (next.isBefore(today)) next = start.withYear(today.year + 1)
        return ChronoUnit.DAYS.between(today, next)
    }

    fun anniversary(start: LocalDate, today: LocalDate): String {
        val d = daysToAnniversary(start, today)
        val n = today.plusDays(d).year - start.year
        return when {
            n <= 0 -> "Our first anniversary is ${nice(start.plusYears(1))} ❤️"
            d == 0L -> "Happy ${ordinal(n)} anniversary! 🎉"
            else -> "${plural(d.toInt(), "day")} until our ${ordinal(n)} anniversary ❤️"
        }
    }

    fun nice(d: LocalDate): String = d.format(java.time.format.DateTimeFormatter.ofPattern("d MMMM yyyy", java.util.Locale.ENGLISH))

    private fun plural(n: Int, w: String) = "$n $w" + if (n == 1) "" else "s"

    fun ordinal(n: Int) = "$n" + if (n % 100 in 11..13) "th" else when (n % 10) { 1 -> "st"; 2 -> "nd"; 3 -> "rd"; else -> "th" }
}
