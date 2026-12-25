package com.hisabnest.app.ui.ai

import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.common.horizontalScrollWithEdgeFade

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.Sizes

import androidx.compose.foundation.layout.wrapContentHeight

import com.hisabnest.app.ui.common.scrollCue

import com.hisabnest.app.ui.common.verticalScrollWithCue

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.compose.foundation.Image
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Summarize
import androidx.compose.material.icons.filled.ThumbDown
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.ai.AdvisorReply
import com.hisabnest.app.ai.AiActionKind
import com.hisabnest.app.ai.AiActionUndo
import com.hisabnest.app.ai.AiErrorKind
import com.hisabnest.app.ai.AiException
import com.hisabnest.app.ai.AiMemory
import com.hisabnest.app.ai.AiMemoryEngine
import com.hisabnest.app.ai.AiModels
import com.hisabnest.app.ai.AiRepository
import com.hisabnest.app.data.local.AiMessageEntity
import com.hisabnest.app.data.prefs.AppSettings
import com.hisabnest.app.domain.ImageDecode
import com.hisabnest.app.ui.MainViewModel
import com.hisabnest.app.ui.common.CameraCapture
import com.hisabnest.app.ui.common.InAppCameraCaptureDialog
import com.hisabnest.app.ui.common.ConfirmDialog
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.ToggleRow
import com.hisabnest.app.ui.common.formatDateTime
import com.hisabnest.app.ui.common.isBanglaLocale
import com.hisabnest.app.ui.common.moneyText
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.hisabnest.app.ui.common.AppAlertDialog

/** M9 AI hub screens (kit 5.16). AI is optional everywhere. */
@HiltViewModel
class AiViewModel @Inject constructor(
    val repository: AiRepository
) : ViewModel() {
}

/** Localized friendly message for an [AiException]. */
@Composable
fun aiErrorMessage(error: Throwable): String {
    val kind = (error as? AiException)?.kind
    val base = stringResource(
        when (kind) {
            AiErrorKind.NO_KEY -> R.string.ai_error_no_key
            AiErrorKind.CONSENT_REQUIRED -> R.string.ai_error_consent
            AiErrorKind.OFFLINE -> R.string.ai_error_offline
            AiErrorKind.TIMEOUT -> R.string.ai_error_timeout
            AiErrorKind.RATE_LIMITED -> R.string.ai_error_rate
            AiErrorKind.INVALID_KEY -> R.string.ai_error_invalid
            AiErrorKind.MODEL_UNAVAILABLE -> R.string.ai_error_model
            AiErrorKind.SERVER -> R.string.ai_error_server
            AiErrorKind.EMPTY_RESPONSE -> R.string.ai_error_empty
            AiErrorKind.PARSE_FAILED -> R.string.ai_error_parse
            null -> R.string.ai_error_generic
        }
    )
    val detail = (error as? AiException)?.diagnostic()
    return when {
        !detail.isNullOrBlank() ->
            base + "\n" +
                stringResource(R.string.ai_error_detail, detail)
        // Non-AI failures (camera launch/decode) carry their
        // real detail in the message; show it, never hide it
        // behind the generic line.
        error !is AiException &&
            !error.message.isNullOrBlank() -> error.message!!
        else -> base
    }
}

@Composable
internal fun AiCard(onClick: (() -> Unit)? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth()
            .then(
                if (onClick != null) Modifier.clip(RoundedCornerShape(18.dp))
                    .pressClickable(onClick = onClick)
                else Modifier
            ),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Column(Modifier.padding(18.dp), content = content)
    }
}

