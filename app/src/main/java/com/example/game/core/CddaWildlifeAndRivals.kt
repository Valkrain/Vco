package com.example.game.core

/** Ecological & behavioral disposition of non-zombie CDDA wildlife and Cataclysm rival threats. */
enum class WildDisposition {
    PREY,
    PREDATOR,
    MUTANT,
    ALIEN,
}

/** High-level AI state for non-zombie CDDA creatures. */
enum class WildAiState {
    GRAZING,
    WANDER,
    STALKING,
    CHASING,
    FLEEING,
    HOVER_SWOOP,
    BRAWLING_ZOMBIE,
}

/** Four iconic CDDA non-zombie species with distinct cel-shaded silhouettes, acoustics, and behaviors. */
enum class CddaWildSpecies(
    val id: String,
    val label: String,
    val disposition: WildDisposition,
    val maxHp: Float,
    val walkSpeed: Float,
    val sprintSpeed: Float,
    val attackDamage: Float,
    val attackCooldown: Float,
    val attackRange: Float,
    val sightRange: Float,
    val hearRange: Float,
    val hoverHeight: Float,
    val bodyScale: Float,
    val widthScale: Float,
    val fightsZombies: Boolean,
    val fearsFireAndGunfire: Boolean,
    val venomPainOnHit: Float,
    val bleedChance: Float,
    val accentHex: Long,
) {
    DEER(
        id = "deer",
        label = "White-Tail Deer",
        disposition = WildDisposition.PREY,
        maxHp = 28f,
        walkSpeed = 2.1f,
        sprintSpeed = 7.4f,
        attackDamage = 4f,
        attackCooldown = 1.4f,
        attackRange = 1.5f,
        sightRange = 20f,
        hearRange = 24f,
        hoverHeight = 0f,
        bodyScale = 1.06f,
        widthScale = 0.84f,
        fightsZombies = false,
        fearsFireAndGunfire = true,
        venomPainOnHit = 0f,
        bleedChance = 0.05f,
        accentHex = 0xFFC88A52,
    ),
    WOLF(
        id = "wolf",
        label = "Timber Wolf",
        disposition = WildDisposition.PREDATOR,
        maxHp = 34f,
        walkSpeed = 2.7f,
        sprintSpeed = 6.6f,
        attackDamage = 9f,
        attackCooldown = 1.15f,
        attackRange = 1.75f,
        sightRange = 19f,
        hearRange = 22f,
        hoverHeight = 0f,
        bodyScale = 0.84f,
        widthScale = 0.78f,
        fightsZombies = true,
        fearsFireAndGunfire = true,
        venomPainOnHit = 2f,
        bleedChance = 0.35f,
        accentHex = 0xFF94A3B8,
    ),
    GIANT_WASP(
        id = "giant_wasp",
        label = "Giant Wasp",
        disposition = WildDisposition.MUTANT,
        maxHp = 26f,
        walkSpeed = 3.8f,
        sprintSpeed = 7.3f,
        attackDamage = 11f,
        attackCooldown = 0.95f,
        attackRange = 1.9f,
        sightRange = 22f,
        hearRange = 16f,
        hoverHeight = 0.82f,
        bodyScale = 0.92f,
        widthScale = 0.96f,
        fightsZombies = true,
        fearsFireAndGunfire = false,
        venomPainOnHit = 14f,
        bleedChance = 0.25f,
        accentHex = 0xFFFACC15,
    ),
    MI_GO(
        id = "mi_go",
        label = "Mi-Go",
        disposition = WildDisposition.ALIEN,
        maxHp = 72f,
        walkSpeed = 3.5f,
        sprintSpeed = 6.9f,
        attackDamage = 15f,
        attackCooldown = 1.05f,
        attackRange = 2.15f,
        sightRange = 24f,
        hearRange = 22f,
        hoverHeight = 0f,
        bodyScale = 1.20f,
        widthScale = 0.96f,
        fightsZombies = true,
        fearsFireAndGunfire = false,
        venomPainOnHit = 8f,
        bleedChance = 0.55f,
        accentHex = 0xFFE879F9,
    ),
}

