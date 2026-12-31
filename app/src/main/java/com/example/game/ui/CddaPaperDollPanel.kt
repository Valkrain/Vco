package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.ArmorSlot
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaTimedInventoryActions
import com.example.game.core.HudSnapshot
import com.example.game.core.InventorySlot
import com.example.game.core.ItemRegistry
import com.example.game.core.StealthAlertLevel
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

private val PaperDollInk = Color(0xFF0F172A)
private val PackCyan = Color(0xFF38BDF8)

/**
 * Interactive cel-shaded CDDA Paper Doll showing worn body slots (HEAD, BACK, CHEST, LEGS, FEET)
 * plus the actively HELD / WIELDED hand slot, live zombie threat warning, and a quick STOW action.
 *
 * Matches the bold ink-outlined cel-shaded silhouette style used in [BodyMedicalDrawerContent].
 */
@Composable
internal fun CddaPaperDollPanel(
    hud: HudSnapshot,
    inspectedSlotIndex: Int?,
    heldMoveSlotIndex: Int?,
    heldMoveSlot: InventorySlot?,
    onArmorSlotTap: (ArmorSlot) -> Unit,
    onHeldHandTap: () -> Unit,
    onStowHeld: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val headSlot = hud.slots.getOrNull(ArmorSlot.HELMET.slotIndex)
    val baseTorsoSlot = hud.slots.getOrNull(ArmorSlot.BASE_TORSO.slotIndex)
    val chestSlot = hud.slots.getOrNull(ArmorSlot.CHEST.slotIndex)
    val outerTorsoSlot = hud.slots.getOrNull(ArmorSlot.OUTER_TORSO.slotIndex)
    val handsSlot = hud.slots.getOrNull(ArmorSlot.HANDS.slotIndex)
    val backSlot = hud.slots.getOrNull(ArmorSlot.BACK.slotIndex)
    val legsSlot = hud.slots.getOrNull(ArmorSlot.LEGS.slotIndex)
    val bootsSlot = hud.slots.getOrNull(ArmorSlot.BOOTS.slotIndex)
    val handSlot = hud.slots.getOrNull(hud.selectedHotbarIndex)
    val hasHandItem = handSlot != null && !handSlot.isEmpty

    val totalDef = CddaClothingAndArmor.computeCombinedArmorDefense(hud.slots.toTypedArray()).roundToInt()
    val threatActive = hud.stealthState.activeZombieCount > 0 &&
        (hud.stealthState.alertLevel == StealthAlertLevel.SPOTTED || hud.stealthState.alertLevel == StealthAlertLevel.INVESTIGATED)
    val alertZombies = if (threatActive) hud.stealthState.activeZombieCount else 0
    val busyAction = hud.activeCraft != null
    val stowSeconds = if (hasHandItem) {
        CddaTimedInventoryActions.stowToPackDuration(
            itemId = handSlot.itemId,
            count = handSlot.count,
            cddaSpeed = hud.cddaSpeed,
        )
    } else 0f

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(
                width = 1.5.dp,
                color = if (alertZombies > 0) CrimsonHeart.copy(alpha = 0.85f) else SteelBorder,
                shape = RoundedCornerShape(8.dp),
            )
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag("paper_doll_panel"),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        // Header: Paper Doll title + Armor Def / Threat Alert badge
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.paper_doll_title),
                style = MaterialTheme.typography.labelSmall,
                color = CrispIvory,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (alertZombies > 0) {
                    Text(
                        text = stringResource(R.string.paper_doll_threat_badge, alertZombies),
                        style = MaterialTheme.typography.labelSmall,
                        color = CrimsonHeart,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .background(CrimsonHeart.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .border(1.dp, CrimsonHeart.copy(alpha = 0.75f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                            .testTag("paper_doll_threat_badge"),
                    )
                }
                Text(
                    text = stringResource(R.string.paper_doll_def_badge, totalDef),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (totalDef > 0) VoidEmerald else MutedMist,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        // Main 3-column Paper Doll body: Left slots | Cel-Shaded Silhouette | Right slots
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Left column: HEAD, BACK, LEGS
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PaperDollArmorSlotBox(
                    armor = ArmorSlot.HELMET,
                    shortCode = stringResource(R.string.paper_doll_slot_head),
                    slot = headSlot,
                    selected = inspectedSlotIndex == ArmorSlot.HELMET.slotIndex,
                    moving = heldMoveSlotIndex == ArmorSlot.HELMET.slotIndex,
                    acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.HELMET,
                    accent = ArcaneAmethyst,
                    onClick = { onArmorSlotTap(ArmorSlot.HELMET) },
                )
                PaperDollArmorSlotBox(
                    armor = ArmorSlot.BACK,
                    shortCode = stringResource(R.string.paper_doll_slot_back),
                    slot = backSlot,
                    selected = inspectedSlotIndex == ArmorSlot.BACK.slotIndex,
                    moving = heldMoveSlotIndex == ArmorSlot.BACK.slotIndex,
                    acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.BACK,
                    accent = PackCyan,
                    onClick = { onArmorSlotTap(ArmorSlot.BACK) },
                )
                PaperDollArmorSlotBox(
                    armor = ArmorSlot.LEGS,
                    shortCode = stringResource(R.string.paper_doll_slot_legs),
                    slot = legsSlot,
                    selected = inspectedSlotIndex == ArmorSlot.LEGS.slotIndex,
                    moving = heldMoveSlotIndex == ArmorSlot.LEGS.slotIndex,
                    acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.LEGS,
                    accent = ArcaneAmethyst,
                    onClick = { onArmorSlotTap(ArmorSlot.LEGS) },
                )
            }

            // Center cel-shaded survivor silhouette reflecting worn & held gear
            Canvas(
                modifier = Modifier
                    .width(92.dp)
                    .height(144.dp),
            ) {
                drawPaperDollSilhouette(
                    hasHead = headSlot != null && !headSlot.isEmpty,
                    hasChest = chestSlot != null && !chestSlot.isEmpty,
                    hasBack = backSlot != null && !backSlot.isEmpty,
                    hasLegs = legsSlot != null && !legsSlot.isEmpty,
                    hasBoots = bootsSlot != null && !bootsSlot.isEmpty,
                    hasHeld = hasHandItem,
                    highlightedSlotIndex = inspectedSlotIndex,
                    selectedHotbarIndex = hud.selectedHotbarIndex,
                )
            }

            // Right column: CHEST, HELD (Hand), FEET
            Column(
                verticalArrangement = Arrangement.spacedBy(4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                PaperDollArmorSlotBox(
                    armor = ArmorSlot.CHEST,
                    shortCode = stringResource(R.string.paper_doll_slot_chest),
                    slot = chestSlot,
                    selected = inspectedSlotIndex == ArmorSlot.CHEST.slotIndex,
                    moving = heldMoveSlotIndex == ArmorSlot.CHEST.slotIndex,
                    acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.CHEST,
                    accent = ArcaneAmethyst,
                    onClick = { onArmorSlotTap(ArmorSlot.CHEST) },
                )
                PaperDollHeldHandSlotBox(
                    slot = handSlot,
                    selected = inspectedSlotIndex == hud.selectedHotbarIndex,
                    moving = heldMoveSlotIndex == hud.selectedHotbarIndex,
                    dropTarget = heldMoveSlot != null && heldMoveSlotIndex != hud.selectedHotbarIndex,
                    onClick = onHeldHandTap,
                )
                PaperDollArmorSlotBox(
                    armor = ArmorSlot.BOOTS,
                    shortCode = stringResource(R.string.paper_doll_slot_feet),
                    slot = bootsSlot,
                    selected = inspectedSlotIndex == ArmorSlot.BOOTS.slotIndex,
                    moving = heldMoveSlotIndex == ArmorSlot.BOOTS.slotIndex,
                    acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.BOOTS,
                    accent = ArcaneAmethyst,
                    onClick = { onArmorSlotTap(ArmorSlot.BOOTS) },
                )
            }
        }

        // Extra CDDA clothing layers: Base (Undershirt), Outer (Coat/Jacket), Hands (Gloves)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PaperDollArmorSlotBox(
                armor = ArmorSlot.BASE_TORSO,
                shortCode = stringResource(R.string.paper_doll_slot_base),
                slot = baseTorsoSlot,
                selected = inspectedSlotIndex == ArmorSlot.BASE_TORSO.slotIndex,
                moving = heldMoveSlotIndex == ArmorSlot.BASE_TORSO.slotIndex,
                acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.BASE_TORSO,
                accent = Color(0xFF34D399),
                onClick = { onArmorSlotTap(ArmorSlot.BASE_TORSO) },
            )
            PaperDollArmorSlotBox(
                armor = ArmorSlot.OUTER_TORSO,
                shortCode = stringResource(R.string.paper_doll_slot_outer),
                slot = outerTorsoSlot,
                selected = inspectedSlotIndex == ArmorSlot.OUTER_TORSO.slotIndex,
                moving = heldMoveSlotIndex == ArmorSlot.OUTER_TORSO.slotIndex,
                acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.OUTER_TORSO,
                accent = SolarGold,
                onClick = { onArmorSlotTap(ArmorSlot.OUTER_TORSO) },
            )
            PaperDollArmorSlotBox(
                armor = ArmorSlot.HANDS,
                shortCode = stringResource(R.string.paper_doll_slot_hands),
                slot = handsSlot,
                selected = inspectedSlotIndex == ArmorSlot.HANDS.slotIndex,
                moving = heldMoveSlotIndex == ArmorSlot.HANDS.slotIndex,
                acceptsHeld = heldMoveSlot != null && ItemRegistry.get(heldMoveSlot.itemId)?.armorSlot == ArmorSlot.HANDS,
                accent = PackCyan,
                onClick = { onArmorSlotTap(ArmorSlot.HANDS) },
            )
        }

        // Bottom strip: currently held readout + quick timed STOW button
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            val handIsFilthy = hasHandItem && CddaClothingAndArmor.isFilthy(handSlot)
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (hasHandItem) {
                        val rawName = ItemRegistry.nameOf(handSlot.itemId)
                        val displayName = if (handIsFilthy) stringResource(R.string.item_name_filthy, rawName) else rawName
                        stringResource(R.string.paper_doll_held_label, displayName)
                    } else {
                        stringResource(R.string.paper_doll_held_empty)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        handIsFilthy -> FilthyBrown
                        hasHandItem -> VoidEmerald
                        else -> MutedMist
                    },
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(R.string.paper_doll_live_time_hint),
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (hasHandItem) {
                Button(
                    onClick = onStowHeld,
                    enabled = !busyAction,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PackCyan.copy(alpha = 0.22f),
                        contentColor = PackCyan,
                        disabledContainerColor = SteelSurface,
                        disabledContentColor = MutedMist,
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("btn_paper_doll_stow"),
                ) {
                    Text(
                        text = stringResource(
                            R.string.paper_doll_stow_btn,
                            CddaTimedInventoryActions.formatSecondsShort(stowSeconds),
                        ),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaperDollArmorSlotBox(
    armor: ArmorSlot,
    shortCode: String,
    slot: InventorySlot?,
    selected: Boolean,
    moving: Boolean,
    acceptsHeld: Boolean,
    accent: Color,
    onClick: () -> Unit,
) {
    val filled = slot != null && !slot.isEmpty
    val isFilthy = filled && CddaClothingAndArmor.isFilthy(slot)
    val desc = if (filled) {
        stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(slot.itemId), slot.count)
    } else {
        armor.label
    }
    val borderCol = when {
        moving -> SolarGold
        acceptsHeld -> VoidEmerald
        selected -> SolarGold
        isFilthy -> FilthyBrown
        filled -> accent.copy(alpha = 0.85f)
        else -> accent.copy(alpha = 0.45f)
    }
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(if (moving) SolarGold.copy(alpha = 0.22f) else ObsidianSlatePanel)
            .border(if (moving || acceptsHeld || selected) 2.dp else 1.25.dp, borderCol, RoundedCornerShape(6.dp))
            .semantics { contentDescription = desc }
            .testTag("armor_slot_${armor.name.lowercase()}")
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (filled) {
            PixelItemIcon(slot.itemId, Modifier.size(28.dp))
            val armorSpec = com.example.game.core.CddaClothingAndArmor.specFor(slot.itemId)
            if (armorSpec != null) {
                val cond = com.example.game.core.CddaClothingAndArmor.conditionOf(slot)
                Text(
                    text = cond.shortTag,
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(cond.accentHex),
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .background(ObsidianSlateDeep.copy(alpha = 0.88f), RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.dp),
                )
            }
            if (isFilthy) {
                Text(
                    text = stringResource(R.string.slot_filthy_tag),
                    style = MaterialTheme.typography.labelSmall,
                    color = ObsidianSlateDeep,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .background(FilthyBrown, RoundedCornerShape(3.dp))
                        .padding(horizontal = 2.dp),
                )
            }
            Text(
                text = shortCode,
                style = MaterialTheme.typography.labelSmall,
                color = if (isFilthy) FilthyBrown else accent,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(ObsidianSlateDeep.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 3.dp),
            )
        } else {
            Text(
                text = shortCode,
                style = MaterialTheme.typography.labelSmall,
                color = if (armor == ArmorSlot.BACK) PackCyan else MutedMist,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PaperDollHeldHandSlotBox(
    slot: InventorySlot?,
    selected: Boolean,
    moving: Boolean,
    dropTarget: Boolean,
    onClick: () -> Unit,
) {
    val filled = slot != null && !slot.isEmpty
    val desc = if (filled) {
        stringResource(R.string.paper_doll_held_cd, ItemRegistry.nameOf(slot.itemId))
    } else {
        stringResource(R.string.paper_doll_held_empty)
    }
    val borderCol = when {
        moving -> SolarGold
        dropTarget -> VoidEmerald
        selected -> VoidEmerald
        else -> VoidEmerald.copy(alpha = 0.6f)
    }
    Box(
        modifier = Modifier
            .size(width = 56.dp, height = 48.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(
                if (moving) SolarGold.copy(alpha = 0.22f)
                else VoidEmerald.copy(alpha = if (filled) 0.14f else 0.06f),
            )
            .border(if (moving || dropTarget || selected) 2.dp else 1.25.dp, borderCol, RoundedCornerShape(6.dp))
            .semantics { contentDescription = desc }
            .testTag("paper_doll_held_slot")
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (filled) {
            PixelItemIcon(slot.itemId, Modifier.size(28.dp))
            Text(
                text = stringResource(R.string.paper_doll_slot_hand),
                style = MaterialTheme.typography.labelSmall,
                color = VoidEmerald,
                fontWeight = FontWeight.Bold,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .background(ObsidianSlateDeep.copy(alpha = 0.85f), RoundedCornerShape(3.dp))
                    .padding(horizontal = 3.dp),
            )
        } else {
            Text(
                text = stringResource(R.string.paper_doll_slot_hand),
                style = MaterialTheme.typography.labelSmall,
                color = VoidEmerald,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

private fun DrawScope.drawPaperDollSilhouette(
    hasHead: Boolean,
    hasChest: Boolean,
    hasBack: Boolean,
    hasLegs: Boolean,
    hasBoots: Boolean,
    hasHeld: Boolean,
    highlightedSlotIndex: Int?,
    selectedHotbarIndex: Int,
) {
    val w = size.width
    val h = size.height
    val cx = w * 0.5f
    val strokeW = 2.dp.toPx()
    val bareFill = Color(0xFF334155)
    val wornArmorFill = Color(0xFF6366F1)
    val wornPackFill = Color(0xFF0EA5E9)
    val heldFill = Color(0xFF10B981)
    val hiFill = Color(0xFFF59E0B)

    fun partFill(worn: Boolean, slotIdx: Int, baseWornColor: Color = wornArmorFill): Color = when {
        highlightedSlotIndex == slotIdx -> hiFill
        worn -> baseWornColor
        else -> bareFill
    }

    fun celBlock(left: Float, top: Float, bw: Float, bh: Float, fill: Color, radius: Float = 5.dp.toPx()) {
        drawRoundRect(
            color = fill,
            topLeft = Offset(left, top),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(radius, radius),
        )
        // Cel highlight band on top-left
        drawRoundRect(
            color = Color.White.copy(alpha = 0.16f),
            topLeft = Offset(left + strokeW, top + strokeW),
            size = Size((bw - strokeW * 2f).coerceAtLeast(1f), (bh * 0.28f).coerceAtLeast(1f)),
            cornerRadius = CornerRadius(radius * 0.6f, radius * 0.6f),
        )
        drawRoundRect(
            color = PaperDollInk,
            topLeft = Offset(left, top),
            size = Size(bw, bh),
            cornerRadius = CornerRadius(radius, radius),
            style = Stroke(width = strokeW),
        )
    }

    // Connector callout lines to the 6 surrounding slots
    val lineColor = Color(0xFF475569).copy(alpha = 0.7f)
    drawLine(lineColor, Offset(0f, h * 0.16f), Offset(cx - w * 0.14f, h * 0.16f), strokeWidth = 1.2.dp.toPx()) // HEAD
    drawLine(lineColor, Offset(0f, h * 0.44f), Offset(cx - w * 0.24f, h * 0.40f), strokeWidth = 1.2.dp.toPx()) // BACK
    drawLine(lineColor, Offset(0f, h * 0.76f), Offset(cx - w * 0.16f, h * 0.72f), strokeWidth = 1.2.dp.toPx()) // LEGS
    drawLine(lineColor, Offset(w, h * 0.30f), Offset(cx + w * 0.18f, h * 0.34f), strokeWidth = 1.2.dp.toPx()) // CHEST
    drawLine(lineColor, Offset(w, h * 0.54f), Offset(cx + w * 0.30f, h * 0.54f), strokeWidth = 1.2.dp.toPx()) // HELD
    drawLine(lineColor, Offset(w, h * 0.88f), Offset(cx + w * 0.16f, h * 0.88f), strokeWidth = 1.2.dp.toPx()) // FEET

    // Backpack silhouette behind shoulders (if worn or highlighted)
    if (hasBack || highlightedSlotIndex == ArmorSlot.BACK.slotIndex) {
        val packW = w * 0.46f
        val packH = h * 0.27f
        celBlock(
            left = cx - packW * 0.5f - w * 0.05f,
            top = h * 0.27f,
            bw = packW,
            bh = packH,
            fill = partFill(hasBack, ArmorSlot.BACK.slotIndex, wornPackFill),
            radius = 6.dp.toPx(),
        )
    }

    // Head
    val headW = w * 0.28f
    val headH = h * 0.17f
    celBlock(
        left = cx - headW * 0.5f,
        top = h * 0.06f,
        bw = headW,
        bh = headH,
        fill = partFill(hasHead, ArmorSlot.HELMET.slotIndex),
        radius = 7.dp.toPx(),
    )

    // Torso (Chest)
    val torsoW = w * 0.34f
    val torsoH = h * 0.30f
    celBlock(
        left = cx - torsoW * 0.5f,
        top = h * 0.25f,
        bw = torsoW,
        bh = torsoH,
        fill = partFill(hasChest, ArmorSlot.CHEST.slotIndex),
        radius = 6.dp.toPx(),
    )

    // Left Arm (non-dominant)
    val armW = w * 0.13f
    val armH = h * 0.28f
    celBlock(
        left = cx - torsoW * 0.5f - armW - 2.dp.toPx(),
        top = h * 0.26f,
        bw = armW,
        bh = armH,
        fill = if (hasChest) wornArmorFill.copy(alpha = 0.85f) else bareFill,
        radius = 4.dp.toPx(),
    )

    // Right Arm + Held Hand highlight
    val rightArmLeft = cx + torsoW * 0.5f + 2.dp.toPx()
    celBlock(
        left = rightArmLeft,
        top = h * 0.26f,
        bw = armW,
        bh = armH * 0.72f,
        fill = if (hasChest) wornArmorFill.copy(alpha = 0.85f) else bareFill,
        radius = 4.dp.toPx(),
    )
    // Hand / Held grip badge
    celBlock(
        left = rightArmLeft - 1.dp.toPx(),
        top = h * 0.26f + armH * 0.68f,
        bw = armW + 4.dp.toPx(),
        bh = armH * 0.36f,
        fill = partFill(hasHeld, selectedHotbarIndex, heldFill),
        radius = 4.dp.toPx(),
    )

    // Legs (upper thighs/shins)
    val legW = w * 0.15f
    val legH = h * 0.24f
    val legGap = 4.dp.toPx()
    val legsFill = partFill(hasLegs, ArmorSlot.LEGS.slotIndex)
    celBlock(cx - legGap * 0.5f - legW, h * 0.57f, legW, legH, legsFill, radius = 4.dp.toPx())
    celBlock(cx + legGap * 0.5f, h * 0.57f, legW, legH, legsFill, radius = 4.dp.toPx())

    // Boots / Feet
    val bootH = h * 0.12f
    val bootsFill = partFill(hasBoots, ArmorSlot.BOOTS.slotIndex)
    celBlock(cx - legGap * 0.5f - legW - 1.dp.toPx(), h * 0.82f, legW + 2.dp.toPx(), bootH, bootsFill, radius = 4.dp.toPx())
    celBlock(cx + legGap * 0.5f - 1.dp.toPx(), h * 0.82f, legW + 2.dp.toPx(), bootH, bootsFill, radius = 4.dp.toPx())
}
