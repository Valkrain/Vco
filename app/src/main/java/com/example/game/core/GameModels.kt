package com.example.game.core

import java.util.concurrent.ConcurrentLinkedQueue

enum class CameraMode { FIRST_PERSON, THIRD_PERSON }

enum class WorldMode { CLASSIC, FORGIVING, TRADITIONAL, TIME_FREEZE_DEBUG }

enum class TimeFreezeState { NONE, FROZEN, FLOW, ACTION, AIR, WAIT }

enum class GameScreenMode { LOADING, TITLE, PLAYING, PAUSED }

object ToolEnchant {
    const val NONE = 0
    const val SILK_TOUCH = 1
    const val FORTUNE_1 = 2
    const val FORTUNE_2 = 3
    const val FORTUNE_3 = 4

    fun fortuneLevel(enchant: Int): Int = when (enchant) {
        FORTUNE_1 -> 1
        FORTUNE_2 -> 2
        FORTUNE_3 -> 3
        else -> 0
    }

    fun isSilkTouch(enchant: Int): Boolean = enchant == SILK_TOUCH

    fun shortLabel(enchant: Int): String = when (enchant) {
        SILK_TOUCH -> "SLK"
        FORTUNE_1 -> "F1"
        FORTUNE_2 -> "F2"
        FORTUNE_3 -> "F3"
        else -> ""
    }

    fun displayName(enchant: Int): String = when (enchant) {
        SILK_TOUCH -> "Silk Touch"
        FORTUNE_1 -> "Fortune I"
        FORTUNE_2 -> "Fortune II"
        FORTUNE_3 -> "Fortune III"
        else -> "None"
    }
}

data class InventorySlot(
    val itemId: Int = 0,
    val count: Int = 0,
    val durability: Int = 0,
    val enchant: Int = ToolEnchant.NONE,
    val spoilSeconds: Float = 0f,
) {
    val isEmpty: Boolean get() = itemId == 0 || count <= 0
}

data class BossProgressRecord(
    val bossId: Int,
    val defeatCount: Int = 0,
    val bestKillTimeMs: Long = 0L,
    val trophyUnlocked: Boolean = false,
)

data class PassiveAnimalSave(
    val id: Int,
    val kindName: String,
    val x: Float,
    val y: Float,
    val z: Float,
    val yaw: Float,
    val fedTimer: Float,
    val produceTimer: Float,
    val sizeScale: Float = 1.0f,
    val isBaby: Boolean = false,
    val growthTimer: Float = 0f,
    val isSheared: Boolean = false,
    val woolRegrowTimer: Float = 0f,
)

data class GrowthNodeSave(
    val packedCoord: Int,
    val blockId: Int,
    val age: Float,
    val failedRolls: Int = 0,
)

data class WaterFlowSave(
    val packedCoord: Int,
    val isSource: Boolean,
    val wave: Int,
)

data class FarmlandDryTimerSave(
    val packedCoord: Int,
    val elapsedSeconds: Float,
)

data class FireTimerSave(
    val packedCoord: Int,
    val elapsedSeconds: Float,
)

data class ChestSlotSave(
    val packedCoord: Int,
    val slotIndex: Int,
    val itemId: Int,
    val count: Int,
    val durability: Int,
    val enchant: Int,
    val spoilSeconds: Float = 0f,
)

data class SignTextSave(
    val packedCoord: Int,
    val text: String,
)

data class BlockStateSave(
    val packedCoord: Int,
    val state: Int,
)

enum class CompassTarget(val label: String, val accentHex: Long) {
    CORE("Core", 0xFF34D399),
    ALTAR("Altar", 0xFFA78BFA),
    PORTAL("Portal", 0xFFFACC15),
}

enum class FishingStateKind { NONE, CAST, BITE }

data class CompassHudState(
    val visible: Boolean = false,
    val playerYawDeg: Float = 0f,
    val targetLabel: String = "Core",
    val targetAccentHex: Long = 0xFF34D399,
    val relativeAngleDeg: Float = 0f,
    val distanceBlocks: Int = 0,
)

data class FishingHudState(
    val state: FishingStateKind = FishingStateKind.NONE,
    val biteRemainingSec: Float = 0f,
)

data class ChestSessionHud(
    val packedCoord: Int,
    val slots: List<InventorySlot> = List(18) { InventorySlot() },
    val title: String = "Chest",
)

data class BlueprintPlacementHudState(
    val blueprintId: String,
    val name: String,
    val valid: Boolean,
    val invalidReason: String = "",
    val facingLabel: String = "S",
)

data class TargetedFurnitureHudState(
    val x: Int,
    val y: Int,
    val z: Int,
    val name: String,
    val isGhost: Boolean = false,
    val canDeconstruct: Boolean = false,
    val canDrag: Boolean = false,
    val isDoor: Boolean = false,
    val isDoorLatched: Boolean = false,
    val toolHint: String = "",
    val deconstructDurationLabel: String = "",
    val hasDeconstructTool: Boolean = true,
    val deconstructBlockedReason: String = "",
    val canGrab: Boolean = false,
    val isGrabbed: Boolean = false,
    val grabBlockedReason: String = "",
    val grabWeightKg: Float = 0f,
)

data class SignEditorHud(
    val packedCoord: Int,
    val text: String = "",
)

data class WorldSlotSummary(
    val slotId: String,
    val worldName: String,
    val worldMode: WorldMode,
    val blocksMined: Int,
    val phaseIndex: Int,
    val discoveredBiomeCount: Int = 0,
    val isActive: Boolean,
    val createdAtMs: Long,
    val lastSavedAtMs: Long,
    val hasExternalBackup: Boolean = false,
    val worldSeed: Long = 0L,
    val isLegacyIncompatible: Boolean = false,
    val characterCount: Int = 0,
    val activeCharacterName: String = "",
    val worldUnlockCount: Int = 0,
) {
    val phaseName: String
        get() = ProgressionRegistry.phases[phaseIndex.coerceIn(0, ProgressionRegistry.phases.lastIndex)].name
}

