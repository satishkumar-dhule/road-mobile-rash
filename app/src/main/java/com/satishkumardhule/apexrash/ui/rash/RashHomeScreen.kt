package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.MusicOff
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.ViewInAr
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material.icons.rounded.Whatshot
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.R
import com.satishkumardhule.apexrash.rash.RashBikeSpec
import com.satishkumardhule.apexrash.rash.RashCatalog
import com.satishkumardhule.apexrash.rash.RashDifficulty
import com.satishkumardhule.apexrash.rash.RashLicenseStatus
import com.satishkumardhule.apexrash.rash.RashUiState
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashViolet
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import java.text.NumberFormat
import java.util.Locale

/**
 * Full-bleed live animated Dusk Highway Title Screen.
 * Zero bulky menu cards, zero scrolling, grounded motorsport presentation.
 */
@Composable
fun RashHomeScreen(
    state: RashUiState,
    onRace: () -> Unit,
    onOpenTracks: () -> Unit,
    onOpenGarage: () -> Unit,
    onOpenProfile: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onOpenControls: () -> Unit = {},
    onToggleMusic: () -> Unit = {},
    onSelectDifficulty: (RashDifficulty) -> Unit = {},
    onOpenStudio3D: () -> Unit = {}
) {
    val fmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val track = remember(state.selectedTrackIndex) {
        RashCatalog.tracks.getOrElse(state.selectedTrackIndex) { RashCatalog.tracks.first() }
    }
    val bike = remember(state.playerBikeId) {
        RashCatalog.bikes.firstOrNull { it.id == state.playerBikeId } ?: RashCatalog.bikes.first()
    }
    val operator = remember(state.selectedOperatorId) {
        RashCatalog.operators.firstOrNull { it.id == state.selectedOperatorId } ?: RashCatalog.operators.first()
    }
    val profile = state.riderProfile
    val isConfiscated = profile.licenseStatus == RashLicenseStatus.CONFISCATED

    val inf = rememberInfiniteTransition(label = "home_stage")
    val gridPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "gridPhase"
    )
    val pulse by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2400, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val idleSway by inf.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "idleSway"
    )

    val bountyFrac = remember(state.dailyBountyDone, state.dailyBountyProgress, state.dailyBountyTarget) {
        when {
            state.dailyBountyDone -> 1f
            state.dailyBountyTarget > 0 -> (state.dailyBountyProgress.toFloat() / state.dailyBountyTarget.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RashVoid)
            .testTag("home_3d_stage")
    ) {
        // 1. FULL-BLEED REALISTIC BLUE-HOUR WET ASPHALT HIGHWAY CANVAS
        val tempPath = remember { Path() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.44f
            val cx = w * 0.5f

            // Realistic dusk/blue-hour sky gradient with subtle warm horizon haze
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color(0xFF0A1018),
                    0.24f to Color(0xFF172436),
                    0.38f to Color(0xFF34485E),
                    0.44f to Color(0xFF6B5C54),
                    0.46f to Color(0xFF9C7654).copy(alpha = 0.65f),
                    1.0f to Color(0xFF0D1014)
                ),
                size = Size(w, h)
            )

            // Soft low atmospheric dusk sun glow behind distant haze (no synth slices)
            val sunR = (w * 0.22f).coerceIn(72f, 165f)
            val sunCy = horizonY - sunR * 0.14f
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(
                        Color(0xFFFFE5C2).copy(alpha = 0.42f),
                        Color(0xFFE09A60).copy(alpha = 0.22f),
                        Color.Transparent
                    ),
                    center = Offset(cx, sunCy),
                    radius = sunR * 1.45f
                ),
                radius = sunR * 1.45f,
                center = Offset(cx, sunCy)
            )
            drawCircle(
                color = Color(0xFFFFEBD2).copy(alpha = 0.32f),
                radius = sunR * 0.36f,
                center = Offset(cx, sunCy)
            )

            // Subtle misty atmospheric mountain ridges behind the skyline
            tempPath.reset()
            tempPath.moveTo(0f, horizonY + 4f)
            tempPath.lineTo(w * 0.18f, horizonY - h * 0.055f)
            tempPath.lineTo(w * 0.38f, horizonY - h * 0.025f)
            tempPath.lineTo(w * 0.58f, horizonY - h * 0.048f)
            tempPath.lineTo(w * 0.82f, horizonY - h * 0.072f)
            tempPath.lineTo(w, horizonY - h * 0.032f)
            tempPath.lineTo(w, horizonY + 4f)
            tempPath.close()
            drawPath(tempPath, Color(0xFF1A222E).copy(alpha = 0.72f))

            // Grounded distant city skyline silhouette with warm tungsten/sodium windows
            val towerCols = 16
            val tw = w / towerCols
            for (i in 0..towerCols) {
                val distFromCenter = kotlin.math.abs(i - towerCols * 0.5f) / (towerCols * 0.5f)
                val th = h * (0.028f + distFromCenter * 0.145f + ((i * 7) % 4) * 0.018f)
                val tx = i * tw - tw * 0.08f
                drawRect(
                    color = Color(0xFF12161C),
                    topLeft = Offset(tx, horizonY - th),
                    size = Size(tw * 0.90f, th + 6f)
                )
                if (th > h * 0.065f) {
                    val rows = ((th / 16f).toInt()).coerceIn(1, 5)
                    for (r in 0 until rows) {
                        val wy = horizonY - th + 10f + r * 14f
                        if (wy < horizonY - 6f && (i + r) % 2 == 0) {
                            val wCol = if ((i + r) % 3 == 0) Color(0xFFFFD8A6) else Color(0xFFDDE6F0)
                            drawRect(wCol.copy(alpha = 0.28f), Offset(tx + 5f, wy), Size(tw * 0.24f, 2.5f))
                            drawRect(wCol.copy(alpha = 0.20f), Offset(tx + tw * 0.44f, wy), Size(tw * 0.20f, 2.5f))
                        }
                    }
                }
            }

            // Soft horizon mist separating skyline and wet highway
            drawRect(
                brush = Brush.verticalGradient(
                    listOf(Color.Transparent, Color(0xFF282D36).copy(alpha = 0.55f), Color.Transparent),
                    startY = horizonY - 22f,
                    endY = horizonY + 18f
                ),
                topLeft = Offset(0f, horizonY - 22f),
                size = Size(w, 40f)
            )

            // Realistic damp gravel shoulder / embankment outside the asphalt slab
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color(0xFF171A1F),
                    0.35f to Color(0xFF111419),
                    1f to Color(0xFF0A0C10)
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )

            // Perspective 4-lane wet asphalt highway slab
            val floorH = h - horizonY
            val roadHalfTop = w * 0.032f
            val roadHalfBot = w * 0.68f
            tempPath.reset()
            tempPath.moveTo(cx - roadHalfTop, horizonY)
            tempPath.lineTo(cx + roadHalfTop, horizonY)
            tempPath.lineTo(cx + roadHalfBot, h)
            tempPath.lineTo(cx - roadHalfBot, h)
            tempPath.close()
            drawPath(
                tempPath,
                Brush.verticalGradient(
                    0f to Color(0xFF2B313B),
                    0.32f to Color(0xFF1D222A),
                    1f to Color(0xFF12151A)
                )
            )

            // Subtle headlight/dusk specular corridor down the center of wet asphalt
            tempPath.reset()
            tempPath.moveTo(cx - roadHalfTop * 0.5f, horizonY)
            tempPath.lineTo(cx + roadHalfTop * 0.5f, horizonY)
            tempPath.lineTo(cx + roadHalfBot * 0.34f, h)
            tempPath.lineTo(cx - roadHalfBot * 0.34f, h)
            tempPath.close()
            drawPath(
                tempPath,
                Brush.verticalGradient(
                    0f to Color(0xFFFFD8A6).copy(alpha = 0.14f),
                    0.5f to Color(0xFFCBD5E1).copy(alpha = 0.05f),
                    1f to Color.Transparent
                )
            )

            // Solid painted white edge shoulder lines
            for (side in -1..1 step 2) {
                drawLine(
                    color = Color(0xFFE6ECF2).copy(alpha = 0.62f),
                    start = Offset(cx + side * roadHalfTop * 0.90f, horizonY),
                    end = Offset(cx + side * roadHalfBot * 0.90f, h),
                    strokeWidth = 2.6f
                )
                // Galvanized steel W-beam guardrail + support posts
                val railTopX = cx + side * (roadHalfTop + w * 0.012f)
                val railBotX = cx + side * (roadHalfBot + w * 0.08f)
                drawLine(
                    color = Color(0xFF475569).copy(alpha = 0.85f),
                    start = Offset(railTopX, horizonY - 2f),
                    end = Offset(railBotX, h - h * 0.06f),
                    strokeWidth = 4.2f
                )
                drawLine(
                    color = Color(0xFFCBD5E1).copy(alpha = 0.55f),
                    start = Offset(railTopX, horizonY - 3.5f),
                    end = Offset(railBotX, h - h * 0.065f),
                    strokeWidth = 1.4f
                )
            }

            // Double solid road-amber center divider
            for (cs in -1..1 step 2) {
                drawLine(
                    color = Color(0xFFE5B23A).copy(alpha = 0.82f),
                    start = Offset(cx + cs * 1.4f, horizonY),
                    end = Offset(cx + cs * 10.5f, h),
                    strokeWidth = 2.8f
                )
            }

            // Scrolling dashed white lane dividers + receding sodium-vapor streetlamps
            val dashCount = 12
            for (b in 0 until dashCount) {
                val t0 = ((b.toFloat() / dashCount) + gridPhase / dashCount) % 1f
                val t1 = (t0 + 0.036f).coerceAtMost(1f)
                val p0 = t0 * t0 * t0
                val p1 = t1 * t1 * t1
                val y0 = horizonY + floorH * p0
                val y1 = horizonY + floorH * p1
                if (y1 > y0) {
                    val half0 = roadHalfTop + (roadHalfBot - roadHalfTop) * p0
                    val half1 = roadHalfTop + (roadHalfBot - roadHalfTop) * p1
                    for (side in -1..1 step 2) {
                        val ln = side * 0.45f
                        drawLine(
                            color = Color(0xFFE2E8F0).copy(alpha = (0.18f + p0 * 0.65f).coerceIn(0f, 0.82f)),
                            start = Offset(cx + half0 * ln, y0),
                            end = Offset(cx + half1 * ln, y1),
                            strokeWidth = 1.2f + p0 * 3.8f
                        )
                    }
                    // Alternating warm sodium streetlamp glow pools on wet shoulders
                    if (b % 2 == 0) {
                        val lx = cx + half0 * 1.06f
                        val lrx = cx - half0 * 1.06f
                        val poleH = (12f + p0 * 150f)
                        val lampGlowR = (8f + p0 * 52f)
                        val alphaL = (0.08f + p0 * 0.28f).coerceIn(0f, 0.36f)
                        drawLine(Color(0xFF2B3442), Offset(lx, y0), Offset(lx, y0 - poleH), 1.2f + p0 * 3.0f)
                        drawLine(Color(0xFF2B3442), Offset(lrx, y0), Offset(lrx, y0 - poleH), 1.2f + p0 * 3.0f)
                        drawCircle(Color(0xFFFFCA80).copy(alpha = alphaL), lampGlowR, Offset(lx - p0 * 16f, y0 - poleH))
                        drawCircle(Color(0xFFFFCA80).copy(alpha = alphaL), lampGlowR, Offset(lrx + p0 * 16f, y0 - poleH))
                        drawCircle(Color(0xFFFFF1D6).copy(alpha = (alphaL * 2.1f).coerceAtMost(0.85f)), 2f + p0 * 4.5f, Offset(lx - p0 * 16f, y0 - poleH))
                        drawCircle(Color(0xFFFFF1D6).copy(alpha = (alphaL * 2.1f).coerceAtMost(0.85f)), 2f + p0 * 4.5f, Offset(lrx + p0 * 16f, y0 - poleH))
                    }
                }
            }

            // Realistic fine translucent diagonal rain streaks
            for (r in 0..22) {
                val rx = ((r * 89f + gridPhase * 220f) % w)
                val ry = ((r * 137f + gridPhase * 980f) % h)
                drawLine(
                    Color(0xFFD6E2F0).copy(alpha = 0.16f),
                    Offset(rx, ry),
                    Offset(rx - 8f, ry + 32f),
                    strokeWidth = 1.0f,
                    cap = StrokeCap.Round
                )
            }

            // Grounded tire contact shadow oval on wet asphalt beneath hero superbike
            val bikeFloorY = h * 0.578f
            val shadowW = w * 0.64f
            val shadowH = h * 0.068f
            drawOval(
                brush = Brush.radialGradient(
                    listOf(Color.Black.copy(alpha = 0.68f), Color.Black.copy(alpha = 0.25f), Color.Transparent),
                    center = Offset(cx, bikeFloorY),
                    radius = shadowW * 0.5f
                ),
                topLeft = Offset(cx - shadowW * 0.5f, bikeFloorY - shadowH * 0.5f),
                size = Size(shadowW, shadowH)
            )
        }

        // 2. HERO SUPERBIKE STUDIO PODIUM
        HomeBikeStudioStage(
            bike = bike,
            operatorAccent = operator.accentColor,
            isCompact = false,
            winStreak = state.winStreak,
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 64.dp, bottom = 190.dp)
                .testTag("home_3d_podium")
        )

        // 3. FLOATING MOTORSPORT HUD CHROME (ZERO CARDS, ZERO SCROLL)
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            val isShort = maxHeight < 650.dp
            val isNarrow = maxWidth < 380.dp
            val hPad = if (isNarrow) 10.dp else 14.dp

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .widthIn(max = 560.dp)
                    .align(Alignment.Center)
                    .padding(horizontal = hPad, vertical = if (isShort) 4.dp else 8.dp),
                verticalArrangement = Arrangement.SpaceBetween,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // TOP STRIP: License badge | Cash | Quick Mute | Controls
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val licAccent = profile.licenseStatus.accent
                    Box(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .heightIn(min = 48.dp)
                            .testTag("home_operator_badge")
                    ) {
                    Surface(
                        onClick = onOpenProfile,
                        shape = CutCornerShape(topStart = 9.dp, bottomEnd = 9.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        color = if (isConfiscated) RashDangerSurface.copy(alpha = 0.90f) else RashSurfaceGlass,
                        border = BorderStroke(1.dp, licAccent.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("rash_profile_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = if (isConfiscated) Icons.Rounded.Warning else Icons.Rounded.Badge,
                                contentDescription = null,
                                tint = if (isConfiscated) RashCrimsonSoft else licAccent,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isConfiscated) "REVOKED" else "${operator.callsign} • ACT ${profile.storyChapter}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = DisplayFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    letterSpacing = 0.6.sp
                                ),
                                color = if (isConfiscated) RashCrimsonSoft else licAccent,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RashCashPill(formattedCash = fmt.format(state.cash))
                        RashPillIconButton(
                            icon = if (state.musicEnabled) Icons.Rounded.MusicNote else Icons.Rounded.MusicOff,
                            contentDescription = if (state.musicEnabled) "Mute music" else "Unmute music",
                            onClick = onToggleMusic,
                            tint = if (state.musicEnabled) RashCyan else TextMuted,
                            borderColor = if (state.musicEnabled) RashCyan.copy(alpha = 0.65f) else RashBorder,
                            bgColor = RashSurfaceGlass,
                            iconSize = 19.dp,
                            tag = "rash_quick_mute_button"
                        )
                        RashPillIconButton(
                            icon = Icons.Rounded.Tune,
                            contentDescription = stringResource(id = R.string.cd_controls_button),
                            onClick = onOpenControls,
                            tint = RashMagenta,
                            borderColor = RashMagenta.copy(alpha = 0.65f),
                            bgColor = RashSurfaceGlass,
                            iconSize = 19.dp,
                            tag = "rash_controls_button"
                        )
                    }
                }

                // CLEAN METALLIC WORDMARK with grounded depth shadow (no neon chromatic glitch)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 2.dp)
                ) {
                    val titleText = stringResource(id = R.string.rash_title)
                    val titleSize = if (isShort) 38.sp else 46.sp
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = titleSize,
                                letterSpacing = 4.sp
                            ),
                            color = Color.Black.copy(alpha = 0.65f),
                            maxLines = 1,
                            modifier = Modifier.offset(x = 2.dp, y = 3.dp)
                        )
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = titleSize,
                                letterSpacing = 4.sp
                            ),
                            color = Color(0xFFF4F6F9),
                            maxLines = 1
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(top = 2.dp, bottom = 4.dp)
                            .size(width = 96.dp, height = 2.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color.Transparent, RashMagenta, Color.Transparent)
                                )
                            )
                    )

                    // Slim floating telemetry strip
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MicroHudBadge(Icons.Rounded.Whatshot, "${state.totalTakedowns} KO", RashMagenta)
                        MicroHudBadge(Icons.Rounded.Speed, "${track.displaySpeed(state.topSpeedEver.toFloat())} ${track.speedUnitLabel}", RashCyan)
                        MicroHudBadge(Icons.Rounded.EmojiEvents, "×${state.winStreak}", RashGold)
                        Surface(
                            onClick = onOpenTracks,
                            shape = androidx.compose.foundation.shape.RoundedCornerShape(999.dp),
                            color = RashSurfaceElevated.copy(alpha = 0.92f),
                            border = BorderStroke(1.dp, track.accent.copy(alpha = 0.65f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, tint = track.accent, modifier = Modifier.size(13.dp))
                                Text(
                                    text = "T${track.difficultyTier} ${if (track.isLeftHandTraffic) "←L" else "R→"}",
                                    style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(letterSpacing = 0.4.sp),
                                    color = track.accent,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1f))

                // BOTTOM LAUNCH DECK: Mission strip + 5-Tier Difficulty Blade + Giant RACE Blade + 4 Icon Docks
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(if (isShort) 5.dp else 7.dp)
                ) {
                    // Compact daily bounty bar
                    EmotionBannerPill(
                        text = state.dailyBountyTitle,
                        icon = if (state.dailyBountyDone) Icons.Rounded.CheckCircle else Icons.Rounded.EmojiEvents,
                        tone = if (state.dailyBountyDone) RashTone.EMERALD else RashTone.GOLD,
                        trailingText = if (state.dailyBountyDone) "DONE" else "${state.dailyBountyProgress}/${state.dailyBountyTarget}",
                        progress = bountyFrac,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("home_daily_bounty")
                    )

                    if (state.entryErrorMessage != null) {
                        EmotionBannerPill(
                            text = state.entryErrorMessage,
                            icon = Icons.Rounded.Warning,
                            tone = RashTone.DANGER,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_entry_error_banner")
                        )
                    }

                    // Razor-sharp 5-tier Difficulty Selector Blades
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        RashDifficulty.entries.forEach { diff ->
                            val selected = state.difficulty == diff
                            Surface(
                                onClick = { onSelectDifficulty(diff) },
                                shape = CutCornerShape(topStart = 7.dp, bottomEnd = 7.dp, topEnd = 2.dp, bottomStart = 2.dp),
                                color = if (selected) diff.accent.copy(alpha = 0.28f) else RashSurfaceGlass,
                                border = BorderStroke(
                                    width = if (selected) 1.5.dp else 0.9.dp,
                                    color = if (selected) diff.accent else RashViolet.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag("home_difficulty_${diff.name.lowercase(Locale.US)}")
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center,
                                    modifier = Modifier.padding(horizontal = 2.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(if (selected) 6.dp else 4.dp)
                                            .clip(CircleShape)
                                            .background(if (selected) diff.accent else diff.accent.copy(alpha = 0.45f))
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = diff.shortLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = DisplayFontFamily,
                                            fontSize = 11.sp
                                        ),
                                        color = if (selected) diff.accent else TextPrimary.copy(alpha = 0.72f),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    // Monumental Chamfered RACE Launch Blade
                    StickyPrimaryCta(
                        text = if (isConfiscated) "ILLEGAL RUN" else stringResource(id = R.string.rash_action_race),
                        subtitle = "${state.difficulty.shortLabel} ×${String.format(Locale.US, "%.1f", state.difficulty.payoutMult)} • ${track.name} ${if (track.isLeftHandTraffic) "←L" else "R→"}",
                        onClick = onRace,
                        tone = if (isConfiscated) RashTone.DANGER else RashTone.EMBER,
                        leadingIcon = Icons.Rounded.Flag,
                        trailingIcon = Icons.AutoMirrored.Rounded.ArrowForward,
                        height = if (isShort) 52.dp else 60.dp,
                        tag = "rash_race_button",
                        modifier = Modifier.fillMaxWidth()
                    )

                    // 5 Chamfered Carbon-Glass Quick Docks (includes 3D Arena!)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(if (isNarrow) 3.dp else 5.dp)
                    ) {
                        ActionIconBadge(
                            icon = Icons.Rounded.ViewInAr,
                            label = "3D",
                            onClick = onOpenStudio3D,
                            accentColor = RashMagenta,
                            surfaceColor = RashSurfaceGlass,
                            borderColor = RashMagenta.copy(alpha = 0.72f),
                            tag = "rash_studio_3d_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Build,
                            label = stringResource(id = R.string.rash_action_garage),
                            onClick = onOpenGarage,
                            accentColor = RashCyan,
                            surfaceColor = RashSurfaceGlass,
                            tag = "rash_garage_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Map,
                            label = stringResource(id = R.string.rash_action_tracks),
                            onClick = onOpenTracks,
                            accentColor = RashGold,
                            surfaceColor = RashSurfaceGlass,
                            tag = "rash_tracks_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Badge,
                            label = stringResource(id = R.string.rash_action_profile),
                            onClick = onOpenProfile,
                            accentColor = profile.licenseStatus.accent,
                            contentColor = if (isConfiscated) RashCrimsonSoft else TextPrimary,
                            surfaceColor = RashSurfaceGlass,
                            borderColor = profile.licenseStatus.accent.copy(alpha = if (isConfiscated) 0.80f else 0.45f),
                            showDot = isConfiscated,
                            tag = "rash_profile_quick_button",
                            modifier = Modifier.weight(1f)
                        )
                        ActionIconBadge(
                            icon = Icons.Rounded.Settings,
                            label = stringResource(id = R.string.cd_settings_button).uppercase(Locale.US),
                            onClick = onOpenSettings,
                            accentColor = RashViolet,
                            surfaceColor = RashSurfaceGlass,
                            tag = "rash_settings_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MicroHudBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    accent: Color
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(13.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                fontFamily = DisplayFontFamily,
                fontSize = 11.sp
            ),
            color = accent,
            maxLines = 1
        )
    }
}

@Composable
private fun HomeBikeStudioStage(
    bike: RashBikeSpec,
    operatorAccent: Color,
    isCompact: Boolean,
    winStreak: Int = 0,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "home_bike_idle")
    val sway by transition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "bike_sway"
    )
    val glowPulse by transition.animateFloat(
        initialValue = 0.68f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glow_pulse"
    )

    val stageBgBrush = remember {
        Brush.verticalGradient(
            0f to Color(0xFF0A101B),
            0.55f to Color(0xFF131D2E),
            1f to Color(0xFF070A10)
        )
    }
    val ambientGlowBrush = remember(bike.id, operatorAccent) {
        Brush.radialGradient(
            0f to bike.accentColor.copy(alpha = 0.34f),
            0.48f to operatorAccent.copy(alpha = 0.16f),
            1f to Color.Transparent
        )
    }
    val bikeRimBrush = remember(bike.id) {
        Brush.radialGradient(
            0f to bike.primaryColor.copy(alpha = 0.34f),
            0.55f to bike.accentColor.copy(alpha = 0.14f),
            1f to Color.Transparent
        )
    }
    val innerStroke = remember { Stroke(width = 2.2f) }
    val outerStroke = remember { Stroke(width = 1.2f) }

    Box(
        modifier = modifier.background(stageBgBrush),
        contentAlignment = Alignment.Center
    ) {
        // Cached ambient radial halo shifted smoothly on the render thread
        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    translationX = sway * 12f
                    alpha = glowPulse
                }
                .background(ambientGlowBrush)
        )

        // Cached static studio perspective lines, turntable rings & contact shadow
        Spacer(
            modifier = Modifier
                .fillMaxSize()
                .drawWithCache {
                    val w = size.width
                    val h = size.height
                    val cx = w * 0.5f
                    val floorY = h * 0.72f
                    val lineColor = bike.accentColor.copy(alpha = 0.08f)
                    val gridColor = Color(0x229FB0C4)
                    val ringW = w * 0.66f
                    val ringH = h * 0.14f
                    val shW = w * 0.38f
                    val shH = h * 0.06f
                    val shadowBrush = Brush.radialGradient(
                        0f to Color(0xCC000000),
                        0.7f to Color(0x55000000),
                        1f to Color.Transparent,
                        center = Offset(cx, floorY),
                        radius = shW * 0.56f
                    )

                    onDrawBehind {
                        drawHome3DPodium(bike.accentColor, operatorAccent, winStreak, 0f)
                        for (i in 0 until 5) {
                            val yOff = h * (0.14f + i * 0.12f)
                            drawLine(
                                color = lineColor,
                                start = Offset(0f, yOff + 24f),
                                end = Offset(w, yOff - 24f),
                                strokeWidth = 1.4f
                            )
                        }
                        for (step in -3..3) {
                            drawLine(
                                color = gridColor,
                                start = Offset(cx + step * w * 0.06f, h * 0.52f),
                                end = Offset(cx + step * w * 0.25f, h),
                                strokeWidth = 1.2f
                            )
                        }
                        drawOval(
                            color = bike.accentColor.copy(alpha = 0.34f),
                            topLeft = Offset(cx - ringW * 0.5f, floorY - ringH * 0.5f),
                            size = Size(ringW, ringH),
                            style = innerStroke
                        )
                        drawOval(
                            color = operatorAccent.copy(alpha = 0.22f),
                            topLeft = Offset(cx - ringW * 0.64f, floorY - ringH * 0.66f),
                            size = Size(ringW * 1.28f, ringH * 1.32f),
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

        // Hero bike silhouette with subtle hover breathing & rim aura
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    top = if (isCompact) 38.dp else 44.dp,
                    bottom = if (isCompact) 78.dp else 94.dp
                ),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(if (isCompact) 160.dp else 210.dp)
                    .graphicsLayer { alpha = glowPulse }
                    .background(bikeRimBrush)
            )
            Image(
                painter = painterResource(id = R.drawable.img_char_player_bike),
                contentDescription = "${bike.name} ${bike.vehicleClass.shortLabel} showcase",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize(0.90f)
                    .graphicsLayer {
                        translationX = sway * 7f
                        translationY = sway * sway * -4f
                        rotationZ = sway * 1.6f
                        scaleX = 1f + 0.015f * glowPulse
                        scaleY = 1f + 0.015f * glowPulse
                    }
            )
        }
    }
}
