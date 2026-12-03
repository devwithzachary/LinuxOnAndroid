package com.devwithzachary.completelinuxinstaller.billing

import android.app.Activity
import com.devwithzachary.completelinuxinstaller.ui.theme.AppColorTheme
import kotlinx.coroutines.flow.StateFlow

enum class DonationTier(
    val id: String,
    val productId: String,
    val displayName: String,
    val defaultPrice: String,
    val description: String,
    val colorTheme: AppColorTheme
) {
    BRONZE(
        id = "bronze",
        productId = "donation_bronze",
        displayName = "Bronze",
        defaultPrice = "$1.99",
        description = "Unlocks the Bronze app theme and metallic bronze icon.",
        colorTheme = AppColorTheme.BRONZE
    ),
    SILVER(
        id = "silver",
        productId = "donation_silver",
        displayName = "Silver",
        defaultPrice = "$4.99",
        description = "Unlocks the Silver app theme and brushed silver icon.",
        colorTheme = AppColorTheme.SILVER
    ),
    GOLD(
        id = "gold",
        productId = "donation_gold",
        displayName = "Gold",
        defaultPrice = "$9.99",
        description = "Unlocks the Gold app theme and 24k gold icon.",
        colorTheme = AppColorTheme.GOLD
    ),
    DIAMOND(
        id = "diamond",
        productId = "donation_diamond",
        displayName = "Diamond",
        defaultPrice = "$19.99",
        description = "Unlocks the Diamond app theme and crystalline icon.",
        colorTheme = AppColorTheme.DIAMOND
    );

    companion object {
        fun fromProductId(productId: String): DonationTier? {
            return entries.find { it.productId == productId }
        }

        fun fromTheme(theme: AppColorTheme): DonationTier? {
            return entries.find { it.colorTheme == theme }
        }
    }
}

data class DonationProductUi(
    val tier: DonationTier,
    val formattedPrice: String = tier.defaultPrice,
    val isAvailableOnStore: Boolean = false
)

data class DonationBillingState(
    val isBillingReady: Boolean = false,
    val isPurchasing: Boolean = false,
    val products: List<DonationProductUi> = DonationTier.entries.map { DonationProductUi(it) },
    val unlockedTiers: Set<DonationTier> = emptySet(),
    val donationCounts: Map<DonationTier, Int> = emptyMap(),
    val statusMessage: String? = null,
    val errorMessage: String? = null,
    val lastUnlockedTier: DonationTier? = null
)

interface DonationBillingClient {
    val state: StateFlow<DonationBillingState>
    fun startConnection()
    fun launchDonationPurchase(activity: Activity, tier: DonationTier)
    fun simulateDebugDonation(tier: DonationTier)
    fun clearMessages()
    fun destroy()
}
