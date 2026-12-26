package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.QrCode2
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Product
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.util.FormatUtils

@Composable
fun InventoryScreen(
    state: PosUiState,
    onSaveProduct: (Product) -> Unit,
    onAdjustStock: (Long, Int) -> Unit,
    onDeleteProduct: (Long) -> Unit,
    onOpenStockScanner: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var onlyLowStock by remember { mutableStateOf(false) }
    var editingProduct by remember { mutableStateOf<Product?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }

    val filtered = remember(state.products, search, onlyLowStock) {
        state.products.filter { p ->
            val matchQ = search.isBlank() ||
                p.name.contains(search, ignoreCase = true) ||
                p.barcode.contains(search, ignoreCase = true) ||
                p.imeiOrSerial.contains(search, ignoreCase = true) ||
                p.category.contains(search, ignoreCase = true)
            val matchStock = !onlyLowStock || p.isLowStock
            matchQ && matchStock
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = search,
                    onValueChange = { search = it },
                    placeholder = { Text("নাম, বারকোড বা IMEI...") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("inventory_search_input")
                )
                Surface(
                    onClick = onOpenStockScanner,
                    shape = RoundedCornerShape(16.dp),
                    color = AmberAccent,
                    modifier = Modifier
                        .size(54.dp)
                        .testTag("inventory_scan_stock_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = "স্টক ইন স্ক্যান", tint = Color.White)
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = !onlyLowStock,
                    onClick = { onlyLowStock = false },
                    label = { Text("সব পণ্য (${state.products.size})") }
                )
                FilterChip(
                    selected = onlyLowStock,
                    onClick = { onlyLowStock = true },
                    label = { Text("কম স্টক (${state.metrics.lowStockCount})") }
                )
            }

            if (filtered.isEmpty()) {
                Box(modifier = Modifier.padding(16.dp)) {
                    EmptyStateCard(
                        icon = Icons.Filled.Inventory2,
                        title = "কোনো পণ্য পাওয়া যায়নি",
                        subtitle = "নিচের + বাটনে ট্যাপ করে নতুন পণ্য যোগ করুন বা স্টক-ইন স্ক্যানার চালান।"
                    )
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(filtered, key = { it.id }) { p ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { editingProduct = p },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            p.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            p.category,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (p.barcode.isNotBlank() || p.imeiOrSerial.isNotBlank()) {
                                            Spacer(Modifier.height(4.dp))
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.surfaceVariant
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(Icons.Filled.QrCode2, contentDescription = null, modifier = Modifier.size(13.dp))
                                                    Spacer(Modifier.width(4.dp))
                                                    Text(
                                                        listOf(p.barcode, p.imeiOrSerial).filter { it.isNotBlank() }.joinToString(" | "),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (p.isLowStock) CrimsonError.copy(alpha = 0.14f)
                                        else EmeraldPrimary.copy(alpha = 0.14f)
                                    ) {
                                        Text(
                                            "${p.stockQty} ${p.unit}",
                                            color = if (p.isLowStock) CrimsonError else EmeraldPrimary,
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Spacer(Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            "বিক্রয়: ${FormatUtils.formatTaka(p.sellPrice)}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = EmeraldPrimary
                                        )
                                        if (!state.isStaffMode) {
                                            Text(
                                                "ক্রয়: ${FormatUtils.formatTaka(p.buyPrice)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        IconButton(onClick = { onAdjustStock(p.id, -1) }) {
                                            Icon(Icons.Filled.Remove, contentDescription = "স্টক কমান", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { onAdjustStock(p.id, 1) }) {
                                            Icon(Icons.Filled.Add, contentDescription = "স্টক বাড়ান", modifier = Modifier.size(18.dp))
                                        }
                                        IconButton(onClick = { editingProduct = p }) {
                                            Icon(Icons.Filled.Edit, contentDescription = "সম্পাদনা", modifier = Modifier.size(18.dp))
                                        }
                                        if (!state.isStaffMode) {
                                            IconButton(onClick = { onDeleteProduct(p.id) }) {
                                                Icon(Icons.Filled.Delete, contentDescription = "মুছুন", tint = CrimsonError, modifier = Modifier.size(18.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = EmeraldPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("inventory_add_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "নতুন পণ্য যোগ করুন")
        }
    }

    if (showAddDialog || editingProduct != null) {
        ProductEditorDialog(
            existing = editingProduct,
            isStaffMode = state.isStaffMode,
            onDismiss = {
                showAddDialog = false
                editingProduct = null
            },
            onSave = { p ->
                onSaveProduct(p)
                showAddDialog = false
                editingProduct = null
            }
        )
    }
}

@Composable
private fun ProductEditorDialog(
    existing: Product?,
    isStaffMode: Boolean,
    onDismiss: () -> Unit,
    onSave: (Product) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name.orEmpty()) }
    var barcode by remember { mutableStateOf(existing?.barcode.orEmpty()) }
    var category by remember { mutableStateOf(existing?.category ?: "সাধারণ") }
    var buyStr by remember { mutableStateOf(existing?.buyPrice?.let { FormatUtils.formatNumber(it) }.orEmpty()) }
    var sellStr by remember { mutableStateOf(existing?.sellPrice?.let { FormatUtils.formatNumber(it) }.orEmpty()) }
    var qtyStr by remember { mutableStateOf(existing?.stockQty?.toString() ?: "0") }
    var thresholdStr by remember { mutableStateOf(existing?.lowStockThreshold?.toString() ?: "5") }
    var unit by remember { mutableStateOf(existing?.unit ?: "পিস") }
    var imei by remember { mutableStateOf(existing?.imeiOrSerial.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existing == null) "নতুন পণ্য যোগ করুন" else "পণ্য সম্পাদনা") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("পণ্যের নাম *") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = barcode,
                        onValueChange = { barcode = it },
                        label = { Text("বারকোড / QR") },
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
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (!isStaffMode) {
                        OutlinedTextField(
                            value = buyStr,
                            onValueChange = { buyStr = it },
                            label = { Text("ক্রয়মূল্য (৳)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    OutlinedTextField(
                        value = sellStr,
                        onValueChange = { sellStr = it },
                        label = { Text("বিক্রয়মূল্য (৳)") },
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
                        value = thresholdStr,
                        onValueChange = { thresholdStr = it },
                        label = { Text("লো-স্টক সীমা") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = unit,
                    onValueChange = { unit = it },
                    label = { Text("একক (পিস/কেজি/লিটার)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = imei,
                    onValueChange = { imei = it },
                    label = { Text("IMEI / সিরিয়াল নম্বর (ঐচ্ছিক)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (name.isNotBlank()) {
                        onSave(
                            Product(
                                id = existing?.id ?: 0L,
                                name = name.trim(),
                                barcode = barcode.trim(),
                                category = category.ifBlank { "সাধারণ" },
                                buyPrice = if (isStaffMode) (existing?.buyPrice ?: 0.0) else (buyStr.toDoubleOrNull() ?: 0.0),
                                sellPrice = sellStr.toDoubleOrNull() ?: 0.0,
                                stockQty = qtyStr.toIntOrNull() ?: 0,
                                lowStockThreshold = thresholdStr.toIntOrNull() ?: 5,
                                unit = unit.ifBlank { "পিস" },
                                imeiOrSerial = imei.trim()
                            )
                        )
                    }
                }
            ) { Text("সংরক্ষণ") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("বাতিল") } }
    )
}
