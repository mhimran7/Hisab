package com.hisabnest.app.ui.dataport

import com.hisabnest.app.ui.common.pressToggleable
import com.hisabnest.app.ui.common.horizontalScrollWithEdgeFade

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.RowDivider
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.verticalScrollWithCue

import android.app.DatePickerDialog
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.hisabnest.app.R
import com.hisabnest.app.core.Money
import com.hisabnest.app.data.local.ImportBatchEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.data.prefs.SecureStore
import com.hisabnest.app.data.prefs.SettingsStore
import com.hisabnest.app.data.repo.AutoBackupStatus
import com.hisabnest.app.data.repo.BackupError
import com.hisabnest.app.data.repo.BackupException
import com.hisabnest.app.data.repo.DataPortRepository
import com.hisabnest.app.data.repo.ExportFilter
import com.hisabnest.app.data.repo.ExportFormat
import com.hisabnest.app.data.repo.ExportSummary
import com.hisabnest.app.data.repo.ImportAnalysis
import com.hisabnest.app.data.repo.ImportMapping
import com.hisabnest.app.data.repo.ImportTable
import com.hisabnest.app.data.repo.PdfImportError
import com.hisabnest.app.data.repo.PdfImportException
import com.hisabnest.app.data.repo.ParsedBackup
import com.hisabnest.app.domain.CsvFormat
import com.hisabnest.app.domain.ImportDateFormat
import com.hisabnest.app.domain.ImportFileType
import com.hisabnest.app.notifications.AutoBackupScheduler
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.common.formatDate
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.startOfDay
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.util.Calendar
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hisabnest.app.ui.common.AppAlertDialog

@HiltViewModel
class DataPortViewModel @Inject constructor(
    @ApplicationContext private val context: Context,
    val repository: DataPortRepository,
    private val settingsStore: SettingsStore,
    private val secureStore: SecureStore
) : ViewModel() {

    val importBatches: StateFlow<List<ImportBatchEntity>> =
        repository.importBatches()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    fun hasAutoBackupPassword(): Boolean =
        !secureStore.autoBackupPassword().isNullOrEmpty()

    fun setAutoBackupPassword(
        password: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        onDone(runCatching {
            secureStore.setAutoBackupPassword(password)
        }.isSuccess)
    }

    fun setAutoBackupEnabled(
        enabled: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            val ok = runCatching {
                settingsStore.setAutoBackupEnabled(enabled)
                AutoBackupScheduler.scheduleAll(
                    context, settingsStore.settings.first()
                )
            }.isSuccess
            onDone(ok)
        }
    }

    fun setAutoBackupFrequency(
        frequency: String,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onDone(runCatching {
                settingsStore.setAutoBackupFrequency(frequency)
            }.isSuccess)
        }
    }

    fun setAutoBackupWifiOnly(
        wifiOnly: Boolean,
        onDone: (Boolean) -> Unit = {}
    ) {
        viewModelScope.launch {
            onDone(runCatching {
                settingsStore.setAutoBackupWifiOnly(wifiOnly)
            }.isSuccess)
        }
    }

    fun setAutoBackupKeep(keep: Int, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onDone(runCatching {
                settingsStore.setAutoBackupKeep(keep)
            }.isSuccess)
        }
    }

    fun setAutoBackupFolder(uri: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            onDone(runCatching {
                settingsStore.setAutoBackupFolderUri(uri)
            }.isSuccess)
        }
    }
}

private fun shareFile(
    context: Context,
    file: File,
    mimeType: String
): Boolean {
    val uri = FileProvider.getUriForFile(
        context, context.packageName + ".fileprovider", file
    )
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = mimeType
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return runCatching {
        context.startActivity(Intent.createChooser(intent, file.name))
    }.isSuccess
}

private fun openFile(
    context: Context,
    file: File,
    mimeType: String
): Boolean {
    val uri = FileProvider.getUriForFile(
        context, context.packageName + ".fileprovider", file
    )
    val intent = Intent(Intent.ACTION_VIEW).apply {
        setDataAndType(uri, mimeType)
        addFlags(
            Intent.FLAG_GRANT_READ_URI_PERMISSION or
                Intent.FLAG_ACTIVITY_NEW_TASK
        )
    }
    return runCatching { context.startActivity(intent) }.isSuccess
}

@Composable
private fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            content = content
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ChipRow(
    options: List<Pair<String, String>>,
    selected: String,
    onSelect: (String) -> Unit
) {
    // Wrap at natural chip size instead of clipping at the edge.
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        for ((key, label) in options) {
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                modifier = Modifier.heightIn(min = Sizes.ChipHeight),
                label = {
                    Text(
                        label,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            )
        }
    }
}

