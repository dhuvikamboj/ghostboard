package dev.ghostboard


internal fun GhostIme.runAi(busy: String, asked: String? = null, show: (List<String>) -> Unit = { choices = it }, work: () -> List<String>?) {
    if (!Llm.installed(this)) return say("Load an AI model in Ghostboard's settings first.")
    aiNote = null
    lastAsk = asked
    aiRunning = true
    stripActs = listOf("Stop" to { Llm.stop() })  // keeps what's written so far
    say(busy)
    // Live preview: the answer shows in the strip as it's written.
    h.postDelayed(object : Runnable {
        override fun run() {
            if (!aiRunning) return
            Llm.partial().takeIf { it.isNotEmpty() }?.let { flash = it.replace('\n', ' '); drawStrip() }
            h.postDelayed(this, 150)
        }
    }, 300)
    Thread {
        val out = runCatching(work).getOrNull()
        h.post {
            aiRunning = false; stripActs = null
            if (!out.isNullOrEmpty()) prefs.count("ai")
            val note = aiNote
            when {
                out == null && note != null -> { choiceRange = null; say(note) }
                out.isNullOrEmpty() -> { choiceRange = null; say("The AI couldn't answer. Try shorter text.") }
                else -> { flash = note; tools = false; show(out); render() }
            }
        }
    }.start()
}

/** The selection, or the whole message, and the range an answer replaces. Null (after saying why) if none. */
internal fun GhostIme.target(max: Int = 1500): String? {
    if (sensitive) { say("The AI doesn't read password or number fields."); return null }
    val et = fieldText()
    val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
    val text = sel.ifEmpty { et?.text?.toString().orEmpty() }
    if (text.isBlank()) { say("Type or select some text first."); return null }
    if (text.length > max) { say("That's too long for the on-device AI. Select a part of it."); return null }
    choiceRange = if (sel.isNotEmpty() && et != null) (et.startOffset + minOf(et.selectionStart, et.selectionEnd)).let { it until it + sel.length }
        else if (et != null) 0 until text.length else null
    return text
}

/**
 * Free mode: you tell the AI what to do. With text selected (or in the field) it works on that; with an empty
 * field the instruction is the request ("a birthday wish for my sister") and the answer goes in at the cursor.
 */
internal fun GhostIme.askAi(preset: String? = null) {
    if (sensitive) return say("The AI doesn't read password or number fields.")
    val et = fieldText()
    val sel = currentInputConnection?.getSelectedText(0)?.toString().orEmpty()
    val text = sel.ifEmpty { et?.text?.toString().orEmpty() }
    if (text.length > 1500) return say("That's too long for the on-device AI. Select a part of it.")
    val range = when {
        et == null -> null
        sel.isNotEmpty() -> (et.startOffset + minOf(et.selectionStart, et.selectionEnd)).let { it until it + sel.length }
        text.isNotBlank() -> 0 until text.length
        else -> (et.startOffset + et.selectionEnd).let { it until it }
    }
    val prompt = if (text.isBlank()) "What should the AI write? ⏎" else if (sel.isEmpty()) "What should the AI do to your message? ⏎"
        else "What should the AI do to the selection? ⏎"
    fun go(instruction: String) {
        if (instruction.isBlank()) return say("Nothing asked.")
        choiceRange = range
        val (task, req) = Prompt.free(instruction, text.isNotBlank())
        runAi("Thinking…", asked = instruction) {
            Llm.chat(this, task, req ?: text, maxTokens = 300, raw = req != null, grammar = if (req == null) Prompt.lineFor(text) else "")?.let(::listOf)
        }
    }
    if (preset != null) go(preset) else askFor(prompt, hidden = false) { go(it) }
}

/** Fix as you type: after a sentence ends, the AI's corrected version waits in the strip. Off by default. */
internal fun GhostIme.offerFix() {
    if (fixBusy || aiRunning || !prefs.fixAsType || sensitive || !auto || !Llm.installed(this)) return
    h.postDelayed({
        // After ghost mode's delay, so the sentence is in the app.
        val s = Prompt.lastSentence(currentInputConnection?.getTextBeforeCursor(600, 0)?.toString() ?: return@postDelayed)
        if (s.split(' ').size < 3 || fixBusy || aiRunning) return@postDelayed
        fixBusy = true; drawStrip()
        Thread {
            val f = runCatching { Llm.chat(this, Prompt.REWRITE.values.first(), s, maxTokens = 120, grammar = Prompt.LINE) }.getOrNull()
            h.post { fixBusy = false; if (!f.isNullOrBlank() && f.trim() != s) fixOffer = s to f.trim(); drawStrip() }
        }.start()
    }, 400)
}

