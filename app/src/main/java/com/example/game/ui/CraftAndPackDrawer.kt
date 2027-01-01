package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import androidx.compose.ui.graphics.Color
import com.example.game.core.ArmorSlot
import com.example.game.core.BlockId
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaCraftTab
import com.example.game.core.CddaDisassemblyCatalog
import com.example.game.core.CddaEncumbranceHudState
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.CddaRecipeCatalog
import com.example.game.core.CddaTimedInventoryActions
import com.example.game.core.CddaToolRepairCatalog
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.CraftStation
import com.example.game.core.CraftTab
import com.example.game.core.DisassemblyCheck
import com.example.game.core.FluidDomain
import com.example.game.core.FoodSpoilageEngine
import com.example.game.core.FreshnessTier
import com.example.game.core.FurnitureCategory
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.PackSortMode
import com.example.game.core.PlayerSkills
import com.example.game.core.PooledGroundDrop
import com.example.game.core.ProgressionRegistry
import com.example.game.core.SkillActionResolver
import com.example.game.core.ToolEnchant
import com.example.game.core.ToolType
import com.example.game.core.WorldMode
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

@Composable
internal fun CraftAndPackContent(
    hud: HudSnapshot,
    slotArray: Array<InventorySlot>,
    station: CraftStation,
    onCommand: (GameCommand) -> Unit,
    onCloseDrawer: () -> Unit = {},
) {
    val isCdda = hud.worldMode == WorldMode.TIME_FREEZE_DEBUG
    var selectedTab by remember(station) {
        mutableStateOf(if (station == CraftStation.INVENTORY) CraftTab.BLOCKS else CraftTab.TOOLS)
    }
    var selectedCddaTab by remember { mutableStateOf(CddaCraftTab.SALVAGE) }
    var selectedFurnitureCategory by remember { mutableStateOf<FurnitureCategory?>(null) }
    var activeSortMode by remember { mutableStateOf<PackSortMode?>(null) }
    var moveModeActive by remember { mutableStateOf(false) }
    var heldSlotIndex by remember { mutableStateOf<Int?>(null) }
    var showGroundPanel by remember { mutableStateOf(false) }
    var showZonesPanel by remember { mutableStateOf(false) }
    var pendingDropSlotIndex by remember { mutableStateOf<Int?>(null) }
    var pendingDecantFromSlot by remember { mutableStateOf<Int?>(null) }
    var pendingRepairKitSlot by remember { mutableStateOf<Int?>(null) }
    var pendingSewingKitSlot by remember { mutableStateOf<Int?>(null) }
    var pendingModWeaponSlot by remember { mutableStateOf<Int?>(null) }
    var inspectedSlotIndex by remember {
        mutableStateOf<Int?>(hud.selectedHotbarIndex)
    }
    LaunchedEffect(hud.selectedHotbarIndex) {
        if (!moveModeActive && heldSlotIndex == null) {
            inspectedSlotIndex = hud.selectedHotbarIndex
        }
    }
    val inspectedSlot = inspectedSlotIndex?.let { idx -> hud.slots.getOrNull(idx)?.takeIf { !it.isEmpty } }
    val heldSlot = heldSlotIndex?.let { idx -> hud.slots.getOrNull(idx)?.takeIf { !it.isEmpty } }
    val inspectingWorn = inspectedSlotIndex != null && ArmorSlot.entries.any { it.slotIndex == inspectedSlotIndex }

    fun onSlotTap(idx: Int, defaultAction: () -> Unit) {
        if (isCdda && (moveModeActive || heldSlotIndex != null)) {
            val currentHeld = heldSlotIndex
            if (currentHeld == null) {
                val tapped = hud.slots.getOrNull(idx)
                if (tapped != null && !tapped.isEmpty) {
                    heldSlotIndex = idx
                    inspectedSlotIndex = idx
                }
            } else if (currentHeld == idx) {
                heldSlotIndex = null
            } else {
                onCommand(GameCommand.SwapSlots(currentHeld, idx))
                heldSlotIndex = null
                inspectedSlotIndex = idx
            }
        } else {
            inspectedSlotIndex = idx
            defaultAction()
        }
    }

    val pendingDropSlot = pendingDropSlotIndex?.let { idx -> hud.slots.getOrNull(idx)?.takeIf { !it.isEmpty } }
    if (isCdda && pendingDropSlot != null && pendingDropSlotIndex != null) {
        val targetIdx = pendingDropSlotIndex!!
        CddaDropQuantityDialog(
            slot = pendingDropSlot,
            onDismiss = { pendingDropSlotIndex = null },
            onConfirm = { qty ->
                onCommand(GameCommand.DropSlot(targetIdx, qty))
                if (heldSlotIndex == targetIdx) heldSlotIndex = null
                pendingDropSlotIndex = null
            },
        )
    }

    val decantFromIdx = pendingDecantFromSlot
    if (isCdda && decantFromIdx != null) {
        LiquidDecantDialog(
            fromSlotIndex = decantFromIdx,
            slots = hud.slots,
            onPourInto = { toIdx ->
                onCommand(GameCommand.DecantFluid(decantFromIdx, toIdx))
                pendingDecantFromSlot = null
            },
            onDismiss = { pendingDecantFromSlot = null },
        )
    }

    val playerSkillsSnapshot = remember(hud.skills, hud.proficiencies) {
        PlayerSkills().also { ps ->
            hud.skills.forEach { s -> ps.adjustXp(s.id, s.xp) }
            hud.proficiencies.forEach { p -> ps.adjustProficiencyXp(p.id, p.xp) }
        }
    }

    val repairKitIdx = pendingRepairKitSlot
    if (isCdda && repairKitIdx != null) {
        RepairKitPickerDialog(
            slots = hud.slots,
            skills = playerSkillsSnapshot,
            onSelectTarget = { targetIdx ->
                onCommand(GameCommand.UseRepairKitOnSlot(repairKitIdx, targetIdx))
                pendingRepairKitSlot = null
            },
            onDismiss = { pendingRepairKitSlot = null },
        )
    }

    val sewingKitIdx = pendingSewingKitSlot
    if (isCdda && sewingKitIdx != null) {
        SewingKitPickerDialog(
            slots = hud.slots,
            onChoose = { choice, garmentIdx ->
                onCommand(GameCommand.UseSewingKitChoice(sewingKitIdx, choice, garmentIdx))
                pendingSewingKitSlot = null
            },
            onDismiss = { pendingSewingKitSlot = null },
        )
    }

    val modWeaponIdx = pendingModWeaponSlot
    val modWeaponSlot = modWeaponIdx?.let { hud.slots.getOrNull(it)?.takeIf { s -> !s.isEmpty && CddaFirearmSystem.isFirearm(s.itemId) } }
    if (isCdda && modWeaponIdx != null && modWeaponSlot != null) {
        GunModPickerDialog(
            firearmSlotIndex = modWeaponIdx,
            firearmSlot = modWeaponSlot,
            slots = hud.slots,
            ambientLight = hud.ambientLight,
            onAttach = { modId -> onCommand(GameCommand.AttachFirearmMod(modWeaponIdx, modId)) },
            onDetach = { modId -> onCommand(GameCommand.DetachFirearmMod(modWeaponIdx, modId)) },
            onDismiss = { pendingModWeaponSlot = null },
        )
    }

    Row(modifier = Modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left: Inspector + (CDDA Paper Doll / Capacity / Toolbar inside scrollable list) + Backpack + Hotbar
        Column(modifier = Modifier.weight(0.95f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (!isCdda) {
                Text(stringResource(R.string.craft_armor_pack_hint), style = MaterialTheme.typography.labelSmall, color = MutedMist)
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    ArmorSlot.entries.filter { !it.cddaOnly }.forEach { armor ->
                        val s = hud.slots.getOrNull(armor.slotIndex)
                        val desc = if (s != null && !s.isEmpty) {
                            stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(s.itemId), s.count)
                        } else {
                            armor.label
                        }
                        val selectedWorn = inspectedSlotIndex == armor.slotIndex
                        val borderCol = when {
                            selectedWorn -> SolarGold
                            armor == ArmorSlot.BACK -> Color(0xFF38BDF8).copy(alpha = 0.7f)
                            else -> ArcaneAmethyst.copy(alpha = 0.6f)
                        }
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(ObsidianSlateDeep)
                                .border(if (selectedWorn) 2.dp else 1.dp, borderCol, RoundedCornerShape(6.dp))
                                .semantics { contentDescription = desc }
                                .testTag("armor_slot_${armor.name.lowercase()}")
                                .clickable {
                                    onSlotTap(armor.slotIndex) {}
                                },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (s != null && !s.isEmpty) {
                                PixelItemIcon(s.itemId, Modifier.size(30.dp))
                            } else {
                                Text(
                                    text = if (armor == ArmorSlot.BACK) "BK" else armor.label.take(1),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (armor == ArmorSlot.BACK) Color(0xFF38BDF8) else MutedMist,
                                    fontWeight = if (armor == ArmorSlot.BACK) FontWeight.Bold else FontWeight.Normal,
                                )
                            }
                        }
                    }
                }
            }
            if (isCdda && (moveModeActive || heldSlot != null)) {
                val heldIsFilthy = heldSlot != null && CddaClothingAndArmor.isFilthy(heldSlot)
                Text(
                    text = if (heldSlot != null) {
                        val rawName = ItemRegistry.nameOf(heldSlot.itemId)
                        val displayName = if (heldIsFilthy) stringResource(R.string.item_name_filthy, rawName) else rawName
                        stringResource(R.string.cdda_holding_banner, displayName, heldSlot.count)
                    } else {
                        stringResource(R.string.cdda_move_pick_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (heldIsFilthy) FilthyBrown else SolarGold,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag("cdda_move_hint"),
                )
                CddaGroundDropZone(
                    heldSlot = heldSlot,
                    onDropTap = {
                        heldSlotIndex?.let { idx -> pendingDropSlotIndex = idx }
                    },
                )
            }

            val inspectedIdx = inspectedSlotIndex
            val inspectedArmorDef = inspectedSlot?.let { ItemRegistry.get(it.itemId)?.armorSlot }
            val inspectedIsHeldHand = inspectedIdx != null && inspectedIdx == hud.selectedHotbarIndex && inspectedSlot != null
            val wearTimeStr = if (isCdda && inspectedSlot != null && !inspectingWorn && inspectedArmorDef != null) {
                val replacing = hud.slots.getOrNull(inspectedArmorDef.slotIndex) ?: InventorySlot()
                CddaTimedInventoryActions.formatSecondsShort(
                    CddaTimedInventoryActions.equipWearDuration(inspectedSlot.itemId, inspectedArmorDef, replacing, hud.cddaSpeed),
                )
            } else null
            val unequipTimeStr = if (isCdda && inspectingWorn && inspectedSlot != null && inspectedIdx != null) {
                val wornArmor = ArmorSlot.entries.find { it.slotIndex == inspectedIdx }
                wornArmor?.let {
                    CddaTimedInventoryActions.formatSecondsShort(
                        CddaTimedInventoryActions.unequipRemoveDuration(inspectedSlot.itemId, it, hud.cddaSpeed),
                    )
                }
            } else null
            val stowTimeStr = if (isCdda && inspectedIsHeldHand) {
                CddaTimedInventoryActions.formatSecondsShort(
                    CddaTimedInventoryActions.stowToPackDuration(inspectedSlot.itemId, inspectedSlot.count, hud.cddaSpeed),
                )
            } else null
            val dropTimeStr = if (isCdda && inspectedSlot != null && inspectedIdx != null) {
                CddaTimedInventoryActions.formatSecondsShort(
                    CddaTimedInventoryActions.dropItemDuration(
                        slotIndex = inspectedIdx,
                        selectedHotbarIndex = hud.selectedHotbarIndex,
                        itemId = inspectedSlot.itemId,
                        count = inspectedSlot.count,
                        cddaSpeed = hud.cddaSpeed,
                    ),
                )
            } else null

            val inspectedLiquid = if (isCdda && !inspectingWorn && inspectedSlot != null) {
                CddaLiquidSystem.inspectSlot(inspectedSlot)
            } else null
            val hasDisassemblySpec = isCdda && !inspectingWorn && inspectedSlot != null &&
                inspectedIdx != null && inspectedIdx in 0 until 36 &&
                CddaDisassemblyCatalog.specFor(inspectedSlot.itemId) != null
            val nearbyDropsProxy = remember(hud.nearbyGroundDrops) {
                hud.nearbyGroundDrops.map { d ->
                    object : PooledGroundDrop {
                        override val x: Float = 0f
                        override val y: Float = 0.5f
                        override val z: Float = 0f
                        override val itemId: Int = d.itemId
                        override var count: Int = d.count
                    }
                }
            }
            val disassembleCheck = if (hasDisassemblySpec) {
                CddaDisassemblyCatalog.checkDisassembly(
                    slots = slotArray,
                    slotIndex = inspectedIdx,
                    skills = playerSkillsSnapshot,
                    cddaSpeed = hud.cddaSpeed,
                    groundDrops = nearbyDropsProxy,
                )
            } else null
            val nonEmptyLiquidBlockReason = if (hasDisassemblySpec && inspectedLiquid != null &&
                !inspectedLiquid.isDiscreteBottle && !inspectedLiquid.isEmpty
            ) {
                "Empty ${inspectedLiquid.fluid?.label ?: "liquid"} before disassembling"
            } else null
            val disassembleEnabled = nonEmptyLiquidBlockReason == null && disassembleCheck is DisassemblyCheck.Ready
            val disassembleHint = nonEmptyLiquidBlockReason
                ?: (disassembleCheck as? DisassemblyCheck.Blocked)?.reason
            val canRepairInspectedTool = isCdda && !inspectingWorn && inspectedSlot != null &&
                inspectedIdx != null && inspectedIdx in 0 until 36 &&
                CddaToolRepairCatalog.isRepairableToolOrWeapon(inspectedSlot.itemId) &&
                (CddaToolRepairCatalog.conditionPair(inspectedSlot)?.let { it.first < it.second } == true)

            ItemInspectorBar(
                slot = inspectedSlot,
                emptyHint = stringResource(R.string.inspector_empty_pack),
                cardTag = "pack_item_inspector",
                nameTag = "pack_item_inspector_name",
                isCdda = isCdda,
                isWornSlot = inspectingWorn,
                ambientTempC = hud.weather.feelsLikeTempC.toFloat(),
                nearHeatSource = hud.nearCampfire || hud.weather.nearHeatSource,
                onWear = if (isCdda && inspectedSlot != null && !inspectingWorn && inspectedArmorDef != null && inspectedIdx != null) {
                    { onCommand(GameCommand.EquipOrUseSlot(inspectedIdx)) }
                } else null,
                wearTimeLabel = wearTimeStr,
                onStow = if (isCdda && inspectedIsHeldHand) {
                    { onCommand(GameCommand.StowHeldItem) }
                } else null,
                stowTimeLabel = stowTimeStr,
                onMove = if (isCdda && inspectedSlot != null) {
                    {
                        moveModeActive = true
                        heldSlotIndex = inspectedSlotIndex
                    }
                } else null,
                onUnload = if (isCdda && inspectedSlot != null) {
                    {
                        inspectedSlotIndex?.let { idx -> onCommand(GameCommand.UnloadSlot(idx)) }
                    }
                } else null,
                onReload = if (isCdda && inspectedSlot != null) {
                    {
                        inspectedSlotIndex?.let { idx -> onCommand(GameCommand.ReloadSlot(idx)) }
                    }
                } else null,
                onUnequip = if (isCdda && inspectingWorn && inspectedSlot != null) {
                    {
                        inspectedSlotIndex?.let { idx -> onCommand(GameCommand.UnequipSlot(idx)) }
                        inspectedSlotIndex = null
                    }
                } else null,
                unequipTimeLabel = unequipTimeStr,
                onDrop = if (isCdda && inspectedSlot != null) {
                    {
                        inspectedSlotIndex?.let { idx -> pendingDropSlotIndex = idx }
                    }
                } else null,
                dropTimeLabel = dropTimeStr,
                onDiscard = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null) {
                    {
                        onCommand(GameCommand.DiscardSlot(inspectedIdx))
                        if (heldSlotIndex == inspectedIdx) heldSlotIndex = null
                    }
                } else null,
                onReadBook = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    CddaBookCatalog.isBook(inspectedSlot.itemId)
                ) {
                    { onCommand(GameCommand.ReadBook(inspectedIdx)) }
                } else null,
                onClearJam = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    CddaFirearmSystem.isJammed(inspectedSlot)
                ) {
                    { onCommand(GameCommand.ClearFirearmJam(inspectedIdx)) }
                } else null,
                onCleanGun = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    inspectedSlot.itemId == ItemId.GUN_CLEANING_KIT
                ) {
                    { onCommand(GameCommand.CleanFirearm(inspectedIdx)) }
                } else null,
                onRepairGarment = if (isCdda && inspectedSlot != null && inspectedIdx != null &&
                    com.example.game.core.CddaClothingAndArmor.specFor(inspectedSlot.itemId) != null &&
                    (com.example.game.core.CddaClothingAndArmor.isShredded(inspectedSlot) ||
                        com.example.game.core.CddaClothingAndArmor.currentDurabilityFor(inspectedSlot) <
                        com.example.game.core.CddaClothingAndArmor.maxDurabilityFor(inspectedSlot))
                ) {
                    { onCommand(GameCommand.RepairGarment(inspectedIdx)) }
                } else null,
                onReinforceGarment = if (isCdda && inspectedSlot != null && inspectedIdx != null &&
                    com.example.game.core.CddaClothingAndArmor.specFor(inspectedSlot.itemId) != null &&
                    !com.example.game.core.CddaClothingAndArmor.isReinforced(inspectedSlot)
                ) {
                    { onCommand(GameCommand.ReinforceGarment(inspectedIdx)) }
                } else null,
                onFitGarment = if (isCdda && inspectedSlot != null && inspectedIdx != null &&
                    com.example.game.core.CddaClothingAndArmor.specFor(inspectedSlot.itemId) != null &&
                    com.example.game.core.CddaClothingAndArmor.isUnfitted(inspectedSlot)
                ) {
                    { onCommand(GameCommand.FitGarment(inspectedIdx)) }
                } else null,
                onWashFilthy = if (isCdda && inspectedSlot != null && inspectedIdx != null &&
                    CddaClothingAndArmor.isFilthy(inspectedSlot)
                ) {
                    { onCommand(GameCommand.WashFilthyGarment(inspectedIdx)) }
                } else null,
                washFilthyEnabled = if (isCdda && inspectedSlot != null && inspectedIdx != null &&
                    CddaClothingAndArmor.isFilthy(inspectedSlot)
                ) {
                    com.example.game.core.CddaHygieneRules.checkWashAction(
                        hud.slots.toTypedArray(),
                        inspectedIdx,
                    ) is com.example.game.core.WashActionCheck.Ready
                } else false,
                onDisassemble = if (hasDisassemblySpec) {
                    { onCommand(GameCommand.DisassembleSlot(inspectedIdx)) }
                } else null,
                disassembleEnabled = disassembleEnabled,
                disassembleHint = disassembleHint,
                onRepairTool = if (canRepairInspectedTool) {
                    { onCommand(GameCommand.RepairToolSlot(inspectedIdx)) }
                } else null,
                onUseRepairKit = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    inspectedSlot.itemId == ItemId.REPAIR_KIT
                ) {
                    { pendingRepairKitSlot = inspectedIdx }
                } else null,
                onUseSewingKit = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    inspectedSlot.itemId == ItemId.SEWING_KIT
                ) {
                    { pendingSewingKitSlot = inspectedIdx }
                } else null,
                onDrinkLiquid = if (isCdda && !inspectingWorn && inspectedIdx != null &&
                    inspectedLiquid != null && inspectedLiquid.domain == FluidDomain.POTABLE_CLASS && !inspectedLiquid.isEmpty
                ) {
                    { onCommand(GameCommand.DrinkLiquidSlot(inspectedIdx)) }
                } else null,
                onPourLiquid = if (isCdda && !inspectingWorn && inspectedIdx != null && inspectedIdx in 0 until 36 &&
                    inspectedLiquid != null && !inspectedLiquid.isEmpty
                ) {
                    { pendingDecantFromSlot = inspectedIdx }
                } else null,
                onModWeapon = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    inspectedIdx in 0 until 36 && CddaFirearmSystem.isFirearm(inspectedSlot.itemId)
                ) {
                    { pendingModWeaponSlot = inspectedIdx }
                } else null,
                onCycleFireMode = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    inspectedIdx in 0 until 36 &&
                    CddaFirearmSystem.supportedFireModes(inspectedSlot.itemId).size > 1
                ) {
                    { onCommand(GameCommand.CycleFireMode(inspectedIdx)) }
                } else null,
                onCycleAmmoVariant = if (isCdda && !inspectingWorn && inspectedSlot != null && inspectedIdx != null &&
                    inspectedIdx in 0 until 36 &&
                    CddaFirearmSystem.supportedAmmoVariants(inspectedSlot.itemId).size > 1
                ) {
                    { onCommand(GameCommand.CycleAmmoVariant(inspectedIdx)) }
                } else null,
                onToggleEarplugs = if (isCdda && !inspectingWorn && inspectedSlot != null &&
                    inspectedSlot.itemId == ItemId.EARPLUGS
                ) {
                    { onCommand(GameCommand.ToggleEarplugs) }
                } else null,
                earplugsActive = hud.bodyMedical.earplugsActive,
            )
            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val slotSize = 48.dp
                val slotGap = 6.dp
                val columns = ((maxWidth + slotGap) / (slotSize + slotGap)).toInt().coerceIn(4, 9)
                val backpackRows = remember(columns) { (9..35).chunked(columns) }
                val hotbarRows = remember(columns) { (0..8).chunked(columns) }

                LazyColumn(
                    modifier = Modifier.fillMaxSize().testTag("pack_inventory_list"),
                    verticalArrangement = Arrangement.spacedBy(slotGap),
                ) {
                    if (isCdda) {
                        item(key = "cdda_paper_doll") {
                            CddaPaperDollPanel(
                                hud = hud,
                                inspectedSlotIndex = inspectedSlotIndex,
                                heldMoveSlotIndex = heldSlotIndex,
                                heldMoveSlot = heldSlot,
                                onArmorSlotTap = { armor ->
                                    onSlotTap(armor.slotIndex) {}
                                },
                                onHeldHandTap = {
                                    onSlotTap(hud.selectedHotbarIndex) {}
                                },
                                onStowHeld = {
                                    onCommand(GameCommand.StowHeldItem)
                                },
                            )
                        }
                        item(key = "cdda_capacity_card") {
                            CddaCapacityCard(enc = hud.encumbrance)
                        }
                        item(key = "cdda_pack_toolbar") {
                            CddaPackToolbar(
                                moveModeActive = moveModeActive,
                                heldSlot = heldSlot,
                                activeSortMode = activeSortMode,
                                onToggleMoveMode = {
                                    if (moveModeActive || heldSlotIndex != null) {
                                        moveModeActive = false
                                        heldSlotIndex = null
                                    } else {
                                        moveModeActive = true
                                    }
                                },
                                onSort = { mode ->
                                    activeSortMode = mode
                                    heldSlotIndex = null
                                    onCommand(GameCommand.SortPack(mode))
                                },
                            )
                        }
                    }
                    // Backpack slots (9..35) wrapped cleanly at full 48dp size
                    items(backpackRows, key = { it.first() }) { rowIndices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(slotGap)) {
                            for (idx in rowIndices) {
                                val s = hud.slots.getOrNull(idx)
                                SlotBox(
                                    slot = s,
                                    selected = inspectedSlotIndex == idx,
                                    held = heldSlotIndex == idx,
                                    dropTarget = heldSlot != null && heldSlotIndex != idx,
                                    isCdda = isCdda,
                                    tag = "backpack_slot_$idx",
                                ) {
                                    onSlotTap(idx) { onCommand(GameCommand.EquipOrUseSlot(idx)) }
                                }
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(4.dp))
                        Text(stringResource(R.string.craft_hotbar_header), style = MaterialTheme.typography.labelSmall, color = VoidEmerald)
                    }
                    items(hotbarRows, key = { "hotbar_${it.first()}" }) { rowIndices ->
                        Row(horizontalArrangement = Arrangement.spacedBy(slotGap)) {
                            for (col in rowIndices) {
                                val s = hud.slots.getOrNull(col)
                                SlotBox(
                                    slot = s,
                                    selected = col == hud.selectedHotbarIndex,
                                    held = heldSlotIndex == col,
                                    dropTarget = heldSlot != null && heldSlotIndex != col,
                                    isCdda = isCdda,
                                    tag = "pack_hotbar_slot_$col",
                                ) {
                                    onSlotTap(col) { onCommand(GameCommand.SelectHotbar(col)) }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Right: Categorized Crafting
        Column(modifier = Modifier.weight(1.1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (isCdda) {
                val activeCraft = hud.activeCraft
                if (activeCraft != null) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.5.dp, SolarGold.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("cdda_active_craft_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = stringResource(
                                    R.string.craft_active_progress,
                                    activeCraft.recipeName,
                                    activeCraft.remainingSeconds,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.cdda_live_world_action_hint),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFFCA5A5),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(3.dp))
                                    .background(SteelSurface),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(activeCraft.progress.coerceIn(0f, 1f))
                                        .background(SolarGold),
                                )
                            }
                        }
                        if (isCdda) {
                            Button(
                                onClick = { onCommand(GameCommand.PauseActiveCraft) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = Color(0xFF0C4A6E),
                                    contentColor = CrispIvory,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_pause_craft"),
                            ) {
                                Text(
                                    text = "Pause",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                        Button(
                            onClick = { onCommand(GameCommand.CancelCraft) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SteelSurface,
                                contentColor = CrispIvory,
                            ),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_cancel_craft"),
                        ) {
                            Text(
                                text = stringResource(R.string.craft_cancel_action),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                hud.pausedCraft?.let { paused ->
                    if (isCdda) {
                        val pct = (paused.progressFraction * 100f).toInt()
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                                .border(1.dp, SolarGold.copy(alpha = 0.8f), RoundedCornerShape(6.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("cdda_paused_craft_bar"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = "Paused: ${paused.recipeName} ($pct%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = SolarGold,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { onCommand(GameCommand.ResumePausedCraft) },
                                enabled = hud.activeCraft == null,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidEmerald,
                                    contentColor = ObsidianSlateDeep,
                                    disabledContainerColor = SteelSurface,
                                    disabledContentColor = MutedMist,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_resume_paused_craft"),
                            ) {
                                Text("Resume", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                            Button(
                                onClick = { onCommand(GameCommand.DiscardPausedCraft) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SteelSurface,
                                    contentColor = CrispIvory,
                                ),
                                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_discard_paused_craft"),
                            ) {
                                Text("Discard", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
                if (hud.craftQueue.isNotEmpty()) {
                    val queueSummary = hud.craftQueue.joinToString(", ") { q ->
                        val disc = if (q.batchDiscountPercent > 0) " -${q.batchDiscountPercent}%" else ""
                        "${q.remainingUnits}× ${q.recipeName}$disc"
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.dp, Color(0xFF38BDF8).copy(alpha = 0.72f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp)
                            .testTag("cdda_craft_queue_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_craft_queue_header, queueSummary),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                        )
                        Button(
                            onClick = { onCommand(GameCommand.CancelCraftQueue) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = SteelSurface,
                                contentColor = CrispIvory,
                            ),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("btn_cancel_craft_queue"),
                        ) {
                            Text(
                                text = stringResource(R.string.cdda_craft_queue_clear),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val craftActive = !showGroundPanel && !showZonesPanel
                    val groundCount = hud.nearbyGroundDrops.size
                    val craftAccent = VoidEmerald
                    val groundAccent = Color(0xFF38BDF8)
                    val zoneAccent = SolarGold
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (craftActive) craftAccent.copy(alpha = 0.22f) else SteelSurface)
                            .border(1.5.dp, if (craftActive) craftAccent else SteelBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                showGroundPanel = false
                                showZonesPanel = false
                            }
                            .testTag("btn_right_pane_craft"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_right_tab_craft),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (craftActive) craftAccent else CrispIvory,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(1f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (showGroundPanel) groundAccent.copy(alpha = 0.22f) else SteelSurface)
                            .border(1.5.dp, if (showGroundPanel) groundAccent else SteelBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                showGroundPanel = true
                                showZonesPanel = false
                            }
                            .testTag("btn_right_pane_ground"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_right_tab_ground, groundCount),
                            style = MaterialTheme.typography.labelLarge,
                            color = if (showGroundPanel) groundAccent else if (groundCount > 0) SolarGold else CrispIvory,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Box(
                        modifier = Modifier
                            .height(48.dp)
                            .weight(0.9f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(if (showZonesPanel) zoneAccent.copy(alpha = 0.22f) else SteelSurface)
                            .border(1.5.dp, if (showZonesPanel) zoneAccent else SteelBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                showZonesPanel = true
                                showGroundPanel = false
                            }
                            .testTag("btn_right_pane_zones"),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Zones (${hud.zonesHud.zones.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (showZonesPanel) zoneAccent else CrispIvory,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (!showGroundPanel && !showZonesPanel) {
                    val lightReading = hud.ambientLight
                    val lightColor = Color(lightReading.tier.accentHex)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.dp, lightColor.copy(alpha = 0.6f), RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 4.dp)
                            .testTag("cdda_craft_light_bar"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "LIGHT: ${lightReading.tier.label}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = lightColor,
                        )
                        Text(
                            text = lightReading.sourceLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedMist,
                            modifier = Modifier.weight(1f),
                            maxLines = 1,
                        )
                        if (lightReading.blocksComplexTasks) {
                            Text(
                                text = "Complex blocked",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFEF4444),
                            )
                        } else {
                            val basicMult = lightReading.durationMultiplier(com.example.game.core.LightTaskKind.BASIC)
                            if (basicMult > 1f) {
                                Text(
                                    text = "Slow (${"%.2f".format(basicMult)}x)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarGold,
                                )
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        CddaCraftTab.entries.forEach { tab ->
                            val active = tab == selectedCddaTab
                            val accent = Color(0xFF38BDF8)
                            Box(
                                modifier = Modifier
                                    .height(48.dp)
                                    .weight(1f)
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(if (active) accent.copy(alpha = 0.25f) else SteelSurface)
                                    .border(1.dp, if (active) accent else SteelBorder, RoundedCornerShape(6.dp))
                                    .clickable { selectedCddaTab = tab }
                                    .testTag("cdda_craft_tab_${tab.name.lowercase()}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (active) accent else CrispIvory,
                                )
                            }
                        }
                    }
                }
            } else {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    CraftTab.entries.forEach { tab ->
                        val active = tab == selectedTab
                        val hasRecipes = remember(station, tab) {
                            ProgressionRegistry.recipesForStation(station, tab).isNotEmpty()
                        }
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .weight(1f)
                                .clip(RoundedCornerShape(6.dp))
                                .background(if (active) VoidEmerald.copy(alpha = 0.25f) else SteelSurface)
                                .border(1.dp, if (active) VoidEmerald else SteelBorder, RoundedCornerShape(6.dp))
                                .clickable { selectedTab = tab }
                                .testTag("craft_tab_${tab.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = when {
                                    active -> VoidEmerald
                                    hasRecipes -> CrispIvory
                                    else -> MutedMist
                                },
                            )
                        }
                    }
                }
            }
            val recipes = remember(isCdda, station, selectedTab, selectedCddaTab) {
                if (isCdda) CddaRecipeCatalog.recipesForTab(selectedCddaTab)
                else ProgressionRegistry.recipesForStation(station, selectedTab)
            }
            if (isCdda && showZonesPanel) {
                LazyColumn(
                    modifier = Modifier.weight(1f).testTag("zones_and_containers_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        ZonesAndAutoPickupCard(hud = hud, onCommand = onCommand)
                    }
                    item {
                        NestedContainerBrowserCard(
                            hud = hud,
                            selectedSlotIndex = inspectedSlotIndex,
                            onCommand = onCommand,
                        )
                    }
                }
            } else if (isCdda && showGroundPanel) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    NestedContainerBrowserCard(
                        hud = hud,
                        selectedSlotIndex = inspectedSlotIndex,
                        onCommand = onCommand,
                    )
                    CddaNearbyGroundPanel(
                        drops = hud.nearbyGroundDrops,
                        heldSlot = heldSlot,
                        onDropHeldHere = {
                            heldSlotIndex?.let { idx -> pendingDropSlotIndex = idx }
                        },
                        onPickupOne = { dropId -> onCommand(GameCommand.PickupGroundDrop(dropId)) },
                        onPickupAll = { onCommand(GameCommand.PickupAllGroundDrops) },
                        modifier = Modifier.weight(1f),
                    )
                }
            } else {
            LazyColumn(
                modifier = Modifier.weight(1f).testTag("craft_recipe_list"),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (isCdda && selectedCddaTab == CddaCraftTab.BUILD) {
                    cddaFurnitureBuildSection(
                        hud = hud,
                        slotArray = slotArray,
                        selectedCategory = selectedFurnitureCategory,
                        onSelectCategory = { selectedFurnitureCategory = it },
                        onSelectBlueprint = { bp ->
                            onCommand(GameCommand.EnterBlueprintPlacement(bp.id))
                            onCloseDrawer()
                        },
                    )
                }
                if (!isCdda && station == CraftStation.WORKBENCH && selectedTab == CraftTab.TOOLS) {
                    item(key = "enchant_bar") {
                        val heldSlot = hud.slots.getOrNull(hud.selectedHotbarIndex)
                        val heldDef = heldSlot?.let { ItemRegistry.get(it.itemId) }
                        val canHoldEnchant = heldDef != null &&
                            heldDef.toolType != ToolType.NONE &&
                            heldDef.toolType != ToolType.SWORD
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                                .border(1.dp, ArcaneAmethyst.copy(alpha = 0.7f), RoundedCornerShape(6.dp))
                                .padding(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            val enchantHeader = if (canHoldEnchant) {
                                if (heldSlot.enchant != ToolEnchant.NONE) {
                                    stringResource(
                                        R.string.craft_enchant_held_with_tag,
                                        heldDef.name,
                                        ToolEnchant.displayName(heldSlot.enchant),
                                    )
                                } else {
                                    stringResource(R.string.craft_enchant_held, heldDef.name)
                                }
                            } else {
                                stringResource(R.string.craft_enchant_select_tool)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = enchantHeader,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = ArcaneAmethyst,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = stringResource(R.string.craft_bookshelf_power, hud.bookshelfCount),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.bookshelfCount > 0) VoidEmerald else MutedMist,
                                    modifier = Modifier.testTag("bookshelf_power_badge"),
                                )
                            }
                            Text(
                                text = stringResource(R.string.craft_enchant_odds),
                                style = MaterialTheme.typography.labelSmall,
                                color = MutedMist,
                            )
                            val rollCosts = ProgressionRegistry.enchantRollCosts(hud.bookshelfCount)
                            val canRoll = InventoryOps.canAfford(slotArray, rollCosts)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = rollCosts.joinToString("  ") { ing ->
                                        val have = InventoryOps.countFor(slotArray, ing)
                                        "${InventoryOps.labelFor(ing)} $have/${ing.count}"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (canRoll) ArcaneAmethyst else MutedMist,
                                    modifier = Modifier.weight(1f),
                                )
                                Button(
                                    onClick = { onCommand(GameCommand.RollEnchantHeldTool) },
                                    enabled = canHoldEnchant && canRoll,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = ArcaneAmethyst,
                                        contentColor = ObsidianSlateDeep,
                                        disabledContainerColor = SteelSurface,
                                        disabledContentColor = MutedMist,
                                    ),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("btn_roll_enchant"),
                                ) {
                                    Text(
                                        text = stringResource(R.string.craft_roll_enchant),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
                if (!isCdda && recipes.isEmpty() && station == CraftStation.INVENTORY) {
                    item(key = "workbench_required_notice") {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                                .border(1.dp, SolarGold.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                .padding(14.dp)
                                .testTag("workbench_required_card"),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            PixelItemIcon(BlockId.CRAFT_TABLE.toInt(), Modifier.size(40.dp))
                            Text(
                                text = stringResource(R.string.craft_workbench_required_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = SolarGold,
                                fontWeight = FontWeight.Bold,
                            )
                            Text(
                                text = stringResource(R.string.craft_workbench_required_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MutedMist,
                            )
                            Button(
                                onClick = { selectedTab = CraftTab.BLOCKS },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = SolarGold,
                                    contentColor = ObsidianSlateDeep,
                                ),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("btn_goto_blocks_tab"),
                            ) {
                                Text(
                                    stringResource(R.string.craft_go_to_blocks),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
                if (isCdda && selectedCddaTab != CddaCraftTab.BUILD && (hud.stationBonuses.nearWorkbench || hud.stationBonuses.nearWoodenTable)) {
                    item(key = "cdda_station_bonus_banner") {
                        val badges = hud.stationBonuses.summaryBadges(
                            fabricationLevel = playerSkillsSnapshot.getLevel(com.example.game.core.SkillId.FABRICATION),
                            survivalLevel = playerSkillsSnapshot.getLevel(com.example.game.core.SkillId.SURVIVAL),
                        ).filter { it.startsWith("WORKBENCH") || it.startsWith("TABLE") }
                        if (badges.isNotEmpty()) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(VoidEmerald.copy(alpha = 0.14f), RoundedCornerShape(6.dp))
                                    .border(1.dp, VoidEmerald.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                                    .testTag("cdda_craft_station_bonus_banner"),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                badges.forEach { badge ->
                                    Text(
                                        text = badge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = VoidEmerald,
                                        fontWeight = FontWeight.Bold,
                                    )
                                }
                            }
                        }
                    }
                }
                items(recipes, key = { it.id }) { recipe ->
                    val cddaEntry = if (isCdda) CddaRecipeCatalog.findEntryById(recipe.id) else null
                    val requiresHeat = cddaEntry?.requiresHeat == true
                    val requiredBook = if (isCdda) CddaBookCatalog.requiredBooksForRecipe(recipe.id).firstOrNull() else null
                    val hasRequiredBook = !isCdda || CddaBookCatalog.isRecipeUnlockedByBooks(recipe.id, hud.tacticalHud.availableBookIds)
                    val effectiveIngredients = if (cddaEntry != null) {
                        cddaEntry.effectiveIngredients(hud.nearCampfire)
                    } else {
                        recipe.ingredients
                    }
                    val canCraft = InventoryOps.canAfford(slotArray, effectiveIngredients) && hasRequiredBook
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.dp, if (canCraft) VoidEmerald.copy(alpha = 0.65f) else SteelBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        PixelItemIcon(recipe.outputItemId, Modifier.size(34.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.craft_output_qty,
                                    ItemRegistry.nameOf(recipe.outputItemId),
                                    recipe.outputCount,
                                ),
                                style = MaterialTheme.typography.titleMedium,
                                color = if (hasRequiredBook) CrispIvory else MutedMist,
                            )
                            if (requiredBook != null) {
                                Text(
                                    text = if (hasRequiredBook) {
                                        stringResource(R.string.cdda_book_nearby_badge, requiredBook.title)
                                    } else {
                                        stringResource(R.string.cdda_book_missing_badge, requiredBook.title)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hasRequiredBook) VoidEmerald else SolarGold,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.testTag("recipe_book_badge_${recipe.id}"),
                                )
                            }
                            Text(
                                text = effectiveIngredients.joinToString("  ") { ing ->
                                    val have = InventoryOps.countFor(slotArray, ing)
                                    "${InventoryOps.labelFor(ing)} $have/${ing.count}"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (canCraft) VoidEmerald else MutedMist,
                            )
                            if (requiresHeat) {
                                Text(
                                    text = if (hud.nearCampfire) {
                                        stringResource(R.string.craft_heat_campfire_ready)
                                    } else {
                                        stringResource(R.string.craft_heat_needs_fuel)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (hud.nearCampfire) VoidEmerald else SolarGold,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            val rSpec = cddaEntry?.skillSpec
                            if (rSpec != null) {
                                val benchBonus = hud.stationBonuses.craftSuccessBonus(
                                    cddaEntry.tab,
                                    rSpec.skill,
                                    playerSkillsSnapshot.getLevel(rSpec.skill),
                                )
                                val preview = SkillActionResolver.preview(rSpec, playerSkillsSnapshot, successBonus = benchBonus)
                                Text(
                                    text = stringResource(
                                        R.string.skill_recipe_tag_diff,
                                        rSpec.skill.label,
                                        rSpec.difficulty,
                                        preview.successPercent,
                                        preview.retentionPercent,
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SolarGold,
                                )
                                if (rSpec.requiredProficiencies.isNotEmpty()) {
                                    val profLine = rSpec.requiredProficiencies.joinToString(" · ") { prof ->
                                        if (playerSkillsSnapshot.isMastered(prof)) "✓ ${prof.label}"
                                        else "⚠ ${prof.label}"
                                    }
                                    val penaltyNote = if (preview.hasMissingProficiency) {
                                        stringResource(R.string.skill_recipe_missing_penalty, preview.delaySeconds)
                                    } else ""
                                    Text(
                                        text = "$profLine$penaltyNote",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (preview.hasMissingProficiency) androidx.compose.ui.graphics.Color(0xFFFBBF24) else VoidEmerald,
                                    )
                                }
                            }
                        }
                        val busyCrafting = isCdda && hud.activeCraft != null
                        if (isCdda) {
                            val maxAffordable = if (hasRequiredBook && effectiveIngredients.isNotEmpty()) {
                                effectiveIngredients.minOf { ing ->
                                    InventoryOps.countFor(slotArray, ing) / ing.count.coerceAtLeast(1)
                                }.coerceIn(0, 20)
                            } else {
                                0
                            }
                            Column(
                                horizontalAlignment = Alignment.End,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Button(
                                    onClick = { onCommand(GameCommand.Craft(recipe.id, station)) },
                                    enabled = canCraft && !busyCrafting,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = VoidEmerald,
                                        contentColor = ObsidianSlateDeep,
                                        disabledContainerColor = SteelSurface,
                                        disabledContentColor = MutedMist,
                                    ),
                                    modifier = Modifier.height(48.dp).testTag("craft_${recipe.id}"),
                                ) {
                                    Text(stringResource(R.string.craft_action), style = MaterialTheme.typography.labelLarge)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Button(
                                        onClick = { onCommand(GameCommand.CraftBatch(recipe.id, station, 3)) },
                                        enabled = canCraft,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF0C4A6E),
                                            contentColor = CrispIvory,
                                            disabledContainerColor = SteelSurface,
                                            disabledContentColor = MutedMist,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("craft_batch_3_${recipe.id}"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.cdda_batch_x3),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Button(
                                        onClick = { onCommand(GameCommand.CraftBatch(recipe.id, station, 5)) },
                                        enabled = canCraft,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color(0xFF0C4A6E),
                                            contentColor = CrispIvory,
                                            disabledContainerColor = SteelSurface,
                                            disabledContentColor = MutedMist,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("craft_batch_5_${recipe.id}"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.cdda_batch_x5),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            onCommand(
                                                GameCommand.CraftBatch(
                                                    recipe.id,
                                                    station,
                                                    maxAffordable.coerceAtLeast(1),
                                                ),
                                            )
                                        },
                                        enabled = canCraft && maxAffordable >= 1,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = SolarGold.copy(alpha = 0.25f),
                                            contentColor = SolarGold,
                                            disabledContainerColor = SteelSurface,
                                            disabledContentColor = MutedMist,
                                        ),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("craft_batch_max_${recipe.id}"),
                                    ) {
                                        Text(
                                            text = stringResource(R.string.cdda_batch_max),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                        )
                                    }
                                }
                                if (!canCraft && hasRequiredBook) {
                                    val subPlan = remember(recipe.id, slotArray, hud.tacticalHud.availableBookIds, hud.nearCampfire) {
                                        com.example.game.core.CddaCraftQueueManager.resolveSubCraftPlan(
                                            targetRecipeId = recipe.id,
                                            slots = slotArray,
                                            availableBookIds = hud.tacticalHud.availableBookIds,
                                            nearCampfire = hud.nearCampfire,
                                        )
                                    }
                                    if (!subPlan.isNullOrEmpty()) {
                                        Button(
                                            onClick = { onCommand(GameCommand.AutoQueueSubCrafts(recipe.id, station)) },
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = Color(0xFF0284C7),
                                                contentColor = CrispIvory,
                                            ),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("btn_auto_queue_parts_${recipe.id}"),
                                        ) {
                                            Text(
                                                text = "Auto-Queue Parts",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            Button(
                                onClick = { onCommand(GameCommand.Craft(recipe.id, station)) },
                                enabled = canCraft && !busyCrafting,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = VoidEmerald,
                                    contentColor = ObsidianSlateDeep,
                                    disabledContainerColor = SteelSurface,
                                    disabledContentColor = MutedMist,
                                ),
                                modifier = Modifier.height(48.dp).testTag("craft_${recipe.id}"),
                            ) {
                                Text(stringResource(R.string.craft_action), style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }
                if (!isCdda && station == CraftStation.INVENTORY && recipes.isNotEmpty()) {
                    val lockedCount = ProgressionRegistry.recipes.count {
                        it.tab == selectedTab && it.requiredStation == CraftStation.WORKBENCH
                    }
                    if (lockedCount > 0) {
                        item(key = "workbench_more_hint") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                                    .border(1.dp, SolarGold.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                                    .padding(10.dp)
                                    .testTag("workbench_locked_hint"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                PixelItemIcon(BlockId.CRAFT_TABLE.toInt(), Modifier.size(28.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = stringResource(R.string.craft_more_at_workbench, lockedCount),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SolarGold,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text(
                                        text = stringResource(R.string.craft_more_at_workbench_body),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MutedMist,
                                    )
                                }
                            }
                        }
                    }
                }
            }
            }
        }
    }
}

@Composable
private fun CddaCapacityCard(enc: CddaEncumbranceHudState) {
    val weightColor = when {
        enc.overburdened -> Color(0xFFEF4444)
        enc.weightRatio >= 0.80f -> SolarGold
        else -> VoidEmerald
    }
    val volumeColor = when {
        enc.overVolume -> Color(0xFFEF4444)
        enc.volumeRatio >= 0.85f -> SolarGold
        else -> Color(0xFF38BDF8)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
            .border(1.5.dp, if (enc.overburdened || enc.overVolume) Color(0xFFEF4444) else SteelBorder, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("cdda_capacity_card"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.cdda_weight_label,
                    CddaWeightAndEncumbrance.formatWeight(enc.carriedWeightGrams),
                    CddaWeightAndEncumbrance.formatWeight(enc.weightCapacityGrams),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = weightColor,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(R.string.cdda_str_badge, enc.strength),
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(SteelSurface)
                .testTag("cdda_weight_bar"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(enc.weightRatio.coerceIn(0f, 1f))
                    .background(weightColor),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(
                    R.string.cdda_volume_label,
                    CddaWeightAndEncumbrance.formatVolume(enc.carriedVolumeMl),
                    CddaWeightAndEncumbrance.formatVolume(enc.totalVolumeCapacityMl),
                ),
                style = MaterialTheme.typography.labelSmall,
                color = volumeColor,
                fontWeight = FontWeight.Bold,
            )
            if (enc.overburdened) {
                Text(
                    text = stringResource(R.string.cdda_pack_overburdened, enc.moveCostPenalty),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.Bold,
                )
            } else if (enc.overVolume) {
                Text(
                    text = stringResource(R.string.cdda_pack_over_volume),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFFEF4444),
                    fontWeight = FontWeight.Bold,
                )
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(SteelSurface)
                .testTag("cdda_volume_bar"),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxHeight()
                    .fillMaxWidth(enc.volumeRatio.coerceIn(0f, 1f))
                    .background(volumeColor),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth().testTag("cdda_limb_enc_row"),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            val badges = listOf(
                "HD" to enc.headEnc,
                "TO" to enc.torsoEnc,
                "LG" to enc.legsEnc,
                "FT" to enc.feetEnc,
            )
            badges.forEach { (label, value) ->
                val badgeColor = when {
                    value >= 25 -> Color(0xFFEF4444)
                    value >= 12 -> SolarGold
                    else -> VoidEmerald
                }
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .background(SteelSurface, RoundedCornerShape(4.dp))
                        .border(1.dp, badgeColor.copy(alpha = 0.65f), RoundedCornerShape(4.dp))
                        .padding(vertical = 2.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = stringResource(R.string.cdda_limb_enc_badge, label, value),
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun SlotBox(
    slot: InventorySlot?,
    selected: Boolean,
    held: Boolean = false,
    dropTarget: Boolean = false,
    isCdda: Boolean = false,
    tag: String,
    onClick: () -> Unit,
) {
    val slotDesc = if (slot != null && !slot.isEmpty) {
        stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(slot.itemId), slot.count)
    } else {
        stringResource(R.string.craft_slot_empty)
    }
    val perishable = isCdda && slot != null && !slot.isEmpty && FoodSpoilageEngine.isPerishable(slot.itemId)
    val isFilthy = slot != null && !slot.isEmpty && CddaClothingAndArmor.isFilthy(slot)
    val freshnessTier = if (perishable) FoodSpoilageEngine.tierFor(slot) else FreshnessTier.STABLE
    val borderColor = when {
        held -> SolarGold
        dropTarget -> Color(0xFF38BDF8).copy(alpha = 0.72f)
        freshnessTier == FreshnessTier.ROTTEN -> Color(0xFFEF4444)
        isFilthy -> FilthyBrown
        selected -> VoidEmerald
        else -> SteelBorder
    }
    val bgColor = if (held) SolarGold.copy(alpha = 0.22f) else ObsidianSlateDeep
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(bgColor)
            .border(if (held || selected || dropTarget) 2.dp else 1.dp, borderColor, RoundedCornerShape(6.dp))
            .semantics { contentDescription = slotDesc }
            .testTag(tag)
            .clickable(onClick = onClick),
    ) {
        if (slot != null && !slot.isEmpty) {
            PixelItemIcon(slot.itemId, Modifier.size(30.dp).align(Alignment.Center))
            if (isFilthy) {
                Text(
                    text = stringResource(R.string.slot_filthy_tag),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 2.dp, top = 2.dp)
                        .background(FilthyBrown, RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.dp),
                )
            }
            if (perishable) {
                val frac = FoodSpoilageEngine.freshnessFraction(slot)
                val barColor = Color(freshnessTier.accentHex)
                Box(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .height(3.dp)
                        .background(SteelSurface),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(if (freshnessTier == FreshnessTier.ROTTEN) 1f else frac.coerceIn(0.06f, 1f))
                            .background(barColor),
                    )
                }
                if (freshnessTier == FreshnessTier.ROTTEN) {
                    Text(
                        text = stringResource(R.string.slot_rotten_tag),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(start = 2.dp, top = 3.dp)
                            .background(Color(0xFFDC2626), RoundedCornerShape(3.dp))
                            .padding(horizontal = 2.dp),
                    )
                }
            }
            if (slot.count > 1) {
                Text(
                    "${slot.count}",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.align(Alignment.BottomEnd).padding(end = 3.dp, bottom = 1.dp),
                )
            }
        }
    }
}
