package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.MarkEmailUnread
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.animation.AnimatedVisibility
import com.example.data.HudNotification
import com.example.data.NotificationSeverity
import com.example.data.NotificationSource
import com.example.data.toEpochMillisSafe
import com.example.ui.components.AnimatedThemeToggleButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HudPanelCard
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.severityColor
import com.example.ui.theme.LocalNexusPalette

private enum class AlertFilter(val label: String) {
    ALL("All"), UNREAD("Unread"), CRITICAL("Critical")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AlertsScreen(
    notifications: List<HudNotification>,
    onMarkRead: (String, Boolean) -> Unit,
    onMarkAllRead: () -> Unit,
    onDelete: (String) -> Unit,
    onBroadcast: (String, String, NotificationSeverity, NotificationSource) -> Unit,
    onToggleTheme: () -> Unit
) {
    val palette = LocalNexusPalette.current
    var filter by remember { mutableStateOf(AlertFilter.ALL) }
    var showComposer by remember { mutableStateOf(false) }

    val unreadCount = notifications.count { !it.read }
    val filtered = remember(notifications, filter) {
        when (filter) {
            AlertFilter.ALL -> notifications
            AlertFilter.UNREAD -> notifications.filter { !it.read }
            AlertFilter.CRITICAL -> notifications.filter {
                it.severity == NotificationSeverity.CRITICAL.name ||
                    it.severity == NotificationSeverity.WARNING.name
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "ALERTS",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "$unreadCount unread • instant cloud push",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AnimatedVisibility(visible = unreadCount > 0) {
                            OutlinedButton(
                                onClick = onMarkAllRead,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("mark_all_read_button")
                            ) {
                                Icon(Icons.Rounded.DoneAll, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.size(6.dp))
                                Text("Read All")
                            }
                        }
                        AnimatedThemeToggleButton(isDark = palette.isDark, onToggle = onToggleTheme)
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AlertFilter.entries.forEach { f ->
                        FilterChip(
                            selected = filter == f,
                            onClick = { filter = f },
                            label = { Text(f.label) },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        )
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = if (filter == AlertFilter.UNREAD) Icons.Rounded.CheckCircle else Icons.Rounded.NotificationsOff,
                        title = "All Channels Clear",
                        body = "Real-time notifications from Core, Auth, Firestore, and WebSocket relays arrive here instantly.",
                        action = {
                            Button(
                                onClick = { showComposer = true },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Broadcast Test Alert")
                            }
                        }
                    )
                }
            } else {
                items(filtered, key = { it.id }) { alert ->
                    val severity = NotificationSeverity.fromRaw(alert.severity)
                    val sColor = severityColor(severity)
                    HudPanelCard(
                        modifier = Modifier.animateItem(),
                        contentPadding = 14.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(9.dp)
                                        .clip(CircleShape)
                                        .background(if (alert.read) sColor.copy(alpha = 0.35f) else sColor)
                                )
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (alert.read) FontWeight.Normal else FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = formatRelativeTime(alert.createdAt.toEpochMillisSafe()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = alert.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${severity.label.uppercase()} • ${NotificationSource.fromRaw(alert.source).label.uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = sColor
                            )
                            Row {
                                IconButton(
                                    onClick = { onMarkRead(alert.id, !alert.read) },
                                    modifier = Modifier.testTag("toggle_read_${alert.id}")
                                ) {
                                    Icon(
                                        imageVector = if (alert.read) Icons.Rounded.MarkEmailUnread else Icons.Rounded.MarkEmailRead,
                                        contentDescription = if (alert.read) "Mark unread" else "Mark read",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onDelete(alert.id) },
                                    modifier = Modifier.testTag("delete_alert_${alert.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Delete,
                                        contentDescription = "Delete alert",
                                        tint = palette.critical,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = palette.corePrimary,
            contentColor = if (palette.isDark) Color(0xFF03060C) else Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("broadcast_alert_fab")
        ) {
            Icon(Icons.Rounded.Campaign, contentDescription = "Broadcast real-time alert")
        }
    }

    if (showComposer) {
        BroadcastAlertSheet(
            onDismiss = { showComposer = false },
            onSend = { title, message, severity, source ->
                onBroadcast(title, message, severity, source)
                showComposer = false
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BroadcastAlertSheet(
    onDismiss: () -> Unit,
    onSend: (String, String, NotificationSeverity, NotificationSource) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var title by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var severity by remember { mutableStateOf(NotificationSeverity.INFO) }
    var source by remember { mutableStateOf(NotificationSource.CORE) }
    var error by remember { mutableStateOf<String?>(null) }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("BROADCAST REAL-TIME ALERT", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = title,
                onValueChange = {
                    title = it.take(60)
                    error = null
                },
                label = { Text("Headline") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alert_title_input")
            )
            OutlinedTextField(
                value = message,
                onValueChange = {
                    message = it.take(240)
                    error = null
                },
                label = { Text("Message") },
                minLines = 2,
                maxLines = 4,
                isError = error != null,
                supportingText = error?.let { msg -> { Text(msg) } },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("alert_message_input")
            )
            Text("Severity", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotificationSeverity.entries.forEach { sev ->
                    FilterChip(
                        selected = severity == sev,
                        onClick = { severity = sev },
                        label = { Text(sev.label) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
            Text("Source", style = MaterialTheme.typography.labelLarge)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                NotificationSource.entries.forEach { src ->
                    FilterChip(
                        selected = source == src,
                        onClick = { source = src },
                        label = { Text(src.label) },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    )
                }
            }
            Button(
                onClick = {
                    if (title.isBlank() || message.isBlank()) {
                        error = "Headline and message are required"
                        return@Button
                    }
                    onSend(title.trim(), message.trim(), severity, source)
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("send_alert_button")
            ) {
                Text("Broadcast Instantly")
            }
        }
    }
}
