package com.lexicurio.app.game

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.BeforeClass
import org.junit.Test
import java.io.File
import java.time.LocalDate

class GameRulesTest {
    companion object {
        lateinit var bank: List<Entry>

        @BeforeClass @JvmStatic
        fun load() {
            bank = WordBank.parse(File("src/main/assets/words.json").readText())
        }
    }

    @Test
    fun wordListMatchesIphone() {
        assertEquals(63, bank.size)
        assertEquals("afraid", bank.first().word)
    }

    /** Same seven words as the iPhone app for these days (computed with the iOS algorithm). */
    @Test
    fun dailyWordsMatchIphone() {
        fun words(day: String) = DailyPuzzle.words(day, bank).map { it.word }
        assertEquals(listOf("new", "start", "honest", "say", "sad", "run", "happy"), words("2026-11-24"))
        assertEquals(listOf("dirty", "hard", "easy", "wild", "beautiful", "rich", "kind"), words("2026-12-04"))
        assertEquals(listOf("quiet", "tired", "poor", "wild", "empty", "cry", "kind"), words("2027-01-01"))
    }

    @Test
    fun puzzleNumbers() {
        assertEquals(1, DailyPuzzle.number(LocalDate.of(2026, 11, 24)))
        assertEquals(11, DailyPuzzle.number(LocalDate.of(2026, 12, 4)))
        assertEquals(LocalDate.of(2026, 12, 3), DailyPuzzle.dayForNumber(10))
    }

    @Test
    fun pointsFollowTheReadmeExamples() {
        // README: points = 10 + (5.5 - zipf) * 20, clamped to 10..100
        assertEquals(10, Scoring.points(6.43))
        assertEquals(22, Scoring.points(4.9))   // glad
        assertEquals(100, Scoring.points(0.5))
        assertEquals("Eclectic", Scoring.tier(80))
        assertEquals("Rare", Scoring.tier(55))
        assertEquals("Uncommon", Scoring.tier(30))
        assertEquals("Common", Scoring.tier(29))
    }

    @Test
    fun judging() {
        val happy = bank.first { it.word == "happy" }
        assertEquals(Scoring.Verdict.Invalid, Scoring.judge("two words", happy))
        assertEquals(Scoring.Verdict.Invalid, Scoring.judge("", happy))
        assertEquals(Scoring.Verdict.SameWord, Scoring.judge(" Happy ", happy))
        assertEquals(Scoring.Verdict.NotListed, Scoring.judge("table", happy))
        val glad = Scoring.judge("GLAD", happy)
        assertTrue(glad is Scoring.Verdict.Scored && glad.points == 22)
    }

    @Test
    fun britishAndAmericanSpellings() {
        assertTrue("summarize" in Scoring.spellings("summarise"))
        assertTrue("colorless" in Scoring.spellings("colourless"))
        assertTrue("traveled" in Scoring.spellings("travelled"))
    }

    @Test
    fun seededGeneratorIsStable() {
        val a = SeededGenerator("daily-2026-12-04")
        val b = SeededGenerator("daily-2026-12-04")
        repeat(5) { assertEquals(a.next(), b.next()) }
    }
}
