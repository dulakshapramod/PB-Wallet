package com.wallet.peoplesbank.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class AppThemeStyle(val label: String) {
    DEFAULT("Emerald"),
    OCEAN("Ocean"),
    PURPLE("Purple"),
    SUNSET("Sunset"),
    GOLD("Gold"),
    TEAL("Teal")
}

val BrandEmerald = Color(0xFF0E6B4F)
val BrandEmeraldDark = Color(0xFF094734)
val BrandGold = Color(0xFFE9A800)
val IncomeGreen = Color(0xFF137333)
val ExpenseRed = Color(0xFFB91C1C)
val SurfaceLight = Color(0xFFEEF3F0)
val CardLight = Color(0xFFFFFFFF)
val SurfaceDark = Color(0xFF0F1714)
val CardDark = Color(0xFF182420)

// ===== 1. Emerald (Default People's Bank) =====
private val DefaultLight = lightColorScheme(
    primary = BrandEmerald,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC7EBDD),
    onPrimaryContainer = Color(0xFF063C2C),
    secondary = BrandGold,
    onSecondary = Color(0xFF1E1A00),
    background = SurfaceLight,
    onBackground = Color(0xFF0C1B15),
    surface = CardLight,
    onSurface = Color(0xFF0C1B15),
    surfaceVariant = Color(0xFFDDE6E1),
    onSurfaceVariant = Color(0xFF40564D),
    error = ExpenseRed
)

private val DefaultDark = darkColorScheme(
    primary = Color(0xFF56C9A1),
    onPrimary = Color(0xFF003828),
    primaryContainer = Color(0xFF0B523C),
    onPrimaryContainer = Color(0xFFCDEEE2),
    secondary = Color(0xFFF6C445),
    onSecondary = Color(0xFF281E00),
    background = SurfaceDark,
    onBackground = Color(0xFFE6F0EC),
    surface = CardDark,
    onSurface = Color(0xFFE6F0EC),
    surfaceVariant = Color(0xFF22332D),
    onSurfaceVariant = Color(0xFFAFC1B9),
    error = Color(0xFFF87171)
)

// ===== 2. Ocean (Deep Royal Sapphire) =====
private val OceanLight = lightColorScheme(
    primary = Color(0xFF1D4ED8),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFFF59E0B),
    onSecondary = Color(0xFF241600),
    background = Color(0xFFEEF2FF),
    onBackground = Color(0xFF0F172A),
    surface = Color.White,
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFE0E7FF),
    onSurfaceVariant = Color(0xFF3B4D70),
    error = ExpenseRed
)

private val OceanDark = darkColorScheme(
    primary = Color(0xFF60A5FA),
    onPrimary = Color(0xFF0A2454),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF241600),
    background = Color(0xFF070F24),
    onBackground = Color(0xFFE8EEFF),
    surface = Color(0xFF111C38),
    onSurface = Color(0xFFE8EEFF),
    surfaceVariant = Color(0xFF1C2C52),
    onSurfaceVariant = Color(0xFFA8B9DB),
    error = Color(0xFFF87171)
)

// ===== 3. Royal Purple =====
private val PurpleLight = lightColorScheme(
    primary = Color(0xFF7C3AED),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFEDE9FE),
    onPrimaryContainer = Color(0xFF3B0764),
    secondary = Color(0xFF10B981),
    onSecondary = Color.White,
    background = Color(0xFFF5F3FF),
    onBackground = Color(0xFF1E1033),
    surface = Color.White,
    onSurface = Color(0xFF1E1033),
    surfaceVariant = Color(0xFFE4DDF7),
    onSurfaceVariant = Color(0xFF51406E),
    error = ExpenseRed
)

