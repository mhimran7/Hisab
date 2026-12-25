package com.hisabnest.app.ui.life

import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.theme.Sizes

import com.hisabnest.app.ui.common.scrollCue

import com.hisabnest.app.ui.common.CuedLazyColumn
import com.hisabnest.app.ui.common.adaptiveListMaxHeight

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Label
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.ContactEntity
import com.hisabnest.app.data.local.LabelEntity
import com.hisabnest.app.data.local.PlaceEntity
import com.hisabnest.app.data.local.RecordListRow
import com.hisabnest.app.core.Money
import com.hisabnest.app.ui.common.RecordRow
import com.hisabnest.app.ui.common.display
import com.hisabnest.app.ui.theme.HisabColors
import com.hisabnest.app.ui.common.ColorPickerRow
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.iconForKey
import com.hisabnest.app.ui.common.parseColorHex
import androidx.compose.ui.platform.LocalConfiguration
import com.hisabnest.app.ui.common.AppAlertDialog

/** Contacts CRUD (kit 5.13): loans, invoices, orders, records link. */
@Composable
fun ContactsScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onRecordClick: (String) -> Unit = {},
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val contacts by lifeViewModel.contacts.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<ContactEntity?>(null) }
    var detail by remember { mutableStateOf<ContactEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<ContactEntity?>(null) }
    var deleteLinkCount by remember { mutableStateOf<Int?>(null) }
    val savedMessage = stringResource(R.string.contacts_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)

    LaunchedEffect(deleteTarget?.id) {
        val target = deleteTarget
        deleteLinkCount = null
        if (target != null) {
            deleteLinkCount = lifeViewModel.contactLinkCount(target.id)
        }
    }

    detail?.let { contact ->
        LinkedTransactionsView(
            title = contact.name,
            subtitle = listOfNotNull(
                contactTypeLabel(contact.type),
                contact.phone?.ifBlank { null },
                contact.email?.ifBlank { null },
                contact.address.ifBlank { null }
            ).joinToString(" · "),
            loadKey = contact.id,
            load = { lifeViewModel.contactTransactions(contact.id) },
            onBack = { detail = null },
            onEdit = { editing = contact },
            onRecordClick = onRecordClick
        )
    }
    if (detail == null) CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.contacts_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.contacts_add
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        if (contacts.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Person,
                    title = stringResource(R.string.contacts_empty_title),
                    message = stringResource(
                        R.string.contacts_empty_message
                    ),
                    cta = stringResource(R.string.contacts_add),
                    onCta = { adding = true }
                )
            }
        }
        items(contacts, key = { it.id }, contentType = { "contacts" }) { contact ->
            LifeCard(onClick = { detail = contact }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(14.dp)) {
                        drawCircle(color = parseColorHex(contact.colorHex))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = contact.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = listOfNotNull(
                                contactTypeLabel(contact.type),
                                contact.phone?.ifBlank { null },
                                contact.email?.ifBlank { null },
                                contact.address.ifBlank { null }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (contact.favorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = stringResource(
                                R.string.contacts_favorite
                            ),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = {
                        deleteLinkCount = null
                        deleteTarget = contact
                    },
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding) {
                        Text(
                            text = stringResource(R.string.delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }

    if (adding) {
        ContactEditorDialog(
            contact = ContactEntity(
                id = "", name = "", createdAt = 0, updatedAt = 0
            ),
            onDismiss = { adding = false },
            onSave = { toSave, done ->
                lifeViewModel.saveContact(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    adding = false
                    }
                }
            }
        )
    }
    editing?.let { contact ->
        ContactEditorDialog(
            contact = contact,
            onDismiss = { editing = null },
            onSave = { toSave, done ->
                lifeViewModel.saveContact(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                        if (detail?.id == toSave.id) detail = toSave
                    editing = null
                    }
                }
            }
        )
    }
    deleteTarget?.let { contact ->
        if (deleteLinkCount == null) {
            AppAlertDialog(
                onDismissRequest = { deleteTarget = null },
                title = { Text(stringResource(R.string.delete), maxLines = 2, overflow = TextOverflow.Ellipsis) },
                text = {
                    androidx.compose.material3.CircularProgressIndicator()
                },
                confirmButton = {},
                dismissButton = {
                    TextButton(onClick = { deleteTarget = null }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
                        Text(stringResource(R.string.cancel), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                },
        tonalElevation = Depth.DialogElevation
    )
        } else ConfirmDeleteDialog(
            message = stringResource(R.string.contacts_delete) +
                if ((deleteLinkCount ?: 0) > 0) {
                    "\n" + stringResource(
                        R.string.contacts_linked_count,
                        deleteLinkCount ?: 0
                    )
                } else {
                    ""
                },
            onDismiss = { deleteTarget = null },
            onConfirm = {
                lifeViewModel.deleteContact(contact) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteTarget = null
                }
            }
        )
    }
}

@Composable
fun contactTypeLabel(type: String): String = stringResource(
    when (type) {
        "SHOP" -> R.string.contacts_type_shop
        "BANK" -> R.string.contacts_type_bank
        "MFS" -> R.string.contacts_type_mfs
        "OTHER" -> R.string.contacts_type_other
        else -> R.string.contacts_type_person
    }
)

@Composable
private fun ContactEditorDialog(
    contact: ContactEntity,
    onDismiss: () -> Unit,
    onSave: (ContactEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember(contact.id) { mutableStateOf(contact.name) }
    var phone by remember(contact.id) {
        mutableStateOf(contact.phone ?: "")
    }
    var email by remember(contact.id) {
        mutableStateOf(contact.email ?: "")
    }
    var address by remember(contact.id) { mutableStateOf(contact.address) }
    var type by remember(contact.id) { mutableStateOf(contact.type) }
    var colorHex by remember(contact.id) {
        mutableStateOf(contact.colorHex)
    }
    var favorite by remember(contact.id) {
        mutableStateOf(contact.favorite)
    }
    var note by remember(contact.id) { mutableStateOf(contact.note) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editorListState = rememberLazyListState()
    LaunchedEffect(error) {
        if (error != null) editorListState.animateScrollToItem(0)
    }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)
    val types = listOf("PERSON", "SHOP", "BANK", "MFS", "OTHER")

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (contact.id.isBlank()) {
                        R.string.contacts_add
                    } else {
                        R.string.contacts_edit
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
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.contacts_name)
                    )
                }
                item {
                    Text(
                        text = stringResource(R.string.contacts_type),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(Modifier.height(6.dp))
                    Column(
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val typeColumns =
                            if (LocalConfiguration.current.screenWidthDp < 360) 2 else 3
                        types.chunked(typeColumns).forEach { rowTypes ->
                            Row(
                                horizontalArrangement =
                                    Arrangement.spacedBy(6.dp)
                            ) {
                                rowTypes.forEach { key ->
                                    val selected = type == key
                                    Surface(
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme
                                                .primary
                                        } else {
                                            MaterialTheme.colorScheme
                                                .surfaceVariant
                                        },
                                        onClick = { type = key },
        border = cardBorder()
    ) {
                                        Text(
                                            text = contactTypeLabel(key),
                                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = Sizes.ButtonHeight)
                                                .padding(
                                                    vertical = 12.dp,
                                                    horizontal = 2.dp
                                                ),
                                            overflow = TextOverflow.Ellipsis,
                                            style = MaterialTheme.typography
                                                .bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme
                                                    .onPrimary
                                            } else {
                                                MaterialTheme.colorScheme
                                                    .onSurface
                                            },
                                            maxLines = 1
                                        )
                                    }
                                }
                                repeat(typeColumns - rowTypes.size) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
                item {
                    LifeTextField(
                        value = phone,
                        onValueChange = { phone = it },
                        label = stringResource(R.string.contacts_phone)
                    )
                }
                item {
                    LifeTextField(
                        value = email,
                        onValueChange = { email = it },
                        label = stringResource(R.string.contacts_email)
                    )
                }
                item {
                    LifeTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = stringResource(R.string.contacts_address)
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
                    ColorPickerRow(
                        selectedHex = colorHex,
                        onPick = { colorHex = it }
                    )
                }
                item {
                    LifeSwitchRow(
                        title = stringResource(
                            R.string.contacts_favorite
                        ),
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
                    if (name.isBlank()) {
                        error = nameRequired
                    } else {
                        saving = true
                        error = null
                        onSave(
                            contact.copy(
                                name = name.trim(),
                                phone = phone.trim().ifBlank { null },
                                email = email.trim().ifBlank { null },
                                address = address.trim(),
                                type = type,
                                colorHex = colorHex,
                                favorite = favorite,
                                note = note.trim()
                            )
                        ) { ok ->
                            saving = false
                            if (!ok) error = failedMessage
                        }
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

/** Places CRUD; records pick a place in the editor. */
@Composable
fun PlacesScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val places by lifeViewModel.places.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<PlaceEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<PlaceEntity?>(null) }
    val savedMessage = stringResource(R.string.places_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)

    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.places_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.places_add
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        if (places.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Place,
                    title = stringResource(R.string.places_empty_title),
                    message = stringResource(
                        R.string.places_empty_message
                    ),
                    cta = stringResource(R.string.places_add),
                    onCta = { adding = true }
                )
            }
        }
        items(places, key = { it.id }, contentType = { "places" }) { place ->
            LifeCard(onClick = { editing = place }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = iconForKey(place.icon),
                        contentDescription = null,
                        tint = parseColorHex(place.colorHex)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (place.address.isNotBlank()) {
                            Text(
                                text = place.address,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme
                                    .onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (place.favorite) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = stringResource(
                                R.string.contacts_favorite
                            ),
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    TextButton(onClick = { deleteTarget = place }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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

    if (adding) {
        PlaceEditorDialog(
            place = PlaceEntity(
                id = "", name = "", createdAt = 0, updatedAt = 0
            ),
            onDismiss = { adding = false },
            onSave = { toSave, done ->
                lifeViewModel.savePlace(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    adding = false
                    }
                }
            }
        )
    }
    editing?.let { place ->
        PlaceEditorDialog(
            place = place,
            onDismiss = { editing = null },
            onSave = { toSave, done ->
                lifeViewModel.savePlace(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    editing = null
                    }
                }
            }
        )
    }
    deleteTarget?.let { place ->
        ConfirmDeleteDialog(
            message = stringResource(R.string.places_delete),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                lifeViewModel.deletePlace(place) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteTarget = null
                }
            }
        )
    }
}

@Composable
private fun PlaceEditorDialog(
    place: PlaceEntity,
    onDismiss: () -> Unit,
    onSave: (PlaceEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember(place.id) { mutableStateOf(place.name) }
    var address by remember(place.id) { mutableStateOf(place.address) }
    var note by remember(place.id) { mutableStateOf(place.note) }
    var colorHex by remember(place.id) { mutableStateOf(place.colorHex) }
    var favorite by remember(place.id) { mutableStateOf(place.favorite) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val editorListState = rememberLazyListState()
    LaunchedEffect(error) {
        if (error != null) editorListState.animateScrollToItem(0)
    }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (place.id.isBlank()) {
                        R.string.places_add
                    } else {
                        R.string.places_edit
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
                        value = name,
                        onValueChange = { name = it },
                        label = stringResource(R.string.places_name)
                    )
                }
                item {
                    LifeTextField(
                        value = address,
                        onValueChange = { address = it },
                        label = stringResource(R.string.places_address)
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
                    ColorPickerRow(
                        selectedHex = colorHex,
                        onPick = { colorHex = it }
                    )
                }
                item {
                    LifeSwitchRow(
                        title = stringResource(
                            R.string.contacts_favorite
                        ),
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
                    if (name.isBlank()) {
                        error = nameRequired
                    } else {
                        saving = true
                        error = null
                        onSave(
                            place.copy(
                                name = name.trim(),
                                address = address.trim(),
                                note = note.trim(),
                                colorHex = colorHex,
                                favorite = favorite
                            )
                        ) { ok ->
                            saving = false
                            if (!ok) error = failedMessage
                        }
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

/** Labels management with usage counts and safe delete. */
@Composable
fun LabelsScreen(
    onBack: () -> Unit,
    onMessage: (String) -> Unit,
    onRecordClick: (String) -> Unit = {},
    lifeViewModel: LifeViewModel = hiltViewModel()
) {
    val labels by lifeViewModel.labels.collectAsStateWithLifecycle()
    val usage by lifeViewModel.labelUsage.collectAsStateWithLifecycle()
    val usageById = remember(usage) {
        usage.associate { it.labelId to it.usageCount }
    }
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<LabelEntity?>(null) }
    var detail by remember { mutableStateOf<LabelEntity?>(null) }
    var deleteTarget by remember { mutableStateOf<LabelEntity?>(null) }
    val savedMessage = stringResource(R.string.labels_saved)
    val deletedMessage = stringResource(R.string.life_deleted)
    val failedMessage = stringResource(R.string.action_failed)

    detail?.let { label ->
        LinkedTransactionsView(
            title = label.name,
            subtitle = stringResource(
                R.string.labels_usage, usageById[label.id] ?: 0
            ),
            loadKey = label.id,
            load = { lifeViewModel.labelTransactions(label.id) },
            onBack = { detail = null },
            onEdit = { editing = label },
            onRecordClick = onRecordClick
        )
    }
    if (detail == null) CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.labels_title),
                onBack = onBack,
                actionIcon = {
                    AddIconButton(
                        contentDescription = stringResource(
                            R.string.labels_add
                        ),
                        onClick = { adding = true }
                    )
                }
            )
        }
        if (labels.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Label,
                    title = stringResource(R.string.labels_empty_title),
                    message = stringResource(
                        R.string.labels_empty_message
                    ),
                    cta = stringResource(R.string.labels_add),
                    onCta = { adding = true }
                )
            }
        }
        items(labels, key = { it.id }, contentType = { "labels" }) { label ->
            LifeCard(onClick = { detail = label }) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Canvas(Modifier.size(14.dp)) {
                        drawCircle(color = parseColorHex(label.colorHex))
                    }
                    Spacer(Modifier.width(10.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = label.name,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = stringResource(
                                R.string.labels_usage,
                                usageById[label.id] ?: 0
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    TextButton(onClick = { deleteTarget = label }, modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding) {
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

    if (adding) {
        LabelEditorDialog(
            label = LabelEntity(
                id = "", name = "", colorHex = "#0F6B5B",
                createdAt = 0, updatedAt = 0
            ),
            onDismiss = { adding = false },
            onSave = { toSave, done ->
                lifeViewModel.saveLabel(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                    adding = false
                    }
                }
            }
        )
    }
    editing?.let { label ->
        LabelEditorDialog(
            label = label,
            onDismiss = { editing = null },
            onSave = { toSave, done ->
                lifeViewModel.saveLabel(toSave) { ok ->
                    done(ok)
                    if (ok) {
                        onMessage(savedMessage)
                        if (detail?.id == toSave.id) detail = toSave
                    editing = null
                    }
                }
            }
        )
    }
    deleteTarget?.let { label ->
        ConfirmDeleteDialog(
            message = stringResource(
                R.string.labels_delete, usageById[label.id] ?: 0
            ),
            onDismiss = { deleteTarget = null },
            onConfirm = {
                lifeViewModel.deleteLabel(label) { ok ->
                    onMessage(
                        if (ok) deletedMessage else failedMessage
                    )
                deleteTarget = null
                }
            }
        )
    }
}

@Composable
private fun LabelEditorDialog(
    label: LabelEntity,
    onDismiss: () -> Unit,
    onSave: (LabelEntity, (Boolean) -> Unit) -> Unit
) {
    var name by remember(label.id) { mutableStateOf(label.name) }
    var colorHex by remember(label.id) { mutableStateOf(label.colorHex) }
    var error by remember { mutableStateOf<String?>(null) }
    var saving by remember { mutableStateOf(false) }
    val failedMessage = stringResource(R.string.action_failed)
    val nameRequired = stringResource(R.string.life_name_required)

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (label.id.isBlank()) {
                        R.string.labels_add
                    } else {
                        R.string.labels_edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LifeTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = stringResource(R.string.labels_name)
                )
                ColorPickerRow(
                    selectedHex = colorHex,
                    onPick = { colorHex = it }
                )
                LifeErrorText(error)
            }
        },
        confirmButton = {
            Button(
                enabled = !saving,
                onClick = {
                    if (name.isBlank()) {
                        error = nameRequired
                    } else {
                        saving = true
                        error = null
                        onSave(
                            label.copy(
                                name = name.trim(),
                                colorHex = colorHex
                            )
                        ) { ok ->
                            saving = false
                            if (!ok) error = failedMessage
                        }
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

/**
 * Contact / label detail: every linked record with income and
 * expense totals per currency. Opened by tapping the contact or
 * label card; Edit keeps the existing editor one tap away.
 */
@Composable
private fun LinkedTransactionsView(
    title: String,
    subtitle: String,
    loadKey: String,
    load: suspend () -> List<RecordListRow>,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onRecordClick: (String) -> Unit
) {
    var rows by remember(loadKey) { mutableStateOf<List<RecordListRow>?>(null) }
    LaunchedEffect(loadKey) {
        rows = runCatching { load() }.getOrDefault(emptyList())
    }
    val totals = remember(rows) {
        (rows ?: emptyList())
            .groupBy { it.record.currency }
            .mapValues { (_, list) ->
                var income = 0L
                var expense = 0L
                for (row in list) {
                    when {
                        row.record.type == "INCOME" ||
                            row.record.flowDirection == "IN" ->
                            income += row.record.amountMinor
                        row.record.type == "EXPENSE" ||
                            row.record.flowDirection == "OUT" ->
                            expense += row.record.amountMinor
                    }
                }
                income to expense
            }
    }
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        contentPadding = PaddingValues(top = 20.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            ScreenHeader(
                title = title,
                onBack = onBack,
                actionIcon = {
                    TextButton(
                        onClick = onEdit,
                        modifier = Modifier.heightIn(min = Sizes.ButtonHeight),
                        contentPadding = Sizes.ButtonPadding
                    ) {
                        Text(stringResource(R.string.edit))
                    }
                }
            )
            if (subtitle.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        val loaded = rows
        if (loaded == null) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    androidx.compose.material3.CircularProgressIndicator()
                }
            }
        } else if (loaded.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Label,
                    title = stringResource(R.string.linked_transactions),
                    message = stringResource(R.string.no_linked_transactions)
                )
            }
        } else {
            item {
                LifeCard {
                    Text(
                        text = stringResource(R.string.linked_transactions) +
                            " · " + loaded.size,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    totals.forEach { (currency, sums) ->
                        Spacer(Modifier.height(6.dp))
                        Row {
                            Text(
                                text = stringResource(R.string.money_in) +
                                    "  + " + Money(sums.first, currency).display(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = HisabColors.Income,
                                modifier = Modifier.weight(1f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = stringResource(R.string.money_out) +
                                    "  − " + Money(sums.second, currency).display(),
                                style = MaterialTheme.typography.bodyMedium,
                                color = HisabColors.Expense,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
            items(loaded, key = { it.record.id }, contentType = { "linkedRecords" }) { row ->
                RecordRow(
                    row = row,
                    asCard = true,
                    onClick = { onRecordClick(row.record.id) }
                )
            }
        }
    }
}
