package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class MenuCategory(val displayName: String) {
    SEBRING("Sebring"),
    MINUMAN("Minuman"),
    KOPI("Kopi"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String?): MenuCategory =
            entries.firstOrNull { it.name == raw } ?: LAINNYA
    }
}

@Keep
@IgnoreExtraProperties
data class MenuItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = MenuCategory.SEBRING.name,
    val price: Long = 0L,
    val available: Boolean = true,
    val sortOrder: Long = 0L,
    val imageBase64: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): MenuCategory = MenuCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class TransactionItem(
    val menuItemId: String = "",
    val name: String = "",
    val category: String = MenuCategory.SEBRING.name,
    val unitPrice: Long = 0L,
    val quantity: Long = 0L,
    val subtotal: Long = 0L
) {
    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "menuItemId" to menuItemId,
        "name" to name,
        "category" to category,
        "unitPrice" to unitPrice,
        "quantity" to quantity,
        "subtotal" to subtotal
    )
}

@Keep
@IgnoreExtraProperties
data class SaleTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val items: List<TransactionItem> = emptyList(),
    val totalAmount: Long = 0L,
    val totalQuantity: Long = 0L,
    val paidAmount: Long = 0L,
    val changeAmount: Long = 0L,
    val dateKey: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ExpenseCategory(val displayName: String) {
    BAHAN_SEBRING("Bahan Sebring"),
    KOPI_MINUMAN("Kopi & Minuman"),
    CUP_KEMASAN("Cup & Kemasan"),
    LAINNYA("Lainnya");

    companion object {
        fun fromRaw(raw: String?): ExpenseCategory =
            entries.firstOrNull { it.name == raw } ?: LAINNYA
    }
}

@Keep
@IgnoreExtraProperties
data class Expense(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val category: String = ExpenseCategory.BAHAN_SEBRING.name,
    val amount: Long = 0L,
    val dateKey: String = "",
    val monthKey: String = "",
    val yearKey: String = "",
    val note: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun categoryEnum(): ExpenseCategory = ExpenseCategory.fromRaw(category)
}

data class CartEntry(
    val menuItem: MenuItem,
    val quantity: Int
) {
    val subtotal: Long get() = menuItem.price * quantity.toLong()
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StarterMenuTemplate(
    val name: String,
    val category: MenuCategory,
    val price: Long
)

object StarterMenuCatalog {
    val defaultItems: List<StarterMenuTemplate> = listOf(
        StarterMenuTemplate("Sebring Original Gurih", MenuCategory.SEBRING, 5000L),
        StarterMenuTemplate("Sebring Pedas Daun Jeruk", MenuCategory.SEBRING, 6000L),
        StarterMenuTemplate("Sebring Extra Pedas", MenuCategory.SEBRING, 6000L),
        StarterMenuTemplate("Makaroni Sebring", MenuCategory.SEBRING, 5000L),
        StarterMenuTemplate("Basreng Pedas Kencur", MenuCategory.SEBRING, 7000L),
        StarterMenuTemplate("Es Teh Manis Jumbo", MenuCategory.MINUMAN, 4000L),
        StarterMenuTemplate("Es Jeruk Segar", MenuCategory.MINUMAN, 5000L),
        StarterMenuTemplate("Es Lemon Tea", MenuCategory.MINUMAN, 6000L),
        StarterMenuTemplate("Es Coklat Creamy", MenuCategory.MINUMAN, 8000L),
        StarterMenuTemplate("Es Kopi Susu Gula Aren", MenuCategory.KOPI, 10000L),
        StarterMenuTemplate("Kopi Hitam Panas", MenuCategory.KOPI, 5000L),
        StarterMenuTemplate("Es Americano", MenuCategory.KOPI, 8000L)
    )
}
