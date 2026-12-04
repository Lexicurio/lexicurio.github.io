package com.lexicurio.app.game

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.temporal.ChronoUnit
import java.util.UUID

/** Everyone gets the same seven words for a UTC day, the same seven as on iPhone. */
object DailyPuzzle {
    private val launchDay: LocalDate = LocalDate.of(2026, 11, 24)

    fun today(now: Instant = Instant.now()): LocalDate = now.atZone(ZoneOffset.UTC).toLocalDate()

    fun dayKey(day: LocalDate = today()): String = day.toString() // yyyy-MM-dd

    /** Daily puzzle number, counting from launch day (No. 1 on 2026-11-24). */
    fun number(day: LocalDate = today()): Int = ChronoUnit.DAYS.between(launchDay, day).toInt() + 1

    fun dayForNumber(n: Int): LocalDate = launchDay.plusDays((n - 1).toLong())

    val nextReset: Instant get() = today().plusDays(1).atStartOfDay(ZoneOffset.UTC).toInstant()

    fun words(day: String, bank: List<Entry> = WordBank.entries): List<Entry> = pick("daily-$day", bank)

    fun practiceWords(bank: List<Entry> = WordBank.entries): List<Entry> =
        pick("practice-" + UUID.randomUUID().toString().uppercase(), bank)

    private fun pick(seed: String, bank: List<Entry>): List<Entry> {
        val rng = SeededGenerator(seed)
        val pool = bank.toMutableList()
        val out = mutableListOf<Entry>()
        while (out.size < Scoring.ROUNDS && pool.isNotEmpty()) {
            out += pool.removeAt((rng.next() % pool.size.toULong()).toInt())
        }
        return out
    }
}

/** FNV-1a seed + SplitMix64. Bit-for-bit the same as the iPhone app's generator. */
class SeededGenerator(seed: String) {
    private var state: ULong

    init {
        var h = 0xcbf29ce484222325uL
        for (b in seed.toByteArray(Charsets.UTF_8)) {
            h = h xor b.toUByte().toULong()
            h *= 0x100000001b3uL
        }
        state = h
    }

    fun next(): ULong {
        state += 0x9e3779b97f4a7c15uL
        var z = state
        z = (z xor (z shr 30)) * 0xbf58476d1ce4e5b9uL
        z = (z xor (z shr 27)) * 0x94d049bb133111ebuL
        return z xor (z shr 31)
    }
}
