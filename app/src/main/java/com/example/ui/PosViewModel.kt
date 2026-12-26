package com.example.ui

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.GeminiAccountingClient
import com.example.data.AiParsedEntry
import com.example.data.BackupManager
import com.example.data.CartItem
import com.example.data.Customer
import com.example.data.DashboardMetrics
import com.example.data.DueTransaction
import com.example.data.Expense
import com.example.data.MfsSummary
import com.example.data.OcrLineItem
import com.example.data.PaymentMethod
import com.example.data.PosDatabase
import com.example.data.PreferencesManager
import com.example.data.Product
import com.example.data.Sale
import com.example.data.ScannerMode
import com.example.data.ShopSettings
import com.example.data.SubscriptionItem
import com.example.data.Supplier
import com.example.printer.BluetoothPrinterManager
import com.example.printer.PairedPrinter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ScannerOverlayState(
    val mode: ScannerMode = ScannerMode.SALE,
    val totalScanCount: Int = 0,
    val lastCode: String = "",
    val lastProductName: String = "",
    val lastProductCount: Int = 0,
    val perCodeCounts: Map<String, Int> = emptyMap(),
    val pendingUnknownCode: String? = null,
    val lastScanTimestamp: Long = 0L
)

data class PosUiState(
    val metrics: DashboardMetrics = DashboardMetrics(),
    val products: List<Product> = emptyList(),
    val customers: List<Customer> = emptyList(),
    val dueTransactions: List<DueTransaction> = emptyList(),
    val suppliers: List<Supplier> = emptyList(),
    val expenses: List<Expense> = emptyList(),
    val subscriptions: List<SubscriptionItem> = emptyList(),
    val recentSales: List<Sale> = emptyList(),
    val mfsSummary: MfsSummary = MfsSummary(dateKey = ""),
    val cart: List<CartItem> = emptyList(),
    val selectedCartCustomer: Customer? = null,
    val settings: ShopSettings = ShopSettings(),
    val isLocked: Boolean = false,
    val scanner: ScannerOverlayState = ScannerOverlayState(),
    val lastCompletedSale: Sale? = null,
    val aiLoading: Boolean = false,
    val aiParsedEntry: AiParsedEntry? = null,
    val ocrItems: List<OcrLineItem> = emptyList(),
    val aiError: String? = null,
    val pairedPrinters: List<PairedPrinter> = emptyList(),
    val statusMessage: String? = null,
    val isBusy: Boolean = false
) {
    val cartSubtotal: Double get() = cart.sumOf { it.lineTotal }
    val cartItemCount: Int get() = cart.sumOf { it.qty }
    val isStaffMode: Boolean get() = settings.staffMode
}

class PosViewModel(application: Application) : AndroidViewModel(application) {
    private val db = PosDatabase.getInstance(application)
    private val prefs = PreferencesManager(application)
    private val backupManager = BackupManager(application, db)
    val geminiClient = GeminiAccountingClient()
    val printerManager = BluetoothPrinterManager(application)

    private val _uiState = MutableStateFlow(PosUiState())
    val uiState: StateFlow<PosUiState> = _uiState.asStateFlow()

    init {
        val loadedSettings = prefs.loadSettings()
        _uiState.update {
            it.copy(
                settings = loadedSettings,
                isLocked = loadedSettings.appLockEnabled
            )
        }
        refreshAll()
    }

    fun refreshAll() {
        viewModelScope.launch {
            val metrics = db.getDashboardMetrics()
            val products = db.getAllProducts()
            val customers = db.getAllCustomers()
            val dueTxs = db.getDueTransactions()
            val suppliers = db.getAllSuppliers()
            val expenses = db.getAllExpenses()
            val subscriptions = db.getAllSubscriptions()
            val sales = db.getRecentSales(40)
            val mfs = db.getMfsSummary()
            _uiState.update {
                it.copy(
                    metrics = metrics,
                    products = products,
                    customers = customers,
                    dueTransactions = dueTxs,
                    suppliers = suppliers,
                    expenses = expenses,
                    subscriptions = subscriptions,
                    recentSales = sales,
                    mfsSummary = mfs
                )
            }
        }
    }

    fun showMessage(msg: String) {
        _uiState.update { it.copy(statusMessage = msg) }
    }

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    fun unlockApp() {
        _uiState.update { it.copy(isLocked = false) }
    }

