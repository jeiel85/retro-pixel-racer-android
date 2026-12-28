package com.jeiel85.retropixelracer.shop

import android.app.Activity
import android.content.Context
import android.content.SharedPreferences
import android.os.Handler
import android.os.Looper
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClient.ProductType
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams

/** The product that takes the ads away for good, as it is named in Play Console (a one-time product, not used up). */
const val NO_ADS = "remove_ads"

/** What is known of the one thing sold here: taking the ads away for good. */
sealed interface Offer {
    /** Play is being asked. */
    data object Asking : Offer
    /** It cannot be bought now: this device has no Play billing, the product is not on sale (yet), or Play could not be reached. */
    data class Closed(val why: Why) : Offer
    /** It is for sale, at a price as Play writes it ("₩2,500"). */
    data class Open(val price: String) : Offer
    /** It was paid for in a way that takes time: it is not owned until the payment arrives. */
    data object Waiting : Offer
    data object Owned : Offer
}
enum class Why { NoPlay, NotOnSale, NoAnswer }

/**
 * The shop on Google Play. What Play says is owned is the truth; it is also remembered on the device (`noads`), so that an owner sees no ad in the moment before Play has answered,
 * or while Play cannot be reached. A purchase is acknowledged here, as there is no server: Play gives the money back for one that is not acknowledged within three days.
 * `tell`, if given, is told what happens ("shop open ₩2,500", "shop closed NotOnSale", "shop owned", …).
 */
class PlayShop(context: Context, private val kept: SharedPreferences, private val tell: ((String) -> Unit)? = null) {
    /** (Written on the main thread, read on the game's.) */
    @Volatile var offer: Offer = if (kept.getBoolean("noads", false)) Offer.Owned else Offer.Asking; private set
    /** Whether the ads are bought off. */
    val free get() = offer == Offer.Owned
    private val main = Handler(Looper.getMainLooper())
    private var details: ProductDetails? = null
    private var connecting = false
    private val client = BillingClient.newBuilder(context.applicationContext)
        .setListener { result, purchases -> main.post { bought(result, purchases.orEmpty()) } }
        .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
        .enableAutoServiceReconnection()
        .build()

    init {
        connect()
        // (Play is not waited for without end: asked and not answered in a while, it could not be reached.)
        main.postDelayed({ if (offer == Offer.Asking) silent(Why.NoAnswer) }, 12_000)
    }

    private fun set(to: Offer) {
        if (to == offer) return
        offer = to; tell?.invoke("shop " + when (to) { Offer.Asking -> "asking"; is Offer.Closed -> "closed ${to.why}"; is Offer.Open -> "open ${to.price}"; Offer.Waiting -> "waiting"; Offer.Owned -> "owned" })
    }
    /** Play could not say: what is remembered stays (an owner stays one), anyone else cannot buy now. */
    private fun silent(why: Why) { if (offer != Offer.Owned) set(Offer.Closed(why)) }

    private fun connect() {
        if (connecting) return
        connecting = true
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                main.post {
                    connecting = false
                    when (result.responseCode) { BillingResponseCode.OK -> ask(); BillingResponseCode.BILLING_UNAVAILABLE, BillingResponseCode.FEATURE_NOT_SUPPORTED -> silent(Why.NoPlay); else -> silent(Why.NoAnswer) }
                }
            }
            override fun onBillingServiceDisconnected() { main.post { connecting = false } }
        })
    }

    /** Asks Play again what is owned and what is for sale (also what the button that restores a purchase does: a purchase made on another device is found). */
    fun ask() {
        if (!client.isReady) { connect(); return }
        client.queryPurchasesAsync(QueryPurchasesParams.newBuilder().setProductType(ProductType.INAPP).build()) { result, purchases ->
            main.post {
                if (result.responseCode != BillingResponseCode.OK) { silent(Why.NoAnswer); return@post }
                if (!holds(purchases)) { remember(false); price() }
            }
        }
    }

    /** Looks for the purchase among what Play says is owned: paid for, it is owned (and acknowledged, if it was not yet); still to be paid, it is waited for. False if it is not there. */
    private fun holds(purchases: List<Purchase>): Boolean {
        val p = purchases.firstOrNull { NO_ADS in it.products } ?: return false
        if (p.purchaseState != Purchase.PurchaseState.PURCHASED) { set(Offer.Waiting); return true }
        remember(true); set(Offer.Owned)
        if (!p.isAcknowledged) client.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(p.purchaseToken).build()) { result -> tell?.invoke("shop acknowledged ${result.responseCode}") }
        return true
    }
    private fun remember(owned: Boolean) { if (kept.getBoolean("noads", false) != owned) kept.edit().putBoolean("noads", owned).apply() }

    /** Asks what it costs. */
    private fun price() {
        val product = QueryProductDetailsParams.Product.newBuilder().setProductId(NO_ADS).setProductType(ProductType.INAPP).build()
        client.queryProductDetailsAsync(QueryProductDetailsParams.newBuilder().setProductList(listOf(product)).build()) { result, found ->
            main.post {
                val d = found.productDetailsList.firstOrNull { it.productId == NO_ADS }; val cost = d?.oneTimePurchaseOfferDetailsList?.firstOrNull()?.formattedPrice
                details = d
                when {
                    result.responseCode != BillingResponseCode.OK -> set(Offer.Closed(if (result.responseCode == BillingResponseCode.BILLING_UNAVAILABLE) Why.NoPlay else Why.NoAnswer))
                    d == null || cost == null -> set(Offer.Closed(Why.NotOnSale))
                    else -> set(Offer.Open(cost))
                }
            }
        }
    }

    /** Opens Play's own sheet to buy it, if it is for sale. */
    fun buy(activity: Activity) {
        val d = details ?: return; val token = d.oneTimePurchaseOfferDetailsList?.firstOrNull()?.offerToken
        val what = BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(d).apply { if (token != null) setOfferToken(token) }.build()
        val result = client.launchBillingFlow(activity, BillingFlowParams.newBuilder().setProductDetailsParamsList(listOf(what)).build())
        tell?.invoke("shop buying ${result.responseCode}")
    }

    /** Play tells of a purchase (made here just now, or one that was waited for and has arrived). */
    private fun bought(result: BillingResult, purchases: List<Purchase>) {
        tell?.invoke("shop bought ${result.responseCode} ${purchases.size}")
        when (result.responseCode) {
            BillingResponseCode.OK -> holds(purchases)
            BillingResponseCode.ITEM_ALREADY_OWNED -> ask()
            else -> Unit
        }
    }

    fun close() = client.endConnection()
}
