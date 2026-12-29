package com.virdim.zikir.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import com.virdim.zikir.data.AppTheme

private val LightColors = lightColorScheme(
    primary = Color(0xFF1F6F5B),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEBE0),
    onPrimaryContainer = Color(0xFF06291F),
    secondaryContainer = Color(0xFFE2EFE9),
    onSecondaryContainer = Color(0xFF12322A),
    background = Color(0xFFFAFAF7),
    surface = Color(0xFFFAFAF7),
    surfaceContainer = Color(0xFFF0F2ED),
    surfaceContainerHigh = Color(0xFFEAECE7),
    surfaceContainerHighest = Color(0xFFE4E7E1)
)

private val SepiaColors = lightColorScheme(
    primary = Color(0xFF7A4E21),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEBD5B3),
    onPrimaryContainer = Color(0xFF2E1B07),
    secondaryContainer = Color(0xFFE8D9BC),
    onSecondaryContainer = Color(0xFF33240F),
    background = Color(0xFFF4ECD8),
    onBackground = Color(0xFF3B2F1E),
    surface = Color(0xFFF4ECD8),
    onSurface = Color(0xFF3B2F1E),
    onSurfaceVariant = Color(0xFF5F503A),
    surfaceContainerLow = Color(0xFFF0E6CF),
    surfaceContainer = Color(0xFFEDE2C8),
    surfaceContainerHigh = Color(0xFFE8DCC0),
    surfaceContainerHighest = Color(0xFFE3D6B8)
)

private val AmoledColors = darkColorScheme(
    primary = Color(0xFF7FD6BC),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF12453A),
    onPrimaryContainer = Color(0xFFCDEBE0),
    secondaryContainer = Color(0xFF1D332C),
    onSecondaryContainer = Color(0xFFD5E8E0),
    background = Color.Black,
    onBackground = Color(0xFFE6E6E1),
    surface = Color.Black,
    onSurface = Color(0xFFE6E6E1),
    surfaceContainerLow = Color(0xFF0B0D0C),
    surfaceContainer = Color(0xFF101312),
    surfaceContainerHigh = Color(0xFF171B19),
    surfaceContainerHighest = Color(0xFF1E2321)
)

@Composable
fun VirdimTheme(theme: AppTheme, content: @Composable () -> Unit) {
    val colors = when (theme) {
        AppTheme.LIGHT -> LightColors
        AppTheme.SEPIA -> SepiaColors
        AppTheme.DARK -> AmoledColors
    }
    MaterialTheme(colorScheme = colors, content = content)
}

/** assets/fonts altındaki yazı tipini yükler; yoksa veya bozuksa sistem fontuna düşer. */
object ArabicFont {
    private val candidates = listOf("Amiri-Regular.ttf", "ScheherazadeNew-Regular.ttf")

    data class Result(val family: FontFamily, val name: String?)

    fun load(context: Context): Result {
        val files = runCatching { context.assets.list("fonts")?.toList() }.getOrNull().orEmpty()
        for (file in candidates.filter { it in files }) {
            val typeface = runCatching {
                Typeface.createFromAsset(context.assets, "fonts/$file")
            }.getOrNull()
            if (typeface != null) return Result(FontFamily(typeface), file.substringBefore('-'))
        }
        return Result(FontFamily.Default, null)
    }
}

@Composable
fun rememberArabicFont(): ArabicFont.Result {
    val context = LocalContext.current.applicationContext
    return remember { ArabicFont.load(context) }
}
