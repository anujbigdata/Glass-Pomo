package com.glasspomo.core.designsystem.components

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.glasspomo.core.designsystem.theme.GlassPomoTheme
import com.glasspomo.core.designsystem.theme.GlassPomoThemeStyle
import com.glasspomo.core.designsystem.theme.LocalGlassPalette
import com.kyant.shapes.Capsule
import dev.liquiddroid.compose.GlassRecipe
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidIcon
import dev.liquiddroid.compose.LiquidPane

/** Floating LiquidDroid capsule banner used for transient confirmation and error feedback. */
@Composable
fun LiquidSnackbarBanner(
    message: String,
    modifier: Modifier = Modifier,
) {
    val palette = LocalGlassPalette.current
    LiquidPane(
        modifier = modifier,
        recipe = GlassRecipe.RegularMedium,
        shape = Capsule(),
        alignment = Alignment.Center,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            LiquidIcon(
                symbol = GlassSymbol.Check,
                contentDescription = null,
                size = 18.dp,
                tint = palette.accent,
            )
            Text(
                text = message,
                color = palette.content,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
            )
        }
    }
}

@Preview(name = "Banner Light")
@Preview(name = "Banner Dark", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun LiquidSnackbarBannerPreview() {
    GlassPomoTheme {
        LiquidSnackbarBanner(message = "Session saved · 00:01:14")
    }
}

@Preview(name = "Banner Long Text Obsidian", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun LiquidSnackbarBannerLongPreview() {
    GlassPomoTheme(darkTheme = true, themeStyle = GlassPomoThemeStyle.OBSIDIAN) {
        LiquidSnackbarBanner(message = "Imported 48 pomodoro sessions from backup file")
    }
}