    fun lockAppNow() {
        if (_uiState.value.settings.appLockEnabled) {
            _uiState.update { it.copy(isLocked = true) }
        }
    }

    // ---------------- SETTINGS & ROLE ----------------

    fun saveSettings(updated: ShopSettings, message: String = "সেটিংস সংরক্ষিত হয়েছে") {
        prefs.saveSettings(updated)
        _uiState.update { it.copy(settings = updated, statusMessage = message) }
    }

    fun toggleStaffMode(enableStaff: Boolean) {
        val updated = _uiState.value.settings.copy(staffMode = enableStaff)
        saveSettings(
            updated,
            if (enableStaff) "স্টাফ মোড চালু হয়েছে (ক্রয়মূল্য ও লাভ লুকানো)" else "মালিক মোড চালু হয়েছে"
        )
    }

    // ---------------- PRODUCTS & INVENTORY ----------------

    fun saveProduct(product: Product, onSaved: ((Product) -> Unit)? = null) {
        viewModelScope.launch {
            val id = db.upsertProduct(product)
            val saved = product.copy(id = id)
            refreshAll()
            showMessage("পণ্য সংরক্ষিত: ${saved.name}")
            onSaved?.invoke(saved)
        }
    }

    fun adjustStock(productId: Long, delta: Int) {
        viewModelScope.launch {
            val updated = db.adjustProductStock(productId, delta)
            refreshAll()
            if (updated != null) {
                showMessage("${updated.name} স্টক এখন ${updated.stockQty}")
            }
        }
    }

    fun deleteProduct(productId: Long) {
        viewModelScope.launch {
            db.deleteProduct(productId)
            refreshAll()
            showMessage("পণ্য মুছে ফেলা হয়েছে")
        }
    }

    // ---------------- CART & POS ----------------

    fun addToCart(product: Product, qty: Int = 1) {
        _uiState.update { state ->
            val current = state.cart.toMutableList()
            val idx = current.indexOfFirst { it.product.id == product.id && product.id > 0L }
            if (idx >= 0) {
                current[idx] = current[idx].copy(qty = current[idx].qty + qty)
            } else {
                current.add(CartItem(product = product, qty = qty))
            }
            state.copy(cart = current)
        }
    }

    fun updateCartQty(productId: Long, newQty: Int) {
        _uiState.update { state ->
            val updated = if (newQty <= 0) {
                state.cart.filterNot { it.product.id == productId }
            } else {
                state.cart.map {
                    if (it.product.id == productId) it.copy(qty = newQty) else it
                }
            }
            state.copy(cart = updated)
        }
    }

    fun removeCartItem(productId: Long) {
        _uiState.update { state ->
            state.copy(cart = state.cart.filterNot { it.product.id == productId })
        }
    }

    fun clearCart() {
        _uiState.update { it.copy(cart = emptyList(), selectedCartCustomer = null) }
    }

    fun selectCartCustomer(customer: Customer?) {
        _uiState.update { it.copy(selectedCartCustomer = customer) }
    }

    fun completeSale(
        discount: Double,
        paidAmount: Double,
        paymentMethod: PaymentMethod,
        note: String = ""
    ) {
        val currentState = _uiState.value
        if (currentState.cart.isEmpty()) {
            showMessage("কার্ট খালি! পণ্য যোগ করুন")
            return
        }
        viewModelScope.launch {
            val sale = db.createSale(
                cartItems = currentState.cart,
                customer = currentState.selectedCartCustomer,
                discount = discount,
                paidAmount = paidAmount,
                paymentMethod = paymentMethod,
                note = note
            )
            _uiState.update {
                it.copy(
                    cart = emptyList(),
                    selectedCartCustomer = null,
                    lastCompletedSale = sale,
                    statusMessage = "বিক্রি সম্পন্ন! চালান: ${sale.invoiceNo}"
                )
            }
            refreshAll()
        }
    }

    fun dismissLastSaleDialog() {
        _uiState.update { it.copy(lastCompletedSale = null) }
    }

    // ---------------- SCANNER ----------------

    fun setScannerMode(mode: ScannerMode) {
        _uiState.update { it.copy(scanner = it.scanner.copy(mode = mode)) }
    }

    fun resetScanCount() {
        _uiState.update {
            it.copy(
                scanner = ScannerOverlayState(mode = it.scanner.mode)
            )
        }
        showMessage("স্ক্যান কাউন্টার রিসেট করা হয়েছে")
    }

