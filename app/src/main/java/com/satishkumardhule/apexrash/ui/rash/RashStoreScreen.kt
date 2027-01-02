package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AttachMoney
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Storefront
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.BuildConfig
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.monetization.AdPlacement
import com.satishkumardhule.apexrash.monetization.Entitlements
import com.satishkumardhule.apexrash.monetization.MonetizationConfig
import com.satishkumardhule.apexrash.monetization.StoreCategory
import com.satishkumardhule.apexrash.monetization.StoreProduct
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.BodyFontFamily
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private val StoreBgBrush = Brush.verticalGradient(
    0.0f to Color(0xFF101318),
    0.45f to Color(0xFF0A0C10),
    1.0f to RashVoid
)

@Composable
fun RashStoreScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onPurchaseProduct: (StoreProduct) -> Unit,
    onRestorePurchases: () -> Unit,
    onClaimDailyReward: () -> Unit,
    onClaimMission: (String) -> Unit,
    onClaimPassTier: (Int, Boolean) -> Unit,
    onRequestRewardedAd: (AdPlacement) -> Unit,
    onDismissDialog: () -> Unit,
    onTabClick: () -> Unit = {}
) {
    val mon = state.monetization
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    BackHandler {
        if (mon.pendingDialog != null) onDismissDialog() else onBack()
    }

    val featuredProducts = remember(mon.catalog) {
        mon.catalog.filter { it.category == StoreCategory.FEATURED }
    }
    val cashProducts = remember(mon.catalog) {
        mon.catalog.filter { it.category == StoreCategory.CASH }
    }
    val vipProduct = remember(featuredProducts) {
        featuredProducts.firstOrNull { it.sku == MonetizationConfig.SKU_VIP_PASS }
    }
    val starterProduct = remember(featuredProducts) {
        featuredProducts.firstOrNull { it.sku == MonetizationConfig.SKU_STARTER_BUNDLE }
    }
    val otherFeatured = remember(featuredProducts) {
        featuredProducts.filter {
            it.sku != MonetizationConfig.SKU_VIP_PASS && it.sku != MonetizationConfig.SKU_STARTER_BUNDLE
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StoreBgBrush)
            .testTag("store_screen_root")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isWide = maxWidth >= 600.dp
            val isShort = maxHeight < 420.dp
            val hPad = if (isWide) 16.dp else 10.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = if (isShort) 5.dp else 8.dp),
                verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 8.dp)
            ) {
                // ── Compact Top Bar ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        RashPillIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                            onClick = onBack,
                            tag = "store_back_button"
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(modifier = Modifier.size(width = 3.dp, height = 16.dp).background(RashGold))
                            Text(
                                text = "PRO SHOP",
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = if (isShort) 19.sp else 22.sp,
                                    letterSpacing = 1.6.sp,
                                    fontStyle = FontStyle.Italic
                                ),
                                color = TextPrimary,
                                maxLines = 1
                            )
                            if (isWide) {
                                Text(
                                    text = "• ${MonetizationConfig.SEASON_ID}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = BodyFontFamily,
                                        fontSize = 9.5.sp,
                                        letterSpacing = 0.8.sp
                                    ),
                                    color = TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isWide) {
                            StoreBadgePill(
                                text = if (mon.entitlements.isProVip) "VIP ACTIVE" else mon.billingState.label,
                                accent = if (mon.entitlements.isProVip) RashGreen else RashGold
                            )
                        }
                        RashCashPill(formattedCash = fmt.format(state.cash))
                    }
                }

                // ── Segmented Tabs (hide unconfigured real-money checkout until live billing is enabled) ──
                val dailyLabel = if (mon.claimableDailyReward || mon.claimableMissionsCount > 0) "DAILY •" else "DAILY"
                val passLabel = if (mon.claimablePassCount > 0) "PASS •" else "PASS"
                val liveMon = BuildConfig.ENABLE_LIVE_MONETIZATION
                val tabsList = if (liveMon) listOf("FEATURED", "CASH", passLabel, dailyLabel) else listOf(passLabel, dailyLabel)
                val tabIcons = if (liveMon) {
                    listOf(
                        Icons.Rounded.Storefront,
                        Icons.Rounded.AttachMoney,
                        Icons.Rounded.WorkspacePremium,
                        Icons.Rounded.CalendarMonth
                    )
                } else {
                    listOf(
                        Icons.Rounded.WorkspacePremium,
                        Icons.Rounded.CalendarMonth
                    )
                }
                val safeSelectedTab = selectedTab.coerceIn(0, tabsList.lastIndex)
                CompactSegmentedTabs(
                    tabs = tabsList,
                    selectedIndex = safeSelectedTab,
                    onSelect = { idx ->
                        if (idx != safeSelectedTab) {
                            onTabClick()
                            selectedTab = idx
                        }
                    },
                    accentColor = if (liveMon) {
                        when (safeSelectedTab) {
                            0 -> RashGold
                            1 -> RashGreen
                            2 -> RashMagenta
                            else -> RashCyan
                        }
                    } else {
                        if (safeSelectedTab == 0) RashMagenta else RashCyan
                    },
                    selectedContentColor = RashInk,
                    icons = tabIcons,
                    tagPrefix = "store_tab"
                )

                // Toast / Action Feedback Pill
                if (!mon.toastMessage.isNullOrBlank()) {
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = RashGreen.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, RashGreen.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = mon.toastMessage,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = BodyFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp
                            ),
                            color = RashGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                }

                // ── Zero-Scroll Tab Body ──
                val resolvedTab = if (liveMon) safeSelectedTab else safeSelectedTab + 2
                Box(modifier = Modifier.fillMaxWidth().weight(1f)) {
                    when (resolvedTab) {
                        0 -> FeaturedTabContent(
                            vipProduct = vipProduct,
                            starterProduct = starterProduct,
                            otherFeatured = otherFeatured,
                            entitlements = mon.entitlements,
                            remainingAds = mon.remainingDailyAds,
                            isWide = isWide,
                            compact = isShort,
                            onPurchase = onPurchaseProduct,
                            onRestore = onRestorePurchases,
                            onWatchAd = onRequestRewardedAd
                        )
                        1 -> CashTabContent(
                            cashProducts = cashProducts,
                            remainingAds = mon.remainingDailyAds,
                            compact = isShort,
                            onPurchase = onPurchaseProduct,
                            onRestore = onRestorePurchases,
                            onWatchAd = onRequestRewardedAd
                        )
                        2 -> RoadPassTabContent(
                            state = state,
                            compact = isShort,
                            onClaimFree = { tier -> onClaimPassTier(tier, false) },
                            onClaimVip = { tier -> onClaimPassTier(tier, true) },
                            onUnlockVip = {
                                if (liveMon) {
                                    val passSku = MonetizationConfig.productBySku(MonetizationConfig.SKU_SEASON_01_VIP)
                                    if (passSku != null) onPurchaseProduct(passSku)
                                }
                            }
                        )
                        else -> DailyOpsTabContent(
                            state = state,
                            compact = isShort,
                            onClaimDaily = onClaimDailyReward,
                            onClaimMission = onClaimMission,
                            onWatchAd = onRequestRewardedAd
                        )
                    }
                }
            }
        }

        val pendingDialog = mon.pendingDialog
        if (pendingDialog != null) {
            StoreNoticeDialogOverlay(
                dialog = pendingDialog,
                onDismiss = onDismissDialog
            )
        }
    }
}

