package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.monetization.DailyMission
import com.satishkumardhule.apexrash.monetization.DailyRewardDay
import com.satishkumardhule.apexrash.monetization.Entitlements
import com.satishkumardhule.apexrash.monetization.MonetizationConfig
import com.satishkumardhule.apexrash.monetization.RoadPassTier
import com.satishkumardhule.apexrash.monetization.StoreNoticeDialog
import com.satishkumardhule.apexrash.monetization.StoreProduct
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashBorderSubtle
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

private val StoreCardShape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
private val StoreChipShape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp)

@Composable
internal fun StoreVipHeroCard(
    product: StoreProduct,
    owned: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        shape = StoreCardShape,
        color = RashSurface,
        border = BorderStroke(1.3.dp, RashGold.copy(alpha = 0.72f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .clickable(enabled = !owned, onClick = onBuy)
            .testTag("store_vip_hero_card")
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_store_vip_banner),
                contentDescription = "Apex VIP Pass luxury showroom banner",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            // Left-to-right obsidian gradient protecting typography over the dark negative space
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xEC090B0E),
                            0.52f to Color(0xD4090B0E),
                            0.82f to Color(0x5E090B0E),
                            1.0f to Color(0x28090B0E)
                        )
                    )
            )
            // Subtle champagne top trim line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .background(
                        Brush.horizontalGradient(
                            listOf(RashGold, RashGold.copy(alpha = 0.25f), Color.Transparent)
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 12.dp else 16.dp, vertical = if (compact) 10.dp else 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoreBadgePill(
                        text = if (owned) "ACTIVE MEMBER" else (product.badge ?: "VIP"),
                        accent = if (owned) RashGreen else RashGold
                    )
                    StoreBadgePill(
                        text = MonetizationConfig.SEASON_ID,
                        accent = RashCyan
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 3.dp)) {
                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = if (compact) 22.sp else 27.sp,
                            letterSpacing = 1.4.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = product.subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = BodyFontFamily,
                            fontSize = if (compact) 10.sp else 11.sp
                        ),
                        color = RashGold.copy(alpha = 0.92f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (!compact) Spacer(modifier = Modifier.height(2.dp))
                    product.perks.take(3).forEach { perk ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = RashGold,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = perk,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = BodyFontFamily,
                                    fontSize = if (compact) 9.5.sp else 10.sp
                                ),
                                color = Color(0xFFE6EBF2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    StoreActionButton(
                        label = if (owned) "UNLOCKED" else product.formattedPrice,
                        accent = if (owned) RashGreen else RashGold,
                        enabled = !owned,
                        onClick = onBuy,
                        modifier = Modifier.testTag("store_buy_${product.sku}")
                    )
                    Text(
                        text = if (compact) "Play Billing" else "Instant VIP sync • Play Billing",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = BodyFontFamily,
                            fontSize = 9.sp
                        ),
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
internal fun StoreStarterBannerCard(
    product: StoreProduct,
    owned: Boolean,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        shape = StoreCardShape,
        color = RashSurface,
        border = BorderStroke(1.1.dp, RashMagenta.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .clickable(enabled = !owned, onClick = onBuy)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                painter = painterResource(id = R.drawable.img_hero_garage),
                contentDescription = "Street Starter Pack garage bundle",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color(0xF0090A0C),
                            0.60f to Color(0xCE090A0C),
                            1.0f to Color(0xA6090A0C)
                        )
                    )
            )
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = if (compact) 10.dp else 14.dp, vertical = if (compact) 6.dp else 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    StoreBadgePill(
                        text = if (owned) "OWNED" else (product.badge ?: "BUNDLE"),
                        accent = if (owned) RashGreen else RashMagenta
                    )
                    Text(
                        text = product.title,
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = if (compact) 16.sp else 20.sp,
                            letterSpacing = 1.0.sp,
                            fontStyle = FontStyle.Italic
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "+$12,000 Cash + Ad-Free",
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontFamily = BodyFontFamily,
                            fontSize = if (compact) 9.5.sp else 10.5.sp
                        ),
                        color = Color(0xFFDCE3EC),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                StoreActionButton(
                    label = if (owned) "CLAIMED" else product.formattedPrice,
                    accent = if (owned) RashGreen else RashMagenta,
                    enabled = !owned,
                    onClick = onBuy,
                    modifier = Modifier.testTag("store_buy_${product.sku}")
                )
            }
        }
    }
}

