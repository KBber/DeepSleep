package com.deepsleep.recorder.checkout

import kotlinx.serialization.Serializable

/**
 * Shared demo catalog for the offline express-checkout flow.
 * Nothing in this catalog is a real SKU and nothing is charged.
 */
object DemoCatalog {
    const val ITEM_ID = "night-report-unlock-demo"
    const val ITEM_NAME = "Night Report Unlock"
    const val ITEM_SUBTITLE = "Demo item · stored only on this device"
    const val ITEM_DESCRIPTION =
        "Unlocks a local night-report demo badge. Existing sleep recordings and acoustic reports stay available either way."
    const val DISPLAY_PRICE = "$1.99"
    const val DISPLAY_PRICE_CENTS = 199
    const val CHARGED_AMOUNT = "$0.00"
    const val CURRENCY = "USD"
    const val MERCHANT_NAME = "DeepSleep"
    const val DEMO_NOTICE = "DEMO ONLY — no real charge. Nothing leaves this device."
}

enum class CheckoutPhase {
    CATALOG,
    SHEET,
    CONFIRMING,
    CONFIRMED,
    RECEIPT
}

@Serializable
data class CheckoutReceipt(
    val orderId: String,
    val itemId: String,
    val itemName: String,
    val displayPrice: String,
    val chargedAmount: String,
    val currency: String,
    val paymentMethod: String,
    val purchasedAtEpochMs: Long,
    val demoNotice: String = DemoCatalog.DEMO_NOTICE
)

@Serializable
data class CheckoutSnapshot(
    val owned: Boolean = false,
    val receipt: CheckoutReceipt? = null
)

data class CheckoutUiState(
    val phase: CheckoutPhase = CheckoutPhase.CATALOG,
    val owned: Boolean = false,
    val receipt: CheckoutReceipt? = null,
    val statusMessage: String? = null
)

interface CheckoutStore {
    fun load(): CheckoutSnapshot
    fun save(snapshot: CheckoutSnapshot)
}

class InMemoryCheckoutStore(
    initial: CheckoutSnapshot = CheckoutSnapshot()
) : CheckoutStore {
    private var snapshot: CheckoutSnapshot = initial

    override fun load(): CheckoutSnapshot = snapshot

    override fun save(snapshot: CheckoutSnapshot) {
        this.snapshot = snapshot
    }
}
