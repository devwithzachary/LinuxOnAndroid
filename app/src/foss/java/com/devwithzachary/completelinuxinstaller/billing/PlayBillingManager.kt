package com.devwithzachary.completelinuxinstaller.billing

import android.app.Activity
import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * FOSS / F-Droid stub with zero Google Play Billing dependencies.
 */
@Suppress("UNUSED_PARAMETER")
class PlayBillingManager(
    context: Context,
    private val preferences: DonationPreferences,
    private val onTierUnlocked: (DonationTier) -> Unit
) : DonationBillingClient {

    private val _state = MutableStateFlow(
        DonationBillingState(
            unlockedTiers = preferences.getUnlockedTiers(),
            donationCounts = preferences.getDonationCounts()
        )
    )
    override val state: StateFlow<DonationBillingState> = _state.asStateFlow()

    override fun startConnection() = Unit

    override fun launchDonationPurchase(activity: Activity, tier: DonationTier) = Unit

    override fun simulateDebugDonation(tier: DonationTier) = Unit

    override fun clearMessages() = Unit

    override fun destroy() = Unit
}