data class WorldMetaData(
    val slotId: String = DEFAULT_SLOT_ID,
    val worldName: String = DEFAULT_WORLD_NAME,
    val worldMode: WorldMode = WorldMode.FORGIVING,
    val worldSeed: Long = 0L,
    val chunksX: Int = WorldGrid.CHUNKS_X,
    val chunksY: Int = WorldGrid.CHUNKS_Y,
    val chunksZ: Int = WorldGrid.CHUNKS_Z,
    val seaLevel: Int = WorldGrid.NO_SEA_LEVEL,
    val altarX: Int = WorldGrid.ALTAR_X,
    val altarY: Int = WorldGrid.ALTAR_Y,
    val altarZ: Int = WorldGrid.ALTAR_Z,
    val portalX: Int = WorldGrid.PORTAL_X,
    val portalY: Int = WorldGrid.PORTAL_Y,
    val portalZ: Int = WorldGrid.PORTAL_Z,
    val spawnX: Float = 0.5f,
    val spawnY: Float = 1.05f,
    val spawnZ: Float = 1.35f,
    val blocksMined: Int = 0,
    val phaseIndex: Int = 0,
    val discoveredBiomesMask: Int = 0,
    val seedBagDuplicateStreak: Int = 0,
    val placedBiomes: List<BiomeRegion> = emptyList(),
    val dayTime: Float = 0.22f, // bright morning
    val worldTime: Float = 0f,
    val playerX: Float = 0.5f,
    val playerY: Float = 1.05f,
    val playerZ: Float = 1.35f,
    val yaw: Float = 0f,
    val pitch: Float = -18f,
    val health: Float = 20f,
    val maxHealth: Float = 20f,
    val hunger: Float = 20f,
    val xp: Int = 0,
    val level: Int = 1,
    val selectedHotbarIndex: Int = 0,
    val cameraMode: CameraMode = CameraMode.FIRST_PERSON,
    val autoJump: Boolean = true,
    val lookSensitivity: Float = 0.24f,
    val fov: Float = 72f,
    val viewDistanceChunks: Int = 4,
    val soundEnabled: Boolean = true,
    val showFps: Boolean = true,
    val coreBlockId: Byte = BlockId.GRASS,
    val portalUnlocked: Boolean = false,
    val portalEyesSocketed: Int = 0,
    val portalActive: Boolean = false,
    val dragonDefeatedCount: Int = 0,
    val dragonBestTimeMs: Long = 0L,
    val activeFurnaceRecipeId: String? = null,
    val furnaceFuelCharges: Int = 0,
    val furnaceElapsed: Float = 0f,
    val burnTimer: Float = 0f,
    val poisonTimer: Float = 0f,
    val slowTimer: Float = 0f,
    val skillsBlob: String = "",
) {
    companion object {
        const val DEFAULT_SLOT_ID = "slot_default"
        const val DEFAULT_WORLD_NAME = "Origin Sky"
    }
}

data class WorldLoadPayload(
    val meta: WorldMetaData,
    val chunks: List<Pair<Int, ByteArray>>,
    val slots: List<Pair<Int, InventorySlot>>,
    val bossProgress: List<BossProgressRecord>,
    val animals: List<PassiveAnimalSave> = emptyList(),
    val growthNodes: List<GrowthNodeSave> = emptyList(),
    val waterFlow: List<WaterFlowSave> = emptyList(),
    val farmlandDryTimers: List<FarmlandDryTimerSave> = emptyList(),
    val fireTimers: List<FireTimerSave> = emptyList(),
    val chestSlots: List<ChestSlotSave> = emptyList(),
    val signTexts: List<SignTextSave> = emptyList(),
    val blockStates: List<BlockStateSave> = emptyList(),
    val isNewWorld: Boolean,
)

data class SaveSnapshot(
    val meta: WorldMetaData,
    val chunks: Array<ByteArray>,
    val slots: Array<InventorySlot>,
    val bossProgress: List<BossProgressRecord>,
    val animals: List<PassiveAnimalSave> = emptyList(),
    val growthNodes: List<GrowthNodeSave> = emptyList(),
    val waterFlow: List<WaterFlowSave> = emptyList(),
    val farmlandDryTimers: List<FarmlandDryTimerSave> = emptyList(),
    val fireTimers: List<FireTimerSave> = emptyList(),
    val chestSlots: List<ChestSlotSave> = emptyList(),
    val signTexts: List<SignTextSave> = emptyList(),
    val blockStates: List<BlockStateSave> = emptyList(),
)

/** Lock-free touch input bridge read directly by GL thread at 60 Hz with zero Compose churn. */
class InputState {
    @Volatile var moveX: Float = 0f
    @Volatile var moveY: Float = 0f
    @Volatile var isSneaking: Boolean = false
    @Volatile var isRunning: Boolean = false
    @Volatile var isSprinting: Boolean = false
    @Volatile var isMining: Boolean = false
    @Volatile var waitHeld: Boolean = false
    @Volatile var jumpQueued: Boolean = false
    @Volatile var jumpHeld: Boolean = false
    @Volatile var ladderClimbUpHeld: Boolean = false
    @Volatile var ladderClimbDownHeld: Boolean = false
    @Volatile var placeQueued: Boolean = false
    @Volatile var isPlacing: Boolean = false
    @Volatile var attackQueued: Boolean = false
    @Volatile var isAimingHeld: Boolean = false
    @Volatile var simPaused: Boolean = true
    @Volatile var inTitleDiorama: Boolean = true
    @Volatile var inFurnaceDrawer: Boolean = false
    @Volatile var inPauseMenu: Boolean = false

    // Bedrock touch control configuration mirrored lock-free for GL thread
    @Volatile var controlMode: ControlMode = ControlMode.JOYSTICK_CROSSHAIR
    @Volatile var splitControls: Boolean = false
    @Volatile var invertYAxis: Boolean = false
    @Volatile var sprintUsingJoystick: Boolean = true
    @Volatile var gamepadConnected: Boolean = false

    // Direct Tap-to-Interact screen NDC rays (-1..1)
    @Volatile var pointerTapRay: Pair<Float, Float>? = null
    @Volatile var pointerMineActive: Boolean = false
    @Volatile var pointerMineNdcX: Float = 0f
    @Volatile var pointerMineNdcY: Float = 0f

    // Continuous gamepad right-stick camera rotation (-1..1)
    @Volatile var stickLookX: Float = 0f
    @Volatile var stickLookY: Float = 0f

    private var lookAccumX = 0f
    private var lookAccumY = 0f
    private val lookLock = Any()

    fun addLookDelta(dx: Float, dy: Float) {
        synchronized(lookLock) {
            lookAccumX += dx
            lookAccumY += dy
        }
    }

    fun consumeLookDelta(): Pair<Float, Float> {
        synchronized(lookLock) {
            val res = lookAccumX to lookAccumY
            lookAccumX = 0f
            lookAccumY = 0f
            return res
        }
    }

