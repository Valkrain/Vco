package com.example.game.render

import android.opengl.GLES30
import android.opengl.Matrix
import com.example.game.core.AcidPoolNode
import com.example.game.core.AnimalCorpseState
import com.example.game.core.AnimalKind
import com.example.game.core.BodyType
import com.example.game.core.ButcheryStage
import com.example.game.core.CddaTileId
import com.example.game.core.LimbZone
import com.example.game.core.TileId
import com.example.game.core.VoxelLightEngine
import com.example.game.core.ZombieAiState
import com.example.game.core.ZombieCorpseState
import com.example.game.core.ZombieEntityState
import com.example.game.core.ZombieVariant
import com.example.game.sim.GameSimulation
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Cel-shaded articulated voxel rig renderer for all seven Cataclysm zombie archetypes
 * (Shambler, Runner, Grabber, Brute, Acid Spitter, Electric Shocker, Armored Hulk),
 * with deterministic per-zombie color/texture palettes (4 curated palettes per variant),
 * distinct 3D silhouettes, caustic acid pools, downed corpses, and crushed pulped remains.
 */
internal object ZombieRigRenderer {

    data class ZombiePalette(
        val faceTile: Int,
        val skinTile: Int,
        val shirtTile: Int,
        val torsoSideTile: Int,
        val pantsTile: Int,
        val accentTile: Int,
        val eyeTile: Int,
    )

    fun drawZombiesAndCorpses(host: VoxelRenderer, sim: GameSimulation) {
        val sys = sim.zombieAndStealthSystem
        val clouds = sim.farmingAndFireSystem.smokeClouds
        val animalCorpses = sim.cddaButchery.animalCorpses
        if (sys.zombies.isEmpty() && sys.corpses.isEmpty() && animalCorpses.isEmpty() && sys.acidPools.isEmpty() && clouds.isEmpty()) return

        for (z in sys.zombies) {
            drawZombie(host, sim, z)
        }
        for (c in sys.corpses) {
            drawCorpse(host, sim, c)
        }
        for (ac in animalCorpses) {
            drawAnimalCorpse(host, sim, ac)
        }
        for (pool in sys.acidPools) {
            drawAcidPool(host, sim, pool)
        }
        if (clouds.isNotEmpty()) {
            drawSmokeClouds(host, sim)
        }
    }