@Composable
internal fun StoreProductCard(
    product: StoreProduct,
    owned: Boolean,
    accent: Color,
    onBuy: () -> Unit,
    modifier: Modifier = Modifier,
    compact: Boolean = false
) {
    Surface(
        shape = StoreCardShape,
        color = RashSurfaceElevated,
        border = BorderStroke(1.dp, if (owned) RashGreen.copy(alpha = 0.65f) else accent.copy(alpha = 0.42f)),
        modifier = modifier
            .fillMaxWidth()
            .clip(StoreCardShape)
            .clickable(enabled = !owned, onClick = onBuy)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = if (compact) 9.dp else 12.dp, vertical = if (compact) 6.dp else 10.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 2.dp else 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = when (product.sku) {
                                MonetizationConfig.SKU_REMOVE_ADS -> Icons.Rounded.Shield
                                MonetizationConfig.SKU_DOUBLE_CASH -> Icons.Rounded.Bolt
                                MonetizationConfig.SKU_SEASON_01_VIP -> Icons.Rounded.WorkspacePremium
                                else -> Icons.Rounded.Star
                            },
                            contentDescription = null,
                            tint = if (owned) RashGreen else accent,
                            modifier = Modifier.size(if (compact) 14.dp else 18.dp)
                        )
                        Text(
                            text = product.title,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = if (compact) 12.5.sp else 15.sp,
                                letterSpacing = 0.7.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (!compact && (product.badge != null || owned)) {
                        StoreBadgePill(
                            text = if (owned) "OWNED" else product.badge!!,
                            accent = if (owned) RashGreen else accent
                        )
                    }
                }

                Text(
                    text = product.subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = if (compact) 9.sp else 10.sp
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            StoreActionButton(
                label = if (owned) "ACTIVE" else product.formattedPrice,
                accent = if (owned) RashGreen else accent,
                enabled = !owned,
                onClick = onBuy,
                modifier = Modifier.fillMaxWidth().testTag("store_buy_${product.sku}")
            )
        }
    }
}

@Composable
internal fun StoreSponsorDropCard(
    remainingAds: Int,
    onWatchCashDrop: () -> Unit,
    onWatchXpBoost: () -> Unit
) {
    Surface(
        shape = StoreCardShape,
        color = RashSurface,
        border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.45f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = RashCyan, modifier = Modifier.size(18.dp))
                    Text(
                        text = "FREE SPONSOR DROPS",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 15.sp,
                            letterSpacing = 1.sp
                        ),
                        color = TextPrimary
                    )
                }
                StoreBadgePill(text = "$remainingAds LEFT TODAY", accent = RashCyan)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StoreActionButton(
                    label = "+$${MonetizationConfig.FREE_AD_CASH_DROP} AD",
                    accent = RashCyan,
                    enabled = remainingAds > 0,
                    onClick = onWatchCashDrop,
                    modifier = Modifier.weight(1f).testTag("store_ad_cash_button")
                )
                StoreActionButton(
                    label = "+${MonetizationConfig.FREE_AD_PASS_XP} XP AD",
                    accent = RashGold,
                    enabled = remainingAds > 0,
                    onClick = onWatchXpBoost,
                    modifier = Modifier.weight(1f).testTag("store_ad_xp_button")
                )
            }
        }
    }
}