    fun clearActions() {
        moveX = 0f
        moveY = 0f
        isMining = false
        waitHeld = false
        jumpQueued = false
        jumpHeld = false
        ladderClimbUpHeld = false
        ladderClimbDownHeld = false
        placeQueued = false
        isPlacing = false
        attackQueued = false
        isAimingHeld = false
        pointerTapRay = null
        pointerMineActive = false
        stickLookX = 0f
        stickLookY = 0f
    }
}

sealed interface GameCommand {
    data object StartPlaying : GameCommand
    data object ReturnToTitle : GameCommand
    data class NewWorld(
        val mode: WorldMode = WorldMode.CLASSIC,
        val slotId: String = WorldMetaData.DEFAULT_SLOT_ID,
        val worldName: String = WorldMetaData.DEFAULT_WORLD_NAME,
        val worldSeed: Long = 0L,
        val characterBuild: CddaCharacterBuild? = null,
    ) : GameCommand
    data class SelectHotbar(val index: Int) : GameCommand
    data object ToggleCamera : GameCommand
    data object ToggleSneak : GameCommand
    data class SetSneak(val sneaking: Boolean) : GameCommand
    data object ToggleRun : GameCommand
    data class SetRun(val running: Boolean) : GameCommand
    data object ToggleSprint : GameCommand
    data class SetSprint(val sprinting: Boolean) : GameCommand
    data object TriggerContextAction : GameCommand
    data object TriggerSecondaryContextAction : GameCommand
    data class Craft(val recipeId: String, val station: CraftStation = CraftStation.WORKBENCH) : GameCommand
    data object CancelCraft : GameCommand
    data class EnchantHeldTool(val enchant: Int) : GameCommand
    data object RollEnchantHeldTool : GameCommand
    data class StartSmelt(val recipeId: String) : GameCommand
    data class SummonBoss(val bossId: Int) : GameCommand
    data object SocketEnderEye : GameCommand
    data object EnterEndPortal : GameCommand
    data object DismissVictory : GameCommand
    data class EquipOrUseSlot(val slotIndex: Int) : GameCommand
    data class DropSlot(val slotIndex: Int, val count: Int = -1) : GameCommand
    data class DiscardSlot(val slotIndex: Int) : GameCommand
    data class UnequipSlot(val armorSlotIndex: Int) : GameCommand
    data class SortPack(val mode: PackSortMode) : GameCommand
    data class PickupGroundDrop(val dropId: Long) : GameCommand
    data object PickupAllGroundDrops : GameCommand
    data class UnloadSlot(val slotIndex: Int) : GameCommand
    data class ReloadSlot(val slotIndex: Int) : GameCommand
    data class SwapSlots(val from: Int, val to: Int) : GameCommand
    data class UpdateSettings(
        val lookSensitivity: Float,
        val fov: Float,
        val soundEnabled: Boolean,
        val showFps: Boolean,
        val autoJump: Boolean,
        val viewDistanceChunks: Int = 4,
    ) : GameCommand
    data object RequestSaveFlush : GameCommand
    data class LoadWorld(val payload: WorldLoadPayload) : GameCommand
    data class ChestTransferSlot(val fromChest: Boolean, val slotIndex: Int) : GameCommand
    data class ChestSwapSlots(val chestSlotIndex: Int, val packSlotIndex: Int) : GameCommand
    data object ChestDepositMatching : GameCommand
    data object ChestTakeAll : GameCommand
    data class UpdateSignText(val packedCoord: Int, val text: String) : GameCommand
    data object CloseInteractiveModal : GameCommand
    data object CycleCompassTarget : GameCommand
    data class ApplyMedicalTreatment(val itemId: Int, val targetLimb: LimbZone? = null) : GameCommand
    data class DrinkHydration(val itemId: Int) : GameCommand
    data class RestOrSleep(val hours: Float) : GameCommand
    data object PulpNearbyCorpse : GameCommand
    data object StowHeldItem : GameCommand
    data class EnterBlueprintPlacement(val blueprintId: String) : GameCommand
    data object RotateBlueprintPlacement : GameCommand
    data object ExitBlueprintPlacement : GameCommand
    data object PlaceGhostBlueprint : GameCommand
    data class ClearGhostBlueprint(val x: Int, val y: Int, val z: Int) : GameCommand
    data class BuildGhostBlueprint(val x: Int, val y: Int, val z: Int) : GameCommand
    data class DeconstructFurniture(val x: Int, val y: Int, val z: Int) : GameCommand
    data class DragFurniture(val x: Int, val y: Int, val z: Int) : GameCommand
    data class ToggleDoorLatch(val x: Int, val y: Int, val z: Int) : GameCommand
    data class SetOvermapWaypoint(
        val omX: Int,
        val omZ: Int,
        val zTier: OvermapZTier,
        val label: String,
    ) : GameCommand
    data object ClearOvermapWaypoint : GameCommand
    data class AddOvermapNote(
        val omX: Int,
        val omZ: Int,
        val zTier: OvermapZTier,
        val label: String,
        val accentHex: Long = 0xFFF59E0B,
        val presetCode: String = "",
        val isCleared: Boolean = false,
    ) : GameCommand
    data class ToggleOvermapCleared(
        val omX: Int,
        val omZ: Int,
        val zTier: OvermapZTier,
    ) : GameCommand
    data class RemoveOvermapNote(
        val omX: Int,
        val omZ: Int,
        val zTier: OvermapZTier,
    ) : GameCommand
    data object CycleBowAmmo : GameCommand
    data object BeginThrowAim : GameCommand
    data object ReleaseThrowAim : GameCommand
    data object CancelThrowAim : GameCommand
    data object PickupNearestLodgedProjectile : GameCommand
    data object CloseMetalwork : GameCommand
    data class LoadKilnLog(val x: Int, val y: Int, val z: Int) : GameCommand
    data class CollectKilnCharcoal(val x: Int, val y: Int, val z: Int) : GameCommand
    data class CraftForgeRecipe(val x: Int, val y: Int, val z: Int, val recipeId: String) : GameCommand
    data class ReinforceAtAnvil(val x: Int, val y: Int, val z: Int, val slotIndex: Int) : GameCommand
    data class ReadBook(val slotIndex: Int) : GameCommand
    data class ClearFirearmJam(val slotIndex: Int = -1) : GameCommand
    data class CleanFirearm(val kitSlotIndex: Int) : GameCommand
    data object BreakFreeFromGrab : GameCommand
    data object TogglePeek : GameCommand
    data class RepairGarment(val slotIndex: Int) : GameCommand
    data class ReinforceGarment(val slotIndex: Int) : GameCommand
    // Tier 3B: Bionics, Mutations, Traps & Base Power Grid
    data class InstallBionic(val slotIndex: Int) : GameCommand
    data class ToggleBionic(val bionic: BionicId) : GameCommand
    data class ActivateBionic(val bionic: BionicId) : GameCommand
    data class UninstallBionic(val bionic: BionicId) : GameCommand
    data class InjectMutagenItem(val slotIndex: Int) : GameCommand
    data class AttemptDisarmTrap(val x: Int, val y: Int, val z: Int) : GameCommand
    data class DisarmOrResetTrap(val x: Int, val y: Int, val z: Int, val reset: Boolean) : GameCommand
    data class TogglePowerNode(val x: Int, val y: Int, val z: Int) : GameCommand
    data class RefuelPowerGenerator(val x: Int, val y: Int, val z: Int) : GameCommand
    data class ChargeFromStation(val x: Int, val y: Int, val z: Int) : GameCommand
    data object DismissPowerInspector : GameCommand
    // v4 Survival Expansion: Water Preservation & Stations
    data class InteractRainFunnel(val x: Int, val y: Int, val z: Int) : GameCommand
    data class InteractSmokingRack(val x: Int, val y: Int, val z: Int, val retrieve: Boolean) : GameCommand
    data class DrinkFromJerrycan(val slotIndex: Int) : GameCommand
    // v5 Disassembly, Tool/Weapon Repair & Batch Craft Queue
    data class DisassembleSlot(val slotIndex: Int) : GameCommand
    data class RepairToolSlot(val slotIndex: Int) : GameCommand
    data class CraftBatch(
        val recipeId: String,
        val station: CraftStation = CraftStation.WORKBENCH,
        val count: Int = 1,
    ) : GameCommand
    data object CancelCraftQueue : GameCommand
    data object PauseActiveCraft : GameCommand
    data object ResumePausedCraft : GameCommand
    data object DiscardPausedCraft : GameCommand
    data class AutoQueueSubCrafts(val recipeId: String, val station: CraftStation = CraftStation.WORKBENCH) : GameCommand
    // v5 Corpse Butchery, Skinning & Dissection
    data class FieldDressCorpse(val corpseId: Int) : GameCommand
    data class ButcherCorpse(val corpseId: Int, val onRack: Boolean = false) : GameCommand
    data class DissectZombieCorpse(val corpseId: Int) : GameCommand
    data class InteractButcherRack(val x: Int, val y: Int, val z: Int, val hangNearest: Boolean = true) : GameCommand
    data class ToggleDragCorpse(val corpseId: Int) : GameCommand
    data class HangCorpseOnTree(val corpseId: Int) : GameCommand
    // v5 Unified Liquid Handling & Heat Boil Stations
    data object ScoopNaturalWater : GameCommand
    data class DecantFluid(val fromSlot: Int, val toSlot: Int) : GameCommand
    data class DrinkLiquidSlot(val slotIndex: Int) : GameCommand
    data class InteractHeatStation(
        val x: Int,
        val y: Int,
        val z: Int,
        val recipeKind: HeatBoilRecipeKind = HeatBoilRecipeKind.BOIL_WATER,
        val collect: Boolean = false,
    ) : GameCommand
    // Cataclysm Traversal: Fence Climbing & Situational Ladder Grip
    data object ToggleLadderGrip : GameCommand
    data class ClimbFence(val x: Int, val y: Int, val z: Int) : GameCommand
    // Hacked Computer Terminal Console
    data class OpenTerminal(val x: Int, val y: Int, val z: Int) : GameCommand
    data class ExecuteTerminalAction(
        val x: Int,
        val y: Int,
        val z: Int,
        val action: TerminalActionKind,
    ) : GameCommand
    data object DismissTerminal : GameCommand
    // Utility Kit Target Pickers
    data class UseRepairKitOnSlot(val kitSlotIndex: Int, val targetSlotIndex: Int) : GameCommand
    data class UseSewingKitChoice(
        val kitSlotIndex: Int,
        val choice: SewingKitChoice,
        val targetGarmentSlotIndex: Int = -1,
    ) : GameCommand
    // Smart Power-Grid Controls & Firearm Modding
    data class CyclePowerNodeMode(val x: Int, val y: Int, val z: Int) : GameCommand
    data class CyclePowerNodeParam(val x: Int, val y: Int, val z: Int) : GameCommand
    data class AttachFirearmMod(val firearmSlotIndex: Int, val modId: FirearmModId) : GameCommand
    data class DetachFirearmMod(val firearmSlotIndex: Int, val modId: FirearmModId) : GameCommand
    data class CycleFireMode(val slotIndex: Int) : GameCommand
    data class CycleAmmoVariant(val slotIndex: Int) : GameCommand
    data object ToggleEarplugs : GameCommand
    data object GatherNearbyBrass : GameCommand
    data class CleanBloodDecal(val decalId: Int) : GameCommand
    data class DrawWaterFixture(val x: Int, val y: Int, val z: Int) : GameCommand
    data class SiphonFuelFixture(val x: Int, val y: Int, val z: Int) : GameCommand
    data class RefuelFuelBarrel(val x: Int, val y: Int, val z: Int) : GameCommand
    data class SiphonGeneratorFuel(val x: Int, val y: Int, val z: Int) : GameCommand
    // Tier 3 Wave 1: Physical Fluids & Power Cable/Appliance Controls
    data class PourFluidToGround(val slotIndex: Int) : GameCommand
    data object ScoopFluidFromGround : GameCommand
    data object MopFluidTile : GameCommand
    data class LinkPowerCable(val x: Int, val y: Int, val z: Int) : GameCommand
    data class CutPowerCables(val x: Int, val y: Int, val z: Int) : GameCommand
    data class UsePowerAppliance(val x: Int, val y: Int, val z: Int) : GameCommand
    // Tier 3 Wave 2A: Reloadable Traps & Livestock Husbandry / Horse Riding
    data class ReloadTrap(val x: Int, val y: Int, val z: Int) : GameCommand
    data class InspectLivestock(val livestockId: Int) : GameCommand
    data object DismissLivestockCard : GameCommand
    data class FeedLivestock(val livestockId: Int) : GameCommand
    data class ToggleTetherLivestock(val livestockId: Int) : GameCommand
    data class CollectLivestockProduct(val livestockId: Int) : GameCommand
    data class BreedLivestock(val livestockId: Int) : GameCommand
    data class EquipHorseGear(val livestockId: Int, val isSaddlebag: Boolean) : GameCommand
    data class ToggleMountHorse(val livestockId: Int) : GameCommand
    data class TransferToSaddlebag(val horseId: Int, val slotIndex: Int, val toBag: Boolean) : GameCommand
    // Tier 3 Wave 2B: Expanded Agriculture, Leather Tanning & Pottery Clay Kiln
    data class LoadTanningStation(val x: Int, val y: Int, val z: Int, val makeFurPelt: Boolean = false) : GameCommand
    data class CollectTanningStation(val x: Int, val y: Int, val z: Int) : GameCommand
    data class LoadPotteryKiln(val x: Int, val y: Int, val z: Int) : GameCommand
    data class FuelPotteryKiln(val x: Int, val y: Int, val z: Int) : GameCommand
    data class CollectPotteryKiln(val x: Int, val y: Int, val z: Int) : GameCommand
    data class FertilizeCropPlot(val x: Int, val y: Int, val z: Int) : GameCommand
    data class PlantExpandedCrop(val x: Int, val y: Int, val z: Int) : GameCommand
    data object DigWetClay : GameCommand
    // Room-Clearing & Breaching: Pack Drop, Quick-Draw Holsters & CQC Shove/Block
    data object DropBackpack : GameCommand
    data class RetrieveDroppedPack(val packId: Int = -1) : GameCommand
    data object QuickDrawHolster : GameCommand
    data object QuickDrawSheath : GameCommand
    data class UnequipQuickDrawRig(val isHolster: Boolean) : GameCommand
    data object PerformShove : GameCommand
    data class SetBlocking(val active: Boolean) : GameCommand
    data object ToggleBlock : GameCommand
    // Staged Firearm Aiming, Live Furniture Grabbing, Book-Unlocked Martial Arts & Hazards
    data class SetAiming(val aiming: Boolean) : GameCommand
    data class ToggleGrabFurniture(val x: Int, val y: Int, val z: Int) : GameCommand
    data object ReleaseGrabbedFurniture : GameCommand
    data class SelectMartialArtStyle(val styleId: MartialArtStyleId?) : GameCommand
    data object WipeBile : GameCommand
    data object TakePrussianBlue : GameCommand
    data object TakePotassiumIodide : GameCommand
    // Tactical Log, Vicinity Corpses, Filthy Gear Washing & Survival Stimulants
    data class PulpVicinityCorpse(val corpseId: Int) : GameCommand
    data class ButcherVicinityCorpse(val kind: VicinityEntryKind, val corpseId: Int) : GameCommand
    data class WashFilthyGarment(val slotIndex: Int = -1) : GameCommand
    data class ConsumeStimulant(val itemId: Int, val slotIndex: Int = -1) : GameCommand
    // Tier 1: Arterial hemostasis, garment fitting, and diving toggle
    data class ApplyTourniquet(val zone: LimbZone) : GameCommand
    data class RemoveTourniquet(val zone: LimbZone) : GameCommand
    data class ApplyHemostatic(val zone: LimbZone) : GameCommand
    data class CauterizeLimb(val zone: LimbZone) : GameCommand
    data class FitGarment(val slotIndex: Int) : GameCommand
    data object ToggleDive : GameCommand
    // Tier 2: Recursive nested containers, painted ground zones, auto-pickup, asthma/glasses, illness diagnosis, mental thresholds
    data class OpenContainer(val containerId: Int) : GameCommand
    data class OpenContainerSlot(val slotIndex: Int) : GameCommand
    data object CloseContainer : GameCommand
    data class MoveSlotIntoContainer(val slotIndex: Int, val targetContainerId: Int) : GameCommand
    data class MoveContainerEntry(val sourceContainerId: Int, val entryIndex: Int, val targetContainerId: Int) : GameCommand
    data class RemoveContainerEntry(val sourceContainerId: Int, val entryIndex: Int) : GameCommand
    data class UnloadContainer(val containerId: Int) : GameCommand
    data class UpdatePocketRules(val containerId: Int, val rule: PocketRule) : GameCommand
    data object ToggleZoneEditMode : GameCommand
    data class SetZonePaintKind(val kind: BaseZoneKind) : GameCommand
    data object PaintZoneCornerHere : GameCommand
    data class DeleteZone(val zoneId: Int) : GameCommand
    data object StartSortToZone : GameCommand
    data class UpdateAutoPickup(val settings: AutoPickupSettings) : GameCommand
    data object UseRescueInhaler : GameCommand
    data class EquipGlasses(val itemId: Int = -1) : GameCommand
    data object ToggleGlassesStrap : GameCommand
    data object DiagnoseIllness : GameCommand
    data class TreatIllness(val itemId: Int) : GameCommand
    data class TriggerHallucinationCheck(val x: Float, val z: Float) : GameCommand
}

