package com.example.reel_reps.ui.pixel

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class JerseyTextTest {
    @Test
    fun whatTheFontsHaveStaysAsItIs() {
        val text = "Počep · 40 kg × 8\n−5 “Ü”…"
        assertSame(text, jerseyText(text))
    }

    @Test
    fun whatTheyLackIsAQuestionMark() {
        assertEquals("Leg day ?", jerseyText("Leg day \uD83D\uDCAA"))
        // One sign for one picture, however many parts it is made of.
        assertEquals("?", jerseyText("\uD83D\uDCAA\uD83C\uDFFD"))
        assertEquals("? A", jerseyText("\u2764\uFE0F A"))
        assertEquals("??", jerseyText("\u8173\u65E5"))
        assertEquals("a b", jerseyText("a\u2009b"))
        assertEquals("ab", jerseyText("a\u200Bb"))
        assertEquals("a?", jerseyText("a\uD83D"))
    }
}
