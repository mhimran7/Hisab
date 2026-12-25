package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.common.CameraCapture
import com.hisabnest.app.ui.common.InAppCameraCaptureDialog
import com.hisabnest.app.ui.common.ZoomableImage
import com.hisabnest.app.ui.common.pressClickable

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.Sizes

import androidx.compose.foundation.layout.wrapContentHeight

import com.hisabnest.app.ui.common.CuedLazyColumn

import com.hisabnest.app.ui.common.verticalScrollWithCue

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DocumentScanner
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.PlaceEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.data.local.WarrantyEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.domain.WarrantyMath
import com.hisabnest.app.domain.WarrantyStatus
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.ai.AiViewModel
import com.hisabnest.app.ui.ai.ConsentDialog
import com.hisabnest.app.ui.ai.aiErrorMessage
import com.hisabnest.app.ui.common.DebtDatePickerDialog
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.FilterChipRow
import com.hisabnest.app.ui.common.SortMenuButton
import com.hisabnest.app.ui.common.PickerDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.minorToInput
import com.hisabnest.app.ui.common.parseAmountMinor
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hisabnest.app.ui.common.AppAlertDialog
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsPadding

/**
 * Smart warranty tracker: protected-value summary, status filters
 * (all/active/expiring/expired) and sorting, claim helper (shop
 * contact from the linked record or People, serial copy, photo
 * view/share), receipt-scan auto-fill and linked-record suggestions
 * in the editor (suggestions only fill the form — saving is always
 * the user's tap), duplicate warning, and user-chosen reminder
 * offsets. Expiry is computed (purchase + months); nothing here
 * changes money records.
 */
