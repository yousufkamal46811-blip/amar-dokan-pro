package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import com.example.data.Sale
import com.example.data.SubscriptionItem
import java.net.URLEncoder
import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object FormatUtils {
    private val moneyFormat = DecimalFormat("#,##0.##")
    private val dateTimeFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale("bn", "BD"))
    private val dateOnlyFormat = SimpleDateFormat("dd MMM yyyy", Locale("bn", "BD"))

    fun formatTaka(amount: Double): String {
        val clean = if (amount == -0.0) 0.0 else amount
        return "৳${moneyFormat.format(clean)}"
    }

    fun formatNumber(value: Double): String = moneyFormat.format(value)

    fun formatDateTime(millis: Long): String = runCatching {
        dateTimeFormat.format(Date(millis))
    }.getOrDefault(SimpleDateFormat("dd MMM, HH:mm", Locale.US).format(Date(millis)))

    fun formatDate(millis: Long): String = runCatching {
        dateOnlyFormat.format(Date(millis))
    }.getOrDefault(SimpleDateFormat("dd MMM yyyy", Locale.US).format(Date(millis)))

    fun toBanglaDigits(input: String): String {
        val en = "0123456789"
        val bn = "০১২৩৪৫৬৭৮৯"
        return buildString {
            for (ch in input) {
                val idx = en.indexOf(ch)
                append(if (idx >= 0) bn[idx] else ch)
            }
        }
    }

    fun buildSaleReceiptText(sale: Sale, shopName: String, shopPhone: String): String {
        return buildString {
            appendLine("*$shopName*")
            if (shopPhone.isNotBlank()) appendLine("ফোন: $shopPhone")
            appendLine("চালান: ${sale.invoiceNo}")
            appendLine("তারিখ: ${formatDateTime(sale.createdAt)}")
            appendLine("ক্রেতা: ${sale.customerName}")
            appendLine("------------------------")
            sale.items.forEach { item ->
                appendLine("${item.productName} × ${item.qty} = ${formatTaka(item.lineTotal)}")
            }
            appendLine("------------------------")
            appendLine("মোট বিল: ${formatTaka(sale.subtotal)}")
            if (sale.discount > 0) appendLine("ছাড়: -${formatTaka(sale.discount)}")
            appendLine("*সর্বমোট: ${formatTaka(sale.total)}*")
            if (sale.secondaryPaymentMethod != null && sale.secondaryPaidAmount > 0) {
                val primaryPaid = (sale.paidAmount - sale.secondaryPaidAmount).coerceAtLeast(0.0)
                appendLine("পরিশোধ (${sale.paymentMethod.labelBn}): ${formatTaka(primaryPaid)}")
                appendLine("পরিশোধ (${sale.secondaryPaymentMethod.labelBn}): ${formatTaka(sale.secondaryPaidAmount)}")
            } else {
                appendLine("পরিশোধ (${sale.paymentMethod.labelBn}): ${formatTaka(sale.paidAmount)}")
            }
            if (sale.dueAmount > 0) appendLine("বাকি: ${formatTaka(sale.dueAmount)}")
            appendLine()
            append("ধন্যবাদ, আবার আসবেন!")
        }
    }

    fun openWhatsAppMessage(context: Context, phone: String?, message: String) {
        val normalized = phone?.replace(Regex("[^0-9+]"), "")?.let {
            when {
                it.startsWith("+") -> it.removePrefix("+")
                it.startsWith("01") && it.length == 11 -> "88$it"
                else -> it
            }
        }.orEmpty()

        val encoded = URLEncoder.encode(message, "UTF-8")
        val uri = if (normalized.isNotBlank()) {
            Uri.parse("https://wa.me/$normalized?text=$encoded")
        } else {
            Uri.parse("https://wa.me/?text=$encoded")
        }

        val intent = Intent(Intent.ACTION_VIEW, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, message)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching {
                context.startActivity(Intent.createChooser(shareIntent, "রসিদ শেয়ার করুন").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }.onFailure {
                Toast.makeText(context, "WhatsApp বা শেয়ার অ্যাপ পাওয়া যায়নি", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun openDialer(context: Context, phone: String) {
        if (phone.isBlank()) {
            Toast.makeText(context, "ফোন নম্বর নেই", Toast.LENGTH_SHORT).show()
            return
        }
        val intent = Intent(Intent.ACTION_DIAL, Uri.parse("tel:${phone.trim()}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        runCatching {
            context.startActivity(intent)
        }.onFailure {
            Toast.makeText(context, "ডায়ালার খোলা যায়নি", Toast.LENGTH_SHORT).show()
        }
    }

    fun buildDueReminderText(customerName: String, amount: Double, shopName: String): String =
        "আসসালামু আলাইকুম $customerName,\n$shopName-এ আপনার বর্তমান বাকি রয়েছে ${formatTaka(amount)}। অনুগ্রহ করে সুবিধামতো পরিশোধ করার অনুরোধ রইলো। ধন্যবাদ!"

    fun buildRenewalReminderText(sub: SubscriptionItem, shopName: String): String =
        "আসসালামু আলাইকুম ${sub.customerName},\nআপনার ${sub.serviceName} সাবস্ক্রিপশনের মেয়াদ ${formatDate(sub.expiryDateMillis)} তারিখে শেষ হচ্ছে। রিনিউ করতে ${formatTaka(sub.salePrice)} সহ যোগাযোগ করুন।\n- $shopName"
}
