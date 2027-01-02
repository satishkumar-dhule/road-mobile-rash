package com.satishkumardhule.apexrash.monetization

import android.app.Activity
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import com.satishkumardhule.apexrash.BuildConfig
import java.lang.ref.WeakReference

/**
 * Production billing contract decoupled from UI and ViewModel.
 */
interface BillingGateway {
    fun attachActivity(activity: Activity?)
    fun connect(onResult: (BillingConnectionState, String) -> Unit)
    fun launchPurchase(product: StoreProduct, onResult: (PurchaseOutcome) -> Unit)
    fun restorePurchases(onResult: (Entitlements, String) -> Unit)
    fun disconnect()
}

/**
 * Google Play Billing Library v7 gateway.
 * - When [BuildConfig.ENABLE_LIVE_MONETIZATION] is true, connects `BillingClient`, queries Play Console
 *   products, verifies purchases, acknowledges non-consumables, and consumes cash bundles.
 * - When `false` (default until live Play Console SKUs are linked), stays strictly in honest preview mode
 *   and never grants unpaid paid SKUs locally.
 */
class PlayBillingGateway(
    private val context: Context,
    private val repository: MonetizationRepository
) : BillingGateway {

    private var activityRef = WeakReference<Activity?>(null)
    private var connected = false
    private var state: BillingConnectionState = BillingConnectionState.UNAVAILABLE
    private var billingClient: BillingClient? = null
    private var activePurchaseCallback: ((PurchaseOutcome) -> Unit)? = null
    private var activePurchaseProduct: StoreProduct? = null

    private val purchasesListener = PurchasesUpdatedListener { result, purchases ->
        val cb = activePurchaseCallback
        val prod = activePurchaseProduct
        activePurchaseCallback = null
        activePurchaseProduct = null
        if (cb == null || prod == null) return@PurchasesUpdatedListener

        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val match = purchases?.firstOrNull { prod.sku in it.products }
                if (match == null) {
                    cb(PurchaseOutcome.Failed(prod.sku, "Purchase completed without matching SKU."))
                } else {
                    handlePurchaseSettlement(prod, match, cb)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                cb(PurchaseOutcome.Cancelled(prod.sku))
            }
            else -> {
                cb(PurchaseOutcome.Failed(prod.sku, result.debugMessage.ifBlank { "Billing error (${result.responseCode})" }))
            }
        }
    }

    override fun attachActivity(activity: Activity?) {
        activityRef = WeakReference(activity)
    }

    override fun connect(onResult: (BillingConnectionState, String) -> Unit) {
        val hasPlayStore = isPlayStoreInstalled()
        if (!BuildConfig.ENABLE_LIVE_MONETIZATION) {
            connected = false
            state = BillingConnectionState.UNAVAILABLE
            val note = if (hasPlayStore) {
                "Play Store detected • Link Play Console SKUs to enable live billing."
            } else {
                "Preview mode • Connect Google Play Billing for live checkout."
            }
            onResult(state, note)
            return
        }

        val client = billingClient ?: BillingClient.newBuilder(context)
            .setListener(purchasesListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder().enableOneTimeProducts().build()
            )
            .build()
            .also { billingClient = it }

        if (client.isReady) {
            connected = true
            state = BillingConnectionState.READY
            onResult(state, "Google Play Billing connected.")
            return
        }

        state = BillingConnectionState.CONNECTING
        onResult(state, "Connecting Google Play Billing…")
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    connected = true
                    state = BillingConnectionState.READY
                    onResult(state, "Google Play Billing ready.")
                } else {
                    connected = false
                    state = BillingConnectionState.UNAVAILABLE
                    onResult(state, result.debugMessage.ifBlank { "Play Billing unavailable." })
                }
            }

            override fun onBillingServiceDisconnected() {
                connected = false
                state = BillingConnectionState.ERROR
            }
        })
    }

    override fun launchPurchase(product: StoreProduct, onResult: (PurchaseOutcome) -> Unit) {
        if (!BuildConfig.ENABLE_LIVE_MONETIZATION) {
            val reason = "SKU \"${product.sku}\" is staged for Google Play Billing. Enable live monetization after publishing Play Console SKUs to process ${product.formattedPrice} payments."
            onResult(PurchaseOutcome.PendingPlaySetup(product = product, reason = reason))
            return
        }
        val activity = activityRef.get()
        val client = billingClient
        if (activity == null || client == null || !client.isReady) {
            onResult(PurchaseOutcome.Failed(product.sku, "Google Play Billing is not connected."))
            return
        }

        val productType = if (product.type == StoreProductType.SUBS) {
            BillingClient.ProductType.SUBS
        } else {
            BillingClient.ProductType.INAPP
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(product.sku)
                        .setProductType(productType)
                        .build()
                )
            )
            .build()

        client.queryProductDetailsAsync(params) { queryResult, detailsList ->
            val details = detailsList.firstOrNull()
            if (queryResult.responseCode != BillingClient.BillingResponseCode.OK || details == null) {
                onResult(PurchaseOutcome.Failed(product.sku, "SKU ${product.sku} unavailable in Play Console."))
                return@queryProductDetailsAsync
            }
            val productFlow = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
                .apply {
                    if (product.type == StoreProductType.SUBS) {
                        val offerToken = details.subscriptionOfferDetails?.firstOrNull()?.offerToken
                        if (offerToken != null) setOfferToken(offerToken)
                    }
                }
                .build()

            activePurchaseCallback = onResult
            activePurchaseProduct = product
            val flowResult = client.launchBillingFlow(
                activity,
                BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productFlow))
                    .build()
            )
            if (flowResult.responseCode != BillingClient.BillingResponseCode.OK) {
                activePurchaseCallback = null
                activePurchaseProduct = null
                onResult(PurchaseOutcome.Failed(product.sku, flowResult.debugMessage.ifBlank { "Unable to open Play checkout." }))
            }
        }
    }

    private fun handlePurchaseSettlement(
        product: StoreProduct,
        purchase: Purchase,
        onResult: (PurchaseOutcome) -> Unit
    ) {
        if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) {
            onResult(PurchaseOutcome.Failed(product.sku, "Purchase pending confirmation."))
            return
        }
        val client = billingClient ?: return
        if (product.isConsumable) {
            val consumeParams = ConsumeParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.consumeAsync(consumeParams) { res, _ ->
                if (res.responseCode == BillingClient.BillingResponseCode.OK) {
                    onResult(PurchaseOutcome.Verified(product.sku, purchase.orderId ?: purchase.purchaseToken))
                } else {
                    onResult(PurchaseOutcome.Failed(product.sku, res.debugMessage))
                }
            }
        } else {
            applyEntitlementLocally(product.sku)
            if (!purchase.isAcknowledged) {
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                client.acknowledgePurchase(ackParams) { _ ->
                    onResult(PurchaseOutcome.Verified(product.sku, purchase.orderId ?: purchase.purchaseToken))
                }
            } else {
                onResult(PurchaseOutcome.Verified(product.sku, purchase.orderId ?: purchase.purchaseToken))
            }
        }
    }

    override fun restorePurchases(onResult: (Entitlements, String) -> Unit) {
        val client = billingClient
        if (!BuildConfig.ENABLE_LIVE_MONETIZATION || client == null || !client.isReady) {
            val existing = repository.loadEntitlements()
            val msg = if (
                existing.isProVip || existing.noAds || existing.hasSeasonPass ||
                existing.doubleCashActive || existing.ownedStarterPack
            ) {
                "Verified local entitlements synced."
            } else {
                "No active Google Play purchases found. Live restore requires Play Console billing."
            }
            onResult(existing, msg)
            return
        }

        val inAppParams = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryPurchasesAsync(inAppParams) { _, inAppList ->
            inAppList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.forEach { p ->
                p.products.forEach { applyEntitlementLocally(it) }
            }
            val subsParams = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            client.queryPurchasesAsync(subsParams) { _, subsList ->
                subsList.filter { it.purchaseState == Purchase.PurchaseState.PURCHASED }.forEach { p ->
                    p.products.forEach { applyEntitlementLocally(it) }
                }
                val restored = repository.loadEntitlements()
                onResult(restored, "Google Play purchases restored.")
            }
        }
    }

    private fun applyEntitlementLocally(sku: String) {
        val cur = repository.loadEntitlements()
        val updated = when (sku) {
            MonetizationConfig.SKU_VIP_PASS -> cur.copy(isProVip = true)
            MonetizationConfig.SKU_REMOVE_ADS -> cur.copy(noAds = true)
            MonetizationConfig.SKU_SEASON_01_VIP -> cur.copy(hasSeasonPass = true)
            MonetizationConfig.SKU_DOUBLE_CASH -> cur.copy(doubleCashActive = true)
            MonetizationConfig.SKU_STARTER_BUNDLE -> cur.copy(ownedStarterPack = true, noAds = true)
            else -> cur
        }
        if (updated != cur) repository.saveEntitlements(updated)
    }

    override fun disconnect() {
        connected = false
        billingClient?.endConnection()
        billingClient = null
    }

    private fun isPlayStoreInstalled(): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo("com.android.vending", PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo("com.android.vending", 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }
}
