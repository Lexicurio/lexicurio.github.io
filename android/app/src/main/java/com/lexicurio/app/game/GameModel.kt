package com.lexicurio.app.game

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel

data class Answer(
    val round: Int,
    val headword: String,
    val guess: String,
    val points: Int,
    val zipf: Double?,
    val note: String?,
)

enum class Phase { Intro, Round, Result, Final }

class GameModel(app: Application) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("lexicurio", Context.MODE_PRIVATE)

    var phase by mutableStateOf(Phase.Intro); private set
    var ranked by mutableStateOf(true); private set
    var day by mutableStateOf(DailyPuzzle.dayKey()); private set
    var words by mutableStateOf<List<Entry>>(emptyList()); private set
    var index by mutableStateOf(0); private set
    var answers by mutableStateOf<List<Answer>>(emptyList()); private set
    var hint by mutableStateOf<String?>(null); private set

    /** Bumped when a ranked game is saved, so the intro card re-reads today's score. */
    var savedVersion by mutableStateOf(0); private set

    init { WordBank.load(app) }

    val current: Entry? get() = words.getOrNull(index)
    val total: Int get() = answers.sumOf { it.points }
    val lastAnswer: Answer? get() = answers.lastOrNull()

    fun rankedScore(day: String): Int? =
        if (prefs.contains("lx.done.$day")) prefs.getInt("lx.done.$day", 0) else null

    val playedToday: Boolean get() = rankedScore(DailyPuzzle.dayKey()) != null

    fun start() {
        day = DailyPuzzle.dayKey()
        ranked = !playedToday
        words = if (ranked) DailyPuzzle.words(day) else DailyPuzzle.practiceWords()
        index = 0; answers = emptyList(); hint = null
        phase = Phase.Round
    }

    fun startPractice() {
        ranked = false
        words = DailyPuzzle.practiceWords()
        index = 0; answers = emptyList(); hint = null
        phase = Phase.Round
    }

    /** Returns an error to show without using up the round, or null when the guess was locked in. */
    fun submit(text: String): String? {
        val entry = current ?: return null
        val guess = Scoring.normalize(text)
        val answer = when (val v = Scoring.judge(text, entry)) {
            Scoring.Verdict.Invalid -> return "Use a single word with letters only."
            Scoring.Verdict.SameWord -> Answer(index, entry.word, guess, 0, null, "That is the word itself.")
            Scoring.Verdict.NotListed ->
                Answer(index, entry.word, guess, 0, null, "“$guess” is not listed as a synonym of ${entry.word}.")
            is Scoring.Verdict.Scored -> Answer(index, entry.word, guess, v.points, v.zipf, null)
        }
        answers = answers + answer
        hint = null
        phase = Phase.Result
        return null
    }

    /** Advances; returns true when the game just finished. */
    fun next(): Boolean {
        if (index >= Scoring.ROUNDS - 1) {
            phase = Phase.Final
            if (ranked) {
                prefs.edit().putInt("lx.done.$day", total).apply()
                savedVersion++
            }
            return true
        }
        index++
        phase = Phase.Round
        return false
    }

    fun backToIntro() { phase = Phase.Intro }

    /** A hint for practice games: first letter and length of the rarest synonym. */
    fun revealHint() {
        val rare = current?.rarest(1)?.firstOrNull() ?: return
        hint = "Starts with “${rare.first.take(1).uppercase()}”, ${rare.first.length} letters, worth ${rare.second}."
    }
}
