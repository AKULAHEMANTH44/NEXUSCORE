package com.example.ui.screens

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.WifiTethering
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.HudNotification
import com.example.data.ModuleStatus
import com.example.data.NotificationSeverity
import com.example.data.SystemModule
import com.example.data.toEpochMillisSafe
import com.example.network.SocketConnectionState
import com.example.network.SocketSnapshot
import com.example.ui.components.AnimatedThemeToggleButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HudPanelCard
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.MetricStatTile
import com.example.ui.components.formatRelativeTime
import com.example.ui.components.moduleStatusColor
import com.example.ui.components.severityColor
import com.example.ui.theme.LocalNexusPalette

@Composable
fun DashboardScreen(
    operatorName: String,
    photoUrl: String?,
    modules: List<SystemModule>,
    notifications: List<HudNotification>,
    socketSnapshot: SocketSnapshot,
    onToggleTheme: () -> Unit,
    onToggleModule: (SystemModule, Boolean) -> Unit,
    onInitializeSubsystems: () -> Unit,
    onOpenModules: () -> Unit,
    onOpenAlerts: () -> Unit,
    onOpenStream: () -> Unit
) {
    val palette = LocalNexusPalette.current
    val enabledCount = modules.count { it.enabled }
    val unreadCount = notifications.count { !it.read }
    val avgLatency = if (modules.isEmpty()) 0 else modules.filter { it.enabled }.map { it.latencyMs }.takeIf { it.isNotEmpty() }?.average()?.toInt() ?: 0

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        if (!photoUrl.isNullOrBlank()) {
                            AsyncImage(
                                model = photoUrl,
                                contentDescription = "Operator avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .border(1.5.dp, palette.corePrimary, CircleShape)
                            )
                        } else {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(palette.corePrimary.copy(alpha = 0.16f))
                                    .border(1.5.dp, palette.corePrimary, CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = operatorName.firstOrNull()?.uppercase() ?: "N",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = palette.corePrimary
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "NEXUSCORE",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = operatorName,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                LiveStatusPill(
                                    label = "SYNC",
                                    activeColor = palette.success
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AnimatedThemeToggleButton(
                            isDark = palette.isDark,
                            onToggle = onToggleTheme,
                            modifier = Modifier.testTag("quick_theme_toggle")
                        )
                        IconButton(
                            onClick = onOpenAlerts,
                            modifier = Modifier.testTag("header_alerts_button")
                        ) {
                            BadgedBox(
                                badge = {
                                    if (unreadCount > 0) {
                                        Badge(containerColor = palette.critical) {
                                            Text(if (unreadCount > 9) "9+" else unreadCount.toString())
                                        }
                                    }
                                }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Notifications,
                                    contentDescription = "Open real-time notifications",
                                    tint = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // System Status Overview Card
            item {
                HudPanelCard(contentPadding = 18.dp) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = "SYSTEM STATUS",
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.corePrimary
                            )
                            Text(
                                text = if (enabledCount > 0 || modules.isEmpty()) "All Core Channels Online" else "Monitoring Active",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        LiveStatusPill(
                            label = if (socketSnapshot.state == SocketConnectionState.CONNECTED) "WS LIVE" else "CLOUD",
                            activeColor = if (socketSnapshot.state == SocketConnectionState.CONNECTED) palette.success else palette.corePrimary
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "Authenticated session active with instant Firestore synchronization and real-time event streaming.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 2x2 Telemetry Metrics Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatTile(
                            title = "Subsystems",
                            value = "$enabledCount/${modules.size}",
                            subtitle = if (enabledCount == modules.size && modules.isNotEmpty()) "All active" else "Monitored live",
                            icon = Icons.Rounded.Memory,
                            accent = palette.corePrimary,
                            modifier = Modifier.weight(1f)
                        )
                        MetricStatTile(
                            title = "Alerts",
                            value = unreadCount.toString(),
                            subtitle = if (unreadCount > 0) "Unread events" else "All clear",
                            icon = Icons.Rounded.Notifications,
                            accent = if (unreadCount > 0) palette.warning else palette.success,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenAlerts() }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MetricStatTile(
                            title = "Avg Latency",
                            value = if (avgLatency > 0) "${avgLatency}ms" else "--",
                            subtitle = "Telemetry bus",
                            icon = Icons.Rounded.Speed,
                            accent = palette.syncing,
                            modifier = Modifier.weight(1f)
                        )
                        val wsColor = when (socketSnapshot.state) {
                            SocketConnectionState.CONNECTED -> palette.success
                            SocketConnectionState.CONNECTING -> palette.syncing
                            SocketConnectionState.ERROR -> palette.critical
                            SocketConnectionState.DISCONNECTED -> palette.standby
                        }
                        MetricStatTile(
                            title = "WebSocket",
                            value = socketSnapshot.state.label.uppercase(),
                            subtitle = socketSnapshot.lastLatencyMs?.let { "Ping ${it}ms" } ?: "Tap to link",
                            icon = Icons.Rounded.WifiTethering,
                            accent = wsColor,
                            modifier = Modifier
                                .weight(1f)
                                .clickable { onOpenStream() }
                        )
                    }
                }
            }

            // Active Subsystems Section
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(Icons.Rounded.Hub, contentDescription = null, tint = palette.corePrimary, modifier = Modifier.size(18.dp))
                        Text(
                            text = "ACTIVE SUBSYSTEMS",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "Manage",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.corePrimary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenModules() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                            .testTag("manage_modules_link")
                    )
                }
            }

            if (modules.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Bolt,
                        title = "No Subsystems Deployed",
                        body = "Initialize the core telemetry stack or deploy custom modules synced to Cloud Firestore.",
                        action = {
                            Button(
                                onClick = onInitializeSubsystems,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("initialize_subsystems_button")
                            ) {
                                Text("Initialize Subsystems")
                            }
                        }
                    )
                }
            } else {
                items(modules.take(4), key = { it.id }) { mod ->
                    val status = ModuleStatus.fromRaw(mod.status)
                    val sColor = moduleStatusColor(status)
                    val animatedLoad by animateFloatAsState(
                        targetValue = mod.loadPercent.coerceIn(0L, 100L) / 100f,
                        animationSpec = tween(420),
                        label = "dash_load_${mod.id}"
                    )
                    HudPanelCard(
                        modifier = Modifier.animateItem(),
                        contentPadding = 14.dp,
                        onClick = onOpenModules
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = mod.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${mod.category} • ${status.label} • ${mod.latencyMs}ms",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = sColor
                                )
                            }
                            Switch(
                                checked = mod.enabled,
                                onCheckedChange = { onToggleModule(mod, it) },
                                modifier = Modifier.testTag("dash_module_switch_${mod.id}")
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        LinearProgressIndicator(
                            progress = { animatedLoad },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = sColor,
                            trackColor = MaterialTheme.colorScheme.outlineVariant
                        )
                    }
                }
            }

            // Recent Real-Time Events
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "REAL-TIME FEED",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "View All",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.corePrimary,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { onOpenAlerts() }
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }

            if (notifications.isEmpty()) {
                item {
                    HudPanelCard {
                        Text(
                            text = "Real-time notifications will appear here instantly as events arrive.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(notifications.take(3), key = { it.id }) { alert ->
                    val aColor = severityColor(NotificationSeverity.fromRaw(alert.severity))
                    HudPanelCard(
                        modifier = Modifier.animateItem(),
                        contentPadding = 14.dp,
                        onClick = onOpenAlerts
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
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(if (alert.read) aColor.copy(alpha = 0.4f) else aColor)
                                )
                                Text(
                                    text = alert.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (alert.read) FontWeight.Normal else FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = formatRelativeTime(alert.createdAt.toEpochMillisSafe()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = alert.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}
