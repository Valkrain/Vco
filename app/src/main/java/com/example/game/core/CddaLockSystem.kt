package com.example.game.core

import kotlin.math.roundToInt
import kotlin.random.Random

/** Immutable world coordinate key for unlocked containers and active world-targeted actions. */
data class ContainerCoord(val x: Int, val y: Int, val z: Int)

/** Result preview computed for lockpicking, safecracking, or trap disarming. */
data class LockActionPreview(
    val blockId: Byte,
    val spec: SkillActionSpec,
    val successChance: Float,
    val durationSeconds: Float,
    val missingProficiencies: List<ProficiencyId>,
    val usedKit: Boolean,
    val usedImprovisedPick: Boolean,
) {
    val successPercent: Int get() = (successChance * 100f).roundToInt().coerceIn(0, 100)
}

data class LockActionOutcome(
    val succeeded: Boolean,
    val preview: LockActionPreview,
    val skillXpGain: Int,
    val profXpGains: Map<ProficiencyId, Int>,
    val brokeImprovisedPick: Boolean,
)

/**
 * Pure, deterministic rules for locked containers, security safes, and snare traps.
 * Standing rule: failed pick/crack/disarm attempts never lower XP; they grant smaller positive XP.
 */
object CddaLockSystem {

    fun isInitiallyLocked(worldSeed: Long, x: Int, y: Int, z: Int, blockId: Byte): Boolean = when (blockId) {
        BlockId.SECURITY_SAFE -> true
        BlockId.METAL_LOCKER -> hashRoll(worldSeed, x, y, z) < 45
        BlockId.TOOL_BIN -> hashRoll(worldSeed, x, y, z) < 35
        else -> false
    }

    fun isLocked(
        worldSeed: Long,
        x: Int,
        y: Int,
        z: Int,
        blockId: Byte,
        unlocked: Set<ContainerCoord>,
    ): Boolean {
        if (!BlockId.isLockableContainer(blockId)) return false
        if (ContainerCoord(x, y, z) in unlocked) return false
        return isInitiallyLocked(worldSeed, x, y, z, blockId)
    }

    fun specForBlock(blockId: Byte): SkillActionSpec = when (blockId) {
        BlockId.SECURITY_SAFE -> SkillActionSpec(
            skill = SkillId.DEVICES,
            difficulty = 3,
            requiredProficiencies = listOf(ProficiencyId.SAFECRACKING, ProficiencyId.LOCKPICKING),
            successSkillXp = 42,
            failSkillXp = 10,
            successProfXp = 28,
            failProfXp = 9,
        )
        BlockId.BUNKER_DOOR -> SkillActionSpec(
            skill = SkillId.DEVICES,
            difficulty = 3,
            requiredProficiencies = listOf(ProficiencyId.LOCKPICKING, ProficiencyId.SAFECRACKING),
            successSkillXp = 38,
            failSkillXp = 9,
            successProfXp = 26,
            failProfXp = 8,
        )
        BlockId.REINFORCED_DOOR,
        BlockId.IRON_DOOR -> SkillActionSpec(
            skill = SkillId.DEVICES,
            difficulty = 2,
            requiredProficiencies = listOf(ProficiencyId.LOCKPICKING),
            successSkillXp = 30,
            failSkillXp = 8,
            successProfXp = 24,
            failProfXp = 7,
        )
        BlockId.SNARE_TRAP,
        BlockId.SPIKE_TRAP,
        BlockId.BEAR_TRAP,
        BlockId.NAILBOARD_TRAP,
        BlockId.CALTROPS,
        BlockId.TRIPWIRE_ALARM,
        -> {
            val diff = CddaTrapKind.fromBlockId(blockId)?.disarmDifficulty ?: 1
            SkillActionSpec(
                skill = SkillId.DEVICES,
                difficulty = diff,
                requiredProficiencies = listOf(ProficiencyId.TRAP_DISARMING),
                successSkillXp = 20 + diff * 6,
                failSkillXp = 6 + diff * 2,
                successProfXp = 18 + diff * 4,
                failProfXp = 7,
            )
        }
        else -> SkillActionSpec(
            skill = SkillId.DEVICES,
            difficulty = 1,
            requiredProficiencies = listOf(ProficiencyId.LOCKPICKING),
            successSkillXp = 26,
            failSkillXp = 7,
            successProfXp = 22,
            failProfXp = 7,
        )
    }

