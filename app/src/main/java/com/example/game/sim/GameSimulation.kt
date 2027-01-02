package com.example.game.sim

import androidx.annotation.StringRes
import com.example.R
import com.example.game.audio.ProceduralAudioEngine
import com.example.game.core.BiomeBlueprintRoller
import com.example.game.core.BiomeKind
import com.example.game.core.BiomePreviewState
import com.example.game.core.BiomeRegion
import com.example.game.core.PendingBiomeRoll
import com.example.game.core.BlockDef
import com.example.game.core.BlockId
import com.example.game.core.BlockRegistry
import com.example.game.core.BossProgressRecord
import com.example.game.core.CameraMode
import com.example.game.core.CommandBus
import com.example.game.core.CompassTarget
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.HudToast
import com.example.game.core.InputState
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.RaycastHit
import com.example.game.core.SaveSnapshot
import com.example.game.core.TileId
import com.example.game.core.TimeFreezeState
import com.example.game.core.ToolTier
import com.example.game.core.ToolType
import com.example.game.core.UiText
import com.example.game.core.WorldGrid
import com.example.game.core.WorldLoadPayload
import com.example.game.core.WorldMetaData
import com.example.game.core.WorldMode
import kotlin.random.Random

/**
 * Thin GL-thread owned 60 Hz simulation coordinator facade.
 * Holds shared world/player/entity state, orchestrates the ordered frame loop in [step],
 * routes UI [CommandBus] commands, and delegates domain mechanics to focused subsystems:
 * - [PlayerPhysicsSystem] (movement, collision, hazards, status effects, damage/respawn)
 * - [WaterFlowSystem] (fluid sources, flood waves, flow reconciliation)
 * - [FarmingAndFireSystem] (farmland, plant/tree/column growth, Bone Meal, fire lifecycle)
 * - [WorldInteractionSystem] (raycasting, mining, placement, buckets/food/milk, End Portal)
 * - [ProgressionAndLootSystem] (crafting, smelting, enchanting, upgrades, XP, loot, particles)
 * - [CombatAndAiSystem] (animals, bosses, Ender Void Dragon, bow, projectiles & shockwaves)
 * - [WorldPersistenceSystem] (new world, save/load hydration, tracked indices, HUD snapshots)
 */
