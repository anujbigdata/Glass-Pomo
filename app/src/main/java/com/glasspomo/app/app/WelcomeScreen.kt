package com.glasspomo.app.app

import android.content.res.Configuration.UI_MODE_NIGHT_YES
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.maxLengthTrim
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.glasspomo.app.R
import com.glasspomo.core.designsystem.theme.GlassPomoTheme
import com.glasspomo.core.designsystem.theme.SfProDisplayFontFamily
import com.glasspomo.core.designsystem.theme.SfProTextFontFamily
import com.kyant.capsule.ContinuousRoundedRectangle
import com.kyant.shapes.Capsule
import dev.liquiddroid.compose.GlassRecipe
import dev.liquiddroid.compose.GlassSettings
import dev.liquiddroid.compose.GlassSymbol
import dev.liquiddroid.compose.LiquidGlassHost
import dev.liquiddroid.compose.LiquidIcon
import dev.liquiddroid.compose.LiquidPane
import dev.liquiddroid.liquid.GlassAppearance
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val DeepNavyTop = Color(0xFF020715)
private val DeepNavyMid = Color(0xFF061B44)
private val CobaltBlueGlow = Color(0xFF0A2A6A)
private val DeepNavyBottom = Color(0xFF030818)
private val NeonElectricBlue = Color(0xFF1D4ED8)
private val NeonCyanRim = Color(0xFF0EA5E9)
private val NeonDeepPurple = Color(0xFF7C3AED)
private val NeonVioletBloom = Color(0xFFA855F7)
private val NeonWarmOrange = Color(0xFFFF5E1A)
private val NeonAmberHighlight = Color(0xFFFF9248)
private val NeonRoyalIndigo = Color(0xFF5B21B6)

private val InputBoxShape: Shape = ContinuousRoundedRectangle(22.dp)
private val ContinueButtonShape: Shape = Capsule()

/**
 * First-run onboarding UI set over a dark bluish gradient infused with deep purple and warm
 * orange neon blooms, refracted through frosted liquid-glass input and Continue controls.
 */
@Composable
internal fun WelcomeScreen(
    onContinue: (String) -> Unit,
    initialName: String = "",
) {
    val nameState = rememberTextFieldState(initialText = initialName)
    val normalizedName = nameState.text.toString().trim()
    val isReady = normalizedName.isNotEmpty()
    val continueIfValid = { if (isReady) onContinue(normalizedName) }
    val welcomeGlassSettings = remember {
        GlassSettings(
            appearance = GlassAppearance.Dark,
            reducedTransparency = false,
            refraction = true,
            adaptiveColor = false,
            diffusion = 0.28f,
            haptics = true,
        )
    }

    LiquidGlassHost(
        modifier = Modifier.fillMaxSize(),
        settings = welcomeGlassSettings,
        backdrop = {
            WelcomeAuroraBackground(
                modifier = Modifier.fillMaxSize(),
                animated = true,
            )
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .safeDrawingPadding()
                .padding(horizontal = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier
                    .widthIn(max = 400.dp)
                    .fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                WelcomeGlassEmblem()

                Spacer(Modifier.height(24.dp))

                Text(
                    text = stringResource(R.string.welcome_prompt),
                    color = Color.White,
                    style = MaterialTheme.typography.headlineLarge.copy(
                        fontFamily = SfProDisplayFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 27.sp,
                        lineHeight = 33.sp,
                        letterSpacing = (-0.5).sp,
                    ),
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(30.dp))

                WelcomeGlassInput(
                    state = nameState,
                    onSubmit = continueIfValid,
                )

                Spacer(Modifier.height(16.dp))

                FrostedContinueButton(
                    title = stringResource(R.string.welcome_continue),
                    enabled = isReady,
                    onClick = continueIfValid,
                )
            }
        }
    }
}

@Composable
private fun WelcomeGlassEmblem() {
    val emblemBorder = remember {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = 0.56f),
                NeonVioletBloom.copy(alpha = 0.42f),
                NeonAmberHighlight.copy(alpha = 0.44f),
                NeonCyanRim.copy(alpha = 0.30f),
            ),
        )
    }
    LiquidPane(
        modifier = Modifier
            .size(66.dp)
            .border(width = 1.dp, brush = emblemBorder, shape = Capsule()),
        recipe = GlassRecipe.RegularMedium,
        shape = Capsule(),
        alignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.White.copy(alpha = 0.22f),
                                0.55f to Color.Transparent,
                                1f to NeonDeepPurple.copy(alpha = 0.14f),
                            ),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            LiquidIcon(
                symbol = GlassSymbol.Named("clock"),
                contentDescription = null,
                size = 28.dp,
                tint = Color.White,
            )
        }
    }
}

