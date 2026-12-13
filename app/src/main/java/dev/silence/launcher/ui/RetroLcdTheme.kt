package dev.silence.launcher.ui

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

enum class RetroThemeId(val label: String, val isLight: Boolean) {
    AMBER_LCD("AMBER LCD", false),
    GREEN_TERMINAL("GREEN TERM", false),
    PAPER("PAPER", true),
    ICE("ICE", true),
    BACKLIGHT("BACKLIGHT", true)
}

data class RetroPaletteSpec(
    val id: RetroThemeId,
    val colorScheme: ColorScheme,
    val wallpaperColor: Color
)

fun paletteFor(themeId: RetroThemeId): RetroPaletteSpec = when (themeId) {
    RetroThemeId.AMBER_LCD -> RetroPaletteSpec(
        id = themeId,
        colorScheme = darkColorScheme(
            primary = Color(0xFFFFB000),
            onPrimary = Color(0xFF140E00),
            background = Color(0xFF0D0B06),
            onBackground = Color(0xFFFFC847),
            surface = Color(0xFF17130A),
            onSurface = Color(0xFFFFC847),
            surfaceVariant = Color(0xFF241D0E),
            onSurfaceVariant = Color(0xFFD9A638),
            outline = Color(0xFF7A5A16)
        ),
        wallpaperColor = Color(0xFF0D0B06)
    )

    RetroThemeId.GREEN_TERMINAL -> RetroPaletteSpec(
        id = themeId,
        colorScheme = darkColorScheme(
            primary = Color(0xFF4CFF72),
            onPrimary = Color(0xFF041A08),
            background = Color(0xFF061108),
            onBackground = Color(0xFF76FF94),
            surface = Color(0xFF0C1C0F),
            onSurface = Color(0xFF76FF94),
            surfaceVariant = Color(0xFF142B18),
            onSurfaceVariant = Color(0xFF4BD469),
            outline = Color(0xFF266334)
        ),
        wallpaperColor = Color(0xFF061108)
    )

    RetroThemeId.PAPER -> RetroPaletteSpec(
        id = themeId,
        colorScheme = lightColorScheme(
            primary = Color(0xFF1B1B18),
            onPrimary = Color(0xFFF6F2E7),
            background = Color(0xFFF6F2E7),
            onBackground = Color(0xFF161613),
            surface = Color(0xFFEDE7D6),
            onSurface = Color(0xFF161613),
            surfaceVariant = Color(0xFFE2DAC4),
            onSurfaceVariant = Color(0xFF3A3832),
            outline = Color(0xFF6B6557)
        ),
        wallpaperColor = Color(0xFFF6F2E7)
    )

    RetroThemeId.ICE -> RetroPaletteSpec(
        id = themeId,
        colorScheme = lightColorScheme(
            primary = Color(0xFF0B3C5D),
            onPrimary = Color(0xFFEBF6FC),
            background = Color(0xFFEBF6FC),
            onBackground = Color(0xFF08273D),
            surface = Color(0xFFD9EDF8),
            onSurface = Color(0xFF08273D),
            surfaceVariant = Color(0xFFC5E3F3),
            onSurfaceVariant = Color(0xFF16486B),
            outline = Color(0xFF3E769E)
        ),
        wallpaperColor = Color(0xFFEBF6FC)
    )

    RetroThemeId.BACKLIGHT -> RetroPaletteSpec(
        id = themeId,
        colorScheme = lightColorScheme(
            primary = Color(0xFF0E3A2F),
            onPrimary = Color(0xFFDFF3EA),
            background = Color(0xFFDFF3EA),
            onBackground = Color(0xFF09261E),
            surface = Color(0xFFCBE8DC),
            onSurface = Color(0xFF09261E),
            surfaceVariant = Color(0xFFB5DEC9),
            onSurfaceVariant = Color(0xFF1B5243),
            outline = Color(0xFF3C7A68)
        ),
        wallpaperColor = Color(0xFFDFF3EA)
    )
}

private val RetroMonoTypography = Typography(
    titleLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = 1.sp
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        letterSpacing = 0.5.sp
    )
)

@Composable
fun RetroLcdTheme(
    themeId: RetroThemeId = RetroThemeId.AMBER_LCD,
    content: @Composable () -> Unit
) {
    val spec = paletteFor(themeId)
    MaterialTheme(
        colorScheme = spec.colorScheme,
        typography = RetroMonoTypography,
        content = content
    )
}

object RetroWallpaperApplier {
    suspend fun applySolidColorWallpaper(context: Context, color: Color): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val wm = WallpaperManager.getInstance(context.applicationContext)
                val bitmap = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(color.toArgb())
                wm.setBitmap(bitmap)
                bitmap.recycle()
            }
        }
}