/** Data-sharing notice shown before the first Gemini use. */
@Composable
internal fun ConsentDialog(
    onAgree: () -> Unit,
    onDismiss: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.ai_consent_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = { Text(stringResource(R.string.ai_consent_body)) },
        confirmButton = {
            TextButton(onClick = onAgree, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.ai_consent_agree), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                Text(stringResource(R.string.ai_consent_not_now), maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
fun AiHubScreen(
    settings: AppSettings,
    aiViewModel: AiViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onAdvisor: () -> Unit,
    onReport: () -> Unit,
    onScan: () -> Unit,
    onParse: () -> Unit,
    onAiSettings: () -> Unit
) {
    val hasKey = remember(settings.aiUsageCount) {
        aiViewModel.repository.hasApiKey()
    }
    Column(
        Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.ai_hub_title), onBack = onBack)
        Text(
            text = stringResource(R.string.ai_hub_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (!hasKey || !settings.aiConsentGiven) {
            AiCard(onClick = onAiSettings) {
                Text(
                    text = stringResource(R.string.ai_no_key_note),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        HubRow(
            icon = Icons.Filled.AutoAwesome,
            title = stringResource(R.string.ai_advisor),
            desc = stringResource(R.string.ai_advisor_desc),
            onClick = onAdvisor
        )
        HubRow(
            icon = Icons.Filled.Summarize,
            title = stringResource(R.string.ai_report),
            desc = stringResource(R.string.ai_report_desc),
            onClick = onReport
        )
        HubRow(
            icon = Icons.Filled.CameraAlt,
            title = stringResource(R.string.fab_scan_receipt),
            desc = stringResource(R.string.ai_scan_desc),
            onClick = onScan
        )
        HubRow(
            icon = Icons.Filled.ContentPaste,
            title = stringResource(R.string.ai_text_parser),
            desc = stringResource(R.string.ai_text_parser_desc),
            onClick = onParse
        )
        HubRow(
            icon = Icons.Filled.Settings,
            title = stringResource(R.string.ai_settings),
            desc = stringResource(R.string.ai_settings_desc),
            onClick = onAiSettings
        )
        Text(
            text = stringResource(R.string.ai_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun HubRow(
    icon: ImageVector,
    title: String,
    desc: String,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = Sizes.RowHeight)
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Row(
            Modifier.padding(18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = desc,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AdvisorScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    aiViewModel: AiViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onReport: () -> Unit = {},
    onAiSettings: () -> Unit = {},
    onMessage: (String) -> Unit
) {
    val repository = aiViewModel.repository
    val messages by repository.messages.collectAsStateWithLifecycle(
        initialValue = emptyList()
    )
    val bangla = isBanglaLocale()
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val copiedMessage = stringResource(R.string.ai_copied)
    val feedbackMessage = stringResource(R.string.ai_feedback_saved)
    val capAppliedMessage = stringResource(R.string.ai_weekend_cap_applied)
    var input by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var busySeconds by remember { mutableStateOf(0) }
    // Optimistic user bubble: shown the instant Send is tapped,
    // before the DB insert/Flow round-trip, so a sent message
    // never looks missing while the answer is being prepared.
    // Hidden once the saved user message lands (count-based, so
    // sending the same text twice still works).
    var pendingUserText by remember { mutableStateOf<String?>(null) }
    var pendingBaseUserCount by remember { mutableStateOf(0) }
    // Cumulative streamed answer while Gemini is still
    // generating: shown live so reading starts in seconds,
    // replaced by the saved message when it completes.
    var streamingText by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var lastQuestion by rememberSaveable { mutableStateOf("") }
    var showClear by remember { mutableStateOf(false) }
    var reportFor by remember { mutableStateOf<AiMessageEntity?>(null) }
    var weekendCap by remember { mutableStateOf<Long?>(null) }
    var appliedCap by remember { mutableStateOf<Long?>(null) }
    var capApplying by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    var capCurrency by remember { mutableStateOf(settings.mainCurrency) }
    var showConsent by remember { mutableStateOf(false) }
    var pendingQuestion by remember { mutableStateOf<String?>(null) }
    // AI chat photo upload: attached photo awaiting send, its
    // consent/retry bookkeeping. The bitmap is session-only; the
    // chat history keeps the caption/"Photo" user message.
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var showPhotoChooser by remember { mutableStateOf(false) }
    var pendingPhoto by remember { mutableStateOf(false) }
    var photoMessageAdded by remember { mutableStateOf(false) }
    var photoFailed by remember { mutableStateOf(false) }
    var lastPhotoCaption by rememberSaveable { mutableStateOf("") }
    // Session thumbnails keyed by the sent user-message id, so
    // the chat bubble shows the photo, not just the word Photo.
    val photoThumbnails = remember { mutableStateMapOf<String, Bitmap>() }
    var photoMessageId by remember { mutableStateOf<String?>(null) }
    val photoDecodeFailed =
        stringResource(R.string.ai_photo_decode_failed)
    val photoOcrFailed = stringResource(R.string.ai_photo_ocr_failed)
    val photoOcrFailedGemini =
        stringResource(R.string.ai_photo_ocr_failed_gemini)
    val photoModelPreparing =
        stringResource(R.string.ai_photo_model_preparing)
    val photoCameraFailedDetail =
        stringResource(R.string.camera_failed_detail, "%1\$s")
    val listState = rememberLazyListState()
    // Precompute each reply's preceding question once per message
    // list instead of scanning all earlier messages per item.
    val precedingQuestions = remember(messages) {
        var lastUser: String? = null
        messages.map { message ->
            val question = lastUser
            if (message.role == "USER") lastUser = message.text
            question
        }
    }
    val context = LocalContext.current
    var listening by remember { mutableStateOf(false) }
    // In-app voice sheet state: live partial transcript and
    // microphone level (from RMS) are shown in our own themed
    // sheet instead of the phone maker's voice popup.
    var showVoiceSheet by remember { mutableStateOf(false) }
    var voiceTranscript by remember { mutableStateOf("") }
    var voiceLevel by remember { mutableFloatStateOf(0f) }
    var voiceSheetError by remember { mutableStateOf<String?>(null) }
    // No language selector: voice is auto-detect. The
    // recognizer always gets Bangla + English together (see
    // voicePrimaryLanguage), so Bangla, English and mixed
    // Banglish speech all work without choosing first.
    var voiceSession by remember { mutableStateOf(0) }
    var voiceFinishing by remember { mutableStateOf(false) }
    var showVoiceRationale by remember { mutableStateOf(false) }
    val voiceNoSpeech = stringResource(R.string.ai_voice_no_speech)
    val voiceUnavailable =
        stringResource(R.string.ai_voice_unavailable)
    val voiceError = stringResource(R.string.ai_voice_error)
    val voiceDenied =
        stringResource(R.string.ai_voice_permission_denied)
    var recognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            recognizer?.destroy()
            recognizer = null
        }
    }

    // Always scroll to the true last item (messages, then
    // confirm cards, then the pending bubble / busy row).
    // Scrolling to messages.size landed on a confirm card and
    // pushed the newest user bubble/thinking row off-screen.
    LaunchedEffect(
        messages.size, pendingUserText, busy, error,
        streamingText.isNotBlank()
    ) {
        if (messages.isNotEmpty() || pendingUserText != null) {
            kotlinx.coroutines.delay(50)
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) {
                listState.animateScrollToItem(last, 10000)
            }
        }
    }
    LaunchedEffect(busy) {
        busySeconds = 0
        while (busy) {
            kotlinx.coroutines.delay(1000)
            if (busy) busySeconds++
        }
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    val lifecycleState by lifecycleOwner.lifecycle.currentStateFlow
        .collectAsStateWithLifecycle()
    LaunchedEffect(lifecycleState, settings) {
        if (lifecycleState == Lifecycle.State.RESUMED) {
            runCatching {
                val context = repository.buildContext(settings)
                weekendCap = context.weekendCapMinor
                capCurrency = context.currency
            }
        }
    }

    // Session-only confirm-card state, keyed by assistant message id.
    val candidateReplies = remember { mutableStateMapOf<String, AdvisorReply>() }
    val candidateStates =
        remember { mutableStateMapOf<String, CandidateCardState>() }
    val candidateRecordIds = remember { mutableStateMapOf<String, String>() }
    // Permission-card actions share the candidate card states:
    // PENDING -> Allow executes, Cancel dismisses (nothing runs),
    // ADDED -> Undo when a safe undo token exists.
    val actionReplies = remember { mutableStateMapOf<String, AdvisorReply>() }
    val actionStates =
        remember { mutableStateMapOf<String, CandidateCardState>() }
    val actionUndos =
        remember { mutableStateMapOf<String, AiActionUndo>() }
    // Gemini-failed answers answered on-device: keep detail+Retry.
    val fallbackErrors =
        remember { mutableStateMapOf<String, AiException>() }
    // When a permission/candidate card appears, scroll it
    // fully into view (it is a separate item after messages).
    LaunchedEffect(actionReplies.size, candidateReplies.size) {
        if ((actionReplies.isNotEmpty() ||
                candidateReplies.isNotEmpty()) &&
            messages.isNotEmpty()
        ) {
            val last = listState.layoutInfo.totalItemsCount - 1
            if (last >= 0) {
                listState.animateScrollToItem(last, 10000)
            }
        }
    }

    fun rememberCandidateReply(reply: AdvisorReply) {
        reply.geminiError?.let { fallbackErrors[reply.messageId] = it }
        // A corrected restatement of the same money (e.g.
        // "30k cash a add koro" then "30k cash salary chilo")
        // supersedes the older still-pending card for the same
        // amount/currency/wallet, so approving both cards can
        // never save the same record twice. Cards already
        // added are untouched.
        val newAmount = reply.candidate?.amountMinor
            ?: reply.action?.proposal?.takeIf {
                it.kind == AiActionKind.ADD_WALLET_AND_RECORD
            }?.amountMinor
        val newCurrency = reply.candidate?.currency
            ?: reply.action?.proposal?.currency
        val newWallet = reply.candidate?.walletHint
            ?: reply.walletName
            ?: reply.action?.proposal?.name
        if (newAmount != null && newCurrency != null) {
            fun sameWallet(oldWallet: String?): Boolean =
                newWallet.isNullOrBlank() ||
                    oldWallet.isNullOrBlank() ||
                    oldWallet.equals(newWallet, ignoreCase = true)
            candidateReplies.keys.toList().forEach { id ->
                val old = candidateReplies[id]
                val oldCandidate = old?.candidate
                if (id != reply.messageId &&
                    candidateStates[id] ==
                    CandidateCardState.PENDING &&
                    oldCandidate != null &&
                    oldCandidate.amountMinor == newAmount &&
                    oldCandidate.currency == newCurrency &&
                    sameWallet(
                        oldCandidate.walletHint ?: old?.walletName
                    )
                ) {
                    candidateReplies.remove(id)
                    candidateStates.remove(id)
                }
            }
            actionReplies.keys.toList().forEach { id ->
                val old = actionReplies[id]?.action?.proposal
                if (id != reply.messageId &&
                    actionStates[id] ==
                    CandidateCardState.PENDING &&
                    old?.kind ==
                    AiActionKind.ADD_WALLET_AND_RECORD &&
                    old.amountMinor == newAmount &&
                    old.currency == newCurrency &&
                    sameWallet(old.name)
                ) {
                    actionReplies.remove(id)
                    actionStates.remove(id)
                }
            }
        }
        // A fresh reply is a fresh suggestion: reset the card
        // even when addAssistantMessage deduped identical text
        // onto an earlier message id (e.g. two photos in a row
        // both finding a record), or the new card would stay
        // hidden behind the old Added/Dismissed state.
        if (reply.action != null) {
            actionReplies[reply.messageId] = reply
            actionStates[reply.messageId] =
                CandidateCardState.PENDING
        }
        if (reply.candidate == null) return
        candidateReplies[reply.messageId] = reply
        candidateStates[reply.messageId] =
            CandidateCardState.PENDING
    }

    fun executeAction(reply: AdvisorReply) {
        // Double-tap guard: only a pending card can run, once,
        // and only from this Allow tap.
        if (actionStates[reply.messageId] !=
            CandidateCardState.PENDING
        ) {
            return
        }
        actionStates[reply.messageId] = CandidateCardState.ADDING
        scope.launch {
            runCatching { repository.executeAiAction(reply) }
                .onSuccess { undo ->
                    if (undo != null) {
                        actionUndos[reply.messageId] = undo
                    }
                    actionStates[reply.messageId] =
                        CandidateCardState.ADDED
                }
                .onFailure {
                    actionStates[reply.messageId] =
                        CandidateCardState.PENDING
                    onMessage(failedMessage)
                }
        }
    }

    fun undoAction(reply: AdvisorReply) {
        if (actionStates[reply.messageId] !=
            CandidateCardState.ADDED
        ) {
            return
        }
        val undo = actionUndos[reply.messageId] ?: return
        actionStates[reply.messageId] = CandidateCardState.UNDOING
        scope.launch {
            runCatching { repository.undoAiAction(undo) }
                .onSuccess {
                    actionUndos.remove(reply.messageId)
                    actionStates[reply.messageId] =
                        CandidateCardState.UNDONE
                }
                .onFailure {
                    actionStates[reply.messageId] =
                        CandidateCardState.ADDED
                    onMessage(failedMessage)
                }
        }
    }

    fun addCandidate(reply: AdvisorReply) {
        // Double-tap guard: only a pending card can be added, once.
        if (candidateStates[reply.messageId] != CandidateCardState.PENDING) {
            return
        }
        if (reply.walletId == null) return
        candidateStates[reply.messageId] = CandidateCardState.ADDING
        scope.launch {
            runCatching { repository.addCandidateRecord(reply) }
                .onSuccess { recordId ->
                    candidateRecordIds[reply.messageId] = recordId
                    candidateStates[reply.messageId] =
                        CandidateCardState.ADDED
                }
                .onFailure {
                    candidateStates[reply.messageId] =
                        CandidateCardState.PENDING
                    onMessage(failedMessage)
                }
        }
    }

    fun undoCandidate(reply: AdvisorReply) {
        if (candidateStates[reply.messageId] != CandidateCardState.ADDED) {
            return
        }
        val recordId = candidateRecordIds[reply.messageId]
        if (recordId == null) {
            onMessage(failedMessage)
            return
        }
        candidateStates[reply.messageId] = CandidateCardState.UNDOING
        scope.launch {
            runCatching { repository.undoCandidateRecord(reply, recordId) }
                .onSuccess {
                    candidateRecordIds.remove(reply.messageId)
                    candidateStates[reply.messageId] =
                        CandidateCardState.UNDONE
                }
                .onFailure {
                    candidateStates[reply.messageId] =
                        CandidateCardState.ADDED
                    onMessage(failedMessage)
                }
        }
    }

    fun ask(
        question: String,
        isRetry: Boolean = false,
        clearInputOnSuccess: Boolean = false
    ) {
        val trimmed = question.trim()
        if (trimmed.isEmpty() || busy) return
        photoFailed = false
        // First Gemini use needs explicit data-sharing consent.
        if (repository.hasApiKey() && !settings.aiConsentGiven) {
            pendingQuestion = trimmed
            showConsent = true
            return
        }
        busy = true
        streamingText = ""
        error = null
        lastQuestion = trimmed
        if (!isRetry) {
            pendingBaseUserCount =
                messages.count { it.role == "USER" }
            pendingUserText = trimmed
        }
        // Clear the box the moment the message is sent, not
        // after the (possibly slow) answer arrives.
        if (clearInputOnSuccess && input.trim() == trimmed) {
            input = ""
        }
        scope.launch {
            runCatching {
                if (!isRetry) repository.addUserMessage(trimmed)
                repository.answerAdvisor(
                    settings, trimmed, bangla
                ) { partial -> streamingText = partial }
            }.onSuccess { reply ->
                rememberCandidateReply(reply)
            }.onFailure { error = it }
            pendingUserText = null
            streamingText = ""
            busy = false
        }
    }

    // Voice command: Android speech recognition turns speech
    // into text, then the transcript goes through the same ask()
    // path as typed text, so it works fully on-device WITHOUT a
    // Gemini key (Gemini only affects how the answer is made).
    // Listening happens in our own themed sheet with the live
    // partial transcript and a microphone level meter; the
    // phone maker's voice popup (e.g. Mi AI on Xiaomi) is NOT
    // launched automatically any more. If the in-app recognizer
    // errors, we retry once in-app (on-device recognizer when
    // the phone has one); the system voice screen is only
    // offered as a button inside the sheet if that still fails.
    fun voiceToast(message: String) {
        // One channel only: Toast + snackbar together overlapped
        // as a ghost double popup over the sheet/input.
        onMessage(message)
    }
    fun closeVoiceSheet() {
        // Invalidate any late recognizer callbacks so a cancelled
        // or finished session can never send text afterwards.
        voiceSession++
        recognizer?.cancel()
        listening = false
        voiceFinishing = false
        voiceLevel = 0f
        showVoiceSheet = false
    }
    fun handleTranscript(transcript: String) {
        val text = transcript.trim()
        closeVoiceSheet()
        if (text.isEmpty()) {
            voiceToast(voiceNoSpeech)
        } else {
            input = text
            ask(text, clearInputOnSuccess = true)
        }
    }
    val voiceIntentLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        listening = false
        showVoiceSheet = false
        if (result.resultCode == Activity.RESULT_OK) {
            val transcript = result.data
                ?.getStringArrayListExtra(
                    RecognizerIntent.EXTRA_RESULTS
                )?.firstOrNull().orEmpty()
            handleTranscript(transcript)
        }
        // Cancelled by user: stay silent, typing still works.
    }
    // Auto-detect: app language is the primary model and the
    // other language is always passed as an additional
    // language, so the recognizer itself detects Bangla vs
    // English vs mixed Banglish speech. (The explicit
    // language-detection extra is deliberately not used: some
    // OEM services reject the whole request with ERROR_CLIENT
    // when it is present.)
    fun voicePrimaryLanguage(): String =
        if (bangla) "bn-BD" else "en-US"
    fun voiceAdditionalLanguages(): ArrayList<String> =
        arrayListOf(if (bangla) "en-US" else "bn-BD")
    fun launchSystemVoiceInput() {
        // Last resort only, from the button inside our sheet:
        // this opens the phone's own voice screen.
        val language = voicePrimaryLanguage()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, language)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, language
            )
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            .putStringArrayListExtra(
                "android.speech.extra.ADDITIONAL_LANGUAGES",
                voiceAdditionalLanguages()
            )
            .putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                context.getString(R.string.ai_voice_listening)
            )
        closeVoiceSheet()
        runCatching { voiceIntentLauncher.launch(intent) }
            .onSuccess { listening = true }
            .onFailure {
                listening = false
                voiceToast(voiceUnavailable)
            }
    }
    fun startListening(attempt: Int = 0) {
        if (busy) return
        showVoiceSheet = true
        voiceSheetError = null
        voiceFinishing = false
        if (attempt == 0) voiceTranscript = ""
        voiceLevel = 0f
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            listening = false
            voiceSheetError = voiceDenied
            return
        }
        val onDeviceAvailable = Build.VERSION.SDK_INT >= 31 &&
            runCatching {
                SpeechRecognizer
                    .isOnDeviceRecognitionAvailable(context)
            }.getOrDefault(false)
        // On Xiaomi/MIUI the DEFAULT recognition service is
        // often Mi AI, which stops immediately for third-party
        // in-app recognizers (its own voice screen works, the
        // embedded service does not) -- that was the "Voice
        // input stopped" in every language. So build a service
        // chain and try each in turn inside our sheet: Google
        // first, then other non-Xiaomi services, then the
        // on-device recognizer, then the system default last.
        // The Mi AI screen is never launched automatically.
        val services = runCatching {
            context.packageManager.queryIntentServices(
                Intent("android.speech.RecognitionService"), 0
            ).mapNotNull { info ->
                val si = info.serviceInfo ?: return@mapNotNull null
                ComponentName(si.packageName, si.name)
            }
        }.getOrDefault(emptyList())
        fun isXiaomi(c: ComponentName): Boolean {
            val pkg = c.packageName.lowercase()
            return "xiaomi" in pkg || "miui" in pkg ||
                "mibrain" in pkg
        }
        // Short proven chain only. Trying every installed
        // service (incl. duplicate Google tts/as entries) made
        // each bind/unbind fail with ERROR_CLIENT (5) and the
        // sheet flickered through services before erroring.
        val chain = mutableListOf<ComponentName?>()
        services.filter {
            it.packageName ==
                "com.google.android.googlequicksearchbox"
        }.forEach { if (it !in chain) chain.add(it) }
        // null entry = on-device recognizer (when available),
        // represented by a second null-safe marker below.
        val useOnDeviceAt = if (onDeviceAvailable) chain.size else -1
        if (onDeviceAvailable) chain.add(null)
        services.firstOrNull { isXiaomi(it) }
            ?.let { if (it !in chain) chain.add(it) }
        if (chain.isEmpty()) chain.add(null)
        if (!SpeechRecognizer.isRecognitionAvailable(context) &&
            !onDeviceAvailable && services.isEmpty()
        ) {
            listening = false
            voiceSheetError = voiceUnavailable
            return
        }
        if (attempt >= chain.size) {
            listening = false
            voiceSheetError = voiceError
            return
        }
        // Fresh recognizer every attempt: reusing one after an
        // error leaves it RECOGNIZER_BUSY forever on many phones.
        // The session counter makes callbacks from a cancelled
        // or replaced recognizer harmless.
        val session = ++voiceSession
        recognizer?.cancel()
        recognizer?.destroy()
        val component = chain[attempt]
        val speech = runCatching {
            when {
                attempt == useOnDeviceAt && onDeviceAvailable ->
                    SpeechRecognizer
                        .createOnDeviceSpeechRecognizer(context)
                component != null -> SpeechRecognizer
                    .createSpeechRecognizer(context, component)
                else -> SpeechRecognizer
                    .createSpeechRecognizer(context)
            }
        }.getOrNull()
        if (speech == null) {
            if (attempt + 1 < chain.size) {
                scope.launch {
                    delay(700)
                    if (showVoiceSheet && session == voiceSession) {
                        startListening(attempt + 1)
                    }
                }
            } else {
                listening = false
                voiceSheetError = voiceError
            }
            return
        }
        recognizer = speech
        val startedAt = System.currentTimeMillis()
        var becameReady = false
        fun retryOrShowError(errorCode: Int) {
            listening = false
            voiceLevel = 0f
            if (attempt + 1 < chain.size && showVoiceSheet) {
                // Try the next recognition service in-app
                // instead of giving up / opening Mi AI.
                scope.launch {
                    // Let the failed service fully unbind first;
                    // starting the next recognizer immediately
                    // returns ERROR_CLIENT (5) on MIUI.
                    delay(700)
                    if (showVoiceSheet && session == voiceSession) {
                        startListening(attempt + 1)
                    }
                }
            } else {
                // Error code shown so a device report says
                // exactly which failure the phone returned.
                voiceSheetError = "$voiceError ($errorCode)"
            }
        }
        speech.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (session != voiceSession) return
                becameReady = true
                listening = true
                voiceSheetError = null
            }
            override fun onBeginningOfSpeech() {
                if (session != voiceSession) return
                becameReady = true
                listening = true
            }
            override fun onRmsChanged(rmsdB: Float) {
                if (session != voiceSession) return
                becameReady = true
                // RMS is roughly -2..10 dB; normalise to 0..1
                // and smooth so the meter rises fast, falls soft.
                val level = ((rmsdB + 2f) / 12f)
                    .coerceIn(0f, 1f)
                voiceLevel = maxOf(level, voiceLevel * 0.82f)
            }
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                if (session != voiceSession) return
                voiceLevel = 0f
            }
            override fun onError(errorCode: Int) {
                if (session != voiceSession) return
                // Done was tapped and we already have words:
                // use them instead of reporting an error.
                if (voiceTranscript.isNotBlank()) {
                    handleTranscript(voiceTranscript)
                    return
                }
                val instantFailure =
                    System.currentTimeMillis() - startedAt < 1500 &&
                        !becameReady
                when (errorCode) {
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                        // Service-side permission error while the
                        // app permission IS granted is a broken
                        // service, not a user denial: try next.
                        val granted = ContextCompat
                            .checkSelfPermission(
                                context,
                                Manifest.permission.RECORD_AUDIO
                            ) == PackageManager.PERMISSION_GRANTED
                        if (granted) {
                            retryOrShowError(errorCode)
                        } else {
                            listening = false
                            voiceLevel = 0f
                            voiceSheetError = voiceDenied
                        }
                    }
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                        // An instant no-match before the mic
                        // ever became ready is a broken service
                        // (Mi AI embedded), not silence: try the
                        // next service. A real timeout after
                        // ready means nothing was heard.
                        if (instantFailure) {
                            retryOrShowError(errorCode)
                        } else {
                            listening = false
                            voiceLevel = 0f
                            voiceSheetError = voiceNoSpeech
                        }
                    }
                    else -> retryOrShowError(errorCode)
                }
            }
            override fun onResults(results: Bundle?) {
                if (session != voiceSession) return
                val text = results?.getStringArrayList(
                    SpeechRecognizer.RESULTS_RECOGNITION
                )?.firstOrNull()?.trim().orEmpty()
                handleTranscript(
                    text.ifBlank { voiceTranscript }
                )
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (session != voiceSession) return
                val partial = partialResults
                    ?.getStringArrayList(
                        SpeechRecognizer.RESULTS_RECOGNITION
                    )?.firstOrNull()?.trim().orEmpty()
                // Live transcript in the sheet, in whichever
                // script the recognizer returns: Bangla words
                // in Bangla script, English in English, mixed
                // speech as Banglish.
                if (partial.isNotEmpty()) {
                    voiceTranscript = partial
                }
            }
            override fun onEvent(
                eventType: Int,
                params: Bundle?
            ) {}
        })
        val primary = voicePrimaryLanguage()
        val additional = voiceAdditionalLanguages()
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, primary)
            .putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, primary
            )
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            // Some OEM recognition services reject embedded
            // requests that do not name the calling package.
            .putExtra(
                RecognizerIntent.EXTRA_CALLING_PACKAGE,
                context.packageName
            )
        // Plain intent on every attempt: language-detection /
        // silence extras made some services reject the whole
        // request instantly with ERROR_CLIENT (5).
        intent.putStringArrayListExtra(
            "android.speech.extra.ADDITIONAL_LANGUAGES",
            additional
        )
        listening = true
        runCatching { speech.startListening(intent) }
            .onFailure {
                retryOrShowError(
                    SpeechRecognizer.ERROR_CLIENT
                )
            }
    }
    fun stopVoiceAndSend() {
        if (voiceFinishing) return
        voiceFinishing = true
        val heard = voiceTranscript
        runCatching { recognizer?.stopListening() }
        // Final results normally arrive at once; if the phone
        // never sends them, fall back to the live transcript
        // already shown instead of hanging in the sheet.
        scope.launch {
            delay(1200)
            if (showVoiceSheet && voiceFinishing) {
                handleTranscript(heard.ifBlank { voiceTranscript })
            }
        }
    }
    val voicePermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            // Let the permission dialog fully close first;
            // starting during its dismiss errors instantly.
            scope.launch {
                delay(450)
                startListening()
            }
        } else {
            voiceToast(voiceDenied)
        }
    }
    fun onVoiceRetry() {
        // Retry must re-run the permission flow when permission
        // is missing, not loop on the denied message.
        if (ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            startListening()
        } else {
            showVoiceSheet = false
            showVoiceRationale = true
        }
    }
    fun onMicTap() {
        when {
            listening || showVoiceSheet -> showVoiceSheet = true
            busy -> voiceToast(voiceError)
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED ->
                startListening()
            else -> {
                showVoiceSheet = false
                showVoiceRationale = true
            }
        }
    }

    // Photo upload: the gallery picker needs no permission
    // (it hands over only the chosen photo); Take photo uses
    // the in-app CameraX camera, which asks for the CAMERA
    // permission with its own rationale, exactly like the
    // receipt scanner. The chooser
    // dialog explains this and where the photo is read before
    // either opens. On send, on-device OCR always runs; Gemini
    // vision joins only with a key + data-sharing consent. The
    // result lands on the same Allow/Cancel card as typed
    // records — nothing is added without Allow.
    fun photoToast(message: String) {
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        onMessage(message)
    }
    fun onPhotoPicked(uri: Uri) {
        scope.launch {
            val decoded = withContext(Dispatchers.IO) {
                runCatching {
                    ImageDecode.decodeScaled(context, uri)
                }.getOrNull()
            }
            if (decoded == null) {
                photoToast(photoDecodeFailed)
            } else {
                attachedBitmap = decoded
                photoMessageAdded = false
                photoFailed = false
            }
        }
    }
    val photoPicker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        // Null means the user backed out: not an error.
        if (uri != null) onPhotoPicked(uri)
    }
    // In-app CameraX capture: the external IMAGE_CAPTURE
    // intent throws SecurityException on Xiaomi/MIUI (see
    // InAppCameraCaptureDialog). The dialog is emitted after
    // the photo chooser below so it stacks on top.
    var showPhotoCamera by rememberSaveable {
        mutableStateOf(false)
    }
    fun launchPhotoGallery() {
        runCatching {
            photoPicker.launch(
                PickVisualMediaRequest(
                    ActivityResultContracts.PickVisualMedia.ImageOnly
                )
            )
        }.onFailure { photoToast(failedMessage) }
    }
    fun launchPhotoCamera() {
        showPhotoCamera = true
    }
    fun sendPhoto(
        caption: String,
        consentOverride: Boolean = false
    ) {
        val bitmap = attachedBitmap ?: return
        if (busy) return
        // First Gemini use needs explicit data-sharing consent,
        // same gate as typed questions.
        if (!consentOverride && repository.hasApiKey() &&
            !settings.aiConsentGiven
        ) {
            pendingPhoto = true
            showConsent = true
            return
        }
        val effectiveSettings = if (consentOverride) {
            settings.copy(aiConsentGiven = true)
        } else {
            settings
        }
        val cleanCaption = caption.trim()
        busy = true
        error = null
        photoFailed = false
        lastPhotoCaption = cleanCaption
        scope.launch {
            // On-device OCR first: with no Gemini to fall back
            // on, an OCR failure keeps the photo and caption
            // attached for a retry instead of sending blind.
            val ocr = runCatching { recognizePhotoText(bitmap) }
            val ocrText = ocr.getOrNull().orEmpty()
            if (ocr.isFailure &&
                !repository.canUseGemini(effectiveSettings)
            ) {
                busy = false
                photoToast(
                    if (isOcrModelPreparing(
                            ocr.exceptionOrNull()!!
                        )
                    ) {
                        photoModelPreparing
                    } else {
                        photoOcrFailed
                    }
                )
                return@launch
            }
            if (ocr.isFailure) photoToast(photoOcrFailedGemini)
            // Compress only when the photo may actually leave
            // the phone; OCR-only sends never encode it.
            var jpegBase64: String? = null
            if (repository.canUseGemini(effectiveSettings)) {
                jpegBase64 = withContext(Dispatchers.Default) {
                    runCatching { photoJpegBase64(bitmap) }
                        .getOrNull()
                }
                if (jpegBase64 == null) {
                    photoToast(photoDecodeFailed)
                }
            }
            runCatching {
                if (!photoMessageAdded) {
                    val sentMessage = repository.addUserMessage(
                        if (cleanCaption.isEmpty()) {
                            context.getString(R.string.ai_photo_sent)
                        } else {
                            context.getString(
                                R.string.ai_photo_sent_caption,
                                cleanCaption
                            )
                        }
                    )
                    photoMessageId = sentMessage.id
                    photoThumbnails[sentMessage.id] = bitmap
                    photoMessageAdded = true
                }
                repository.answerPhoto(
                    effectiveSettings,
                    cleanCaption,
                    jpegBase64,
                    ocrText,
                    bangla
                )
            }.onSuccess { reply ->
                rememberCandidateReply(reply)
                reply.notice?.let { photoToast(it) }
                if (input.trim() == cleanCaption) input = ""
                attachedBitmap = null
                photoMessageAdded = false
            }.onFailure {
                // Photo and caption stay attached; the error
                // card's Retry re-sends without duplicating the
                // user message.
                photoFailed = true
                error = it
            }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp, vertical = 20.dp)
    ) {
        // Source status sits as a small badge beside the title
        // instead of its own row under the header, so the chat
        // list gets that height back. The long explanation stays
        // as the badge's accessibility description.
        val canUseGemini = repository.canUseGemini(settings)
        val hasApiKey = repository.hasApiKey()
        ScreenHeader(
            title = stringResource(R.string.ai_advisor),
            onBack = onBack,
            titleBadge = stringResource(
                when {
                    canUseGemini ->
                        R.string.ai_chat_source_gemini_ready_short
                    hasApiKey ->
                        R.string.ai_chat_source_consent_needed_short
                    else -> R.string.ai_chat_source_local
                }
            ),
            titleBadgeDescription = stringResource(
                when {
                    canUseGemini ->
                        R.string.ai_chat_source_gemini_ready
                    hasApiKey ->
                        R.string.ai_chat_source_consent_needed
                    else -> R.string.ai_chat_source_local
                }
            ),
            actionIcon = {
                var menuOpen by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { menuOpen = true }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                        Icon(
                            imageVector = Icons.Filled.MoreVert,
                            contentDescription = stringResource(R.string.more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = menuOpen,
                        onDismissRequest = { menuOpen = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ai_report), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(Icons.Filled.Summarize, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                onReport()
                            },
                            modifier = Modifier.heightIn(min = Sizes.ListRowHeight)
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ai_settings), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(Icons.Filled.Settings, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                onAiSettings()
                            },
                            modifier = Modifier.heightIn(min = Sizes.ListRowHeight)
                        )
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.ai_clear_chat), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                            leadingIcon = {
                                Icon(Icons.Filled.Delete, contentDescription = null)
                            },
                            onClick = {
                                menuOpen = false
                                showClear = true
                            },
                            modifier = Modifier.heightIn(min = Sizes.ListRowHeight)
                        )
                    }
                }
            }
        )
        Spacer(Modifier.height(8.dp))

        if (messages.isEmpty()) {
            AiCard {
                Text(
                    text = stringResource(R.string.ai_chat_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(Modifier.height(12.dp))
        }

        LazyColumn(
            state = listState,
            modifier = Modifier.weight(1f).scrollCue(listState),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            itemsIndexed(messages, key = { _, it -> it.id }, contentType = { _, it -> it.role }) { index, message ->
                val isUser = message.role == "USER"
                Column(Modifier.fillMaxWidth()) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = if (isUser) 40.dp else 0.dp, end = if (isUser) 0.dp else 40.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUser) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surface
                        },
        border = cardBorder()
    ) {
                        Column(Modifier.padding(14.dp)) {
                            photoThumbnails[message.id]?.let { thumb ->
                                Image(
                                    bitmap = thumb.asImageBitmap(),
                                    contentDescription = stringResource(
                                        R.string.ai_photo_attached
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(180.dp)
                                        .clip(RoundedCornerShape(12.dp)),
                                    contentScale = ContentScale.Crop
                                )
                                Spacer(Modifier.height(8.dp))
                            }
                            Text(
                                text = remember(message.text) {
                                    markdownBold(message.text)
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isUser) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                            if (!isUser) {
                                Text(
                                    text = stringResource(
                                        if (message.source == "GEMINI") {
                                            R.string.ai_chat_source_gemini
                                        } else {
                                            R.string.ai_chat_source_local
                                        }
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row {
                                    IconButton(onClick = {
                                        clipboard.setText(AnnotatedString(message.text))
                                        onMessage(copiedMessage)
                                    },
                                        modifier = Modifier.size(Sizes.IconButtonSize)) {
                                        Icon(
                                            Icons.Filled.ContentCopy,
                                            contentDescription = stringResource(R.string.ai_copy),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    val precedingQuestion =
                                        precedingQuestions.getOrNull(index)
                                    IconButton(
                                        onClick = {
                                            precedingQuestion?.let { question ->
                                                ask(question, isRetry = true)
                                            }
                                        },
                                        enabled = precedingQuestion != null &&
                                            !busy,
                                        modifier = Modifier.size(Sizes.IconButtonSize)
                                    ) {
                                        Icon(
                                            Icons.Filled.Refresh,
                                            contentDescription = stringResource(R.string.ai_regenerate),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            runCatching {
                                                repository.setFeedback(
                                                    message, "LIKE", null
                                                )
                                            }.onSuccess {
                                                onMessage(feedbackMessage)
                                            }.onFailure {
                                                onMessage(failedMessage)
                                            }
                                        }
                                    },
                                        modifier = Modifier.size(Sizes.IconButtonSize)) {
                                        Icon(
                                            Icons.Filled.ThumbUp,
                                            contentDescription = stringResource(R.string.ai_like),
                                            modifier = Modifier.size(18.dp),
                                            tint = if (message.feedback == "LIKE") {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            runCatching {
                                                repository.setFeedback(
                                                    message, "DISLIKE", null
                                                )
                                            }.onSuccess {
                                                onMessage(feedbackMessage)
                                            }.onFailure {
                                                onMessage(failedMessage)
                                            }
                                        }
                                    },
                                        modifier = Modifier.size(Sizes.IconButtonSize)) {
                                        Icon(
                                            Icons.Filled.ThumbDown,
                                            contentDescription = stringResource(R.string.ai_dislike),
                                            modifier = Modifier.size(18.dp),
                                            tint = if (message.feedback == "DISLIKE") {
                                                MaterialTheme.colorScheme.error
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    IconButton(onClick = { reportFor = message }, modifier = Modifier.size(Sizes.IconButtonSize)) {
                                        Icon(
                                            Icons.Filled.Flag,
                                            contentDescription = stringResource(R.string.ai_report_action),
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    val fallbackError = fallbackErrors[message.id]
                    if (!isUser && fallbackError != null) {
                        Spacer(Modifier.height(8.dp))
                        AiCard {
                            Text(
                                text = aiErrorMessage(fallbackError),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error
                            )
                            Spacer(Modifier.height(8.dp))
                            OutlinedButton(
                                onClick = {
                                    val q = messages
                                        .takeWhile { it.id != message.id }
                                        .lastOrNull { it.role == "USER" }
                                        ?.text
                                    if (q != null) {
                                        ask(q, isRetry = true)
                                    }
                                },
                                enabled = !busy,
                                modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                                contentPadding = Sizes.ButtonPadding
                            ) {
                                Text(stringResource(R.string.ai_retry))
                            }
                        }
                    }
                }
            }
            // Permission/candidate cards are their OWN list items
            // after the messages, not nested inside a message
            // item: a card added after the assistant message was
            // already measured could stay invisible below it
            // (photo reply said "Tap Allow" with no card shown).
            val cardMessageIds = messages.map { it.id }.filter { id ->
                (candidateReplies[id]?.candidate != null &&
                    candidateStates[id] != null &&
                    candidateStates[id] !=
                    CandidateCardState.DISMISSED) ||
                    (actionReplies[id]?.action != null &&
                        actionStates[id] != null)
            }
            items(cardMessageIds, key = { "card-" + it }) { cardMessageId ->
        val candidateReply = candidateReplies[cardMessageId]
        val candidateState = candidateStates[cardMessageId]
        if (candidateReply?.candidate != null &&
            candidateState != null &&
            candidateState != CandidateCardState.DISMISSED
        ) {
            Spacer(Modifier.height(8.dp))
            CandidateConfirmCard(
                reply = candidateReply,
                state = candidateState,
                hideBalance = settings.hideBalance,
                onAdd = { addCandidate(candidateReply) },
                onDismiss = {
                    candidateStates[cardMessageId] =
                        CandidateCardState.DISMISSED
                    scope.launch {
                        runCatching {
                            repository.dismissCandidate(
                                candidateReply
                            )
                        }
                    }
                },
                onUndo = { undoCandidate(candidateReply) }
            )
        }
        val actionReply = actionReplies[cardMessageId]
        val actionState = actionStates[cardMessageId]
        if (actionReply?.action != null &&
            actionState != null
        ) {
            Spacer(Modifier.height(8.dp))
            ActionConfirmCard(
                reply = actionReply,
                state = actionState,
                canUndo = actionUndos.containsKey(cardMessageId),
                onAllow = { executeAction(actionReply) },
                onCancel = {
                    // Cancel: nothing is executed.
                    actionStates[cardMessageId] =
                        CandidateCardState.DISMISSED
                },
                onUndo = { undoAction(actionReply) }
            )
        }            }
            val pendingText = pendingUserText?.takeIf {
                messages.count { m -> m.role == "USER" } <=
                    pendingBaseUserCount
            }
            if (pendingText != null) {
                item(key = "pending-user") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 40.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme
                            .primaryContainer,
                        border = cardBorder()
                    ) {
                        Text(
                            text = markdownBold(pendingText),
                            style = MaterialTheme
                                .typography.bodyMedium,
                            color = MaterialTheme.colorScheme
                                .onPrimaryContainer,
                            modifier = Modifier.padding(14.dp)
                        )
                    }
                }
            }
            if (busy && streamingText.isNotBlank()) {
                item {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 40.dp),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder()
                    ) {
                        Column(Modifier.padding(14.dp)) {
                            Text(
                                text = markdownBold(streamingText),
                                style = MaterialTheme
                                    .typography.bodyMedium,
                                color = MaterialTheme
                                    .colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(
                                verticalAlignment =
                                    Alignment.CenterVertically
                            ) {
                                CircularProgressIndicator(
                                    Modifier.size(12.dp)
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = stringResource(
                                        R.string.ai_thinking
                                    ),
                                    style = MaterialTheme
                                        .typography.labelSmall,
                                    color = MaterialTheme
                                        .colorScheme
                                        .onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            } else if (busy) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(R.string.ai_thinking) +
                                if (busySeconds > 2) " ${busySeconds}s" else "",
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            error?.let { failure ->
                item {
                    AiCard {
                        Text(
                            text = aiErrorMessage(failure),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                        Spacer(Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                if (photoFailed &&
                                    attachedBitmap != null
                                ) {
                                    sendPhoto(lastPhotoCaption)
                                } else {
                                    ask(lastQuestion, isRetry = true)
                                }
                            },
                            enabled = (photoFailed ||
                                lastQuestion.isNotBlank()) && !busy,
                            modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(stringResource(R.string.ai_retry))
                        }
                    }
                }
            }
            weekendCap?.let { cap ->
                item {
                    AiCard {
                        Text(
                            text = stringResource(
                                R.string.ai_weekend_cap_text,
                                moneyText(cap, capCurrency, settings.hideBalance)
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(8.dp))
                        Button(
                            enabled = !capApplying && appliedCap != cap,
                            onClick = {
                                capApplying = true
                                scope.launch {
                                    runCatching {
                                        repository.applyWeekendCap(settings)
                                    }.onSuccess {
                                        appliedCap = cap
                                        onMessage(capAppliedMessage)
                                    }.onFailure { error = it }
                                    capApplying = false
                                }
                            },
                            modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding
                        ) {
                            Text(
                                stringResource(
                                    if (appliedCap == cap) {
                                        R.string.done_message
                                    } else {
                                        R.string.ai_weekend_cap_apply
                                    }
                                )
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(6.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .horizontalScrollWithEdgeFade(bleed = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            listOf(
                R.string.ai_suggestion_save,
                R.string.ai_suggestion_overspend,
                R.string.ai_suggestion_plan,
                R.string.ai_suggestion_balance,
                R.string.ai_suggestion_budget,
                R.string.ai_suggestion_bills
            ).forEach { resId ->
                val suggestion = stringResource(resId)
                Surface(
                    modifier = Modifier
                        .heightIn(min = 30.dp)
                        .clickable(enabled = !busy) { ask(suggestion) },
                    shape = RoundedCornerShape(999.dp),
                    // No filled background behind the suggestions:
                    // each text is just an outlined pill on the
                    // page background.
                    color = Color.Transparent,
        border = cardBorder()
    ) {
                    Text(
                        text = suggestion,
                        textAlign = androidx.compose.ui.text.style
                            .TextAlign.Center,
                        modifier = Modifier
                            .wrapContentHeight(
                                androidx.compose.ui.Alignment.CenterVertically
                            )
                            .padding(
                            horizontal = 10.dp,
                            vertical = 6.dp
                        ),
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        attachedBitmap?.let { bitmap ->
            Spacer(Modifier.height(6.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    bitmap = bitmap.asImageBitmap(),
                    contentDescription = stringResource(
                        R.string.ai_photo_attached
                    ),
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(12.dp)),
                    contentScale = ContentScale.Crop
                )
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.ai_photo_attached),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.weight(1f)
                )
                IconButton(
                    onClick = {
                        attachedBitmap = null
                        photoMessageAdded = false
                        photoFailed = false
                    },
                    enabled = !busy,
                    modifier = Modifier.size(Sizes.IconButtonSize)
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = stringResource(
                            R.string.ai_photo_remove
                        ),
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
        Spacer(Modifier.height(6.dp))
        // One pill holds the whole composer: text field, attach,
        // mic and send all sit inside the same rounded container
        // instead of separate boxes side by side.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            border = cardBorder()
        ) {
          Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(start = 6.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
          ) {
                BasicTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 44.dp)
                        .padding(start = 10.dp, end = 4.dp, top = 11.dp, bottom = 11.dp),
                    textStyle = MaterialTheme.typography.bodyMedium
                        .copy(color = MaterialTheme.colorScheme.onSurface),
                    cursorBrush = SolidColor(
                        MaterialTheme.colorScheme.primary
                    ),
                    maxLines = 3,
                    decorationBox = { inner ->
                        Box(contentAlignment = Alignment.CenterStart) {
                            if (input.isEmpty()) {
                                Text(
                                    text = stringResource(
                                        R.string.ai_ask_hint
                                    ),
                                    style = MaterialTheme.typography
                                        .bodyMedium,
                                    color = MaterialTheme.colorScheme
                                        .onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            inner()
                        }
                    }
                )
            IconButton(
                onClick = { showPhotoChooser = true },
                enabled = !busy,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    Icons.Filled.AttachFile,
                    contentDescription = stringResource(
                        R.string.ai_photo_attach
                    ),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
            IconButton(
                onClick = { onMicTap() },
                enabled = !busy || listening,
                modifier = Modifier.size(36.dp)
            ) {
                Icon(
                    if (listening) {
                        Icons.Filled.Stop
                    } else {
                        Icons.Filled.Mic
                    },
                    contentDescription = stringResource(
                        if (listening) {
                            R.string.ai_voice_stop
                        } else {
                            R.string.ai_voice
                        }
                    ),
                    tint = if (listening) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                )
            }
            Button(
                onClick = {
                    if (attachedBitmap != null) {
                        sendPhoto(input)
                    } else {
                        ask(input, clearInputOnSuccess = true)
                    }
                },
                enabled = (input.isNotBlank() ||
                    attachedBitmap != null) && !busy,
                shape = CircleShape,
                modifier = Modifier.size(44.dp),
                contentPadding = androidx.compose.foundation.layout
                    .PaddingValues(0.dp)
            ) {
                Icon(
                    Icons.AutoMirrored.Filled.Send,
                    contentDescription = stringResource(R.string.ai_ask_hint)
                )
            }
          }
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.ai_disclaimer),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }

    if (showPhotoChooser) {
        AppAlertDialog(
            onDismissRequest = { showPhotoChooser = false },
            title = {
                Text(
                    stringResource(R.string.ai_photo_choose_title),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Column {
                    Text(stringResource(R.string.ai_photo_choose_body))
                    Spacer(Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = {
                            showPhotoChooser = false
                            launchPhotoGallery()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Icon(
                            Icons.Filled.PhotoLibrary,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.ai_scan_pick),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = {
                            showPhotoChooser = false
                            launchPhotoCamera()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Icon(
                            Icons.Filled.CameraAlt,
                            contentDescription = null
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(
                            stringResource(R.string.ai_scan_camera),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(
                    onClick = { showPhotoChooser = false },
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
    }
    if (showPhotoCamera) {
        InAppCameraCaptureDialog(
            filePrefix = "ai-chat-photo",
            onCaptured = { uri -> onPhotoPicked(uri) },
            onDismiss = { showPhotoCamera = false },
            onUseGallery = {
                showPhotoCamera = false
                launchPhotoGallery()
            },
            onError = { failure ->
                photoToast(
                    photoCameraFailedDetail.replace(
                        "%1\$s",
                        CameraCapture.errorDetail(failure)
                    )
                )
            }
        )
    }
    if (showVoiceSheet) {
        VoiceListeningSheet(
            transcript = voiceTranscript,
            level = voiceLevel,
            listening = listening,
            error = voiceSheetError,
            onCancel = { closeVoiceSheet() },
            onDone = { stopVoiceAndSend() },
            onRetry = { onVoiceRetry() },
            onSystemFallback = { launchSystemVoiceInput() }
        )
    }
    if (showVoiceRationale) {
        AppAlertDialog(
            onDismissRequest = { showVoiceRationale = false },
            title = {
                Text(stringResource(R.string.ai_voice_rationale_title), maxLines = 2, overflow = TextOverflow.Ellipsis)
            },
            text = {
                Text(stringResource(R.string.ai_voice_rationale_body))
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showVoiceRationale = false
                        voicePermissionLauncher.launch(
                            Manifest.permission.RECORD_AUDIO
                        )
                    },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_voice), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showVoiceRationale = false },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }
    if (showClear) {
        ConfirmDialog(
            title = stringResource(R.string.ai_clear_chat),
            message = stringResource(R.string.ai_clear_chat_confirm),
            confirmText = stringResource(R.string.ai_clear_chat),
            onDismiss = { showClear = false },
            onConfirm = {
                showClear = false
                photoThumbnails.clear()
                candidateReplies.clear()
                actionReplies.clear()
                scope.launch {
                    runCatching { repository.clearChat() }
                        .onFailure { onMessage(failedMessage) }
                }
            }
        )
    }
    reportFor?.let { message ->
        AppAlertDialog(
            onDismissRequest = { reportFor = null },
            title = { Text(stringResource(R.string.ai_report_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column {
                    listOf(
                        "inaccurate" to R.string.ai_report_inaccurate,
                        "harmful" to R.string.ai_report_harmful,
                        "wrong_language" to R.string.ai_report_wrong_language,
                        "other" to R.string.ai_report_other
                    ).forEach { (reason, resId) ->
                        TextButton(onClick = {
                            reportFor = null
                            scope.launch {
                                runCatching {
                                    repository.setFeedback(
                                        message, "REPORTED", reason
                                    )
                                }.onSuccess {
                                    onMessage(feedbackMessage)
                                }.onFailure {
                                    onMessage(failedMessage)
                                }
                            }
                        },
                            modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                            contentPadding = Sizes.ButtonPadding) {
                            Text(stringResource(resId))
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { reportFor = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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
                mainViewModel.setAiConsentGiven(true)
                if (pendingPhoto) {
                    pendingPhoto = false
                    sendPhoto(input, consentOverride = true)
                }
                val question = pendingQuestion
                pendingQuestion = null
                // Consent state updates async; answer on-device this
                // once is wrong, so wait a beat via retry flag: the
                // next ask uses Gemini. Re-ask with consent applied
                // locally by copying settings.
                if (question != null) {
                    busy = true
                    lastQuestion = question
                    scope.launch {
                        runCatching {
                            repository.addUserMessage(question)
                            repository.answerAdvisor(
                                settings.copy(aiConsentGiven = true),
                                question,
                                bangla
                            ) { partial ->
                                streamingText = partial
                            }
                        }.onSuccess { reply ->
                            rememberCandidateReply(reply)
                            if (input.trim() == question) input = ""
                        }.onFailure { error = it }
                        streamingText = ""
                        busy = false
                    }
                }
            },
            onDismiss = {
                showConsent = false
                pendingQuestion = null
                pendingPhoto = false
            }
        )
    }
}

private enum class CandidateCardState {
    PENDING, ADDING, ADDED, UNDOING, UNDONE, DISMISSED
}

/** Confirm-to-add card shown under an assistant message that parsed a record. */
@Composable
private fun CandidateConfirmCard(
    reply: AdvisorReply,
    state: CandidateCardState,
    hideBalance: Boolean,
    onAdd: () -> Unit,
    onDismiss: () -> Unit,
    onUndo: () -> Unit
) {
    val candidate = reply.candidate ?: return
    if (state == CandidateCardState.DISMISSED) return
    val typeLabel = stringResource(
        when {
            candidate.loanKind != null &&
                candidate.flowDirection == "IN" -> R.string.loan_in
            candidate.loanKind != null &&
                candidate.flowDirection == "OUT" -> R.string.loan_out
            candidate.type.uppercase() == "INCOME" -> R.string.income
            candidate.type.uppercase() == "TRANSFER" -> R.string.transfer
            else -> R.string.expense
        }
    )
    val sign = when {
        candidate.type.uppercase() == "INCOME" ||
            candidate.flowDirection == "IN" -> "+ "
        candidate.type.uppercase() == "EXPENSE" ||
            candidate.flowDirection == "OUT" -> "− "
        else -> ""
    }
    // The loan label already says the direction; repeating
    // "Loan received" beside "Loan in (+)" only muddles it.
    val category = if (candidate.loanKind != null) {
        null
    } else {
        (reply.categoryName ?: candidate.categoryHint)
            ?.takeIf { it.isNotBlank() }
    }
    val wallet = (reply.walletName ?: candidate.walletHint)
        ?.takeIf { it.isNotBlank() }
    val details = listOfNotNull(
        sign + moneyText(candidate.amountMinor, candidate.currency, hideBalance),
        typeLabel,
        category,
        wallet
    ).joinToString(" \u00b7 ")
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 40.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = stringResource(
                    when (state) {
                        CandidateCardState.ADDED,
                        CandidateCardState.UNDOING -> R.string.ai_record_added
                        CandidateCardState.UNDONE -> R.string.ai_record_undone
                        else -> R.string.ai_confirm_record_title
                    }
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = details,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            candidate.note?.takeIf { it.isNotBlank() }?.let { note ->
                Spacer(Modifier.height(2.dp))
                Text(
                    text = note,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (state == CandidateCardState.PENDING ||
                state == CandidateCardState.ADDING
            ) {
                if (reply.walletId == null) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(R.string.ai_confirm_no_wallet),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAdd,
                        enabled = state == CandidateCardState.PENDING &&
                            reply.walletId != null,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        if (state == CandidateCardState.ADDING) {
                            CircularProgressIndicator(Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.ai_action_allow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        enabled = state == CandidateCardState.PENDING,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else if (state == CandidateCardState.ADDED ||
                state == CandidateCardState.UNDOING
            ) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onUndo,
                    enabled = state == CandidateCardState.ADDED,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (state == CandidateCardState.UNDOING) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.undo))
                }
            }
        }
    }
}

/**
 * Permission card for an advisor action proposal: exact action
 * and details, Allow executes, Cancel changes nothing, Undo
 * appears after Allow when a safe undo exists.
 */
@Composable
private fun ActionConfirmCard(
    reply: AdvisorReply,
    state: CandidateCardState,
    canUndo: Boolean,
    onAllow: () -> Unit,
    onCancel: () -> Unit,
    onUndo: () -> Unit
) {
    val action = reply.action ?: return
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(end = 40.dp),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant,
        border = cardBorder()
    ) {
        Column(Modifier.padding(14.dp)) {
            Text(
                text = stringResource(
                    when (state) {
                        CandidateCardState.ADDED,
                        CandidateCardState.UNDOING ->
                            R.string.ai_action_done
                        CandidateCardState.UNDONE ->
                            R.string.ai_action_undone
                        CandidateCardState.DISMISSED ->
                            R.string.ai_action_cancelled
                        else -> R.string.ai_action_title
                    }
                ),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            action.detailLines.forEach { line ->
                Text(
                    text = line,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (state == CandidateCardState.PENDING ||
                state == CandidateCardState.ADDING
            ) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.ai_action_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = onAllow,
                        enabled = state == CandidateCardState.PENDING,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        if (state == CandidateCardState.ADDING) {
                            CircularProgressIndicator(Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(stringResource(R.string.ai_action_allow), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onCancel,
                        enabled = state == CandidateCardState.PENDING,
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            } else if (
                (state == CandidateCardState.ADDED ||
                    state == CandidateCardState.UNDOING) && canUndo
            ) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onUndo,
                    enabled = state == CandidateCardState.ADDED,
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    if (state == CandidateCardState.UNDOING) {
                        CircularProgressIndicator(Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(stringResource(R.string.undo))
                }
            }
        }
    }
}

@Composable
fun AiReportScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    aiViewModel: AiViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val repository = aiViewModel.repository
    val snapshot by repository.latestSnapshot.collectAsStateWithLifecycle(
        initialValue = null
    )
    val bangla = isBanglaLocale()
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val copiedMessage = stringResource(R.string.ai_copied)
    val shareReportMessage = stringResource(R.string.share_report)
    val shareFailedMessage = stringResource(R.string.share_failed)
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<Throwable?>(null) }
    var showConsent by remember { mutableStateOf(false) }

    val sections = remember(snapshot?.id) {
        snapshot?.let { repository.snapshotSections(it) } ?: emptyList()
    }
    val reportText = remember(sections) {
        sections.joinToString("\n\n") { "${it.first}\n${it.second}" }
    }

    fun generate(consentOverride: Boolean = false) {
        if (busy) return
        if (repository.hasApiKey() && !settings.aiConsentGiven && !consentOverride) {
            showConsent = true
            return
        }
        busy = true
        error = null
        scope.launch {
            runCatching {
                repository.generateReport(
                    if (consentOverride) {
                        settings.copy(aiConsentGiven = true)
                    } else {
                        settings
                    },
                    bangla
                )
            }.onFailure { error = it }
            busy = false
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.ai_report), onBack = onBack)
        if (snapshot == null) {
            AiCard {
                Text(
                    text = stringResource(R.string.ai_report_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        } else {
            Text(
                text = stringResource(
                    if (snapshot!!.kind == "AI_REPORT") {
                        R.string.ai_report_source_gemini
                    } else {
                        R.string.ai_report_source_local
                    }
                ) + " · " + stringResource(
                    R.string.ai_report_cached,
                    formatDateTime(snapshot!!.createdAt)
                ),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            sections.forEach { (title, body) ->
                AiCard {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = body,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        error?.let { failure ->
            AiCard {
                Text(
                    text = aiErrorMessage(failure),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
        if (busy) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(18.dp))
                Spacer(Modifier.width(10.dp))
                Text(
                    text = stringResource(R.string.ai_thinking),
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Button(
            onClick = { generate() },
            enabled = !busy,
            modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
            shape = RoundedCornerShape(14.dp),
            contentPadding = Sizes.ButtonPadding
        ) {
            Text(
                stringResource(
                    if (snapshot == null) {
                        R.string.ai_report_generate
                    } else {
                        R.string.ai_report_regenerate
                    }
                )
            )
        }
        if (sections.isNotEmpty()) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = {
                        clipboard.setText(AnnotatedString(reportText))
                        onMessage(copiedMessage)
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Icon(Icons.Filled.ContentCopy, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.ai_copy),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = {
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, reportText)
                        }
                        runCatching {
                            context.startActivity(
                                Intent.createChooser(
                                    intent, shareReportMessage
                                )
                            )
                        }.onFailure { onMessage(shareFailedMessage) }
                    },
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Icon(Icons.Filled.Share, contentDescription = null)
                    Spacer(Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.share_report),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
        Text(
            text = stringResource(R.string.ai_disclaimer),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }

    if (showConsent) {
        ConsentDialog(
            onAgree = {
                showConsent = false
                mainViewModel.setAiConsentGiven(true)
                generate(consentOverride = true)
            },
            onDismiss = { showConsent = false }
        )
    }
}

@Composable
private fun AiModelOptionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (selected) {
                    FontWeight.Bold
                } else {
                    FontWeight.Normal
                },
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (selected) {
            Text(
                text = stringResource(R.string.ai_model_selected),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
fun AiSettingsScreen(
    settings: AppSettings,
    mainViewModel: MainViewModel,
    aiViewModel: AiViewModel = hiltViewModel(),
    onBack: () -> Unit,
    onMessage: (String) -> Unit
) {
    val repository = aiViewModel.repository
    var keyInput by remember { mutableStateOf("") }
    var masked by remember { mutableStateOf(repository.maskedApiKey()) }
    var showConsent by remember { mutableStateOf(false) }
    var showKeyGuide by remember { mutableStateOf(false) }
    var showClearMemory by remember { mutableStateOf(false) }
    val memoryScope = rememberCoroutineScope()
    var testBusy by remember { mutableStateOf(false) }
    var testResult by remember { mutableStateOf<String?>(null) }
    var testError by remember { mutableStateOf<Throwable?>(null) }
    var availableModels by remember {
        mutableStateOf<List<AiModels.Option>?>(null)
    }
    var modelsBusy by remember { mutableStateOf(false) }
    var modelsError by remember { mutableStateOf<Throwable?>(null) }
    fun loadAvailableModels() {
        if (modelsBusy || masked == null) return
        modelsBusy = true
        modelsError = null
        memoryScope.launch {
            runCatching {
                repository.listAvailableModels(settings)
            }.onSuccess { availableModels = it }
                .onFailure { modelsError = it }
            modelsBusy = false
        }
    }
    // Show the key's real choices without making the user
    // hunt for a refresh button first. Consent is still
    // enforced inside the repository before any network call.
    LaunchedEffect(masked, settings.aiConsentGiven) {
        if (masked != null && settings.aiConsentGiven &&
            availableModels == null && !modelsBusy
        ) {
            loadAvailableModels()
        }
    }
    val aiMemory by repository.aiMemory.collectAsStateWithLifecycle(
        initialValue = AiMemory()
    )
        val memoryClearedMessage = stringResource(R.string.ai_memory_cleared)
    val context = LocalContext.current
    val savedMessage = stringResource(R.string.ai_key_saved)
    val removedMessage = stringResource(R.string.ai_key_removed)
    val failedMessage = stringResource(R.string.action_failed)
    val savedGenericMessage = stringResource(R.string.saved_message)

    Column(
        Modifier
            .fillMaxSize()
            .verticalScrollWithCue()
            .padding(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        ScreenHeader(title = stringResource(R.string.ai_settings), onBack = onBack)

        AiCard {
            Text(
                text = stringResource(R.string.ai_key_label),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.ai_get_key_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = { showKeyGuide = true },
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                shape = RoundedCornerShape(14.dp),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(stringResource(R.string.ai_get_free_key))
            }
            masked?.let {
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.ai_key_masked, it),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = keyInput,
                onValueChange = { keyInput = it },
                label = { Text(stringResource(R.string.ai_key_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                visualTransformation = PasswordVisualTransformation(),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        runCatching { repository.setApiKey(keyInput) }
                            .onSuccess {
                                keyInput = ""
                                masked = repository.maskedApiKey()
                                availableModels = null
                                modelsError = null
                                onMessage(savedMessage)
                            }.onFailure { onMessage(failedMessage) }
                    },
                    enabled = keyInput.isNotBlank(),
                    modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.save), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                if (masked != null) {
                    OutlinedButton(
                        onClick = {
                            runCatching { repository.setApiKey(null) }
                                .onSuccess {
                                    masked = null
                                    availableModels = null
                                    modelsError = null
                                    onMessage(removedMessage)
                                }.onFailure { onMessage(failedMessage) }
                        },
                        modifier = Modifier.weight(1f).heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.ai_key_remove), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            // Consent belongs with the key it enables, so it
            // lives in this same card instead of a separate
            // "Before using AI" card further down the screen.
            Spacer(Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.ai_consent_title),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.ai_consent_body),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            ToggleRow(
                title = stringResource(R.string.ai_consent_toggle),
                checked = settings.aiConsentGiven,
                onCheckedChange = { enabled ->
                    if (enabled) {
                        showConsent = true
                    } else {
                        mainViewModel.setAiConsentGiven(false)
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.ai_usage_count, settings.aiUsageCount),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        AiCard {
            Text(
                text = stringResource(R.string.ai_available_models),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = stringResource(
                    R.string.ai_available_models_hint
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { loadAvailableModels() },
                enabled = !modelsBusy && masked != null,
                modifier = Modifier.fillMaxWidth()
                    .heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                if (modelsBusy) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    stringResource(
                        if (modelsBusy) {
                            R.string.ai_loading_models
                        } else {
                            R.string.ai_load_models
                        }
                    )
                )
            }
            modelsError?.let { failure ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = aiErrorMessage(failure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
            availableModels?.let { models ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (models.isEmpty()) {
                        stringResource(R.string.ai_models_empty)
                    } else {
                        stringResource(
                            R.string.ai_models_count, models.size
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
                if (settings.aiCustomModel.isNotBlank() &&
                    models.none {
                        it.id == settings.aiCustomModel
                            .trim().removePrefix("models/")
                    }
                ) {
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            R.string.ai_model_not_available
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
                Spacer(Modifier.height(8.dp))
                AiModelOptionRow(
                    title = stringResource(
                        R.string.ai_model_automatic
                    ),
                    subtitle = AiModels.BALANCED,
                    // A saved paid/Preview model is hidden and
                    // never runs, so Automatic is what is
                    // actually in effect for it too.
                    selected = !AiModels.isFreeTierModel(
                        settings.aiCustomModel
                    ),
                    onClick = {
                        mainViewModel.setAiCustomModel("")
                        onMessage(savedGenericMessage)
                    }
                )
                models.forEach { model ->
                    AiModelOptionRow(
                        title = model.displayName,
                        subtitle = model.id,
                        selected = settings.aiCustomModel
                            .trim().removePrefix("models/") ==
                            model.id,
                        onClick = {
                            mainViewModel.setAiCustomModel(model.id)
                            onMessage(savedGenericMessage)
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = {
                    testBusy = true
                    testResult = null
                    testError = null
                    memoryScope.launch {
                        runCatching {
                            repository.testGeminiKey(settings)
                        }.onSuccess { model ->
                            testResult = model
                        }.onFailure { testError = it }
                        testBusy = false
                    }
                },
                enabled = !testBusy && masked != null,
                modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                contentPadding = Sizes.ButtonPadding
            ) {
                Text(
                    stringResource(
                        if (testBusy) {
                            R.string.ai_test_key_running
                        } else {
                            R.string.ai_test_key
                        }
                    )
                )
            }
            testResult?.let { model ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = stringResource(R.string.ai_test_key_ok, model),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
            testError?.let { failure ->
                Spacer(Modifier.height(8.dp))
                Text(
                    text = aiErrorMessage(failure),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }

        AiCard {
            Text(
                text = stringResource(R.string.ai_memory_title),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = stringResource(R.string.ai_memory_desc),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            ToggleRow(
                title = stringResource(R.string.ai_memory_toggle),
                checked = aiMemory.enabled,
                onCheckedChange = { enabled ->
                    memoryScope.launch {
                        runCatching {
                            repository.setAiMemoryEnabled(enabled)
                        }
                    }
                }
            )
            Spacer(Modifier.height(6.dp))
            val memoryLines = AiMemoryEngine.summaryLines(aiMemory)
            if (memoryLines.isEmpty()) {
                Text(
                    text = stringResource(R.string.ai_memory_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                memoryLines.forEach { line ->
                    Text(
                        text = "\u2022 $line",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = { showClearMemory = true },
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_memory_clear))
                }
            }
        }

    }

    if (showClearMemory) {
        AppAlertDialog(
            onDismissRequest = { showClearMemory = false },
            title = { Text(stringResource(R.string.ai_memory_clear), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Text(stringResource(R.string.ai_memory_clear_confirm))
            },
            confirmButton = {
                Button(onClick = {
                    showClearMemory = false
                    memoryScope.launch {
                        runCatching { repository.clearAiMemory() }
                            .onSuccess { onMessage(memoryClearedMessage) }
                            .onFailure { onMessage(failedMessage) }
                    }
                },
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.ai_memory_clear), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearMemory = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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
                mainViewModel.setAiConsentGiven(true)
            },
            onDismiss = { showConsent = false }
        )
    }

    if (showKeyGuide) {
        val steps = listOf(
            R.string.ai_key_guide_step1,
            R.string.ai_key_guide_step2,
            R.string.ai_key_guide_step3,
            R.string.ai_key_guide_step4,
            R.string.ai_key_guide_step5,
            R.string.ai_key_guide_step6
        )
        AppAlertDialog(
            onDismissRequest = { showKeyGuide = false },
            title = { Text(stringResource(R.string.ai_key_guide_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(
                    Modifier
                        .heightIn(max = 420.dp)
                        .verticalScrollWithCue(showScrollbar = false),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = stringResource(R.string.ai_key_guide_intro),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    steps.forEachIndexed { index, stepRes ->
                        Row(
                            horizontalArrangement =
                                Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "${index + 1}.",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = stringResource(stepRes),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        runCatching {
                            context.startActivity(
                                Intent(
                                    Intent.ACTION_VIEW,
                                    Uri.parse(
                                        "https://aistudio.google.com/apikey"
                                    )
                                )
                            )
                        }.onFailure { onMessage(failedMessage) }
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                    contentPadding = Sizes.ButtonPadding
                ) {
                    Text(stringResource(R.string.ai_key_guide_open), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(onClick = { showKeyGuide = false }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                    Text(stringResource(R.string.ai_key_guide_close), maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}


/** Renders **bold** markdown in AI replies; raw ** never shows. */
internal fun markdownBold(text: String): AnnotatedString =
    buildAnnotatedString {
        var index = 0
        while (index < text.length) {
            val open = text.indexOf("**", index)
            if (open < 0) {
                append(text.substring(index))
                break
            }
            val close = text.indexOf("**", open + 2)
            if (close < 0 || close == open + 2) {
                append(text.substring(index))
                break
            }
            append(text.substring(index, open))
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(text.substring(open + 2, close))
            }
            index = close + 2
        }
    }
