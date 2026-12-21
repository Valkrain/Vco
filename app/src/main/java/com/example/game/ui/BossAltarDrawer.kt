package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.game.core.GameCommand
import com.example.game.core.HudSnapshot
import com.example.game.core.InventoryOps
import com.example.game.core.InventorySlot
import com.example.game.core.ItemId
import com.example.game.core.ItemRegistry
import com.example.game.core.ProgressionRegistry
import com.example.ui.theme.ArcaneAmethyst
import com.example.ui.theme.CrispIvory
import com.example.ui.theme.MutedMist
import com.example.ui.theme.ObsidianSlateDeep
import com.example.ui.theme.SolarGold
import com.example.ui.theme.SteelBorder
import com.example.ui.theme.SteelSurface
import com.example.ui.theme.VoidEmerald

@Composable
internal fun BossAltarContent(
    hud: HudSnapshot,
    slotArray: Array<InventorySlot>,
    onCommand: (GameCommand) -> Unit,
) {
    var selectedTab by remember { mutableStateOf(0) } // 0 = Boss Altar, 1 = End Portal

    Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val tabLabels = listOf(
                stringResource(R.string.altar_tab_boss),
                stringResource(R.string.altar_tab_portal),
            )
            tabLabels.forEachIndexed { idx, label ->
                val active = selectedTab == idx
                val accent = if (idx == 0) ArcaneAmethyst else VoidEmerald
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(if (active) accent.copy(alpha = 0.25f) else SteelSurface)
                        .border(1.5.dp, if (active) accent else SteelBorder, RoundedCornerShape(6.dp))
                        .testTag(if (idx == 0) "tab_boss_altar" else "tab_end_portal")
                        .clickable { selectedTab = idx },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(label, style = MaterialTheme.typography.labelLarge, color = if (active) accent else CrispIvory)
                }
            }
        }

        if (selectedTab == 0) {
            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    Text(
                        text = stringResource(R.string.altar_boss_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMist,
                    )
                    Spacer(Modifier.height(4.dp))
                }
                items(ProgressionRegistry.bosses, key = { it.id }) { boss ->
                    val rec = hud.bossProgress.getOrNull(boss.id)
                    val orbCount = InventoryOps.countOf(slotArray, boss.orbItemId)
                    val canSummon = orbCount > 0 && hud.activeBoss == null && hud.activeDragon == null
                    val accent = Color(boss.accentColor)

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                            .border(1.5.dp, if (canSummon) accent else SteelBorder, RoundedCornerShape(8.dp))
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        PixelItemIcon(boss.orbItemId, Modifier.size(42.dp))
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(boss.name, style = MaterialTheme.typography.titleMedium, color = accent)
                                if (rec?.trophyUnlocked == true) {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = stringResource(R.string.altar_cd_defeated),
                                        tint = SolarGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        stringResource(R.string.altar_defeat_count, rec.defeatCount),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = SolarGold,
                                    )
                                }
                            }
                            Text(
                                stringResource(R.string.altar_boss_stats, boss.title, boss.maxHp.toInt()),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MutedMist,
                            )
                            Text(
                                text = stringResource(
                                    R.string.altar_boss_orb_owned,
                                    ItemRegistry.nameOf(boss.orbItemId),
                                    orbCount,
                                ),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (orbCount > 0) VoidEmerald else MutedMist,
                            )
                        }
                        Button(
                            onClick = { onCommand(GameCommand.SummonBoss(boss.id)) },
                            enabled = canSummon,
                            colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmethyst, contentColor = ObsidianSlateDeep),
                            modifier = Modifier.height(48.dp).testTag("summon_boss_${boss.id}"),
                        ) {
                            Text(
                                stringResource(
                                    if (hud.activeBoss != null || hud.activeDragon != null) {
                                        R.string.altar_action_active
                                    } else {
                                        R.string.altar_action_summon
                                    },
                                ),
                                style = MaterialTheme.typography.labelLarge,
                            )
                        }
                    }
                }
            }
        } else {
            val eyesOwned = InventoryOps.countOf(slotArray, ItemId.ENDER_EYE)
            val needed = ProgressionRegistry.END_PORTAL_REQUIRED_EYES
            val canSocket = hud.portalUnlocked && hud.portalEyesSocketed < needed && eyesOwned > 0
            val canEnter = hud.portalActive && hud.activeDragon == null && hud.activeBoss == null

            LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(ObsidianSlateDeep, RoundedCornerShape(8.dp))
                            .border(
                                1.5.dp,
                                when {
                                    hud.portalActive -> ArcaneAmethyst
                                    hud.portalUnlocked -> VoidEmerald
                                    else -> SteelBorder
                                },
                                RoundedCornerShape(8.dp),
                            )
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                PixelItemIcon(ItemId.ENDER_EYE, Modifier.size(40.dp))
                                Column {
                                    Text(
                                        stringResource(R.string.portal_arch_title),
                                        style = MaterialTheme.typography.titleLarge,
                                        color = CrispIvory,
                                    )
                                    Text(
                                        text = when {
                                            hud.portalActive -> stringResource(R.string.portal_desc_active)
                                            hud.portalUnlocked -> stringResource(R.string.portal_desc_unlocked, needed)
                                            else -> stringResource(R.string.portal_desc_locked)
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (hud.portalUnlocked) VoidEmerald else MutedMist,
                                    )
                                }
                            }
                            if (hud.dragonDefeatedCount > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier
                                        .background(SolarGold.copy(alpha = 0.2f), RoundedCornerShape(6.dp))
                                        .border(1.dp, SolarGold, RoundedCornerShape(6.dp))
                                        .padding(horizontal = 8.dp, vertical = 4.dp),
                                ) {
                                    Icon(
                                        Icons.Rounded.EmojiEvents,
                                        contentDescription = stringResource(R.string.portal_cd_dragon_slain),
                                        tint = SolarGold,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        stringResource(R.string.altar_defeat_count, hud.dragonDefeatedCount),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = SolarGold,
                                    )
                                }
                            }
                        }

                        // 6 Ender Eye Socket Pips
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            for (i in 0 until needed) {
                                val filled = i < hud.portalEyesSocketed
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .background(
                                            if (filled) VoidEmerald.copy(alpha = 0.25f) else SteelSurface.copy(alpha = 0.5f),
                                            RoundedCornerShape(6.dp),
                                        )
                                        .border(
                                            1.5.dp,
                                            if (filled) VoidEmerald else SteelBorder,
                                            RoundedCornerShape(6.dp),
                                        ),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    if (filled) {
                                        PixelItemIcon(ItemId.ENDER_EYE, Modifier.size(28.dp))
                                    } else {
                                        Text(stringResource(R.string.common_number, i + 1), style = MaterialTheme.typography.labelMedium, color = MutedMist)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = stringResource(R.string.portal_eyes_status, eyesOwned, hud.portalEyesSocketed, needed),
                                style = MaterialTheme.typography.labelLarge,
                                color = if (eyesOwned > 0 || hud.portalActive) VoidEmerald else MutedMist,
                            )
                            Text(
                                text = stringResource(R.string.portal_break_progress, hud.blocksMined),
                                style = MaterialTheme.typography.labelMedium,
                                color = SolarGold,
                            )
                        }

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onCommand(GameCommand.SocketEnderEye) },
                                enabled = canSocket,
                                colors = ButtonDefaults.buttonColors(containerColor = VoidEmerald, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_socket_eye"),
                            ) {
                                Text(
                                    stringResource(
                                        if (hud.portalEyesSocketed >= needed) {
                                            R.string.portal_action_all_socketed
                                        } else {
                                            R.string.portal_action_socket_eye
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                            Button(
                                onClick = { onCommand(GameCommand.EnterEndPortal) },
                                enabled = canEnter,
                                colors = ButtonDefaults.buttonColors(containerColor = ArcaneAmethyst, contentColor = ObsidianSlateDeep),
                                modifier = Modifier.weight(1f).height(48.dp).testTag("btn_enter_portal"),
                            ) {
                                Text(
                                    stringResource(
                                        when {
                                            hud.activeDragon != null -> R.string.portal_action_dragon_active
                                            hud.dragonDefeatedCount > 0 -> R.string.portal_action_fight_again
                                            else -> R.string.portal_action_enter
                                        },
                                    ),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
                item {
                    Text(
                        text = stringResource(R.string.portal_dragon_tip),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedMist,
                    )
                }
            }
        }
    }
}
