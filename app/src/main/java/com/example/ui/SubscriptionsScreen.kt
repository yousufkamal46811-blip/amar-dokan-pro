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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Delete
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.SubscriptionItem
import com.example.data.SubscriptionStatus
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.util.FormatUtils

@Composable
fun SubscriptionsScreen(
    state: PosUiState,
    onSaveSubscription: (SubscriptionItem) -> Unit,
    onDeleteSubscription: (Long) -> Unit
) {
    val context = LocalContext.current
    var showAddDialog by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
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
                        Column {
                            Text("আসন্ন রিনিউয়াল (৩ দিনের মধ্যে)", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Text("মোট সাবস্ক্রিপশন: ${state.subscriptions.size} টি", style = MaterialTheme.typography.bodySmall)
                        }
                        Text(
                            "${state.metrics.upcomingRenewals} টি",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (state.metrics.upcomingRenewals > 0) AmberAccent else EmeraldPrimary
                        )
                    }
                }
            }

            if (state.subscriptions.isEmpty()) {
                item {
                    EmptyStateCard(
                        icon = Icons.Filled.Autorenew,
                        title = "কোনো সাবস্ক্রিপশন নেই",
                        subtitle = "কাস্টমারের ডিজিটাল প্যাকেজ, রিনিউয়াল তারিখ ও WhatsApp রিমাইন্ডার রাখতে + বাটনে ট্যাপ করুন।"
                    )
                }
            } else {
                items(state.subscriptions, key = { it.id }) { sub ->
                    val badgeColor = when {
                        sub.daysRemaining < 0 -> CrimsonError
                        sub.isExpiringSoon -> AmberAccent
                        else -> CashGreen
                    }
                    val badgeText = when {
                        sub.daysRemaining < 0 -> "মেয়াদ শেষ (${-sub.daysRemaining} দিন আগে)"
                        sub.daysRemaining == 0L -> "আজ শেষ!"
                        else -> "${sub.daysRemaining} দিন বাকি"
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(sub.serviceName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text(
                                        "${sub.customerName}${if (sub.customerPhone.isNotBlank()) " • ${sub.customerPhone}" else ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (sub.accountNote.isNotBlank()) {
                                        Text(
                                            "অ্যাকাউন্ট: ${sub.accountNote}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = badgeColor.copy(alpha = 0.14f)
                                ) {
                                    Text(
                                        badgeText,
                                        color = badgeColor,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("মেয়াদ: ${FormatUtils.formatDate(sub.expiryDateMillis)}", style = MaterialTheme.typography.bodySmall)
                                Text(
                                    if (!state.isStaffMode)
                                        "বিক্রি ${FormatUtils.formatTaka(sub.salePrice)} • লাভ ${FormatUtils.formatTaka(sub.profit)}"
                                    else
                                        "বিক্রি ${FormatUtils.formatTaka(sub.salePrice)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldPrimary
                                )
                            }

                            Spacer(Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FilledTonalButton(
                                        onClick = {
                                            val newExpiry = maxOf(sub.expiryDateMillis, System.currentTimeMillis()) + 30L * 86_400_000L
                                            onSaveSubscription(
                                                sub.copy(
                                                    expiryDateMillis = newExpiry,
                                                    status = SubscriptionStatus.ACTIVE
                                                )
                                            )
                                        }
                                    ) {
                                        Icon(Icons.Filled.Autorenew, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("+৩০ দিন")
                                    }
                                    Button(
                                        onClick = {
                                            val msg = FormatUtils.buildRenewalReminderText(sub, state.settings.shopName)
                                            FormatUtils.openWhatsAppMessage(context, sub.customerPhone, msg)
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("রিমাইন্ডার")
                                    }
                                }
                                if (!state.isStaffMode) {
                                    IconButton(onClick = { onDeleteSubscription(sub.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "মুছুন", tint = CrimsonError, modifier = Modifier.size(18.dp))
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
                .testTag("sub_add_fab")
        ) {
            Icon(Icons.Filled.Add, contentDescription = "নতুন সাবস্ক্রিপশন")
        }
    }

    if (showAddDialog) {
        var service by remember { mutableStateOf("") }
        var custName by remember { mutableStateOf("") }
        var custPhone by remember { mutableStateOf("") }
        var acctNote by remember { mutableStateOf("") }
        var costStr by remember { mutableStateOf("") }
        var saleStr by remember { mutableStateOf("") }
        var daysStr by remember { mutableStateOf("30") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("নতুন সাবস্ক্রিপশন") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(value = service, onValueChange = { service = it }, label = { Text("সার্ভিসের নাম *") }, singleLine = true)
                    OutlinedTextField(value = custName, onValueChange = { custName = it }, label = { Text("ক্রেতার নাম *") }, singleLine = true)
                    OutlinedTextField(value = custPhone, onValueChange = { custPhone = it }, label = { Text("ফোন / WhatsApp") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true)
                    OutlinedTextField(value = acctNote, onValueChange = { acctNote = it }, label = { Text("ইমেইল / অ্যাকাউন্ট নোট") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(value = costStr, onValueChange = { costStr = it }, label = { Text("ক্রয় (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                        OutlinedTextField(value = saleStr, onValueChange = { saleStr = it }, label = { Text("বিক্রি (৳)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, modifier = Modifier.weight(1f))
                    }
                    OutlinedTextField(value = daysStr, onValueChange = { daysStr = it }, label = { Text("মেয়াদ (দিন)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), singleLine = true)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (service.isNotBlank() && custName.isNotBlank()) {
                        val days = (daysStr.toLongOrNull() ?: 30L).coerceAtLeast(1L)
                        val now = System.currentTimeMillis()
                        onSaveSubscription(
                            SubscriptionItem(
                                serviceName = service,
                                customerName = custName,
                                customerPhone = custPhone,
                                accountNote = acctNote,
                                costPrice = costStr.toDoubleOrNull() ?: 0.0,
                                salePrice = saleStr.toDoubleOrNull() ?: 0.0,
                                startDateMillis = now,
                                expiryDateMillis = now + days * 86_400_000L
                            )
                        )
                        showAddDialog = false
                    }
                }) { Text("সংরক্ষণ") }
            },
            dismissButton = { TextButton(onClick = { showAddDialog = false }) { Text("বাতিল") } }
        )
    }
}
