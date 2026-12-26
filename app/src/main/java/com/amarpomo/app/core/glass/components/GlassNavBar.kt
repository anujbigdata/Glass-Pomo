package com.amarpomo.app.core.glass.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.liquidGlass
import com.amarpomo.app.core.ui.rememberAmarHaptics
import kotlin.math.roundToInt

data class GlassNavTab(
    val label: String,
    val icon: ImageVector,
)

/**
 * Floating liquid-glass bottom navigation bar with a travelling glass selection pill.
 * The bar itself is liquid glass; the pill inside samples the ambient backdrop again,
 * so it reads as a brighter glass tile sliding along the bar.
 */
@Composable
fun GlassNavBar(
    tabs: List<GlassNavTab>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    require(tabs.isNotEmpty())
    val palette = LocalGlassPalette.current
    val haptics = rememberAmarHaptics()
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.coerceIn(0, tabs.lastIndex).toFloat(),
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 360f),
        label = "navPill",
    )
    val interactions = remember(tabs.size) { List(tabs.size) { MutableInteractionSource() } }

    // Brighter, more transparent travelling pill with a subtle lift shadow.
    val pillStyle = remember(palette.isDark) {
        GlassStyle.Pill.copy(
            surfaceOpacity = if (palette.isDark) 0.42f else 0.72f,
            shadow = com.amarpomo.app.core.glass.backdrop.shadow.Shadow.Default.copy(radius = 10.dp),
        )
    }
    val pillTint = Color.White

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(68.dp)
            .liquidGlass(shape = GlassShapes.NavBar, style = GlassStyle.Nav, tint = palette.glassTintStrong)
            .padding(6.dp)
    ) {
        val slotWidth = maxWidth / tabs.size
        val slotPx = constraints.maxWidth / tabs.size.toFloat()

        Box(
            modifier = Modifier
                .offset { IntOffset((slotPx * animatedIndex).roundToInt(), 0) }
                .width(slotWidth)
                .fillMaxHeight()
                .liquidGlass(shape = GlassShapes.Pill, style = pillStyle, tint = pillTint)
        )

        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val contentAlpha by animateFloatAsState(
                    targetValue = if (selected) 1f else 0.85f,
                    label = "tabAlpha",
                )
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(GlassShapes.Pill)
                        .clickable(
                            interactionSource = interactions[index],
                            indication = null,
                            role = Role.Tab,
                        ) {
                            if (!selected) haptics.tick()
                            onSelect(index)
                        },
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val tint = if (selected) palette.content else palette.contentMuted
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier
                            .size(22.dp)
                            .graphicsLayer { alpha = contentAlpha },
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = tab.label,
                        color = tint,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
