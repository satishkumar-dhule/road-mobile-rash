package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashAmberBright
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashGreenBorder
import com.satishkumardhule.apexrash.ui.theme.RashHotOrange
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.TextPrimary

/** Translucent circular frosted pill icon button ensuring >=48dp touch targets and crisp contrast on every sky/background. */
@Composable
internal fun RashPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    borderColor: Color = Color(0x45FFFFFF),
    bgColor: Color = Color(0xB80B1018),
    iconSize: Dp = 21.dp,
    tag: String? = null
) {
    IconButton(
        onClick = onClick,
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(bgColor)
            .border(1.dp, borderColor, CircleShape)
            .let { if (tag != null) it.testTag(tag) else it }
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(iconSize)
        )
    }
}

/** Unified high-contrast emerald cash pill shared by Home, Garage, and headers. */
@Composable
internal fun RashCashPill(
    formattedCash: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(999.dp),
        color = Color(0xD80D141C),
        border = BorderStroke(1.dp, RashGreenBorder.copy(alpha = 0.6f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .clip(CircleShape)
                    .background(RashGreen)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$$formattedCash",
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.6.sp
                ),
                color = RashGreen,
                maxLines = 1
            )
        }
    }
}

/** Unified molten-amber motorsport primary action button with crisp highlight rim. */
@Composable
internal fun RashPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    fontSizeSp: Float = 15f
) {
    val bgBrush = if (enabled) {
        Brush.horizontalGradient(listOf(RashHotOrange, RashAmber, RashAmberBright))
    } else {
        Brush.horizontalGradient(listOf(Color(0xFF1F2633), Color(0xFF252E3D)))
    }
    val borderCol = if (enabled) Color(0xCCFFE9BE) else Color(0x28FFFFFF)
    val contentCol = if (enabled) RashInk else Color(0xFF8C939E)

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .height(height)
            .clip(RoundedCornerShape(15.dp))
            .background(bgBrush)
            .border(1.dp, borderCol, RoundedCornerShape(15.dp)),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = contentCol,
            disabledContentColor = contentCol
        ),
        shape = RoundedCornerShape(15.dp),
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
    ) {
        if (leadingIcon != null) {
            Icon(leadingIcon, contentDescription = null, tint = contentCol, modifier = Modifier.size(20.dp))
            Spacer(modifier = Modifier.width(8.dp))
        }
        Text(
            text = text,
            style = MaterialTheme.typography.titleMedium.copy(
                fontFamily = DisplayFontFamily,
                fontSize = fontSizeSp.sp,
                letterSpacing = 2.sp
            ),
            color = contentCol,
            maxLines = 1
        )
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(10.dp))
            Icon(trailingIcon, contentDescription = null, tint = contentCol, modifier = Modifier.size(22.dp))
        }
    }
}
