package com.example.data

enum class PaymentMethod(val labelBn: String, val code: String) {
    CASH("ক্যাশ", "CASH"),
    BKASH("বিকাশ", "BKASH"),
    NAGAD("নগদ", "NAGAD"),
    BANK("ব্যাংক", "BANK"),
    DUE("বাকি", "DUE");

    companion object {
        fun fromCode(code: String): PaymentMethod =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: CASH
    }
}

enum class StaffRole(val labelBn: String, val code: String) {
    OWNER("মালিক (OWNER)", "OWNER"),
    SALES_MANAGER("সেলস ম্যানেজার (SALES_MANAGER)", "SALES_MANAGER")
}

enum class ScannerMode(val labelBn: String) {
    SALE("বিক্রি (Sale)"),
    ADD_STOCK("স্টক ইন (Add Stock)")
}

enum class ScannerQtyMode(val labelBn: String) {
    QUICK_ONE("Quick +1"),
    BULK("Bulk Qty")
}

enum class SyncStatus(val labelBn: String) {
    UNCONFIGURED("ফায়ারবেস কনফিগার করা হয়নি (অফলাইন চালু)"),
    OFFLINE_QUEUED("অফলাইন কিউতে সংরক্ষিত"),
    READY("সিঙ্কের জন্য প্রস্তুত"),
    SYNCING("সিঙ্ক হচ্ছে..."),
    SYNCED("সিঙ্ক সম্পন্ন"),
    ERROR("সিঙ্ক ত্রুটি")
}

enum class SubscriptionStatus(val labelBn: String, val code: String) {
    ACTIVE("সক্রিয়", "ACTIVE"),
    EXPIRED("মেয়াদোত্তীর্ণ", "EXPIRED"),
    RENEWED("রিনিউড", "RENEWED"),
    CANCELLED("বাতিল", "CANCELLED");

    companion object {
        fun fromCode(code: String): SubscriptionStatus =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: ACTIVE
    }
}

data class Product(
    val id: Long = 0L,
    val name: String,
    val barcode: String = "",
    val category: String = "সাধারণ",
    val buyPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val stockQty: Int = 0,
    val lowStockThreshold: Int = 5,
    val unit: String = "পিস",
    val imeiOrSerial: String = "",
    val expiryDateMillis: Long = 0L,
    val productPhotoPath: String = "",
    val updatedAt: Long = System.currentTimeMillis()
) {
    val isLowStock: Boolean get() = stockQty <= lowStockThreshold
    val hasBarcode: Boolean get() = barcode.isNotBlank()
    val hasExpiry: Boolean get() = expiryDateMillis > 0L
    val daysToExpiry: Long?
        get() {
            if (expiryDateMillis <= 0L) return null
            val diff = expiryDateMillis - System.currentTimeMillis()
            return if (diff >= 0) (diff + 86_399_999L) / 86_400_000L else diff / 86_400_000L
        }
    val isExpired: Boolean get() = (daysToExpiry ?: Long.MAX_VALUE) < 0L
    val isExpiringSoon: Boolean get() = (daysToExpiry ?: Long.MAX_VALUE) in 0L..15L
}

data class CartItem(
    val product: Product,
    val qty: Int = 1
) {
    val lineTotal: Double get() = product.sellPrice * qty
    val lineProfit: Double get() = (product.sellPrice - product.buyPrice) * qty
}

data class SaleItemRecord(
    val id: Long = 0L,
    val saleId: Long = 0L,
    val productId: Long = 0L,
    val productName: String,
    val barcode: String = "",
    val qty: Int,
    val buyPrice: Double,
    val sellPrice: Double
) {
    val lineTotal: Double get() = sellPrice * qty
    val lineProfit: Double get() = (sellPrice - buyPrice) * qty
}

data class Sale(
    val id: Long = 0L,
    val invoiceNo: String,
    val customerId: Long? = null,
    val customerName: String = "নগদ ক্রেতা",
    val subtotal: Double,
    val discount: Double = 0.0,
    val total: Double,
    val profit: Double,
    val paidAmount: Double,
    val dueAmount: Double,
    val paymentMethod: PaymentMethod,
    val secondaryPaymentMethod: PaymentMethod? = null,
    val secondaryPaidAmount: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val items: List<SaleItemRecord> = emptyList()
)

