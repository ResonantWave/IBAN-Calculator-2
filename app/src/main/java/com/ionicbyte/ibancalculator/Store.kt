package com.ionicbyte.ibancalculator

import android.app.Activity
import androidx.compose.runtime.*
import com.android.billingclient.api.*

private const val PRODUCT = "remove_ads"

class Store(private val activity: Activity, private val ads: AdSession) : BillingClientStateListener {
    private val cache = activity.getSharedPreferences("entitlement", Activity.MODE_PRIVATE)
    var owned by mutableStateOf(cache.getBoolean(PRODUCT, false))
        private set
    var notice by mutableIntStateOf(0)
        private set
    private var product by mutableStateOf<ProductDetails?>(null)
    private val offer get() = product?.oneTimePurchaseOfferDetailsList?.firstOrNull()
    val price get() = offer?.formattedPrice
    private var checking = false
    private var connecting = false
    private var closed = false
    private var startedAds = false
    private var manual = false
    private val client = BillingClient.newBuilder(activity.applicationContext)
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .setListener { result, _ ->
            activity.runOnUiThread {
                if (!closed) when (result.responseCode) {
                    BillingClient.BillingResponseCode.OK, BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refresh()
                    BillingClient.BillingResponseCode.USER_CANCELED -> notice = 0
                    else -> notice = R.string.unavailable
                }
            }
        }.build()

    fun restore() {
        manual = true
        refresh()
    }

    fun refresh() {
        if (closed || checking || connecting) return
        if (!client.isReady) {
            connecting = true
            client.startConnection(this)
            return
        }
        checking = true
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            activity.runOnUiThread {
                if (closed) return@runOnUiThread
                checking = false
                if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                    failed()
                    return@runOnUiThread
                }
                val matching = purchases.filter { it.productsList.any { item -> item.productId == PRODUCT } && it.packageName == activity.packageName }
                val paid = matching.firstOrNull { it.purchaseState == Purchase.PurchaseState.PURCHASED }
                owned = paid != null
                cache.edit().putBoolean(PRODUCT, owned).apply()
                notice = when {
                    owned -> 0
                    matching.any { it.purchaseState == Purchase.PurchaseState.PENDING } -> R.string.pending
                    manual -> R.string.restored
                    else -> 0
                }
                manual = false
                if (paid != null && !paid.isAcknowledged) acknowledge(paid.purchaseToken, 0)
                syncAds()
                if (!owned) loadPrice()
            }
        }
    }

    private fun acknowledge(token: String, attempt: Int) {
        if (closed) return
        val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(token).build()
        client.acknowledgePurchase(params) {
            if (it.responseCode != BillingClient.BillingResponseCode.OK && attempt < 3)
                activity.window.decorView.postDelayed({ acknowledge(token, attempt + 1) }, 3000L shl attempt)
        }
    }

    private fun syncAds() {
        if (owned) {
            ads.stop()
            startedAds = false
        } else if (!startedAds) {
            startedAds = true
            ads.start()
        } else ads.retryIfNeeded()
    }

    private fun failed() {
        connecting = false
        checking = false
        if (manual) notice = R.string.unavailable
        manual = false
        syncAds()
    }

    override fun onBillingSetupFinished(result: BillingResult) {
        if (closed) return
        connecting = false
        if (result.responseCode == BillingClient.BillingResponseCode.OK) refresh() else failed()
    }
    override fun onBillingServiceDisconnected() {
        if (!closed) failed()
    }

    private fun loadPrice() {
        val item = QueryProductDetailsParams.Product.newBuilder().setProductId(PRODUCT)
            .setProductType(BillingClient.ProductType.INAPP).build()
        val params = QueryProductDetailsParams.newBuilder().setProductList(listOf(item)).build()
        client.queryProductDetailsAsync(params) { _, details ->
            activity.runOnUiThread {
                if (!closed) product = details.productDetailsList.firstOrNull { it.productId == PRODUCT }
            }
        }
    }

    fun buy() {
        val details = product ?: return
        val selected = offer ?: return
        if (owned || closed || notice == R.string.pending) return
        val item = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details)
            .apply { selected.offerToken?.let { setOfferToken(it) } }.build()
        val result = client.launchBillingFlow(activity,
            BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(item)).build())
        if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refresh()
        else if (result.responseCode != BillingClient.BillingResponseCode.OK) notice = R.string.unavailable
    }

    fun close() {
        closed = true
        ads.stop()
        client.endConnection()
    }
}




