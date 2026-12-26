package com.amarpomo.app.core.glass.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassDefaults
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.liquidGlass
import com.amarpomo.app.core.ui.rememberAmarHaptics
import kotlin.math.roundToInt

/**
 * A segmented control with a travelling liquid-glass thumb. The track is a plain
 * translucent container (cheap); the thumb samples the ambient backdrop and springs
 * between slots.
 */
@Composable
fun <T> GlassSegmentedControl(
    options: List<T>,
    selected: T,
    onSelect: (T) -> Unit,
    label: (T) -> String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val palette = LocalGlassPalette.current
    val haptics = rememberAmarHaptics()
    val selectedIndex = options.indexOf(selected).coerceAtLeast(0)
    val animatedIndex by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(dampingRatio = 0.78f, stiffness = 420f),
        label = "segmentThumb",
    )
    val interactions = remember(options.size) { List(options.size) { MutableInteractionSource() } }
    val thumbStyle = remember(palette.isDark) {
        GlassStyle.Pill.copy(
            surfaceOpacity = if (palette.isDark) 0.42f else 0.72f,
            shadow = null,
        )
    }
    val thumbTint = Color.White

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(GlassShapes.SegmentTrack)
            .background(palette.track, GlassShapes.SegmentTrack)
            .border(GlassDefaults.EdgeWidth, palette.divider, GlassShapes.SegmentTrack)
            .padding(4.dp)
    ) {
        val slotWidth = maxWidth / options.size
        val slotPx = constraints.maxWidth / options.size.toFloat()

        Box(
            modifier = Modifier
                .offset { IntOffset((slotPx * animatedIndex).roundToInt(), 0) }
                .width(slotWidth)
                .fillMaxHeight()
                .liquidGlass(shape = GlassShapes.SegmentThumb, style = thumbStyle, tint = thumbTint)
        )

        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, option ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(
                            interactionSource = interactions[index],
                            indication = null,
                            enabled = enabled,
                            role = Role.Tab,
                        ) {
                            if (!isSelected) haptics.tick()
                            onSelect(option)
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label(option),
                        color = if (isSelected) palette.content else palette.contentMuted,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Clip,
                    )
                }
            }
        }
    }
}
