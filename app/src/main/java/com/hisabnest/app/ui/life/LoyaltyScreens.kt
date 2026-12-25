package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.scrollCue

import com.hisabnest.app.ui.common.CuedLazyColumn
import com.hisabnest.app.ui.common.adaptiveListMaxHeight

import android.app.Activity
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CardMembership
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.produceState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.LoyaltyCardEntity
import com.hisabnest.app.domain.BarcodeMath
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.theme.Sizes
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.MultiFormatWriter
import com.hisabnest.app.ui.common.AppAlertDialog
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding

/**
 * Loyalty cards (kit 5.13). Cards are added by scanning the card's
 * QR/barcode (CameraX + ML Kit, see LoyaltyScanScreen) or
 * by typing the number by hand — manual entry always works, camera
 * permission or not. A scan only prefills the editor; nothing is
 * saved until the user reviews and taps Save. Code 128 / EAN-13
 * keep the hand-drawn display; QR and other scanned formats render
 * via ZXing. Shown full-screen at maximum brightness for the
 * counter scanner.
 */
@Composable
fun LoyaltyCardsScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onScan: () -> Unit = {},
    scannedCode: String? = null,
    scannedFormat: String? = null,
    manualEntryRequested: Boolean = false,
    onScanConsumed: () -> Unit = {},
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val cards by lifeViewModel.loyaltyCards.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LoyaltyCardEntity?>(null) }
    var showing by remember { mutableStateOf<LoyaltyCardEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<LoyaltyCardEntity?>(null) }
    // Editor prefilled from a scan, and a scan that matched a card
    // already saved (duplicate check before opening the editor).
    var scannedPrefill by remember {
        mutableStateOf<LoyaltyCardEntity?>(null)
    }
    var duplicateOf by remember {
        mutableStateOf<LoyaltyCardEntity?>(null)
    }
    var pendingScan by remember {
        mutableStateOf<Pair<String, String>?>(null)
    }

    LaunchedEffect(scannedCode, scannedFormat) {
        val code = scannedCode ?: return@LaunchedEffect
        val format = scannedFormat ?: "QR"
        onScanConsumed()
        val existing = cards.firstOrNull {
            it.cardNumber == code ||
                (format != "QR" &&
                    it.cardNumber.trim() == code.trim())
        }
        if (existing != null) {
            pendingScan = code to format
            duplicateOf = existing
        } else {
            scannedPrefill = LoyaltyCardEntity(
                id = "", storeName = "", cardNumber = code,
                barcodeFormat = format, createdAt = 0, updatedAt = 0
            )
        }
    }
    LaunchedEffect(manualEntryRequested) {
        if (manualEntryRequested) {
            onScanConsumed()
            adding = true
        }
    }
    val savedMessage = stringResource(R.string.loyalty_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.loyalty_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.loyalty_add
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        item {
            Text(
                text = stringResource(R.string.loyalty_scan_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        item {
            Button(
                onClick = onScan,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(12.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Icon(
                    imageVector = Icons.Filled.QrCodeScanner,
                    contentDescription = null
                )
                Spacer(Modifier.width(8.dp))
                Text(stringResource(R.string.loyalty_scan))
            }
        }
        if (cards.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.CardMembership,
                    title = stringResource(R.string.loyalty_empty_title),
                    message = stringResource(
                        R.string.loyalty_empty_message
                    ),
                    cta = stringResource(R.string.loyalty_add),
                    onCta = { adding = true }
                )
            }
        }
        items(cards, key = { it.id }, contentType = { "cards" }) { card ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showing = card },
                shape = RoundedCornerShape(18.dp),
                // Darkened so white text stays readable on light
                // user-chosen card colours.
                color = androidx.compose.ui.graphics.lerp(
                    parseColorHex(card.colorHex),
                    Color.Black,
                    0.38f
                ),
        border = cardBorder()
    ) {
                Column(Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = card.storeName,
                            modifier = Modifier.weight(1f),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (card.favorite) {
                            Icon(
                                imageVector = Icons.Filled.Star,
                                contentDescription = stringResource(
                                    R.string.loyalty_favorite
                                ),
                                tint = Color.White
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = card.cardNumber,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (card.note.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = card.note,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color.White,
                        border = cardBorder()
                    ) {
                        BarcodeView(
                            card = card,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(64.dp)
                                .padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Row {
                        TextButton(onClick = { showing = card }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(
                                    R.string.loyalty_show
                                ),
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { editing = card }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(R.string.edit),
                                color = Color.White
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        TextButton(onClick = { deleteTarget = card }, modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                            Text(
                                text = stringResource(R.string.delete),
                                color = Color.White
                            , maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }

    if (adding) {
        LoyaltyCardEditorDialog(
            card = LoyaltyCardEntity(
                id = "", storeName = "", cardNumber = "",
                createdAt = 0, updatedAt = 0
            ),
            onDismiss = { adding = false },
            onSave = { toSave, done ->
                lifeViewModel.saveLoyaltyCard(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    adding = false
                    }
                }
            }
        )
    }
    editing?.let { card ->
        LoyaltyCardEditorDialog(
            card = card,
            onDismiss = { editing = null },
            onSave = { toSave, done ->
                lifeViewModel.saveLoyaltyCard(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    editing = null
                    }
                }
            }
        )
    }
    scannedPrefill?.let { prefill ->
        LoyaltyCardEditorDialog(
            card = prefill,
            onDismiss = { scannedPrefill = null },
            onSave = { toSave, done ->
                lifeViewModel.saveLoyaltyCard(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                        scannedPrefill = null
                    }
                }
            }
        )
    }
    duplicateOf?.let { existing ->
        AppAlertDialog(
            onDismissRequest = {
                duplicateOf = null
                pendingScan = null
            },
            title = {
                Text(
                    stringResource(
                        R.string.loyalty_scan_duplicate_title
                    ), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Text(
                    stringResource(
                        R.string.loyalty_scan_duplicate_message,
                        existing.storeName
                    )
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        duplicateOf = null
                        pendingScan = null
                        showing = existing
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(
                            R.string.loyalty_scan_duplicate_show
                        ), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            val pending = pendingScan
                            duplicateOf = null
                            pendingScan = null
                            if (pending != null) {
                                scannedPrefill = LoyaltyCardEntity(
                                    id = "", storeName = "",
                                    cardNumber = pending.first,
                                    barcodeFormat = pending.second,
                                    createdAt = 0, updatedAt = 0
                                )
                            }
                        },
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                R.string.loyalty_scan_duplicate_add_anyway
                            ), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    TextButton(
                        onClick = {
                            duplicateOf = null
                            pendingScan = null
                        },
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }
    deleteTarget?.let { card ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.loyalty_delete),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                lifeViewModel.deleteLoyaltyCard(card) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteTarget = null
                }
            }
        )
    }
    showing?.let { card ->
        BarcodeFullScreen(card = card, onClose = { showing = null })
    }
}

/** True for square 2D codes (QR, Aztec, Data Matrix). */
private fun isTwoDimensional(format: String): Boolean =
    format == "QR" || format == "AZTEC" || format == "DATAMATRIX"

/** ZXing format for stored names other than the hand-drawn two. */
private fun zxingFormat(format: String): BarcodeFormat? =
    when (format) {
        "QR" -> BarcodeFormat.QR_CODE
        "EAN8" -> BarcodeFormat.EAN_8
        "UPCA" -> BarcodeFormat.UPC_A
        "UPCE" -> BarcodeFormat.UPC_E
        "CODE39" -> BarcodeFormat.CODE_39
        "CODE93" -> BarcodeFormat.CODE_93
        "CODABAR" -> BarcodeFormat.CODABAR
        "ITF" -> BarcodeFormat.ITF
        "PDF417" -> BarcodeFormat.PDF_417
        "AZTEC" -> BarcodeFormat.AZTEC
        "DATAMATRIX" -> BarcodeFormat.DATA_MATRIX
        else -> null
    }

/** Bounded cache of rendered barcode bitmaps (about 4 MB). */
private val barcodeBitmapCache =
    object : LruCache<String, Bitmap>(4 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.byteCount / 1024).coerceAtLeast(1)
    }

/**
 * Renders a QR/other-format code to a bitmap with ZXing, or null
 * when the content cannot be encoded in that format (wrong length,
 * bad check digit, too much data for a QR code, ...).
 */
private fun zxingBitmap(
    format: String,
    content: String
): Bitmap? {
    val barcodeFormat = zxingFormat(format) ?: return null
    if (content.isBlank()) return null
    return try {
        val twoDimensional = isTwoDimensional(format)
        val width = if (twoDimensional) 640 else 1024
        val height = if (twoDimensional) 640 else 256
        val matrix = MultiFormatWriter().encode(
            content,
            barcodeFormat,
            width,
            height,
            mapOf(
                EncodeHintType.CHARACTER_SET to "UTF-8",
                EncodeHintType.MARGIN to if (twoDimensional) 1 else 8
            )
        )
        val pixels = IntArray(matrix.width * matrix.height)
        for (y in 0 until matrix.height) {
            for (x in 0 until matrix.width) {
                pixels[y * matrix.width + x] =
                    if (matrix[x, y]) {
                        android.graphics.Color.BLACK
                    } else {
                        android.graphics.Color.WHITE
                    }
            }
        }
        Bitmap.createBitmap(
            pixels, matrix.width, matrix.height,
            Bitmap.Config.ARGB_8888
        )
    } catch (error: Exception) {
        null
    }
}

/** Cheap encode test (tiny matrix) for editor validation. */
private fun canEncodeLoyaltyCode(
    format: String,
    content: String
): Boolean {
    val barcodeFormat = zxingFormat(format) ?: return false
    return try {
        MultiFormatWriter().encode(
            content, barcodeFormat, 1, 1,
            mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        )
        true
    } catch (error: Exception) {
        false
    }
}

/**
 * Normalizes/validates a card number for [format]: the value to
 * store, or null when invalid. QR content is kept exactly as
 * scanned/typed (spaces can be part of it); 1D codes are trimmed.
 */
private fun normalizeLoyaltyCode(
    format: String,
    number: String
): String? = when (format) {
    "EAN13" -> BarcodeMath.normalizeEan13(number.trim())
    "CODE128" -> number.trim().takeIf {
        BarcodeMath.code128Modules(it) != null
    }
    "QR" -> number.takeIf {
        it.isNotBlank() && canEncodeLoyaltyCode("QR", it)
    }
    else -> number.trim().takeIf {
        it.isNotEmpty() && canEncodeLoyaltyCode(format, it)
    }
}

/**
 * Draws the card code on a white background. Code 128 / EAN-13 use
 * the existing hand-drawn renderer unchanged; QR and other scanned
 * formats render via ZXing (2D codes stay square, centred).
 */
@Composable
fun BarcodeView(card: LoyaltyCardEntity, modifier: Modifier = Modifier) {
    if (card.barcodeFormat != "CODE128" &&
        card.barcodeFormat != "EAN13"
    ) {
        // ZXing encoding is CPU work: cache it (cards repeat in
        // the list, detail and full-screen views) and encode off
        // the main thread so scrolling the card list never janks.
        val barcodeKey = card.barcodeFormat + "|" + card.cardNumber
        val bitmap = produceState<Bitmap?>(
            initialValue = barcodeBitmapCache.get(barcodeKey),
            barcodeKey
        ) {
            value = barcodeBitmapCache.get(barcodeKey)
                ?: kotlinx.coroutines.withContext(
                    kotlinx.coroutines.Dispatchers.Default
                ) {
                    zxingBitmap(card.barcodeFormat, card.cardNumber)
                }?.also { barcodeBitmapCache.put(barcodeKey, it) }
        }.value
        Box(
            modifier = modifier.background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            if (bitmap != null) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = null,
                    contentScale = ContentScale.FillBounds,
                    modifier = if (isTwoDimensional(card.barcodeFormat)) {
                        Modifier.fillMaxHeight().aspectRatio(1f)
                    } else {
                        Modifier.fillMaxSize()
                    }
                )
            }
        }
        return
    }
    val modules = remember(card.cardNumber, card.barcodeFormat) {
        if (card.barcodeFormat == "EAN13") {
            BarcodeMath.normalizeEan13(card.cardNumber)
                ?.let { BarcodeMath.ean13Modules(it) }
        } else {
            BarcodeMath.code128Modules(card.cardNumber)
        }
    }
    Canvas(modifier.background(Color.White)) {
        if (modules == null) return@Canvas
        val quietModules = 10
        val totalModules = modules.length + quietModules * 2
        val moduleWidth = size.width / totalModules
        var x = quietModules * moduleWidth
        for (module in modules) {
            if (module == '1') {
                drawRect(
                    color = Color.Black,
                    topLeft = Offset(x, 0f),
                    size = Size(moduleWidth + 0.5f, size.height)
                )
            }
            x += moduleWidth
        }
    }
}

/** Full-screen barcode at maximum brightness; restores on close. */
@Composable
private fun BarcodeFullScreen(
    card: LoyaltyCardEntity,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    DisposableEffect(card.id) {
        val activity = context as? Activity
        val window = activity?.window
        val previous = window?.attributes?.screenBrightness ?: -1f
        if (window != null) {
            val attributes = window.attributes
            attributes.screenBrightness = 1f
            window.attributes = attributes
        }
        onDispose {
            if (window != null) {
                val attributes = window.attributes
                attributes.screenBrightness = previous
                window.attributes = attributes
            }
        }
    }
    Dialog(
        onDismissRequest = onClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            // Lets status/nav/IME insets reach the window
            // (default true reported zero insets, so the
            // keyboard covered the dialog bottom).
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.White)
                .statusBarsPadding()
                .navigationBarsPadding()
                .pressClickable(onClick = onClose),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = card.storeName,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold,
                    color = HisabColors.Ink
                )
                Spacer(Modifier.height(20.dp))
                BarcodeView(
                    card = card,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(
                            if (isTwoDimensional(card.barcodeFormat)) {
                                300.dp
                            } else {
                                180.dp
                            }
                        )
                )
                Spacer(Modifier.height(16.dp))
                Text(
                    text = card.cardNumber,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = HisabColors.Ink
                )
                Spacer(Modifier.height(24.dp))
                Text(
                    text = stringResource(R.string.loyalty_tap_close),
                    style = MaterialTheme.typography.bodyMedium,
                    color = HisabColors.Muted
                )
            }
        }
    }
}

