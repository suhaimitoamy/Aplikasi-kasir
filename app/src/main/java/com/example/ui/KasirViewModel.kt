package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CapitalInventoryStore
import com.example.data.CapitalSummary
import com.example.data.CartEntry
import com.example.data.Expense
import com.example.data.ExpenseCategory
import com.example.data.KasirRepository
import com.example.data.MenuCategory
import com.example.data.MenuItem
import com.example.data.SaleTransaction
import com.example.data.StockCapitalItem
import com.example.data.UiState
import com.example.util.currentDateKey
import com.example.util.currentMonthKey
import com.example.util.currentYearKey
import com.example.util.formatDayLabel
import com.example.util.formatMonthLabel
import com.example.util.formatYearLabel
import com.example.util.shortIndonesianMonth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale

enum class RecapPeriod {
    DAILY,
    MONTHLY,
    YEARLY
}

data class CategoryBreakdown(
    val category: MenuCategory,
    val revenue: Long,
    val quantity: Long
)

data class TopItemSummary(
    val name: String,
    val category: MenuCategory,
    val quantity: Long,
    val revenue: Long
)

data class ChartBarPoint(
    val label: String,
    val value: Long,
    val highlighted: Boolean = false
)

data class ExpenseBreakdown(
    val category: ExpenseCategory,
    val amount: Long,
    val count: Int
)

data class RecapSummary(
    val period: RecapPeriod,
    val periodLabel: String,
    val isCurrentPeriod: Boolean,
    val totalRevenue: Long,
    val totalExpenses: Long,
    val netProfit: Long,
    val transactionCount: Int,
    val totalItemsSold: Long,
    val averageOrder: Long,
    val transactions: List<SaleTransaction>,
    val expenses: List<Expense>,
    val categoryBreakdowns: List<CategoryBreakdown>,
    val expenseBreakdowns: List<ExpenseBreakdown>,
    val topItems: List<TopItemSummary>,
    val chartBars: List<ChartBarPoint>
)

data class CartSummary(
    val entries: List<CartEntry> = emptyList(),
    val totalAmount: Long = 0L,
    val totalQuantity: Int = 0
)

