package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashCrimson

private val HudGlassSurface = Color(0x660A0F1A)
private val HudGlassBorder = Color(0x38FFE8C8)

/**
 * Crisp temporary HUD pill alerting the driver whenever an adjacent Petty Blocker locks in.
 * Replaces floating 3D-projected text billboards so the highway view stays clean.
 */
@Composable
fun BlockerLockedAlertPill(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn() + scaleIn(initialScale = 0.88f),
        exit = fadeOut(),
        modifier = modifier
    ) {
        Surface(
            shape = CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp),
            color = Color(0xDE3D1703),
            border = BorderStroke(1.4.dp, RashAmber),
            modifier = Modifier
                .widthIn(min = 184.dp, max = 224.dp)
                .testTag("petty_blocking_badge")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.WarningAmber,
                    contentDescription = "Blocker locked on",
                    tint = RashAmber,
                    modifier = Modifier.size(14.dp)
                )
                Text(
                    text = "BLOCKER LOCKED • BAIT OR RAM",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 0.6.sp
                    ),
                    color = Color(0xFFFDE68A),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Accessible 48dp audio mute toggle button placed next to Pause on the race HUD.
 */
@Composable
fun RaceMuteToggleButton(
    muted: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = androidx.compose.foundation.shape.CircleShape,
        color = HudGlassSurface,
        border = BorderStroke(0.9.dp, if (muted) RashCrimson else HudGlassBorder),
        modifier = modifier
    ) {
        IconButton(
            onClick = onToggle,
            modifier = Modifier
                .size(48.dp)
                .testTag("race_mute_toggle_button")
        ) {
            Icon(
                imageVector = if (muted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                contentDescription = if (muted) "Unmute audio" else "Mute audio",
                tint = if (muted) Color(0xFFFDA4AF) else Color.White,
                modifier = Modifier.size(21.dp)
            )
        }
    }
}
