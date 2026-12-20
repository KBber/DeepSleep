package com.deepsleep.recorder.checkout

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/**
 * Device-only persistence for the demo unlock flag and receipt.
 * Uses app-private SharedPreferences; no files are shared off-device.
 */
class PrefsCheckoutStore(context: Context) : CheckoutStore {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override fun load(): CheckoutSnapshot {
        val owned = prefs.getBoolean(KEY_OWNED, false)
        val raw = prefs.getString(KEY_RECEIPT, null)
        val receipt = raw?.let {
            runCatching { json.decodeFromString<CheckoutReceipt>(it) }.getOrNull()
        }
        return CheckoutSnapshot(owned = owned && receipt != null, receipt = receipt)
    }

    override fun save(snapshot: CheckoutSnapshot) {
        prefs.edit()
            .putBoolean(KEY_OWNED, snapshot.owned)
            .putString(
                KEY_RECEIPT,
                snapshot.receipt?.let { json.encodeToString(it) }
            )
            .apply()
    }

    companion object {
        private const val PREFS_NAME = "deepsleep_checkout_demo"
        private const val KEY_OWNED = "night_report_unlock_demo"
        private const val KEY_RECEIPT = "night_report_unlock_receipt"
    }
}