    fun dismissPendingUnknownCode() {
        _uiState.update { it.copy(scanner = it.scanner.copy(pendingUnknownCode = null)) }
    }

    fun onBarcodeScanned(rawCode: String, onFeedback: () -> Unit) {
        val code = rawCode.trim()
        if (code.isEmpty()) return
        val now = System.currentTimeMillis()
        val sc = _uiState.value.scanner
        if (code == sc.lastCode && (now - sc.lastScanTimestamp) < 1200L) return

        // Update timestamp immediately to prevent double-fire during IO lookup
        _uiState.update { it.copy(scanner = it.scanner.copy(lastCode = code, lastScanTimestamp = now)) }
        onFeedback()

        viewModelScope.launch {
            val product = db.findProductByBarcode(code)
            val newPerCode = _uiState.value.scanner.perCodeCounts.toMutableMap()
            val updatedItemCount = (newPerCode[code] ?: 0) + 1
            newPerCode[code] = updatedItemCount
            val updatedTotal = _uiState.value.scanner.totalScanCount + 1

            if (product != null) {
                if (_uiState.value.scanner.mode == ScannerMode.SALE) {
                    addToCart(product, 1)
                } else {
                    db.adjustProductStock(product.id, 1)
                    refreshAll()
                }
                _uiState.update {
                    it.copy(
                        scanner = it.scanner.copy(
                            totalScanCount = updatedTotal,
                            lastCode = code,
                            lastProductName = product.name,
                            lastProductCount = updatedItemCount,
                            perCodeCounts = newPerCode,
                            pendingUnknownCode = null,
                            lastScanTimestamp = now
                        )
                    )
                }
            } else {
                _uiState.update {
                    it.copy(
                        scanner = it.scanner.copy(
                            totalScanCount = updatedTotal,
                            lastCode = code,
                            lastProductName = "নতুন কোড: $code",
                            lastProductCount = updatedItemCount,
                            perCodeCounts = newPerCode,
                            pendingUnknownCode = code,
                            lastScanTimestamp = now
                        )
                    )
                }
            }
        }
    }

    // ---------------- CUSTOMERS & DUE LEDGER ----------------

    fun saveCustomer(customer: Customer) {
        viewModelScope.launch {
            db.upsertCustomer(customer)
            refreshAll()
            showMessage("ক্রেতা সংরক্ষিত: ${customer.name}")
        }
    }

    fun recordDueTransaction(
        customerId: Long,
        type: String,
        amount: Double,
        paymentMethod: PaymentMethod = PaymentMethod.CASH,
        note: String = ""
    ) {
        viewModelScope.launch {
            db.recordDueTransaction(customerId, type, amount, paymentMethod, note)
            refreshAll()
            showMessage(if (type == "COLLECTION") "বাকি আদায় হয়েছে" else "বাকি যোগ হয়েছে")
        }
    }

    fun deleteCustomer(customerId: Long) {
        viewModelScope.launch {
            db.deleteCustomer(customerId)
            refreshAll()
            showMessage("ক্রেতা মুছে ফেলা হয়েছে")
        }
    }

    // ---------------- SUPPLIERS ----------------

    fun saveSupplier(supplier: Supplier) {
        viewModelScope.launch {
            db.upsertSupplier(supplier)
            refreshAll()
            showMessage("সাপ্লায়ার সংরক্ষিত: ${supplier.name}")
        }
    }

    fun adjustSupplierPayable(supplierId: Long, delta: Double) {
        viewModelScope.launch {
            db.adjustSupplierPayable(supplierId, delta)
            refreshAll()
            showMessage(if (delta < 0) "পরিশোধ সংরক্ষিত" else "দেনা আপডেট হয়েছে")
        }
    }

    fun deleteSupplier(supplierId: Long) {
        viewModelScope.launch {
            db.deleteSupplier(supplierId)
            refreshAll()
            showMessage("সাপ্লায়ার মুছে ফেলা হয়েছে")
        }
    }

    // ---------------- EXPENSES ----------------

    fun addExpense(title: String, category: String, amount: Double, note: String = "") {
        viewModelScope.launch {
            db.addExpense(Expense(title = title, category = category, amount = amount, note = note))
            refreshAll()
            showMessage("খরচ যোগ হয়েছে")
        }
    }

