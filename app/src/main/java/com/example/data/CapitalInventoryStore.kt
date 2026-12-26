package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class StockCapitalItem(
    val id: String = UUID.randomUUID().toString(),
    val name: String = "",
    val stock: Int = 0,
    val marketCostPrice: Long = 0L,
    val linkedMenuItemId: String = "",
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val totalValue: Long get() = stock.coerceAtLeast(0).toLong() * marketCostPrice.coerceAtLeast(0L)
}

data class CapitalSummary(
    val items: List<StockCapitalItem> = emptyList(),
    val externalCashOnHand: Long = 0L
) {
    val totalItemCount: Int get() = items.size
    val totalStockUnits: Long get() = items.sumOf { it.stock.coerceAtLeast(0).toLong() }
    val totalStockValue: Long get() = items.sumOf { it.totalValue }
    val totalRotatingCapital: Long get() = totalStockValue + externalCashOnHand.coerceAtLeast(0L)
}

/**
 * Persists warung stock items (with market cost price) and external cash on hand locally per user.
 * Stored in SharedPreferences so it works offline and never conflicts with strict Firestore rules.
 */
class CapitalInventoryStore(
    context: Context,
    private val userId: String
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "kasir_capital_store_$userId",
        Context.MODE_PRIVATE
    )

    fun load(): CapitalSummary {
        val raw = prefs.getString(KEY_PAYLOAD, null) ?: return CapitalSummary()
        return try {
            val root = JSONObject(raw)
            val externalCash = root.optLong(KEY_EXTERNAL_CASH, 0L).coerceAtLeast(0L)
            val jsonItems = root.optJSONArray(KEY_ITEMS) ?: JSONArray()
            val items = buildList {
                for (i in 0 until jsonItems.length()) {
                    val obj = jsonItems.optJSONObject(i) ?: continue
                    val name = obj.optString(KEY_NAME, "").trim()
                    if (name.isEmpty()) continue
                    add(
                        StockCapitalItem(
                            id = obj.optString(KEY_ID).ifBlank { UUID.randomUUID().toString() },
                            name = name,
                            stock = obj.optInt(KEY_STOCK, 0).coerceAtLeast(0),
                            marketCostPrice = obj.optLong(KEY_MARKET_COST, 0L).coerceAtLeast(0L),
                            linkedMenuItemId = obj.optString(KEY_LINKED_MENU_ID, ""),
                            updatedAtMillis = obj.optLong(KEY_UPDATED_AT, System.currentTimeMillis())
                        )
                    )
                }
            }
            CapitalSummary(items = items, externalCashOnHand = externalCash)
        } catch (_: Exception) {
            CapitalSummary()
        }
    }

    fun save(summary: CapitalSummary) {
        val jsonItems = JSONArray()
        summary.items.forEach { item ->
            jsonItems.put(
                JSONObject().apply {
                    put(KEY_ID, item.id)
                    put(KEY_NAME, item.name)
                    put(KEY_STOCK, item.stock.coerceAtLeast(0))
                    put(KEY_MARKET_COST, item.marketCostPrice.coerceAtLeast(0L))
                    put(KEY_LINKED_MENU_ID, item.linkedMenuItemId)
                    put(KEY_UPDATED_AT, item.updatedAtMillis)
                }
            )
        }
        val root = JSONObject().apply {
            put(KEY_EXTERNAL_CASH, summary.externalCashOnHand.coerceAtLeast(0L))
            put(KEY_ITEMS, jsonItems)
        }
        prefs.edit().putString(KEY_PAYLOAD, root.toString()).apply()
    }

    private companion object {
        const val KEY_PAYLOAD = "capital_payload_v1"
        const val KEY_EXTERNAL_CASH = "externalCashOnHand"
        const val KEY_ITEMS = "items"
        const val KEY_ID = "id"
        const val KEY_NAME = "name"
        const val KEY_STOCK = "stock"
        const val KEY_MARKET_COST = "marketCostPrice"
        const val KEY_LINKED_MENU_ID = "linkedMenuItemId"
        const val KEY_UPDATED_AT = "updatedAtMillis"
    }
}
