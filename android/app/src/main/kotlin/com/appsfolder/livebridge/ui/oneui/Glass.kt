package com.appsfolder.livebridge.ui.oneui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect

val OneUiGlassBlur: Dp = 24.dp

@Composable
fun oneUiGlassStyle(): HazeStyle {
    val c = OneUi.colors
    return HazeStyle(
        backgroundColor = c.background,
        tints = listOfNotNull(HazeTint(c.glass), if (c.isDark) HazeTint(c.glassTint) else null),
        blurRadius = OneUiGlassBlur,
        noiseFactor = 0f,
        fallbackTint = HazeTint(c.surface.copy(alpha = 0.92f)),
    )
}

@Composable
fun Modifier.oneUiGlass(
    hazeState: HazeState,
    shape: Shape,
    elevation: Dp = OneUiDimens.ElevationMd
): Modifier {
    val c = OneUi.colors
    val style = oneUiGlassStyle()
    val blurActive = LocalOneUiScreenPhase.current == OneUiScreenPhase.SETTLED
    return this
        .shadow(
            elevation = if (c.isDark) 0.dp else elevation,
            shape = shape,
            clip = false,
            ambientColor = Color.Black.copy(alpha = 0.06f),
            spotColor = Color.Black.copy(alpha = 0.10f),
        )
        .clip(shape)
        .hazeEffect(state = hazeState, style = style) {
            blurEnabled = blurActive
        }
        .border(
            width = 1.dp,
            shape = shape,
            brush = if (c.isDark) {
                Brush.verticalGradient(listOf(c.glassRim, Color.Transparent))
            } else {
                Brush.linearGradient(listOf(c.glassRim, c.glassRim))
            },
        )
}

@Composable
fun OneUiBottomEdgeVeil(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    height: Dp = OneUiDimens.EdgeVeilBottom
) {
    val bg = OneUi.colors.background
    val blurActive = LocalOneUiScreenPhase.current == OneUiScreenPhase.SETTLED
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .hazeEffect(state = hazeState) {
                blurEnabled = blurActive
                blurRadius = OneUiGlassBlur
                backgroundColor = bg
                fallbackTint = HazeTint(Color.Transparent)
                progressive = HazeProgressive.verticalGradient(startIntensity = 0f, endIntensity = 1f)
            }
            .background(
                Brush.verticalGradient(
                    0f to bg.copy(alpha = 0f),
                    0.6f to bg.copy(alpha = 0.55f),
                    1f to bg.copy(alpha = 0.92f)
                )
            )
    )
}

@Composable
fun OneUiTopEdgeVeil(hazeState: HazeState, modifier: Modifier = Modifier) {
    val bg = OneUi.colors.background
    val blurActive = LocalOneUiScreenPhase.current == OneUiScreenPhase.SETTLED
    Column(
        modifier
            .fillMaxWidth()
            .hazeEffect(state = hazeState) {
                blurEnabled = blurActive
                blurRadius = OneUiGlassBlur
                backgroundColor = bg
                fallbackTint = HazeTint(Color.Transparent)
                progressive = HazeProgressive.verticalGradient(startIntensity = 1f, endIntensity = 0f)
            }
            .background(
                Brush.verticalGradient(
                    0f to bg.copy(alpha = 0.9f),
                    0.5f to bg.copy(alpha = 0.6f),
                    1f to bg.copy(alpha = 0f)
                )
            )
    ) {
        Box(Modifier.windowInsetsTopHeight(WindowInsets.statusBars))
        Box(Modifier.height(OneUiDimens.EdgeVeilTopExtra))
    }
}