@Composable
private fun FeaturedTabContent(
    vipProduct: StoreProduct?,
    starterProduct: StoreProduct?,
    otherFeatured: List<StoreProduct>,
    entitlements: Entitlements,
    remainingAds: Int,
    isWide: Boolean,
    compact: Boolean,
    onPurchase: (StoreProduct) -> Unit,
    onRestore: () -> Unit,
    onWatchAd: (AdPlacement) -> Unit
) {
    if (isWide) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (vipProduct != null) {
                StoreVipHeroCard(
                    product = vipProduct,
                    owned = isProductOwned(vipProduct, entitlements),
                    onBuy = { onPurchase(vipProduct) },
                    compact = compact,
                    modifier = Modifier.weight(1.02f).fillMaxHeight()
                )
            }
            Column(
                modifier = Modifier.weight(0.98f).fillMaxHeight(),
                verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
            ) {
                if (starterProduct != null) {
                    StoreStarterBannerCard(
                        product = starterProduct,
                        owned = isProductOwned(starterProduct, entitlements),
                        onBuy = { onPurchase(starterProduct) },
                        compact = true,
                        modifier = Modifier.fillMaxWidth().weight(0.92f)
                    )
                }
                if (otherFeatured.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(1.08f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        otherFeatured.forEach { prod ->
                            StoreProductCard(
                                product = prod,
                                owned = isProductOwned(prod, entitlements),
                                accent = when (prod.sku) {
                                    MonetizationConfig.SKU_REMOVE_ADS -> RashCyan
                                    MonetizationConfig.SKU_DOUBLE_CASH -> RashMagenta
                                    else -> RashGold
                                },
                                onBuy = { onPurchase(prod) },
                                compact = true,
                                modifier = Modifier.weight(1f).fillMaxHeight()
                            )
                        }
                    }
                }
                StoreInlineSponsorAndRestoreBar(
                    remainingAds = remainingAds,
                    onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
                    onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) },
                    onRestore = onRestore
                )
            }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (vipProduct != null) {
                StoreVipHeroCard(
                    product = vipProduct,
                    owned = isProductOwned(vipProduct, entitlements),
                    onBuy = { onPurchase(vipProduct) },
                    compact = true,
                    modifier = Modifier.fillMaxWidth().weight(1.25f)
                )
            }
            if (starterProduct != null) {
                StoreStarterBannerCard(
                    product = starterProduct,
                    owned = isProductOwned(starterProduct, entitlements),
                    onBuy = { onPurchase(starterProduct) },
                    compact = true,
                    modifier = Modifier.fillMaxWidth().weight(0.85f)
                )
            }
            if (otherFeatured.isNotEmpty()) {
                Row(
                    modifier = Modifier.fillMaxWidth().weight(0.9f),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    otherFeatured.forEach { prod ->
                        StoreProductCard(
                            product = prod,
                            owned = isProductOwned(prod, entitlements),
                            accent = if (prod.sku == MonetizationConfig.SKU_REMOVE_ADS) RashCyan else RashMagenta,
                            onBuy = { onPurchase(prod) },
                            compact = true,
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }
            StoreInlineSponsorAndRestoreBar(
                remainingAds = remainingAds,
                onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
                onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) },
                onRestore = onRestore
            )
        }
    }
}