@Composable
private fun WelcomeGlassInput(
    state: TextFieldState,
    onSubmit: () -> Unit,
) {
    var isFocused by remember { mutableStateOf(false) }
    val topRimAlpha = if (isFocused) 0.62f else 0.40f
    val accentRimAlpha = if (isFocused) 0.52f else 0.30f
    val rimBrush = remember(isFocused) {
        Brush.linearGradient(
            colors = listOf(
                Color.White.copy(alpha = topRimAlpha),
                NeonVioletBloom.copy(alpha = accentRimAlpha),
                NeonAmberHighlight.copy(alpha = accentRimAlpha),
                Color.White.copy(alpha = 0.18f),
            ),
        )
    }

    LiquidPane(
        modifier = Modifier
            .fillMaxWidth()
            .height(62.dp)
            .border(width = 1.dp, brush = rimBrush, shape = InputBoxShape),
        recipe = GlassRecipe.RegularLarge,
        shape = InputBoxShape,
        alignment = Alignment.CenterStart,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.White.copy(alpha = 0.15f),
                                0.45f to Color.Transparent,
                                1f to Color.White.copy(alpha = 0.04f),
                            ),
                        ),
                    )
                },
            contentAlignment = Alignment.CenterStart,
        ) {
            val inputTextStyle = TextStyle(
                fontFamily = SfProTextFontFamily,
                fontWeight = FontWeight.Normal,
                fontSize = 17.sp,
                lineHeight = 22.sp,
                letterSpacing = (-0.2).sp,
                color = Color.White,
            )
            BasicTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused }
                    .padding(horizontal = 20.dp),
                lineLimits = TextFieldLineLimits.SingleLine,
                inputTransformation = InputTransformation.maxLengthTrim(MAX_NAME_LENGTH),
                textStyle = inputTextStyle,
                cursorBrush = SolidColor(NeonAmberHighlight),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                onKeyboardAction = KeyboardActionHandler { onSubmit() },
                decorator = { innerTextField ->
                    Box(contentAlignment = Alignment.CenterStart) {
                        if (state.text.isEmpty()) {
                            Text(
                                text = stringResource(R.string.welcome_name_placeholder),
                                color = Color.White.copy(alpha = 0.60f),
                                style = inputTextStyle,
                            )
                        }
                        innerTextField()
                    }
                },
            )
        }
    }
}

@Composable
private fun FrostedContinueButton(
    title: String,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    val labelColor by animateColorAsState(
        targetValue = if (enabled) Color.White else Color.White.copy(alpha = 0.62f),
        animationSpec = tween(durationMillis = 180),
        label = "Continue label tint",
    )
    val rimBrush = remember(enabled) {
        if (enabled) {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.72f),
                    NeonVioletBloom.copy(alpha = 0.56f),
                    NeonAmberHighlight.copy(alpha = 0.64f),
                    Color.White.copy(alpha = 0.28f),
                ),
            )
        } else {
            Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = 0.34f),
                    NeonVioletBloom.copy(alpha = 0.22f),
                    NeonAmberHighlight.copy(alpha = 0.24f),
                    Color.White.copy(alpha = 0.14f),
                ),
            )
        }
    }
    val sheenTopAlpha = if (enabled) 0.26f else 0.14f
    val sheenBottomColor = if (enabled) {
        NeonWarmOrange.copy(alpha = 0.14f)
    } else {
        NeonDeepPurple.copy(alpha = 0.08f)
    }

    LiquidPane(
        modifier = Modifier
            .fillMaxWidth()
            .height(58.dp)
            .clip(ContinueButtonShape)
            .border(width = 1.2.dp, brush = rimBrush, shape = ContinueButtonShape)
            .semantics {
                role = Role.Button
                if (!enabled) disabled()
            },
        recipe = GlassRecipe.RegularLarge,
        shape = ContinueButtonShape,
        alignment = Alignment.Center,
        onClick = if (enabled) onClick else null,
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    drawRect(
                        brush = Brush.verticalGradient(
                            colorStops = arrayOf(
                                0f to Color.White.copy(alpha = sheenTopAlpha),
                                0.48f to Color.White.copy(alpha = 0.04f),
                                1f to sheenBottomColor,
                            ),
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
            ) {
                Text(
                    text = title,
                    color = labelColor,
                    style = TextStyle(
                        fontFamily = SfProTextFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 17.sp,
                        lineHeight = 22.sp,
                        letterSpacing = (-0.2).sp,
                    ),
                )
                Spacer(Modifier.width(8.dp))
                LiquidIcon(
                    symbol = GlassSymbol.Forward,
                    contentDescription = null,
                    size = 15.dp,
                    tint = labelColor,
                )
            }
        }
    }
}

