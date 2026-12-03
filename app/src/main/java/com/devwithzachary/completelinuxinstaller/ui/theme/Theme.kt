package com.devwithzachary.completelinuxinstaller.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

enum class AppThemeMode(val storageKey: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromStorageKey(key: String?): AppThemeMode {
            return entries.find { it.storageKey == key } ?: SYSTEM
        }
    }
}

enum class AppColorTheme(
    val storageKey: String,
    val label: String,
    val description: String,
    val accentPreviewColor: Color
) {
    CLASSIC("classic", "Classic", "Botanical Android Green", Color(0xFF3E6814)),
    BRONZE("bronze", "Bronze", "Warm burnished copper", Color(0xFFCD7F32)),
    SILVER("silver", "Silver", "Brushed platinum slate", Color(0xFFB8C8DC)),
    GOLD("gold", "Gold", "Radiant 24k gold", Color(0xFFF2C64B)),
    DIAMOND("diamond", "Diamond", "Crystalline sapphire cyan", Color(0xFF7CE8FF));

    companion object {
        fun fromStorageKey(key: String?): AppColorTheme {
            return entries.find { it.storageKey == key } ?: CLASSIC
        }
    }
}

@Composable
fun LinuxOnAndroidTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    colorTheme: AppColorTheme = AppColorTheme.CLASSIC,
    content: @Composable () -> Unit
) {
    val colorScheme = when (colorTheme) {
        AppColorTheme.BRONZE -> if (darkTheme) BronzeDarkColorScheme else BronzeLightColorScheme
        AppColorTheme.SILVER -> if (darkTheme) SilverDarkColorScheme else SilverLightColorScheme
        AppColorTheme.GOLD -> if (darkTheme) GoldDarkColorScheme else GoldLightColorScheme
        AppColorTheme.DIAMOND -> if (darkTheme) DiamondDarkColorScheme else DiamondLightColorScheme
        AppColorTheme.CLASSIC -> when {
            dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                val context = LocalContext.current
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            }
            darkTheme -> LoaDarkColorScheme
            else -> LoaLightColorScheme
        }
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val insetsController = WindowCompat.getInsetsController(window, view)
                insetsController.isAppearanceLightStatusBars = !darkTheme
                insetsController.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = LoaTypography,
        shapes = LoaShapes,
        content = content
    )
}
