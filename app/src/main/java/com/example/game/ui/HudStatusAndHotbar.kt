package com.example.game.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.example.R
import com.example.game.HudDrawer
import com.example.game.core.CddaClothingAndArmor
import com.example.game.core.GameCommand
import com.example.game.core.HudElementId
import com.example.game.core.HudSnapshot
import com.example.game.core.ItemRegistry
import com.example.game.core.ToolEnchant
import com.example.game.core.TouchSettings
import com.example.game.core.WorldMode
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.ArmorSilver
import com.example.ui.theme.CrimsonHeart
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.FilthyBrown
import com.example.ui.theme.HungerAmber
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.ObsidianSlatePanel
import com.example.ui.theme.SolarGold
import com.example.ui.theme.StatusBurnOrange
import com.example.ui.theme.StatusPoisonGreen
import com.example.ui.theme.StatusSlowFrost
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelHighlight
import com.example.ui.theme.VoidEmerald
import kotlin.math.ceil
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.HudStatusAndHotbar(
    hud: HudSnapshot,
    touchSettings: TouchSettings,
    hudOffset: (HudElementId) -> IntOffset,
    onCommand: (GameCommand) -> Unit,
    onToggleDrawer: (HudDrawer) -> Unit,
) {
    val hotbarScale = touchSettings.effectiveScale(HudElementId.HOTBAR)
    val hotbarAlpha = touchSettings.effectiveOpacity(HudElementId.HOTBAR)
    val heldSlot = hud.slots.getOrNull(hud.selectedHotbarIndex)?.takeIf { !it.isEmpty }
    val heldItemId = heldSlot?.itemId ?: 0
    val heldEnchant = heldSlot?.enchant ?: ToolEnchant.NONE
    var revealSeq by remember { mutableIntStateOf(0) }
    var showHeldName by remember { mutableStateOf(false) }

    LaunchedEffect(hud.selectedHotbarIndex, heldItemId, heldEnchant, revealSeq) {
        if (heldSlot != null) {
            showHeldName = true
            delay(2800L)
            showHeldName = false
        } else {
            showHeldName = false
        }
    }

    Column(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .padding(bottom = 2.dp)
            .offset { hudOffset(HudElementId.HOTBAR) }
            .alpha(hotbarAlpha),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val hasDebuffs = hud.burnSeconds > 0.05f || hud.poisonSeconds > 0.05f || hud.slowSeconds > 0.05f
        AnimatedVisibility(
            visible = hasDebuffs,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (hud.burnSeconds > 0.05f) {
                    StatusEffectBadge(
                        icon = Icons.Rounded.LocalFireDepartment,
                        label = stringResource(R.string.hud_debuff_burn),
                        seconds = ceil(hud.burnSeconds).toInt().coerceAtLeast(1),
                        accent = StatusBurnOrange,
                        tag = "debuff_burn_badge",
                    )
                }
                if (hud.poisonSeconds > 0.05f) {
                    StatusEffectBadge(
                        icon = Icons.Rounded.Science,
                        label = stringResource(R.string.hud_debuff_poison),
                        seconds = ceil(hud.poisonSeconds).toInt().coerceAtLeast(1),
                        accent = StatusPoisonGreen,
                        tag = "debuff_poison_badge",
                    )
                }
                if (hud.slowSeconds > 0.05f) {
                    StatusEffectBadge(
                        icon = Icons.Rounded.AcUnit,
                        label = stringResource(R.string.hud_debuff_slow),
                        seconds = ceil(hud.slowSeconds).toInt().coerceAtLeast(1),
                        accent = StatusSlowFrost,
                        tag = "debuff_slow_badge",
                    )
                }
            }
        }
        AnimatedVisibility(
            visible = showHeldName && heldSlot != null,
            enter = fadeIn() + slideInVertically { it / 2 },
            exit = fadeOut(),
        ) {
            if (heldSlot != null) {
                val baseName = ItemRegistry.nameOf(heldSlot.itemId)
                val isFilthy = CddaClothingAndArmor.isFilthy(heldSlot)
                val isEnchanted = heldSlot.enchant in ToolEnchant.SILK_TOUCH..ToolEnchant.FORTUNE_3
                val label = when {
                    isFilthy -> stringResource(R.string.item_name_filthy, baseName)
                    isEnchanted -> stringResource(
                        R.string.held_item_name_with_enchant,
                        baseName,
                        ToolEnchant.displayName(heldSlot.enchant),
                    )
                    else -> baseName
                }
                val textColor = when {
                    isFilthy -> FilthyBrown
                    isEnchanted -> ArcaneAmethyst
                    else -> CrispIvory
                }
                val pillBorder = when {
                    isFilthy -> FilthyBrown.copy(alpha = 0.85f)
                    isEnchanted -> ArcaneAmethyst.copy(alpha = 0.8f)
                    else -> VoidEmerald.copy(alpha = 0.65f)
                }
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .testTag("held_item_name_pill")
                        .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                        .border(1.dp, pillBorder, RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 2.dp),
                )
            }
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
                .border(1.dp, SteelBorder, RoundedCornerShape(6.dp))
                .padding(horizontal = 10.dp, vertical = 3.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(
                    Icons.Rounded.Favorite,
                    contentDescription = stringResource(R.string.hud_cd_health),
                    tint = CrimsonHeart,
                    modifier = Modifier.size(14.dp),
                )
                Text(
                    stringResource(R.string.hud_fraction, hud.health.roundToInt(), hud.maxHealth.roundToInt()),
                    style = MaterialTheme.typography.labelMedium,
                    color = CrispIvory,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                Icon(
                    Icons.Rounded.LocalFireDepartment,
                    contentDescription = stringResource(R.string.hud_cd_hunger),
                    tint = HungerAmber,
                    modifier = Modifier.size(14.dp),
                )
                Text(stringResource(R.string.common_number, hud.hunger.roundToInt()), style = MaterialTheme.typography.labelMedium, color = CrispIvory)
            }
            if (hud.armorDefense > 0f) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                    Icon(
                        Icons.Rounded.Shield,
                        contentDescription = stringResource(R.string.hud_cd_armor),
                        tint = ArmorSilver,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(stringResource(R.string.common_number, hud.armorDefense.roundToInt()), style = MaterialTheme.typography.labelMedium, color = ArmorSilver)
                }
            }
            if (hud.worldMode == com.example.game.core.WorldMode.TIME_FREEZE_DEBUG) {
                val stamFrac = (hud.stamina / hud.maxStamina.coerceAtLeast(1f)).coerceIn(0f, 1f)
                val stamColor = when {
                    stamFrac < 0.25f -> CrimsonHeart
                    stamFrac < 0.50f -> SolarGold
                    else -> Color(0xFF38BDF8)
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    modifier = Modifier
                        .testTag("hud_stamina_bar")
                        .semantics { contentDescription = "Stamina ${(stamFrac * 100f).roundToInt()} percent" },
                ) {
                    Text(
                        stringResource(R.string.hud_stamina_short),
                        style = MaterialTheme.typography.labelSmall,
                        color = stamColor,
                    )
                    Box(
                        modifier = Modifier
                            .width(44.dp)
                            .height(5.dp)
                            .background(ObsidianSlateDeep, RoundedCornerShape(2.dp))
                            .border(0.5.dp, SteelBorder, RoundedCornerShape(2.dp)),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(stamFrac)
                                .background(stamColor, RoundedCornerShape(2.dp)),
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    stringResource(R.string.hud_level_compact, hud.level),
                    style = MaterialTheme.typography.labelMedium,
                    color = VoidEmerald,
                )
                Box(
                    modifier = Modifier
                        .width(44.dp)
                        .height(4.dp)
                        .background(ObsidianSlateDeep, RoundedCornerShape(2.dp)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(hud.xpProgress)
                            .background(SolarGold, RoundedCornerShape(2.dp)),
                    )
                }
            }
        }

        // 9-slot Hotbar + Pack shortcut
        val slotPx = (48f * hotbarScale).coerceIn(48f, 62f).dp
        Row(
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(ObsidianSlatePanel, RoundedCornerShape(8.dp))
                .border(1.dp, SteelBorder, RoundedCornerShape(8.dp))
                .padding(3.dp),
        ) {
            for (i in 0 until 9) {
                val slot = hud.slots.getOrNull(i)
                val selected = i == hud.selectedHotbarIndex
                val isFilthy = slot != null && !slot.isEmpty && CddaClothingAndArmor.isFilthy(slot)
                val slotDesc = if (slot != null && !slot.isEmpty) {
                    stringResource(R.string.craft_slot_item_cd, ItemRegistry.nameOf(slot.itemId), slot.count)
                } else {
                    stringResource(R.string.craft_slot_empty)
                }
                Box(
                    modifier = Modifier
                        .size(slotPx)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (selected) SteelHighlight.copy(alpha = 0.55f) else ObsidianSlateDeep.copy(alpha = 0.85f))
                        .border(
                            if (selected) 2.dp else 1.dp,
                            when {
                                selected -> VoidEmerald
                                isFilthy -> FilthyBrown
                                else -> SteelBorder
                            },
                            RoundedCornerShape(6.dp),
                        )
                        .semantics { contentDescription = slotDesc }
                        .testTag("hotbar_slot_$i")
                        .clickable {
                            revealSeq++
                            onCommand(GameCommand.SelectHotbar(i))
                        },
                ) {
                    if (slot != null && !slot.isEmpty) {
                        PixelItemIcon(
                            itemId = slot.itemId,
                            modifier = Modifier
                                .size((slotPx.value * 0.62f).dp)
                                .align(Alignment.Center),
                        )
                        if (slot.count > 1) {
                            Text(
                                text = "${slot.count}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = CrispIvory,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(end = 3.dp, bottom = 1.dp),
                            )
                        }
                        if (isFilthy) {
                            Text(
                                text = stringResource(R.string.slot_filthy_tag),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ObsidianSlateDeep,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 2.dp, top = 2.dp)
                                    .background(FilthyBrown, RoundedCornerShape(3.dp))
                                    .padding(horizontal = 2.dp),
                            )
                        } else if (slot.enchant in ToolEnchant.SILK_TOUCH..ToolEnchant.FORTUNE_3) {
                            Text(
                                text = ToolEnchant.shortLabel(slot.enchant),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = ArcaneAmethyst,
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(start = 2.dp, top = 1.dp),
                            )
                        }
                        val maxDur = ItemRegistry.get(slot.itemId)?.toolTier?.durability ?: 0
                        if (maxDur > 0 && slot.durability in 1 until maxDur) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.BottomCenter)
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                                    .fillMaxWidth()
                                    .height(2.dp)
                                    .background(Color.Black),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth((slot.durability.toFloat() / maxDur).coerceIn(0f, 1f))
                                        .background(VoidEmerald),
                                )
                            }
                        }
                    }
                }
            }
            Box(
                modifier = Modifier
                    .size(slotPx)
                    .clip(RoundedCornerShape(6.dp))
                    .background(ObsidianSlateDeep.copy(alpha = 0.9f))
                    .border(
                        1.dp,
                        if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG && hud.nearbyGroundDrops.isNotEmpty()) {
                            Color(0xFF38BDF8)
                        } else {
                            SolarGold.copy(alpha = 0.6f)
                        },
                        RoundedCornerShape(6.dp),
                    )
                    .testTag("btn_open_pack")
                    .clickable { onToggleDrawer(HudDrawer.CRAFT) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Rounded.GridView,
                    contentDescription = stringResource(R.string.hud_cd_backpack),
                    tint = SolarGold,
                    modifier = Modifier.size(22.dp),
                )
                if (hud.worldMode == WorldMode.TIME_FREEZE_DEBUG && hud.nearbyGroundDrops.isNotEmpty()) {
                    Text(
                        text = "${hud.nearbyGroundDrops.size}",
                        style = MaterialTheme.typography.labelSmall,
                        color = ObsidianSlateDeep,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(2.dp)
                            .background(Color(0xFF38BDF8), RoundedCornerShape(4.dp))
                            .padding(horizontal = 3.dp)
                            .testTag("badge_pack_ground_count"),
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusEffectBadge(
    icon: ImageVector,
    label: String,
    seconds: Int,
    accent: Color,
    tag: String,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier
            .testTag(tag)
            .background(ObsidianSlatePanel, RoundedCornerShape(6.dp))
            .border(1.2.dp, accent.copy(alpha = 0.85f), RoundedCornerShape(6.dp))
            .padding(horizontal = 7.dp, vertical = 2.dp),
    ) {
        Icon(
            imageVector = icon,
            contentDescription = stringResource(R.string.hud_debuff_cd, label, seconds),
            tint = accent,
            modifier = Modifier.size(13.dp),
        )
        Text(
            text = stringResource(R.string.hud_debuff_timer, label, seconds),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = accent,
        )
    }
}
