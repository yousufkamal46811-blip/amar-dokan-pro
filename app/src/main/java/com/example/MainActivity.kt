package com.example

import android.os.Bundle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.PointOfSale
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.Menu
import androidx.compose.material.icons.outlined.PointOfSale
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.Sale
import com.example.data.ScannerMode
import com.example.ui.AiEntryScreen
import com.example.ui.AppLockScreen
import com.example.ui.HomeScreen
import com.example.ui.InventoryScreen
import com.example.ui.LedgerScreen
import com.example.ui.PosScreen
import com.example.ui.PosViewModel
import com.example.ui.SaleReceiptDialog
import com.example.ui.ScannerScreen
import com.example.ui.SettingsScreen
import com.example.ui.SubscriptionsScreen
import com.example.ui.theme.AmarDokanProTheme
import com.example.ui.theme.AmberAccent
import com.example.ui.theme.EmeraldPrimary
import com.example.util.FormatUtils
import com.example.util.PdfMemoGenerator

enum class AppRoute(val titleBn: String) {
    HOME("হোম"),
    POS("বিক্রি"),
    STOCK("স্টক"),
    LEDGER("খাতা"),
    MORE("আরো"),
    SCANNER("স্ক্যানার"),
    SUBSCRIPTIONS("সাবস্ক্রিপশন ও রিনিউয়াল"),
    AI_ENTRY("Gemini AI এন্ট্রি ও OCR"),
    SETTINGS("সেটিংস")
}