enum class SewingKitChoice {
    BANDAGE,
    FABRIC_PATCH,
    MEND_GARMENT,
}

/** Compact HUD state for the contextual Trap Disarm / Reset prompt card in Cataclysm mode. */
data class TargetedTrapHudState(
    val x: Int,
    val y: Int,
    val z: Int,
    val trapKind: CddaTrapKind,
    val armed: Boolean,
    val usesLeft: Int,
    val playerPlaced: Boolean,
    val disarmSuccessPercent: Int,
    val devicesLevel: Int,
    val loadedAmmo: Int = 0,
    val maxAmmo: Int = 0,
    val ammoLabel: String = "",
    val fluidPayload: FluidKind? = null,
    val canReload: Boolean = false,
    val isPlayerSafe: Boolean = false,
    val usesPowerShock: Boolean = false,
)

/** Compact HUD snapshot for the bottom Power Grid Inspector overlay. */
data class PowerGridInspectorHudState(
    val x: Int,
    val y: Int,
    val z: Int,
    val nodeKind: PowerNodeKind,
    val nodeEnabled: Boolean,
    val fuelPercent: Float,
    val cluster: PowerClusterSnapshot,
    val sensorMode: Int = 0,
    val sensorParam: Int = 0,
    val sensorTriggered: Boolean = false,
    val nodeCableCount: Int = 0,
    val isPendingCableSource: Boolean = false,
    val hasPendingCableSource: Boolean = false,
)

