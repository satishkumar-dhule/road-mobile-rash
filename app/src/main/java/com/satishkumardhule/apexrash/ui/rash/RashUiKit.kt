package com.satishkumardhule.apexrash.ui.rash

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CutCornerShape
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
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
import com.satishkumardhule.apexrash.ui.theme.RashGold
import com.satishkumardhule.apexrash.ui.theme.RashGoldBright
import com.satishkumardhule.apexrash.ui.theme.RashGoldSurface
import com.satishkumardhule.apexrash.ui.theme.RashGreen
import com.satishkumardhule.apexrash.ui.theme.RashGreenBorder
import com.satishkumardhule.apexrash.ui.theme.RashGreenSurface
import com.satishkumardhule.apexrash.ui.theme.RashInk
import com.satishkumardhule.apexrash.ui.theme.RashMagenta
import com.satishkumardhule.apexrash.ui.theme.RashMagentaSoft
import com.satishkumardhule.apexrash.ui.theme.RashMagentaSurface
import com.satishkumardhule.apexrash.ui.theme.RashNitroInk
import com.satishkumardhule.apexrash.ui.theme.RashSurface
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceElevated
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceGlass
import com.satishkumardhule.apexrash.ui.theme.RashSurfaceHighlight
import com.satishkumardhule.apexrash.ui.theme.RashVoid
import com.satishkumardhule.apexrash.ui.theme.TextMuted
import com.satishkumardhule.apexrash.ui.theme.TextPrimary
import com.satishkumardhule.apexrash.ui.theme.TextSecondary

/** Semantic tones mapped to Noir Asphalt / Signal Volt / Steel Ice / Emerald / Crimson tokens. */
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
    val shadowPlate: Color,
    val gradientStops: List<Color>
)

private fun rashTonePalette(tone: RashTone): RashTonePalette = when (tone) {
    RashTone.EMBER -> RashTonePalette(
        accent = RashMagenta,
        softText = RashMagentaSoft,
        surface = RashMagentaSurface,
        border = RashMagenta.copy(alpha = 0.72f),
        onSolid = RashInk,
        solidBorder = Color(0xFFF6FBA8),
        shadowPlate = Color(0x66000000),
        gradientStops = listOf(Color(0xFFD6E63A), RashMagenta, Color(0xFFECF774))
    )
    RashTone.NITRO -> RashTonePalette(
        accent = RashCyan,
        softText = RashCyanSoft,
        surface = RashCyanSurface,
        border = RashCyan.copy(alpha = 0.72f),
        onSolid = RashNitroInk,
        solidBorder = Color(0xFFC2F2FA),
        shadowPlate = Color(0x66000000),
        gradientStops = listOf(Color(0xFF39BCD1), RashCyan, Color(0xFF7AE1F0))
    )
    RashTone.GOLD -> RashTonePalette(
        accent = RashGold,
        softText = RashGoldBright,
        surface = RashGoldSurface,
        border = RashGold.copy(alpha = 0.72f),
        onSolid = RashInk,
        solidBorder = Color(0xFFFFE59E),
        shadowPlate = Color(0x66000000),
        gradientStops = listOf(Color(0xFFE0A938), RashGold, Color(0xFFFAD16B))
    )
    RashTone.EMERALD -> RashTonePalette(
        accent = RashGreen,
        softText = RashGreen,
        surface = RashGreenSurface,
        border = RashGreenBorder.copy(alpha = 0.72f),
        onSolid = RashNitroInk,
        solidBorder = Color(0xFFA0F0CA),
        shadowPlate = Color(0x66000000),
        gradientStops = listOf(RashGreenBorder, RashGreen)
    )
    RashTone.DANGER -> RashTonePalette(
        accent = RashCrimson,
        softText = RashCrimsonSoft,
        surface = RashDangerSurface,
        border = RashCrimson.copy(alpha = 0.75f),
        onSolid = TextPrimary,
        solidBorder = Color(0xFFFFA8B8),
        shadowPlate = Color(0x66000000),
        gradientStops = listOf(Color(0xFFD92B44), RashCrimson)
    )
    RashTone.NEUTRAL -> RashTonePalette(
        accent = TextSecondary,
        softText = TextPrimary,
        surface = RashSurfaceElevated,
        border = RashBorderBright,
        onSolid = RashVoid,
        solidBorder = RashBorderBright,
        shadowPlate = Color.Transparent,
        gradientStops = listOf(RashSurfaceHighlight, RashSurfaceElevated)
    )
}