    fun previewAction(
        blockId: Byte,
        skills: PlayerSkills,
        hasLockpickKit: Boolean,
        hasImprovisedPick: Boolean,
        hasMultitool: Boolean = false,
    ): LockActionPreview {
        val spec = specForBlock(blockId)
        val base = SkillActionResolver.preview(spec, skills)
        val toolBonus = when {
            BlockId.isCddaTrap(blockId) -> if (hasLockpickKit) 0.14f else 0.04f
            hasLockpickKit -> 0.18f
            hasImprovisedPick -> 0.05f
            else -> 0f
        } + if (hasMultitool) 0.08f else 0f
        val chance = (base.successChance + toolBonus).coerceIn(0.20f, 0.98f)
        val baseDuration = when {
            blockId == BlockId.SECURITY_SAFE -> 3.6f
            blockId == BlockId.BUNKER_DOOR -> 3.2f
            blockId == BlockId.REINFORCED_DOOR || blockId == BlockId.IRON_DOOR -> 2.8f
            BlockId.isCddaTrap(blockId) -> 1.8f
            else -> 2.4f
        }
        val speedFactor = when {
            hasLockpickKit -> 0.72f
            hasImprovisedPick -> 0.92f
            else -> 1.15f
        } * if (hasMultitool) 0.85f else 1.0f
        val profPenalty = base.missingProficiencies.size * 0.45f
        val duration = ((baseDuration + profPenalty) * speedFactor).coerceIn(0.9f, 5.2f)
        return LockActionPreview(
            blockId = blockId,
            spec = spec,
            successChance = chance,
            durationSeconds = duration,
            missingProficiencies = base.missingProficiencies,
            usedKit = hasLockpickKit || hasMultitool,
            usedImprovisedPick = !hasLockpickKit && !hasMultitool && hasImprovisedPick,
        )
    }

    fun resolveAction(preview: LockActionPreview, rng: Random): LockActionOutcome {
        val succeeded = rng.nextFloat() < preview.successChance
        val skillGain = if (succeeded) preview.spec.successSkillXp.coerceAtLeast(1) else preview.spec.failSkillXp.coerceAtLeast(1)
        val profGainEach = if (succeeded) preview.spec.successProfXp.coerceAtLeast(1) else preview.spec.failProfXp.coerceAtLeast(1)
        val profGains = LinkedHashMap<ProficiencyId, Int>()
        for (p in preview.spec.requiredProficiencies) {
            profGains[p] = profGainEach
        }
        val brokePick = !succeeded && preview.usedImprovisedPick && !BlockId.isCddaTrap(preview.blockId) && rng.nextFloat() < 0.60f
        return LockActionOutcome(
            succeeded = succeeded,
            preview = preview,
            skillXpGain = skillGain,
            profXpGains = profGains,
            brokeImprovisedPick = brokePick,
        )
    }

    /** Encodes unlocked container coordinates as `u:x:y:z` tokens appended to the CSV skills blob. */
    fun encodeUnlocked(unlocked: Set<ContainerCoord>): String {
        if (unlocked.isEmpty()) return ""
        return unlocked.joinToString(",") { "u:${it.x}:${it.y}:${it.z}" }
    }

    /** Decodes all `u:x:y:z` tokens from the shared CSV skills blob, ignoring skill/proficiency tokens and `;TAG=` sections. */
    fun decodeUnlocked(blob: String): MutableSet<ContainerCoord> {
        val out = HashSet<ContainerCoord>()
        val base = baseSkillsPart(blob)
        if (base.isBlank()) return out
        for (part in base.split(',')) {
            val tokens = part.trim().split(':')
            if (tokens.size != 4 || tokens[0] != "u") continue
            val x = tokens[1].toIntOrNull() ?: continue
            val y = tokens[2].toIntOrNull() ?: continue
            val z = tokens[3].toIntOrNull() ?: continue
            out += ContainerCoord(x, y, z)
        }
        return out
    }

    /** Returns the base CSV skills+unlocked segment before any optional `;KEY=` metadata sections. */
    fun baseSkillsPart(blob: String): String {
        val idx = blob.indexOf(';')
        return if (idx >= 0) blob.substring(0, idx) else blob
    }

    /** Extracts an optional `;TAG=value` section embedded in [blob], or null if absent (legacy saves). */
    fun extractMetaSection(blob: String, tag: String): String? {
        if (blob.isBlank()) return null
        val prefix = "$tag="
        val parts = blob.split(';')
        for (i in 1 until parts.size) {
            if (parts[i].startsWith(prefix)) {
                return parts[i].substring(prefix.length)
            }
        }
        return null
    }

    /** Returns true when a CDDA world save lacks the v5 Survival Expansion version tag (`CVER >= 5`). */
    fun isLegacyCddaSave(mode: WorldMode, skillsBlob: String): Boolean {
        if (mode != WorldMode.TIME_FREEZE_DEBUG) return false
        val ver = extractMetaSection(skillsBlob, "CVER")?.toIntOrNull() ?: 0
        return ver < CDDA_TIER5_SAVE_VERSION
    }

