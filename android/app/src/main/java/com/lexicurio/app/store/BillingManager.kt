package com.lexicurio.app.store

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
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

/**
 * Lexicurio Pro: a one-time, non-consumable purchase through Google Play Billing that
 * removes all ads and makes practice hints free. Product ID matches the iPhone app.
 */
object BillingManager : PurchasesUpdatedListener {
    const val PRO_PRODUCT_ID = "com.lexicurio.app.pro"
    private const val TAG = "Billing"

    var pro by mutableStateOf<ProductDetails?>(null); private set
    var isAdFree by mutableStateOf(false); private set
    var purchaseInFlight by mutableStateOf(false); private set
    var message by mutableStateOf<String?>(null)

    private lateinit var appContext: Context
    private lateinit var client: BillingClient
    private var restoring = false

    fun start(context: Context) {
        appContext = context.applicationContext
        isAdFree = prefs().getBoolean("lx.pro", false)
        client = BillingClient.newBuilder(appContext)
            .setListener(this)
            .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
            .build()
        connect()
    }

    private fun connect(then: (() -> Unit)? = null) {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProduct()
                    refreshEntitlement()
                    then?.invoke()
                } else {
                    Log.w(TAG, "Billing setup failed: ${result.debugMessage}")
                    message = "Could not reach Google Play. Try again later."
                }
            }

            override fun onBillingServiceDisconnected() {
                Log.i(TAG, "Billing service disconnected")
            }
        })
    }

    private fun whenReady(block: () -> Unit) {
        if (client.isReady) block() else connect(block)
    }

    private fun queryProduct() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(PRO_PRODUCT_ID)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build()
                )
            ).build()
        client.queryProductDetailsAsync(params) { result, details ->
            if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                pro = details.productDetailsList.firstOrNull()
            } else {
                Log.w(TAG, "Product query failed: ${result.debugMessage}")
            }
        }
    }

    val priceLabel: String
        get() = pro?.oneTimePurchaseOfferDetails?.formattedPrice?.let { "Go ad-free for $it" } ?: "Go ad-free"

    fun buy(activity: Activity) {
        val details = pro ?: return
        message = null
        purchaseInFlight = true
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details).build())
            ).build()
        val result = client.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            purchaseInFlight = false
            if (result.responseCode == BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED) refreshEntitlement()
            else message = "Purchase failed: ${result.debugMessage}"
        }
    }

    fun restore() {
        message = null
        restoring = true
        whenReady { refreshEntitlement() }
    }

    override fun onPurchasesUpdated(result: BillingResult, purchases: MutableList<Purchase>?) {
        purchaseInFlight = false
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> purchases?.forEach(::handle)
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> refreshEntitlement()
            else -> message = "Purchase failed: ${result.debugMessage}"
        }
    }

    private fun handle(purchase: Purchase) {
        if (PRO_PRODUCT_ID !in purchase.products) return
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                updateAdFree(true)
                if (!purchase.isAcknowledged) {
                    val params = AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build()
                    client.acknowledgePurchase(params) { r ->
                        if (r.responseCode != BillingClient.BillingResponseCode.OK) {
                            Log.w(TAG, "Acknowledge failed: ${r.debugMessage}")
                        }
                    }
                }
            }
            Purchase.PurchaseState.PENDING -> message = "Purchase is waiting for payment to complete."
            else -> Unit
        }
    }

    /** Asks Play which purchases this account owns. A refunded purchase disappears from the list. */
    private fun refreshEntitlement() {
        val params = QueryPurchasesParams.newBuilder().setProductType(BillingClient.ProductType.INAPP).build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) {
                if (restoring) message = "Restore failed: ${result.debugMessage}"
                restoring = false
                return@queryPurchasesAsync
            }
            val owned = purchases.any {
                PRO_PRODUCT_ID in it.products && it.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            purchases.forEach(::handle)
            updateAdFree(owned)
            if (restoring && !owned) message = "No previous Lexicurio Pro purchase found for this Google account."
            restoring = false
        }
    }

    private fun updateAdFree(value: Boolean) {
        isAdFree = value
        prefs().edit().putBoolean("lx.pro", value).apply()
    }

    private fun prefs() = appContext.getSharedPreferences("lexicurio", Context.MODE_PRIVATE)
}
