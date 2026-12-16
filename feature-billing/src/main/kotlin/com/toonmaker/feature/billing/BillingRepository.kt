package com.toonmaker.feature.billing

import android.app.Activity
import android.content.Context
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
import com.toonmaker.core.common.premium.Entitlements
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume

/**
 * Google Play Billing for the single ₹55/month subscription.
 *
 * Production note: purchase tokens should also be verified on a server before granting
 * Premium. This version trusts Play's client-side purchase state and caches it locally so
 * Premium keeps working offline.
 */
@Singleton
class BillingRepository @Inject constructor(
    @ApplicationContext context: Context,
) : Entitlements {
    private val prefs = context.getSharedPreferences("billing", Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _isPremium = MutableStateFlow(prefs.getBoolean(KEY_PREMIUM, false))
    override val isPremium: StateFlow<Boolean> = _isPremium.asStateFlow()

    private val _offer = MutableStateFlow<MonthlyOffer?>(null)
    val offer: StateFlow<MonthlyOffer?> = _offer.asStateFlow()

    private var productDetails: ProductDetails? = null

    // Kept private so other modules don't need Play Billing on their classpath.
    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        if (result.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
            scope.launch { handlePurchases(purchases) }
        }
    }

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(purchasesListener)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .build()

    /** Connects (if needed) and refreshes the offer and the user's subscription state. */
    suspend fun refresh() {
        if (!connect()) return
        loadOffer()
        loadPurchases()
    }

    fun launchPurchase(activity: Activity): PurchaseOutcome {
        val details = productDetails
        val offer = _offer.value
        if (!client.isReady || details == null || offer == null) {
            return PurchaseOutcome.Unavailable("Google Play isn't reachable right now. Try again later.")
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(details)
                        .setOfferToken(offer.offerToken)
                        .build(),
                ),
            )
            .build()
        val result = client.launchBillingFlow(activity, params)
        return if (result.responseCode == BillingClient.BillingResponseCode.OK) {
            PurchaseOutcome.Started
        } else {
            PurchaseOutcome.Unavailable(result.debugMessage.ifBlank { "The purchase couldn't start" })
        }
    }


    private suspend fun connect(): Boolean {
        if (client.isReady) return true
        return suspendCancellableCoroutine { cont ->
            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (cont.isActive) cont.resume(result.responseCode == BillingClient.BillingResponseCode.OK)
                }

                override fun onBillingServiceDisconnected() {
                    if (cont.isActive) cont.resume(false)
                }
            })
        }
    }

    private suspend fun loadOffer() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PremiumPlan.PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.SUBS)
                        .build(),
                ),
            )
            .build()
        val details: ProductDetails? = suspendCancellableCoroutine { cont ->
            client.queryProductDetailsAsync(params) { result, queryResult ->
                val found = if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryResult.productDetailsList.firstOrNull()
                } else {
                    null
                }
                if (cont.isActive) cont.resume(found)
            }
        }
        productDetails = details
        // Only the monthly base plan is offered. Any other billing period is ignored.
        val monthly = details?.subscriptionOfferDetails?.firstOrNull { offer ->
            offer.basePlanId == PremiumPlan.BASE_PLAN_ID &&
                offer.pricingPhases.pricingPhaseList.all { it.billingPeriod == PremiumPlan.BILLING_PERIOD }
        }
        _offer.value = monthly?.let {
            MonthlyOffer(
                formattedPrice = it.pricingPhases.pricingPhaseList.last().formattedPrice + "/month",
                offerToken = it.offerToken,
            )
        }
    }

    private suspend fun loadPurchases() {
        val purchases: List<Purchase> = suspendCancellableCoroutine { cont ->
            client.queryPurchasesAsync(
                QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.SUBS).build(),
            ) { result, list ->
                if (cont.isActive) cont.resume(if (result.responseCode == BillingClient.BillingResponseCode.OK) list else emptyList())
            }
        }
        handlePurchases(purchases)
    }

    private suspend fun handlePurchases(purchases: List<Purchase>) {
        val active = purchases.filter {
            PremiumPlan.PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED
        }
        active.filterNot { it.isAcknowledged }.forEach { acknowledge(it) }
        setPremium(active.isNotEmpty())
    }

    private suspend fun acknowledge(purchase: Purchase) = suspendCancellableCoroutine { cont ->
        client.acknowledgePurchase(
            AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
        ) { if (cont.isActive) cont.resume(Unit) }
    }

    private fun setPremium(value: Boolean) {
        _isPremium.value = value
        prefs.edit().putBoolean(KEY_PREMIUM, value).apply()
    }

    private companion object {
        const val KEY_PREMIUM = "premium"
    }
}