class KasirViewModel(
    private val repository: KasirRepository,
    private val currentUserId: String,
    private val capitalStore: CapitalInventoryStore? = null
) : ViewModel() {

    val menuState: StateFlow<UiState<List<MenuItem>>> = repository.observeMenuItems(currentUserId)
        .map<List<MenuItem>, UiState<List<MenuItem>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing menu items", rootError)
            emit(UiState.Error(rootError.message ?: "Gagal memuat daftar menu"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val transactionsState: StateFlow<UiState<List<SaleTransaction>>> =
        repository.observeTransactions(currentUserId)
            .map<List<SaleTransaction>, UiState<List<SaleTransaction>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing transactions", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat riwayat transaksi"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val expensesState: StateFlow<UiState<List<Expense>>> =
        repository.observeExpenses(currentUserId)
            .map<List<Expense>, UiState<List<Expense>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing expenses", rootError)
                emit(UiState.Error(rootError.message ?: "Gagal memuat catatan pengeluaran"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private val _cartQuantities = MutableStateFlow<Map<String, Int>>(emptyMap())
    val cartQuantities: StateFlow<Map<String, Int>> = _cartQuantities.asStateFlow()

    val cartSummary: StateFlow<CartSummary> = combine(menuState, _cartQuantities) { menuUi, qtyMap ->
        val items = (menuUi as? UiState.Success)?.data ?: emptyList()
        val itemById = items.associateBy { it.id }
        val entries = qtyMap.mapNotNull { (menuId, qty) ->
            val menu = itemById[menuId]
            if (menu != null && qty > 0) CartEntry(menu, qty) else null
        }.sortedBy { it.menuItem.sortOrder }
        CartSummary(
            entries = entries,
            totalAmount = entries.sumOf { it.subtotal },
            totalQuantity = entries.sumOf { it.quantity }
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = CartSummary()
    )

    val todayRevenue: StateFlow<Long> = transactionsState
        .map { state ->
            val todayKey = currentDateKey()
            val list = (state as? UiState.Success)?.data ?: emptyList()
            list.filter { it.dateKey == todayKey }.sumOf { it.totalAmount }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = 0L
        )

    private val _selectedRecapPeriod = MutableStateFlow(RecapPeriod.DAILY)
    val selectedRecapPeriod: StateFlow<RecapPeriod> = _selectedRecapPeriod.asStateFlow()

    private val _periodOffset = MutableStateFlow(0)

    val recapSummary: StateFlow<RecapSummary> = combine(
        transactionsState,
        expensesState,
        _selectedRecapPeriod,
        _periodOffset
    ) { txState, expState, period, offset ->
        val allTransactions = (txState as? UiState.Success)?.data ?: emptyList()
        val allExpenses = (expState as? UiState.Success)?.data ?: emptyList()
        buildRecapSummary(allTransactions, allExpenses, period, offset)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = buildRecapSummary(emptyList(), emptyList(), RecapPeriod.DAILY, 0)
    )

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _completedTransaction = MutableStateFlow<SaleTransaction?>(null)
    val completedTransaction: StateFlow<SaleTransaction?> = _completedTransaction.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    private val _capitalSummary = MutableStateFlow(capitalStore?.load() ?: CapitalSummary())
    val capitalSummary: StateFlow<CapitalSummary> = _capitalSummary.asStateFlow()

    fun addToCart(menuItem: MenuItem) {
        _cartQuantities.update { current ->
            val next = (current[menuItem.id] ?: 0) + 1
            if (next <= 99) current + (menuItem.id to next) else current
        }
    }

    fun decrementFromCart(menuItemId: String) {
        _cartQuantities.update { current ->
            val existing = current[menuItemId] ?: 0
            when {
                existing <= 1 -> current - menuItemId
                else -> current + (menuItemId to (existing - 1))
            }
        }
    }

    fun removeFromCart(menuItemId: String) {
        _cartQuantities.update { it - menuItemId }
    }

    fun clearCart() {
        _cartQuantities.value = emptyMap()
    }

    fun dismissCompletedTransaction() {
        _completedTransaction.value = null
    }

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun submitSale(paidAmount: Long, note: String) {
        val summary = cartSummary.value
        if (summary.entries.isEmpty()) return
        if (paidAmount < summary.totalAmount) {
            _feedbackMessage.value = "Uang pembeli kurang dari total belanja."
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.createTransaction(
                userId = currentUserId,
                cartEntries = summary.entries,
                paidAmount = paidAmount,
                note = note
            )
            _isBusy.value = false
            result.onSuccess { savedTx ->
                deductStockForSale(savedTx.items)
                _cartQuantities.value = emptyMap()
                _completedTransaction.value = savedTx
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan transaksi."
            }
        }
    }

    fun selectRecapPeriod(period: RecapPeriod) {
        _selectedRecapPeriod.value = period
        _periodOffset.value = 0
    }

    fun navigatePeriod(delta: Int) {
        _periodOffset.update { current ->
            val next = current + delta
            if (next > 0) 0 else next
        }
    }

    fun resetPeriodToCurrent() {
        _periodOffset.value = 0
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteTransaction(currentUserId, transactionId)
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value = "Transaksi dihapus dari rekapan."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menghapus transaksi."
            }
        }
    }

    fun saveExpense(
        editingExpense: Expense?,
        title: String,
        category: ExpenseCategory,
        amount: Long,
        note: String,
        onSaved: () -> Unit
    ) {
        val targetDate = if (_selectedRecapPeriod.value == RecapPeriod.DAILY && _periodOffset.value != 0) {
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, _periodOffset.value) }.time
        } else {
            java.util.Date()
        }
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingExpense == null) {
                repository.addExpense(
                    userId = currentUserId,
                    title = title,
                    category = category,
                    amount = amount,
                    note = note,
                    expenseDate = targetDate
                )
            } else {
                repository.updateExpense(
                    userId = currentUserId,
                    expenseId = editingExpense.id,
                    title = title,
                    category = category,
                    amount = amount,
                    note = note
                )
            }
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value =
                    if (editingExpense == null) "Pengeluaran berhasil dicatat." else "Pengeluaran diperbarui."
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan pengeluaran."
            }
        }
    }

    fun deleteExpense(expenseId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteExpense(currentUserId, expenseId)
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value = "Pengeluaran dihapus."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menghapus pengeluaran."
            }
        }
    }

    fun seedStarterMenu() {
        val currentCount = (menuState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.seedStarterMenu(currentUserId, currentCount)
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value = "Menu bawaan stand berhasil ditambahkan."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menambahkan menu bawaan."
            }
        }
    }

    fun saveMenuItem(
        editingItem: MenuItem?,
        name: String,
        category: MenuCategory,
        price: Long,
        available: Boolean,
        imageBase64: String,
        onSaved: () -> Unit
    ) {
        val currentCount = (menuState.value as? UiState.Success)?.data?.size ?: 0
        viewModelScope.launch {
            _isBusy.value = true
            val result = if (editingItem == null) {
                repository.addMenuItem(
                    userId = currentUserId,
                    name = name,
                    category = category,
                    price = price,
                    available = available,
                    sortOrder = currentCount.toLong(),
                    imageBase64 = imageBase64
                )
            } else {
                repository.updateMenuItem(
                    userId = currentUserId,
                    itemId = editingItem.id,
                    name = name,
                    category = category,
                    price = price,
                    available = available,
                    sortOrder = editingItem.sortOrder,
                    imageBase64 = imageBase64
                )
            }
            _isBusy.value = false
            result.onSuccess {
                _feedbackMessage.value =
                    if (editingItem == null) "Menu baru tersimpan." else "Menu diperbarui."
                onSaved()
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menyimpan menu."
            }
        }
    }

    fun toggleMenuAvailability(item: MenuItem) {
        viewModelScope.launch {
            val result = repository.updateMenuItem(
                userId = currentUserId,
                itemId = item.id,
                name = item.name,
                category = item.categoryEnum(),
                price = item.price,
                available = !item.available,
                sortOrder = item.sortOrder,
                imageBase64 = item.imageBase64
            )
            result.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal mengubah status menu."
            }
        }
    }

    fun deleteMenuItem(itemId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.deleteMenuItem(currentUserId, itemId)
            _isBusy.value = false
            result.onSuccess {
                _cartQuantities.update { it - itemId }
                _feedbackMessage.value = "Menu dihapus."
            }.onFailure { err ->
                _feedbackMessage.value = err.localizedMessage ?: "Gagal menghapus menu."
            }
        }
    }

    private fun buildRecapSummary(
        allTransactions: List<SaleTransaction>,
        allExpenses: List<Expense>,
        period: RecapPeriod,
        offset: Int
    ): RecapSummary {
        val cal = Calendar.getInstance()
        when (period) {
            RecapPeriod.DAILY -> cal.add(Calendar.DAY_OF_YEAR, offset)
            RecapPeriod.MONTHLY -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                cal.add(Calendar.MONTH, offset)
            }
            RecapPeriod.YEARLY -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                cal.add(Calendar.YEAR, offset)
            }
        }

        val targetDateKey = currentDateKey(cal.time)
        val targetMonthKey = currentMonthKey(cal.time)
        val targetYearKey = currentYearKey(cal.time)

        val filtered = when (period) {
            RecapPeriod.DAILY -> allTransactions.filter { it.dateKey == targetDateKey }
            RecapPeriod.MONTHLY -> allTransactions.filter { it.monthKey == targetMonthKey }
            RecapPeriod.YEARLY -> allTransactions.filter { it.yearKey == targetYearKey }
        }

        val filteredExpenses = when (period) {
            RecapPeriod.DAILY -> allExpenses.filter { it.dateKey == targetDateKey }
            RecapPeriod.MONTHLY -> allExpenses.filter { it.monthKey == targetMonthKey }
            RecapPeriod.YEARLY -> allExpenses.filter { it.yearKey == targetYearKey }
        }

        val totalRevenue = filtered.sumOf { it.totalAmount }
        val totalExpenses = filteredExpenses.sumOf { it.amount }
        val netProfit = totalRevenue - totalExpenses
        val txCount = filtered.size
        val totalItems = filtered.sumOf { it.totalQuantity }
        val avgOrder = if (txCount > 0) totalRevenue / txCount else 0L

        val expenseBreakdowns = filteredExpenses
            .groupBy { it.categoryEnum() }
            .map { (cat, list) ->
                ExpenseBreakdown(
                    category = cat,
                    amount = list.sumOf { it.amount },
                    count = list.size
                )
            }
            .sortedByDescending { it.amount }

        val allItems = filtered.flatMap { it.items }

        val categoryMap = mutableMapOf<MenuCategory, Pair<Long, Long>>()
        allItems.forEach { item ->
            val cat = MenuCategory.fromRaw(item.category)
            val prev = categoryMap[cat] ?: (0L to 0L)
            categoryMap[cat] = (prev.first + item.subtotal) to (prev.second + item.quantity)
        }
        val categoryBreakdowns = categoryMap.entries
            .map { (cat, pair) -> CategoryBreakdown(cat, pair.first, pair.second) }
            .sortedByDescending { it.revenue }

        val topItemMap = mutableMapOf<String, TopItemSummary>()
        allItems.forEach { item ->
            val key = "${item.name}|${item.category}"
            val existing = topItemMap[key]
            topItemMap[key] = if (existing == null) {
                TopItemSummary(
                    name = item.name,
                    category = MenuCategory.fromRaw(item.category),
                    quantity = item.quantity,
                    revenue = item.subtotal
                )
            } else {
                existing.copy(
                    quantity = existing.quantity + item.quantity,
                    revenue = existing.revenue + item.subtotal
                )
            }
        }
        val topItems = topItemMap.values
            .sortedWith(compareByDescending<TopItemSummary> { it.quantity }.thenByDescending { it.revenue })
            .take(5)

        val chartBars: List<ChartBarPoint> = when (period) {
            RecapPeriod.DAILY -> emptyList()
            RecapPeriod.MONTHLY -> {
                val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val todayCal = Calendar.getInstance()
                val todayDay = if (offset == 0) todayCal.get(Calendar.DAY_OF_MONTH) else -1
                val byDay = filtered.groupBy { tx ->
                    tx.dateKey.takeLast(2).toIntOrNull() ?: 0
                }.mapValues { (_, list) -> list.sumOf { it.totalAmount } }
                (1..maxDay).map { day ->
                    ChartBarPoint(
                        label = day.toString(),
                        value = byDay[day] ?: 0L,
                        highlighted = day == todayDay
                    )
                }
            }
            RecapPeriod.YEARLY -> {
                val todayCal = Calendar.getInstance()
                val currentMonthIdx = if (offset == 0) todayCal.get(Calendar.MONTH) else -1
                val byMonth = filtered.groupBy { tx ->
                    tx.monthKey.takeLast(2).toIntOrNull() ?: 0
                }.mapValues { (_, list) -> list.sumOf { it.totalAmount } }
                (0..11).map { monthIdx ->
                    val monthNum = monthIdx + 1
                    ChartBarPoint(
                        label = shortIndonesianMonth(monthIdx),
                        value = byMonth[monthNum] ?: 0L,
                        highlighted = monthIdx == currentMonthIdx
                    )
                }
            }
        }

        val label = when (period) {
            RecapPeriod.DAILY -> formatDayLabel(cal)
            RecapPeriod.MONTHLY -> formatMonthLabel(cal).replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale("id", "ID")) else it.toString()
            }
            RecapPeriod.YEARLY -> formatYearLabel(cal)
        }

        return RecapSummary(
            period = period,
            periodLabel = label,
            isCurrentPeriod = offset == 0,
            totalRevenue = totalRevenue,
            totalExpenses = totalExpenses,
            netProfit = netProfit,
            transactionCount = txCount,
            totalItemsSold = totalItems,
            averageOrder = avgOrder,
            transactions = filtered,
            expenses = filteredExpenses,
            categoryBreakdowns = categoryBreakdowns,
            expenseBreakdowns = expenseBreakdowns,
            topItems = topItems,
            chartBars = chartBars
        )
    }

    fun saveStockItem(
        editingItemId: String?,
        name: String,
        stock: Int,
        marketCostPrice: Long,
        linkedMenuItemId: String = "",
        onSaved: () -> Unit = {}
    ) {
        val cleanName = name.trim()
        if (cleanName.isEmpty()) {
            _feedbackMessage.value = "Nama barang wajib diisi."
            return
        }
        val safeStock = stock.coerceAtLeast(0)
        val safeCost = marketCostPrice.coerceAtLeast(0L)
        val now = System.currentTimeMillis()
        updateCapitalSummary { current ->
            val updatedItems = if (editingItemId.isNullOrBlank()) {
                current.items + StockCapitalItem(
                    name = cleanName,
                    stock = safeStock,
                    marketCostPrice = safeCost,
                    linkedMenuItemId = linkedMenuItemId,
                    updatedAtMillis = now
                )
            } else {
                current.items.map { existing ->
                    if (existing.id == editingItemId) {
                        existing.copy(
                            name = cleanName,
                            stock = safeStock,
                            marketCostPrice = safeCost,
                            linkedMenuItemId = linkedMenuItemId.ifBlank { existing.linkedMenuItemId },
                            updatedAtMillis = now
                        )
                    } else {
                        existing
                    }
                }
            }
            current.copy(items = updatedItems.sortedBy { it.name.lowercase() })
        }
        _feedbackMessage.value = if (editingItemId.isNullOrBlank()) {
            "Barang \"$cleanName\" ditambahkan."
        } else {
            "Stok \"$cleanName\" diperbarui."
        }
        onSaved()
    }

    fun adjustStock(itemId: String, delta: Int) {
        updateCapitalSummary { current ->
            val updated = current.items.map { item ->
                if (item.id == itemId) {
                    item.copy(
                        stock = (item.stock + delta).coerceAtLeast(0),
                        updatedAtMillis = System.currentTimeMillis()
                    )
                } else {
                    item
                }
            }
            current.copy(items = updated)
        }
    }

    fun deleteStockItem(itemId: String) {
        updateCapitalSummary { current ->
            current.copy(items = current.items.filterNot { it.id == itemId })
        }
        _feedbackMessage.value = "Barang dihapus dari daftar stok."
    }

    fun setExternalCashOnHand(amount: Long) {
        updateCapitalSummary { current ->
            current.copy(externalCashOnHand = amount.coerceAtLeast(0L))
        }
        _feedbackMessage.value = "Modal uang luar diperbarui."
    }

    fun adjustExternalCashOnHand(delta: Long) {
        updateCapitalSummary { current ->
            current.copy(externalCashOnHand = (current.externalCashOnHand + delta).coerceAtLeast(0L))
        }
    }

    private fun deductStockForSale(soldItems: List<com.example.data.TransactionItem>) {
        if (soldItems.isEmpty()) return
        val qtyByMenuId = mutableMapOf<String, Int>()
        val qtyByLowerName = mutableMapOf<String, Int>()
        soldItems.forEach { sold ->
            val qty = sold.quantity.toInt().coerceAtLeast(0)
            if (qty <= 0) return@forEach
            if (sold.menuItemId.isNotBlank()) {
                qtyByMenuId[sold.menuItemId] = (qtyByMenuId[sold.menuItemId] ?: 0) + qty
            }
            val lowerName = sold.name.trim().lowercase()
            if (lowerName.isNotEmpty()) {
                qtyByLowerName[lowerName] = (qtyByLowerName[lowerName] ?: 0) + qty
            }
        }
        if (qtyByMenuId.isEmpty() && qtyByLowerName.isEmpty()) return

        val now = System.currentTimeMillis()
        updateCapitalSummary { current ->
            var changed = false
            val updatedItems = current.items.map { stockItem ->
                val deductQty = when {
                    stockItem.linkedMenuItemId.isNotBlank() ->
                        qtyByMenuId[stockItem.linkedMenuItemId] ?: 0
                    else ->
                        qtyByLowerName[stockItem.name.trim().lowercase()] ?: 0
                }
                if (deductQty > 0) {
                    changed = true
                    stockItem.copy(
                        stock = (stockItem.stock - deductQty).coerceAtLeast(0),
                        updatedAtMillis = now
                    )
                } else {
                    stockItem
                }
            }
            if (changed) current.copy(items = updatedItems) else current
        }
    }

    private fun updateCapitalSummary(transform: (CapitalSummary) -> CapitalSummary) {
        _capitalSummary.update { current ->
            val next = transform(current)
            capitalStore?.save(next)
            next
        }
    }

    private companion object {
        const val TAG = "KasirViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
