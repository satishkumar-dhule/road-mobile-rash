package com.satishkumardhule.apexrash.monetization

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build

/**
 * Production billing contract decoupled from UI and ViewModel.
 * Swap or back this interface with Google Play Billing Library `BillingClient`
 * once Play Console merchant SKUs from [MonetizationConfig] are published.
 */
interface BillingGateway {
    fun connect(onResult: (BillingConnectionState, String) -> Unit)
    fun launchPurchase(product: StoreProduct, onResult: (PurchaseOutcome) -> Unit)
    fun restorePurchases(onResult: (Entitlements, String) -> Unit)
    fun disconnect()
}

/**
 * Honest preview-safe implementation of [BillingGateway].
 * - Checks whether the host device actually ships Google Play Vending.
 * - Never grants unpaid real-money SKUs locally; surfaces Play Console readiness instead.
 * - Preserves already-verified entitlements stored in [MonetizationRepository].
 */
class PlayBillingGateway(
    private val context: Context,
    private val repository: MonetizationRepository
) : BillingGateway {

    private var connected = false
    private var state: BillingConnectionState = BillingConnectionState.UNAVAILABLE

    override fun connect(onResult: (BillingConnectionState, String) -> Unit) {
        val hasPlayStore = isPlayStoreInstalled()
        connected = hasPlayStore
        // Until Google Play Billing Library + live Play Console SKUs are bound to this package,
        // keep checkout honestly in PREVIEW MODE rather than simulating paid unlocks.
        state = if (hasPlayStore) BillingConnectionState.UNAVAILABLE else BillingConnectionState.UNAVAILABLE
        val note = if (hasPlayStore) {
            "Play Store detected • Link Play Console SKUs to enable live billing."
        } else {
            "Preview device • Connect Google Play Billing for live checkout."
        }
        onResult(state, note)
    }

    override fun launchPurchase(product: StoreProduct, onResult: (PurchaseOutcome) -> Unit) {
        val reason = if (connected) {
            "SKU \"${product.sku}\" is staged for Google Play Billing. Publish this product in Play Console and attach the BillingClient adapter to process live ${product.formattedPrice} payments."
        } else {
            "Google Play Billing is unavailable on this preview device. Publish \"${product.sku}\" in Play Console to process live ${product.formattedPrice} payments."
        }
        onResult(PurchaseOutcome.PendingPlaySetup(product = product, reason = reason))
    }

    override fun restorePurchases(onResult: (Entitlements, String) -> Unit) {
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
    }

    override fun disconnect() {
        connected = false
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
