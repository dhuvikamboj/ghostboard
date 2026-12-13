package dev.ghostboard

import java.time.ZonedDateTime

/**
 * Tools the on-device AI may use, all offline and read-only: nothing here sends, saves or changes anything.
 * The model picks one as a line of JSON (kept valid by a grammar), Ghostboard runs it, and the result goes back.
 */
object Tools {
    class Call(val tool: String, val arg: String)

    private val DOC = listOf(
        "calc" to "arithmetic, like 4860/6*1.12",
        "convert" to "units, like 5 km or 70 f",
        "date" to "date maths: today, today+30d, dec25",
        "clock" to "the time in a city, like tokyo",
        "tip" to "bill, tip percent, people, like 4860 12 6",
        "random" to "coin, d6 or 1-100",
        "search" to "look in the user's files and notes",
        "answer" to "no more tools are needed; leave the argument empty",
    )

    val PROMPT = "Pick the next tool for the question as JSON. Tools: " + DOC.joinToString("; ") { "${it.first} (${it.second})" } +
        ". Use one tool per reply, and answer as soon as you have what you need."

    const val ANSWER = "Answer the question in one or two short sentences, using the tool results. Give the numbers exactly as the results show them."

    val GRAMMAR = "root ::= \"{\\\"tool\\\":\\\"\" (" + DOC.joinToString(" | ") { "\"${it.first}\"" } + ") \"\\\",\\\"arg\\\":\\\"\" [^\"\\\\\\n]* \"\\\"}\"\n"

    private val JSON = Regex("""\{\s*"tool"\s*:\s*"(\w+)"\s*,\s*"arg"\s*:\s*"(.*)"\s*\}""", RegexOption.DOT_MATCHES_ALL)

    fun parse(s: String): Call? = JSON.find(s)?.let { Call(it.groupValues[1], it.groupValues[2].trim()) }

    /** The tool's result, or null if it couldn't handle [arg]. [pieces] is only read by search. */
    fun run(call: Call, pieces: () -> List<Docs.Chunk> = { emptyList() }, now: ZonedDateTime = ZonedDateTime.now()): String? = when (call.tool) {
        "calc" -> Calc.eval(call.arg)?.let { Calc.fmt(it) }
        "convert" -> Utils.convert(call.arg)?.joinToString(", ") ?: Calc.convert(call.arg.replace(" ", ""))
        "date" -> Calc.date(call.arg.replace(" ", ""))
        "clock" -> Utils.clock(call.arg, now)?.joinToString(", ")
        "tip" -> Utils.tip(call.arg)?.joinToString("; ")
        "random" -> Calc.roll(call.arg.replace(" ", "")) ?: Utils.number(call.arg)
        "search" -> Docs.search(call.arg, pieces()).joinToString("\n") { "[${it.source}] ${it.text}" }.take(1500).ifEmpty { null }
        else -> null
    }
}