@Composable
private fun ToggleRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.ListRowHeight)
            .pressToggleable(
                value = checked,
                role = Role.Switch,
                onValueChange = onCheckedChange
            )
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun FileActions(
    file: File,
    mimeType: String,
    repository: DataPortRepository,
    onMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val savedMessage = stringResource(R.string.export_saved_downloads)
    val failedMessage = stringResource(R.string.export_failed)
    val shareFailedMessage = stringResource(R.string.share_failed)
    var pendingSaveFile by remember { mutableStateOf<File?>(null) }
    val saveAsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val uri = result.data?.data
        val source = pendingSaveFile
        if (uri != null && source != null) {
            val ok = runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    source.inputStream().use { input -> input.copyTo(out) }
                } != null
            }.getOrDefault(false)
            onMessage(if (ok) savedMessage else failedMessage)
        }
        pendingSaveFile = null
    }
    Text(
        text = stringResource(R.string.export_ready) + ": " + file.name,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis
    )
    Spacer(Modifier.height(10.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                if (!openFile(context, file, mimeType)) {
                    onMessage(shareFailedMessage)
                }
            },
            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
            contentPadding = Sizes.ButtonPadding
        ) {
            Text(
                stringResource(R.string.open_file),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = {
                if (!shareFile(context, file, mimeType)) {
                    onMessage(shareFailedMessage)
                }
            },
            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
            contentPadding = Sizes.ButtonPadding
        ) {
            Text(
                stringResource(R.string.share_file),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    Spacer(Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedButton(
            onClick = {
                val ok = runCatching {
                    repository.saveToDownloads(file, mimeType)
                }.getOrDefault(false)
                if (ok) {
                    onMessage(savedMessage)
                } else {
                    pendingSaveFile = file
                    runCatching {
                        saveAsLauncher.launch(
                            createDocumentIntent(file.name, mimeType)
                        )
                    }.onFailure { onMessage(shareFailedMessage) }
                }
            },
            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
            contentPadding = Sizes.ButtonPadding
        ) {
            Text(
                stringResource(R.string.save_to_downloads),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        OutlinedButton(
            onClick = {
                pendingSaveFile = file
                runCatching {
                    saveAsLauncher.launch(
                        createDocumentIntent(file.name, mimeType)
                    )
                }.onFailure { onMessage(shareFailedMessage) }
            },
            modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
            contentPadding = Sizes.ButtonPadding
        ) {
            Text(
                stringResource(R.string.save_as),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

private fun createDocumentIntent(name: String, mimeType: String): Intent =
    Intent(Intent.ACTION_CREATE_DOCUMENT).apply {
        addCategory(Intent.CATEGORY_OPENABLE)
        type = mimeType
        putExtra(Intent.EXTRA_TITLE, name)
    }

// -------------------------------------------------------------- Export

@Composable
fun ExportScreen(
    financeViewModel: FinanceViewModel,
    dataPortViewModel: DataPortViewModel,
    hideBalance: Boolean,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val repository = dataPortViewModel.repository
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val categories by financeViewModel.categories.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()

    var format by remember { mutableStateOf(ExportFormat.PDF) }
    var period by remember { mutableStateOf("MONTH") }
    var customFrom by remember { mutableStateOf(startOfDay(System.currentTimeMillis())) }
    var customTo by remember { mutableStateOf(startOfDay(System.currentTimeMillis())) }
    var selectedWallets by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCategories by remember { mutableStateOf<Set<String>>(emptySet()) }
    var summary by remember { mutableStateOf<ExportSummary?>(null) }
    var summaryFailed by remember { mutableStateOf(false) }
    var summaryRetry by remember { mutableStateOf(0) }
    var generating by remember { mutableStateOf(false) }
    var generatedFile by remember { mutableStateOf<File?>(null) }
    var generatedFormat by remember { mutableStateOf<ExportFormat?>(null) }
    val context = LocalContext.current
    val failedMessage = stringResource(R.string.export_failed)

    fun periodRange(): Pair<Long, Long> {
        val now = System.currentTimeMillis()
        val cal = Calendar.getInstance()
        cal.timeInMillis = startOfDay(now)
        return when (period) {
            "WEEK" -> {
                cal.set(Calendar.DAY_OF_WEEK, cal.firstDayOfWeek)
                val from = cal.timeInMillis
                cal.add(Calendar.DAY_OF_MONTH, 7)
                from to cal.timeInMillis
            }
            "MONTH" -> {
                cal.set(Calendar.DAY_OF_MONTH, 1)
                val from = cal.timeInMillis
                cal.add(Calendar.MONTH, 1)
                from to cal.timeInMillis
            }
            "SIX_MONTHS" -> {
                cal.add(Calendar.MONTH, -6)
                cal.timeInMillis to (startOfDay(now) + 24L * 60 * 60 * 1000)
            }
            "YEAR" -> {
                cal.set(Calendar.DAY_OF_YEAR, 1)
                val from = cal.timeInMillis
                cal.add(Calendar.YEAR, 1)
                from to cal.timeInMillis
            }
            "CUSTOM" -> customFrom to (customTo + 24L * 60 * 60 * 1000)
            else -> 0L to Long.MAX_VALUE / 2
        }
    }

    val range = periodRange()
    val allTimeText = stringResource(R.string.period_all_time)
    val filter = ExportFilter(
        fromMillis = range.first,
        toExclusiveMillis = range.second,
        walletIds = selectedWallets,
        categoryIds = selectedCategories
    )
    val invalidRange = period == "CUSTOM" && customFrom > customTo
    LaunchedEffect(filter, summaryRetry) {
        // Clear the stale summary as soon as filters change.
        summary = null
        summaryFailed = false
        if (invalidRange) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching { repository.exportSummary(filter) }.getOrNull()
        }
        summary = loaded
        summaryFailed = loaded == null
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.export_title), onBack = onBack)
        Spacer(Modifier.height(16.dp))
        Card {
            Text(
                text = stringResource(R.string.export_format),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            ChipRow(
                options = listOf(
                    "PDF" to stringResource(R.string.format_pdf),
                    "XLSX" to stringResource(R.string.format_xlsx),
                    "CSV" to stringResource(R.string.format_csv),
                    "JSON" to stringResource(R.string.format_json)
                ),
                selected = format.name,
                onSelect = { format = ExportFormat.valueOf(it) }
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = stringResource(R.string.export_period),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            ChipRow(
                options = listOf(
                    "WEEK" to stringResource(R.string.period_this_week),
                    "MONTH" to stringResource(R.string.period_this_month),
                    "SIX_MONTHS" to stringResource(R.string.period_last_6_months),
                    "YEAR" to stringResource(R.string.period_this_year),
                    "ALL" to stringResource(R.string.period_all_time),
                    "CUSTOM" to stringResource(R.string.period_custom)
                ),
                selected = period,
                onSelect = { period = it }
            )
            if (period == "CUSTOM") {
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = {
                            pickDate(context, customFrom) {
                                customFrom = it
                            }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.start_date) + ": " +
                                formatDate(customFrom),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            pickDate(context, customTo) { customTo = it }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(R.string.end_date) + ": " +
                                formatDate(customTo),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (invalidRange) {
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(R.string.date_range_invalid),
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card {
            Text(
                text = stringResource(R.string.export_wallets_filter),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScrollWithEdgeFade(bleed = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (walletWithBalance in wallets) {
                    val wallet = walletWithBalance.wallet
                    FilterChip(
                        selected = wallet.id in selectedWallets,
                        onClick = {
                            selectedWallets = if (wallet.id in selectedWallets) {
                                selectedWallets - wallet.id
                            } else {
                                selectedWallets + wallet.id
                            }
                        },
                        modifier = Modifier.heightIn(min = Sizes.ChipHeight),
                        label = {
                            Text(
                                wallet.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.export_categories_filter),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScrollWithEdgeFade(bleed = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (category in categories.filter { it.parentId == null }) {
                    FilterChip(
                        selected = category.id in selectedCategories,
                        onClick = {
                            selectedCategories =
                                if (category.id in selectedCategories) {
                                    selectedCategories - category.id
                                } else {
                                    selectedCategories + category.id
                                }
                        },
                        modifier = Modifier.heightIn(min = Sizes.ChipHeight),
                        label = {
                            Text(
                                category.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    )
                }
            }
        }
        Spacer(Modifier.height(14.dp))
        Card {
            val current = summary
            if (current == null && summaryFailed) {
                Text(
                    text = failedMessage,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { summaryRetry++ }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.ai_retry))
                }
            } else if (current == null && !invalidRange) {
                CircularProgressIndicator()
            } else if (current != null) {
                val incomeText = current.incomeByCurrency.entries
                    .joinToString(", ") { (currency, minor) ->
                        Money(minor, currency).display(hideBalance)
                    }.ifEmpty { Money(0L).display(hideBalance) }
                val expenseText = current.expenseByCurrency.entries
                    .joinToString(", ") { (currency, minor) ->
                        Money(minor, currency).display(hideBalance)
                    }.ifEmpty { Money(0L).display(hideBalance) }
                Text(
                    text = stringResource(
                        R.string.export_preview,
                        current.entries.size,
                        incomeText,
                        expenseText
                    ),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                if (current.entries.isEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.no_entries_period),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    generating = true
                    generatedFile = null
                    generatedFormat = format
                    scope.launch {
                        val periodText = if (period == "ALL") {
                            allTimeText
                        } else {
                            formatDate(range.first) + " – " +
                                formatDate(range.second - 1)
                        }
                        generatedFile = withContext(Dispatchers.IO) {
                            runCatching {
                                repository.generateExport(format, filter, periodText)
                            }.getOrNull()
                        }
                        generating = false
                        if (generatedFile == null) onMessage(failedMessage)
                    }
                },
                enabled = !generating && !invalidRange,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    if (generating) {
                        stringResource(R.string.generating)
                    } else {
                        stringResource(R.string.generate_export)
                    }
                )
            }
            generatedFile?.let { file ->
                Spacer(Modifier.height(14.dp))
                FileActions(
                    file = file,
                    // MIME of the format the file was generated as,
                    // not whatever format is selected now.
                    mimeType = repository.mimeType(
                        generatedFormat ?: format
                    ),
                    repository = repository,
                    onMessage = onMessage
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

private fun pickDate(context: Context, initial: Long, onPicked: (Long) -> Unit) {
    val cal = Calendar.getInstance()
    cal.timeInMillis = initial
    DatePickerDialog(
        context,
        { _, year, month, day ->
            val picked = Calendar.getInstance()
            picked.set(year, month, day, 0, 0, 0)
            picked.set(Calendar.MILLISECOND, 0)
            onPicked(picked.timeInMillis)
        },
        cal.get(Calendar.YEAR),
        cal.get(Calendar.MONTH),
        cal.get(Calendar.DAY_OF_MONTH)
    ).show()
}

// -------------------------------------------------------------- Backup

@Composable
fun BackupScreen(
    dataPortViewModel: DataPortViewModel,
    settings: AppSettings,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val repository = dataPortViewModel.repository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var password by remember { mutableStateOf("") }
    var confirmPassword by remember { mutableStateOf("") }
    var noPassword by remember { mutableStateOf(false) }
    var showNoPasswordWarning by remember { mutableStateOf(false) }
    var working by remember { mutableStateOf(false) }
    var backupFile by remember { mutableStateOf<File?>(null) }
    var parsedBackup by remember { mutableStateOf<ParsedBackup?>(null) }
    var pendingRestoreBytes by remember { mutableStateOf<ByteArray?>(null) }
    var showRestorePassword by remember { mutableStateOf(false) }
    var restorePassword by remember { mutableStateOf("") }
    var showReplaceConfirm by remember { mutableStateOf(false) }
    var showAutoPasswordDialog by remember { mutableStateOf(false) }
    var autoPassword by remember { mutableStateOf("") }
    var backupError by remember { mutableStateOf<String?>(null) }
    var restoreError by remember { mutableStateOf<String?>(null) }
    var autoPasswordError by remember { mutableStateOf<String?>(null) }
    val actionFailedMessage = stringResource(R.string.action_failed)
    val savedGenericMessage = stringResource(R.string.saved_message)
    var trashCount by remember { mutableStateOf(0) }

    val passwordsMatchMessage = stringResource(R.string.passwords_do_not_match)
    val passwordShortMessage = stringResource(R.string.password_too_short)
    val restoreDoneMessage = stringResource(R.string.restore_done)
    val autoDoneMessage = stringResource(R.string.auto_backup_done_title)
    val autoFailedMessage = stringResource(R.string.auto_backup_failed_title)

    fun backupErrorMessage(error: BackupError): String = context.getString(
        when (error) {
            BackupError.NOT_BACKUP -> R.string.backup_not_backup
            BackupError.UNSUPPORTED_VERSION -> R.string.backup_newer_version
            BackupError.WRONG_PASSWORD -> R.string.backup_wrong_password
            BackupError.CORRUPT -> R.string.backup_corrupt
            BackupError.INVALID_SCHEMA -> R.string.backup_invalid
            BackupError.PASSWORD_REQUIRED -> R.string.backup_password_required
        }
    )

    fun parseRestore(bytes: ByteArray, restorePass: String?) {
        working = true
        restoreError = null
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching { repository.parseBackup(bytes, restorePass) }
            }
            working = false
            result.onSuccess { parsed ->
                parsedBackup = parsed
                showRestorePassword = false
                restoreError = null
                restorePassword = ""
            }.onFailure { error ->
                if (error is BackupException &&
                    error.error == BackupError.PASSWORD_REQUIRED
                ) {
                    pendingRestoreBytes = bytes
                    showRestorePassword = true
                } else {
                    val failureText = if (error is BackupException) {
                        backupErrorMessage(error.error)
                    } else {
                        context.getString(R.string.backup_corrupt)
                    }
                    if (showRestorePassword) {
                        // Snackbar would hide behind the dialog.
                        restoreError = failureText
                    } else {
                        onMessage(failureText)
                    }
                }
            }
        }
    }

    val restorePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val bytes = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)
                            ?.use { it.readBytes() }
                    }.getOrNull()
                }
                if (bytes == null) {
                    onMessage(context.getString(R.string.backup_corrupt))
                } else {
                    parsedBackup = null
                    parseRestore(bytes, null)
                }
            }
        }
    }

    val folderPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val persisted = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or
                        Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }.isSuccess
            if (!persisted) {
                onMessage(actionFailedMessage)
            } else {
                dataPortViewModel.setAutoBackupFolder(uri.toString()) { ok ->
                    if (!ok) onMessage(actionFailedMessage)
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        trashCount = withContext(Dispatchers.IO) {
            runCatching { repository.trashCount() }.getOrDefault(0)
        }
    }

    fun createBackup() {
        working = true
        backupFile = null
        scope.launch {
            backupFile = withContext(Dispatchers.IO) {
                runCatching {
                    repository.writeBackupToCache(
                        if (noPassword) null else password
                    )
                }.getOrNull()
            }
            working = false
            if (backupFile == null) {
                onMessage(context.getString(R.string.export_failed))
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.backup_title), onBack = onBack)
        if (working) {
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator()
        }
        Spacer(Modifier.height(16.dp))

        Card {
            Text(
                text = stringResource(R.string.manual_backup),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.manual_backup_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            ToggleRow(
                title = stringResource(R.string.backup_no_password),
                checked = noPassword,
                onCheckedChange = { noPassword = it }
            )
            if (!noPassword) {
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = password,
                    onValueChange = {
                        password = it
                        backupError = null
                    },
                    label = { Text(stringResource(R.string.backup_password), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = confirmPassword,
                    onValueChange = {
                        confirmPassword = it
                        backupError = null
                    },
                    label = {
                        Text(stringResource(R.string.backup_password_confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
            }
            backupError?.let { failure ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = failure,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(14.dp))
            Button(
                onClick = {
                    when {
                        noPassword -> showNoPasswordWarning = true
                        password.length < 6 ->
                            backupError = passwordShortMessage
                        password != confirmPassword ->
                            backupError = passwordsMatchMessage
                        else -> {
                            backupError = null
                            createBackup()
                        }
                    }
                },
                enabled = !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.create_backup))
            }
            backupFile?.let { file ->
                Spacer(Modifier.height(14.dp))
                FileActions(
                    file = file,
                    mimeType = "application/octet-stream",
                    repository = repository,
                    onMessage = onMessage
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Card {
            Text(
                text = stringResource(R.string.restore_backup),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.restore_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            OutlinedButton(
                onClick = {
                    restorePicker.launch(arrayOf("*/*"))
                },
                enabled = !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.choose_backup_file))
            }
            parsedBackup?.let { parsed ->
                Spacer(Modifier.height(12.dp))
                Text(
                    text = stringResource(
                        R.string.backup_contents,
                        formatDateTime(parsed.createdAt),
                        parsed.counts["wallets"] ?: 0,
                        parsed.counts["records"] ?: 0,
                        parsed.counts["categories"] ?: 0,
                        parsed.counts["budgets"] ?: 0,
                        parsed.counts["goals"] ?: 0,
                        parsed.counts["loans"] ?: 0
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        working = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    repository.applyRestore(parsed, replace = false)
                                }.isSuccess
                            }
                            working = false
                            if (ok) {
                                parsedBackup = null
                                onMessage(restoreDoneMessage)
                            } else {
                                onMessage(
                                    context.getString(R.string.restore_failed)
                                )
                            }
                        }
                    },
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.restore_merge))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.restore_merge_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = { showReplaceConfirm = true },
                    enabled = !working,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.restore_replace))
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.restore_replace_caption),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        Card {
            Text(
                text = stringResource(R.string.auto_backup),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.auto_backup_caption),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            ToggleRow(
                title = stringResource(R.string.auto_backup),
                checked = settings.autoBackupEnabled,
                onCheckedChange = { enabled ->
                    if (enabled && settings.autoBackupFolderUri.isBlank()) {
                        onMessage(
                            context.getString(
                                R.string.auto_backup_status_no_folder
                            )
                        )
                    } else if (enabled &&
                        !dataPortViewModel.hasAutoBackupPassword()
                    ) {
                        onMessage(
                            context.getString(
                                R.string.auto_backup_status_no_password
                            )
                        )
                    } else {
                        dataPortViewModel.setAutoBackupEnabled(enabled) { ok ->
                            if (!ok) onMessage(actionFailedMessage)
                        }
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(R.string.auto_backup_frequency),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(8.dp))
            ChipRow(
                options = listOf(
                    "DAILY" to stringResource(R.string.frequency_daily),
                    "WEEKLY" to stringResource(R.string.frequency_weekly),
                    "MONTHLY" to stringResource(R.string.frequency_monthly)
                ),
                selected = settings.autoBackupFrequency,
                onSelect = {
                    dataPortViewModel.setAutoBackupFrequency(it) { ok ->
                        if (!ok) onMessage(actionFailedMessage)
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            ToggleRow(
                title = stringResource(R.string.auto_backup_wifi_only),
                checked = settings.autoBackupWifiOnly,
                onCheckedChange = {
                    dataPortViewModel.setAutoBackupWifiOnly(it) { ok ->
                        if (!ok) onMessage(actionFailedMessage)
                    }
                }
            )
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = stringResource(R.string.auto_backup_keep),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge
                )
                OutlinedButton(
                    onClick = {
                        dataPortViewModel.setAutoBackupKeep(
                            settings.autoBackupKeep - 1
                        ) { ok ->
                            if (!ok) onMessage(actionFailedMessage)
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text("−") }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = settings.autoBackupKeep.toString(),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.width(8.dp))
                OutlinedButton(
                    onClick = {
                        dataPortViewModel.setAutoBackupKeep(
                            settings.autoBackupKeep + 1
                        ) { ok ->
                            if (!ok) onMessage(actionFailedMessage)
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) { Text("+") }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                text = stringResource(R.string.auto_backup_folder) + ": " +
                    if (settings.autoBackupFolderUri.isBlank()) {
                        stringResource(R.string.no_folder_chosen)
                    } else {
                        Uri.decode(settings.autoBackupFolderUri)
                            .substringAfterLast('/')
                    },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        runCatching { folderPicker.launch(null) }
                            .onFailure { onMessage(actionFailedMessage) }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        stringResource(R.string.choose_folder),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        autoPasswordError = null
                        showAutoPasswordDialog = true
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(
                        if (dataPortViewModel.hasAutoBackupPassword()) {
                            stringResource(R.string.auto_backup_password_set)
                        } else {
                            stringResource(R.string.set_auto_backup_password)
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            val statusText = when (settings.autoBackupLastStatus) {
                AutoBackupStatus.SUCCESS.name ->
                    stringResource(R.string.auto_backup_status_success) +
                        if (settings.autoBackupLastCounts.isNotBlank()) {
                            " · " + settings.autoBackupLastCounts
                        } else {
                            ""
                        }
                AutoBackupStatus.FAILED.name ->
                    stringResource(R.string.auto_backup_status_failed)
                AutoBackupStatus.NO_FOLDER.name ->
                    stringResource(R.string.auto_backup_status_no_folder)
                AutoBackupStatus.NO_PASSWORD.name ->
                    stringResource(R.string.auto_backup_status_no_password)
                AutoBackupStatus.NOT_WIFI.name ->
                    stringResource(R.string.auto_backup_status_not_wifi)
                else -> ""
            }
            Text(
                text = if (settings.autoBackupLastRun > 0L) {
                    stringResource(
                        R.string.auto_backup_last_run,
                        formatDateTime(settings.autoBackupLastRun)
                    ) + if (statusText.isNotBlank()) " · $statusText" else ""
                } else {
                    stringResource(R.string.auto_backup_never)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    working = true
                    scope.launch {
                        val result = withContext(Dispatchers.IO) {
                            runCatching {
                                repository.runAutoBackup(force = true)
                            }.getOrNull()
                        }
                        working = false
                        onMessage(
                            if (result?.status ==
                                AutoBackupStatus.SUCCESS
                            ) {
                                autoDoneMessage
                            } else {
                                autoFailedMessage
                            }
                        )
                    }
                },
                enabled = !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.auto_backup_now))
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.trash_count, trashCount),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (settings.trashPurgeLastRun > 0L) {
                Text(
                    text = stringResource(
                        R.string.trash_purge_status,
                        settings.trashPurgeLastCount,
                        formatDateTime(settings.trashPurgeLastRun)
                    ),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    if (showNoPasswordWarning) {
        AppAlertDialog(
            onDismissRequest = { showNoPasswordWarning = false },
            title = { Text(stringResource(R.string.backup_no_password), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(stringResource(R.string.backup_no_password_warning))
            },
            confirmButton = {
                Button(onClick = {
                    showNoPasswordWarning = false
                    createBackup()
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showNoPasswordWarning = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showRestorePassword) {
        AppAlertDialog(
            onDismissRequest = {
                if (!working) showRestorePassword = false
            },
            title = { Text(stringResource(R.string.enter_backup_password), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    Text(stringResource(R.string.backup_password_required))
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = restorePassword,
                        onValueChange = {
                            restorePassword = it
                            restoreError = null
                        },
                        label = {
                            Text(stringResource(R.string.backup_password), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        modifier = Modifier.fillMaxWidth()
                    )
                    restoreError?.let { failure ->
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = failure,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    if (working) {
                        Spacer(Modifier.height(10.dp))
                        CircularProgressIndicator()
                    }
                }
            },
            confirmButton = {
                Button(
                    enabled = !working,
                    onClick = {
                        val bytes = pendingRestoreBytes
                        if (restorePassword.isEmpty()) {
                            restoreError = context.getString(
                                R.string.backup_password_required
                            )
                        } else if (bytes != null) {
                            parseRestore(bytes, restorePassword)
                        }
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showRestorePassword = false },
                    enabled = !working,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showReplaceConfirm) {
        AppAlertDialog(
            onDismissRequest = { showReplaceConfirm = false },
            title = { Text(stringResource(R.string.restore_replace), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(stringResource(R.string.restore_confirm_replace))
            },
            confirmButton = {
                Button(onClick = {
                    showReplaceConfirm = false
                    val parsed = parsedBackup
                    if (parsed != null) {
                        working = true
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) {
                                runCatching {
                                    repository.applyRestore(parsed, replace = true)
                                }.isSuccess
                            }
                            working = false
                            if (ok) {
                                parsedBackup = null
                                onMessage(restoreDoneMessage)
                            } else {
                                onMessage(
                                    context.getString(R.string.restore_failed)
                                )
                            }
                        }
                    }
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReplaceConfirm = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }

    if (showAutoPasswordDialog) {
        AppAlertDialog(
            onDismissRequest = { showAutoPasswordDialog = false },
            title = {
                Text(stringResource(R.string.set_auto_backup_password), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Column {
                OutlinedTextField(
                    value = autoPassword,
                    onValueChange = {
                        autoPassword = it
                        autoPasswordError = null
                    },
                    label = { Text(stringResource(R.string.backup_password), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth()
                )
                autoPasswordError?.let { failure ->
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = failure,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (autoPassword.length < 6) {
                        autoPasswordError = passwordShortMessage
                    } else {
                        dataPortViewModel.setAutoBackupPassword(
                            autoPassword
                        ) { ok ->
                            if (ok) {
                                autoPassword = ""
                                autoPasswordError = null
                                showAutoPasswordDialog = false
                                onMessage(savedGenericMessage)
                            } else {
                                autoPasswordError = actionFailedMessage
                            }
                        }
                    }
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.confirm), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAutoPasswordDialog = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

// -------------------------------------------------------------- Import

@Composable
fun ImportScreen(
    financeViewModel: FinanceViewModel,
    dataPortViewModel: DataPortViewModel,
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val repository = dataPortViewModel.repository
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val wallets by financeViewModel.wallets.collectAsStateWithLifecycle()
    val batches by dataPortViewModel.importBatches.collectAsStateWithLifecycle()

    var table by remember { mutableStateOf<ImportTable?>(null) }
    var fileBytes by remember { mutableStateOf<ByteArray?>(null) }
    var mapping by remember { mutableStateOf(ImportMapping()) }
    var analysis by remember { mutableStateOf<ImportAnalysis?>(null) }
    var createUnknown by remember { mutableStateOf(true) }
    var defaultWalletId by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }
    var pickerField by remember { mutableStateOf<String?>(null) }
    var analysing by remember { mutableStateOf(false) }
    var analysisFailed by remember { mutableStateOf(false) }
    var analysisRetry by remember { mutableStateOf(0) }
    var undoingId by remember { mutableStateOf<String?>(null) }

    val invalidMessage = stringResource(R.string.import_file_invalid)
    val pdfPasswordMessage = stringResource(R.string.import_pdf_password)
    val pdfNoRowsMessage = stringResource(R.string.import_pdf_no_rows)
    val imageNoRowsMessage =
        stringResource(R.string.import_image_no_rows)
    val failedMessage = stringResource(R.string.import_failed)
    val undoneMessage = stringResource(R.string.import_undone)
    val undoExpiredMessage = stringResource(R.string.import_undo_expired)

    val filePicker = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            working = true
            scope.launch {
                var pdfError: PdfImportError? = null
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val name = queryDisplayName(context, uri)
                        val bytes = context.contentResolver
                            .openInputStream(uri)?.use { it.readBytes() }
                            ?: throw IllegalArgumentException("empty")
                        Triple(
                            name, bytes,
                            repository.readImportFileAsync(name, bytes)
                        )
                    }.onFailure { error ->
                        if (error is PdfImportException) {
                            pdfError = error.error
                        }
                    }.getOrNull()
                }
                working = false
                if (loaded == null) {
                    onMessage(
                        when (pdfError) {
                            PdfImportError.PASSWORD -> pdfPasswordMessage
                            PdfImportError.NO_ROWS -> pdfNoRowsMessage
                            PdfImportError.IMAGE_NO_ROWS ->
                                imageNoRowsMessage
                            else -> invalidMessage
                        }
                    )
                } else {
                    fileBytes = loaded.second
                    table = loaded.third
                    mapping = repository.guessMapping(loaded.third)
                    analysis = null
                }
            }
        }
    }

    LaunchedEffect(table, mapping, analysisRetry, defaultWalletId) {
        val current = table
        // Clear stale analysis so Import cannot run on old mapping.
        analysis = null
        analysisFailed = false
        if (current == null) {
            analysing = false
        } else {
            analysing = true
            val loaded = withContext(Dispatchers.IO) {
                runCatching {
                    repository.analyzeImport(
                        current, mapping,
                        defaultWalletName = wallets.firstOrNull {
                            it.wallet.id == defaultWalletId
                        }?.wallet?.name ?: ""
                    )
                }
                    .getOrNull()
            }
            analysis = loaded
            analysisFailed = loaded == null
            analysing = false
        }
    }

    fun columnLabel(index: Int): String {
        val headers = table?.headers ?: return ""
        return if (index in headers.indices) {
            headers[index].ifBlank { "Column ${index + 1}" }
        } else {
            context.getString(R.string.column_none)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.import_title), onBack = onBack)
        if (working) {
            Spacer(Modifier.height(12.dp))
            CircularProgressIndicator()
        }
        Spacer(Modifier.height(16.dp))
        Card {
            Text(
                text = stringResource(R.string.import_caption_detail),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    filePicker.launch(
                        arrayOf(
                            "text/csv",
                            "text/comma-separated-values",
                            "application/vnd.openxmlformats-officedocument." +
                                "spreadsheetml.sheet",
                            "application/json",
                            "application/pdf",
                            "text/plain",
                            "image/jpeg",
                            "image/png",
                            "image/webp",
                            "image/gif",
                            "image/bmp",
                            "image/heic",
                            "image/heif",
                            "image/avif"
                        )
                    )
                },
                enabled = !working,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.import_choose_file))
            }
            table?.let { current ->
                Spacer(Modifier.height(10.dp))
                Text(
                    text = stringResource(
                        R.string.import_file_rows,
                        current.sourceName,
                        current.rows.size
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        table?.let { current ->
            Spacer(Modifier.height(14.dp))
            Card {
                if (!current.statement) {
                    Text(
                        text = stringResource(R.string.import_delimiter),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    ChipRow(
                        options = listOf(
                            "," to ",",
                            ";" to ";",
                            "\t" to "Tab",
                            "|" to "|"
                        ),
                        selected = mapping.delimiter.toString(),
                        onSelect = { chosen ->
                            val delimiter = chosen.first()
                            mapping = mapping.copy(delimiter = delimiter)
                            val bytes = fileBytes
                            if (bytes != null && !current.statement &&
                                !current.sourceName.lowercase().endsWith(".xlsx") &&
                                !current.sourceName.lowercase().endsWith(".json")
                            ) {
                                scope.launch {
                                    val reparsed = withContext(Dispatchers.IO) {
                                        runCatching {
                                            val text =
                                                ImportFileType.decodeText(bytes)
                                                    ?: throw IllegalArgumentException(
                                                        "not text"
                                                    )
                                            val rows = CsvFormat.parse(
                                                text,
                                                delimiter
                                            )
                                            val width = rows.maxOfOrNull { it.size } ?: 0
                                            ImportTable(
                                                current.sourceName,
                                                rows.firstOrNull() ?: emptyList(),
                                                rows.map { row ->
                                                    row + List(width - row.size) { "" }
                                                }
                                            )
                                        }.getOrNull()
                                    }
                                    if (reparsed != null) {
                                        table = reparsed
                                        mapping = repository.guessMapping(reparsed)
                                            .copy(delimiter = delimiter)
                                    } else {
                                        onMessage(invalidMessage)
                                    }
                                }
                            }
                        }
                    )
                }
                Spacer(Modifier.height(14.dp))
                Text(
                    text = stringResource(R.string.import_date_format),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                ChipRow(
                    options = listOf(
                        "AUTO" to stringResource(R.string.date_format_auto),
                        "DMY" to stringResource(R.string.date_format_dmy),
                        "MDY" to stringResource(R.string.date_format_mdy),
                        "YMD" to stringResource(R.string.date_format_ymd),
                        "EXCEL_SERIAL" to
                            stringResource(R.string.date_format_excel)
                    ),
                    selected = mapping.dateFormat.name,
                    onSelect = {
                        mapping = mapping.copy(
                            dateFormat = ImportDateFormat.valueOf(it)
                        )
                    }
                )
                Spacer(Modifier.height(10.dp))
                ToggleRow(
                    title = stringResource(R.string.import_has_header),
                    checked = mapping.hasHeader,
                    onCheckedChange = {
                        mapping = mapping.copy(hasHeader = it)
                    }
                )
                Spacer(Modifier.height(10.dp))
                val fields = listOf(
                    "date" to stringResource(R.string.map_date),
                    "amount" to stringResource(R.string.map_amount),
                    "type" to stringResource(R.string.map_type),
                    "category" to stringResource(R.string.map_category),
                    "wallet" to stringResource(R.string.map_wallet),
                    "note" to stringResource(R.string.map_note),
                    "payee" to stringResource(R.string.map_payee)
                )
                for ((field, label) in fields) {
                    val index = when (field) {
                        "date" -> mapping.dateColumn
                        "amount" -> mapping.amountColumn
                        "type" -> mapping.typeColumn
                        "category" -> mapping.categoryColumn
                        "wallet" -> mapping.walletColumn
                        "note" -> mapping.noteColumn
                        else -> mapping.payeeColumn
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ListRowHeight)
                            .clickable { pickerField = field }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = label,
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = columnLabel(index),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = androidx.compose.ui.text.style.TextAlign.End,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))
            Card {
                Text(
                    text = stringResource(R.string.import_preview),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                val currentAnalysis = analysis
                if (currentAnalysis == null && analysisFailed) {
                    Text(
                        text = failedMessage,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(onClick = { analysisRetry++ }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.ai_retry))
                    }
                } else if (currentAnalysis == null) {
                    CircularProgressIndicator()
                } else {
                    Text(
                        text = stringResource(
                            R.string.import_summary,
                            currentAnalysis.validCount,
                            currentAnalysis.duplicateCount,
                            currentAnalysis.errorCount
                        ),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(10.dp))
                    for (result in currentAnalysis.results.take(20)) {
                        val line = buildString {
                            append(result.dateMillis?.let { formatDate(it) } ?: "—")
                            append(" · ")
                            append(result.type ?: "?")
                            append(" · ")
                            append(
                                result.amountMinor?.let {
                                    Money(it).display()
                                } ?: "—"
                            )
                            if (result.walletName.isNotBlank()) {
                                append(" · ").append(result.walletName)
                            }
                            if (result.categoryName.isNotBlank()) {
                                append(" · ").append(result.categoryName)
                            }
                            if (result.note.isNotBlank()) {
                                append(" · ").append(result.note)
                            }
                            when {
                                result.error != null ->
                                    append(" — ").append(result.error)
                                result.duplicate -> append(" — ").append(
                                    context.getString(R.string.import_duplicate)
                                )
                            }
                        }
                        Text(
                            text = line,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.bodySmall,
                            color = if (result.valid) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.error
                            },
                            modifier = Modifier.padding(vertical = 3.dp)
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    ToggleRow(
                        title = stringResource(R.string.import_create_unknown),
                        checked = createUnknown,
                        onCheckedChange = { createUnknown = it }
                    )
                    Spacer(Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.import_default_wallet),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.horizontalScrollWithEdgeFade(bleed = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = defaultWalletId == null,
                            onClick = { defaultWalletId = null },
                            modifier = Modifier.heightIn(min = Sizes.ChipHeight),
                            label = {
                                Text(
                                    stringResource(R.string.column_none),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                        for (walletWithBalance in wallets) {
                            val wallet = walletWithBalance.wallet
                            FilterChip(
                                selected = defaultWalletId == wallet.id,
                                onClick = { defaultWalletId = wallet.id },
                                modifier = Modifier.heightIn(min = Sizes.ChipHeight),
                                label = {
                                    Text(
                                        wallet.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                    val isStatement = current.statement
                    if (isStatement && defaultWalletId == null) {
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = stringResource(
                                R.string.import_choose_wallet_first
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            working = true
                            scope.launch {
                                val batch = withContext(Dispatchers.IO) {
                                    runCatching {
                                        repository.applyImport(
                                            sourceName = current.sourceName,
                                            analysis = currentAnalysis,
                                            createUnknown = createUnknown,
                                            defaultWalletId = defaultWalletId
                                        )
                                    }.getOrNull()
                                }
                                working = false
                                if (batch == null) {
                                    onMessage(failedMessage)
                                } else {
                                    onMessage(
                                        context.getString(
                                            R.string.import_done,
                                            batch.recordCount
                                        )
                                    )
                                    table = null
                                    fileBytes = null
                                    analysis = null
                                }
                            }
                        },
                        enabled = !working && !analysing &&
                            currentAnalysis.validCount > 0 &&
                            (!isStatement || defaultWalletId != null),
                        modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(
                            stringResource(
                                R.string.import_now,
                                currentAnalysis.validCount
                            )
                        )
                    }
                }
            }
        }

        if (batches.isNotEmpty()) {
            Spacer(Modifier.height(14.dp))
            Card {
                Text(
                    text = stringResource(R.string.recent_imports),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Spacer(Modifier.height(8.dp))
                for (batch in batches.take(10)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    R.string.import_batch_line,
                                    batch.sourceName,
                                    batch.recordCount,
                                    formatDateTime(batch.createdAt)
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (batch.undoneAt != null) {
                                Text(
                                    text = stringResource(
                                        R.string.import_undone_label
                                    ),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant
                                )
                            }
                        }
                        if (batch.undoneAt == null) {
                            val withinWindow = System.currentTimeMillis() -
                                batch.createdAt <= 24L * 60 * 60 * 1000
                            TextButton(
                                enabled = undoingId == null,
                                onClick = {
                                    if (!withinWindow) {
                                        onMessage(undoExpiredMessage)
                                    } else {
                                        undoingId = batch.id
                                        scope.launch {
                                            val ok = withContext(Dispatchers.IO) {
                                                runCatching {
                                                    repository.undoImport(
                                                        batch.id
                                                    )
                                                }.getOrDefault(false)
                                            }
                                            undoingId = null
                                            onMessage(
                                                if (ok) {
                                                    undoneMessage
                                                } else {
                                                    undoExpiredMessage
                                                }
                                            )
                                        }
                                    }
                                },
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding
                            ) {
                                Text(
                                    stringResource(R.string.undo_import),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(24.dp))
    }

    pickerField?.let { field ->
        val headers = table?.headers ?: emptyList()
        AppAlertDialog(
            onDismissRequest = { pickerField = null },
            title = { Text(stringResource(R.string.import_preview), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                ) {
                    Text(
                        text = stringResource(R.string.column_none),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ListRowHeight)
                            .clickable {
                                mapping = updateMapping(mapping, field, -1)
                                pickerField = null
                            }
                            .padding(vertical = 12.dp),
                        style = MaterialTheme.typography.bodyLarge
                    )
                    if (headers.isNotEmpty()) RowDivider()
                    headers.forEachIndexed { index, header ->
                        Text(
                            text = header.ifBlank { "Column ${index + 1}" },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = Sizes.ListRowHeight)
                                .clickable {
                                    mapping = updateMapping(mapping, field, index)
                                    pickerField = null
                                }
                                .padding(vertical = 12.dp),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        if (index != headers.lastIndex) RowDivider()
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { pickerField = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}

private fun updateMapping(
    mapping: ImportMapping,
    field: String,
    column: Int
): ImportMapping = when (field) {
    "date" -> mapping.copy(dateColumn = column)
    "amount" -> mapping.copy(amountColumn = column)
    "type" -> mapping.copy(typeColumn = column)
    "category" -> mapping.copy(categoryColumn = column)
    "wallet" -> mapping.copy(walletColumn = column)
    "note" -> mapping.copy(noteColumn = column)
    else -> mapping.copy(payeeColumn = column)
}

private fun queryDisplayName(context: Context, uri: Uri): String {
    var name = uri.lastPathSegment ?: "import"
    runCatching {
        context.contentResolver.query(
            uri,
            arrayOf(android.provider.OpenableColumns.DISPLAY_NAME),
            null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                cursor.getString(0)?.let { name = it }
            }
        }
    }
    return name
}