@Composable
internal fun StoreRoadPassTierRow(
    tier: RoadPassTier,
    unlocked: Boolean,
    freeClaimed: Boolean,
    vipClaimed: Boolean,
    vipUnlocked: Boolean,
    onClaimFree: () -> Unit,
    onClaimVip: () -> Unit
) {
    Surface(
        shape = StoreCardShape,
        color = if (unlocked) RashSurfaceElevated else RashSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (unlocked) RashGold.copy(alpha = 0.55f) else RashBorderSubtle
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Tier Number Badge
            Column(
                modifier = Modifier
                    .width(56.dp)
                    .clip(StoreChipShape)
                    .background(if (unlocked) RashMagenta else Color(0xFF171C24))
                    .padding(vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "T${tier.tier}",
                    style = MaterialTheme.typography.titleMedium.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 16.sp
                    ),
                    color = if (unlocked) RashInk else TextMuted
                )
                Text(
                    text = "${tier.xpRequired} XP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = if (unlocked) RashInk.copy(alpha = 0.8f) else TextMuted,
                    maxLines = 1
                )
            }

            // FREE Track Slot
            PassSlotChip(
                trackLabel = "FREE",
                rewardText = tier.freeLabel,
                accent = RashGreen,
                unlocked = unlocked,
                claimed = freeClaimed,
                lockedByVip = false,
                onClick = onClaimFree,
                tag = "pass_claim_free_${tier.tier}",
                modifier = Modifier.weight(1f)
            )

            // VIP Track Slot
            PassSlotChip(
                trackLabel = if (tier.vipHighlight != null) "VIP ★" else "VIP",
                rewardText = tier.vipLabel,
                accent = RashGold,
                unlocked = unlocked && vipUnlocked,
                claimed = vipClaimed,
                lockedByVip = !vipUnlocked,
                onClick = onClaimVip,
                tag = "pass_claim_vip_${tier.tier}",
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun PassSlotChip(
    trackLabel: String,
    rewardText: String,
    accent: Color,
    unlocked: Boolean,
    claimed: Boolean,
    lockedByVip: Boolean,
    onClick: () -> Unit,
    tag: String,
    modifier: Modifier = Modifier
) {
    val clickable = (unlocked && !claimed) || lockedByVip
    val borderCol = when {
        claimed -> RashGreen.copy(alpha = 0.45f)
        unlocked -> accent
        else -> RashBorderSubtle
    }
    Surface(
        shape = StoreChipShape,
        color = when {
            claimed -> RashGreen.copy(alpha = 0.14f)
            unlocked -> accent.copy(alpha = 0.16f)
            else -> RashVoid.copy(alpha = 0.7f)
        },
        border = BorderStroke(1.dp, borderCol),
        modifier = modifier
            .heightIn(min = 48.dp)
            .clip(StoreChipShape)
            .clickable(enabled = clickable, onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = trackLabel,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.8.sp
                    ),
                    color = if (claimed) RashGreen else accent,
                    maxLines = 1
                )
                Text(
                    text = rewardText,
                    style = MaterialTheme.typography.titleSmall.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 14.sp
                    ),
                    color = TextPrimary,
                    maxLines = 1
                )
            }
            when {
                claimed -> Icon(Icons.Rounded.Check, contentDescription = "Claimed", tint = RashGreen, modifier = Modifier.size(16.dp))
                lockedByVip -> Icon(Icons.Rounded.Lock, contentDescription = "Requires VIP", tint = RashGold.copy(alpha = 0.8f), modifier = Modifier.size(15.dp))
                unlocked -> Text(
                    text = "CLAIM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 11.sp
                    ),
                    color = accent
                )
                else -> Icon(Icons.Rounded.Lock, contentDescription = "Locked", tint = TextMuted, modifier = Modifier.size(14.dp))
            }
        }
    }
}

@Composable
internal fun DailyRewardTile(
    reward: DailyRewardDay,
    isToday: Boolean,
    isClaimed: Boolean,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        isClaimed -> RashGreen
        isToday -> RashMagenta
        reward.isGrandPrize -> RashGold
        else -> RashBorder
    }
    Surface(
        shape = StoreChipShape,
        color = when {
            isClaimed -> RashGreen.copy(alpha = 0.14f)
            isToday -> RashMagenta.copy(alpha = 0.16f)
            reward.isGrandPrize -> RashGold.copy(alpha = 0.12f)
            else -> RashSurfaceElevated
        },
        border = BorderStroke(if (isToday) 1.5.dp else 1.dp, accent),
        modifier = modifier
            .heightIn(min = 78.dp)
            .clip(StoreChipShape)
            .clickable(enabled = isToday && !isClaimed, onClick = onClaim)
            .let { if (isToday) it.testTag("daily_claim_today_button") else it }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 7.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = reward.label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = BodyFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.5.sp
                ),
                color = if (isToday) RashMagenta else if (reward.isGrandPrize) RashGold else TextMuted,
                maxLines = 1
            )
            Icon(
                imageVector = if (isClaimed) Icons.Rounded.Check else Icons.Rounded.CardGiftcard,
                contentDescription = null,
                tint = if (isClaimed) RashGreen else if (isToday) RashMagenta else if (reward.isGrandPrize) RashGold else TextSecondary,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = "+$${NumberFormat.getIntegerInstance(Locale.US).format(reward.cashReward)}",
                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 12.sp
                ),
                color = TextPrimary,
                maxLines = 1
            )
        }
    }
}

