package com.hisabnest.app.ui.profiles

import androidx.compose.animation.AnimatedVisibility
import com.hisabnest.app.ui.theme.Sizes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Apartment
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.data.local.ProfileEntity
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.Motion
import com.hisabnest.app.ui.common.colorPalette
import com.hisabnest.app.ui.common.parseColorHex
import com.hisabnest.app.ui.common.pressClickable
import com.hisabnest.app.ui.theme.Depth
import com.hisabnest.app.ui.theme.cardBorder
import com.hisabnest.app.ui.common.AppAlertDialog

/**
 * Profiles UI: Home header switcher chip + switcher dialog, and the
 * Settings "Profiles" section with manage / add / edit / delete
 * dialogs. Dialog-only (no new navigation route) to keep risk low.
 *
 * Data contract (FinanceRepository via FinanceViewModel):
 * profiles, activeProfileId, setActiveProfile(id),
 * createProfile(name, type, icon, color), updateProfile(profile),
 * deleteProfile(id) reporting success/failure (blocked when the
 * profile still holds data or is the only profile).
 * ProfileEntity: id, name, type (PERSONAL/BUSINESS/ENTERPRISE/
 * CUSTOM), icon (key string), color (hex string).
 */

private data class ProfileTypeOption(
    val type: String,
    val iconKey: String,
    val icon: ImageVector,
    val labelRes: Int
)

private val profileTypeOptions = listOf(
    ProfileTypeOption(
        "PERSONAL", "person", Icons.Filled.Person,
        R.string.profiles_type_personal
    ),
    ProfileTypeOption(
        "BUSINESS", "business", Icons.Filled.Business,
        R.string.profiles_type_business
    ),
    ProfileTypeOption(
        "ENTERPRISE", "apartment", Icons.Filled.Apartment,
        R.string.profiles_type_enterprise
    ),
    ProfileTypeOption(
        "CUSTOM", "star", Icons.Filled.Star,
        R.string.profiles_type_custom
    )
)

private val profileIconChoices: List<Pair<String, ImageVector>> = listOf(
    "person" to Icons.Filled.Person,
    "business" to Icons.Filled.Business,
    "apartment" to Icons.Filled.Apartment,
    "storefront" to Icons.Filled.Storefront,
    "work" to Icons.Filled.Work,
    "groups" to Icons.Filled.Groups,
    "home" to Icons.Filled.Home,
    "star" to Icons.Filled.Star
)

/** Stored icon key first, profile type as the fallback. */
fun profileIcon(iconKey: String, type: String): ImageVector {
    val key = iconKey.trim().lowercase()
    profileIconChoices.firstOrNull { it.first == key }?.let { return it.second }
    return profileTypeOptions.firstOrNull { it.type == type.uppercase() }?.icon
        ?: Icons.Filled.Person
}

@Composable
fun profileTypeLabel(type: String): String = stringResource(
    profileTypeOptions.firstOrNull { it.type == type.uppercase() }?.labelRes
        ?: R.string.profiles_type_custom
)

/** Circular gradient badge in the profile's own color. */
@Composable
fun ProfileBadge(
    profile: ProfileEntity,
    size: Dp = 44.dp
) = ProfileBadge(
    iconKey = profile.icon,
    type = profile.type,
    colorHex = profile.color,
    size = size
)

@Composable
fun ProfileBadge(
    iconKey: String,
    type: String,
    colorHex: String,
    size: Dp = 44.dp
) {
    val base = parseColorHex(colorHex)
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(
                Brush.linearGradient(
                    listOf(lerp(base, Color.White, 0.18f), base)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = profileIcon(iconKey, type),
            contentDescription = null,
            modifier = Modifier.size(size * 0.52f),
            tint = Color.White
        )
    }
}

/**
 * Compact pill for the Home header: profile icon + name + chevron.
 * Press-scale, no ripple; width animates when the name changes.
 */
