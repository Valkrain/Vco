package com.example.game.core

import java.security.SecureRandom
import kotlin.random.Random

/**
 * Generates memorable, distinct 'Adjective Verb' world names when the user leaves the name blank.
 * Enforces strict collision avoidance across all existing local slots, external backups, and
 * previously generated names, while also avoiding immediate reuse of recently picked words.
 */
object WorldNameGenerator {

    internal val ADJECTIVES: List<String> = listOf(
        "Amber", "Ancient", "Arcane", "Ashen", "Astral", "Azure", "Basalt", "Blazing",
        "Blessed", "Boreal", "Brazen", "Bright", "Brisk", "Bronze", "Calm", "Celestial",
        "Cobalt", "Copper", "Coral", "Cosmic", "Crimson", "Crystal", "Cursed", "Dappled",
        "Daring", "Dusk", "Ebon", "Elder", "Emerald", "Endless", "Eternal", "Fabled",
        "Feral", "Fierce", "Flint", "Frozen", "Gilded", "Glacial", "Gleaming", "Golden",
        "Grand", "Granite", "Grim", "Hallowed", "Hidden", "Hollow", "Humble", "Icy",
        "Immortal", "Iron", "Ivory", "Jade", "Keen", "Lively", "Lone", "Lost",
        "Lucid", "Lunar", "Lush", "Mighty", "Misty", "Molten", "Mossy", "Mystic",
        "Nebula", "Noble", "Nordic", "Oaken", "Obsidian", "Opal", "Pale", "Phantom",
        "Primal", "Prism", "Pure", "Quartz", "Quiet", "Radiant", "Rapid", "Relic",
        "Rising", "Roaring", "Royal", "Ruby", "Runic", "Rustic", "Sacred", "Sapphire",
        "Scarlet", "Sculk", "Secret", "Serene", "Shadow", "Shining", "Silent", "Silver",
        "Skyward", "Slumbering", "Smoky", "Solar", "Solitary", "Spectral", "Starlit", "Steadfast",
        "Stone", "Stormy", "Sunlit", "Sunken", "Swift", "Timber", "Tranquil", "Twilight",
        "Umber", "Untamed", "Valiant", "Verdant", "Vibrant", "Vigilant", "Void", "Wandering",
        "Wild", "Windy", "Winter", "Wise", "Woven", "Zealous",
    )

    internal val VERBS: List<String> = listOf(
        "Ascend", "Awaken", "Beacon", "Beckon", "Blaze", "Bloom", "Bound", "Brave",
        "Break", "Breathe", "Build", "Burn", "Burst", "Carve", "Cascade", "Cast",
        "Charge", "Chase", "Claim", "Climb", "Coil", "Craft", "Crest", "Cross",
        "Crown", "Dance", "Dash", "Dawn", "Delve", "Dive", "Dream", "Drift",
        "Drive", "Dwell", "Echo", "Emerge", "Endure", "Erupt", "Etch", "Evolve",
        "Expand", "Explore", "Fathom", "Feast", "Flare", "Float", "Flow", "Fly",
        "Forge", "Found", "Gather", "Gaze", "Gleam", "Glide", "Glow", "Grasp",
        "Grow", "Guard", "Guide", "Harvest", "Haunt", "Heal", "Hover", "Howl",
        "Hunt", "Ignite", "Journey", "Jump", "Keep", "Kindle", "Launch", "Leap",
        "Lift", "Linger", "Loom", "Mend", "Merge", "Mine", "Mingle", "Mount",
        "Orbit", "Pave", "Peer", "Pierce", "Pioneer", "Pledge", "Plunge", "Poise",
        "Prevail", "Propel", "Pulse", "Pursue", "Quake", "Quest", "Radiate", "Rally",
        "Reach", "Reap", "Rebuild", "Reclaim", "Reforge", "Reign", "Rekindle", "Rest",
        "Return", "Revive", "Ride", "Ripple", "Rise", "Roam", "Roar", "Root",
        "Sail", "Scale", "Scatter", "Sculpt", "Search", "Seek", "Settle", "Shape",
        "Shatter", "Shield", "Shift", "Shiver", "Sift", "Sing", "Skim", "Smelt",
        "Soar", "Sow", "Spark", "Spin", "Sprout", "Stand", "Steer", "Stride",
        "Strike", "Strive", "Surge", "Survive", "Sweep", "Swell", "Swim", "Swoop",
        "Tame", "Tend", "Thrive", "Thunder", "Till", "Tower", "Trace", "Track",
        "Trail", "Tread", "Triumph", "Unfurl", "Unite", "Venture", "Vibrate", "Voyage",
        "Wake", "Wander", "Ward", "Watch", "Weave", "Whirl", "Whisper", "Wield",
        "Wing", "Withstand", "Wonder", "Wrest", "Yield",
    )

