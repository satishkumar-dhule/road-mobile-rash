package com.example.ui.rash

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.rash.RashBikeSpec
import com.example.rash.RashCatalog
import com.example.rash.RashOperatorSpec
import com.example.rash.RashUiState
import com.example.rash.RashWeapon
import com.example.ui.rash.gl.RashLobbyStage3D
import com.example.ui.theme.BodyFontFamily
import com.example.ui.theme.DisplayFontFamily
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import java.text.NumberFormat
import java.util.Locale

@Composable
fun RashGarageScreen(
    state: RashUiState,
    onBack: () -> Unit,
    onSelectOrBuyOperator: (Int) -> Unit,
    onSelectOrBuyBike: (Int) -> Unit,
    onSelectOrBuyWeapon: (RashWeapon) -> Unit,
    onUpgrade: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val activeBike = remember(state.playerBikeId) { RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first() }
    val activeOp = remember(state.selectedOperatorId) { RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first() }
    val activeTrack = remember(state.selectedTrackIndex) { RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() } }

    Box(modifier = Modifier.fillMaxSize().background(Color(0xFF0A0C10))) {
        Image(
            painter = painterResource(id = R.drawable.img_rash_garage_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color(0xCC080A0E),
                        0.45f to Color(0x99080A0E),
                        1f to Color(0xEB06070A)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .align(Alignment.Center)
                .windowInsetsPadding(WindowInsets.statusBars)
                .windowInsetsPadding(WindowInsets.navigationBars)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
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
                    text = "SQUAD ARMORY",
                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = DisplayFontFamily, letterSpacing = 2.2.sp),
                    color = Color(0xFFFFCF6E)
                )
                RashCashPill(formattedCash = fmt.format(state.cash))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live 3D Operator + Superbike Showcase Card
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = Color(0xCC0D131D),
                    border = BorderStroke(1.dp, activeOp.accentColor.copy(alpha = 0.55f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${activeOp.callsign} • ${activeBike.name}",
                                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${activeOp.codename} • ${activeOp.perkSummary}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = activeOp.accentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            val topMph = activeBike.baseTopSpeed + state.engineLevel * 8.5f + activeOp.speedBonusMph
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xCC0A0F18),
                                border = BorderStroke(0.9.dp, activeBike.accentColor.copy(alpha = 0.55f))
                            ) {
                                Text(
                                    "${activeTrack.displaySpeed(topMph)} ${activeTrack.speedUnitLabel}",
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontSize = 13.sp),
                                    color = activeBike.accentColor,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                                )
                            }
                        }

                        BikeAndOperator3DShowcase(
                            operator = activeOp,
                            bike = activeBike,
                            armorBonus = activeOp.armorBonus + state.armorLevel * 22,
                            speedBonus = activeOp.speedBonusMph + state.engineLevel * 8.5f,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                // 3D Tactical Operators Roster
                Text("3D OPERATORS", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp), color = TextSecondary)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RashCatalog.operators, key = { it.id }) { op ->
                        val owned = op.id in state.ownedOperatorIds
                        val equipped = state.selectedOperatorId == op.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (equipped) op.suitColor.copy(alpha = 0.45f) else Color(0xCC131720),
                            border = BorderStroke(
                                if (equipped) 1.6.dp else 1.dp,
                                if (equipped) op.accentColor else Color(0xFF28303E)
                            ),
                            modifier = Modifier
                                .width(136.dp)
                                .height(82.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectOrBuyOperator(op.id) }
                                .testTag("garage_operator_${op.id}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = op.callsign,
                                        style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontSize = 12.sp),
                                        color = if (equipped) op.accentColor else TextPrimary,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (equipped) "ON" else if (owned) "USE" else "$${op.price}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                        color = if (equipped) op.accentColor else if (owned) TextSecondary else Color(0xFF62F5A8)
                                    )
                                }
                                Text(
                                    text = op.codename,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                                    color = TextSecondary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = op.perkSummary,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp, fontWeight = FontWeight.SemiBold),
                                    color = op.accentColor.copy(alpha = 0.92f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Diverse Vehicle Garage (10 vehicles across 8 distinct shapes, sizes & physics classes!)
                Text("VEHICLES (${RashCatalog.bikes.size} CLASSES)", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp), color = TextSecondary)
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RashCatalog.bikes, key = { it.id }) { bike ->
                        val owned = bike.id in state.ownedBikeIds
                        val equipped = state.playerBikeId == bike.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (equipped) bike.primaryColor.copy(alpha = 0.28f) else Color(0xCC131720),
                            border = BorderStroke(if (equipped) 1.6.dp else 1.dp, if (equipped) bike.accentColor else Color(0xFF28303E)),
                            modifier = Modifier
                                .width(126.dp)
                                .height(98.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectOrBuyBike(bike.id) }
                                .testTag("garage_bike_${bike.id}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 8.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        bike.vehicleClass.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp),
                                        color = bike.vehicleClass.badgeColor
                                    )
                                    Text(
                                        "${bike.massKg.toInt()}KG",
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = TextSecondary
                                    )
                                }
                                VehicleSilhouetteIcon(
                                    vehicleClass = bike.vehicleClass,
                                    color = if (equipped) bike.accentColor else bike.primaryColor,
                                    modifier = Modifier.fillMaxWidth().height(26.dp)
                                )
                                Text(
                                    bike.name,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontSize = 10.sp),
                                    color = TextPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    if (equipped) "EQUIPPED" else if (owned) "SELECT" else "$${bike.price}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontFamily = DisplayFontFamily),
                                    color = if (equipped) bike.accentColor else if (owned) TextSecondary else Color(0xFF62F5A8)
                                )
                            }
                        }
                    }
                }

                // Weapon Selector Row
                Text("COMBAT WEAPON", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp), color = TextSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RashWeapon.entries.forEach { weapon ->
                        val owned = weapon in state.ownedWeapons
                        val equipped = state.equippedWeapon == weapon
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (equipped) weapon.accent.copy(alpha = 0.22f) else Color(0xCC131720),
                            border = BorderStroke(if (equipped) 1.5.dp else 1.dp, if (equipped) weapon.accent else Color(0xFF28303E)),
                            modifier = Modifier
                                .weight(1f)
                                .height(74.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectOrBuyWeapon(weapon) }
                                .testTag("garage_weapon_${weapon.name.lowercase()}")
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize().padding(horizontal = 6.dp, vertical = 7.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    weapon.displayName,
                                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontSize = 12.sp),
                                    color = if (equipped) weapon.accent else TextPrimary
                                )
                                Text(
                                    "DMG ${weapon.damage} • ${(weapon.reach * 100).toInt()}%",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.4.sp),
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                                Text(
                                    if (equipped) "EQUIPPED" else if (owned) "SELECT" else "$${weapon.price}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 9.5.sp),
                                    color = if (equipped) weapon.accent else if (owned) TextSecondary else Color(0xFF62F5A8)
                                )
                            }
                        }
                    }
                }

                // Instant Tuning Upgrades
                Text("TUNING UPGRADES", style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.6.sp), color = TextSecondary)
                UpgradeRow("ENGINE", "Top speed & accel", state.engineLevel, Color(0xFFFF8F2B), state.cash) { onUpgrade("engine") }
                UpgradeRow("ARMOR", "Bike crash integrity", state.armorLevel, Color(0xFF62E6FF), state.cash) { onUpgrade("armor") }
                UpgradeRow("NITRO", "Burner capacity", state.nitroLevel, Color(0xFF62F5A8), state.cash) { onUpgrade("nitro") }
                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}

