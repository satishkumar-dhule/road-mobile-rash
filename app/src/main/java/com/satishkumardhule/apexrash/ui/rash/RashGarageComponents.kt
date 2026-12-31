package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.PanTool
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashOperatorSpec
import com.satishkumardhule.apexrash.rash.RashWeapon
import com.satishkumardhule.apexrash.rash.VehicleClass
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
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceHighlight
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary
import java.text.NumberFormat

@Composable
internal fun CompactUpgradeCard(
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
        shape = CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp),
        color = if (selected) RashSurfaceHighlight else RashSurfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = when {
                selected -> accent
                maxed -> accent.copy(alpha = 0.45f)
                else -> RashBorder
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clip(CutCornerShape(topEnd = 12.dp, bottomStart = 12.dp))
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
                    .clip(CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp))
                    .background(accent.copy(alpha = 0.14f))
                    .border(1.dp, accent.copy(alpha = 0.38f), CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp)),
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
                                .height(4.dp)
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
                shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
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
internal fun CompactUpgradeGridCard(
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
    onUpgrade: () -> Unit,
    modifier: Modifier = Modifier
) {
    val maxed = level >= RashCatalog.MAX_UPGRADE_LEVEL
    val canBuy = !maxed && cash >= cost
    val shortfall = (cost - cash).coerceAtLeast(0)
    val shape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }

    Surface(
        shape = shape,
        color = if (selected) RashSurfaceHighlight else RashSurfaceElevated,
        border = BorderStroke(
            width = if (selected) 1.4.dp else 1.dp,
            color = when {
                selected -> accent
                maxed -> accent.copy(alpha = 0.48f)
                else -> RashBorder
            }
        ),
        modifier = modifier
            .clip(shape)
            .clickable(onClick = onPreview)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp, vertical = 6.dp),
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
                    Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(15.dp))
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 11.5.sp,
                            letterSpacing = 0.6.sp
                        ),
                        color = TextPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = "$level/${RashCatalog.MAX_UPGRADE_LEVEL}",
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 10.sp),
                    color = accent,
                    maxLines = 1
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                for (p in 0 until RashCatalog.MAX_UPGRADE_LEVEL) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.5.dp)
                            .background(if (p < level) accent else RashSurface)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = deltaBadge,
                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(fontSize = 9.5.sp),
                    color = if (maxed) RashGold else RashGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f).padding(end = 4.dp)
                )
                Button(
                    onClick = onUpgrade,
                    enabled = canBuy,
                    shape = CutCornerShape(topEnd = 6.dp, bottomStart = 6.dp),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (maxed) RashSurfaceHighlight else accent,
                        disabledContainerColor = if (maxed) RashGreenSurface else RashDangerSurface,
                        contentColor = RashNitroInk,
                        disabledContentColor = if (maxed) RashGreen else RashCrimsonSoft
                    ),
                    border = when {
                        maxed -> BorderStroke(0.9.dp, RashGreen.copy(alpha = 0.55f))
                        !canBuy -> BorderStroke(0.9.dp, RashCrimson.copy(alpha = 0.45f))
                        else -> null
                    },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("upgrade_$statKey")
                ) {
                    Text(
                        text = when {
                            maxed -> "MAX"
                            canBuy -> "$${fmt.format(cost)}"
                            else -> "-$${fmt.format(shortfall)}"
                        },
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@Composable
internal fun BikeAndOperatorStudioShowcase(
    operator: RashOperatorSpec,
    bike: RashBikeSpec,
    weapon: RashWeapon,
    armorBonus: Int,
    speedBonus: Float,
    modifier: Modifier = Modifier,
    accelBonus: Float = 0f,
    gripBonus: Float = 0f,
    handlingBonus: Float = 0f,
    brakesBonus: Float = 0f,
    nitroBonus: Float = 0f,
    speedDelta: Float = 0f,
    accelDelta: Float = 0f,
    gripDelta: Float = 0f,
    handlingDelta: Float = 0f,
    brakesDelta: Float = 0f,
    armorDelta: Int = 0,
    nitroDelta: Float = 0f,
    isCompact: Boolean = false,
    isNarrow: Boolean = false,
    showOperatorTag: Boolean = false,
    onOperatorClick: () -> Unit = {},
    onRevClick: () -> Unit = {},
    speedUnitLabel: String = "MPH",
    displaySpeedFn: (Float) -> Int = { it.toInt() },
    calmMode: Boolean = false,
    useTwoRowSpecBars: Boolean = false,
    stageHeightOverride: Dp? = null,
    stageUsesWeight: Boolean = false
) {
    val curSpeedVal = bike.baseTopSpeed + speedBonus
    val curAccelVal = bike.baseAccel + accelBonus
    val curGripVal = bike.baseGrip + gripBonus
    val curHandlingVal = bike.baseHandling + handlingBonus
    val curBrakeVal = bike.brakeMult + brakesBonus
    val curArmorVal = bike.baseArmor + armorBonus
    val curNitroVal = bike.baseNitro + nitroBonus

    val speedFrac = ((curSpeedVal - 95f) / 195f).coerceIn(0.14f, 1f)
    val speedNextFrac = ((curSpeedVal + speedDelta - 95f) / 195f).coerceIn(0.14f, 1f)
    val accelFrac = ((curAccelVal - 30f) / 110f).coerceIn(0.18f, 1f)
    val accelNextFrac = ((curAccelVal + accelDelta - 30f) / 110f).coerceIn(0.18f, 1f)
    val gripFrac = ((curGripVal - 0.7f) / 1.15f).coerceIn(0.18f, 1f)
    val gripNextFrac = ((curGripVal + gripDelta - 0.7f) / 1.15f).coerceIn(0.18f, 1f)
    val handlingFrac = ((curHandlingVal - 0.7f) / 1.15f).coerceIn(0.18f, 1f)
    val handlingNextFrac = ((curHandlingVal + handlingDelta - 0.7f) / 1.15f).coerceIn(0.18f, 1f)
    val brakeFrac = ((curBrakeVal - 0.7f) / 1.3f).coerceIn(0.18f, 1f)
    val brakeNextFrac = ((curBrakeVal + brakesDelta - 0.7f) / 1.3f).coerceIn(0.18f, 1f)
    val armorFrac = ((curArmorVal - 50f) / 310f).coerceIn(0.18f, 1f)
    val armorNextFrac = ((curArmorVal + armorDelta - 50f) / 310f).coerceIn(0.18f, 1f)
    val nitroFrac = ((curNitroVal - 0.8f) / 1.5f).coerceIn(0.18f, 1f)
    val nitroNextFrac = ((curNitroVal + nitroDelta - 0.8f) / 1.5f).coerceIn(0.18f, 1f)

    val stageBg = remember {
        Brush.verticalGradient(
            0f to RashVoid,
            0.65f to RashSurfaceElevated,
            1f to RashVoid
        )
    }
    val stageHeight = stageHeightOverride ?: if (isCompact) 110.dp else 174.dp

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(if (isCompact) 6.dp else 8.dp)
    ) {
        var tiltX by remember(bike.id, operator.id) { mutableFloatStateOf(0f) }
        var tiltY by remember(bike.id, operator.id) { mutableFloatStateOf(0f) }
        val smoothTiltX by animateFloatAsState(
            targetValue = tiltX,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "garageTiltX"
        )
        val smoothTiltY by animateFloatAsState(
            targetValue = tiltY,
            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
            label = "garageTiltY"
        )

        Surface(
            shape = CutCornerShape(topEnd = 14.dp, bottomStart = 14.dp),
            color = RashVoid,
            border = BorderStroke(1.dp, RashBorder),
            modifier = Modifier
                .fillMaxWidth()
                .let { if (stageUsesWeight) it.weight(1f) else it.height(stageHeight) }
                .pointerInput(bike.id, operator.id) {
                    detectDragGestures(
                        onDragEnd = { tiltX = 0f; tiltY = 0f },
                        onDragCancel = { tiltX = 0f; tiltY = 0f }
                    ) { change, dragAmount ->
                        change.consume()
                        tiltY = (tiltY + dragAmount.x * 0.14f).coerceIn(-12f, 12f)
                        tiltX = (tiltX - dragAmount.y * 0.10f).coerceIn(-8f, 8f)
                    }
                }
                .testTag("garage_3d_stage")
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(stageBg)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_hero_garage),
                    contentDescription = "Crimson sports sedan inside concrete tuning garage",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = 1.08f
                            scaleY = 1.08f
                            rotationY = smoothTiltY
                            rotationX = smoothTiltX
                            translationX = smoothTiltY * 1.4f
                            translationY = -smoothTiltX * 1.0f
                            cameraDistance = 14f * density
                        }
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                0f to Color(0x44080907),
                                0.55f to RashAmber.copy(alpha = 0.08f),
                                1f to Color(0xCC080907)
                            )
                        )
                )

                GaragePhotoFxOverlay(
                    accent = bike.accentColor,
                    calmMode = calmMode,
                    modifier = Modifier.fillMaxSize()
                )

                // Clean open showroom chassis silhouette with subtle accent floor glow
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .graphicsLayer {
                            rotationY = smoothTiltY * 0.7f
                            rotationX = smoothTiltX * 0.5f
                            translationX = smoothTiltY * 0.8f
                            cameraDistance = 12f * density
                        }
                ) {
                    VehicleSilhouetteIcon(
                        vehicleClass = bike.vehicleClass,
                        color = bike.primaryColor,
                        hasWing = bike.hasWing,
                        isPoliceLivery = bike.isPoliceLivery,
                        isTaxiLivery = bike.isTaxiLivery,
                        modifier = Modifier
                            .width(if (isCompact) 118.dp else 156.dp)
                            .height(if (isCompact) 40.dp else 54.dp)
                    )
                    Box(
                        modifier = Modifier
                            .width(if (isCompact) 108.dp else 144.dp)
                            .height(2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(
                                        Color.Transparent,
                                        bike.accentColor.copy(alpha = 0.85f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .clip(CutCornerShape(topEnd = 5.dp, bottomStart = 5.dp))
                            .background(RashVoid.copy(alpha = 0.72f))
                            .padding(horizontal = 7.dp, vertical = 1.dp)
                    ) {
                        Text(
                            text = bike.vehicleClass.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = if (isCompact) 9.sp else 10.sp,
                                letterSpacing = 1.4.sp
                            ),
                            color = bike.vehicleClass.badgeColor,
                            maxLines = 1
                        )
                        if (bike.hasWing) {
                            Text(
                                text = "GT WING",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 9.5.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                color = RashAmber,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOperatorClick,
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = RashAmber,
                    border = BorderStroke(1.2.dp, RashVoid),
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .minimumInteractiveComponentSize()
                        .padding(6.dp)
                        .let { if (showOperatorTag) it.testTag("garage_operator_${operator.id}") else it }
                ) {
                    Text(
                        text = operator.callsign,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            letterSpacing = 1.sp
                        ),
                        color = RashVoid,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }

                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = RashVoid.copy(alpha = 0.88f),
                    border = BorderStroke(1.dp, RashBorder),
                    modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Drag to tilt",
                        tint = TextSecondary,
                        modifier = Modifier.padding(5.dp).size(13.dp)
                    )
                }

                Surface(
                    shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                    color = RashVoid.copy(alpha = 0.92f),
                    border = BorderStroke(1.2.dp, bike.accentColor.copy(alpha = 0.78f)),
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(start = 6.dp, bottom = 6.dp, end = 72.dp)
                        .testTag("garage_engine_spec_badge")
                ) {
                    Text(
                        text = bike.engine.formatSpecBadge(compact = isNarrow),
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = if (isNarrow) 9.5.sp else 10.sp,
                            letterSpacing = 0.4.sp
                        ),
                        color = bike.accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }

                Box(
                    contentAlignment = Alignment.BottomEnd,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .heightIn(min = 48.dp)
                        .widthIn(min = 48.dp)
                        .clickable(onClick = onRevClick)
                        .padding(6.dp)
                        .testTag("garage_rev_button")
                ) {
                    Surface(
                        shape = CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp),
                        color = RashAmber,
                        border = BorderStroke(1.2.dp, RashVoid)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        ) {
                            val soundActionLabel = when {
                                bike.engine.config.isElectric -> "WHIR"
                                bike.vehicleClass == VehicleClass.TRUCK || bike.vehicleClass == VehicleClass.MUSCLE -> "ROAR"
                                else -> "REV"
                            }
                            val soundActionCd = when {
                                bike.engine.config.isElectric -> "Preview electric motor sound"
                                bike.vehicleClass == VehicleClass.TRUCK -> "Preview diesel truck roar"
                                bike.vehicleClass == VehicleClass.MUSCLE -> "Preview V8 muscle roar"
                                else -> "Rev engine sound preview"
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.VolumeUp,
                                contentDescription = soundActionCd,
                                tint = RashVoid,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = soundActionLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontSize = 10.sp,
                                    letterSpacing = 0.8.sp
                                ),
                                color = RashVoid,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        val curSpdDisp = displaySpeedFn(curSpeedVal)
        val nextSpdDisp = displaySpeedFn(curSpeedVal + speedDelta)
        val curAccDisp = curAccelVal.toInt()
        val nextAccDisp = (curAccelVal + accelDelta).toInt()
        val curGripDisp = (curGripVal * 100f).toInt()
        val nextGripDisp = ((curGripVal + gripDelta) * 100f).toInt()
        val curHndDisp = (curHandlingVal * 100f).toInt()
        val nextHndDisp = ((curHandlingVal + handlingDelta) * 100f).toInt()
        val curBrkDisp = (curBrakeVal * 100f).toInt()
        val nextBrkDisp = ((curBrakeVal + brakesDelta) * 100f).toInt()
        val nextArmorVal = curArmorVal + armorDelta
        val curNitroDisp = (curNitroVal * 100f).toInt()
        val nextNitroDisp = ((curNitroVal + nitroDelta) * 100f).toInt()

        if (useTwoRowSpecBars) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BikeSpecBar(
                        label = "SPD",
                        valueText = curSpdDisp.toString(),
                        deltaText = if (nextSpdDisp != curSpdDisp) "→$nextSpdDisp" else null,
                        deltaPositive = nextSpdDisp >= curSpdDisp,
                        current = speedFrac,
                        target = speedNextFrac,
                        color = bike.accentColor,
                        icon = Icons.Rounded.Speed,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "ACC",
                        valueText = curAccDisp.toString(),
                        deltaText = if (nextAccDisp != curAccDisp) "→$nextAccDisp" else null,
                        deltaPositive = nextAccDisp >= curAccDisp,
                        current = accelFrac,
                        target = accelNextFrac,
                        color = RashAmber,
                        icon = Icons.Rounded.Whatshot,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "GRP",
                        valueText = curGripDisp.toString(),
                        deltaText = if (nextGripDisp != curGripDisp) "→$nextGripDisp" else null,
                        deltaPositive = nextGripDisp >= curGripDisp,
                        current = gripFrac,
                        target = gripNextFrac,
                        color = RashCyan,
                        icon = Icons.Rounded.DirectionsCar,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "N2O",
                        valueText = "$curNitroDisp",
                        deltaText = if (nextNitroDisp != curNitroDisp) "→$nextNitroDisp" else null,
                        deltaPositive = nextNitroDisp >= curNitroDisp,
                        current = nitroFrac,
                        target = nitroNextFrac,
                        color = RashGreen,
                        icon = Icons.Rounded.Bolt,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BikeSpecBar(
                        label = "HND",
                        valueText = curHndDisp.toString(),
                        deltaText = if (nextHndDisp != curHndDisp) "→$nextHndDisp" else null,
                        deltaPositive = nextHndDisp >= curHndDisp,
                        current = handlingFrac,
                        target = handlingNextFrac,
                        color = RashCyan,
                        icon = Icons.Rounded.Tune,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "BRK",
                        valueText = curBrkDisp.toString(),
                        deltaText = if (nextBrkDisp != curBrkDisp) "→$nextBrkDisp" else null,
                        deltaPositive = nextBrkDisp >= curBrkDisp,
                        current = brakeFrac,
                        target = brakeNextFrac,
                        color = RashGreen,
                        icon = Icons.Rounded.PanTool,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "ARM",
                        valueText = curArmorVal.toString(),
                        deltaText = if (nextArmorVal != curArmorVal) "→$nextArmorVal" else null,
                        deltaPositive = nextArmorVal >= curArmorVal,
                        current = armorFrac,
                        target = armorNextFrac,
                        color = RashGold,
                        icon = Icons.Rounded.Shield,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else if (isCompact) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(RashSurface.copy(alpha = 0.92f), CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp))
                    .border(1.dp, RashBorder, CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                InlineCompactStat("SPD", "$curSpdDisp", bike.accentColor, nextSpdDisp - curSpdDisp)
                InlineCompactStat("ACC", "$curAccDisp", RashAmber, nextAccDisp - curAccDisp)
                InlineCompactStat("GRP", "$curGripDisp", RashCyan, nextGripDisp - curGripDisp)
                InlineCompactStat("HND", "$curHndDisp", RashCyan, nextHndDisp - curHndDisp)
                InlineCompactStat("BRK", "$curBrkDisp", RashGreen, nextBrkDisp - curBrkDisp)
                InlineCompactStat("ARM", "$curArmorVal", RashGold, nextArmorVal - curArmorVal)
            }
        } else {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BikeSpecBar(
                        label = "SPD",
                        valueText = curSpdDisp.toString(),
                        deltaText = if (nextSpdDisp != curSpdDisp) "→$nextSpdDisp" else null,
                        deltaPositive = nextSpdDisp >= curSpdDisp,
                        current = speedFrac,
                        target = speedNextFrac,
                        color = bike.accentColor,
                        icon = Icons.Rounded.Speed,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "ACC",
                        valueText = curAccDisp.toString(),
                        deltaText = if (nextAccDisp != curAccDisp) "→$nextAccDisp" else null,
                        deltaPositive = nextAccDisp >= curAccDisp,
                        current = accelFrac,
                        target = accelNextFrac,
                        color = RashAmber,
                        icon = Icons.Rounded.Whatshot,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "GRIP",
                        valueText = curGripDisp.toString(),
                        deltaText = if (nextGripDisp != curGripDisp) "→$nextGripDisp" else null,
                        deltaPositive = nextGripDisp >= curGripDisp,
                        current = gripFrac,
                        target = gripNextFrac,
                        color = RashCyan,
                        icon = Icons.Rounded.DirectionsCar,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    BikeSpecBar(
                        label = "HND",
                        valueText = curHndDisp.toString(),
                        deltaText = if (nextHndDisp != curHndDisp) "→$nextHndDisp" else null,
                        deltaPositive = nextHndDisp >= curHndDisp,
                        current = handlingFrac,
                        target = handlingNextFrac,
                        color = RashCyan,
                        icon = Icons.Rounded.Tune,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "BRK",
                        valueText = curBrkDisp.toString(),
                        deltaText = if (nextBrkDisp != curBrkDisp) "→$nextBrkDisp" else null,
                        deltaPositive = nextBrkDisp >= curBrkDisp,
                        current = brakeFrac,
                        target = brakeNextFrac,
                        color = RashGreen,
                        icon = Icons.Rounded.PanTool,
                        modifier = Modifier.weight(1f)
                    )
                    BikeSpecBar(
                        label = "ARM",
                        valueText = curArmorVal.toString(),
                        deltaText = if (nextArmorVal != curArmorVal) "→$nextArmorVal" else null,
                        deltaPositive = nextArmorVal >= curArmorVal,
                        current = armorFrac,
                        target = armorNextFrac,
                        color = RashGold,
                        icon = Icons.Rounded.Shield,
                        modifier = Modifier.weight(1f)
                    )
                }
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
}

@Composable
private fun InlineCompactStat(
    label: String,
    value: String,
    color: Color,
    delta: Int
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, letterSpacing = 0.2.sp),
            color = TextMuted,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                fontFamily = DisplayFontFamily,
                fontSize = 10.5.sp
            ),
            color = if (delta > 0) RashGreen else if (delta < 0) RashCrimsonSoft else color,
            maxLines = 1
        )
    }
}

