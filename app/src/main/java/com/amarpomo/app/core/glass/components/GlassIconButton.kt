package com.amarpomo.app.core.glass.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.liquidGlass
import com.amarpomo.app.core.glass.rememberGlassSpring
import com.amarpomo.app.core.ui.rememberAmarHaptics

/** Circular liquid-glass icon button with a native-spring press scale. */
@Composable
fun GlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    size: Dp = 46.dp,
    iconSize: Dp = 22.dp,
    style: GlassStyle = GlassStyle.IconButton,
    tint: Color? = null,
    contentTint: Color? = null,
) {
    val palette = LocalGlassPalette.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by rememberGlassSpring(
        target = if (pressed && enabled) 0.9f else 1f,
        stiffness = 640f,
        dampingRatio = 0.66f,
    )
    val haptics = rememberAmarHaptics()
    val glass = Modifier.liquidGlass(shape = GlassShapes.Circle, style = style, tint = tint)

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                alpha = if (enabled) 1f else 0.38f
            }
            .size(size)
            .then(glass)
            .clickable(
                interactionSource = interaction,
                indication = null,
                enabled = enabled,
                role = Role.Button,
            ) {
                haptics.click()
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentTint ?: palette.content,
            modifier = Modifier.size(iconSize),
        )
    }
}
