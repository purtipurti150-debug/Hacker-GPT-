package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.Radar
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.DiscoveredDevice
import com.example.data.NetworkScanUiState
import com.example.ui.components.StatusPill
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun ScanScreen(
    state: NetworkScanUiState,
    onStartScan: () -> Unit,
    onStopScan: () -> Unit,
    onInspectPorts: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val radarTransition = rememberInfiniteTransition(label = "radar_sweep")
    val sweepAngle by radarTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(2400, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "sweep_angle"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 680.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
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
                            text = stringResource(R.string.scan_title),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = stringResource(R.string.scan_subtitle),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    StatusPill(
                        label = state.networkInfo.transportLabel.uppercase(),
                        dotColor = if (state.networkInfo.isConnected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.error
                        }
                    )
                }
            }

            // Radar & controls card
            item {
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = if (state.isScanning) 0.55f else 0.25f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val primaryColor = MaterialTheme.colorScheme.primary
                        val cyanColor = MaterialTheme.colorScheme.secondary
                        val outlineColor = MaterialTheme.colorScheme.outline

                        Box(
                            modifier = Modifier.size(164.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val radius = size.minDimension / 2f
                                val center = Offset(size.width / 2f, size.height / 2f)

                                drawCircle(color = outlineColor.copy(alpha = 0.45f), radius = radius, center = center, style = Stroke(1.5f))
                                drawCircle(color = outlineColor.copy(alpha = 0.35f), radius = radius * 0.68f, center = center, style = Stroke(1.2f))
                                drawCircle(color = outlineColor.copy(alpha = 0.28f), radius = radius * 0.36f, center = center, style = Stroke(1.2f))

                                drawLine(
                                    color = outlineColor.copy(alpha = 0.3f),
                                    start = Offset(0f, center.y),
                                    end = Offset(size.width, center.y),
                                    strokeWidth = 1f
                                )
                                drawLine(
                                    color = outlineColor.copy(alpha = 0.3f),
                                    start = Offset(center.x, 0f),
                                    end = Offset(center.x, size.height),
                                    strokeWidth = 1f
                                )

                                if (state.isScanning) {
                                    rotate(degrees = sweepAngle, pivot = center) {
                                        drawArc(
                                            brush = Brush.sweepGradient(
                                                0.0f to primaryColor.copy(alpha = 0f),
                                                0.18f to primaryColor.copy(alpha = 0.42f),
                                                0.22f to cyanColor.copy(alpha = 0.65f),
                                                0.23f to primaryColor.copy(alpha = 0f),
                                                1.0f to primaryColor.copy(alpha = 0f)
                                            ),
                                            startAngle = -80f,
                                            sweepAngle = 82f,
                                            useCenter = true,
                                            topLeft = Offset(center.x - radius, center.y - radius),
                                            size = Size(radius * 2f, radius * 2f)
                                        )
                                    }
                                }

                                // Plot discovered host blips symmetrically by index
                                state.devices.forEachIndexed { idx, device ->
                                    val angleRad = (idx * 67.0 + 25.0) * (Math.PI / 180.0)
                                    val dist = if (device.isLocalDevice) 0f else radius * (0.35f + (idx % 3) * 0.18f)
                                    val bx = center.x + (kotlin.math.cos(angleRad) * dist).toFloat()
                                    val by = center.y + (kotlin.math.sin(angleRad) * dist).toFloat()
                                    drawCircle(
                                        color = if (device.isLocalDevice) cyanColor else primaryColor,
                                        radius = if (device.isLocalDevice) 7f else 6f,
                                        center = Offset(bx, by)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        if (state.isScanning) {
                            Text(
                                text = stringResource(
                                    R.string.scan_progress_label,
                                    state.scannedCount,
                                    state.totalCount
                                ),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            LinearProgressIndicator(
                                progress = {
                                    state.scannedCount.toFloat() / state.totalCount.coerceAtLeast(1).toFloat()
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(4.dp))
                            )
                            Spacer(modifier = Modifier.height(14.dp))
                        }

                        Button(
                            onClick = if (state.isScanning) onStopScan else onStartScan,
                            shape = RoundedCornerShape(14.dp),
                            colors = if (state.isScanning) {
                                ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                            } else {
                                ButtonDefaults.buttonColors()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("network_scan_button")
                        ) {
                            Icon(
                                imageVector = if (state.isScanning) Icons.Rounded.Stop else Icons.Rounded.Radar,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(
                                    if (state.isScanning) R.string.scan_stop else R.string.scan_start
                                )
                            )
                        }

                        state.error?.let { err ->
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = err,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Active interface info card
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.scan_device_info),
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        InfoLine("Local IPv4", state.networkInfo.localIp)
                        InfoLine(
                            "Subnet",
                            if (state.networkInfo.subnetPrefix.isNotBlank()) {
                                "${state.networkInfo.subnetPrefix}.0/24"
                            } else {
                                "Unavailable"
                            }
                        )
                        InfoLine("Interface", state.networkInfo.interfaceName)
                        if (state.networkInfo.dnsServers.isNotEmpty()) {
                            InfoLine("DNS", state.networkInfo.dnsServers.joinToString())
                        }
                    }
                }
            }

            if (state.devices.isEmpty() && !state.isScanning) {
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Router,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(34.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.scan_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = stringResource(R.string.scan_empty_body),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            if (state.devices.isNotEmpty()) {
                item {
                    Text(
                        text = "Discovered Hosts (${state.devices.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }

                items(state.devices, key = { it.ip }) { device ->
                    DeviceHostCard(
                        device = device,
                        onInspectPorts = { onInspectPorts(device.ip) }
                    )
                }

                if (state.completed && state.devices.size <= 1) {
                    item {
                        Text(
                            text = stringResource(R.string.scan_no_hosts),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}

@Composable
private fun DeviceHostCard(
    device: DiscoveredDevice,
    onInspectPorts: () -> Unit
) {
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            1.dp,
            if (device.isLocalDevice) {
                MaterialTheme.colorScheme.secondary.copy(alpha = 0.45f)
            } else {
                MaterialTheme.colorScheme.outline
            }
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (device.isLocalDevice) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Devices,
                    contentDescription = null,
                    tint = if (device.isLocalDevice) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.ip,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = buildString {
                        append(device.hostname)
                        append(" • ${device.latencyMs}ms")
                        if (device.openPorts.isNotEmpty()) {
                            append(" • Ports: ${device.openPorts.joinToString()}")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (!device.isLocalDevice) {
                OutlinedButton(
                    onClick = onInspectPorts,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("scan_host_ports_${device.ip}")
                ) {
                    Text(
                        text = stringResource(R.string.scan_ports_button),
                        style = MaterialTheme.typography.labelSmall
                    )
                }
            }
        }
    }
}
