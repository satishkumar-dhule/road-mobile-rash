package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.satishkumardhule.apexrash.ui.theme.DisplayFontFamily
import com.satishkumardhule.apexrash.ui.theme.NumericTextStyle
import com.satishkumardhule.apexrash.ui.theme.RashAmber
import com.satishkumardhule.apexrash.ui.theme.RashAmberBright
import com.satishkumardhule.apexrash.ui.theme.RashBorder
import com.satishkumardhule.apexrash.ui.theme.RashBorderBright
import com.satishkumardhule.apexrash.ui.theme.RashBorderSubtle
import com.satishkumardhule.apexrash.ui.theme.RashCrimson
import com.satishkumardhule.apexrash.ui.theme.RashCrimsonSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyan
import com.satishkumardhule.apexrash.ui.theme.RashCyanSoft
import com.satishkumardhule.apexrash.ui.theme.RashCyanSurface
import com.satishkumardhule.apexrash.ui.theme.RashDangerSurface
import com.satishkumardhule.apexrash.ui.theme.RashDisabledInk
import com.satishkumardhule.apexrash.ui.theme.RashDisabledSurface
import com.satishkumardhule.apexrash.ui.theme.RashEmberSurface
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGoldBright
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashGreenBorder
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashHotOrange
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceHighlight
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary

import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashMagentaSoft
import com.satishkumardhule.apexrash.ui.theme.RashMagentaSurface
import com.satishkumardhule.apexrash.ui.theme.RashEmber

/** Semantic emotion tones mapped to WCAG-verified cyberpunk foreground/surface/border tokens. */
internal enum class RashTone {
    EMBER,
    NITRO,
    GOLD,
    EMERALD,
    DANGER,
    NEUTRAL
}

private data class RashTonePalette(
    val accent: Color,
    val softText: Color,
    val surface: Color,
    val border: Color,
    val onSolid: Color,
    val solidBorder: Color,
    val gradientStops: List<Color>
)

private fun rashTonePalette(tone: RashTone): RashTonePalette = when (tone) {
    RashTone.EMBER -> RashTonePalette(
        accent = RashMagenta,
        softText = RashMagentaSoft,
        surface = RashMagentaSurface,
        border = RashMagenta.copy(alpha = 0.62f),
        onSolid = RashInk,
        solidBorder = RashCyan.copy(alpha = 0.72f),
        gradientStops = listOf(RashMagenta, RashEmber, RashMagentaSoft)
    )
    RashTone.NITRO -> RashTonePalette(
        accent = RashCyan,
        softText = RashCyan,
        surface = RashCyanSurface,
        border = RashCyan.copy(alpha = 0.66f),
        onSolid = RashNitroInk,
        solidBorder = Color(0xCCDCFCFF),
        gradientStops = listOf(RashCyanSoft, RashCyan, Color(0xFF42F8FF))
    )
    RashTone.GOLD -> RashTonePalette(
        accent = RashGold,
        softText = RashGold,
        surface = RashGoldSurface,
        border = RashGold.copy(alpha = 0.62f),
        onSolid = RashInk,
        solidBorder = Color(0xCCFFF2B2),
        gradientStops = listOf(Color(0xFFFFB703), RashGold, RashGoldBright)
    )
    RashTone.EMERALD -> RashTonePalette(
        accent = RashGreen,
        softText = RashGreen,
        surface = RashGreenSurface,
        border = RashGreenBorder.copy(alpha = 0.68f),
        onSolid = RashNitroInk,
        solidBorder = Color(0xCCB4FDE2),
        gradientStops = listOf(RashGreenBorder, RashGreen, Color(0xFF6BFFC0))
    )
    RashTone.DANGER -> RashTonePalette(
        accent = RashCrimson,
        softText = RashCrimsonSoft,
        surface = RashDangerSurface,
        border = RashCrimson.copy(alpha = 0.70f),
        onSolid = RashVoid,
        solidBorder = Color(0xCCFFA4B4),
        gradientStops = listOf(Color(0xFFFF1E42), RashCrimson, Color(0xFFFF5C77))
    )
    RashTone.NEUTRAL -> RashTonePalette(
        accent = TextSecondary,
        softText = TextPrimary,
        surface = RashSurfaceElevated,
        border = RashCyan.copy(alpha = 0.28f),
        onSolid = RashVoid,
        solidBorder = RashBorderBright,
        gradientStops = listOf(RashSurfaceHighlight, RashBorder)
    )
}