internal fun GhostIme.applyFix() {
    val (orig, fixed) = fixOffer ?: return
    fixOffer = null
    flushNow()
    val et = fieldText()
    val i = et?.text?.toString()?.lastIndexOf(orig) ?: -1
    val ic = currentInputConnection
    if (et == null || ic == null || i < 0) return say("That sentence changed, so the fix was skipped.")
    val start = et.startOffset + i
    val cur = et.startOffset + et.selectionEnd
    ic.beginBatchEdit()
    ic.setSelection(start, start + orig.length)
    ic.commitText(fixed, 1)
    if (cur >= start + orig.length) (cur + fixed.length - orig.length).let { ic.setSelection(it, it) }
    ic.endBatchEdit()
    drawStrip()
}

/** Continue writing: one or two more sentences at the cursor, shown as a choice first. */
internal fun GhostIme.continueWriting() {
    if (sensitive) return say("The AI doesn't read password or number fields.")
    val text = currentInputConnection?.getTextBeforeCursor(1500, 0)?.toString().orEmpty()
    if (text.isBlank()) return say("Start writing first; the AI carries on from the cursor.")
    val et = fieldText()
    choiceRange = et?.let { (it.startOffset + it.selectionEnd).let { c -> c until c } }
    val gap = if (text.last().isWhitespace()) "" else " "
    runAi("Writing…") { Llm.chat(this, Prompt.CONTINUE + myStyle(), text, maxTokens = 90, grammar = Prompt.LINE)?.let { listOf(gap + it) } }
}

/** 📄 TL;DR of what you copied, shown in the keyboard only. */
/** Keeps your message and adds a warm line saying you miss them. */
internal fun GhostIme.missYou() {
    val text = target() ?: return
    runAi("Writing…") {
        Llm.chat(this, Prompt.MISS_YOU, text, maxTokens = 40, grammar = Prompt.LINE)?.let { listOf(text.trimEnd() + " " + it) }
    }
}

/** A bullet list from a message, or sentences from a list. */
internal fun GhostIme.bullets() {
    val text = target() ?: return
    val list = Prompt.isList(text)
    runAi("Writing…") {
        Llm.chat(this, if (list) Prompt.UNLIST else Prompt.BULLETS, text, maxTokens = 200,
            grammar = if (list) Prompt.LINE else Prompt.BULLET_LINES)?.let(::listOf)
    }
}

/** Lists each mistake with a short reason, in the keyboard, instead of silently rewriting. */
internal fun GhostIme.proofread() {
    val text = target() ?: return
    choiceRange = null
    runAi("Checking…", show = { reading = "Proofread\n\n" + it[0] }) {
        Llm.chat(this, Prompt.PROOFREAD, text, maxTokens = 220, grammar = Prompt.PROOF_LINES)?.let { listOf(Prompt.proofread(it)) }
    }
}

internal fun GhostIme.summarize() = readCopied("TL;DR", Prompt.SUMMARY)

/** Answers a question from the best-matching parts of your files and notes, and says which they were. */
internal fun GhostIme.askFiles() {
    if (sensitive) return say("The AI doesn't read password or number fields.")
    if (Docs.load(this).isEmpty() && Notes.load(this).isEmpty()) return say("Add files or notes in Ghostboard's settings first.")
    askFor("Ask about your files ⏎", hidden = false) { q ->
        if (q.isBlank()) return@askFor say("Nothing asked.")
        runAi("Searching…", show = { reading = "Answer\n\n" + it[0] }) {
            val hits = Docs.search(q, Docs.pieces(this))
            if (hits.isEmpty()) { aiNote = "Nothing in your files matches that."; return@runAi null }
            val from = hits.map { it.source }.distinct().joinToString(", ")
            val excerpts = hits.joinToString("\n\n") { "[${it.source}] ${it.text}" }.take(2000)
            Llm.chat(this, Prompt.FILES, "Excerpts:\n$excerpts\n\nQuestion: $q", maxTokens = 200, raw = true)
                ?.let { listOf("$it\n\nFrom: $from") }
        }
    }
}

