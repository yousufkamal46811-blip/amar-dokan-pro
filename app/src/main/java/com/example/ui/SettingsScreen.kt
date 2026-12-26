package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Backup
import androidx.compose.material.icons.filled.CloudSync
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Store
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.ShopSettings
import com.example.ui.theme.EmeraldPrimary

@Composable
fun SettingsScreen(
    state: PosUiState,
    requiredBluetoothPermissions: Array<String>,
    onSaveSettings: (ShopSettings) -> Unit,
    onRefreshPrinters: () -> Unit,
    onTestPrint: () -> Unit,
    onExportBackup: (android.net.Uri) -> Unit,
    onImportBackup: (android.net.Uri) -> Unit,
    onAttemptCloudSync: () -> Unit,
    onClearSyncQueue: () -> Unit,
    onLockNow: () -> Unit
) {
    val st = state.settings
    var shopName by remember(st.shopName) { mutableStateOf(st.shopName) }
    var shopPhone by remember(st.shopPhone) { mutableStateOf(st.shopPhone) }
    var shopAddress by remember(st.shopAddress) { mutableStateOf(st.shopAddress) }
    var geminiKey by remember(st.geminiApiKey) { mutableStateOf(st.geminiApiKey) }
    var ownerPin by remember(st.ownerPin) { mutableStateOf(st.ownerPin) }
    var lockEnabled by remember(st.appLockEnabled) { mutableStateOf(st.appLockEnabled) }
    var biometricEnabled by remember(st.biometricEnabled) { mutableStateOf(st.biometricEnabled) }
    var staffMode by remember(st.staffMode) { mutableStateOf(st.staffMode) }
    var printerWidth by remember(st.printerWidthMm) { mutableStateOf(st.printerWidthMm) }
    var printerMac by remember(st.printerMac) { mutableStateOf(st.printerMac) }
    var printerName by remember(st.printerName) { mutableStateOf(st.printerName) }
    var syncEnabled by remember(st.syncEnabled) { mutableStateOf(st.syncEnabled) }
    var shopSyncId by remember(st.shopSyncId) { mutableStateOf(st.shopSyncId) }

    val btPermLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.all { it }) onRefreshPrinters()
    }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri -> if (uri != null) onExportBackup(uri) }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri -> if (uri != null) onImportBackup(uri) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Shop Profile
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Store, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("দোকানের তথ্য", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(value = shopName, onValueChange = { shopName = it }, label = { Text("দোকানের নাম") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = shopPhone, onValueChange = { shopPhone = it }, label = { Text("ফোন নম্বর") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone), singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(value = shopAddress, onValueChange = { shopAddress = it }, label = { Text("ঠিকানা") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
        }

        // Optional User-Supplied Gemini API Key
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Key, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Gemini AI কী (ঐচ্ছিক)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "এটি শুধু আপনার ফোনে প্রাইভেটভাবে সংরক্ষিত থাকে। খালি থাকলে ভয়েস AI ও OCR বন্ধ থাকবে।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = geminiKey,
                        onValueChange = { geminiKey = it },
                        label = { Text("Gemini API Key") },
                        visualTransformation = PasswordVisualTransformation(),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_gemini_key_input")
                    )
                }
            }
        }

        // Security & Staff Role
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("নিরাপত্তা ও স্টাফ রোল", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("SALES_MANAGER মোড", fontWeight = FontWeight.SemiBold)
                            Text("ক্রয়মূল্য, MFS হিসাব ও নিট লাভ লুকানো থাকবে", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = staffMode, onCheckedChange = { staffMode = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("অ্যাপ লক (PIN)", fontWeight = FontWeight.SemiBold)
                            Text("অ্যাপ খুলতে ৪-সংখ্যার PIN লাগবে", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(checked = lockEnabled, onCheckedChange = { lockEnabled = it })
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text("বায়োমেট্রিক আনলক", fontWeight = FontWeight.SemiBold)
                        Switch(checked = biometricEnabled, onCheckedChange = { biometricEnabled = it })
                    }
                    OutlinedTextField(
                        value = ownerPin,
                        onValueChange = { if (it.length <= 4 && it.all(Char::isDigit)) ownerPin = it },
                        label = { Text("মালিক PIN (৪ সংখ্যা)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    if (lockEnabled) {
                        OutlinedButton(onClick = onLockNow, modifier = Modifier.fillMaxWidth()) {
                            Text("এখনই লক করুন")
                        }
                    }
                }
            }
        }

        // Bluetooth Thermal Printer
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Print, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("ব্লুটুথ থার্মাল প্রিন্টার (ESC/POS)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(selected = printerWidth == 58, onClick = { printerWidth = 58 }, label = { Text("58mm") })
                        FilterChip(selected = printerWidth == 80, onClick = { printerWidth = 80 }, label = { Text("80mm") })
                    }
                    if (printerName.isNotBlank()) {
                        Text("নির্বাচিত: $printerName ($printerMac)", style = MaterialTheme.typography.bodySmall, color = EmeraldPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                if (requiredBluetoothPermissions.isNotEmpty()) {
                                    btPermLauncher.launch(requiredBluetoothPermissions)
                                } else onRefreshPrinters()
                            },
                            modifier = Modifier.weight(1f)
                        ) { Text("প্রিন্টার খুঁজুন") }
                        OutlinedButton(onClick = onTestPrint, modifier = Modifier.weight(1f)) {
                            Text("টেস্ট প্রিন্ট")
                        }
                    }
                    state.pairedPrinters.forEach { p ->
                        OutlinedButton(
                            onClick = {
                                printerMac = p.address
                                printerName = p.name
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("${p.name} • ${p.address}")
                        }
                    }
                }
            }
        }

        // Guarded Firebase Auth + Firestore Sync Card
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.CloudSync, contentDescription = "ক্লাউড সিঙ্ক", tint = EmeraldPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("Firebase ক্লাউড সিঙ্ক (নিরাপদ গার্ডেড)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "অবস্থা: ${state.cloudSync.status.labelBn}",
                        style = MaterialTheme.typography.labelLarge,
                        color = EmeraldPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        state.cloudSync.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        "অফলাইন কিউতে অপেক্ষমাণ পরিবর্তন: ${state.cloudSync.pendingCount} টি (অ্যাটমিক স্টক ডেল্টা)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("ক্লাউড সিঙ্ক চালু রাখুন", fontWeight = FontWeight.SemiBold)
                            Text(
                                "google-services.json থাকলেই Firestore সিঙ্ক চলবে",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = syncEnabled,
                            onCheckedChange = { syncEnabled = it },
                            modifier = Modifier.testTag("settings_sync_switch")
                        )
                    }
                    OutlinedTextField(
                        value = shopSyncId,
                        onValueChange = { shopSyncId = it },
                        label = { Text("দোকান সিঙ্ক আইডি (ঐচ্ছিক)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_shop_sync_id_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onAttemptCloudSync,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("settings_sync_now_button")
                        ) {
                            Text("এখন সিঙ্ক করুন", maxLines = 1)
                        }
                        if (state.cloudSync.pendingCount > 0) {
                            OutlinedButton(
                                onClick = onClearSyncQueue,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_clear_queue_button")
                            ) {
                                Text("কিউ খালি করুন", maxLines = 1)
                            }
                        }
                    }
                }
            }
        }

        // Save Settings Button
        item {
            Button(
                onClick = {
                    onSaveSettings(
                        ShopSettings(
                            shopName = shopName,
                            shopPhone = shopPhone,
                            shopAddress = shopAddress,
                            geminiApiKey = geminiKey,
                            appLockEnabled = lockEnabled,
                            biometricEnabled = biometricEnabled,
                            ownerPin = ownerPin.ifBlank { "1234" },
                            staffMode = staffMode,
                            printerMac = printerMac,
                            printerName = printerName,
                            printerWidthMm = printerWidth,
                            syncEnabled = syncEnabled,
                            shopSyncId = shopSyncId.trim()
                        )
                    )
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("settings_save_button"),
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Icon(Icons.Filled.Save, contentDescription = null)
                Spacer(Modifier.width(8.dp))
                Text("সব সেটিংস সংরক্ষণ করুন")
            }
        }

        // Local JSON Backup & Restore (SAF)
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("অফলাইন ব্যাকআপ ও রিস্টোর", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { exportLauncher.launch("amar_dokan_backup.json") },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_export_button")
                        ) {
                            Icon(Icons.Filled.Backup, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("ব্যাকআপ")
                        }
                        OutlinedButton(
                            onClick = { importLauncher.launch(arrayOf("application/json", "*/*")) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("backup_import_button")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("রিস্টোর")
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }
}
