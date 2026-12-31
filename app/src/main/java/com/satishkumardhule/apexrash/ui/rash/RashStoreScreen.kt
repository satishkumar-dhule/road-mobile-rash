package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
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
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.monetization.AdPlacement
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
            val isWide = maxWidth >= 680.dp
            val hPad = if (maxWidth < 400.dp) 12.dp else 18.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 1040.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // ── Top Bar ──
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        RashPillIconButton(
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back),
                            onClick = onBack,
                            tag = "store_back_button"
                        )
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(modifier = Modifier.size(width = 3.dp, height = 18.dp).background(RashGold))
                                Text(
                                    text = "PRO SHOP",
                                    style = MaterialTheme.typography.headlineSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        fontSize = 23.sp,
                                        letterSpacing = 1.6.sp,
                                        fontStyle = FontStyle.Italic
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = "${MonetizationConfig.SEASON_ID} • ${MonetizationConfig.SEASON_TITLE}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = BodyFontFamily,
                                    fontSize = 9.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = TextMuted,
                                maxLines = 1
                            )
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

                // ── Segmented Tabs (4 balanced destinations) ──
                val dailyLabel = if (mon.claimableDailyReward || mon.claimableMissionsCount > 0) "DAILY •" else "DAILY"
                val passLabel = if (mon.claimablePassCount > 0) "PASS •" else "PASS"
                CompactSegmentedTabs(
                    tabs = listOf("FEATURED", "CASH", passLabel, dailyLabel),
                    selectedIndex = selectedTab,
                    onSelect = { idx ->
                        if (idx != selectedTab) {
                            onTabClick()
                            selectedTab = idx
                        }
                    },
                    accentColor = when (selectedTab) {
                        0 -> RashGold
                        1 -> RashGreen
                        2 -> RashMagenta
                        else -> RashCyan
                    },
                    selectedContentColor = RashInk,
                    icons = listOf(
                        Icons.Rounded.Storefront,
                        Icons.Rounded.AttachMoney,
                        Icons.Rounded.WorkspacePremium,
                        Icons.Rounded.CalendarMonth
                    ),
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
                                fontSize = 10.sp
                            ),
                            color = RashGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                // ── Tab Body ──
                when (selectedTab) {
                    0 -> FeaturedTabContent(
                        vipProduct = vipProduct,
                        starterProduct = starterProduct,
                        otherFeatured = otherFeatured,
                        entitlements = mon.entitlements,
                        remainingAds = mon.remainingDailyAds,
                        statusNote = mon.billingStatusNote,
                        isWide = isWide,
                        onPurchase = onPurchaseProduct,
                        onRestore = onRestorePurchases,
                        onWatchAd = onRequestRewardedAd
                    )
                    1 -> CashTabContent(
                        cashProducts = cashProducts,
                        remainingAds = mon.remainingDailyAds,
                        statusNote = mon.billingStatusNote,
                        isWide = isWide,
                        onPurchase = onPurchaseProduct,
                        onRestore = onRestorePurchases,
                        onWatchAd = onRequestRewardedAd
                    )
                    2 -> RoadPassTabContent(
                        state = state,
                        onClaimFree = { tier -> onClaimPassTier(tier, false) },
                        onClaimVip = { tier -> onClaimPassTier(tier, true) },
                        onUnlockVip = {
                            val passSku = MonetizationConfig.productBySku(MonetizationConfig.SKU_SEASON_01_VIP)
                            if (passSku != null) onPurchaseProduct(passSku)
                        }
                    )
                    else -> DailyOpsTabContent(
                        state = state,
                        onClaimDaily = onClaimDailyReward,
                        onClaimMission = onClaimMission,
                        onWatchAd = onRequestRewardedAd
                    )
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
    entitlements: com.satishkumardhule.apexrash.monetization.Entitlements,
    remainingAds: Int,
    statusNote: String,
    isWide: Boolean,
    onPurchase: (StoreProduct) -> Unit,
    onRestore: () -> Unit,
    onWatchAd: (AdPlacement) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (vipProduct != null) {
            item(key = "vip_hero") {
                StoreVipHeroCard(
                    product = vipProduct,
                    owned = isProductOwned(vipProduct, entitlements),
                    onBuy = { onPurchase(vipProduct) }
                )
            }
        }
        if (starterProduct != null) {
            item(key = "starter_bundle") {
                StoreStarterBannerCard(
                    product = starterProduct,
                    owned = isProductOwned(starterProduct, entitlements),
                    onBuy = { onPurchase(starterProduct) }
                )
            }
        }
        item(key = "featured_grid") {
            if (isWide) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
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
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    otherFeatured.forEach { prod ->
                        StoreProductCard(
                            product = prod,
                            owned = isProductOwned(prod, entitlements),
                            accent = when (prod.sku) {
                                MonetizationConfig.SKU_REMOVE_ADS -> RashCyan
                                MonetizationConfig.SKU_DOUBLE_CASH -> RashMagenta
                                else -> RashGold
                            },
                            onBuy = { onPurchase(prod) }
                        )
                    }
                }
            }
        }
        item(key = "sponsor_drops") {
            StoreSponsorDropCard(
                remainingAds = remainingAds,
                onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
                onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) }
            )
        }
        item(key = "restore_row") {
            StoreRestoreRow(statusNote = statusNote, onRestore = onRestore)
        }
    }
}

