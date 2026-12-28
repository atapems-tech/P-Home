package com.example.ui.components

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.LocalGlassColors
import com.example.ui.theme.LocalUiAppearance

data class LiquidGlassTabItem(
    val label: String,
    val testTag: String,
    val icon: ImageVector? = null,
    val badgeText: String? = null
)

/**
 * Shared RTL direction-aware transition for Liquid Glass tab panels.
 * Respects [LocalUiAppearance.current.animationsEnabled] cleanly.
 */
fun AnimatedContentTransitionScope<Int>.liquidTabTransitionSpec(
    isRtl: Boolean,
    animationsEnabled: Boolean
): ContentTransform {
    if (!animationsEnabled) {
        return EnterTransition.None.togetherWith(ExitTransition.None)
    }
    val dir = if (targetState > initialState) {
        if (isRtl) -1 else 1
    } else {
        if (isRtl) 1 else -1
    }
    return (fadeIn(tween(220)) +
        scaleIn(initialScale = 0.985f, animationSpec = tween(220)) +
        slideInHorizontally(tween(260)) { full -> dir * (full / 10) })
        .togetherWith(
            fadeOut(tween(140)) +
                slideOutHorizontally(tween(180)) { full -> -dir * (full / 12) }
        )
}

/**
 * Translucent Liquid Glass segmented control featuring a spring-driven sliding active capsule.
 * Uses RTL-aware [Modifier.offset] so index 0 aligns at the logical start (right in Persian RTL).
 */
@Composable
fun LiquidGlassSegmentedBar(
    items: List<LiquidGlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    height: Dp = 52.dp,
    labelFontSize: TextUnit = 12.sp,
    horizontalItemPadding: Dp = 6.dp
) {
    if (items.isEmpty()) return
    val glass = LocalGlassColors.current
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)
    val outerShape = RoundedCornerShape(999.dp)
    val pillShape = RoundedCornerShape(999.dp)

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = height)
            .liquidGlassSurface(
                shape = outerShape,
                tier = GlassTier.FLOATING,
                elevation = 5.dp,
                borderWidth = 1.dp
            )
            .padding(4.dp)
    ) {
        val segmentWidth = maxWidth / items.size
        val targetOffset = segmentWidth * safeIndex
        val animatedOffset by animateDpAsState(
            targetValue = targetOffset,
            animationSpec = if (animationsEnabled) {
                spring(dampingRatio = 0.76f, stiffness = Spring.StiffnessMediumLow)
            } else {
                tween(0)
            },
            label = "liquid_segmented_pill_offset"
        )

        val pillBrush = Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.primary,
                MaterialTheme.colorScheme.primary.copy(alpha = 0.86f)
            ),
            start = Offset.Zero,
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )

        Box(
            modifier = Modifier
                .offset(x = animatedOffset)
                .width(segmentWidth)
                .height((height - 8.dp).coerceAtLeast(44.dp))
                .shadow(
                    elevation = 6.dp,
                    shape = pillShape,
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.40f)
                )
                .clip(pillShape)
                .background(brush = pillBrush, shape = pillShape)
                .border(
                    width = 0.8.dp,
                    brush = Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = if (glass.isDark) 0.45f else 0.72f),
                            Color.White.copy(alpha = 0.12f)
                        )
                    ),
                    shape = pillShape
                )
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height((height - 8.dp).coerceAtLeast(44.dp)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == safeIndex
                val interactionSource = remember(item.testTag) { MutableInteractionSource() }
                val labelColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = tween(durationMillis = if (animationsEnabled) 180 else 0),
                    label = "liquid_segmented_label_color"
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .heightIn(min = 48.dp)
                        .clip(pillShape)
                        .pressScaleFeedback(
                            interactionSource = interactionSource,
                            pressedScale = 0.94f,
                            hoverScale = 1.0f
                        )
                        .clickable(
                            interactionSource = interactionSource,
                            indication = LocalIndication.current,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        )
                        .semantics { selected = isSelected }
                        .testTag(item.testTag)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = horizontalItemPadding)
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = labelColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            fontSize = labelFontSize,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = labelColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

/**
 * Horizontally scrollable Liquid Glass pill tab bar for screens with 5–6 rich tabs
 * (e.g. ManagerFinanceScreen ledger / charge / charts / automation / settlement).
 */
