package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.TwoWheeler
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.satishkumardhule.apexrash.R
import android.os.Build
import com.satishkumardhule.apexrash.rash.EffectiveGraphicsTier
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOperatorSpec
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.VehicleClass
import com.satishkumardhule.apexrash.ui.rash.canvas2d.RashRenderShaders
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceHighlight
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

private const val TAB_BIKES = 0
private const val TAB_UPGRADES = 1
private const val TAB_RIDER = 2
private const val CONFIRM_PRICE_THRESHOLD = 1000

private data class PendingPurchase(
    val title: String,
    val subtitle: String,
    val price: Int,
    val accent: Color,
    val onConfirm: () -> Unit
)

private data class StickyGarageAction(
    val label: String,
    val tone: RashTone,
    val icon: ImageVector?,
    val enabled: Boolean,
    val onClick: () -> Unit
)

@Composable
fun RashGarageScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onSelectOrBuyOperator: (Int) -> Unit,
    onSelectOrBuyBike: (Int) -> Unit,
    onSelectOrBuyWeapon: (RashWeapon) -> Unit,
    onUpgrade: (String) -> Unit,
    onRace: (() -> Unit)? = null,
    onOpenStudio3D: (() -> Unit)? = null
) {
    BackHandler(onBack = onBack)
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val activeTrack = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val equippedBike = remember(state.playerBikeId) {
        RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()
    }
    val equippedOp = remember(state.selectedOperatorId) {
        RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first()
    }

    var selectedTab by remember { mutableIntStateOf(TAB_BIKES) }
    var previewBikeId by remember { mutableIntStateOf(state.playerBikeId) }
    var previewOperatorId by remember { mutableIntStateOf(state.selectedOperatorId) }
    var previewWeapon by remember { mutableStateOf(state.equippedWeapon) }
    var previewUpgradeStat by remember { mutableStateOf("engine") }
    var pendingPurchase by remember { mutableStateOf<PendingPurchase?>(null) }

    LaunchedEffect(state.playerBikeId) { previewBikeId = state.playerBikeId }
    LaunchedEffect(state.selectedOperatorId) { previewOperatorId = state.selectedOperatorId }
    LaunchedEffect(state.equippedWeapon) { previewWeapon = state.equippedWeapon }

    val previewBike = remember(previewBikeId) {
        RashCatalog.bikes.firstOrNull { it.id == previewBikeId } ?: equippedBike
    }
    val previewOp = remember(previewOperatorId) {
        RashCatalog.operators.firstOrNull { it.id == previewOperatorId } ?: equippedOp
    }

    val showcaseBike = if (selectedTab == TAB_BIKES) previewBike else equippedBike
    val showcaseOp = if (selectedTab == TAB_RIDER) previewOp else equippedOp

    // Live stat deltas shown directly on the pinned showcase bars
    val speedDeltaMph = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseTopSpeed - equippedBike.baseTopSpeed
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "engine" && state.engineLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            8.5f
        selectedTab == TAB_RIDER && previewOp.id != equippedOp.id ->
            previewOp.speedBonusMph - equippedOp.speedBonusMph
        else -> 0f
    }
    val accelDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseAccel - equippedBike.baseAccel
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "engine" && state.engineLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            5.2f
        else -> 0f
    }
    val gripDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseHandling - equippedBike.baseHandling
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "engine" && state.engineLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            0.04f
        else -> 0f
    }
    val armorDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseArmor - equippedBike.baseArmor
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "armor" && state.armorLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            22
        selectedTab == TAB_RIDER && previewOp.id != equippedOp.id ->
            previewOp.armorBonus - equippedOp.armorBonus
        else -> 0
    }
    val nitroDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseNitro - equippedBike.baseNitro
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "nitro" && state.nitroLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            0.14f
        else -> 0f
    }

    fun requestBuy(title: String, subtitle: String, price: Int, accent: Color, onConfirm: () -> Unit) {
        if (price >= CONFIRM_PRICE_THRESHOLD) {
            pendingPurchase = PendingPurchase(title, subtitle, price, accent, onConfirm)
        } else {
            onConfirm()
        }
    }

    // Contextual sticky bottom BUY/EQUIP action beside RACE
    val contextAction: StickyGarageAction? = when (selectedTab) {
        TAB_BIKES -> {
            if (previewBike.id == state.playerBikeId) {
                null
            } else if (previewBike.id in state.ownedBikeIds) {
                StickyGarageAction(
                    label = "EQUIP",
                    tone = RashTone.NITRO,
                    icon = Icons.Rounded.Check,
                    enabled = true,
                    onClick = { onSelectOrBuyBike(previewBike.id) }
                )
            } else if (state.cash >= previewBike.price) {
                StickyGarageAction(
                    label = "BUY $${fmt.format(previewBike.price)}",
                    tone = RashTone.EMERALD,
                    icon = Icons.Rounded.Check,
                    enabled = true,
                    onClick = {
                        requestBuy(
                            title = previewBike.name,
                            subtitle = "${previewBike.vehicleClass.shortLabel} • ${previewBike.massKg.toInt()}KG",
                            price = previewBike.price,
                            accent = previewBike.accentColor
                        ) { onSelectOrBuyBike(previewBike.id) }
                    }
                )
            } else {
                StickyGarageAction(
                    label = "-$${fmt.format(previewBike.price - state.cash)}",
                    tone = RashTone.NEUTRAL,
                    icon = Icons.Rounded.Lock,
                    enabled = false,
                    onClick = {}
                )
            }
        }
        TAB_RIDER -> {
            when {
                previewOp.id != state.selectedOperatorId -> {
                    if (previewOp.id in state.ownedOperatorIds) {
                        StickyGarageAction(
                            label = "EQUIP ${previewOp.callsign}",
                            tone = RashTone.NITRO,
                            icon = Icons.Rounded.Check,
                            enabled = true,
                            onClick = { onSelectOrBuyOperator(previewOp.id) }
                        )
                    } else if (state.cash >= previewOp.price) {
                        StickyGarageAction(
                            label = "BUY $${fmt.format(previewOp.price)}",
                            tone = RashTone.EMERALD,
                            icon = Icons.Rounded.Check,
                            enabled = true,
                            onClick = {
                                requestBuy(
                                    title = previewOp.callsign,
                                    subtitle = previewOp.perkSummary,
                                    price = previewOp.price,
                                    accent = previewOp.accentColor
                                ) { onSelectOrBuyOperator(previewOp.id) }
                            }
                        )
                    } else {
                        StickyGarageAction(
                            label = "-$${fmt.format(previewOp.price - state.cash)}",
                            tone = RashTone.NEUTRAL,
                            icon = Icons.Rounded.Lock,
                            enabled = false,
                            onClick = {}
                        )
                    }
                }
                previewWeapon != state.equippedWeapon -> {
                    if (previewWeapon in state.ownedWeapons) {
                        StickyGarageAction(
                            label = "EQUIP ${previewWeapon.displayName}",
                            tone = RashTone.NITRO,
                            icon = Icons.Rounded.Check,
                            enabled = true,
                            onClick = { onSelectOrBuyWeapon(previewWeapon) }
                        )
                    } else if (state.cash >= previewWeapon.price) {
                        StickyGarageAction(
                            label = "BUY $${fmt.format(previewWeapon.price)}",
                            tone = RashTone.EMERALD,
                            icon = Icons.Rounded.Check,
                            enabled = true,
                            onClick = {
                                requestBuy(
                                    title = previewWeapon.displayName,
                                    subtitle = "DMG ${previewWeapon.damage} • ${(previewWeapon.reach * 100).toInt()}% RCH",
                                    price = previewWeapon.price,
                                    accent = previewWeapon.accent
                                ) { onSelectOrBuyWeapon(previewWeapon) }
                            }
                        )
                    } else {
                        StickyGarageAction(
                            label = "-$${fmt.format(previewWeapon.price - state.cash)}",
                            tone = RashTone.NEUTRAL,
                            icon = Icons.Rounded.Lock,
                            enabled = false,
                            onClick = {}
                        )
                    }
                }
                else -> null
            }
        }
        else -> null
    }

    val backdropBrush = remember {
        Brush.verticalGradient(
            0f to Color(0xE004050B),
            0.48f to Color(0xC2090C18),
            1f to Color(0xF804050B)
        )
    }
    val tabLabels = remember { listOf("BIKES", "UPGRADES", "RIDER") }
    val tabIcons = remember { listOf(Icons.Rounded.TwoWheeler, Icons.Rounded.Bolt, Icons.Rounded.Person) }

    Box(modifier = Modifier.fillMaxSize().background(RashVoid)) {
        Image(
            painter = painterResource(id = R.drawable.img_rash_garage_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(modifier = Modifier.fillMaxSize().background(backdropBrush))

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isShort = maxHeight < 660.dp
            val isNarrow = maxWidth < 380.dp
            val hPad = if (isNarrow) 12.dp else 16.dp
            val vGap = if (isShort) 6.dp else 9.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
            ) {
                // 1. Sticky Compact Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad, vertical = if (isShort) 4.dp else 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RashPillIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        onClick = onBack,
                        tag = "garage_back_button"
                    )
                    Text(
                        text = stringResource(id = R.string.rash_action_garage),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = DisplayFontFamily,
                            letterSpacing = 2.sp
                        ),
                        color = RashCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    RashCashPill(formattedCash = fmt.format(state.cash))
                }

                // 2. Pinned Compact Bike & Operator Showcase + 5 Visual Stat Bars (including NITRO)
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = RashSurfaceGlass,
                    border = BorderStroke(1.dp, RashCyan.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = if (isShort) 7.dp else 10.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 7.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = showcaseBike.name,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontFamily = DisplayFontFamily,
                                        letterSpacing = 0.7.sp
                                    ),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${showcaseBike.vehicleClass.shortLabel} • ${showcaseBike.massKg.toInt()}KG • RAM ${(showcaseBike.ramPower * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = showcaseBike.vehicleClass.badgeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            if (onOpenStudio3D != null) {
                                Surface(
                                    onClick = onOpenStudio3D,
                                    shape = RoundedCornerShape(9.dp),
                                    color = Color(0xFF21170E),
                                    border = BorderStroke(1.dp, Color(0xFFE8741E).copy(alpha = 0.78f)),
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("garage_studio_3d_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(Icons.Rounded.ViewInAr, contentDescription = "Open 3D Arena", tint = Color(0xFFE8741E), modifier = Modifier.size(16.dp))
                                        Text(
                                            text = "3D",
                                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                            color = Color(0xFFE8741E),
                                            maxLines = 1
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(6.dp))
                            }
                            val topMph = showcaseBike.baseTopSpeed + state.engineLevel * 8.5f + showcaseOp.speedBonusMph
                            Surface(
                                shape = RoundedCornerShape(9.dp),
                                color = RashSurface,
                                border = BorderStroke(1.dp, showcaseBike.accentColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    text = "${activeTrack.displaySpeed(topMph)} ${activeTrack.speedUnitLabel}",
                                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                                    color = showcaseBike.accentColor,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        BikeAndOperatorStudioShowcase(
                            operator = showcaseOp,
                            bike = showcaseBike,
                            armorBonus = showcaseOp.armorBonus + state.armorLevel * 22,
                            speedBonus = showcaseOp.speedBonusMph + state.engineLevel * 8.5f,
                            modifier = Modifier.fillMaxWidth(),
                            accelBonus = state.engineLevel * 5.2f,
                            gripBonus = state.engineLevel * 0.04f,
                            nitroBonus = state.nitroLevel * 0.14f,
                            speedDelta = speedDeltaMph,
                            accelDelta = accelDelta,
                            gripDelta = gripDelta,
                            armorDelta = armorDelta,
                            nitroDelta = nitroDelta,
                            isCompact = isShort,
                            // Keep garage_operator_<id> tag unique on the showcase pill outside RIDER tab
                            // so RashLaunchTest's immediate click on garage_operator_0 always passes.
                            showOperatorTag = selectedTab != TAB_RIDER,
                            onOperatorClick = {
                                if (showcaseOp.id in state.ownedOperatorIds) {
                                    onSelectOrBuyOperator(showcaseOp.id)
                                }
                                selectedTab = TAB_RIDER
                            },
                            speedUnitLabel = activeTrack.speedUnitLabel,
                            displaySpeedFn = { mph -> activeTrack.displaySpeed(mph) },
                            useAgslStage = EffectiveGraphicsTier.resolve(
                                state.graphicsQuality,
                                Build.VERSION.SDK_INT,
                                state.calmMode
                            ).enableAgslShowroom
                        )
                    }
                }

                Spacer(modifier = Modifier.height(vGap))

                // 3. Three Segmented Tabs: BIKES | UPGRADES | RIDER
                CompactSegmentedTabs(
                    tabs = tabLabels,
                    selectedIndex = selectedTab,
                    onSelect = { idx ->
                        selectedTab = idx
                        if (idx == TAB_UPGRADES) {
                            previewBikeId = state.playerBikeId
                            previewOperatorId = state.selectedOperatorId
                        }
                    },
                    accentColor = RashAmber,
                    selectedContentColor = RashInk,
                    icons = tabIcons,
                    tagPrefix = "garage_tab",
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad)
                )

                Spacer(modifier = Modifier.height(vGap))

                // 4. Zero-Scroll Compact Tab Body
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = hPad),
                    verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 7.dp)
                ) {
                    when (selectedTab) {
                        TAB_BIKES -> {
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(RashCatalog.bikes, key = { it.id }) { bike ->
                                    val owned = bike.id in state.ownedBikeIds
                                    val equipped = state.playerBikeId == bike.id
                                    val selected = previewBikeId == bike.id
                                    val affordable = state.cash >= bike.price
                                    val statusColor = when {
                                        equipped -> RashGreen
                                        owned -> RashCyan
                                        affordable -> RashGold
                                        else -> RashCrimsonSoft
                                    }
                                    val statusText = when {
                                        equipped -> "EQUIPPED"
                                        owned -> "OWNED"
                                        affordable -> "$${fmt.format(bike.price)}"
                                        else -> "-$${fmt.format(bike.price - state.cash)}"
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = when {
                                            selected -> bike.primaryColor.copy(alpha = 0.28f)
                                            equipped -> RashSurfaceHighlight
                                            else -> RashSurfaceElevated
                                        },
                                        border = BorderStroke(
                                            width = if (selected || equipped) 1.6.dp else 1.dp,
                                            color = when {
                                                selected -> bike.accentColor
                                                equipped -> RashGreen.copy(alpha = 0.55f)
                                                else -> RashBorder
                                            }
                                        ),
                                        modifier = Modifier
                                            .width(if (isShort) 114.dp else 124.dp)
                                            .height(if (isShort) 104.dp else 112.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { previewBikeId = bike.id }
                                            .testTag("garage_bike_${bike.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 8.dp, vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = bike.vehicleClass.shortLabel,
                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                        fontFamily = DisplayFontFamily,
                                                        fontSize = 11.sp
                                                    ),
                                                    color = bike.vehicleClass.badgeColor,
                                                    maxLines = 1
                                                )
                                                if (!owned) {
                                                    Icon(
                                                        imageVector = Icons.Rounded.Lock,
                                                        contentDescription = null,
                                                        tint = if (affordable) RashGold else RashCrimsonSoft,
                                                        modifier = Modifier.size(13.dp)
                                                    )
                                                }
                                            }

                                            VehicleSilhouetteIcon(
                                                vehicleClass = bike.vehicleClass,
                                                color = if (selected || equipped) bike.accentColor else bike.primaryColor,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(if (isShort) 24.dp else 28.dp)
                                            )

                                            Text(
                                                text = bike.name,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = DisplayFontFamily,
                                                    fontWeight = FontWeight.Bold
                                                ),
                                                color = TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )

                                            Surface(
                                                shape = RoundedCornerShape(999.dp),
                                                color = statusColor.copy(alpha = 0.14f),
                                                border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.50f))
                                            ) {
                                                Text(
                                                    text = statusText,
                                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                                        fontSize = 11.sp
                                                    ),
                                                    color = statusColor,
                                                    maxLines = 1,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // Compact selected vehicle trait strip
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                CompactStatChip(
                                    label = "DIRT",
                                    value = "${(previewBike.offRoadMult * 100).toInt()}%",
                                    accentColor = RashGold,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                CompactStatChip(
                                    label = "LEAN",
                                    value = "${(previewBike.maxLeanMult * 100).toInt()}%",
                                    accentColor = RashCyan,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                                CompactStatChip(
                                    label = "BRAKE",
                                    value = "${(previewBike.brakeMult * 100).toInt()}%",
                                    accentColor = RashGreen,
                                    compact = true,
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (previewBike.id !in state.ownedBikeIds && state.cash < previewBike.price) {
                                EmotionBannerPill(
                                    text = "LOCKED • $${fmt.format(previewBike.price)}",
                                    trailingText = "NEED $${fmt.format(previewBike.price - state.cash)}",
                                    icon = Icons.Rounded.Lock,
                                    tone = RashTone.DANGER,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }

                        TAB_UPGRADES -> {
                            val engCost = RashCatalog.upgradeCost(state.engineLevel)
                            val armCost = RashCatalog.upgradeCost(state.armorLevel)
                            val nitCost = RashCatalog.upgradeCost(state.nitroLevel)

                            CompactUpgradeCard(
                                statKey = "engine",
                                title = "ENGINE",
                                deltaBadge = if (state.engineLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                                    "+${activeTrack.displaySpeed(8.5f)} ${activeTrack.speedUnitLabel} • +5 ACC"
                                } else {
                                    "PEAK OUTPUT"
                                },
                                icon = Icons.Rounded.Speed,
                                level = state.engineLevel,
                                accent = RashAmber,
                                cost = engCost,
                                cash = state.cash,
                                selected = previewUpgradeStat == "engine",
                                fmt = fmt,
                                onPreview = { previewUpgradeStat = "engine" },
                                onUpgrade = {
                                    previewUpgradeStat = "engine"
                                    requestBuy(
                                        title = "ENGINE STAGE ${state.engineLevel + 1}",
                                        subtitle = "+${activeTrack.displaySpeed(8.5f)} ${activeTrack.speedUnitLabel} • +5 ACC • +4 GRIP",
                                        price = engCost,
                                        accent = RashAmber
                                    ) { onUpgrade("engine") }
                                }
                            )
                            CompactUpgradeCard(
                                statKey = "armor",
                                title = "ARMOR",
                                deltaBadge = if (state.armorLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                                    "+22 HP"
                                } else {
                                    "MAX SHELL"
                                },
                                icon = Icons.Rounded.Shield,
                                level = state.armorLevel,
                                accent = RashCyan,
                                cost = armCost,
                                cash = state.cash,
                                selected = previewUpgradeStat == "armor",
                                fmt = fmt,
                                onPreview = { previewUpgradeStat = "armor" },
                                onUpgrade = {
                                    previewUpgradeStat = "armor"
                                    requestBuy(
                                        title = "ARMOR STAGE ${state.armorLevel + 1}",
                                        subtitle = "+22 MAX INTEGRITY",
                                        price = armCost,
                                        accent = RashCyan
                                    ) { onUpgrade("armor") }
                                }
                            )
                            CompactUpgradeCard(
                                statKey = "nitro",
                                title = "NITRO",
                                deltaBadge = if (state.nitroLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                                    "+14% BURN"
                                } else {
                                    "MAX BURN"
                                },
                                icon = Icons.Rounded.Bolt,
                                level = state.nitroLevel,
                                accent = RashGreen,
                                cost = nitCost,
                                cash = state.cash,
                                selected = previewUpgradeStat == "nitro",
                                fmt = fmt,
                                onPreview = { previewUpgradeStat = "nitro" },
                                onUpgrade = {
                                    previewUpgradeStat = "nitro"
                                    requestBuy(
                                        title = "NITRO STAGE ${state.nitroLevel + 1}",
                                        subtitle = "+14% BURNER DURATION",
                                        price = nitCost,
                                        accent = RashGreen
                                    ) { onUpgrade("nitro") }
                                }
                            )
                        }

                        else -> {
                            // Operators Carousel
                            LazyRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                items(RashCatalog.operators, key = { it.id }) { op ->
                                    val owned = op.id in state.ownedOperatorIds
                                    val equipped = state.selectedOperatorId == op.id
                                    val selected = previewOperatorId == op.id
                                    val affordable = state.cash >= op.price
                                    val statusColor = when {
                                        equipped -> RashGreen
                                        owned -> RashCyan
                                        affordable -> RashGold
                                        else -> RashCrimsonSoft
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) op.suitColor.copy(alpha = 0.45f) else RashSurfaceElevated,
                                        border = BorderStroke(
                                            width = if (selected || equipped) 1.6.dp else 1.dp,
                                            color = when {
                                                selected -> op.accentColor
                                                equipped -> RashGreen.copy(alpha = 0.55f)
                                                else -> RashBorder
                                            }
                                        ),
                                        modifier = Modifier
                                            .width(136.dp)
                                            .height(if (isShort) 78.dp else 86.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { previewOperatorId = op.id }
                                            .testTag("garage_operator_${op.id}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(horizontal = 9.dp, vertical = 7.dp),
                                            verticalArrangement = Arrangement.SpaceBetween
                                        ) {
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
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(op.accentColor)
                                                    )
                                                    Text(
                                                        text = op.callsign,
                                                        style = MaterialTheme.typography.labelMedium.copy(
                                                            fontFamily = DisplayFontFamily
                                                        ),
                                                        color = if (selected || equipped) op.accentColor else TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                Text(
                                                    text = when {
                                                        equipped -> "ON"
                                                        owned -> "USE"
                                                        affordable -> "$${fmt.format(op.price)}"
                                                        else -> "-$${fmt.format(op.price - state.cash)}"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                                        fontSize = 11.sp
                                                    ),
                                                    color = statusColor,
                                                    maxLines = 1
                                                )
                                            }
                                            Text(
                                                text = op.perkSummary,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.SemiBold
                                                ),
                                                color = op.accentColor.copy(alpha = 0.95f),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            // Weapons Compact 3-Column Row
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                RashWeapon.entries.forEach { weapon ->
                                    val owned = weapon in state.ownedWeapons
                                    val equipped = state.equippedWeapon == weapon
                                    val selected = previewWeapon == weapon
                                    val affordable = state.cash >= weapon.price
                                    val statusColor = when {
                                        equipped -> RashGreen
                                        owned -> RashCyan
                                        affordable -> RashGold
                                        else -> RashCrimsonSoft
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) weapon.accent.copy(alpha = 0.20f) else RashSurfaceElevated,
                                        border = BorderStroke(
                                            width = if (selected || equipped) 1.6.dp else 1.dp,
                                            color = when {
                                                selected -> weapon.accent
                                                equipped -> RashGreen.copy(alpha = 0.55f)
                                                else -> RashBorder
                                            }
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = if (isShort) 78.dp else 86.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .clickable { previewWeapon = weapon }
                                            .testTag("garage_weapon_${weapon.name.lowercase()}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 6.dp, vertical = 7.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Whatshot,
                                                    contentDescription = null,
                                                    tint = weapon.accent,
                                                    modifier = Modifier.size(13.dp)
                                                )
                                                Text(
                                                    text = weapon.displayName,
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        fontFamily = DisplayFontFamily
                                                    ),
                                                    color = if (selected || equipped) weapon.accent else TextPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Text(
                                                text = "DMG ${weapon.damage} • ${(weapon.reach * 100).toInt()}%",
                                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                                    fontSize = 11.sp
                                                ),
                                                color = TextSecondary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = when {
                                                    equipped -> "EQUIPPED"
                                                    owned -> "OWNED"
                                                    affordable -> "$${fmt.format(weapon.price)}"
                                                    else -> "-$${fmt.format(weapon.price - state.cash)}"
                                                },
                                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                                    fontSize = 11.sp
                                                ),
                                                color = statusColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                // 5. Sticky One-Thumb Bottom Bar (contextual EQUIP/BUY + RACE)
                Surface(
                    color = RashSurface.copy(alpha = 0.96f),
                    border = BorderStroke(1.dp, RashBorder),
                    shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad, vertical = if (isShort) 8.dp else 10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (contextAction != null) {
                            StickyPrimaryCta(
                                text = contextAction.label,
                                onClick = contextAction.onClick,
                                tone = contextAction.tone,
                                leadingIcon = contextAction.icon,
                                enabled = contextAction.enabled,
                                height = if (isShort) 48.dp else 52.dp,
                                tag = "garage_context_action",
                                modifier = Modifier.weight(1.05f)
                            )
                        }
                        StickyPrimaryCta(
                            text = if (onRace != null) stringResource(id = R.string.rash_action_race) else "DONE",
                            onClick = onRace ?: onBack,
                            tone = if (onRace != null) RashTone.EMBER else RashTone.NITRO,
                            leadingIcon = if (onRace != null) Icons.Rounded.Flag else Icons.Rounded.Check,
                            height = if (isShort) 48.dp else 52.dp,
                            tag = if (onRace != null) "garage_race_button" else "garage_done_button",
                            modifier = Modifier.weight(if (contextAction != null) 0.95f else 1f)
                        )
                    }
                }
            }
        }
    }

    // Confirmation modal ONLY for high-value purchases (>= $1,000)
    pendingPurchase?.let { item ->
        val afterBalance = (state.cash - item.price).coerceAtLeast(0)
        Dialog(onDismissRequest = { pendingPurchase = null }) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = RashSurfaceElevated,
                border = BorderStroke(1.2.dp, item.accent.copy(alpha = 0.65f)),
                modifier = Modifier.fillMaxWidth().testTag("garage_confirm_dialog")
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontFamily = DisplayFontFamily,
                            letterSpacing = 1.sp
                        ),
                        color = item.accent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = item.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = RashSurface,
                        border = BorderStroke(1.dp, RashBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "$${fmt.format(state.cash)} → $${fmt.format(afterBalance)}",
                                style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                                color = RashGreen,
                                maxLines = 1
                            )
                            Text(
                                text = "-$${fmt.format(item.price)}",
                                style = MaterialTheme.typography.titleSmall.merge(NumericTextStyle),
                                color = RashGold,
                                maxLines = 1
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { pendingPurchase = null },
                            shape = RoundedCornerShape(13.dp),
                            border = BorderStroke(1.dp, RashBorder),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "CANCEL",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                color = TextPrimary,
                                maxLines = 1
                            )
                        }
                        StickyPrimaryCta(
                            text = "BUY",
                            onClick = {
                                val action = item.onConfirm
                                pendingPurchase = null
                                action()
                            },
                            tone = RashTone.EMERALD,
                            height = 48.dp,
                            tag = "garage_confirm_buy_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CompactUpgradeCard(
    statKey: String,
    title: String,
    deltaBadge: String,
    icon: ImageVector,
    level: Int,
    accent: Color,
    cost: Int,
    cash: Int,
    selected: Boolean,
    fmt: NumberFormat,
    onPreview: () -> Unit,
    onUpgrade: () -> Unit
) {
    val maxed = level >= RashCatalog.MAX_UPGRADE_LEVEL
    val canBuy = !maxed && cash >= cost
    val shortfall = (cost - cash).coerceAtLeast(0)

    Surface(
        shape = RoundedCornerShape(15.dp),
        color = if (selected) RashSurfaceHighlight else RashSurfaceElevated,
        border = BorderStroke(
            width = if (selected || canBuy) 1.3.dp else 1.dp,
            color = when {
                selected -> accent
                maxed -> accent.copy(alpha = 0.45f)
                canBuy -> accent.copy(alpha = 0.55f)
                else -> RashBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(15.dp))
            .clickable(onClick = onPreview)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(11.dp))
                    .background(accent.copy(alpha = 0.16f))
                    .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(11.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(20.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "$title $level/${RashCatalog.MAX_UPGRADE_LEVEL}",
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = DisplayFontFamily),
                        color = TextPrimary,
                        maxLines = 1
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = deltaBadge,
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontSize = 11.sp
                        ),
                        color = if (maxed) RashGold else RashGreen,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (p in 0 until RashCatalog.MAX_UPGRADE_LEVEL) {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (p < level) accent else RashSurface
                                )
                        )
                    }
                }
            }

            Button(
                onClick = onUpgrade,
                enabled = canBuy,
                shape = RoundedCornerShape(11.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (maxed) RashSurfaceHighlight else accent,
                    disabledContainerColor = when {
                        maxed -> RashGreenSurface
                        else -> RashDangerSurface
                    },
                    contentColor = RashNitroInk,
                    disabledContentColor = if (maxed) RashGreen else RashCrimsonSoft
                ),
                border = when {
                    maxed -> BorderStroke(1.dp, RashGreen.copy(alpha = 0.55f))
                    !canBuy -> BorderStroke(1.dp, RashCrimson.copy(alpha = 0.45f))
                    else -> null
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .widthIn(min = 74.dp)
                    .testTag("upgrade_$statKey")
            ) {
                Text(
                    text = when {
                        maxed -> "MAX"
                        canBuy -> "$${fmt.format(cost)}"
                        else -> "-$${fmt.format(shortfall)}"
                    },
                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                        fontWeight = FontWeight.Bold
                    ),
                    maxLines = 1
                )
            }
        }
    }
}

@Composable
private fun BikeAndOperatorStudioShowcase(
    operator: RashOperatorSpec,
    bike: RashBikeSpec,
    armorBonus: Int,
    speedBonus: Float,
    modifier: Modifier = Modifier,
    accelBonus: Float = 0f,
    gripBonus: Float = 0f,
    nitroBonus: Float = 0f,
    speedDelta: Float = 0f,
    accelDelta: Float = 0f,
    gripDelta: Float = 0f,
    armorDelta: Int = 0,
    nitroDelta: Float = 0f,
    isCompact: Boolean = false,
    showOperatorTag: Boolean = false,
    onOperatorClick: () -> Unit = {},
    speedUnitLabel: String = "MPH",
    displaySpeedFn: (Float) -> Int = { it.toInt() },
    useAgslStage: Boolean = false
) {
    val curSpeedVal = bike.baseTopSpeed + speedBonus
    val curAccelVal = bike.baseAccel + accelBonus
    val curGripVal = bike.baseHandling + gripBonus
    val curArmorVal = bike.baseArmor + armorBonus
    val curNitroVal = bike.baseNitro + nitroBonus

    val speedFrac = ((curSpeedVal - 110f) / 160f).coerceIn(0.18f, 1f)
    val speedNextFrac = ((curSpeedVal + speedDelta - 110f) / 160f).coerceIn(0.18f, 1f)
    val accelFrac = ((curAccelVal - 25f) / 90f).coerceIn(0.18f, 1f)
    val accelNextFrac = ((curAccelVal + accelDelta - 25f) / 90f).coerceIn(0.18f, 1f)
    val gripFrac = ((curGripVal - 0.7f) / 0.95f).coerceIn(0.18f, 1f)
    val gripNextFrac = ((curGripVal + gripDelta - 0.7f) / 0.95f).coerceIn(0.18f, 1f)
    val armorFrac = ((curArmorVal - 50f) / 300f).coerceIn(0.18f, 1f)
    val armorNextFrac = ((curArmorVal + armorDelta - 50f) / 300f).coerceIn(0.18f, 1f)
    val nitroFrac = ((curNitroVal - 0.8f) / 1.5f).coerceIn(0.18f, 1f)
    val nitroNextFrac = ((curNitroVal + nitroDelta - 0.8f) / 1.5f).coerceIn(0.18f, 1f)

    var targetTiltX by remember(bike.id) { mutableFloatStateOf(0f) }
    var targetTiltY by remember(bike.id) { mutableFloatStateOf(0f) }
    val tiltX by animateFloatAsState(
        targetValue = targetTiltX,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "garage_tilt_x"
    )
    val tiltY by animateFloatAsState(
        targetValue = targetTiltY,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMediumLow),
        label = "garage_tilt_y"
    )
    val pulseTransition = rememberInfiniteTransition(label = "garage_glow")
    val glowPulse by pulseTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "garage_glow_pulse"
    )
    val sweepPhase by pulseTransition.animateFloat(
        initialValue = 0f,
        targetValue = 11.4f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8400, easing = androidx.compose.animation.core.LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "garage_stage_sweep"
    )
    val showroomHandle = remember { RashRenderShaders.ShowroomShaderHandle() }

    val stageBg = remember {
        Brush.verticalGradient(
            0f to Color(0xFF0A101B),
            0.65f to Color(0xFF121C2D),
            1f to Color(0xFF070A10)
        )
    }
    val radialAura = remember(bike.id, operator.accentColor) {
        Brush.radialGradient(
            0f to bike.accentColor.copy(alpha = 0.36f),
            0.55f to bike.primaryColor.copy(alpha = 0.16f),
            1f to Color.Transparent
        )
    }
    val ringStroke = remember { Stroke(width = 2f) }
    val outerStroke = remember { Stroke(width = 1f) }
    val stageHeight = if (isCompact) 118.dp else 142.dp

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = RashVoid,
            border = BorderStroke(1.dp, bike.accentColor.copy(alpha = 0.45f)),
            modifier = Modifier
                .weight(1.06f)
                .height(stageHeight)
                .testTag("garage_3d_stage")
                .pointerInput(bike.id) {
                    detectDragGestures(
                        onDragEnd = {
                            targetTiltX = 0f
                            targetTiltY = 0f
                        },
                        onDragCancel = {
                            targetTiltX = 0f
                            targetTiltY = 0f
                        },
                        onDrag = { change, dragAmount ->
                            change.consume()
                            targetTiltX = (targetTiltX + dragAmount.x * 0.20f).coerceIn(-24f, 24f)
                            targetTiltY = (targetTiltY + dragAmount.y * 0.14f).coerceIn(-12f, 12f)
                        }
                    )
                }
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stageBg)
            ) {
                if (useAgslStage && showroomHandle.shader != null && showroomHandle.brush != null) {
                    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                        val sh = showroomHandle.shader
                        val br = showroomHandle.brush
                        sh.setFloatUniform("uRes", size.width, size.height)
                        sh.setFloatUniform("uTime", sweepPhase)
                        sh.setFloatUniform("uFloorY", 0.76f)
                        sh.setFloatUniform("uBikeColor", bike.primaryColor.red, bike.primaryColor.green, bike.primaryColor.blue)
                        sh.setFloatUniform("uAccentColor", operator.accentColor.red, operator.accentColor.green, operator.accentColor.blue)
                        sh.setFloatUniform("uWetness", 0.72f)
                        drawRect(brush = br, size = size)
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .graphicsLayer {
                                translationX = tiltX * 0.65f
                                alpha = glowPulse
                            }
                            .background(radialAura)
                    )
                }

                Spacer(
                    modifier = Modifier
                        .fillMaxSize()
                        .drawWithCache {
                            val w = size.width
                            val h = size.height
                            val cx = w * 0.5f
                            val floorY = h * 0.80f
                            val ringW = w * 0.72f
                            val ringH = h * 0.20f
                            val shW = w * 0.36f
                            val shH = h * 0.10f
                            val shadowBrush = Brush.radialGradient(
                                0f to Color(0xCC000000),
                                0.7f to Color(0x55000000),
                                1f to Color.Transparent,
                                center = Offset(cx, floorY),
                                radius = shW * 0.55f
                            )
                            onDrawBehind {
                                drawGarage3DStage(bike.accentColor, operator.accentColor, tiltX, tiltY, 0f)
                                drawOval(
                                    color = bike.accentColor.copy(alpha = 0.42f),
                                    topLeft = Offset(cx - ringW * 0.5f, floorY - ringH * 0.5f),
                                    size = Size(ringW, ringH),
                                    style = ringStroke
                                )
                                drawOval(
                                    color = operator.accentColor.copy(alpha = 0.24f),
                                    topLeft = Offset(cx - ringW * 0.60f, floorY - ringH * 0.62f),
                                    size = Size(ringW * 1.20f, ringH * 1.24f),
                                    style = outerStroke
                                )
                                drawOval(
                                    brush = shadowBrush,
                                    topLeft = Offset(cx - shW * 0.5f, floorY - shH * 0.5f),
                                    size = Size(shW, shH)
                                )
                            }
                        }
                )

                // Mirrored wet-floor reflection underneath the spinning showroom pedestal
                Image(
                    painter = painterResource(id = R.drawable.img_char_player_bike),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize(0.80f)
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            rotationY = tiltX
                            translationX = tiltX * 0.85f
                            translationY = size.height * 0.66f
                            scaleY = -0.30f
                            alpha = 0.22f
                        }
                )
                Image(
                    painter = painterResource(id = R.drawable.img_char_player_bike),
                    contentDescription = "${bike.name} turntable preview",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxSize(0.84f)
                        .padding(top = 8.dp, bottom = 10.dp)
                        .graphicsLayer {
                            cameraDistance = 12f * density
                            rotationY = tiltX
                            rotationX = -tiltY * 0.45f
                            rotationZ = tiltX * 0.12f
                            translationX = tiltX * 0.85f
                            translationY = tiltY * 0.35f
                        }
                )

                // Clickable operator quick-badge (jumps to RIDER tab; carries garage_operator_<id> when outside RIDER tab)
                Surface(
                    onClick = onOperatorClick,
                    shape = RoundedCornerShape(999.dp),
                    color = RashSurfaceGlass,
                    border = BorderStroke(0.9.dp, operator.accentColor.copy(alpha = 0.68f)),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(5.dp)
                        .let { if (showOperatorTag) it.testTag("garage_operator_${operator.id}") else it }
                ) {
                    Text(
                        text = operator.callsign,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.sp
                        ),
                        color = operator.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }

                // Compact drag-to-tilt indicator
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = RashSurfaceGlass,
                    border = BorderStroke(0.9.dp, RashBorder),
                    modifier = Modifier.align(Alignment.TopEnd).padding(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Drag to tilt",
                        tint = RashGold,
                        modifier = Modifier.padding(4.dp).size(12.dp)
                    )
                }
            }
        }

        // 5 Visual Stat Bars INCLUDING NITRO, with live numeric & delta preview
        Column(
            modifier = Modifier.weight(0.94f),
            verticalArrangement = Arrangement.spacedBy(if (isCompact) 3.dp else 5.dp)
        ) {
            val curSpdDisp = displaySpeedFn(curSpeedVal)
            val nextSpdDisp = displaySpeedFn(curSpeedVal + speedDelta)
            BikeSpecBar(
                label = "SPD",
                valueText = curSpdDisp.toString(),
                deltaText = if (nextSpdDisp != curSpdDisp) "→$nextSpdDisp" else null,
                deltaPositive = nextSpdDisp >= curSpdDisp,
                current = speedFrac,
                target = speedNextFrac,
                color = bike.accentColor,
                icon = Icons.Rounded.Speed
            )
            val curAccDisp = curAccelVal.toInt()
            val nextAccDisp = (curAccelVal + accelDelta).toInt()
            BikeSpecBar(
                label = "ACC",
                valueText = curAccDisp.toString(),
                deltaText = if (nextAccDisp != curAccDisp) "→$nextAccDisp" else null,
                deltaPositive = nextAccDisp >= curAccDisp,
                current = accelFrac,
                target = accelNextFrac,
                color = RashAmber,
                icon = Icons.Rounded.Whatshot
            )
            val curGripDisp = (curGripVal * 100f).toInt()
            val nextGripDisp = ((curGripVal + gripDelta) * 100f).toInt()
            BikeSpecBar(
                label = "GRIP",
                valueText = curGripDisp.toString(),
                deltaText = if (nextGripDisp != curGripDisp) "→$nextGripDisp" else null,
                deltaPositive = nextGripDisp >= curGripDisp,
                current = gripFrac,
                target = gripNextFrac,
                color = RashCyan,
                icon = Icons.Rounded.TwoWheeler
            )
            val nextArmorVal = curArmorVal + armorDelta
            BikeSpecBar(
                label = "ARM",
                valueText = curArmorVal.toString(),
                deltaText = if (nextArmorVal != curArmorVal) "→$nextArmorVal" else null,
                deltaPositive = nextArmorVal >= curArmorVal,
                current = armorFrac,
                target = armorNextFrac,
                color = RashGold,
                icon = Icons.Rounded.Shield
            )
            val curNitroDisp = (curNitroVal * 100f).toInt()
            val nextNitroDisp = ((curNitroVal + nitroDelta) * 100f).toInt()
            BikeSpecBar(
                label = "N2O",
                valueText = "$curNitroDisp%",
                deltaText = if (nextNitroDisp != curNitroDisp) "→$nextNitroDisp%" else null,
                deltaPositive = nextNitroDisp >= curNitroDisp,
                current = nitroFrac,
                target = nitroNextFrac,
                color = RashGreen,
                icon = Icons.Rounded.Bolt
            )
        }
    }
}

