package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.game.core.AutoPickupSettings
import com.example.game.core.BaseZoneKind
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.ItemId
import com.example.game.core.NestedContainerStore
import com.example.game.core.PocketCategory
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StatusSlowFrost as HydrationCyan
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.VoidEmerald

/** Recursive Nested Container Browser with breadcrumbs, pocket rules, move picker, and unload all. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun NestedContainerBrowserCard(
    hud: HudSnapshot,
    selectedSlotIndex: Int?,
    onCommand: (GameCommand) -> Unit,
) {
    val cb = hud.containersHud
    var showMovePickerForEntry by remember { mutableStateOf<Int?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
            .border(1.dp, if (cb.activeContainerId > 0) HydrationCyan else SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("nested_container_browser"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Nested Containers (${cb.allContainerCount})",
                style = MaterialTheme.typography.titleSmall,
                color = HydrationCyan,
                fontWeight = FontWeight.Bold,
            )
            if (cb.activeContainerId > 0) {
                Text(
                    text = "${cb.activeUsedMl}/${cb.activeCapacityMl} mL · ${(cb.activeTotalWeightGrams / 1000f).formatOne()}kg",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            }
        }

        // Root containers strip or active breadcrumbs
        if (cb.activeContainerId == 0) {
            if (cb.rootContainers.isEmpty()) {
                Text(
                    text = "Carry a backpack, pouch, ammo can, duffel, box, or toolbox to nest items recursively.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            } else {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    cb.rootContainers.forEach { target ->
                        OutlinedButton(
                            onClick = { onCommand(GameCommand.OpenContainer(target.containerId)) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("btn_open_container_${target.containerId}"),
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = "${target.label} (${target.usedMl}/${target.capacityMl} mL)",
                                style = MaterialTheme.typography.labelSmall,
                                color = CrispIvory,
                            )
                        }
                    }
                }
            }
        } else {
            // Breadcrumbs
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedButton(
                    onClick = { onCommand(GameCommand.CloseContainer) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_container_back"),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text("Up", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                }
                cb.breadcrumbs.forEachIndexed { i, crumb ->
                    val isLast = i == cb.breadcrumbs.lastIndex
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(
                                if (isLast) HydrationCyan.copy(alpha = 0.18f) else ObsidianSlateDeep,
                                RoundedCornerShape(6.dp),
                            )
                            .border(1.dp, if (isLast) HydrationCyan else SteelBorder, RoundedCornerShape(6.dp))
                            .clickable { onCommand(GameCommand.OpenContainer(crumb.containerId)) }
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = if (i > 0) "› ${crumb.label}" else crumb.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isLast) HydrationCyan else CrispIvory,
                            fontWeight = if (isLast) FontWeight.Bold else FontWeight.Normal,
                        )
                    }
                }
            }

            // Pocket Rules bar
            val rule = cb.activeRule
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Auto",
                    style = MaterialTheme.typography.labelSmall,
                    color = CrispIvory,
                )
                Switch(
                    checked = rule.autoInsert,
                    onCheckedChange = { checked ->
                        onCommand(GameCommand.UpdatePocketRules(cb.activeContainerId, rule.copy(autoInsert = checked)))
                    },
                    modifier = Modifier.testTag("switch_pocket_auto_insert"),
                )
                OutlinedButton(
                    onClick = {
                        val cats = PocketCategory.entries
                        val next = cats[(cats.indexOf(rule.allowedCategory) + 1) % cats.size]
                        onCommand(GameCommand.UpdatePocketRules(cb.activeContainerId, rule.copy(allowedCategory = next)))
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_pocket_category"),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(rule.allowedCategory.label, style = MaterialTheme.typography.labelSmall, color = SolarGold)
                }
                OutlinedButton(
                    onClick = { onCommand(GameCommand.UnloadContainer(cb.activeContainerId)) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_container_unload_all"),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text("Unload", style = MaterialTheme.typography.labelSmall, color = CrimsonHeart)
                }
            }

            // Store currently inspected inventory slot inside active container
            val slot = selectedSlotIndex?.let { hud.slots.getOrNull(it)?.takeIf { s -> !s.isEmpty } }
            if (slot != null && selectedSlotIndex != null) {
                Button(
                    onClick = { onCommand(GameCommand.MoveSlotIntoContainer(selectedSlotIndex, cb.activeContainerId)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("btn_store_selected_in_container"),
                    colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                    shape = RoundedCornerShape(8.dp),
                ) {
                    val itemName = com.example.game.core.ItemRegistry.nameOf(slot.itemId)
                    val isNest = NestedContainerStore.isContainerItem(slot.itemId)
                    Text(
                        text = if (isNest) "Nest $itemName Inside" else "Store $itemName Here",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                    )
                }
            }

            // Entries list
            if (cb.entries.isEmpty()) {
                Text(
                    text = "Empty container${if (cb.activeIsRigid) " (rigid shell)" else " (flexible)"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                )
            } else {
                cb.entries.forEach { entry ->
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                            .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
                            .padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${entry.name} ×${entry.count}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = CrispIvory,
                                    fontWeight = FontWeight.SemiBold,
                                )
                                Text(
                                    text = if (entry.childContainerId > 0) {
                                        "Nested (${entry.childUsedMl}/${entry.childCapMl} mL · ${entry.childItemCount} items)"
                                    } else {
                                        "${entry.weightGrams}g · ${entry.volumeMl} mL"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedMist,
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                if (entry.childContainerId > 0) {
                                    OutlinedButton(
                                        onClick = { onCommand(GameCommand.OpenContainer(entry.childContainerId)) },
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("btn_enter_nested_${entry.childContainerId}"),
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text("Open", style = MaterialTheme.typography.labelSmall, color = HydrationCyan)
                                    }
                                }
                                OutlinedButton(
                                    onClick = {
                                        showMovePickerForEntry =
                                            if (showMovePickerForEntry == entry.entryIndex) null else entry.entryIndex
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_move_entry_${entry.entryIndex}"),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text("Move", style = MaterialTheme.typography.labelSmall, color = SolarGold)
                                }
                                OutlinedButton(
                                    onClick = {
                                        onCommand(GameCommand.RemoveContainerEntry(cb.activeContainerId, entry.entryIndex))
                                    },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("btn_take_entry_${entry.entryIndex}"),
                                    shape = RoundedCornerShape(6.dp),
                                ) {
                                    Text("Take", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                                }
                            }
                        }
                        if (showMovePickerForEntry == entry.entryIndex) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                cb.moveTargets
                                    .filter { it.containerId != cb.activeContainerId && it.containerId != entry.childContainerId }
                                    .forEach { target ->
                                        OutlinedButton(
                                            onClick = {
                                                onCommand(
                                                    GameCommand.MoveContainerEntry(
                                                        cb.activeContainerId,
                                                        entry.entryIndex,
                                                        target.containerId,
                                                    ),
                                                )
                                                showMovePickerForEntry = null
                                            },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                            shape = RoundedCornerShape(6.dp),
                                        ) {
                                            Text(
                                                "→ ${target.label}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = VoidEmerald,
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

/** Painted Ground Zones Manager, Sort-to-Zone trigger, and Auto-Pickup rules card. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ZonesAndAutoPickupCard(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val zh = hud.zonesHud
    val ap = hud.autoPickupHud

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
            .border(1.dp, if (zh.editMode) SolarGold else SteelBorder, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("zones_manager_card"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Base Zones (${zh.zones.size})",
                style = MaterialTheme.typography.titleSmall,
                color = SolarGold,
                fontWeight = FontWeight.Bold,
            )
            OutlinedButton(
                onClick = { onCommand(GameCommand.ToggleZoneEditMode) },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("btn_toggle_zone_edit"),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = if (zh.editMode) "Done Editing" else "Edit Zones",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (zh.editMode) SolarGold else CrispIvory,
                )
            }
        }

        // Paint zone selector & mark corner action
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            BaseZoneKind.entries.forEach { kind ->
                val selected = zh.activePaintKind == kind
                Box(
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .background(
                            Color(kind.accentHex).copy(alpha = if (selected) 0.28f else 0.10f),
                            RoundedCornerShape(6.dp),
                        )
                        .border(
                            if (selected) 1.5.dp else 1.dp,
                            Color(kind.accentHex).copy(alpha = if (selected) 1f else 0.45f),
                            RoundedCornerShape(6.dp),
                        )
                        .clickable { onCommand(GameCommand.SetZonePaintKind(kind)) }
                        .padding(horizontal = 8.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = kind.shortLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Button(
                onClick = { onCommand(GameCommand.PaintZoneCornerHere) },
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_paint_zone_corner"),
                colors = ButtonDefaults.buttonColors(containerColor = Color(zh.activePaintKind.accentHex), contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = if (zh.pendingCornerX == null) "Set Corner 1" else "Finish Zone",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
            Button(
                onClick = { onCommand(GameCommand.StartSortToZone) },
                enabled = zh.pendingSortCount > 0,
                modifier = Modifier
                    .weight(1f)
                    .heightIn(min = 48.dp)
                    .testTag("btn_sort_to_zone"),
                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text(
                    text = "Sort to Zone (${zh.pendingSortCount})",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                )
            }
        }

        if (zh.zones.isNotEmpty()) {
            zh.zones.forEach { z ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                        .border(1.dp, Color(z.kind.accentHex).copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${z.kind.shortLabel} (${z.width}×${z.depth}) @ ${z.minX},${z.minZ}",
                        style = MaterialTheme.typography.labelSmall,
                        color = CrispIvory,
                    )
                    OutlinedButton(
                        onClick = { onCommand(GameCommand.DeleteZone(z.id)) },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("btn_delete_zone_${z.id}"),
                        shape = RoundedCornerShape(6.dp),
                    ) {
                        Text("Del", style = MaterialTheme.typography.labelSmall, color = CrimsonHeart)
                    }
                }
            }
        }

        // Auto-Pickup settings
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Auto-Pickup",
                style = MaterialTheme.typography.labelMedium,
                color = if (ap.enabled) VoidEmerald else MutedMist,
                fontWeight = FontWeight.Bold,
            )
            Switch(
                checked = ap.enabled,
                onCheckedChange = { enabled ->
                    onCommand(
                        GameCommand.UpdateAutoPickup(
                            AutoPickupSettings(
                                enabled = enabled,
                                enabledCategories = ap.enabledCategories,
                            ),
                        ),
                    )
                },
                modifier = Modifier.testTag("switch_auto_pickup"),
            )
        }
        if (ap.enabled) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                BaseZoneKind.entries.filter { it != BaseZoneKind.TRASH && it != BaseZoneKind.LOOT_UNSORTED }.forEach { cat ->
                    val on = cat in ap.enabledCategories
                    Box(
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .background(
                                if (on) Color(cat.accentHex).copy(alpha = 0.25f) else ObsidianSlateDeep,
                                RoundedCornerShape(6.dp),
                            )
                            .border(1.dp, if (on) Color(cat.accentHex) else SteelBorder, RoundedCornerShape(6.dp))
                            .clickable {
                                val next = if (on) ap.enabledCategories - cat else ap.enabledCategories + cat
                                onCommand(GameCommand.UpdateAutoPickup(AutoPickupSettings(true, next)))
                            }
                            .padding(horizontal = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(cat.shortLabel, style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                    }
                }
            }
        }
    }
}

/** Asthma airway meter + rescue inhaler & near-sighted glasses status/equip/strap card. */
@Composable
internal fun TraitGearCard(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val tg = hud.traitGearHud
    if (!tg.isAsthmatic && !tg.isNearSighted && tg.inhalerCount == 0 && tg.glassesItemCount == 0) return

    val borderAccent = if (tg.asthmaAttackSeverity >= 75 || (tg.isNearSighted && !tg.glassesEquipped)) CrimsonHeart else SteelBorder
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, borderAccent, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("trait_gear_card"),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Text(
            text = "Airway & Eyewear",
            style = MaterialTheme.typography.labelLarge,
            color = if (borderAccent == CrimsonHeart) CrimsonHeart else HydrationCyan,
            fontWeight = FontWeight.Bold,
        )
        if (tg.isAsthmatic || tg.inhalerCount > 0) {
            val airwayAccent = when {
                tg.asthmaAttackSeverity >= 75 -> CrimsonHeart
                tg.asthmaAttackSeverity >= 40 -> SolarGold
                else -> VoidEmerald
            }
            Text(
                text = if (tg.inhalerReliefSeconds > 0) {
                    "Airways Clear · Relief ${tg.inhalerReliefSeconds}s"
                } else {
                    "Asthma Tightness: ${tg.asthmaAttackSeverity}%"
                },
                style = MaterialTheme.typography.labelSmall,
                color = airwayAccent,
                fontWeight = FontWeight.Bold,
            )
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .background(Color(0xFF1E293B), RoundedCornerShape(3.dp)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth((tg.asthmaAttackSeverity / 100f).coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .background(airwayAccent, RoundedCornerShape(3.dp)),
                )
            }
            Button(
                onClick = { onCommand(GameCommand.UseRescueInhaler) },
                enabled = tg.inhalerCount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("btn_use_inhaler"),
                colors = ButtonDefaults.buttonColors(containerColor = HydrationCyan, contentColor = ObsidianSlateDeep),
                shape = RoundedCornerShape(8.dp),
            ) {
                Text("Use Rescue Inhaler (${tg.inhalerCount})", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
            }
        }
        if (tg.isNearSighted || tg.glassesItemCount > 0 || tg.glassesEquipped) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Glasses: ${tg.glassesCondition.label}${if (tg.glassesStrapped) " (Strapped)" else ""}",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(tg.glassesCondition.accentHex),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                OutlinedButton(
                    onClick = { onCommand(GameCommand.EquipGlasses()) },
                    enabled = tg.glassesItemCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_equip_glasses"),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text("Wear", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                }
                OutlinedButton(
                    onClick = { onCommand(GameCommand.ToggleGlassesStrap) },
                    enabled = tg.glassesStrapped || tg.strapItemCount > 0,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("btn_toggle_glasses_strap"),
                    shape = RoundedCornerShape(6.dp),
                ) {
                    Text(if (tg.glassesStrapped) "Unstrap" else "Strap", style = MaterialTheme.typography.labelSmall, color = SolarGold)
                }
            }
        }
    }
}

