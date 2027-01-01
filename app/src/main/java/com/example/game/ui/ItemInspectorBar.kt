package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.CddaBookCatalog
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.CddaFirearmSystem
import com.example.game.core.CddaInventoryControls
import com.example.game.core.CddaLiquidSystem
import com.example.game.core.CddaToolRepairCatalog
import com.example.game.core.CddaWeightAndEncumbrance
import com.example.game.core.FoodSpoilageEngine
import com.example.game.core.FreshnessTier
import com.example.game.core.InventorySlot
import com.example.game.core.ItemCategory
import com.example.game.core.ItemDef
import com.example.game.core.ItemRegistry
import com.example.game.core.ToolEnchant
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald
import kotlin.math.roundToInt

/**
 * Compact dark-slate item readout showing an item's icon, full name, and quick stats.
 * In CDDA mode, also displays physical weight/volume, worn pocket capacity, loaded
 * magazine/battery charge, and a comfortable 48.dp action strip (MOVE, UNLOAD, RELOAD, OFF, DROP).
 */
@Composable
internal fun ItemInspectorBar(
    slot: InventorySlot?,
    emptyHint: String,
    cardTag: String,
    nameTag: String,
    modifier: Modifier = Modifier,
    isCdda: Boolean = false,
    isWornSlot: Boolean = false,
    onWear: (() -> Unit)? = null,
    wearTimeLabel: String? = null,
    onStow: (() -> Unit)? = null,
    stowTimeLabel: String? = null,
    onMove: (() -> Unit)? = null,
    onUnload: (() -> Unit)? = null,
    onReload: (() -> Unit)? = null,
    onUnequip: (() -> Unit)? = null,
    unequipTimeLabel: String? = null,
    onDrop: (() -> Unit)? = null,
    dropTimeLabel: String? = null,
    onDiscard: (() -> Unit)? = null,
    onReadBook: (() -> Unit)? = null,
    onClearJam: (() -> Unit)? = null,
    onCleanGun: (() -> Unit)? = null,
    onRepairGarment: (() -> Unit)? = null,
    onReinforceGarment: (() -> Unit)? = null,
    onFitGarment: (() -> Unit)? = null,
    onWashFilthy: (() -> Unit)? = null,
    washFilthyEnabled: Boolean = true,
    onDisassemble: (() -> Unit)? = null,
    disassembleEnabled: Boolean = true,
    disassembleHint: String? = null,
    onRepairTool: (() -> Unit)? = null,
    onUseRepairKit: (() -> Unit)? = null,
    onUseSewingKit: (() -> Unit)? = null,
    onDrinkLiquid: (() -> Unit)? = null,
    onPourLiquid: (() -> Unit)? = null,
    onModWeapon: (() -> Unit)? = null,
    onCycleFireMode: (() -> Unit)? = null,
    onCycleAmmoVariant: (() -> Unit)? = null,
    onToggleEarplugs: (() -> Unit)? = null,
    earplugsActive: Boolean = false,
    ambientTempC: Float = 18f,
    nearHeatSource: Boolean = false,
) {
    val activeSlot = slot?.takeIf { !it.isEmpty }
    val def = activeSlot?.let { ItemRegistry.get(it.itemId) }
    val isFirearm = isCdda && activeSlot != null && CddaFirearmSystem.isFirearm(activeSlot.itemId)
    val isFilthy = activeSlot != null && CddaClothingAndArmor.isFilthy(activeSlot)
    val isGarment = isCdda && activeSlot != null && CddaClothingAndArmor.specFor(activeSlot.itemId) != null
    val isUnfitted = isGarment && activeSlot != null && CddaClothingAndArmor.isUnfitted(activeSlot)
    val isEnchanted = activeSlot != null && !isFirearm &&
        activeSlot.enchant in ToolEnchant.SILK_TOUCH..ToolEnchant.FORTUNE_3
    val isFrozenItem = isCdda && activeSlot != null && FoodSpoilageEngine.isFrozen(activeSlot.itemId, ambientTempC, nearHeat = nearHeatSource)
    val freshnessBadge = if (isCdda && activeSlot != null) {
        FoodSpoilageEngine.badgeLabel(activeSlot, ambientTempC = ambientTempC, nearHeat = nearHeatSource)
    } else null
    val freshnessTier = if (isCdda && activeSlot != null) FoodSpoilageEngine.tierFor(activeSlot) else FreshnessTier.STABLE
    val gunJammed = isFirearm && CddaFirearmSystem.isJammed(activeSlot)
    val gunFouling = if (isFirearm) CddaFirearmSystem.foulingOf(activeSlot) else 0
    val bookSpec = if (isCdda && activeSlot != null) CddaBookCatalog.specFor(activeSlot.itemId) else null
    val showDiscard = isCdda && activeSlot != null && !isWornSlot && onDiscard != null &&
        (freshnessTier == FreshnessTier.ROTTEN || FoodSpoilageEngine.isPerishable(activeSlot.itemId))
    val borderColor = when {
        gunJammed || freshnessTier == FreshnessTier.ROTTEN -> Color(0xFFEF4444).copy(alpha = 0.85f)
        isFilthy -> FilthyBrown.copy(alpha = 0.85f)
        bookSpec != null -> Color(0xFF38BDF8).copy(alpha = 0.78f)
        isEnchanted -> ArcaneAmethyst.copy(alpha = 0.75f)
        activeSlot != null -> VoidEmerald.copy(alpha = 0.6f)
        else -> SteelBorder
    }

    val gearSpec = if (isCdda && activeSlot != null) CddaInventoryControls.loadedGearSpecFor(activeSlot.itemId) else null
    val loadedUnits = if (gearSpec != null && activeSlot != null) CddaInventoryControls.loadedUnits(activeSlot, gearSpec) else 0
    val effectiveMaxLoad = if (gearSpec != null && activeSlot != null && isFirearm) {
        com.example.game.core.CddaFirearmMods.effectiveMagCapacity(activeSlot)
    } else gearSpec?.maxUnits ?: 0
    val showUnload = gearSpec != null && loadedUnits > 0 && onUnload != null
    val showReload = gearSpec != null && loadedUnits < effectiveMaxLoad && onReload != null
    val hasCddaActions = isCdda && activeSlot != null && (
        onReadBook != null || onClearJam != null || onCleanGun != null || onModWeapon != null ||
            onCycleFireMode != null || onCycleAmmoVariant != null || onToggleEarplugs != null ||
            onRepairGarment != null || onReinforceGarment != null || onFitGarment != null || onWashFilthy != null ||
            onDisassemble != null || onRepairTool != null ||
            onUseRepairKit != null || onUseSewingKit != null ||
            onDrinkLiquid != null || onPourLiquid != null ||
            onWear != null || onStow != null || onMove != null || showUnload || showReload ||
            (isWornSlot && onUnequip != null) || onDrop != null || showDiscard
        )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(ObsidianSlateDeep, RoundedCornerShape(6.dp))
            .border(1.dp, borderColor, RoundedCornerShape(6.dp))
            .padding(horizontal = 8.dp, vertical = 5.dp)
            .testTag(cardTag),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (activeSlot != null) {
                PixelItemIcon(
                    itemId = activeSlot.itemId,
                    modifier = Modifier.size(30.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(1.dp),
                ) {
                    val baseName = def?.name ?: ItemRegistry.nameOf(activeSlot.itemId)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = baseName,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                isFilthy -> FilthyBrown
                                isEnchanted -> ArcaneAmethyst
                                else -> CrispIvory
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false).testTag(nameTag),
                        )
                        if (isFilthy) {
                            Text(
                                text = stringResource(R.string.vicinity_badge_filthy),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianSlateDeep,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .background(FilthyBrown, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                    .testTag("inspector_filthy_badge"),
                            )
                        }
                        if (isGarment && activeSlot != null) {
                            val fitText = if (isUnfitted) {
                                stringResource(
                                    R.string.cdda_inspector_badge_unfitted,
                                    CddaClothingAndArmor.unfittedEncumbrancePenalty(activeSlot.itemId),
                                )
                            } else {
                                stringResource(R.string.cdda_inspector_badge_fitted)
                            }
                            Text(
                                text = fitText,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ObsidianSlateDeep,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .background(if (isUnfitted) SolarGold else VoidEmerald, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                    .testTag("inspector_fit_badge"),
                            )
                        }
                        if (freshnessBadge != null) {
                            val badgeAccent = if (isFrozenItem) Color(0xFF38BDF8) else Color(freshnessTier.accentHex)
                            Text(
                                text = freshnessBadge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (!isFrozenItem && freshnessTier == FreshnessTier.ROTTEN) CrispIvory else ObsidianSlateDeep,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier
                                    .background(badgeAccent, RoundedCornerShape(4.dp))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                                    .testTag(if (isFrozenItem) "inspector_frozen_badge" else "inspector_freshness_badge"),
                            )
                        }
                    }
                    val metaParts = buildInspectorMeta(def, activeSlot)
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isEnchanted) ArcaneAmethyst.copy(alpha = 0.9f) else MutedMist,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    if (isCdda) {
                        val spec = CddaWeightAndEncumbrance.specFor(activeSlot.itemId)
                        val physLine = stringResource(
                            R.string.cdda_inspector_phys,
                            CddaWeightAndEncumbrance.formatWeight(spec.weightGrams * activeSlot.count),
                            CddaWeightAndEncumbrance.formatVolume(spec.volumeMl * activeSlot.count),
                        )
                        val loadLabel = CddaInventoryControls.loadedStatusLabel(activeSlot)
                        val gear = CddaWeightAndEncumbrance.wornGearFor(activeSlot.itemId)
                        val gearLine = if (gear != null) {
                            if (gear.storageVolumeMl > 0) {
                                stringResource(
                                    R.string.cdda_inspector_worn_storage,
                                    CddaWeightAndEncumbrance.formatVolume(gear.storageVolumeMl),
                                    gear.layer.label,
                                    gear.baseEncumbrance,
                                )
                            } else {
                                stringResource(
                                    R.string.cdda_inspector_worn_no_storage,
                                    gear.layer.label,
                                    gear.baseEncumbrance,
                                )
                            }
                        } else ""
                        val extra = listOfNotNull(
                            loadLabel,
                            gearLine.takeIf { it.isNotEmpty() },
                        ).joinToString(" · ")
                        Text(
                            text = if (extra.isNotEmpty()) "$physLine · $extra" else physLine,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (gear != null && gear.storageVolumeMl > 0) Color(0xFF38BDF8) else SolarGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("${cardTag}_cdda_meta"),
                        )
                        if (bookSpec != null) {
                            Text(
                                text = stringResource(
                                    R.string.cdda_inspector_book_meta,
                                    bookSpec.targetSkill.label,
                                    bookSpec.minSkillLevel,
                                    bookSpec.maxSkillLevel,
                                    bookSpec.unlockedRecipeIds.size,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFF38BDF8),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inspector_book_meta"),
                            )
                        }
                        if (isFirearm) {
                            val mods = com.example.game.core.CddaFirearmMods.installedMods(activeSlot)
                            if (mods.isNotEmpty()) {
                                val modList = mods.joinToString(" · ") { it.shortLabel }
                                Text(
                                    text = "Mods: $modList",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF38BDF8),
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.testTag("inspector_gun_mods"),
                                )
                            }
                        }
                        if (isFirearm && (gunJammed || gunFouling > 0)) {
                            Text(
                                text = if (gunJammed) {
                                    stringResource(R.string.cdda_inspector_gun_jammed, gunFouling)
                                } else {
                                    stringResource(R.string.cdda_inspector_gun_fouling, gunFouling)
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (gunJammed) Color(0xFFEF4444) else SolarGold,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inspector_gun_status"),
                            )
                        }
                        val armorSpec = com.example.game.core.CddaClothingAndArmor.specFor(activeSlot.itemId)
                        if (armorSpec != null) {
                            val cond = com.example.game.core.CddaClothingAndArmor.conditionOf(activeSlot)
                            val effCov = (armorSpec.coveragePercent * cond.coverageMult).roundToInt().coerceIn(0, 99)
                            val curDur = com.example.game.core.CddaClothingAndArmor.currentDurabilityFor(activeSlot)
                            val maxDur = com.example.game.core.CddaClothingAndArmor.maxDurabilityFor(activeSlot)
                            Text(
                                text = stringResource(
                                    R.string.cdda_inspector_garment_status,
                                    cond.shortTag,
                                    cond.label,
                                    effCov,
                                    curDur,
                                    maxDur,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(cond.accentHex),
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inspector_garment_status"),
                            )
                        }
                        val toolCondPair = CddaToolRepairCatalog.conditionPair(activeSlot)
                        if (toolCondPair != null) {
                            Text(
                                text = stringResource(
                                    R.string.cdda_inspector_tool_cond,
                                    toolCondPair.first,
                                    toolCondPair.second,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (toolCondPair.first < (toolCondPair.second / 3).coerceAtLeast(4)) SolarGold else VoidEmerald,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inspector_tool_cond"),
                            )
                        }
                        val liquidState = CddaLiquidSystem.inspectSlot(activeSlot)
                        val liquidLine = CddaLiquidSystem.inspectorStatusLine(activeSlot)
                        if (liquidState != null && liquidLine != null) {
                            Text(
                                text = liquidLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = liquidState.fluid?.let { Color(it.accentHex) } ?: MutedMist,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inspector_liquid_status"),
                            )
                        }
                        if (disassembleHint != null) {
                            Text(
                                text = disassembleHint,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(0xFFF59E0B),
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.testTag("inspector_disassemble_hint"),
                            )
                        }
                    }
                }
            } else {
                Text(
                    text = emptyHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MutedMist,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 2.dp, vertical = 6.dp),
                )
            }
        }
        if (hasCddaActions) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (onReadBook != null) {
                    Button(
                        onClick = onReadBook,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pack_read_book_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_read_chapter),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onClearJam != null) {
                    Button(
                        onClick = onClearJam,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFDC2626),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pack_clear_jam_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_clear_jam),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onCleanGun != null) {
                    Button(
                        onClick = onCleanGun,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidEmerald.copy(alpha = 0.28f),
                            contentColor = VoidEmerald,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("pack_clean_gun_button"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_clean_gun),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onModWeapon != null) {
                    Button(
                        onClick = onModWeapon,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8).copy(alpha = 0.28f),
                            contentColor = Color(0xFF38BDF8),
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_mod_weapon"),
                    ) {
                        Text(
                            text = "Mod Weapon",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onCycleFireMode != null && isFirearm) {
                    val mode = CddaFirearmSystem.fireModeOf(activeSlot)
                    Button(
                        onClick = onCycleFireMode,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7).copy(alpha = 0.28f),
                            contentColor = Color(0xFF38BDF8),
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_cycle_fire_mode"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_fire_mode, mode.shortLabel),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onCycleAmmoVariant != null && isFirearm) {
                    val variant = CddaFirearmSystem.ammoVariantOf(activeSlot)
                    val accent = Color(variant.accentHex)
                    Button(
                        onClick = onCycleAmmoVariant,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.copy(alpha = 0.24f),
                            contentColor = accent,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_cycle_ammo_variant"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_ammo_variant, variant.shortLabel),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onToggleEarplugs != null) {
                    val accent = if (earplugsActive) Color(0xFF22D3EE) else VoidEmerald
                    Button(
                        onClick = onToggleEarplugs,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accent.copy(alpha = 0.24f),
                            contentColor = accent,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_toggle_earplugs"),
                    ) {
                        Text(
                            text = stringResource(
                                if (earplugsActive) R.string.cdda_inspector_earplugs_remove
                                else R.string.cdda_inspector_earplugs_wear,
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onRepairGarment != null) {
                    Button(
                        onClick = onRepairGarment,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold.copy(alpha = 0.26f),
                            contentColor = SolarGold,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_repair_garment"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_repair_garment),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onReinforceGarment != null) {
                    Button(
                        onClick = onReinforceGarment,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidEmerald.copy(alpha = 0.28f),
                            contentColor = VoidEmerald,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_reinforce_garment"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_reinforce_garment),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onFitGarment != null) {
                    Button(
                        onClick = onFitGarment,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF38BDF8).copy(alpha = 0.24f),
                            contentColor = Color(0xFF38BDF8),
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_fit_garment"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_fit_garment),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onWashFilthy != null) {
                    Button(
                        onClick = onWashFilthy,
                        enabled = washFilthyEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = FilthyBrown,
                            contentColor = ObsidianSlateDeep,
                            disabledContainerColor = SteelSurface,
                            disabledContentColor = MutedMist,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_wash_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_wash_filthy),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onDrinkLiquid != null) {
                    Button(
                        onClick = onDrinkLiquid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0284C7),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_drink_liquid_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_drink_vessel),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onPourLiquid != null) {
                    Button(
                        onClick = onPourLiquid,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0C4A6E),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_pour_liquid_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_pour_vessel),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onRepairTool != null) {
                    Button(
                        onClick = onRepairTool,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold.copy(alpha = 0.26f),
                            contentColor = SolarGold,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_repair_tool_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_repair_tool),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onUseRepairKit != null) {
                    Button(
                        onClick = onUseRepairKit,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold.copy(alpha = 0.30f),
                            contentColor = SolarGold,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_open_repair_kit_picker"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_use_repair_kit),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onUseSewingKit != null) {
                    Button(
                        onClick = onUseSewingKit,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidEmerald.copy(alpha = 0.30f),
                            contentColor = VoidEmerald,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_open_sewing_kit_picker"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_use_sewing_kit),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onDisassemble != null) {
                    Button(
                        onClick = onDisassemble,
                        enabled = disassembleEnabled,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF334155),
                            contentColor = CrispIvory,
                            disabledContainerColor = SteelSurface,
                            disabledContentColor = MutedMist,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_disassemble_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_disassemble),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onWear != null) {
                    Button(
                        onClick = onWear,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = ArcaneAmethyst.copy(alpha = 0.28f),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_wear_inspected"),
                    ) {
                        Text(
                            text = if (wearTimeLabel != null) {
                                stringResource(R.string.cdda_inspector_wear, wearTimeLabel)
                            } else {
                                stringResource(R.string.cdda_inspector_wear, "")
                            }.trim(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onStow != null) {
                    Button(
                        onClick = onStow,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0C4A6E),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_stow_inspected"),
                    ) {
                        Text(
                            text = if (stowTimeLabel != null) {
                                stringResource(R.string.cdda_inspector_stow_timed, stowTimeLabel)
                            } else {
                                stringResource(R.string.cdda_inspector_stow_timed, "")
                            }.trim(),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onMove != null) {
                    Button(
                        onClick = onMove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SolarGold.copy(alpha = 0.22f),
                            contentColor = SolarGold,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_move_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_move),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (showUnload) {
                    Button(
                        onClick = onUnload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF0C4A6E),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_unload_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_unload),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (showReload) {
                    Button(
                        onClick = onReload,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoidEmerald.copy(alpha = 0.24f),
                            contentColor = VoidEmerald,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_reload_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_reload),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (isWornSlot && onUnequip != null) {
                    Button(
                        onClick = onUnequip,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = SteelSurface,
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_unequip_inspected"),
                    ) {
                        Text(
                            text = if (unequipTimeLabel != null) {
                                stringResource(R.string.cdda_inspector_unequip_timed, unequipTimeLabel)
                            } else {
                                stringResource(R.string.cdda_inspector_unequip)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (showDiscard) {
                    Button(
                        onClick = onDiscard,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF991B1B),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_discard_inspected"),
                    ) {
                        Text(
                            text = stringResource(R.string.cdda_inspector_discard),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
                if (onDrop != null) {
                    Button(
                        onClick = onDrop,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFF7F1D1D),
                            contentColor = CrispIvory,
                        ),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("btn_drop_inspected"),
                    ) {
                        Text(
                            text = if (dropTimeLabel != null) {
                                stringResource(R.string.cdda_inspector_drop_timed, dropTimeLabel)
                            } else {
                                stringResource(R.string.cdda_inspector_drop)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun buildInspectorMeta(def: ItemDef?, slot: InventorySlot): String {
    val parts = ArrayList<String>(3)
    if (def != null) {
        val catLabel = when (def.category) {
            ItemCategory.BLOCK -> stringResource(R.string.inspector_cat_block)
            ItemCategory.MATERIAL -> stringResource(R.string.inspector_cat_material)
            ItemCategory.TOOL -> stringResource(R.string.inspector_cat_tool, def.toolTier.label)
            ItemCategory.WEAPON -> stringResource(R.string.inspector_cat_weapon, def.attackDamage.roundToInt())
            ItemCategory.ARMOR -> stringResource(R.string.inspector_cat_armor, def.armorDefense.roundToInt().coerceAtLeast(1))
            ItemCategory.FOOD -> stringResource(R.string.inspector_cat_food, def.healAmount.roundToInt())
            ItemCategory.ORB -> stringResource(R.string.inspector_cat_orb)
        }
        parts.add(catLabel)
    }
    if (slot.enchant in ToolEnchant.SILK_TOUCH..ToolEnchant.FORTUNE_3) {
        parts.add(ToolEnchant.displayName(slot.enchant))
    }
    if (slot.count > 1) {
        parts.add(stringResource(R.string.inspector_count_suffix, slot.count))
    }
    return parts.joinToString(" · ")
}
