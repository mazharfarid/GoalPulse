package com.goalpulse.app.data.monetization

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 3-Tier Ad-Free Subscription Plans for Google Play Billing (Google Pay, Cards, Play Balance):
 *
 * Package Name: com.mazharfarid.goalpulse.app
 * Primary Subscription Product ID: "goalpulse_pro"
 *   - Base Plan 1: "pro-1-month"  -> $1.00 / 1 Month  (P1M)
 *   - Base Plan 2: "pro-6-months" -> $5.00 / 6 Months (P6M)
 *   - Base Plan 3: "pro-12-months"-> $10.00 / 12 Months (P1Y)
 *
 * Also supports standalone fallback Product IDs ("goalpulse_pro_1m", "goalpulse_pro_6m", "goalpulse_pro_12m")
 * if created as separate subscriptions in Google Play Console.
 */
enum class ProPlan(
    val basePlanId: String,
    val fallbackProductId: String,
    val title: String,
    val fallbackPrice: String,
    val billingPeriodLabel: String,
    val badge: String?
) {
    MONTHLY(
        basePlanId = "pro-1-month",
        fallbackProductId = "goalpulse_pro_1m",
        title = "1 Month Pro",
        fallbackPrice = "$1.00",
        billingPeriodLabel = "per month",
        badge = null
    ),
    SIX_MONTHS(
        basePlanId = "pro-6-months",
        fallbackProductId = "goalpulse_pro_6m",
        title = "6 Months Pro",
        fallbackPrice = "$5.00",
        billingPeriodLabel = "every 6 months",
        badge = "SAVE 17%"
    ),
    TWELVE_MONTHS(
        basePlanId = "pro-12-months",
        fallbackProductId = "goalpulse_pro_12m",
        title = "12 Months Pro",
        fallbackPrice = "$10.00",
        billingPeriodLabel = "per year",
        badge = "BEST VALUE"
    )
}

class BillingManager(
    private val context: Context,
    private val onProStatusChanged: (Boolean) -> Unit
) : PurchasesUpdatedListener {

    companion object {
        val APP_PACKAGE_NAME: String = com.goalpulse.app.BuildConfig.APPLICATION_ID
        const val SUBSCRIPTION_PRODUCT_ID = "goalpulse_pro"
    }

    private var productDetailsMap: Map<String, ProductDetails> = emptyMap()
    private val _localizedPrices = MutableStateFlow<Map<ProPlan, String>>(emptyMap())
    val localizedPrices: StateFlow<Map<ProPlan, String>> = _localizedPrices.asStateFlow()

    private val billingClient: BillingClient = BillingClient.newBuilder(context)
        .setListener(this)
        .enableAutoServiceReconnection()
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
        )
        .build()

    fun startConnection() {
        if (billingClient.isReady) {
            querySubscriptions()
            restorePurchases { _, _ -> }
            return
        }
        runCatching {
            billingClient.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        querySubscriptions()
                        restorePurchases { _, _ -> }
                    }
                }

                override fun onBillingServiceDisconnected() {
                    // Will reconnect automatically on next launchSubscription() call
                }
            })
        }
    }

    private fun querySubscriptions() {
        val productIds = listOf(SUBSCRIPTION_PRODUCT_ID) + ProPlan.entries.map { it.fallbackProductId }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                productIds.map { sku ->
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(sku)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build()
                }
            )
            .build()

        billingClient.queryProductDetailsAsync(params) { result, queryProductDetailsResult ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                productDetailsMap = queryProductDetailsResult.productDetailsList
                    .associateBy { it.productId }
                val prices = mutableMapOf<ProPlan, String>()
                ProPlan.entries.forEach { plan ->
                    val resolved = resolveProductAndOffer(plan)
                    val formatted = resolved?.second?.pricingPhases?.pricingPhaseList
                        ?.lastOrNull()?.formattedPrice
                    if (!formatted.isNullOrBlank()) {
                        prices[plan] = formatted
                    }
                }
                _localizedPrices.value = prices
            }
        }
    }

    private fun resolveProductAndOffer(
        plan: ProPlan
    ): Pair<ProductDetails, ProductDetails.SubscriptionOfferDetails>? {
        // Primary: single "goalpulse_pro" subscription with 3 base plans
        val primary = productDetailsMap[SUBSCRIPTION_PRODUCT_ID]
        if (primary != null) {
            val offer = primary.subscriptionOfferDetails?.firstOrNull {
                it.basePlanId == plan.basePlanId
            }
            if (offer != null) return primary to offer
        }
        // Fallback: standalone subscription product IDs
        val fallback = productDetailsMap[plan.fallbackProductId]
        val fallbackOffer = fallback?.subscriptionOfferDetails?.firstOrNull()
        if (fallback != null && fallbackOffer != null) return fallback to fallbackOffer
        return null
    }

    fun launchSubscription(
        activity: Activity?,
        plan: ProPlan,
        onStatusMessage: (String) -> Unit
    ) {
        if (activity == null) {
            onStatusMessage("Unable to open Google Play checkout right now.")
            return
        }

        if (!billingClient.isReady) {
            startConnection()
        }

        val match = resolveProductAndOffer(plan)
        if (match != null) {
            val (details, offer) = match
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(
                    listOf(
                        BillingFlowParams.ProductDetailsParams.newBuilder()
                            .setProductDetails(details)
                            .setOfferToken(offer.offerToken)
                            .build()
                    )
                )
                .build()
            val billingResult = billingClient.launchBillingFlow(activity, flowParams)
            if (billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
                onStatusMessage("Google Play checkout could not start (${billingResult.debugMessage}).")
            }
        } else {
            // Do NOT silently grant unpaid Pro — open Google Play Subscriptions page & guide testing
            runCatching {
                val playUri = Uri.parse(
                    "https://play.google.com/store/account/subscriptions?package=$APP_PACKAGE_NAME"
                )
                activity.startActivity(Intent(Intent.ACTION_VIEW, playUri))
            }
            onStatusMessage(
                "Upload this build to Google Play Internal/Closed Testing with subscription ID " +
                    "'$SUBSCRIPTION_PRODUCT_ID' (base plan '${plan.basePlanId}') to complete Google Pay checkout."
            )
        }
    }

    fun restorePurchases(onResult: (Boolean, String) -> Unit) {
        if (!billingClient.isReady) {
            onResult(false, "Google Play Billing is connecting. Please try again.")
            return
        }
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.SUBS)
            .build()
        billingClient.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                val active = purchases.any { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                purchases.forEach { acknowledgeIfNeeded(it) }
                onProStatusChanged(active)
                onResult(
                    active,
                    if (active) "Active GoalPulse Pro subscription restored!"
                    else "No active GoalPulse Pro subscription found on this Google account."
                )
            } else {
                onResult(false, "Could not check Google Play subscriptions.")
            }
        }
    }

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED && !purchase.isAcknowledged) {
            val ack = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            billingClient.acknowledgePurchase(ack) {}
        }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            var granted = false
            purchases.forEach { purchase ->
                if (purchase.purchaseState == Purchase.PurchaseState.PURCHASED) {
                    acknowledgeIfNeeded(purchase)
                    granted = true
                }
            }
            if (granted) onProStatusChanged(true)
        }
    }
}
