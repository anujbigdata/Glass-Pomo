package com.amarpomo.app.core.glass.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.amarpomo.app.core.glass.GlassShapes
import com.amarpomo.app.core.glass.GlassStyle
import com.amarpomo.app.core.glass.liquidGlass

/** A rounded liquid-glass panel; content is drawn sharp above the tinted, refracted backdrop. */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    shape: CornerBasedShape = GlassShapes.Card,
    style: GlassStyle = GlassStyle.Card,
    tint: Color? = null,
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val glass = Modifier.liquidGlass(shape = shape, style = style, tint = tint)
    Box(
        modifier = modifier.then(glass).padding(contentPadding),
        content = content,
    )
}