/** Compact HUD projection for Tier 2 CDDA tactical combat, books, peeking, and choking smoke. */
data class CddaTacticalHudState(
    val availableBookIds: Set<Int> = emptySet(),
    val heldGunJammed: Boolean = false,
    val heldGunFouling: Int = 0,
    val heldWeaponReachTiles: Int = 1,
    val isGrabbed: Boolean = false,
    val isPeeking: Boolean = false,
    val peekLabel: String = "",
    val canPeekHere: Boolean = false,
    val smokeDensity: Float = 0f,
    val gasMaskEquipped: Boolean = false,
    val isWearingBackpack: Boolean = false,
    val droppedPackCount: Int = 0,
    val wearingHolster: Boolean = false,
    val holsteredItemName: String = "",
    val wearingSheath: Boolean = false,
    val sheathedItemName: String = "",
    val isBlocking: Boolean = false,
    val shoveCooldown: Float = 0f,
    val armedC4Count: Int = 0,
    // Staged Firearm Aiming
    val aimSnapshot: FirearmAimSnapshot = FirearmAimSnapshot(),
    // Live Grabbed Furniture
    val grabbedFurnitureName: String = "",
    val grabbedFurnitureWeightKg: Float = 0f,
    // Book-Unlocked Martial Arts
    val unlockedMartialArts: List<MartialArtStyleId> = emptyList(),
    val activeMartialArt: MartialArtStyleId? = null,
    val lastTechniqueLabel: String = "",
    val lastTechniqueAccentHex: Long = 0xFF38BDF8,
    // Radiation, Corpse Miasma & Boomer Bile Hazards
    val irradiationMsv: Int = 0,
    val ambientRadMsvPerHr: Int = 0,
    val radiationTier: RadiationTier = RadiationTier.NONE,
    val iodineProtected: Boolean = false,
    val hasGeigerCounter: Boolean = false,
    val miasmaIntensity: Float = 0f,
    val miasmaProtected: Boolean = false,
    val bileBlindnessSec: Float = 0f,
    val hasPrussianBlue: Boolean = false,
    val hasPotassiumIodide: Boolean = false,
    // Tactical Message Log, Vicinity Loot, Directional Sound Arcs, Filthy Gear & Stimulants
    val tickerEntries: List<TacticalLogEntry> = emptyList(),
    val logEntries: List<TacticalLogEntry> = emptyList(),
    val vicinityEntries: List<VicinityEntry> = emptyList(),
    val soundArcs: List<DirectionalSoundArc> = emptyList(),
    val filthyWornCount: Int = 0,
    val filthyTotalCount: Int = 0,
    val canWashFilthyNow: Boolean = false,
    val washBlockedReason: String = "",
    val stimulantHud: StimulantHudSnapshot = StimulantHudSnapshot(),
    val nearbyWildCount: Int = 0,
    val nearbyMobs: List<NearbyMobEntry> = emptyList(),
    val hasNearbyThreat: Boolean = false,
)

