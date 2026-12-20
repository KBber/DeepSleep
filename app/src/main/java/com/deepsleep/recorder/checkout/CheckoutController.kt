package com.deepsleep.recorder.checkout

/**
 * Pure JVM checkout state machine for the offline demo item.
 *
 * Catalog → platform sheet → fake confirmation → receipt.
 * Ownership and the last receipt stay in [CheckoutStore]; no network I/O.
 */
class CheckoutController(
    private val store: CheckoutStore,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val orderIdFactory: (Long) -> String = { now ->
        "DEMO-${now.toString(16).uppercase()}"
    }
) {
    var state: CheckoutUiState = restore()
        private set

    private fun restore(): CheckoutUiState {
        val snapshot = store.load()
        return CheckoutUiState(
            phase = CheckoutPhase.CATALOG,
            owned = snapshot.owned,
            receipt = snapshot.receipt,
            statusMessage = if (snapshot.owned) {
                "Night Report Unlock is stored on this device."
            } else {
                null
            }
        )
    }

    fun openSheet(): CheckoutUiState {
        if (state.owned) {
            state = state.copy(
                phase = CheckoutPhase.CATALOG,
                statusMessage = "Already unlocked on this device."
            )
            return state
        }
        if (state.phase != CheckoutPhase.CATALOG && state.phase != CheckoutPhase.CONFIRMED) {
            return state
        }
        state = state.copy(phase = CheckoutPhase.SHEET, statusMessage = null)
        return state
    }

    fun dismissSheet(): CheckoutUiState {
        if (state.phase == CheckoutPhase.SHEET) {
            state = state.copy(phase = CheckoutPhase.CATALOG, statusMessage = null)
        }
        return state
    }

    fun beginConfirm(): CheckoutUiState {
        if (state.phase != CheckoutPhase.SHEET || state.owned) {
            return state
        }
        state = state.copy(
            phase = CheckoutPhase.CONFIRMING,
            statusMessage = "Confirming demo payment…"
        )
        return state
    }

    fun completePurchase(paymentMethod: String): CheckoutUiState {
        if (state.phase != CheckoutPhase.CONFIRMING) {
            return state
        }
        val now = clockMs()
        val receipt = CheckoutReceipt(
            orderId = orderIdFactory(now),
            itemId = DemoCatalog.ITEM_ID,
            itemName = DemoCatalog.ITEM_NAME,
            displayPrice = DemoCatalog.DISPLAY_PRICE,
            chargedAmount = DemoCatalog.CHARGED_AMOUNT,
            currency = DemoCatalog.CURRENCY,
            paymentMethod = paymentMethod,
            purchasedAtEpochMs = now
        )
        store.save(CheckoutSnapshot(owned = true, receipt = receipt))
        state = CheckoutUiState(
            phase = CheckoutPhase.CONFIRMED,
            owned = true,
            receipt = receipt,
            statusMessage = "Demo payment confirmed. No charge was made."
        )
        return state
    }

    fun showReceipt(): CheckoutUiState {
        if (state.receipt == null) {
            return state
        }
        state = state.copy(phase = CheckoutPhase.RECEIPT, statusMessage = null)
        return state
    }

    fun dismissReceipt(): CheckoutUiState {
        if (state.phase == CheckoutPhase.RECEIPT || state.phase == CheckoutPhase.CONFIRMED) {
            state = state.copy(
                phase = CheckoutPhase.CATALOG,
                statusMessage = if (state.owned) {
                    "Night Report Unlock is stored on this device."
                } else {
                    null
                }
            )
        }
        return state
    }

    fun resetDemo(): CheckoutUiState {
        store.save(CheckoutSnapshot())
        state = CheckoutUiState()
        return state
    }
}
