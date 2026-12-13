package dev.lofrancolabs.oxtopus.data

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
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.android.billingclient.api.queryPurchasesAsync
import dev.lofrancolabs.oxtopus.domain.TipJarCatalog
import dev.lofrancolabs.oxtopus.domain.TipProductOffer
import dev.lofrancolabs.oxtopus.domain.TipTier
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class TipJarUiState(
    val isLoading: Boolean = true,
    val offers: List<TipProductOffer> = TipJarCatalog.resolveOffers(emptyMap()),
    val purchasingProductId: String? = null,
    val statusMessage: String? = null,
    val completedTier: TipTier? = null
)

class TipJarBillingManager(context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _uiState = MutableStateFlow(TipJarUiState())
    val uiState: StateFlow<TipJarUiState> = _uiState.asStateFlow()

    private val productDetailsById = mutableMapOf<String, ProductDetails>()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
        when (billingResult.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val matchedPurchases = purchases.orEmpty().filter { purchase ->
                    purchase.products.any { TipJarCatalog.tierForProductId(it) != null }
                }
                if (matchedPurchases.isEmpty()) {
                    _uiState.update { it.copy(purchasingProductId = null) }
                    return@PurchasesUpdatedListener
                }
                scope.launch {
                    matchedPurchases.forEach { handlePurchase(it, notifyCompletion = true) }
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                _uiState.update { it.copy(purchasingProductId = null) }
            }
            else -> {
                _uiState.update {
                    it.copy(
                        purchasingProductId = null,
                        statusMessage = friendlyBillingError(billingResult.responseCode)
                    )
                }
            }
        }
    }

    private val billingClient: BillingClient = BillingClient.newBuilder(context.applicationContext)
        .setListener(purchasesUpdatedListener)
        .enablePendingPurchases(
            PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .build()
        )
        .enableAutoServiceReconnection()
        .build()

    fun start() {
        _uiState.update { it.copy(isLoading = true, statusMessage = null) }
        if (billingClient.isReady) {
            scope.launch { refreshProductsAndPendingPurchases() }
            return
        }
        billingClient.startConnection(object : BillingClientStateListener {
            override fun onBillingSetupFinished(billingResult: BillingResult) {
                if (billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    scope.launch { refreshProductsAndPendingPurchases() }
                } else {
                    _uiState.update {
                        it.copy(
                            isLoading = false,
                            statusMessage = friendlySetupError(billingResult.responseCode)
                        )
                    }
                }
            }

            override fun onBillingServiceDisconnected() {
                // Auto service reconnection is enabled; avoid manual retry loops here.
            }
        })
    }

    fun launchPurchase(activity: Activity, productId: String) {
        val productDetails = productDetailsById[productId]
        if (productDetails == null) {
            _uiState.update {
                it.copy(
                    purchasingProductId = null,
                    statusMessage = "Tip options aren't live on Google Play yet. Please try again later."
                )
            }
            return
        }

        _uiState.update {
            it.copy(
                purchasingProductId = productId,
                statusMessage = null
            )
        }

        val productParamsBuilder = BillingFlowParams.ProductDetailsParams.newBuilder()
            .setProductDetails(productDetails)
        selectPrimaryOffer(productDetails)?.offerToken?.takeIf { it.isNotBlank() }?.let { token ->
            productParamsBuilder.setOfferToken(token)
        }
        val flowParams = BillingFlowParams.newBuilder()
            .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
            .build()

        val result = billingClient.launchBillingFlow(activity, flowParams)
        if (result.responseCode != BillingClient.BillingResponseCode.OK) {
            _uiState.update {
                it.copy(
                    purchasingProductId = null,
                    statusMessage = friendlyBillingError(result.responseCode)
                )
            }
        }
    }

    fun dismissCompletion() {
        _uiState.update { it.copy(completedTier = null) }
    }

    fun close() {
        scope.cancel()
        if (billingClient.isReady) {
            billingClient.endConnection()
        }
    }

    private suspend fun refreshProductsAndPendingPurchases() {
        val productList = TipJarCatalog.productIds.map { productId ->
            QueryProductDetailsParams.Product.newBuilder()
                .setProductId(productId)
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        }
        val params = QueryProductDetailsParams.newBuilder()
            .setProductList(productList)
            .build()

        val result = billingClient.queryProductDetails(params)
        if (result.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
            val loaded = result.productDetailsList.orEmpty()
            productDetailsById.clear()
            val priceMap = mutableMapOf<String, String>()
            loaded.forEach { details ->
                productDetailsById[details.productId] = details
                selectPrimaryOffer(details)?.formattedPrice?.let { formatted ->
                    priceMap[details.productId] = formatted
                }
            }
            val offers = TipJarCatalog.resolveOffers(priceMap)
            val missingProductsMessage = if (loaded.isEmpty()) {
                "Tip options aren't live on Google Play yet. Please try again later."
            } else {
                null
            }
            _uiState.update {
                it.copy(
                    isLoading = false,
                    offers = offers,
                    statusMessage = missingProductsMessage
                )
            }
            consumeUnfinishedPurchases()
        } else {
            _uiState.update {
                it.copy(
                    isLoading = false,
                    statusMessage = friendlySetupError(result.billingResult.responseCode)
                )
            }
        }
    }

    private suspend fun consumeUnfinishedPurchases() {
        val purchasesResult = billingClient.queryPurchasesAsync(
            QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.INAPP)
                .build()
        )
        if (purchasesResult.billingResult.responseCode != BillingClient.BillingResponseCode.OK) {
            return
        }
        purchasesResult.purchasesList
            .filter { purchase -> purchase.products.any { TipJarCatalog.tierForProductId(it) != null } }
            .forEach { handlePurchase(it, notifyCompletion = false) }
    }

    private suspend fun handlePurchase(purchase: Purchase, notifyCompletion: Boolean) {
        when (purchase.purchaseState) {
            Purchase.PurchaseState.PURCHASED -> {
                val consumeParams = ConsumeParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                val consumeResult = billingClient.consumePurchase(consumeParams)
                if (consumeResult.billingResult.responseCode == BillingClient.BillingResponseCode.OK) {
                    val matchedTier = purchase.products.firstNotNullOfOrNull { TipJarCatalog.tierForProductId(it) }
                    _uiState.update {
                        it.copy(
                            purchasingProductId = null,
                            statusMessage = null,
                            completedTier = if (notifyCompletion) matchedTier else it.completedTier
                        )
                    }
                } else {
                    _uiState.update {
                        it.copy(
                            purchasingProductId = null,
                            statusMessage = "Could not finalize your tip right now. Google Play will retry automatically."
                        )
                    }
                }
            }
            Purchase.PurchaseState.PENDING -> {
                _uiState.update {
                    it.copy(
                        purchasingProductId = null,
                        statusMessage = "Your tip is pending confirmation in Google Play. Thank you!"
                    )
                }
            }
            else -> {
                _uiState.update { it.copy(purchasingProductId = null) }
            }
        }
    }

    private fun selectPrimaryOffer(details: ProductDetails): ProductDetails.OneTimePurchaseOfferDetails? {
        val offers = details.oneTimePurchaseOfferDetailsList
        if (!offers.isNullOrEmpty()) {
            val standardBuy = offers.firstOrNull {
                it.rentalDetails == null && it.preorderDetails == null && it.formattedPrice.isNotBlank()
            }
            return standardBuy ?: offers.firstOrNull { it.formattedPrice.isNotBlank() }
        }
        return details.oneTimePurchaseOfferDetails
    }

    private fun friendlySetupError(responseCode: Int): String = when (responseCode) {
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
            "Google Play Billing isn't available on this device right now."
        BillingClient.BillingResponseCode.NETWORK_ERROR,
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE ->
            "Couldn't reach Google Play. Check your connection and try again."
        else ->
            "Could not load tip options right now. Please try again."
    }

    private fun friendlyBillingError(responseCode: Int): String = when (responseCode) {
        BillingClient.BillingResponseCode.BILLING_UNAVAILABLE ->
            "Google Play Billing isn't available on this device right now."
        BillingClient.BillingResponseCode.ITEM_UNAVAILABLE ->
            "This tip option isn't available on Google Play yet."
        BillingClient.BillingResponseCode.NETWORK_ERROR,
        BillingClient.BillingResponseCode.SERVICE_UNAVAILABLE ->
            "Couldn't reach Google Play. Check your connection and try again."
        else ->
            "Purchase could not be completed. Please try again."
    }
}
