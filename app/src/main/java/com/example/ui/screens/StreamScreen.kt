package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LinkOff
import androidx.compose.material.icons.rounded.NetworkPing
import androidx.compose.material.icons.rounded.Terminal
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CommandChannel
import com.example.data.CommandLog
import com.example.data.toEpochMillisSafe
import com.example.network.SocketConnectionState
import com.example.network.SocketFrame
import com.example.network.SocketSnapshot
import androidx.compose.animation.AnimatedVisibility
import com.example.ui.components.AnimatedThemeToggleButton
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.HudPanelCard
import com.example.ui.components.LiveStatusPill
import com.example.ui.components.formatRelativeTime
import com.example.ui.theme.LocalNexusPalette

@Composable
fun StreamScreen(
    savedEndpoint: String,
    socketSnapshot: SocketSnapshot,
    socketFrames: List<SocketFrame>,
    commands: List<CommandLog>,
    onConnect: (String) -> Unit,
    onDisconnect: () -> Unit,
    onPing: () -> Unit,
    onSendFrame: (String) -> Unit,
    onToggleTheme: () -> Unit
) {
    val palette = LocalNexusPalette.current
    var endpoint by remember { mutableStateOf(savedEndpoint) }
    var outboundFrame by remember { mutableStateOf("") }

    LaunchedEffect(savedEndpoint) {
        if (endpoint.isBlank() && savedEndpoint.isNotBlank()) {
            endpoint = savedEndpoint
        }
    }

    val isConnected = socketSnapshot.state == SocketConnectionState.CONNECTED
    val stateColor = when (socketSnapshot.state) {
        SocketConnectionState.CONNECTED -> palette.success
        SocketConnectionState.CONNECTING -> palette.syncing
        SocketConnectionState.ERROR -> palette.critical
        SocketConnectionState.DISCONNECTED -> palette.standby
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "LIVE STREAM",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "OkHttp WebSocket + Cloud Telemetry",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiveStatusPill(
                            label = socketSnapshot.state.label.uppercase(),
                            activeColor = stateColor,
                            isPulsing = isConnected || socketSnapshot.state == SocketConnectionState.CONNECTING
                        )
                        AnimatedThemeToggleButton(isDark = palette.isDark, onToggle = onToggleTheme)
                    }
                }
            }

            // WebSocket Relay Control Card
            item {
                HudPanelCard(verticalArrangementSafe = 12.dp) {
                    Text("WEBSOCKET RELAY", style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = stringResource(R.string.ws_disclaimer),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it.take(240) },
                        label = { Text("Relay Endpoint URL") },
                        placeholder = { Text(stringResource(R.string.ws_hint_url)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ws_endpoint_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isConnected) {
                            OutlinedButton(
                                onClick = onDisconnect,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ws_disconnect_button")
                            ) {
                                Icon(Icons.Rounded.LinkOff, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Disconnect")
                            }
                            Button(
                                onClick = onPing,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("ws_ping_button")
                            ) {
                                Icon(Icons.Rounded.NetworkPing, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ping")
                            }
                        } else {
                            Button(
                                onClick = { onConnect(endpoint) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("ws_connect_button")
                            ) {
                                Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Connect WebSocket Relay")
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "TX: ${socketSnapshot.framesSent}  RX: ${socketSnapshot.framesReceived}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = socketSnapshot.lastLatencyMs?.let { "RTT: ${it}ms" } ?: "RTT: --",
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.corePrimary
                        )
                    }

                    AnimatedVisibility(visible = !socketSnapshot.errorMessage.isNullOrBlank()) {
                        Text(
                            text = socketSnapshot.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = palette.critical,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(palette.critical.copy(alpha = 0.14f))
                                .padding(8.dp)
                        )
                    }
                }
            }

            // Send Frame Composer
            item {
                HudPanelCard(verticalArrangementSafe = 10.dp) {
                    Text("DISPATCH FRAME", style = MaterialTheme.typography.titleMedium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = outboundFrame,
                            onValueChange = { outboundFrame = it.take(300) },
                            placeholder = { Text("{\"cmd\":\"status\"}") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ws_frame_input")
                        )
                        Button(
                            onClick = {
                                if (outboundFrame.isNotBlank()) {
                                    onSendFrame(outboundFrame)
                                    outboundFrame = ""
                                }
                            },
                            enabled = isConnected && outboundFrame.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("ws_send_button")
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send WebSocket frame")
                        }
                    }
                }
            }

            // Live WebSocket Frame Console
            if (socketFrames.isNotEmpty()) {
                item {
                    Text("SOCKET FRAMES", style = MaterialTheme.typography.titleLarge)
                }
                items(socketFrames.reversed().take(12)) { frame ->
                    val dirColor = when (frame.direction) {
                        SocketFrame.Direction.IN -> palette.success
                        SocketFrame.Direction.OUT -> palette.corePrimary
                        SocketFrame.Direction.SYSTEM -> palette.warning
                    }
                    HudPanelCard(
                        modifier = Modifier.animateItem(),
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = frame.direction.name,
                                style = MaterialTheme.typography.labelSmall,
                                color = dirColor,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = formatRelativeTime(frame.timestampMillis),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = frame.payload,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            // Cloud Command Telemetry Log
            item {
                Text("CLOUD TELEMETRY LOG", style = MaterialTheme.typography.titleLarge)
            }

            if (commands.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Terminal,
                        title = "No Command Telemetry Yet",
                        body = "Run the HUD boot sequence, toggle subsystems, or send WebSocket frames to record live logs."
                    )
                }
            } else {
                items(commands.take(25), key = { it.id }) { cmd ->
                    val ch = CommandChannel.fromRaw(cmd.channel)
                    val chColor = when (ch) {
                        CommandChannel.FIRESTORE -> palette.syncing
                        CommandChannel.WEBSOCKET -> palette.success
                        CommandChannel.HUD -> palette.corePrimary
                    }
                    HudPanelCard(
                        modifier = Modifier.animateItem(),
                        contentPadding = 12.dp
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${cmd.action} → ${cmd.target}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = ch.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = chColor
                            )
                        }
                        Spacer(modifier = Modifier.height(3.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = cmd.result,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = formatRelativeTime(cmd.createdAt.toEpochMillisSafe()),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun HudPanelCard(
    verticalArrangementSafe: androidx.compose.ui.unit.Dp,
    content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit
) {
    HudPanelCard {
        Column(verticalArrangement = Arrangement.spacedBy(verticalArrangementSafe), content = content)
    }
}