private val PurpleDark = darkColorScheme(
    primary = Color(0xFFA78BFA),
    onPrimary = Color(0xFF280659),
    primaryContainer = Color(0xFF4C1D95),
    onPrimaryContainer = Color(0xFFEDE9FE),
    secondary = Color(0xFF34D399),
    onSecondary = Color(0xFF003322),
    background = Color(0xFF0F081F),
    onBackground = Color(0xFFF0EBFF),
    surface = Color(0xFF1B1233),
    onSurface = Color(0xFFF0EBFF),
    surfaceVariant = Color(0xFF2A1E4D),
    onSurfaceVariant = Color(0xFFBBAEDB),
    error = Color(0xFFF87171)
)

// ===== 4. Sunset (Warm Plum / Coral Gold) =====
private val SunsetLight = lightColorScheme(
    primary = Color(0xFFBE185D),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFCE7F3),
    onPrimaryContainer = Color(0xFF701A3C),
    secondary = Color(0xFFF59E0B),
    onSecondary = Color(0xFF261800),
    background = Color(0xFFFFF5F7),
    onBackground = Color(0xFF24101A),
    surface = Color.White,
    onSurface = Color(0xFF24101A),
    surfaceVariant = Color(0xFFF5E1E8),
    onSurfaceVariant = Color(0xFF634050),
    error = ExpenseRed
)

private val SunsetDark = darkColorScheme(
    primary = Color(0xFFF472B6),
    onPrimary = Color(0xFF4A0724),
    primaryContainer = Color(0xFF6E1A3F),
    onPrimaryContainer = Color(0xFFFCE7F3),
    secondary = Color(0xFFFBBF24),
    onSecondary = Color(0xFF261800),
    background = Color(0xFF170B12),
    onBackground = Color(0xFFFAEBF1),
    surface = Color(0xFF24131D),
    onSurface = Color(0xFFFAEBF1),
    surfaceVariant = Color(0xFF361F2D),
    onSurfaceVariant = Color(0xFFD1AEB9),
    error = Color(0xFFF87171)
)

// ===== 5. Midnight Gold (Luxury Amber / Charcoal) =====
private val GoldLight = lightColorScheme(
    primary = Color(0xFFB45309),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFEF3C7),
    onPrimaryContainer = Color(0xFF451A03),
    secondary = Color(0xFF0F766E),
    onSecondary = Color.White,
    background = Color(0xFFFFFBEB),
    onBackground = Color(0xFF241A08),
    surface = Color.White,
    onSurface = Color(0xFF241A08),
    surfaceVariant = Color(0xFFF3E8C8),
    onSurfaceVariant = Color(0xFF5C4B2C),
    error = ExpenseRed
)

private val GoldDark = darkColorScheme(
    primary = Color(0xFFFBBF24),
    onPrimary = Color(0xFF2E1A00),
    primaryContainer = Color(0xFF593506),
    onPrimaryContainer = Color(0xFFFEF3C7),
    secondary = Color(0xFF2DD4BF),
    onSecondary = Color(0xFF002B27),
    background = Color(0xFF12100B),
    onBackground = Color(0xFFF7F1E3),
    surface = Color(0xFF1E1A12),
    onSurface = Color(0xFFF7F1E3),
    surfaceVariant = Color(0xFF2E281C),
    onSurfaceVariant = Color(0xFFC9BC9D),
    error = Color(0xFFF87171)
)

// ===== 6. Arctic Teal =====
private val TealLight = lightColorScheme(
    primary = Color(0xFF0F766E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCCFBF1),
    onPrimaryContainer = Color(0xFF042F2E),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    background = Color(0xFFF0FDFA),
    onBackground = Color(0xFF0C2422),
    surface = Color.White,
    onSurface = Color(0xFF0C2422),
    surfaceVariant = Color(0xFFD6EEEA),
    onSurfaceVariant = Color(0xFF3A5C59),
    error = ExpenseRed
)

