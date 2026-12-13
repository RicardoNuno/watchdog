package com.watchdog.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Tokens from design/wireframes-mode1.html. */
object Wd {
    val ground = Color(0xFFFAFAF8)
    val surface = Color(0xFFFFFFFF)
    val line = Color(0xFFE2E2DE)
    val tint = Color(0xFFECECE8)
    val ink = Color(0xFF1C1C1A)
    val muted = Color(0xFF5E5E58)
    val accent = Color(0xFF0F6B5F)
    val accentTint = Color(0xFFE3EFEC)
    val flag = Color(0xFF9A4A0B)
    val flagTint = Color(0xFFF6E9DD)

    val h1 = TextStyle(fontSize = 26.sp, lineHeight = 31.sp, fontWeight = FontWeight.SemiBold, color = ink)
    val body = TextStyle(fontSize = 15.sp, lineHeight = 22.5.sp, color = muted)
    val small = TextStyle(fontSize = 13.sp, lineHeight = 18.sp, color = muted)
    val label = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = ink)
    val itemName = TextStyle(fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium, color = ink)
}

/** The wireframes are light only. */
@Composable
fun WatchdogTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = lightColorScheme(
            primary = Wd.accent,
            onPrimary = Color.White,
            background = Wd.ground,
            onBackground = Wd.ink,
            surface = Wd.surface,
            onSurface = Wd.ink,
            onSurfaceVariant = Wd.muted,
            outline = Wd.line,
        ),
        content = content,
    )
}
