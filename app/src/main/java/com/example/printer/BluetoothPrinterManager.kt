package com.example.printer

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import com.example.data.Sale
import com.example.util.FormatUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.OutputStream
import java.util.UUID

data class PairedPrinter(
    val name: String,
    val address: String
)

class BluetoothPrinterManager(private val context: Context) {
    private val sppUuid: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun requiredPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            arrayOf(
                Manifest.permission.BLUETOOTH_CONNECT,
                Manifest.permission.BLUETOOTH_SCAN
            )
        } else {
            emptyArray()
        }
    }

    @SuppressLint("MissingPermission")
    fun getPairedPrinters(): Result<List<PairedPrinter>> = runCatching {
        if (!hasBluetoothPermission()) {
            throw SecurityException("ব্লুটুথ প্রিন্টার ব্যবহার করতে অনুমতি দিন")
        }
        val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter: BluetoothAdapter = manager?.adapter
            ?: throw IllegalStateException("এই ডিভাইসে ব্লুটুথ পাওয়া যায়নি")
        if (!adapter.isEnabled) {
            throw IllegalStateException("অনুগ্রহ করে ফোনের ব্লুটুথ চালু করুন")
        }
        val devices: Set<BluetoothDevice> = adapter.bondedDevices ?: emptySet()
        devices.map { d ->
            PairedPrinter(
                name = d.name?.ifBlank { "অজানা প্রিন্টার" } ?: "অজানা প্রিন্টার",
                address = d.address
            )
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printSaleReceipt(
        macAddress: String,
        paperWidthMm: Int,
        sale: Sale,
        shopName: String,
        shopPhone: String,
        shopAddress: String
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            if (macAddress.isBlank()) {
                throw IllegalStateException("সেটিংস থেকে একটি ব্লুটুথ প্রিন্টার নির্বাচন করুন")
            }
            if (!hasBluetoothPermission()) {
                throw SecurityException("ব্লুটুথ প্রিন্ট করার অনুমতি প্রয়োজন")
            }
            val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
            val adapter = manager?.adapter
                ?: throw IllegalStateException("ব্লুটুথ অ্যাডাপ্টার পাওয়া যায়নি")
            if (!adapter.isEnabled) {
                throw IllegalStateException("ব্লুটুথ চালু নেই")
            }

            val device = adapter.getRemoteDevice(macAddress)
            val socket = device.createRfcommSocketToServiceRecord(sppUuid)
            socket.use { s ->
                runCatching { adapter.cancelDiscovery() }
                s.connect()
                val out: OutputStream = s.outputStream
                val lineChars = if (paperWidthMm == 80) 48 else 32
                val separator = "-".repeat(lineChars)

                // ESC/POS init + center align
                out.write(byteArrayOf(0x1B, 0x40)) // Reset
                out.write(byteArrayOf(0x1B, 0x61, 0x01)) // Center
                out.write(byteArrayOf(0x1B, 0x45, 0x01)) // Bold ON
                out.write("$shopName\n".toByteArray(Charsets.UTF_8))
                out.write(byteArrayOf(0x1B, 0x45, 0x00)) // Bold OFF
                if (shopAddress.isNotBlank()) out.write("$shopAddress\n".toByteArray(Charsets.UTF_8))
                if (shopPhone.isNotBlank()) out.write("Tel: $shopPhone\n".toByteArray(Charsets.UTF_8))
                out.write("$separator\n".toByteArray(Charsets.UTF_8))

                // Left align
                out.write(byteArrayOf(0x1B, 0x61, 0x00))
                out.write("Inv: ${sale.invoiceNo}\n".toByteArray(Charsets.UTF_8))
                out.write("Date: ${FormatUtils.formatDateTime(sale.createdAt)}\n".toByteArray(Charsets.UTF_8))
                out.write("Cust: ${sale.customerName}\n".toByteArray(Charsets.UTF_8))
                out.write("$separator\n".toByteArray(Charsets.UTF_8))

                for (item in sale.items) {
                    val right = FormatUtils.formatNumber(item.lineTotal)
                    val leftMax = (lineChars - right.length - 1).coerceAtLeast(10)
                    val left = "${item.productName} x${item.qty}".take(leftMax)
                    val gap = (lineChars - left.length - right.length).coerceAtLeast(1)
                    out.write("${left}${" ".repeat(gap)}$right\n".toByteArray(Charsets.UTF_8))
                }

                out.write("$separator\n".toByteArray(Charsets.UTF_8))
                out.write("Total: ${FormatUtils.formatNumber(sale.subtotal)} Tk\n".toByteArray(Charsets.UTF_8))
                if (sale.discount > 0) {
                    out.write("Disc: -${FormatUtils.formatNumber(sale.discount)} Tk\n".toByteArray(Charsets.UTF_8))
                }
                out.write(byteArrayOf(0x1B, 0x45, 0x01))
                out.write("NET TOTAL: ${FormatUtils.formatNumber(sale.total)} Tk\n".toByteArray(Charsets.UTF_8))
                out.write(byteArrayOf(0x1B, 0x45, 0x00))
                out.write("Paid (${sale.paymentMethod.code}): ${FormatUtils.formatNumber(sale.paidAmount)} Tk\n".toByteArray(Charsets.UTF_8))
                if (sale.dueAmount > 0) {
                    out.write("DUE: ${FormatUtils.formatNumber(sale.dueAmount)} Tk\n".toByteArray(Charsets.UTF_8))
                }
                out.write("$separator\n".toByteArray(Charsets.UTF_8))
                out.write(byteArrayOf(0x1B, 0x61, 0x01))
                out.write("Thank you! Visit again.\n\n\n\n".toByteArray(Charsets.UTF_8))
                out.flush()
            }
            "থার্মাল প্রিন্ট সম্পন্ন হয়েছে"
        }
    }

    @SuppressLint("MissingPermission")
    suspend fun printTestPage(macAddress: String, paperWidthMm: Int, shopName: String): Result<String> =
        withContext(Dispatchers.IO) {
            runCatching {
                if (macAddress.isBlank()) throw IllegalStateException("প্রিন্টার নির্বাচন করুন")
                if (!hasBluetoothPermission()) throw SecurityException("ব্লুটুথ অনুমতি নেই")
                val manager = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
                val adapter = manager?.adapter ?: throw IllegalStateException("ব্লুটুথ নেই")
                val device = adapter.getRemoteDevice(macAddress)
                device.createRfcommSocketToServiceRecord(sppUuid).use { s ->
                    runCatching { adapter.cancelDiscovery() }
                    s.connect()
                    val sep = "-".repeat(if (paperWidthMm == 80) 48 else 32)
                    val out = s.outputStream
                    out.write(byteArrayOf(0x1B, 0x40, 0x1B, 0x61, 0x01))
                    out.write("$shopName\n".toByteArray(Charsets.UTF_8))
                    out.write("$sep\nTest Print OK (${paperWidthMm}mm)\n$sep\n\n\n\n".toByteArray(Charsets.UTF_8))
                    out.flush()
                }
                "টেস্ট প্রিন্ট পাঠানো হয়েছে"
            }
        }
}