@Composable
internal fun DailyMissionCard(
    mission: DailyMission,
    onClaim: () -> Unit
) {
    val accent = when {
        mission.claimed -> RashGreen
        mission.canClaim -> RashMagenta
        else -> RashCyan
    }
    Surface(
        shape = StoreCardShape,
        color = RashSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = if (mission.canClaim) 0.9f else 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mission.title,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 15.sp,
                            letterSpacing = 0.8.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    StoreBadgePill(text = "+$${mission.cashReward}", accent = RashGreen)
                    StoreBadgePill(text = "+${mission.passXpReward} XP", accent = RashGold)
                }
                Text(
                    text = mission.description,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 10.sp
                    ),
                    color = TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(5.dp)
                            .background(RashVoid)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(mission.fraction)
                                .height(5.dp)
                                .background(accent)
                        )
                    }
                    Text(
                        text = "${mission.progress}/${mission.target}",
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontFamily = BodyFontFamily,
                            fontSize = 9.5.sp
                        ),
                        color = TextSecondary
                    )
                }
            }
            StoreActionButton(
                label = when {
                    mission.claimed -> "DONE"
                    mission.canClaim -> "CLAIM"
                    else -> "ACTIVE"
                },
                accent = accent,
                enabled = mission.canClaim,
                onClick = onClaim,
                modifier = Modifier.testTag("mission_claim_${mission.id}")
            )
        }
    }
}

@Composable
internal fun StoreActionButton(
    label: String,
    accent: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = StoreChipShape,
        colors = ButtonDefaults.buttonColors(
            containerColor = accent,
            contentColor = RashInk,
            disabledContainerColor = accent.copy(alpha = 0.22f),
            disabledContentColor = TextSecondary
        ),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = modifier.heightIn(min = 48.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontFamily = DisplayFontFamily,
                fontSize = 13.sp,
                letterSpacing = 0.9.sp
            ),
            maxLines = 1,
            softWrap = false
        )
    }
}

@Composable
internal fun StoreBadgePill(
    text: String,
    accent: Color
) {
    Surface(
        shape = StoreChipShape,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(0.9.dp, accent.copy(alpha = 0.7f))
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall.copy(
                fontFamily = BodyFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 9.5.sp,
                letterSpacing = 0.7.sp
            ),
            color = accent,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StoreNoticeDialogOverlay(
    dialog: StoreNoticeDialog,
    onDismiss: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xE0050608))
            .clickable(onClick = onDismiss)
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = StoreCardShape,
            color = RashSurfaceElevated,
            border = BorderStroke(1.3.dp, RashGold.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp)
                .clickable(onClick = {}) // swallow tap inside card
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = dialog.title,
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontFamily = DisplayFontFamily,
                            letterSpacing = 1.2.sp
                        ),
                        color = RashGold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (!dialog.priceBadge.isNullOrBlank()) {
                        StoreBadgePill(text = dialog.priceBadge, accent = RashMagenta)
                    }
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    StoreBadgePill(text = dialog.skuOrPlacement, accent = RashCyan)
                }

                Text(
                    text = dialog.body,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 11.5.sp,
                        lineHeight = 16.sp
                    ),
                    color = TextPrimary
                )

                if (dialog.perks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        dialog.perks.forEach { perk ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Rounded.Check, contentDescription = null, tint = RashGreen, modifier = Modifier.size(14.dp))
                                Text(
                                    text = perk,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = BodyFontFamily,
                                        fontSize = 10.sp
                                    ),
                                    color = Color(0xFFDDE4EE)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = dialog.footerNote,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = TextMuted
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    StoreActionButton(
                        label = "GOT IT",
                        accent = RashGold,
                        enabled = true,
                        onClick = onDismiss,
                        modifier = Modifier.testTag("store_dialog_dismiss_button")
                    )
                }
            }
        }
    }
}