@Composable
private fun VehicleSilhouetteIcon(
    vehicleClass: VehicleClass,
    color: Color,
    modifier: Modifier = Modifier
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val cy = h * 0.72f
            val bodyBrush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.72f), Color(0xFF141820)))
            val wheelStroke = Stroke(width = 1.4f)
            val bodyPath = Path().apply {
                when (vehicleClass) {
                    VehicleClass.QUAD_ATV -> {
                        moveTo(w * 0.16f, h * 0.56f)
                        lineTo(w * 0.28f, h * 0.28f)
                        lineTo(w * 0.52f, h * 0.28f)
                        lineTo(w * 0.66f, h * 0.20f)
                        lineTo(w * 0.82f, h * 0.36f)
                        lineTo(w * 0.80f, h * 0.58f)
                    }
                    VehicleClass.TRIKE -> {
                        moveTo(w * 0.14f, h * 0.58f)
                        lineTo(w * 0.24f, h * 0.34f)
                        lineTo(w * 0.62f, h * 0.28f)
                        lineTo(w * 0.72f, h * 0.44f)
                        lineTo(w * 0.42f, h * 0.62f)
                    }
                    VehicleClass.CRUISER -> {
                        moveTo(w * 0.16f, h * 0.46f)
                        lineTo(w * 0.42f, h * 0.50f)
                        lineTo(w * 0.56f, h * 0.32f)
                        lineTo(w * 0.66f, h * 0.36f)
                        lineTo(w * 0.54f, h * 0.62f)
                        lineTo(w * 0.22f, h * 0.60f)
                    }
                    VehicleClass.DIRT_BIKE -> {
                        moveTo(w * 0.14f, h * 0.34f)
                        lineTo(w * 0.58f, h * 0.26f)
                        lineTo(w * 0.74f, h * 0.42f)
                        lineTo(w * 0.48f, h * 0.54f)
                        lineTo(w * 0.26f, h * 0.46f)
                    }
                    VehicleClass.SUPER_SCOOTER -> {
                        moveTo(w * 0.20f, h * 0.62f)
                        lineTo(w * 0.22f, h * 0.36f)
                        lineTo(w * 0.40f, h * 0.48f)
                        lineTo(w * 0.56f, h * 0.48f)
                        lineTo(w * 0.64f, h * 0.22f)
                        lineTo(w * 0.76f, h * 0.58f)
                    }
                    VehicleClass.INTERCEPTOR -> {
                        moveTo(w * 0.16f, h * 0.56f)
                        lineTo(w * 0.22f, h * 0.32f)
                        lineTo(w * 0.50f, h * 0.34f)
                        lineTo(w * 0.64f, h * 0.22f)
                        lineTo(w * 0.80f, h * 0.42f)
                        lineTo(w * 0.62f, h * 0.62f)
                    }
                    else -> {
                        moveTo(w * 0.16f, h * 0.36f)
                        lineTo(w * 0.44f, h * 0.42f)
                        lineTo(w * 0.62f, h * 0.24f)
                        lineTo(w * 0.82f, h * 0.42f)
                        lineTo(w * 0.64f, h * 0.62f)
                        lineTo(w * 0.34f, h * 0.56f)
                    }
                }
                close()
            }

            onDrawBehind {
                fun drawWheel(cx: Float, wheelY: Float, r: Float) {
                    val center = Offset(cx, wheelY)
                    drawCircle(Color(0xFF0A0D12), r, center)
                    drawCircle(Color(0xFF3A4454), r * 0.62f, center)
                    drawCircle(Color(0xFF9FB0C4), r * 0.42f, center, style = wheelStroke)
                    drawCircle(color, r * 0.18f, center)
                }

                drawOval(Color(0x66000000), Offset(w * 0.10f, h * 0.84f), Size(w * 0.80f, h * 0.14f))

                when (vehicleClass) {
                    VehicleClass.QUAD_ATV -> {
                        drawPath(bodyPath, bodyBrush)
                        drawLine(Color(0xFF8C9BAE), Offset(w * 0.66f, h * 0.18f), Offset(w * 0.62f, h * 0.30f), strokeWidth = 2.4f)
                        drawWheel(w * 0.24f, cy, h * 0.24f)
                        drawWheel(w * 0.76f, cy, h * 0.24f)
                    }
                    VehicleClass.TRIKE -> {
                        drawLine(Color(0xFFBAC6D6), Offset(w * 0.60f, h * 0.22f), Offset(w * 0.78f, cy), strokeWidth = 2.8f)
                        drawPath(bodyPath, bodyBrush)
                        drawWheel(w * 0.21f, cy, h * 0.24f)
                        drawWheel(w * 0.37f, cy + h * 0.02f, h * 0.22f)
                        drawWheel(w * 0.78f, cy + h * 0.02f, h * 0.20f)
                    }
                    VehicleClass.CRUISER -> {
                        drawLine(Color(0xFFCBD5E1), Offset(w * 0.58f, h * 0.16f), Offset(w * 0.78f, cy), strokeWidth = 2.8f)
                        drawLine(Color(0xFFCBD5E1), Offset(w * 0.16f, cy), Offset(w * 0.52f, h * 0.62f), strokeWidth = 3f)
                        drawPath(bodyPath, bodyBrush)
                        drawWheel(w * 0.22f, cy, h * 0.21f)
                        drawWheel(w * 0.78f, cy, h * 0.21f)
                    }
                    VehicleClass.DIRT_BIKE -> {
                        drawLine(Color(0xFFE2E8F0), Offset(w * 0.60f, h * 0.18f), Offset(w * 0.76f, h * 0.74f), strokeWidth = 2.6f)
                        drawPath(bodyPath, bodyBrush)
                        drawWheel(w * 0.24f, h * 0.74f, h * 0.22f)
                        drawWheel(w * 0.76f, h * 0.74f, h * 0.22f)
                    }
                    VehicleClass.SUPER_SCOOTER -> {
                        drawPath(bodyPath, bodyBrush)
                        drawLine(Color(0xFFA7DEFF), Offset(w * 0.60f, h * 0.16f), Offset(w * 0.66f, h * 0.28f), strokeWidth = 2.4f)
                        drawWheel(w * 0.32f, h * 0.76f, h * 0.17f)
                        drawWheel(w * 0.68f, h * 0.76f, h * 0.17f)
                    }
                    VehicleClass.INTERCEPTOR -> {
                        drawLine(Color(0xFFBAC6D6), Offset(w * 0.64f, h * 0.24f), Offset(w * 0.78f, cy), strokeWidth = 2.6f)
                        drawPath(bodyPath, bodyBrush)
                        drawCircle(Color(0xFFFF3852), h * 0.08f, Offset(w * 0.24f, h * 0.22f))
                        drawCircle(Color(0xFF38BDF8), h * 0.08f, Offset(w * 0.34f, h * 0.22f))
                        drawWheel(w * 0.24f, cy, h * 0.21f)
                        drawWheel(w * 0.78f, cy, h * 0.21f)
                    }
                    else -> {
                        drawLine(Color(0xFF94A3B8), Offset(w * 0.62f, h * 0.24f), Offset(w * 0.76f, cy), strokeWidth = 2.4f)
                        drawLine(Color(0xFFCBD5E1), Offset(w * 0.18f, h * 0.48f), Offset(w * 0.42f, h * 0.62f), strokeWidth = 2.6f)
                        drawPath(bodyPath, bodyBrush)
                        drawLine(Color(0xFFA7DEFF), Offset(w * 0.58f, h * 0.20f), Offset(w * 0.68f, h * 0.28f), strokeWidth = 2.1f)
                        drawWheel(w * 0.24f, cy, h * 0.21f)
                        drawWheel(w * 0.76f, cy, h * 0.21f)
                    }
                }
            }
        }
    )
}

