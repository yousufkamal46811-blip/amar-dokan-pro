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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MoneyOff
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.Sale
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.BkashPink
import com.example.ui.theme.CashGreen
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldDark
import com.example.ui.theme.EmeraldPrimary
import com.example.ui.theme.NagadOrange
import com.example.ui.theme.TealSecondary
import com.example.util.FormatUtils

@Composable
fun HomeScreen(
    state: PosUiState,
    onOpenScanner: () -> Unit,
    onOpenPos: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenInventory: () -> Unit,
    onOpenLedger: () -> Unit,
    onToggleStaffMode: (Boolean) -> Unit,
    onSaveMfsSummary: (Double, Double, String) -> Unit,
    onSaleClick: (Sale) -> Unit
) {
    val metrics = state.metrics
    val isStaff = state.isStaffMode

    var bkashInput by remember { mutableStateOf("") }
    var nagadInput by remember { mutableStateOf("") }
    var mfsNoteInput by remember { mutableStateOf("") }
    var showMfsEditor by remember { mutableStateOf(false) }

    LaunchedEffect(state.mfsSummary.updatedAt, state.mfsSummary.dateKey) {
        bkashInput = if (state.mfsSummary.bkashTotal > 0) FormatUtils.formatNumber(state.mfsSummary.bkashTotal) else ""
        nagadInput = if (state.mfsSummary.nagadTotal > 0) FormatUtils.formatNumber(state.mfsSummary.nagadTotal) else ""
        mfsNoteInput = state.mfsSummary.note
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Hero Header Card
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .background(
                        Brush.linearGradient(
                            colors = listOf(EmeraldPrimary, EmeraldDark, Color(0xFF064E3B))
                        )
                    )
                    .padding(18.dp)
            ) {
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.settings.shopName,
                                style = MaterialTheme.typography.headlineMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (isStaff) "SALES_MANAGER ভিউ • ক্রয়মূল্য, MFS ও লাভ লুকানো" else "OWNER ড্যাশবোর্ড • অফলাইন রেডি",
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                        Surface(
                            onClick = { onToggleStaffMode(!isStaff) },
                            shape = RoundedCornerShape(50),
                            color = if (isStaff) AmberAccent else Color.White.copy(alpha = 0.2f),
                            modifier = Modifier.testTag("role_switch_chip")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isStaff) Icons.Filled.Badge else Icons.Filled.Shield,
                                    contentDescription = "রোল পরিবর্তন",
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (isStaff) "SALES_MANAGER" else "OWNER",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(Modifier.height(16.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Column {
                            Text(
                                text = "আজকের বিক্রি",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White.copy(alpha = 0.8f)
                            )
                            Text(
                                text = FormatUtils.formatTaka(metrics.todaySales),
                                style = MaterialTheme.typography.displayMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        if (!isStaff) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.16f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalAlignment = Alignment.End
                                ) {
                                    Text(
                                        "আজকের লাভ",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFFFDE68A)
                                    )
                                    Text(
                                        FormatUtils.formatTaka(metrics.todayProfit),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Action Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                QuickActionTile(
                    title = "QR স্ক্যান",
                    icon = Icons.Filled.QrCodeScanner,
                    containerColor = EmeraldPrimary,
                    contentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_scan"),
                    onClick = onOpenScanner
                )
                QuickActionTile(
                    title = "নতুন বিক্রি",
                    icon = Icons.Filled.PointOfSale,
                    containerColor = TealSecondary,
                    contentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_pos"),
                    onClick = onOpenPos
                )
                QuickActionTile(
                    title = "AI এন্ট্রি",
                    icon = Icons.Filled.AutoAwesome,
                    containerColor = AmberAccent,
                    contentColor = Color.White,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_ai"),
                    onClick = onOpenAi
                )
                QuickActionTile(
                    title = "রিনিউয়াল",
                    icon = Icons.Filled.Autorenew,
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_quick_sub"),
                    onClick = onOpenSubscriptions
                )
            }
        }

        // 2x2 Key Metrics Grid (total 6 metrics covered with hero)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = "মোট বাকি",
                        value = FormatUtils.formatTaka(metrics.totalDue),
                        icon = Icons.Filled.AccountBalanceWallet,
                        accentColor = CrimsonError,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenLedger() }
                    )
                    MetricCard(
                        title = "আজকের খরচ",
                        value = FormatUtils.formatTaka(metrics.todayExpense),
                        icon = Icons.Filled.MoneyOff,
                        accentColor = NagadOrange,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenLedger() }
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    MetricCard(
                        title = "আসন্ন রিনিউয়াল",
                        value = "${metrics.upcomingRenewals} টি",
                        icon = Icons.Filled.Autorenew,
                        accentColor = TealSecondary,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenSubscriptions() }
                    )
                    MetricCard(
                        title = "কম স্টক অ্যালার্ট",
                        value = "${metrics.lowStockCount} টি",
                        icon = Icons.Filled.WarningAmber,
                        accentColor = AmberAccent,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onOpenInventory() }
                    )
                }
            }
        }

        // Optional Simplified End-of-Day MFS Summary (OWNER only — hidden for SALES_MANAGER, NO float lock!)
        if (!isStaff) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "দিনশেষে MFS হিসাব (বিকাশ/নগদ • ঐচ্ছিক)",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "বিকাশ ${FormatUtils.formatTaka(state.mfsSummary.bkashTotal)}  •  নগদ ${FormatUtils.formatTaka(state.mfsSummary.nagadTotal)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            FilledTonalButton(
                                onClick = { showMfsEditor = !showMfsEditor },
                                modifier = Modifier.testTag("toggle_mfs_editor_button")
                            ) {
                                Text(if (showMfsEditor) "বন্ধ" else "লিখুন")
                            }
                        }

                        if (state.mfsSummary.note.isNotBlank() && !showMfsEditor) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "নোট: ${state.mfsSummary.note}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (showMfsEditor) {
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedTextField(
                                    value = bkashInput,
                                    onValueChange = { bkashInput = it },
                                    label = { Text("বিকাশ (৳)", color = BkashPink) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mfs_bkash_input")
                                )
                                OutlinedTextField(
                                    value = nagadInput,
                                    onValueChange = { nagadInput = it },
                                    label = { Text("নগদ (৳)", color = NagadOrange) },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("mfs_nagad_input")
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(
                                value = mfsNoteInput,
                                onValueChange = { mfsNoteInput = it },
                                label = { Text("দিনশেষের সংক্ষিপ্ত নোট (ঐচ্ছিক)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mfs_note_input")
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    onSaveMfsSummary(
                                        bkashInput.toDoubleOrNull() ?: 0.0,
                                        nagadInput.toDoubleOrNull() ?: 0.0,
                                        mfsNoteInput
                                    )
                                    showMfsEditor = false
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("mfs_save_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("MFS সারাংশ সংরক্ষণ করুন")
                            }
                        }
                    }
                }
            }
        }

        // Near-expiry Products Alert Strip
        if (metrics.expiringProductsCount > 0) {
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenInventory() },
                    colors = CardDefaults.cardColors(containerColor = CrimsonError.copy(alpha = 0.1f))
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.WarningAmber,
                            contentDescription = "মেয়াদ সতর্কতা",
                            tint = CrimsonError,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            "${metrics.expiringProductsCount}টি পণ্যের মেয়াদ শেষ বা আসন্ন! স্টকে গিয়ে দেখুন",
                            style = MaterialTheme.typography.titleSmall,
                            color = CrimsonError,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Low Stock Alert Strip
        if (metrics.lowStockProducts.isNotEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.Filled.Inventory2,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "কম স্টক সতর্কতা (${metrics.lowStockCount}টি পণ্য)",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        metrics.lowStockProducts.take(3).forEach { p ->
                            Text(
                                "• ${p.name} — বাকি ${p.stockQty} ${p.unit}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                    }
                }
            }
        }

        // Recent Sales Section
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("সাম্প্রতিক বিক্রি", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    "${metrics.recentSales.size} টি চালান",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (metrics.recentSales.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.ReceiptLong,
                    title = "আজ এখনো কোনো বিক্রি হয়নি",
                    subtitle = "উপরে 'QR স্ক্যান' বা 'নতুন বিক্রি' বাটনে ট্যাপ করে প্রথম চালান তৈরি করুন।"
                )
            }
        } else {
            items(metrics.recentSales, key = { it.id }) { sale ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSaleClick(sale) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                sale.customerName,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold
                            )
                            val paymentLabel = if (sale.secondaryPaymentMethod != null && sale.secondaryPaidAmount > 0) {
                                "${sale.paymentMethod.labelBn} + ${sale.secondaryPaymentMethod.labelBn}"
                            } else {
                                sale.paymentMethod.labelBn
                            }
                            Text(
                                "${sale.invoiceNo} • $paymentLabel • ${FormatUtils.formatDateTime(sale.createdAt)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                FormatUtils.formatTaka(sale.total),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = CashGreen
                            )
                            if (!isStaff) {
                                Text(
                                    "লাভ ${FormatUtils.formatTaka(sale.profit)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            } else if (sale.dueAmount > 0) {
                                Text(
                                    "বাকি ${FormatUtils.formatTaka(sale.dueAmount)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = CrimsonError
                                )
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun QuickActionTile(
    title: String,
    icon: ImageVector,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        modifier = modifier.height(78.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = title, tint = contentColor, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(4.dp))
            Text(
                title,
                style = MaterialTheme.typography.labelSmall,
                color = contentColor,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun MetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = accentColor, modifier = Modifier.size(18.dp))
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    title,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.height(10.dp))
            Text(
                value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp)
            )
            Spacer(Modifier.height(8.dp))
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
