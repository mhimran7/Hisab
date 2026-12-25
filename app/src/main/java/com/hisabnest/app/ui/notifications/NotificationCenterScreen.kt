package com.hisabnest.app.ui.notifications

import com.hisabnest.app.ui.theme.Depth
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.foundation.layout.heightIn
import com.hisabnest.app.ui.theme.Sizes
import com.hisabnest.app.ui.theme.cardBorder

import com.hisabnest.app.ui.common.CuedLazyColumn

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabnest.app.R
import com.hisabnest.app.ui.FinanceViewModel
import com.hisabnest.app.ui.common.EmptyStateCard
import com.hisabnest.app.ui.common.LoadingIndicator
import com.hisabnest.app.ui.common.ScreenHeader
import com.hisabnest.app.ui.common.relativeTimeText
import com.hisabnest.app.ui.common.rememberLoadedGrace
import com.hisabnest.app.ui.common.rememberNowOnResume
import com.hisabnest.app.ui.common.AppAlertDialog

/** In-app Notification Center (kit 5.19). */
@Composable
fun NotificationCenterScreen(
    financeViewModel: FinanceViewModel,
    onBack: () -> Unit,
    onOpenDeepLink: (String) -> Unit
) {
    val notifications by financeViewModel.notifications.collectAsStateWithLifecycle()
    var showClear by rememberSaveable { mutableStateOf(false) }
    var message by rememberSaveable { mutableStateOf<String?>(null) }
    val doneMessage = stringResource(R.string.done_message)
    val deletedMessage = stringResource(R.string.deleted_message)
    val loaded = rememberLoadedGrace(notifications.isNotEmpty())
    // Relative times tick every minute and refresh on resume.
    val now = rememberNowOnResume(tickMillis = 60_000L)

    // Tablet / landscape: cap content at 720dp, centred.
    val notificationSidePadding = maxOf(
        16, (LocalConfiguration.current.screenWidthDp - 720) / 2
    ).dp
    CuedLazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = notificationSidePadding, vertical = 16.dp
        ),
        verticalArrangement = Arrangement.spacedBy(Depth.CardSpacing)
    ) {
        item {
            ScreenHeader(
                title = stringResource(R.string.notifications),
                onBack = onBack,
                actionIcon = {
                    Row {
                        Surface(
                            modifier = Modifier.size(Sizes.IconButtonSize),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                            IconButton(modifier = Modifier.size(Sizes.IconButtonSize), onClick = {
                                    financeViewModel.markAllNotificationsRead()
                                    message = doneMessage
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.DoneAll,
                                    contentDescription = stringResource(
                                        R.string.mark_all_read
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            modifier = Modifier.size(Sizes.IconButtonSize),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
        border = cardBorder()
    ) {
                            IconButton(modifier = Modifier.size(Sizes.IconButtonSize), onClick = { showClear = true }) {
                                Icon(
                                    imageVector = Icons.Filled.DeleteOutline,
                                    contentDescription = stringResource(
                                        R.string.clear_all
                                    ),
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            )
        }
        if (message != null) {
            item {
                Text(
                    text = message ?: "",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        if (notifications.isEmpty() && !loaded) {
            item { LoadingIndicator() }
        } else if (notifications.isEmpty()) {
            item {
                EmptyStateCard(
                    icon = Icons.Filled.Notifications,
                    title = stringResource(R.string.no_notifications_title),
                    message = stringResource(R.string.no_notifications_message)
                )
            }
        } else {
            items(notifications, key = { it.id }, contentType = { "notifications" }) { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = Sizes.ListRowHeight)
                        .clickable {
                            financeViewModel.markNotificationRead(item.id)
                            onOpenDeepLink(item.deepLink)
                        },
                    shape = RoundedCornerShape(16.dp),
                    color = if (item.read) {
                        MaterialTheme.colorScheme.surface
                    } else {
                        MaterialTheme.colorScheme.primaryContainer
                    },
        border = cardBorder()
    ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = item.title,
                                    modifier = Modifier.weight(1f),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = if (item.read) {
                                        FontWeight.Normal
                                    } else {
                                        FontWeight.Bold
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (!item.read) {
                                    Box(
                                        modifier = Modifier
                                            .size(9.dp)
                                            .clip(CircleShape)
                                            .background(
                                                MaterialTheme.colorScheme.error
                                            )
                                    )
                                }
                            }
                            Spacer(Modifier.height(2.dp))
                            Text(
                                text = item.body,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = relativeTimeText(item.createdAt, now),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (showClear) {
        AppAlertDialog(
            onDismissRequest = { showClear = false },
            title = { Text(stringResource(R.string.clear_all)) },
            text = { Text(stringResource(R.string.clear_notifications_message)) },
            confirmButton = {
                Button(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = {
                        showClear = false
                        financeViewModel.clearNotifications()
                        message = deletedMessage
                    }
                ) {
                    Text(stringResource(R.string.clear_all))
                }
            },
            dismissButton = {
                TextButton(modifier = Modifier.heightIn(min = Sizes.ButtonHeight), contentPadding = Sizes.ButtonPadding, onClick = { showClear = false }) {
                    Text(stringResource(R.string.cancel))
                }
            },
        tonalElevation = Depth.DialogElevation
    )
    }
}