/** The AI picks tools (up to three, one at a time), sees what each returns, then answers. Every step is listed. */
internal fun GhostIme.agent() {
    if (sensitive) return say("The AI doesn't read password or number fields.")
    askFor("Ask anything ⏎", hidden = false) { q ->
        if (q.isBlank()) return@askFor say("Nothing asked.")
        runAi("Thinking…", show = { reading = "Answer\n\n" + it[0] }) {
            val steps = ArrayList<String>()
            for (round in 1..3) {
                val context = "Question: $q" + if (steps.isEmpty()) "" else "\nSo far:\n" + steps.joinToString("\n")
                val call = Llm.chat(this, Tools.PROMPT, context, maxTokens = 60, raw = true, grammar = Tools.GRAMMAR)?.let(Tools::parse)
                if (call == null || call.tool == "answer") break
                val out = Tools.run(call, { Docs.pieces(this) })
                steps += "${call.tool}(${call.arg}): ${out ?: "no result"}"
                if (out == null) break  // a tool that can't handle it: answer with what there is
            }
            val used = steps.joinToString("\n") { "• $it" }
            val ctx = "Question: $q" + if (steps.isEmpty()) "" else "\nTool results:\n" + steps.joinToString("\n")
            Llm.chat(this, Tools.ANSWER, ctx.take(2400), maxTokens = 200, raw = true)
                ?.let { listOf(if (steps.isEmpty()) it else "$it\n\nSteps:\n$used") }
        }
    }
}

internal fun GhostIme.explain() = readCopied("What it means", Prompt.EXPLAIN)

/** How the message you're writing may sound to the person who reads it. */
internal fun GhostIme.toneCheck() {
    val text = target() ?: return
    runAi("Reading…", show = { reading = "How it sounds\n\n" + it[0] }) {
        Llm.chat(this, Prompt.TONE, text, maxTokens = 80, grammar = Prompt.LINE)?.let(::listOf)
    }
}

/** Reads what you copied to the AI and shows its answer in the keyboard only. */
internal fun GhostIme.readCopied(title: String, task: String) {
    val copied = clips.firstOrNull()?.text
        ?: runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
    if (copied.isNullOrBlank()) return say("Copy a message first, then tap this again.")
    runAi("Reading…", show = { reading = "$title\n\n" + it[0] }) {
        Llm.chat(this, task, copied.take(4000), maxTokens = 160, grammar = Prompt.LINE)?.let(::listOf)
    }
}

internal fun GhostIme.redact() {
    val ic = currentInputConnection ?: return
    if (ic.getSelectedText(0).isNullOrEmpty()) ic.setSelection(0, fieldText()?.text?.length ?: return)
    restyle(Redact::apply)
    say("Redacted. Undo restores it.")
}

internal fun GhostIme.rewrite(system: String) {
    val text = target() ?: return
    runAi("Thinking…") { Llm.chat(this, system, text, maxTokens = (text.length / 2).coerceIn(64, 400), grammar = Prompt.lineFor(text))?.let(::listOf) }
}

/** 💬: with several copies in the history, tick the messages to answer first; with one, go straight on. */
internal fun GhostIme.suggestReplies() {
    if (!Llm.installed(this)) return say("Load an AI model in Ghostboard's settings first.")
    if (clips.size > 1) { tools = false; picked = mutableSetOf(clips[0]); render(); return }
    val copied = clips.firstOrNull()?.text
        ?: runCatching { clip.primaryClip?.getItemAt(0)?.coerceToText(this)?.toString() }.getOrNull()
    if (copied.isNullOrBlank()) return say("Copy the messages you want to reply to, then tap Replies.")
    draftReply(listOf(copied))
}

/** Asks what you want to say (optional), then drafts. With nothing to say and one message: 3 quick replies. */
internal fun GhostIme.draftReply(msgs: List<String>) = askFor("What do you want to say? (optional) ⏎", hidden = false) { notes ->
    choiceRange = null
    runAi("Thinking…") {
        if (notes.isBlank() && msgs.size == 1)
            Llm.chat(this, Prompt.REPLIES + myStyle(), msgs[0].take(1000), temp = 0.5f, grammar = Prompt.THREE_LINES)?.let(Prompt::replies)
        else {
            // One greedy draft: a sampled second one at 0.7 contradicted the notes in testing.
            Llm.chat(this, Prompt.thread(notes) + myStyle(), Prompt.messages(msgs), maxTokens = 120, grammar = Prompt.LINE)?.let(::listOf)
        }
    }
}

/** Your saved style, described for the prompt ("" when none is saved). */
internal fun GhostIme.myStyle() = Style.describe(Style.load(this))