/** Snapshot of a living nearby zombie or wild creature for the Map drawer Vicinity tab. */
data class NearbyMobEntry(
    val id: String,
    val name: String,
    val kindLabel: String,
    val distanceMeters: Float,
    val cardinalDir: String,
    val hpRatio: Float,
    val isHostile: Boolean,
    val accentHex: Long,
)

data class HudToast(
    val id: Long,
    val text: UiText,
    val accentHex: Long,
) {
    constructor(id: Long, message: String, accentHex: Long) : this(id, UiText.Literal(message), accentHex)
    val message: String get() = text.fallbackText()
}

data class ActiveBossHud(
    val bossId: Int,
    val name: String,
    val title: String,
    val hp: Float,
    val maxHp: Float,
    val accentHex: Long,
)

data class DragonHud(
    val hp: Float,
    val maxHp: Float,
    val crystalsAlive: Int,
)

data class SkillHudEntry(
    val id: SkillId,
    val label: String,
    val category: SkillCategory,
    val description: String,
    val accentHex: Long,
    val level: Int,
    val xp: Int,
    val xpPerLevel: Int,
    val progress: Float,
)

data class ProficiencyHudEntry(
    val id: ProficiencyId,
    val label: String,
    val parentSkill: SkillId,
    val description: String,
    val xp: Int,
    val xpToMaster: Int,
    val percent: Int,
    val progress: Float,
    val isMastered: Boolean,
)

data class ActiveCraftHudState(
    val recipeId: String,
    val recipeName: String,
    val elapsed: Float,
    val duration: Float,
) {
    val progress: Float get() = if (duration <= 0f) 1f else (elapsed / duration).coerceIn(0f, 1f)
    val remainingSeconds: Float get() = (duration - elapsed).coerceAtLeast(0f)
}