/** Refined chamfered smoked-glass panel with subtle white hairline border. */
@Composable
internal fun GlassHairlineCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    bgColor: Color = RashSurfaceGlass,
    borderColor: Color = RashBorder,
    content: @Composable () -> Unit
) {
    val cut = cornerRadius.coerceAtMost(14.dp)
    val shape = remember(cut) {
        CutCornerShape(topStart = 0.dp, topEnd = cut, bottomEnd = 0.dp, bottomStart = cut)
    }
    Surface(
        shape = shape,
        color = bgColor,
        border = BorderStroke(1.dp, borderColor),
        modifier = modifier
    ) {
        content()
    }
}

/** Clean smoked-obsidian chamfered icon control button (>=48dp touch target). */
@Composable
internal fun RashPillIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    borderColor: Color = RashBorder,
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
    val shape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }

    IconButton(
        onClick = onClick,
        interactionSource = interactionSource,
        modifier = modifier
            .size(48.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(bgColor)
            .border(1.dp, borderColor, shape)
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

/** Sleek smoked-obsidian cash badge with restrained emerald indicator bar. */
@Composable
internal fun RashCashPill(
    formattedCash: String,
    modifier: Modifier = Modifier
) {
    val shape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }
    Surface(
        shape = shape,
        color = RashSurfaceGlass,
        border = BorderStroke(1.dp, RashBorder),
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 13.dp)
                    .background(RashGreen)
            )
            Spacer(modifier = Modifier.width(7.dp))
            Text(
                text = "$$formattedCash",
                style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                    fontSize = 15.sp,
                    letterSpacing = 0.7.sp
                ),
                color = TextPrimary,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Sleek Apex Crowns premium currency pill matching RashCashPill chamfered styling. */
@Composable
internal fun RashCrownPill(
    tokens: Int,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val shape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }
    Surface(
        shape = shape,
        color = RashSurfaceGlass,
        border = BorderStroke(1.dp, Color(0xFFFFD54F).copy(alpha = 0.55f)),
        modifier = modifier
            .heightIn(min = 40.dp)
            .let { if (onClick != null) it.clickable(onClick = onClick) else it }
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(width = 3.dp, height = 13.dp)
                    .background(Color(0xFFFFD54F))
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "★ $tokens",
                style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(
                    fontSize = 14.sp,
                    letterSpacing = 0.6.sp
                ),
                color = Color(0xFFFFD54F),
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

/** Signature chamfered primary CTA with subtle depth shadow and clean slanted sheen. */
@Composable
internal fun RashPrimaryCta(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    trailingIcon: ImageVector? = null,
    enabled: Boolean = true,
    height: Dp = 54.dp,
    fontSizeSp: Float = 18f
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
    height: Dp = 54.dp,
    tag: String? = null,
    pulseSheen: Boolean = false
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
        fontSizeSp = 18f,
        tag = tag,
        pulseSheen = pulseSheen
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
    tag: String?,
    pulseSheen: Boolean = false
) {
    val palette = rashTonePalette(tone)
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (pressed && enabled) 0.975f else 1f,
        animationSpec = spring(stiffness = Spring.StiffnessHigh),
        label = "primaryCtaScale"
    )
    val sheenState = if (pulseSheen && enabled) {
        val sheenTrans = rememberInfiniteTransition(label = "ctaSheen")
        sheenTrans.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.45f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "ctaSheenPhase"
        )
    } else {
        null
    }
    val shape = remember { CutCornerShape(topStart = 0.dp, topEnd = 12.dp, bottomEnd = 0.dp, bottomStart = 12.dp) }
    val bgBrush = remember(enabled, tone) {
        if (enabled) Brush.horizontalGradient(palette.gradientStops)
        else Brush.horizontalGradient(listOf(RashDisabledSurface, RashDisabledSurface))
    }
    val contentCol = if (enabled) palette.onSolid else RashDisabledInk
    val sheenPath = remember { Path() }

    Box(modifier = modifier) {
        // Subtle dark ground shadow plate for crisp lift without chromatic color clashes
        if (enabled) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .offset(y = 3.dp)
                    .clip(shape)
                    .background(palette.shadowPlate)
            )
        }

        Button(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = height.coerceAtLeast(48.dp))
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(shape)
                .background(bgBrush)
                .let { mod ->
                    if (enabled) {
                        mod.drawWithCache {
                            val stripeW = 8.dp.toPx()
                            val gap = 14.dp.toPx()
                            val slant = 12.dp.toPx()
                            val stripesPath = Path().apply {
                                for (i in 0..2) {
                                    val sx = size.width - 54.dp.toPx() + i * gap
                                    moveTo(sx + slant, 0f)
                                    lineTo(sx + slant + stripeW, 0f)
                                    lineTo(sx + stripeW, size.height)
                                    lineTo(sx, size.height)
                                    close()
                                }
                            }
                            val stripeCol = Color.Black.copy(alpha = 0.08f)
                            val highlightBrush = Brush.horizontalGradient(
                                listOf(Color.White.copy(alpha = 0.28f), Color.Transparent)
                            )
                            onDrawBehind {
                                drawPath(stripesPath, color = stripeCol)
                                drawRect(
                                    brush = highlightBrush,
                                    size = androidx.compose.ui.geometry.Size(size.width, 1.5.dp.toPx())
                                )
                            }
                        }
                    } else mod
                }
                .let { mod ->
                    if (sheenState != null) {
                        mod.drawWithContent {
                            drawContent()
                            val p = sheenState.value
                            val bandW = size.width * 0.14f
                            val slant = size.height * 0.42f
                            val x = p * size.width - bandW * 0.5f
                            sheenPath.reset()
                            sheenPath.moveTo(x + slant, 0f)
                            sheenPath.lineTo(x + slant + bandW, 0f)
                            sheenPath.lineTo(x + bandW, size.height)
                            sheenPath.lineTo(x, size.height)
                            sheenPath.close()
                            drawPath(
                                path = sheenPath,
                                color = Color.White.copy(alpha = 0.20f)
                            )
                        }
                    } else mod
                }
                .border(
                    width = 1.dp,
                    color = if (enabled) palette.solidBorder.copy(alpha = 0.55f) else RashBorderSubtle,
                    shape = shape
                )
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
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
            }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.weight(1f, fill = false)
            ) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.headlineMedium.copy(
                        fontFamily = DisplayFontFamily,
                        fontSize = fontSizeSp.sp,
                        letterSpacing = 2.4.sp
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
                            letterSpacing = 0.8.sp
                        ),
                        color = contentCol.copy(alpha = 0.82f),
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
}

