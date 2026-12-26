package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.Sale
import java.io.File
import java.io.FileOutputStream

object PdfMemoGenerator {

    fun generateAndShareSalePdf(
        context: Context,
        sale: Sale,
        shopName: String,
        shopPhone: String,
        shopAddress: String
    ) {
        runCatching {
            val dir = File(context.cacheDir, "memos").apply { mkdirs() }
            val safeInvoice = sale.invoiceNo.replace(Regex("[^A-Za-z0-9_-]"), "_")
            val file = File(dir, "$safeInvoice.pdf")

            val pageWidth = 420
            val dynamicHeight = (360 + sale.items.size * 24).coerceAtLeast(520)
            val pdf = PdfDocument()
            val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, dynamicHeight, 1).create()
            val page = pdf.startPage(pageInfo)
            val canvas = page.canvas

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#065F46")
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                textAlign = Paint.Align.CENTER
            }
            val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#374151")
                textSize = 11f
                textAlign = Paint.Align.CENTER
            }
            val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#111827")
                textSize = 11f
                textAlign = Paint.Align.LEFT
            }
            val boldLeftPaint = Paint(leftPaint).apply {
                typeface = Typeface.DEFAULT_BOLD
                textSize = 12f
            }
            val rightPaint = Paint(leftPaint).apply {
                textAlign = Paint.Align.RIGHT
            }
            val boldRightPaint = Paint(boldLeftPaint).apply {
                textAlign = Paint.Align.RIGHT
            }
            val linePaint = Paint().apply {
                color = Color.parseColor("#D1D5DB")
                strokeWidth = 1f
            }

            var y = 38f
            canvas.drawText(shopName, pageWidth / 2f, y, titlePaint)
            y += 18f
            if (shopAddress.isNotBlank()) {
                canvas.drawText(shopAddress, pageWidth / 2f, y, subPaint)
                y += 15f
            }
            if (shopPhone.isNotBlank()) {
                canvas.drawText("ফোন: $shopPhone", pageWidth / 2f, y, subPaint)
                y += 15f
            }
            canvas.drawText("ক্যাশ মেমো / ইনভয়েস", pageWidth / 2f, y, subPaint)
            y += 14f
            canvas.drawLine(24f, y, pageWidth - 24f, y, linePaint)
            y += 20f

            canvas.drawText("চালান: ${sale.invoiceNo}", 24f, y, boldLeftPaint)
            canvas.drawText(FormatUtils.formatDateTime(sale.createdAt), pageWidth - 24f, y, rightPaint)
            y += 18f
            canvas.drawText("ক্রেতা: ${sale.customerName}", 24f, y, leftPaint)
            canvas.drawText("পেমেন্ট: ${sale.paymentMethod.labelBn}", pageWidth - 24f, y, rightPaint)
            y += 14f
            canvas.drawLine(24f, y, pageWidth - 24f, y, linePaint)
            y += 20f

            canvas.drawText("পণ্য", 24f, y, boldLeftPaint)
            canvas.drawText("পরিমাণ", pageWidth - 135f, y, boldRightPaint)
            canvas.drawText("মূল্য", pageWidth - 24f, y, boldRightPaint)
            y += 8f
            canvas.drawLine(24f, y, pageWidth - 24f, y, linePaint)
            y += 18f

            for (item in sale.items) {
                val label = if (item.productName.length > 26) item.productName.take(26) + "…" else item.productName
                canvas.drawText(label, 24f, y, leftPaint)
                canvas.drawText("${item.qty} × ${FormatUtils.formatNumber(item.sellPrice)}", pageWidth - 135f, y, rightPaint)
                canvas.drawText(FormatUtils.formatTaka(item.lineTotal), pageWidth - 24f, y, rightPaint)
                y += 20f
            }

            y += 4f
            canvas.drawLine(24f, y, pageWidth - 24f, y, linePaint)
            y += 20f

            canvas.drawText("মোট:", 24f, y, leftPaint)
            canvas.drawText(FormatUtils.formatTaka(sale.subtotal), pageWidth - 24f, y, rightPaint)
            y += 18f

            if (sale.discount > 0) {
                canvas.drawText("ছাড়:", 24f, y, leftPaint)
                canvas.drawText("-${FormatUtils.formatTaka(sale.discount)}", pageWidth - 24f, y, rightPaint)
                y += 18f
            }

            canvas.drawText("সর্বমোট বিল:", 24f, y, boldLeftPaint)
            canvas.drawText(FormatUtils.formatTaka(sale.total), pageWidth - 24f, y, boldRightPaint)
            y += 18f

            canvas.drawText("পরিশোধিত (${sale.paymentMethod.labelBn}):", 24f, y, leftPaint)
            canvas.drawText(FormatUtils.formatTaka(sale.paidAmount), pageWidth - 24f, y, rightPaint)
            y += 18f

            if (sale.secondaryPaymentMethod != null && sale.secondaryPaidAmount > 0) {
                canvas.drawText("পরিশোধিত (${sale.secondaryPaymentMethod.labelBn}):", 24f, y, leftPaint)
                canvas.drawText(FormatUtils.formatTaka(sale.secondaryPaidAmount), pageWidth - 24f, y, rightPaint)
                y += 18f
            }

            if (sale.dueAmount > 0) {
                val duePaint = Paint(boldRightPaint).apply { color = Color.parseColor("#B91C1C") }
                canvas.drawText("বাকি:", 24f, y, boldLeftPaint)
                canvas.drawText(FormatUtils.formatTaka(sale.dueAmount), pageWidth - 24f, y, duePaint)
                y += 22f
            }

            y += 22f
            canvas.drawText("আমাদের দোকান থেকে কেনাকাটার জন্য ধন্যবাদ!", pageWidth / 2f, y, subPaint)

            pdf.finishPage(page)
            FileOutputStream(file).use { pdf.writeTo(it) }
            pdf.close()

            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/pdf"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "মেমো ${sale.invoiceNo}")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, "PDF মেমো শেয়ার / প্রিন্ট করুন").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        }.onFailure { err ->
            Toast.makeText(context, "PDF তৈরিতে সমস্যা: ${err.localizedMessage ?: "অজানা ত্রুটি"}", Toast.LENGTH_LONG).show()
        }
    }
}
