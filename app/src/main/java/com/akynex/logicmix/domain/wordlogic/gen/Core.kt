package com.akynex.logicmix.domain.wordlogic.gen

/**
 * Deterministic generator randomness (xorshift64*). Not `java.util.Random`: its sequence is specified here, so the same
 * seed gives the same puzzles on every JVM/ART version and a catalog can be regenerated bit-for-bit.
 */
class DetRandom(seed: Long) {
    private var x: Long = (seed xor 0x2545F4914F6CDD1DL).let { if (it == 0L) 0x9E3779B97F4A7C15UL.toLong() else it }

    fun nextLong(): Long {
        x = x xor (x ushr 12); x = x xor (x shl 25); x = x xor (x ushr 27)
        return x * 0x2545F4914F6CDD1DL
    }

    /** Uniform in `0 until bound`. */
    fun nextInt(bound: Int): Int {
        require(bound > 0)
        return Math.floorMod(nextLong() ushr 1, bound.toLong()).toInt()
    }

    fun <T> pick(list: List<T>): T = list[nextInt(list.size)]

    fun <T> shuffled(list: Collection<T>): List<T> {
        val l = list.toMutableList()
        for (i in l.indices.reversed()) { val j = nextInt(i + 1); val t = l[i]; l[i] = l[j]; l[j] = t }
        return l
    }
}

/** Stable seed derivation (FNV-1a over UTF-8), independent of `String.hashCode` and of the platform. */
object Seeds {
    fun derive(vararg parts: Any?): Long {
        var h = -0x340d631b7bdddcdbL // FNV offset basis
        for (b in parts.joinToString("|").toByteArray(Charsets.UTF_8)) { h = h xor (b.toLong() and 0xff); h *= 0x100000001b3L }
        return h
    }
}

/** Version of each generator's algorithm. Changing a generator's output requires bumping its version. */
object GeneratorVersions {
    const val LADDER = "ladder-2"
    const val CIPHER = "cipher-1"
    const val CRYPTOGRAM = "crypto-2"
    const val REBUS = "rebus-1"
    const val PROVERBS = "proverbs-1"
    const val GROUPING = "group-1"
}

/** Work limit for searches: a node cap (deterministic, used by tests) and a wall-clock cap (safety on slow devices). */
class Budget(private val maxNodes: Int = 200_000, timeLimitMs: Long = 2_000) {
    private val deadline = System.nanoTime() + timeLimitMs * 1_000_000
    var nodes = 0
        private set

    /** Counts one unit of work; false once the budget is spent. */
    fun tick(): Boolean { nodes++; return nodes <= maxNodes && (nodes and 0x3ff != 0 || System.nanoTime() < deadline) }
    val exhausted: Boolean get() = nodes > maxNodes || System.nanoTime() >= deadline
}

/** Why a candidate was not produced; generators return this instead of throwing, so a bad seed just moves to the next one. */
sealed interface Generated<out T> {
    data class Ok<T>(val value: T, val attempts: Int) : Generated<T>
    data class Failed(val reason: String, val attempts: Int) : Generated<Nothing>
}
