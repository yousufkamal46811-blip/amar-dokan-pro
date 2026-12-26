package com.example.ui

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AiParsedEntry
import com.example.data.OcrLineItem
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.EmeraldPrimary
import com.example.util.FormatUtils

@Composable
fun AiEntryScreen(
    state: PosUiState,
    onAnalyzeStatement: (String) -> Unit,
    onCommitEntry: (AiParsedEntry) -> Unit,
    onClearPreview: () -> Unit,
    onRunMemoOcr: (ByteArray, String) -> Unit,
    onUpdateOcrItem: (Int, OcrLineItem) -> Unit,
    onSaveOcrItems: () -> Unit,
    onClearOcrItems: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    var statement by remember { mutableStateOf("") }
    val hasKey = state.settings.geminiApiKey.isNotBlank()

    // Android built-in Bangla Voice Input (no RECORD_AUDIO runtime permission needed via Intent)
    val speechLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                statement = spoken
            }
        }
    }

    // Zero-permission Android Photo Picker for wholesale memo OCR
    val photoPickerLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            runCatching {
                val mime = context.contentResolver.getType(uri) ?: "image/jpeg"
                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                if (bytes != null) onRunMemoOcr(bytes, mime)
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        if (!hasKey) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Key, contentDescription = null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
                            Spacer(Modifier.width(8.dp))
                            Text(
                                "সেটিংস থেকে আপনার Gemini API Key সেট করুন",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiaryContainer
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "ভয়েস হিসাব ও মেমোর ছবি স্ক্যান করতে আপনার ব্যক্তিগত Gemini API Key সেটিংসে সংরক্ষণ করুন।",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                        Spacer(Modifier.height(10.dp))
                        Button(onClick = onOpenSettings, modifier = Modifier.testTag("ai_go_settings_btn")) {
                            Text("সেটিংসে যান")
                        }
                    }
                }
            }
        }

        // Section 1: Voice / Text Entry
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = AmberAccent)
                        Spacer(Modifier.width(8.dp))
                        Text("AI বাংলা ভয়েস ও টেক্সট এন্ট্রি", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "উদাহরণ: \"রহিমের নামে ৫০০ টাকা বাকি লেখো\" বা \"২টা চার্জার ৭০০ টাকা ক্যাশ বিক্রি\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = statement,
                        onValueChange = { statement = it },
                        label = { Text("হিসাব লিখুন বা মাইকে বলুন") },
                        minLines = 2,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_statement_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilledTonalButton(
                            onClick = {
                                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, "bn-BD")
                                    putExtra(RecognizerIntent.EXTRA_PROMPT, "বাংলায় হিসাবটি বলুন...")
                                }
                                runCatching { speechLauncher.launch(intent) }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ai_voice_button")
                        ) {
                            Icon(Icons.Filled.Mic, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("মাইক")
                        }
                        Button(
                            onClick = { onAnalyzeStatement(statement) },
                            enabled = !state.aiLoading && statement.isNotBlank(),
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("ai_analyze_button"),
                            colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                        ) {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("বিশ্লেষণ করুন")
                        }
                    }
                }
            }
        }

        if (state.aiLoading) {
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.5.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Gemini AI বিশ্লেষণ করছে...")
                }
            }
        }

        state.aiError?.let { err ->
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)) {
                    Text(
                        err,
                        color = CrimsonError,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            }
        }

        // Structured Preview before Saving
        state.aiParsedEntry?.let { entry ->
            item {
                val typeBn = when (entry.entryType) {
                    "SALE" -> "বিক্রি (Sale)"
                    "DUE_ADD" -> "নতুন বাকি"
                    "COLLECTION" -> "বাকি আদায়"
                    "EXPENSE" -> "খরচ"
                    else -> "অজানা"
                }
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("প্রিভিউ — নিশ্চিত করে সংরক্ষণ করুন", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text("ধরন: $typeBn")
                        if (entry.customerOrTitle.isNotBlank()) Text("নাম / শিরোনাম: ${entry.customerOrTitle}")
                        if (entry.itemName.isNotBlank()) Text("পণ্য: ${entry.itemName} (×${entry.qty})")
                        Text("টাকা: ${FormatUtils.formatTaka(entry.amount)} • ${entry.paymentMethod.labelBn}", fontWeight = FontWeight.Bold)
                        Text("ক্যাটাগরি: ${entry.category}")
                        Spacer(Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedButton(onClick = onClearPreview, modifier = Modifier.weight(1f)) {
                                Text("বাতিল")
                            }
                            Button(
                                onClick = {
                                    onCommitEntry(entry)
                                    statement = ""
                                },
                                modifier = Modifier
                                    .weight(1.4f)
                                    .testTag("ai_commit_button"),
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                            ) {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("সংরক্ষণ করুন")
                            }
                        }
                    }
                }
            }
        }

        // Section 2: Wholesale Memo Photo OCR (gemini-2.5-flash)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null, tint = EmeraldPrimary)
                        Spacer(Modifier.width(8.dp))
                        Text("পাইকারি মেমো ফটো OCR", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    }
                    Text(
                        "হাতে লেখা বা প্রিন্ট করা চালানের ছবি দিন — Gemini AI পণ্যগুলো বের করে দেবে, সম্পাদনা করে স্টকে তুলুন।",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            photoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ai_pick_memo_button"),
                        colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                    ) {
                        Icon(Icons.Filled.DocumentScanner, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("মেমোর ছবি নির্বাচন করুন")
                    }
                }
            }
        }

        if (state.ocrItems.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("শনাক্ত করা পণ্য (${state.ocrItems.size})", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                    TextButton(onClick = onClearOcrItems) { Text("মুছে ফেলুন", color = CrimsonError) }
                }
            }
            itemsIndexed(state.ocrItems) { idx, item ->
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(
                                checked = item.selected,
                                onCheckedChange = { onUpdateOcrItem(idx, item.copy(selected = it)) }
                            )
                            OutlinedTextField(
                                value = item.name,
                                onValueChange = { onUpdateOcrItem(idx, item.copy(name = it)) },
                                label = { Text("পণ্যের নাম") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = item.qty.toString(),
                                onValueChange = { onUpdateOcrItem(idx, item.copy(qty = it.toIntOrNull() ?: 1)) },
                                label = { Text("সংখ্যা") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = FormatUtils.formatNumber(item.buyPrice),
                                onValueChange = { onUpdateOcrItem(idx, item.copy(buyPrice = it.toDoubleOrNull() ?: 0.0)) },
                                label = { Text("ক্রয়") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = FormatUtils.formatNumber(item.sellPrice),
                                onValueChange = { onUpdateOcrItem(idx, item.copy(sellPrice = it.toDoubleOrNull() ?: 0.0)) },
                                label = { Text("বিক্রি") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
            item {
                Button(
                    onClick = onSaveOcrItems,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("ai_save_ocr_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Filled.Save, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("নির্বাচিত পণ্য স্টকে যোগ করুন")
                }
            }
        }
    }
}