/** Live non-zombie wildlife or Cataclysm rival creature instance. */
data class CddaWildEntity(
    val id: Int,
    val species: CddaWildSpecies,
    var x: Float,
    var y: Float,
    var z: Float,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var vz: Float = 0f,
    var yaw: Float = 0f,
    var hp: Float = species.maxHp,
    val maxHp: Float = species.maxHp,
    var aiState: WildAiState = WildAiState.WANDER,
    var animPhase: Float = 0f,
    var wingPhase: Float = 0f,
    var attackAnim: Float = 0f,
    var attackCooldown: Float = 0f,
    var hurtFlash: Float = 0f,
    var fearTimer: Float = 0f,
    var grazeTimer: Float = 0f,
    var mimicCooldown: Float = 4f,
    var mimicGlowAnim: Float = 0f,
    var wanderAngle: Float = 0f,
    var wanderTimer: Float = 2.5f,
    var targetZombieId: Int = -1,
    val appearanceSeed: Int = id * 37,
) {
    val isDead: Boolean get() = hp <= 0f
}

/** Non-reviving wildlife/mutant corpse harvestable via Vicinity or Butchery. */
data class CddaWildCorpse(
    val id: Int,
    val species: CddaWildSpecies,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    var ageSeconds: Float = 0f,
    var isButchered: Boolean = false,
)

/** Biome spawn weights, Mi-Go mimicry phrases, and butcher yields for non-zombie CDDA species. */
object CddaWildRules {
    val MIGO_MIMIC_PHRASES = listOf(
        "\"Hey... over here...\"",
        "\"Wait! Don't shoot!\"",
        "\"Is anyone still alive?\"",
        "\"Help me... my leg...\"",
        "\"Come inside, it's safe...\"",
    )

    /** District-weighted spawn table for non-zombie wildlife & rivals. */
    fun spawnWeightsForDistrict(district: UrbanDistrict): Map<CddaWildSpecies, Int> = when (district) {
        UrbanDistrict.WOODS, UrbanDistrict.FOREST -> mapOf(
            CddaWildSpecies.DEER to 44,
            CddaWildSpecies.WOLF to 30,
            CddaWildSpecies.GIANT_WASP to 18,
            CddaWildSpecies.MI_GO to 8,
        )
        UrbanDistrict.SWAMP -> mapOf(
            CddaWildSpecies.DEER to 12,
            CddaWildSpecies.WOLF to 14,
            CddaWildSpecies.GIANT_WASP to 52,
            CddaWildSpecies.MI_GO to 22,
        )
        UrbanDistrict.FIELD, UrbanDistrict.FARM, UrbanDistrict.RANCH -> mapOf(
            CddaWildSpecies.DEER to 52,
            CddaWildSpecies.WOLF to 26,
            CddaWildSpecies.GIANT_WASP to 16,
            CddaWildSpecies.MI_GO to 6,
        )
        UrbanDistrict.SOCIAL -> mapOf(
            CddaWildSpecies.DEER to 18,
            CddaWildSpecies.WOLF to 10,
            CddaWildSpecies.GIANT_WASP to 58,
            CddaWildSpecies.MI_GO to 14,
        )
        UrbanDistrict.DERELICT, UrbanDistrict.INDUSTRIAL -> mapOf(
            CddaWildSpecies.DEER to 0,
            CddaWildSpecies.WOLF to 18,
            CddaWildSpecies.GIANT_WASP to 46,
            CddaWildSpecies.MI_GO to 36,
        )
        else -> mapOf(
            CddaWildSpecies.DEER to 10,
            CddaWildSpecies.WOLF to 15,
            CddaWildSpecies.GIANT_WASP to 55,
            CddaWildSpecies.MI_GO to 20,
        )
    }

    /** Harvest yields when field-butchering a non-zombie wildlife or mutant corpse. */
    fun butcherYields(species: CddaWildSpecies): List<Pair<Int, Int>> = when (species) {
        CddaWildSpecies.DEER -> listOf(
            ItemId.RAW_BEEF to 4,
            ItemId.RAW_HIDE to 3,
            ItemId.ANIMAL_BONE to 3,
            ItemId.SINEW to 2,
            ItemId.FAT_TALLOW to 2,
        )
        CddaWildSpecies.WOLF -> listOf(
            ItemId.RAW_BEEF to 2,
            ItemId.RAW_HIDE to 2,
            ItemId.ANIMAL_BONE to 2,
            ItemId.SINEW to 2,
        )
        CddaWildSpecies.GIANT_WASP -> listOf(
            ItemId.SERUM_CHITIN to 1,
            ItemId.CHEMICAL_REAGENT to 1,
            ItemId.SINEW to 1,
        )
        CddaWildSpecies.MI_GO -> listOf(
            ItemId.SERUM_CHITIN to 1,
            ItemId.CHEMICAL_REAGENT to 2,
            ItemId.MUTAGEN_VIAL to 1,
        )
    }
}