@Composable
private fun UpgradeRow(
    title: String,
    subtitle: String,
    level: Int,
    accent: Color,
    cash: Int,
    onUpgrade: () -> Unit
) {
    val cost = RashCatalog.upgradeCost(level)
    val maxed = level >= RashCatalog.MAX_UPGRADE_LEVEL
    val canBuy = !maxed && cash >= cost

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xD8121721),
        border = BorderStroke(
            width = if (maxed || canBuy) 1.1.dp else 1.dp,
            color = when {
                maxed -> accent.copy(alpha = 0.45f)
                canBuy -> accent.copy(alpha = 0.55f)
                else -> Color(0xFF28303E)
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp), modifier = Modifier.weight(1f)) {
                Text(
                    "$title  •  STAGE $level/${RashCatalog.MAX_UPGRADE_LEVEL}",
                    style = MaterialTheme.typography.titleMedium.copy(fontFamily = DisplayFontFamily, fontSize = 14.5.sp),
                    color = TextPrimary
                )
                Text(subtitle, style = MaterialTheme.typography.labelSmall.copy(fontFamily = BodyFontFamily), color = TextSecondary)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (p in 0 until RashCatalog.MAX_UPGRADE_LEVEL) {
                        Box(
                            modifier = Modifier
                                .width(22.dp)
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp))
                                .background(
                                    if (p < level) Brush.horizontalGradient(listOf(accent.copy(alpha = 0.72f), accent))
                                    else Brush.horizontalGradient(listOf(Color(0xFF252D3B), Color(0xFF252D3B)))
                                )
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = onUpgrade,
                enabled = canBuy,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (maxed) Color(0xFF1F2733) else accent,
                    disabledContainerColor = if (maxed) accent.copy(alpha = 0.16f) else Color(0xFF1E2532),
                    contentColor = Color(0xFF121417),
                    disabledContentColor = if (maxed) accent else TextSecondary
                ),
                border = if (maxed) BorderStroke(1.dp, accent.copy(alpha = 0.55f)) else null,
                modifier = Modifier.height(48.dp).testTag("upgrade_${title.lowercase()}")
            ) {
                Text(
                    text = if (maxed) "MAXED" else "$$cost",
                    style = MaterialTheme.typography.labelLarge.copy(fontFamily = DisplayFontFamily, fontWeight = FontWeight.Bold)
                )
            }
        }
    }
}

