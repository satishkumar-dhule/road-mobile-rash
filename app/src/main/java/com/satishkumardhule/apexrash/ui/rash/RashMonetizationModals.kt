package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.satishkumardhule.apexrash.R
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.SportsMartialArts
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.rash.ContractKind
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashMonetizationCatalog
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.StoreProductKind
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
internal fun RashStoreModal(
    state: RashUiState,
    onPurchaseProduct: (String) -> Unit,
    onClaimDailyCrate: () -> Unit,
    onClose: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val today = remember { System.currentTimeMillis() / 86_400_000L }
    val crateClaimed = state.dailySupplySpinDay == today

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("store_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModalHeaderRow(
            title = "APEX PADDOCK STORE",
            subtitle = if (state.vipActive) "VIP PRO CLUB ACTIVE (+35% CASH)" else "BUNDLES, PASSES & CROWN PACKS",
            accent = RashGold,
            cash = fmt.format(state.cash),
            tokens = state.tokens,
            closeTag = "store_close_button",
            onClose = onClose
        )

        if (!state.lastStoreBanner.isNullOrBlank()) {
            Surface(
                shape = CutCornerShape(topEnd = 9.dp, bottomStart = 9.dp),
                color = RashGreen.copy(alpha = 0.16f),
                border = BorderStroke(1.dp, RashGreen.copy(alpha = 0.7f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = state.lastStoreBanner,
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                    color = RashGreen,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    maxLines = 2
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Daily Sponsor Supply Drop Crate (Opt-in Rewarded Offer) with Showroom Showcase Backdrop
            Surface(
                shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                color = RashSurfaceElevated,
                border = BorderStroke(1.2.dp, RashCyan.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_garage),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.24f,
                        modifier = Modifier.matchParentSize()
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (state.vipActive) "VIP 2X SPONSOR SUPPLY CRATE" else "DAILY SPONSOR SUPPLY CRATE",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily),
                                color = RashCyan,
                                maxLines = 1
                            )
                            Text(
                                text = if (state.vipActive) "+$2,400 Cash • +10 Crowns • +90 Pass XP" else "+$1,200 Cash • +5 Crowns • +90 Pass XP",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        StickyPrimaryCta(
                            text = if (crateClaimed) "CLAIMED" else "OPEN FREE",
                            onClick = onClaimDailyCrate,
                            enabled = !crateClaimed,
                            tone = if (crateClaimed) RashTone.NEUTRAL else RashTone.NITRO,
                            height = 48.dp,
                            tag = "store_daily_crate",
                            modifier = Modifier.width(126.dp)
                        )
                    }
                }
            }

            RashMonetizationCatalog.storeProducts.forEach { prod ->
                val alreadyOwned = when (prod.kind) {
                    StoreProductKind.STARTER_BUNDLE -> state.starterPackPurchased
                    StoreProductKind.VIP_PRO_PASS -> state.vipActive
                    StoreProductKind.ROAD_PASS_ELITE -> state.roadPassVipUnlocked
                    else -> false
                }
                val accent = when {
                    prod.kind == StoreProductKind.VIP_PRO_PASS -> RashGold
                    prod.isBestValue -> RashMagenta
                    prod.kind == StoreProductKind.ROAD_PASS_ELITE -> RashCyan
                    else -> RashAmber
                }
                Surface(
                    shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                    color = RashSurfaceElevated,
                    border = BorderStroke(if (prod.isBestValue) 1.4.dp else 1.dp, accent.copy(alpha = 0.72f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Surface(
                                    shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
                                    color = accent.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = prod.badge,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 9.5.sp
                                        ),
                                        color = accent,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = prod.title,
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = DisplayFontFamily),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = prod.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        StickyPrimaryCta(
                            text = if (alreadyOwned) "ACTIVE" else prod.priceDisplay,
                            onClick = { onPurchaseProduct(prod.id) },
                            enabled = !alreadyOwned,
                            tone = if (alreadyOwned) RashTone.EMERALD else if (prod.isBestValue) RashTone.EMBER else RashTone.NITRO,
                            height = 48.dp,
                            tag = "store_buy_${prod.id}",
                            modifier = Modifier.width(114.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun RashRoadPassModal(
    state: RashUiState,
    onClaimTier: (tier: Int, vipTrack: Boolean) -> Unit,
    onUpgradeElitePass: () -> Unit,
    onClose: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val tierReached = RashMonetizationCatalog.currentPassTier(state.roadPassXp)
    val frac = RashMonetizationCatalog.passProgressInCurrentTier(state.roadPassXp)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 520.dp)
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("roadpass_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModalHeaderRow(
            title = RashMonetizationCatalog.SEASON_TITLE,
            subtitle = "TIER $tierReached / 20 • ${state.roadPassXp} PASS XP",
            accent = RashCyan,
            cash = fmt.format(state.cash),
            tokens = state.tokens,
            closeTag = "roadpass_close_button",
            onClose = onClose
        )

        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
            LinearProgressIndicator(
                progress = { frac },
                color = RashCyan,
                trackColor = RashSurfaceElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CutCornerShape(4.dp))
            )
            if (!state.roadPassVipUnlocked) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ELITE TRACK: +25% XP, APEX CARBON LIVERY & CROWN GOLD GLOW",
                        style = MaterialTheme.typography.labelSmall,
                        color = RashGold,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    StickyPrimaryCta(
                        text = "UNLOCK ELITE \$4.99",
                        onClick = onUpgradeElitePass,
                        tone = RashTone.EMBER,
                        height = 48.dp,
                        tag = "roadpass_upgrade_button",
                        modifier = Modifier.width(168.dp)
                    )
                }
            }
        }

        Column(
            modifier = Modifier
                .weight(1f, fill = false)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            RashMonetizationCatalog.roadPassTiers.forEach { t ->
                val unlocked = state.roadPassXp >= t.xpRequired
                val freeClaimed = t.tier in state.claimedFreePassTiers
                val vipClaimed = t.tier in state.claimedVipPassTiers
                Surface(
                    shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                    color = if (unlocked) RashSurfaceElevated else RashSurface,
                    border = BorderStroke(1.dp, if (unlocked) RashCyan.copy(alpha = 0.55f) else RashBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                            color = if (unlocked) RashCyan else RashVoid,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "T${t.tier}",
                                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = DisplayFontFamily),
                                    color = if (unlocked) RashInk else TextMuted
                                )
                            }
                        }

                        // Free Reward
                        PassTrackSlot(
                            trackTag = "FREE",
                            label = t.freeLabel,
                            unlocked = unlocked,
                            claimed = freeClaimed,
                            lockedByPaywall = false,
                            accent = RashGreen,
                            tag = "roadpass_claim_free_${t.tier}",
                            onClick = { onClaimTier(t.tier, false) },
                            modifier = Modifier.weight(1f)
                        )

                        // VIP Reward
                        PassTrackSlot(
                            trackTag = "ELITE",
                            label = t.vipLabel,
                            unlocked = unlocked,
                            claimed = vipClaimed,
                            lockedByPaywall = !state.roadPassVipUnlocked,
                            accent = RashGold,
                            tag = "roadpass_claim_vip_${t.tier}",
                            onClick = { onClaimTier(t.tier, true) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PassTrackSlot(
    trackTag: String,
    label: String,
    unlocked: Boolean,
    claimed: Boolean,
    lockedByPaywall: Boolean,
    accent: Color,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val canClaim = unlocked && !claimed && !lockedByPaywall
    Surface(
        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
        color = when {
            claimed -> RashVoid.copy(alpha = 0.6f)
            canClaim -> accent.copy(alpha = 0.18f)
            else -> RashVoid.copy(alpha = 0.85f)
        },
        border = BorderStroke(
            width = if (canClaim) 1.3.dp else 1.dp,
            color = if (canClaim) accent else RashBorder
        ),
        modifier = modifier
            .heightIn(min = 48.dp)
            .let { if (canClaim) it.clickable(onClick = onClick) else it }
            .testTag(tag)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = trackTag,
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                    color = accent
                )
                Text(
                    text = when {
                        claimed -> "CLAIMED"
                        lockedByPaywall -> "VIP"
                        canClaim -> "CLAIM"
                        else -> "LOCKED"
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.sp),
                    color = if (canClaim) RashInk else if (claimed) RashGreen else TextMuted,
                    modifier = if (canClaim) {
                        Modifier
                            .background(accent, CutCornerShape(4.dp))
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    } else Modifier
                )
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                color = if (claimed) TextMuted else TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun RashContractsModal(
    state: RashUiState,
    onClaimContract: (ContractKind) -> Unit,
    onClose: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("contracts_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModalHeaderRow(
            title = "DAILY CONTRACTS",
            subtitle = "COMPLETE OBJECTIVES TO EARN CASH, CROWNS & PASS XP",
            accent = RashMagenta,
            cash = fmt.format(state.cash),
            tokens = state.tokens,
            closeTag = "contracts_close_button",
            onClose = onClose
        )

        state.activeContracts.forEach { contract ->
            val progFrac = (contract.progress.toFloat() / contract.kind.target.coerceAtLeast(1)).coerceIn(0f, 1f)
            Surface(
                shape = CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp),
                color = RashSurfaceElevated,
                border = BorderStroke(
                    width = if (contract.isClaimable) 1.4.dp else 1.dp,
                    color = if (contract.isClaimable) RashGreen else RashBorder
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = contract.kind.title,
                            style = MaterialTheme.typography.titleSmall.copy(fontFamily = DisplayFontFamily),
                            color = TextPrimary,
                            maxLines = 1
                        )
                        Text(
                            text = contract.kind.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LinearProgressIndicator(
                                progress = { progFrac },
                                color = if (contract.isComplete) RashGreen else RashMagenta,
                                trackColor = RashVoid,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(7.dp)
                                    .clip(CutCornerShape(3.dp))
                            )
                            Text(
                                text = "${contract.progress}/${contract.kind.target}",
                                style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                                color = TextPrimary
                            )
                        }
                        Text(
                            text = "+$${fmt.format(contract.kind.rewardCash)} • +${contract.kind.rewardTokens} CROWNS • +${contract.kind.rewardPassXp} XP",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                            color = RashGold
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    StickyPrimaryCta(
                        text = when {
                            contract.claimed -> "DONE"
                            contract.isClaimable -> "CLAIM"
                            else -> "ACTIVE"
                        },
                        onClick = { onClaimContract(contract.kind) },
                        enabled = contract.isClaimable,
                        tone = if (contract.isClaimable) RashTone.EMERALD else RashTone.NEUTRAL,
                        height = 48.dp,
                        tag = "contract_claim_${contract.kind.name}",
                        modifier = Modifier.width(96.dp)
                    )
                }
            }
        }
    }
}

@Composable
internal fun RashDailyCalendarModal(
    state: RashUiState,
    onClaimDailyLogin: () -> Unit,
    onClose: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val today = remember { System.currentTimeMillis() / 86_400_000L }
    val canClaimToday = state.lastLoginClaimEpochDay != today

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("daily_calendar_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModalHeaderRow(
            title = "7-DAY CHECK-IN STREAK",
            subtitle = if (state.vipActive) "VIP PRO 2X REWARDS ACTIVE" else "CHECK IN DAILY TO UNLOCK THE DAY-7 APEX CRATE",
            accent = RashGold,
            cash = fmt.format(state.cash),
            tokens = state.tokens,
            closeTag = "daily_close_button",
            onClose = onClose
        )

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            RashMonetizationCatalog.dailyCalendar.chunked(4).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    rowItems.forEach { day ->
                        val isPast = day.dayIndex < state.loginStreakDay && !(canClaimToday && day.dayIndex == state.loginStreakDay)
                        val isToday = canClaimToday && day.dayIndex == state.loginStreakDay
                        Surface(
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                            color = when {
                                isToday -> RashGold.copy(alpha = 0.22f)
                                day.highlight -> RashMagenta.copy(alpha = 0.14f)
                                else -> RashSurfaceElevated
                            },
                            border = BorderStroke(
                                width = if (isToday) 1.5.dp else 1.dp,
                                color = if (isToday) RashGold else if (isPast) RashGreen.copy(alpha = 0.6f) else RashBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 76.dp)
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "DAY ${day.dayIndex + 1}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                    color = if (isToday) RashGold else TextSecondary
                                )
                                Text(
                                    text = day.label,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.5.sp),
                                    color = TextPrimary,
                                    maxLines = 2
                                )
                                Text(
                                    text = when {
                                        isPast -> "CLAIMED"
                                        isToday -> "READY"
                                        else -> "+${day.rewardPassXp} XP"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isToday) RashGreen else if (isPast) RashGreen else TextMuted
                                )
                            }
                        }
                    }
                    if (rowItems.size < 4) {
                        Spacer(modifier = Modifier.weight((4 - rowItems.size).toFloat()))
                    }
                }
            }
        }

        StickyPrimaryCta(
            text = if (canClaimToday) "CLAIM DAY ${state.loginStreakDay + 1} REWARD" else "TODAY'S REWARD CLAIMED",
            onClick = onClaimDailyLogin,
            enabled = canClaimToday,
            tone = if (canClaimToday) RashTone.EMERALD else RashTone.NEUTRAL,
            height = 48.dp,
            tag = "daily_claim_button",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun RashDailyEventModal(
    state: RashUiState,
    onLaunchDailyEvent: () -> Unit,
    onClose: () -> Unit
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val today = remember { System.currentTimeMillis() / 86_400_000L }
    val spec = remember(today) { RashMonetizationCatalog.dailyFeaturedForDay(today, RashCatalog.tracks) }
    val track = remember(spec.trackIndex) { RashCatalog.trackByIndex(spec.trackIndex) }
    val completedToday = state.dailyFeaturedCompletedDay == today

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("daily_event_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        ModalHeaderRow(
            title = spec.eventTitle,
            subtitle = "${track.worldRegion} • ${track.country.uppercase(Locale.US)}",
            accent = RashAmber,
            cash = fmt.format(state.cash),
            tokens = state.tokens,
            closeTag = "daily_event_close_button",
            onClose = onClose
        )

        Surface(
            shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
            color = RashAmber.copy(alpha = 0.14f),
            border = BorderStroke(1.2.dp, RashAmber.copy(alpha = 0.7f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = spec.modifierTag,
                    style = MaterialTheme.typography.titleSmall.copy(fontFamily = DisplayFontFamily),
                    color = RashAmber
                )
                Text(
                    text = "FINISH TOP 3 FOR +${spec.bonusTokens} CROWNS, +$${fmt.format(spec.bonusCash)} CASH & 2X PASS XP",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextPrimary
                )
                Text(
                    text = if (completedToday) "BOUNTY ALREADY CLEARED TODAY (STANDARD PAYOUTS ACTIVE)" else "DAILY BOUNTY ACTIVE • PAR ${spec.parTimeSec.toInt()}s",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (completedToday) RashGreen else RashCyan
                )
            }
        }

        StickyPrimaryCta(
            text = "LAUNCH BOUNTY RACE",
            leadingIcon = Icons.Rounded.Flag,
            onClick = onLaunchDailyEvent,
            tone = RashTone.EMBER,
            height = 50.dp,
            tag = "daily_event_launch_button",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
internal fun RashHowToPlayModal(
    onClose: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("howtoplay_modal"),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "SIGNAL TRAP // TACTICAL BRIEF",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                    color = RashCyan
                )
                Text(
                    text = "OUTSMART BLOCKERS, TAKE EXITS & EARN 3-STAR MASTERY",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
            RashPillIconButton(
                icon = Icons.Rounded.Close,
                contentDescription = "Close",
                onClick = onClose,
                tag = "howtoplay_close_button"
            )
        }

        HowToRow(
            icon = Icons.Rounded.TurnRight,
            accent = RashAmber,
            title = "1. BAIT PETTY BLOCKERS",
            body = "Toggle Left/Right Turn Signals before passing slow blockers so they swerve into the signal—opening your real overtaking lane & filling N2O."
        )
        HowToRow(
            icon = Icons.Rounded.DirectionsCar,
            accent = RashCyan,
            title = "2. CLEAR 5TH-LANE EXITS",
            body = "Watch overhead gantries and merge cleanly into 5th-lane highway exits for instant cash, streak multipliers, and clean-merge star ratings."
        )
        HowToRow(
            icon = Icons.Rounded.SportsMartialArts,
            accent = RashMagenta,
            title = "3. SIDE-RAM, NITRO & POLICE HEAT",
            body = "Tap RAM when hugging rivals or stubborn blockers to clear a path. Manage police interceptors with stealth pills and shortcut forks."
        )

        StickyPrimaryCta(
            text = "GOT IT — HIT THE HIGHWAY",
            onClick = onClose,
            tone = RashTone.NITRO,
            height = 48.dp,
            tag = "howtoplay_gotit_button",
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun HowToRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    accent: Color,
    title: String,
    body: String
) {
    Surface(
        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
        color = RashSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily),
                    color = accent
                )
                Text(
                    text = body,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun ModalHeaderRow(
    title: String,
    subtitle: String,
    accent: Color,
    cash: String,
    tokens: Int,
    closeTag: String,
    onClose: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RashCrownPill(tokens = tokens)
                RashCashPill(formattedCash = cash)
                RashPillIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Close",
                    onClick = onClose,
                    tag = closeTag
                )
            }
        }
        HorizontalDivider(color = RashBorder)
    }
}
