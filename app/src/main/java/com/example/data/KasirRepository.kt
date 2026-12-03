package com.example.data

import android.content.Context
import com.example.R
import com.example.util.currentDateKey
import com.example.util.currentMonthKey
import com.example.util.currentYearKey
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class KasirRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUserId: String): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Pengguna harus masuk dengan Google terlebih dahulu.")
        check(uid == expectedUserId) { "Sesi akun berubah; operasi dibatalkan." }
        return uid
    }

    fun observeMenuItems(userId: String): Flow<List<MenuItem>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/menuItems"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("menuItems")
                .orderBy("sortOrder", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        MenuItem::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedWith(compareBy<MenuItem> { it.sortOrder }.thenBy { it.name.lowercase() })
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeTransactions(userId: String): Flow<List<SaleTransaction>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/transactions"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("transactions")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SaleTransaction::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addMenuItem(
        userId: String,
        name: String,
        category: MenuCategory,
        price: Long,
        available: Boolean,
        sortOrder: Long,
        imageBase64: String = ""
    ): Result<Unit> {
        var docPath = "users/$userId/menuItems"
        return try {
            val uid = requireUserId(userId)
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Nama menu harus 1–80 karakter." }
            require(price in 100L..10_000_000L) { "Harga harus antara Rp 100 hingga Rp 10.000.000." }
            val safeSortOrder = sortOrder.coerceIn(0L, 10_000L)
            val cleanImage = imageBase64.trim()
            require(cleanImage.length <= 150_000) { "Ukuran foto terlalu besar." }

            val docRef = db.collection("users")
                .document(uid)
                .collection("menuItems")
                .document()
            docPath = docRef.path

            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "name" to cleanName,
                "category" to category.name,
                "price" to price,
                "available" to available,
                "sortOrder" to safeSortOrder,
                "imageBase64" to cleanImage.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateMenuItem(
        userId: String,
        itemId: String,
        name: String,
        category: MenuCategory,
        price: Long,
        available: Boolean,
        sortOrder: Long,
        imageBase64: String = ""
    ): Result<Unit> {
        var docPath = "users/$userId/menuItems/$itemId"
        return try {
            val uid = requireUserId(userId)
            require(itemId.isNotBlank()) { "ID menu tidak valid." }
            val cleanName = name.trim()
            require(cleanName.length in 1..80) { "Nama menu harus 1–80 karakter." }
            require(price in 100L..10_000_000L) { "Harga harus antara Rp 100 hingga Rp 10.000.000." }
            val safeSortOrder = sortOrder.coerceIn(0L, 10_000L)
            val cleanImage = imageBase64.trim()
            require(cleanImage.length <= 150_000) { "Ukuran foto terlalu besar." }

            val docRef = db.collection("users")
                .document(uid)
                .collection("menuItems")
                .document(itemId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "name" to cleanName,
                "category" to category.name,
                "price" to price,
                "available" to available,
                "sortOrder" to safeSortOrder,
                "imageBase64" to if (cleanImage.isBlank()) FieldValue.delete() else cleanImage,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteMenuItem(userId: String, itemId: String): Result<Unit> {
        var docPath = "users/$userId/menuItems/$itemId"
        return try {
            val uid = requireUserId(userId)
            require(itemId.isNotBlank()) { "ID menu tidak valid." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("menuItems")
                .document(itemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterMenu(userId: String, existingCount: Int): Result<Unit> {
        val path = "users/$userId/menuItems"
        return try {
            val uid = requireUserId(userId)
            val batch = db.batch()
            val collection = db.collection("users").document(uid).collection("menuItems")
            StarterMenuCatalog.defaultItems.forEachIndexed { index, template ->
                val docRef = collection.document()
                val payload = mapOf(
                    "userId" to uid,
                    "name" to template.name,
                    "category" to template.category.name,
                    "price" to template.price,
                    "available" to true,
                    "sortOrder" to (existingCount + index).toLong().coerceIn(0L, 10_000L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                batch.set(docRef, payload)
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun createTransaction(
        userId: String,
        cartEntries: List<CartEntry>,
        paidAmount: Long,
        note: String
    ): Result<SaleTransaction> {
        var docPath = "users/$userId/transactions"
        return try {
            val uid = requireUserId(userId)
            require(cartEntries.isNotEmpty() && cartEntries.size <= 50) {
                "Pesanan harus berisi 1 hingga 50 jenis menu."
            }
            val lineItems = cartEntries.map { entry ->
                TransactionItem(
                    menuItemId = entry.menuItem.id,
                    name = entry.menuItem.name,
                    category = entry.menuItem.category,
                    unitPrice = entry.menuItem.price,
                    quantity = entry.quantity.toLong(),
                    subtotal = entry.subtotal
                )
            }
            val totalAmount = lineItems.sumOf { it.subtotal }
            val totalQuantity = lineItems.sumOf { it.quantity }
            require(totalAmount in 100L..100_000_000L) { "Total belanja tidak valid." }
            require(totalQuantity in 1L..1000L) { "Jumlah item tidak valid." }
            require(paidAmount in totalAmount..1_000_000_000L) { "Uang pembeli kurang dari total belanja." }
            val changeAmount = paidAmount - totalAmount
            val cleanNote = note.trim().take(200)

            val now = Date()
            val dateKey = currentDateKey(now)
            val monthKey = currentMonthKey(now)
            val yearKey = currentYearKey(now)

            val docRef = db.collection("users")
                .document(uid)
                .collection("transactions")
                .document()
            docPath = docRef.path

            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "items" to lineItems.map { it.toFirestoreMap() },
                "totalAmount" to totalAmount,
                "totalQuantity" to totalQuantity,
                "paidAmount" to paidAmount,
                "changeAmount" to changeAmount,
                "dateKey" to dateKey,
                "monthKey" to monthKey,
                "yearKey" to yearKey,
                "note" to cleanNote.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val filteredPayload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(filteredPayload).await()

            Result.success(
                SaleTransaction(
                    id = docRef.id,
                    userId = uid,
                    items = lineItems,
                    totalAmount = totalAmount,
                    totalQuantity = totalQuantity,
                    paidAmount = paidAmount,
                    changeAmount = changeAmount,
                    dateKey = dateKey,
                    monthKey = monthKey,
                    yearKey = yearKey,
                    note = cleanNote,
                    createdAt = Timestamp.now(),
                    updatedAt = Timestamp.now()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteTransaction(userId: String, transactionId: String): Result<Unit> {
        var docPath = "users/$userId/transactions/$transactionId"
        return try {
            val uid = requireUserId(userId)
            require(transactionId.isNotBlank()) { "ID transaksi tidak valid." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("transactions")
                .document(transactionId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    fun observeExpenses(userId: String): Flow<List<Expense>> = flow {
        val uid = requireUserId(userId)
        val path = "users/$uid/expenses"
        emitAll(
            db.collection("users")
                .document(uid)
                .collection("expenses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Expense::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addExpense(
        userId: String,
        title: String,
        category: ExpenseCategory,
        amount: Long,
        note: String,
        expenseDate: Date = Date()
    ): Result<Unit> {
        var docPath = "users/$userId/expenses"
        return try {
            val uid = requireUserId(userId)
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..100) { "Nama pengeluaran harus 1–100 karakter." }
            require(amount in 100L..100_000_000L) { "Nominal pengeluaran harus antara Rp 100 hingga Rp 100.000.000." }
            val cleanNote = note.trim().take(200)

            val docRef = db.collection("users")
                .document(uid)
                .collection("expenses")
                .document()
            docPath = docRef.path

            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "category" to category.name,
                "amount" to amount,
                "dateKey" to currentDateKey(expenseDate),
                "monthKey" to currentMonthKey(expenseDate),
                "yearKey" to currentYearKey(expenseDate),
                "note" to cleanNote.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val filteredPayload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(filteredPayload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateExpense(
        userId: String,
        expenseId: String,
        title: String,
        category: ExpenseCategory,
        amount: Long,
        note: String
    ): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "ID pengeluaran tidak valid." }
            val cleanTitle = title.trim()
            require(cleanTitle.length in 1..100) { "Nama pengeluaran harus 1–100 karakter." }
            require(amount in 100L..100_000_000L) { "Nominal pengeluaran harus antara Rp 100 hingga Rp 100.000.000." }
            val cleanNote = note.trim().take(200)

            val docRef = db.collection("users")
                .document(uid)
                .collection("expenses")
                .document(expenseId)
            docPath = docRef.path

            val updates = mapOf<String, Any>(
                "title" to cleanTitle,
                "category" to category.name,
                "amount" to amount,
                "note" to if (cleanNote.isBlank()) FieldValue.delete() else cleanNote,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteExpense(userId: String, expenseId: String): Result<Unit> {
        var docPath = "users/$userId/expenses/$expenseId"
        return try {
            val uid = requireUserId(userId)
            require(expenseId.isNotBlank()) { "ID pengeluaran tidak valid." }
            val docRef = db.collection("users")
                .document(uid)
                .collection("expenses")
                .document(expenseId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}
