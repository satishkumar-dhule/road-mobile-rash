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
import kotlin.math.sin

/**
 * Full-bleed live animated Cyberpunk Highway Title Screen.
 * Zero bulky menu cards, zero scrolling, pure atmospheric kinetic UI.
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

    val inf = rememberInfiniteTransition(label = "cyber_home")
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
    val glitchPhase by inf.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3200, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glitchPhase"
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
        // 1. FULL-BLEED LIVE ANIMATED CYBERPUNK HIGHWAY & MEGACITY CANVAS
        val tempPath = remember { Path() }
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val horizonY = h * 0.44f
            val cx = w * 0.5f

            // Sky gradient (deep obsidian -> electric violet -> hot magenta horizon)
            drawRect(
                brush = Brush.verticalGradient(
                    0.0f to Color(0xFF03020D),
                    0.26f to Color(0xFF0B0628),
                    0.41f to Color(0xFF3E0A58),
                    0.46f to Color(0xFFFF1F7A).copy(alpha = 0.72f),
                    1.0f to Color(0xFF03040B)
                ),
                size = Size(w, h)
            )

            // Colossal sliced synthwave sun disk
            val sunR = (w * 0.31f).coerceIn(88f, 210f)
            val sunCy = horizonY - sunR * 0.24f
            drawCircle(
                brush = Brush.verticalGradient(
                    listOf(Color(0xFFFFE566), Color(0xFFFF2A85), Color(0xFF7B2CBF)),
                    startY = sunCy - sunR,
                    endY = sunCy + sunR
                ),
                radius = sunR,
                center = Offset(cx, sunCy)
            )
            // Horizontal scan slices across sun lower hemisphere
            val sliceBg = Color(0xFF090420)
            for (s in 0..5) {
                val sy = sunCy + sunR * (0.02f + s * 0.145f)
                val sh = 3.5f + s * 2.2f
                drawRect(sliceBg, Offset(cx - sunR, sy), Size(sunR * 2f, sh))
            }

            // Sweeping sky searchlight lasers
            for (k in 0..3) {
                val angShift = sin(gridPhase * Math.PI.toFloat() * 2f + k * 1.4f) * w * 0.14f
                val bx = w * (0.14f + k * 0.24f)
                val col = if (k % 2 == 0) Color(0xFF00F0FF) else Color(0xFFFF2A85)
                tempPath.reset()
                tempPath.moveTo(bx - 4f, horizonY)
                tempPath.lineTo(bx + 4f, horizonY)
                tempPath.lineTo(bx + angShift + 56f, 0f)
                tempPath.lineTo(bx + angShift - 56f, 0f)
                tempPath.close()
                drawPath(tempPath, Brush.verticalGradient(listOf(Color.Transparent, col.copy(alpha = 0.20f))))
            }

            // Twin megacity skyscraper canyons flanking horizon
            val towerCols = 14
            val tw = w / towerCols
            for (i in 0..towerCols) {
                val distFromCenter = kotlin.math.abs(i - towerCols * 0.5f) / (towerCols * 0.5f)
                val th = h * (0.06f + distFromCenter * 0.22f + ((i * 7) % 4) * 0.028f)
                val tx = i * tw - tw * 0.1f
                drawRect(
                    color = Color(0xFF050412),
                    topLeft = Offset(tx, horizonY - th),
                    size = Size(tw * 0.92f, th + 4f)
                )
                val edgeCol = if (i % 2 == 0) Color(0xFF00F0FF) else Color(0xFFFF2A85)
                drawLine(edgeCol.copy(alpha = 0.65f), Offset(tx, horizonY - th), Offset(tx + tw * 0.92f, horizonY - th), 2f)
                if (i % 2 == 0 && th > h * 0.10f) {
                    for (r in 0..3) {
                        val wy = horizonY - th + 12f + r * 14f
                        if (wy < horizonY - 8f) {
                            drawRect(edgeCol.copy(alpha = 0.45f), Offset(tx + 5f, wy), Size(tw * 0.55f, 3f))
                        }
                    }
                }
            }

            // Deep obsidian floor below horizon
            drawRect(
                brush = Brush.verticalGradient(
                    0f to Color(0xFF14072E),
                    0.22f to Color(0xFF050612),
                    1f to Color(0xFF020308)
                ),
                topLeft = Offset(0f, horizonY),
                size = Size(w, h - horizonY)
            )

            // Perspective 3D glowing synth-grid highway converging to horizon vanishing point
            val floorH = h - horizonY
            // Longitudinal rails (Cyan left, Magenta right, violet outer)
            for (rail in -6..6) {
                val spreadBottom = cx + rail * (w * 0.18f)
                val railCol = when {
                    rail == -2 -> Color(0xFF00F0FF)
                    rail == 2 -> Color(0xFFFF2A85)
                    rail == 0 -> Color(0xFF00F0FF).copy(alpha = 0.55f)
                    else -> Color(0xFF9D4EDD).copy(alpha = 0.36f)
                }
                val sw = if (kotlin.math.abs(rail) == 2) 3.4f else 1.5f
                drawLine(railCol, Offset(cx + rail * 2f, horizonY), Offset(spreadBottom, h), strokeWidth = sw)
                if (kotlin.math.abs(rail) == 2) {
                    drawLine(railCol.copy(alpha = 0.25f), Offset(cx + rail * 2f, horizonY), Offset(spreadBottom, h), strokeWidth = 10f)
                }
            }
            // Animated scrolling transverse depth bars accelerating exponentially toward camera
            val barCount = 14
            for (b in 0 until barCount) {
                val t = ((b.toFloat() / barCount) + gridPhase / barCount) % 1f
                val persp = t * t * t
                val y = horizonY + floorH * persp
                val barCol = if (b % 2 == 0) Color(0xFF00F0FF) else Color(0xFFFF2A85)
                drawLine(
                    barCol.copy(alpha = (0.14f + persp * 0.68f).coerceIn(0f, 0.85f)),
                    Offset(0f, y),
                    Offset(w, y),
                    strokeWidth = 1.2f + persp * 2.8f
                )
            }

            // Diagonal cyber rain streaks across full viewport
            for (r in 0..24) {
                val rx = ((r * 83f + gridPhase * 280f) % w)
                val ry = ((r * 131f + gridPhase * 920f) % h)
                val rc = if (r % 2 == 0) Color(0xFF00F0FF) else Color(0xFFFF6FB0)
                drawLine(
                    rc.copy(alpha = 0.22f),
                    Offset(rx, ry),
                    Offset(rx - 9f, ry + 34f),
                    strokeWidth = 1.2f,
                    cap = StrokeCap.Round
                )
            }

            // Pulsing holographic turntable ring beneath floating hero bike
            val bikeFloorY = h * 0.565f
            val ringW = w * 0.72f
            val ringH = h * 0.085f
            drawOval(
                color = RashCyan.copy(alpha = 0.30f + pulse * 0.30f),
                topLeft = Offset(cx - ringW * 0.5f, bikeFloorY - ringH * 0.5f),
                size = Size(ringW, ringH),
                style = Stroke(width = 3f)
            )
            drawOval(
                color = RashMagenta.copy(alpha = 0.24f + (1f - pulse) * 0.24f),
                topLeft = Offset(cx - ringW * 0.62f, bikeFloorY - ringH * 0.65f),
                size = Size(ringW * 1.24f, ringH * 1.3f),
                style = Stroke(width = 1.8f)
            )
        }

        // 2. FLOATING HERO BIKE WITH INVERTED WET-FLOOR REFLECTION & NEON AURA
        val sway = (glitchPhase * 0.5f + 0.5f) - 0.5f
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 64.dp, bottom = 190.dp),
            contentAlignment = Alignment.Center
        ) {
            // Intense twin cyan/magenta rim aura behind hero bike
            Box(
                modifier = Modifier
                    .size(250.dp)
                    .graphicsLayer { alpha = 0.52f + pulse * 0.32f }
                    .background(
                        Brush.radialGradient(
                            0f to bike.accentColor.copy(alpha = 0.52f),
                            0.45f to RashMagenta.copy(alpha = 0.30f),
                            1f to Color.Transparent
                        )
                    )
            )
            // Mirror reflection on wet grid
            Image(
                painter = painterResource(id = R.drawable.img_char_player_bike),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.76f)
                    .height(175.dp)
                    .graphicsLayer {
                        translationX = sway * 10f
                        translationY = 122f
                        scaleY = -0.44f
                        alpha = 0.26f + pulse * 0.12f
                    }
            )
            Image(
                painter = painterResource(id = R.drawable.img_char_player_bike),
                contentDescription = "${bike.name} showcase",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.86f)
                    .height(215.dp)
                    .graphicsLayer {
                        translationX = sway * 10f
                        translationY = -8f + pulse * -8f
                        rotationZ = sway * 2.2f
                        scaleX = 1.04f + pulse * 0.03f
                        scaleY = 1.04f + pulse * 0.03f
                    }
            )
        }

        // 3. FLOATING RAZOR-THIN CYBERPUNK UI CHROME (ZERO CARDS, ZERO SCROLL)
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
                    Surface(
                        onClick = onOpenProfile,
                        shape = CutCornerShape(topStart = 9.dp, bottomEnd = 9.dp, topEnd = 2.dp, bottomStart = 2.dp),
                        color = if (isConfiscated) RashDangerSurface.copy(alpha = 0.90f) else RashSurfaceGlass,
                        border = BorderStroke(1.dp, licAccent.copy(alpha = 0.78f)),
                        modifier = Modifier
                            .weight(1f, fill = false)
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

                // CHROMATIC GLITCH WORDMARK floating over sky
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
                            color = RashCyan.copy(alpha = 0.72f),
                            maxLines = 1,
                            modifier = Modifier.offset(x = (-3f + glitchPhase * 1.4f).dp, y = (-1).dp)
                        )
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = titleSize,
                                letterSpacing = 4.sp
                            ),
                            color = RashMagenta.copy(alpha = 0.72f),
                            maxLines = 1,
                            modifier = Modifier.offset(x = (3f - glitchPhase * 1.4f).dp, y = 1.dp)
                        )
                        Text(
                            text = titleText,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = DisplayFontFamily,
                                fontSize = titleSize,
                                letterSpacing = 4.sp
                            ),
                            color = Color(0xFFF8FAFF),
                            maxLines = 1
                        )
                    }

                    // Slim floating telemetry strip (no bulky box!)
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MicroHudBadge(Icons.Rounded.Whatshot, "${state.totalTakedowns} KO", RashMagenta)
                        MicroHudBadge(Icons.Rounded.Speed, "${track.displaySpeed(state.topSpeedEver.toFloat())} ${track.speedUnitLabel}", RashCyan)
                        MicroHudBadge(Icons.Rounded.EmojiEvents, "×${state.winStreak}", RashGold)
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
