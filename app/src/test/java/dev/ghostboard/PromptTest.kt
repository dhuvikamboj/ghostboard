package dev.ghostboard

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptTest {
    @Test fun chatmlTurnsThinkingOff() {
        val p = Prompt.chatml("Fix this.", "hi")
        assertTrue(p.contains("<|im_start|>user\nFix this.\n\nhi<|im_end|>"))
        assertTrue(p.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
    }

    @Test fun threadListsMessagesOldestFirst() {
        val p = Prompt.thread(listOf("Coming Saturday?", "Bring the\nspeaker"), "yes, speaker is broken.")
        assertTrue(p.startsWith("Messages I received, oldest first:\n1. Coming Saturday?\n2. Bring the speaker\n"))
        assertTrue(p.contains("What I want to say: yes, speaker is broken. Use"))
        assertTrue(!Prompt.thread(listOf("hi"), " ").contains("What I want"))
    }

    @Test fun toneParsed() {
        assertEquals(true, Prompt.tone("Yes."))
        assertEquals(false, Prompt.tone(" no"))
        assertEquals(null, Prompt.tone("hmm"))
    }

    @Test fun cleanStripsChatter() {
        assertEquals("I am going home.", Prompt.clean("Here is the corrected text:\n\"I am going home.\""))
        assertEquals("ok", Prompt.clean("<think>hmm</think>\nok<|im_end|>"))
        assertEquals("Note: keep this", Prompt.clean("Note: keep this"))
    }

    @Test fun repliesParsed() {
        assertEquals(listOf("Sure, see you!", "haan bilkul", "Can't today"),
            Prompt.replies("Here are some replies:\n1. Sure, see you!\n- \"haan bilkul\"\nSure, see you!\n\n3) Can't today\nextra"))
    }
}