/** Sharp chamfered stat chip for telemetry grids and podium breakdowns. */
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
    val shape = remember { CutCornerShape(topEnd = 8.dp, bottomStart = 8.dp) }
    Surface(
        shape = shape,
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
                    style = MaterialTheme.typography.labelMedium.merge(NumericTextStyle).copy(fontSize = 13.5.sp),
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
                        style = MaterialTheme.typography.titleLarge.merge(NumericTextStyle),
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

/** Angular cut-corner icon + label tile (>= 48dp touch target). */
@Composable
internal fun ActionIconBadge(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    accentColor: Color = RashCyan,
    contentColor: Color = TextPrimary,
    surfaceColor: Color = RashSurfaceElevated,
    borderColor: Color = RashBorder,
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
    val shape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }

    Surface(
        onClick = onClick,
        enabled = enabled,
        interactionSource = interactionSource,
        shape = shape,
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
                            .size(7.dp)
                            .background(RashCrimson)
                    )
                }
            }
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = DisplayFontFamily,
                    fontSize = 11.sp,
                    letterSpacing = 0.7.sp
                ),
                color = effectiveText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** Clean angled banner strip with razor-sharp progress line. */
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
    val shape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }
    val clampedProgress = progress?.coerceIn(0f, 1f)
    val minHeight = if (onClick != null) 48.dp else 30.dp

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
                        letterSpacing = 0.5.sp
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
                            fontSize = 12.sp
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
                        .background(RashVoid.copy(alpha = 0.7f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(clampedProgress)
                            .height(3.dp)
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

/** High-contrast chamfered tab switcher with consistent typography sizing across states. */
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
    val railShape = remember { CutCornerShape(topEnd = 10.dp, bottomStart = 10.dp) }
    val tabShape = remember { CutCornerShape(topEnd = 7.dp, bottomStart = 7.dp) }

    Surface(
        shape = railShape,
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
                    animationSpec = tween(durationMillis = 150),
                    label = "segTabBg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) selectedContentColor else TextSecondary,
                    animationSpec = tween(durationMillis = 150),
                    label = "segTabFg"
                )
                val tabIcon = if (icons != null && index < icons.size) icons[index] else null

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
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
                        Spacer(modifier = Modifier.width(5.dp))
                    }
                    Text(
                        text = title,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = DisplayFontFamily,
                            fontSize = 12.sp,
                            letterSpacing = 0.9.sp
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