/** Translucent circular frosted pill icon button ensuring >=48dp touch targets and crisp contrast on every sky/background. */
@Composable
internal fun RashPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    borderColor: Color = RashBorderBright,
    bgColor: Color = RashSurfaceGlass,
    iconSize: Dp = 20.dp,
    tag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.92f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "pillIconScale"
    )
    val sheenBrush = remember(bgColor) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = 0.10f),
                Color.Transparent
            )
        )
    }

    IconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(CircleShape)
            .background(bgColor)
            .background(sheenBrush)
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
    val pillBrush = remember {
        Brush.horizontalGradient(
            listOf(
                RashGreenSurface.copy(alpha = 0.92f),
                RashSurfaceElevated.copy(alpha = 0.94f)
            )
        )
    }
    Surface(
        shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp),
        color = Color.Transparent,
        border = BorderStroke(1.dp, RashGreenBorder.copy(alpha = 0.78f)),
        modifier = modifier.heightIn(min = 34.dp)
    ) {
        Row(
            modifier = Modifier
                .background(pillBrush)
                .padding(horizontal = 11.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(RashGreen)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "$$formattedCash",
                style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                    fontSize = 12.sp,
                    letterSpacing = 0.5.sp
                ),
                color = RashGreen,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Unified ember-to-gold motorsport primary action button with specular top rim and press feedback. */
@Composable
internal fun RashPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    fontSizeSp: Float = 15f
) {
    StickyPrimaryCtaInternal(
        text = text,
        onClick = onClick,
        modifier = modifier,
        tone = RashTone.EMBER,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        subtitle = null,
        enabled = enabled,
        height = height,
        fontSizeSp = fontSizeSp,
        tag = null
    )
}

/**
 * Full-featured tone-aware sticky primary CTA (Ember, Nitro cyan > 11:1 dark ink, Gold, Emerald, or Danger).
 * Uses heightIn(min = ...) and single-line ellipsis so 360dp screens and large font scales never clip.
 */
@Composable
internal fun StickyPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: RashTone = RashTone.EMBER,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    subtitle: String? = null,
    enabled: Boolean = true,
    height: Dp = 52.dp,
    tag: String? = null
) {
    StickyPrimaryCtaInternal(
        text = text,
        onClick = onClick,
        modifier = modifier,
        tone = tone,
        leadingIcon = leadingIcon,
        trailingIcon = trailingIcon,
        subtitle = subtitle,
        enabled = enabled,
        height = height,
        fontSizeSp = 15f,
        tag = tag
    )
}