@Composable
private fun CashTabContent(
    cashProducts: List<StoreProduct>,
    remainingAds: Int,
    compact: Boolean,
    onPurchase: (StoreProduct) -> Unit,
    onRestore: () -> Unit,
    onWatchAd: (AdPlacement) -> Unit
) {
    val rows = remember(cashProducts) { cashProducts.chunked(2) }
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
    ) {
        rows.forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(if (compact) 6.dp else 8.dp)
            ) {
                pair.forEach { prod ->
                    StoreProductCard(
                        product = prod,
                        owned = false,
                        accent = if (prod.sku == MonetizationConfig.SKU_CASH_VAULT) RashGold else RashGreen,
                        onBuy = { onPurchase(prod) },
                        compact = compact,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
            }
        }
        StoreInlineSponsorAndRestoreBar(
            remainingAds = remainingAds,
            onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
            onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) },
            onRestore = onRestore
        )
    }
}

@Composable
private fun RoadPassTabContent(
    state: RashUiState,
    compact: Boolean,
    onClaimFree: (Int) -> Unit,
    onClaimVip: (Int) -> Unit,
    onUnlockVip: () -> Unit
) {
    val mon = state.monetization
    val vipUnlocked = mon.entitlements.vipPassUnlocked

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 8.dp)
    ) {
        Surface(
            shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
            color = RashSurfaceGlass,
            border = BorderStroke(1.dp, RashGold.copy(alpha = 0.65f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = if (compact) 6.dp else 9.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "TIER ${mon.currentPassTier} / ${MonetizationConfig.roadPassTiers.size}",
                            style = MaterialTheme.typography.titleMedium.merge(NumericTextStyle).copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = if (compact) 16.sp else 19.sp,
                                letterSpacing = 0.9.sp
                            ),
                            color = RashMagenta,
                            maxLines = 1
                        )
                        StoreBadgePill(
                            text = if (vipUnlocked) "VIP UNLOCKED" else "FREE TRACK",
                            accent = if (vipUnlocked) RashGreen else RashGold
                        )
                        Text(
                            text = "${mon.roadPassXp}/${mon.nextTierXp} XP",
                            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                fontFamily = BodyFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .background(RashVoid)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(mon.tierProgressFraction)
                                .height(5.dp)
                                .background(Brush.horizontalGradient(listOf(RashMagenta, RashGold)))
                        )
                    }
                }
                if (!vipUnlocked) {
                    StoreActionButton(
                        label = "GO VIP",
                        accent = RashGold,
                        enabled = true,
                        onClick = onUnlockVip,
                        modifier = Modifier.testTag("pass_unlock_vip_button")
                    )
                }
            }
        }

        // Horizontal zero-vertical-scroll tier track
        LazyRow(
            modifier = Modifier.fillMaxWidth().weight(1f),
            horizontalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(MonetizationConfig.roadPassTiers, key = { it.tier }) { tier ->
                val unlocked = mon.roadPassXp >= tier.xpRequired
                StoreRoadPassTierColumn(
                    tier = tier,
                    unlocked = unlocked,
                    freeClaimed = tier.tier in mon.claimedFreeTiers,
                    vipClaimed = tier.tier in mon.claimedVipTiers,
                    vipUnlocked = vipUnlocked,
                    onClaimFree = { onClaimFree(tier.tier) },
                    onClaimVip = { onClaimVip(tier.tier) }
                )
            }
        }
    }
}

