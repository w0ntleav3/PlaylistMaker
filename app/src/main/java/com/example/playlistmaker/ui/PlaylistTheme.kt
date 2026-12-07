package com.example.playlistmaker.ui

import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import com.example.playlistmaker.data.ThemeMode

private val DarkColors =
    darkColorScheme(
        primary = Color(0xFFCCFF70),
        onPrimary = Color(0xFF183300),
        secondary = Color(0xFFCFBBFF),
        background = Color(0xFF10120F),
        surface = Color(0xFF171A15),
        surfaceVariant = Color(0xFF2B3026),
    )
private val LightColors =
    lightColorScheme(
        primary = Color(0xFF426900),
        onPrimary = Color.White,
        secondary = Color(0xFF695194),
        background = Color(0xFFF7F9F0),
        surface = Color(0xFFF7F9F0),
        surfaceVariant = Color(0xFFE3E8D8),
    )

@Composable
fun PlaylistTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark =
        when (mode) {
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
            ThemeMode.DARK -> true
            ThemeMode.LIGHT -> false
        }
    val activity = LocalContext.current as? ComponentActivity
    SideEffect {
        val transparent = android.graphics.Color.TRANSPARENT
        val style =
            if (dark) SystemBarStyle.dark(transparent)
            else SystemBarStyle.light(transparent, transparent)
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }
    MaterialTheme(colorScheme = if (dark) DarkColors else LightColors, content = content)
}