@Composable
private fun BikeAndOperator3DShowcase(
    operator: RashOperatorSpec,
    bike: RashBikeSpec,
    armorBonus: Int,
    speedBonus: Float,
    modifier: Modifier = Modifier
) {
    val speedFrac = ((bike.baseTopSpeed + speedBonus - 120f) / 140f).coerceIn(0.25f, 1f)
    val accelFrac = ((bike.baseAccel - 30f) / 60f).coerceIn(0.25f, 1f)
    val handleFrac = ((bike.baseHandling - 0.85f) / 0.55f).coerceIn(0.25f, 1f)
    val armorFrac = ((bike.baseArmor + armorBonus - 60f) / 160f).coerceIn(0.25f, 1f)

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = Color(0xFF0A0D13),
            border = BorderStroke(1.dp, operator.accentColor.copy(alpha = 0.4f)),
            modifier = Modifier.weight(1.25f).height(152.dp)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                RashLobbyStage3D(
                    operatorId = operator.id,
                    bikeId = bike.id,
                    modifier = Modifier.fillMaxSize().testTag("garage_3d_stage")
                )
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xB80A0D13),
                    border = BorderStroke(1.dp, Color(0xFF283242)),
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = Color(0xFFFFCF6E),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            text = "360°",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp),
                            color = TextPrimary
                        )
                    }
                }
            }
        }

        Column(
            modifier = Modifier.weight(0.75f),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = "${bike.vehicleClass.shortLabel} • ${bike.massKg.toInt()}KG • RAM ${(bike.ramPower * 100).toInt()}%",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp),
                color = bike.vehicleClass.badgeColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            BikeSpecBar("SPEED", speedFrac, bike.accentColor)
            BikeSpecBar("ACCEL", accelFrac, Color(0xFFFF8F2B))
            BikeSpecBar("GRIP", handleFrac, Color(0xFF62E6FF))
            BikeSpecBar("DIRT", ((bike.offRoadMult - 0.7f) / 1.0f).coerceIn(0.18f, 1f), Color(0xFFE9C46A))
            BikeSpecBar("ARMOR", armorFrac, Color(0xFF62F5A8))
        }
    }
}