@Composable
fun ProfileSwitcherChip(
    profile: ProfileEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .animateContentSize(tween(Motion.Standard))
            .pressClickable(onClick = onClick),
        shape = RoundedCornerShape(999.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier
                .heightIn(min = Sizes.ChipHeight)
                .padding(
                    start = 5.dp, end = 8.dp, top = 5.dp, bottom = 5.dp
                ),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileBadge(profile, size = 28.dp)
            Spacer(Modifier.width(8.dp))
            Text(
                text = profile.name,
                modifier = Modifier.widthIn(max = 200.dp),
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Icon(
                imageVector = Icons.Filled.ExpandMore,
                contentDescription = stringResource(R.string.profiles_switch),
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Home header entry point: chip for the active profile; tapping it
 * opens the switcher, and "Add profile" inside opens the editor.
 * Renders nothing until profiles exist (first seed).
 */
@Composable
fun HomeProfileSwitcher(
    financeViewModel: FinanceViewModel,
    onMessage: (String) -> Unit = {}
) {
    val profiles by financeViewModel.profiles.collectAsStateWithLifecycle()
    val activeProfileId by financeViewModel.activeProfileId
        .collectAsStateWithLifecycle()
    var showSwitcher by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val savedMessage = stringResource(R.string.profiles_saved)
    // After all remember calls: profiles load asynchronously, so an
    // early return before them would change the slot count.
    val active = profiles.firstOrNull { it.id == activeProfileId }
        ?: profiles.firstOrNull()

    // Reserve the chip's exact height (28dp badge + 5dp top/bottom
    // padding) while profiles load, so the pill fades in gently
    // instead of appearing late and pushing Home content down (jump).
    Box(modifier = Modifier.height(38.dp), contentAlignment = Alignment.CenterStart) {
        AnimatedVisibility(
            visible = active != null,
            enter = fadeIn(tween(220)),
            exit = fadeOut(tween(120))
        ) {
            if (active != null) {
                ProfileSwitcherChip(profile = active, onClick = { showSwitcher = true })
            }
        }
    }
    if (active == null) return

    if (showSwitcher) {
        ProfileSwitcherDialog(
            profiles = profiles,
            activeProfileId = active.id,
            onSelect = { profile ->
                showSwitcher = false
                if (profile.id != active.id) {
                    financeViewModel.setActiveProfile(profile.id)
                    onMessage(
                        context.getString(
                            R.string.profiles_switched, profile.name
                        )
                    )
                }
            },
            onAdd = {
                showSwitcher = false
                showAdd = true
            },
            onDismiss = { showSwitcher = false }
        )
    }
    if (showAdd) {
        ProfileEditDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { name, type, icon, color, onResult ->
                financeViewModel.createProfile(name, type, icon, color) { ok ->
                    onResult(ok)
                    if (ok) {
                        showAdd = false
                        onMessage(savedMessage)
                    }
                }
            }
        )
    }
}

@Composable
fun ProfileSwitcherDialog(
    profiles: List<ProfileEntity>,
    activeProfileId: String,
    onSelect: (ProfileEntity) -> Unit,
    onAdd: () -> Unit,
    onDismiss: () -> Unit
) {
    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profiles_switch), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.profiles_switch_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                profiles.forEach { profile ->
                    ProfileListRow(
                        profile = profile,
                        isActive = profile.id == activeProfileId,
                        onClick = { onSelect(profile) }
                    )
                }
                // Add profile: quiet dashed-feel outline row.
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .pressClickable(onClick = onAdd),
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp, MaterialTheme.colorScheme.outline
                    )
                ) {
                    Row(
                        modifier = Modifier.heightIn(min = Sizes.ListRowHeight).padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(
                                    MaterialTheme.colorScheme.primaryContainer
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme
                                    .onPrimaryContainer
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.profiles_add),
                            modifier = Modifier.weight(1f),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(stringResource(R.string.cancel), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

/** One profile row; the active one carries its color tint + check. */
@Composable
private fun ProfileListRow(
    profile: ProfileEntity,
    isActive: Boolean,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val accent = parseColorHex(profile.color)
    val container by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(Motion.Standard),
        label = "profileRowColor"
    )
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (onClick != null) {
                    Modifier.pressClickable(onClick = onClick)
                } else {
                    Modifier
                }
            ),
        shape = RoundedCornerShape(16.dp),
        color = container,
        border = BorderStroke(
            if (isActive) 1.5.dp else 1.dp,
            if (isActive) accent else MaterialTheme.colorScheme.outline
        )
    ) {
        Row(
            modifier = Modifier.heightIn(min = Sizes.ListRowHeight).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ProfileBadge(profile)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = profile.name,
                        modifier = Modifier.weight(1f, fill = false),
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (isActive) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .background(accent)
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.profiles_active),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    text = profileTypeLabel(profile.type),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (trailing != null) {
                trailing()
            } else if (isActive) {
                Spacer(Modifier.width(8.dp))
                Box(
                    modifier = Modifier
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Check,
                        contentDescription = stringResource(
                            R.string.profiles_active
                        ),
                        modifier = Modifier.size(16.dp),
                        tint = Color.White
                    )
                }
            }
        }
    }
}

