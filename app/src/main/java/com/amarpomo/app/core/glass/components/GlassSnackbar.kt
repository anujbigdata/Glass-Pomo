package com.amarpomo.app.core.glass.components

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.design.LocalGlassPalette
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.liquidGlass
import com.amarpomo.app.core.ui.AppIcons

/** Floating glass notification pill used by the app's `SnackbarHost`. */
@Composable
fun GlassSnackbar(
    message: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    val style = remember {
        GlassStyle.Pill.copy(
            surfaceOpacity = 0.58f,
            shadow = GlassStyle.Nav.shadow?.copy(radius = 18.dp),
        )
    }
    Row(
        modifier = modifier
            .liquidGlass(shape = GlassShapes.Pill, style = style, tint = palette.glassTintStrong)
            .padding(horizontal = 18.dp, vertical = 13.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = AppIcons.Sparkle,
            contentDescription = null,
            tint = palette.accentTertiary,
            modifier = Modifier.size(18.dp),
        )
        Spacer(Modifier.width(10.dp))
        Text(
            text = message,
            color = palette.content,
            style = MaterialTheme.typography.titleSmall,
        )
    }
}