@Composable
private fun BikeSpecBar(
    label: String,
    valueText: String,
    deltaText: String?,
    deltaPositive: Boolean,
    current: Float,
    target: Float,
    color: Color,
    icon: ImageVector
) {
    val curClamped = current.coerceIn(0.06f, 1f)
    val tgtClamped = target.coerceIn(0.06f, 1f)
    val baseFill = minOf(curClamped, tgtClamped)
    val previewFill = maxOf(curClamped, tgtClamped)
    val deltaColor = if (deltaPositive) RashGreen else RashCrimsonSoft

    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = color,
                    modifier = Modifier.size(11.dp)
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        letterSpacing = 0.4.sp
                    ),
                    color = TextSecondary,
                    maxLines = 1
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = valueText,
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                        fontSize = 11.sp
                    ),
                    color = color,
                    maxLines = 1
                )
                if (deltaText != null) {
                    Text(
                        text = deltaText,
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontSize = 11.sp
                        ),
                        color = deltaColor,
                        maxLines = 1
                    )
                }
            }
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(4.dp)
                .clip(CircleShape)
                .background(RashSurface)
        ) {
            if (deltaText != null && previewFill > baseFill) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(previewFill)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(deltaColor.copy(alpha = 0.78f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(baseFill)
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
    }
}