@Composable
private fun VehicleSilhouetteIcon(
    vehicleClass: com.example.rash.VehicleClass,
    color: Color,
    modifier: Modifier = Modifier
) {
    androidx.compose.foundation.Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val cy = h * 0.72f
        val bodyBrush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.72f), Color(0xFF141820)))

        fun drawWheel(cx: Float, wheelY: Float, r: Float) {
            drawCircle(Color(0xFF0A0D12), r, androidx.compose.ui.geometry.Offset(cx, wheelY))
            drawCircle(Color(0xFF3A4454), r * 0.62f, androidx.compose.ui.geometry.Offset(cx, wheelY))
            drawCircle(Color(0xFF9FB0C4), r * 0.42f, androidx.compose.ui.geometry.Offset(cx, wheelY), style = androidx.compose.ui.graphics.drawscope.Stroke(width = (r * 0.14f).coerceAtLeast(1f)))
            drawCircle(color, r * 0.18f, androidx.compose.ui.geometry.Offset(cx, wheelY))
        }

        // Asphalt ground drop shadow
        drawOval(Color(0x66000000), androidx.compose.ui.geometry.Offset(w * 0.10f, h * 0.84f), androidx.compose.ui.geometry.Size(w * 0.80f, h * 0.14f))

        when (vehicleClass) {
            com.example.rash.VehicleClass.QUAD_ATV -> {
                // Tubular bull-bar + sculpted quad fenders + luggage rack
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.16f, h * 0.56f)
                    lineTo(w * 0.28f, h * 0.28f)
                    lineTo(w * 0.52f, h * 0.28f)
                    lineTo(w * 0.66f, h * 0.20f)
                    lineTo(w * 0.82f, h * 0.36f)
                    lineTo(w * 0.80f, h * 0.58f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawLine(Color(0xFF8C9BAE), androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.18f), androidx.compose.ui.geometry.Offset(w * 0.62f, h * 0.30f), strokeWidth = 2.5f)
                drawWheel(w * 0.24f, cy, h * 0.24f)
                drawWheel(w * 0.76f, cy, h * 0.24f)
            }
            com.example.rash.VehicleClass.TRIKE -> {
                // Wide dual-rear delta cruiser body + raked front fork
                drawLine(Color(0xFFBAC6D6), androidx.compose.ui.geometry.Offset(w * 0.60f, h * 0.22f), androidx.compose.ui.geometry.Offset(w * 0.78f, cy), strokeWidth = 3f)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.14f, h * 0.58f)
                    lineTo(w * 0.24f, h * 0.34f)
                    lineTo(w * 0.62f, h * 0.28f)
                    lineTo(w * 0.72f, h * 0.44f)
                    lineTo(w * 0.42f, h * 0.62f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawWheel(w * 0.21f, cy, h * 0.24f)
                drawWheel(w * 0.37f, cy + h * 0.02f, h * 0.22f)
                drawWheel(w * 0.78f, cy + h * 0.02f, h * 0.20f)
            }
            com.example.rash.VehicleClass.CRUISER -> {
                // Low stretched chopper frame, ape forks, dual chrome exhaust & leather saddlebag
                drawLine(Color(0xFFCBD5E1), androidx.compose.ui.geometry.Offset(w * 0.58f, h * 0.16f), androidx.compose.ui.geometry.Offset(w * 0.78f, cy), strokeWidth = 3f)
                drawLine(Color(0xFFCBD5E1), androidx.compose.ui.geometry.Offset(w * 0.16f, cy), androidx.compose.ui.geometry.Offset(w * 0.52f, h * 0.62f), strokeWidth = 3.2f)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.16f, h * 0.46f)
                    lineTo(w * 0.42f, h * 0.50f)
                    lineTo(w * 0.56f, h * 0.32f)
                    lineTo(w * 0.66f, h * 0.36f)
                    lineTo(w * 0.54f, h * 0.62f)
                    lineTo(w * 0.22f, h * 0.60f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawWheel(w * 0.22f, cy, h * 0.21f)
                drawWheel(w * 0.78f, cy, h * 0.21f)
            }
            com.example.rash.VehicleClass.DIRT_BIKE -> {
                // High-clearance motocross silhouette with ducktail & peaked front fender
                drawLine(Color(0xFFE2E8F0), androidx.compose.ui.geometry.Offset(w * 0.60f, h * 0.18f), androidx.compose.ui.geometry.Offset(w * 0.76f, h * 0.74f), strokeWidth = 2.8f)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.14f, h * 0.34f)
                    lineTo(w * 0.58f, h * 0.26f)
                    lineTo(w * 0.74f, h * 0.42f)
                    lineTo(w * 0.48f, h * 0.54f)
                    lineTo(w * 0.26f, h * 0.46f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawWheel(w * 0.24f, h * 0.74f, h * 0.22f)
                drawWheel(w * 0.76f, h * 0.74f, h * 0.22f)
            }
            com.example.rash.VehicleClass.SUPER_SCOOTER -> {
                // Step-through maxi-scooter fairing, tall windscreen & rear trunk
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.20f, h * 0.62f)
                    lineTo(w * 0.22f, h * 0.36f)
                    lineTo(w * 0.40f, h * 0.48f)
                    lineTo(w * 0.56f, h * 0.48f)
                    lineTo(w * 0.64f, h * 0.22f)
                    lineTo(w * 0.76f, h * 0.58f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawLine(Color(0xFFA7DEFF), androidx.compose.ui.geometry.Offset(w * 0.60f, h * 0.16f), androidx.compose.ui.geometry.Offset(w * 0.66f, h * 0.28f), strokeWidth = 2.5f)
                drawWheel(w * 0.32f, h * 0.76f, h * 0.17f)
                drawWheel(w * 0.68f, h * 0.76f, h * 0.17f)
            }
            com.example.rash.VehicleClass.INTERCEPTOR -> {
                // Bulky police pursuit fairing, smoked shield, panniers & strobe mast
                drawLine(Color(0xFFBAC6D6), androidx.compose.ui.geometry.Offset(w * 0.64f, h * 0.24f), androidx.compose.ui.geometry.Offset(w * 0.78f, cy), strokeWidth = 2.8f)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.16f, h * 0.56f)
                    lineTo(w * 0.22f, h * 0.32f)
                    lineTo(w * 0.50f, h * 0.34f)
                    lineTo(w * 0.64f, h * 0.22f)
                    lineTo(w * 0.80f, h * 0.42f)
                    lineTo(w * 0.62f, h * 0.62f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawCircle(Color(0xFFFF3852), h * 0.08f, androidx.compose.ui.geometry.Offset(w * 0.24f, h * 0.22f))
                drawCircle(Color(0xFF38BDF8), h * 0.08f, androidx.compose.ui.geometry.Offset(w * 0.34f, h * 0.22f))
                drawWheel(w * 0.24f, cy, h * 0.21f)
                drawWheel(w * 0.78f, cy, h * 0.21f)
            }
            else -> {
                // Aero MotoGP Sportbike wedge, smoked bubble screen & upswept exhaust
                drawLine(Color(0xFF94A3B8), androidx.compose.ui.geometry.Offset(w * 0.62f, h * 0.24f), androidx.compose.ui.geometry.Offset(w * 0.76f, cy), strokeWidth = 2.6f)
                drawLine(Color(0xFFCBD5E1), androidx.compose.ui.geometry.Offset(w * 0.18f, h * 0.48f), androidx.compose.ui.geometry.Offset(w * 0.42f, h * 0.62f), strokeWidth = 2.8f)
                val p = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.16f, h * 0.36f)
                    lineTo(w * 0.44f, h * 0.42f)
                    lineTo(w * 0.62f, h * 0.24f)
                    lineTo(w * 0.82f, h * 0.42f)
                    lineTo(w * 0.64f, h * 0.62f)
                    lineTo(w * 0.34f, h * 0.56f)
                    close()
                }
                drawPath(p, bodyBrush)
                drawLine(Color(0xFFA7DEFF), androidx.compose.ui.geometry.Offset(w * 0.58f, h * 0.20f), androidx.compose.ui.geometry.Offset(w * 0.68f, h * 0.28f), strokeWidth = 2.2f)
                drawWheel(w * 0.24f, cy, h * 0.21f)
                drawWheel(w * 0.76f, cy, h * 0.21f)
            }
        }
    }
}

@Composable
private fun BikeSpecBar(label: String, value: Float, color: Color) {
    val clamped = value.coerceIn(0.05f, 1f)
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, letterSpacing = 0.9.sp),
                color = TextSecondary
            )
            Text(
                text = "${(clamped * 100f).toInt()}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = DisplayFontFamily, fontSize = 8.sp),
                color = color.copy(alpha = 0.92f)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(Color(0xFF222A38))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(clamped)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Brush.horizontalGradient(listOf(color.copy(alpha = 0.65f), color)))
            )
        }
    }
}
