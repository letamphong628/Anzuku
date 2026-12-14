package com.anzuku.toolkit.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.anzuku.toolkit.ui.theme.LocalIsAmoledTheme

/**
 * Custom Material 3 Bottom Navigation Bar supporting 5 or 6 tabs dynamically:
 * - Unselected items use muted monochrome translucent outlined icons & labels.
 * - Selected / pressed items render a translucent tinted pill overlay with smooth ripple while
 *   keeping both the icon and 1-line label crisp and readable.
 */
@Composable
fun AnzukuBottomBar(
    destinations: List<AnzukuDestination>,
    currentRoute: String?,
    onNavigate: (AnzukuDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    val isAmoled = LocalIsAmoledTheme.current
    val barColor = if (isAmoled) {
        Color(0xFF07090D)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = barColor,
        tonalElevation = if (isAmoled) 0.dp else 2.dp
    ) {
        Column(modifier = Modifier.navigationBarsPadding()) {
            HorizontalDivider(
                thickness = 0.5.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(
                    alpha = if (isAmoled) 0.35f else 0.45f
                )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(68.dp)
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                destinations.forEach { destination ->
                    val selected = currentRoute == destination.route
                    AnzukuBottomBarItem(
                        destination = destination,
                        selected = selected,
                        compactMode = destinations.size >= 6,
                        onClick = { onNavigate(destination) },
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}

@Composable
private fun AnzukuBottomBarItem(
    destination: AnzukuDestination,
    selected: Boolean,
    compactMode: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val isDarkSurface = colorScheme.surface.luminance() < 0.5f
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()

    val pillShape = RoundedCornerShape(18.dp)

    val targetPillColor = when {
        selected -> if (isDarkSurface) {
            colorScheme.primary.copy(alpha = 0.22f)
        } else {
            colorScheme.primaryContainer.copy(alpha = 0.48f)
        }
        isPressed -> colorScheme.primary.copy(alpha = 0.14f)
        else -> Color.Transparent
    }

    val targetOverlayTint = when {
        isPressed -> colorScheme.primary.copy(alpha = 0.12f)
        selected -> colorScheme.primary.copy(alpha = if (isDarkSurface) 0.08f else 0.06f)
        else -> Color.Transparent
    }

    val pillColor by animateColorAsState(
        targetValue = targetPillColor,
        animationSpec = tween(durationMillis = 180),
        label = "navPillColor"
    )
    val overlayTint by animateColorAsState(
        targetValue = targetOverlayTint,
        animationSpec = tween(durationMillis = 140),
        label = "navOverlayTint"
    )

    val iconTint by animateColorAsState(
        targetValue = if (selected || isPressed) {
            colorScheme.primary
        } else {
            colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "navIconTint"
    )

    val labelColor by animateColorAsState(
        targetValue = if (selected) {
            colorScheme.onSurface
        } else if (isPressed) {
            colorScheme.primary
        } else {
            colorScheme.onSurfaceVariant.copy(alpha = 0.62f)
        },
        animationSpec = tween(durationMillis = 180),
        label = "navLabelColor"
    )

    val label = stringResource(destination.labelRes)

    Box(
        modifier = modifier
            .clip(pillShape)
            .background(pillColor)
            .clickable(
                interactionSource = interactionSource,
                indication = ripple(
                    bounded = true,
                    color = colorScheme.primary
                ),
                role = Role.Tab,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 2.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = if (selected) destination.selectedIcon else destination.unselectedIcon,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = if (compactMode) 10.sp else 11.sp,
                    lineHeight = 12.sp,
                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
                ),
                color = labelColor,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Translucent pill overlay tint shown on selected/pressed states while preserving icon & text sharpness
        if (overlayTint != Color.Transparent) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(overlayTint)
            )
        }
    }
}
