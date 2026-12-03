package com.devwithzachary.completelinuxinstaller.ui.theme

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.annotation.DrawableRes
import com.devwithzachary.completelinuxinstaller.R

object AppIconManager {

    private val aliasSuffixByTheme = mapOf(
        AppColorTheme.CLASSIC to "MainActivityDefault",
        AppColorTheme.BRONZE to "MainActivityBronze",
        AppColorTheme.SILVER to "MainActivitySilver",
        AppColorTheme.GOLD to "MainActivityGold",
        AppColorTheme.DIAMOND to "MainActivityDiamond"
    )

    fun applyAppIcon(context: Context, theme: AppColorTheme) {
        val targetAlias = aliasSuffixByTheme[theme] ?: return
        runCatching {
            val pm = context.packageManager
            val packageName = context.packageName
            val targetComponent = ComponentName(packageName, "$packageName.$targetAlias")

            // Enable the target launcher alias first so the launcher always sees at least one active alias.
            if (pm.getComponentEnabledSetting(targetComponent) != PackageManager.COMPONENT_ENABLED_STATE_ENABLED) {
                pm.setComponentEnabledSetting(
                    targetComponent,
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP
                )
            }

            aliasSuffixByTheme.values.forEach { aliasSuffix ->
                if (aliasSuffix != targetAlias) {
                    val component = ComponentName(packageName, "$packageName.$aliasSuffix")
                    if (pm.getComponentEnabledSetting(component) != PackageManager.COMPONENT_ENABLED_STATE_DISABLED) {
                        pm.setComponentEnabledSetting(
                            component,
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP
                        )
                    }
                }
            }
        }
    }

    @DrawableRes
    fun backgroundDrawableRes(theme: AppColorTheme): Int = when (theme) {
        AppColorTheme.CLASSIC -> R.drawable.ic_launcher_background
        AppColorTheme.BRONZE -> R.drawable.ic_launcher_background_bronze
        AppColorTheme.SILVER -> R.drawable.ic_launcher_background_silver
        AppColorTheme.GOLD -> R.drawable.ic_launcher_background_gold
        AppColorTheme.DIAMOND -> R.drawable.ic_launcher_background_diamond
    }

    @DrawableRes
    fun foregroundDrawableRes(theme: AppColorTheme): Int = when (theme) {
        AppColorTheme.CLASSIC -> R.drawable.ic_launcher_foreground
        AppColorTheme.BRONZE -> R.drawable.ic_launcher_foreground_bronze
        AppColorTheme.SILVER -> R.drawable.ic_launcher_foreground_silver
        AppColorTheme.GOLD -> R.drawable.ic_launcher_foreground_gold
        AppColorTheme.DIAMOND -> R.drawable.ic_launcher_foreground_diamond
    }
}