@Composable
internal fun VehicleSilhouetteIcon(
    vehicleClass: VehicleClass,
    color: Color,
    modifier: Modifier = Modifier,
    hasWing: Boolean = false,
    isPoliceLivery: Boolean = false,
    isTaxiLivery: Boolean = false
) {
    Spacer(
        modifier = modifier.drawWithCache {
            val w = size.width
            val h = size.height
            val cy = h * 0.72f
            val bodyBrush = Brush.verticalGradient(listOf(color, color.copy(alpha = 0.78f), Color(0xFF141820)))
            val windowColor = Color(0xFF0E1B2B)
            val rimHighlight = Color(0xFFCBD5E1)
            val wheelStroke = Stroke(width = 1.4f)

            val bodyPath = Path()
            val windowPath = Path()
            var wheelRearX = w * 0.25f
            var wheelFrontX = w * 0.76f
            var wheelR = h * 0.21f
            var wheelY = cy

            when (vehicleClass) {
                VehicleClass.HYPERCAR, VehicleClass.SPORTS -> {
                    wheelRearX = w * 0.24f
                    wheelFrontX = w * 0.77f
                    wheelR = h * 0.20f
                    wheelY = h * 0.73f
                    bodyPath.moveTo(w * 0.08f, h * 0.68f)
                    bodyPath.lineTo(w * 0.10f, h * 0.48f)
                    bodyPath.lineTo(w * 0.26f, h * 0.44f)
                    bodyPath.lineTo(w * 0.42f, h * 0.25f)
                    bodyPath.lineTo(w * 0.62f, h * 0.27f)
                    bodyPath.lineTo(w * 0.78f, h * 0.45f)
                    bodyPath.lineTo(w * 0.93f, h * 0.54f)
                    bodyPath.lineTo(w * 0.92f, h * 0.70f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.36f, h * 0.43f)
                    windowPath.lineTo(w * 0.45f, h * 0.29f)
                    windowPath.lineTo(w * 0.60f, h * 0.31f)
                    windowPath.lineTo(w * 0.72f, h * 0.44f)
                    windowPath.close()
                }
                VehicleClass.MUSCLE -> {
                    wheelRearX = w * 0.25f
                    wheelFrontX = w * 0.76f
                    wheelR = h * 0.21f
                    wheelY = h * 0.72f
                    bodyPath.moveTo(w * 0.08f, h * 0.68f)
                    bodyPath.lineTo(w * 0.09f, h * 0.44f)
                    bodyPath.lineTo(w * 0.22f, h * 0.40f)
                    bodyPath.lineTo(w * 0.37f, h * 0.24f)
                    bodyPath.lineTo(w * 0.55f, h * 0.24f)
                    bodyPath.lineTo(w * 0.65f, h * 0.39f)
                    bodyPath.lineTo(w * 0.92f, h * 0.41f)
                    bodyPath.lineTo(w * 0.93f, h * 0.68f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.28f, h * 0.39f)
                    windowPath.lineTo(w * 0.39f, h * 0.28f)
                    windowPath.lineTo(w * 0.54f, h * 0.28f)
                    windowPath.lineTo(w * 0.61f, h * 0.39f)
                    windowPath.close()
                }
                VehicleClass.COUPE -> {
                    wheelRearX = w * 0.25f
                    wheelFrontX = w * 0.76f
                    wheelR = h * 0.20f
                    wheelY = h * 0.72f
                    bodyPath.moveTo(w * 0.10f, h * 0.68f)
                    bodyPath.lineTo(w * 0.12f, h * 0.44f)
                    bodyPath.lineTo(w * 0.24f, h * 0.40f)
                    bodyPath.lineTo(w * 0.38f, h * 0.23f)
                    bodyPath.lineTo(w * 0.59f, h * 0.24f)
                    bodyPath.lineTo(w * 0.72f, h * 0.42f)
                    bodyPath.lineTo(w * 0.90f, h * 0.49f)
                    bodyPath.lineTo(w * 0.90f, h * 0.69f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.30f, h * 0.40f)
                    windowPath.lineTo(w * 0.40f, h * 0.28f)
                    windowPath.lineTo(w * 0.57f, h * 0.28f)
                    windowPath.lineTo(w * 0.68f, h * 0.42f)
                    windowPath.close()
                }
                VehicleClass.SUV -> {
                    wheelRearX = w * 0.24f
                    wheelFrontX = w * 0.76f
                    wheelR = h * 0.23f
                    wheelY = h * 0.71f
                    bodyPath.moveTo(w * 0.10f, h * 0.68f)
                    bodyPath.lineTo(w * 0.11f, h * 0.22f)
                    bodyPath.lineTo(w * 0.58f, h * 0.20f)
                    bodyPath.lineTo(w * 0.69f, h * 0.38f)
                    bodyPath.lineTo(w * 0.91f, h * 0.40f)
                    bodyPath.lineTo(w * 0.91f, h * 0.68f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.16f, h * 0.38f)
                    windowPath.lineTo(w * 0.16f, h * 0.26f)
                    windowPath.lineTo(w * 0.55f, h * 0.25f)
                    windowPath.lineTo(w * 0.64f, h * 0.38f)
                    windowPath.close()
                }
                VehicleClass.PICKUP -> {
                    wheelRearX = w * 0.25f
                    wheelFrontX = w * 0.77f
                    wheelR = h * 0.23f
                    wheelY = h * 0.72f
                    bodyPath.moveTo(w * 0.08f, h * 0.66f)
                    bodyPath.lineTo(w * 0.08f, h * 0.42f)
                    bodyPath.lineTo(w * 0.42f, h * 0.42f)
                    bodyPath.lineTo(w * 0.46f, h * 0.20f)
                    bodyPath.lineTo(w * 0.64f, h * 0.20f)
                    bodyPath.lineTo(w * 0.72f, h * 0.40f)
                    bodyPath.lineTo(w * 0.92f, h * 0.42f)
                    bodyPath.lineTo(w * 0.92f, h * 0.68f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.48f, h * 0.39f)
                    windowPath.lineTo(w * 0.50f, h * 0.24f)
                    windowPath.lineTo(w * 0.62f, h * 0.24f)
                    windowPath.lineTo(w * 0.68f, h * 0.39f)
                    windowPath.close()
                }
                VehicleClass.VAN -> {
                    wheelRearX = w * 0.24f
                    wheelFrontX = w * 0.78f
                    wheelR = h * 0.20f
                    wheelY = h * 0.73f
                    bodyPath.moveTo(w * 0.09f, h * 0.69f)
                    bodyPath.lineTo(w * 0.09f, h * 0.19f)
                    bodyPath.lineTo(w * 0.70f, h * 0.19f)
                    bodyPath.lineTo(w * 0.80f, h * 0.39f)
                    bodyPath.lineTo(w * 0.92f, h * 0.46f)
                    bodyPath.lineTo(w * 0.92f, h * 0.69f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.58f, h * 0.38f)
                    windowPath.lineTo(w * 0.58f, h * 0.24f)
                    windowPath.lineTo(w * 0.68f, h * 0.24f)
                    windowPath.lineTo(w * 0.75f, h * 0.38f)
                    windowPath.close()
                }
                VehicleClass.TRUCK -> {
                    wheelRearX = w * 0.24f
                    wheelFrontX = w * 0.74f
                    wheelR = h * 0.22f
                    wheelY = h * 0.74f
                    bodyPath.moveTo(w * 0.06f, h * 0.66f)
                    bodyPath.lineTo(w * 0.06f, h * 0.15f)
                    bodyPath.lineTo(w * 0.52f, h * 0.15f)
                    bodyPath.lineTo(w * 0.52f, h * 0.36f)
                    bodyPath.lineTo(w * 0.56f, h * 0.18f)
                    bodyPath.lineTo(w * 0.73f, h * 0.18f)
                    bodyPath.lineTo(w * 0.80f, h * 0.38f)
                    bodyPath.lineTo(w * 0.92f, h * 0.42f)
                    bodyPath.lineTo(w * 0.92f, h * 0.66f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.58f, h * 0.36f)
                    windowPath.lineTo(w * 0.59f, h * 0.22f)
                    windowPath.lineTo(w * 0.71f, h * 0.22f)
                    windowPath.lineTo(w * 0.76f, h * 0.36f)
                    windowPath.close()
                }
                else -> {
                    // SEDAN / TAXI / INTERCEPTOR
                    wheelRearX = w * 0.25f
                    wheelFrontX = w * 0.76f
                    wheelR = h * 0.20f
                    wheelY = h * 0.72f
                    bodyPath.moveTo(w * 0.09f, h * 0.68f)
                    bodyPath.lineTo(w * 0.10f, h * 0.44f)
                    bodyPath.lineTo(w * 0.26f, h * 0.40f)
                    bodyPath.lineTo(w * 0.38f, h * 0.22f)
                    bodyPath.lineTo(w * 0.62f, h * 0.22f)
                    bodyPath.lineTo(w * 0.73f, h * 0.40f)
                    bodyPath.lineTo(w * 0.91f, h * 0.44f)
                    bodyPath.lineTo(w * 0.91f, h * 0.68f)
                    bodyPath.close()

                    windowPath.moveTo(w * 0.31f, h * 0.39f)
                    windowPath.lineTo(w * 0.40f, h * 0.26f)
                    windowPath.lineTo(w * 0.60f, h * 0.26f)
                    windowPath.lineTo(w * 0.69f, h * 0.39f)
                    windowPath.close()
                }
            }

            onDrawBehind {
                fun drawWheel(cx: Float, wy: Float, r: Float) {
                    val center = Offset(cx, wy)
                    drawCircle(Color(0xFF0A0D12), r, center)
                    drawCircle(Color(0xFF3A4454), r * 0.62f, center)
                    drawCircle(Color(0xFF9FB0C4), r * 0.42f, center, style = wheelStroke)
                    drawCircle(color, r * 0.18f, center)
                }

                // Contact shadow beneath chassis
                drawOval(Color(0x70000000), Offset(w * 0.07f, h * 0.84f), Size(w * 0.86f, h * 0.14f))

                // Optional GT Wing on sports / hypercars / tuned coupes
                if (hasWing || vehicleClass == VehicleClass.HYPERCAR) {
                    drawLine(
                        color = Color(0xFF1E293B),
                        start = Offset(w * 0.14f, h * 0.44f),
                        end = Offset(w * 0.11f, h * 0.24f),
                        strokeWidth = 2.6f
                    )
                    drawLine(
                        color = Color(0xFF94A3B8),
                        start = Offset(w * 0.05f, h * 0.23f),
                        end = Offset(w * 0.20f, h * 0.25f),
                        strokeWidth = 3.0f
                    )
                }

                // Optional exhaust stack on heavy rigs
                if (vehicleClass == VehicleClass.TRUCK) {
                    drawLine(
                        color = rimHighlight,
                        start = Offset(w * 0.54f, h * 0.36f),
                        end = Offset(w * 0.54f, h * 0.10f),
                        strokeWidth = 2.6f
                    )
                }

                // Sculpted car body + gloss top bevel + greenhouse window
                drawPath(bodyPath, bodyBrush)
                drawPath(bodyPath, rimHighlight.copy(alpha = 0.25f), style = Stroke(width = 1.0f))
                drawPath(windowPath, windowColor)

                // Police interceptor lightbar & push bumper
                if (isPoliceLivery || vehicleClass == VehicleClass.INTERCEPTOR) {
                    drawRect(
                        color = Color(0xFFFF3852),
                        topLeft = Offset(w * 0.44f, h * 0.13f),
                        size = Size(w * 0.06f, h * 0.09f)
                    )
                    drawRect(
                        color = Color(0xFF38BDF8),
                        topLeft = Offset(w * 0.50f, h * 0.13f),
                        size = Size(w * 0.06f, h * 0.09f)
                    )
                    drawLine(
                        color = Color(0xFF64748B),
                        start = Offset(w * 0.93f, h * 0.44f),
                        end = Offset(w * 0.94f, h * 0.67f),
                        strokeWidth = 3.0f
                    )
                }

                // Taxi roof medallion
                if (isTaxiLivery || vehicleClass == VehicleClass.TAXI) {
                    drawRect(
                        color = Color(0xFFFDE047),
                        topLeft = Offset(w * 0.44f, h * 0.13f),
                        size = Size(w * 0.12f, h * 0.09f)
                    )
                }

                // Headlight & tail light glow dots
                drawCircle(Color(0xFFFFF4C2), (h * 0.055f).coerceAtLeast(1.8f), Offset(w * 0.90f, h * 0.54f))
                drawCircle(RashCrimson, (h * 0.05f).coerceAtLeast(1.6f), Offset(w * 0.10f, h * 0.52f))

                // Wheels
                drawWheel(wheelRearX, wheelY, wheelR)
                drawWheel(wheelFrontX, wheelY, wheelR)
            }
        }
    )
}

@Composable
internal fun BikeSpecBar(
    label: String,
    valueText: String,
    deltaText: String?,
    deltaPositive: Boolean,
    current: Float,
    target: Float,
    color: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    val curClamped = current.coerceIn(0.06f, 1f)
    val tgtClamped = target.coerceIn(0.06f, 1f)
    val baseFill = minOf(curClamped, tgtClamped)
    val previewFill = maxOf(curClamped, tgtClamped)
    val deltaColor = if (deltaPositive) RashGreen else RashCrimsonSoft

    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
                .background(RashSurface)
        ) {
            if (deltaText != null && previewFill > baseFill) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(previewFill)
                        .height(4.dp)
                        .background(deltaColor.copy(alpha = 0.78f))
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth(baseFill)
                    .height(4.dp)
                    .background(color)
            )
        }
    }
}