/**
 * Add / edit profile: name, type chips (Personal/Business/
 * Enterprise/Custom), icon choices and color choices, with a live
 * badge preview. onSave reports success back so a failure stays
 * visible inside the dialog instead of silently closing.
 */
@Composable
fun ProfileEditDialog(
    initial: ProfileEntity?,
    onDismiss: () -> Unit,
    onSave: (
        name: String,
        type: String,
        icon: String,
        color: String,
        onResult: (Boolean) -> Unit
    ) -> Unit
) {
    var name by remember(initial?.id) { mutableStateOf(initial?.name ?: "") }
    var type by remember(initial?.id) {
        mutableStateOf(
            profileTypeOptions.firstOrNull {
                it.type == initial?.type?.uppercase()
            }?.type ?: "PERSONAL"
        )
    }
    var iconKey by remember(initial?.id) {
        mutableStateOf(
            profileIconChoices.firstOrNull {
                it.first == initial?.icon?.trim()?.lowercase()
            }?.first
                ?: profileTypeOptions.first { it.type == type }.iconKey
        )
    }
    var colorHex by remember(initial?.id) {
        mutableStateOf(
            colorPalette.firstOrNull {
                it.equals(initial?.color, ignoreCase = true)
            } ?: initial?.color?.takeIf { it.isNotBlank() }
                ?: colorPalette.first()
        )
    }
    var nameError by remember { mutableStateOf(false) }
    var saveFailed by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }

    val previewName = name.ifBlank {
        stringResource(R.string.profiles_name)
    }

    AppAlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = {
            Text(
                stringResource(
                    if (initial == null) {
                        R.string.profiles_add
                    } else {
                        R.string.profiles_edit
                    }
                ), maxLines = 2, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 520.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Live preview of badge + name.
                Row(verticalAlignment = Alignment.CenterVertically) {
                    ProfileBadge(iconKey, type, colorHex, size = 52.dp)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = previewName,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = profileTypeLabel(type),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = {
                        name = it
                        nameError = false
                        saveFailed = false
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(stringResource(R.string.profiles_name), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    placeholder = {
                        Text(stringResource(R.string.profiles_name_hint), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    },
                    singleLine = true,
                    isError = nameError,
                    supportingText = if (nameError) {
                        { Text(stringResource(R.string.profiles_name_required)) }
                    } else {
                        null
                    },
                    shape = RoundedCornerShape(14.dp)
                )
                ProfileFieldLabel(stringResource(R.string.profiles_type))
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    profileTypeOptions.chunked(2).forEach { rowOptions ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            rowOptions.forEach { option ->
                                val selected = type == option.type
                                val container by animateColorAsState(
                                    targetValue = if (selected) {
                                        MaterialTheme.colorScheme
                                            .primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    animationSpec = tween(Motion.Fast),
                                    label = "profileTypeChip"
                                )
                                Surface(
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = Sizes.ChipHeight)
                                        .pressClickable {
                                            type = option.type
                                            iconKey = option.iconKey
                                        },
                                    shape = RoundedCornerShape(14.dp),
                                    color = container,
                                    border = BorderStroke(
                                        if (selected) 1.5.dp else 1.dp,
                                        if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            MaterialTheme.colorScheme.outline
                                        }
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .heightIn(min = Sizes.ChipHeight)
                                            .padding(Sizes.ChipPadding),
                                        verticalAlignment =
                                            Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = option.icon,
                                            contentDescription = null,
                                            modifier = Modifier.size(20.dp),
                                            tint = if (selected) {
                                                MaterialTheme.colorScheme
                                                    .onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme
                                                    .onSurfaceVariant
                                            }
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = stringResource(
                                                option.labelRes
                                            ),
                                            modifier = Modifier.weight(1f),
                                            fontSize = 13.sp,
                                            fontWeight = if (selected) {
                                                FontWeight.Bold
                                            } else {
                                                FontWeight.SemiBold
                                            },
                                            color = if (selected) {
                                                MaterialTheme.colorScheme
                                                    .onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme
                                                    .onSurface
                                            },
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                ProfileFieldLabel(stringResource(R.string.profiles_icon))
                profileIconChoices.chunked(4).forEach { rowChoices ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowChoices.forEach { (key, icon) ->
                        val selected = iconKey == key
                        Box(
                            modifier = Modifier
                                .size(Sizes.IconButtonSize)
                                .clip(CircleShape)
                                .background(
                                    if (selected) {
                                        parseColorHex(colorHex)
                                    } else {
                                        MaterialTheme.colorScheme
                                            .surfaceVariant
                                    }
                                )
                                .pressClickable { iconKey = key },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = key,
                                modifier = Modifier.size(19.dp),
                                tint = if (selected) {
                                    Color.White
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                }
                            )
                        }
                    }
                }
                }
                ProfileFieldLabel(stringResource(R.string.choose_color))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    colorPalette.chunked(6).forEach { rowHexes ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            rowHexes.forEach { hex ->
                                val selected = hex.equals(
                                    colorHex, ignoreCase = true
                                )
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(parseColorHex(hex))
                                        .pressClickable { colorHex = hex },
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = stringResource(
                                                R.string.choose_color
                                            ),
                                            modifier = Modifier.size(18.dp),
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                AnimatedVisibility(
                    visible = saveFailed,
                    enter = fadeIn(tween(Motion.Fast)),
                    exit = fadeOut(tween(Motion.Fast))
                ) {
                    Text(
                        text = stringResource(R.string.profiles_save_failed),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, enabled = !saving,
                onClick = {
                    if (name.isBlank()) {
                        nameError = true
                        return@Button
                    }
                    saving = true
                    saveFailed = false
                    onSave(name.trim(), type, iconKey, colorHex) { ok ->
                        saving = false
                        if (!ok) saveFailed = true
                    }
                }
            ) {
                Text(stringResource(R.string.save), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss, enabled = !saving) {
                Text(stringResource(R.string.cancel), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )
}

@Composable
private fun ProfileFieldLabel(text: String) {
    Text(
        text = text,
        fontSize = 13.sp,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface
    )
}

/**
 * Manage profiles: every profile with edit/delete, tap a row to
 * make it active, Add at the bottom. Delete asks first; a blocked
 * delete (profile still has data, or it is the only one) shows the
 * reason instead of pretending it worked.
 */
@Composable
fun ProfileManageDialog(
    profiles: List<ProfileEntity>,
    activeProfileId: String,
    onSelect: (ProfileEntity) -> Unit,
    onAdd: () -> Unit,
    onEdit: (ProfileEntity) -> Unit,
    onDelete: (ProfileEntity, (Boolean) -> Unit) -> Unit,
    onDismiss: () -> Unit
) {
    var deleteTarget by remember { mutableStateOf<ProfileEntity?>(null) }
    var deleteBlocked by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }

    AppAlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.profiles_manage), maxLines = 2, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(
                modifier = Modifier
                    .heightIn(max = 480.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.profiles_switch_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                AnimatedVisibility(
                    visible = deleteBlocked,
                    enter = fadeIn(tween(Motion.Fast)),
                    exit = fadeOut(tween(Motion.Fast))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(
                                MaterialTheme.colorScheme.errorContainer
                            )
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.WarningAmber,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                            tint = MaterialTheme.colorScheme.onErrorContainer
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = stringResource(
                                R.string.profiles_delete_blocked
                            ),
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme
                                .onErrorContainer
                        )
                    }
                }
                profiles.forEach { profile ->
                    ProfileListRow(
                        profile = profile,
                        isActive = profile.id == activeProfileId,
                        onClick = { onSelect(profile) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                ProfileIconAction(
                                    icon = Icons.Filled.Edit,
                                    description = stringResource(
                                        R.string.profiles_edit
                                    ),
                                    onClick = { onEdit(profile) }
                                )
                                ProfileIconAction(
                                    icon = Icons.Filled.DeleteOutline,
                                    description = stringResource(
                                        R.string.delete
                                    ),
                                    tint = MaterialTheme.colorScheme.error,
                                    onClick = {
                                        deleteBlocked = false
                                        deleteTarget = profile
                                    }
                                )
                            }
                        }
                    )
                }
                Button(contentPadding = Sizes.ButtonPadding, onClick = onAdd,
                    modifier = Modifier.fillMaxWidth().heightIn(min = Sizes.ButtonHeight)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(stringResource(R.string.profiles_add))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = onDismiss) {
                Text(stringResource(R.string.cancel), maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        },
        tonalElevation = Depth.DialogElevation
    )

    deleteTarget?.let { target ->
        AppAlertDialog(
            onDismissRequest = { if (!deleting) deleteTarget = null },
            icon = {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error
                )
            },
            title = { Text(stringResource(R.string.profiles_delete_title), maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        stringResource(
                            R.string.profiles_delete_confirm, target.name
                        )
                    )
                    if (target.id == activeProfileId) {
                        Text(
                            text = stringResource(
                                R.string.profiles_delete_active_note
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, enabled = !deleting,
                    onClick = {
                        deleting = true
                        onDelete(target) { ok ->
                            deleting = false
                            deleteTarget = null
                            deleteBlocked = !ok
                        }
                    }
                ) {
                    Text(stringResource(R.string.delete), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { deleteTarget = null },
                    enabled = !deleting
                ) {
                    Text(stringResource(R.string.cancel), maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
            },
            tonalElevation = Depth.DialogElevation
        )
    }
}

@Composable
private fun ProfileIconAction(
    icon: ImageVector,
    description: String,
    tint: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(Sizes.IconButtonSize)
            .clip(CircleShape)
            .pressClickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = description,
            modifier = Modifier.size(20.dp),
            tint = tint
        )
    }
}

/**
 * Settings "Profiles" section: one premium card row showing the
 * active profile; tapping opens the manage dialog (add / edit /
 * delete / switch). Self-contained: pulls FinanceViewModel itself,
 * like the AI/automation rows in Settings.
 */
@Composable
fun ProfilesSettingsSection(
    onMessage: (String) -> Unit = {},
    financeViewModel: FinanceViewModel = hiltViewModel()
) {
    val profiles by financeViewModel.profiles.collectAsStateWithLifecycle()
    val activeProfileId by financeViewModel.activeProfileId
        .collectAsStateWithLifecycle()
    val active = profiles.firstOrNull { it.id == activeProfileId }
        ?: profiles.firstOrNull()
    var showManage by remember { mutableStateOf(false) }
    var showAdd by remember { mutableStateOf(false) }
    var editTarget by remember { mutableStateOf<ProfileEntity?>(null) }
    val savedMessage = stringResource(R.string.profiles_saved)
    val deletedMessage = stringResource(R.string.profiles_deleted)
    val context = LocalContext.current

    Text(
        text = stringResource(R.string.profiles_title),
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
    Spacer(Modifier.height(8.dp))
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .pressClickable { showManage = true },
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
        Row(
            modifier = Modifier.heightIn(min = Sizes.RowHeight).padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (active != null) {
                ProfileBadge(active, size = 40.dp)
            } else {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Groups,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.profiles_manage),
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = active?.let {
                        "${it.name} · ${profileTypeLabel(it.type)}"
                    } ?: stringResource(R.string.profiles_desc),
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(Modifier.width(12.dp))
            Icon(
                imageVector = Icons.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showManage) {
        ProfileManageDialog(
            profiles = profiles,
            activeProfileId = active?.id ?: "",
            onSelect = { profile ->
                if (profile.id != active?.id) {
                    financeViewModel.setActiveProfile(profile.id)
                    onMessage(
                        context.getString(
                            R.string.profiles_switched, profile.name
                        )
                    )
                }
            },
            onAdd = { showAdd = true },
            onEdit = { editTarget = it },
            onDelete = { profile, onResult ->
                financeViewModel.deleteProfile(profile.id) { ok ->
                    onResult(ok)
                    if (ok) onMessage(deletedMessage)
                }
            },
            onDismiss = { showManage = false }
        )
    }
    if (showAdd) {
        ProfileEditDialog(
            initial = null,
            onDismiss = { showAdd = false },
            onSave = { name, type, icon, color, onResult ->
                financeViewModel.createProfile(name, type, icon, color) { ok ->
                    onResult(ok)
                    if (ok) {
                        showAdd = false
                        onMessage(savedMessage)
                    }
                }
            }
        )
    }
    editTarget?.let { target ->
        ProfileEditDialog(
            initial = target,
            onDismiss = { editTarget = null },
            onSave = { name, type, icon, color, onResult ->
                financeViewModel.updateProfile(
                    target.copy(
                        name = name, type = type, icon = icon, color = color
                    )
                ) { ok ->
                    onResult(ok)
                    if (ok) {
                        editTarget = null
                        onMessage(savedMessage)
                    }
                }
            }
        )
    }
}
