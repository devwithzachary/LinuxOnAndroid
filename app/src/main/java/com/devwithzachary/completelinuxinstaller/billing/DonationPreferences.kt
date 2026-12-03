package com.devwithzachary.completelinuxinstaller.billing

import android.content.SharedPreferences
import com.devwithzachary.completelinuxinstaller.ui.theme.AppColorTheme

class DonationPreferences(private val prefs: SharedPreferences) {

    companion object {
        private const val KEY_UNLOCKED_TIERS = "unlocked_donation_tiers"
        private const val KEY_DONATION_COUNT_PREFIX = "donation_count_"
        private const val KEY_APP_COLOR_THEME = "app_color_theme"
    }

    fun getUnlockedTiers(): Set<DonationTier> {
        val raw = prefs.getStringSet(KEY_UNLOCKED_TIERS, emptySet()) ?: emptySet()
        return raw.mapNotNull { id -> DonationTier.entries.find { it.id == id } }.toSet()
    }

    fun getDonationCounts(): Map<DonationTier, Int> {
        return DonationTier.entries.associateWith { tier ->
            prefs.getInt(KEY_DONATION_COUNT_PREFIX + tier.id, 0).coerceAtLeast(0)
        }
    }

    fun recordDonationUnlock(tier: DonationTier): Set<DonationTier> {
        val updatedTiers = getUnlockedTiers() + tier
        val updatedCount = prefs.getInt(KEY_DONATION_COUNT_PREFIX + tier.id, 0) + 1
        prefs.edit()
            .putStringSet(KEY_UNLOCKED_TIERS, updatedTiers.map { it.id }.toSet())
            .putInt(KEY_DONATION_COUNT_PREFIX + tier.id, updatedCount)
            .apply()
        return updatedTiers
    }

    fun getActiveColorTheme(): AppColorTheme {
        return AppColorTheme.fromStorageKey(
            prefs.getString(KEY_APP_COLOR_THEME, AppColorTheme.CLASSIC.storageKey)
        )
    }

    fun setActiveColorTheme(theme: AppColorTheme) {
        prefs.edit().putString(KEY_APP_COLOR_THEME, theme.storageKey).apply()
    }
}
