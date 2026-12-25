package com.hisabnest.app.ui.life

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.ExperimentalGetImage
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FlashOff
import androidx.compose.material.icons.filled.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.google.android.gms.common.moduleinstall.ModuleInstall
import com.google.android.gms.common.moduleinstall.ModuleInstallRequest
import com.google.mlkit.common.MlKitException
import com.google.mlkit.vision.barcode.BarcodeScanner
import com.google.mlkit.vision.barcode.BarcodeScannerOptions
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import com.hisabnest.app.R
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.common.AppAlertDialog

/**
 * Loyalty-card QR/barcode scan (loyalty cards only — this is not a
 * general scanner). CameraX preview + unbundled ML Kit analysis
 * (model downloaded once by Play services, declared in the
 * manifest), fully on-device: frames are never saved or uploaded.
 * Until the model lands, frame processing fails; the hint then
 * shows a "preparing" message and scanning starts by itself. The first decoded
 * code is handed back once via [onResult]; the loyalty editor then
 * opens prefilled so the user reviews before anything is saved.
 * Denying the camera permission always leaves manual entry open
 * via [onManualEntry].
 */
@Composable
fun LoyaltyScanScreen(
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onResult: (code: String, format: String) -> Unit
) {
    val context = LocalContext.current
    var hasPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var requestedOnce by rememberSaveable { mutableStateOf(false) }
    // Pick up a grant made in system settings while we were away.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = ContextCompat.checkSelfPermission(
                    context, Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var showRationale by rememberSaveable { mutableStateOf(!hasPermission) }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        requestedOnce = true
        // Denied: stay on the rationale screen, which offers manual
        // entry (and system settings if permanently denied).
        showRationale = !granted
    }

    if (hasPermission) {
        LoyaltyCameraPreview(
            onBack = onBack,
            onManualEntry = onManualEntry,
            onResult = onResult
        )
        return
    }

    // Permission not granted yet (or denied): rationale first, never
    // a dead end — manual entry is always one tap away.
    val activity = context as? android.app.Activity
    val permanentlyDenied = requestedOnce && activity != null &&
        !ActivityCompat.shouldShowRequestPermissionRationale(
            activity, Manifest.permission.CAMERA
        )
    Box(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = stringResource(R.string.loyalty_camera_title),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = stringResource(
                    if (permanentlyDenied) {
                        R.string.loyalty_camera_denied
                    } else {
                        R.string.loyalty_camera_rationale
                    }
                ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(4.dp))
            if (permanentlyDenied) {
                Button(
                    onClick = {
                        context.startActivity(
                            Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts(
                                    "package", context.packageName, null
                                )
                            )
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.open_system_settings))
                }
            } else {
                Button(
                    onClick = {
                        showRationale = false
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.loyalty_camera_allow))
                }
            }
            TextButton(onClick = onManualEntry, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.loyalty_camera_manual))
            }
            TextButton(onClick = onBack, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel))
            }
        }
    }
    // Rationale dialog on first arrival, so the system prompt never
    // appears without explanation. Dismissing it leaves the same
    // choices on the screen behind it.
    if (showRationale && !requestedOnce) {
        AppAlertDialog(
            onDismissRequest = { showRationale = false },
            title = {
                Text(stringResource(R.string.loyalty_camera_title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Text(stringResource(R.string.loyalty_camera_rationale))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRationale = false
                        permissionLauncher.launch(Manifest.permission.CAMERA)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.loyalty_camera_allow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = onManualEntry, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.loyalty_camera_manual), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        )
    }
}

@Composable
private fun LoyaltyCameraPreview(
    onBack: () -> Unit,
    onManualEntry: () -> Unit,
    onResult: (code: String, format: String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var camera by remember { mutableStateOf<Camera?>(null) }
    var torchOn by remember { mutableStateOf(false) }
    var cameraFailed by remember { mutableStateOf(false) }
    // Unbundled ML Kit: true while Play services is still
    // downloading the barcode model (first scan after install).
    var scannerPreparing by remember { mutableStateOf(false) }
    // Deliver exactly one result even if several frames decode.
    val delivered = remember { AtomicBoolean(false) }
    val scanner = remember { createLoyaltyScanner() }
    val analysisExecutor = remember { Executors.newSingleThreadExecutor() }

    // Ask Play services to download the unbundled barcode model
    // now, instead of waiting for the first frame to fail.
    androidx.compose.runtime.LaunchedEffect(Unit) {
        runCatching {
            val client = ModuleInstall.getClient(context)
            client.areModulesAvailable(scanner)
                .addOnSuccessListener { response ->
                    if (!response.areModulesAvailable()) {
                        scannerPreparing = true
                        client.installModules(
                            ModuleInstallRequest.newBuilder()
                                .addApi(scanner).build()
                        )
                    }
                }
        }
    }
    DisposableEffect(Unit) {
        onDispose {
            // Block any in-flight frame from delivering a result
            // after the user has left: a late onResult would write
            // to the previous entry and pop it a second time.
            delivered.set(true)
            // CameraX unbinds itself with the back-stack entry's
            // lifecycle when this screen is popped.
            analysisExecutor.shutdown()
            scanner.close()
        }
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black)
    ) {
        if (cameraFailed) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = stringResource(
                        R.string.loyalty_camera_unavailable
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge
                )
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onManualEntry,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.loyalty_camera_manual))
                }
                TextButton(onClick = onBack, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(
                        text = stringResource(R.string.cancel),
                        color = Color.White
                    )
                }
            }
        } else {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    val previewView = PreviewView(viewContext).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture =
                        ProcessCameraProvider.getInstance(viewContext)
                    providerFuture.addListener({
                        try {
                            val provider = providerFuture.get()
                            val preview = Preview.Builder().build().also {
                                it.setSurfaceProvider(
                                    previewView.surfaceProvider
                                )
                            }
                            val analysis = ImageAnalysis.Builder()
                                .setBackpressureStrategy(
                                    ImageAnalysis
                                        .STRATEGY_KEEP_ONLY_LATEST
                                )
                                .build()
                            analysis.setAnalyzer(analysisExecutor) { proxy ->
                                analyzeLoyaltyFrame(
                                    proxy, scanner, delivered, onResult
                                ) { preparing ->
                                    if (scannerPreparing != preparing) {
                                        scannerPreparing = preparing
                                    }
                                }
                            }
                            provider.unbindAll()
                            camera = provider.bindToLifecycle(
                                lifecycleOwner,
                                CameraSelector.DEFAULT_BACK_CAMERA,
                                preview,
                                analysis
                            )
                        } catch (error: Exception) {
                            cameraFailed = true
                        }
                    }, ContextCompat.getMainExecutor(viewContext))
                    previewView
                }
            )
            // Aim frame + hint. The scanner reads the whole frame;
            // the box only helps the user line the card up.
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .fillMaxWidth(0.78f)
                    .height(220.dp)
                    .border(
                        width = 2.dp,
                        color = Color.White,
                        shape = RoundedCornerShape(16.dp)
                    )
            )
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(
                        if (scannerPreparing) {
                            R.string.loyalty_scan_preparing
                        } else {
                            R.string.loyalty_scan_hint
                        }
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                // Always an escape hatch: if the unbundled model
                // cannot download (offline first scan, no Play
                // services), manual entry must not require backing
                // out and finding Add first.
                TextButton(onClick = onManualEntry, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(
                        text = stringResource(
                            R.string.loyalty_camera_manual
                        ),
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.size(Sizes.IconButtonSize)) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.cancel),
                    tint = Color.White
                )
            }
            Text(
                text = stringResource(R.string.loyalty_scan_title),
                modifier = Modifier.weight(1f),
                color = Color.White,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (camera?.cameraInfo?.hasFlashUnit() == true) {
                IconButton(
                    onClick = {
                        val target = !torchOn
                        torchOn = target
                        // enableTorch is async and can fail (another
                        // app holding the flash); revert the icon
                        // instead of showing a torch that is off.
                        val future = camera?.cameraControl
                            ?.enableTorch(target)
                        future?.addListener({
                            runCatching { future.get() }
                                .onFailure { torchOn = !target }
                        }, ContextCompat.getMainExecutor(context))
                    },
                    modifier = Modifier.size(Sizes.IconButtonSize)
                ) {
                    Icon(
                        imageVector = if (torchOn) {
                            Icons.Filled.FlashOn
                        } else {
                            Icons.Filled.FlashOff
                        },
                        contentDescription = stringResource(
                            if (torchOn) {
                                R.string.loyalty_scan_torch_off
                            } else {
                                R.string.loyalty_scan_torch_on
                            }
                        ),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

private fun createLoyaltyScanner(): BarcodeScanner {
    val options = BarcodeScannerOptions.Builder()
        .setBarcodeFormats(
            Barcode.FORMAT_QR_CODE,
            Barcode.FORMAT_CODE_128,
            Barcode.FORMAT_EAN_13,
            Barcode.FORMAT_EAN_8,
            Barcode.FORMAT_UPC_A,
            Barcode.FORMAT_UPC_E,
            Barcode.FORMAT_CODE_39,
            Barcode.FORMAT_CODE_93,
            Barcode.FORMAT_CODABAR,
            Barcode.FORMAT_ITF,
            Barcode.FORMAT_PDF417,
            Barcode.FORMAT_AZTEC,
            Barcode.FORMAT_DATA_MATRIX
        )
        .build()
    return BarcodeScanning.getClient(options)
}

@OptIn(ExperimentalGetImage::class)
private fun analyzeLoyaltyFrame(
    imageProxy: ImageProxy,
    scanner: BarcodeScanner,
    delivered: AtomicBoolean,
    onResult: (code: String, format: String) -> Unit,
    onPreparingChanged: (Boolean) -> Unit
) {
    val mediaImage = imageProxy.image
    if (mediaImage == null || delivered.get()) {
        imageProxy.close()
        return
    }
    val input = InputImage.fromMediaImage(
        mediaImage, imageProxy.imageInfo.rotationDegrees
    )
    scanner.process(input)
        .addOnSuccessListener { barcodes ->
            onPreparingChanged(false)
            val found = barcodes.firstOrNull {
                !it.rawValue.isNullOrBlank()
            }
            val value = found?.rawValue
            if (found != null && value != null &&
                delivered.compareAndSet(false, true)
            ) {
                onResult(value, loyaltyFormatName(found.format))
            }
        }
        .addOnFailureListener { error ->
            // UNAVAILABLE is ML Kit's "unbundled model not
            // downloaded yet" signal: keep scanning and tell the
            // user the scanner is preparing. Any other failure is
            // not a download wait, so do not claim it is — the
            // normal hint (and manual entry) stays available.
            onPreparingChanged(
                error is MlKitException &&
                    error.errorCode == MlKitException.UNAVAILABLE
            )
        }
        .addOnCompleteListener { imageProxy.close() }
}

/**
 * Stored `barcodeFormat` names. CODE128/EAN13 keep the existing
 * hand-drawn display; QR and the rest render via ZXing. Unknown
 * formats keep their exact content as QR rather than being mangled
 * into a 1D code.
 */
private fun loyaltyFormatName(mlKitFormat: Int): String =
    when (mlKitFormat) {
        Barcode.FORMAT_QR_CODE -> "QR"
        Barcode.FORMAT_CODE_128 -> "CODE128"
        Barcode.FORMAT_EAN_13 -> "EAN13"
        Barcode.FORMAT_EAN_8 -> "EAN8"
        Barcode.FORMAT_UPC_A -> "UPCA"
        Barcode.FORMAT_UPC_E -> "UPCE"
        Barcode.FORMAT_CODE_39 -> "CODE39"
        Barcode.FORMAT_CODE_93 -> "CODE93"
        Barcode.FORMAT_CODABAR -> "CODABAR"
        Barcode.FORMAT_ITF -> "ITF"
        Barcode.FORMAT_PDF417 -> "PDF417"
        Barcode.FORMAT_AZTEC -> "AZTEC"
        Barcode.FORMAT_DATA_MATRIX -> "DATAMATRIX"
        else -> "QR"
    }
