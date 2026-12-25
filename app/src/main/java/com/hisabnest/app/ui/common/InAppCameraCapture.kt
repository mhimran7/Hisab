package com.hisabnest.app.ui.common

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.core.CameraSelector
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.Preview
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.view.PreviewView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.hisabnest.app.R
import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.Sizes
import java.util.concurrent.atomic.AtomicBoolean
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding

/**
 * In-app photo capture (CameraX), shared by Scan receipt,
 * Receipts, Warranty and the AI photo upload.
 *
 * This replaces the external ACTION_IMAGE_CAPTURE intent,
 * which throws SecurityException on Xiaomi/MIUI
 * ("Permission Denial ... OneShotImageCapture ... clip=...")
 * even with ClipData + FLAG_GRANT_WRITE_URI_PERMISSION +
 * per-package grantUriPermission (see [CameraCapture]).
 * Capturing inside the app needs no URI grant to another
 * app at all: CameraX writes the JPEG straight into the
 * same cacheDir/exports file the intent used, and the
 * caller gets the same FileProvider URI as before.
 *
 * The CAMERA permission (already declared for loyalty-card
 * scanning) is asked with a rationale first; denying it —
 * or any camera failure — never crashes and always leaves
 * [onUseGallery] one tap away. Exactly one of [onCaptured]
 * / [onError] fires; plain backing out fires neither.
 */
