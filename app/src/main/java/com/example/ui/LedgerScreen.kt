package com.example.ui

import androidx.compose.foundation.background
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.Customer
import com.example.data.PaymentMethod
import com.example.data.Supplier
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.util.FormatUtils

@Composable
fun LedgerScreen(
    state: PosUiState,
    onSaveCustomer: (Customer) -> Unit,
    onRecordDueTx: (customerId: Long, type: String, amount: Double, method: PaymentMethod, note: String) -> Unit,
    onDeleteCustomer: (Long) -> Unit,
    onSaveSupplier: (Supplier) -> Unit,
    onAdjustSupplierPayable: (Long, Double) -> Unit,
    onDeleteSupplier: (Long) -> Unit,
    onAddExpense: (title: String, category: String, amount: Double, note: String) -> Unit,
    onDeleteExpense: (Long) -> Unit
) {
    val context = LocalContext.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showAddCustomer by remember { mutableStateOf(false) }
    var showAddSupplier by remember { mutableStateOf(false) }
    var showAddExpense by remember { mutableStateOf(false) }
    var dueActionCustomer by remember { mutableStateOf<Pair<Customer, String>?>(null) }
    var supplierPayTarget by remember { mutableStateOf<Supplier?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = selectedTab) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("বাকি খাতা") },
                    modifier = Modifier.testTag("ledger_tab_customers")
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("সাপ্লায়ার") },
                    modifier = Modifier.testTag("ledger_tab_suppliers")
                )
                Tab(
                    selected = selectedTab == 2,
                    onClick = { selectedTab = 2 },
                    text = { Text("খরচ") },
                    modifier = Modifier.testTag("ledger_tab_expenses")
                )
            }

            when (selectedTab) {
                0 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("মোট বকেয়া পাওনা", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                                    Text(
                                        FormatUtils.formatTaka(state.metrics.totalDue),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = CrimsonError
                                    )
                                }
                            }
                        }

                        if (state.customers.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.AccountBalanceWallet,
                                    title = "কোনো ক্রেতা নেই",
                                    subtitle = "বাকি হিসাব ও আদায় ট্র্যাক করতে + বাটনে ট্যাপ করে ক্রেতা যোগ করুন।"
                                )
                            }
                        } else {
                            items(state.customers, key = { it.id }) { c ->
                                Card(
                                    modifier = Modifier.fillMaxWidth(),
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(c.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                if (c.phone.isNotBlank()) {
                                                    Text(c.phone, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                                }
                                            }
                                            Text(
                                                FormatUtils.formatTaka(c.totalDue),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (c.totalDue > 0) CrimsonError else CashGreen
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                FilledTonalButton(onClick = { dueActionCustomer = c to "DUE_ADD" }) {
                                                    Text("বাকি +")
                                                }
                                                Button(
                                                    onClick = { dueActionCustomer = c to "COLLECTION" },
                                                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                                ) {
                                                    Text("আদায়")
                                                }
                                            }
                                            Row {
                                                IconButton(onClick = { FormatUtils.openDialer(context, c.phone) }) {
                                                    Icon(Icons.Filled.Call, contentDescription = "কল করুন", tint = EmeraldPrimary, modifier = Modifier.size(20.dp))
                                                }
                                                IconButton(onClick = {
                                                    val msg = FormatUtils.buildDueReminderText(c.name, c.totalDue, state.settings.shopName)
                                                    FormatUtils.openWhatsAppMessage(context, c.phone, msg)
                                                }) {
                                                    Icon(Icons.Filled.Share, contentDescription = "WhatsApp তাগাদা", tint = CashGreen, modifier = Modifier.size(20.dp))
                                                }
                                                if (!state.isStaffMode) {
                                                    IconButton(onClick = { onDeleteCustomer(c.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "মুছুন", tint = CrimsonError, modifier = Modifier.size(18.dp))
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        if (state.dueTransactions.isNotEmpty()) {
                            item {
                                Spacer(Modifier.height(6.dp))
                                Text("সাম্প্রতিক লেনদেন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            }
                            items(state.dueTransactions.take(15), key = { it.id }) { tx ->
                                val isCol = tx.type == "COLLECTION"
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                tx.customerName.ifBlank { "ক্রেতা" },
                                                style = MaterialTheme.typography.bodyMedium,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                "${if (isCol) "আদায়" else "বাকি"} • ${FormatUtils.formatDateTime(tx.createdAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Text(
                                            "${if (isCol) "-" else "+"}${FormatUtils.formatTaka(tx.amount)}",
                                            color = if (isCol) CashGreen else CrimsonError,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("সাপ্লায়ার দেনা", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSecondaryContainer)
                                    Text(
                                        FormatUtils.formatTaka(state.metrics.totalSupplierPayable),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                }
                            }
                        }
                        if (state.suppliers.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.LocalShipping,
                                    title = "কোনো সাপ্লায়ার নেই",
                                    subtitle = "পাইকারি দেনা ও পরিশোধের হিসাব রাখতে + বাটনে ট্যাপ করুন।"
                                )
                            }
                        } else {
                            items(state.suppliers, key = { it.id }) { s ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(s.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                                Text(
                                                    listOf(s.company, s.phone).filter { it.isNotBlank() }.joinToString(" • "),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                            Text(
                                                FormatUtils.formatTaka(s.totalPayable),
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (s.totalPayable > 0) CrimsonError else CashGreen
                                            )
                                        }
                                        Spacer(Modifier.height(8.dp))
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Button(
                                                onClick = { supplierPayTarget = s },
                                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                            ) {
                                                Text("দেনা / পরিশোধ")
                                            }
                                            Row {
                                                IconButton(onClick = { FormatUtils.openDialer(context, s.phone) }) {
                                                    Icon(Icons.Filled.Call, contentDescription = "কল করুন", tint = EmeraldPrimary)
                                                }
                                                if (!state.isStaffMode) {
                                                    IconButton(onClick = { onDeleteSupplier(s.id) }) {
                                                        Icon(Icons.Filled.Delete, contentDescription = "মুছুন", tint = CrimsonError)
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

                2 -> {
                    LazyColumn(
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 92.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        item {
                            Card(
                                modifier = Modifier.fillMaxWidth(),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text("আজকের মোট খরচ", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onTertiaryContainer)
                                    Text(
                                        FormatUtils.formatTaka(state.metrics.todayExpense),
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer
                                    )
                                }
                            }
                        }
                        if (state.expenses.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    icon = Icons.Filled.MoneyOff,
                                    title = "কোনো খরচ নথিভুক্ত নেই",
                                    subtitle = "ভাড়া, বিদ্যুৎ, চা-নাস্তা বা অন্যান্য খরচ যোগ করতে + বাটনে ট্যাপ করুন।"
                                )
                            }
                        } else {
                            items(state.expenses, key = { it.id }) { e ->
                                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(e.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                "${e.category} • ${FormatUtils.formatDateTime(e.createdAt)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                FormatUtils.formatTaka(e.amount),
                                                style = MaterialTheme.typography.titleMedium,
                                                color = CrimsonError,
                                                fontWeight = FontWeight.Bold
                                            )
                                            if (!state.isStaffMode) {
                                                IconButton(onClick = { onDeleteExpense(e.id) }) {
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
        }

        FloatingActionButton(
            onClick = {
                when (selectedTab) {
                    0 -> showAddCustomer = true
                    1 -> showAddSupplier = true
                    else -> showAddExpense = true
                }
            },
            containerColor = EmeraldPrimary,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(18.dp)
                .testTag("ledger_add_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "যোগ করুন")
        }
    }

    if (showAddCustomer) {
        var name by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var dueStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddCustomer = false },
            title = { Text("নতুন ক্রেতা যোগ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("ফোন নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = dueStr, onValueChange = { dueStr = it }, label = { Text("পূর্বের বাকি (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveCustomer(Customer(name = name, phone = phone, totalDue = dueStr.toDoubleOrNull() ?: 0.0))
                        showAddCustomer = false
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAddCustomer = false }) { Text("বাতিল") } }
        )
    }

    dueActionCustomer?.let { (customer, type) ->
        var amtStr by remember { mutableStateOf("") }
        var note by remember { mutableStateOf("") }
        val isCol = type == "COLLECTION"
        AlertDialog(
            onDismissRequest = { dueActionCustomer = null },
            title = { Text("${customer.name} — ${if (isCol) "বাকি আদায়" else "নতুন বাকি"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("বর্তমান বাকি: ${FormatUtils.formatTaka(customer.totalDue)}")
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("টাকার পরিমাণ (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                    OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("নোট (ঐচ্ছিক)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (amt > 0) {
                        onRecordDueTx(customer.id, type, amt, PaymentMethod.CASH, note)
                        dueActionCustomer = null
                    }
                }) { Text("নিশ্চিত করুন") }
            },
            dismissButton = { TextButton(onClick = { dueActionCustomer = null }) { Text("বাতিল") } }
        )
    }

    if (showAddSupplier) {
        var name by remember { mutableStateOf("") }
        var company by remember { mutableStateOf("") }
        var phone by remember { mutableStateOf("") }
        var payableStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSupplier = false },
            title = { Text("নতুন সাপ্লায়ার") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("নাম *") }, singleLine = true)
                    OutlinedTextField(value = company, onValueChange = { company = it }, label = { Text("প্রতিষ্ঠান") }, singleLine = true)
                    OutlinedTextField(value = phone, onValueChange = { phone = it }, label = { Text("ফোন") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = payableStr, onValueChange = { payableStr = it }, label = { Text("বর্তমান দেনা (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (name.isNotBlank()) {
                        onSaveSupplier(Supplier(name = name, company = company, phone = phone, totalPayable = payableStr.toDoubleOrNull() ?: 0.0))
                        showAddSupplier = false
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAddSupplier = false }) { Text("বাতিল") } }
        )
    }

    supplierPayTarget?.let { sup ->
        var amtStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { supplierPayTarget = null },
            title = { Text("${sup.name} — দেনা/পরিশোধ") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("বর্তমান দেনা: ${FormatUtils.formatTaka(sup.totalPayable)}")
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("টাকার পরিমাণ (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onAdjustSupplierPayable(sup.id, amt)
                            supplierPayTarget = null
                        }
                    }) { Text("দেনা +") }
                    Button(onClick = {
                        val amt = amtStr.toDoubleOrNull() ?: 0.0
                        if (amt > 0) {
                            onAdjustSupplierPayable(sup.id, -amt)
                            supplierPayTarget = null
                        }
                    }) { Text("পরিশোধ -") }
                }
            },
            dismissButton = { TextButton(onClick = { supplierPayTarget = null }) { Text("বাতিল") } }
        )
    }

    if (showAddExpense) {
        var title by remember { mutableStateOf("") }
        var category by remember { mutableStateOf("দোকান খরচ") }
        var amtStr by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddExpense = false },
            title = { Text("নতুন খরচ যোগ করুন") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("খরচের বিবরণ *") }, singleLine = true)
                    OutlinedTextField(value = category, onValueChange = { category = it }, label = { Text("ক্যাটাগরি (ভাড়া/বিদ্যুৎ/চা)") }, singleLine = true)
                    OutlinedTextField(value = amtStr, onValueChange = { amtStr = it }, label = { Text("পরিমাণ (৳) *") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    val amt = amtStr.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amt > 0) {
                        onAddExpense(title, category.ifBlank { "দোকান খরচ" }, amt, "")
                        showAddExpense = false
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAddExpense = false }) { Text("বাতিল") } }
        )
    }
}