    fun deleteExpense(expenseId: Long) {
        viewModelScope.launch {
            db.deleteExpense(expenseId)
            refreshAll()
            showMessage("খরচ মুছে ফেলা হয়েছে")
        }
    }

    // ---------------- SUBSCRIPTIONS ----------------

    fun saveSubscription(item: SubscriptionItem) {
        viewModelScope.launch {
            db.upsertSubscription(item)
            refreshAll()
            showMessage("সাবস্ক্রিপশন সংরক্ষিত: ${item.serviceName}")
        }
    }

    fun deleteSubscription(id: Long) {
        viewModelScope.launch {
            db.deleteSubscription(id)
            refreshAll()
            showMessage("সাবস্ক্রিপশন মুছে ফেলা হয়েছে")
        }
    }

    // ---------------- OPTIONAL END-OF-DAY MFS SUMMARY ----------------

    fun saveMfsSummary(bkashTotal: Double, nagadTotal: Double, note: String) {
        viewModelScope.launch {
            val summary = MfsSummary(
                dateKey = db.todayDateKey(),
                bkashTotal = bkashTotal,
                nagadTotal = nagadTotal,
                note = note
            )
            db.saveMfsSummary(summary)
            _uiState.update { it.copy(mfsSummary = summary, statusMessage = "দিনশেষে MFS হিসাব সংরক্ষিত") }
        }
    }

    // ---------------- GEMINI AI ENTRY & OCR ----------------

    fun analyzeBanglaStatement(statement: String) {
        val apiKey = prefs.getGeminiApiKey()
        if (apiKey.isBlank()) {
            _uiState.update { it.copy(aiError = "সেটিংস থেকে আপনার Gemini API Key সেট করুন") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(aiLoading = true, aiError = null, aiParsedEntry = null) }
            val result = geminiClient.parseBanglaStatement(apiKey, statement)
            result.onSuccess { entry ->
                _uiState.update { it.copy(aiLoading = false, aiParsedEntry = entry) }
            }.onFailure { err ->
                _uiState.update { it.copy(aiLoading = false, aiError = err.localizedMessage ?: "AI বিশ্লেষণে সমস্যা হয়েছে") }
            }
        }
    }

    fun commitAiParsedEntry(entry: AiParsedEntry) {
        viewModelScope.launch {
            when (entry.entryType) {
                "DUE_ADD", "COLLECTION" -> {
                    val custName = entry.customerOrTitle.ifBlank { "সাধারণ ক্রেতা" }
                    val cust = db.findOrCreateCustomerByName(custName)
                    db.recordDueTransaction(
                        customerId = cust.id,
                        type = entry.entryType,
                        amount = entry.amount,
                        paymentMethod = entry.paymentMethod,
                        note = entry.note.ifBlank { "AI এন্ট্রি" }
                    )
                    showMessage(if (entry.entryType == "DUE_ADD") "বাকি এন্ট্রি সম্পন্ন" else "বাকি আদায় সম্পন্ন")
                }

                "EXPENSE" -> {
                    db.addExpense(
                        Expense(
                            title = entry.customerOrTitle.ifBlank { entry.note.ifBlank { "খরচ" } },
                            category = entry.category,
                            amount = entry.amount,
                            note = entry.note
                        )
                    )
                    showMessage("খরচ এন্ট্রি সম্পন্ন")
                }

                "SALE" -> {
                    val unitPrice = if (entry.qty > 0) entry.amount / entry.qty else entry.amount
                    val productName = entry.itemName.ifBlank { entry.customerOrTitle.ifBlank { "কুইক বিক্রি" } }
                    val tempProduct = Product(
                        id = 0L,
                        name = productName,
                        buyPrice = 0.0,
                        sellPrice = unitPrice
                    )
                    val sale = db.createSale(
                        cartItems = listOf(CartItem(tempProduct, entry.qty)),
                        customer = null,
                        discount = 0.0,
                        paidAmount = if (entry.paymentMethod == PaymentMethod.DUE) 0.0 else entry.amount,
                        paymentMethod = entry.paymentMethod,
                        note = entry.note.ifBlank { "AI বিক্রি এন্ট্রি" }
                    )
                    _uiState.update { it.copy(lastCompletedSale = sale) }
                    showMessage("বিক্রি সংরক্ষিত: ${sale.invoiceNo}")
                }

                else -> showMessage("এন্ট্রি ধরন স্পষ্ট নয়, অনুগ্রহ করে সম্পাদনা করুন")
            }
            _uiState.update { it.copy(aiParsedEntry = null) }
            refreshAll()
        }
    }