    /** Combines encoded skill/proficiency CSV, unlocked containers, and optional CDDA survival/zombie/clock/character/Tier-3B/v4 blobs. */
    fun mergeSaveBlob(
        skillsBlob: String,
        unlocked: Set<ContainerCoord>,
        survivalBlob: String = "",
        zombieBlob: String = "",
        clockSeconds: Double? = null,
        ghostsBlob: String = "",
        worldBoundsBlob: String = "",
        overmapBlob: String = "",
        weatherBlob: String = "",
        cddaSaveVersion: Int? = null,
        activeCharacterId: String = "",
        characterBuildBlob: String = "",
        characterAlive: Boolean? = null,
        characterFlashlightOn: Boolean? = null,
        worldUnlocksBlob: String = "",
        bionicsBlob: String = "",
        mutationsBlob: String = "",
        powerGridBlob: String = "",
        trapsBlob: String = "",
        metabolismBlob: String = "",
        preservationBlob: String = "",
        fireBlob: String = "",
        craftQueueBlob: String = "",
        pausedCraftBlob: String = "",
        corpsesBlob: String = "",
        boilStationsBlob: String = "",
        terminalFlagsBlob: String = "",
        agricultureBlob: String = "",
        bloodDecalsBlob: String = "",
        floorBrassBlob: String = "",
        waterFixturesBlob: String = "",
        fuelFixturesBlob: String = "",
        darkenedLightsBlob: String = "",
        lockedDownDoorsBlob: String = "",
        silencedAlarmsBlob: String = "",
        droppedPacksBlob: String = "",
        quickDrawRigBlob: String = "",
        martialArtsBlob: String = "",
        hazardBlob: String = "",
        stimulantBlob: String = "",
        metalworkBlob: String = "",
        lodgedBlob: String = "",
        weakpointsBlob: String = "",
        containersBlob: String = "",
        zonesBlob: String = "",
        autoPickupBlob: String = "",
        illnessBlob: String = "",
        mentalBlob: String = "",
        traitGearBlob: String = "",
        zombiePopulatedChunksBlob: String = "",
        physicalFluidsBlob: String = "",
        powerCablesBlob: String = "",
        livestockBlob: String = "",
        tanningBlob: String = "",
        kilnsBlob: String = "",
    ): String {
        val unlockedPart = encodeUnlocked(unlocked)
        val base = when {
            skillsBlob.isBlank() -> unlockedPart
            unlockedPart.isBlank() -> skillsBlob
            else -> "$skillsBlob,$unlockedPart"
        }
        val sb = StringBuilder(base)
        if (survivalBlob.isNotBlank()) sb.append(";SURV=").append(survivalBlob)
        if (zombieBlob.isNotBlank()) sb.append(";ZOMB=").append(zombieBlob)
        if (clockSeconds != null && clockSeconds.isFinite() && clockSeconds >= 0.0) {
            val centis = kotlin.math.round(clockSeconds * 100.0).toLong().coerceAtLeast(0L)
            sb.append(";CLK=").append(centis / 100L).append('.').append((centis % 100L).toString().padStart(2, '0'))
        }
        if (ghostsBlob.isNotBlank()) sb.append(";BLUE=").append(ghostsBlob)
        if (worldBoundsBlob.isNotBlank()) sb.append(";WBND=").append(worldBoundsBlob)
        if (overmapBlob.isNotBlank()) sb.append(";OMAP=").append(overmapBlob)
        if (weatherBlob.isNotBlank()) sb.append(";WTHR=").append(weatherBlob)
        if (cddaSaveVersion != null && cddaSaveVersion > 0) sb.append(";CVER=").append(cddaSaveVersion)
        if (activeCharacterId.isNotBlank()) sb.append(";CHID=").append(activeCharacterId)
        if (characterBuildBlob.isNotBlank()) sb.append(";CBLD=").append(characterBuildBlob)
        if (characterAlive != null) sb.append(";CALV=").append(if (characterAlive) "1" else "0")
        if (characterFlashlightOn != null) sb.append(";CFL=").append(if (characterFlashlightOn) "1" else "0")
        if (worldUnlocksBlob.isNotBlank()) sb.append(";WUNL=").append(worldUnlocksBlob)
        if (bionicsBlob.isNotBlank()) sb.append(";BION=").append(bionicsBlob)
        if (mutationsBlob.isNotBlank()) sb.append(";MUTS=").append(mutationsBlob)
        if (powerGridBlob.isNotBlank()) sb.append(";GRID=").append(powerGridBlob)
        if (trapsBlob.isNotBlank()) sb.append(";TRAP=").append(trapsBlob)
        if (metabolismBlob.isNotBlank()) sb.append(";METB=").append(metabolismBlob)
        if (preservationBlob.isNotBlank()) sb.append(";PRES=").append(preservationBlob)
        if (fireBlob.isNotBlank()) sb.append(";FIRE=").append(fireBlob)
        if (craftQueueBlob.isNotBlank()) sb.append(";QUEU=").append(craftQueueBlob)
        if (pausedCraftBlob.isNotBlank()) sb.append(";PCRF=").append(pausedCraftBlob)
        if (corpsesBlob.isNotBlank()) sb.append(";CORP=").append(corpsesBlob)
        if (boilStationsBlob.isNotBlank()) sb.append(";BOIL=").append(boilStationsBlob)
        if (terminalFlagsBlob.isNotBlank()) sb.append(";TERM=").append(terminalFlagsBlob)
        if (agricultureBlob.isNotBlank()) sb.append(";AGRI=").append(agricultureBlob)
        if (bloodDecalsBlob.isNotBlank()) sb.append(";BLD=").append(bloodDecalsBlob)
        if (floorBrassBlob.isNotBlank()) sb.append(";BRS=").append(floorBrassBlob)
        if (waterFixturesBlob.isNotBlank()) sb.append(";WFX=").append(waterFixturesBlob)
        if (fuelFixturesBlob.isNotBlank()) sb.append(";FFX=").append(fuelFixturesBlob)
        if (darkenedLightsBlob.isNotBlank()) sb.append(";DLT=").append(darkenedLightsBlob)
        if (lockedDownDoorsBlob.isNotBlank()) sb.append(";LKD=").append(lockedDownDoorsBlob)
        if (silencedAlarmsBlob.isNotBlank()) sb.append(";SAL=").append(silencedAlarmsBlob)
        if (droppedPacksBlob.isNotBlank()) sb.append(";PACK=").append(droppedPacksBlob)
        if (quickDrawRigBlob.isNotBlank()) sb.append(";HLST=").append(quickDrawRigBlob)
        if (martialArtsBlob.isNotBlank()) sb.append(";MART=").append(martialArtsBlob)
        if (hazardBlob.isNotBlank()) sb.append(";HAZD=").append(hazardBlob)
        if (stimulantBlob.isNotBlank()) sb.append(";STIM=").append(stimulantBlob)
        if (metalworkBlob.isNotBlank()) sb.append(";MW=").append(metalworkBlob)
        if (lodgedBlob.isNotBlank()) sb.append(";LODG=").append(lodgedBlob)
        if (weakpointsBlob.isNotBlank()) sb.append(";WKPT=").append(weakpointsBlob)
        if (containersBlob.isNotBlank()) sb.append(";CONT=").append(containersBlob)
        if (zonesBlob.isNotBlank()) sb.append(";ZONE=").append(zonesBlob)
        if (autoPickupBlob.isNotBlank()) sb.append(";APKP=").append(autoPickupBlob)
        if (illnessBlob.isNotBlank()) sb.append(";ILLN=").append(illnessBlob)
        if (mentalBlob.isNotBlank()) sb.append(";MIND=").append(mentalBlob)
        if (traitGearBlob.isNotBlank()) sb.append(";TGR=").append(traitGearBlob)
        if (zombiePopulatedChunksBlob.isNotBlank()) sb.append(";ZPOP=").append(zombiePopulatedChunksBlob)
        if (physicalFluidsBlob.isNotBlank()) sb.append(";FLUIDS=").append(physicalFluidsBlob)
        if (powerCablesBlob.isNotBlank()) sb.append(";CABLES=").append(powerCablesBlob)
        if (livestockBlob.isNotBlank()) sb.append(";LIVE=").append(livestockBlob)
        if (tanningBlob.isNotBlank()) sb.append(";TAN=").append(tanningBlob)
        if (kilnsBlob.isNotBlank()) sb.append(";KILN=").append(kilnsBlob)
        return sb.toString()
    }

    private fun hashRoll(seed: Long, x: Int, y: Int, z: Int): Int {
        var h = seed xor 0x5DEECE66DL
        h = (h xor (x.toLong() * 341873128712L)) * -4658895280553007687L
        h = (h xor (y.toLong() * 132897987541L)) * -7723592293110705685L
        h = (h xor (z.toLong() * 754981239871L)) * -7046029254386353131L
        h = h xor (h ushr 31)
        return ((h and 0x7FFFFFFFL) % 100L).toInt()
    }
}