@Composable
fun LiquidGlassScrollableTabBar(
    items: List<LiquidGlassTabItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty()) return
    val glass = LocalGlassColors.current
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val safeIndex = selectedIndex.coerceIn(0, items.lastIndex)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .liquidGlassSurface(
                shape = RoundedCornerShape(999.dp),
                tier = GlassTier.FLOATING,
                elevation = 4.dp,
                borderWidth = 1.dp
            )
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items.forEachIndexed { index, item ->
                val isSelected = index == safeIndex
                val interactionSource = remember(item.testTag) { MutableInteractionSource() }
                val bgColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                    animationSpec = tween(durationMillis = if (animationsEnabled) 200 else 0),
                    label = "liquid_scroll_tab_bg"
                )
                val fgColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(durationMillis = if (animationsEnabled) 180 else 0),
                    label = "liquid_scroll_tab_fg"
                )
                val border = if (isSelected) {
                    BorderStroke(0.9.dp, Color.White.copy(alpha = if (glass.isDark) 0.42f else 0.72f))
                } else {
                    null
                }
                Surface(
                    onClick = { onSelect(index) },
                    interactionSource = interactionSource,
                    shape = RoundedCornerShape(999.dp),
                    color = bgColor,
                    contentColor = fgColor,
                    border = border,
                    shadowElevation = if (isSelected) 5.dp else 0.dp,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .pressScaleFeedback(interactionSource = interactionSource, pressedScale = 0.94f)
                        .semantics {
                            selected = isSelected
                            contentDescription = if (!item.badgeText.isNullOrBlank()) {
                                "${item.label} (${item.badgeText})"
                            } else {
                                item.label
                            }
                        }
                        .testTag(item.testTag)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (item.icon != null) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = null,
                                tint = fgColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = item.label,
                            fontSize = 12.sp,
                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                            color = fgColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!item.badgeText.isNullOrBlank()) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.22f)
                                } else {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                }
                            ) {
                                Text(
                                    text = item.badgeText,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Frosted Liquid Glass quick-search bar with animated clear button and 48.dp touch target.
 */
@Composable
fun LiquidGlassSearchField(
    query: String,
    onQueryChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    inputTestTag: String? = null
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        placeholder = {
            Text(
                text = placeholder,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        },
        leadingIcon = {
            Icon(
                imageVector = Icons.Default.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        },
        trailingIcon = if (query.isNotBlank()) {
            {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "پاک کردن جستجو",
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else null,
        singleLine = true,
        shape = RoundedCornerShape(18.dp),
        colors = liquidGlassTextFieldColors(),
        modifier = modifier
            .fillMaxWidth()
            .then(if (inputTestTag != null) Modifier.testTag(inputTestTag) else Modifier)
    )
}

/**
 * Calm pulsing presence dot embedded inside hero role badges to communicate live synced state.
 */
@Composable
fun LiquidGlassStatusPulseDot(
    color: Color,
    isLive: Boolean = true,
    size: Dp = 7.dp,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    val pulse = if (animationsEnabled && isLive) {
        val infinite = rememberInfiniteTransition(label = "status_pulse_dot")
        val value by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1_800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "dot_pulse_progress"
        )
        value
    } else {
        0f
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size * 2.1f)
    ) {
        if (animationsEnabled && isLive) {
            Box(
                modifier = Modifier
                    .size(size)
                    .graphicsLayer {
                        val s = 1f + pulse * 1.15f
                        scaleX = s
                        scaleY = s
                        alpha = (1f - pulse) * 0.55f
                    }
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(color)
        )
    }
}

/**
 * Smooth vertical crossfade for financial figures and KPI counts when values update.
 */
@Composable
fun LiquidGlassAnimatedText(
    text: String,
    style: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.ExtraBold,
    maxLines: Int = 1,
    overflow: TextOverflow = TextOverflow.Ellipsis,
    modifier: Modifier = Modifier
) {
    val animationsEnabled = LocalUiAppearance.current.animationsEnabled
    if (!animationsEnabled) {
        Text(
            text = text,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow,
            modifier = modifier
        )
        return
    }
    AnimatedContent(
        targetState = text,
        transitionSpec = {
            (fadeIn(tween(200)) + slideInVertically(tween(220)) { it / 3 })
                .togetherWith(fadeOut(tween(130)) + slideOutVertically(tween(130)) { -it / 4 })
        },
        label = "liquid_animated_metric_text",
        modifier = modifier
    ) { current ->
        Text(
            text = current,
            style = style,
            color = color,
            fontWeight = fontWeight,
            maxLines = maxLines,
            overflow = overflow
        )
    }
}