class GameSimulation(
    val input: InputState,
    val commands: CommandBus,
    internal val audio: ProceduralAudioEngine,
    internal val onHudUpdate: (HudSnapshot) -> Unit,
    internal val onRequestSave: (SaveSnapshot) -> Unit,
    internal val onRequestClearSave: () -> Unit,
    internal val onRequestOpenCraft: () -> Unit = {},
    internal val onRequestOpenFurnace: () -> Unit = {},
    internal val onRequestOpenChest: () -> Unit = {},
    internal val onRequestOpenSign: () -> Unit = {},
    internal val onLoadStreamedColumn: ((slotId: String, cx: Int, cz: Int, chunksY: Int) -> com.example.game.core.StreamedColumn?)? = null,
    internal val onSaveStreamedColumns: ((slotId: String, columns: List<com.example.game.core.StreamedColumn>) -> Unit)? = null,
) {
    companion object {
        const val MAX_ANIMALS = 16
        const val SHEEP_WOOL_REGROW_SECONDS = 160f
        const val STAND_HEIGHT = 1.72f
        const val CROUCH_HEIGHT = 1.44f
        const val STAND_EYE_OFFSET = 1.56f
        const val CROUCH_EYE_OFFSET = 1.24f
        const val MAX_PITCH_DEG = 89f
        const val SWING_DECAY_RATE = 4.2f
        const val PLACE_REPEAT_INTERVAL = 0.20f
        const val BONE_MEAL_GROW_CHANCE = 0.33f
        const val CACTUS_MAX_HEIGHT = 4
        const val SUGAR_CANE_MAX_HEIGHT = 8
        const val BAMBOO_MAX_HEIGHT = 8
        const val KELP_MAX_HEIGHT = 6
        const val FIRE_BURNOUT_SECONDS = 18f
        const val MAX_TRACKED_FIRE = 64
        const val PLAYER_HALF_WIDTH = 0.30f
        const val SNEAK_EDGE_OVERHANG = 0.29f
        const val WATER_FLOW_RADIUS = BlockMechanics.WATER_FLOW_RADIUS
        const val WATER_SPREAD_INTERVAL = BlockMechanics.WATER_SPREAD_INTERVAL
        const val LAVA_FLOW_RADIUS = BlockMechanics.LAVA_FLOW_RADIUS
        const val LAVA_SPREAD_INTERVAL = BlockMechanics.LAVA_SPREAD_INTERVAL
        /** Horizontal Chebyshev tile radius for CDDA dismantling, deconstruction, and object interaction (1 = player tile + 8 adjacent tiles). */
        const val CDDA_CLOSE_TILE_RADIUS = 1
        /** Maximum voxel raycast distance for CDDA block targeting (covers diagonal adjacent floor/ceiling corners). */
        const val CDDA_INTERACT_RAY_REACH = 2.6f

        fun isInteractiveBlock(blockId: Byte): Boolean = BlockMechanics.isInteractiveBlock(blockId)

        fun growthRateMultiplier(blockId: Byte, nearWater: Boolean): Float =
            BlockMechanics.growthRateMultiplier(blockId, nearWater)

        fun shouldBypassInteract(isSneaking: Boolean, targetBlockId: Byte, heldPlaceBlockId: Byte): Boolean =
            BlockMechanics.shouldBypassInteract(isSneaking, targetBlockId, heldPlaceBlockId)

        fun hasSolidNeighbor(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
            BlockMechanics.hasSolidNeighbor(world, x, y, z)

        fun findAdjacentAirBridgeTarget(
            world: WorldGrid,
            ox: Float, oy: Float, oz: Float,
            dx: Float, dy: Float, dz: Float,
            playerX: Float, playerY: Float, playerZ: Float,
            playerHeight: Float = CROUCH_HEIGHT,
            maxDist: Float = 4.6f,
        ): Triple<Int, Int, Int>? = BlockMechanics.findAdjacentAirBridgeTarget(
            world, ox, oy, oz, dx, dy, dz, playerX, playerY, playerZ, playerHeight, maxDist,
        )

        fun applyFluidReaction(world: WorldGrid, x: Int, y: Int, z: Int, placedFluid: Byte): Int =
            BlockMechanics.applyFluidReaction(world, x, y, z, placedFluid)

        fun isWaterPassable(blockId: Byte): Boolean = BlockMechanics.isWaterPassable(blockId)

        fun isLavaPassable(blockId: Byte): Boolean = BlockMechanics.isLavaPassable(blockId)

        fun canPlaceCactus(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
            BlockMechanics.canPlaceCactus(world, x, y, z)

        fun canPlaceSugarCane(world: WorldGrid, x: Int, y: Int, z: Int): Boolean =
            BlockMechanics.canPlaceSugarCane(world, x, y, z)

        fun trySproutSurfaceFlora(
            world: WorldGrid,
            rng: Random,
            waterSources: Set<Int> = emptySet(),
            chance: Float = 0.22f,
            radius: Int = 8,
        ): Pair<Int, Byte>? = BlockMechanics.trySproutSurfaceFlora(world, rng, waterSources, chance, radius)

        fun computeWaterFlowArea(
            world: WorldGrid,
            sourceX: Int, sourceY: Int, sourceZ: Int,
            maxRadius: Int = WATER_FLOW_RADIUS,
            maxRing: Int = Int.MAX_VALUE,
        ): Set<Int> = BlockMechanics.computeWaterFlowArea(world, sourceX, sourceY, sourceZ, maxRadius, maxRing)

        fun applyWaterFlow(
            world: WorldGrid,
            sourceX: Int, sourceY: Int, sourceZ: Int,
            maxRadius: Int = WATER_FLOW_RADIUS,
        ): Int = BlockMechanics.applyWaterFlow(world, sourceX, sourceY, sourceZ, maxRadius)

        fun computeLavaFlowArea(
            world: WorldGrid,
            sourceX: Int, sourceY: Int, sourceZ: Int,
            maxRadius: Int = LAVA_FLOW_RADIUS,
            maxRing: Int = Int.MAX_VALUE,
        ): Set<Int> = BlockMechanics.computeLavaFlowArea(world, sourceX, sourceY, sourceZ, maxRadius, maxRing)

        fun applyLavaFlow(
            world: WorldGrid,
            sourceX: Int, sourceY: Int, sourceZ: Int,
            maxRadius: Int = LAVA_FLOW_RADIUS,
        ): Int = BlockMechanics.applyLavaFlow(world, sourceX, sourceY, sourceZ, maxRadius)

        fun isToolSufficient(def: BlockDef, toolType: ToolType, toolTier: ToolTier): Boolean =
            BlockMechanics.isToolSufficient(def, toolType, toolTier)

        fun applyFortuneQty(baseQty: Int, fortuneLevel: Int, maxCap: Int, rng: Random): Int =
            BlockMechanics.applyFortuneQty(baseQty, fortuneLevel, maxCap, rng)

        fun resolveBlockHarvest(
            blockId: Byte,
            toolType: ToolType,
            toolTier: ToolTier,
            enchant: Int,
            rng: Random,
        ): HarvestOutcome = BlockMechanics.resolveBlockHarvest(blockId, toolType, toolTier, enchant, rng)

        fun applyGravityAt(world: WorldGrid, x: Int, y: Int, z: Int): Int =
            BlockMechanics.applyGravityAt(world, x, y, z)

        fun applyGravityAbove(world: WorldGrid, x: Int, startY: Int, z: Int) =
            BlockMechanics.applyGravityAbove(world, x, startY, z)
    }

    // Core world, inventory, and active entity state
    val world = WorldGrid()
    val slots: Array<InventorySlot> = Array(InventoryOps.TOTAL_SLOTS) { InventorySlot() }
    val bossProgress: Array<BossProgressRecord> = Array(5) { BossProgressRecord(it) }

    val drops = mutableListOf<LootDrop>()
    val particles = ArrayList<Particle>(256)
    val projectiles = mutableListOf<Projectile>()
    val shockwaves = mutableListOf<ShockwaveRing>()
    val animals = mutableListOf<PassiveAnimalEntityState>()
    val growthNodes = LinkedHashMap<Int, GrowthNode>()

    val waterSources = LinkedHashSet<Int>()
    val flowingWater = LinkedHashSet<Int>()
    internal val sourceWave = HashMap<Int, Int>()

    val lavaSources = LinkedHashSet<Int>()
    val flowingLava = LinkedHashSet<Int>()
    internal val lavaSourceWave = HashMap<Int, Int>()

    internal val farmlandTiles = LinkedHashSet<Int>()
    internal val dryFarmlandTimers = HashMap<Int, Float>()
    internal val activeFireTimers = HashMap<Int, Float>()

    val chestInventories = HashMap<Int, Array<InventorySlot>>()
    val signTexts = HashMap<Int, String>()
    val blockStates = HashMap<Int, Int>()
    val poweredCoords = HashSet<Int>()
    val primedTnts = mutableListOf<PrimedTntState>()
    var fishingBobber: FishingBobberState? = null
    val coralDryTimers = HashMap<Int, Float>()
    val composterTimers = HashMap<Int, Float>()
    internal val trackedCorals = LinkedHashSet<Int>()
    internal val trackedSculks = LinkedHashSet<Int>()
    internal val trackedBookshelves = LinkedHashSet<Int>()
    internal val trackedRedstoneBlocks = LinkedHashSet<Int>()
    internal val trackedAltars = LinkedHashSet<Int>()
    internal val trackedFurnaces = LinkedHashSet<Int>()
    var compassTarget: CompassTarget = CompassTarget.CORE
    var activeChestCoord: Int? = null
    var activeSignCoord: Int? = null
    var activeJukeboxTrack: Int = 0
    var activeJukeboxCoord: Int? = null

    var burnTimer = 0f
    var poisonTimer = 0f
    var slowTimer = 0f

    var activeBoss: ActiveBossState? = null
    var activeDragon: ActiveDragonState? = null
    var targetHit: RaycastHit? = null
    internal var nextAnimalId = 1
    internal var nextDropId = 1L

    // Furnace state
    var activeFurnaceRecipeId: String? = null
    var furnaceElapsed: Float = 0f
    var furnaceFuelCharges: Int = 0

    // Player physics & combat state
    var playerX = 0.5f
    var playerY = 1.05f
    var playerZ = 0.5f
    var velX = 0f
    var velY = 0f
    var velZ = 0f
    var yaw = 0f
    var pitch = -28f
    var onGround = false
    var coyoteTimer = 0f
    var jumpBuffer = 0f
    var walkBobPhase = 0f
    var walkAmount = 0f
    var swingProgress = 0f
    var miningHitSoundTimer = 0f
    var attackCooldown = 0f
    var bowCooldown = 0f
    var flashlightOn = false
    internal var flashlightDrainAccum = 0f
    internal var idleStatsRefreshAccum = 0f
    var invulnTimer = 0f
    var screenShake = 0f
    var peekOffsetX = 0f
    var peekOffsetY = 0f
    var peekOffsetZ = 0f
    var peekDirLabel: String? = null
    var lastDoorListenReadout: String? = null
    var isBlocking: Boolean = false
    var blockRaisedTimer: Float = 0f
    var shoveCooldown: Float = 0f

    // Player stats & settings
    @Volatile var loaded = false
    var hasExistingSave = false
    var slotId: String = WorldMetaData.DEFAULT_SLOT_ID
    var worldName: String = WorldMetaData.DEFAULT_WORLD_NAME
    var worldMode: WorldMode = WorldMode.FORGIVING
        set(value) {
            field = value
            BlockRegistry.setActiveMode(value)
        }
    var blocksMined = 0
    var phaseIndex = 0
    var discoveredBiomesMask = 0
    var seedBagDuplicateStreak = 0
    val placedBiomes = mutableListOf<BiomeRegion>()
    val pendingBiomeRolls = HashMap<BiomeKind, PendingBiomeRoll>()
    var biomePreview: BiomePreviewState? = null

    fun getOrCreatePendingBiomeRoll(kind: BiomeKind): PendingBiomeRoll =
        pendingBiomeRolls.getOrPut(kind) { BiomeBlueprintRoller.roll(kind, rng) }

    fun consumeAndAdvanceBiomeRoll(kind: BiomeKind): PendingBiomeRoll {
        val current = getOrCreatePendingBiomeRoll(kind)
        pendingBiomeRolls[kind] = BiomeBlueprintRoller.roll(kind, rng)
        return current
    }
    var dayTime = 0.22f
    var dayCount = 0
    var moonPhase: Int
        get() = com.example.game.core.VoxelLightEngine.moonPhaseFromDayCount(dayCount)
        set(value) { dayCount = ((value % 8) + 8) % 8 }
    var health = 20f
    var maxHealth = 20f
    var hunger = 20f
    var xp = 0
    var level = 1
    val skills = com.example.game.core.PlayerSkills()

    data class BushCoord(val x: Int, val y: Int, val z: Int)

    var activeCraft: ActiveCraftState? = null
    val bushRegrowthTimers = HashMap<BushCoord, Float>()
    val unlockedContainers = HashSet<com.example.game.core.ContainerCoord>()
    val terminalLockouts = HashMap<com.example.game.core.ContainerCoord, Float>()
    val blockDamage = HashMap<com.example.game.core.ContainerCoord, BlockDamageEntry>()
    val ghostBlueprints = LinkedHashMap<com.example.game.core.ContainerCoord, com.example.game.core.PlacedGhostBlueprint>()
    var activeBlueprintId: String? = null
    var blueprintFacing: Int = com.example.game.core.BlockOrientation.FACING_SOUTH
    var blueprintPlacementPreview: com.example.game.core.BlueprintPlacementPreview? = null
    internal val furnitureSystem = CddaFurnitureSystem(this)

    // CDDA movement, stamina & exact turn-clock state (active in TIME_FREEZE_DEBUG)
    var characterBuild: com.example.game.core.CddaCharacterBuild =
        com.example.game.core.CddaCharacterBuild.defaultSurvivor()
    var effectiveStats: com.example.game.core.EffectiveCharacterStats =
        characterBuild.computeEffectiveStats()
    var activeCharacterId: String = com.example.game.core.CddaCharacterBuild.DEFAULT_CHARACTER_ID
    var cddaCharacterDead: Boolean = false
    var stamina: Float = com.example.game.core.CddaMovementAndTime.MAX_STAMINA
    var maxStamina: Float = com.example.game.core.CddaMovementAndTime.MAX_STAMINA
    var cddaSpeed: Int = com.example.game.core.CddaMovementAndTime.BASE_SPEED
    var currentMoveCost: Int = com.example.game.core.CddaMovementAndTime.BASE_MOVE_COST
    var currentMoveMode: com.example.game.core.CddaMoveMode = com.example.game.core.CddaMoveMode.WALK
    var worldElapsedSeconds: Double = com.example.game.core.CddaMovementAndTime.STARTING_CLOCK_SECONDS
    var playerStrength: Int = com.example.game.core.CddaWeightAndEncumbrance.DEFAULT_STRENGTH
    var cddaEncumbrance: com.example.game.core.CddaEncumbranceSnapshot =
        com.example.game.core.CddaWeightAndEncumbrance.computeState(slots, playerStrength)
    var sprintXpAccum: Float = 0f
    var swimXpAccum: Float = 0f
    var jumpXpAccum: Float = 0f
    val cddaSurvival = com.example.game.core.CddaSurvivalState()
    val cddaBionics = com.example.game.core.CddaBionicState()
    val weakpoints = com.example.game.core.WeakpointKnowledgeState()
    val scentGrid = com.example.game.core.CddaScentGrid()
    var isDiving: Boolean = false
    var isSinking: Boolean = false
    var breathSeconds: Float = com.example.game.core.CddaSwimmingRules.BASE_BREATH_SECONDS
    var maxBreathSeconds: Float = com.example.game.core.CddaSwimmingRules.BASE_BREATH_SECONDS
    // Tier 2 state stores
    val containerStore = com.example.game.core.NestedContainerStore()
    var activeContainerId: Int = 0
    val zoneManager = com.example.game.core.BaseZoneManager()
    var zoneEditMode: Boolean = false
    var activeZonePaintKind: com.example.game.core.BaseZoneKind = com.example.game.core.BaseZoneKind.FOOD
    var zonePendingCornerX: Int? = null
    var zonePendingCornerZ: Int? = null
    var lastZoneSortSummary: String = ""
    var autoPickupSettings = com.example.game.core.AutoPickupSettings()
    val traitGearState = com.example.game.core.AsthmaAndGlassesState()
    val illnessState = com.example.game.core.CommonIllnessState()
    val mentalState = com.example.game.core.MentalThresholdState()
    var hallucinationAlpha: Float = 0f
    val cddaMutations = com.example.game.core.CddaMutationState()
    val cddaTraps = com.example.game.core.CddaTrapManager()
    val cddaLivestock = com.example.game.core.CddaLivestockManager()
    val cddaTanning = com.example.game.core.CddaTanningManager()
    val cddaPotteryKiln = com.example.game.core.CddaPotteryKilnManager()
    var inspectedLivestockId: Int = 0
    val cddaPowerGrid = com.example.game.core.CddaPowerGridManager()
    val cddaMetabolism = com.example.game.core.CddaMetabolismState()
    val cddaPreservation = com.example.game.core.CddaPreservationSystem()
    val cddaMetalwork = com.example.game.core.CddaMetalworkSystem()
    val lodgedProjectiles = mutableListOf<com.example.game.core.LodgedProjectile>()
    internal var nextLodgedId: Int = 1
    var selectedBowAmmo: com.example.game.core.BowAmmoType = com.example.game.core.BowAmmoType.WOOD_ARROW
    var isAimingThrow: Boolean = false
    var throwPreviewArc: com.example.game.core.ThrowPreviewArc? = null
    var activeMetalworkCoord: com.example.game.core.ContainerCoord? = null
    val cddaFireAndSmoke = com.example.game.core.CddaFireAndSmokeEngine()
    val worldUnlockLedger = com.example.game.core.CddaWorldUnlockLedger()
    val cddaCraftQueue = com.example.game.core.CddaCraftQueueManager()
    val cddaButchery = com.example.game.core.CddaAnimalButcheryManager()
    val cddaBoilStations = com.example.game.core.HeatBoilStationManager()
    val cddaPhysicalFluids = com.example.game.core.CddaPhysicalFluidEngine()
    val cddaAgriculture = com.example.game.core.CddaAgricultureManager()
    val cddaBloodDecals = com.example.game.core.BloodDecalManager()
    val cddaFloorBrass = com.example.game.core.FloorBrassManager()
    val cddaWaterFixtures = com.example.game.core.WaterFixtureManager()
    val cddaFuelFixtures = com.example.game.core.FuelFixtureManager()
    private var rainPuddleAccum: Float = 0f
    val activeCampFlares = ArrayList<ActiveCampFlare>()
    private var smokeParticleAccum: Float = 0f
    var firearmRecoilClimbDeg: Float = 0f
    var trapScanAccum: Float = 0f
    var bloodScentAccum: Float = 0f
    var lastSpottedTrapToastCoord: com.example.game.core.ContainerCoord? = null
    var activeTerminalCoord: com.example.game.core.ContainerCoord? = null
    var activeTerminalShowLogs: Boolean = false
    val terminalFlags = HashMap<com.example.game.core.ContainerCoord, Int>()
    val lockedDownDoors = HashSet<com.example.game.core.ContainerCoord>()
    val silencedAlarms = HashSet<com.example.game.core.ContainerCoord>()
    var inspectedPowerNodeCoord: com.example.game.core.ContainerCoord? = null
    var pendingPowerCableSource: com.example.game.core.ContainerCoord? = null
    var isGrippingLadder: Boolean = false
    var grippedLadderCoord: com.example.game.core.ContainerCoord? = null
    private var lastHandsOccupiedToastTime: Float = -10f
    internal val tier3BHandler = CddaTier3BHandler(this)
    internal val tier5Handler = CddaTier5Handler(this)
    internal val terminalHandler = CddaTerminalHandler(this)
    internal val roomClearingHandler = CddaRoomClearingHandler(this)
    internal val aimHazardHandler = CddaAimMartialArtsHazardHandler(this)
    internal val wildHygieneHandler = CddaWildAndHygieneHandler(this)
    internal val wave1Handler = CddaWave1FluidsAndPowerHandler(this)
    internal val livestockHandler = CddaLivestockHandler(this)
    internal val homesteadCraftsHandler = CddaHomesteadCraftsHandler(this)
    val droppedPacks = ArrayList<com.example.game.core.DroppedPackState>()
    var nextDroppedPackId: Int = 1
    var quickDrawRig = com.example.game.core.QuickDrawRigState()
    val armedC4Charges = ArrayList<com.example.game.core.ArmedC4Charge>()
    val activeNoisemakers = ArrayList<com.example.game.core.ActiveNoisemaker>()
    var nextRoomClearingEntityId: Int = 1

    fun isWearingBackpack(): Boolean = roomClearingHandler.isWearingBackpack()
    fun dropWornBackpack(): Boolean = roomClearingHandler.dropWornBackpack()
    fun findNearestDroppedPack(maxDist: Float = 2.2f) = roomClearingHandler.findNearestDroppedPack(maxDist)
    fun retrieveDroppedPack(packId: Int): Boolean = roomClearingHandler.retrieveDroppedPack(packId)
    fun quickDrawHolster(): Boolean = roomClearingHandler.quickDrawHolster()
    fun quickDrawSheath(): Boolean = roomClearingHandler.quickDrawSheath()
    fun plantC4Charge(bx: Int, by: Int, bz: Int): Boolean = roomClearingHandler.plantC4Charge(bx, by, bz)
    fun performShove(): Boolean = roomClearingHandler.performShove()
    fun setActiveBlock(active: Boolean) = roomClearingHandler.setBlocking(active)
    val weatherState = com.example.game.core.WeatherAndSeasonState()
    val overmapState = com.example.game.core.OvermapState()
    private var lastOvermapOmX: Int = Int.MIN_VALUE
    private var lastOvermapOmZ: Int = Int.MIN_VALUE
    private var lastOvermapZTier: com.example.game.core.OvermapZTier? = null
    private var lastOvermapElevRadius: Int = 0

    fun isClimbingFence(): Boolean =
        worldMode == WorldMode.TIME_FREEZE_DEBUG && activeCraft?.actionKind == TimedActionKind.CLIMB_FENCE

    fun isHandsOccupiedForTraversal(): Boolean =
        worldMode == WorldMode.TIME_FREEZE_DEBUG && (isClimbingFence() || isGrippingLadder)

    fun handsOccupiedReasonLabel(): String = when {
        worldMode != WorldMode.TIME_FREEZE_DEBUG -> ""
        isClimbingFence() -> "HANDS OCCUPIED · CLIMBING"
        isGrippingLadder -> "HANDS OCCUPIED · ON LADDER"
        else -> ""
    }

    internal fun notifyHandsOccupied() {
        if (worldTime - lastHandsOccupiedToastTime >= 0.85f) {
            lastHandsOccupiedToastTime = worldTime
            val msg = if (isClimbingFence()) {
                "Hands occupied climbing fence — items & weapons disabled"
            } else {
                "Hands gripping ladder — release ladder to use items or weapons"
            }
            showToast(msg, 0xFFF59E0B)
            pushHudSnapshot()
        }
    }

    /** True when block ([bx], [by], [bz]) is within immediate adjacent-tile reach of the player. */
    fun isBlockWithinCloseReach(bx: Int, by: Int, bz: Int): Boolean {
        val px = kotlin.math.floor(playerX).toInt()
        val py = kotlin.math.floor(playerY).toInt()
        val pz = kotlin.math.floor(playerZ).toInt()
        return kotlin.math.abs(bx - px) <= CDDA_CLOSE_TILE_RADIUS &&
            kotlin.math.abs(bz - pz) <= CDDA_CLOSE_TILE_RADIUS &&
            by in (py - 1)..(py + 2)
    }

    /** Enforces adjacent-tile reach strictly in CDDA mode while preserving sandbox reach in Classic/Traditional modes. */
    fun isBlockInteractable(bx: Int, by: Int, bz: Int): Boolean =
        worldMode != WorldMode.TIME_FREEZE_DEBUG || isBlockWithinCloseReach(bx, by, bz)

    /** Notifies the player when an attempted interaction or dismantle target is outside immediate reach. */
    fun notifyTooFarToInteract(message: String = "Move closer to interact") {
        showToast(message, 0xFFF59E0B)
        pushHudSnapshot()
    }

    fun computeLadderHudState(): com.example.game.core.LadderHudState {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return com.example.game.core.LadderHudState()
        val reachable = com.example.game.core.CddaTraversalRules.findReachableLadder(
            world, playerX, playerY, playerZ, ::isBlockSolidForMovement,
        )
        val anchor = grippedLadderCoord?.let { Triple(it.x, it.y, it.z) } ?: reachable
        val near = isGrippingLadder || reachable != null
        if (!near || anchor == null) return com.example.game.core.LadderHudState()
        val (lx, ly, lz) = anchor
        val canUp = isGrippingLadder && !physicsSystem.collidesPlayer(playerX, playerY + 0.18f, playerZ)
        val canDown = isGrippingLadder && (
            !physicsSystem.collidesPlayer(playerX, playerY - 0.18f, playerZ) ||
                (world.inBounds(lx, ly - 1, lz) && world.getBlock(lx, ly - 1, lz) == BlockId.LADDER)
            )
        return com.example.game.core.LadderHudState(
            nearLadder = true,
            isGripping = isGrippingLadder,
            canClimbUp = canUp,
            canDescend = canDown,
            ladderX = lx,
            ladderY = ly,
            ladderZ = lz,
        )
    }

    internal fun completeLadderClimbOff(
        exit: com.example.game.core.CddaTraversalRules.LadderTopExit,
        toastMessage: String,
    ) {
        playerX = exit.destX
        playerY = exit.destY
        playerZ = exit.destZ
        velX = 0f
        velY = 0f
        velZ = 0f
        onGround = true
        isGrippingLadder = false
        grippedLadderCoord = null
        input.ladderClimbUpHeld = false
        input.ladderClimbDownHeld = false
        audio.playHit(com.example.game.core.SoundKind.WOOD)
        showToast(toastMessage, 0xFF34D399)
        pushHudSnapshot()
    }

    fun handleToggleLadderGrip() {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (isGrippingLadder) {
            val anchor = grippedLadderCoord
            val hasGroundNow = physicsSystem.findSupportingFloorTopY(playerX, playerY, playerZ, maxGapBelow = 0.25f) != null
            if (!hasGroundNow && anchor != null) {
                val topLadderY = com.example.game.core.CddaTraversalRules.findTopOfLadderColumn(
                    world, anchor.x, anchor.y, anchor.z,
                )
                val yawRad = Math.toRadians(yaw.toDouble()).toFloat()
                val fwdX = kotlin.math.sin(yawRad)
                val fwdZ = -kotlin.math.cos(yawRad)
                val topExit = com.example.game.core.CddaTraversalRules.findLadderTopExit(
                    world = world,
                    isSolidForMovement = ::isBlockSolidForMovement,
                    supportTopAt = physicsSystem::supportTopForBlock,
                    collidesPlayerAt = { tx, ty, tz -> physicsSystem.collidesPlayer(tx, ty, tz) },
                    ladderX = anchor.x,
                    topLadderY = topLadderY,
                    ladderZ = anchor.z,
                    preferDirX = fwdX,
                    preferDirZ = fwdZ,
                )
                if (topExit != null && playerY >= topExit.destY - 0.85f) {
                    completeLadderClimbOff(topExit, toastMessage = "Climbed off ladder — hands free")
                    return
                }
            }
            isGrippingLadder = false
            grippedLadderCoord = null
            input.ladderClimbUpHeld = false
            input.ladderClimbDownHeld = false
            velY = 0f
            audio.playHit(com.example.game.core.SoundKind.WOOD)
            showToast("Released ladder — hands free", 0xFF94A3B8)
            pushHudSnapshot()
            return
        }
        if (activeCraft != null) {
            showToast("Finish or cancel current action first", 0xFFF59E0B)
            return
        }
        val found = com.example.game.core.CddaTraversalRules.findReachableLadder(
            world, playerX, playerY, playerZ, ::isBlockSolidForMovement,
        )
        if (found == null) {
            showToast("Move next to a ladder to grip it", 0xFFF59E0B)
            pushHudSnapshot()
            return
        }
        val (lx, ly, lz) = found
        val footY = kotlin.math.floor(playerY + 0.05f).toInt()
        isGrippingLadder = true
        grippedLadderCoord = com.example.game.core.ContainerCoord(lx, ly, lz)
        input.isMining = false
        input.pointerMineActive = false
        input.attackQueued = false
        input.placeQueued = false
        input.isPlacing = false
        input.jumpQueued = false
        input.jumpHeld = false
        input.isRunning = false
        input.isSprinting = false
        velX = 0f
        velY = 0f
        velZ = 0f
        onGround = false
        // Gently center onto the ladder cell if unobstructed (including top-edge shaft descent)
        val targetX = lx + 0.5f
        val targetZ = lz + 0.5f
        val targetY = if (ly < footY) ly + 0.25f else playerY
        if (!physicsSystem.collidesPlayer(targetX, targetY, targetZ)) {
            playerX = targetX
            playerY = targetY
            playerZ = targetZ
        }
        audio.playHit(com.example.game.core.SoundKind.WOOD)
        showToast("Gripped ladder — use Up / Descend (hands occupied)", 0xFF38BDF8)
        pushHudSnapshot()
    }

    fun syncScalarHealthFromLimbs() {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        health = (cddaSurvival.overallHealthRatio() * maxHealth).coerceIn(0f, maxHealth)
    }

    fun applyCddaMedicalItem(
        itemId: Int,
        targetLimb: com.example.game.core.LimbZone? = null,
        consumeFromSlotIndex: Int? = null,
    ): com.example.game.core.MedicalActionOutcome {
        if (isHandsOccupiedForTraversal()) {
            notifyHandsOccupied()
            return com.example.game.core.MedicalActionOutcome(false, handsOccupiedReasonLabel(), 0xFFF59E0B)
        }
        val medTask = com.example.game.core.CddaAmbientLight.taskKindForMedicalItem(itemId)
        val medLight = computeAmbientLightReading()
        if (medTask == com.example.game.core.LightTaskKind.COMPLEX && medLight.blocksComplexTasks) {
            val msg = medLight.blockedReason("perform advanced first aid")
            showToast(msg, 0xFFEF4444)
            return com.example.game.core.MedicalActionOutcome(false, msg, 0xFFEF4444)
        }
        val available = if (consumeFromSlotIndex != null && consumeFromSlotIndex in slots.indices) {
            slots[consumeFromSlotIndex].itemId == itemId && slots[consumeFromSlotIndex].count > 0
        } else {
            InventoryOps.countOf(slots, itemId) > 0
        }
        if (!available) {
            val name = com.example.game.core.ItemRegistry.nameOf(itemId)
            showToast("No $name in pack", 0xFFF59E0B)
            return com.example.game.core.MedicalActionOutcome(false, "No $name in pack", 0xFFF59E0B)
        }
        val hcLevel = skills.getLevel(com.example.game.core.SkillId.HEALTH_CARE)
        val wcProgress = skills.getProficiencyProgress(com.example.game.core.ProficiencyId.WOUND_CARE).progress
        val limbsRatioBefore = cddaSurvival.overallHealthRatio()
        val limbsHadDamage = limbsRatioBefore < 0.999f
        val def = com.example.game.core.ItemRegistry.get(itemId)
        val baseScalarHeal = def?.healAmount ?: 0f
        val missingScalarHp = (maxHealth - health).coerceAtLeast(0f)
        val isWoundHealer = com.example.game.core.CddaSurvivalState.isWoundHealerItem(itemId)
        val clearsStatus = itemId == com.example.game.core.ItemId.MEDKIT ||
            itemId == com.example.game.core.ItemId.TRAUMA_KIT ||
            itemId == com.example.game.core.ItemId.ANTISEPTIC_VIAL
        val hasStatus = burnTimer > 0f || poisonTimer > 0f || slowTimer > 0f
        val needsScalarHeal = isWoundHealer && baseScalarHeal > 0f && missingScalarHp > 0.01f
        val needsStatusClear = clearsStatus && hasStatus

        var outcome = when (itemId) {
            com.example.game.core.ItemId.CHARCOAL_TABS -> {
                if (cddaMetabolism.cureFoodPoisoning()) {
                    cddaSurvival.pain = (cddaSurvival.pain - 10f).coerceAtLeast(0f)
                    poisonTimer = 0f
                    com.example.game.core.MedicalActionOutcome(
                        applied = true,
                        message = "Charcoal Tabs settled stomach — Food Poisoning cleared!",
                        accentHex = 0xFF84CC16,
                        healthCareXp = 10,
                    )
                } else {
                    com.example.game.core.MedicalActionOutcome(
                        applied = false,
                        message = "No active food poisoning to treat",
                        accentHex = 0xFF94A3B8,
                    )
                }
            }
            com.example.game.core.ItemId.ANTIPARASITIC_MEDS -> {
                if (cddaMetabolism.cureParasites()) {
                    com.example.game.core.MedicalActionOutcome(
                        applied = true,
                        message = "Antiparasitic Meds cleared internal parasites!",
                        accentHex = 0xFFA855F7,
                        healthCareXp = 12,
                    )
                } else {
                    com.example.game.core.MedicalActionOutcome(
                        applied = false,
                        message = "No parasite infection detected",
                        accentHex = 0xFF94A3B8,
                    )
                }
            }
            else -> cddaSurvival.applyMedicalTreatment(
                itemId = itemId,
                preferredLimb = targetLimb,
                healthCareLevel = hcLevel,
                woundCareProgress = wcProgress,
            )
        }
        val resolvedMed = if (isWoundHealer && baseScalarHeal > 0f) {
            com.example.game.core.SkillActionResolver.resolveMedicalUse(baseScalarHeal, missingScalarHp, skills)
        } else {
            null
        }
        if (!outcome.applied) {
            if (needsScalarHeal || needsStatusClear) {
                val label = def?.name ?: "Medical Supply"
                val healAmt = resolvedMed?.healedAmount ?: 0f
                val msg = if (needsScalarHeal) {
                    "Used $label (+${"%.1f".format(healAmt)} HP)"
                } else {
                    "Used $label — status cleared"
                }
                outcome = com.example.game.core.MedicalActionOutcome(
                    applied = true,
                    message = msg,
                    accentHex = 0xFF34D399,
                    healthCareXp = resolvedMed?.skillXpGain ?: 16,
                    woundCareXp = resolvedMed?.woundCareXpGain ?: 12,
                )
            } else {
                showToast(outcome.message, outcome.accentHex)
                return outcome
            }
        }
        if (consumeFromSlotIndex != null && consumeFromSlotIndex in slots.indices) {
            val s = slots[consumeFromSlotIndex]
            val nc = s.count - 1
            slots[consumeFromSlotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
        } else {
            InventoryOps.deduct(slots, listOf(com.example.game.core.RecipeIngredient(itemId, 1)))
        }
        if (clearsStatus) {
            burnTimer = 0f
            poisonTimer = 0f
            slowTimer = 0f
        }
        if (outcome.healthCareXp > 0) adjustSkillXp(com.example.game.core.SkillId.HEALTH_CARE, outcome.healthCareXp, announce = false)
        if (outcome.woundCareXp > 0) adjustProficiencyXp(com.example.game.core.ProficiencyId.WOUND_CARE, outcome.woundCareXp, announce = false)
        if (itemId == com.example.game.core.ItemId.ANTISEPTIC_VIAL || itemId == com.example.game.core.ItemId.ANTIBIOTICS) {
            adjustSkillXp(com.example.game.core.SkillId.APPLIED_SCIENCE, 8, announce = false)
            adjustProficiencyXp(com.example.game.core.ProficiencyId.PHARMACEUTICALS, 6, announce = false)
        }
        val medSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
            com.example.game.core.CddaMovementAndTime.COST_USE_MEDICAL,
            cddaSpeed,
        )
        advanceCddaTime(medSec)
        if (limbsHadDamage) {
            syncScalarHealthFromLimbs()
        } else if (needsScalarHeal && resolvedMed != null) {
            health = (health + resolvedMed.healedAmount).coerceAtMost(maxHealth)
        }
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            cddaMetabolism.onTakeMedication(itemId)?.let { warn ->
                showToast(warn, 0xFFF59E0B)
            }
        }
        refreshCddaMovementStats()
        audio.playPickup()
        showToast("${outcome.message} (+${"%.1f".format(medSec)}s)", outcome.accentHex)
        saveDirty = true
        pushHudSnapshot()
        return outcome
    }

    fun applyCddaHydrationItem(
        itemId: Int,
        consumeFromSlotIndex: Int? = null,
    ): com.example.game.core.MedicalActionOutcome {
        if (isHandsOccupiedForTraversal()) {
            notifyHandsOccupied()
            return com.example.game.core.MedicalActionOutcome(false, handsOccupiedReasonLabel(), 0xFFF59E0B)
        }
        val available = if (consumeFromSlotIndex != null && consumeFromSlotIndex in slots.indices) {
            slots[consumeFromSlotIndex].itemId == itemId && slots[consumeFromSlotIndex].count > 0
        } else {
            InventoryOps.countOf(slots, itemId) > 0
        }
        if (!available) {
            val name = com.example.game.core.ItemRegistry.nameOf(itemId)
            showToast("No $name in pack", 0xFFF59E0B)
            return com.example.game.core.MedicalActionOutcome(false, "No $name in pack", 0xFFF59E0B)
        }
        val outcome = cddaSurvival.applyHydration(
            itemId = itemId,
            rng = rng,
            stomachVulnerabilityMultiplier = if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                effectiveStats.stomachVulnerabilityMultiplier
            } else 1f,
        )
        if (!outcome.applied) {
            showToast(outcome.message, outcome.accentHex)
            return outcome
        }
        if (consumeFromSlotIndex != null && consumeFromSlotIndex in slots.indices) {
            val s = slots[consumeFromSlotIndex]
            val nc = s.count - 1
            slots[consumeFromSlotIndex] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
        } else {
            InventoryOps.deduct(slots, listOf(com.example.game.core.RecipeIngredient(itemId, 1)))
        }
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG &&
            (itemId == com.example.game.core.ItemId.WATER_BOTTLE ||
                itemId == com.example.game.core.ItemId.HERBAL_TEA ||
                itemId == com.example.game.core.ItemId.MURKY_WATER)
        ) {
            InventoryOps.addItem(slots, com.example.game.core.ItemId.EMPTY_BOTTLE, 1)
        }
        if (itemId == com.example.game.core.ItemId.WATER_BOTTLE) {
            burnTimer = 0f
            hunger = (hunger + 2.0f).coerceAtMost(20f)
        } else if (itemId == com.example.game.core.ItemId.HERBAL_TEA) {
            stamina = (stamina + 25f).coerceAtMost(maxStamina)
            hunger = (hunger + 2.5f).coerceAtMost(20f)
            val eval = com.example.game.core.FoodSpoilageEngine.evaluateConsumption(itemId, com.example.game.core.FreshnessTier.STABLE)
            cddaSurvival.recordMoraleEvent(eval.moraleId, eval.moraleLabel, eval.moraleBonus, eval.moraleDurationSec, eval.moraleCategory)
            adjustSkillXp(com.example.game.core.SkillId.FOOD_HANDLING, 6, announce = false)
        } else if (itemId == com.example.game.core.ItemId.MURKY_WATER) {
            hunger = (hunger + 1.0f).coerceAtMost(20f)
            poisonTimer = maxOf(poisonTimer, 4.5f)
            val eval = com.example.game.core.FoodSpoilageEngine.evaluateConsumption(itemId, com.example.game.core.FreshnessTier.STABLE)
            cddaSurvival.recordMoraleEvent(eval.moraleId, eval.moraleLabel, eval.moraleBonus, eval.moraleDurationSec, eval.moraleCategory)
            if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                val (gotPoison, gotParasite) = cddaMetabolism.evaluateContamination(
                    itemId = itemId,
                    tier = com.example.game.core.FreshnessTier.STABLE,
                    rng = rng,
                    stomachVulnerabilityMultiplier = effectiveStats.stomachVulnerabilityMultiplier,
                )
                if (gotPoison) showToast("Contaminated water caused Food Poisoning!", 0xFF84CC16)
                if (gotParasite) showToast("Contracted Parasites from murky water!", 0xFFA855F7)
            }
        }
        if (outcome.survivalXp > 0) adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, outcome.survivalXp, announce = false)
        val drinkSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
            com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
            cddaSpeed,
        )
        advanceCddaTime(drinkSec)
        refreshCddaMovementStats()
        audio.playPickup()
        showToast(outcome.message, outcome.accentHex)
        saveDirty = true
        pushHudSnapshot()
        return outcome
    }

    /**
     * Unified CDDA food consumption handler: evaluates spoilage tier, scales nutrition/healing,
     * applies rotten food nausea/pain/infection/morale crash or fresh hot-meal morale bonuses.
     */
    fun consumeCddaFoodSlot(slotIndex: Int): Boolean {
        if (isHandsOccupiedForTraversal()) {
            notifyHandsOccupied()
            return false
        }
        if (slotIndex !in slots.indices) return false
        val slot = slots[slotIndex]
        if (slot.isEmpty) return false
        val def = com.example.game.core.ItemRegistry.get(slot.itemId) ?: return false
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val isSheltered = zombieAndStealthSystem.isPlayerSheltered()
            val carryTemp = weatherState.effectiveAirTempC(isSheltered, playerY < 0f, nearHeatSource = isNearCampfire())
            if (com.example.game.core.FoodSpoilageEngine.isFrozen(slot.itemId, carryTemp, nearHeat = isNearCampfire())) {
                showToast("${def.name} is FROZEN! Warm it near a Campfire or Stove first.", 0xFF38BDF8)
                return false
            }
        }
        val tier = com.example.game.core.FoodSpoilageEngine.tierFor(slot)
        val eval = com.example.game.core.FoodSpoilageEngine.evaluateConsumption(slot.itemId, tier)
        if (hunger >= 20f && health >= maxHealth && eval.moraleBonus <= 0 && tier != com.example.game.core.FreshnessTier.ROTTEN) {
            return false
        }

        val hungerGain = def.hungerAmount * eval.hungerScale
        val healGain = def.healAmount * eval.healScale
        hunger = (hunger + hungerGain).coerceAtMost(20f)
        if (healGain > 0f) {
            health = (health + healGain).coerceAtMost(maxHealth)
        }
        if ((slot.itemId == com.example.game.core.ItemId.CANNED_STEW || slot.itemId == com.example.game.core.ItemId.BERRY_JAM) &&
            tier != com.example.game.core.FreshnessTier.ROTTEN
        ) {
            cddaSurvival.applyHydration(slot.itemId, rng)
        }
        val stomachMult = if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            effectiveStats.stomachVulnerabilityMultiplier
        } else 1f
        val scaledPainDelta = if (tier == com.example.game.core.FreshnessTier.OLD || tier == com.example.game.core.FreshnessTier.ROTTEN) {
            eval.painDelta * stomachMult
        } else eval.painDelta
        val scaledInfectionDelta = if (tier == com.example.game.core.FreshnessTier.ROTTEN) {
            eval.infectionDelta * stomachMult
        } else eval.infectionDelta
        val scaledMoraleBonus = if (eval.moraleBonus < 0 && (tier == com.example.game.core.FreshnessTier.OLD || tier == com.example.game.core.FreshnessTier.ROTTEN)) {
            kotlin.math.round(eval.moraleBonus * stomachMult).toInt()
        } else eval.moraleBonus
        if (scaledPainDelta > 0f) {
            cddaSurvival.pain = (cddaSurvival.pain + scaledPainDelta).coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_PAIN)
        }
        if (scaledInfectionDelta > 0f) {
            cddaSurvival.systemicInfection = (cddaSurvival.systemicInfection + scaledInfectionDelta).coerceAtMost(100f)
        }
        if (tier == com.example.game.core.FreshnessTier.ROTTEN) {
            poisonTimer = maxOf(poisonTimer, 6.0f * stomachMult)
        }
        cddaSurvival.recordMoraleEvent(
            id = eval.moraleId,
            label = eval.moraleLabel,
            bonus = scaledMoraleBonus,
            durationSeconds = eval.moraleDurationSec,
            category = eval.moraleCategory,
        )
        if (tier != com.example.game.core.FreshnessTier.ROTTEN &&
            slot.itemId in setOf(
                com.example.game.core.ItemId.COOKED_RATION,
                com.example.game.core.ItemId.BERRY_JAM,
                com.example.game.core.ItemId.PICKLED_HERBS,
                com.example.game.core.ItemId.CANNED_STEW,
                com.example.game.core.ItemId.SMOKED_RATION,
                com.example.game.core.ItemId.PRESERVED_MEAL,
            )
        ) {
            adjustSkillXp(com.example.game.core.SkillId.FOOD_HANDLING, 6, announce = false)
        }

        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            cddaMetabolism.onConsumeFood(slot.itemId, tier, hungerGain)?.let { warn ->
                showToast(warn, 0xFFF59E0B)
            }
            val (gotPoison, gotParasite) = cddaMetabolism.evaluateContamination(
                itemId = slot.itemId,
                tier = tier,
                rng = rng,
                stomachVulnerabilityMultiplier = stomachMult,
            )
            if (gotPoison) showToast("Food Poisoning! Take Charcoal Tabs & hydrate.", 0xFF84CC16)
            if (gotParasite) showToast("Parasites contracted! Take Antiparasitic Meds.", 0xFFA855F7)
        }
        val nc = slot.count - 1
        slots[slotIndex] = if (nc <= 0) InventorySlot() else slot.copy(count = nc)
        val eatSec = com.example.game.core.CddaMovementAndTime.actionSeconds(
            com.example.game.core.CddaMovementAndTime.COST_EAT_FOOD,
            cddaSpeed,
        )
        advanceCddaTime(eatSec)
        refreshCddaMovementStats()
        if (tier == com.example.game.core.FreshnessTier.ROTTEN) {
            audio.playHurt()
            showToast("Ate ROTTEN ${def.name}! Nausea & pain (${eval.moraleBonus} Morale)", 0xFFEF4444)
        } else if (tier == com.example.game.core.FreshnessTier.OLD) {
            audio.playPickup()
            showToast("Ate stale ${def.name} (${eval.moraleBonus} Morale)", 0xFFF59E0B)
        } else if (eval.moraleBonus >= 12) {
            audio.playPickup()
            showToast("Ate ${def.name} (+${eval.moraleBonus} Morale)", 0xFF34D399)
        } else {
            audio.playPickup()
            showToast(R.string.toast_ate_food, 0xFF34D399, def.name, fallback = "Ate ${def.name}")
        }
        saveDirty = true
        pushHudSnapshot()
        return true
    }

    /** Immediately discards an inventory slot (e.g. rotten perishable food) without dropping it on the ground. */
    fun handleDiscardSlot(slotIndex: Int) {
        if (slotIndex !in 0 until 36) return
        val s = slots[slotIndex]
        if (s.isEmpty) return
        val name = com.example.game.core.ItemRegistry.nameOf(s.itemId)
        slots[slotIndex] = InventorySlot()
        refreshCddaMovementStats()
        audio.playHit(com.example.game.core.SoundKind.WOOD)
        showToast("Discarded ${s.count}× $name", 0xFF94A3B8)
        saveDirty = true
        pushHudSnapshot()
    }

    /** Advances CDDA weather fronts, per-limb thermal/wetness, morale/focus, and inventory/container spoilage. */
    internal fun tickCddaWeatherAndSpoilage(dt: Float) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG || dt <= 0f) return
        val isUnderground = playerY < 0f
        val isSheltered = zombieAndStealthSystem.isPlayerSheltered()
        val nearFire = isNearCampfire()
        weatherState.step(
            dt = dt,
            dayCount = dayCount,
            dayTime = dayTime,
            rng = rng,
            isUnderground = isUnderground,
            isSheltered = isSheltered,
        )
        val bMod = cddaBionics.computeModifiers()
        val mMod = cddaMutations.computeModifiers()
        cddaSurvival.tickWeatherAndThermal(
            dt = dt,
            weatherState = weatherState,
            slots = slots,
            isSheltered = isSheltered,
            isUnderground = isUnderground,
            nearHeatSource = nearFire,
            inWater = inWaterNow,
            climateActive = bMod.climateActive,
            extraWarmthC = mMod.warmthC,
        )
        if (cddaSurvival.thermalStaminaDrainPerSec > 0f) {
            stamina = (stamina - cddaSurvival.thermalStaminaDrainPerSec * dt).coerceAtLeast(0f)
        }
        val carryTemp = weatherState.foodStorageTempC(
            isSheltered = isSheltered,
            isUnderground = isUnderground,
            nearHeatSource = false,
        )
        val nearFridge = cddaPowerGrid.isMinifridgePoweredNear(
            playerX, playerY, playerZ, dayTime, weatherState.solarMultiplier(),
        )
        val spoilageDt = if (nearFridge) {
            dt * com.example.game.core.CddaPowerGridManager.MINIFRIDGE_SPOILAGE_MULTIPLIER
        } else {
            dt
        }
        val newlyRotted = com.example.game.core.FoodSpoilageEngine.advanceSlots(
            slots = slots,
            dtSeconds = spoilageDt,
            ambientTempC = carryTemp,
            isUnderground = isUnderground,
            nearHeat = nearFire,
            inPoweredFridge = nearFridge,
        )
        if (newlyRotted) {
            showToast("Food in your pack has spoiled!", 0xFFEF4444)
        }
        com.example.game.core.FoodSpoilageEngine.advanceContainers(
            chestInventories = chestInventories,
            dtSeconds = spoilageDt,
            ambientTempC = weatherState.ambientTempC,
            unpackY = { GrowthNode.unpackY(it) },
        )
        tickCddaV4Systems(dt, isSheltered = isSheltered, nearFire = nearFire)
    }

    /** Advances v4 metabolism, rain funnels/smoking racks, bounded fire spread, and indoor smoke hazard. */
    private fun tickCddaV4Systems(dt: Float, isSheltered: Boolean, nearFire: Boolean) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG || dt <= 0f) return
        val exertion = when (currentMoveMode) {
            com.example.game.core.CddaMoveMode.SPRINT -> 1.65f
            com.example.game.core.CddaMoveMode.RUN -> 1.25f
            else -> 1.0f
        }
        cddaMetabolism.tick(dt, exertion)
        cddaMetabolism.tickAilmentsOnSurvival(dt, cddaSurvival)
        cddaPreservation.tick(
            dtSeconds = dt,
            weather = weatherState.weather,
            isSkyExposed = { x, y, z -> isSkyExposedAt(x, y, z) },
            isNearHeatSource = { x, y, z -> hasHeatSourceNear(x, y, z) },
        )
        cddaButchery.tick(
            dtSeconds = dt,
            rainIntensity = weatherState.weather.rainIntensity,
            isShelteredAt = { bx, by, bz -> !isSkyExposedAt(bx, by, bz) },
        )
        cddaButchery.updateDraggedCorpse(playerX, playerY, playerZ, yaw)
        cddaBloodDecals.tick(dt)
        cddaFloorBrass.tick(dt)
        tickRainPuddles(dt)
        cddaBoilStations.tick(dt) { bx, by, bz ->
            world.inBounds(bx, by, bz) && (world.getBlock(bx, by, bz) == BlockId.CAMPFIRE || world.getBlock(bx, by, bz) == BlockId.WOOD_STOVE)
        }
        val kilnDone = cddaMetalwork.tick(dt)
        if (kilnDone.isNotEmpty()) {
            val k = kilnDone.first()
            wildHygieneHandler.log(
                com.example.game.core.TacticalLogCategory.SURVIVAL,
                "Charcoal Kiln finished a batch (+${com.example.game.core.CddaMetalworkSystem.CHARCOAL_PER_LOG} Charcoal).",
                0xFFF59E0B,
            )
            spawnBlockParticles(k.x + 0.5f, k.y + 1.05f, k.z + 0.5f, TileId.SWATCH_WOOD, 5, 0.45f)
            saveDirty = true
        }
        if (lodgedProjectiles.isNotEmpty()) {
            val lit = lodgedProjectiles.iterator()
            while (lit.hasNext()) {
                val lp = lit.next()
                lp.ttl -= dt
                if (lp.ttl <= 0f) lit.remove()
            }
        }
        updateThrowPreviewIfAiming()
        zombieAndStealthSystem.windAngleRad = weatherState.windAngleRad
        val windDirX = weatherState.windDirX()
        val windDirZ = weatherState.windDirZ()
        val fireResult = cddaFireAndSmoke.tickFires(
            dtSeconds = dt,
            playerX = playerX,
            playerY = playerY,
            playerZ = playerZ,
            getBlock = { x, y, z -> if (world.inBounds(x, y, z)) world.getBlock(x, y, z) else BlockId.STONE },
            rng = rng,
            windDirX = windDirX,
            windDirZ = windDirZ,
            windSpeedMps = weatherState.windSpeedMps,
        )
        if (fireResult.newlyIgnited.isNotEmpty()) {
            val windX = windDirX
            val windZ = windDirZ
            var ignitedAny = false
            for (c in fireResult.newlyIgnited) {
                if (!world.inBounds(c.x, c.y, c.z)) continue
                val cur = world.getBlock(c.x, c.y, c.z)
                if (com.example.game.core.CddaFireAndSmokeEngine.isFlammable(cur)) {
                    world.setBlock(c.x, c.y, c.z, BlockId.FIRE)
                    activeFireTimers[GrowthNode.packCoord(c.x, c.y, c.z)] = 0f
                    spawnBlockParticles(c.x + 0.5f, c.y + 0.5f, c.z + 0.5f, com.example.game.core.TileId.FIRE, 6, 0.9f)
                    progressionAndLootSystem.spawnSmokePlume(c.x + 0.5f, c.y + 0.95f, c.z + 0.5f, windX, windZ, count = 2, scale = 1.0f)
                    ignitedAny = true
                }
            }
            if (ignitedAny) {
                showToast("Fire is spreading nearby!", 0xFFF59E0B)
                saveDirty = true
            }
        }
        for (burned in fireResult.burnedOut) {
            if (world.inBounds(burned.x, burned.y, burned.z)) {
                val below = if (world.inBounds(burned.x, burned.y - 1, burned.z)) world.getBlock(burned.x, burned.y - 1, burned.z) else BlockId.AIR
                val next = if (BlockRegistry.isSolid(below)) BlockId.ASH_DEBRIS else BlockId.AIR
                world.setBlock(burned.x, burned.y, burned.z, next)
                activeFireTimers.remove(GrowthNode.packCoord(burned.x, burned.y, burned.z))
            }
        }
        // Emit rising wind-drifted smoke plumes from active fires & lit indoor campfires/stoves
        smokeParticleAccum += dt
        if (smokeParticleAccum >= 0.45f) {
            smokeParticleAccum = 0f
            val windX = windDirX
            val windZ = windDirZ
            var emitted = 0
            for (cell in cddaFireAndSmoke.activeFires.values) {
                if (emitted >= 6) break
                val dx = cell.x + 0.5f - playerX
                val dy = cell.y + 0.5f - playerY
                val dz = cell.z + 0.5f - playerZ
                if (dx * dx + dy * dy + dz * dz > 26f * 26f) continue
                val cellIndoors = !isSkyExposedAt(cell.x, cell.y, cell.z)
                progressionAndLootSystem.spawnSmokePlume(
                    x = cell.x + 0.5f,
                    y = cell.y + 0.85f,
                    z = cell.z + 0.5f,
                    windX = if (cellIndoors) windX * 0.2f else windX,
                    windZ = if (cellIndoors) windZ * 0.2f else windZ,
                    count = if (cellIndoors) 2 else 1,
                    scale = if (cellIndoors) 1.25f else 1.0f,
                )
                emitted++
            }
            if (nearFire && isSheltered && emitted < 6) {
                progressionAndLootSystem.spawnSmokePlume(
                    x = playerX + (rng.nextFloat() - 0.5f) * 1.4f,
                    y = playerY + 0.9f,
                    z = playerZ + (rng.nextFloat() - 0.5f) * 1.4f,
                    windX = windX * 0.15f,
                    windZ = windZ * 0.15f,
                    count = 1,
                    scale = 1.15f,
                )
            }
        }
        val extraHeat = if (nearFire) {
            listOf(com.example.game.core.ContainerCoord(playerX.toInt(), playerY.toInt(), playerZ.toInt()))
        } else emptyList()
        val wornFilter = run {
            val head = slots[com.example.game.core.ArmorSlot.HELMET.slotIndex]
            if (!head.isEmpty) com.example.game.core.ItemRegistry.get(head.itemId)?.filterDefense ?: 0f else 0f
        }
        val smoke = cddaFireAndSmoke.sampleSmokeExposure(
            playerX = playerX,
            playerY = playerY + 1.4f,
            playerZ = playerZ,
            isIndoors = isSheltered,
            wornFilterDefense = wornFilter,
            extraHeatSources = extraHeat,
            windDirX = windDirX,
            windDirZ = windDirZ,
            windSpeedMps = weatherState.windSpeedMps,
        )
        val inhaleDmg = cddaFireAndSmoke.consumeInhalationTick(dt)
        if (inhaleDmg > 0f && smoke.isCoughing) {
            cddaSurvival.applyLimbDamage(
                rawDamage = inhaleDmg,
                rng = rng,
                forcedLimb = com.example.game.core.LimbZone.TORSO,
                bleedChance = 0f,
                heavyBleedChance = 0f,
                deepBiteChance = 0f,
            )
            cddaSurvival.pain = (cddaSurvival.pain + 2.0f).coerceAtMost(com.example.game.core.CddaSurvivalState.MAX_PAIN)
            cddaSurvival.recordMoraleEvent("smoke_cough", "Smoke Inhalation", -10, 60f, com.example.game.core.MoraleCategory.DISGUST)
            syncScalarHealthFromLimbs()
            showToast("Coughing in thick smoke! Equip a Gas Mask.", 0xFFEF4444)
        }
        handleLightningAndThunderTick(dt, isSheltered = isSheltered)
        trapScanAccum += dt
        if (trapScanAccum >= 0.45f) {
            trapScanAccum = 0f
            val lightFactor = (computeAmbientLightReading().effectiveLevel / 15f).coerceIn(0f, 1f)
            val newlySpotted = cddaTraps.scanHiddenTraps(
                px = playerX,
                py = playerY,
                pz = playerZ,
                perceptionStat = effectiveStats.perception,
                lightFactor = lightFactor,
                isSneaking = input.isSneaking,
                getBlock = { bx, by, bz -> if (world.inBounds(bx, by, bz)) world.getBlock(bx, by, bz) else BlockId.AIR },
            )
            val first = newlySpotted.firstOrNull()
            if (first != null && first.first != lastSpottedTrapToastCoord) {
                lastSpottedTrapToastCoord = first.first
                showToast("Spotted hidden ${first.second.label}!", 0xFFF59E0B)
            }
        }
        CddaFieldUtilities.tickCampFlares(this, dt)
    }

    private fun handleLightningAndThunderTick(dt: Float, isSheltered: Boolean) {
        val isUnderground = playerY < 0f
        if (weatherState.consumeLightningTriggered() && !isUnderground) {
            val angle = rng.nextFloat() * 6.2831855f
            val dist = if (rng.nextFloat() < 0.04f && !isSheltered) {
                1.5f + rng.nextFloat() * 2.5f
            } else {
                10f + rng.nextFloat() * 26f
            }
            val sx = kotlin.math.floor((playerX + kotlin.math.cos(angle) * dist).toDouble()).toInt()
            val sz = kotlin.math.floor((playerZ + kotlin.math.sin(angle) * dist).toDouble()).toInt()
            var sy = -999
            val startY = (kotlin.math.floor(playerY.toDouble()).toInt() + 18).coerceAtMost(world.maxY - 1)
            val minYScan = (kotlin.math.floor(playerY.toDouble()).toInt() - 10).coerceAtLeast(world.minY + 1)
            if (world.inBounds(sx, startY, sz)) {
                for (y in startY downTo minYScan) {
                    val b = world.getBlock(sx, y, sz)
                    if (b != BlockId.AIR && b != BlockId.WATER) {
                        sy = y
                        break
                    }
                }
            }
            if (sy > -999) {
                val close = dist <= 16f
                val delay = (dist / 12f).coerceIn(0.22f, 4.2f)
                val noiseDb = if (close) 108f else (92f - (dist - 16f) * 1.1f).coerceAtLeast(60f)
                weatherState.queueThunder(
                    com.example.game.core.PendingThunderEvent(
                        delaySeconds = delay,
                        strikeX = sx + 0.5f,
                        strikeY = sy + 0.5f,
                        strikeZ = sz + 0.5f,
                        noiseDb = noiseDb,
                        isCloseStrike = close,
                    ),
                )
                spawnBlockParticles(sx + 0.5f, sy + 1.0f, sz + 0.5f, com.example.game.core.TileId.SWATCH_GOLD, 10, 1.3f)
                // Rare fire ignition on exposed flammable trees/wood
                val hitBlock = world.getBlock(sx, sy, sz)
                if (com.example.game.core.CddaFireAndSmokeEngine.isFlammable(hitBlock) &&
                    rng.nextFloat() < 0.35f &&
                    world.inBounds(sx, sy + 1, sz) &&
                    world.getBlock(sx, sy + 1, sz) == BlockId.AIR
                ) {
                    if (cddaFireAndSmoke.ignite(sx, sy, sz, hitBlock, durationSeconds = 40f)) {
                        world.setBlock(sx, sy + 1, sz, BlockId.FIRE)
                        activeFireTimers[GrowthNode.packCoord(sx, sy + 1, sz)] = 0f
                        showToast("Lightning sparked a fire nearby!", 0xFFF59E0B)
                        saveDirty = true
                    }
                }
                // Rare direct hit only if exposed outdoors right at the strike
                val pdx = (sx + 0.5f) - playerX
                val pdz = (sz + 0.5f) - playerZ
                if (!isSheltered && pdx * pdx + pdz * pdz <= 4.2f * 4.2f && isSkyExposedAt(playerX.toInt(), playerY.toInt(), playerZ.toInt())) {
                    physicsSystem.damagePlayer(
                        rawAmount = 18f,
                        forcedLimb = com.example.game.core.LimbZone.TORSO,
                    )
                    screenShake = maxOf(screenShake, 0.72f)
                    showToast("LIGHTNING STRUCK NEARBY!", 0xFFEF4444)
                }
            }
        }
        val dueThunders = weatherState.pollDueThunderEvents(dt)
        for (th in dueThunders) {
            zombieAndStealthSystem.emitNoise(th.strikeX, th.strikeY, th.strikeZ, th.noiseDb)
            if (th.isCloseStrike) {
                screenShake = maxOf(screenShake, 0.38f)
                val tinDur = com.example.game.core.CddaAcousticAndSensory.tinnitusDurationForDb(
                    effectiveDb = th.noiseDb,
                    indoors = isSheltered,
                    earplugsActive = cddaSurvival.earplugsActive,
                )
                if (tinDur > 0f) {
                    cddaSurvival.tinnitusSeconds = maxOf(cddaSurvival.tinnitusSeconds, tinDur * 0.65f)
                        .coerceAtMost(com.example.game.core.CddaAcousticAndSensory.MAX_TINNITUS_SECONDS)
                }
                showToast("CRACK! Close thunderclap!", 0xFFBAE6FD)
            }
        }
    }

    private fun isSkyExposedAt(x: Int, y: Int, z: Int): Boolean {
        for (cy in (y + 1)..(y + 18)) {
            if (!world.inBounds(x, cy, z)) return true
            if (BlockRegistry.isOpaque(world.getBlock(x, cy, z))) return false
        }
        return true
    }

    private fun hasHeatSourceNear(x: Int, y: Int, z: Int): Boolean {
        for (dx in -2..2) for (dy in -1..1) for (dz in -2..2) {
            val bx = x + dx
            val by = y + dy
            val bz = z + dz
            if (!world.inBounds(bx, by, bz)) continue
            val b = world.getBlock(bx, by, bz)
            if (b == BlockId.CAMPFIRE || b == BlockId.WOOD_STOVE || b == BlockId.FIRE) return true
        }
        return false
    }

    fun handleInteractRainFunnel(x: Int, y: Int, z: Int) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!isBlockWithinCloseReach(x, y, z)) {
            notifyTooFarToInteract("Move closer to the Rain Funnel")
            return
        }
        val outcome = com.example.game.core.CddaLiquidSystem.fillFromRainFunnel(slots) { req ->
            cddaPreservation.drawWaterFromFunnel(x, y, z, req)
        }
        if (outcome.succeeded) {
            audio.playPickup()
            saveDirty = true
        }
        showToast(outcome.message, outcome.accentHex)
        refreshCddaMovementStats()
        pushHudSnapshot()
    }

    fun handleInteractSmokingRack(x: Int, y: Int, z: Int, retrieve: Boolean) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (!isBlockWithinCloseReach(x, y, z)) {
            notifyTooFarToInteract("Move closer to the Smoking Rack")
            return
        }
        if (retrieve) {
            val outItem = cddaPreservation.retrieveFromRack(x, y, z)
            if (outItem != null) {
                InventoryOps.addItem(slots, outItem, 1)
                audio.playPickup()
                showToast("Retrieved ${com.example.game.core.ItemRegistry.nameOf(outItem)}", 0xFF34D399)
                adjustSkillXp(com.example.game.core.SkillId.FOOD_HANDLING, 10, announce = false)
                saveDirty = true
            } else {
                showToast("Ration is still drying...", 0xFFF59E0B)
            }
        } else {
            val slotIdx = (0 until 36).firstOrNull {
                !slots[it].isEmpty && com.example.game.core.CddaPreservationSystem.isSmokable(slots[it].itemId)
            }
            if (slotIdx == null) {
                showToast("Need raw meat, fish, berries, or apple to load.", 0xFFF59E0B)
                pushHudSnapshot()
                return
            }
            val s = slots[slotIdx]
            if (cddaPreservation.loadRack(x, y, z, s.itemId)) {
                val nc = s.count - 1
                slots[slotIdx] = if (nc <= 0) InventorySlot() else s.copy(count = nc)
                audio.playPlace()
                showToast("Loaded ${com.example.game.core.ItemRegistry.nameOf(s.itemId)} onto Smoking Rack", 0xFF34D399)
                saveDirty = true
            } else {
                showToast("Smoking Rack is already occupied.", 0xFFF59E0B)
            }
        }
        pushHudSnapshot()
    }

    fun handleDrinkFromJerrycan(slotIndex: Int) {
        tier5Handler.drinkLiquidSlot(slotIndex)
    }

    fun evaluateSleepQualityNow(): com.example.game.core.SleepEnvironmentScore {
        val nearFire = isNearCampfire()
        val sheltered = zombieAndStealthSystem.isPlayerSheltered()
        val onCot = furnitureSystem.isNearCanvasCot()
        val ambientTemp = weatherState.effectiveAirTempC(sheltered, playerY < 0f, nearHeatSource = nearFire)
        val lightLevel = (computeAmbientLightReading().effectiveLevel / 15f).coerceIn(0f, 1f)
        val noiseDb = zombieAndStealthSystem.peakNoiseDbNearPlayer()
        return com.example.game.core.CddaSleepQualityEvaluator.evaluate(
            onCot = onCot,
            sheltered = sheltered,
            nearHeatSource = nearFire,
            ambientTempC = ambientTemp,
            lightLevel = lightLevel,
            nearbyNoiseDb = noiseDb,
            earplugsActive = cddaSurvival.earplugsActive,
        )
    }

    fun cycleFirearmFireMode(slotIndex: Int) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG || slotIndex !in slots.indices) return
        val slot = slots[slotIndex]
        if (!com.example.game.core.CddaFirearmSystem.isFirearm(slot.itemId)) return
        val supported = com.example.game.core.CddaFirearmSystem.supportedFireModes(slot.itemId)
        if (supported.size <= 1) return
        val next = com.example.game.core.CddaFirearmSystem.cycleFireMode(slot)
        slots[slotIndex] = next
        val mode = com.example.game.core.CddaFirearmSystem.fireModeOf(next)
        audio.playLeverClick()
        showToast("${com.example.game.core.ItemRegistry.nameOf(slot.itemId)} set to ${mode.label}", 0xFF38BDF8)
        saveDirty = true
        pushHudSnapshot()
    }

    fun cycleFirearmAmmoVariant(slotIndex: Int) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG || slotIndex !in slots.indices) return
        val slot = slots[slotIndex]
        if (!com.example.game.core.CddaFirearmSystem.isFirearm(slot.itemId)) return
        val supported = com.example.game.core.CddaFirearmSystem.supportedAmmoVariants(slot.itemId)
        if (supported.size <= 1) return
        val next = com.example.game.core.CddaFirearmSystem.cycleAmmoVariant(slot)
        slots[slotIndex] = next
        val variant = com.example.game.core.CddaFirearmSystem.ammoVariantOf(next)
        audio.playLeverClick()
        showToast("${com.example.game.core.ItemRegistry.nameOf(slot.itemId)} ammo: ${variant.label}", variant.accentHex)
        saveDirty = true
        pushHudSnapshot()
    }

    fun toggleEarplugs() {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (InventoryOps.countOf(slots, com.example.game.core.ItemId.EARPLUGS) <= 0 && !cddaSurvival.earplugsActive) {
            showToast("Need Earplugs in pack", 0xFFF59E0B)
            return
        }
        cddaSurvival.earplugsActive = !cddaSurvival.earplugsActive
        audio.playLeverClick()
        showToast(
            if (cddaSurvival.earplugsActive) "Earplugs IN — muffled hearing & blast protection" else "Earplugs OUT",
            if (cddaSurvival.earplugsActive) 0xFF22D3EE else 0xFF94A3B8,
        )
        saveDirty = true
        pushHudSnapshot()
    }

    fun handleRestOrSleep(hours: Float) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val (safe, reason) = zombieAndStealthSystem.evaluateSleepSafety()
        if (!safe) {
            showToast("Cannot rest: $reason", 0xFFEF4444)
            pushHudSnapshot()
            return
        }
        val nearFire = isNearCampfire()
        val sheltered = zombieAndStealthSystem.isPlayerSheltered()
        val onCot = furnitureSystem.isNearCanvasCot()
        val sleepQuality = evaluateSleepQualityNow()
        val effectiveHours = if (sleepQuality.interruptedByNoise) minOf(hours, 0.5f) else hours
        val outcome = cddaSurvival.applyRest(
            hours = effectiveHours,
            nearCampfire = nearFire,
            sheltered = sheltered,
            onCot = onCot,
            healRateMultiplier = effectiveStats.healRateMultiplier,
            quality = sleepQuality,
        )
        val safeHours = effectiveHours.coerceIn(0.5f, 12f)
        // Advance clock by real in-game hours (3600s/h) and scaled corpse revival timers
        worldElapsedSeconds += (safeHours * 3600.0)
        // Integrate rest weather & spoilage across hourly slices along the diurnal arc
        // (2400s active day / 24h = 100s per in-game hour) using dry-bulb food storage temp.
        val isUnderground = playerY < 0f
        val slices = kotlin.math.ceil(safeHours.toDouble()).toInt().coerceAtLeast(1)
        val sliceHours = safeHours / slices.toFloat()
        val sliceDayDelta = sliceHours / 24f
        val sliceSimSeconds = sliceHours * 100f
        repeat(slices) {
            val nextDayRaw = dayTime + sliceDayDelta
            if (nextDayRaw >= 1f) dayCount += nextDayRaw.toInt()
            dayTime = nextDayRaw % 1f
            weatherState.step(
                dt = sliceSimSeconds,
                dayCount = dayCount,
                dayTime = dayTime,
                rng = rng,
                isUnderground = isUnderground,
                isSheltered = sheltered,
            )
            val carryTemp = weatherState.foodStorageTempC(
                isSheltered = sheltered,
                isUnderground = isUnderground,
                nearHeatSource = nearFire,
            )
            val nearFridge = cddaPowerGrid.isMinifridgePoweredNear(
                playerX, playerY, playerZ, dayTime, weatherState.solarMultiplier(),
            )
            val sliceSpoilDt = if (nearFridge) {
                sliceSimSeconds * com.example.game.core.CddaPowerGridManager.MINIFRIDGE_SPOILAGE_MULTIPLIER
            } else {
                sliceSimSeconds
            }
            com.example.game.core.FoodSpoilageEngine.advanceSlots(
                slots = slots,
                dtSeconds = sliceSpoilDt,
                ambientTempC = carryTemp,
                isUnderground = isUnderground,
                nearHeat = nearFire,
                inPoweredFridge = nearFridge,
            )
            com.example.game.core.FoodSpoilageEngine.advanceContainers(
                chestInventories = chestInventories,
                dtSeconds = sliceSpoilDt,
                ambientTempC = weatherState.ambientTempC,
                unpackY = { GrowthNode.unpackY(it) },
            )
        }
        zombieAndStealthSystem.updateCorpses(safeHours * 75f)
        updateBushRegrowth(safeHours * 60f)
        updateTerminalLockouts(safeHours * 60f)
        stamina = maxStamina
        hunger = (hunger - safeHours * 0.45f).coerceAtLeast(2f)
        syncScalarHealthFromLimbs()
        refreshCddaMovementStats()
        if (outcome.survivalXp > 0) adjustSkillXp(com.example.game.core.SkillId.SURVIVAL, outcome.survivalXp, announce = false)
        audio.playPickup()
        val toastMsg = when {
            sleepQuality.interruptedByNoise -> "Sleep interrupted by loud noise! ${outcome.message}"
            sleepQuality.earplugsBuffered -> "${outcome.message} · Earplugs buffered noise"
            else -> outcome.message
        }
        showToast(toastMsg, if (sleepQuality.interruptedByNoise) 0xFFF59E0B else outcome.accentHex)
        saveDirty = true
        pushHudSnapshot()
    }

    internal fun resetAthleticsAccumulators() {
        sprintXpAccum = 0f
        swimXpAccum = 0f
        jumpXpAccum = 0f
    }

    /** Passive positive-only Athletics XP tick from sprinting, swimming, or jumping in CDDA mode. */
    internal fun recordAthleticsActivity(dt: Float, sprinting: Boolean, swimming: Boolean, jumped: Boolean) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        if (sprinting && dt > 0f) {
            sprintXpAccum += dt
            if (sprintXpAccum >= 3.0f) {
                sprintXpAccum -= 3.0f
                adjustSkillXp(com.example.game.core.SkillId.ATHLETICS, 6, announce = true)
                adjustProficiencyXp(com.example.game.core.ProficiencyId.ATHLETES_FORM, 5, announce = true)
            }
        }
        if (swimming && dt > 0f) {
            swimXpAccum += dt
            if (swimXpAccum >= 2.5f) {
                swimXpAccum -= 2.5f
                adjustSkillXp(com.example.game.core.SkillId.ATHLETICS, 8, announce = true)
                adjustProficiencyXp(com.example.game.core.ProficiencyId.ATHLETES_FORM, 6, announce = true)
            }
        }
        if (jumped) {
            jumpXpAccum += 1f
            if (jumpXpAccum >= 4f) {
                jumpXpAccum -= 4f
                adjustSkillXp(com.example.game.core.SkillId.ATHLETICS, 7, announce = true)
                adjustProficiencyXp(com.example.game.core.ProficiencyId.PARKOUR_EXPERT, 6, announce = true)
            }
        }
    }

    /** True when a placed [BlockId.CAMPFIRE] or [BlockId.WOOD_STOVE] is within [radius] blocks of the player in CDDA mode. */
    fun isNearCampfire(radius: Int = 5): Boolean {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return false
        val cx = kotlin.math.floor(playerX).toInt()
        val cy = kotlin.math.floor(playerY).toInt()
        val cz = kotlin.math.floor(playerZ).toInt()
        val r = radius.coerceIn(1, 8)
        for (dy in -2..2) {
            val y = cy + dy
            for (dz in -r..r) {
                for (dx in -r..r) {
                    if (dx * dx + dz * dz > r * r) continue
                    val x = cx + dx
                    val z = cz + dz
                    if (world.inBounds(x, y, z)) {
                        val b = world.getBlock(x, y, z)
                        if (b == BlockId.CAMPFIRE || b == BlockId.WOOD_STOVE) return true
                    }
                }
            }
        }
        return false
    }

    internal fun activeGaitMode(): com.example.game.core.CddaMoveMode = when {
        input.isSneaking -> com.example.game.core.CddaMoveMode.CROUCH
        input.isSprinting && stamina > 0.5f -> com.example.game.core.CddaMoveMode.SPRINT
        input.isRunning && stamina > 0.5f -> com.example.game.core.CddaMoveMode.RUN
        else -> com.example.game.core.CddaMoveMode.WALK
    }

    fun refreshCddaMovementStats(modeOverride: com.example.game.core.CddaMoveMode? = null) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val bMod = cddaBionics.computeModifiers()
        val mMod = cddaMutations.computeModifiers()
        val baseEff = characterBuild.computeEffectiveStats(
            pain = cddaSurvival.effectivePain * mMod.painPenaltyMult,
            fatigue = cddaSurvival.fatigue,
            morale = cddaSurvival.moraleTotal().toFloat(),
        )
        effectiveStats = baseEff.copy(
            strength = (baseEff.strength + bMod.strBonus + mMod.strBonus).coerceIn(1, 30),
            dexterity = (baseEff.dexterity + bMod.dexBonus + mMod.dexBonus).coerceIn(1, 30),
            intelligence = (baseEff.intelligence + mMod.intBonus).coerceIn(1, 30),
            perception = (baseEff.perception + mMod.perBonus).coerceIn(1, 30),
            limbHpMultiplier = (baseEff.limbHpMultiplier * mMod.limbHpMult).coerceIn(0.55f, 2.2f),
            vitalHpMultiplier = (baseEff.vitalHpMultiplier * mMod.vitalHpMult).coerceIn(0.55f, 2.2f),
            meleeDamageMultiplier = (baseEff.meleeDamageMultiplier * mMod.meleeDamageMult).coerceIn(0.5f, 2.5f),
            rangedSpreadMultiplier = (
                baseEff.rangedSpreadMultiplier * bMod.rangedSpreadMult +
                    traitGearState.accuracyPenaltyDeg(
                        characterBuild.traits.contains(com.example.game.core.CddaTraitId.NEAR_SIGHTED),
                    ) * 0.08f
                ).coerceIn(0.4f, 2.5f),
            maxStamina = (baseEff.maxStamina * bMod.maxStaminaMult + cddaSurvival.cardioTier.staminaCapBonus).coerceIn(50f, 260f),
            healRateMultiplier = (baseEff.healRateMultiplier * mMod.healRateMult).coerceIn(0.4f, 2.6f),
            hungerThirstRateMultiplier = (baseEff.hungerThirstRateMultiplier * mMod.hungerThirstMult).coerceIn(0.5f, 2.4f),
            xpGainMultiplier = (baseEff.xpGainMultiplier * mMod.xpGainMult).coerceIn(0.6f, 2.2f),
            readingLightOffset = baseEff.readingLightOffset + mMod.readingLightOffset,
            stomachVulnerabilityMultiplier = baseEff.stomachVulnerabilityMultiplier * mMod.stomachVulnMult,
            staminaRegenMultiplier = (baseEff.staminaRegenMultiplier * cddaSurvival.cardioTier.staminaRegenMult * cddaSurvival.bloodShockTier.staminaRegenMult).coerceIn(0.18f, 2.2f),
        )
        playerStrength = effectiveStats.strength
        maxStamina = effectiveStats.maxStamina
        stamina = stamina.coerceIn(0f, maxStamina)
        cddaSurvival.applyMaxHpMultipliers(
            limbHpMultiplier = effectiveStats.limbHpMultiplier,
            vitalHpMultiplier = effectiveStats.vitalHpMultiplier,
            healToFull = false,
        )
        val mode = modeOverride ?: activeGaitMode()
        currentMoveMode = mode
        val ath = com.example.game.core.AthleticsModifiers.from(skills)
        val feetX = kotlin.math.floor(playerX).toInt()
        val feetZ = kotlin.math.floor(playerZ).toInt()
        val feetBlock = world.getBlock(feetX, kotlin.math.floor(playerY + 0.15f).toInt(), feetZ)
        val belowBlock = world.getBlock(feetX, kotlin.math.floor(playerY - 0.12f).toInt(), feetZ)
        val rawTerrainCost = com.example.game.core.CddaMovementAndTime.terrainMoveCostFor(
            blockBelow = belowBlock,
            blockAtFeet = feetBlock,
            inWater = inWaterNow,
            penaltyReduction = ath.roughTerrainReduction,
        )
        val baseCost = com.example.game.core.CddaMovementAndTime.BASE_MOVE_COST
        val terrainCost = if (rawTerrainCost > baseCost) {
            baseCost + kotlin.math.round((rawTerrainCost - baseCost) * effectiveStats.terrainMoveCostMultiplier).toInt()
        } else rawTerrainCost
        cddaEncumbrance = com.example.game.core.CddaWeightAndEncumbrance.computeState(
            slots = slots,
            strength = playerStrength,
            pocketVolumeMultiplier = effectiveStats.pocketVolumeMultiplier,
            extraCarriedWeightGrams = containerStore.totalStoredContentsWeightGrams(),
        )
        val encumbranceCost = cddaEncumbrance.totalEncumbranceMoveCost
        val hpRatio = if (maxHealth > 0f) health / maxHealth else 1f
        val baseSpeed = com.example.game.core.CddaMovementAndTime.effectiveSpeed(
            healthRatio = hpRatio,
            stamina = stamina,
            maxStamina = maxStamina,
            slowActive = slowTimer > 0f,
            speedBonus = ath.speedBonus + mMod.speedBonus,
        )
        val metabSpeed = (baseSpeed * cddaMetabolism.moveSpeedMultiplier * wildHygieneHandler.activeStimEffects.speedMultiplier).toInt()
        val radPenalty = aimHazardHandler.hazardState.radiationTier.speedPenalty
        cddaSpeed = (metabSpeed - cddaSurvival.speedPenaltyPoints() - radPenalty)
            .coerceIn(com.example.game.core.CddaMovementAndTime.MIN_SPEED, com.example.game.core.CddaMovementAndTime.MAX_SPEED)
        currentMoveCost = com.example.game.core.CddaMovementAndTime.moveCost(
            terrainCost = terrainCost,
            mode = mode,
            encumbranceCost = encumbranceCost,
        )
    }

    /**
     * Routes incoming CDDA combat/hazard hits through worn clothing layers outermost-to-innermost
     * with coverage rolls, garment wear/rips/shreds, and excess-volume spilling when packs tear.
     */
    internal fun applyCddaArmorMitigatedHit(
        rawDamage: Float,
        damageKind: com.example.game.core.DamageKind,
        forcedLimb: com.example.game.core.LimbZone? = null,
        bleedChance: Float = 0.25f,
        heavyBleedChance: Float = 0.08f,
        deepBiteChance: Float = 0.0f,
        bluntFractureBonus: Float = 0f,
    ): com.example.game.core.LimbHitOutcome {
        val targetZone = cddaSurvival.pickHitLimb(rng, forcedLimb)
        val armorRes = com.example.game.core.CddaClothingAndArmor.resolveIncomingHit(
            slots = slots,
            hitZone = targetZone,
            rawDamage = rawDamage,
            damageKind = damageKind,
            rng = rng,
        )
        if (armorRes.newlyShreddedNames.isNotEmpty()) {
            showToast("${armorRes.newlyShreddedNames.first()} was SHREDDED!", 0xFFEF4444)
        } else if (armorRes.newlyTornNames.isNotEmpty()) {
            showToast("${armorRes.newlyTornNames.first()} was torn!", 0xFFF97316)
        }
        if (armorRes.storageCapacityDropped) {
            progressionAndLootSystem.spillExcessCarriedVolumeIfNeeded()
        }
        val bMod = cddaBionics.computeModifiers()
        val mMod = cddaMutations.computeModifiers()
        val innateArmor = when (damageKind) {
            com.example.game.core.DamageKind.CUT -> bMod.cutArmorBonus + mMod.cutArmorBonus
            com.example.game.core.DamageKind.BASH -> bMod.bashArmorBonus + mMod.bashArmorBonus
            com.example.game.core.DamageKind.ACID -> mMod.acidArmorBonus
            com.example.game.core.DamageKind.BALLISTIC -> (bMod.cutArmorBonus + mMod.cutArmorBonus) * 0.5f
            com.example.game.core.DamageKind.ELECTRIC -> 0f
        }
        val fleshDmg = (armorRes.finalFleshDamage - innateArmor).coerceAtLeast(if (rawDamage > 0f && (armorRes.absorbedDamage + innateArmor) < rawDamage) 0.5f else 0f)
        val hit = if (fleshDmg > 0f) {
            cddaSurvival.applyLimbDamage(
                rawDamage = fleshDmg,
                rng = rng,
                forcedLimb = targetZone,
                bleedChance = bleedChance,
                heavyBleedChance = heavyBleedChance,
                deepBiteChance = deepBiteChance,
                bluntFractureBonus = bluntFractureBonus,
                armorDefense = 0f,
            )
        } else {
            com.example.game.core.LimbHitOutcome(
                limb = targetZone,
                appliedDamage = 0f,
                causedBleeding = com.example.game.core.BleedingLevel.NONE,
                causedDeepBite = false,
                brokeLimb = false,
                fatalVitalLoss = false,
            )
        }
        if (targetZone == com.example.game.core.LimbZone.HEAD && fleshDmg >= 3f) {
            val glassesMsg = traitGearState.rollHeadHitRisk(fleshDmg, rng)
            if (glassesMsg != null) {
                showToast(glassesMsg, 0xFFF59E0B)
                saveDirty = true
            }
        }
        if (targetZone == com.example.game.core.LimbZone.HEAD && fleshDmg >= 3f) {
            val glassesMsg = traitGearState.rollHeadHitRisk(fleshDmg, rng)
            if (glassesMsg != null) {
                showToast(glassesMsg, 0xFFF59E0B)
                saveDirty = true
            }
        }
        if (armorRes.hitGarmentNames.isNotEmpty()) {
            refreshCddaMovementStats()
            saveDirty = true
        }
        return hit
    }

    /**
     * Adds items into inventory respecting worn-clothing pocket volume and hard pickup weight
     * limits when in [WorldMode.TIME_FREEZE_DEBUG]. Other modes delegate straight to [InventoryOps.addItem].
     */
    fun addCddaItem(itemId: Int, count: Int, enchant: Int = com.example.game.core.ToolEnchant.NONE): Int {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            return InventoryOps.addItem(slots, itemId, count, enchant)
        }
        val fit = com.example.game.core.CddaWeightAndEncumbrance.maxAddableCount(
            slots = slots,
            itemId = itemId,
            requestedCount = count,
            strength = playerStrength,
            pocketVolumeMultiplier = effectiveStats.pocketVolumeMultiplier,
        )
        if (fit <= 0) return 0
        val added = InventoryOps.addItem(slots, itemId, fit, enchant)
        if (added > 0) refreshCddaMovementStats()
        return added
    }

    /**
     * Applies durability wear and fragile snap-on-use chance to a primitive tool slot in CDDA mode.
     * Returns true if the tool was destroyed. No-op for non-primitive items or outside CDDA.
     */
    fun consumePrimitiveToolUse(slotIndex: Int): Boolean {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG || slotIndex !in slots.indices) return false
        val slot = slots[slotIndex]
        if (slot.isEmpty || !com.example.game.core.CddaPrimitiveTools.isPrimitiveTool(slot.itemId)) return false
        val result = com.example.game.core.CddaPrimitiveTools.rollDestruction(slot.itemId, slot.durability, rng)
        val name = com.example.game.core.ItemRegistry.nameOf(slot.itemId)
        if (result.destroyed) {
            slots[slotIndex] = InventorySlot()
            audio.playBreak(com.example.game.core.SoundKind.WOOD)
            val msg = if (result.snappedByChance) "$name snapped!" else "$name broke!"
            showToast(msg, 0xFFEF4444)
            refreshCddaMovementStats()
            saveDirty = true
            return true
        }
        slots[slotIndex] = slot.copy(durability = result.nextDurability)
        saveDirty = true
        return false
    }

    /**
     * Forwards CDDA world time (clock, sky cycle, and bush regrowth) for task/action durations.
     * No-op outside [WorldMode.TIME_FREEZE_DEBUG].
     */
    fun advanceCddaTime(seconds: Float) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG || seconds <= 0f) return
        worldElapsedSeconds += seconds.toDouble()
        val prevDayTime = dayTime
        val dayDelta = seconds * com.example.game.core.CddaMovementAndTime.DAY_TIME_PER_SECOND
        val nextRaw = dayTime + dayDelta
        if (nextRaw >= 1f) {
            dayCount += nextRaw.toInt()
        }
        dayTime = nextRaw % 1f
        if (dayTime < prevDayTime && nextRaw < 1f) dayCount++
        updateBushRegrowth(seconds)
        updateTerminalLockouts(seconds)
        zombieAndStealthSystem.updateCorpses(seconds)
        homesteadCraftsHandler.advanceTime(seconds)
        val limbRatioBefore = cddaSurvival.overallHealthRatio()
        tickCddaWeatherAndSpoilage(seconds)
        if (cddaSurvival.isVitalDead ||
            kotlin.math.abs(cddaSurvival.overallHealthRatio() - limbRatioBefore) > 1e-5f
        ) {
            syncScalarHealthFromLimbs()
        }
        if (cddaSurvival.isVitalDead) {
            physicsSystem.handleCddaPlayerDeath()
        }
    }

    fun updateTerminalLockouts(dt: Float) {
        if (dt <= 0f || terminalLockouts.isEmpty()) return
        val iter = terminalLockouts.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            val next = entry.value - dt
            if (next <= 0f) {
                iter.remove()
            } else {
                entry.setValue(next)
            }
        }
    }

    fun updateBushRegrowth(dt: Float) {
        if (dt <= 0f || bushRegrowthTimers.isEmpty()) return
        val iter = bushRegrowthTimers.entries.iterator()
        while (iter.hasNext()) {
            val entry = iter.next()
            val next = entry.value - dt
            if (next <= 0f) {
                val c = entry.key
                iter.remove()
                if (world.inBounds(c.x, c.y, c.z) && world.getBlock(c.x, c.y, c.z) == BlockId.FORAGE_BUSH_BARE) {
                    world.setBlock(c.x, c.y, c.z, BlockId.FORAGE_BUSH_FULL)
                    saveDirty = true
                }
            } else {
                entry.setValue(next)
            }
        }
    }

    fun adjustSkillXp(
        skill: com.example.game.core.SkillId,
        delta: Int,
        announce: Boolean = true,
    ): com.example.game.core.SkillChangeResult {
        val rawDelta = delta.coerceAtLeast(0)
        val focusScaled = if (worldMode == WorldMode.TIME_FREEZE_DEBUG && rawDelta > 0) {
            kotlin.math.round(rawDelta * cddaSurvival.focusXpMultiplier() * effectiveStats.xpGainMultiplier).toInt().coerceAtLeast(1)
        } else rawDelta
        val safeDelta = if (
            worldMode == WorldMode.TIME_FREEZE_DEBUG &&
            focusScaled > 0 &&
            skill != com.example.game.core.SkillId.ATHLETICS &&
            furnitureSystem.isNearBookshelf()
        ) {
            kotlin.math.ceil(focusScaled * 1.15f).toInt().coerceAtLeast(focusScaled)
        } else focusScaled
        val result = skills.adjustXp(skill, safeDelta)
        if (result.delta != 0) saveDirty = true
        if (announce && result.delta > 0) {
            if (result.leveledUp) {
                audio.playLevelUp()
                showToast("${skill.label} Lv.${result.newLevel}! (+${result.delta} XP)", skill.accentHex)
            } else {
                showToast("+${result.delta} ${skill.label} XP", skill.accentHex)
            }
        }
        return result
    }

    fun adjustProficiencyXp(
        proficiency: com.example.game.core.ProficiencyId,
        delta: Int,
        announce: Boolean = true,
    ): com.example.game.core.ProficiencyChangeResult {
        val rawDelta = delta.coerceAtLeast(0)
        val safeDelta = if (worldMode == WorldMode.TIME_FREEZE_DEBUG && rawDelta > 0) {
            kotlin.math.round(rawDelta * cddaSurvival.focusXpMultiplier()).toInt().coerceAtLeast(1)
        } else rawDelta
        val result = skills.adjustProficiencyXp(proficiency, safeDelta)
        if (result.delta != 0) saveDirty = true
        if (announce && result.newlyMastered) {
            audio.playLevelUp()
            showToast("Mastered ${proficiency.label}!", 0xFF34D399)
        }
        return result
    }
    var selectedHotbarIndex = 0
    var cameraMode = CameraMode.FIRST_PERSON
    var autoJump = true
    var lookSensitivity = 0.24f
    var fov = 72f
    var viewDistanceChunks = 4
    var soundEnabled = true
    var showFps = true
    var coreBlockId: Byte = BlockId.GRASS

    // End Portal & Dragon progression
    var portalUnlocked = false
    var portalEyesSocketed = 0
    var portalActive = false
    var dragonDefeatedCount = 0
    var dragonBestTimeMs = 0L
    var showVictoryBanner = false

    // Interaction & renderer bridge state
    var breakProgress = 0f
    var breakingStatusText = ""
    var breakingHintText = ""
    var bridgePreviewTarget: Triple<Int, Int, Int>? = null
    internal val renderInvVp = FloatArray(16).also { it[0] = 1f; it[5] = 1f; it[10] = 1f; it[15] = 1f }
    internal var inWaterNow = false

    // Visual & simulation clocks (worldTime drives live shaders/UI; simTime freezes at 0x in TIME_FREEZE_DEBUG)
    var worldTime = 0f
    var simTime = 0f
    var timeScale = 1f
    var timeFreezeState = TimeFreezeState.NONE
    var currentDistrict: com.example.game.core.UrbanDistrict = com.example.game.core.UrbanDistrict.COMMERCIAL
    internal val cddaGeneratedChunks = HashSet<Long>()
    var hitFlashAlpha = 0f
    var voidRescueAlpha = 0f
    var bossSkyBlend = 0f
    var endSkyBlend = 0f
    var fpsCurrent = 60

    // Coordinator timers & notifications
    private var hudAccum = 0f
    private var autoSaveTimer = 0f
    internal var saveDirty = false
    private var toastIdCounter = 1L
    internal var currentToast: HudToast? = null
    private var toastTimer = 0f
    internal var aimedTargetCreatureHud: com.example.game.core.TargetedCreatureHudState? = null
    internal var recentTargetCreatureHud: com.example.game.core.TargetedCreatureHudState? = null
    private var recentTargetCreatureTimer = 0f
    internal var rng = Random(System.currentTimeMillis())

    // Focused gameplay subsystems
    internal val physicsSystem = PlayerPhysicsSystem(this)
    internal val waterFlowSystem = WaterFlowSystem(this)
    internal val farmingAndFireSystem = FarmingAndFireSystem(this)
    internal val worldInteractionSystem = WorldInteractionSystem(this)
    internal val progressionAndLootSystem = ProgressionAndLootSystem(this)
    internal val combatAndAiSystem = CombatAndAiSystem(this)
    internal val worldPersistenceSystem = WorldPersistenceSystem(this)
    internal val redstoneAndUtilitySystem = RedstoneAndUtilitySystem(this)
    internal val composterSystem = ComposterSystem(this)
    internal val zombieAndStealthSystem = ZombieAndStealthSystem(this)
    internal val chunkStreamScheduler = com.example.game.core.ChunkStreamScheduler()

    init {
        world.blockStateLookup = { wx, wy, wz ->
            val packed = GrowthNode.packCoord(wx, wy, wz)
            if (world.getBlock(wx, wy, wz) == BlockId.REDSTONE_WIRE) {
                if (packed in poweredCoords) 1 else 0
            } else {
                blockStates[packed] ?: 0
            }
        }
        world.onBlockStateGenerated = { wx, wy, wz, state ->
            if (state != 0 && wx in -512..511 && wy in -128..127 && wz in -512..511) {
                blockStates.putIfAbsent(GrowthNode.packCoord(wx, wy, wz), state)
            }
        }
        world.onBlockChanged = { wx, wy, wz, oldId, newId ->
            val packed = GrowthNode.packCoord(wx, wy, wz)
            if (BlockRegistry.isFarmlandBlock(newId)) {
                farmlandTiles.add(packed)
            } else if (BlockRegistry.isFarmlandBlock(oldId)) {
                farmlandTiles.remove(packed)
                dryFarmlandTimers.remove(packed)
            }
            if (newId == BlockId.FIRE) {
                activeFireTimers.putIfAbsent(packed, 0f)
            } else if (oldId == BlockId.FIRE) {
                activeFireTimers.remove(packed)
            }
            if (newId == BlockId.CORAL) trackedCorals.add(packed) else if (oldId == BlockId.CORAL) {
                trackedCorals.remove(packed)
                coralDryTimers.remove(packed)
            }
            if (newId == BlockId.SCULK) trackedSculks.add(packed) else if (oldId == BlockId.SCULK) trackedSculks.remove(packed)
            if (newId == BlockId.BOOKSHELF) trackedBookshelves.add(packed) else if (oldId == BlockId.BOOKSHELF) trackedBookshelves.remove(packed)
            if (newId == BlockId.ALTAR_PEDESTAL) trackedAltars.add(packed) else if (oldId == BlockId.ALTAR_PEDESTAL) trackedAltars.remove(packed)
            if (newId == BlockId.FURNACE) trackedFurnaces.add(packed) else if (oldId == BlockId.FURNACE) trackedFurnaces.remove(packed)
            val isRedstoneNew = newId == BlockId.REDSTONE_WIRE || newId == BlockId.REDSTONE_TORCH ||
                newId == BlockId.LEVER || newId == BlockId.IRON_DOOR || newId == BlockId.TNT
            val isRedstoneOld = oldId == BlockId.REDSTONE_WIRE || oldId == BlockId.REDSTONE_TORCH ||
                oldId == BlockId.LEVER || oldId == BlockId.IRON_DOOR || oldId == BlockId.TNT
            if (isRedstoneNew) trackedRedstoneBlocks.add(packed) else if (isRedstoneOld) trackedRedstoneBlocks.remove(packed)
            if (oldId == BlockId.COMPOSTER && newId != BlockId.COMPOSTER) {
                composterTimers.remove(packed)
            }
            if (oldId != newId && BlockId.isCddaTrap(oldId)) {
                cddaTraps.removeAt(wx, wy, wz)
            }
            if (oldId != newId && (BlockId.isPowerGridBlock(oldId) || oldId == BlockId.THIRD_RAIL)) {
                cddaPowerGrid.removeNode(wx, wy, wz)
                val inspected = inspectedPowerNodeCoord
                if (inspected != null && inspected.x == wx && inspected.y == wy && inspected.z == wz) {
                    inspectedPowerNodeCoord = null
                }
            }
            if (oldId != newId) {
                if (newId == BlockId.RAIN_FUNNEL) cddaPreservation.registerFunnel(wx, wy, wz)
                if (newId == BlockId.SMOKING_RACK) cddaPreservation.registerRack(wx, wy, wz)
                if (newId == BlockId.BUTCHER_RACK) cddaButchery.registerRack(wx, wy, wz)
                if (oldId == BlockId.RAIN_FUNNEL || oldId == BlockId.SMOKING_RACK) {
                    cddaPreservation.removeStation(wx, wy, wz)
                }
                if (oldId == BlockId.BUTCHER_RACK) {
                    cddaButchery.removeRack(wx, wy, wz)
                }
                if (oldId == BlockId.FURNACE) {
                    cddaMetalwork.unregisterStation(wx, wy, wz)
                    blockStates.remove(GrowthNode.packCoord(wx, wy, wz))
                    val activeMw = activeMetalworkCoord
                    if (activeMw != null && activeMw.x == wx && activeMw.y == wy && activeMw.z == wz) {
                        activeMetalworkCoord = null
                    }
                }
                if (BlockId.isWaterFixture(oldId) && oldId != newId) cddaWaterFixtures.removeAt(wx, wy, wz)
                if ((oldId == BlockId.FUEL_BARREL || oldId == BlockId.GAS_PUMP) && oldId != newId) cddaFuelFixtures.removeAt(wx, wy, wz)
                if (newId == BlockId.FUEL_BARREL && oldId != BlockId.FUEL_BARREL) {
                    cddaFuelFixtures.setCharges(wx, wy, wz, 0, com.example.game.core.FuelFixtureManager.BARREL_CAPACITY)
                }
                if (oldId == BlockId.CAMPFIRE || oldId == BlockId.WOOD_STOVE) {
                    cddaBoilStations.removeAt(wx, wy, wz)
                }
                if (newId == BlockId.FIRE && worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                    cddaFireAndSmoke.ignite(wx, wy, wz, oldId)
                } else if (oldId != newId && !com.example.game.core.CddaFireAndSmokeEngine.isActiveFuel(newId)) {
                    cddaFireAndSmoke.extinguish(wx, wy, wz)
                }
            }
            com.example.game.core.VoxelLightEngine.onBlockChanged(
                world, wx, wy, wz, oldId, newId, furnaceLit = activeFurnaceRecipeId != null,
            )
            if (oldId != newId &&
                (BlockId.isPowerGridBlock(oldId) || BlockId.isPowerGridBlock(newId) ||
                    oldId == BlockId.THIRD_RAIL || newId == BlockId.THIRD_RAIL)
            ) {
                syncWorklightLighting()
            }
        }
        world.onCleared = {
            farmlandTiles.clear()
            dryFarmlandTimers.clear()
            activeFireTimers.clear()
            trackedCorals.clear()
            coralDryTimers.clear()
            composterTimers.clear()
            trackedSculks.clear()
            trackedBookshelves.clear()
            trackedRedstoneBlocks.clear()
            trackedAltars.clear()
            trackedFurnaces.clear()
            poweredCoords.clear()
            ghostBlueprints.clear()
            activeBlueprintId = null
            blueprintPlacementPreview = null
            chunkStreamScheduler.reset()
        }
        initNewWorld(mode = WorldMode.FORGIVING, saveNow = false)
    }

    fun setRenderInvViewProj(invVp: FloatArray) {
        System.arraycopy(invVp, 0, renderInvVp, 0, 16)
    }

    private fun isPlayerOnLadder(): Boolean {
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) return isGrippingLadder
        val fx = kotlin.math.floor(playerX).toInt()
        val fz = kotlin.math.floor(playerZ).toInt()
        val fy = kotlin.math.floor(playerY + 0.05f).toInt()
        val by = kotlin.math.floor(playerY + 0.85f).toInt()
        val feetBlock = if (world.inBounds(fx, fy, fz)) world.getBlock(fx, fy, fz) else BlockId.AIR
        val bodyBlock = if (world.inBounds(fx, by, fz)) world.getBlock(fx, by, fz) else BlockId.AIR
        return feetBlock == BlockId.LADDER || bodyBlock == BlockId.LADDER
    }

    fun step(rawDt: Float, processCommands: Boolean = true) {
        val realDt = rawDt.coerceIn(0f, 0.05f)
        worldTime += realDt

        if (processCommands) {
            drainCommands()
        }
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            activeBoss = null
            activeDragon = null
            if (cddaCharacterDead) {
                timeScale = 0f
                timeFreezeState = TimeFreezeState.FROZEN
                input.clearActions()
                hudAccum += realDt
                if (hudAccum >= 0.12f) {
                    hudAccum = 0f
                    pushHudSnapshot()
                }
                return
            }
        }

        if (toastTimer > 0f) {
            toastTimer -= realDt
            if (toastTimer <= 0f) currentToast = null
        }
        if (recentTargetCreatureTimer > 0f) {
            recentTargetCreatureTimer -= realDt
            if (recentTargetCreatureTimer <= 0f) recentTargetCreatureHud = null
        }

        val liveTimedActionInCdda = worldMode == WorldMode.TIME_FREEZE_DEBUG &&
            activeCraft != null &&
            !input.inTitleDiorama &&
            !input.inPauseMenu

        if ((input.simPaused && !liveTimedActionInCdda) || input.inTitleDiorama) {
            simTime += realDt
            val prevDayTime = dayTime
            dayTime = (dayTime + realDt * com.example.game.core.CddaMovementAndTime.DAY_TIME_PER_SECOND) % 1f
            if (dayTime < prevDayTime) dayCount++
            weatherState.recomputeTemperature(dayTime)
            val targetBossBlend = if (activeBoss != null) 1f else 0f
            bossSkyBlend += (targetBossBlend - bossSkyBlend) * (realDt * 2.5f).coerceAtMost(1f)
            val targetEndBlend = if (activeDragon != null) 1f else 0f
            endSkyBlend += (targetEndBlend - endSkyBlend) * (realDt * 2.0f).coerceAtMost(1f)
            if (!input.inTitleDiorama && input.inFurnaceDrawer) {
                progressionAndLootSystem.updateFurnace(realDt)
            }
            if (!input.inTitleDiorama && !input.inPauseMenu) {
                progressionAndLootSystem.updateActiveCraft(realDt)
            }
            progressionAndLootSystem.updateParticles(realDt)
            hudAccum += realDt
            if (hudAccum >= 0.12f) {
                hudAccum = 0f
                pushHudSnapshot()
            }
            return
        }

        // Camera look is free while playing unpaused; suppress look consumption while a drawer is open.
        if (!input.simPaused) {
            val (dx, dy) = input.consumeLookDelta()
            val ySign = if (input.invertYAxis) -1f else 1f
            yaw = (yaw + dx * lookSensitivity + input.stickLookX * 160f * realDt) % 360f
            pitch = (pitch - dy * lookSensitivity * ySign - input.stickLookY * 120f * realDt * ySign).coerceIn(-MAX_PITCH_DEG, MAX_PITCH_DEG)
        }

        var actionsAlreadyUpdated = false
        var clampActionEndDt = false
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            val moveMag = kotlin.math.sqrt(input.moveX * input.moveX + input.moveY * input.moveY).coerceIn(0f, 1f)
            val handsOccupied = isHandsOccupiedForTraversal()
            val ladderClimbActive = isGrippingLadder && (input.ladderClimbUpHeld || input.ladderClimbDownHeld)
            val airborne = !onGround && !inWaterNow && !isPlayerOnLadder()
            val jumpTrigger = !handsOccupied && (input.jumpQueued || input.jumpHeld)
            val mineHeld = !handsOccupied && (input.isMining || input.pointerMineActive || input.pointerTapRay != null)
            val hasQueuedAction = input.attackQueued || input.placeQueued
            when {
                input.waitHeld -> {
                    if (onGround && moveMag <= 0.03f) {
                        velX = 0f
                        velZ = 0f
                    }
                    timeScale = 1f
                    timeFreezeState = TimeFreezeState.WAIT
                }
                airborne || jumpTrigger -> {
                    timeScale = 1f
                    timeFreezeState = TimeFreezeState.AIR
                }
                activeCraft != null -> {
                    // Timed tasks (crafting, lockpicking, fence climbing, etc.) actively advance world time.
                    timeScale = 1f
                    timeFreezeState = TimeFreezeState.ACTION
                }
                ladderClimbActive -> {
                    // Actively ascending or descending a gripped ladder advances world time.
                    timeScale = 1f
                    timeFreezeState = TimeFreezeState.ACTION
                }
                moveMag > 0.03f -> {
                    refreshCddaMovementStats()
                    // World time always runs at regular 1.0x speed while moving, independent of
                    // joystick push magnitude, gait toggle (sneak/walk/run/sprint), or encumbrance.
                    timeScale = 1f
                    timeFreezeState = TimeFreezeState.FLOW
                }
                mineHeld || swingProgress > 0f -> {
                    timeScale = 1f
                    timeFreezeState = TimeFreezeState.ACTION
                    clampActionEndDt = !mineHeld
                }
                input.isAimingHeld && !handsOccupied &&
                    aimHazardHandler.isAimableRangedWeapon(slots[selectedHotbarIndex].itemId) -> {
                    // Holding AIM steadily tightens sight picture while gently flowing world time
                    timeScale = 0.35f
                    timeFreezeState = TimeFreezeState.ACTION
                }
                hasQueuedAction -> {
                    // Run discrete tap immediately at dt=0 so failed/blocked taps don't burn world time.
                    worldInteractionSystem.updateRaycastAndActions(0f)
                    actionsAlreadyUpdated = true
                    if (swingProgress > 0f || activeCraft != null) {
                        timeScale = 1f
                        timeFreezeState = TimeFreezeState.ACTION
                        clampActionEndDt = activeCraft == null
                    } else {
                        timeScale = 0f
                        timeFreezeState = TimeFreezeState.FROZEN
                    }
                }
                else -> {
                    refreshCddaMovementStats()
                    timeScale = 0f
                    timeFreezeState = TimeFreezeState.FROZEN
                }
            }
        } else {
            timeScale = 1f
            timeFreezeState = TimeFreezeState.NONE
        }

        val simDt = if (clampActionEndDt && swingProgress > 0f) {
            minOf(realDt * timeScale, swingProgress / SWING_DECAY_RATE)
        } else {
            realDt * timeScale
        }
        simTime += simDt
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG && simDt > 0f) {
            worldElapsedSeconds += simDt.toDouble()
            val regenDuringAction = timeFreezeState == TimeFreezeState.ACTION &&
                activeCraft != null &&
                activeCraft?.actionKind != TimedActionKind.CLIMB_FENCE
            if (timeFreezeState == TimeFreezeState.WAIT || regenDuringAction) {
                stamina = (stamina + com.example.game.core.CddaMovementAndTime.IDLE_STAMINA_REGEN_PER_SEC * effectiveStats.staminaRegenMultiplier * simDt)
                    .coerceAtMost(maxStamina)
                refreshCddaMovementStats()
            }
        }

        val prevDayTime = dayTime
        dayTime = (dayTime + simDt * com.example.game.core.CddaMovementAndTime.DAY_TIME_PER_SECOND) % 1f
        if (dayTime < prevDayTime) {
            dayCount++
        }
        val targetBossBlend = if (activeBoss != null) 1f else 0f
        bossSkyBlend += (targetBossBlend - bossSkyBlend) * (simDt * 2.5f).coerceAtMost(1f)
        val targetEndBlend = if (activeDragon != null) 1f else 0f
        endSkyBlend += (targetEndBlend - endSkyBlend) * (simDt * 2.0f).coerceAtMost(1f)

        progressionAndLootSystem.updateFurnace(simDt)
        progressionAndLootSystem.updateActiveCraft(realDt)
        updateBushRegrowth(if (worldMode == WorldMode.TIME_FREEZE_DEBUG) simDt else realDt)

        if (attackCooldown > 0f) attackCooldown -= simDt
        if (bowCooldown > 0f) bowCooldown -= simDt
        if (firearmRecoilClimbDeg > 0f) {
            firearmRecoilClimbDeg = com.example.game.core.CddaFirearmSystem.decayRecoilClimbDeg(firearmRecoilClimbDeg, simDt)
        }
        if (invulnTimer > 0f) invulnTimer -= simDt
        if (screenShake > 0f) screenShake = (screenShake - simDt * 4.5f).coerceAtLeast(0f)
        if (hitFlashAlpha > 0f) hitFlashAlpha = (hitFlashAlpha - simDt * 2.4f).coerceAtLeast(0f)
        if (voidRescueAlpha > 0f) voidRescueAlpha = (voidRescueAlpha - simDt * 1.4f).coerceAtLeast(0f)
        if (swingProgress > 0f) swingProgress = (swingProgress - simDt * SWING_DECAY_RATE).coerceAtLeast(0f)

        if (simDt > 0f) {
            physicsSystem.updatePlayerPhysics(simDt)
            physicsSystem.updateStatusEffects(simDt)
        }
        if (!actionsAlreadyUpdated && !input.simPaused) {
            worldInteractionSystem.updateRaycastAndActions(simDt)
        }
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
            aimHazardHandler.tickAiming(realDt)
            wildHygieneHandler.tickRealTimeHud(realDt)
        }
        if (simDt > 0f) {
            progressionAndLootSystem.updateLootDrops(simDt)
            combatAndAiSystem.updateAnimals(simDt)
            farmingAndFireSystem.updateGrowthNodes(simDt)
            waterFlowSystem.updateWaterFlow(simDt)
            farmingAndFireSystem.updateFarmland(simDt)
            farmingAndFireSystem.updateFire(simDt)
            if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                roomClearingHandler.tick(simDt)
                furnitureSystem.tickGrabbedFurniture(simDt)
                aimHazardHandler.tickHazardsAndStances(simDt)
                wildHygieneHandler.tickWorld(simDt)
            }
            if (worldMode != WorldMode.TIME_FREEZE_DEBUG) {
                combatAndAiSystem.updateBoss(simDt)
                combatAndAiSystem.updateDragon(simDt)
            } else {
                activeBoss = null
                activeDragon = null
            }
            combatAndAiSystem.updateProjectilesAndShockwaves(simDt)
            redstoneAndUtilitySystem.updatePrimedTnts(simDt)
            redstoneAndUtilitySystem.updateFishingBobber(simDt)
            redstoneAndUtilitySystem.updateCoralDryoutAndJukebox(simDt)
            composterSystem.update(simDt)
            progressionAndLootSystem.updateParticles(simDt)
            if (worldMode == WorldMode.TIME_FREEZE_DEBUG) {
                val movingNow = (velX * velX + velZ * velZ) > 0.12f
                val fastGait = movingNow && (input.isRunning || input.isSprinting)
                val limbRatioBeforeTick = cddaSurvival.overallHealthRatio()
                cddaSurvival.tick(
                    dt = simDt,
                    isMoving = movingNow,
                    isRunningOrSprinting = fastGait,
                    isOverburdened = cddaEncumbrance.overburdened,
                    nearCampfire = isNearCampfire(),
                    healRateMultiplier = effectiveStats.healRateMultiplier,
                    hungerThirstRateMultiplier = effectiveStats.hungerThirstRateMultiplier,
                    fatigueRateMultiplier = effectiveStats.fatigueRateMultiplier,
                )
                tickCddaWeatherAndSpoilage(simDt)
                val isRainingNow = weatherState.weather == com.example.game.core.WeatherKind.RAIN ||
                    weatherState.weather == com.example.game.core.WeatherKind.THUNDERSTORM
                val odorousFoodCount = slots.sumOf { s ->
                    if (!s.isEmpty && (s.itemId == com.example.game.core.ItemId.RAW_BEEF || s.itemId == com.example.game.core.ItemId.RAW_PORK)) {
                        s.count
                    } else 0
                }
                scentGrid.step(
                    dt = simDt,
                    playerX = playerX,
                    playerZ = playerZ,
                    isMoving = movingNow,
                    isSprinting = movingNow && input.isSprinting,
                    isInWater = inWaterNow,
                    isRaining = isRainingNow,
                    hasActiveBleed = cddaSurvival.hasActiveBleeding,
                    hasArterialBleed = cddaSurvival.hasArterialBleed,
                    odorousFoodCount = odorousFoodCount,
                    windAngleRad = weatherState.windAngleRad,
                    windSpeedMps = weatherState.windSpeedMps,
                )
                // Tier 2: Asthma airway risk, illness progression/exposure, mental thresholds & hallucinations
                val isAsthmatic = characterBuild.traits.contains(com.example.game.core.CddaTraitId.ASTHMATIC)
                val inSmokeNow = cddaFireAndSmoke.sampleSmokeCloudDensityAt(playerX, playerY + 1.4f, playerZ) > 0.25f
                val asthmaDmg = traitGearState.tickAsthma(
                    dtSeconds = simDt,
                    isAsthmatic = isAsthmatic,
                    isSprinting = movingNow && input.isSprinting,
                    inSmokeOrDust = inSmokeNow,
                    isSwimming = inWaterNow,
                )
                if (asthmaDmg > 0f) {
                    val torso = cddaSurvival.limb(com.example.game.core.LimbZone.TORSO)
                    cddaSurvival.setLimbHp(com.example.game.core.LimbZone.TORSO, (torso.currentHp - asthmaDmg).coerceAtLeast(0f))
                    hitFlashAlpha = maxOf(hitFlashAlpha, 0.22f)
                }
                val isColdAndWet = (weatherState.weather == com.example.game.core.WeatherKind.RAIN ||
                    weatherState.weather == com.example.game.core.WeatherKind.THUNDERSTORM) &&
                    cddaSurvival.limb(com.example.game.core.LimbZone.TORSO).wetness >= 50f
                val contracted = illnessState.rollExposure(simDt, isColdAndWet, rng)
                if (contracted != null) {
                    showToast("You start feeling unwell...", 0xFFF59E0B)
                }
                illnessState.tick(simDt, cddaSurvival, isColdAndWet, isResting = !movingNow && input.isSneaking)
                mentalState.tick(simDt, cddaSurvival, wildHygieneHandler.stimulantState.withdrawalSeverity)
                if (mentalState.shouldSpawnHallucination(simDt, rng)) {
                    zombieAndStealthSystem.spawnHallucinationPhantom()
                    hallucinationAlpha = maxOf(hallucinationAlpha, 0.45f)
                }
                if (hallucinationAlpha > 0f) {
                    hallucinationAlpha = (hallucinationAlpha - simDt * 0.25f).coerceAtLeast(0f)
                }
                if (cddaSurvival.isVitalDead ||
                    kotlin.math.abs(cddaSurvival.overallHealthRatio() - limbRatioBeforeTick) > 1e-5f
                ) {
                    syncScalarHealthFromLimbs()
                }
                if (cddaSurvival.isVitalDead) {
                    physicsSystem.handleCddaPlayerDeath()
                }
                val bTick = cddaBionics.tick(simDt, isMoving = movingNow)
                if (bTick.drainedOut.isNotEmpty()) {
                    showToast("CBM power depleted: ${bTick.drainedOut.first().label} offline", 0xFFF59E0B)
                }
                if (bTick.adrenalineExpired) {
                    refreshCddaMovementStats()
                }
                val motionPositions = buildList {
                    add(Triple(playerX, playerY, playerZ))
                    for (z in zombieAndStealthSystem.zombies) {
                        add(Triple(z.x, z.y, z.z))
                    }
                }
                val gridReport = cddaPowerGrid.tick(simDt, dayTime, weatherState.solarMultiplier(), motionPositions)
                for ((coord, rad) in gridReport.activeGeneratorNoiseCoords) {
                    zombieAndStealthSystem.emitNoise(coord.x + 0.5f, coord.y + 0.5f, coord.z + 0.5f, rad)
                }
                wave1Handler.tickPhysicalFluids(simDt)
                livestockHandler.tick(simDt, movingNow = movingNow, sprintingNow = input.isSprinting)
                homesteadCraftsHandler.advanceTime(simDt)
                updateCddaFlashlightBattery(simDt)
                idleStatsRefreshAccum += simDt
                if (idleStatsRefreshAccum >= 0.5f) {
                    idleStatsRefreshAccum = 0f
                    refreshCddaMovementStats()
                    syncWorklightLighting()
                }
                zombieAndStealthSystem.update(simDt)
            } else {
                flashlightDrainAccum = 0f
                idleStatsRefreshAccum = 0f
                physicsSystem.updateHungerRegen(simDt)
            }
        }
        if (worldMode == WorldMode.TIME_FREEZE_DEBUG && world.isStreaming) {
            updateCddaExploration(async = true)
        }

        if (saveDirty && hasExistingSave) {
            autoSaveTimer += realDt
            if (autoSaveTimer >= 4.0f) {
                autoSaveTimer = 0f
                saveDirty = false
                emitSaveSnapshot()
            }
        }

        hudAccum += realDt
        if (hudAccum >= 0.05f) {
            hudAccum = 0f
            pushHudSnapshot()
        }
    }

    private fun drainCommands() {
        while (true) {
            val cmd = commands.queue.poll() ?: break
            when (cmd) {
                is GameCommand.LoadWorld -> applyLoadedWorld(cmd.payload)
                GameCommand.StartPlaying -> {
                    input.inTitleDiorama = false
                    input.simPaused = false
                    hasExistingSave = true
                    pushHudSnapshot()
                }
                GameCommand.ReturnToTitle -> {
                    input.inTitleDiorama = true
                    input.simPaused = true
                    input.clearActions()
                    emitSaveSnapshot()
                    pushHudSnapshot()
                }
                is GameCommand.NewWorld -> {
                    if (hasExistingSave) {
                        saveDirty = false
                        emitSaveSnapshot()
                    }
                    initNewWorld(
                        mode = cmd.mode,
                        saveNow = true,
                        slotId = cmd.slotId,
                        worldName = cmd.worldName,
                        worldSeed = cmd.worldSeed,
                        characterBuild = cmd.characterBuild,
                    )
                    when (cmd.mode) {
                        WorldMode.CLASSIC -> showToast(
                            R.string.toast_new_world_classic,
                            0xFF34D399,
                            fallback = "CLASSIC One Block: Sneak & expand!",
                        )
                        WorldMode.TRADITIONAL -> showToast(
                            R.string.toast_new_world_traditional,
                            0xFF2DD4BF,
                            world.worldSeed,
                            fallback = "Traditional world ready! Seed ${world.worldSeed}",
                        )
                        WorldMode.FORGIVING -> showToast(
                            R.string.toast_new_world_forgiving,
                            0xFF34D399,
                            fallback = "Forgiving Skyblock ready!",
                        )
                        WorldMode.TIME_FREEZE_DEBUG -> showToast(
                            R.string.toast_new_world_time_freeze,
                            0xFF38BDF8,
                            fallback = "Time Freeze Debug: move or hold WAIT to flow time!",
                        )
                    }
                }
                is GameCommand.SelectHotbar -> {
                    progressionAndLootSystem.handleSelectHotbar(cmd.index)
                }
                GameCommand.ToggleCamera -> {
                    cameraMode = if (cameraMode == CameraMode.FIRST_PERSON) CameraMode.THIRD_PERSON else CameraMode.FIRST_PERSON
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.ToggleSneak -> {
                    if (input.isSneaking) {
                        if (canStandUp(playerX, playerY, playerZ)) {
                            input.isSneaking = false
                        } else {
                            showToast(
                                R.string.toast_low_ceiling,
                                0xFFFBBF24,
                                fallback = "Low ceiling — stay crouched",
                            )
                        }
                    } else {
                        input.isSneaking = true
                        input.isRunning = false
                        input.isSprinting = false
                    }
                    pushHudSnapshot()
                }
                is GameCommand.SetSneak -> {
                    if (cmd.sneaking) {
                        input.isSneaking = true
                        input.isRunning = false
                        input.isSprinting = false
                    } else if (canStandUp(playerX, playerY, playerZ)) {
                        input.isSneaking = false
                    }
                    pushHudSnapshot()
                }
                GameCommand.ToggleRun -> {
                    if (input.isRunning) {
                        input.isRunning = false
                    } else if (!input.isSneaking || canStandUp(playerX, playerY, playerZ)) {
                        input.isSneaking = false
                        input.isSprinting = false
                        input.isRunning = true
                    } else {
                        showToast(
                            R.string.toast_low_ceiling,
                            0xFFFBBF24,
                            fallback = "Low ceiling — stay crouched",
                        )
                    }
                    pushHudSnapshot()
                }
                is GameCommand.SetRun -> {
                    if (cmd.running) {
                        if (!input.isSneaking || canStandUp(playerX, playerY, playerZ)) {
                            input.isSneaking = false
                            input.isSprinting = false
                            input.isRunning = true
                        }
                    } else {
                        input.isRunning = false
                    }
                    pushHudSnapshot()
                }
                GameCommand.ToggleSprint -> {
                    if (input.isSprinting) {
                        input.isSprinting = false
                    } else if (!input.isSneaking || canStandUp(playerX, playerY, playerZ)) {
                        input.isSneaking = false
                        input.isRunning = false
                        input.isSprinting = true
                    } else {
                        showToast(
                            R.string.toast_low_ceiling,
                            0xFFFBBF24,
                            fallback = "Low ceiling — stay crouched",
                        )
                    }
                    pushHudSnapshot()
                }
                is GameCommand.SetSprint -> {
                    if (cmd.sprinting) {
                        if (!input.isSneaking || canStandUp(playerX, playerY, playerZ)) {
                            input.isSneaking = false
                            input.isRunning = false
                            input.isSprinting = true
                        }
                    } else {
                        input.isSprinting = false
                    }
                    pushHudSnapshot()
                }
                GameCommand.TriggerContextAction -> worldInteractionSystem.handleContextAction()
                GameCommand.TriggerSecondaryContextAction -> worldInteractionSystem.handleSecondaryContextAction()
                is GameCommand.Craft -> progressionAndLootSystem.handleCraft(cmd.recipeId, cmd.station)
                GameCommand.CancelCraft -> progressionAndLootSystem.handleCancelCraft()
                is GameCommand.EnchantHeldTool -> handleEnchantHeldTool(cmd.enchant)
                GameCommand.RollEnchantHeldTool -> handleRollEnchantHeldTool()
                is GameCommand.StartSmelt -> handleStartSmelt(cmd.recipeId)
                is GameCommand.SummonBoss -> if (worldMode != WorldMode.TIME_FREEZE_DEBUG) combatAndAiSystem.handleSummonBoss(cmd.bossId)
                GameCommand.SocketEnderEye -> if (worldMode != WorldMode.TIME_FREEZE_DEBUG) worldInteractionSystem.handleSocketEnderEye()
                GameCommand.EnterEndPortal -> if (worldMode != WorldMode.TIME_FREEZE_DEBUG) handleEnterEndPortal()
                GameCommand.DismissVictory -> {
                    showVictoryBanner = false
                    pushHudSnapshot()
                }
                is GameCommand.EquipOrUseSlot -> progressionAndLootSystem.handleEquipOrUseSlot(cmd.slotIndex)
                is GameCommand.DropSlot -> progressionAndLootSystem.handleDropSlot(cmd.slotIndex, cmd.count)
                is GameCommand.DiscardSlot -> handleDiscardSlot(cmd.slotIndex)
                is GameCommand.UnequipSlot -> progressionAndLootSystem.handleUnequipSlot(cmd.armorSlotIndex)
                is GameCommand.SortPack -> progressionAndLootSystem.handleSortPack(cmd.mode)
                is GameCommand.PickupGroundDrop -> progressionAndLootSystem.handlePickupGroundDrop(cmd.dropId)
                GameCommand.PickupAllGroundDrops -> progressionAndLootSystem.handlePickupAllGroundDrops()
                is GameCommand.UnloadSlot -> progressionAndLootSystem.handleUnloadSlot(cmd.slotIndex)
                is GameCommand.ReloadSlot -> progressionAndLootSystem.handleReloadSlot(cmd.slotIndex)
                is GameCommand.SwapSlots -> {
                    progressionAndLootSystem.handleSwapSlots(cmd.from, cmd.to)
                }
                is GameCommand.UpdateSettings -> {
                    lookSensitivity = cmd.lookSensitivity.coerceIn(0.08f, 0.7f)
                    fov = cmd.fov.coerceIn(55f, 95f)
                    viewDistanceChunks = cmd.viewDistanceChunks.coerceIn(2, 10)
                    soundEnabled = cmd.soundEnabled
                    audio.enabled = cmd.soundEnabled
                    showFps = cmd.showFps
                    autoJump = cmd.autoJump
                    if (world.isStreaming) {
                        updateCddaExploration(async = true)
                    }
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.RequestSaveFlush -> {
                    saveDirty = false
                    emitSaveSnapshot()
                }
                is GameCommand.ChestTransferSlot -> redstoneAndUtilitySystem.handleChestTransferSlot(cmd.fromChest, cmd.slotIndex)
                is GameCommand.ChestSwapSlots -> redstoneAndUtilitySystem.handleChestSwapSlots(cmd.chestSlotIndex, cmd.packSlotIndex)
                GameCommand.ChestDepositMatching -> redstoneAndUtilitySystem.handleChestDepositMatching()
                GameCommand.ChestTakeAll -> redstoneAndUtilitySystem.handleChestTakeAll()
                is GameCommand.UpdateSignText -> redstoneAndUtilitySystem.updateSignText(cmd.packedCoord, cmd.text)
                GameCommand.CloseInteractiveModal -> {
                    activeChestCoord = null
                    activeSignCoord = null
                    pushHudSnapshot()
                }
                GameCommand.CycleCompassTarget -> redstoneAndUtilitySystem.cycleCompassTarget()
                is GameCommand.ApplyMedicalTreatment -> applyCddaMedicalItem(cmd.itemId, cmd.targetLimb)
                is GameCommand.DrinkHydration -> applyCddaHydrationItem(cmd.itemId)
                is GameCommand.RestOrSleep -> handleRestOrSleep(cmd.hours)
                is GameCommand.CycleFireMode -> cycleFirearmFireMode(cmd.slotIndex)
                is GameCommand.CycleAmmoVariant -> cycleFirearmAmmoVariant(cmd.slotIndex)
                GameCommand.ToggleEarplugs -> toggleEarplugs()
                GameCommand.PulpNearbyCorpse -> {
                    val corpse = zombieAndStealthSystem.findNearbyUnpulpedCorpse()
                    if (corpse != null) {
                        progressionAndLootSystem.startPulpCorpse(corpse)
                    } else {
                        showToast("No unpulped corpse nearby", 0xFFF59E0B)
                    }
                }
                GameCommand.StowHeldItem -> {
                    progressionAndLootSystem.handleStowHeldItem()
                }
                is GameCommand.EnterBlueprintPlacement -> furnitureSystem.enterPlacement(cmd.blueprintId)
                GameCommand.RotateBlueprintPlacement -> furnitureSystem.rotatePlacement()
                GameCommand.ExitBlueprintPlacement -> furnitureSystem.exitPlacement()
                GameCommand.PlaceGhostBlueprint -> furnitureSystem.placeGhostBlueprint()
                is GameCommand.ClearGhostBlueprint -> furnitureSystem.clearGhostBlueprint(cmd.x, cmd.y, cmd.z)
                is GameCommand.BuildGhostBlueprint -> furnitureSystem.startBuildGhost(cmd.x, cmd.y, cmd.z)
                is GameCommand.DeconstructFurniture -> furnitureSystem.startDeconstructFurniture(cmd.x, cmd.y, cmd.z)
                is GameCommand.DragFurniture -> furnitureSystem.startDragFurniture(cmd.x, cmd.y, cmd.z)
                is GameCommand.ToggleDoorLatch -> furnitureSystem.toggleDoorLatch(cmd.x, cmd.y, cmd.z)
                is GameCommand.SetOvermapWaypoint -> {
                    overmapState.setWaypoint(cmd.omX, cmd.omZ, cmd.zTier, cmd.label)
                    saveDirty = true
                    audio.playLeverClick()
                    showToast("Waypoint set: ${overmapState.activeWaypoint?.label}", 0xFF38BDF8)
                    pushHudSnapshot()
                }
                GameCommand.ClearOvermapWaypoint -> {
                    overmapState.clearWaypoint()
                    saveDirty = true
                    audio.playLeverClick()
                    showToast("Waypoint cleared", 0xFF94A3B8)
                    pushHudSnapshot()
                }
                is GameCommand.ReadBook -> progressionAndLootSystem.startReadBook(cmd.slotIndex)
                is GameCommand.ClearFirearmJam -> progressionAndLootSystem.startClearJam(
                    if (cmd.slotIndex >= 0) cmd.slotIndex else selectedHotbarIndex,
                )
                is GameCommand.CleanFirearm -> progressionAndLootSystem.startCleanFirearm(cmd.kitSlotIndex)
                GameCommand.BreakFreeFromGrab -> zombieAndStealthSystem.tryBreakFreeFromGrab()
                GameCommand.TogglePeek -> furnitureSystem.togglePeek()
                is GameCommand.RepairGarment -> progressionAndLootSystem.startRepairGarment(cmd.slotIndex)
                is GameCommand.ReinforceGarment -> progressionAndLootSystem.startReinforceGarment(cmd.slotIndex)
                is GameCommand.InstallBionic -> tier3BHandler.handleInstallBionic(cmd.slotIndex)
                is GameCommand.ToggleBionic -> tier3BHandler.handleToggleBionic(cmd.bionic)
                is GameCommand.ActivateBionic -> tier3BHandler.handleActivateBionic(cmd.bionic)
                is GameCommand.UninstallBionic -> tier3BHandler.handleUninstallBionic(cmd.bionic)
                is GameCommand.InjectMutagenItem -> tier3BHandler.handleInjectMutagenItem(cmd.slotIndex)
                is GameCommand.AttemptDisarmTrap -> {
                    if (worldMode == WorldMode.TIME_FREEZE_DEBUG && world.inBounds(cmd.x, cmd.y, cmd.z)) {
                        if (!isBlockWithinCloseReach(cmd.x, cmd.y, cmd.z)) {
                            notifyTooFarToInteract("Move closer to disarm trap")
                        } else {
                            val bid = world.getBlock(cmd.x, cmd.y, cmd.z)
                            if (BlockId.isCddaTrap(bid)) {
                                progressionAndLootSystem.startLockAction(cmd.x, cmd.y, cmd.z, bid)
                            }
                        }
                    }
                }
                is GameCommand.DisarmOrResetTrap -> tier3BHandler.handleDisarmOrResetTrap(cmd.x, cmd.y, cmd.z, cmd.reset)
                is GameCommand.TogglePowerNode -> {
                    if (worldMode == WorldMode.TIME_FREEZE_DEBUG && !isBlockWithinCloseReach(cmd.x, cmd.y, cmd.z)) {
                        notifyTooFarToInteract("Move closer to operate power unit")
                    } else {
                        val on = cddaPowerGrid.toggleEnabled(cmd.x, cmd.y, cmd.z)
                        if (on != null) {
                            syncWorklightLighting()
                            audio.playLeverClick()
                            showToast(if (on) "Power unit switched ON" else "Power unit switched OFF", if (on) 0xFF22D3EE else 0xFF94A3B8)
                            saveDirty = true
                            pushHudSnapshot()
                        }
                    }
                }
                is GameCommand.RefuelPowerGenerator -> tier3BHandler.handleRefuelGenerator(cmd.x, cmd.y, cmd.z)
                is GameCommand.ChargeFromStation -> tier3BHandler.handleChargeFromStation(cmd.x, cmd.y, cmd.z)
                GameCommand.DismissPowerInspector -> {
                    inspectedPowerNodeCoord = null
                    pushHudSnapshot()
                }
                is GameCommand.InteractRainFunnel -> handleInteractRainFunnel(cmd.x, cmd.y, cmd.z)
                is GameCommand.InteractSmokingRack -> handleInteractSmokingRack(cmd.x, cmd.y, cmd.z, cmd.retrieve)
                is GameCommand.DrinkFromJerrycan -> handleDrinkFromJerrycan(cmd.slotIndex)
                is GameCommand.AddOvermapNote -> {
                    overmapState.addNote(
                        omX = cmd.omX,
                        omZ = cmd.omZ,
                        zTier = cmd.zTier,
                        label = cmd.label,
                        accentHex = cmd.accentHex,
                        presetCode = cmd.presetCode,
                        isCleared = cmd.isCleared,
                    )
                    saveDirty = true
                    audio.playPickup()
                    showToast("Note saved at (${cmd.omX}, ${cmd.omZ})", cmd.accentHex)
                    pushHudSnapshot()
                }
                is GameCommand.ToggleOvermapCleared -> {
                    val nowCleared = overmapState.toggleCleared(cmd.omX, cmd.omZ, cmd.zTier)
                    saveDirty = true
                    audio.playLeverClick()
                    showToast(
                        if (nowCleared) "Sector marked CLEARED" else "Cleared mark removed",
                        if (nowCleared) 0xFF34D399 else 0xFF94A3B8,
                    )
                    pushHudSnapshot()
                }
                is GameCommand.RemoveOvermapNote -> {
                    if (overmapState.removeNote(cmd.omX, cmd.omZ, cmd.zTier)) {
                        saveDirty = true
                        audio.playLeverClick()
                        showToast("Sector note removed", 0xFF94A3B8)
                        pushHudSnapshot()
                    }
                }
                GameCommand.CycleBowAmmo -> {
                    val held = slots[selectedHotbarIndex]
                    val isCrossbow = held.itemId == ItemId.COMPOUND_CROSSBOW
                    selectedBowAmmo = com.example.game.core.BowAmmoType.nextAvailable(slots, selectedBowAmmo, isCrossbow)
                    audio.playLeverClick()
                    showToast("Ammo: ${selectedBowAmmo.label}", selectedBowAmmo.accentHex)
                    pushHudSnapshot()
                }
                GameCommand.BeginThrowAim -> {
                    val held = slots[selectedHotbarIndex]
                    if (com.example.game.core.CddaBallisticsAndThrowing.isThrowable(held.itemId) && held.count > 0) {
                        isAimingThrow = true
                        updateThrowPreviewIfAiming()
                        pushHudSnapshot()
                    }
                }
                GameCommand.CancelThrowAim -> {
                    isAimingThrow = false
                    throwPreviewArc = null
                    pushHudSnapshot()
                }
                GameCommand.ReleaseThrowAim -> {
                    val wasAiming = isAimingThrow
                    isAimingThrow = false
                    throwPreviewArc = null
                    if (wasAiming) {
                        val (lx, ly, lz) = getLookDirection()
                        val eyeY = playerY + if (input.isSneaking) CROUCH_EYE_OFFSET else STAND_EYE_OFFSET
                        handlePlaceOrUse(playerX, eyeY, playerZ, lx, ly, lz, null)
                    }
                    pushHudSnapshot()
                }
                GameCommand.PickupNearestLodgedProjectile -> {
                    if (pickupNearestLodgedProjectile()) {
                        pushHudSnapshot()
                    }
                }
                GameCommand.CloseMetalwork -> {
                    activeMetalworkCoord = null
                    pushHudSnapshot()
                }
                is GameCommand.LoadKilnLog -> {
                    if (cddaMetalwork.loadLogIntoKiln(cmd.x, cmd.y, cmd.z, slots)) {
                        audio.playLeverClick()
                        showToast("Loaded wood into Charcoal Kiln.", 0xFFF59E0B)
                        saveDirty = true
                    } else {
                        showToast("Need wood logs (or kiln is full).", 0xFF94A3B8)
                    }
                    pushHudSnapshot()
                }
                is GameCommand.CollectKilnCharcoal -> {
                    val got = cddaMetalwork.collectKilnCharcoal(cmd.x, cmd.y, cmd.z, slots)
                    if (got > 0) {
                        audio.playPickup()
                        showToast("Collected +${got} Hardwood Charcoal.", 0xFF34D399)
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                is GameCommand.CraftForgeRecipe -> {
                    val st = cddaMetalwork.stationAt(cmd.x, cmd.y, cmd.z)
                    val rec = com.example.game.core.CddaMetalworkSystem.FORGE_RECIPES.firstOrNull { it.id == cmd.recipeId }
                    if (st != null && rec != null) {
                        val blocked = cddaMetalwork.canCraftForgeRecipe(rec, st, slots)
                        if (blocked != null) {
                            showToast(blocked, 0xFFF59E0B)
                        } else if (cddaMetalwork.craftForgeRecipe(rec, st, slots)) {
                            audio.playHit(com.example.game.core.SoundKind.STONE)
                            spawnBlockParticles(st.x + 0.5f, st.y + 0.95f, st.z + 0.5f, TileId.SWATCH_FIRE, 10, 1.0f)
                            adjustSkillXp(com.example.game.core.SkillId.FABRICATION, rec.fabricationXp, announce = false)
                            showToast("Forged ${rec.label}!", 0xFF34D399)
                            wildHygieneHandler.log(com.example.game.core.TacticalLogCategory.SURVIVAL, "Forged ${rec.label}", 0xFFFB923C)
                            saveDirty = true
                        }
                    }
                    pushHudSnapshot()
                }
                is GameCommand.ReinforceAtAnvil -> {
                    val st = cddaMetalwork.stationAt(cmd.x, cmd.y, cmd.z)
                    if (st != null) {
                        val err = cddaMetalwork.reinforceGarmentAtAnvil(st, cmd.slotIndex, slots)
                        if (err != null) {
                            showToast(err, 0xFFF59E0B)
                        } else {
                            audio.playHit(com.example.game.core.SoundKind.STONE)
                            spawnBlockParticles(st.x + 0.5f, st.y + 0.95f, st.z + 0.5f, TileId.GOLD_BLOCK, 12, 1.0f)
                            showToast("Reinforced gear (++ plated)!", 0xFF34D399)
                            refreshCddaMovementStats()
                            saveDirty = true
                        }
                    }
                    pushHudSnapshot()
                }
                is GameCommand.DisassembleSlot -> tier5Handler.startDisassembleSlot(cmd.slotIndex)
                is GameCommand.RepairToolSlot -> tier5Handler.startRepairToolSlot(cmd.slotIndex)
                is GameCommand.CraftBatch -> tier5Handler.handleCraftBatch(cmd.recipeId, cmd.station, cmd.count)
                GameCommand.CancelCraftQueue -> tier5Handler.handleCancelCraftQueue()
                GameCommand.PauseActiveCraft -> progressionAndLootSystem.handlePauseActiveCraft()
                GameCommand.ResumePausedCraft -> progressionAndLootSystem.handleResumePausedCraft()
                GameCommand.DiscardPausedCraft -> progressionAndLootSystem.handleDiscardPausedCraft()
                is GameCommand.AutoQueueSubCrafts -> tier5Handler.handleAutoQueueSubCrafts(cmd.recipeId, cmd.station)
                is GameCommand.FieldDressCorpse -> tier5Handler.startFieldDressCorpse(cmd.corpseId)
                is GameCommand.ButcherCorpse -> tier5Handler.startButcherCorpse(cmd.corpseId, cmd.onRack)
                is GameCommand.DissectZombieCorpse -> tier5Handler.startDissectZombieCorpse(cmd.corpseId)
                is GameCommand.InteractButcherRack -> tier5Handler.handleInteractButcherRack(cmd.x, cmd.y, cmd.z, cmd.hangNearest)
                is GameCommand.ToggleDragCorpse -> tier5Handler.handleToggleDragCorpse(cmd.corpseId)
                is GameCommand.HangCorpseOnTree -> tier5Handler.handleHangCorpseOnTree(cmd.corpseId)
                GameCommand.ScoopNaturalWater -> tier5Handler.scoopNaturalWater()
                is GameCommand.DecantFluid -> tier5Handler.decantFluid(cmd.fromSlot, cmd.toSlot)
                is GameCommand.DrinkLiquidSlot -> tier5Handler.drinkLiquidSlot(cmd.slotIndex)
                is GameCommand.InteractHeatStation -> tier5Handler.handleInteractHeatStation(cmd.x, cmd.y, cmd.z, cmd.recipeKind, cmd.collect)
                GameCommand.GatherNearbyBrass -> tier5Handler.gatherNearbyBrass()
                is GameCommand.CleanBloodDecal -> tier5Handler.cleanBloodDecal(cmd.decalId)
                is GameCommand.DrawWaterFixture -> tier5Handler.drawWaterFixture(cmd.x, cmd.y, cmd.z)
                is GameCommand.SiphonFuelFixture -> tier5Handler.siphonFuelFixture(cmd.x, cmd.y, cmd.z)
                is GameCommand.RefuelFuelBarrel -> tier5Handler.refuelFuelBarrel(cmd.x, cmd.y, cmd.z)
                is GameCommand.SiphonGeneratorFuel -> tier5Handler.siphonGeneratorFuel(cmd.x, cmd.y, cmd.z)
                GameCommand.ToggleLadderGrip -> handleToggleLadderGrip()
                is GameCommand.ClimbFence -> progressionAndLootSystem.startClimbFence(cmd.x, cmd.y, cmd.z)
                is GameCommand.OpenTerminal -> terminalHandler.openTerminal(cmd.x, cmd.y, cmd.z)
                GameCommand.DropBackpack -> roomClearingHandler.dropWornBackpack()
                is GameCommand.RetrieveDroppedPack -> {
                    val targetId = if (cmd.packId > 0) cmd.packId else (roomClearingHandler.findNearestDroppedPack(2.6f)?.id ?: -1)
                    if (targetId > 0) roomClearingHandler.retrieveDroppedPack(targetId)
                }
                GameCommand.QuickDrawHolster -> roomClearingHandler.quickDrawHolster()
                GameCommand.QuickDrawSheath -> roomClearingHandler.quickDrawSheath()
                is GameCommand.UnequipQuickDrawRig -> roomClearingHandler.unequipQuickDrawWearable(cmd.isHolster)
                GameCommand.PerformShove -> roomClearingHandler.performShove()
                is GameCommand.SetBlocking -> roomClearingHandler.setBlocking(cmd.active)
                GameCommand.ToggleBlock -> roomClearingHandler.setBlocking(!isBlocking)
                is GameCommand.ExecuteTerminalAction -> terminalHandler.executeAction(cmd.x, cmd.y, cmd.z, cmd.action)
                GameCommand.DismissTerminal -> terminalHandler.dismissTerminal()
                is GameCommand.UseRepairKitOnSlot -> CddaFieldUtilities.useRepairKitOnSlot(this, cmd.kitSlotIndex, cmd.targetSlotIndex)
                is GameCommand.UseSewingKitChoice -> CddaFieldUtilities.useSewingKitChoice(
                    this,
                    cmd.kitSlotIndex,
                    cmd.choice,
                    cmd.targetGarmentSlotIndex,
                )
                is GameCommand.CyclePowerNodeMode -> {
                    val updated = cddaPowerGrid.cycleSensorMode(cmd.x, cmd.y, cmd.z)
                    if (updated != null) {
                        syncWorklightLighting()
                        audio.playLeverClick()
                        val modeLabel = com.example.game.core.PowerControlModes.labelFor(updated.kind, updated.sensorMode, updated.sensorParam)
                        showToast("${updated.kind.label}: $modeLabel", 0xFF22D3EE)
                        saveDirty = true
                        pushHudSnapshot()
                    }
                }
                is GameCommand.CyclePowerNodeParam -> {
                    val updated = cddaPowerGrid.cycleSensorParam(cmd.x, cmd.y, cmd.z)
                    if (updated != null) {
                        audio.playLeverClick()
                        showToast("${updated.kind.label}: ${updated.sensorParam}s", 0xFF22D3EE)
                        saveDirty = true
                        pushHudSnapshot()
                    }
                }
                is GameCommand.PourFluidToGround -> wave1Handler.pourFluidToGround(cmd.slotIndex)
                GameCommand.ScoopFluidFromGround -> wave1Handler.scoopFluidFromGround()
                GameCommand.MopFluidTile -> wave1Handler.mopFluidTile()
                is GameCommand.LinkPowerCable -> wave1Handler.linkPowerCable(cmd.x, cmd.y, cmd.z)
                is GameCommand.CutPowerCables -> wave1Handler.cutPowerCables(cmd.x, cmd.y, cmd.z)
                is GameCommand.UsePowerAppliance -> wave1Handler.usePowerAppliance(cmd.x, cmd.y, cmd.z)
                is GameCommand.ReloadTrap -> tier3BHandler.handleReloadTrap(cmd.x, cmd.y, cmd.z)
                is GameCommand.InspectLivestock -> livestockHandler.inspectLivestock(cmd.livestockId)
                GameCommand.DismissLivestockCard -> livestockHandler.dismissCard()
                is GameCommand.FeedLivestock -> livestockHandler.feedLivestock(cmd.livestockId)
                is GameCommand.ToggleTetherLivestock -> livestockHandler.toggleTether(cmd.livestockId)
                is GameCommand.CollectLivestockProduct -> livestockHandler.collectProduct(cmd.livestockId)
                is GameCommand.BreedLivestock -> livestockHandler.breedLivestock(cmd.livestockId)
                is GameCommand.EquipHorseGear -> livestockHandler.equipHorseGear(cmd.livestockId, cmd.isSaddlebag)
                is GameCommand.ToggleMountHorse -> livestockHandler.toggleMount(cmd.livestockId)
                is GameCommand.TransferToSaddlebag -> livestockHandler.transferSaddlebag(cmd.horseId, cmd.slotIndex, cmd.toBag)
                is GameCommand.LoadTanningStation -> homesteadCraftsHandler.loadTanningStation(cmd.x, cmd.y, cmd.z, cmd.makeFurPelt)
                is GameCommand.CollectTanningStation -> homesteadCraftsHandler.collectTanningStation(cmd.x, cmd.y, cmd.z)
                is GameCommand.LoadPotteryKiln -> homesteadCraftsHandler.loadPotteryKiln(cmd.x, cmd.y, cmd.z)
                is GameCommand.FuelPotteryKiln -> homesteadCraftsHandler.fuelPotteryKiln(cmd.x, cmd.y, cmd.z)
                is GameCommand.CollectPotteryKiln -> homesteadCraftsHandler.collectPotteryKiln(cmd.x, cmd.y, cmd.z)
                is GameCommand.FertilizeCropPlot -> homesteadCraftsHandler.fertilizeCropPlot(cmd.x, cmd.y, cmd.z)
                is GameCommand.PlantExpandedCrop -> homesteadCraftsHandler.plantExpandedCrop(cmd.x, cmd.y, cmd.z)
                GameCommand.DigWetClay -> homesteadCraftsHandler.digWetClay()
                is GameCommand.AttachFirearmMod -> CddaFirearmModHandler.attachMod(this, cmd.firearmSlotIndex, cmd.modId)
                is GameCommand.DetachFirearmMod -> CddaFirearmModHandler.detachMod(this, cmd.firearmSlotIndex, cmd.modId)
                is GameCommand.SetAiming -> aimHazardHandler.setAiming(cmd.aiming)
                is GameCommand.ToggleGrabFurniture -> furnitureSystem.toggleGrabFurniture(cmd.x, cmd.y, cmd.z)
                GameCommand.ReleaseGrabbedFurniture -> furnitureSystem.releaseGrabbedFurniture(silent = false)
                is GameCommand.SelectMartialArtStyle -> aimHazardHandler.selectStyle(cmd.styleId)
                GameCommand.WipeBile -> aimHazardHandler.wipeBile()
                GameCommand.TakePrussianBlue -> aimHazardHandler.takePrussianBlue()
                GameCommand.TakePotassiumIodide -> aimHazardHandler.takePotassiumIodide()
                is GameCommand.PulpVicinityCorpse -> {
                    wildHygieneHandler.pulpVicinityCorpse(cmd.corpseId)
                    pushHudSnapshot()
                }
                is GameCommand.ButcherVicinityCorpse -> {
                    wildHygieneHandler.butcherVicinityCorpse(cmd.kind, cmd.corpseId)
                    pushHudSnapshot()
                }
                is GameCommand.WashFilthyGarment -> {
                    wildHygieneHandler.washFilthyGarment(cmd.slotIndex)
                    pushHudSnapshot()
                }
                is GameCommand.ConsumeStimulant -> {
                    wildHygieneHandler.consumeStimulant(cmd.itemId, cmd.slotIndex)
                    pushHudSnapshot()
                }
                is GameCommand.ApplyTourniquet -> {
                    applyCddaMedicalItem(com.example.game.core.ItemId.TOURNIQUET, cmd.zone)
                    refreshCddaMovementStats()
                    pushHudSnapshot()
                }
                is GameCommand.RemoveTourniquet -> {
                    val out = cddaSurvival.removeTourniquet(cmd.zone)
                    showToast(out.message, out.accentHex)
                    if (out.applied) {
                        audio.playPlace()
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                is GameCommand.ApplyHemostatic -> {
                    applyCddaMedicalItem(com.example.game.core.ItemId.HEMOSTATIC_POWDER, cmd.zone)
                    refreshCddaMovementStats()
                    pushHudSnapshot()
                }
                is GameCommand.CauterizeLimb -> {
                    val tool = com.example.game.core.CddaCauterizeRules.findToolLabel(slots, nearFire = isNearCampfire())
                    if (tool == null) {
                        showToast("Need a Welding Torch, or a knife near fire", 0xFFF59E0B)
                    } else {
                        val out = cddaSurvival.cauterizeLimb(cmd.zone, tool)
                        showToast(out.message, out.accentHex)
                        if (out.applied) {
                            if (out.healthCareXp > 0) adjustSkillXp(com.example.game.core.SkillId.HEALTH_CARE, out.healthCareXp, announce = false)
                            if (out.woundCareXp > 0) adjustProficiencyXp(com.example.game.core.ProficiencyId.WOUND_CARE, out.woundCareXp, announce = false)
                            syncScalarHealthFromLimbs()
                            audio.playHit(com.example.game.core.SoundKind.ORE)
                            saveDirty = true
                        }
                    }
                    pushHudSnapshot()
                }
                is GameCommand.FitGarment -> {
                    progressionAndLootSystem.startFitGarment(cmd.slotIndex)
                }
                GameCommand.ToggleDive -> {
                    if (inWaterNow) {
                        isDiving = !isDiving
                        audio.playHit(com.example.game.core.SoundKind.GRASS)
                        showToast(
                            if (isDiving) "Diving — breath limited, stealth boosted" else "Surfacing",
                            if (isDiving) 0xFF38BDF8 else 0xFF34D399,
                        )
                    } else {
                        isDiving = false
                    }
                    pushHudSnapshot()
                }
                is GameCommand.OpenContainer -> {
                    if (containerStore.getNode(cmd.containerId) != null) {
                        activeContainerId = cmd.containerId
                    }
                    pushHudSnapshot()
                }
                is GameCommand.OpenContainerSlot -> {
                    val slot = slots.getOrNull(cmd.slotIndex)
                    if (slot != null && !slot.isEmpty) {
                        val node = containerStore.ensureContainerForSlot(cmd.slotIndex, slot.itemId)
                        if (node != null) activeContainerId = node.containerId
                    }
                    pushHudSnapshot()
                }
                GameCommand.CloseContainer -> {
                    val cur = containerStore.getNode(activeContainerId)
                    activeContainerId = cur?.parentContainerId ?: 0
                    pushHudSnapshot()
                }
                is GameCommand.MoveSlotIntoContainer -> {
                    val slot = slots.getOrNull(cmd.slotIndex)
                    if (slot != null && !slot.isEmpty) {
                        val srcCid = containerStore.containerIdForSlot(cmd.slotIndex)
                        val res = containerStore.insertItem(
                            targetContainerId = cmd.targetContainerId,
                            itemId = slot.itemId,
                            count = slot.count,
                            durability = slot.durability,
                            childContainerId = srcCid,
                        )
                        when (res) {
                            is com.example.game.core.ContainerOpResult.Success -> {
                                slots[cmd.slotIndex] = InventorySlot()
                                showToast("Stored in container", 0xFF34D399)
                                audio.playPickup()
                                refreshCddaMovementStats()
                                saveDirty = true
                            }
                            is com.example.game.core.ContainerOpResult.Rejected -> {
                                showToast(res.reason, 0xFFF59E0B)
                            }
                        }
                    }
                    pushHudSnapshot()
                }
                is GameCommand.MoveContainerEntry -> {
                    when (val res = containerStore.moveBetweenContainers(cmd.sourceContainerId, cmd.entryIndex, cmd.targetContainerId)) {
                        is com.example.game.core.ContainerOpResult.Success -> {
                            showToast("Moved inside container", 0xFF34D399)
                            audio.playPickup()
                            refreshCddaMovementStats()
                            saveDirty = true
                        }
                        is com.example.game.core.ContainerOpResult.Rejected -> {
                            showToast(res.reason, 0xFFF59E0B)
                        }
                    }
                    pushHudSnapshot()
                }
                is GameCommand.RemoveContainerEntry -> {
                    val removed = containerStore.removeEntry(cmd.sourceContainerId, cmd.entryIndex)
                    if (removed != null) {
                        val added = InventoryOps.addItem(slots, removed.itemId, removed.count, durability = removed.durability)
                        if (added < removed.count) {
                            spawnLootDrop(playerX, playerY + 0.6f, playerZ, removed.itemId, removed.count - added)
                        }
                        if (removed.isNestedContainer && added > 0) {
                            val idx = slots.indexOfFirst { !it.isEmpty && it.itemId == removed.itemId }
                            if (idx >= 0) containerStore.syncWithInventory(slots)
                        }
                        showToast("Removed ${ItemRegistry.nameOf(removed.itemId)}", 0xFF38BDF8)
                        refreshCddaMovementStats()
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                is GameCommand.UnloadContainer -> {
                    val items = containerStore.unloadAll(cmd.containerId, includeNested = false)
                    var moved = 0
                    for (entry in items) {
                        val added = InventoryOps.addItem(slots, entry.itemId, entry.count, durability = entry.durability)
                        if (added < entry.count) {
                            spawnLootDrop(playerX, playerY + 0.6f, playerZ, entry.itemId, entry.count - added)
                        }
                        moved++
                    }
                    showToast(if (moved > 0) "Unloaded $moved stack(s)" else "Container empty", 0xFF38BDF8)
                    refreshCddaMovementStats()
                    saveDirty = true
                    pushHudSnapshot()
                }
                is GameCommand.UpdatePocketRules -> {
                    containerStore.updateRule(cmd.containerId, cmd.rule)
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.ToggleZoneEditMode -> {
                    zoneEditMode = !zoneEditMode
                    zonePendingCornerX = null
                    zonePendingCornerZ = null
                    showToast(
                        if (zoneEditMode) "Edit Zones ON — mark two corners" else "Edit Zones OFF",
                        if (zoneEditMode) 0xFF38BDF8 else 0xFF94A3B8,
                    )
                    pushHudSnapshot()
                }
                is GameCommand.SetZonePaintKind -> {
                    activeZonePaintKind = cmd.kind
                    pushHudSnapshot()
                }
                GameCommand.PaintZoneCornerHere -> {
                    val px = kotlin.math.floor(playerX).toInt()
                    val py = kotlin.math.floor(playerY).toInt()
                    val pz = kotlin.math.floor(playerZ).toInt()
                    val c1x = zonePendingCornerX
                    val c1z = zonePendingCornerZ
                    if (c1x == null || c1z == null) {
                        zonePendingCornerX = px
                        zonePendingCornerZ = pz
                        showToast("Corner 1 set at ($px, $pz) — move & tap again", 0xFF38BDF8)
                    } else {
                        val z = zoneManager.paintZone(activeZonePaintKind, c1x, c1z, px, pz, py)
                        zonePendingCornerX = null
                        zonePendingCornerZ = null
                        showToast("Painted ${z.kind.label} zone (${z.width}×${z.depth})", z.kind.accentHex)
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                is GameCommand.DeleteZone -> {
                    zoneManager.deleteZone(cmd.zoneId)
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.StartSortToZone -> {
                    progressionAndLootSystem.startSortToZone()
                }
                is GameCommand.UpdateAutoPickup -> {
                    autoPickupSettings = cmd.settings
                    saveDirty = true
                    pushHudSnapshot()
                }
                GameCommand.UseRescueInhaler -> {
                    val idx = slots.indexOfFirst { !it.isEmpty && it.itemId == com.example.game.core.ItemId.RESCUE_INHALER }
                    if (idx < 0) {
                        showToast("No Rescue Inhaler carried!", 0xFFEF4444)
                    } else {
                        val s = slots[idx]
                        slots[idx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                        traitGearState.useRescueInhaler()
                        audio.playPickup()
                        showToast("Inhaler used — airways clearing!", 0xFF34D399)
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                is GameCommand.EquipGlasses -> {
                    val preferredId = if (cmd.itemId > 0) cmd.itemId else -1
                    val idx = if (preferredId > 0) {
                        slots.indexOfFirst { !it.isEmpty && it.itemId == preferredId }
                    } else {
                        slots.indexOfFirst { !it.isEmpty && (it.itemId == com.example.game.core.ItemId.EYEGLASSES || it.itemId == com.example.game.core.ItemId.BIFOCALS) }
                    }
                    if (idx < 0) {
                        showToast("No corrective glasses in pack", 0xFFF59E0B)
                    } else {
                        val item = slots[idx].itemId
                        traitGearState.equipGlasses(item)
                        showToast("Equipped ${ItemRegistry.nameOf(item)}", 0xFF34D399)
                        refreshCddaMovementStats()
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                GameCommand.ToggleGlassesStrap -> {
                    if (!traitGearState.glassesStrapped) {
                        val strapIdx = slots.indexOfFirst { !it.isEmpty && it.itemId == com.example.game.core.ItemId.GLASSES_STRAP }
                        if (strapIdx < 0) {
                            showToast("Need a Glasses Strap", 0xFFF59E0B)
                        } else {
                            val s = slots[strapIdx]
                            slots[strapIdx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                            traitGearState.glassesStrapped = true
                            showToast("Glasses strapped securely!", 0xFF34D399)
                            saveDirty = true
                        }
                    } else {
                        traitGearState.glassesStrapped = false
                        showToast("Removed glasses strap", 0xFF94A3B8)
                        saveDirty = true
                    }
                    pushHudSnapshot()
                }
                GameCommand.DiagnoseIllness -> {
                    progressionAndLootSystem.startDiagnoseIllness()
                }
                is GameCommand.TreatIllness -> {
                    val idx = slots.indexOfFirst { !it.isEmpty && it.itemId == cmd.itemId }
                    if (idx < 0) {
                        showToast("Not carried: ${ItemRegistry.nameOf(cmd.itemId)}", 0xFFF59E0B)
                    } else {
                        val msg = illnessState.treatWith(cmd.itemId)
                        if (msg != null) {
                            val s = slots[idx]
                            slots[idx] = if (s.count <= 1) InventorySlot() else s.copy(count = s.count - 1)
                            if (cmd.itemId == com.example.game.core.ItemId.ANTIBIOTICS || cmd.itemId == com.example.game.core.ItemId.ANTISEPTIC_VIAL) {
                                cddaMetabolism.cureFoodPoisoning()
                                cddaMetabolism.cureParasites()
                            }
                            audio.playPickup()
                            showToast(msg, 0xFF34D399)
                            saveDirty = true
                        } else {
                            showToast("No active illness to treat", 0xFF94A3B8)
                        }
                    }
                    pushHudSnapshot()
                }
                is GameCommand.TriggerHallucinationCheck -> {
                    val hit = zombieAndStealthSystem.zombies.firstOrNull { z ->
                        z.isHallucination && kotlin.math.abs(z.x - cmd.x) < 2.2f && kotlin.math.abs(z.z - cmd.z) < 2.2f
                    }
                    if (hit != null) {
                        zombieAndStealthSystem.zombies.remove(hit)
                        showToast("It vanishes — a hallucination.", 0xFFA78BFA)
                    }
                    pushHudSnapshot()
                }
            }
        }
    }

    internal fun computeAmbientLightReading(): com.example.game.core.AmbientLightReading {
        val px = kotlin.math.floor(playerX).toInt()
        val py = kotlin.math.floor(playerY + 1.0f).toInt()
        val pz = kotlin.math.floor(playerZ).toInt()
        val sky = world.getSkyLightRaw(px, py, pz)
        val blk = maxOf(world.getBlockLightRaw(px, py, pz), world.getBlockLightRaw(px, (py - 1).coerceAtLeast(0), pz))
        val heldSlot = slots.getOrNull(selectedHotbarIndex) ?: InventorySlot()
        val heldWeaponLight = com.example.game.core.CddaFirearmMods.providesLight(heldSlot)
        val nearFlare = activeCampFlares.any { f ->
            val dx = f.x - playerX
            val dy = f.y - playerY
            val dz = f.z - playerZ
            dx * dx + dy * dy + dz * dz <= com.example.game.core.CddaAmbientLight.CAMP_FLARE_RADIUS * com.example.game.core.CddaAmbientLight.CAMP_FLARE_RADIUS
        }
        val bMods = cddaBionics.computeModifiers()
        val heldForLight = when {
            heldSlot.itemId == com.example.game.core.ItemId.FLASHLIGHT && !flashlightOn -> 0
            else -> heldSlot.itemId
        }
        return com.example.game.core.CddaAmbientLight.evaluate(
            skyLightRaw = sky,
            blockLightRaw = blk,
            dayTime = dayTime,
            weatherSkyDarken = weatherState.weather.skyDarken,
            heldItemId = heldForLight,
            heldWeaponHasLightMod = heldWeaponLight,
            hasActiveFlareNear = nearFlare,
            bionicFlashlightActive = bMods.headlightActive || cddaBionics.isActive(com.example.game.core.BionicId.FLASHLIGHT),
            bionicNightVisionActive = false,
            carriedLitGlowstick = activeCampFlares.isNotEmpty() && nearFlare,
        )
    }

    internal fun showToast(text: UiText, accentHex: Long) {
        currentToast = HudToast(toastIdCounter++, text, accentHex)
        toastTimer = 2.6f
    }

    internal fun showToast(@StringRes resId: Int, accentHex: Long, vararg args: Any, fallback: String = "") {
        showToast(UiText.Resource(resId, args.toList(), fallback), accentHex)
    }

    internal fun showToast(message: String, accentHex: Long) {
        showToast(UiText.Literal(message), accentHex)
    }

    internal fun recordTargetCreatureHud(state: com.example.game.core.TargetedCreatureHudState?) {
        recentTargetCreatureHud = state
        recentTargetCreatureTimer = if (state != null) 4.2f else 0f
    }

    // --- Thin facade forwarders preserving exact external, renderer, and test APIs ---

    fun initNewWorld(
        mode: WorldMode,
        saveNow: Boolean,
        slotId: String = WorldMetaData.DEFAULT_SLOT_ID,
        worldName: String = WorldMetaData.DEFAULT_WORLD_NAME,
        worldSeed: Long = 0L,
        characterBuild: com.example.game.core.CddaCharacterBuild? = null,
    ) = worldPersistenceSystem.initNewWorld(mode, saveNow, slotId, worldName, worldSeed, characterBuild)
    fun applyLoadedWorld(payload: WorldLoadPayload) = worldPersistenceSystem.applyLoadedWorld(payload)
    internal fun rebuildTrackedWorldBlocks() = worldPersistenceSystem.rebuildTrackedWorldBlocks()
    internal fun ensureSolidCoreBlock() = worldPersistenceSystem.ensureSolidCoreBlock()
    fun emitSaveSnapshot() = worldPersistenceSystem.emitSaveSnapshot()
    fun flushSaveNow() {
        saveDirty = false
        emitSaveSnapshot()
    }
    fun lodgeProjectile(itemId: Int, x: Float, y: Float, z: Float, vx: Float, vy: Float, vz: Float) {
        if (lodgedProjectiles.size >= 32) lodgedProjectiles.removeAt(0)
        val len = kotlin.math.sqrt(vx * vx + vy * vy + vz * vz).coerceAtLeast(0.01f)
        lodgedProjectiles.add(
            com.example.game.core.LodgedProjectile(
                id = nextLodgedId++,
                itemId = itemId,
                x = x,
                y = y,
                z = z,
                dirX = vx / len,
                dirY = vy / len,
                dirZ = vz / len,
            ),
        )
        saveDirty = true
    }

    fun nearestLodgedProjectile(maxDist: Float = 3.2f): com.example.game.core.LodgedProjectile? {
        var best: com.example.game.core.LodgedProjectile? = null
        var bestSq = maxDist * maxDist
        for (lp in lodgedProjectiles) {
            val dx = lp.x - playerX
            val dy = lp.y - (playerY + 0.8f)
            val dz = lp.z - playerZ
            val dSq = dx * dx + dy * dy + dz * dz
            if (dSq < bestSq) {
                bestSq = dSq
                best = lp
            }
        }
        return best
    }

    fun pickupNearestLodgedProjectile(): Boolean {
        val lp = nearestLodgedProjectile() ?: return false
        val added = addCddaItem(lp.itemId, 1)
        if (added <= 0) {
            showToast("No room to recover ${ItemRegistry.nameOf(lp.itemId)}.", 0xFFF59E0B)
            return false
        }
        lodgedProjectiles.remove(lp)
        audio.playPickup()
        showToast("Recovered ${ItemRegistry.nameOf(lp.itemId)}", 0xFF34D399)
        saveDirty = true
        return true
    }

    fun updateThrowPreviewIfAiming() {
        if (!isAimingThrow) {
            throwPreviewArc = null
            return
        }
        val held = slots[selectedHotbarIndex]
        val spec = com.example.game.core.CddaBallisticsAndThrowing.specFor(held.itemId)
        if (spec == null || held.count <= 0) {
            isAimingThrow = false
            throwPreviewArc = null
            return
        }
        val (dx, dy, dz) = getLookDirection()
        val eyeY = playerY + if (input.isSneaking) CROUCH_EYE_OFFSET else STAND_EYE_OFFSET
        throwPreviewArc = com.example.game.core.CddaBallisticsAndThrowing.sampleParabolicArc(
            spec = spec,
            originX = playerX,
            originY = eyeY,
            originZ = playerZ,
            dirX = dx,
            dirY = dy,
            dirZ = dz,
            isSolidBlock = { bx, by, bz -> world.inBounds(bx, by, bz) && BlockRegistry.isSolid(world.getBlock(bx, by, bz)) },
            hitsTargetNear = { px, py, pz ->
                zombieAndStealthSystem.zombies.any { z ->
                    val zx = px - z.x; val zy = py - (z.y + 0.9f); val zz = pz - z.z
                    zx * zx + zz * zz < 0.72f && kotlin.math.abs(zy) < 1.1f
                }
            },
        )
    }

    fun pushHudSnapshot() = worldPersistenceSystem.pushHudSnapshot()

    fun canStandUp(px: Float, py: Float, pz: Float): Boolean = physicsSystem.canStandUp(px, py, pz)
    fun getEyePosition(): Triple<Float, Float, Float> = physicsSystem.getEyePosition()
    fun getLookDirection(): Triple<Float, Float, Float> = physicsSystem.getLookDirection()
    internal fun updateCddaFlashlightBattery(simDt: Float) {
        if (!flashlightOn || simDt <= 0f) {
            if (!flashlightOn) flashlightDrainAccum = 0f
            return
        }
        val activeSlotIdx = when {
            slots[selectedHotbarIndex].itemId == com.example.game.core.ItemId.FLASHLIGHT &&
                slots[selectedHotbarIndex].durability > 0 -> selectedHotbarIndex
            else -> slots.indexOfFirst {
                it.itemId == com.example.game.core.ItemId.FLASHLIGHT && it.durability > 0
            }
        }
        if (activeSlotIdx !in slots.indices) {
            flashlightOn = false
            flashlightDrainAccum = 0f
            showToast("Flashlight battery depleted — reload in Pack!", 0xFFF59E0B)
            pushHudSnapshot()
            return
        }
        flashlightDrainAccum += simDt
        val secPerPercent = 1.8f
        if (flashlightDrainAccum < secPerPercent) return
        val drainUnits = (flashlightDrainAccum / secPerPercent).toInt()
        flashlightDrainAccum -= drainUnits * secPerPercent
        val slot = slots[activeSlotIdx]
        val nextCharge = (slot.durability - drainUnits).coerceAtLeast(0)
        slots[activeSlotIdx] = slot.copy(durability = nextCharge)
        saveDirty = true
        if (nextCharge <= 0) {
            flashlightOn = false
            flashlightDrainAccum = 0f
            audio.playLeverClick()
            showToast("Flashlight battery depleted — reload in Pack!", 0xFFF59E0B)
            pushHudSnapshot()
        }
    }

    internal fun isBlockSolidForMovement(x: Int, y: Int, z: Int): Boolean {
        val b = world.getBlock(x, y, z)
        if (!BlockRegistry.isSolid(b)) return false
        if (BlockId.isDoorBlock(b) && redstoneAndUtilitySystem.isDoorOpen(x, y, z)) {
            return false
        }
        if (b == BlockId.MANHOLE_HATCH && redstoneAndUtilitySystem.isManholeOpen(x, y, z)) {
            return false
        }
        return true
    }
    fun findNearestAltarCoord(px: Float = playerX, py: Float = playerY, pz: Float = playerZ): Triple<Int, Int, Int>? {
        var bestCoord: Triple<Int, Int, Int>? = null
        var bestDistSq = Float.POSITIVE_INFINITY
        for (packed in trackedAltars) {
            val ax = GrowthNode.unpackX(packed)
            val ay = GrowthNode.unpackY(packed)
            val az = GrowthNode.unpackZ(packed)
            val dx = (ax + 0.5f) - px
            val dy = (ay + 0.5f) - py
            val dz = (az + 0.5f) - pz
            val d2 = dx * dx + dy * dy + dz * dz
            if (d2 < bestDistSq) {
                bestDistSq = d2
                bestCoord = Triple(ax, ay, az)
            }
        }
        return bestCoord
    }

    internal fun clearStatusEffects() = physicsSystem.clearStatusEffects()
    internal fun updateStatusEffects(dt: Float) = physicsSystem.updateStatusEffects(dt)

    internal fun handleEnchantHeldTool(enchant: Int) = progressionAndLootSystem.handleEnchantHeldTool(enchant)
    internal fun handleRollEnchantHeldTool() = progressionAndLootSystem.handleRollEnchantHeldTool()
    internal fun handleStartSmelt(recipeId: String): Boolean = progressionAndLootSystem.handleStartSmelt(recipeId)
    internal fun updateFurnace(dt: Float) = progressionAndLootSystem.updateFurnace(dt)

    /** Refreshes block light at all placed furnaces whenever smelting starts or stops. */
    fun syncFurnaceLighting() {
        val lit = activeFurnaceRecipeId != null
        if (world.furnacesLit == lit) return
        val oldEm = com.example.game.core.VoxelLightProps.emissionFor(BlockId.FURNACE, furnaceLit = world.furnacesLit)
        val newEm = com.example.game.core.VoxelLightProps.emissionFor(BlockId.FURNACE, furnaceLit = lit)
        world.furnacesLit = lit
        for (packed in trackedFurnaces) {
            val fx = GrowthNode.unpackX(packed)
            val fy = GrowthNode.unpackY(packed)
            val fz = GrowthNode.unpackZ(packed)
            com.example.game.core.VoxelLightEngine.refreshSourceAt(world, fx, fy, fz, oldEm, newEm)
        }
    }

    /** Refreshes incremental block light at placed worklights whenever their cluster power state changes. */
    fun syncWorklightLighting() {
        val prev = world.litWorklightCoords
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) {
            if (prev.isNotEmpty()) {
                world.litWorklightCoords = emptySet()
                for (c in prev) {
                    com.example.game.core.VoxelLightEngine.refreshSourceAt(world, c.x, c.y, c.z, 15, 0)
                }
            }
            return
        }
        val solarMult = weatherState.solarMultiplier()
        val next = HashSet<com.example.game.core.ContainerCoord>()
        for (node in cddaPowerGrid.all()) {
            if (node.kind != com.example.game.core.PowerNodeKind.POWERED_WORKLIGHT) continue
            if (!node.enabled) continue
            if (!world.inBounds(node.x, node.y, node.z) || world.getBlock(node.x, node.y, node.z) != BlockId.POWERED_WORKLIGHT) continue
            val snap = cddaPowerGrid.clusterSnapshotFor(node.x, node.y, node.z, dayTime, solarMult)
            if (snap != null && snap.isPowered) {
                next.add(com.example.game.core.ContainerCoord(node.x, node.y, node.z))
            }
        }
        if (next == prev) return
        world.litWorklightCoords = next
        for (c in prev) {
            if (c !in next) {
                com.example.game.core.VoxelLightEngine.refreshSourceAt(world, c.x, c.y, c.z, 15, 0)
            }
        }
        for (c in next) {
            if (c !in prev) {
                com.example.game.core.VoxelLightEngine.refreshSourceAt(world, c.x, c.y, c.z, 0, 15)
            }
        }
    }
    internal fun addXp(amount: Int) = progressionAndLootSystem.addXp(amount)
    internal fun spawnLootDrop(
        x: Float,
        y: Float,
        z: Float,
        itemId: Int,
        count: Int,
        enchant: Int = com.example.game.core.ToolEnchant.NONE,
    ) = progressionAndLootSystem.spawnLootDrop(x, y, z, itemId, count, enchant)
    fun spawnBlockParticles(x: Float, y: Float, z: Float, tileId: Int, count: Int, emissive: Float) =
        progressionAndLootSystem.spawnBlockParticles(x, y, z, tileId, count, emissive)

    internal fun handlePlaceOrUse(
        ox: Float, oy: Float, oz: Float,
        dx: Float, dy: Float, dz: Float,
        hitOverride: RaycastHit?,
    ) = worldInteractionSystem.handlePlaceOrUse(ox, oy, oz, dx, dy, dz, hitOverride)
    internal fun tryDrinkMilkBucket(): Boolean = worldInteractionSystem.tryDrinkMilkBucket()
    internal fun handleEnterEndPortal() = worldInteractionSystem.handleEnterEndPortal()

    internal fun tryIgniteFire(fx: Int, fy: Int, fz: Int): Boolean = farmingAndFireSystem.tryIgniteFire(fx, fy, fz)
    internal fun tryTillSoil(bx: Int, by: Int, bz: Int): Boolean = farmingAndFireSystem.tryTillSoil(bx, by, bz)
    internal fun trampleFarmland(bx: Int, by: Int, bz: Int): Boolean = farmingAndFireSystem.trampleFarmland(bx, by, bz)
    internal fun revertFarmlandBelowIfSolid(x: Int, y: Int, z: Int, placedBlockId: Byte) =
        farmingAndFireSystem.revertFarmlandBelowIfSolid(x, y, z, placedBlockId)
    internal fun updateFarmland(dt: Float) = farmingAndFireSystem.updateFarmland(dt)
    internal fun updateFire(dt: Float) = farmingAndFireSystem.updateFire(dt)
    internal fun maxColumnHeight(blockId: Byte): Int = farmingAndFireSystem.maxColumnHeight(blockId)
    internal fun columnBounds(x: Int, y: Int, z: Int, blockId: Byte): Pair<Int, Int> =
        farmingAndFireSystem.columnBounds(x, y, z, blockId)
    internal fun canGrowPlantAt(x: Int, y: Int, z: Int): Boolean = farmingAndFireSystem.canGrowPlantAt(x, y, z)
    internal fun tryApplyBoneMeal(bx: Int, by: Int, bz: Int, roll: Float = rng.nextFloat()): Boolean =
        farmingAndFireSystem.tryApplyBoneMeal(bx, by, bz, roll)
    internal fun advanceGrowthOneStep(x: Int, y: Int, z: Int): Boolean =
        farmingAndFireSystem.advanceGrowthOneStep(x, y, z)
    internal fun updateGrowthNodes(dt: Float) = farmingAndFireSystem.updateGrowthNodes(dt)

    internal fun registerWaterSource(x: Int, y: Int, z: Int) = waterFlowSystem.registerWaterSource(x, y, z)
    internal fun registerLavaSource(x: Int, y: Int, z: Int) = waterFlowSystem.registerLavaSource(x, y, z)
    internal fun reconcileWaterFlow(allowResumeExpand: Boolean = false) =
        waterFlowSystem.reconcileWaterFlow(allowResumeExpand)
    internal fun updateWaterFlow(dt: Float) = waterFlowSystem.updateWaterFlow(dt)

    internal val scavengerItemsHandler = ScavengerItemsHandler(this)
    internal val blockDamageSystem = BlockDamageSystem(this)

    internal fun tryFireBow(ox: Float, oy: Float, oz: Float, dx: Float, dy: Float, dz: Float): Boolean =
        combatAndAiSystem.tryFireBow(ox, oy, oz, dx, dy, dz)
    internal fun updateProjectilesAndShockwaves(dt: Float) = combatAndAiSystem.updateProjectilesAndShockwaves(dt)

    internal fun flushDirtyStreamedColumns() {
        if (!world.isStreaming || onSaveStreamedColumns == null) return
        val dirtyCols = world.snapshotStreamedColumns().filter { it.needsSave }
        if (dirtyCols.isEmpty()) return
        val copies = dirtyCols.map { col ->
            com.example.game.core.StreamedColumn(col.cx, col.cz, world.chunksY).also { copy ->
                for (cy in 0 until world.chunksY) {
                    col.voxels[cy].copyInto(copy.voxels[cy])
                }
                copy.hasGenerated = true
                copy.needsSave = false
            }
        }
        for (col in dirtyCols) col.needsSave = false
        onSaveStreamedColumns.invoke(slotId, copies)
    }

    internal fun updateCddaExploration(async: Boolean = false) {
        val prevCount = world.streamedColumnCount()
        val pendingEvict = ArrayList<com.example.game.core.StreamedColumn>()
        val changed = if (async && world.isStreaming) {
            val yawRad = Math.toRadians(yaw.toDouble())
            val lookX = (-kotlin.math.sin(yawRad)).toFloat()
            val lookZ = (-kotlin.math.cos(yawRad)).toFloat()
            chunkStreamScheduler.tick(
                world = world,
                slotId = slotId,
                playerX = playerX,
                playerZ = playerZ,
                lookDirX = lookX,
                lookDirZ = lookZ,
                worldSeed = world.worldSeed,
                generatedChunks = cddaGeneratedChunks,
                radiusChunks = viewDistanceChunks,
                loadColumn = onLoadStreamedColumn,
                onEvictColumn = { _, _, col ->
                    if (col.needsSave && onSaveStreamedColumns != null) {
                        val copy = com.example.game.core.StreamedColumn(col.cx, col.cz, world.chunksY)
                        for (cy in 0 until world.chunksY) col.voxels[cy].copyInto(copy.voxels[cy])
                        col.needsSave = false
                        pendingEvict.add(copy)
                    }
                },
                onColumnGenerated = { cx, cz ->
                    zombieAndStealthSystem.populateChunkIfNeeded(cx, cz)
                },
            )
        } else {
            com.example.game.core.CddaDistrictGenerator.ensureChunksAroundPlayer(
                world = world,
                playerX = playerX,
                playerZ = playerZ,
                worldSeed = world.worldSeed,
                generatedChunks = cddaGeneratedChunks,
                radiusChunks = viewDistanceChunks,
                loadColumn = { cx, cz -> onLoadStreamedColumn?.invoke(slotId, cx, cz, world.chunksY) },
                onEvictColumn = { _, _, col ->
                    if (col.needsSave && onSaveStreamedColumns != null) {
                        val copy = com.example.game.core.StreamedColumn(col.cx, col.cz, world.chunksY)
                        for (cy in 0 until world.chunksY) col.voxels[cy].copyInto(copy.voxels[cy])
                        col.needsSave = false
                        pendingEvict.add(copy)
                    }
                },
                onColumnGenerated = { cx, cz ->
                    zombieAndStealthSystem.populateChunkIfNeeded(cx, cz)
                },
            )
        }
        if (pendingEvict.isNotEmpty()) {
            onSaveStreamedColumns?.invoke(slotId, pendingEvict)
        }
        val nextCount = world.streamedColumnCount()
        if (changed > 0 || nextCount != prevCount) {
            pushHudSnapshot()
        }
        val nextDistrict = com.example.game.core.CddaDistrictGenerator.districtAt(
            worldSeed = world.worldSeed,
            wx = kotlin.math.floor(playerX).toInt(),
            wz = kotlin.math.floor(playerZ).toInt(),
        )
        if (nextDistrict != currentDistrict) {
            currentDistrict = nextDistrict
            showToast(
                R.string.toast_entered_district,
                nextDistrict.accentHex,
                nextDistrict.label,
                fallback = "Entered ${nextDistrict.label} district",
            )
            pushHudSnapshot()
        }
        updateOvermapScouting(announceElevation = true)
    }

    internal fun resetOvermapTracking() {
        lastOvermapOmX = Int.MIN_VALUE
        lastOvermapOmZ = Int.MIN_VALUE
        lastOvermapZTier = null
        lastOvermapElevRadius = 0
    }

    internal fun updateOvermapScouting(announceElevation: Boolean = true) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        val omX = com.example.game.core.OvermapBlueprint.worldToOvermapX(kotlin.math.floor(playerX).toInt())
        val omZ = com.example.game.core.OvermapBlueprint.worldToOvermapZ(kotlin.math.floor(playerZ).toInt())
        val tier = com.example.game.core.OvermapZTier.forPlayerY(playerY)
        val elevRadius = when {
            tier == com.example.game.core.OvermapZTier.SURFACE && playerY >= 16f -> 6
            tier == com.example.game.core.OvermapZTier.SURFACE && playerY >= 6f -> 3
            else -> 1
        }
        val movedSector = omX != lastOvermapOmX || omZ != lastOvermapOmZ || tier != lastOvermapZTier
        val climbedHigher = elevRadius > lastOvermapElevRadius
        if (!movedSector && !climbedHigher) return

        val newlyVisited = overmapState.markVisited(omX, omZ, tier)
        val newlyRevealed = overmapState.scoutCircle(omX, omZ, tier, elevRadius)
        lastOvermapOmX = omX
        lastOvermapOmZ = omZ
        lastOvermapZTier = tier
        lastOvermapElevRadius = elevRadius

        if (newlyVisited || newlyRevealed > 0) {
            saveDirty = true
            if (announceElevation && elevRadius >= 3 && newlyRevealed > 0) {
                showToast("High vantage! Scouted $newlyRevealed overmap sectors", 0xFF38BDF8)
            }
            pushHudSnapshot()
        } else if (movedSector) {
            pushHudSnapshot()
        }
    }

    private fun tickRainPuddles(dt: Float) {
        if (worldMode != WorldMode.TIME_FREEZE_DEBUG) return
        rainPuddleAccum += dt
        if (rainPuddleAccum < 8.0f) return
        rainPuddleAccum = 0f
        val isRaining = weatherState.weather == com.example.game.core.WeatherKind.RAIN ||
            weatherState.weather == com.example.game.core.WeatherKind.THUNDERSTORM
        if (isRaining) {
            val activeCount = cddaWaterFixtures.fixtures.count {
                world.inBounds(it.key.x, it.key.y, it.key.z) && world.getBlock(it.key.x, it.key.y, it.key.z) == BlockId.RAIN_PUDDLE
            }
            if (activeCount >= 12) return
            val px = kotlin.math.floor(playerX.toDouble()).toInt()
            val py = kotlin.math.floor(playerY.toDouble()).toInt()
            val pz = kotlin.math.floor(playerZ.toDouble()).toInt()
            val bx = px + rng.nextInt(-10, 11)
            val bz = pz + rng.nextInt(-10, 11)
            if (world.inBounds(bx, py, bz) && world.getBlock(bx, py, bz) == BlockId.AIR && isSkyExposedAt(bx, py, bz)) {
                val below = if (world.inBounds(bx, py - 1, bz)) world.getBlock(bx, py - 1, bz) else BlockId.AIR
                if (below != BlockId.AIR && BlockRegistry.isFullCubeSolid(below) && below != BlockId.WATER && below != BlockId.LAVA) {
                    world.setBlock(bx, py, bz, BlockId.RAIN_PUDDLE)
                    cddaWaterFixtures.stateFor(bx, py, bz, BlockId.RAIN_PUDDLE)
                }
            }
        } else if (cddaWaterFixtures.fixtures.isNotEmpty()) {
            val iter = cddaWaterFixtures.fixtures.entries.iterator()
            while (iter.hasNext()) {
                val (c, _) = iter.next()
                if (!world.inBounds(c.x, c.y, c.z)) continue
                if (world.getBlock(c.x, c.y, c.z) == BlockId.RAIN_PUDDLE && rng.nextFloat() < 0.08f) {
                    world.setBlock(c.x, c.y, c.z, BlockId.AIR)
                    iter.remove()
                    break
                }
            }
        }
    }
}