@Composable
private fun WelcomeAuroraBackground(
    modifier: Modifier = Modifier,
    animated: Boolean = true,
) {
    var phase by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(animated) {
        if (!animated) return@LaunchedEffect
        var last = withFrameNanos { it }
        while (true) {
            val now = withFrameNanos { it }
            val dt = ((now - last) / 1_000_000_000f).coerceIn(0f, 0.05f)
            last = now
            phase = (phase + dt / 24f) % 1f
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val w = size.width
        val h = size.height
        val t = phase * 2f * PI.toFloat()

        // Smooth deep dark bluish diagonal base gradient.
        drawRect(
            brush = Brush.linearGradient(
                colorStops = arrayOf(
                    0f to DeepNavyTop,
                    0.38f to DeepNavyMid,
                    0.72f to CobaltBlueGlow,
                    1f to DeepNavyBottom,
                ),
                start = Offset(0f, 0f),
                end = Offset(w, h),
            ),
        )

        fun drawSoftGlow(color: Color, cx: Float, cy: Float, radius: Float, alpha: Float) {
            val center = Offset(cx, cy)
            val a = alpha.coerceIn(0f, 1f)
            drawCircle(
                brush = Brush.radialGradient(
                    colorStops = arrayOf(
                        0f to color.copy(alpha = a),
                        0.28f to color.copy(alpha = a * 0.62f),
                        0.55f to color.copy(alpha = a * 0.28f),
                        0.80f to color.copy(alpha = a * 0.08f),
                        1f to Color.Transparent,
                    ),
                    center = center,
                    radius = radius,
                ),
                radius = radius,
                center = center,
            )
        }

        // Cool electric blue top highlight keeping the bluish foundation luminous.
        drawSoftGlow(
            color = NeonElectricBlue,
            cx = w * (0.72f + 0.03f * cos(t)),
            cy = h * (0.20f + 0.02f * sin(t)),
            radius = w * 0.90f,
            alpha = 0.62f,
        )
        drawSoftGlow(
            color = NeonCyanRim,
            cx = w * (0.58f + 0.025f * sin(t + 0.7f)),
            cy = h * (0.30f + 0.02f * cos(t + 0.4f)),
            radius = w * 0.62f,
            alpha = 0.28f,
        )

        // Deep neon purple bloom wrapping left-to-center behind emblem and input card.
        drawSoftGlow(
            color = NeonDeepPurple,
            cx = w * (0.20f + 0.035f * sin(t)),
            cy = h * (0.36f + 0.025f * cos(t)),
            radius = w * 0.95f,
            alpha = 0.72f,
        )
        drawSoftGlow(
            color = NeonVioletBloom,
            cx = w * (0.28f + 0.025f * cos(t + 1.1f)),
            cy = h * (0.44f + 0.02f * sin(t + 0.9f)),
            radius = w * 0.58f,
            alpha = 0.40f,
        )

        // Warm neon orange bloom illuminating the lower-right glass rims and Continue button.
        drawSoftGlow(
            color = NeonWarmOrange,
            cx = w * (0.84f + 0.035f * cos(t + 1.4f)),
            cy = h * (0.64f + 0.025f * sin(t + 1.1f)),
            radius = w * 0.86f,
            alpha = 0.68f,
        )
        drawSoftGlow(
            color = NeonAmberHighlight,
            cx = w * (0.76f + 0.025f * sin(t + 2.0f)),
            cy = h * (0.58f + 0.02f * cos(t + 1.7f)),
            radius = w * 0.52f,
            alpha = 0.36f,
        )

        // Deep purple bottom-left anchor to keep depth rich beneath the pill dock zone.
        drawSoftGlow(
            color = NeonRoyalIndigo,
            cx = w * (0.16f + 0.025f * sin(t + 2.4f)),
            cy = h * (0.82f + 0.02f * cos(t + 2.1f)),
            radius = w * 0.78f,
            alpha = 0.54f,
        )
    }
}

private const val MAX_NAME_LENGTH = 48

@Preview(name = "Welcome Empty", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun WelcomeEmptyPreview() {
    GlassPomoTheme(darkTheme = true) {
        WelcomeScreen(onContinue = {})
    }
}

@Preview(name = "Welcome Filled", uiMode = UI_MODE_NIGHT_YES)
@Composable
private fun WelcomeFilledPreview() {
    GlassPomoTheme(darkTheme = true) {
        WelcomeScreen(onContinue = {}, initialName = "Anuj")
    }
}
