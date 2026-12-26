package com.example.data

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class BackupManager(private val context: Context, private val db: PosDatabase) {

    suspend fun exportToUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val root = JSONObject().apply {
                put("app", "Amar Dokan Pro")
                put("version", 1)
                put("exportedAt", System.currentTimeMillis())

                put("products", JSONArray().apply {
                    db.getAllProducts().forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("barcode", p.barcode)
                            put("category", p.category)
                            put("buyPrice", p.buyPrice)
                            put("sellPrice", p.sellPrice)
                            put("stockQty", p.stockQty)
                            put("lowStockThreshold", p.lowStockThreshold)
                            put("unit", p.unit)
                            put("imeiOrSerial", p.imeiOrSerial)
                            put("expiryDateMillis", p.expiryDateMillis)
                            put("productPhotoPath", p.productPhotoPath)
                            put("updatedAt", p.updatedAt)
                        })
                    }
                })

                put("customers", JSONArray().apply {
                    db.getAllCustomers().forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("name", c.name)
                            put("phone", c.phone)
                            put("address", c.address)
                            put("totalDue", c.totalDue)
                            put("note", c.note)
                            put("createdAt", c.createdAt)
                        })
                    }
                })

                put("dueTransactions", JSONArray().apply {
                    db.getDueTransactions().forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("customerId", t.customerId)
                            put("type", t.type)
                            put("amount", t.amount)
                            put("paymentMethod", t.paymentMethod.code)
                            put("note", t.note)
                            put("createdAt", t.createdAt)
                        })
                    }
                })

                put("suppliers", JSONArray().apply {
                    db.getAllSuppliers().forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id)
                            put("name", s.name)
                            put("phone", s.phone)
                            put("company", s.company)
                            put("totalPayable", s.totalPayable)
                            put("note", s.note)
                            put("createdAt", s.createdAt)
                        })
                    }
                })

                put("expenses", JSONArray().apply {
                    db.getAllExpenses().forEach { e ->
                        put(JSONObject().apply {
                            put("id", e.id)
                            put("title", e.title)
                            put("category", e.category)
                            put("amount", e.amount)
                            put("note", e.note)
                            put("createdAt", e.createdAt)
                        })
                    }
                })

                put("subscriptions", JSONArray().apply {
                    db.getAllSubscriptions().forEach { sub ->
                        put(JSONObject().apply {
                            put("id", sub.id)
                            put("serviceName", sub.serviceName)
                            put("customerName", sub.customerName)
                            put("customerPhone", sub.customerPhone)
                            put("accountNote", sub.accountNote)
                            put("costPrice", sub.costPrice)
                            put("salePrice", sub.salePrice)
                            put("startDateMillis", sub.startDateMillis)
                            put("expiryDateMillis", sub.expiryDateMillis)
                            put("status", sub.status.code)
                        })
                    }
                })

                put("sales", JSONArray().apply {
                    db.getAllSalesRaw().forEach { s ->
                        put(JSONObject().apply {
                            put("id", s.id)
                            put("invoiceNo", s.invoiceNo)
                            put("customerId", s.customerId ?: JSONObject.NULL)
                            put("customerName", s.customerName)
                            put("subtotal", s.subtotal)
                            put("discount", s.discount)
                            put("total", s.total)
                            put("profit", s.profit)
                            put("paidAmount", s.paidAmount)
                            put("dueAmount", s.dueAmount)
                            put("paymentMethod", s.paymentMethod.code)
                            put("secondaryPaymentMethod", s.secondaryPaymentMethod?.code.orEmpty())
                            put("secondaryPaidAmount", s.secondaryPaidAmount)
                            put("note", s.note)
                            put("createdAt", s.createdAt)
                            put("items", JSONArray().apply {
                                s.items.forEach { it ->
                                    put(JSONObject().apply {
                                        put("productId", it.productId)
                                        put("productName", it.productName)
                                        put("barcode", it.barcode)
                                        put("qty", it.qty)
                                        put("buyPrice", it.buyPrice)
                                        put("sellPrice", it.sellPrice)
                                    })
                                }
                            })
                        })
                    }
                })

                put("mfsSummaries", JSONArray().apply {
                    db.getAllMfsSummaries().forEach { m ->
                        put(JSONObject().apply {
                            put("dateKey", m.dateKey)
                            put("bkashTotal", m.bkashTotal)
                            put("nagadTotal", m.nagadTotal)
                            put("note", m.note)
                            put("updatedAt", m.updatedAt)
                        })
                    }
                })
            }

            context.contentResolver.openOutputStream(uri)?.use { out ->
                out.write(root.toString(2).toByteArray(Charsets.UTF_8))
            } ?: throw IllegalStateException("ফাইলটি খোলা যায়নি")

            "ব্যাকআপ সফলভাবে সংরক্ষিত হয়েছে"
        }
    }

    suspend fun importFromUri(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { input ->
                input.readBytes().toString(Charsets.UTF_8)
            } ?: throw IllegalStateException("ব্যাকআপ ফাইল পড়া যায়নি")

            val root = JSONObject(raw)

            val products = root.optJSONArray("products").toObjectList { o ->
                Product(
                    id = o.optLong("id"),
                    name = o.optString("name"),
                    barcode = o.optString("barcode"),
                    category = o.optString("category", "সাধারণ"),
                    buyPrice = o.optDouble("buyPrice", 0.0),
                    sellPrice = o.optDouble("sellPrice", 0.0),
                    stockQty = o.optInt("stockQty", 0),
                    lowStockThreshold = o.optInt("lowStockThreshold", 5),
                    unit = o.optString("unit", "পিস"),
                    imeiOrSerial = o.optString("imeiOrSerial"),
                    expiryDateMillis = o.optLong("expiryDateMillis", 0L),
                    productPhotoPath = o.optString("productPhotoPath", ""),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            val customers = root.optJSONArray("customers").toObjectList { o ->
                Customer(
                    id = o.optLong("id"),
                    name = o.optString("name"),
                    phone = o.optString("phone"),
                    address = o.optString("address"),
                    totalDue = o.optDouble("totalDue", 0.0),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val dueTxs = root.optJSONArray("dueTransactions").toObjectList { o ->
                DueTransaction(
                    id = o.optLong("id"),
                    customerId = o.optLong("customerId"),
                    type = o.optString("type", "DUE_ADD"),
                    amount = o.optDouble("amount", 0.0),
                    paymentMethod = PaymentMethod.fromCode(o.optString("paymentMethod", "CASH")),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val suppliers = root.optJSONArray("suppliers").toObjectList { o ->
                Supplier(
                    id = o.optLong("id"),
                    name = o.optString("name"),
                    phone = o.optString("phone"),
                    company = o.optString("company"),
                    totalPayable = o.optDouble("totalPayable", 0.0),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val expenses = root.optJSONArray("expenses").toObjectList { o ->
                Expense(
                    id = o.optLong("id"),
                    title = o.optString("title"),
                    category = o.optString("category", "দোকান খরচ"),
                    amount = o.optDouble("amount", 0.0),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis())
                )
            }

            val subscriptions = root.optJSONArray("subscriptions").toObjectList { o ->
                SubscriptionItem(
                    id = o.optLong("id"),
                    serviceName = o.optString("serviceName"),
                    customerName = o.optString("customerName"),
                    customerPhone = o.optString("customerPhone"),
                    accountNote = o.optString("accountNote"),
                    costPrice = o.optDouble("costPrice", 0.0),
                    salePrice = o.optDouble("salePrice", 0.0),
                    startDateMillis = o.optLong("startDateMillis", System.currentTimeMillis()),
                    expiryDateMillis = o.optLong("expiryDateMillis", System.currentTimeMillis()),
                    status = SubscriptionStatus.fromCode(o.optString("status", "ACTIVE"))
                )
            }

            val sales = root.optJSONArray("sales").toObjectList { o ->
                val items = o.optJSONArray("items").toObjectList { io ->
                    SaleItemRecord(
                        productId = io.optLong("productId"),
                        productName = io.optString("productName"),
                        barcode = io.optString("barcode"),
                        qty = io.optInt("qty", 1),
                        buyPrice = io.optDouble("buyPrice", 0.0),
                        sellPrice = io.optDouble("sellPrice", 0.0)
                    )
                }
                Sale(
                    id = o.optLong("id"),
                    invoiceNo = o.optString("invoiceNo"),
                    customerId = if (o.isNull("customerId")) null else o.optLong("customerId"),
                    customerName = o.optString("customerName", "নগদ ক্রেতা"),
                    subtotal = o.optDouble("subtotal", 0.0),
                    discount = o.optDouble("discount", 0.0),
                    total = o.optDouble("total", 0.0),
                    profit = o.optDouble("profit", 0.0),
                    paidAmount = o.optDouble("paidAmount", 0.0),
                    dueAmount = o.optDouble("dueAmount", 0.0),
                    paymentMethod = PaymentMethod.fromCode(o.optString("paymentMethod", "CASH")),
                    secondaryPaymentMethod = o.optString("secondaryPaymentMethod", "").takeIf { it.isNotBlank() }?.let { PaymentMethod.fromCode(it) },
                    secondaryPaidAmount = o.optDouble("secondaryPaidAmount", 0.0),
                    note = o.optString("note"),
                    createdAt = o.optLong("createdAt", System.currentTimeMillis()),
                    items = items
                )
            }

            val mfsSummaries = root.optJSONArray("mfsSummaries").toObjectList { o ->
                MfsSummary(
                    dateKey = o.optString("dateKey"),
                    bkashTotal = o.optDouble("bkashTotal", 0.0),
                    nagadTotal = o.optDouble("nagadTotal", 0.0),
                    note = o.optString("note"),
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis())
                )
            }

            db.restoreFromBackup(
                products = products,
                customers = customers,
                dueTxs = dueTxs,
                suppliers = suppliers,
                expenses = expenses,
                subscriptions = subscriptions,
                sales = sales,
                mfsSummaries = mfsSummaries
            )

            "ব্যাকআপ রিস্টোর সম্পন্ন হয়েছে (${products.size} পণ্য, ${customers.size} ক্রেতা)"
        }
    }

    private fun <T> JSONArray?.toObjectList(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        val result = mutableListOf<T>()
        for (i in 0 until length()) {
            val obj = optJSONObject(i) ?: continue
            result.add(mapper(obj))
        }
        return result
    }
}