@Composable
private fun CashTabContent(
    cashProducts: List<StoreProduct>,
    remainingAds: Int,
    statusNote: String,
    isWide: Boolean,
    onPurchase: (StoreProduct) -> Unit,
    onRestore: () -> Unit,
    onWatchAd: (AdPlacement) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "cash_grid") {
            val rows = if (isWide) cashProducts.chunked(2) else cashProducts.chunked(1)
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        pair.forEach { prod ->
                            StoreProductCard(
                                product = prod,
                                owned = false,
                                accent = if (prod.sku == MonetizationConfig.SKU_CASH_VAULT) RashGold else RashGreen,
                                onBuy = { onPurchase(prod) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (isWide && pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
        item(key = "cash_sponsor_drops") {
            StoreSponsorDropCard(
                remainingAds = remainingAds,
                onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
                onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) }
            )
        }
        item(key = "cash_restore") {
            StoreRestoreRow(statusNote = statusNote, onRestore = onRestore)
        }
    }
}

@Composable
private fun RoadPassTabContent(
    state: RashUiState,
    onClaimFree: (Int) -> Unit,
    onClaimVip: (Int) -> Unit,
    onUnlockVip: () -> Unit
) {
    val mon = state.monetization
    val vipUnlocked = mon.entitlements.vipPassUnlocked

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "pass_header") {
            Surface(
                shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                color = RashSurfaceGlass,
                border = BorderStroke(1.dp, RashGold.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "TIER ${mon.currentPassTier} / ${MonetizationConfig.roadPassTiers.size}",
                                style = MaterialTheme.typography.titleLarge.merge(NumericTextStyle).copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 22.sp,
                                    letterSpacing = 1.sp
                                ),
                                color = RashMagenta
                            )
                            StoreBadgePill(
                                text = if (vipUnlocked) "VIP UNLOCKED" else "FREE TRACK",
                                accent = if (vipUnlocked) RashGreen else RashGold
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .background(RashVoid)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(mon.tierProgressFraction)
                                    .height(6.dp)
                                    .background(Brush.horizontalGradient(listOf(RashMagenta, RashGold)))
                            )
                        }
                        Text(
                            text = "${mon.roadPassXp} XP • Next tier at ${mon.nextTierXp} XP (Earn XP every race & bounty)",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = BodyFontFamily,
                                fontSize = 9.5.sp
                            ),
                            color = TextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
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
        }

        items(MonetizationConfig.roadPassTiers, key = { it.tier }) { tier ->
            val unlocked = mon.roadPassXp >= tier.xpRequired
            StoreRoadPassTierRow(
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

@Composable
private fun DailyOpsTabContent(
    state: RashUiState,
    onClaimDaily: () -> Unit,
    onClaimMission: (String) -> Unit,
    onWatchAd: (AdPlacement) -> Unit
) {
    val mon = state.monetization
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(bottom = 18.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item(key = "daily_calendar") {
            Surface(
                shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
                color = RashSurface,
                border = BorderStroke(1.dp, RashBorder),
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
                        Text(
                            text = "7-DAY LOGIN STREAK",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = 16.sp,
                                letterSpacing = 1.sp
                            ),
                            color = TextPrimary
                        )
                        StoreBadgePill(
                            text = if (mon.dailyClaimedToday) "CLAIMED TODAY" else "DAY ${mon.dailyStreakDay} READY",
                            accent = if (mon.dailyClaimedToday) RashGreen else RashMagenta
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        MonetizationConfig.dailyRewards.forEach { reward ->
                            val isToday = reward.day == mon.dailyStreakDay
                            val isClaimed = reward.day < mon.dailyStreakDay || (isToday && mon.dailyClaimedToday)
                            DailyRewardTile(
                                reward = reward,
                                isToday = isToday,
                                isClaimed = isClaimed,
                                onClaim = onClaimDaily,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                    if (!mon.dailyClaimedToday) {
                        val todayReward = MonetizationConfig.dailyRewards.getOrElse(mon.dailyStreakDay - 1) {
                            MonetizationConfig.dailyRewards.first()
                        }
                        StoreActionButton(
                            label = "CLAIM DAY ${todayReward.day} (+$${todayReward.cashReward} & +${todayReward.passXpReward} XP)",
                            accent = RashMagenta,
                            enabled = true,
                            onClick = onClaimDaily,
                            modifier = Modifier.fillMaxWidth().testTag("daily_claim_cta_button")
                        )
                    }
                }
            }
        }

        item(key = "missions_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "DAILY BOUNTIES",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 16.sp,
                        letterSpacing = 1.1.sp
                    ),
                    color = TextPrimary
                )
                Text(
                    text = "Progress updates live after each run",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = BodyFontFamily,
                        fontSize = 9.5.sp
                    ),
                    color = TextMuted
                )
            }
        }

        items(mon.dailyMissions, key = { it.id }) { mission ->
            DailyMissionCard(
                mission = mission,
                onClaim = { onClaimMission(mission.id) }
            )
        }

        item(key = "daily_sponsor_drops") {
            StoreSponsorDropCard(
                remainingAds = mon.remainingDailyAds,
                onWatchCashDrop = { onWatchAd(AdPlacement.FREE_CASH_DROP) },
                onWatchXpBoost = { onWatchAd(AdPlacement.DAILY_MISSION_BOOST) }
            )
        }
    }
}
