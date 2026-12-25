package dev.laniakea.darts.billing

import android.app.Activity
import android.content.Context
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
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
import dev.laniakea.darts.data.PlayerStore

private class PlayBillingGateway(
    context: Context,
    private val store: PlayerStore,
) : BillingGateway {

    private val _unlockState = mutableStateOf(
        if (store.loadFullUnlock()) UnlockState.Unlocked else UnlockState.Locked,
    )
    override val unlockState: State<UnlockState> = _unlockState

    private val _price = mutableStateOf<String?>(null)
    override val price: State<String?> = _price

    private val _failed = mutableStateOf(false)
    override val failed: State<Boolean> = _failed

    private var details: ProductDetails? = null

    private val listener = PurchasesUpdatedListener { result, purchases ->
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                if (purchases != null) grant(purchases)
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> queryPurchases()
            BillingClient.BillingResponseCode.USER_CANCELED -> Unit
            else -> _failed.value = true
        }
    }

    private val client: BillingClient = BillingClient.newBuilder(context)
        .setListener(listener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder().enableOneTimeProducts().build(),
        )
        .enableAutoServiceReconnection()
        .build()

    override fun connect() {
        client.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(result: BillingResult) {
                if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                    queryProduct()
                    queryPurchases()
                }
            }

            override fun onBillingServiceDisconnected() = Unit
        })
    }

    override fun disconnect() {
        client.endConnection()
    }

    override fun purchase(activity: Activity) {
        _failed.value = false
        val product = details
        if (product == null) {
            _failed.value = true
            return
        }
        val params = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(
                listOf(
                    BillingFlowParams.ProductDetailsParams.newBuilder()
                        .setProductDetails(product)
                        .build(),
                ),
            )
            .build()
        val result = client.launchBillingFlow(activity, params)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _failed.value = true
        }
    }

    override fun restore() {
        if (client.isReady) queryPurchases() else connect()
    }

    override fun clearFailure() {
        _failed.value = false
    }

    override fun grantFullAccess() {
        store.saveFullUnlock(true)
        _unlockState.value = UnlockState.Unlocked
    }

    private fun queryProduct() {
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(
                listOf(
                    QueryProductDetailsParams.Product.newBuilder()
                        .setProductId(FULL_VERSION_PRODUCT)
                        .setProductType(BillingClient.ProductType.INAPP)
                        .build(),
                ),
            )
            .build()
        client.queryProductDetailsAsync(params) { result, productDetailsResult ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryProductDetailsAsync
            val product = productDetailsResult.productDetailsList.firstOrNull() ?: return@queryProductDetailsAsync
            details = product
            _price.value = product.oneTimePurchaseOfferDetails?.formattedPrice
        }
    }

    private fun queryPurchases() {
        val params = QueryPurchasesParams.newBuilder()
            .setProductType(BillingClient.ProductType.INAPP)
            .build()
        client.queryPurchasesAsync(params) { result, purchases ->
            if (result.responseCode != BillingClient.BillingResponseCode.OK) return@queryPurchasesAsync
            val owned = purchases.filter {
                it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                    FULL_VERSION_PRODUCT in it.products
            }
            if (owned.isEmpty()) {
                store.saveFullUnlock(false)
                _unlockState.value = UnlockState.Locked
            } else {
                grant(owned)
            }
        }
    }

    private fun grant(purchases: List<Purchase>) {
        val owned = purchases.filter {
            it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                FULL_VERSION_PRODUCT in it.products
        }
        if (owned.isEmpty()) return
        owned.filterNot { it.isAcknowledged }.forEach { purchase ->
            val params = AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
            client.acknowledgePurchase(params) { }
        }
        store.saveFullUnlock(true)
        _unlockState.value = UnlockState.Unlocked
    }
}

fun createBillingGateway(context: Context, store: PlayerStore): BillingGateway =
    PlayBillingGateway(context, store)
