package com.devwithzachary.completelinuxinstaller.billing

import com.devwithzachary.completelinuxinstaller.ui.theme.AppColorTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class DonationModelsTest {

    @Test
    fun donationTiers_haveExpectedProductIdsPricesAndThemes() {
        assertEquals(4, DonationTier.entries.size)
        assertEquals("donation_bronze", DonationTier.BRONZE.productId)
        assertEquals("$1.99", DonationTier.BRONZE.defaultPrice)
        assertEquals(AppColorTheme.BRONZE, DonationTier.BRONZE.colorTheme)

        assertEquals("donation_silver", DonationTier.SILVER.productId)
        assertEquals("$4.99", DonationTier.SILVER.defaultPrice)
        assertEquals(AppColorTheme.SILVER, DonationTier.SILVER.colorTheme)

        assertEquals("donation_gold", DonationTier.GOLD.productId)
        assertEquals("$9.99", DonationTier.GOLD.defaultPrice)
        assertEquals(AppColorTheme.GOLD, DonationTier.GOLD.colorTheme)

        assertEquals("donation_diamond", DonationTier.DIAMOND.productId)
        assertEquals("$19.99", DonationTier.DIAMOND.defaultPrice)
        assertEquals(AppColorTheme.DIAMOND, DonationTier.DIAMOND.colorTheme)
    }

    @Test
    fun donationTier_lookupHelpersWorkCleanly() {
        assertEquals(DonationTier.BRONZE, DonationTier.fromProductId("donation_bronze"))
        assertEquals(DonationTier.DIAMOND, DonationTier.fromProductId("donation_diamond"))
        assertNull(DonationTier.fromProductId("unknown_sku"))

        assertEquals(DonationTier.GOLD, DonationTier.fromTheme(AppColorTheme.GOLD))
        assertNull(DonationTier.fromTheme(AppColorTheme.CLASSIC))
    }

    @Test
    fun appColorTheme_fromStorageKeyFallsBackToClassic() {
        assertEquals(AppColorTheme.CLASSIC, AppColorTheme.fromStorageKey(null))
        assertEquals(AppColorTheme.CLASSIC, AppColorTheme.fromStorageKey("invalid"))
        for (theme in AppColorTheme.entries) {
            assertEquals(theme, AppColorTheme.fromStorageKey(theme.storageKey))
        }
    }
}