@Composable
fun InAppCameraCaptureDialog(
    filePrefix: String,
    onCaptured: (Uri) -> Unit,
    onDismiss: () -> Unit,
    onUseGallery: () -> Unit,
    onError: (Throwable) -> Unit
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
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasPermission = granted
        requestedOnce = true
    }

    if (!hasPermission) {
        // Rationale first, never a dead end: gallery and
        // Cancel stay available whether the user allows the
        // camera, denies it, or has it permanently off.
        val activity = context as? Activity
        val permanentlyDenied = requestedOnce && activity != null &&
            !ActivityCompat.shouldShowRequestPermissionRationale(
                activity, Manifest.permission.CAMERA
            )
        AppAlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Text(
                    stringResource(R.string.ai_scan_camera),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column {
                    Text(
                        stringResource(
                            if (permanentlyDenied) {
                                R.string.camera_capture_denied
                            } else {
                                R.string.camera_capture_rationale
                            }
                        )
                    )
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onUseGallery,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Icon(
                            Icons.Filled.PhotoLibrary,
                            contentDescription = null
                        )
                        Spacer(Modifier.size(6.dp))
                        Text(
                            stringResource(R.string.ai_scan_pick),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (permanentlyDenied) {
                            runCatching {
                                context.startActivity(
                                    Intent(
                                        Settings
                                            .ACTION_APPLICATION_DETAILS_SETTINGS,
                                        Uri.fromParts(
                                            "package",
                                            context.packageName,
                                            null
                                        )
                                    )
                                )
                            }
                        } else {
                            permissionLauncher.launch(
                                Manifest.permission.CAMERA
                            )
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(
                        min = Sizes.ButtonHeight
                    ),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(
                            if (permanentlyDenied) {
                                R.string.open_system_settings
                            } else {
                                R.string.loyalty_camera_allow
                            }
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            dismissButton = {
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(
                        min = Sizes.ButtonHeight
                    ),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.cancel),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            },
            tonalElevation = Depth.DialogElevation
        )
        return
    }

    var imageCapture by remember { mutableStateOf<ImageCapture?>(null) }
    var capturing by remember { mutableStateOf(false) }
    // Deliver exactly one outcome, and nothing after the
    // dialog leaves composition (back press, rotation).
    val delivered = remember { AtomicBoolean(false) }
    var boundProvider by remember {
        mutableStateOf<ProcessCameraProvider?>(null)
    }
    var boundPreview by remember { mutableStateOf<Preview?>(null) }
    var boundCapture by remember { mutableStateOf<ImageCapture?>(null) }

    fun fail(error: Throwable) {
        if (delivered.compareAndSet(false, true)) {
            onError(error)
            onDismiss()
        }
    }

    DisposableEffect(Unit) {
        onDispose { delivered.set(true) }
    }
    // The lifecycle owner outlives this dialog, so unbind our
    // use cases explicitly or the camera stays held open.
    DisposableEffect(boundProvider, boundPreview, boundCapture) {
        val provider = boundProvider
        val preview = boundPreview
        val capture = boundCapture
        onDispose {
            if (provider != null && preview != null &&
                capture != null
            ) {
                runCatching { provider.unbind(preview, capture) }
            }
        }
    }

    Dialog(
        onDismissRequest = { if (!capturing) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Lets status/nav/IME insets reach the window
            // (default true reported zero insets, so the
            // keyboard covered the dialog bottom).
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier.fillMaxSize().background(Color.Black)
        ) {
            AndroidView(
                modifier = Modifier.fillMaxSize(),
                factory = { viewContext ->
                    val previewView = PreviewView(viewContext).apply {
                        scaleType = PreviewView.ScaleType.FILL_CENTER
                    }
                    val providerFuture =
                        ProcessCameraProvider.getInstance(viewContext)
                    providerFuture.addListener({
                        // Backed out before the camera was ready:
                        // do not bind (or report) anything now.
                        if (!delivered.get()) {
                            try {
                                val provider = providerFuture.get()
                                if (!provider.hasCamera(
                                        CameraSelector
                                            .DEFAULT_BACK_CAMERA
                                    )
                                ) {
                                    fail(
                                        IllegalStateException(
                                            "no back camera on " +
                                                "this phone"
                                        )
                                    )
                                } else {
                                    val preview =
                                        Preview.Builder().build().also {
                                            it.setSurfaceProvider(
                                                previewView
                                                    .surfaceProvider
                                            )
                                        }
                                    val capture =
                                        ImageCapture.Builder()
                                            .setCaptureMode(
                                                ImageCapture
                                                    .CAPTURE_MODE_MAXIMIZE_QUALITY
                                            )
                                            .setFlashMode(
                                                ImageCapture
                                                    .FLASH_MODE_AUTO
                                            )
                                            .build()
                                    provider.unbindAll()
                                    provider.bindToLifecycle(
                                        lifecycleOwner,
                                        CameraSelector
                                            .DEFAULT_BACK_CAMERA,
                                        preview,
                                        capture
                                    )
                                    boundProvider = provider
                                    boundPreview = preview
                                    boundCapture = capture
                                    imageCapture = capture
                                }
                            } catch (error: Exception) {
                                fail(error)
                            }
                        }
                    }, ContextCompat.getMainExecutor(viewContext))
                    previewView
                }
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = { if (!capturing) onDismiss() },
                    modifier = Modifier.size(Sizes.IconButtonSize)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(
                            R.string.cancel
                        ),
                        tint = Color.White
                    )
                }
                Text(
                    text = stringResource(R.string.ai_scan_camera),
                    modifier = Modifier.weight(1f),
                    color = Color.White,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(
                        R.string.camera_capture_hint
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold
                )
                Button(
                    onClick = {
                        val capture = imageCapture
                        if (capture == null || capturing) {
                            return@Button
                        }
                        capturing = true
                        runCatching {
                            val file = CameraCapture
                                .createCaptureFile(
                                    context, filePrefix
                                )
                            val options = ImageCapture
                                .OutputFileOptions.Builder(file)
                                .build()
                            capture.takePicture(
                                options,
                                ContextCompat.getMainExecutor(
                                    context
                                ),
                                object : ImageCapture
                                    .OnImageSavedCallback {
                                    override fun onImageSaved(
                                        output: ImageCapture
                                            .OutputFileResults
                                    ) {
                                        capturing = false
                                        if (file.length() > 0L) {
                                            if (delivered
                                                    .compareAndSet(
                                                        false, true
                                                    )
                                            ) {
                                                onCaptured(
                                                    CameraCapture
                                                        .uriForFile(
                                                            context,
                                                            file
                                                        )
                                                )
                                                onDismiss()
                                            }
                                        } else {
                                            fail(
                                                IllegalStateException(
                                                    "camera returned " +
                                                        "no photo file"
                                                )
                                            )
                                        }
                                    }

                                    override fun onError(
                                        exception:
                                            ImageCaptureException
                                    ) {
                                        capturing = false
                                        fail(exception)
                                    }
                                }
                            )
                        }.onFailure { error ->
                            capturing = false
                            fail(error)
                        }
                    },
                    enabled = imageCapture != null && !capturing,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (capturing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = null
                        )
                    }
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.ai_scan_camera),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                TextButton(
                    onClick = onUseGallery,
                    enabled = !capturing,
                    modifier = Modifier.heightIn(
                        min = Sizes.ButtonHeight
                    ),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Icon(
                        Icons.Filled.PhotoLibrary,
                        contentDescription = null,
                        tint = Color.White
                    )
                    Spacer(Modifier.size(6.dp))
                    Text(
                        stringResource(R.string.ai_scan_pick),
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