@Composable
internal fun StoreInlineSponsorAndRestoreBar(
    remainingAds: Int,
    onWatchCashDrop: () -> Unit,
    onWatchXpBoost: () -> Unit,
    onRestore: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = StoreCardShape,
        color = RashSurface,
        border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.38f)),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, tint = RashCyan, modifier = Modifier.size(16.dp))
            Text(
                text = "FREE ($remainingAds)",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 10.sp,
                    letterSpacing = 0.5.sp
                ),
                color = RashCyan,
                maxLines = 1
            )
            StoreActionButton(
                label = "+$${MonetizationConfig.FREE_AD_CASH_DROP}",
                accent = RashCyan,
                enabled = remainingAds > 0,
                onClick = onWatchCashDrop,
                modifier = Modifier.weight(1f).testTag("store_ad_cash_button")
            )
            StoreActionButton(
                label = "+${MonetizationConfig.FREE_AD_PASS_XP} XP",
                accent = RashGold,
                enabled = remainingAds > 0,
                onClick = onWatchXpBoost,
                modifier = Modifier.weight(1f).testTag("store_ad_xp_button")
            )
            if (onRestore != null) {
                OutlinedButton(
                    onClick = onRestore,
                    shape = StoreChipShape,
                    border = BorderStroke(1.dp, RashBorder),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = TextSecondary),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("store_restore_purchases_button")
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = "Restore purchases", modifier = Modifier.size(15.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "RESTORE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 10.sp
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun StoreRoadPassTierColumn(
    tier: RoadPassTier,
    unlocked: Boolean,
    freeClaimed: Boolean,
    vipClaimed: Boolean,
    vipUnlocked: Boolean,
    onClaimFree: () -> Unit,
    onClaimVip: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = StoreCardShape,
        color = if (unlocked) RashSurfaceElevated else RashSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (unlocked) RashGold.copy(alpha = 0.62f) else RashBorderSubtle
        ),
        modifier = modifier
            .width(146.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(StoreChipShape)
                    .background(if (unlocked) RashMagenta else Color(0xFF171C24))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "TIER ${tier.tier}",
                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 12.sp
                    ),
                    color = if (unlocked) RashInk else TextMuted,
                    maxLines = 1
                )
                Text(
                    text = "${tier.xpRequired} XP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = if (unlocked) RashInk.copy(alpha = 0.85f) else TextMuted,
                    maxLines = 1
                )
            }

            PassSlotChip(
                trackLabel = "FREE",
                rewardText = tier.freeLabel,
                accent = RashGreen,
                unlocked = unlocked,
                claimed = freeClaimed,
                lockedByVip = false,
                onClick = onClaimFree,
                tag = "pass_claim_free_${tier.tier}",
                modifier = Modifier.fillMaxWidth().weight(1f)
            )

            if (vipUnlocked || com.satishkumardhule.apexrash.BuildConfig.ENABLE_LIVE_MONETIZATION) {
                PassSlotChip(
                    trackLabel = if (tier.vipHighlight != null) "VIP ★" else "VIP",
                    rewardText = tier.vipLabel,
                    accent = RashGold,
                    unlocked = unlocked && vipUnlocked,
                    claimed = vipClaimed,
                    lockedByVip = !vipUnlocked,
                    onClick = onClaimVip,
                    tag = "pass_claim_vip_${tier.tier}",
                    modifier = Modifier.fillMaxWidth().weight(1f)
                )
            }
        }
    }
}

@Composable
internal fun DailyMissionCompactCard(
    mission: DailyMission,
    onClaim: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = when {
        mission.claimed -> RashGreen
        mission.canClaim -> RashMagenta
        else -> RashCyan
    }
    Surface(
        shape = StoreCardShape,
        color = RashSurfaceElevated,
        border = BorderStroke(1.dp, accent.copy(alpha = if (mission.canClaim) 0.9f else 0.42f)),
        modifier = modifier.fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 9.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = mission.title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "${mission.progress}/${mission.target}",
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 9.5.sp),
                        color = accent,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(4.dp)
                        .background(RashVoid)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(mission.fraction)
                            .height(4.dp)
                            .background(accent)
                    )
                }
                Text(
                    text = "+$${mission.cashReward} • +${mission.passXpReward} XP",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.SemiBold
                    ),
                    color = RashGold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            StoreActionButton(
                label = when {
                    mission.claimed -> "DONE"
                    mission.canClaim -> "CLAIM"
                    else -> "ACTIVE"
                },
                accent = accent,
                enabled = mission.canClaim,
                onClick = onClaim,
                modifier = Modifier.fillMaxWidth().testTag("mission_claim_${mission.id}")
            )
        }
    }
}

@Composable
internal fun StoreRestoreRow(
    statusNote: String,
    onRestore: () -> Unit
) {
    Surface(
        shape = StoreCardShape,
        color = RashSurface,
        border = BorderStroke(1.dp, RashBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = statusNote,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = BodyFontFamily,
                    fontSize = 9.5.sp
                ),
                color = TextMuted,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 10.dp)
            )
            OutlinedButton(
                onClick = onRestore,
                shape = StoreChipShape,
                border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.7f)),
                colors = ButtonDefaults.outlinedButtonColors(contentColor = RashCyan),
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("store_restore_purchases_button")
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "RESTORE",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 12.sp,
                        letterSpacing = 0.8.sp
                    )
                )
            }
        }
    }
}

internal fun isProductOwned(product: StoreProduct, entitlements: Entitlements): Boolean = when (product.sku) {
    MonetizationConfig.SKU_VIP_PASS -> entitlements.isProVip
    MonetizationConfig.SKU_REMOVE_ADS -> entitlements.adsRemoved
    MonetizationConfig.SKU_DOUBLE_CASH -> entitlements.hasDoubleCash
    MonetizationConfig.SKU_SEASON_01_VIP -> entitlements.vipPassUnlocked
    MonetizationConfig.SKU_STARTER_BUNDLE -> entitlements.ownedStarterPack
    else -> false
}