    private val secureRng = SecureRandom()
    private val recentAdjectives = ArrayDeque<String>()
    private val recentVerbs = ArrayDeque<String>()
    private const val RECENT_WINDOW = 16
    private const val MAX_NAME_LEN = 28

    fun sanitizeUserInput(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw.trim()
            .replace(Regex("\\s+"), " ")
            .take(MAX_NAME_LEN)
            .trim()
    }

    fun resolveName(
        rawInput: String?,
        existingNames: Collection<String>,
        rng: Random? = null,
    ): String {
        val cleaned = sanitizeUserInput(rawInput)
        if (cleaned.isNotEmpty()) return cleaned
        return generateUnique(existingNames, rng)
    }

    @Synchronized
    fun generateUnique(
        existingNames: Collection<String> = emptyList(),
        rng: Random? = null,
    ): String {
        val forbidden = existingNames
            .asSequence()
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        fun nextInt(bound: Int): Int = rng?.nextInt(bound) ?: secureRng.nextInt(bound)

        // Phase 1: Random sampling avoiding both full-name collisions and recently used words
        repeat(512) {
            val adj = ADJECTIVES[nextInt(ADJECTIVES.size)]
            val verb = VERBS[nextInt(VERBS.size)]
            if (adj in recentAdjectives || verb in recentVerbs) return@repeat
            val candidate = "$adj $verb"
            if (candidate.lowercase() !in forbidden) {
                rememberWords(adj, verb)
                return candidate
            }
        }

        // Phase 2: Random sampling avoiding full-name collisions without recent-word restriction
        repeat(512) {
            val adj = ADJECTIVES[nextInt(ADJECTIVES.size)]
            val verb = VERBS[nextInt(VERBS.size)]
            val candidate = "$adj $verb"
            if (candidate.lowercase() !in forbidden) {
                rememberWords(adj, verb)
                return candidate
            }
        }

        // Phase 3: Deterministic shuffled scan across the entire Adjective x Verb matrix
        val adjStart = nextInt(ADJECTIVES.size)
        val verbStart = nextInt(VERBS.size)
        for (aOffset in ADJECTIVES.indices) {
            val adj = ADJECTIVES[(adjStart + aOffset) % ADJECTIVES.size]
            for (vOffset in VERBS.indices) {
                val verb = VERBS[(verbStart + vOffset) % VERBS.size]
                val candidate = "$adj $verb"
                if (candidate.lowercase() !in forbidden) {
                    rememberWords(adj, verb)
                    return candidate
                }
            }
        }

        // Exhaustion fallback (only possible if >22,000 worlds exist simultaneously)
        val baseAdj = ADJECTIVES[nextInt(ADJECTIVES.size)]
        val baseVerb = VERBS[nextInt(VERBS.size)]
        var suffix = 2
        while (true) {
            val candidate = "$baseAdj $baseVerb $suffix"
            if (candidate.lowercase() !in forbidden) return candidate
            suffix++
        }
    }

    private fun rememberWords(adj: String, verb: String) {
        recentAdjectives.addLast(adj)
        if (recentAdjectives.size > RECENT_WINDOW) recentAdjectives.removeFirst()
        recentVerbs.addLast(verb)
        if (recentVerbs.size > RECENT_WINDOW) recentVerbs.removeFirst()
    }
}