data class HudSnapshot(
    val loaded: Boolean = false,
    val slotId: String = WorldMetaData.DEFAULT_SLOT_ID,
    val worldName: String = WorldMetaData.DEFAULT_WORLD_NAME,
    val worldMode: WorldMode = WorldMode.FORGIVING,
    val worldSeed: Long = 0L,
    val timeScale: Float = 1f,
    val timeFreezeState: TimeFreezeState = TimeFreezeState.NONE,
    val currentDistrict: UrbanDistrict = UrbanDistrict.COMMERCIAL,
    val blocksMined: Int = 0,
    val phaseIndex: Int = 0,
    val phaseName: String = "Plains",
    val nextPhaseBlocks: Int = 150,
    val phaseStartBlocks: Int = 0,
    val discoveredBiomesMask: Int = 0,
    val placedBiomeCounts: Map<BiomeKind, Int> = emptyMap(),
    val biomePreview: BiomePreviewState? = null,
    val animalCount: Int = 0,
    val coreBlockName: String = "Grass",
    val targetBlockName: String = "",
    val targetDistance: Float = 0f,
    val nearAltar: Boolean = false,
    val nearPortal: Boolean = false,
    val portalUnlocked: Boolean = false,
    val portalEyesSocketed: Int = 0,
    val portalActive: Boolean = false,
    val dragonDefeatedCount: Int = 0,
    val showVictoryBanner: Boolean = false,
    val breakProgress: Float = 0f,
    val health: Float = 20f,
    val maxHealth: Float = 20f,
    val hunger: Float = 20f,
    val armorDefense: Float = 0f,
    val level: Int = 1,
    val xpProgress: Float = 0f,
    val selectedHotbarIndex: Int = 0,
    val cameraMode: CameraMode = CameraMode.FIRST_PERSON,
    val isSneaking: Boolean = false,
    val isRunning: Boolean = false,
    val isSprinting: Boolean = false,
    val inWater: Boolean = false,
    val burnSeconds: Float = 0f,
    val poisonSeconds: Float = 0f,
    val slowSeconds: Float = 0f,
    val gamepadConnected: Boolean = false,
    val contextPrompt: ContextActionPrompt? = null,
    val secondaryContextPrompt: ContextActionPrompt? = null,
    val hitFlashAlpha: Float = 0f,
    val voidRescueAlpha: Float = 0f,
    val dayTimeLabel: String = "Day",
    val fps: Int = 60,
    val showFps: Boolean = true,
    val soundEnabled: Boolean = true,
    val autoJump: Boolean = true,
    val lookSensitivity: Float = 0.24f,
    val fov: Float = 72f,
    val viewDistanceChunks: Int = 4,
    val loadedChunkCount: Int = 0,
    val slots: List<InventorySlot> = List(InventoryOps.TOTAL_SLOTS) { InventorySlot() },
    val bossProgress: List<BossProgressRecord> = List(5) { BossProgressRecord(it) },
    val activeBoss: ActiveBossHud? = null,
    val activeDragon: DragonHud? = null,
    val toast: HudToast? = null,
    val hasExistingSave: Boolean = false,
    val coordsText: String = "0, 1, 0",
    val damageNumbers: String = "",
    val activeFurnaceRecipeId: String? = null,
    val furnaceProgress: Float = 0f,
    val furnaceFuelCharges: Int = 0,
    val bookshelfCount: Int = 0,
    val compassState: CompassHudState = CompassHudState(),
    val fishingState: FishingHudState = FishingHudState(),
    val skills: List<SkillHudEntry> = emptyList(),
    val proficiencies: List<ProficiencyHudEntry> = emptyList(),
    val activeCraft: ActiveCraftHudState? = null,
    val activeChest: ChestSessionHud? = null,
    val activeSign: SignEditorHud? = null,
    val targetSignPreview: String = "",
    val activeJukeboxTrack: Int = 0,
    val cddaSpeed: Int = CddaMovementAndTime.BASE_SPEED,
    val cddaMoveCost: Int = CddaMovementAndTime.BASE_MOVE_COST,
    val cddaMoveModeLabel: String = CddaMoveMode.WALK.label,
    val stamina: Float = CddaMovementAndTime.MAX_STAMINA,
    val maxStamina: Float = CddaMovementAndTime.MAX_STAMINA,
    val cddaClockLabel: String = CddaMovementAndTime.formatClockLabel(CddaMovementAndTime.STARTING_CLOCK_SECONDS),
    val nearCampfire: Boolean = false,
    val encumbrance: CddaEncumbranceHudState = CddaEncumbranceHudState(),
    val nearbyGroundDrops: List<NearbyGroundDropHud> = emptyList(),
    val bodyMedical: BodyMedicalHudState = BodyMedicalHudState(),
    val stealthState: StealthHudState = StealthHudState(),
    val activeBlueprintPlacement: BlueprintPlacementHudState? = null,
    val targetedFurnitureActions: TargetedFurnitureHudState? = null,
    val stationBonuses: FurnitureStationBonuses = FurnitureStationBonuses(),
    val placedGhostCount: Int = 0,
    val overmap: OvermapHudSnapshot = OvermapHudSnapshot(),
    val weather: WeatherHudState = WeatherHudState(),
    val targetCreature: TargetedCreatureHudState? = null,
    val tacticalHud: CddaTacticalHudState = CddaTacticalHudState(),
    val characterHud: CddaCharacterHudState = CddaCharacterHudState(),
    val zoneArmorHud: List<CddaZoneArmorHud> = emptyList(),
    val cddaCharacterDead: Boolean = false,
    val powerGridInspector: PowerGridInspectorHudState? = null,
    val targetedTrap: TargetedTrapHudState? = null,
    val inspectedLivestock: LivestockHudState? = null,
    val mountedHorse: MountedHorseHudState? = null,
    val targetedTanning: TanningHudState? = null,
    val targetedKiln: PotteryKilnHudState? = null,
    val hasClayCrucibleBonus: Boolean = false,
    val nearMinifridgePowered: Boolean = false,
    val worldUnlockLedger: CddaWorldUnlockLedger = CddaWorldUnlockLedger(),
    val metabolismHud: CddaMetabolismHudState = CddaMetabolismHudState(),
    val targetedPreservation: PreservationPromptState? = null,
    val smokeCoughing: Boolean = false,
    val craftQueue: List<CraftQueueHudEntry> = emptyList(),
    val pausedCraft: PausedCraftHudState? = null,
    val targetedButchery: ButcheryPromptState? = null,
    val targetedHeatStation: HeatBoilPromptState? = null,
    val breakingStatusText: String = "",
    val breakingHintText: String = "",
    val ladderHud: LadderHudState = LadderHudState(),
    val isHandsOccupied: Boolean = false,
    val handsOccupiedLabel: String = "",
    val activeTerminal: TerminalHudState? = null,
    val ambientLight: AmbientLightReading = AmbientLightReading(),
    val targetedCrop: CropInspectionSummary? = null,
    val isHaulingCorpse: Boolean = false,
    val hauledCorpseLabel: String = "",
    val spottedTrapWarning: String = "",
    val spottedTrapDistanceM: Float = 0f,
    val selectedBowAmmo: BowAmmoType = BowAmmoType.WOOD_ARROW,
    val bowAmmoCount: Int = 0,
    val isAimingThrow: Boolean = false,
    val nearbyLodgedCount: Int = 0,
    val nearestLodgedLabel: String = "",
    val waypointBearing: OvermapWaypointBearing? = null,
    val activeMetalwork: ActiveMetalworkHud? = null,
    // Tier 1 additions: Weakpoint mastery, Scent/Wind drift, and Water/Dive/Breath state
    val weakpoints: List<WeakpointHudEntry> = emptyList(),
    val scentHud: ScentHudState = ScentHudState(),
    val waterDiveHud: WaterDiveHudState = WaterDiveHudState(),
    // Tier 2 additions: Recursive containers, painted zones, auto-pickup, asthma/glasses, illness diagnosis, mental thresholds
    val containersHud: ContainerBrowserHudState = ContainerBrowserHudState(),
    val zonesHud: ZonesHudState = ZonesHudState(),
    val autoPickupHud: AutoPickupHudState = AutoPickupHudState(),
    val traitGearHud: TraitGearHudState = TraitGearHudState(),
    val illnessHud: IllnessHudState = IllnessHudState(),
    val mentalHud: MentalHudState = MentalHudState(),
    val hallucinationAlpha: Float = 0f,
) {
    val discoveredBiomeCount: Int
        get() = BiomeRegistry.discoveredCount(discoveredBiomesMask)
}

