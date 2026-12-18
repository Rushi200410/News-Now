package com.marketpulse.engine

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DedupTest {

    @Test
    fun normalize_lowercases_and_strips_punctuation() {
        assertEquals("sensex nifty up 2", normalize("Sensex, Nifty: UP 2%!"))
    }

    @Test
    fun tokenize_drops_single_character_tokens() {
        assertEquals(setOf("sensex", "nifty", "up"), tokenize("Sensex, Nifty: UP 2%!"))
    }

    @Test
    fun jaccard_of_partial_overlap() {
        assertEquals(0.5, jaccard(setOf("a1", "b1", "c1"), setOf("b1", "c1", "d1")), 1e-9)
    }

    @Test
    fun jaccard_with_empty_set_is_zero() {
        assertEquals(0.0, jaccard(emptySet(), setOf("a1")), 1e-9)
    }

    @Test
    fun near_identical_headlines_exceed_default_threshold() {
        val a = tokenize("Reliance Industries shares jump after Q2 profit beats estimates")
        val b = tokenize("Reliance Industries shares jump after Q2 profit beat estimates")
        assertTrue(jaccard(a, b) >= 0.65)
    }

    @Test
    fun unrelated_headlines_stay_below_default_threshold() {
        val a = tokenize("Reliance Industries shares jump after Q2 profit beats estimates")
        val b = tokenize("RBI keeps repo rate unchanged at 6.5 percent")
        assertFalse(jaccard(a, b) >= 0.65)
    }

    @Test
    fun sha256_matches_known_vector() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            sha256("abc")
        )
    }
}
