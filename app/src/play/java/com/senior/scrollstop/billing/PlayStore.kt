package com.senior.scrollstop.billing

import android.app.Activity
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.senior.scrollstop.data.BlockerStore

/**
 * Play build: sells Premium as the [Subscription.PRODUCT_ID] subscription through Google Play
 * Billing. Google handles payment; the app only learns whether the subscription is active, and
 * caches that in [BlockerStore.playPremium] so the accessibility service can check it instantly.
 */
object PlayStore {
    const val AVAILABLE = true

    private val main = Handler(Looper.getMainLooper())
    private var client: BillingClient? = null
    private var onPurchase: () -> Unit = {}

    private fun connect(context: Context, ready: (BillingClient) -> Unit) {
        val app = context.applicationContext
        val existing = client
        if (existing != null && existing.isReady) return ready(existing)
        val billing = existing ?: BillingClient.newBuilder(app)
            .setListener { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    record(app, purchases.orEmpty())
                }
                main.post(onPurchase)
            }
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .enableAutoServiceReconnection()
            .build()
            .also { client = it }
        billing.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) ready(billing)
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    /** Re-checks the subscription with Google Play (renewed, cancelled, expired). */
    fun refresh(context: Context, onUpdate: () -> Unit = {}) {
        val app = context.applicationContext
        connect(app) { billing ->
            val params = QueryPurchasesParams.newBuilder().setProductType(ProductType.SUBS).build()
            billing.queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    BlockerStore(app).playPremium = false
                    record(app, purchases)
                    main.post(onUpdate)
                }
            }
        }
    }

    /** The localised price, e.g. "$4.99", as Google Play will charge it. */
    fun price(context: Context, onPrice: (String) -> Unit) {
        details(context) { details ->
            val price = details.subscriptionOfferDetails?.firstOrNull { it.basePlanId == Subscription.BASE_PLAN_ID }
                ?.pricingPhases?.pricingPhaseList?.lastOrNull()?.formattedPrice
            if (price != null) main.post { onPrice(price) }
        }
    }

    /** Opens Google Play's subscription sheet. */
    fun buy(activity: Activity, onUpdate: () -> Unit) {
        onPurchase = onUpdate
        details(activity) { details ->
            val offer = details.subscriptionOfferDetails?.firstOrNull { it.basePlanId == Subscription.BASE_PLAN_ID }
                ?: return@details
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
            main.post { client?.launchBillingFlow(activity, params) }
        }
    }

    private fun details(context: Context, onDetails: (ProductDetails) -> Unit) {
        connect(context) { billing ->
            val product = QueryProductDetailsParams.Product.newBuilder()
                .setProductId(Subscription.PRODUCT_ID)
                .setProductType(ProductType.SUBS)
                .build()
            val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()
            billing.queryProductDetailsAsync(params) { result, found ->
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    found.productDetailsList.firstOrNull()?.let(onDetails)
                }
            }
        }
    }

    /** Marks Premium active for a paid subscription, and acknowledges new ones (else Google refunds them). */
    private fun record(context: Context, purchases: List<Purchase>) {
        val active = purchases.filter {
            Subscription.PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED
        }
        if (active.isNotEmpty()) BlockerStore(context).playPremium = true
        active.filterNot { it.isAcknowledged }.forEach { purchase ->
            client?.acknowledgePurchase(
                AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build(),
            ) { }
        }
    }
}