/** Helper operations shared by both simulation and unit tests. */
object InventoryOps {
    const val TOTAL_SLOTS = 44
    const val HOTBAR_SIZE = 9

    fun countOf(slots: Array<InventorySlot>, itemId: Int): Int {
        var total = 0
        val limit = minOf(TOTAL_SLOTS, slots.size)
        for (i in 0 until limit) {
            if (slots[i].itemId == itemId) total += slots[i].count
        }
        return total
    }

    fun matches(slotItemId: Int, cost: RecipeIngredient): Boolean = when {
        cost.anyPlanks -> BlockRegistry.isPlankItem(slotItemId)
        cost.anyStone -> BlockRegistry.isStoneItem(slotItemId)
        else -> slotItemId == cost.itemId
    }

    fun countFor(slots: Array<InventorySlot>, cost: RecipeIngredient): Int {
        if (!cost.anyPlanks && !cost.anyStone) return countOf(slots, cost.itemId)
        var total = 0
        val limit = minOf(TOTAL_SLOTS, slots.size)
        for (i in 0 until limit) {
            if (matches(slots[i].itemId, cost)) total += slots[i].count
        }
        return total
    }

    fun labelFor(cost: RecipeIngredient): String = when {
        cost.anyPlanks -> "Planks"
        cost.anyStone -> "Stone"
        else -> ItemRegistry.nameOf(cost.itemId)
    }

    fun totalFuelCharges(slots: Array<InventorySlot>): Int {
        var total = 0
        for (i in 0 until 36) {
            val s = slots[i]
            if (!s.isEmpty) total += s.count * ProgressionRegistry.fuelChargesFor(s.itemId)
        }
        return total
    }

    /** Consumes 1 unit of the most efficient burnable fuel (Coal -> Logs -> Planks -> Sticks) and returns its charges (0 if none). */
    fun consumeOneFuelUnit(slots: Array<InventorySlot>): Int {
        val priority = listOf(8, 4, 2, 1)
        for (targetCharge in priority) {
            for (i in 0 until 36) {
                val s = slots[i]
                if (!s.isEmpty && ProgressionRegistry.fuelChargesFor(s.itemId) == targetCharge) {
                    val left = s.count - 1
                    slots[i] = if (left <= 0) InventorySlot() else s.copy(count = left)
                    return targetCharge
                }
            }
        }
        return 0
    }

    fun canAfford(slots: Array<InventorySlot>, costs: List<RecipeIngredient>): Boolean =
        costs.all { countFor(slots, it) >= it.count }

    fun deduct(slots: Array<InventorySlot>, costs: List<RecipeIngredient>): Boolean {
        if (!canAfford(slots, costs)) return false
        for (cost in costs) {
            var rem = cost.count
            val limit = minOf(TOTAL_SLOTS, slots.size)
            for (i in 0 until limit) {
                if (rem <= 0) break
                if (matches(slots[i].itemId, cost)) {
                    val take = minOf(rem, slots[i].count)
                    val newCount = slots[i].count - take
                    slots[i] = if (newCount <= 0) InventorySlot() else slots[i].copy(count = newCount)
                    rem -= take
                }
            }
        }
        return true
    }

    fun addItem(
        slots: Array<InventorySlot>,
        itemId: Int,
        count: Int,
        enchant: Int = ToolEnchant.NONE,
        spoilSeconds: Float = 0f,
        durability: Int? = null,
    ): Int {
        if (itemId == 0 || count <= 0) return 0
        val def = ItemRegistry.get(itemId)
        val maxStack = def?.maxStack ?: 64
        val clampedSpoil = spoilSeconds.coerceAtLeast(0f)
        val resolvedDur = when {
            durability != null -> durability
            def != null && def.scope == ContentScope.CDDA && (
                CddaInventoryControls.loadedGearSpecFor(itemId) != null ||
                    itemId == ItemId.COOKING_POT ||
                    itemId == ItemId.WATER_JERRYCAN ||
                    itemId == ItemId.METAL_CANTEEN ||
                    itemId == ItemId.FUEL_CAN ||
                    itemId == ItemId.LAMP_OIL
                ) -> 0
            def != null && def.scope == ContentScope.CDDA && CddaPrimitiveTools.isPrimitiveTool(itemId) ->
                CddaPrimitiveTools.defaultCraftedDurability(itemId)
            else -> def?.toolTier?.durability ?: 0
        }
        var rem = count
        if ((enchant == ToolEnchant.NONE || enchant == CddaClothingAndArmor.FILTHY_BIT) && resolvedDur == 0) {
            // Stack into existing matching empty-durability slots (hotbar then backpack) while preserving filthy separation and blending freshness
            for (i in 0 until 36) {
                if (rem <= 0) break
                val s = slots[i]
                if (s.itemId == itemId && s.enchant == enchant && s.durability == 0 && s.count < maxStack) {
                    val add = minOf(rem, maxStack - s.count)
                    val blended = FoodSpoilageEngine.blendSpoilSeconds(s.count, s.spoilSeconds, add, clampedSpoil)
                    slots[i] = s.copy(count = s.count + add, spoilSeconds = blended)
                    rem -= add
                }
            }
        }
        // Fill empty slots
        for (i in 0 until 36) {
            if (rem <= 0) break
            if (slots[i].isEmpty) {
                val add = minOf(rem, maxStack)
                slots[i] = InventorySlot(itemId, add, resolvedDur, enchant, clampedSpoil)
                rem -= add
            }
        }
        return count - rem
    }

    fun totalArmorDefense(slots: Array<InventorySlot>): Float {
        var def = 0f
        for (armor in ArmorSlot.entries) {
            val idx = armor.slotIndex
            if (idx !in slots.indices) continue
            val s = slots[idx]
            if (!s.isEmpty) def += ItemRegistry.get(s.itemId)?.armorDefense ?: 0f
        }
        return def
    }
}

class CommandBus {
    val queue = ConcurrentLinkedQueue<GameCommand>()
    fun post(cmd: GameCommand) { queue.add(cmd) }
}
