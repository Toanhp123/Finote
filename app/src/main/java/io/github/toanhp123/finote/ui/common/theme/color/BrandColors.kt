package io.github.toanhp123.finote.ui.common.theme.color

import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.ui.graphics.Color

// Hand-built warm neutrals with a teal accent. Roles the app does not use keep their generated values.

internal val LightBrandScheme =
    lightColorScheme(
        primary = Color(0xFF006A6A),
        onPrimary = Color(0xFFFFFFFF),
        primaryContainer = Color(0xFFD7ECEA),
        onPrimaryContainer = Color(0xFF004F4F),
        inversePrimary = Color(0xFF80D5D4),
        secondary = Color(0xFF4A6363),
        onSecondary = Color(0xFFFFFFFF),
        secondaryContainer = Color(0xFFD7ECEA),
        onSecondaryContainer = Color(0xFF004F4F),
        tertiary = Color(0xFF4B607C),
        onTertiary = Color(0xFFFFFFFF),
        tertiaryContainer = Color(0xFFD3E4FF),
        onTertiaryContainer = Color(0xFF334863),
        background = Color(0xFFF6F6F3),
        onBackground = Color(0xFF141413),
        surface = Color(0xFFF6F6F3),
        onSurface = Color(0xFF141413),
        surfaceVariant = Color(0xFFECECE6),
        onSurfaceVariant = Color(0xFF5E5E58),
        surfaceTint = Color(0xFF006A6A),
        inverseSurface = Color(0xFF2E2E2B),
        inverseOnSurface = Color(0xFFF2F2EE),
        error = Color(0xFFBA1A1A),
        onError = Color(0xFFFFFFFF),
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF93000A),
        outline = Color(0xFF78786F),
        outlineVariant = Color(0xFFDCDCD5),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFFFFFFFF),
        surfaceDim = Color(0xFFF6F6F3),
        surfaceContainer = Color(0xFFF6F6F3),
        surfaceContainerHigh = Color(0xFFFFFFFF),
        surfaceContainerHighest = Color(0xFFECECE6),
        surfaceContainerLow = Color(0xFFFFFFFF),
        surfaceContainerLowest = Color(0xFFFFFFFF),
        primaryFixed = Color(0xFF9CF1F0),
        primaryFixedDim = Color(0xFF80D5D4),
        onPrimaryFixed = Color(0xFF002020),
        onPrimaryFixedVariant = Color(0xFF004F4F),
        secondaryFixed = Color(0xFFCCE8E7),
        secondaryFixedDim = Color(0xFFB0CCCB),
        onSecondaryFixed = Color(0xFF051F1F),
        onSecondaryFixedVariant = Color(0xFF324B4B),
        tertiaryFixed = Color(0xFFD3E4FF),
        tertiaryFixedDim = Color(0xFFB3C8E8),
        onTertiaryFixed = Color(0xFF041C35),
        onTertiaryFixedVariant = Color(0xFF334863),
    )

internal val DarkBrandScheme =
    darkColorScheme(
        primary = Color(0xFF5CCFC6),
        onPrimary = Color(0xFF003735),
        primaryContainer = Color(0xFF173A38),
        onPrimaryContainer = Color(0xFF9EEDE6),
        inversePrimary = Color(0xFF006A6A),
        secondary = Color(0xFFB0CCCB),
        onSecondary = Color(0xFF1B3534),
        secondaryContainer = Color(0xFF173A38),
        onSecondaryContainer = Color(0xFF9EEDE6),
        tertiary = Color(0xFFB3C8E8),
        onTertiary = Color(0xFF1C314B),
        tertiaryContainer = Color(0xFF334863),
        onTertiaryContainer = Color(0xFFD3E4FF),
        background = Color(0xFF121211),
        onBackground = Color(0xFFF2F2EE),
        surface = Color(0xFF121211),
        onSurface = Color(0xFFF2F2EE),
        surfaceVariant = Color(0xFF2E2E2B),
        onSurfaceVariant = Color(0xFFA5A59E),
        surfaceTint = Color(0xFF5CCFC6),
        inverseSurface = Color(0xFFE6E6E1),
        inverseOnSurface = Color(0xFF2E2E2B),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
        outline = Color(0xFF8E8E86),
        outlineVariant = Color(0xFF3A3A36),
        scrim = Color(0xFF000000),
        surfaceBright = Color(0xFF252522),
        surfaceDim = Color(0xFF121211),
        surfaceContainer = Color(0xFF121211),
        surfaceContainerHigh = Color(0xFF252522),
        surfaceContainerHighest = Color(0xFF2E2E2B),
        surfaceContainerLow = Color(0xFF1C1C1A),
        surfaceContainerLowest = Color(0xFF1C1C1A),
        primaryFixed = Color(0xFF9CF1F0),
        primaryFixedDim = Color(0xFF80D5D4),
        onPrimaryFixed = Color(0xFF002020),
        onPrimaryFixedVariant = Color(0xFF004F4F),
        secondaryFixed = Color(0xFFCCE8E7),
        secondaryFixedDim = Color(0xFFB0CCCB),
        onSecondaryFixed = Color(0xFF051F1F),
        onSecondaryFixedVariant = Color(0xFF324B4B),
        tertiaryFixed = Color(0xFFD3E4FF),
        tertiaryFixedDim = Color(0xFFB3C8E8),
        onTertiaryFixed = Color(0xFF041C35),
        onTertiaryFixedVariant = Color(0xFF334863),
    )

// Money colors: income, expense, transfer and warning.
internal val LightIncome = MoneyColorRole(Color(0xFF1B6D24), Color(0xFFFFFFFF), Color(0xFFA3F69C), Color(0xFF002204))
internal val DarkIncome = MoneyColorRole(Color(0xFF88D982), Color(0xFF003909), Color(0xFF005313), Color(0xFFA3F69C))

internal val LightExpense = MoneyColorRole(Color(0xFFBA1A1A), Color(0xFFFFFFFF), Color(0xFFFFDAD6), Color(0xFF410002))
internal val DarkExpense = MoneyColorRole(Color(0xFFFFB4AB), Color(0xFF690005), Color(0xFF93000A), Color(0xFFFFDAD6))

internal val LightTransfer = MoneyColorRole(Color(0xFF345CA8), Color(0xFFFFFFFF), Color(0xFFD9E2FF), Color(0xFF001A43))
internal val DarkTransfer = MoneyColorRole(Color(0xFFB0C6FF), Color(0xFF002D6E), Color(0xFF1A438F), Color(0xFFD9E2FF))

internal val LightWarning = MoneyColorRole(Color(0xFF8A5100), Color(0xFFFFFFFF), Color(0xFFFFDDB8), Color(0xFF2C1600))
internal val DarkWarning = MoneyColorRole(Color(0xFFFFB86B), Color(0xFF4A2800), Color(0xFF693C00), Color(0xFFFFDDB8))