@Composable
fun WarrantyScreen(
    financeViewModel: FinanceViewModel,
    settings: AppSettings,
    hideBalance: Boolean,
    mainCurrency: String,
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel(),
    aiViewModel: AiViewModel = hiltViewModel()
) {
    val warranties by lifeViewModel.warranties.collectAsStateWithLifecycle()
    val loaded by lifeViewModel.warrantiesLoaded.collectAsStateWithLifecycle()
    val contacts by lifeViewModel.contacts.collectAsStateWithLifecycle()
    val places by lifeViewModel.places.collectAsStateWithLifecycle()
    val recent by remember(financeViewModel) {
        financeViewModel.recentRecordsList(200)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    var search by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf("ALL") }
    var sort by remember { mutableStateOf("EXPIRY") }
    var editorTarget by remember { mutableStateOf<WarrantyEntity?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<WarrantyEntity?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var deleting by remember { mutableStateOf(false) }
    var viewingPhoto by remember { mutableStateOf<WarrantyEntity?>(null) }
    var claimTarget by remember { mutableStateOf<WarrantyEntity?>(null) }
    val savedMessage = stringResource(R.string.warranty_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)
    val now = remember(warranties) { System.currentTimeMillis() }
    val recentExpenses = remember(recent) {
        recent.filter { it.record.type == "EXPENSE" }
    }

    fun expiryOf(warranty: WarrantyEntity): Long =
        WarrantyMath.expiryDate(
            warranty.purchaseDate, warranty.warrantyMonths
        )

    val summary = remember(warranties, now) {
        WarrantyMath.summarize(
            warranties.map { warranty ->
                WarrantyMath.SummaryInput(
                    expiryMillis = expiryOf(warranty),
                    priceMinor = warranty.priceMinor,
                    currency = warranty.currency
                )
            },
            now
        )
    }

    val visible = remember(warranties, filter, search, sort, now) {
        warranties
        .filter { warranty ->
            val status = WarrantyMath.status(expiryOf(warranty), now)
            when (filter) {
                "ACTIVE" -> status != WarrantyStatus.EXPIRED
                "EXPIRING" -> status == WarrantyStatus.EXPIRING_SOON
                "EXPIRED" -> status == WarrantyStatus.EXPIRED
                else -> true
            }
        }
        .filter { warranty ->
            search.isBlank() ||
                warranty.productName.contains(search, ignoreCase = true) ||
                warranty.brandModel.contains(search, ignoreCase = true) ||
                warranty.shopName.contains(search, ignoreCase = true) ||
                warranty.serialNumber.contains(search, ignoreCase = true) ||
                warranty.note.contains(search, ignoreCase = true)
        }
        .sortedWith(
            when (sort) {
                "EXPIRY_LATE" -> compareByDescending<WarrantyEntity> {
                    expiryOf(it)
                }
                "NEWEST" -> compareByDescending<WarrantyEntity> {
                    it.purchaseDate
                }
                "PRICE" -> compareByDescending<WarrantyEntity> {
                    it.priceMinor ?: -1L
                }
                "NAME" -> compareBy<WarrantyEntity> {
                    it.productName.lowercase()
                }
                else -> compareBy<WarrantyEntity> { warranty ->
                    if (WarrantyMath.status(expiryOf(warranty), now) ==
                        WarrantyStatus.EXPIRED
                    ) 1 else 0
                }.thenBy { warranty ->
                    val expiry = expiryOf(warranty)
                    if (WarrantyMath.status(expiry, now) ==
                        WarrantyStatus.EXPIRED
                    ) -expiry else expiry
                }
            }
        )
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(20.dp))
        ScreenHeader(
            title = stringResource(R.string.warranty_title),
            onBack = onBack,
            actionIcon = {
                AddIconButton(
                    contentDescription = stringResource(R.string.warranty_add),
                    onClick = {
                        editorTarget = null
                        showEditor = true
                    }
                )
            }
        )
        Spacer(Modifier.height(12.dp))
        if (loaded && warranties.isNotEmpty()) {
            WarrantySummaryCard(
                summary = summary,
                mainCurrency = mainCurrency,
                hideBalance = hideBalance,
                onFilter = { filter = it }
            )
            Spacer(Modifier.height(12.dp))
        }
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text(stringResource(R.string.warranty_search_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.height(10.dp))
        FilterChipRow(
            options = listOf(
                "ALL" to stringResource(R.string.all),
                "ACTIVE" to stringResource(R.string.warranty_filter_active),
                "EXPIRING" to stringResource(
                    R.string.warranty_filter_expiring
                ),
                "EXPIRED" to stringResource(R.string.warranty_filter_expired)
            ),
            selectedKey = filter,
            onSelect = { filter = it },
            scrollable = true
        )
        Spacer(Modifier.height(8.dp))
        SortMenuButton(
            options = listOf(
                "EXPIRY" to stringResource(R.string.warranty_sort_expiry),
                "EXPIRY_LATE" to stringResource(
                    R.string.warranty_sort_expiry_late
                ),
                "NEWEST" to stringResource(R.string.warranty_sort_newest),
                "PRICE" to stringResource(R.string.warranty_sort_price),
                "NAME" to stringResource(R.string.warranty_sort_name)
            ),
            selectedKey = sort,
            onSelect = { sort = it }
        )
        Spacer(Modifier.height(12.dp))
        when {
            !loaded -> {
                Box(
                    Modifier.fillMaxWidth().padding(top = 48.dp),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator() }
            }
            warranties.isEmpty() -> {
                EmptyStateCard(
                    icon = Icons.Filled.VerifiedUser,
                    title = stringResource(R.string.warranty_empty_title),
                    message = stringResource(
                        R.string.warranty_empty_message
                    ),
                    cta = stringResource(R.string.warranty_add),
                    onCta = {
                        editorTarget = null
                        showEditor = true
                    }
                )
            }
            visible.isEmpty() -> {
                Text(
                    text = stringResource(R.string.warranty_no_results),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            }
            else -> {
                CuedLazyColumn(
                    verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing),
                    modifier = Modifier.fillMaxSize()
                ) {
                    items(visible, key = { it.id }, contentType = { "visible" }) { warranty ->
                        WarrantyCard(
                            warranty = warranty,
                            now = now,
                            hideBalance = hideBalance,
                            photoFile = lifeViewModel
                                .warrantyPhotoFile(warranty),
                            onClick = {
                                editorTarget = warranty
                                showEditor = true
                            },
                            onPhotoClick = { viewingPhoto = warranty },
                            onClaim = { claimTarget = warranty },
                            onDelete = {
                                deleteError = null
                                deleteTarget = warranty
                            }
                        )
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }

    if (showEditor) {
        WarrantyEditorDialog(
            existing = editorTarget,
            settings = settings,
            mainCurrency = mainCurrency,
            recentExpenses = recentExpenses,
            contacts = contacts,
            places = places,
            allWarranties = warranties,
            aiViewModel = aiViewModel,
            photoFile = editorTarget?.let {
                lifeViewModel.warrantyPhotoFile(it)
            },
            onOffsetsChange = { offsets ->
                lifeViewModel.setWarrantyReminderOffsets(offsets)
            },
            onConsentGiven = { lifeViewModel.setAiConsentGiven(true) },
            onDismiss = { showEditor = false },
            onSave = { warranty, photoUri, photoBitmap, removePhoto, done ->
                lifeViewModel.saveWarranty(
                    warranty, photoUri, photoBitmap, removePhoto
                ) { ok ->
                    if (ok) {
                        showEditor = false
                        onMessage(savedMessage)
                    }
                    done(ok)
                }
            }
        )
    }

    deleteTarget?.let { warranty ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.warranty_delete_confirm),
            error = deleteError,
            confirmEnabled = !deleting,
            onDismiss = { if (!deleting) deleteTarget = null },
            onConfirm = {
                if (deleting) return@ConfirmDeleteDialog
                deleting = true
                lifeViewModel.deleteWarranty(warranty) { ok ->
                    deleting = false
                    if (ok) {
                        deleteTarget = null
                        onMessage(deletedMessage)
                    } else {
                        deleteError = failedMessage
                    }
                }
            }
        )
    }

    claimTarget?.let { warranty ->
        val linked = recentExpenses.firstOrNull {
            it.record.id == warranty.recordId
        }
        WarrantyClaimDialog(
            warranty = warranty,
            now = now,
            hideBalance = hideBalance,
            photoFile = lifeViewModel.warrantyPhotoFile(warranty),
            shopContact = resolveShopContact(
                warranty, linked, contacts
            ),
            shopPlace = places.firstOrNull { place ->
                WarrantyMath.normalizeKey(place.name).isNotEmpty() &&
                    WarrantyMath.normalizeKey(place.name) ==
                    WarrantyMath.normalizeKey(warranty.shopName)
            },
            onViewPhoto = {
                claimTarget = null
                viewingPhoto = warranty
            },
            onMessage = onMessage,
            onDismiss = { claimTarget = null }
        )
    }

    viewingPhoto?.let { warranty ->
        val file = lifeViewModel.warrantyPhotoFile(warranty)
        if (file != null) {
            WarrantyPhotoDialog(
                title = warranty.productName,
                file = file,
                onMessage = onMessage,
                onDismiss = { viewingPhoto = null }
            )
        }
    }
}

/**
 * Shop contact for a claim: the linked record's contact first, else
 * a People contact whose name matches the shop name. Null when the
 * app has no phone for the shop — the claim helper says so honestly.
 */
internal fun resolveShopContact(
    warranty: WarrantyEntity,
    linked: RecordListRow?,
    contacts: List<ContactEntity>
): ContactEntity? {
    linked?.record?.contactId?.let { contactId ->
        contacts.firstOrNull { it.id == contactId }?.let { return it }
    }
    val shopKey = WarrantyMath.normalizeKey(warranty.shopName)
    if (shopKey.isEmpty()) return null
    return contacts.firstOrNull { contact ->
        WarrantyMath.normalizeKey(contact.name) == shopKey
    }
}

@Composable
private fun WarrantySummaryCard(
    summary: WarrantyMath.WarrantySummary,
    mainCurrency: String,
    hideBalance: Boolean,
    onFilter: (String) -> Unit = {}
) {
    LifeCard {
        Text(
            text = stringResource(R.string.warranty_summary_title),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(4.dp))
        if (summary.protectedByCurrency.isEmpty()) {
            Text(
                text = stringResource(R.string.warranty_summary_no_price),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        } else {
            val ordered = summary.protectedByCurrency.entries
                .sortedByDescending { it.key == mainCurrency }
            Text(
                text = ordered.joinToString(" · ") { (currency, minor) ->
                    Money(minor, currency).display(hideBalance)
                },
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            val expiring = summary.expiringByCurrency.entries
                .sortedByDescending { it.key == mainCurrency }
            if (expiring.isNotEmpty()) {
                Text(
                    text = stringResource(
                        R.string.warranty_summary_expiring,
                        expiring.joinToString(" · ") { (currency, minor) ->
                            Money(minor, currency).display(hideBalance)
                        }
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            modifier = Modifier.heightIn(min = Sizes.ButtonHeight)
                .clip(RoundedCornerShape(8.dp))
                .pressClickable {
                    onFilter(
                        when {
                            summary.expiringSoonCount > 0 -> "EXPIRING"
                            summary.activeCount > 0 -> "ACTIVE"
                            else -> "EXPIRED"
                        }
                    )
                }
                .padding(vertical = 6.dp),
            text = stringResource(
                R.string.warranty_summary_counts,
                summary.activeCount,
                summary.expiringSoonCount,
                summary.expiredCount
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun WarrantyStatusChip(status: WarrantyStatus) {
    val (label, container, content) = when (status) {
        WarrantyStatus.ACTIVE -> Triple(
            stringResource(R.string.warranty_status_active),
            MaterialTheme.colorScheme.primaryContainer,
            MaterialTheme.colorScheme.onPrimaryContainer
        )
        WarrantyStatus.EXPIRING_SOON -> Triple(
            stringResource(R.string.warranty_status_expiring),
            MaterialTheme.colorScheme.tertiaryContainer,
            MaterialTheme.colorScheme.onTertiaryContainer
        )
        WarrantyStatus.EXPIRED -> Triple(
            stringResource(R.string.warranty_status_expired),
            MaterialTheme.colorScheme.errorContainer,
            MaterialTheme.colorScheme.onErrorContainer
        )
    }
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = container,
        border = cardBorder()
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = content,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier
                .wrapContentHeight(androidx.compose.ui.Alignment.CenterVertically)
                .padding(horizontal = 8.dp, vertical = 4.dp),
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
internal fun warrantyDaysText(daysLeft: Long): String = when {
    daysLeft == 0L -> stringResource(R.string.warranty_expires_today)
    daysLeft == 1L -> stringResource(R.string.warranty_one_day_left)
    daysLeft > 1L -> stringResource(
        R.string.warranty_days_left, daysLeft.toInt()
    )
    daysLeft == -1L -> stringResource(
        R.string.warranty_expired_one_day_ago
    )
    else -> stringResource(
        R.string.warranty_expired_days_ago, (-daysLeft).toInt()
    )
}

@Composable
private fun WarrantyCard(
    warranty: WarrantyEntity,
    now: Long,
    hideBalance: Boolean,
    photoFile: File?,
    onClick: () -> Unit,
    onPhotoClick: () -> Unit,
    onClaim: () -> Unit,
    onDelete: () -> Unit
) {
    val expiry = WarrantyMath.expiryDate(
        warranty.purchaseDate, warranty.warrantyMonths
    )
    val daysLeft = WarrantyMath.daysLeft(expiry, now)
    val status = WarrantyMath.status(expiry, now)
    LifeCard(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (photoFile != null) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .pressClickable(onClick = onPhotoClick)
                ) {
                    ReceiptThumbnail(
                        file = photoFile,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Spacer(Modifier.width(12.dp))
            }
            Column(Modifier.weight(1f)) {
                Text(
                    text = warranty.productName,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                val sub = listOf(warranty.brandModel, warranty.shopName)
                    .filter { it.isNotBlank() }.joinToString(" · ")
                if (sub.isNotBlank()) {
                    Text(
                        text = sub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WarrantyStatusChip(status)
                    Text(
                        text = warrantyDaysText(daysLeft),
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(
                        R.string.warranty_expiry_label, formatDate(expiry)
                    ) + " · " + stringResource(
                        R.string.warranty_purchased_label,
                        formatDate(warranty.purchaseDate)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (warranty.priceMinor != null) {
                    Text(
                        text = Money(
                            warranty.priceMinor, warranty.currency
                        ).display(hideBalance),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            Column {
                IconButton(onClick = onClaim, modifier = Modifier.size(Sizes.IconButtonSize)) {
                    Icon(
                        imageVector = Icons.Filled.SupportAgent,
                        contentDescription = stringResource(
                            R.string.warranty_claim
                        ),
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                IconButton(onClick = onDelete, modifier = Modifier.size(Sizes.IconButtonSize)) {
                    Icon(
                        imageVector = Icons.Filled.Delete,
                        contentDescription = stringResource(R.string.delete),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

/** Shares a warranty photo via a cache copy the FileProvider allows. */
private fun shareWarrantyPhoto(
    context: Context,
    file: File,
    summaryText: String
): Boolean = runCatching {
    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
    val isWebp = file.name.endsWith(".webp")
    val copy = File(
        dir,
        if (isWebp) "warranty-photo.webp" else "warranty-photo.jpg"
    )
    file.inputStream().use { input ->
        copy.outputStream().use { output -> input.copyTo(output) }
    }
    val uri = FileProvider.getUriForFile(
        context, context.packageName + ".fileprovider", copy
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = if (isWebp) "image/webp" else "image/jpeg"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, summaryText)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, summaryText))
    true
}.getOrDefault(false)

private fun shareWarrantyText(context: Context, text: String): Boolean =
    runCatching {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, text))
        true
    }.getOrDefault(false)

@Composable
internal fun WarrantyClaimDialog(
    warranty: WarrantyEntity,
    now: Long,
    hideBalance: Boolean,
    photoFile: File?,
    shopContact: ContactEntity?,
    shopPlace: PlaceEntity?,
    onViewPhoto: () -> Unit,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val expiry = WarrantyMath.expiryDate(
        warranty.purchaseDate, warranty.warrantyMonths
    )
    val daysLeft = WarrantyMath.daysLeft(expiry, now)
    val status = WarrantyMath.status(expiry, now)
    val statusLabel = when (status) {
        WarrantyStatus.ACTIVE ->
            stringResource(R.string.warranty_status_active)
        WarrantyStatus.EXPIRING_SOON ->
            stringResource(R.string.warranty_status_expiring)
        WarrantyStatus.EXPIRED ->
            stringResource(R.string.warranty_status_expired)
    }
    val phone = shopContact?.phone?.takeIf { it.isNotBlank() }
    val shareFailed = stringResource(R.string.share_failed)
    val serialCopied = stringResource(R.string.warranty_claim_serial_copied)
    val summaryCopied =
        stringResource(R.string.warranty_claim_summary_copied)
    val summaryText = buildString {
        append(warranty.productName)
        if (warranty.brandModel.isNotBlank()) {
            append(" (").append(warranty.brandModel).append(")")
        }
        append("\n").append(statusLabel)
        append(" · ").append(
            stringResource(
                R.string.warranty_expiry_label, formatDate(expiry)
            )
        )
        append("\n").append(
            stringResource(
                R.string.warranty_purchased_label,
                formatDate(warranty.purchaseDate)
            )
        )
        if (warranty.shopName.isNotBlank()) {
            append("\n").append(
                stringResource(
                    R.string.warranty_claim_shop, warranty.shopName
                )
            )
        }
        if (phone != null) {
            append("\n").append(
                stringResource(
                    R.string.warranty_claim_contact,
                    listOfNotNull(shopContact?.name, phone)
                        .joinToString(" · ")
                )
            )
        }
        if (warranty.serialNumber.isNotBlank()) {
            append("\n").append(
                stringResource(
                    R.string.warranty_serial_label, warranty.serialNumber
                )
            )
        }
        if (warranty.priceMinor != null) {
            append("\n").append(
                stringResource(
                    R.string.warranty_price_label,
                    Money(warranty.priceMinor, warranty.currency)
                        .display(hideBalance)
                )
            )
        }
        if (warranty.note.isNotBlank()) {
            append("\n").append(
                stringResource(R.string.warranty_note_label, warranty.note)
            )
        }
    }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                stringResource(
                    R.string.warranty_claim_title, warranty.productName
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScrollWithCue(showScrollbar = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    WarrantyStatusChip(status)
                    Text(
                        text = warrantyDaysText(daysLeft),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = stringResource(
                        R.string.warranty_expiry_label, formatDate(expiry)
                    ) + " · " + stringResource(
                        R.string.warranty_purchased_label,
                        formatDate(warranty.purchaseDate)
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (warranty.shopName.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.warranty_claim_shop, warranty.shopName
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (shopPlace != null && shopPlace.address.isNotBlank()) {
                    Text(
                        text = shopPlace.address,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (phone != null) {
                    Text(
                        text = stringResource(
                            R.string.warranty_claim_contact,
                            listOfNotNull(shopContact?.name, phone)
                                .joinToString(" · ")
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Button(
                        onClick = {
                            val ok = runCatching {
                                context.startActivity(
                                    Intent(
                                        Intent.ACTION_DIAL,
                                        Uri.parse("tel:$phone")
                                    )
                                )
                                true
                            }.getOrDefault(false)
                            if (!ok) onMessage(shareFailed)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Icon(
                            Icons.Filled.Phone,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.warranty_claim_call))
                    }
                } else {
                    Text(
                        text = stringResource(
                            R.string.warranty_claim_no_contact
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (warranty.serialNumber.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.warranty_serial_label,
                            warranty.serialNumber
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(
                                AnnotatedString(warranty.serialNumber)
                            )
                            onMessage(serialCopied)
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(
                                R.string.warranty_claim_copy_serial
                            )
                        )
                    }
                }
                if (warranty.priceMinor != null) {
                    Text(
                        text = stringResource(
                            R.string.warranty_price_label,
                            Money(warranty.priceMinor, warranty.currency)
                                .display(hideBalance)
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (photoFile != null) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onViewPhoto,
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(
                                    R.string.warranty_photo_view
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                if (!shareWarrantyPhoto(
                                        context, photoFile, summaryText
                                    )
                                ) {
                                    onMessage(shareFailed)
                                }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = null
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                stringResource(
                                    R.string.warranty_claim_share_photo
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            clipboard.setText(AnnotatedString(summaryText))
                            onMessage(summaryCopied)
                        },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                R.string.warranty_claim_copy_summary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            if (!shareWarrantyText(context, summaryText)) {
                                onMessage(shareFailed)
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                R.string.warranty_claim_share_summary
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (warranty.note.isNotBlank()) {
                    Text(
                        text = stringResource(
                            R.string.warranty_note_label, warranty.note
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.warranty_claim_close), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
internal fun WarrantyPhotoDialog(
    title: String,
    file: File,
    onMessage: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val shareFailed = stringResource(R.string.share_failed)
    // Decode off the main thread so opening the viewer never
    // janks. The Boolean separates "still decoding" from
    // "file missing/unreadable" so the viewer does not flash a
    // false missing-file message on every open.
    val decoded = androidx.compose.runtime.produceState(
        false to null as android.graphics.Bitmap?,
        file.absolutePath, file.length()
    ) {
        value = true to
            kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
                decodeSampledFile(file, maxSide = 2048)
            }
    }.value
    val bitmap = decoded.second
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
                    title = title,
                    onBack = onDismiss,
                    actionIcon = {
                        IconButton(
                            onClick = {
                                if (!shareWarrantyPhoto(
                                        context, file, title
                                    )
                                ) {
                                    onMessage(shareFailed)
                                }
                            },
                            modifier = Modifier.size(Sizes.IconButtonSize)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Share,
                                contentDescription = stringResource(
                                    R.string.warranty_claim_share_photo
                                )
                            )
                        }
                    }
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
                        ZoomableImage(bitmap = bitmap, contentDescription = stringResource(R.string.warranty_photo_view), modifier = Modifier.fillMaxSize())
                    } else if (!decoded.first) {
                        CircularProgressIndicator(color = Color.White)
                    } else {
                        Text(
                            text = stringResource(
                                R.string.receipts_missing_file
                            ),
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

/** Decodes an image scaled so the long side is at most 1600px. */
private fun decodeScaledWarrantyImage(
    context: Context,
    uri: Uri
): Bitmap? =
    com.hisabnest.app.domain.ImageDecode.decodeScaled(context, uri)

private fun warrantyBitmapToJpegBase64(bitmap: Bitmap): String {
    val out = ByteArrayOutputStream()
    bitmap.compress(Bitmap.CompressFormat.JPEG, 80, out)
    return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
}

@Composable
private fun WarrantyEditorDialog(
    existing: WarrantyEntity?,
    settings: AppSettings,
    mainCurrency: String,
    recentExpenses: List<RecordListRow>,
    contacts: List<ContactEntity>,
    places: List<PlaceEntity>,
    allWarranties: List<WarrantyEntity>,
    aiViewModel: AiViewModel,
    photoFile: File?,
    onOffsetsChange: (List<Int>) -> Unit,
    onConsentGiven: () -> Unit,
    onDismiss: () -> Unit,
    onSave: (
        WarrantyEntity, Uri?, Bitmap?, Boolean, (Boolean) -> Unit
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Stable id for a new warranty: if saving the row succeeds
    // but storing its photo fails, tapping Save again updates
    // the same warranty instead of creating a duplicate.
    val editorId = remember(existing?.id) {
        existing?.id ?: UUID.randomUUID().toString()
    }
    var productName by remember(existing?.id) {
        mutableStateOf(existing?.productName ?: "")
    }
    var brandModel by remember(existing?.id) {
        mutableStateOf(existing?.brandModel ?: "")
    }
    var shopName by remember(existing?.id) {
        mutableStateOf(existing?.shopName ?: "")
    }
    var purchaseDate by remember(existing?.id) {
        mutableStateOf(existing?.purchaseDate ?: System.currentTimeMillis())
    }
    val presets = listOf(6, 12, 24, 36)
    var monthsChoice by remember(existing?.id) {
        mutableStateOf(
            when (existing?.warrantyMonths) {
                in presets -> existing!!.warrantyMonths.toString()
                null -> "12"
                else -> "CUSTOM"
            }
        )
    }
    var customMonths by remember(existing?.id) {
        mutableStateOf(
            existing?.warrantyMonths
                ?.takeIf { it !in presets }?.toString() ?: ""
        )
    }
    var priceText by remember(existing?.id) {
        mutableStateOf(
            existing?.priceMinor?.let {
                minorToInput(it, existing.currency)
            } ?: ""
        )
    }
    var serial by remember(existing?.id) {
        mutableStateOf(existing?.serialNumber ?: "")
    }
    var note by remember(existing?.id) {
        mutableStateOf(existing?.note ?: "")
    }
    var reminder by remember(existing?.id) {
        mutableStateOf(existing?.reminderEnabled ?: true)
    }
    var reminderOffsets by remember(settings.warrantyReminderOffsets) {
        mutableStateOf(
            WarrantyMath.parseReminderOffsets(
                settings.warrantyReminderOffsets
            )
        )
    }
    var recordId by remember(existing?.id) {
        mutableStateOf(existing?.recordId)
    }
    var pendingUri by remember(existing?.id) { mutableStateOf<Uri?>(null) }
    var pendingBitmap by remember(existing?.id) {
        mutableStateOf<Bitmap?>(null)
    }
    var removePhoto by remember(existing?.id) { mutableStateOf(false) }
    var showDatePicker by remember { mutableStateOf(false) }
    var showRecordPicker by remember { mutableStateOf(false) }
    var showConsent by remember { mutableStateOf(false) }
    var showDuplicateConfirm by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var infoMessage by remember { mutableStateOf<String?>(null) }
    var scanBusy by remember { mutableStateOf(false) }
    var scanError by remember { mutableStateOf<Throwable?>(null) }
    var saving by remember { mutableStateOf(false) }
    val productRequired = stringResource(R.string.warranty_product_required)
    val monthsInvalid = stringResource(R.string.warranty_months_invalid)
    val priceInvalid = stringResource(R.string.warranty_price_invalid)
    val failedMessage = stringResource(R.string.action_failed)
    val scanApplied = stringResource(R.string.warranty_scan_applied)
    val scanNothing = stringResource(R.string.warranty_scan_nothing)
    val scanNoPhoto = stringResource(R.string.warranty_scan_no_photo)
    val linkApplied = stringResource(R.string.warranty_link_applied)
    val keepOneOffset = stringResource(R.string.warranty_offset_keep_one)
    val currency = existing?.currency ?: mainCurrency
    val hasPhoto = pendingUri != null || pendingBitmap != null ||
        (existing?.photoFileName != null && !removePhoto)

    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pendingUri = uri
            pendingBitmap = null
            removePhoto = false
            infoMessage = null
            scanError = null
        }
    }
    // In-app CameraX capture: the external IMAGE_CAPTURE
    // intent throws SecurityException on Xiaomi/MIUI (see
    // InAppCameraCaptureDialog). The dialog itself is emitted
    // after the editor AlertDialog so it stacks on top.
    var showCamera by rememberSaveable { mutableStateOf(false) }
    val cameraFailedDetail =
        stringResource(R.string.camera_failed_detail, "%1\$s")

    fun contactNameOf(row: RecordListRow): String? =
        row.record.contactId?.let { id ->
            contacts.firstOrNull { it.id == id }?.name
        }

    fun placeNameOf(row: RecordListRow): String? =
        row.record.placeId?.let { id ->
            places.firstOrNull { it.id == id }?.name
        }

    /**
     * Fills only empty fields from a purchase record. The purchase
     * date is set only on the explicit "use details" tap, never
     * silently, so a scanned/typed date is not overwritten.
     */
    fun applyRecordDetails(row: RecordListRow, includeDate: Boolean) {
        if (productName.isBlank() && row.record.note.isNotBlank()) {
            productName = row.record.note.trim()
        }
        if (shopName.isBlank()) {
            shopName = contactNameOf(row) ?: placeNameOf(row) ?: shopName
        }
        if (priceText.isBlank() &&
            row.record.currency.equals(currency, ignoreCase = true)
        ) {
            priceText = minorToInput(row.record.amountMinor, currency)
        }
        if (includeDate) {
            purchaseDate = row.record.dateTime
        }
    }

    fun analyzeReceipt(consentOverride: Boolean = false) {
        if (scanBusy) return
        if (!hasPhoto) {
            infoMessage = scanNoPhoto
            return
        }
        if (!consentOverride && !settings.aiConsentGiven) {
            showConsent = true
            return
        }
        scanBusy = true
        scanError = null
        infoMessage = null
        scope.launch {
            runCatching {
                val bitmap = pendingBitmap
                    ?: pendingUri?.let { uri ->
                        withContext(Dispatchers.IO) {
                            decodeScaledWarrantyImage(context, uri)
                        }
                    }
                    ?: photoFile?.let { file ->
                        withContext(Dispatchers.IO) {
                            decodeScaledWarrantyImage(
                                context, Uri.fromFile(file)
                            )
                        }
                    }
                    ?: throw IllegalStateException("No photo to scan")
                val base64 = withContext(Dispatchers.Default) {
                    warrantyBitmapToJpegBase64(bitmap)
                }
                aiViewModel.repository.scanReceiptWithGemini(
                    if (consentOverride) {
                        settings.copy(aiConsentGiven = true)
                    } else {
                        settings
                    },
                    base64,
                    currency
                )
            }.onSuccess { receipt ->
                val suggestion = WarrantyMath.suggestionFromReceipt(
                    merchant = receipt.merchant,
                    dateMillis = receipt.dateMillis,
                    currency = receipt.currency,
                    totalMinor = receipt.totalMinor,
                    items = receipt.items.map { item ->
                        WarrantyMath.ReceiptLine(item.name, item.priceMinor)
                    }
                )
                var applied = false
                suggestion.productName?.let {
                    productName = it
                    applied = true
                }
                suggestion.shopName?.let {
                    shopName = it
                    applied = true
                }
                suggestion.purchaseDateMillis?.let {
                    purchaseDate = it
                    applied = true
                }
                val currencyMismatch = suggestion.currency != null &&
                    !suggestion.currency.equals(
                        currency, ignoreCase = true
                    )
                if (!currencyMismatch) {
                    suggestion.priceMinor?.let {
                        priceText = minorToInput(it, currency)
                        applied = true
                    }
                }
                infoMessage = when {
                    currencyMismatch && applied -> context.getString(
                        R.string.warranty_scan_currency,
                        suggestion.currency
                    )
                    applied -> scanApplied
                    else -> scanNothing
                }
            }.onFailure { scanError = it }
            scanBusy = false
        }
    }

    val duplicate = remember(
        productName, serial, shopName, purchaseDate, allWarranties
    ) {
        if (productName.isBlank()) {
            null
        } else {
            allWarranties.firstOrNull { other ->
                other.id != existing?.id &&
                    WarrantyMath.isLikelyDuplicate(
                        productName, serial, shopName, purchaseDate,
                        other.productName, other.serialNumber,
                        other.shopName, other.purchaseDate
                    )
            }
        }
    }

    val suggestedRecords = remember(
        priceText, purchaseDate, shopName, productName,
        recentExpenses, recordId, contacts, places
    ) {
        val priceMinor = if (priceText.isBlank()) {
            null
        } else {
            parseAmountMinor(priceText, currency)
        }
        WarrantyMath.suggestRecords(
            priceMinor = priceMinor,
            currency = currency,
            purchaseDate = purchaseDate,
            shopName = shopName,
            productName = productName,
            records = recentExpenses
                .filter { it.record.id != recordId }
                .map { row ->
                    WarrantyMath.RecordMatchInput(
                        recordId = row.record.id,
                        amountMinor = row.record.amountMinor,
                        currency = row.record.currency,
                        dateTime = row.record.dateTime,
                        note = row.record.note,
                        contactName = contactNameOf(row),
                        placeName = placeNameOf(row)
                    )
                }
        ).mapNotNull { match ->
            recentExpenses.firstOrNull {
                it.record.id == match.recordId
            }?.let { row -> match to row }
        }
    }

    fun doSave() {
        if (saving) return
        val months = if (monthsChoice == "CUSTOM") {
            customMonths.trim().toIntOrNull()
        } else {
            monthsChoice.toIntOrNull()
        }
        val priceMinor = if (priceText.isBlank()) {
            null
        } else {
            parseAmountMinor(priceText, currency)
        }
        error = when {
            productName.isBlank() -> productRequired
            months == null || months !in 1..600 -> monthsInvalid
            priceText.isNotBlank() && priceMinor == null -> priceInvalid
            else -> null
        }
        if (error != null) return
        saving = true
        // Reminder timing is global; persist it only on Save so
        // cancelling this editor cannot silently retime every
        // warranty's reminders.
        onOffsetsChange(reminderOffsets)
        val warranty = (existing ?: WarrantyEntity(
            id = editorId,
            productName = "",
            purchaseDate = purchaseDate,
            createdAt = 0L,
            updatedAt = 0L
        )).copy(
            productName = productName.trim(),
            brandModel = brandModel.trim(),
            shopName = shopName.trim(),
            purchaseDate = purchaseDate,
            warrantyMonths = months!!,
            priceMinor = priceMinor,
            currency = currency,
            serialNumber = serial.trim(),
            note = note.trim(),
            recordId = recordId,
            reminderEnabled = reminder
        )
        onSave(
            warranty, pendingUri, pendingBitmap, removePhoto
        ) { ok ->
            saving = false
            if (!ok) error = failedMessage
        }
    }

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (existing == null) {
                        R.string.warranty_add
                    } else {
                        R.string.warranty_edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 560.dp)
                    .verticalScrollWithCue(showScrollbar = false),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                duplicate?.let { other ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                        border = cardBorder()
                    ) {
                        Text(
                            text = stringResource(
                                R.string.warranty_duplicate_warning,
                                other.productName
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onErrorContainer,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
                LifeTextField(
                    value = productName,
                    onValueChange = { productName = it },
                    label = stringResource(R.string.warranty_product)
                )
                LifeTextField(
                    value = brandModel,
                    onValueChange = { brandModel = it },
                    label = stringResource(R.string.warranty_brand_model)
                )
                LifeTextField(
                    value = shopName,
                    onValueChange = { shopName = it },
                    label = stringResource(R.string.warranty_shop)
                )
                LifePickerRow(
                    label = stringResource(R.string.warranty_purchase_date),
                    value = formatDate(purchaseDate),
                    onClick = { showDatePicker = true }
                )
                Text(
                    text = stringResource(R.string.warranty_months),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FilterChipRow(
                    options = presets.map { months ->
                        months.toString() to stringResource(
                            R.string.warranty_months_value, months
                        )
                    } + ("CUSTOM" to stringResource(
                        R.string.warranty_months_custom
                    )),
                    selectedKey = monthsChoice,
                    onSelect = { monthsChoice = it }
                )
                if (monthsChoice == "CUSTOM") {
                    LifeTextField(
                        value = customMonths,
                        onValueChange = { customMonths = it },
                        label = stringResource(
                            R.string.warranty_months_custom
                        ),
                        numeric = true
                    )
                }
                val chosenMonths = if (monthsChoice == "CUSTOM") {
                    customMonths.trim().toIntOrNull()
                } else {
                    monthsChoice.toIntOrNull()
                }
                if (chosenMonths != null && chosenMonths in 1..600) {
                    Text(
                        text = stringResource(
                            R.string.warranty_expiry_label,
                            formatDate(
                                WarrantyMath.expiryDate(
                                    purchaseDate, chosenMonths
                                )
                            )
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                LifeTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = stringResource(R.string.warranty_price),
                    decimal = true
                )
                LifeTextField(
                    value = serial,
                    onValueChange = { serial = it },
                    label = stringResource(R.string.warranty_serial)
                )
                LifeTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = stringResource(R.string.note),
                    singleLine = false
                )
                LifePickerRow(
                    label = stringResource(R.string.warranty_link_record),
                    value = recentExpenses
                        .firstOrNull { it.record.id == recordId }
                        ?.let { row ->
                            (row.record.note.ifBlank {
                                row.categoryName ?: row.walletName
                            }) + " · " + formatDate(row.record.dateTime)
                        }
                        ?: if (recordId != null) {
                            stringResource(R.string.warranty_link_record)
                        } else {
                            stringResource(R.string.warranty_no_record)
                        },
                    onClick = { showRecordPicker = true }
                )
                if (recordId != null) {
                    Column {
                        TextButton(
                            onClick = {
                                recentExpenses.firstOrNull {
                                    it.record.id == recordId
                                }?.let { row ->
                                    applyRecordDetails(
                                        row, includeDate = true
                                    )
                                    infoMessage = linkApplied
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(
                                    R.string.warranty_link_use_details
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        TextButton(
                            onClick = { recordId = null },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(R.string.warranty_remove_link),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                if (suggestedRecords.isNotEmpty()) {
                    Text(
                        text = stringResource(
                            R.string.warranty_link_suggested
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    suggestedRecords.forEach { (match, row) ->
                        val reasons = listOfNotNull(
                            if (match.amountMatch) {
                                stringResource(
                                    R.string.warranty_link_match_amount
                                )
                            } else {
                                null
                            },
                            if (match.dateMatch) {
                                stringResource(
                                    R.string.warranty_link_match_date
                                )
                            } else {
                                null
                            },
                            if (match.shopMatch) {
                                stringResource(
                                    R.string.warranty_link_match_shop
                                )
                            } else {
                                null
                            }
                        ).joinToString(" · ")
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.RowHeight)
                                .pressClickable {
                                    recordId = row.record.id
                                    applyRecordDetails(
                                        row, includeDate = false
                                    )
                                    infoMessage = linkApplied
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme
                                .primaryContainer,
                            border = cardBorder()
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    text = (row.record.note.ifBlank {
                                        row.categoryName ?: row.walletName
                                    }) + " · " +
                                        formatDate(row.record.dateTime) +
                                        " · " + Money(
                                            row.record.amountMinor,
                                            row.record.currency
                                        ).display(),
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme
                                        .onPrimaryContainer,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (reasons.isNotBlank()) {
                                    Text(
                                        text = reasons,
                                        style = MaterialTheme.typography
                                            .bodySmall,
                                        color = MaterialTheme.colorScheme
                                            .onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }
                Text(
                    text = stringResource(R.string.warranty_photo),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (pendingBitmap != null) {
                    Image(
                        bitmap = pendingBitmap!!.asImageBitmap(),
                        contentDescription = stringResource(
                            R.string.warranty_photo_view
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentScale = ContentScale.Crop
                    )
                } else if (hasPhoto && photoFile != null &&
                    pendingUri == null
                ) {
                    ReceiptThumbnail(
                        file = photoFile,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp)
                    )
                }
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
                        Text(
                            stringResource(
                                if (hasPhoto) {
                                    R.string.warranty_photo_change
                                } else {
                                    R.string.warranty_photo_add
                                }
                            ),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = { showCamera = true },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.receipts_add_camera),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (hasPhoto) {
                    TextButton(
                        onClick = {
                            pendingUri = null
                            pendingBitmap = null
                            removePhoto = true
                        },
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            text = stringResource(
                                R.string.warranty_photo_remove
                            ),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                Text(
                    text = stringResource(R.string.warranty_scan_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Button(
                    onClick = { analyzeReceipt() },
                    enabled = !scanBusy && !saving,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (scanBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.warranty_scan_busy))
                    } else {
                        Icon(
                            Icons.Filled.DocumentScanner,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.warranty_scan_button))
                    }
                }
                infoMessage?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                scanError?.let { failure ->
                    Text(
                        text = aiErrorMessage(failure),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                LifeSwitchRow(
                    title = stringResource(R.string.warranty_reminder),
                    description = stringResource(
                        R.string.warranty_reminder_desc_smart
                    ),
                    checked = reminder,
                    onCheckedChange = { reminder = it }
                )
                if (reminder) {
                    Text(
                        text = stringResource(
                            R.string.warranty_reminder_timing
                        ),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(
                            R.string.warranty_reminder_timing_desc
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    WarrantyMath.ALLOWED_REMINDER_OFFSETS_DAYS
                        .chunked(
                            if (LocalConfiguration.current.screenWidthDp < 360) 2 else 4
                        )
                        .forEach { rowOffsets ->
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                rowOffsets.forEach { offset ->
                                    val selected =
                                        offset in reminderOffsets
                                    Surface(
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = Sizes.ChipHeight)
                                            .pressClickable {
                                                val next = if (selected) {
                                                    reminderOffsets - offset
                                                } else {
                                                    (reminderOffsets + offset)
                                                        .sortedDescending()
                                                }
                                                if (next.isEmpty()) {
                                                    infoMessage =
                                                        keepOneOffset
                                                } else {
                                                    reminderOffsets = next
                                                }
                                            },
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme
                                                .primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme
                                                .surfaceVariant
                                        },
                                        border = cardBorder()
                                    ) {
                                        Box(
                                            contentAlignment =
                                                Alignment.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(
                                                    horizontal = 4.dp,
                                                    vertical = 10.dp
                                                )
                                        ) {
                                            Text(
                                                text = if (offset == 0) {
                                                    stringResource(
                                                        R.string
                                                            .warranty_offset_expiry_day
                                                    )
                                                } else {
                                                    stringResource(
                                                        R.string
                                                            .warranty_offset_days,
                                                        offset
                                                    )
                                                },
                                                style = MaterialTheme
                                                    .typography.labelMedium,
                                                fontWeight =
                                                    FontWeight.SemiBold,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme
                                                        .onPrimaryContainer
                                                } else {
                                                    MaterialTheme.colorScheme
                                                        .onSurfaceVariant
                                                },
                                                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                                maxLines = 1,
                                                overflow =
                                                    TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                }
                LifeErrorText(error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving && !scanBusy,
                onClick = {
                    if (duplicate != null) {
                        showDuplicateConfirm = true
                    } else {
                        doSave()
                    }
                },
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                enabled = !saving,
                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )

    if (showDuplicateConfirm) {
        AppAlertDialog(
            onDismissRequest = { showDuplicateConfirm = false },
            title = {
                Text(stringResource(R.string.warranty_duplicate_title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Text(stringResource(R.string.warranty_duplicate_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDuplicateConfirm = false
                        doSave()
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.warranty_duplicate_save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showDuplicateConfirm = false },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }

    if (showConsent) {
        ConsentDialog(
            onAgree = {
                showConsent = false
                onConsentGiven()
                analyzeReceipt(consentOverride = true)
            },
            onDismiss = { showConsent = false }
        )
    }

    if (showDatePicker) {
        DebtDatePickerDialog(
            initialMillis = purchaseDate,
            onDismiss = { showDatePicker = false },
            onPick = { picked ->
                purchaseDate = picked
                showDatePicker = false
            }
        )
    }
    if (showRecordPicker) {
        if (recentExpenses.isEmpty()) {
            AppAlertDialog(
                onDismissRequest = { showRecordPicker = false },
                title = {
                    Text(stringResource(R.string.warranty_choose_record), maxLines = 2, overflow = TextOverflow.Ellipsis)
                },
                text = { Text(stringResource(R.string.no_items_yet)) },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { showRecordPicker = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
                tonalElevation = Depth.DialogElevation
            )
        } else {
            PickerDialog(
                title = stringResource(R.string.warranty_choose_record),
                items = recentExpenses,
                itemLabel = { row ->
                    (row.record.note.ifBlank {
                        row.categoryName ?: row.walletName
                    }) + " · " + formatDate(row.record.dateTime) +
                        " · " + Money(
                            row.record.amountMinor, row.record.currency
                        ).display()
                },
                onDismiss = { showRecordPicker = false },
                onPick = { row ->
                    recordId = row.record.id
                    applyRecordDetails(row, includeDate = false)
                    infoMessage = linkApplied
                    showRecordPicker = false
                }
            )
        }
    }

    if (showCamera) {
        InAppCameraCaptureDialog(
            filePrefix = "warranty-capture",
            onCaptured = { uri ->
                pendingUri = uri
                pendingBitmap = null
                removePhoto = false
                infoMessage = null
                scanError = null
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
                error = cameraFailedDetail.replace(
                    "%1\$s",
                    CameraCapture.errorDetail(failure)
                )
            }
        )
    }
}
