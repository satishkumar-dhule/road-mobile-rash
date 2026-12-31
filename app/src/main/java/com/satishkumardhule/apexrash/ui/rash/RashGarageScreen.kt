package com.satishkumardhule.apexrash.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.TireRepair
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashMonetizationCatalog
import com.satishkumardhule.apexrash.rash.RashOperatorSpec
import com.satishkumardhule.apexrash.rash.RashTrack
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.VehicleClass
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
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
private const val TAB_CUSTOM = 3
private const val CONFIRM_PRICE_THRESHOLD = 1000

private enum class GarageVehicleFilter(val label: String, val tagSuffix: String) {
    ALL("ALL", "all"),
    STREET("STREET", "street"),
    MUSCLE("MUSCLE", "muscle"),
    SPORT("GT / EX", "sport"),
    UTILITY("4X4 / VAN", "utility"),
    TRUCKS("TRUCKS", "trucks");

    fun matches(cls: VehicleClass): Boolean = when (this) {
        ALL -> true
        STREET -> cls == VehicleClass.SEDAN || cls == VehicleClass.TAXI || cls == VehicleClass.COUPE
        MUSCLE -> cls == VehicleClass.MUSCLE
        SPORT -> cls == VehicleClass.SPORTS || cls == VehicleClass.HYPERCAR || cls == VehicleClass.INTERCEPTOR
        UTILITY -> cls == VehicleClass.SUV || cls == VehicleClass.PICKUP || cls == VehicleClass.VAN
        TRUCKS -> cls == VehicleClass.TRUCK
    }
}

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
    onPreviewBikeEngine: (Int) -> Unit = {},
    onRace: (() -> Unit)? = null,
    onBuyOrEquipPaint: (String) -> Unit = {},
    onBuyOrEquipUnderglow: (String) -> Unit = {},
    onBuyOrEquipNitroFlame: (String) -> Unit = {},
    onSetVanityPlate: (String) -> Unit = {},
    onOpenStore: () -> Unit = {}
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
    var previewPaintId by remember { mutableStateOf(state.selectedPaintId) }
    var previewUnderglowId by remember { mutableStateOf(state.selectedUnderglowId) }
    var previewFlameId by remember { mutableStateOf(state.selectedNitroFlameId) }
    var plateDraft by remember { mutableStateOf(state.vanityPlateText) }
    var showroomRevSeq by remember { mutableIntStateOf(0) }
    var vehicleFilter by remember { mutableStateOf(GarageVehicleFilter.ALL) }
    var pendingPurchase by remember { mutableStateOf<PendingPurchase?>(null) }

    LaunchedEffect(state.playerBikeId) { previewBikeId = state.playerBikeId }
    LaunchedEffect(state.selectedOperatorId) { previewOperatorId = state.selectedOperatorId }
    LaunchedEffect(state.equippedWeapon) { previewWeapon = state.equippedWeapon }
    LaunchedEffect(state.selectedPaintId) { previewPaintId = state.selectedPaintId }
    LaunchedEffect(state.selectedUnderglowId) { previewUnderglowId = state.selectedUnderglowId }
    LaunchedEffect(state.selectedNitroFlameId) { previewFlameId = state.selectedNitroFlameId }
    LaunchedEffect(state.vanityPlateText) { plateDraft = state.vanityPlateText }

    val previewBike = remember(previewBikeId) {
        RashCatalog.bikes.firstOrNull { it.id == previewBikeId } ?: equippedBike
    }
    val previewOp = remember(previewOperatorId) {
        RashCatalog.operators.firstOrNull { it.id == previewOperatorId } ?: equippedOp
    }

    val showcaseBike = if (selectedTab == TAB_BIKES) previewBike else equippedBike
    val showcaseOp = if (selectedTab == TAB_RIDER) previewOp else equippedOp
    val showcasePaint = remember(selectedTab, previewPaintId, state.selectedPaintId) {
        RashMonetizationCatalog.paintById(if (selectedTab == TAB_CUSTOM) previewPaintId else state.selectedPaintId)
    }
    val showcaseUnderglow = remember(selectedTab, previewUnderglowId, state.selectedUnderglowId) {
        RashMonetizationCatalog.underglowById(if (selectedTab == TAB_CUSTOM) previewUnderglowId else state.selectedUnderglowId)
    }
    val showcaseFlame = remember(selectedTab, previewFlameId, state.selectedNitroFlameId) {
        RashMonetizationCatalog.nitroFlameById(if (selectedTab == TAB_CUSTOM) previewFlameId else state.selectedNitroFlameId)
    }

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
            6.5f
        else -> 0f
    }
    val gripDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseGrip - equippedBike.baseGrip
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "tires" && state.tiresLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            0.085f
        else -> 0f
    }
    val handlingDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.baseHandling - equippedBike.baseHandling
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "handling" && state.handlingLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            0.09f
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "engine" && state.engineLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            0.01f
        else -> 0f
    }
    val brakesDelta = when {
        selectedTab == TAB_BIKES && previewBike.id != equippedBike.id ->
            previewBike.brakeMult - equippedBike.brakeMult
        selectedTab == TAB_UPGRADES && previewUpgradeStat == "brakes" && state.brakesLevel < RashCatalog.MAX_UPGRADE_LEVEL ->
            0.14f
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
            0f to RashVoid.copy(alpha = 0.91f),
            0.48f to RashSurface.copy(alpha = 0.81f),
            1f to RashVoid.copy(alpha = 0.98f)
        )
    }
    val tabLabels = remember { listOf("FLEET", "UPGRADES", "DRIVER", "CUSTOM") }
    val tabIcons = remember { listOf(Icons.Rounded.DirectionsCar, Icons.Rounded.Bolt, Icons.Rounded.Person, Icons.Rounded.AutoAwesome) }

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
            val isLandscapeSplit = maxWidth > maxHeight && maxWidth >= 600.dp
            val isVeryShort = maxHeight < 420.dp
            val isShort = maxHeight < 700.dp
            val isNarrow = maxWidth < 380.dp
            val hPad = if (isLandscapeSplit) 18.dp else if (isNarrow) 10.dp else 16.dp
            val vGap = if (isShort) 6.dp else 9.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = if (isLandscapeSplit) 1060.dp else 560.dp)
                    .align(Alignment.Center)
            ) {
                // Unified Top Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = hPad, vertical = if (isShort) 5.dp else 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    RashPillIconButton(
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(id = R.string.cd_back),
                        onClick = onBack,
                        tag = "garage_back_button"
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.dp)
                                .background(RashMagenta)
                        )
                        Text(
                            text = stringResource(id = R.string.rash_action_garage),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontFamily = DisplayFontFamily,
                                letterSpacing = 2.sp
                            ),
                            color = TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 2.dp)
                                .background(RashMagenta)
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RashCrownPill(tokens = state.tokens, onClick = onOpenStore)
                        RashCashPill(formattedCash = fmt.format(state.cash))
                    }
                }

                if (isLandscapeSplit) {
                    // TWO-COLUMN LANDSCAPE GARAGE STUDIO
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .padding(horizontal = hPad)
                            .padding(bottom = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        // Left Pane: Showcase + Full Visual 2-Row Spec Bars + Sticky EQUIP/BUY & RACE
                        Column(
                            modifier = Modifier
                                .weight(0.90f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
                                color = RashSurfaceGlass,
                                border = BorderStroke(1.dp, RashBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    ShowcaseVehicleHeader(
                                        showcaseBike = showcaseBike,
                                        showcaseOp = showcaseOp,
                                        engineLevel = state.engineLevel,
                                        activeTrack = activeTrack
                                    )

                                    BikeAndOperatorStudioShowcase(
                                        operator = showcaseOp,
                                        bike = showcaseBike,
                                        weapon = if (selectedTab == TAB_RIDER) previewWeapon else state.equippedWeapon,
                                        armorBonus = showcaseOp.armorBonus + state.armorLevel * 22,
                                        speedBonus = showcaseOp.speedBonusMph + state.engineLevel * 8.5f,
                                        modifier = Modifier.fillMaxWidth(),
                                        accelBonus = state.engineLevel * 6.5f,
                                        gripBonus = state.tiresLevel * 0.085f,
                                        handlingBonus = state.handlingLevel * 0.09f + state.engineLevel * 0.01f,
                                        brakesBonus = state.brakesLevel * 0.14f,
                                        nitroBonus = state.nitroLevel * 0.14f,
                                        speedDelta = speedDeltaMph,
                                        accelDelta = accelDelta,
                                        gripDelta = gripDelta,
                                        handlingDelta = handlingDelta,
                                        brakesDelta = brakesDelta,
                                        armorDelta = armorDelta,
                                        nitroDelta = nitroDelta,
                                        isCompact = false,
                                        isNarrow = false,
                                        showOperatorTag = selectedTab != TAB_RIDER,
                                        onOperatorClick = {
                                            if (showcaseOp.id in state.ownedOperatorIds) {
                                                onSelectOrBuyOperator(showcaseOp.id)
                                            }
                                            selectedTab = TAB_RIDER
                                        },
                                        onRevClick = { onPreviewBikeEngine(showcaseBike.id) },
                                        speedUnitLabel = activeTrack.speedUnitLabel,
                                        displaySpeedFn = { mph -> activeTrack.displaySpeed(mph) },
                                        calmMode = state.calmMode,
                                        useTwoRowSpecBars = true,
                                        stageHeightOverride = if (isVeryShort) 114.dp else 136.dp,
                                        paintSpec = showcasePaint,
                                        underglowSpec = showcaseUnderglow,
                                        nitroFlameSpec = showcaseFlame,
                                        vanityPlateText = state.vanityPlateText,
                                        revTriggerSeq = showroomRevSeq
                                    )
                                }
                            }

                            GarageActionDeck(
                                contextAction = contextAction,
                                onRace = onRace,
                                onBack = onBack,
                                calmMode = state.calmMode,
                                compact = true,
                                cornerShape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp)
                            )
                        }

                        // Right Pane: Segmented Tabs + Spacious Configurator Body
                        Column(
                            modifier = Modifier
                                .weight(1.10f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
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
                                modifier = Modifier.fillMaxWidth()
                            )

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .verticalScroll(rememberScrollState()),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                GarageTabBody(
                                    selectedTab = selectedTab,
                                    state = state,
                                    activeTrack = activeTrack,
                                    previewBike = previewBike,
                                    previewBikeId = previewBikeId,
                                    previewOperatorId = previewOperatorId,
                                    previewWeapon = previewWeapon,
                                    previewUpgradeStat = previewUpgradeStat,
                                    vehicleFilter = vehicleFilter,
                                    isShort = false,
                                    fmt = fmt,
                                    onFilterChange = { filter ->
                                        vehicleFilter = filter
                                        val matches = RashCatalog.bikes.filter { filter.matches(it.vehicleClass) }
                                        if (matches.isNotEmpty() && matches.none { it.id == previewBikeId }) {
                                            previewBikeId = matches.first().id
                                        }
                                    },
                                    onPreviewBike = { bikeId ->
                                        previewBikeId = bikeId
                                        onPreviewBikeEngine(bikeId)
                                    },
                                    onPreviewUpgrade = { stat -> previewUpgradeStat = stat },
                                    onRequestUpgrade = { stat, title, sub, cost, accent ->
                                        previewUpgradeStat = stat
                                        requestBuy(title, sub, cost, accent) { onUpgrade(stat) }
                                    },
                                    onPreviewOperator = { previewOperatorId = it },
                                    onPreviewWeapon = { previewWeapon = it },
                                    previewPaintId = previewPaintId,
                                    previewUnderglowId = previewUnderglowId,
                                    previewFlameId = previewFlameId,
                                    plateDraft = plateDraft,
                                    onPlateDraftChange = { plateDraft = it.uppercase().take(8) },
                                    onApplyPlate = { onSetVanityPlate(plateDraft) },
                                    onSelectPaint = { id ->
                                        previewPaintId = id
                                        onBuyOrEquipPaint(id)
                                    },
                                    onSelectUnderglow = { id ->
                                        previewUnderglowId = id
                                        onBuyOrEquipUnderglow(id)
                                    },
                                    onSelectNitroFlame = { id ->
                                        previewFlameId = id
                                        showroomRevSeq++
                                        onBuyOrEquipNitroFlame(id)
                                    },
                                    onOpenStore = onOpenStore
                                )
                            }
                        }
                    }
                } else {
                    // PORTRAIT STACKED LAYOUT
                    Surface(
                        shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
                        color = RashSurfaceGlass,
                        border = BorderStroke(1.dp, RashBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = hPad)
                    ) {
                        Column(
                            modifier = Modifier.padding(
                                horizontal = if (isShort) 6.dp else 10.dp,
                                vertical = if (isShort) 5.dp else 10.dp
                            ),
                            verticalArrangement = Arrangement.spacedBy(if (isShort) 4.dp else 7.dp)
                        ) {
                            if (!isShort) {
                                ShowcaseVehicleHeader(
                                    showcaseBike = showcaseBike,
                                    showcaseOp = showcaseOp,
                                    engineLevel = state.engineLevel,
                                    activeTrack = activeTrack
                                )
                            }

                            BikeAndOperatorStudioShowcase(
                                operator = showcaseOp,
                                bike = showcaseBike,
                                weapon = if (selectedTab == TAB_RIDER) previewWeapon else state.equippedWeapon,
                                armorBonus = showcaseOp.armorBonus + state.armorLevel * 22,
                                speedBonus = showcaseOp.speedBonusMph + state.engineLevel * 8.5f,
                                modifier = Modifier.fillMaxWidth(),
                                accelBonus = state.engineLevel * 6.5f,
                                gripBonus = state.tiresLevel * 0.085f,
                                handlingBonus = state.handlingLevel * 0.09f + state.engineLevel * 0.01f,
                                brakesBonus = state.brakesLevel * 0.14f,
                                nitroBonus = state.nitroLevel * 0.14f,
                                speedDelta = speedDeltaMph,
                                accelDelta = accelDelta,
                                gripDelta = gripDelta,
                                handlingDelta = handlingDelta,
                                brakesDelta = brakesDelta,
                                armorDelta = armorDelta,
                                nitroDelta = nitroDelta,
                                isCompact = isShort,
                                isNarrow = isNarrow,
                                showOperatorTag = selectedTab != TAB_RIDER,
                                onOperatorClick = {
                                    if (showcaseOp.id in state.ownedOperatorIds) {
                                        onSelectOrBuyOperator(showcaseOp.id)
                                    }
                                    selectedTab = TAB_RIDER
                                },
                                onRevClick = { onPreviewBikeEngine(showcaseBike.id) },
                                speedUnitLabel = activeTrack.speedUnitLabel,
                                displaySpeedFn = { mph -> activeTrack.displaySpeed(mph) },
                                calmMode = state.calmMode,
                                paintSpec = showcasePaint,
                                underglowSpec = showcaseUnderglow,
                                nitroFlameSpec = showcaseFlame,
                                vanityPlateText = state.vanityPlateText,
                                revTriggerSeq = showroomRevSeq
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(vGap))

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

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = hPad),
                        verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 7.dp)
                    ) {
                        GarageTabBody(
                            selectedTab = selectedTab,
                            state = state,
                            activeTrack = activeTrack,
                            previewBike = previewBike,
                            previewBikeId = previewBikeId,
                            previewOperatorId = previewOperatorId,
                            previewWeapon = previewWeapon,
                            previewUpgradeStat = previewUpgradeStat,
                            vehicleFilter = vehicleFilter,
                            isShort = isShort,
                            fmt = fmt,
                            onFilterChange = { filter ->
                                vehicleFilter = filter
                                val matches = RashCatalog.bikes.filter { filter.matches(it.vehicleClass) }
                                if (matches.isNotEmpty() && matches.none { it.id == previewBikeId }) {
                                    previewBikeId = matches.first().id
                                }
                            },
                            onPreviewBike = { bikeId ->
                                previewBikeId = bikeId
                                onPreviewBikeEngine(bikeId)
                            },
                            onPreviewUpgrade = { stat -> previewUpgradeStat = stat },
                            onRequestUpgrade = { stat, title, sub, cost, accent ->
                                previewUpgradeStat = stat
                                requestBuy(title, sub, cost, accent) { onUpgrade(stat) }
                            },
                            onPreviewOperator = { previewOperatorId = it },
                            onPreviewWeapon = { previewWeapon = it },
                            previewPaintId = previewPaintId,
                            previewUnderglowId = previewUnderglowId,
                            previewFlameId = previewFlameId,
                            plateDraft = plateDraft,
                            onPlateDraftChange = { plateDraft = it.uppercase().take(8) },
                            onApplyPlate = { onSetVanityPlate(plateDraft) },
                            onSelectPaint = { id ->
                                previewPaintId = id
                                onBuyOrEquipPaint(id)
                            },
                            onSelectUnderglow = { id ->
                                previewUnderglowId = id
                                onBuyOrEquipUnderglow(id)
                            },
                            onSelectNitroFlame = { id ->
                                previewFlameId = id
                                showroomRevSeq++
                                onBuyOrEquipNitroFlame(id)
                            },
                            onOpenStore = onOpenStore
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    GarageActionDeck(
                        contextAction = contextAction,
                        onRace = onRace,
                        onBack = onBack,
                        calmMode = state.calmMode,
                        compact = isShort,
                        cornerShape = CutCornerShape(topStart = 14.dp, topEnd = 14.dp),
                        horizontalPadding = hPad
                    )
                }
            }
        }
    }

    pendingPurchase?.let { item ->
        val afterBalance = (state.cash - item.price).coerceAtLeast(0)
        Dialog(onDismissRequest = { pendingPurchase = null }) {
            Surface(
                shape = CutCornerShape(topEnd = 16.dp, bottomStart = 16.dp),
                color = RashSurfaceElevated,
                border = BorderStroke(1.dp, item.accent.copy(alpha = 0.65f)),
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
                        shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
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
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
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
private fun ShowcaseVehicleHeader(
    showcaseBike: RashBikeSpec,
    showcaseOp: RashOperatorSpec,
    engineLevel: Int,
    activeTrack: RashTrack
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
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.5.sp),
                color = showcaseBike.vehicleClass.badgeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        val topMph = showcaseBike.baseTopSpeed + engineLevel * 8.5f + showcaseOp.speedBonusMph
        Surface(
            shape = CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp),
            color = RashSurface,
            border = BorderStroke(1.dp, RashBorder)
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
}

@Composable
private fun GarageActionDeck(
    contextAction: StickyGarageAction?,
    onRace: (() -> Unit)?,
    onBack: () -> Unit,
    calmMode: Boolean,
    compact: Boolean,
    cornerShape: CutCornerShape,
    horizontalPadding: androidx.compose.ui.unit.Dp = 10.dp
) {
    Surface(
        color = RashSurface.copy(alpha = 0.96f),
        border = BorderStroke(1.dp, RashBorder),
        shape = cornerShape,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = horizontalPadding, vertical = if (compact) 7.dp else 10.dp),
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
                    height = 48.dp,
                    tag = "garage_context_action",
                    modifier = Modifier.weight(1.05f)
                )
            }
            StickyPrimaryCta(
                text = if (onRace != null) stringResource(id = R.string.rash_action_race) else "DONE",
                onClick = onRace ?: onBack,
                tone = if (onRace != null) RashTone.EMBER else RashTone.NITRO,
                pulseSheen = onRace != null && !calmMode,
                leadingIcon = if (onRace != null) Icons.Rounded.Flag else Icons.Rounded.Check,
                height = 48.dp,
                tag = if (onRace != null) "garage_race_button" else "garage_done_button",
                modifier = Modifier.weight(if (contextAction != null) 0.95f else 1f)
            )
        }
    }
}

