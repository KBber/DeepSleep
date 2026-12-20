package com.deepsleep.recorder.checkout

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CheckoutControllerTest {

    private fun controller(
        store: InMemoryCheckoutStore = InMemoryCheckoutStore(),
        now: Long = 1_735_689_600_000L
    ): Pair<CheckoutController, InMemoryCheckoutStore> {
        val checkout = CheckoutController(
            store = store,
            clockMs = { now },
            orderIdFactory = { "DEMO-TEST-ORDER" }
        )
        return checkout to store
    }

    @Test
    fun `initial catalog is locked and has no receipt`() {
        val (checkout, _) = controller()
        assertEquals(CheckoutPhase.CATALOG, checkout.state.phase)
        assertFalse(checkout.state.owned)
        assertNull(checkout.state.receipt)
    }

    @Test
    fun `open and dismiss sheet without purchasing leaves catalog unlocked`() {
        val (checkout, store) = controller()
        checkout.openSheet()
        assertEquals(CheckoutPhase.SHEET, checkout.state.phase)

        checkout.dismissSheet()
        assertEquals(CheckoutPhase.CATALOG, checkout.state.phase)
        assertFalse(checkout.state.owned)
        assertFalse(store.load().owned)
        assertNull(store.load().receipt)
    }

    @Test
    fun `demo purchase persists unlock and zero-charge receipt on device store`() {
        val (checkout, store) = controller()
        checkout.openSheet()
        checkout.beginConfirm()
        assertEquals(CheckoutPhase.CONFIRMING, checkout.state.phase)

        checkout.completePurchase(paymentMethod = "Google Pay (demo)")
        assertEquals(CheckoutPhase.CONFIRMED, checkout.state.phase)
        assertTrue(checkout.state.owned)

        val receipt = checkout.state.receipt
        assertNotNull(receipt)
        assertEquals("DEMO-TEST-ORDER", receipt!!.orderId)
        assertEquals(DemoCatalog.ITEM_ID, receipt.itemId)
        assertEquals(DemoCatalog.ITEM_NAME, receipt.itemName)
        assertEquals(DemoCatalog.DISPLAY_PRICE, receipt.displayPrice)
        assertEquals(DemoCatalog.CHARGED_AMOUNT, receipt.chargedAmount)
        assertEquals("Google Pay (demo)", receipt.paymentMethod)
        assertEquals(DemoCatalog.DEMO_NOTICE, receipt.demoNotice)
        assertEquals(1_735_689_600_000L, receipt.purchasedAtEpochMs)

        val saved = store.load()
        assertTrue(saved.owned)
        assertEquals(receipt, saved.receipt)
    }

    @Test
    fun `reload restores owned unlock and receipt from store`() {
        val store = InMemoryCheckoutStore()
        val (first, _) = controller(store)
        first.openSheet()
        first.beginConfirm()
        first.completePurchase("Google Pay (demo)")

        val restored = CheckoutController(store)
        assertEquals(CheckoutPhase.CATALOG, restored.state.phase)
        assertTrue(restored.state.owned)
        assertEquals("DEMO-TEST-ORDER", restored.state.receipt?.orderId)
    }

    @Test
    fun `owned item cannot open the payment sheet again`() {
        val (checkout, _) = controller()
        checkout.openSheet()
        checkout.beginConfirm()
        checkout.completePurchase("Google Pay (demo)")
        checkout.dismissReceipt()

        checkout.openSheet()
        assertEquals(CheckoutPhase.CATALOG, checkout.state.phase)
        assertTrue(checkout.state.owned)
    }

    @Test
    fun `confirm is ignored unless the sheet is open`() {
        val (checkout, store) = controller()
        checkout.beginConfirm()
        checkout.completePurchase("Google Pay (demo)")
        assertEquals(CheckoutPhase.CATALOG, checkout.state.phase)
        assertFalse(store.load().owned)
    }

    @Test
    fun `receipt can be shown from confirmation and dismissed back to catalog`() {
        val (checkout, _) = controller()
        checkout.openSheet()
        checkout.beginConfirm()
        checkout.completePurchase("Google Pay (demo)")

        checkout.showReceipt()
        assertEquals(CheckoutPhase.RECEIPT, checkout.state.phase)

        checkout.dismissReceipt()
        assertEquals(CheckoutPhase.CATALOG, checkout.state.phase)
        assertTrue(checkout.state.owned)
    }

    @Test
    fun `reset clears on-device demo unlock so checkout can run again`() {
        val (checkout, store) = controller()
        checkout.openSheet()
        checkout.beginConfirm()
        checkout.completePurchase("Google Pay (demo)")

        checkout.resetDemo()
        assertEquals(CheckoutPhase.CATALOG, checkout.state.phase)
        assertFalse(checkout.state.owned)
        assertNull(checkout.state.receipt)
        assertFalse(store.load().owned)
        assertNull(store.load().receipt)

        checkout.openSheet()
        assertEquals(CheckoutPhase.SHEET, checkout.state.phase)
    }
}
