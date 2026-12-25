package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.CameraCapture
import com.hisabnest.app.ui.common.InAppCameraCaptureDialog
import com.hisabnest.app.ui.common.ZoomableImage
import com.hisabnest.app.ui.common.scrollCue

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.ReceiptEntity
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.formatDate
import java.io.File
import com.hisabnest.app.ui.common.AppAlertDialog
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding

/**
 * Receipts gallery (kit 5.14): photos copied into app storage,
 * linked to records, included in the backup file as attachments.
 */
@Composable
fun ReceiptsScreen(
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onRecordDetail: (String) -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val receipts by lifeViewModel.receipts.collectAsStateWithLifecycle()
    val recent by remember(financeViewModel) {
        financeViewModel.recentRecordsList(50)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var viewing by remember { mutableStateOf<ReceiptEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ReceiptEntity?>(null) }
    var linkTarget by remember { mutableStateOf<ReceiptEntity?>(null) }
    val savedMessage = stringResource(R.string.receipts_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)
    val cameraFailedDetail =
        stringResource(R.string.camera_failed_detail, "%1\$s")

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            lifeViewModel.attachReceipt(uri, null) { ok ->
                onMessage(if (ok) savedMessage else failedMessage)
            }
        }
    }
    // Full-resolution in-app CameraX capture (the old
    // TakePicturePreview only returned a tiny thumbnail, too
    // small to read a receipt, and the external IMAGE_CAPTURE
    // intent throws SecurityException on Xiaomi/MIUI — see
    // InAppCameraCaptureDialog).
    var showCamera by androidx.compose.runtime.saveable
        .rememberSaveable { mutableStateOf(false) }
    if (showCamera) {
        InAppCameraCaptureDialog(
            filePrefix = "receipt-gallery",
            onCaptured = { uri ->
                lifeViewModel.attachReceipt(uri, null) { ok ->
                    onMessage(if (ok) savedMessage else failedMessage)
                }
            },
            onDismiss = { showCamera = false },
            onUseGallery = {
                showCamera = false
                photoPicker.launch(
                    PickVisualMediaRequest(
                        ActivityResultContracts.PickVisualMedia
                            .ImageOnly
                    )
                )
            },
            onError = { failure ->
                onMessage(
                    cameraFailedDetail.replace(
                        "%1\$s",
                        CameraCapture.errorDetail(failure)
                    )
                )
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        ScreenHeader(
            title = stringResource(R.string.receipts_title),
            onBack = onBack,
            actionIcon = {
                AddIconButton(
                    contentDescription = stringResource(
                        R.string.receipts_add
                    ),
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(
                                ActivityResultContracts.PickVisualMedia
                                    .ImageOnly
                            )
                        )
                    }
                )
            }
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = stringResource(R.string.receipts_backup_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton(
                onClick = {
                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia
                                .ImageOnly
                        )
                    )
                },
                modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(12.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.receipts_add_gallery), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            OutlinedButton(
                onClick = { showCamera = true },
                modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(12.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.receipts_add_camera), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Spacer(Modifier.height(12.dp))
        if (receipts.isEmpty()) {
            EmptyStateCard(
                icon = Icons.Filled.Receipt,
                title = stringResource(R.string.receipts_empty_title),
                message = stringResource(
                    R.string.receipts_empty_message
                ),
                cta = stringResource(R.string.receipts_add),
                onCta = {
                    photoPicker.launch(
                        PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia
                                .ImageOnly
                        )
                    )
                }
            )
        } else {
            val receiptsGridState =
                androidx.compose.foundation.lazy.grid.rememberLazyGridState()
            LazyVerticalGrid(
                state = receiptsGridState,
                columns = GridCells.Adaptive(minSize = 150.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
                modifier = Modifier.weight(1f).scrollCue(receiptsGridState)
            ) {
                items(receipts, key = { it.id }, contentType = { "receipts" }) { receipt ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { viewing = receipt },
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                        Column(Modifier.padding(10.dp)) {
                            ReceiptThumbnail(
                                file = lifeViewModel.receiptFile(receipt),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1f)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = receipt.merchant.ifBlank {
                                    formatDate(receipt.createdAt)
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (receipt.recordId != null) {
                                    stringResource(
                                        R.string.receipts_linked_record
                                    )
                                } else {
                                    stringResource(
                                        R.string.receipts_not_linked
                                    )
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    viewing?.let { receipt ->
        ReceiptViewerDialog(
            receipt = receipt,
            file = lifeViewModel.receiptFile(receipt),
            onDismiss = { viewing = null },
            onLink = {
                viewing = null
                linkTarget = receipt
            },
            onUnlink = {
                lifeViewModel.linkReceipt(receipt, null) { ok ->
                    if (ok) {
                        onMessage(savedMessage)
                        viewing = null
                    } else {
                        onMessage(failedMessage)
                    }
                }
            },
            onOpenRecord = {
                val recordId = receipt.recordId
                viewing = null
                if (recordId != null) onRecordDetail(recordId)
            },
            onDelete = {
                viewing = null
                deleteTarget = receipt
            }
        )
    }
    linkTarget?.let { receipt ->
        if (recent.isEmpty()) {
            AppAlertDialog(
                onDismissRequest = { linkTarget = null },
                title = {
                    Text(stringResource(R.string.receipts_choose_record), maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                text = { Text(stringResource(R.string.no_items_yet)) },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { linkTarget = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
        tonalElevation = Depth.DialogElevation
    )
        } else PickerDialog(
            title = stringResource(R.string.receipts_choose_record),
            items = recent,
            itemLabel = { row ->
                val note = row.record.note.ifBlank {
                    row.categoryName ?: row.walletName
                }
                note + " · " + formatDate(row.record.dateTime)
            },
            onDismiss = { linkTarget = null },
            onPick = { row ->
                lifeViewModel.linkReceipt(receipt, row.record.id) { ok ->
                    if (ok) {
                        onMessage(savedMessage)
                        linkTarget = null
                    } else {
                        onMessage(failedMessage)
                        linkTarget = null
                    }
                }
            }
        )
    }
    deleteTarget?.let { receipt ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.receipts_delete),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                lifeViewModel.deleteReceipt(receipt) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteTarget = null
                }
            }
        )
    }
}

/**
 * Bounded in-memory thumbnail cache (about 8 MB) so scrolling a
 * receipt/warranty gallery back and forth does not re-decode the
 * same files. Keyed by path + length + mtime so a replaced photo
 * at the same path is never served stale.
 */
private val receiptThumbCache =
    object : LruCache<String, Bitmap>(8 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

/**
 * Sampled file decode with the long side capped at [maxSide]
 * (power-of-two sampling, so the result is within 2x of the cap).
 * Bounds memory for very large camera photos / panoramas.
 */
internal fun decodeSampledFile(file: File, maxSide: Int): Bitmap? =
    runCatching {
        if (!file.exists()) return@runCatching null
        val bounds = BitmapFactory.Options().apply {
            inJustDecodeBounds = true
        }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return@runCatching null
        }
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) /
            (sample * 2) >= maxSide
        ) {
            sample *= 2
        }
        BitmapFactory.decodeFile(
            file.absolutePath,
            BitmapFactory.Options().apply { inSampleSize = sample }
        )
    }.getOrNull()

@Composable
fun ReceiptThumbnail(file: File, modifier: Modifier = Modifier) {
    // Stat once per path (not per recomposition); decode off the
    // main thread so first composition/scroll never janks, and
    // serve repeats from the cache above.
    val cacheKey = remember(file.absolutePath) {
        file.absolutePath + "|" + file.length() + "|" +
            file.lastModified()
    }
    val decoded = produceState<Pair<Boolean, Bitmap?>>(
        initialValue = receiptThumbCache.get(cacheKey)
            ?.let { true to it } ?: (false to null),
        cacheKey
    ) {
        val cached = receiptThumbCache.get(cacheKey)
        if (cached != null) {
            value = true to cached
        } else {
            val bitmap = kotlinx.coroutines.withContext(
                kotlinx.coroutines.Dispatchers.IO
            ) {
                // ~512-1024px long side: sharp for grid/detail
                // thumbnails, light for a full gallery.
                decodeSampledFile(file, maxSide = 512)
            }
            if (bitmap != null) {
                receiptThumbCache.put(cacheKey, bitmap)
            }
            value = true to bitmap
        }
    }.value
    val bitmap = decoded.second
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = stringResource(R.string.receipts_view),
            modifier = modifier,
            contentScale = ContentScale.Crop
        )
    } else {
        Box(
            modifier = modifier.background(
                MaterialTheme.colorScheme.surfaceVariant
            ),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (decoded.first) {
                    stringResource(R.string.receipts_missing_file)
                } else {
                    ""
                },
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(8.dp)
            )
        }
    }
}

/** Full-screen receipt viewer with pinch zoom and pan. */
@Composable
private fun ReceiptViewerDialog(
    receipt: ReceiptEntity,
    file: File,
    onDismiss: () -> Unit,
    onLink: () -> Unit,
    onUnlink: () -> Unit,
    onOpenRecord: () -> Unit,
    onDelete: () -> Unit
) {
    // Decode off the main thread so opening the viewer never janks.
    val bitmap = androidx.compose.runtime.produceState<android.graphics.Bitmap?>(
        null, file.absolutePath, file.length()
    ) {
        value = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching {
                // Cap the long side (sampled) so a huge camera
                // photo cannot OOM the viewer; still sharp zoomed.
                decodeSampledFile(file, maxSide = 2048)
            }.getOrNull()
        }
    }.value
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Lets status/nav/IME insets reach the window
            // (default true reported zero insets, so the
            // keyboard covered the dialog bottom).
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(
                Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(16.dp)
            ) {
                ScreenHeader(
                    title = receipt.merchant.ifBlank {
                        stringResource(R.string.receipts_view)
                    },
                    onBack = onDismiss
                )
                Spacer(Modifier.height(12.dp))
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .background(Color.Black),
                    contentAlignment = Alignment.Center
                ) {
                    if (bitmap != null) {
                        ZoomableImage(bitmap = bitmap, contentDescription = stringResource(R.string.receipts_view), modifier = Modifier.fillMaxSize())
                    } else {
                        Text(
                            text = stringResource(
                                R.string.receipts_missing_file
                            ),
                            color = Color.White
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (receipt.recordId != null) {
                        Button(
                            onClick = onOpenRecord,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(
                                    R.string.receipts_linked_record
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onUnlink,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(R.string.receipts_unlink),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    } else {
                        Button(
                            onClick = onLink,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(R.string.receipts_link),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    TextButton(
                        onClick = onDelete,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