@Composable
private fun GarageTabBody(
    selectedTab: Int,
    state: RashUiState,
    activeTrack: RashTrack,
    previewBike: RashBikeSpec,
    previewBikeId: Int,
    previewOperatorId: Int,
    previewWeapon: RashWeapon,
    previewUpgradeStat: String,
    vehicleFilter: GarageVehicleFilter,
    isShort: Boolean,
    fmt: NumberFormat,
    onFilterChange: (GarageVehicleFilter) -> Unit,
    onPreviewBike: (Int) -> Unit,
    onPreviewUpgrade: (String) -> Unit,
    onRequestUpgrade: (stat: String, title: String, subtitle: String, cost: Int, accent: Color) -> Unit,
    onPreviewOperator: (Int) -> Unit,
    onPreviewWeapon: (RashWeapon) -> Unit,
    previewPaintId: String = "stock",
    previewUnderglowId: String = "none",
    previewFlameId: String = "cyan_plasma",
    plateDraft: String = "APEX 01",
    onPlateDraftChange: (String) -> Unit = {},
    onApplyPlate: () -> Unit = {},
    onSelectPaint: (String) -> Unit = {},
    onSelectUnderglow: (String) -> Unit = {},
    onSelectNitroFlame: (String) -> Unit = {},
    onOpenStore: () -> Unit = {}
) {
    when (selectedTab) {
        TAB_BIKES -> {
            val filteredBikes = remember(vehicleFilter) {
                RashCatalog.bikes.filter { vehicleFilter.matches(it.vehicleClass) }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(GarageVehicleFilter.entries, key = { it.name }) { filter ->
                    val active = vehicleFilter == filter
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable { onFilterChange(filter) }
                            .testTag("garage_filter_${filter.tagSuffix}")
                    ) {
                        Surface(
                            shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                            color = if (active) RashAmber else RashSurfaceElevated,
                            border = BorderStroke(
                                width = if (active) 1.2.dp else 1.dp,
                                color = if (active) RashAmber else RashBorder
                            )
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = if (active) RashInk else TextSecondary,
                                maxLines = 1,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredBikes, key = { it.id }) { bike ->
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
                        shape = CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp),
                        color = when {
                            selected -> bike.primaryColor.copy(alpha = 0.22f)
                            equipped -> RashSurfaceHighlight
                            else -> RashSurfaceElevated
                        },
                        border = BorderStroke(
                            width = if (selected || equipped) 1.4.dp else 1.dp,
                            color = when {
                                selected -> bike.accentColor
                                equipped -> RashGreen.copy(alpha = 0.55f)
                                else -> RashBorder
                            }
                        ),
                        modifier = Modifier
                            .width(if (isShort) 114.dp else 128.dp)
                            .height(if (isShort) 104.dp else 114.dp)
                            .clip(CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp))
                            .clickable { onPreviewBike(bike.id) }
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
                                    text = bike.engine.config.compactCode,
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
                                } else {
                                    Text(
                                        text = bike.engine.formatCardUnit(),
                                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                                            fontSize = 10.sp
                                        ),
                                        color = TextSecondary,
                                        maxLines = 1
                                    )
                                }
                            }

                            VehicleSilhouetteIcon(
                                vehicleClass = bike.vehicleClass,
                                color = if (selected || equipped) bike.primaryColor else bike.primaryColor.copy(alpha = 0.88f),
                                hasWing = bike.hasWing,
                                isPoliceLivery = bike.isPoliceLivery,
                                isTaxiLivery = bike.isTaxiLivery,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(if (isShort) 25.dp else 30.dp)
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
                                shape = CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp),
                                color = statusColor.copy(alpha = 0.14f),
                                border = BorderStroke(0.8.dp, statusColor.copy(alpha = 0.45f))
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

            if (!isShort) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    CompactStatChip(
                        label = "GRIP",
                        value = "${(previewBike.baseGrip * 100).toInt()}%",
                        accentColor = RashCyan,
                        compact = true,
                        modifier = Modifier.weight(1f)
                    )
                    CompactStatChip(
                        label = "HND",
                        value = "${(previewBike.baseHandling * 100).toInt()}%",
                        accentColor = RashGold,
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
        }

        TAB_UPGRADES -> {
            val engCost = RashCatalog.upgradeCost(state.engineLevel)
            val tireCost = RashCatalog.upgradeCost(state.tiresLevel)
            val hndCost = RashCatalog.upgradeCost(state.handlingLevel)
            val brkCost = RashCatalog.upgradeCost(state.brakesLevel)
            val nitCost = RashCatalog.upgradeCost(state.nitroLevel)
            val armCost = RashCatalog.upgradeCost(state.armorLevel)

            CompactUpgradeCard(
                statKey = "engine",
                title = "ENGINE",
                deltaBadge = if (state.engineLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                    "+${activeTrack.displaySpeed(8.5f)} ${activeTrack.speedUnitLabel} • +6.5 ACC"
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
                onPreview = { onPreviewUpgrade("engine") },
                onUpgrade = {
                    onRequestUpgrade(
                        "engine",
                        "ENGINE STAGE ${state.engineLevel + 1}",
                        "+${activeTrack.displaySpeed(8.5f)} ${activeTrack.speedUnitLabel} • +6.5 ACC",
                        engCost,
                        RashAmber
                    )
                }
            )
            CompactUpgradeCard(
                statKey = "tires",
                title = "TIRES",
                deltaBadge = if (state.tiresLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                    "+8.5% GRIP"
                } else {
                    "RACE SLICKS"
                },
                icon = Icons.Rounded.TireRepair,
                level = state.tiresLevel,
                accent = RashCyan,
                cost = tireCost,
                cash = state.cash,
                selected = previewUpgradeStat == "tires",
                fmt = fmt,
                onPreview = { onPreviewUpgrade("tires") },
                onUpgrade = {
                    onRequestUpgrade(
                        "tires",
                        "TIRES STAGE ${state.tiresLevel + 1}",
                        "+8.5% WET & CORNER GRIP",
                        tireCost,
                        RashCyan
                    )
                }
            )
            CompactUpgradeCard(
                statKey = "handling",
                title = "HANDLING",
                deltaBadge = if (state.handlingLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                    "+9% STEER"
                } else {
                    "TRACK COILOVERS"
                },
                icon = Icons.Rounded.Tune,
                level = state.handlingLevel,
                accent = RashMagenta,
                cost = hndCost,
                cash = state.cash,
                selected = previewUpgradeStat == "handling",
                fmt = fmt,
                onPreview = { onPreviewUpgrade("handling") },
                onUpgrade = {
                    onRequestUpgrade(
                        "handling",
                        "HANDLING STAGE ${state.handlingLevel + 1}",
                        "+9% STEERING RESPONSE",
                        hndCost,
                        RashMagenta
                    )
                }
            )
            CompactUpgradeCard(
                statKey = "brakes",
                title = "BRAKES",
                deltaBadge = if (state.brakesLevel < RashCatalog.MAX_UPGRADE_LEVEL) {
                    "+14% STOP"
                } else {
                    "CARBON CERAMIC"
                },
                icon = Icons.Rounded.PanTool,
                level = state.brakesLevel,
                accent = RashCrimsonSoft,
                cost = brkCost,
                cash = state.cash,
                selected = previewUpgradeStat == "brakes",
                fmt = fmt,
                onPreview = { onPreviewUpgrade("brakes") },
                onUpgrade = {
                    onRequestUpgrade(
                        "brakes",
                        "BRAKES STAGE ${state.brakesLevel + 1}",
                        "+14% STOPPING POWER",
                        brkCost,
                        RashCrimsonSoft
                    )
                }
            )
            CompactUpgradeCard(
                statKey = "nitro",
                title = "NITRO",
                deltaBadge = if (state.nitroLevel < RashCatalog.MAX_UPGRADE_LEVEL) "+14% BURN" else "MAX BURN",
                icon = Icons.Rounded.Bolt,
                level = state.nitroLevel,
                accent = RashGreen,
                cost = nitCost,
                cash = state.cash,
                selected = previewUpgradeStat == "nitro",
                fmt = fmt,
                onPreview = { onPreviewUpgrade("nitro") },
                onUpgrade = {
                    onRequestUpgrade(
                        "nitro",
                        "NITRO STAGE ${state.nitroLevel + 1}",
                        "+14% BURNER DURATION",
                        nitCost,
                        RashGreen
                    )
                }
            )
            CompactUpgradeCard(
                statKey = "armor",
                title = "ARMOR",
                deltaBadge = if (state.armorLevel < RashCatalog.MAX_UPGRADE_LEVEL) "+22 HP" else "MAX SHELL",
                icon = Icons.Rounded.Shield,
                level = state.armorLevel,
                accent = RashGold,
                cost = armCost,
                cash = state.cash,
                selected = previewUpgradeStat == "armor",
                fmt = fmt,
                onPreview = { onPreviewUpgrade("armor") },
                onUpgrade = {
                    onRequestUpgrade(
                        "armor",
                        "ARMOR STAGE ${state.armorLevel + 1}",
                        "+22 MAX INTEGRITY",
                        armCost,
                        RashGold
                    )
                }
            )
        }

        TAB_RIDER -> {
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
                        shape = CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp),
                        color = if (selected) op.suitColor.copy(alpha = 0.35f) else RashSurfaceElevated,
                        border = BorderStroke(
                            width = if (selected || equipped) 1.4.dp else 1.dp,
                            color = when {
                                selected -> op.accentColor
                                equipped -> RashGreen.copy(alpha = 0.55f)
                                else -> RashBorder
                            }
                        ),
                        modifier = Modifier
                            .width(138.dp)
                            .height(if (isShort) 78.dp else 86.dp)
                            .clip(CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp))
                            .clickable { onPreviewOperator(op.id) }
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
                                        style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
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
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 11.sp),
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
                        shape = CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp),
                        color = if (selected) weapon.accent.copy(alpha = 0.18f) else RashSurfaceElevated,
                        border = BorderStroke(
                            width = if (selected || equipped) 1.4.dp else 1.dp,
                            color = when {
                                selected -> weapon.accent
                                equipped -> RashGreen.copy(alpha = 0.55f)
                                else -> RashBorder
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = if (isShort) 78.dp else 86.dp)
                            .clip(CutCornerShape(topEnd = 11.dp, bottomStart = 11.dp))
                            .clickable { onPreviewWeapon(weapon) }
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
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                    color = if (selected || equipped) weapon.accent else TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "DMG ${weapon.damage} • ${(weapon.reach * 100).toInt()}%",
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 11.sp),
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
                                style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 11.sp),
                                color = statusColor,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
        else -> {
            // TAB_CUSTOM: Vanity Plate + Body Paint + Neon Underglow + Nitro Flames
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("garage_custom_body"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                    color = RashSurfaceElevated,
                    border = BorderStroke(1.dp, RashBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "VANITY LICENSE PLATE",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                            color = RashCyan
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedTextField(
                                value = plateDraft,
                                onValueChange = onPlateDraftChange,
                                singleLine = true,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = TextPrimary,
                                    unfocusedTextColor = TextPrimary,
                                    focusedBorderColor = RashCyan,
                                    unfocusedBorderColor = RashBorder
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("garage_plate_input")
                            )
                            StickyPrimaryCta(
                                text = "APPLY",
                                onClick = onApplyPlate,
                                tone = RashTone.NITRO,
                                height = 48.dp,
                                tag = "garage_plate_save",
                                modifier = Modifier.width(88.dp)
                            )
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            items(listOf("APEX 01", "TURBO 7", "NITRO X", "GHOST", "KING 99")) { preset ->
                                Surface(
                                    shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                                    color = if (state.vanityPlateText == preset) RashCyan.copy(alpha = 0.22f) else RashVoid,
                                    border = BorderStroke(1.dp, if (state.vanityPlateText == preset) RashCyan else RashBorder),
                                    modifier = Modifier
                                        .heightIn(min = 38.dp)
                                        .clickable {
                                            onPlateDraftChange(preset)
                                        }
                                ) {
                                    Text(
                                        text = preset,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily),
                                        color = TextPrimary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = "BODY PAINTS & FINISHES",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                    color = RashAmber
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RashMonetizationCatalog.paints, key = { it.id }) { p ->
                        val owned = p.id in state.ownedPaintIds
                        val equipped = state.selectedPaintId == p.id
                        val previewing = previewPaintId == p.id
                        val accent = if (p.id == "stock") RashCyan else Color(p.colorLong)
                        val priceLabel = when {
                            equipped -> "EQUIPPED"
                            owned -> "OWNED"
                            p.isVipExclusive && !state.vipActive -> "VIP"
                            p.priceTokens > 0 -> "★ ${p.priceTokens}"
                            else -> "$${fmt.format(p.priceCash)}"
                        }
                        Surface(
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                            color = if (equipped || previewing) RashSurfaceHighlight else RashSurfaceElevated,
                            border = BorderStroke(if (equipped) 1.5.dp else 1.dp, if (equipped) RashGreen else accent.copy(alpha = 0.72f)),
                            modifier = Modifier
                                .width(134.dp)
                                .heightIn(min = 78.dp)
                                .clickable { onSelectPaint(p.id) }
                                .testTag("garage_paint_${p.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(9.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(accent)
                                    )
                                    Text(
                                        text = p.finishType.label,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                        color = TextSecondary
                                    )
                                }
                                Text(
                                    text = p.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = priceLabel,
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                    color = if (equipped) RashGreen else if (p.priceTokens > 0 || p.isVipExclusive) RashGold else RashCyan
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "NEON UNDERGLOW & NITRO FLAMES",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily),
                    color = RashMagenta
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RashMonetizationCatalog.underglows, key = { it.id }) { g ->
                        val owned = g.id in state.ownedUnderglowIds
                        val equipped = state.selectedUnderglowId == g.id
                        val accent = if (g.intensity > 0f) Color(g.colorLong) else RashBorder
                        Surface(
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                            color = if (equipped) RashSurfaceHighlight else RashSurfaceElevated,
                            border = BorderStroke(if (equipped) 1.5.dp else 1.dp, if (equipped) RashGreen else accent),
                            modifier = Modifier
                                .width(126.dp)
                                .heightIn(min = 66.dp)
                                .clickable { onSelectUnderglow(g.id) }
                                .testTag("garage_glow_${g.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = g.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                    color = TextPrimary,
                                    maxLines = 1
                                )
                                Text(
                                    text = when {
                                        equipped -> "EQUIPPED"
                                        owned -> "OWNED"
                                        g.isVipExclusive && !state.vipActive -> "VIP"
                                        g.priceTokens > 0 -> "★ ${g.priceTokens}"
                                        else -> "$${fmt.format(g.priceCash)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                    color = if (equipped) RashGreen else RashGold
                                )
                            }
                        }
                    }
                }
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(RashMonetizationCatalog.nitroFlames, key = { it.id }) { f ->
                        val owned = f.id in state.ownedNitroFlameIds
                        val equipped = state.selectedNitroFlameId == f.id
                        val accent = Color(f.outerColorLong)
                        Surface(
                            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
                            color = if (equipped) RashSurfaceHighlight else RashSurfaceElevated,
                            border = BorderStroke(if (equipped) 1.5.dp else 1.dp, if (equipped) RashGreen else accent),
                            modifier = Modifier
                                .width(126.dp)
                                .heightIn(min = 66.dp)
                                .clickable { onSelectNitroFlame(f.id) }
                                .testTag("garage_flame_${f.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(8.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = f.name,
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = DisplayFontFamily, fontSize = 11.sp),
                                    color = accent,
                                    maxLines = 1
                                )
                                Text(
                                    text = when {
                                        equipped -> "EQUIPPED"
                                        owned -> "OWNED"
                                        f.priceTokens > 0 -> "★ ${f.priceTokens}"
                                        else -> "$${fmt.format(f.priceCash)}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle),
                                    color = if (equipped) RashGreen else RashGold
                                )
                            }
                        }
                    }
                }

                StickyPrimaryCta(
                    text = "OPEN STORE FOR BUNDLES & CROWNS",
                    leadingIcon = Icons.Rounded.Stars,
                    onClick = onOpenStore,
                    tone = RashTone.EMBER,
                    height = 48.dp,
                    tag = "garage_custom_store_cta",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
