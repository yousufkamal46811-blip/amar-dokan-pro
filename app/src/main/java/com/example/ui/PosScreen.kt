package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.PaymentMethod
import com.example.data.Product
import com.example.data.Sale
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.util.FormatUtils
import com.example.util.PdfMemoGenerator
import com.example.util.PhotoUtils

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PosScreen(
    state: PosUiState,
    onOpenScanner: () -> Unit,
    onAddToCart: (Product) -> Unit,
    onUpdateCartQty: (Long, Int) -> Unit,
    onRemoveCartItem: (Long) -> Unit,
    onClearCart: () -> Unit,
    onSelectCustomer: (Customer?) -> Unit,
    onCompleteSale: (
        discount: Double,
        paidAmount: Double,
        method: PaymentMethod,
        secondaryMethod: PaymentMethod?,
        secondaryPaid: Double,
        note: String
    ) -> Unit,
    onPrintSale: (Sale) -> Unit,
    onDismissLastSale: () -> Unit,
    onQuickAddProduct: (Product) -> Unit
) {
    val context = LocalContext.current
    var search by remember { mutableStateOf("") }
    var showCheckoutSheet by remember { mutableStateOf(false) }
    var showQuickAddDialog by remember { mutableStateOf(false) }

    val filteredProducts = remember(state.products, search) {
        val q = search.trim()
        if (q.isEmpty()) state.products
        else state.products.filter {
            it.name.contains(q, ignoreCase = true) ||
                it.barcode.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Search + Scan Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("পণ্য বা বারকোড খুঁজুন...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pos_search_input")
                )
                Surface(
                    onClick = onOpenScanner,
                    shape = RoundedCornerShape(16.dp),
                    color = EmeraldPrimary,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("pos_scan_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "স্ক্যান করুন", tint = Color.White)
                    }
                }
            }

            if (state.products.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    EmptyStateCard(
                        icon = Icons.Filled.ShoppingCart,
                        title = "স্টকে কোনো পণ্য নেই",
                        subtitle = "দ্রুত পণ্য যোগ করে বিক্রি শুরু করুন অথবা QR/বারকোড স্ক্যান করুন।"
                    )
                    Spacer(Modifier.height(12.dp))
                    Button(
                        onClick = { showQuickAddDialog = true },
                        modifier = Modifier.testTag("pos_quick_add_product_btn")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(6.dp))
                        Text("পণ্য যোগ করুন")
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        bottom = if (state.cart.isNotEmpty()) 110.dp else 24.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filteredProducts, key = { it.id }) { product ->
                        val inCartQty = state.cart.firstOrNull { it.product.id == product.id }?.qty ?: 0
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onAddToCart(product) },
                            colors = CardDefaults.cardColors(
                                containerColor = if (inCartQty > 0) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                } else MaterialTheme.colorScheme.surface
                            )
                        ) {
                            val thumb = remember(product.productPhotoPath) {
                                if (product.productPhotoPath.isNotBlank()) PhotoUtils.loadThumbnail(product.productPhotoPath, 120) else null
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                if (thumb != null) {
                                    Image(
                                        bitmap = thumb.asImageBitmap(),
                                        contentDescription = product.name,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                    Spacer(Modifier.width(10.dp))
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        product.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val meta = buildString {
                                        append("স্টক: ${product.stockQty} ${product.unit}")
                                        if (product.barcode.isNotBlank()) append(" • ${product.barcode}")
                                    }
                                    Text(
                                        meta,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (product.isLowStock) CrimsonError else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (product.isExpired) {
                                        Text(
                                            "মেয়াদোত্তীর্ণ!",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = CrimsonError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    } else if (product.isExpiringSoon) {
                                        Text(
                                            "মেয়াদ বাকি ${product.daysToExpiry} দিন",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = com.example.ui.theme.AmberAccent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
                                Spacer(Modifier.width(10.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        FormatUtils.formatTaka(product.sellPrice),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = EmeraldPrimary
                                    )
                                    if (inCartQty > 0) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = EmeraldPrimary
                                        ) {
                                            Text(
                                                "কার্টে ×$inCartQty",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Sticky Floating Cart Checkout Bar
        if (state.cart.isNotEmpty()) {
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .padding(16.dp),
                shape = RoundedCornerShape(20.dp),
                color = EmeraldPrimary,
                shadowElevation = 8.dp,
                onClick = { showCheckoutSheet = true }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                        .testTag("pos_checkout_bar"),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.ShoppingCart, contentDescription = null, tint = Color.White)
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(
                                "${state.cartItemCount} টি পণ্য",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                            Text(
                                FormatUtils.formatTaka(state.cartSubtotal),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color.White
                    ) {
                        Text(
                            "চেকআউট →",
                            style = MaterialTheme.typography.labelLarge,
                            color = EmeraldPrimary,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
    }

    // Checkout Bottom Sheet (NO MFS agent-float lock — direct 1-tap checkout!)
    if (showCheckoutSheet) {
        var discountStr by remember { mutableStateOf("") }
        var paidStr by remember { mutableStateOf("") }
        var noteStr by remember { mutableStateOf("") }
        var method by remember { mutableStateOf(PaymentMethod.CASH) }
        var splitEnabled by remember { mutableStateOf(false) }
        var secondaryMethod by remember { mutableStateOf(PaymentMethod.BKASH) }
        var secondaryPaidStr by remember { mutableStateOf("") }
        var showCustomerMenu by remember { mutableStateOf(false) }

        val subtotal = state.cartSubtotal
        val discount = (discountStr.toDoubleOrNull() ?: 0.0).coerceIn(0.0, subtotal)
        val total = (subtotal - discount).coerceAtLeast(0.0)
        val estProfit = state.cart.sumOf { it.lineProfit } - discount
        val secPaidVal = if (splitEnabled) (secondaryPaidStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0) else 0.0
        val paidVal = if (paidStr.isBlank() && method != PaymentMethod.DUE) {
            (total - secPaidVal).coerceAtLeast(0.0)
        } else {
            (paidStr.toDoubleOrNull() ?: 0.0).coerceAtLeast(0.0)
        }
        val totalPaidPreview = paidVal + secPaidVal
        val duePreview = (total - totalPaidPreview).coerceAtLeast(0.0)

        ModalBottomSheet(onDismissRequest = { showCheckoutSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("কার্ট ও বিলিং", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    TextButton(onClick = {
                        onClearCart()
                        showCheckoutSheet = false
                    }) {
                        Text("খালি করুন", color = CrimsonError)
                    }
                }

                // Cart Items
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.cart.forEach { ci ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(ci.product.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "${FormatUtils.formatTaka(ci.product.sellPrice)} × ${ci.qty} = ${FormatUtils.formatTaka(ci.lineTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = { onUpdateCartQty(ci.product.id, ci.qty - 1) }) {
                                    Icon(Icons.Filled.Remove, contentDescription = "কমান", modifier = Modifier.size(18.dp))
                                }
                                Text("${ci.qty}", fontWeight = FontWeight.Bold)
                                IconButton(onClick = { onUpdateCartQty(ci.product.id, ci.qty + 1) }) {
                                    Icon(Icons.Filled.Add, contentDescription = "বাড়ান", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { onRemoveCartItem(ci.product.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "মুছুন", tint = CrimsonError, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Payment Methods
                Text("পেমেন্ট মাধ্যম", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PaymentMethod.entries.forEach { pm ->
                        FilterChip(
                            selected = method == pm,
                            onClick = {
                                method = pm
                                if (secondaryMethod == pm) {
                                    secondaryMethod = PaymentMethod.entries.first { it != pm && it != PaymentMethod.DUE }
                                }
                            },
                            label = { Text(pm.labelBn) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                            ),
                            modifier = Modifier.testTag("pay_method_${pm.code.lowercase()}")
                        )
                    }
                }

                // Split Payment Toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("স্প্লিট পেমেন্ট", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
                        Text(
                            "দুই মাধ্যমে একসাথে বিল পরিশোধ (যেমন: ক্যাশ + বিকাশ)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = splitEnabled,
                        onCheckedChange = { enabled ->
                            splitEnabled = enabled
                            if (enabled && (secondaryMethod == method || secondaryMethod == PaymentMethod.DUE)) {
                                secondaryMethod = PaymentMethod.entries.first { it != method && it != PaymentMethod.DUE }
                            }
                        },
                        modifier = Modifier.testTag("split_payment_switch")
                    )
                }

                if (splitEnabled) {
                    val secondaryOptions = PaymentMethod.entries.filter { it != method && it != PaymentMethod.DUE }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        secondaryOptions.forEach { pm ->
                            FilterChip(
                                selected = secondaryMethod == pm,
                                onClick = { secondaryMethod = pm },
                                label = { Text("২য়: ${pm.labelBn}") },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer
                                ),
                                modifier = Modifier.testTag("secondary_pay_${pm.code.lowercase()}")
                            )
                        }
                    }
                    OutlinedTextField(
                        value = secondaryPaidStr,
                        onValueChange = { secondaryPaidStr = it },
                        label = { Text("২য় মাধ্যমে জমা — ${secondaryMethod.labelBn} (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("secondary_paid_input")
                    )
                }

                // Customer Selector (especially useful for বাকি)
                Box {
                    OutlinedButton(
                        onClick = { showCustomerMenu = true },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(state.selectedCartCustomer?.name ?: "ক্রেতা নির্বাচন করুন (নগদ ক্রেতা)")
                    }
                    DropdownMenu(expanded = showCustomerMenu, onDismissRequest = { showCustomerMenu = false }) {
                        DropdownMenuItem(
                            text = { Text("নগদ ক্রেতা") },
                            onClick = {
                                onSelectCustomer(null)
                                showCustomerMenu = false
                            }
                        )
                        state.customers.forEach { c ->
                            DropdownMenuItem(
                                text = { Text("${c.name} (বাকি: ${FormatUtils.formatTaka(c.totalDue)})") },
                                onClick = {
                                    onSelectCustomer(c)
                                    showCustomerMenu = false
                                }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = discountStr,
                        onValueChange = { discountStr = it },
                        label = { Text("ছাড় (৳)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidStr,
                        onValueChange = { paidStr = it },
                        label = { Text(if (splitEnabled) "১ম জমা — ${method.labelBn} (৳)" else "জমা (৳)") },
                        placeholder = {
                            val hint = if (method == PaymentMethod.DUE) 0.0 else (total - secPaidVal).coerceAtLeast(0.0)
                            Text(FormatUtils.formatNumber(hint))
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = noteStr,
                    onValueChange = { noteStr = it },
                    label = { Text("নোট (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                // Summary
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("সর্বমোট বিল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        FormatUtils.formatTaka(total),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary
                    )
                }
                if (splitEnabled || duePreview > 0.0) {
                    Text(
                        "মোট জমা: ${FormatUtils.formatTaka(totalPaidPreview)}  •  বাকি: ${FormatUtils.formatTaka(duePreview)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (duePreview > 0.0) CrimsonError else CashGreen,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                if (!state.isStaffMode) {
                    Text(
                        "আনুমানিক লাভ: ${FormatUtils.formatTaka(estProfit)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = CashGreen
                    )
                }

                Button(
                    onClick = {
                        val useSplit = splitEnabled && secPaidVal > 0.0
                        onCompleteSale(
                            discount,
                            paidVal,
                            method,
                            if (useSplit) secondaryMethod else null,
                            if (useSplit) secPaidVal else 0.0,
                            noteStr
                        )
                        showCheckoutSheet = false
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("complete_sale_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("বিক্রি সম্পন্ন করুন", style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    // Post-Sale Receipt Dialog (PDF Memo + WhatsApp + Thermal Print)
    state.lastCompletedSale?.let { sale ->
        SaleReceiptDialog(
            sale = sale,
            shopName = state.settings.shopName,
            shopPhone = state.settings.shopPhone,
            shopAddress = state.settings.shopAddress,
            onShareWhatsApp = {
                val text = FormatUtils.buildSaleReceiptText(sale, state.settings.shopName, state.settings.shopPhone)
                FormatUtils.openWhatsAppMessage(context, null, text)
            },
            onSharePdf = {
                PdfMemoGenerator.generateAndShareSalePdf(
                    context,
                    sale,
                    state.settings.shopName,
                    state.settings.shopPhone,
                    state.settings.shopAddress
                )
            },
            onPrint = { onPrintSale(sale) },
            onDismiss = onDismissLastSale
        )
    }

    if (showQuickAddDialog) {
        QuickProductDialog(
            initialBarcode = "",
            onDismiss = { showQuickAddDialog = false },
            onSave = { product ->
                onQuickAddProduct(product)
                showQuickAddDialog = false
            }
        )
    }
}

@Composable
fun SaleReceiptDialog(
    sale: Sale,
    shopName: String,
    shopPhone: String,
    shopAddress: String,
    onShareWhatsApp: () -> Unit,
    onSharePdf: () -> Unit,
    onPrint: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = CashGreen) },
        title = { Text("চালান: ${sale.invoiceNo}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("ক্রেতা: ${sale.customerName}", style = MaterialTheme.typography.bodyMedium)
                Text("মোট বিল: ${FormatUtils.formatTaka(sale.total)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("পরিশোধ (${sale.paymentMethod.labelBn}): ${FormatUtils.formatTaka(sale.paidAmount)}", style = MaterialTheme.typography.bodySmall)
                if (sale.secondaryPaymentMethod != null && sale.secondaryPaidAmount > 0) {
                    Text(
                        "পরিশোধ (${sale.secondaryPaymentMethod.labelBn}): ${FormatUtils.formatTaka(sale.secondaryPaidAmount)}",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
                if (sale.dueAmount > 0) {
                    Text("বাকি: ${FormatUtils.formatTaka(sale.dueAmount)}", color = CrimsonError, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = onSharePdf,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_pdf_button")
                    ) {
                        Icon(Icons.Filled.PictureAsPdf, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("PDF", maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onShareWhatsApp,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("receipt_whatsapp_button")
                    ) {
                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("WhatsApp", maxLines = 1)
                    }
                }
                Button(
                    onClick = onPrint,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("receipt_print_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Filled.Print, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("থার্মাল প্রিন্ট করুন")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("ঠিক আছে") }
        }
    )
}

@Composable
fun QuickProductDialog(
    initialBarcode: String,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var barcode by remember { mutableStateOf(initialBarcode) }
    var buyStr by remember { mutableStateOf("") }
    var sellStr by remember { mutableStateOf("") }
    var qtyStr by remember { mutableStateOf("1") }
    var category by remember { mutableStateOf("সাধারণ") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("দ্রুত পণ্য যোগ করুন") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("পণ্যের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = barcode,
                    onValueChange = { barcode = it },
                    label = { Text("বারকোড / QR") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = buyStr,
                        onValueChange = { buyStr = it },
                        label = { Text("ক্রয়মূল্য") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = sellStr,
                        onValueChange = { sellStr = it },
                        label = { Text("বিক্রয়মূল্য *") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyStr,
                        onValueChange = { qtyStr = it },
                        label = { Text("স্টক সংখ্যা") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = category,
                        onValueChange = { category = it },
                        label = { Text("ক্যাটাগরি") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Product(
                                name = name.trim(),
                                barcode = barcode.trim(),
                                category = category.ifBlank { "সাধারণ" },
                                buyPrice = buyStr.toDoubleOrNull() ?: 0.0,
                                sellPrice = sellStr.toDoubleOrNull() ?: 0.0,
                                stockQty = qtyStr.toIntOrNull() ?: 1
                            )
                        )
                    }
                }
            ) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
