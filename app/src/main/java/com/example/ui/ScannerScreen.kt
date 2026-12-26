package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.pm.PackageManager
import android.hardware.camera2.CaptureRequest
import android.media.AudioManager
import android.media.ToneGenerator
import android.os.SystemClock
import android.util.Size
import android.view.MotionEvent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.core.resolutionselector.ResolutionStrategy
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Dialpad
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Vibration
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as ComposeSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.data.Product
import com.example.data.ScannerMode
import com.example.data.ScannerQtyMode
import com.example.ui.theme.AmberBright
import com.example.ui.theme.EmeraldBright
import com.example.ui.theme.EmeraldPrimary
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.delay
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

private const val PER_CODE_COOLDOWN_MS = 900L
private const val COOLDOWN_PRUNE_THRESHOLD = 128

@SuppressLint("ClickableViewAccessibility")
@OptIn(ExperimentalGetImage::class, ExperimentalCamera2Interop::class)
@Composable
fun ScannerScreen(
    scannerState: ScannerOverlayState,
    cartItemCount: Int,
    onBack: () -> Unit,
    onGoToCart: () -> Unit,
    onModeChange: (ScannerMode) -> Unit,
    onQtyModeChange: (ScannerQtyMode) -> Unit,
    onBulkQtyChange: (Int) -> Unit,
    onToggleSound: () -> Unit,
    onToggleHaptic: () -> Unit,
    onResetCount: () -> Unit,
    onCodeScanned: (String, () -> Unit) -> Unit,
    onDismissUnknown: () -> Unit,
    onQuickSaveProduct: (Product) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val haptic = LocalHapticFeedback.current

    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var torchEnabled by remember { mutableStateOf(false) }
    var hasFlashUnit by remember { mutableStateOf(false) }
    var cameraRef by remember { mutableStateOf<Camera?>(null) }
    var cameraProviderRef by remember { mutableStateOf<ProcessCameraProvider?>(null) }
    var popTrigger by remember { mutableStateOf(false) }
    var showBulkKeypad by remember { mutableStateOf(false) }
    val lastScanByCode = remember { ConcurrentHashMap<String, Long>() }
    val isDisposed = remember { AtomicBoolean(false) }

    val toneGenerator = remember {
        runCatching { ToneGenerator(AudioManager.STREAM_MUSIC, 85) }.getOrNull()
    }
    DisposableEffect(Unit) {
        onDispose { runCatching { toneGenerator?.release() } }
    }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted -> hasPermission = granted }

    LaunchedEffect(Unit) {
        if (!hasPermission) permLauncher.launch(Manifest.permission.CAMERA)
    }

    LaunchedEffect(scannerState.totalScanCount, scannerState.totalPiecesCount) {
        if (scannerState.totalScanCount > 0) {
            popTrigger = true
            delay(180)
            popTrigger = false
        }
    }

    val counterScale by animateFloatAsState(
        targetValue = if (popTrigger) 1.16f else 1.0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "scan_counter_pop"
    )

    val triggerFeedback = remember(haptic, toneGenerator, scannerState.soundEnabled, scannerState.hapticEnabled) {
        {
            if (scannerState.hapticEnabled) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
            if (scannerState.soundEnabled) {
                runCatching { toneGenerator?.startTone(ToneGenerator.TONE_PROP_BEEP, 80) }
            }
            Unit
        }
    }

    val currentOnCodeScanned by rememberUpdatedState(onCodeScanned)
    val currentTriggerFeedback by rememberUpdatedState(triggerFeedback)
    val currentPendingUnknown by rememberUpdatedState(scannerState.pendingUnknownCode)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        if (hasPermission) {
            val scannerExecutor = remember { Executors.newSingleThreadExecutor() }
            val mlKitScanner = remember {
                val options = BarcodeScannerOptions.Builder()
                    .setBarcodeFormats(
                        Barcode.FORMAT_QR_CODE,
                        Barcode.FORMAT_EAN_13,
                        Barcode.FORMAT_EAN_8,
                        Barcode.FORMAT_CODE_128,
                        Barcode.FORMAT_CODE_39,
                        Barcode.FORMAT_UPC_A,
                        Barcode.FORMAT_UPC_E
                    )
                    .build()
                BarcodeScanning.getClient(options)
            }

            DisposableEffect(Unit) {
                isDisposed.set(false)
                onDispose {
                    isDisposed.set(true)
                    runCatching {
                        if (torchEnabled) cameraRef?.cameraControl?.enableTorch(false)
                    }
                    runCatching { cameraProviderRef?.unbindAll() }
                    runCatching { mlKitScanner.close() }
                    scannerExecutor.shutdown()
                }
            }

            AndroidView(
                factory = { ctx ->
                    val mainExecutor = ContextCompat.getMainExecutor(ctx)
                    val previewView = PreviewView(ctx).apply {
                        implementationMode = PreviewView.ImplementationMode.PERFORMANCE
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }

                    previewView.setOnTouchListener { view, event ->
                        if (event.action == MotionEvent.ACTION_UP) {
                            val camera = cameraRef ?: return@setOnTouchListener false
                            val point = previewView.meteringPointFactory.createPoint(event.x, event.y)
                            val action = FocusMeteringAction.Builder(
                                point,
                                FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                            )
                                .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                .build()
                            runCatching { camera.cameraControl.startFocusAndMetering(action) }
                            view.performClick()
                        }
                        true
                    }

                    val cameraProviderFuture = ProcessCameraProvider.getInstance(ctx)
                    cameraProviderFuture.addListener({
                        if (isDisposed.get()) return@addListener
                        val provider = cameraProviderFuture.get()
                        cameraProviderRef = provider

                        val previewBuilder = Preview.Builder()
                        Camera2Interop.Extender(previewBuilder)
                            .setCaptureRequestOption(
                                CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                            )
                            .setCaptureRequestOption(
                                CaptureRequest.CONTROL_AE_MODE,
                                CaptureRequest.CONTROL_AE_MODE_ON
                            )
                        val preview = previewBuilder.build().also {
                            it.setSurfaceProvider(previewView.surfaceProvider)
                        }

                        val resolutionSelector = ResolutionSelector.Builder()
                            .setAspectRatioStrategy(AspectRatioStrategy.RATIO_16_9_FALLBACK_AUTO_STRATEGY)
                            .setResolutionStrategy(
                                ResolutionStrategy(
                                    Size(1280, 720),
                                    ResolutionStrategy.FALLBACK_RULE_CLOSEST_LOWER_THEN_HIGHER
                                )
                            )
                            .build()

                        val analysisBuilder = ImageAnalysis.Builder()
                            .setResolutionSelector(resolutionSelector)
                            .setOutputImageFormat(ImageAnalysis.OUTPUT_IMAGE_FORMAT_YUV_420_888)
                            .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        Camera2Interop.Extender(analysisBuilder)
                            .setCaptureRequestOption(
                                CaptureRequest.CONTROL_AF_MODE,
                                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
                            )
                            .setCaptureRequestOption(
                                CaptureRequest.CONTROL_AE_MODE,
                                CaptureRequest.CONTROL_AE_MODE_ON
                            )
                        val analysis = analysisBuilder.build()

                        analysis.setAnalyzer(scannerExecutor) { imageProxy ->
                            var handedOffToTask = false
                            try {
                                if (isDisposed.get() || currentPendingUnknown != null) return@setAnalyzer
                                val mediaImage = imageProxy.image ?: return@setAnalyzer
                                val input = InputImage.fromMediaImage(
                                    mediaImage,
                                    imageProxy.imageInfo.rotationDegrees
                                )
                                mlKitScanner.process(input)
                                    .addOnSuccessListener(scannerExecutor) { barcodes ->
                                        if (isDisposed.get() || currentPendingUnknown != null) return@addOnSuccessListener
                                        val code = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }
                                            ?.rawValue
                                            ?.trim()
                                            ?: return@addOnSuccessListener

                                        val now = SystemClock.elapsedRealtime()
                                        val lastHit = lastScanByCode[code] ?: 0L
                                        if (lastHit > 0L && (now - lastHit) < PER_CODE_COOLDOWN_MS) {
                                            return@addOnSuccessListener
                                        }
                                        if (lastScanByCode.size > COOLDOWN_PRUNE_THRESHOLD) {
                                            val cutoff = now - PER_CODE_COOLDOWN_MS * 2
                                            lastScanByCode.entries.removeIf { it.value < cutoff }
                                        }
                                        lastScanByCode[code] = now

                                        // Keep UI/DB work off the analyzer thread
                                        mainExecutor.execute {
                                            if (!isDisposed.get()) {
                                                currentOnCodeScanned(code, currentTriggerFeedback)
                                            }
                                        }
                                    }
                                    .addOnCompleteListener(scannerExecutor) {
                                        try {
                                            // No-op; ensure frame is always released for KEEP_ONLY_LATEST
                                        } finally {
                                            imageProxy.close()
                                        }
                                    }
                                handedOffToTask = true
                            } catch (_: Throwable) {
                                // Ignore transient teardown/image errors and release proxy in finally
                            } finally {
                                if (!handedOffToTask) {
                                    imageProxy.close()
                                }
                            }
                        }

                        runCatching {
                            provider.unbindAll()
                            val camera = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                            cameraRef = camera
                            hasFlashUnit = camera.cameraInfo.hasFlashUnit()

                            // Initial center autofocus lock inside the reticle, auto-cancelling back to continuous AF
                            previewView.post {
                                if (isDisposed.get()) return@post
                                val width = previewView.width.toFloat()
                                val height = previewView.height.toFloat()
                                if (width > 0f && height > 0f) {
                                    val centerPoint = previewView.meteringPointFactory.createPoint(
                                        width * 0.5f,
                                        height * 0.42f
                                    )
                                    val afAction = FocusMeteringAction.Builder(
                                        centerPoint,
                                        FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE
                                    )
                                        .setAutoCancelDuration(3, TimeUnit.SECONDS)
                                        .build()
                                    runCatching { camera.cameraControl.startFocusAndMetering(afAction) }
                                }
                            }
                        }
                    }, mainExecutor)
                    previewView
                },
                modifier = Modifier.fillMaxSize()
            )

            // Viewfinder Reticle Overlay
            Canvas(modifier = Modifier.fillMaxSize()) {
                val frameSize = size.minDimension * 0.64f
                val left = (size.width - frameSize) / 2f
                val top = (size.height - frameSize) / 2.6f
                val strokeColor = if (scannerState.mode == ScannerMode.SALE) EmeraldBright else AmberBright

                drawRoundRect(
                    color = strokeColor,
                    topLeft = Offset(left, top),
                    size = ComposeSize(frameSize, frameSize),
                    cornerRadius = CornerRadius(24f, 24f),
                    style = Stroke(width = 7f)
                )
                val midY = top + frameSize / 2f
                drawLine(
                    color = strokeColor.copy(alpha = 0.8f),
                    start = Offset(left + 20f, midY),
                    end = Offset(left + frameSize - 20f, midY),
                    strokeWidth = 4f
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    Icons.Filled.QrCodeScanner,
                    contentDescription = null,
                    tint = EmeraldBright,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    "বারকোড ও QR স্ক্যান করতে ক্যামেরার অনুমতি দিন",
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = { permLauncher.launch(Manifest.permission.CAMERA) },
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Text("অনুমতি দিন")
                }
            }
        }

        // Top Bar: Back + Mode Toggle + Audio/Haptic/Torch Controls
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("scanner_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "ফিরে যান", tint = Color.White)
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        IconButton(
                            onClick = onToggleSound,
                            modifier = Modifier.testTag("scanner_sound_toggle")
                        ) {
                            Icon(
                                if (scannerState.soundEnabled) Icons.AutoMirrored.Filled.VolumeUp
                                else Icons.AutoMirrored.Filled.VolumeOff,
                                contentDescription = "সাউন্ড টগল",
                                tint = if (scannerState.soundEnabled) EmeraldBright else Color.White.copy(alpha = 0.5f)
                            )
                        }
                    }
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        IconButton(
                            onClick = onToggleHaptic,
                            modifier = Modifier.testTag("scanner_haptic_toggle")
                        ) {
                            Icon(
                                Icons.Filled.Vibration,
                                contentDescription = "ভাইব্রেশন টগল",
                                tint = if (scannerState.hapticEnabled) EmeraldBright else Color.White.copy(alpha = 0.5f)
                            )
                        }
                    }
                    Surface(shape = CircleShape, color = Color.Black.copy(alpha = 0.55f)) {
                        IconButton(
                            onClick = {
                                val camera = cameraRef
                                if (camera != null && hasFlashUnit) {
                                    val next = !torchEnabled
                                    torchEnabled = next
                                    runCatching { camera.cameraControl.enableTorch(next) }
                                }
                            },
                            enabled = hasFlashUnit,
                            modifier = Modifier.testTag("scanner_torch_button")
                        ) {
                            Icon(
                                if (torchEnabled) Icons.Filled.FlashOn else Icons.Filled.FlashOff,
                                contentDescription = "টর্চ",
                                tint = when {
                                    !hasFlashUnit -> Color.White.copy(alpha = 0.35f)
                                    torchEnabled -> AmberBright
                                    else -> Color.White
                                }
                            )
                        }
                    }
                }
            }

            // Sale vs Add Stock Toggle
            Surface(
                shape = RoundedCornerShape(50),
                color = Color.Black.copy(alpha = 0.62f),
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    ScannerMode.entries.forEach { mode ->
                        val active = scannerState.mode == mode
                        Surface(
                            onClick = { onModeChange(mode) },
                            shape = RoundedCornerShape(50),
                            color = when {
                                active && mode == ScannerMode.SALE -> EmeraldPrimary
                                active && mode == ScannerMode.ADD_STOCK -> AmberBright
                                else -> Color.Transparent
                            },
                            modifier = Modifier.testTag("scanner_mode_${mode.name.lowercase()}")
                        ) {
                            Text(
                                text = mode.labelBn,
                                color = if (active && mode == ScannerMode.ADD_STOCK) Color.Black else Color.White,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Bottom Controls: Bulk Qty Selector + HUGE Scan Counter + মোট পিস Badge + Actions
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Quick +1 vs Bulk Qty (×N) Card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color.Black.copy(alpha = 0.75f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                onClick = { onQtyModeChange(ScannerQtyMode.QUICK_ONE) },
                                shape = RoundedCornerShape(50),
                                color = if (scannerState.qtyMode == ScannerQtyMode.QUICK_ONE) EmeraldPrimary else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("scanner_quick_one_toggle")
                            ) {
                                Text(
                                    "Quick +1",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                            Surface(
                                onClick = { onQtyModeChange(ScannerQtyMode.BULK) },
                                shape = RoundedCornerShape(50),
                                color = if (scannerState.qtyMode == ScannerQtyMode.BULK) AmberBright else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("scanner_bulk_toggle")
                            ) {
                                Text(
                                    "Bulk Qty (×${scannerState.bulkQty})",
                                    color = if (scannerState.qtyMode == ScannerQtyMode.BULK) Color.Black else Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelMedium,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = { showBulkKeypad = true },
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier.testTag("scanner_keypad_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Dialpad, contentDescription = "কীপ্যাড", tint = Color.White, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("কাস্টম", color = Color.White, style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }

                    if (scannerState.qtyMode == ScannerQtyMode.BULK) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            listOf(1, 5, 10, 20, 50).forEach { preset ->
                                val selected = scannerState.bulkQty == preset
                                Surface(
                                    onClick = { onBulkQtyChange(preset) },
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (selected) AmberBright else Color.White.copy(alpha = 0.14f),
                                    modifier = Modifier.testTag("scanner_bulk_chip_$preset")
                                ) {
                                    Text(
                                        "×$preset",
                                        color = if (selected) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.labelLarge,
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Giant Scan Counter + Separate মোট পিস Badge
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color.Black.copy(alpha = 0.80f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "মোট স্ক্যান: ${scannerState.totalScanCount}",
                        fontSize = 38.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (scannerState.mode == ScannerMode.SALE) EmeraldBright else AmberBright,
                        modifier = Modifier
                            .scale(counterScale)
                            .testTag("scanner_giant_counter")
                    )

                    Spacer(Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = AmberBright.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = "মোট পিস: ${scannerState.totalPiecesCount}",
                                color = AmberBright,
                                fontWeight = FontWeight.Bold,
                                style = MaterialTheme.typography.titleSmall,
                                modifier = Modifier
                                    .padding(horizontal = 14.dp, vertical = 4.dp)
                                    .testTag("scanner_total_pieces_badge")
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = EmeraldPrimary.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = "প্রতি স্ক্যান: ×${scannerState.activeMultiplier}",
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    if (scannerState.lastProductName.isNotBlank()) {
                        Spacer(Modifier.height(6.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = scannerState.lastProductName,
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            Spacer(Modifier.width(8.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = EmeraldPrimary
                            ) {
                                Text(
                                    text = "× ${scannerState.lastProductCount}",
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    style = MaterialTheme.typography.labelLarge,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                                )
                            }
                        }
                    } else {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "ক্যামেরার সামনে QR বা বারকোড ধরুন (০.৯ সেকেন্ড কুলডাউন • ট্যাপ করে ফোকাস করুন)",
                            color = Color.White.copy(alpha = 0.72f),
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FilledTonalButton(
                    onClick = {
                        lastScanByCode.clear()
                        onResetCount()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("scanner_reset_button")
                ) {
                    Icon(Icons.Filled.RestartAlt, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("রিসেট")
                }

                Button(
                    onClick = onGoToCart,
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp)
                        .testTag("scanner_cart_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
                ) {
                    Icon(Icons.Filled.ShoppingCart, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("কার্ট দেখুন ($cartItemCount)")
                }
            }
        }
    }

    if (showBulkKeypad) {
        BulkQtyKeypadDialog(
            initialValue = scannerState.bulkQty,
            onDismiss = { showBulkKeypad = false },
            onConfirm = { qty ->
                onBulkQtyChange(qty)
                showBulkKeypad = false
            }
        )
    }

    scannerState.pendingUnknownCode?.let { unknownCode ->
        QuickProductDialog(
            initialBarcode = unknownCode,
            onDismiss = onDismissUnknown,
            onSave = { product ->
                onQuickSaveProduct(product)
                onDismissUnknown()
            }
        )
    }
}

@Composable
private fun BulkQtyKeypadDialog(
    initialValue: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var digits by remember { mutableStateOf(initialValue.toString()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("প্রতি স্ক্যান পরিমাণ (Bulk Qty)") },
        text = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "× ${digits.ifEmpty { "0" }}",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.Bold,
                        color = EmeraldPrimary,
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 18.dp)
                    )
                }

                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9")
                )
                rows.forEach { row ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        row.forEach { d ->
                            Surface(
                                onClick = { if (digits.length < 4) digits += d },
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier.size(60.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(d, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Surface(
                        onClick = { digits = "" },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("C", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        }
                    }
                    Surface(
                        onClick = { if (digits.length < 4 && digits.isNotEmpty()) digits += "0" },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("0", fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                    Surface(
                        onClick = { if (digits.isNotEmpty()) digits = digits.dropLast(1) },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.size(60.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(Icons.AutoMirrored.Filled.Backspace, contentDescription = "মুছুন")
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm((digits.toIntOrNull() ?: 1).coerceIn(1, 9999)) },
                colors = ButtonDefaults.buttonColors(containerColor = EmeraldPrimary)
            ) {
                Text("সেট করুন")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("বাতিল") }
        }
    )
}
