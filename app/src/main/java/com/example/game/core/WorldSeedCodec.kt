package com.example.game.core

import kotlin.random.Random

/**
 * Parses, hashes, and formats player-provided world seeds deterministically so blank input
 * produces a fresh random seed and identical text/numeric seeds always recreate identical worlds.
 */
object WorldSeedCodec {
    /** Generates a positive 10-digit random seed suitable for display and sharing. */
    fun randomSeed(rng: Random = Random.Default): Long =
        rng.nextLong(100_000_000L, 9_999_999_999L)

    /**
     * Resolves a user-entered seed string:
     * - Blank/whitespace -> generates a fresh random seed.
     * - Numeric string (within Long range) -> parsed directly.
     * - Any text string -> hashed deterministically via 64-bit FNV-1a (positive).
     */
    fun resolveSeed(rawInput: String?, rng: Random = Random.Default): Long {
        val trimmed = rawInput?.trim().orEmpty()
        if (trimmed.isEmpty()) return randomSeed(rng)
        trimmed.toLongOrNull()?.let { return it }
        var hash = -3750763034362895579L // 0xcbf29ce484222325
        for (ch in trimmed) {
            hash = hash xor ch.code.toLong()
            hash *= 1099511628211L // 0x100000001b3
        }
        val positive = hash and Long.MAX_VALUE
        return if (positive == 0L) 1L else positive
    }
}
