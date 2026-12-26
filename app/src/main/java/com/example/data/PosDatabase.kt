package com.example.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PosDatabase(context: Context) :
    SQLiteOpenHelper(context.applicationContext, DB_NAME, null, DB_VERSION) {

    private val dbLock = Any()

    companion object {
        const val DB_NAME = "amar_dokan_pro.db"
        const val DB_VERSION = 2

        private const val T_PRODUCTS = "products"
        private const val T_SALES = "sales"
        private const val T_SALE_ITEMS = "sale_items"
        private const val T_CUSTOMERS = "customers"
        private const val T_DUE_TX = "due_transactions"
        private const val T_SUPPLIERS = "suppliers"
        private const val T_EXPENSES = "expenses"
        private const val T_SUBSCRIPTIONS = "subscriptions"
        private const val T_MFS_SUMMARY = "mfs_daily_summary"
        private const val T_SYNC_QUEUE = "sync_queue"

        @Volatile
        private var instance: PosDatabase? = null

        fun getInstance(context: Context): PosDatabase =
            instance ?: synchronized(this) {
                instance ?: PosDatabase(context.applicationContext).also { instance = it }
            }
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_PRODUCTS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                barcode TEXT NOT NULL DEFAULT '',
                category TEXT NOT NULL DEFAULT 'সাধারণ',
                buy_price REAL NOT NULL DEFAULT 0,
                sell_price REAL NOT NULL DEFAULT 0,
                stock_qty INTEGER NOT NULL DEFAULT 0,
                low_stock_threshold INTEGER NOT NULL DEFAULT 5,
                unit TEXT NOT NULL DEFAULT 'পিস',
                imei_serial TEXT NOT NULL DEFAULT '',
                expiry_date_millis INTEGER NOT NULL DEFAULT 0,
                product_photo_path TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_products_barcode ON $T_PRODUCTS(barcode)")

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_CUSTOMERS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                address TEXT NOT NULL DEFAULT '',
                total_due REAL NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_SALES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                invoice_no TEXT NOT NULL,
                customer_id INTEGER,
                customer_name TEXT NOT NULL DEFAULT 'নগদ ক্রেতা',
                subtotal REAL NOT NULL DEFAULT 0,
                discount REAL NOT NULL DEFAULT 0,
                total REAL NOT NULL DEFAULT 0,
                profit REAL NOT NULL DEFAULT 0,
                paid_amount REAL NOT NULL DEFAULT 0,
                due_amount REAL NOT NULL DEFAULT 0,
                payment_method TEXT NOT NULL DEFAULT 'CASH',
                secondary_payment_method TEXT NOT NULL DEFAULT '',
                secondary_paid_amount REAL NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_SALE_ITEMS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                sale_id INTEGER NOT NULL,
                product_id INTEGER NOT NULL DEFAULT 0,
                product_name TEXT NOT NULL,
                barcode TEXT NOT NULL DEFAULT '',
                qty INTEGER NOT NULL DEFAULT 1,
                buy_price REAL NOT NULL DEFAULT 0,
                sell_price REAL NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_DUE_TX (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                customer_id INTEGER NOT NULL,
                type TEXT NOT NULL,
                amount REAL NOT NULL DEFAULT 0,
                payment_method TEXT NOT NULL DEFAULT 'CASH',
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_SUPPLIERS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                name TEXT NOT NULL,
                phone TEXT NOT NULL DEFAULT '',
                company TEXT NOT NULL DEFAULT '',
                total_payable REAL NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_EXPENSES (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                title TEXT NOT NULL,
                category TEXT NOT NULL DEFAULT 'দোকান খরচ',
                amount REAL NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_SUBSCRIPTIONS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                service_name TEXT NOT NULL,
                customer_name TEXT NOT NULL,
                customer_phone TEXT NOT NULL DEFAULT '',
                account_note TEXT NOT NULL DEFAULT '',
                cost_price REAL NOT NULL DEFAULT 0,
                sale_price REAL NOT NULL DEFAULT 0,
                start_date_millis INTEGER NOT NULL DEFAULT 0,
                expiry_date_millis INTEGER NOT NULL DEFAULT 0,
                status TEXT NOT NULL DEFAULT 'ACTIVE'
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_MFS_SUMMARY (
                date_key TEXT PRIMARY KEY,
                bkash_total REAL NOT NULL DEFAULT 0,
                nagad_total REAL NOT NULL DEFAULT 0,
                note TEXT NOT NULL DEFAULT '',
                updated_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $T_SYNC_QUEUE (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                entity_type TEXT NOT NULL,
                operation TEXT NOT NULL,
                entity_id INTEGER NOT NULL DEFAULT 0,
                stock_delta INTEGER NOT NULL DEFAULT 0,
                payload_json TEXT NOT NULL DEFAULT '{}',
                status TEXT NOT NULL DEFAULT 'PENDING',
                created_at INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        // Non-destructive migration strategy: preserve all existing user rows
        onCreate(db)
        addColumnIfMissing(db, T_PRODUCTS, "expiry_date_millis", "INTEGER NOT NULL DEFAULT 0")
        addColumnIfMissing(db, T_PRODUCTS, "product_photo_path", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, T_SALES, "secondary_payment_method", "TEXT NOT NULL DEFAULT ''")
        addColumnIfMissing(db, T_SALES, "secondary_paid_amount", "REAL NOT NULL DEFAULT 0")
    }

    private fun addColumnIfMissing(
        db: SQLiteDatabase,
        table: String,
        column: String,
        definition: String
    ) {
        val exists = db.rawQuery("PRAGMA table_info($table)", null).use { c ->
            var found = false
            val nameIdx = c.getColumnIndex("name")
            while (c.moveToNext()) {
                if (nameIdx >= 0 && c.getString(nameIdx).equals(column, ignoreCase = true)) {
                    found = true
                    break
                }
            }
            found
        }
        if (!exists) {
            db.execSQL("ALTER TABLE $table ADD COLUMN $column $definition")
        }
    }

    private fun enqueueSyncInternal(
        db: SQLiteDatabase,
        entityType: String,
        operation: String,
        entityId: Long,
        stockDelta: Int = 0,
        payloadJson: String = "{}"
    ) {
        runCatching {
            val cv = ContentValues().apply {
                put("entity_type", entityType)
                put("operation", operation)
                put("entity_id", entityId)
                put("stock_delta", stockDelta)
                put("payload_json", payloadJson)
                put("status", "PENDING")
                put("created_at", System.currentTimeMillis())
            }
            db.insert(T_SYNC_QUEUE, null, cv)
        }
    }

    private fun startOfTodayMillis(): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    fun todayDateKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    // ---------------- PRODUCTS ----------------

    suspend fun getAllProducts(): List<Product> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<Product>()
            readableDatabase.rawQuery(
                "SELECT * FROM $T_PRODUCTS ORDER BY name COLLATE NOCASE ASC",
                null
            ).use { c ->
                while (c.moveToNext()) list.add(c.toProduct())
            }
            list
        }
    }

    suspend fun findProductByBarcode(barcode: String): Product? = withContext(Dispatchers.IO) {
        val code = barcode.trim()
        if (code.isEmpty()) return@withContext null
        synchronized(dbLock) {
            readableDatabase.rawQuery(
                "SELECT * FROM $T_PRODUCTS WHERE barcode = ? OR imei_serial = ? LIMIT 1",
                arrayOf(code, code)
            ).use { c ->
                if (c.moveToFirst()) c.toProduct() else null
            }
        }
    }

    suspend fun upsertProduct(product: Product): Long = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val cv = ContentValues().apply {
                put("name", product.name.trim())
                put("barcode", product.barcode.trim())
                put("category", product.category.trim().ifEmpty { "সাধারণ" })
                put("buy_price", product.buyPrice)
                put("sell_price", product.sellPrice)
                put("stock_qty", product.stockQty.coerceAtLeast(0))
                put("low_stock_threshold", product.lowStockThreshold.coerceAtLeast(0))
                put("unit", product.unit.trim().ifEmpty { "পিস" })
                put("imei_serial", product.imeiOrSerial.trim())
                put("expiry_date_millis", product.expiryDateMillis)
                put("product_photo_path", product.productPhotoPath.trim())
                put("updated_at", System.currentTimeMillis())
            }
            val db = writableDatabase
            val savedId = if (product.id > 0L) {
                db.update(T_PRODUCTS, cv, "id = ?", arrayOf(product.id.toString()))
                product.id
            } else {
                db.insert(T_PRODUCTS, null, cv)
            }
            val payload = org.json.JSONObject().apply {
                put("id", savedId)
                put("name", product.name.trim())
                put("barcode", product.barcode.trim())
                put("category", product.category.trim().ifEmpty { "সাধারণ" })
                put("buyPrice", product.buyPrice)
                put("sellPrice", product.sellPrice)
                put("stockQty", product.stockQty.coerceAtLeast(0))
                put("imeiOrSerial", product.imeiOrSerial.trim())
                put("expiryDateMillis", product.expiryDateMillis)
            }.toString()
            enqueueSyncInternal(db, "PRODUCT", "UPSERT", savedId, payloadJson = payload)
            savedId
        }
    }

    suspend fun adjustProductStock(productId: Long, delta: Int): Product? = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val db = writableDatabase
            db.execSQL(
                "UPDATE $T_PRODUCTS SET stock_qty = MAX(0, stock_qty + ?), updated_at = ? WHERE id = ?",
                arrayOf<Any>(delta, System.currentTimeMillis(), productId)
            )
            // Queue atomic stock delta (+qty / -qty) for offline-first Firestore sync
            enqueueSyncInternal(
                db = db,
                entityType = "STOCK_DELTA",
                operation = "DELTA",
                entityId = productId,
                stockDelta = delta,
                payloadJson = """{"productId":$productId,"delta":$delta}"""
            )
            db.rawQuery("SELECT * FROM $T_PRODUCTS WHERE id = ? LIMIT 1", arrayOf(productId.toString())).use { c ->
                if (c.moveToFirst()) c.toProduct() else null
            }
        }
    }

    suspend fun deleteProduct(productId: Long): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            writableDatabase.delete(T_PRODUCTS, "id = ?", arrayOf(productId.toString()))
        }
    }

    // ---------------- SALES & CHECKOUT ----------------

    suspend fun createSale(
        cartItems: List<CartItem>,
        customer: Customer?,
        discount: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        secondaryPaymentMethod: PaymentMethod? = null,
        secondaryPaidAmount: Double = 0.0,
        note: String = ""
    ): Sale = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val db = writableDatabase
            val now = System.currentTimeMillis()
            val subtotal = cartItems.sumOf { it.lineTotal }
            val safeDiscount = discount.coerceIn(0.0, subtotal)
            val total = (subtotal - safeDiscount).coerceAtLeast(0.0)
            val profit = cartItems.sumOf { it.lineProfit } - safeDiscount
            val safeSecondaryPaid = if (secondaryPaymentMethod != null) {
                secondaryPaidAmount.coerceIn(0.0, total)
            } else 0.0
            val actualPaid = when {
                secondaryPaymentMethod != null -> (paidAmount.coerceAtLeast(0.0) + safeSecondaryPaid).coerceAtMost(total)
                paymentMethod == PaymentMethod.DUE -> paidAmount.coerceIn(0.0, total)
                else -> paidAmount.takeIf { it > 0.0 }?.coerceAtMost(total) ?: total
            }
            val dueAmount = (total - actualPaid).coerceAtLeast(0.0)
            val invoiceNo = "INV-${SimpleDateFormat("yyMMdd-HHmmss", Locale.US).format(Date(now))}"
            val customerName = customer?.name ?: "নগদ ক্রেতা"

            db.beginTransaction()
            try {
                val saleCv = ContentValues().apply {
                    put("invoice_no", invoiceNo)
                    if (customer != null && customer.id > 0L) put("customer_id", customer.id)
                    else putNull("customer_id")
                    put("customer_name", customerName)
                    put("subtotal", subtotal)
                    put("discount", safeDiscount)
                    put("total", total)
                    put("profit", profit)
                    put("paid_amount", actualPaid)
                    put("due_amount", dueAmount)
                    put("payment_method", paymentMethod.code)
                    put("secondary_payment_method", secondaryPaymentMethod?.code.orEmpty())
                    put("secondary_paid_amount", safeSecondaryPaid)
                    put("note", note.trim())
                    put("created_at", now)
                }
                val saleId = db.insert(T_SALES, null, saleCv)

                val itemRecords = mutableListOf<SaleItemRecord>()
                for (ci in cartItems) {
                    val itemCv = ContentValues().apply {
                        put("sale_id", saleId)
                        put("product_id", ci.product.id)
                        put("product_name", ci.product.name)
                        put("barcode", ci.product.barcode)
                        put("qty", ci.qty)
                        put("buy_price", ci.product.buyPrice)
                        put("sell_price", ci.product.sellPrice)
                    }
                    val itemId = db.insert(T_SALE_ITEMS, null, itemCv)
                    itemRecords.add(
                        SaleItemRecord(
                            id = itemId,
                            saleId = saleId,
                            productId = ci.product.id,
                            productName = ci.product.name,
                            barcode = ci.product.barcode,
                            qty = ci.qty,
                            buyPrice = ci.product.buyPrice,
                            sellPrice = ci.product.sellPrice
                        )
                    )
                    if (ci.product.id > 0L) {
                        db.execSQL(
                            "UPDATE $T_PRODUCTS SET stock_qty = MAX(0, stock_qty - ?), updated_at = ? WHERE id = ?",
                            arrayOf<Any>(ci.qty, now, ci.product.id)
                        )
                        // Atomic negative stock delta queued for safe offline-first sync
                        enqueueSyncInternal(
                            db = db,
                            entityType = "STOCK_DELTA",
                            operation = "DELTA",
                            entityId = ci.product.id,
                            stockDelta = -ci.qty,
                            payloadJson = """{"productId":${ci.product.id},"delta":-${ci.qty},"invoice":"$invoiceNo"}"""
                        )
                    }
                }

                if (dueAmount > 0.0 && customer != null && customer.id > 0L) {
                    db.execSQL(
                        "UPDATE $T_CUSTOMERS SET total_due = total_due + ? WHERE id = ?",
                        arrayOf<Any>(dueAmount, customer.id)
                    )
                    val txCv = ContentValues().apply {
                        put("customer_id", customer.id)
                        put("type", "DUE_ADD")
                        put("amount", dueAmount)
                        put("payment_method", paymentMethod.code)
                        put("note", "চালান #$invoiceNo বাকি")
                        put("created_at", now)
                    }
                    db.insert(T_DUE_TX, null, txCv)
                }

                val salePayload = org.json.JSONObject().apply {
                    put("invoiceNo", invoiceNo)
                    put("total", total)
                    put("profit", profit)
                    put("paidAmount", actualPaid)
                    put("dueAmount", dueAmount)
                    put("paymentMethod", paymentMethod.code)
                    if (secondaryPaymentMethod != null) {
                        put("secondaryPaymentMethod", secondaryPaymentMethod.code)
                        put("secondaryPaidAmount", safeSecondaryPaid)
                    }
                }.toString()
                enqueueSyncInternal(db, "SALE", "UPSERT", saleId, payloadJson = salePayload)

                db.setTransactionSuccessful()
                Sale(
                    id = saleId,
                    invoiceNo = invoiceNo,
                    customerId = customer?.id,
                    customerName = customerName,
                    subtotal = subtotal,
                    discount = safeDiscount,
                    total = total,
                    profit = profit,
                    paidAmount = actualPaid,
                    dueAmount = dueAmount,
                    paymentMethod = paymentMethod,
                    secondaryPaymentMethod = secondaryPaymentMethod,
                    secondaryPaidAmount = safeSecondaryPaid,
                    note = note.trim(),
                    createdAt = now,
                    items = itemRecords
                )
            } finally {
                db.endTransaction()
            }
        }
    }

    suspend fun getRecentSales(limit: Int = 30): List<Sale> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val db = readableDatabase
            val sales = mutableListOf<Sale>()
            db.rawQuery(
                "SELECT * FROM $T_SALES ORDER BY created_at DESC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    val base = c.toSale()
                    val items = loadSaleItemsInternal(db, base.id)
                    sales.add(base.copy(items = items))
                }
            }
            sales
        }
    }

    private fun loadSaleItemsInternal(db: SQLiteDatabase, saleId: Long): List<SaleItemRecord> {
        val list = mutableListOf<SaleItemRecord>()
        db.rawQuery(
            "SELECT * FROM $T_SALE_ITEMS WHERE sale_id = ?",
            arrayOf(saleId.toString())
        ).use { c ->
            while (c.moveToNext()) {
                list.add(
                    SaleItemRecord(
                        id = c.getLong(c.getColumnIndexOrThrow("id")),
                        saleId = saleId,
                        productId = c.getLong(c.getColumnIndexOrThrow("product_id")),
                        productName = c.getString(c.getColumnIndexOrThrow("product_name")),
                        barcode = c.getString(c.getColumnIndexOrThrow("barcode")),
                        qty = c.getInt(c.getColumnIndexOrThrow("qty")),
                        buyPrice = c.getDouble(c.getColumnIndexOrThrow("buy_price")),
                        sellPrice = c.getDouble(c.getColumnIndexOrThrow("sell_price"))
                    )
                )
            }
        }
        return list
    }

    // ---------------- CUSTOMERS & DUE LEDGER ----------------

    suspend fun getAllCustomers(): List<Customer> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<Customer>()
            readableDatabase.rawQuery(
                "SELECT * FROM $T_CUSTOMERS ORDER BY total_due DESC, name COLLATE NOCASE ASC",
                null
            ).use { c ->
                while (c.moveToNext()) list.add(c.toCustomer())
            }
            list
        }
    }

    suspend fun upsertCustomer(customer: Customer): Long = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val cv = ContentValues().apply {
                put("name", customer.name.trim())
                put("phone", customer.phone.trim())
                put("address", customer.address.trim())
                put("total_due", customer.totalDue)
                put("note", customer.note.trim())
                if (customer.id == 0L) put("created_at", System.currentTimeMillis())
            }
            if (customer.id > 0L) {
                writableDatabase.update(T_CUSTOMERS, cv, "id = ?", arrayOf(customer.id.toString()))
                customer.id
            } else {
                writableDatabase.insert(T_CUSTOMERS, null, cv)
            }
        }
    }

    suspend fun findOrCreateCustomerByName(name: String): Customer = withContext(Dispatchers.IO) {
        val clean = name.trim()
        synchronized(dbLock) {
            val db = writableDatabase
            db.rawQuery(
                "SELECT * FROM $T_CUSTOMERS WHERE LOWER(name) = LOWER(?) LIMIT 1",
                arrayOf(clean)
            ).use { c ->
                if (c.moveToFirst()) return@withContext c.toCustomer()
            }
            val now = System.currentTimeMillis()
            val cv = ContentValues().apply {
                put("name", clean)
                put("created_at", now)
            }
            val id = db.insert(T_CUSTOMERS, null, cv)
            Customer(id = id, name = clean, createdAt = now)
        }
    }

    suspend fun recordDueTransaction(
        customerId: Long,
        type: String, // "DUE_ADD" or "COLLECTION"
        amount: Double,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        note: String = ""
    ): Unit = withContext(Dispatchers.IO) {
        if (amount <= 0.0) return@withContext
        synchronized(dbLock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                val delta = if (type == "COLLECTION") -amount else amount
                db.execSQL(
                    "UPDATE $T_CUSTOMERS SET total_due = MAX(0, total_due + ?) WHERE id = ?",
                    arrayOf<Any>(delta, customerId)
                )
                val cv = ContentValues().apply {
                    put("customer_id", customerId)
                    put("type", type)
                    put("amount", amount)
                    put("payment_method", paymentMethod.code)
                    put("note", note.trim())
                    put("created_at", System.currentTimeMillis())
                }
                db.insert(T_DUE_TX, null, cv)
                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    suspend fun getDueTransactions(customerId: Long? = null): List<DueTransaction> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<DueTransaction>()
            val query = if (customerId != null) {
                "SELECT t.*, c.name AS customer_name FROM $T_DUE_TX t LEFT JOIN $T_CUSTOMERS c ON t.customer_id = c.id WHERE t.customer_id = ? ORDER BY t.created_at DESC"
            } else {
                "SELECT t.*, c.name AS customer_name FROM $T_DUE_TX t LEFT JOIN $T_CUSTOMERS c ON t.customer_id = c.id ORDER BY t.created_at DESC LIMIT 60"
            }
            val args = if (customerId != null) arrayOf(customerId.toString()) else null
            readableDatabase.rawQuery(query, args).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        DueTransaction(
                            id = c.getLong(c.getColumnIndexOrThrow("id")),
                            customerId = c.getLong(c.getColumnIndexOrThrow("customer_id")),
                            customerName = c.getString(c.getColumnIndexOrThrow("customer_name")) ?: "",
                            type = c.getString(c.getColumnIndexOrThrow("type")),
                            amount = c.getDouble(c.getColumnIndexOrThrow("amount")),
                            paymentMethod = PaymentMethod.fromCode(c.getString(c.getColumnIndexOrThrow("payment_method"))),
                            note = c.getString(c.getColumnIndexOrThrow("note")),
                            createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                        )
                    )
                }
            }
            list
        }
    }

    suspend fun deleteCustomer(customerId: Long): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val db = writableDatabase
            db.delete(T_DUE_TX, "customer_id = ?", arrayOf(customerId.toString()))
            db.delete(T_CUSTOMERS, "id = ?", arrayOf(customerId.toString()))
        }
    }

    // ---------------- SUPPLIERS ----------------

    suspend fun getAllSuppliers(): List<Supplier> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<Supplier>()
            readableDatabase.rawQuery(
                "SELECT * FROM $T_SUPPLIERS ORDER BY total_payable DESC, name COLLATE NOCASE ASC",
                null
            ).use { c ->
                while (c.moveToNext()) list.add(c.toSupplier())
            }
            list
        }
    }

    suspend fun upsertSupplier(supplier: Supplier): Long = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val cv = ContentValues().apply {
                put("name", supplier.name.trim())
                put("phone", supplier.phone.trim())
                put("company", supplier.company.trim())
                put("total_payable", supplier.totalPayable.coerceAtLeast(0.0))
                put("note", supplier.note.trim())
                if (supplier.id == 0L) put("created_at", System.currentTimeMillis())
            }
            if (supplier.id > 0L) {
                writableDatabase.update(T_SUPPLIERS, cv, "id = ?", arrayOf(supplier.id.toString()))
                supplier.id
            } else {
                writableDatabase.insert(T_SUPPLIERS, null, cv)
            }
        }
    }

    suspend fun adjustSupplierPayable(supplierId: Long, delta: Double): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            writableDatabase.execSQL(
                "UPDATE $T_SUPPLIERS SET total_payable = MAX(0, total_payable + ?) WHERE id = ?",
                arrayOf<Any>(delta, supplierId)
            )
        }
    }

    suspend fun deleteSupplier(supplierId: Long): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            writableDatabase.delete(T_SUPPLIERS, "id = ?", arrayOf(supplierId.toString()))
        }
    }

    // ---------------- EXPENSES ----------------

    suspend fun getAllExpenses(): List<Expense> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<Expense>()
            readableDatabase.rawQuery(
                "SELECT * FROM $T_EXPENSES ORDER BY created_at DESC LIMIT 100",
                null
            ).use { c ->
                while (c.moveToNext()) list.add(c.toExpense())
            }
            list
        }
    }

    suspend fun addExpense(expense: Expense): Long = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val cv = ContentValues().apply {
                put("title", expense.title.trim())
                put("category", expense.category.trim().ifEmpty { "দোকান খরচ" })
                put("amount", expense.amount)
                put("note", expense.note.trim())
                put("created_at", expense.createdAt)
            }
            writableDatabase.insert(T_EXPENSES, null, cv)
        }
    }

    suspend fun deleteExpense(expenseId: Long): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            writableDatabase.delete(T_EXPENSES, "id = ?", arrayOf(expenseId.toString()))
        }
    }

    // ---------------- SUBSCRIPTIONS ----------------

    suspend fun getAllSubscriptions(): List<SubscriptionItem> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<SubscriptionItem>()
            readableDatabase.rawQuery(
                "SELECT * FROM $T_SUBSCRIPTIONS ORDER BY expiry_date_millis ASC",
                null
            ).use { c ->
                while (c.moveToNext()) list.add(c.toSubscription())
            }
            list
        }
    }

    suspend fun upsertSubscription(item: SubscriptionItem): Long = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val cv = ContentValues().apply {
                put("service_name", item.serviceName.trim())
                put("customer_name", item.customerName.trim())
                put("customer_phone", item.customerPhone.trim())
                put("account_note", item.accountNote.trim())
                put("cost_price", item.costPrice)
                put("sale_price", item.salePrice)
                put("start_date_millis", item.startDateMillis)
                put("expiry_date_millis", item.expiryDateMillis)
                put("status", item.status.code)
            }
            if (item.id > 0L) {
                writableDatabase.update(T_SUBSCRIPTIONS, cv, "id = ?", arrayOf(item.id.toString()))
                item.id
            } else {
                writableDatabase.insert(T_SUBSCRIPTIONS, null, cv)
            }
        }
    }

    suspend fun deleteSubscription(id: Long): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            writableDatabase.delete(T_SUBSCRIPTIONS, "id = ?", arrayOf(id.toString()))
        }
    }

    // ---------------- MFS DAILY SUMMARY (OPTIONAL, SIMPLIFIED) ----------------

    suspend fun getMfsSummary(dateKey: String = todayDateKey()): MfsSummary = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            readableDatabase.rawQuery(
                "SELECT * FROM $T_MFS_SUMMARY WHERE date_key = ? LIMIT 1",
                arrayOf(dateKey)
            ).use { c ->
                if (c.moveToFirst()) {
                    MfsSummary(
                        dateKey = c.getString(c.getColumnIndexOrThrow("date_key")),
                        bkashTotal = c.getDouble(c.getColumnIndexOrThrow("bkash_total")),
                        nagadTotal = c.getDouble(c.getColumnIndexOrThrow("nagad_total")),
                        note = c.getString(c.getColumnIndexOrThrow("note")),
                        updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                    )
                } else {
                    MfsSummary(dateKey = dateKey)
                }
            }
        }
    }

    suspend fun saveMfsSummary(summary: MfsSummary): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val cv = ContentValues().apply {
                put("date_key", summary.dateKey)
                put("bkash_total", summary.bkashTotal)
                put("nagad_total", summary.nagadTotal)
                put("note", summary.note.trim())
                put("updated_at", System.currentTimeMillis())
            }
            writableDatabase.insertWithOnConflict(T_MFS_SUMMARY, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
        }
    }

    // ---------------- DASHBOARD METRICS ----------------

    suspend fun getDashboardMetrics(): DashboardMetrics = withContext(Dispatchers.IO) {
        val todayStart = startOfTodayMillis()
        val now = System.currentTimeMillis()
        val threeDaysLater = now + 3L * 86_400_000L

        synchronized(dbLock) {
            val db = readableDatabase
            var todaySales = 0.0
            var todayProfit = 0.0
            db.rawQuery(
                "SELECT COALESCE(SUM(total), 0), COALESCE(SUM(profit), 0) FROM $T_SALES WHERE created_at >= ?",
                arrayOf(todayStart.toString())
            ).use { c ->
                if (c.moveToFirst()) {
                    todaySales = c.getDouble(0)
                    todayProfit = c.getDouble(1)
                }
            }

            var totalDue = 0.0
            db.rawQuery("SELECT COALESCE(SUM(total_due), 0) FROM $T_CUSTOMERS", null).use { c ->
                if (c.moveToFirst()) totalDue = c.getDouble(0)
            }

            var todayExpense = 0.0
            db.rawQuery(
                "SELECT COALESCE(SUM(amount), 0) FROM $T_EXPENSES WHERE created_at >= ?",
                arrayOf(todayStart.toString())
            ).use { c ->
                if (c.moveToFirst()) todayExpense = c.getDouble(0)
            }

            var upcomingRenewals = 0
            db.rawQuery(
                "SELECT COUNT(*) FROM $T_SUBSCRIPTIONS WHERE status = 'ACTIVE' AND expiry_date_millis <= ?",
                arrayOf(threeDaysLater.toString())
            ).use { c ->
                if (c.moveToFirst()) upcomingRenewals = c.getInt(0)
            }

            var totalProducts = 0
            db.rawQuery("SELECT COUNT(*) FROM $T_PRODUCTS", null).use { c ->
                if (c.moveToFirst()) totalProducts = c.getInt(0)
            }

            val lowStockList = mutableListOf<Product>()
            db.rawQuery(
                "SELECT * FROM $T_PRODUCTS WHERE stock_qty <= low_stock_threshold ORDER BY stock_qty ASC",
                null
            ).use { c ->
                while (c.moveToNext()) lowStockList.add(c.toProduct())
            }

            var totalSupplierPayable = 0.0
            db.rawQuery("SELECT COALESCE(SUM(total_payable), 0) FROM $T_SUPPLIERS", null).use { c ->
                if (c.moveToFirst()) totalSupplierPayable = c.getDouble(0)
            }

            val recentSales = mutableListOf<Sale>()
            db.rawQuery("SELECT * FROM $T_SALES ORDER BY created_at DESC LIMIT 8", null).use { c ->
                while (c.moveToNext()) {
                    val base = c.toSale()
                    recentSales.add(base.copy(items = loadSaleItemsInternal(db, base.id)))
                }
            }

            var expiringProductsCount = 0
            val fifteenDaysLater = now + 15L * 86_400_000L
            db.rawQuery(
                "SELECT COUNT(*) FROM $T_PRODUCTS WHERE expiry_date_millis > 0 AND expiry_date_millis <= ?",
                arrayOf(fifteenDaysLater.toString())
            ).use { c ->
                if (c.moveToFirst()) expiringProductsCount = c.getInt(0)
            }

            var noBarcodeCount = 0
            db.rawQuery(
                "SELECT COUNT(*) FROM $T_PRODUCTS WHERE TRIM(barcode) = ''",
                null
            ).use { c ->
                if (c.moveToFirst()) noBarcodeCount = c.getInt(0)
            }

            var pendingSyncCount = 0
            db.rawQuery(
                "SELECT COUNT(*) FROM $T_SYNC_QUEUE WHERE status = 'PENDING'",
                null
            ).use { c ->
                if (c.moveToFirst()) pendingSyncCount = c.getInt(0)
            }

            DashboardMetrics(
                todaySales = todaySales,
                todayProfit = todayProfit,
                totalDue = totalDue,
                todayExpense = todayExpense,
                upcomingRenewals = upcomingRenewals,
                lowStockCount = lowStockList.size,
                expiringProductsCount = expiringProductsCount,
                noBarcodeCount = noBarcodeCount,
                totalProducts = totalProducts,
                totalSupplierPayable = totalSupplierPayable,
                pendingSyncCount = pendingSyncCount,
                recentSales = recentSales,
                lowStockProducts = lowStockList
            )
        }
    }

    // ---------------- OFFLINE SYNC QUEUE ----------------

    suspend fun getPendingSyncCount(): Int = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            readableDatabase.rawQuery(
                "SELECT COUNT(*) FROM $T_SYNC_QUEUE WHERE status = 'PENDING'",
                null
            ).use { c ->
                if (c.moveToFirst()) c.getInt(0) else 0
            }
        }
    }

    suspend fun getPendingSyncItems(limit: Int = 100): List<SyncQueueItem> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<SyncQueueItem>()
            readableDatabase.rawQuery(
                "SELECT * FROM $T_SYNC_QUEUE WHERE status = 'PENDING' ORDER BY id ASC LIMIT ?",
                arrayOf(limit.toString())
            ).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        SyncQueueItem(
                            id = c.getLong(c.getColumnIndexOrThrow("id")),
                            entityType = c.getString(c.getColumnIndexOrThrow("entity_type")),
                            operation = c.getString(c.getColumnIndexOrThrow("operation")),
                            entityId = c.getLong(c.getColumnIndexOrThrow("entity_id")),
                            stockDelta = c.getInt(c.getColumnIndexOrThrow("stock_delta")),
                            payloadJson = c.getString(c.getColumnIndexOrThrow("payload_json")),
                            status = c.getString(c.getColumnIndexOrThrow("status")),
                            createdAt = c.getLong(c.getColumnIndexOrThrow("created_at"))
                        )
                    )
                }
            }
            list
        }
    }

    suspend fun clearSyncQueue(): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            writableDatabase.delete(T_SYNC_QUEUE, null, null)
        }
    }

    // ---------------- BACKUP HELPERS ----------------

    suspend fun getAllSalesRaw(): List<Sale> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val db = readableDatabase
            val list = mutableListOf<Sale>()
            db.rawQuery("SELECT * FROM $T_SALES ORDER BY id ASC", null).use { c ->
                while (c.moveToNext()) {
                    val base = c.toSale()
                    list.add(base.copy(items = loadSaleItemsInternal(db, base.id)))
                }
            }
            list
        }
    }

    suspend fun getAllMfsSummaries(): List<MfsSummary> = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val list = mutableListOf<MfsSummary>()
            readableDatabase.rawQuery("SELECT * FROM $T_MFS_SUMMARY ORDER BY date_key DESC", null).use { c ->
                while (c.moveToNext()) {
                    list.add(
                        MfsSummary(
                            dateKey = c.getString(c.getColumnIndexOrThrow("date_key")),
                            bkashTotal = c.getDouble(c.getColumnIndexOrThrow("bkash_total")),
                            nagadTotal = c.getDouble(c.getColumnIndexOrThrow("nagad_total")),
                            note = c.getString(c.getColumnIndexOrThrow("note")),
                            updatedAt = c.getLong(c.getColumnIndexOrThrow("updated_at"))
                        )
                    )
                }
            }
            list
        }
    }

    suspend fun restoreFromBackup(
        products: List<Product>,
        customers: List<Customer>,
        dueTxs: List<DueTransaction>,
        suppliers: List<Supplier>,
        expenses: List<Expense>,
        subscriptions: List<SubscriptionItem>,
        sales: List<Sale>,
        mfsSummaries: List<MfsSummary>
    ): Unit = withContext(Dispatchers.IO) {
        synchronized(dbLock) {
            val db = writableDatabase
            db.beginTransaction()
            try {
                db.delete(T_SALE_ITEMS, null, null)
                db.delete(T_SALES, null, null)
                db.delete(T_DUE_TX, null, null)
                db.delete(T_CUSTOMERS, null, null)
                db.delete(T_SUPPLIERS, null, null)
                db.delete(T_EXPENSES, null, null)
                db.delete(T_SUBSCRIPTIONS, null, null)
                db.delete(T_PRODUCTS, null, null)
                db.delete(T_MFS_SUMMARY, null, null)

                products.forEach { p ->
                    val cv = ContentValues().apply {
                        if (p.id > 0) put("id", p.id)
                        put("name", p.name)
                        put("barcode", p.barcode)
                        put("category", p.category)
                        put("buy_price", p.buyPrice)
                        put("sell_price", p.sellPrice)
                        put("stock_qty", p.stockQty)
                        put("low_stock_threshold", p.lowStockThreshold)
                        put("unit", p.unit)
                        put("imei_serial", p.imeiOrSerial)
                        put("expiry_date_millis", p.expiryDateMillis)
                        put("product_photo_path", p.productPhotoPath)
                        put("updated_at", p.updatedAt)
                    }
                    db.insert(T_PRODUCTS, null, cv)
                }

                customers.forEach { c ->
                    val cv = ContentValues().apply {
                        if (c.id > 0) put("id", c.id)
                        put("name", c.name)
                        put("phone", c.phone)
                        put("address", c.address)
                        put("total_due", c.totalDue)
                        put("note", c.note)
                        put("created_at", c.createdAt)
                    }
                    db.insert(T_CUSTOMERS, null, cv)
                }

                dueTxs.forEach { tx ->
                    val cv = ContentValues().apply {
                        if (tx.id > 0) put("id", tx.id)
                        put("customer_id", tx.customerId)
                        put("type", tx.type)
                        put("amount", tx.amount)
                        put("payment_method", tx.paymentMethod.code)
                        put("note", tx.note)
                        put("created_at", tx.createdAt)
                    }
                    db.insert(T_DUE_TX, null, cv)
                }

                suppliers.forEach { s ->
                    val cv = ContentValues().apply {
                        if (s.id > 0) put("id", s.id)
                        put("name", s.name)
                        put("phone", s.phone)
                        put("company", s.company)
                        put("total_payable", s.totalPayable)
                        put("note", s.note)
                        put("created_at", s.createdAt)
                    }
                    db.insert(T_SUPPLIERS, null, cv)
                }

                expenses.forEach { e ->
                    val cv = ContentValues().apply {
                        if (e.id > 0) put("id", e.id)
                        put("title", e.title)
                        put("category", e.category)
                        put("amount", e.amount)
                        put("note", e.note)
                        put("created_at", e.createdAt)
                    }
                    db.insert(T_EXPENSES, null, cv)
                }

                subscriptions.forEach { sub ->
                    val cv = ContentValues().apply {
                        if (sub.id > 0) put("id", sub.id)
                        put("service_name", sub.serviceName)
                        put("customer_name", sub.customerName)
                        put("customer_phone", sub.customerPhone)
                        put("account_note", sub.accountNote)
                        put("cost_price", sub.costPrice)
                        put("sale_price", sub.salePrice)
                        put("start_date_millis", sub.startDateMillis)
                        put("expiry_date_millis", sub.expiryDateMillis)
                        put("status", sub.status.code)
                    }
                    db.insert(T_SUBSCRIPTIONS, null, cv)
                }

                sales.forEach { s ->
                    val cv = ContentValues().apply {
                        if (s.id > 0) put("id", s.id)
                        put("invoice_no", s.invoiceNo)
                        if (s.customerId != null) put("customer_id", s.customerId) else putNull("customer_id")
                        put("customer_name", s.customerName)
                        put("subtotal", s.subtotal)
                        put("discount", s.discount)
                        put("total", s.total)
                        put("profit", s.profit)
                        put("paid_amount", s.paidAmount)
                        put("due_amount", s.dueAmount)
                        put("payment_method", s.paymentMethod.code)
                        put("secondary_payment_method", s.secondaryPaymentMethod?.code.orEmpty())
                        put("secondary_paid_amount", s.secondaryPaidAmount)
                        put("note", s.note)
                        put("created_at", s.createdAt)
                    }
                    val sid = db.insert(T_SALES, null, cv)
                    s.items.forEach { it ->
                        val icv = ContentValues().apply {
                            put("sale_id", sid)
                            put("product_id", it.productId)
                            put("product_name", it.productName)
                            put("barcode", it.barcode)
                            put("qty", it.qty)
                            put("buy_price", it.buyPrice)
                            put("sell_price", it.sellPrice)
                        }
                        db.insert(T_SALE_ITEMS, null, icv)
                    }
                }

                mfsSummaries.forEach { m ->
                    val cv = ContentValues().apply {
                        put("date_key", m.dateKey)
                        put("bkash_total", m.bkashTotal)
                        put("nagad_total", m.nagadTotal)
                        put("note", m.note)
                        put("updated_at", m.updatedAt)
                    }
                    db.insertWithOnConflict(T_MFS_SUMMARY, null, cv, SQLiteDatabase.CONFLICT_REPLACE)
                }

                db.setTransactionSuccessful()
            } finally {
                db.endTransaction()
            }
        }
    }

    // ---------------- CURSOR MAPPERS ----------------

    private fun Cursor.toProduct() = Product(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        barcode = getString(getColumnIndexOrThrow("barcode")),
        category = getString(getColumnIndexOrThrow("category")),
        buyPrice = getDouble(getColumnIndexOrThrow("buy_price")),
        sellPrice = getDouble(getColumnIndexOrThrow("sell_price")),
        stockQty = getInt(getColumnIndexOrThrow("stock_qty")),
        lowStockThreshold = getInt(getColumnIndexOrThrow("low_stock_threshold")),
        unit = getString(getColumnIndexOrThrow("unit")),
        imeiOrSerial = getString(getColumnIndexOrThrow("imei_serial")),
        expiryDateMillis = getColumnIndex("expiry_date_millis").let { if (it >= 0) getLong(it) else 0L },
        productPhotoPath = getColumnIndex("product_photo_path").let { if (it >= 0) getString(it).orEmpty() else "" },
        updatedAt = getLong(getColumnIndexOrThrow("updated_at"))
    )

    private fun Cursor.toCustomer() = Customer(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        phone = getString(getColumnIndexOrThrow("phone")),
        address = getString(getColumnIndexOrThrow("address")),
        totalDue = getDouble(getColumnIndexOrThrow("total_due")),
        note = getString(getColumnIndexOrThrow("note")),
        createdAt = getLong(getColumnIndexOrThrow("created_at"))
    )

    private fun Cursor.toSupplier() = Supplier(
        id = getLong(getColumnIndexOrThrow("id")),
        name = getString(getColumnIndexOrThrow("name")),
        phone = getString(getColumnIndexOrThrow("phone")),
        company = getString(getColumnIndexOrThrow("company")),
        totalPayable = getDouble(getColumnIndexOrThrow("total_payable")),
        note = getString(getColumnIndexOrThrow("note")),
        createdAt = getLong(getColumnIndexOrThrow("created_at"))
    )

    private fun Cursor.toExpense() = Expense(
        id = getLong(getColumnIndexOrThrow("id")),
        title = getString(getColumnIndexOrThrow("title")),
        category = getString(getColumnIndexOrThrow("category")),
        amount = getDouble(getColumnIndexOrThrow("amount")),
        note = getString(getColumnIndexOrThrow("note")),
        createdAt = getLong(getColumnIndexOrThrow("created_at"))
    )

    private fun Cursor.toSubscription() = SubscriptionItem(
        id = getLong(getColumnIndexOrThrow("id")),
        serviceName = getString(getColumnIndexOrThrow("service_name")),
        customerName = getString(getColumnIndexOrThrow("customer_name")),
        customerPhone = getString(getColumnIndexOrThrow("customer_phone")),
        accountNote = getString(getColumnIndexOrThrow("account_note")),
        costPrice = getDouble(getColumnIndexOrThrow("cost_price")),
        salePrice = getDouble(getColumnIndexOrThrow("sale_price")),
        startDateMillis = getLong(getColumnIndexOrThrow("start_date_millis")),
        expiryDateMillis = getLong(getColumnIndexOrThrow("expiry_date_millis")),
        status = SubscriptionStatus.fromCode(getString(getColumnIndexOrThrow("status")))
    )

    private fun Cursor.toSale(): Sale {
        val custIdIdx = getColumnIndexOrThrow("customer_id")
        val secMethodStr = getColumnIndex("secondary_payment_method").let { if (it >= 0) getString(it).orEmpty() else "" }
        val secPaid = getColumnIndex("secondary_paid_amount").let { if (it >= 0) getDouble(it) else 0.0 }
        return Sale(
            id = getLong(getColumnIndexOrThrow("id")),
            invoiceNo = getString(getColumnIndexOrThrow("invoice_no")),
            customerId = if (isNull(custIdIdx)) null else getLong(custIdIdx),
            customerName = getString(getColumnIndexOrThrow("customer_name")),
            subtotal = getDouble(getColumnIndexOrThrow("subtotal")),
            discount = getDouble(getColumnIndexOrThrow("discount")),
            total = getDouble(getColumnIndexOrThrow("total")),
            profit = getDouble(getColumnIndexOrThrow("profit")),
            paidAmount = getDouble(getColumnIndexOrThrow("paid_amount")),
            dueAmount = getDouble(getColumnIndexOrThrow("due_amount")),
            paymentMethod = PaymentMethod.fromCode(getString(getColumnIndexOrThrow("payment_method"))),
            secondaryPaymentMethod = secMethodStr.takeIf { it.isNotBlank() }?.let { PaymentMethod.fromCode(it) },
            secondaryPaidAmount = secPaid,
            note = getString(getColumnIndexOrThrow("note")),
            createdAt = getLong(getColumnIndexOrThrow("created_at"))
        )
    }
}