private val TealDark = darkColorScheme(
    primary = Color(0xFF2DD4BF),
    onPrimary = Color(0xFF003632),
    primaryContainer = Color(0xFF0D4D48),
    onPrimaryContainer = Color(0xFFCCFBF1),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF00263A),
    background = Color(0xFF071716),
    onBackground = Color(0xFFE6F7F5),
    surface = Color(0xFF102524),
    onSurface = Color(0xFFE6F7F5),
    surfaceVariant = Color(0xFF1A3634),
    onSurfaceVariant = Color(0xFF9FBDB9),
    error = Color(0xFFF87171)
)

val LocalAppThemeStyle = staticCompositionLocalOf { AppThemeStyle.DEFAULT }

private fun colorSchemeFor(style: AppThemeStyle, darkTheme: Boolean): ColorScheme = when (style) {
    AppThemeStyle.DEFAULT -> if (darkTheme) DefaultDark else DefaultLight
    AppThemeStyle.OCEAN -> if (darkTheme) OceanDark else OceanLight
    AppThemeStyle.PURPLE -> if (darkTheme) PurpleDark else PurpleLight
    AppThemeStyle.SUNSET -> if (darkTheme) SunsetDark else SunsetLight
    AppThemeStyle.GOLD -> if (darkTheme) GoldDark else GoldLight
    AppThemeStyle.TEAL -> if (darkTheme) TealDark else TealLight
}

@Composable
@ReadOnlyComposable
fun currentThemeStyle(): AppThemeStyle = LocalAppThemeStyle.current

@Composable
@ReadOnlyComposable
fun brandCardGradient(): Brush {
    return when (LocalAppThemeStyle.current) {
        AppThemeStyle.DEFAULT -> Brush.linearGradient(listOf(BrandEmerald, BrandEmeraldDark))
        AppThemeStyle.OCEAN -> Brush.linearGradient(listOf(Color(0xFF2563EB), Color(0xFF0F2A75)))
        AppThemeStyle.PURPLE -> Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF3B0764)))
        AppThemeStyle.SUNSET -> Brush.linearGradient(listOf(Color(0xFFDB2777), Color(0xFF7C1D4B)))
        AppThemeStyle.GOLD -> Brush.linearGradient(listOf(Color(0xFFD97706), Color(0xFF593106)))
        AppThemeStyle.TEAL -> Brush.linearGradient(listOf(Color(0xFF0D9488), Color(0xFF064E4A)))
    }
}

@Composable
fun PBWalletTheme(
    darkTheme: Boolean = false,
    language: AppLanguage = AppLanguage.SINHALA,
    themeStyle: AppThemeStyle = AppThemeStyle.DEFAULT,
    content: @Composable () -> Unit
) {
    CompositionLocalProvider(
        LocalStrings provides stringsFor(language),
        LocalAppLanguage provides language,
        LocalAppThemeStyle provides themeStyle
    ) {
        MaterialTheme(
            colorScheme = colorSchemeFor(themeStyle, darkTheme),
            content = content
        )
    }
}

private val lkrNumberFormat = ThreadLocal.withInitial {
    NumberFormat.getNumberInstance(Locale.US).apply {
        minimumFractionDigits = 2
        maximumFractionDigits = 2
    }
}

private val dateTimeFormat = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMM yyyy • hh:mm a", Locale.getDefault())
}

private val shortDateFormat = ThreadLocal.withInitial {
    SimpleDateFormat("dd MMM", Locale.getDefault())
}

private val monthYearFormat = ThreadLocal.withInitial {
    SimpleDateFormat("MMMM yyyy", Locale.getDefault())
}

fun formatLkr(amount: Double): String {
    val sign = if (amount < 0) "-" else ""
    val formatted = lkrNumberFormat.get()!!.format(kotlin.math.abs(amount))
    return "${sign}Rs. $formatted"
}

fun formatDateTime(timestamp: Long): String = dateTimeFormat.get()!!.format(Date(timestamp))

fun formatShortDate(timestamp: Long): String = shortDateFormat.get()!!.format(Date(timestamp))

fun formatMonthYear(timestamp: Long): String = monthYearFormat.get()!!.format(Date(timestamp))
