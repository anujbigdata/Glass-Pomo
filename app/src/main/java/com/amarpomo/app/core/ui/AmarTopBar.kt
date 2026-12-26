package com.amarpomo.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.components.GlassIconButton

/**
 * Shared header: brand mark + screen subtitle on the left, liquid-glass toggle and
 * dark/light switch on the right.
 */
@Composable
fun AmarTopBar(
    subtitle: String,
    glassEnabled: Boolean,
    onToggleGlass: () -> Unit,
    darkTheme: Boolean,
    onToggleTheme: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(
                    Brush.linearGradient(
                        listOf(palette.accent, palette.accentSecondary, palette.accentTertiary)
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = AppIcons.Timer,
                contentDescription = null,
                tint = palette.onAccent,
                modifier = Modifier.size(22.dp),
            )
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "Amar Pomo",
                color = palette.content,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = subtitle,
                color = palette.contentMuted,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        GlassIconButton(
            icon = AppIcons.Sparkle,
            contentDescription = if (glassEnabled) "Turn off liquid glass" else "Turn on liquid glass",
            onClick = onToggleGlass,
            size = 44.dp,
            iconSize = 20.dp,
            style = GlassStyle.IconButton,
            contentTint = if (glassEnabled) palette.accent else palette.contentFaint,
        )
        Spacer(Modifier.width(8.dp))
        GlassIconButton(
            icon = if (darkTheme) AppIcons.LightMode else AppIcons.DarkMode,
            contentDescription = if (darkTheme) "Switch to light theme" else "Switch to dark theme",
            onClick = onToggleTheme,
            size = 44.dp,
            iconSize = 21.dp,
            style = GlassStyle.IconButton,
            contentTint = palette.content,
        )
    }
}