    /**
     * Selects one of 4 deterministic cel-shaded material palettes per zombie variant using
     * [appearanceSeed], pairing each archetype's dedicated face, skin, attire, and mutation
     * textures so every zombie variant is unmistakably distinct while crowds still vary naturally.
     */
    internal fun paletteFor(variant: ZombieVariant, appearanceSeed: Int): ZombiePalette {
        val idx = (appearanceSeed and 0x7FFFFFFF) % 4
        return when (variant) {
            ZombieVariant.SHAMBLER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHAMBLER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_FLANNEL,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_FLANNEL,
                    pantsTile = CddaTileId.ZOMBIE_SHAMBLER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHAMBLER_ACCENT,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHAMBLER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN_PALE,
                    shirtTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_DENIM,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_DENIM,
                    pantsTile = CddaTileId.ZOMBIE_SHAMBLER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHAMBLER_ACCENT,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHAMBLER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_HOODIE,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_HOODIE,
                    pantsTile = CddaTileId.ZOMBIE_GRABBER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHAMBLER_ACCENT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHAMBLER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN_PALE,
                    shirtTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_FLANNEL,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_DENIM,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHAMBLER_ACCENT,
                    eyeTile = TileId.SWATCH_GOLD,
                )
            }
            ZombieVariant.RUNNER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_RUNNER_FACE,
                    skinTile = CddaTileId.ZOMBIE_RUNNER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_ORANGE,
                    torsoSideTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_ORANGE,
                    pantsTile = CddaTileId.ZOMBIE_RUNNER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_RUNNER_ACCENT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_RUNNER_FACE,
                    skinTile = CddaTileId.ZOMBIE_RUNNER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_TEAL,
                    torsoSideTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_TEAL,
                    pantsTile = CddaTileId.ZOMBIE_RUNNER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_RUNNER_ACCENT,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_RUNNER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN_PALE,
                    shirtTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_ORANGE,
                    torsoSideTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_ORANGE,
                    pantsTile = CddaTileId.ZOMBIE_SHAMBLER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_RUNNER_ACCENT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_RUNNER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_TEAL,
                    torsoSideTile = CddaTileId.ZOMBIE_RUNNER_JERSEY_TEAL,
                    pantsTile = CddaTileId.ZOMBIE_RUNNER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_RUNNER_ACCENT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
            }
            ZombieVariant.GRABBER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_GRABBER_FACE,
                    skinTile = CddaTileId.ZOMBIE_GRABBER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_GRABBER_VEST,
                    torsoSideTile = CddaTileId.ZOMBIE_GRABBER_VEST,
                    pantsTile = CddaTileId.ZOMBIE_GRABBER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_GRABBER_ACCENT,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_GRABBER_FACE,
                    skinTile = CddaTileId.ZOMBIE_GRABBER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_GRABBER_VEST,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_HOODIE,
                    pantsTile = CddaTileId.ZOMBIE_GRABBER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_GRABBER_ACCENT,
                    eyeTile = TileId.SWATCH_GLOW_GREEN,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_GRABBER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_GRABBER_VEST,
                    torsoSideTile = CddaTileId.ZOMBIE_GRABBER_VEST,
                    pantsTile = CddaTileId.ZOMBIE_SHAMBLER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_GRABBER_ACCENT,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_GRABBER_FACE,
                    skinTile = CddaTileId.ZOMBIE_GRABBER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_GRABBER_VEST,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_DENIM,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_GRABBER_ACCENT,
                    eyeTile = TileId.SWATCH_GOLD,
                )
            }
            ZombieVariant.BRUTE -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BRUTE_FACE,
                    skinTile = CddaTileId.ZOMBIE_BRUTE_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BRUTE_ARMOR,
                    eyeTile = TileId.SWATCH_VOID,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BRUTE_FACE,
                    skinTile = CddaTileId.ZOMBIE_BRUTE_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_BRUTE_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BRUTE_ARMOR,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BRUTE_FACE,
                    skinTile = CddaTileId.ZOMBIE_BRUTE_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_HOODIE,
                    pantsTile = CddaTileId.ZOMBIE_GRABBER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BRUTE_ARMOR,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BRUTE_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BRUTE_ARMOR,
                    eyeTile = TileId.SWATCH_VOID,
                )
            }
            ZombieVariant.SPITTER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SPITTER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SPITTER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SPITTER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SPITTER_SAC,
                    eyeTile = TileId.SWATCH_GLOW_GREEN,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SPITTER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SPITTER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SPITTER_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_SPITTER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SPITTER_SAC,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SPITTER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SPITTER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_GRABBER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SPITTER_SAC,
                    eyeTile = TileId.SWATCH_GLOW_GREEN,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SPITTER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SPITTER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SPITTER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SPITTER_SAC,
                    eyeTile = TileId.SWATCH_GLOW_GREEN,
                )
            }
            ZombieVariant.SHOCKER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHOCKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHOCKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHOCKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SHOCKER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SHOCKER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHOCKER_COIL,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHOCKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHOCKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHOCKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SHOCKER_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_SHOCKER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHOCKER_COIL,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHOCKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHOCKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHOCKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SHOCKER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHOCKER_COIL,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SHOCKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHOCKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHOCKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SHOCKER_COIL,
                    pantsTile = CddaTileId.ZOMBIE_SHOCKER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SHOCKER_COIL,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
            }
            ZombieVariant.HULK -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_HULK_FACE,
                    skinTile = CddaTileId.ZOMBIE_HULK_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_HULK_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_HULK_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_HULK_PANTS,
                    accentTile = CddaTileId.ZOMBIE_HULK_ARMOR,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_HULK_FACE,
                    skinTile = CddaTileId.ZOMBIE_HULK_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_HULK_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_HULK_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_HULK_PANTS,
                    accentTile = CddaTileId.ZOMBIE_HULK_ARMOR,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_HULK_FACE,
                    skinTile = CddaTileId.ZOMBIE_HULK_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_HULK_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_HULK_ARMOR,
                    pantsTile = CddaTileId.ZOMBIE_HULK_PANTS,
                    accentTile = CddaTileId.ZOMBIE_HULK_ARMOR,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_HULK_FACE,
                    skinTile = CddaTileId.ZOMBIE_BRUTE_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_HULK_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_HULK_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_HULK_PANTS,
                    accentTile = CddaTileId.ZOMBIE_HULK_ARMOR,
                    eyeTile = TileId.SWATCH_FIRE,
                )
            }
            ZombieVariant.SCREAMER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SCREAMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SCREAMER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SCREAMER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SCREAMER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SCREAMER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SCREAMER_THROAT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SCREAMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN_PALE,
                    shirtTile = CddaTileId.ZOMBIE_SCREAMER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SCREAMER_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_SCREAMER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SCREAMER_THROAT,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SCREAMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SCREAMER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SHAMBLER_SHIRT_HOODIE,
                    torsoSideTile = CddaTileId.ZOMBIE_SCREAMER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_RUNNER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SCREAMER_THROAT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SCREAMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_WOUNDED_FLESH,
                    shirtTile = CddaTileId.ZOMBIE_SCREAMER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SCREAMER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SHAMBLER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SCREAMER_THROAT,
                    eyeTile = TileId.SWATCH_FIRE,
                )
            }
            ZombieVariant.SMOKER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SMOKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SMOKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SMOKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SMOKER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SMOKER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SMOKER_COAL,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SMOKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SMOKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_SMOKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SMOKER_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_BRUTE_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SMOKER_COAL,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SMOKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SMOKER_COAL,
                    shirtTile = CddaTileId.ZOMBIE_SMOKER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SMOKER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SMOKER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SMOKER_COAL,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_SMOKER_FACE,
                    skinTile = CddaTileId.ZOMBIE_SMOKER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BRUTE_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_SMOKER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SMOKER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_SMOKER_COAL,
                    eyeTile = TileId.SWATCH_FIRE,
                )
            }
            ZombieVariant.BOOMER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BOOMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_BOOMER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BOOMER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_BOOMER_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_BOOMER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BOOMER_BILE,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BOOMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_BOOMER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BOOMER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_BOOMER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_SHAMBLER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BOOMER_BILE,
                    eyeTile = TileId.SWATCH_GLOW_GREEN,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BOOMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_BOOMER_BILE,
                    shirtTile = CddaTileId.ZOMBIE_BOOMER_TORSO,
                    torsoSideTile = CddaTileId.ZOMBIE_BOOMER_SKIN,
                    pantsTile = CddaTileId.ZOMBIE_BOOMER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BOOMER_BILE,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_BOOMER_FACE,
                    skinTile = CddaTileId.ZOMBIE_BOOMER_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_BOOMER_BILE,
                    torsoSideTile = CddaTileId.ZOMBIE_BOOMER_TORSO,
                    pantsTile = CddaTileId.ZOMBIE_BOOMER_PANTS,
                    accentTile = CddaTileId.ZOMBIE_BOOMER_BILE,
                    eyeTile = TileId.SWATCH_GLOW_GREEN,
                )
            }
            ZombieVariant.NECROMANCER -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_NECRO_FACE,
                    skinTile = CddaTileId.ZOMBIE_NECRO_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_NECRO_ROBE,
                    torsoSideTile = CddaTileId.ZOMBIE_NECRO_ROBE,
                    pantsTile = CddaTileId.ZOMBIE_NECRO_SKIRT,
                    accentTile = CddaTileId.ZOMBIE_NECRO_RUNE,
                    eyeTile = TileId.SWATCH_VOID,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_NECRO_FACE,
                    skinTile = CddaTileId.ZOMBIE_NECRO_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_NECRO_ROBE,
                    torsoSideTile = CddaTileId.ZOMBIE_NECRO_SKIRT,
                    pantsTile = CddaTileId.ZOMBIE_NECRO_SKIRT,
                    accentTile = CddaTileId.ZOMBIE_NECRO_RUNE,
                    eyeTile = TileId.SWATCH_VOID,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_NECRO_FACE,
                    skinTile = CddaTileId.ZOMBIE_NECRO_SKIN,
                    shirtTile = CddaTileId.ZOMBIE_NECRO_SKIRT,
                    torsoSideTile = CddaTileId.ZOMBIE_NECRO_ROBE,
                    pantsTile = CddaTileId.ZOMBIE_NECRO_ROBE,
                    accentTile = CddaTileId.ZOMBIE_NECRO_RUNE,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_NECRO_FACE,
                    skinTile = CddaTileId.ZOMBIE_SHAMBLER_SKIN_PALE,
                    shirtTile = CddaTileId.ZOMBIE_NECRO_ROBE,
                    torsoSideTile = CddaTileId.ZOMBIE_NECRO_RUNE,
                    pantsTile = CddaTileId.ZOMBIE_NECRO_SKIRT,
                    accentTile = CddaTileId.ZOMBIE_NECRO_RUNE,
                    eyeTile = TileId.SWATCH_DIAMOND,
                )
            }
            ZombieVariant.SKELETAL_JUGGERNAUT -> when (idx) {
                0 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_JUGG_FACE,
                    skinTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    shirtTile = CddaTileId.ZOMBIE_JUGG_PLATE,
                    torsoSideTile = CddaTileId.ZOMBIE_JUGG_FLESH,
                    pantsTile = CddaTileId.ZOMBIE_JUGG_PANTS,
                    accentTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                1 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_JUGG_FACE,
                    skinTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    shirtTile = CddaTileId.ZOMBIE_JUGG_PLATE,
                    torsoSideTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    pantsTile = CddaTileId.ZOMBIE_JUGG_PANTS,
                    accentTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    eyeTile = TileId.SWATCH_GOLD,
                )
                2 -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_JUGG_FACE,
                    skinTile = CddaTileId.ZOMBIE_JUGG_FLESH,
                    shirtTile = CddaTileId.ZOMBIE_JUGG_PLATE,
                    torsoSideTile = CddaTileId.ZOMBIE_JUGG_PLATE,
                    pantsTile = CddaTileId.ZOMBIE_HULK_PANTS,
                    accentTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    eyeTile = TileId.SWATCH_FIRE,
                )
                else -> ZombiePalette(
                    faceTile = CddaTileId.ZOMBIE_JUGG_FACE,
                    skinTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    shirtTile = CddaTileId.ZOMBIE_JUGG_FLESH,
                    torsoSideTile = CddaTileId.ZOMBIE_JUGG_PLATE,
                    pantsTile = CddaTileId.ZOMBIE_HULK_PANTS,
                    accentTile = CddaTileId.ZOMBIE_JUGG_BONE,
                    eyeTile = TileId.SWATCH_GOLD,
                )
            }
        }
    }

    private fun zoneTile(z: ZombieEntityState, zone: LimbZone, baseTile: Int): Int =
        if (z.body.isSeverelyInjured(zone)) CddaTileId.ZOMBIE_WOUNDED_FLESH else baseTile

    private fun drawZombie(host: VoxelRenderer, sim: GameSimulation, z: ZombieEntityState) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, z.x, z.y + 1.0f, z.z)
        batch.setLight(sl, bl)

        val pal = paletteFor(z.variant, z.appearanceSeed)
        val hs = z.variant.bodyScale
        val ws = z.variant.widthScale
        val crawler = z.body.isCrawler()
        val leftLegGone = z.body.isDestroyed(LimbZone.LEFT_LEG)
        val rightLegGone = z.body.isDestroyed(LimbZone.RIGHT_LEG)
        val leftArmGone = z.body.isDestroyed(LimbZone.LEFT_ARM)
        val rightArmGone = z.body.isDestroyed(LimbZone.RIGHT_ARM)
        val headGone = z.body.isDestroyed(LimbZone.HEAD)
        val tSec = sim.worldElapsedSeconds.toFloat()

        val walkSwing = when {
            !z.isMoving -> 0f
            z.variant == ZombieVariant.NECROMANCER -> sin(z.animPhase) * 10f
            z.variant == ZombieVariant.BOOMER -> sin(z.animPhase) * 18f
            else -> sin(z.animPhase) * (if (crawler) 18f else 26f)
        }
        val armAttackSwing = sin(z.swingAnim * PI.toFloat()) * 42f
        val bodyBob = when {
            z.variant == ZombieVariant.NECROMANCER -> (0.04f + sin(tSec * 2.6f + z.id) * 0.035f) * hs
            z.isMoving -> abs(sin(z.animPhase)) * (if (crawler) 0.025f else 0.05f) * hs
            else -> 0f
        }
        val boomerWaddleRoll = if (z.variant == ZombieVariant.BOOMER && z.isMoving && !crawler) {
            sin(z.animPhase) * 8.5f
        } else 0f
        val windup = z.abilityWindup.coerceIn(0f, 1f)
        val shockerJitterX = if (z.variant == ZombieVariant.SHOCKER) sin(tSec * 38f + z.id * 1.7f) * 0.028f else 0f
        val torsoLean = if (crawler) {
            -68f
        } else {
            val baseLean = when (z.variant) {
                ZombieVariant.RUNNER -> -18f
                ZombieVariant.GRABBER -> -14f
                ZombieVariant.BRUTE -> -8f
                ZombieVariant.SPITTER -> -24f
                ZombieVariant.SHOCKER -> -6f
                ZombieVariant.HULK -> -15f
                ZombieVariant.SCREAMER -> -20f
                ZombieVariant.SMOKER -> -12f
                ZombieVariant.BOOMER -> -16f + windup * 26f
                ZombieVariant.NECROMANCER -> -4f - windup * 10f
                ZombieVariant.SKELETAL_JUGGERNAUT -> -18f + windup * 14f
                ZombieVariant.SHAMBLER -> -10f
            }
            baseLean - z.reviveRiseAnim.coerceIn(0f, 1f) * 42f
        }

        // Legs (or severed hip stumps)
        val isTitan = z.variant == ZombieVariant.HULK || z.variant == ZombieVariant.SKELETAL_JUGGERNAUT
        val legW = (if (isTitan) 0.28f else 0.22f) * ws
        val legH = if (crawler) 0.14f * hs else 0.72f * hs
        val legOffsetX = (if (isTitan) 0.18f else 0.14f) * ws
        if (!leftLegGone) {
            val lSwing = walkSwing * if (z.body.isInjured(LimbZone.LEFT_LEG)) 0.55f else 1f
            val lTile = zoneTile(z, LimbZone.LEFT_LEG, pal.pantsTile)
            batch.addTransformedBox(
                -legOffsetX, legH * 0.5f, 0f,
                legW, legH, legW,
                rotXDeg = lSwing, rotYDeg = 0f, rotZDeg = 0f,
                tile = lTile,
            )
            if (isTitan && !crawler) {
                batch.addBox(-legOffsetX, legH * 0.18f, -0.04f, legW * 1.16f, legH * 0.36f, legW * 1.20f, pal.accentTile, pal.accentTile, pal.accentTile)
            }
            if (z.body.isInjured(LimbZone.LEFT_LEG)) {
                batch.addBox(
                    -legOffsetX, legH * 0.52f, -legW * 0.42f,
                    legW * 0.92f, 0.12f * hs, 0.06f * ws,
                    CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
                )
            }
        } else {
            val stumpY = if (crawler) 0.12f * hs else legH * 0.88f
            val stumpZ = if (crawler) 0.34f * hs else 0f
            batch.addBox(
                -legOffsetX, stumpY, stumpZ,
                legW * 0.86f, 0.14f * hs, legW * 0.86f,
                CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
            )
        }
        if (!rightLegGone) {
            val rSwing = -walkSwing * if (z.body.isInjured(LimbZone.RIGHT_LEG)) 0.55f else 1f
            val rTile = zoneTile(z, LimbZone.RIGHT_LEG, pal.pantsTile)
            batch.addTransformedBox(
                legOffsetX, legH * 0.5f, 0f,
                legW, legH, legW,
                rotXDeg = rSwing, rotYDeg = 0f, rotZDeg = 0f,
                tile = rTile,
            )
            if (isTitan && !crawler) {
                batch.addBox(legOffsetX, legH * 0.18f, -0.04f, legW * 1.16f, legH * 0.36f, legW * 1.20f, pal.accentTile, pal.accentTile, pal.accentTile)
            }
            if (z.body.isInjured(LimbZone.RIGHT_LEG)) {
                batch.addBox(
                    legOffsetX, legH * 0.52f, -legW * 0.42f,
                    legW * 0.92f, 0.12f * hs, 0.06f * ws,
                    CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
                )
            }
        } else {
            val stumpY = if (crawler) 0.12f * hs else legH * 0.88f
            val stumpZ = if (crawler) 0.34f * hs else 0f
            batch.addBox(
                legOffsetX, stumpY, stumpZ,
                legW * 0.86f, 0.14f * hs, legW * 0.86f,
                CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
            )
        }

        // Torso (drops low and pitches forward when crawling; -Z is zombie chest front)
        val torsoW = (if (isTitan) 0.60f else 0.48f) * ws
        val torsoH = 0.68f * hs
        val torsoD = (if (isTitan) 0.38f else 0.27f) * ws
        val torsoY = if (crawler) 0.26f * hs + bodyBob else legH + torsoH * 0.48f + bodyBob
        val torsoFrontTile = zoneTile(z, LimbZone.TORSO, pal.shirtTile)
        val torsoTile = zoneTile(z, LimbZone.TORSO, pal.torsoSideTile)
        batch.addTransformedBox(
            shockerJitterX, torsoY, 0f,
            torsoW, torsoH, torsoD,
            rotXDeg = torsoLean, rotYDeg = 0f, rotZDeg = boomerWaddleRoll,
            tile = torsoTile,
            backTile = torsoFrontTile,
        )
        if (z.body.isInjured(LimbZone.TORSO)) {
            batch.addBox(
                0f, torsoY + (if (crawler) 0.11f else 0.04f) * hs, -torsoD * 0.52f,
                torsoW * 0.56f, 0.16f * hs, 0.05f,
                CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
            )
        }

        // Distinct silhouette features per archetype
        if (!crawler) {
            when (z.variant) {
                ZombieVariant.SHAMBLER -> {
                    // Tattered rag belt / torn coat hem
                    batch.addBox(0f, torsoY - 0.24f * hs, 0f, torsoW * 1.04f, 0.10f * hs, torsoD * 1.06f, pal.accentTile, pal.accentTile, pal.accentTile)
                }
                ZombieVariant.RUNNER -> {
                    // High-vis athletic chest stripe & collar band
                    batch.addBox(0f, torsoY + 0.06f * hs, -torsoD * 0.52f, 0.36f * ws, 0.11f * hs, 0.04f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.25f)
                    batch.addBox(0f, torsoY + 0.28f * hs, 0f, torsoW * 0.92f, 0.08f * hs, torsoD * 1.04f, pal.accentTile, pal.accentTile, pal.accentTile)
                }
                ZombieVariant.GRABBER -> {
                    // Torn tactical harness straps across chest
                    batch.addBox(-0.14f * ws, torsoY + 0.04f * hs, -torsoD * 0.52f, 0.08f * ws, torsoH * 0.84f, 0.04f, pal.accentTile, pal.accentTile, pal.accentTile)
                    batch.addBox(0.14f * ws, torsoY + 0.04f * hs, -torsoD * 0.52f, 0.08f * ws, torsoH * 0.84f, 0.04f, pal.accentTile, pal.accentTile, pal.accentTile)
                }
                ZombieVariant.BRUTE -> {
                    // Blocky heavy shoulder armor plates
                    if (!leftArmGone) {
                        batch.addBox(-0.36f * ws, torsoY + 0.22f * hs, 0f, 0.28f * ws, 0.22f * hs, 0.34f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
                    }
                    if (!rightArmGone) {
                        batch.addBox(0.36f * ws, torsoY + 0.22f * hs, 0f, 0.28f * ws, 0.22f * hs, 0.34f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
                    }
                }
                ZombieVariant.SPITTER -> {
                    // Pulsing glowing-lime dorsal acid sacs + swollen throat/chest acid vents
                    val pulse = 1.0f + sin(tSec * 5.2f + z.id) * 0.10f
                    val glow = 0.72f + sin(tSec * 5.2f + z.id) * 0.22f
                    batch.addBox(-0.13f * ws, torsoY + 0.16f * hs, torsoD * 0.66f, 0.24f * ws * pulse, 0.30f * hs * pulse, 0.24f * ws * pulse, pal.accentTile, pal.accentTile, pal.accentTile, emissive = glow)
                    batch.addBox(0.13f * ws, torsoY + 0.12f * hs, torsoD * 0.62f, 0.22f * ws * pulse, 0.26f * hs * pulse, 0.22f * ws * pulse, pal.accentTile, pal.accentTile, pal.accentTile, emissive = glow)
                    batch.addBox(0f, torsoY + 0.28f * hs, -torsoD * 0.56f, 0.24f * ws * pulse, 0.18f * hs, 0.14f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = glow)
                    batch.addBox(0f, torsoY - 0.02f * hs, -torsoD * 0.53f, 0.28f * ws, 0.09f * hs, 0.05f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = 0.65f)
                }
                ZombieVariant.SHOCKER -> {
                    // Twin metallic shoulder Tesla-coil pylons + glowing cyan chest capacitor + crackling arc chevrons
                    val arcGlow = if (sin(tSec * 24f + z.id * 2.3f) > 0f) 1.0f else 0.45f
                    batch.addBox(shockerJitterX - 0.28f * ws, torsoY + 0.40f * hs, 0.04f, 0.10f * ws, 0.34f * hs, 0.10f * ws, TileId.MAT_WORN_STEEL, pal.accentTile, TileId.MAT_WORN_STEEL)
                    batch.addBox(shockerJitterX + 0.28f * ws, torsoY + 0.40f * hs, 0.04f, 0.10f * ws, 0.34f * hs, 0.10f * ws, TileId.MAT_WORN_STEEL, pal.accentTile, TileId.MAT_WORN_STEEL)
                    batch.addBox(shockerJitterX - 0.28f * ws, torsoY + 0.59f * hs, 0.04f, 0.14f * ws, 0.11f * hs, 0.14f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = arcGlow)
                    batch.addBox(shockerJitterX + 0.28f * ws, torsoY + 0.59f * hs, 0.04f, 0.14f * ws, 0.11f * hs, 0.14f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = arcGlow)
                    batch.addBox(shockerJitterX, torsoY + 0.08f * hs, -torsoD * 0.55f, 0.24f * ws, 0.24f * hs, 0.07f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.88f)
                    // Crackling orbiting arc bolt across shoulders
                    val arcOffset = cos(tSec * 18f + z.id) * 0.08f * hs
                    batch.addBox(shockerJitterX, torsoY + 0.56f * hs + arcOffset, 0.04f, 0.42f * ws, 0.045f * hs, 0.045f * ws, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, TileId.SWATCH_DIAMOND, emissive = arcGlow)
                }
                ZombieVariant.HULK -> {
                    // Massive muscular back hump + asymmetric jagged scrap/bone pauldrons + chest plate
                    batch.addBox(0f, torsoY + 0.34f * hs, 0.10f * ws, torsoW * 1.12f, 0.34f * hs, torsoD * 1.15f, pal.skinTile, pal.skinTile, pal.skinTile)
                    batch.addBox(0f, torsoY + 0.06f * hs, -torsoD * 0.54f, torsoW * 0.84f, 0.34f * hs, 0.08f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
                    if (!leftArmGone) {
                        batch.addBox(-0.44f * ws, torsoY + 0.28f * hs, 0f, 0.34f * ws, 0.28f * hs, 0.42f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
                        batch.addBox(-0.50f * ws, torsoY + 0.46f * hs, -0.04f, 0.12f * ws, 0.18f * hs, 0.12f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    }
                    if (!rightArmGone) {
                        batch.addBox(0.44f * ws, torsoY + 0.26f * hs, 0f, 0.32f * ws, 0.26f * hs, 0.38f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
                        batch.addBox(0.48f * ws, torsoY + 0.44f * hs, 0.05f, 0.12f * ws, 0.16f * hs, 0.12f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    }
                }
                ZombieVariant.SCREAMER -> {
                    // Distended crimson vocal-ribcage & pulsing throat resonator
                    val pulse = 1.0f + sin(tSec * 11f + z.id) * 0.14f
                    batch.addBox(0f, torsoY + 0.22f * hs, -torsoD * 0.54f, 0.28f * ws * pulse, 0.22f * hs * pulse, 0.12f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.65f)
                    batch.addBox(0f, torsoY - 0.04f * hs, -torsoD * 0.52f, 0.32f * ws, 0.14f * hs, 0.05f, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                }
                ZombieVariant.SMOKER -> {
                    // Glowing smoldering ember vents on chest and ash-chimney back nodules
                    val ember = 0.62f + sin(tSec * 6.5f + z.id) * 0.28f
                    batch.addBox(0f, torsoY + 0.06f * hs, -torsoD * 0.53f, 0.30f * ws, 0.22f * hs, 0.07f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = ember)
                    batch.addBox(-0.14f * ws, torsoY + 0.24f * hs, torsoD * 0.56f, 0.18f * ws, 0.24f * hs, 0.18f * ws, TileId.COBBLE, TileId.MAT_FORGED_IRON, TileId.COBBLE)
                    batch.addBox(0.14f * ws, torsoY + 0.20f * hs, torsoD * 0.54f, 0.18f * ws, 0.20f * hs, 0.18f * ws, TileId.COBBLE, TileId.MAT_FORGED_IRON, TileId.COBBLE)
                }
                ZombieVariant.BOOMER -> {
                    // Unmistakable rotund gut pouch + pulsing glowing bile pustules on chest, shoulders & back
                    val swell = 1.0f + sin(tSec * 4.4f + z.id) * 0.08f + windup * 0.24f
                    val bileGlow = (0.58f + sin(tSec * 4.4f + z.id) * 0.22f + windup * 0.38f).coerceAtMost(1f)
                    // Overhanging front belly sac
                    batch.addBox(0f, torsoY - 0.12f * hs, -torsoD * 0.56f, torsoW * 0.96f * swell, 0.44f * hs * swell, 0.30f * ws * swell, pal.shirtTile, pal.accentTile, pal.skinTile, emissive = bileGlow * 0.45f)
                    // Glowing asymmetrical pustule boils
                    batch.addBox(-0.24f * ws, torsoY + 0.18f * hs, -torsoD * 0.50f, 0.18f * ws * swell, 0.18f * hs * swell, 0.14f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = bileGlow)
                    batch.addBox(0.22f * ws, torsoY + 0.26f * hs, 0.12f * ws, 0.22f * ws * swell, 0.22f * hs * swell, 0.22f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = bileGlow)
                    batch.addBox(-0.14f * ws, torsoY + 0.10f * hs, torsoD * 0.56f, 0.24f * ws * swell, 0.26f * hs * swell, 0.20f * ws, pal.accentTile, pal.accentTile, pal.accentTile, emissive = bileGlow)
                }
                ZombieVariant.NECROMANCER -> {
                    // Draped shoulder mantle + flared hanging lower robe skirts + orbiting violet soul-embers
                    val auraGlow = (0.68f + sin(tSec * 5.6f + z.id) * 0.22f + windup * 0.30f).coerceAtMost(1f)
                    // Wide tattered shoulder mantle
                    batch.addBox(0f, torsoY + 0.26f * hs, 0.02f, torsoW * 1.38f, 0.16f * hs, torsoD * 1.24f, pal.shirtTile, pal.shirtTile, pal.shirtTile)
                    // Flared lower robe coat-tails swaying slightly
                    val robeSway = sin(tSec * 2.4f + z.id) * 4f
                    batch.addTransformedBox(0f, legH * 0.56f + bodyBob, 0.04f, torsoW * 1.18f, legH * 0.78f, torsoD * 1.14f, rotXDeg = robeSway, rotYDeg = 0f, rotZDeg = 0f, tile = pal.pantsTile)
                    // Glowing sternum rune crystal
                    batch.addBox(0f, torsoY + 0.08f * hs, -torsoD * 0.54f, 0.16f * ws, 0.22f * hs, 0.05f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = auraGlow)
                    // Twin orbiting violet soul-ember cubes (accelerate & rise when channeling revival!)
                    val orbitSpeed = 2.6f + windup * 7.5f
                    val orbitR = (0.46f + windup * 0.16f) * ws
                    val orbitY = torsoY + (0.04f + windup * 0.52f) * hs
                    val a1 = tSec * orbitSpeed + z.id
                    val a2 = a1 + PI.toFloat()
                    batch.addBox(cos(a1) * orbitR, orbitY + sin(a1 * 2f) * 0.08f, sin(a1) * orbitR, 0.10f, 0.10f, 0.10f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 1.0f)
                    batch.addBox(cos(a2) * orbitR, orbitY + sin(a2 * 2f) * 0.08f, sin(a2) * orbitR, 0.10f, 0.10f, 0.10f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 1.0f)
                }
                ZombieVariant.SKELETAL_JUGGERNAUT -> {
                    // Towering calcified bone dorsal spine ridge + heavy rib-shield breastplate + skull-crest pauldrons
                    batch.addBox(0f, torsoY + 0.38f * hs, 0.14f * ws, torsoW * 1.18f, 0.36f * hs, torsoD * 1.18f, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_FLESH)
                    batch.addBox(0f, torsoY + 0.62f * hs, 0.24f * ws, 0.16f * ws, 0.26f * hs, 0.16f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    batch.addBox(-0.18f * ws, torsoY + 0.56f * hs, 0.20f * ws, 0.12f * ws, 0.20f * hs, 0.12f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    batch.addBox(0.18f * ws, torsoY + 0.56f * hs, 0.20f * ws, 0.12f * ws, 0.20f * hs, 0.12f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    batch.addBox(0f, torsoY + 0.04f * hs, -torsoD * 0.56f, torsoW * 0.90f, 0.42f * hs, 0.10f * ws, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_PLATE, CddaTileId.ZOMBIE_JUGG_BONE)
                    if (!leftArmGone) {
                        batch.addBox(-0.48f * ws, torsoY + 0.30f * hs, -0.02f, 0.40f * ws, 0.32f * hs, 0.48f * ws, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_FLESH)
                        batch.addBox(-0.56f * ws, torsoY + 0.52f * hs, -0.04f, 0.14f * ws, 0.26f * hs, 0.14f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    }
                    if (!rightArmGone) {
                        batch.addBox(0.48f * ws, torsoY + 0.30f * hs, -0.02f, 0.40f * ws, 0.32f * hs, 0.48f * ws, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_FLESH)
                        batch.addBox(0.56f * ws, torsoY + 0.52f * hs, -0.04f, 0.14f * ws, 0.26f * hs, 0.14f * ws, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    }
                }
            }
        }

        // Arms — Grabber has extra-long outstretched grasping limbs; Hulk/Juggernaut have boulder/bone-shield forearms
        val armW = when (z.variant) {
            ZombieVariant.SKELETAL_JUGGERNAUT -> 0.32f * ws
            ZombieVariant.HULK -> 0.30f * ws
            ZombieVariant.BRUTE -> 0.24f * ws
            else -> 0.17f * ws
        }
        val armLen = when (z.variant) {
            ZombieVariant.GRABBER -> 0.90f * hs
            ZombieVariant.SKELETAL_JUGGERNAUT -> 0.84f * hs
            ZombieVariant.HULK -> 0.78f * hs
            ZombieVariant.NECROMANCER -> 0.78f * hs
            ZombieVariant.BOOMER -> 0.54f * hs
            else -> 0.66f * hs
        }
        val armX = torsoW * 0.5f + armW * 0.52f
        val armY = if (crawler) torsoY + 0.04f * hs else torsoY + 0.14f * hs
        val armZ = if (crawler) -armLen * 0.56f else -armLen * 0.34f
        val basePitch = if (crawler) {
            -84f
        } else {
            when (z.variant) {
                ZombieVariant.GRABBER -> -88f
                ZombieVariant.RUNNER -> -42f + walkSwing * 1.1f
                ZombieVariant.BRUTE -> -62f
                ZombieVariant.SPITTER -> -56f
                ZombieVariant.SHOCKER -> -78f
                ZombieVariant.HULK -> -52f
                ZombieVariant.SKELETAL_JUGGERNAUT -> -58f - windup * 68f
                ZombieVariant.SCREAMER -> -64f
                ZombieVariant.SMOKER -> -70f
                ZombieVariant.BOOMER -> -38f - windup * 36f
                ZombieVariant.NECROMANCER -> -58f - windup * 96f
                ZombieVariant.SHAMBLER -> -74f
            }
        }
        val leftArmPitch = (if (crawler) basePitch + walkSwing * 0.9f else basePitch) - armAttackSwing
        val rightArmPitch = (if (crawler) basePitch - walkSwing * 0.9f else if (z.variant == ZombieVariant.RUNNER) -42f - walkSwing * 1.1f else basePitch) - armAttackSwing

        if (!leftArmGone) {
            val lArmTile = zoneTile(z, LimbZone.LEFT_ARM, pal.skinTile)
            batch.addTransformedBox(
                -armX + shockerJitterX, armY - 0.10f * hs, armZ,
                armW, armLen, armW,
                rotXDeg = leftArmPitch, rotYDeg = 0f, rotZDeg = 4f,
                tile = lArmTile,
                topTile = torsoTile,
            )
            if (isTitan && !crawler) {
                batch.addBox(-armX, armY - 0.34f * hs, armZ - 0.26f * hs, armW * 1.28f, 0.32f * hs, armW * 1.28f, pal.accentTile, pal.accentTile, pal.skinTile)
            } else if (z.variant == ZombieVariant.GRABBER && !crawler) {
                batch.addBox(-armX, armY - 0.10f * hs, armZ - armLen * 0.54f, armW * 1.32f, 0.18f * hs, 0.18f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
            }
            if (z.body.isInjured(LimbZone.LEFT_ARM)) {
                batch.addBox(
                    -armX, armY - 0.02f * hs, armZ,
                    armW * 1.08f, 0.11f * hs, armW * 1.08f,
                    CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
                )
            }
        } else {
            batch.addBox(
                -torsoW * 0.52f, armY, if (crawler) -0.18f * hs else 0f,
                0.13f * ws, 0.16f * hs, 0.16f * ws,
                CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
            )
        }
        if (!rightArmGone) {
            val rArmTile = zoneTile(z, LimbZone.RIGHT_ARM, pal.skinTile)
            batch.addTransformedBox(
                armX + shockerJitterX, armY - 0.10f * hs, armZ,
                armW, armLen, armW,
                rotXDeg = rightArmPitch, rotYDeg = 0f, rotZDeg = -4f,
                tile = rArmTile,
                topTile = torsoTile,
            )
            if (isTitan && !crawler) {
                batch.addBox(armX, armY - 0.34f * hs, armZ - 0.26f * hs, armW * 1.28f, 0.32f * hs, armW * 1.28f, pal.accentTile, pal.accentTile, pal.skinTile)
            } else if (z.variant == ZombieVariant.GRABBER && !crawler) {
                batch.addBox(armX, armY - 0.10f * hs, armZ - armLen * 0.54f, armW * 1.32f, 0.18f * hs, 0.18f * ws, pal.accentTile, pal.accentTile, pal.accentTile)
            }
            if (z.body.isInjured(LimbZone.RIGHT_ARM)) {
                batch.addBox(
                    armX, armY - 0.02f * hs, armZ,
                    armW * 1.08f, 0.11f * hs, armW * 1.08f,
                    CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
                )
            }
        } else {
            batch.addBox(
                torsoW * 0.52f, armY, if (crawler) -0.18f * hs else 0f,
                0.13f * ws, 0.16f * hs, 0.16f * ws,
                CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
            )
        }

        // Head with dedicated variant face on -Z (forward) + Glowing Alert Eyes
        val headSize = (if (isTitan) 0.40f else 0.44f) * hs
        val headY = if (crawler) torsoY + 0.20f * hs else legH + torsoH + headSize * (if (isTitan) 0.36f else 0.48f) + bodyBob
        val headZ = if (crawler) -0.44f * hs else if (z.variant == ZombieVariant.SPITTER || isTitan) -0.16f * hs else -0.04f * hs
        if (!headGone) {
            val headSkinTile = zoneTile(z, LimbZone.HEAD, pal.skinTile)
            val headFaceTile = zoneTile(z, LimbZone.HEAD, pal.faceTile)
            batch.addBoxFaces(
                shockerJitterX, headY, headZ,
                headSize, headSize, headSize,
                topTile = headSkinTile,
                bottomTile = headSkinTile,
                leftTile = headSkinTile,
                rightTile = headSkinTile,
                frontTile = headSkinTile,
                backTile = headFaceTile,
            )
            if (isTitan) {
                // Heavy armored brow ridge + protruding calcified bone horns (Juggernaut adds skull crown spike)
                batch.addBox(0f, headY + headSize * 0.32f, headZ - headSize * 0.22f, headSize * 1.22f, headSize * 0.26f, headSize * 0.72f, pal.accentTile, pal.accentTile, pal.accentTile)
                batch.addBox(-headSize * 0.48f, headY + headSize * 0.58f, headZ - headSize * 0.12f, headSize * 0.18f, headSize * 0.32f, headSize * 0.18f, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                batch.addBox(headSize * 0.48f, headY + headSize * 0.58f, headZ - headSize * 0.12f, headSize * 0.18f, headSize * 0.32f, headSize * 0.18f, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                if (z.variant == ZombieVariant.SKELETAL_JUGGERNAUT) {
                    batch.addBox(0f, headY + headSize * 0.64f, headZ + headSize * 0.04f, headSize * 0.20f, headSize * 0.38f, headSize * 0.22f, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE, CddaTileId.ZOMBIE_BONE_SPIKE)
                    batch.addBox(0f, headY - headSize * 0.36f, headZ - headSize * 0.28f, headSize * 0.94f, headSize * 0.22f, headSize * 0.46f, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_BONE, CddaTileId.ZOMBIE_JUGG_BONE)
                }
            } else if (z.variant == ZombieVariant.SPITTER) {
                // Glowing acid jaw/maw
                batch.addBox(0f, headY - headSize * 0.30f, headZ - headSize * 0.42f, headSize * 0.62f, headSize * 0.22f, headSize * 0.26f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.85f)
            } else if (z.variant == ZombieVariant.RUNNER) {
                // Runner headband
                batch.addBox(0f, headY + headSize * 0.24f, headZ, headSize * 1.05f, headSize * 0.14f, headSize * 1.05f, pal.accentTile, pal.accentTile, pal.accentTile)
            } else if (z.variant == ZombieVariant.SCREAMER) {
                // Unhinged screaming crimson jaw
                batch.addBox(0f, headY - headSize * 0.34f, headZ - headSize * 0.42f, headSize * 0.68f, headSize * 0.28f, headSize * 0.24f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.72f)
            } else if (z.variant == ZombieVariant.SMOKER) {
                // Smoldering ember crown/ash plume atop head
                batch.addBox(0f, headY + headSize * 0.44f, headZ, headSize * 0.62f, headSize * 0.18f, headSize * 0.62f, TileId.COBBLE, TileId.COBBLE, TileId.COBBLE)
            } else if (z.variant == ZombieVariant.BOOMER) {
                // Swollen dripping bile jowl & pulsing cranial boil
                val swell = 1.0f + windup * 0.25f
                batch.addBox(0f, headY - headSize * 0.34f, headZ - headSize * 0.38f, headSize * 0.86f * swell, headSize * 0.26f, headSize * 0.32f, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.72f)
                batch.addBox(headSize * 0.34f, headY + headSize * 0.34f, headZ - 0.04f, headSize * 0.34f * swell, headSize * 0.28f * swell, headSize * 0.34f * swell, pal.accentTile, pal.accentTile, pal.accentTile, emissive = 0.78f)
            } else if (z.variant == ZombieVariant.NECROMANCER) {
                // Peaked overhanging 3D hood/cowl framing sunken violet eyes
                batch.addBox(0f, headY + headSize * 0.38f, headZ - headSize * 0.06f, headSize * 1.24f, headSize * 0.28f, headSize * 1.32f, pal.shirtTile, pal.shirtTile, pal.shirtTile)
                batch.addBox(0f, headY + headSize * 0.60f, headZ + headSize * 0.12f, headSize * 0.78f, headSize * 0.24f, headSize * 0.84f, pal.shirtTile, pal.shirtTile, pal.shirtTile)
                batch.addBox(-headSize * 0.56f, headY - headSize * 0.04f, headZ - headSize * 0.08f, headSize * 0.16f, headSize * 0.96f, headSize * 1.18f, pal.shirtTile, pal.shirtTile, pal.shirtTile)
                batch.addBox(headSize * 0.56f, headY - headSize * 0.04f, headZ - headSize * 0.08f, headSize * 0.16f, headSize * 0.96f, headSize * 1.18f, pal.shirtTile, pal.shirtTile, pal.shirtTile)
            }
            if (z.body.isInjured(LimbZone.HEAD)) {
                batch.addBox(
                    0f, headY + headSize * 0.34f, headZ - headSize * 0.18f,
                    headSize * 0.72f, 0.08f * hs, headSize * 0.52f,
                    CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
                )
            }
            val eyeEm = if (z.aiState == ZombieAiState.CHASING || z.variant == ZombieVariant.NECROMANCER) 0.98f else 0.56f
            val eyeZ = headZ - headSize * 0.51f
            batch.addBox(shockerJitterX - 0.10f * hs, headY + 0.04f * hs, eyeZ, 0.09f * hs, 0.06f * hs, 0.04f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = eyeEm)
            batch.addBox(shockerJitterX + 0.10f * hs, headY + 0.04f * hs, eyeZ, 0.09f * hs, 0.06f * hs, 0.04f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = eyeEm)
        } else {
            batch.addBox(
                0f, headY - headSize * 0.34f, headZ + 0.06f * hs,
                0.22f * ws, 0.14f * hs, 0.22f * ws,
                CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH,
            )
        }

        val riseDropY = -0.58f * z.reviveRiseAnim.coerceIn(0f, 1f)
        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, z.x, z.y + riseDropY, z.z)
        Matrix.rotateM(host.modelMatrix, 0, -z.yaw, 0f, 1f, 0f)
        host.applyModelMatrix(host.modelMatrix)

        val fl = z.hitFlash
        val reviveGlow = z.reviveRiseAnim.coerceIn(0f, 1f)
        val mutGlow = z.mutationFlash.coerceIn(0f, 1f)
        GLES30.glUniform4f(
            host.uWorldTint,
            1f + fl * 1.4f + reviveGlow * 0.35f + mutGlow * 0.45f,
            1f - fl * 0.25f - reviveGlow * 0.25f + mutGlow * 0.90f,
            1f - fl * 0.25f + reviveGlow * 0.65f + mutGlow * 0.35f,
            1f,
        )
        host.drawBatch(batch)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }

    private fun drawAcidPool(host: VoxelRenderer, sim: GameSimulation, pool: AcidPoolNode) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, pool.x, pool.y + 0.15f, pool.z)
        batch.setLight(sl, bl)

        val t = sim.worldElapsedSeconds.toFloat()
        val fadeScale = (pool.ttl / 2.2f).coerceIn(0.35f, 1f)
        val r = pool.radius * 1.45f * fadeScale
        // Core caustic puddle slab
        batch.addBox(0f, 0.03f, 0f, r, 0.06f, r, CddaTileId.CHEMICAL_SPILL, CddaTileId.CHEMICAL_SPILL, CddaTileId.CHEMICAL_SPILL, emissive = 0.85f)
        // Bubbling glowing lime droplets
        val b1y = 0.08f + abs(sin(t * 4.5f + pool.x)) * 0.12f
        val b2y = 0.08f + abs(cos(t * 3.8f + pool.z)) * 0.10f
        batch.addBox(-r * 0.22f, b1y, r * 0.16f, 0.14f, 0.10f, 0.14f, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, emissive = 0.95f)
        batch.addBox(r * 0.20f, b2y, -r * 0.18f, 0.12f, 0.09f, 0.12f, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, TileId.SWATCH_GLOW_GREEN, emissive = 0.95f)

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, pool.x, pool.y, pool.z)
        host.applyModelMatrix(host.modelMatrix)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawSmokeClouds(host: VoxelRenderer, sim: GameSimulation) {
        val clouds = sim.farmingAndFireSystem.smokeClouds
        val batch = host.entityBatch
        GLES30.glEnable(GLES30.GL_BLEND)
        GLES30.glBlendFunc(GLES30.GL_SRC_ALPHA, GLES30.GL_ONE_MINUS_SRC_ALPHA)
        GLES30.glDepthMask(false)
        for (cloud in clouds) {
            val fade = (cloud.ttl / cloud.maxTtl.coerceAtLeast(1f)).coerceIn(0f, 1f)
            val alpha = (0.18f + cloud.density * 0.42f) * fade
            if (alpha <= 0.04f) continue
            val s = 0.65f + (1f - fade) * 0.85f
            batch.reset()
            batch.setLight(0.72f, 0.25f)
            batch.addBox(0f, 0f, 0f, s, s * 0.82f, s, TileId.SWATCH_SHADOW, CddaTileId.RUBBLE, TileId.SWATCH_SHADOW)
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, cloud.x, cloud.y, cloud.z)
            host.applyModelMatrix(host.modelMatrix)
            GLES30.glUniform4f(host.uWorldTint, 0.46f, 0.48f, 0.52f, alpha)
            host.drawBatch(batch)
        }
        GLES30.glDepthMask(true)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.resetModelMatrix()
    }

    private fun isMaskBitSet(mask: Int, zone: LimbZone): Boolean = (mask and (1 shl zone.ordinal)) != 0

    private fun drawCorpse(host: VoxelRenderer, sim: GameSimulation, c: ZombieCorpseState) {
        val batch = host.entityBatch
        batch.reset()
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, c.x, c.y + 0.2f, c.z)
        batch.setLight(sl, bl)

        val pal = paletteFor(c.variant, c.appearanceSeed)
        val s = c.variant.bodyScale

        if (c.isPulped) {
            // Flattened dark crushed remains — unmistakably safe & neutralized
            batch.addBox(0f, 0.05f, 0f, 0.82f * s, 0.09f, 1.05f * s, CddaTileId.ZOMBIE_PULPED_REMAINS, CddaTileId.ZOMBIE_PULPED_REMAINS, CddaTileId.ZOMBIE_PULPED_REMAINS)
            batch.addBox(-0.18f * s, 0.08f, 0.16f * s, 0.26f * s, 0.08f, 0.26f * s, pal.shirtTile, CddaTileId.ZOMBIE_PULPED_REMAINS, CddaTileId.ZOMBIE_PULPED_REMAINS)
            batch.addBox(0.20f * s, 0.07f, -0.22f * s, 0.22f * s, 0.07f, 0.22f * s, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_PULPED_REMAINS, CddaTileId.ZOMBIE_PULPED_REMAINS)
        } else {
            val mask = c.destroyedLimbMask
            val headGone = isMaskBitSet(mask, LimbZone.HEAD)
            val leftLegGone = isMaskBitSet(mask, LimbZone.LEFT_LEG)
            val rightLegGone = isMaskBitSet(mask, LimbZone.RIGHT_LEG)
            val leftArmGone = isMaskBitSet(mask, LimbZone.LEFT_ARM)
            val rightArmGone = isMaskBitSet(mask, LimbZone.RIGHT_ARM)

            // Intact supine downed zombie corpse reflecting any severed limbs (will reanimate unless pulped!)
            batch.addBox(0f, 0.13f, -0.05f, 0.46f * s, 0.24f, 0.64f * s, pal.shirtTile, pal.torsoSideTile, pal.torsoSideTile)
            if (!headGone) {
                batch.addBox(0f, 0.16f, -0.54f * s, 0.36f * s, 0.28f, 0.36f * s, pal.faceTile, pal.skinTile, pal.skinTile)
                if (c.reviveTimerSeconds < 60f) {
                    batch.addBox(0f, 0.31f, -0.56f * s, 0.20f * s, 0.05f, 0.06f, pal.eyeTile, pal.eyeTile, pal.eyeTile, emissive = 0.85f)
                }
            } else {
                batch.addBox(0f, 0.12f, -0.40f * s, 0.20f * s, 0.14f, 0.12f * s, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH)
            }
            if (!leftLegGone) {
                batch.addBox(-0.14f * s, 0.11f, 0.56f * s, 0.18f * s, 0.19f, 0.62f * s, pal.pantsTile, pal.pantsTile, pal.pantsTile)
            } else {
                batch.addBox(-0.14f * s, 0.11f, 0.30f * s, 0.16f * s, 0.14f, 0.12f * s, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH)
            }
            if (!rightLegGone) {
                batch.addBox(0.14f * s, 0.11f, 0.54f * s, 0.18f * s, 0.19f, 0.62f * s, pal.pantsTile, pal.pantsTile, pal.pantsTile)
            } else {
                batch.addBox(0.14f * s, 0.11f, 0.30f * s, 0.16f * s, 0.14f, 0.12f * s, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH)
            }
            if (!leftArmGone) {
                batch.addTransformedBox(-0.34f * s, 0.11f, -0.14f * s, 0.15f * s, 0.15f, 0.54f * s, 0f, 22f, 0f, pal.skinTile)
            } else {
                batch.addBox(-0.26f * s, 0.12f, -0.18f * s, 0.12f * s, 0.14f, 0.14f * s, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH)
            }
            if (!rightArmGone) {
                batch.addTransformedBox(0.34f * s, 0.11f, -0.12f * s, 0.15f * s, 0.15f, 0.54f * s, 0f, -18f, 0f, pal.skinTile)
            } else {
                batch.addBox(0.26f * s, 0.12f, -0.18f * s, 0.12f * s, 0.14f, 0.14f * s, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH, CddaTileId.ZOMBIE_WOUNDED_FLESH)
            }
        }

        Matrix.setIdentityM(host.modelMatrix, 0)
        Matrix.translateM(host.modelMatrix, 0, c.x, c.y, c.z)
        Matrix.rotateM(host.modelMatrix, 0, -c.yaw, 0f, 1f, 0f)
        host.applyModelMatrix(host.modelMatrix)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }

    private fun drawAnimalCorpse(host: VoxelRenderer, sim: GameSimulation, ac: AnimalCorpseState) {
        val batch = host.entityBatch
        batch.reset()
        val rack = ac.onRackCoord
        val lightY = if (rack != null) rack.y + 0.6f else ac.y + 0.25f
        val (sl, bl) = VoxelLightEngine.sampleEntityLight(sim.world, ac.x, lightY, ac.z)
        batch.setLight(sl, bl)

        val s = (ac.kind.scale * ac.sizeScale).coerceIn(0.55f, 1.35f)
        val furTile = when {
            ac.stage == ButcheryStage.SKINNED || ac.stage == ButcheryStage.QUARTERED -> TileId.NETHERRACK
            ac.isRotten -> TileId.MOSS
            else -> ac.kind.primaryTile
        }
        val trimTile = when {
            ac.stage == ButcheryStage.QUARTERED -> TileId.MAT_TURNED_WOOD
            ac.stage == ButcheryStage.SKINNED -> TileId.MAT_CRIMSON_LACQUER
            else -> ac.kind.accentTile
        }
        val isSmall = ac.kind.bodyType == BodyType.BIRD || ac.kind.bodyType == BodyType.AMPHIBIAN
        val bw = (if (isSmall) 0.28f else 0.48f) * s
        val bh = (if (isSmall) 0.18f else 0.30f) * s
        val blen = (if (isSmall) 0.34f else 0.66f) * s

        if (rack != null) {
            // Hanging inverted carcass beneath the Butcher's Rack crossbar
            batch.addBox(0f, 0.92f, 0f, 0.06f, 0.22f, 0.06f, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD, TileId.MAT_TURNED_WOOD)
            batch.addBox(0f, 0.56f, 0f, bw * 0.92f, blen * 0.85f, bh * 0.95f, furTile, trimTile, furTile)
            if (ac.stage != ButcheryStage.QUARTERED) {
                batch.addBox(0f, 0.24f, -0.05f * s, bw * 0.64f, 0.22f * s, bw * 0.64f, trimTile, furTile, trimTile)
            }
            if (ac.stage == ButcheryStage.FIELD_DRESSED || ac.stage == ButcheryStage.SKINNED) {
                batch.addBox(0f, 0.56f, -bh * 0.50f, 0.08f * s, blen * 0.65f, 0.05f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, rack.x + 0.5f, rack.y.toFloat(), rack.z + 0.5f)
        } else {
            // Supine downed animal carcass on the ground
            batch.addBox(0f, bh * 0.5f, 0f, bw, bh, blen, furTile, furTile, trimTile)
            if (ac.stage != ButcheryStage.QUARTERED) {
                batch.addBox(0f, bh * 0.52f, -blen * 0.56f, bw * 0.64f, bh * 0.78f, bw * 0.64f, furTile, trimTile, furTile)
                if (!isSmall) {
                    batch.addBox(-bw * 0.55f, bh * 0.28f, -blen * 0.26f, 0.10f * s, 0.10f * s, 0.28f * s, trimTile, trimTile, trimTile)
                    batch.addBox(bw * 0.55f, bh * 0.28f, blen * 0.26f, 0.10f * s, 0.10f * s, 0.28f * s, trimTile, trimTile, trimTile)
                }
            }
            if (ac.stage == ButcheryStage.FIELD_DRESSED) {
                batch.addBox(0f, bh + 0.01f, 0f, 0.08f * s, 0.04f, blen * 0.68f, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER, TileId.MAT_CRIMSON_LACQUER)
            }
            Matrix.setIdentityM(host.modelMatrix, 0)
            Matrix.translateM(host.modelMatrix, 0, ac.x, ac.y, ac.z)
            Matrix.rotateM(host.modelMatrix, 0, -ac.yaw, 0f, 1f, 0f)
        }

        host.applyModelMatrix(host.modelMatrix)
        GLES30.glUniform4f(host.uWorldTint, 1f, 1f, 1f, 1f)
        host.drawBatch(batch)
        host.resetModelMatrix()
    }
}