data class Customer(
    val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val address: String = "",
    val totalDue: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class DueTransaction(
    val id: Long = 0L,
    val customerId: Long,
    val customerName: String = "",
    val type: String, // "DUE_ADD" or "COLLECTION"
    val amount: Double,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class Supplier(
    val id: Long = 0L,
    val name: String,
    val phone: String = "",
    val company: String = "",
    val totalPayable: Double = 0.0,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class Expense(
    val id: Long = 0L,
    val title: String,
    val category: String,
    val amount: Double,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class SubscriptionItem(
    val id: Long = 0L,
    val serviceName: String,
    val customerName: String,
    val customerPhone: String = "",
    val accountNote: String = "",
    val costPrice: Double = 0.0,
    val salePrice: Double = 0.0,
    val startDateMillis: Long = System.currentTimeMillis(),
    val expiryDateMillis: Long = System.currentTimeMillis() + 30L * 24 * 60 * 60 * 1000,
    val status: SubscriptionStatus = SubscriptionStatus.ACTIVE
) {
    val profit: Double get() = salePrice - costPrice
    val daysRemaining: Long
        get() {
            val now = System.currentTimeMillis()
            val diff = expiryDateMillis - now
            return if (diff >= 0) (diff + 86_399_999L) / 86_400_000L else diff / 86_400_000L
        }
    val isExpiringSoon: Boolean
        get() = status == SubscriptionStatus.ACTIVE && daysRemaining in 0..3
}

data class MfsSummary(
    val dateKey: String,
    val bkashTotal: Double = 0.0,
    val nagadTotal: Double = 0.0,
    val note: String = "",
    val updatedAt: Long = System.currentTimeMillis()
)

data class DashboardMetrics(
    val todaySales: Double = 0.0,
    val todayProfit: Double = 0.0,
    val totalDue: Double = 0.0,
    val todayExpense: Double = 0.0,
    val upcomingRenewals: Int = 0,
    val lowStockCount: Int = 0,
    val expiringProductsCount: Int = 0,
    val noBarcodeCount: Int = 0,
    val totalProducts: Int = 0,
    val totalSupplierPayable: Double = 0.0,
    val pendingSyncCount: Int = 0,
    val recentSales: List<Sale> = emptyList(),
    val lowStockProducts: List<Product> = emptyList()
)

data class SyncQueueItem(
    val id: Long = 0L,
    val entityType: String, // "PRODUCT", "SALE", "STOCK_DELTA", "DUE_TX", "EXPENSE", "SUBSCRIPTION", "MFS_SUMMARY"
    val operation: String,  // "UPSERT", "DELETE", "DELTA"
    val entityId: Long = 0L,
    val stockDelta: Int = 0,
    val payloadJson: String = "{}",
    val status: String = "PENDING",
    val createdAt: Long = System.currentTimeMillis()
)

data class CloudSyncState(
    val status: SyncStatus = SyncStatus.UNCONFIGURED,
    val isFirebaseConfigured: Boolean = false,
    val pendingCount: Int = 0,
    val lastSyncAt: Long = 0L,
    val message: String = "google-services.json যোগ করলে ক্লাউড সিঙ্ক সক্রিয় হবে"
)

data class ShopSettings(
    val shopName: String = "আমার দোকান প্রো",
    val shopPhone: String = "",
    val shopAddress: String = "",
    val geminiApiKey: String = "",
    val appLockEnabled: Boolean = false,
    val biometricEnabled: Boolean = false,
    val ownerPin: String = "1234",
    val staffMode: Boolean = false, // true == SALES_MANAGER, false == OWNER
    val printerMac: String = "",
    val printerName: String = "",
    val printerWidthMm: Int = 58,
    val syncEnabled: Boolean = false,
    val shopSyncId: String = ""
) {
    val activeRole: StaffRole get() = if (staffMode) StaffRole.SALES_MANAGER else StaffRole.OWNER
}

data class AiParsedEntry(
    val entryType: String, // "SALE", "DUE_ADD", "COLLECTION", "EXPENSE", "UNKNOWN"
    val customerOrTitle: String = "",
    val itemName: String = "",
    val qty: Int = 1,
    val amount: Double = 0.0,
    val paymentMethod: PaymentMethod = PaymentMethod.CASH,
    val category: String = "সাধারণ",
    val note: String = ""
)

data class OcrLineItem(
    val name: String,
    val qty: Int = 1,
    val buyPrice: Double = 0.0,
    val sellPrice: Double = 0.0,
    val barcode: String = "",
    val category: String = "সাধারণ",
    val selected: Boolean = true
)