@Composable
private fun DailyOpsTabContent(
    state: RashUiState,
    compact: Boolean,
    onClaimDaily: () -> Unit,
    onClaimMission: (String) -> Unit,
    onWatchAd: (AdPlacement) -> Unit
) {
    val mon = state.monetization
    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
    ) {
        // 7-Day Login Streak compact card
        Surface(
            shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
            color = RashSurface,
            border = BorderStroke(1.dp, RashBorder),
            modifier = Modifier.fillMaxWidth().weight(0.46f)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                MonetizationConfig.dailyRewards.forEach { reward ->
                    val isToday = reward.day == mon.dailyStreakDay
                    val isClaimed = reward.day < mon.dailyStreakDay || (isToday && mon.dailyClaimedToday)
                    DailyRewardTile(
                        reward = reward,
                        isToday = isToday,
                        isClaimed = isClaimed,
                        onClaim = onClaimDaily,
                        modifier = Modifier.weight(1f).fillMaxHeight()
                    )
                }
                if (!mon.dailyClaimedToday) {
                    val todayReward = MonetizationConfig.dailyRewards.getOrElse(mon.dailyStreakDay - 1) {
                        MonetizationConfig.dailyRewards.first()
                    }
                    StoreActionButton(
                        label = "CLAIM D${todayReward.day}",
                        accent = RashMagenta,
                        enabled = true,
                        onClick = onClaimDaily,
                        modifier = Modifier.testTag("daily_claim_cta_button")
                    )
                }
            }
        }

        // 3-Column Daily Bounties Row
        Row(
            modifier = Modifier.fillMaxWidth().weight(0.54f),
            horizontalArrangement = Arrangement.spacedBy(if (compact) 5.dp else 7.dp)
        ) {
            mon.dailyMissions.take(3).forEach { mission ->
                DailyMissionCompactCard(
                    mission = mission,
                    onClaim = { onClaimMission(mission.id) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (BuildConfig.ENABLE_LIVE_MONETIZATION) {
            StoreInlineSponsorAndRestoreBar(
                remainingAds = mon.remainingDailyAds,
                onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
                onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) }
            )
        }
    }
}
