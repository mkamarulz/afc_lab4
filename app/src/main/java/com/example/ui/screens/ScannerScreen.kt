package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.UnfoldMore
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.ScanLogEntity
import com.example.data.local.UsedTicketEntity
import com.example.domain.FareCalculator
import com.example.domain.GateDirection
import com.example.domain.StationDirectory
import com.example.domain.ValidationResult
import com.example.ui.ScanLogFilter
import com.example.ui.ScannerUiState
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerSheet
import com.example.ui.components.TimeFormatting
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.statusColors
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import java.util.concurrent.Executors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScannerScreen(
    directory: StationDirectory,
    settings: AppSettings,
    state: ScannerUiState,
    scanLogs: List<ScanLogEntity>,
    usedTickets: List<UsedTicketEntity>,
    onSelectStation: (String) -> Unit,
    onSelectDirection: (GateDirection) -> Unit,
    onQrScanned: (String) -> Unit,
    onManualVerify: (String) -> Unit,
    onResumeScanning: () -> Unit,
    onToggleTorch: () -> Unit,
    onFilterChange: (ScanLogFilter) -> Unit,
    onClearLogs: () -> Unit,
    onOpenServerSettings: () -> Unit,
) {
    val context = LocalContext.current
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                PackageManager.PERMISSION_GRANTED
        )
    }
    var permissionRequestedOnce by remember { mutableStateOf(false) }
    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        hasCameraPermission = granted
        permissionRequestedOnce = true
    }

    var pickingGateStation by remember { mutableStateOf(false) }
    var showManualSheet by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    val currentStation = directory.findByCode(settings.scannerStationCode)
    val filteredLogs by remember(scanLogs, state.logFilter) {
        derivedStateOf {
            when (state.logFilter) {
                ScanLogFilter.ALL -> scanLogs
                ScanLogFilter.ALLOWED -> scanLogs.filter { it.allowed }
                ScanLogFilter.REJECTED -> scanLogs.filter { !it.allowed }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Gate Station & Direction Selector Card
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(20.dp),
                        ),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { pickingGateStation = true }
                                .background(MaterialTheme.colorScheme.surfaceContainerLow)
                                .padding(horizontal = 12.dp, vertical = 10.dp)
                                .testTag("scanner_station_picker"),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            StationCodeBadge(code = currentStation?.code ?: settings.scannerStationCode, highlighted = true)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CURRENT GATE STATION",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = currentStation?.name ?: settings.scannerStationCode,
                                    style = MaterialTheme.typography.titleMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.UnfoldMore,
                                contentDescription = "Change gate station",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                            GateDirection.entries.forEachIndexed { index, dir ->
                                val selected = settings.scannerDirection == dir
                                SegmentedButton(
                                    selected = selected,
                                    onClick = { onSelectDirection(dir) },
                                    shape = SegmentedButtonDefaults.itemShape(index, GateDirection.entries.size),
                                    icon = {
                                        Icon(
                                            imageVector = if (dir == GateDirection.ENTRY) {
                                                Icons.AutoMirrored.Rounded.Login
                                            } else {
                                                Icons.AutoMirrored.Rounded.Logout
                                            },
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    },
                                    modifier = Modifier.testTag("gate_direction_${dir.name.lowercase()}"),
                                ) {
                                    Text("${dir.label} Gate")
                                }
                            }
                        }
                    }
                }
            }

            // Public Key Status Banner
            item {
                Surface(
                    color = if (settings.hasPublicKey) {
                        MaterialTheme.statusColors.allowedContainer
                    } else {
                        MaterialTheme.statusColors.warningContainer
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(onClick = onOpenServerSettings)
                        .testTag("scanner_key_status_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = if (settings.hasPublicKey) Icons.Rounded.VerifiedUser else Icons.Rounded.Key,
                            contentDescription = null,
                            tint = if (settings.hasPublicKey) {
                                MaterialTheme.statusColors.allowed
                            } else {
                                MaterialTheme.statusColors.warning
                            },
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = when {
                                    settings.hasPublicKey && settings.useDemoMode -> "Demo Public Key Ready (Local Simulator)"
                                    settings.hasPublicKey -> "Offline ECDSA Public Key Ready"
                                    else -> "Public Key Required to Verify"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (settings.hasPublicKey) {
                                    "FP: ${settings.publicKeyFingerprint}"
                                } else {
                                    "Tap here to enable Demo Mode or load Flask public key"
                                },
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = if (settings.hasPublicKey) MonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Scan Result Banner (shown immediately after camera or manual verification)
            item {
                AnimatedVisibility(visible = state.lastResult != null) {
                    state.lastResult?.let { result ->
                        ScanDecisionCard(
                            result = result,
                            directory = directory,
                            onScanNext = onResumeScanning,
                        )
                    }
                }
            }

            // CameraX + ML Kit Live Scanner Surface
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondary,
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1.12f)
                        .clip(RoundedCornerShape(22.dp)),
                ) {
                    if (hasCameraPermission) {
                        CameraQrPreviewBox(
                            scanPaused = state.scanPaused,
                            torchEnabled = state.torchEnabled,
                            lastResult = state.lastResult,
                            onQrDetected = onQrScanned,
                            onToggleTorch = onToggleTorch,
                        )
                    } else {
                        CameraPermissionCard(
                            deniedBefore = permissionRequestedOnce,
                            onRequestPermission = {
                                permissionLauncher.launch(Manifest.permission.CAMERA)
                            },
                        )
                    }
                }
            }

            // Secondary action row: Manual Payload / Tamper Tester
            item {
                OutlinedButton(
                    onClick = { showManualSheet = true },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("manual_verify_button"),
                    shape = RoundedCornerShape(14.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EditNote,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Verify Pasted Payload / Tamper Test")
                }
            }

            // Room Scan Log & Used Tickets Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column {
                            Text(
                                text = "Local Gate Scan Log (Room)",
                                style = MaterialTheme.typography.titleMedium,
                            )
                            Text(
                                text = "${usedTickets.size} used ticket IDs • ${scanLogs.size} total scans • Offline only",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (scanLogs.isNotEmpty() || usedTickets.isNotEmpty()) {
                            IconButton(
                                onClick = { showClearConfirm = true },
                                modifier = Modifier.testTag("clear_scan_logs_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteSweep,
                                    contentDescription = stringResource(R.string.cd_clear_logs),
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ScanLogFilter.entries.forEach { filter ->
                            FilterChip(
                                selected = state.logFilter == filter,
                                onClick = { onFilterChange(filter) },
                                label = { Text(filter.label) },
                            )
                        }
                    }
                }
            }

            if (filteredLogs.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QrCodeScanner,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                modifier = Modifier.size(32.dp),
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "No scans recorded yet",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "Valid and rejected scans are saved locally in Room for auditing.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            } else {
                items(filteredLogs, key = { it.id }) { log ->
                    ScanLogRow(log = log)
                }
            }

            item { Spacer(modifier = Modifier.height(10.dp)) }
        }
    }

    if (pickingGateStation) {
        StationPickerSheet(
            title = "Select Current Gate Station",
            directory = directory,
            selectedCode = settings.scannerStationCode,
            onSelect = { onSelectStation(it.code) },
            onDismiss = { pickingGateStation = false },
        )
    }

    if (showManualSheet) {
        ManualVerifySheet(
            onVerify = { payload ->
                showManualSheet = false
                onManualVerify(payload)
            },
            onDismiss = { showManualSheet = false },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Clear Local Gate History?") },
            text = {
                Text("This removes all scan logs and resets used ticket IDs stored in Room on this device.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearLogs()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun CameraQrPreviewBox(
    scanPaused: Boolean,
    torchEnabled: Boolean,
    lastResult: ValidationResult?,
    onQrDetected: (String) -> Unit,
    onToggleTorch: () -> Unit,
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val cameraExecutor = remember { Executors.newSingleThreadExecutor() }
    val barcodeScanner = remember {
        BarcodeScanning.getClient(
            BarcodeScannerOptions.Builder()
                .setBarcodeFormats(Barcode.FORMAT_QR_CODE)
                .build()
        )
    }

    var cameraRef by remember { mutableStateOf<Camera?>(null) }

    LaunchedEffect(torchEnabled, cameraRef) {
        cameraRef?.let { cam ->
            if (cam.cameraInfo.hasFlashUnit()) {
                cam.cameraControl.enableTorch(torchEnabled)
            }
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            barcodeScanner.close()
            cameraExecutor.shutdown()
        }
    }

    val previewView = remember {
        PreviewView(context).apply {
            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
            scaleType = PreviewView.ScaleType.FILL_CENTER
        }
    }

    LaunchedEffect(lifecycleOwner, scanPaused) {
        val providerFuture = ProcessCameraProvider.getInstance(context)
        providerFuture.addListener(
            {
                runCatching {
                    val cameraProvider = providerFuture.get()
                    val preview = Preview.Builder().build().also {
                        it.surfaceProvider = previewView.surfaceProvider
                    }
                    val analysis = ImageAnalysis.Builder()
                        .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                        .build()

                    if (!scanPaused) {
                        analysis.setAnalyzer(cameraExecutor) { imageProxy ->
                            val mediaImage = imageProxy.image
                            if (mediaImage == null) {
                                imageProxy.close()
                                return@setAnalyzer
                            }
                            val inputImage = InputImage.fromMediaImage(
                                mediaImage,
                                imageProxy.imageInfo.rotationDegrees,
                            )
                            barcodeScanner.process(inputImage)
                                .addOnSuccessListener { barcodes ->
                                    val firstQr = barcodes.firstOrNull { !it.rawValue.isNullOrBlank() }?.rawValue
                                    if (firstQr != null) {
                                        onQrDetected(firstQr)
                                    }
                                }
                                .addOnCompleteListener {
                                    imageProxy.close()
                                }
                        }
                    }

                    cameraProvider.unbindAll()
                    cameraRef = cameraProvider.bindToLifecycle(
                        lifecycleOwner,
                        CameraSelector.DEFAULT_BACK_CAMERA,
                        preview,
                        analysis,
                    )
                }
            },
            ContextCompat.getMainExecutor(context),
        )
    }

    val infiniteTransition = rememberInfiniteTransition(label = "scanLine")
    val scanProgress by infiniteTransition.animateFloat(
        initialValue = 0.08f,
        targetValue = 0.92f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1900, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "scanProgress",
    )

    val frameColor = when {
        lastResult == null -> MaterialTheme.colorScheme.primary
        lastResult.allowed -> MaterialTheme.statusColors.allowed
        else -> MaterialTheme.statusColors.rejected
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AndroidView(
            factory = { previewView },
            modifier = Modifier.fillMaxSize(),
        )

        // Viewfinder corner brackets & scan line
        Canvas(modifier = Modifier.fillMaxSize()) {
            val side = size.minDimension * 0.62f
            val left = (size.width - side) / 2f
            val top = (size.height - side) / 2f
            val bracket = 28.dp.toPx()
            val stroke = 4.dp.toPx()

            // Subtle dark scrim
            drawRect(color = Color.Black.copy(alpha = 0.25f))

            // Four corner brackets
            drawLine(frameColor, Offset(left, top), Offset(left + bracket, top), stroke, StrokeCap.Round)
            drawLine(frameColor, Offset(left, top), Offset(left, top + bracket), stroke, StrokeCap.Round)

            drawLine(frameColor, Offset(left + side, top), Offset(left + side - bracket, top), stroke, StrokeCap.Round)
            drawLine(frameColor, Offset(left + side, top), Offset(left + side, top + bracket), stroke, StrokeCap.Round)

            drawLine(frameColor, Offset(left, top + side), Offset(left + bracket, top + side), stroke, StrokeCap.Round)
            drawLine(frameColor, Offset(left, top + side), Offset(left, top + side - bracket), stroke, StrokeCap.Round)

            drawLine(frameColor, Offset(left + side, top + side), Offset(left + side - bracket, top + side), stroke, StrokeCap.Round)
            drawLine(frameColor, Offset(left + side, top + side), Offset(left + side, top + side - bracket), stroke, StrokeCap.Round)

            if (!scanPaused) {
                val y = top + side * scanProgress
                drawRoundRect(
                    color = frameColor.copy(alpha = 0.9f),
                    topLeft = Offset(left + 10.dp.toPx(), y),
                    size = Size(side - 20.dp.toPx(), 3.dp.toPx()),
                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                )
            }
        }

        // Torch toggle
        IconButton(
            onClick = onToggleTorch,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(10.dp)
                .background(Color.Black.copy(alpha = 0.48f), RoundedCornerShape(12.dp)),
        ) {
            Icon(
                imageVector = if (torchEnabled) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                contentDescription = stringResource(R.string.cd_toggle_torch),
                tint = Color.White,
            )
        }

        Surface(
            color = Color.Black.copy(alpha = 0.56f),
            shape = RoundedCornerShape(18.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp),
        ) {
            Text(
                text = if (scanPaused) "Scanner paused — tap Scan Next" else "Align signed ticket QR inside frame",
                style = MaterialTheme.typography.labelMedium,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

@Composable
private fun CameraPermissionCard(
    deniedBefore: Boolean,
    onRequestPermission: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            imageVector = Icons.Rounded.CameraAlt,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = if (deniedBefore) "Camera Permission Needed" else "Enable Camera to Scan QR Tickets",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSecondary,
        )
        Spacer(modifier = Modifier.height(6.dp))
        Text(
            text = "CameraX and ML Kit read QR codes locally on your device. No photos or personal data are uploaded.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f),
        )
        Spacer(modifier = Modifier.height(16.dp))
        Button(
            onClick = onRequestPermission,
            modifier = Modifier.testTag("grant_camera_button"),
            shape = RoundedCornerShape(12.dp),
        ) {
            Text(if (deniedBefore) "Try Again" else "Grant Camera Access")
        }
    }
}

@Composable
private fun ScanDecisionCard(
    result: ValidationResult,
    directory: StationDirectory,
    onScanNext: () -> Unit,
) {
    val bgColor = if (result.allowed) {
        MaterialTheme.statusColors.allowedContainer
    } else {
        MaterialTheme.statusColors.rejectedContainer
    }
    val accent = if (result.allowed) {
        MaterialTheme.statusColors.allowed
    } else {
        MaterialTheme.statusColors.rejected
    }

    Surface(
        color = bgColor,
        shape = RoundedCornerShape(20.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(width = 1.5.dp, color = accent.copy(alpha = 0.6f), shape = RoundedCornerShape(20.dp))
            .testTag("scan_decision_card"),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = if (result.allowed) Icons.Rounded.CheckCircle else Icons.Rounded.Cancel,
                    contentDescription = null,
                    tint = accent,
                    modifier = Modifier.size(32.dp),
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (result.allowed) "ALLOW" else "REJECT",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = MonoFontFamily,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = accent,
                    )
                    Text(
                        text = result.reason.title,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = result.message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            result.payload?.let { p ->
                val originName = directory.findByCode(p.origin)?.name ?: p.origin
                val destName = directory.findByCode(p.destination)?.name ?: p.destination
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "${p.origin} $originName  →  ${p.destination} $destName",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        )
                        Text(
                            text = "ID: ${p.ticketId}  •  ${FareCalculator.formatRm(p.fareSen)} (demo fare)",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onScanNext,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("scan_next_button"),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accent,
                    contentColor = Color.White,
                ),
                shape = RoundedCornerShape(12.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Scan Next Ticket")
            }
        }
    }
}

@Composable
private fun ScanLogRow(log: ScanLogEntity) {
    val accent = if (log.allowed) {
        MaterialTheme.statusColors.allowed
    } else {
        MaterialTheme.statusColors.rejected
    }
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp),
            ),
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = if (log.allowed) Icons.Rounded.CheckCircle else Icons.Rounded.WarningAmber,
                contentDescription = null,
                tint = accent,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(20.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "${log.direction} • ${log.stationCode} • ${log.reasonTitle}",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = TimeFormatting.formatClockTime(log.scannedAt),
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = log.reasonMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (log.ticketId != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = buildString {
                            append(log.ticketId)
                            if (log.originCode != null && log.destinationCode != null) {
                                append("  •  ${log.originCode}→${log.destinationCode}")
                            }
                            if (log.fareSen != null) {
                                append("  •  ${FareCalculator.formatRm(log.fareSen)}")
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ManualVerifySheet(
    onVerify: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var input by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Verify Ticket Payload", style = MaterialTheme.typography.headlineSmall)
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.cd_close))
                }
            }
            Text(
                text = "Paste a signed PYT1... string from Passenger mode (or alter a single character to verify tamper detection).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_payload_input"),
                placeholder = { Text("PYT1.eyJkZXN0aW5hdGlvbiI6...") },
                minLines = 4,
                maxLines = 8,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onVerify(input) },
                enabled = input.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("submit_manual_verify_button"),
                shape = RoundedCornerShape(12.dp),
            ) {
                Text("Run Offline Verification")
            }
        }
    }
}