    fun clearAiPreview() {
        _uiState.update { it.copy(aiParsedEntry = null, aiError = null) }
    }

    fun runMemoOcr(imageBytes: ByteArray, mimeType: String = "image/jpeg") {
        val apiKey = prefs.getGeminiApiKey()
        if (apiKey.isBlank()) {
            _uiState.update { it.copy(aiError = "সেটিংস থেকে আপনার Gemini API Key সেট করুন") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(aiLoading = true, aiError = null, ocrItems = emptyList()) }
            geminiClient.extractMemoItemsFromImage(apiKey, imageBytes, mimeType)
                .onSuccess { list ->
                    _uiState.update {
                        it.copy(
                            aiLoading = false,
                            ocrItems = list,
                            statusMessage = "${list.size}টি পণ্য শনাক্ত হয়েছে"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(aiLoading = false, aiError = err.localizedMessage ?: "OCR স্ক্যানে সমস্যা হয়েছে")
                    }
                }
        }
    }

    fun updateOcrItem(index: Int, updated: OcrLineItem) {
        _uiState.update { state ->
            val list = state.ocrItems.toMutableList()
            if (index in list.indices) list[index] = updated
            state.copy(ocrItems = list)
        }
    }

    fun saveSelectedOcrItems() {
        val selected = _uiState.value.ocrItems.filter { it.selected && it.name.isNotBlank() }
        if (selected.isEmpty()) {
            showMessage("কোনো পণ্য নির্বাচিত নেই")
            return
        }
        viewModelScope.launch {
            for (item in selected) {
                db.upsertProduct(
                    Product(
                        name = item.name,
                        barcode = item.barcode,
                        category = item.category,
                        buyPrice = item.buyPrice,
                        sellPrice = item.sellPrice,
                        stockQty = item.qty
                    )
                )
            }
            _uiState.update { it.copy(ocrItems = emptyList()) }
            refreshAll()
            showMessage("${selected.size}টি পণ্য স্টকে যোগ হয়েছে")
        }
    }

    fun clearOcrItems() {
        _uiState.update { it.copy(ocrItems = emptyList()) }
    }

    // ---------------- PRINTER ----------------

    fun refreshPairedPrinters() {
        printerManager.getPairedPrinters()
            .onSuccess { list ->
                _uiState.update { it.copy(pairedPrinters = list) }
                if (list.isEmpty()) showMessage("পেয়ার করা কোনো ব্লুটুথ প্রিন্টার পাওয়া যায়নি")
            }
            .onFailure { err ->
                showMessage(err.localizedMessage ?: "প্রিন্টার লোড করা যায়নি")
            }
    }

    fun printSale(sale: Sale) {
        val st = _uiState.value.settings
        viewModelScope.launch {
            printerManager.printSaleReceipt(
                macAddress = st.printerMac,
                paperWidthMm = st.printerWidthMm,
                sale = sale,
                shopName = st.shopName,
                shopPhone = st.shopPhone,
                shopAddress = st.shopAddress
            ).onSuccess { msg -> showMessage(msg) }
                .onFailure { err -> showMessage(err.localizedMessage ?: "প্রিন্ট ব্যর্থ হয়েছে") }
        }
    }

    fun testPrint() {
        val st = _uiState.value.settings
        viewModelScope.launch {
            printerManager.printTestPage(st.printerMac, st.printerWidthMm, st.shopName)
                .onSuccess { msg -> showMessage(msg) }
                .onFailure { err -> showMessage(err.localizedMessage ?: "টেস্ট প্রিন্ট ব্যর্থ") }
        }
    }

    // ---------------- BACKUP ----------------

    fun exportBackup(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            backupManager.exportToUri(uri)
                .onSuccess { msg -> _uiState.update { it.copy(isBusy = false, statusMessage = msg) } }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "এক্সপোর্ট ব্যর্থ: ${err.localizedMessage}") }
                }
        }
    }

    fun importBackup(uri: Uri) {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true) }
            backupManager.importFromUri(uri)
                .onSuccess { msg ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = msg) }
                    refreshAll()
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isBusy = false, statusMessage = "ইম্পোর্ট ব্যর্থ: ${err.localizedMessage}") }
                }
        }
    }
}