/** Display name for scanned formats without a translated label. */
private fun loyaltyFormatLabel(format: String): String =
    when (format) {
        "EAN8" -> "EAN-8"
        "UPCA" -> "UPC-A"
        "UPCE" -> "UPC-E"
        "CODE39" -> "Code 39"
        "CODE93" -> "Code 93"
        "CODABAR" -> "Codabar"
        "ITF" -> "ITF"
        "PDF417" -> "PDF417"
        "AZTEC" -> "Aztec"
        "DATAMATRIX" -> "Data Matrix"
        else -> format
    }

@Composable
private fun LoyaltyCardEditorDialog(
    card: LoyaltyCardEntity,
    onDismiss: () -> Unit,
    onSave: (LoyaltyCardEntity, (Boolean) -> Unit) -> Unit
) {
    var storeName by remember(card.id, card.cardNumber) {
        mutableStateOf(card.storeName)
    }
    var number by remember(card.id, card.cardNumber) {
        mutableStateOf(card.cardNumber)
    }
    var format by remember(card.id, card.barcodeFormat) {
        mutableStateOf(card.barcodeFormat)
    }
    var colorHex by remember(card.id) { mutableStateOf(card.colorHex) }
    var note by remember(card.id) { mutableStateOf(card.note) }
    var favorite by remember(card.id) { mutableStateOf(card.favorite) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editorListState = rememberLazyListState()
    LaunchedEffect(error) {
        if (error != null) editorListState.animateScrollToItem(0)
    }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val eanInvalid = stringResource(R.string.loyalty_ean_invalid)
    val code128Invalid = stringResource(R.string.loyalty_code128_invalid)
    val qrInvalid = stringResource(R.string.loyalty_qr_invalid)
    val formatInvalid = stringResource(R.string.loyalty_format_invalid)
    // QR / Code 128 / EAN-13 always offered; a scanned other format
    // (EAN-8, UPC-A, ...) gets its own chip so it stays selected.
    val formatOptions = listOfNotNull(
        "QR" to stringResource(R.string.loyalty_format_qr),
        "CODE128" to stringResource(R.string.loyalty_format_code128),
        "EAN13" to stringResource(R.string.loyalty_format_ean13),
        if (format in listOf("QR", "CODE128", "EAN13")) {
            null
        } else {
            format to loyaltyFormatLabel(format)
        }
    )

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (card.id.isBlank()) {
                        R.string.loyalty_add
                    } else {
                        R.string.loyalty_edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            LazyColumn(
                state = editorListState,
                modifier = Modifier
                    .heightIn(max = adaptiveListMaxHeight())
                    .scrollCue(editorListState, showScrollbar = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (error != null) {
                    item { LifeErrorText(error) }
                }
                item {
                    LifeTextField(
                        value = storeName,
                        onValueChange = { storeName = it },
                        label = stringResource(R.string.loyalty_store)
                    )
                }
                item {
                    LifeTextField(
                        value = number,
                        onValueChange = { number = it },
                        label = stringResource(R.string.loyalty_number)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.loyalty_format),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        formatOptions.forEach { (key, label) ->
                            val selected = format == key
                            Surface(
                                modifier = Modifier.weight(1f),
                                shape = RoundedCornerShape(12.dp),
                                color = if (selected) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                onClick = { format = key },
        border = cardBorder()
    ) {
                                Text(
                                    text = label,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = Sizes.ButtonHeight)
                                        .padding(
                                            vertical = 12.dp,
                                            horizontal = 4.dp
                                        ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    }
                                )
                            }
                        }
                    }
                    if (format == "EAN13" || format == "QR") {
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = stringResource(
                                if (format == "EAN13") {
                                    R.string.loyalty_ean_hint
                                } else {
                                    R.string.loyalty_qr_hint
                                }
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onSurfaceVariant
                        )
                    }
                }
                if (number.isNotBlank() &&
                    normalizeLoyaltyCode(format, number) != null
                ) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = Color.White,
                            border = cardBorder()
                        ) {
                            BarcodeView(
                                card = card.copy(
                                    cardNumber = number,
                                    barcodeFormat = format
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(
                                        if (isTwoDimensional(format)) {
                                            150.dp
                                        } else {
                                            72.dp
                                        }
                                    )
                                    .padding(
                                        horizontal = 12.dp,
                                        vertical = 8.dp
                                    )
                            )
                        }
                    }
                }
                item {
                    ColorPickerRow(
                        selectedHex = colorHex,
                        onPick = { colorHex = it }
                    )
                }
                item {
                    LifeTextField(
                        value = note,
                        onValueChange = { note = it },
                        label = stringResource(R.string.note)
                    )
                }
                item {
                    LifeSwitchRow(
                        title = stringResource(R.string.loyalty_favorite),
                        checked = favorite,
                        onCheckedChange = { favorite = it }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    val normalized =
                        normalizeLoyaltyCode(format, number)
                    when {
                        storeName.isBlank() || number.isBlank() ->
                            error = nameRequired
                        normalized == null -> error = when (format) {
                            "EAN13" -> eanInvalid
                            "CODE128" -> code128Invalid
                            "QR" -> qrInvalid
                            else -> formatInvalid
                        }
                        else -> { saving = true; error = null; onSave(
                            card.copy(
                                storeName = storeName.trim(),
                                cardNumber = normalized,
                                barcodeFormat = format,
                                colorHex = colorHex,
                                note = note.trim(),
                                favorite = favorite
                            )
                        ) { ok ->
                                saving = false
                                if (!ok) error = failedMessage
                            } }
                    }
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !saving, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}
