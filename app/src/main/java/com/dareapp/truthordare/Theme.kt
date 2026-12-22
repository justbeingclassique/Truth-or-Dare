package com.dareapp.truthordare

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight

data class TierTheme(
    val bgTop: Color,
    val bgBottom: Color,
    val surface: Color,
    val primary: Color,
    val secondary: Color,
    val onPrimary: Color,
    val tagline: String
)

object Themes {
    val default = TierTheme(
        Color(0xFF0D0F1A), Color(0xFF181B30), Color(0xFF1F2340),
        Color(0xFF6366F1), Color(0xFF818CF8), Color.White,
        "Pick a type to set the mood"
    )

    val byTier: Map<String, TierTheme> = mapOf(
        "Real Life" to TierTheme(
            Color(0xFF07131B), Color(0xFF0E2B3C), Color(0xFF123447),
            Color(0xFF0EA5E9), Color(0xFF38BDF8), Color(0xFF04131C),
            "Real Life: honest, funny, no filter"
        ),
        "Nasty" to TierTheme(
            Color(0xFF0B1308), Color(0xFF17280F), Color(0xFF1E3314),
            Color(0xFF84CC16), Color(0xFFA3E635), Color(0xFF0A1404),
            "Nasty: gross, silly and shameless"
        ),
        "Naughty" to TierTheme(
            Color(0xFF1B0A15), Color(0xFF32102A), Color(0xFF3D1433),
            Color(0xFFEC4899), Color(0xFFF472B6), Color.White,
            "Naughty: flirty and cheeky"
        ),
        "Suggestive" to TierTheme(
            Color(0xFF110920), Color(0xFF211045), Color(0xFF2A1558),
            Color(0xFFA855F7), Color(0xFFC084FC), Color.White,
            "Suggestive: slow burn and innuendo"
        ),
        "Explicit" to TierTheme(
            Color(0xFF1A0408), Color(0xFF42091A), Color(0xFF52101F),
            Color(0xFFD7263D), Color(0xFFFF5A73), Color.White,
            "Explicit: deep red, no holding back"
        ),
        "Custom" to TierTheme(
            Color(0xFF160F04), Color(0xFF2E2008), Color(0xFF3A290B),
            Color(0xFFF59E0B), Color(0xFFFBBF24), Color(0xFF1A1203),
            "Custom: your own cards"
        )
    )

    fun of(tier: String?): TierTheme = byTier[tier] ?: default
}

@Composable
fun AppTheme(tier: String?, content: @Composable () -> Unit) {
    val t = Themes.of(tier)
    val spec = tween<Color>(durationMillis = 650)
    val bgTop by animateColorAsState(t.bgTop, spec, label = "bgTop")
    val bgBottom by animateColorAsState(t.bgBottom, spec, label = "bgBottom")
    val surface by animateColorAsState(t.surface, spec, label = "surface")
    val primary by animateColorAsState(t.primary, spec, label = "primary")
    val secondary by animateColorAsState(t.secondary, spec, label = "secondary")
    val onPrimary by animateColorAsState(t.onPrimary, spec, label = "onPrimary")

    val text = Color(0xFFF7F1F3)
    val scheme = darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        secondary = secondary,
        onSecondary = onPrimary,
        primaryContainer = primary.copy(alpha = 0.35f),
        onPrimaryContainer = text,
        secondaryContainer = primary.copy(alpha = 0.30f),
        onSecondaryContainer = text,
        background = bgTop,
        onBackground = text,
        surface = surface,
        onSurface = text,
        surfaceVariant = surface,
        onSurfaceVariant = Color(0xFFDDD3D8),
        surfaceContainerHigh = surface,
        surfaceContainerHighest = surface,
        outline = primary.copy(alpha = 0.7f),
        outlineVariant = primary.copy(alpha = 0.35f)
    )

    MaterialTheme(colorScheme = scheme, typography = AppTypography) {
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(bgTop, bgBottom)))) {
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = Color.Transparent,
                contentColor = text
            ) { content() }
        }
    }
}

// Inter is the open-source typeface closest to SF Pro (SF Pro itself can't be bundled in Android apps).
val AppFont = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_bold, FontWeight.ExtraBold)
)

private val baseTypography = Typography()

val AppTypography = Typography(
    displayLarge = baseTypography.displayLarge.copy(fontFamily = AppFont),
    displayMedium = baseTypography.displayMedium.copy(fontFamily = AppFont),
    displaySmall = baseTypography.displaySmall.copy(fontFamily = AppFont),
    headlineLarge = baseTypography.headlineLarge.copy(fontFamily = AppFont),
    headlineMedium = baseTypography.headlineMedium.copy(fontFamily = AppFont),
    headlineSmall = baseTypography.headlineSmall.copy(fontFamily = AppFont),
    titleLarge = baseTypography.titleLarge.copy(fontFamily = AppFont),
    titleMedium = baseTypography.titleMedium.copy(fontFamily = AppFont),
    titleSmall = baseTypography.titleSmall.copy(fontFamily = AppFont),
    bodyLarge = baseTypography.bodyLarge.copy(fontFamily = AppFont),
    bodyMedium = baseTypography.bodyMedium.copy(fontFamily = AppFont),
    bodySmall = baseTypography.bodySmall.copy(fontFamily = AppFont),
    labelLarge = baseTypography.labelLarge.copy(fontFamily = AppFont),
    labelMedium = baseTypography.labelMedium.copy(fontFamily = AppFont),
    labelSmall = baseTypography.labelSmall.copy(fontFamily = AppFont)
)