class MainActivity : FragmentActivity() {
    private val viewModel: PosViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AmarDokanProTheme {
                AmarDokanApp(viewModel = viewModel)
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AmarDokanApp(viewModel: PosViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var currentRoute by remember { mutableStateOf(AppRoute.HOME) }
    var inspectedSale by remember { mutableStateOf<Sale?>(null) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        val msg = state.statusMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    if (state.isLocked) {
        AppLockScreen(
            expectedPin = state.settings.ownerPin,
            biometricEnabled = state.settings.biometricEnabled,
            shopName = state.settings.shopName,
            onUnlocked = { viewModel.unlockApp() }
        )
        return
    }

    if (currentRoute == AppRoute.SCANNER) {
        BackHandler { currentRoute = AppRoute.POS }
        ScannerScreen(
            scannerState = state.scanner,
            cartItemCount = state.cartItemCount,
            onBack = { currentRoute = AppRoute.HOME },
            onGoToCart = { currentRoute = AppRoute.POS },
            onModeChange = { viewModel.setScannerMode(it) },
            onQtyModeChange = { viewModel.setScannerQtyMode(it) },
            onBulkQtyChange = { viewModel.setScannerBulkQty(it) },
            onToggleSound = { viewModel.toggleScannerSound() },
            onToggleHaptic = { viewModel.toggleScannerHaptic() },
            onResetCount = { viewModel.resetScanCount() },
            onCodeScanned = { code, feedback -> viewModel.onBarcodeScanned(code, feedback) },
            onDismissUnknown = { viewModel.dismissPendingUnknownCode() },
            onQuickSaveProduct = { product ->
                viewModel.saveProduct(product) { saved ->
                    if (state.scanner.mode == ScannerMode.SALE) {
                        viewModel.addToCart(saved, state.scanner.activeMultiplier)
                    }
                }
            }
        )
        return
    }

    // Back handler for secondary screens
    if (currentRoute != AppRoute.HOME) {
        BackHandler {
            currentRoute = when (currentRoute) {
                AppRoute.SUBSCRIPTIONS, AppRoute.AI_ENTRY, AppRoute.SETTINGS -> AppRoute.MORE
                else -> AppRoute.HOME
            }
        }
    }

    val navItems = listOf(
        Triple(AppRoute.HOME, Icons.Filled.Dashboard, Icons.Outlined.Dashboard),
        Triple(AppRoute.POS, Icons.Filled.PointOfSale, Icons.Outlined.PointOfSale),
        Triple(AppRoute.STOCK, Icons.Filled.Inventory2, Icons.Outlined.Inventory2),
        Triple(AppRoute.LEDGER, Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet),
        Triple(AppRoute.MORE, Icons.Filled.Menu, Icons.Outlined.Menu)
    )

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (currentRoute != AppRoute.HOME) {
                TopAppBar(
                    title = {
                        Text(currentRoute.titleBn, fontWeight = FontWeight.Bold)
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    actions = {
                        IconButton(
                            onClick = {
                                viewModel.setScannerMode(
                                    if (currentRoute == AppRoute.STOCK) ScannerMode.ADD_STOCK else ScannerMode.SALE
                                )
                                currentRoute = AppRoute.SCANNER
                            },
                            modifier = Modifier.testTag("topbar_scan_button")
                        ) {
                            Icon(
                                Icons.Filled.QrCodeScanner,
                                contentDescription = "স্ক্যানার খুলুন",
                                tint = EmeraldPrimary
                            )
                        }
                    }
                )
            }
        },
        bottomBar = {
            NavigationBar {
                navItems.forEach { (route, selectedIcon, unselectedIcon) ->
                    val selected = currentRoute == route ||
                        (route == AppRoute.MORE && currentRoute in listOf(
                            AppRoute.SUBSCRIPTIONS,
                            AppRoute.AI_ENTRY,
                            AppRoute.SETTINGS
                        ))
                    NavigationBarItem(
                        selected = selected,
                        onClick = { currentRoute = route },
                        icon = {
                            Icon(
                                if (selected) selectedIcon else unselectedIcon,
                                contentDescription = route.titleBn
                            )
                        },
                        label = { Text(route.titleBn) },
                        modifier = Modifier.testTag("nav_${route.name.lowercase()}")
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (currentRoute) {
                AppRoute.HOME -> HomeScreen(
                    state = state,
                    onOpenScanner = {
                        viewModel.setScannerMode(ScannerMode.SALE)
                        currentRoute = AppRoute.SCANNER
                    },
                    onOpenPos = { currentRoute = AppRoute.POS },
                    onOpenAi = { currentRoute = AppRoute.AI_ENTRY },
                    onOpenSubscriptions = { currentRoute = AppRoute.SUBSCRIPTIONS },
                    onOpenInventory = { currentRoute = AppRoute.STOCK },
                    onOpenLedger = { currentRoute = AppRoute.LEDGER },
                    onToggleStaffMode = { viewModel.toggleStaffMode(it) },
                    onSaveMfsSummary = { b, n, note -> viewModel.saveMfsSummary(b, n, note) },
                    onSaleClick = { inspectedSale = it }
                )

                AppRoute.POS -> PosScreen(
                    state = state,
                    onOpenScanner = {
                        viewModel.setScannerMode(ScannerMode.SALE)
                        currentRoute = AppRoute.SCANNER
                    },
                    onAddToCart = { viewModel.addToCart(it, 1) },
                    onUpdateCartQty = { id, q -> viewModel.updateCartQty(id, q) },
                    onRemoveCartItem = { viewModel.removeCartItem(it) },
                    onClearCart = { viewModel.clearCart() },
                    onSelectCustomer = { viewModel.selectCartCustomer(it) },
                    onCompleteSale = { disc, paid, method, secMethod, secPaid, note ->
                        viewModel.completeSale(disc, paid, method, secMethod, secPaid, note)
                    },
                    onPrintSale = { viewModel.printSale(it) },
                    onDismissLastSale = { viewModel.dismissLastSaleDialog() },
                    onQuickAddProduct = { viewModel.saveProduct(it) }
                )

                AppRoute.STOCK -> InventoryScreen(
                    state = state,
                    onSaveProduct = { viewModel.saveProduct(it) },
                    onAdjustStock = { id, delta -> viewModel.adjustStock(id, delta) },
                    onDeleteProduct = { viewModel.deleteProduct(it) },
                    onOpenStockScanner = {
                        viewModel.setScannerMode(ScannerMode.ADD_STOCK)
                        currentRoute = AppRoute.SCANNER
                    }
                )

                AppRoute.LEDGER -> LedgerScreen(
                    state = state,
                    onSaveCustomer = { viewModel.saveCustomer(it) },
                    onRecordDueTx = { id, type, amt, method, note ->
                        viewModel.recordDueTransaction(id, type, amt, method, note)
                    },
                    onDeleteCustomer = { viewModel.deleteCustomer(it) },
                    onSaveSupplier = { viewModel.saveSupplier(it) },
                    onAdjustSupplierPayable = { id, delta -> viewModel.adjustSupplierPayable(id, delta) },
                    onDeleteSupplier = { viewModel.deleteSupplier(it) },
                    onAddExpense = { t, c, a, n -> viewModel.addExpense(t, c, a, n) },
                    onDeleteExpense = { viewModel.deleteExpense(it) }
                )

                AppRoute.MORE -> MoreHubScreen(
                    onOpenScanner = {
                        viewModel.setScannerMode(ScannerMode.SALE)
                        currentRoute = AppRoute.SCANNER
                    },
                    onOpenSubscriptions = { currentRoute = AppRoute.SUBSCRIPTIONS },
                    onOpenAi = { currentRoute = AppRoute.AI_ENTRY },
                    onOpenSettings = { currentRoute = AppRoute.SETTINGS },
                    upcomingRenewals = state.metrics.upcomingRenewals
                )

                AppRoute.SUBSCRIPTIONS -> SubscriptionsScreen(
                    state = state,
                    onSaveSubscription = { viewModel.saveSubscription(it) },
                    onDeleteSubscription = { viewModel.deleteSubscription(it) }
                )

                AppRoute.AI_ENTRY -> AiEntryScreen(
                    state = state,
                    onAnalyzeStatement = { viewModel.analyzeBanglaStatement(it) },
                    onCommitEntry = { viewModel.commitAiParsedEntry(it) },
                    onClearPreview = { viewModel.clearAiPreview() },
                    onRunMemoOcr = { bytes, mime -> viewModel.runMemoOcr(bytes, mime) },
                    onUpdateOcrItem = { idx, item -> viewModel.updateOcrItem(idx, item) },
                    onSaveOcrItems = { viewModel.saveSelectedOcrItems() },
                    onClearOcrItems = { viewModel.clearOcrItems() },
                    onOpenSettings = { currentRoute = AppRoute.SETTINGS }
                )

                AppRoute.SETTINGS -> SettingsScreen(
                    state = state,
                    requiredBluetoothPermissions = viewModel.printerManager.requiredPermissions(),
                    onSaveSettings = { viewModel.saveSettings(it) },
                    onRefreshPrinters = { viewModel.refreshPairedPrinters() },
                    onTestPrint = { viewModel.testPrint() },
                    onExportBackup = { viewModel.exportBackup(it) },
                    onImportBackup = { viewModel.importBackup(it) },
                    onAttemptCloudSync = { viewModel.attemptCloudSync() },
                    onClearSyncQueue = { viewModel.clearCloudSyncQueue() },
                    onLockNow = { viewModel.lockAppNow() }
                )

                AppRoute.SCANNER -> Unit
            }
        }
    }

    inspectedSale?.let { sale ->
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
            onPrint = { viewModel.printSale(sale) },
            onDismiss = { inspectedSale = null }
        )
    }
}

@Composable
private fun MoreHubScreen(
    upcomingRenewals: Int,
    onOpenScanner: () -> Unit,
    onOpenSubscriptions: () -> Unit,
    onOpenAi: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        MoreMenuCard(
            title = "QR ও বারকোড স্ক্যানার",
            subtitle = "বড় স্ক্যান কাউন্টারসহ লাইভ বিক্রি ও স্টক-ইন স্ক্যান",
            icon = Icons.Filled.QrCodeScanner,
            tint = EmeraldPrimary,
            modifier = Modifier.testTag("more_scanner_card"),
            onClick = onOpenScanner
        )
        MoreMenuCard(
            title = "সাবস্ক্রিপশন ও রিনিউয়াল",
            subtitle = if (upcomingRenewals > 0) "$upcomingRenewals টি রিনিউয়াল আসন্ন!" else "ডিজিটাল প্যাকেজ ও মেয়াদ ট্র্যাকার",
            icon = Icons.Filled.Autorenew,
            tint = AmberAccent,
            modifier = Modifier.testTag("more_subscriptions_card"),
            onClick = onOpenSubscriptions
        )
        MoreMenuCard(
            title = "Gemini AI ভয়েস ও মেমো OCR",
            subtitle = "বাংলা ভয়েস হিসাব ও পাইকারি মেমো স্ক্যান",
            icon = Icons.Filled.AutoAwesome,
            tint = AmberAccent,
            modifier = Modifier.testTag("more_ai_card"),
            onClick = onOpenAi
        )
        MoreMenuCard(
            title = "সেটিংস, প্রিন্টার ও ব্যাকআপ",
            subtitle = "API Key, স্টাফ রোল, PIN/বায়োমেট্রিক, থার্মাল প্রিন্টার ও JSON ব্যাকআপ",
            icon = Icons.Filled.Settings,
            tint = EmeraldPrimary,
            modifier = Modifier.testTag("more_settings_card"),
            onClick = onOpenSettings
        )
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun MoreMenuCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .clickable { onClick() },
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = title, tint = tint, modifier = Modifier.size(30.dp))
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
