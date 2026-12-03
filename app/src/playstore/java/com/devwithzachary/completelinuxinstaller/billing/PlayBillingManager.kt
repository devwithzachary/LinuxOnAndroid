package com.devwithzachary.completelinuxinstaller.billing

import android.app.Activity
import android.content.Context
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.devwithzachary.completelinuxinstaller.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class PlayBillingManager(
    context: Context,
    private val preferences: DonationPreferences,
    private val onTierUnlocked: (DonationTier) -> Unit
) : DonationBillingClient, PurchasesUpdatedListener {

    private val scope = CoroutineScope(Dispatchers.Main.immediate + SupervisorJob())
    private val productDetailsById = mutableMapOf<String, ProductDetails>()
    private val processedTokens = mutableSetOf<String>()

    private val _state = MutableStateFlow(
        DonationBillingState(
            unlockedTiers = preferences.getUnlockedTiers(),
            donationCounts = preferences.getDonationCounts()
        )
    )
    override val state: StateFlow<DonationBillingState> = _state.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .build()

    override fun startConnection() {
        if (billingClient.isReady) {
            queryDonationProducts()
            queryUnconsumedPurchases()
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    _state.update { it.copy(isBillingReady = true, errorMessage = null) }
                    queryDonationProducts()
                    queryUnconsumedPurchases()
                } else {
                    _state.update {
                        it.copy(
                            isBillingReady = false,
                            errorMessage = null
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                _state.update { it.copy(isBillingReady = false) }
            }
        })
    }

    private fun queryDonationProducts() {
        val productList = DonationTier.entries.map { tier ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(tier.productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        billingClient.queryProductDetailsAsync(params) { billingResult, queryProductDetailsResult ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                scope.launch {
                    productDetailsById.clear()
                    queryProductDetailsResult.productDetailsList.forEach { details ->
                        productDetailsById[details.productId] = details
                    }
                    val updatedProducts = DonationTier.entries.map { tier ->
                        val details = productDetailsById[tier.productId]
                        val offer = details?.oneTimePurchaseOfferDetailsList?.firstOrNull()
                            ?: details?.oneTimePurchaseOfferDetails
                        val price = offer?.formattedPrice ?: tier.defaultPrice
                        DonationProductUi(
                            tier = tier,
                            formattedPrice = price,
                            isAvailableOnStore = details != null
                        )
                    }
                    _state.update { it.copy(products = updatedProducts) }
                }
            }
        }
    }

    private fun queryUnconsumedPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        billingClient.queryPurchasesAsync(params) { billingResult, purchases ->
            if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                scope.launch {
                    purchases.forEach { handlePurchase(it) }
                }
            }
        }
    }

    override fun launchDonationPurchase(activity: Activity, tier: DonationTier) {
        if (!billingClient.isReady) {
            _state.update {
                it.copy(errorMessage = "Google Play Billing is not ready yet. Make sure Google Play Store is available and try again.")
            }
            startConnection()
            return
        }
        val details = productDetailsById[tier.productId]
        if (details == null) {
            _state.update {
                it.copy(errorMessage = "Donation item '${tier.productId}' is not yet configured or published in Google Play Console.")
            }
            queryDonationProducts()
            return
        }
        val offerToken = details.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
            ?: details.oneTimePurchaseOfferDetails?.offerToken
        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(details)
        if (!offerToken.isNullOrBlank()) {
            productParamsBuilder.setOfferToken(offerToken)
        }
        val productParams = productParamsBuilder.build()
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParams))
            .build()

        _state.update { it.copy(isPurchasing = true, errorMessage = null, statusMessage = null) }
        val launchResult = billingClient.launchBillingFlow(activity, flowParams)
        if (launchResult.responseCode != BillingClient.BillingResponseCode.OK) {
            _state.update {
                it.copy(
                    isPurchasing = false,
                    errorMessage = "Could not open Google Play checkout (${launchResult.debugMessage.ifBlank { launchResult.responseCode.toString() }})."
                )
            }
        }
    }

    override fun onPurchasesUpdated(billingResult: BillingResult, purchases: MutableList<Purchase>?) {
        scope.launch {
            when (billingResult.responseCode) {
                BillingClient.BillingResponseCode.OK -> {
                    _state.update { it.copy(isPurchasing = false) }
                    purchases?.forEach { handlePurchase(it) }
                }
                BillingClient.BillingResponseCode.USER_CANCELED -> {
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            statusMessage = "Purchase canceled."
                        )
                    }
                }
                else -> {
                    _state.update {
                        it.copy(
                            isPurchasing = false,
                            errorMessage = "Google Play purchase failed: ${billingResult.debugMessage.ifBlank { billingResult.responseCode.toString() }}"
                        )
                    }
                }
            }
        }
    }

    private fun handlePurchase(purchase: Purchase) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PENDING -> {
                _state.update {
                    it.copy(
                        isPurchasing = false,
                        statusMessage = "Donation is pending confirmation in Google Play. Your theme will unlock once completed."
                    )
                }
            }
            Purchase.PurchaseState.PURCHASED -> {
                val token = purchase.purchaseToken
                if (token in processedTokens) return
                processedTokens.add(token)

                val consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(token)
                    .build()
                billingClient.consumeAsync(consumeParams) { consumeResult, _ ->
                    scope.launch {
                        if (consumeResult.responseCode == BillingClient.BillingResponseCode.OK) {
                            purchase.products.mapNotNull { DonationTier.fromProductId(it) }.forEach { tier ->
                                grantUnlock(tier)
                            }
                        } else {
                            processedTokens.remove(token)
                            _state.update {
                                it.copy(
                                    errorMessage = "Failed to finalize donation: ${consumeResult.debugMessage.ifBlank { consumeResult.responseCode.toString() }}"
                                )
                            }
                        }
                    }
                }
            }
            else -> Unit
        }
    }

    private fun grantUnlock(tier: DonationTier) {
        val updatedTiers = preferences.recordDonationUnlock(tier)
        val updatedCounts = preferences.getDonationCounts()
        _state.update {
            it.copy(
                isPurchasing = false,
                unlockedTiers = updatedTiers,
                donationCounts = updatedCounts,
                lastUnlockedTier = tier,
                errorMessage = null,
                statusMessage = "Thank you for your ${tier.displayName} donation! ${tier.displayName} theme and app icon unlocked and applied."
            )
        }
        onTierUnlocked(tier)
    }

    override fun simulateDebugDonation(tier: DonationTier) {
        if (!BuildConfig.DEBUG) return
        grantUnlock(tier)
    }

    override fun clearMessages() {
        _state.update { it.copy(statusMessage = null, errorMessage = null) }
    }

    override fun destroy() {
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
        scope.cancel()
    }
}
