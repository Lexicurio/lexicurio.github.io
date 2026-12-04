package com.lexicurio.app.game

import android.content.Context
import org.json.JSONArray
import kotlin.math.max
import kotlin.math.min

/**
 * One headword and its accepted synonyms. Each synonym carries a Zipf frequency:
 * roughly log10 of how often it appears per billion words (6 = everyday, 1 = very rare).
 * The same words.json as the iPhone app.
 */
data class Entry(val word: String, val partOfSpeech: String, val synonyms: Map<String, Double>) {
    val partOfSpeechName: String
        get() = when (partOfSpeech) { "a" -> "adjective"; "v" -> "verb"; else -> "noun" }

    /** The rarest accepted synonyms, rarest first, with their points. */
    fun rarest(n: Int): List<Pair<String, Int>> =
        synonyms.entries.sortedBy { it.value }.take(n).map { it.key to Scoring.points(it.value) }
}

object WordBank {
    @Volatile private var loaded: List<Entry>? = null

    val entries: List<Entry> get() = loaded ?: emptyList()

    fun load(context: Context) {
        if (loaded != null) return
        val json = context.assets.open("words.json").bufferedReader().use { it.readText() }
        loaded = parse(json)
    }

    /** Parses words.json and sorts by headword, as the iPhone app does, so daily picks match. */
    fun parse(json: String): List<Entry> {
        val array = JSONArray(json)
        val out = ArrayList<Entry>(array.length())
        for (i in 0 until array.length()) {
            val o = array.getJSONObject(i)
            val syn = o.getJSONObject("syn")
            val map = HashMap<String, Double>(syn.length())
            for (key in syn.keys()) map[key] = syn.getDouble(key)
            out += Entry(o.getString("w"), o.getString("pos"), map)
        }
        return out.sortedBy { it.word }
    }

    fun find(word: String): Entry? = entries.firstOrNull { it.word == word }
}

object Scoring {
    const val ROUNDS = 7
    const val MAX_PER_ROUND = 100

    /** 10 points for an everyday word, rising to 100 for an eclectic one. */
    fun points(zipf: Double): Int =
        max(10, min(MAX_PER_ROUND, Math.round(10 + (5.5 - zipf) * 20).toInt()))

    fun tier(points: Int): String = when {
        points >= 80 -> "Eclectic"
        points >= 55 -> "Rare"
        points >= 30 -> "Uncommon"
        else -> "Common"
    }

    sealed interface Verdict {
        data class Scored(val points: Int, val zipf: Double) : Verdict
        data object SameWord : Verdict
        data object NotListed : Verdict
        data object Invalid : Verdict
    }

    fun normalize(raw: String): String = raw.trim().lowercase(java.util.Locale.ROOT)

    fun judge(raw: String, entry: Entry): Verdict {
        val guess = normalize(raw)
        if (guess.isEmpty() || !guess.all { it in 'a'..'z' }) return Verdict.Invalid
        if (guess == entry.word) return Verdict.SameWord
        for (form in spellings(guess)) {
            entry.synonyms[form]?.let { z -> return Verdict.Scored(points(z), z) }
        }
        return Verdict.NotListed
    }

    private val suffixSwaps = listOf(
        "ise" to "ize", "ize" to "ise", "isation" to "ization", "ization" to "isation",
        "yse" to "yze", "yze" to "yse", "our" to "or", "or" to "our",
        "tre" to "ter", "ter" to "tre", "ogue" to "og", "og" to "ogue",
        "ised" to "ized", "ized" to "ised", "ising" to "izing", "izing" to "ising",
        "lled" to "led", "led" to "lled", "lling" to "ling", "ling" to "lling",
    )

    /**
     * The guess plus its British/American spelling twins, so "summarise" counts
     * when the list has "summarize" and "colourless" when it has "colorless".
     */
    fun spellings(word: String): List<String> {
        val forms = mutableListOf(word)
        for ((from, to) in suffixSwaps) {
            if (word.endsWith(from)) forms += word.dropLast(from.length) + to
        }
        for ((from, to) in listOf("our" to "or", "or" to "our")) {
            if (word.contains(from) && !word.endsWith(from)) forms += word.replace(from, to)
        }
        return forms
    }
}
