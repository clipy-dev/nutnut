package dev.clipy.nutnut.ui.theme

import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import dev.clipy.nutnut.R

object Win98Colors {
    val desktop = Color(0xFF008080)
    val face = Color(0xFFC0C0C0)
    val faceLight = Color(0xFFDFDFDF)
    val white = Color(0xFFFFFFFF)
    val shadow = Color(0xFF808080)
    val frame = Color(0xFF0A0A0A)
    val navy = Color(0xFF000080)
    val navyLight = Color(0xFF1084D0)
    val text = Color(0xFF222222)
    val disabled = Color(0xFF808080)
    val canvas = Color(0xFFFFFFFF)
}

val LocalWinType = staticCompositionLocalOf { TextStyle.Default }

@Composable
fun NutNutTheme(content: @Composable () -> Unit) {
    val family = FontFamily(Font(R.font.cubic11))
    val type = TextStyle(
        fontFamily = family,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = Win98Colors.text,
    )
    CompositionLocalProvider(
        LocalWinType provides type,
        LocalTextSelectionColors provides TextSelectionColors(
            handleColor = Win98Colors.navy,
            backgroundColor = Win98Colors.navy.copy(alpha = 0.35f),
        ),
    ) {
        content()
    }
}