/** Symptoms-first illness diagnosis card (hides exact disease name until diagnosed). */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun IllnessDiagnosisCard(
    hud: HudSnapshot,
    onCommand: (GameCommand) -> Unit,
) {
    val ill = hud.illnessHud
    val accent = when {
        !ill.hasActiveCondition -> SteelBorder
        !ill.diagnosed -> SolarGold
        else -> Color(ill.activeIllness?.accentHex ?: 0xFFFB7185)
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
            .border(1.5.dp, accent, RoundedCornerShape(8.dp))
            .padding(10.dp)
            .testTag("illness_card"),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Symptoms & Diagnosis",
                style = MaterialTheme.typography.labelLarge,
                color = if (accent == SteelBorder) VoidEmerald else accent,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = ill.displayTitle,
                style = MaterialTheme.typography.labelSmall,
                color = if (ill.hasActiveCondition) accent else VoidEmerald,
                fontWeight = FontWeight.Bold,
            )
        }
        if (ill.hasActiveCondition) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                ill.symptomLabels.forEach { sym ->
                    Box(
                        modifier = Modifier
                            .background(SolarGold.copy(alpha = 0.16f), RoundedCornerShape(4.dp))
                            .border(1.dp, SolarGold.copy(alpha = 0.6f), RoundedCornerShape(4.dp))
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                    ) {
                        Text(sym, style = MaterialTheme.typography.labelSmall, color = SolarGold)
                    }
                }
            }
            Text(
                text = ill.cureHint,
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                if (!ill.diagnosed) {
                    Button(
                        onClick = { onCommand(GameCommand.DiagnoseIllness) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_diagnose_illness"),
                        colors = ButtonDefaults.buttonColors(containerColor = HydrationCyan, contentColor = ObsidianSlateDeep),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text(
                            text = if (ill.hasThermometer) "Diagnose (Thermo+)" else "Diagnose",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (ill.coldFluMedsCount > 0) {
                    OutlinedButton(
                        onClick = { onCommand(GameCommand.TreatIllness(ItemId.COLD_FLU_MEDS)) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_treat_cold_flu"),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Cold Meds (${ill.coldFluMedsCount})", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                    }
                }
                if (ill.coughSyrupCount > 0) {
                    OutlinedButton(
                        onClick = { onCommand(GameCommand.TreatIllness(ItemId.COUGH_SYRUP)) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .testTag("btn_treat_cough_syrup"),
                        shape = RoundedCornerShape(8.dp),
                    ) {
                        Text("Syrup (${ill.coughSyrupCount})", style = MaterialTheme.typography.labelSmall, color = CrispIvory)
                    }
                }
            }
        } else {
            Text(
                text = "No fever, cough, or nausea detected.${if (ill.hasThermometer) " Thermometer ready." else ""}",
                style = MaterialTheme.typography.labelSmall,
                color = MutedMist,
            )
        }
    }
}

private fun Float.formatOne(): String {
    val tenths = kotlin.math.round(this * 10f).toInt()
    return "${tenths / 10}.${kotlin.math.abs(tenths % 10)}"
}