@Composable
private fun StickyPrimaryCtaInternal(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier,
    tone: RashTone,
    leadingIcon: ImageVector?,
    trailingIcon: ImageVector?,
    subtitle: String?,
    enabled: Boolean,
    height: Dp,
    fontSizeSp: Float,
    tag: String?
) {
    val palette = rashTonePalette(tone)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.965f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "primaryCtaScale"
    )
    val shape = remember { CutCornerShape(topStart = 14.dp, bottomEnd = 14.dp, topEnd = 3.dp, bottomStart = 3.dp) }
    val bgBrush = remember(enabled, tone) {
        if (enabled) {
            Brush.horizontalGradient(palette.gradientStops)
        } else {
            Brush.horizontalGradient(listOf(RashDisabledSurface, Color(0xFF1A2238)))
        }
    }
    val topSheen = remember(enabled) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (enabled) 0.24f else 0.05f),
                Color.Transparent
            )
        )
    }
    val borderCol = if (enabled) palette.solidBorder else RashBorderSubtle
    val contentCol = if (enabled) palette.onSolid else RashDisabledInk

    Button(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
        modifier = modifier
            .heightIn(min = height.coerceAtLeast(48.dp))
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgBrush)
            .background(topSheen)
            .border(1.dp, borderCol, shape)
            .let { if (tag != null) it.testTag(tag) else it },
        colors = ButtonDefaults.buttonColors(
            containerColor = Color.Transparent,
            disabledContainerColor = Color.Transparent,
            contentColor = contentCol,
            disabledContentColor = contentCol
        ),
        shape = shape,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp)
    ) {
        if (leadingIcon != null) {
            Icon(
                imageVector = leadingIcon,
                contentDescription = null,
                tint = contentCol,
                modifier = Modifier.size(19.dp)
            )
            Spacer(modifier = Modifier.width(7.dp))
        }
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = fontSizeSp.sp,
                    letterSpacing = 1.4.sp
                ),
                color = contentCol,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.5.sp
                    ),
                    color = contentCol.copy(alpha = 0.86f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        if (trailingIcon != null) {
            Spacer(modifier = Modifier.width(8.dp))
            Icon(
                imageVector = trailingIcon,
                contentDescription = null,
                tint = contentCol,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

/** Compact single-stat chip for Home ribbons, Bento grids, and podium breakdowns. */
@Composable
internal fun CompactStatChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    accentColor: Color = TextPrimary,
    surfaceColor: Color = RashSurfaceElevated,
    borderColor: Color = RashBorder,
    compact: Boolean = false
) {
    Surface(
        shape = CutCornerShape(topStart = 8.dp, bottomEnd = 8.dp, topEnd = 2.dp, bottomStart = 2.dp),
        color = surfaceColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier.heightIn(min = if (compact) 34.dp else 44.dp)
    ) {
        if (compact) {
            Row(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(14.dp)
                    )
                }
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle),
                    color = accentColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (label.isNotBlank()) {
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        } else {
            Row(
                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(16.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Text(
                        text = value,
                        style = MaterialTheme.typography.titleSmall.merge(NumericTextStyle),
                        color = accentColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = label,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** Compact icon + 1-word label tile for bottom thumb docks and quick action rows (>= 48dp target). */
@Composable
internal fun ActionIconBadge(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = RashCyan,
    contentColor: Color = TextPrimary,
    surfaceColor: Color = RashSurfaceElevated,
    borderColor: Color = accentColor.copy(alpha = 0.36f),
    enabled: Boolean = true,
    showDot: Boolean = false,
    tag: String? = null
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.94f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "actionBadgeScale"
    )
    val effectiveTint = if (enabled) accentColor else RashDisabledInk
    val effectiveText = if (enabled) contentColor else RashDisabledInk

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = CutCornerShape(topStart = 10.dp, bottomEnd = 10.dp, topEnd = 2.dp, bottomStart = 2.dp),
        color = if (enabled) surfaceColor else RashDisabledSurface,
        border = BorderStroke(1.dp, if (enabled) borderColor else RashBorderSubtle),
        modifier = modifier
            .heightIn(min = 52.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .let { if (tag != null) it.testTag(tag) else it }
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(contentAlignment = Alignment.TopEnd) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = effectiveTint,
                    modifier = Modifier.size(20.dp)
                )
                if (showDot && enabled) {
                    Box(
                        modifier = Modifier
                            .offset(x = 3.dp, y = (-2).dp)
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(RashCrimson)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 0.35.sp
                ),
                color = effectiveText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Compact emotion-coded banner pill for mission progress, lane cues, lock hints, and alerts.
 * When [progress] is non-null, the pill expands horizontally to render a slim progress track below the label.
 */
@Composable
internal fun EmotionBannerPill(
    text: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: RashTone = RashTone.EMBER,
    trailingText: String? = null,
    progress: Float? = null,
    onClick: (() -> Unit)? = null
) {
    val palette = rashTonePalette(tone)
    val shape = remember { RoundedCornerShape(12.dp) }
    val clampedProgress = progress?.coerceIn(0f, 1f)
    val minHeight = if (onClick != null) 44.dp else 30.dp

    val innerContent: @Composable () -> Unit = {
        Column(
            modifier = (if (clampedProgress != null) Modifier.fillMaxWidth() else Modifier)
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (icon != null) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = palette.accent,
                        modifier = Modifier.size(15.dp)
                    )
                }
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 0.4.sp
                    ),
                    color = palette.softText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = clampedProgress != null)
                )
                if (!trailingText.isNullOrBlank()) {
                    Text(
                        text = trailingText,
                        style = MaterialTheme.typography.labelSmall.merge(NumericTextStyle).copy(
                            fontSize = 11.sp
                        ),
                        color = palette.accent,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            if (clampedProgress != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(RashVoid.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(clampedProgress)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(palette.accent)
                    )
                }
            }
        }
    }

    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = modifier.heightIn(min = minHeight),
            content = innerContent
        )
    } else {
        Surface(
            shape = shape,
            color = palette.surface,
            border = BorderStroke(1.dp, palette.border),
            modifier = modifier.heightIn(min = minHeight),
            content = innerContent
        )
    }
}

/** Compact pill-rail segmented tab bar for Garage, Tracks, and Controls Studio. */
@Composable
internal fun CompactSegmentedTabs(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = RashAmber,
    selectedContentColor: Color = RashInk,
    icons: List<ImageVector>? = null,
    tagPrefix: String? = null
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = RashSurface,
        border = BorderStroke(1.dp, RashBorder),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .selectableGroup()
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            tabs.forEachIndexed { index, title ->
                val isSelected = index == selectedIndex
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) accentColor else Color.Transparent,
                    animationSpec = tween(durationMillis = 160),
                    label = "segTabBg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) selectedContentColor else TextSecondary,
                    animationSpec = tween(durationMillis = 160),
                    label = "segTabFg"
                )
                val tabIcon = if (icons != null && index < icons.size) icons[index] else null
                val tabShape = RoundedCornerShape(11.dp)

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 40.dp)
                        .clip(tabShape)
                        .background(bgColor)
                        .selectable(
                            selected = isSelected,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        )
                        .let { if (tagPrefix != null) it.testTag("${tagPrefix}_$index") else it }
                        .padding(horizontal = 6.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (tabIcon != null) {
                        Icon(
                            imageVector = tabIcon,
                            contentDescription = null,
                            tint = fgColor,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = if (isSelected) DisplayFontFamily else MaterialTheme.typography.labelSmall.fontFamily,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.45.sp
                        ),
                        color = fgColor,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
