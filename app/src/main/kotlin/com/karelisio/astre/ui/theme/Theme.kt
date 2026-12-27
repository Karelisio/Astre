package com.karelisio.astre.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalContext

/** Vrai en nuit rouge : tout ce qui est dessiné hors Material doit alors rester rouge sur noir. */
val LocalRedNight = staticCompositionLocalOf { false }

private val LocalSkyColors = staticCompositionLocalOf { DarkColors }

/** Couleurs des commandes posées sur le ciel : toujours sombres, un panneau clair y éblouirait. */
@Composable
fun OverSkyTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = LocalSkyColors.current, content = content)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun AstreTheme(redNight: Boolean = false, dynamicColor: Boolean = true, content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val colors = when {
        redNight -> RedNightColors
        dynamicColor -> if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        else -> if (dark) DarkColors else LightColors
    }
    val skyColors = if (redNight || dark) colors else if (dynamicColor) dynamicDarkColorScheme(context) else DarkColors
    CompositionLocalProvider(LocalRedNight provides redNight, LocalSkyColors provides skyColors) {
        MaterialExpressiveTheme(
            colorScheme = colors,
            motionScheme = MotionScheme.expressive(),
            typography = AstreTypography,
            content = content,
        )
    }
}
