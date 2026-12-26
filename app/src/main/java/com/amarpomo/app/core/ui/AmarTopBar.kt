package com.amarpomo.app.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import com.amarpomo.app.core.glass.components.GlassIconButton

/**
 * Shared header: screen subtitle on the left, dark/light switch on the right.
 * The liquid-glass toggle and brand block were removed; glass is always on.
 */
@Composable
fun AmarTopBar(
    subtitle: String,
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
        Spacer(Modifier.weight(1f))
        GlassIconButton(
            icon = if (darkTheme) AppIcons.LightMode else AppIcons.DarkMode,
            contentDescription = if (darkTheme) "Switch to light theme" else "Switch to dark theme",
            onClick = onToggleTheme,
            size = 44.dp,
            iconSize = 21.dp,
            style = com.amarpomo.app.core.glass.GlassStyle.IconButton,
            contentTint = palette.content,
        )
    }
}
