package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Https
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.HashResult
import com.example.data.PasswordOptions
import com.example.data.PasswordResult
import com.example.data.PortScanUiState
import com.example.data.SecurityToolType
import com.example.data.TlsUiState
import com.example.data.WhoisUiState

@Composable
fun ToolsScreen(
    selectedTool: SecurityToolType,
    passwordOptions: PasswordOptions,
    passwordResult: PasswordResult,
    hashInput: String,
    hashResult: HashResult,
    portScanState: PortScanUiState,
    whoisState: WhoisUiState,
    tlsState: TlsUiState,
    onSelectTool: (SecurityToolType) -> Unit,
    onUpdatePasswordOptions: (PasswordOptions) -> Unit,
    onRegeneratePassword: () -> Unit,
    onUpdateHashInput: (String) -> Unit,
    onComputeHashes: () -> Unit,
    onUpdatePortHost: (String) -> Unit,
    onRunPortScan: () -> Unit,
    onStopPortScan: () -> Unit,
    onUpdateWhoisDomain: (String) -> Unit,
    onRunWhoisLookup: () -> Unit,
    onUpdateTlsHost: (String) -> Unit,
    onRunTlsCheck: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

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
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Column {
                    Text(
                        text = stringResource(R.string.tools_title),
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = stringResource(R.string.tools_subtitle),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ToolChip(
                        label = stringResource(R.string.tool_password),
                        icon = Icons.Rounded.Key,
                        selected = selectedTool == SecurityToolType.PASSWORD,
                        tag = "tool_tab_password",
                        onClick = { onSelectTool(SecurityToolType.PASSWORD) }
                    )
                    ToolChip(
                        label = stringResource(R.string.tool_hash),
                        icon = Icons.Rounded.Fingerprint,
                        selected = selectedTool == SecurityToolType.HASH,
                        tag = "tool_tab_hash",
                        onClick = { onSelectTool(SecurityToolType.HASH) }
                    )
                    ToolChip(
                        label = stringResource(R.string.tool_ports),
                        icon = Icons.Rounded.Router,
                        selected = selectedTool == SecurityToolType.PORTS,
                        tag = "tool_tab_ports",
                        onClick = { onSelectTool(SecurityToolType.PORTS) }
                    )
                    ToolChip(
                        label = stringResource(R.string.tool_whois),
                        icon = Icons.Rounded.Language,
                        selected = selectedTool == SecurityToolType.WHOIS,
                        tag = "tool_tab_whois",
                        onClick = { onSelectTool(SecurityToolType.WHOIS) }
                    )
                    ToolChip(
                        label = stringResource(R.string.tool_tls),
                        icon = Icons.Rounded.Https,
                        selected = selectedTool == SecurityToolType.TLS,
                        tag = "tool_tab_tls",
                        onClick = { onSelectTool(SecurityToolType.TLS) }
                    )
                }
            }

            item {
                when (selectedTool) {
                    SecurityToolType.PASSWORD -> PasswordToolPanel(
                        options = passwordOptions,
                        result = passwordResult,
                        onOptionsChange = onUpdatePasswordOptions,
                        onRegenerate = onRegeneratePassword,
                        onCopy = { copyTextWithToast(context, "Password", passwordResult.password) }
                    )

                    SecurityToolType.HASH -> HashToolPanel(
                        input = hashInput,
                        result = hashResult,
                        onInputChange = onUpdateHashInput,
                        onCompute = onComputeHashes,
                        onCopy = { label, value -> copyTextWithToast(context, label, value) }
                    )

                    SecurityToolType.PORTS -> PortScannerPanel(
                        state = portScanState,
                        onHostChange = onUpdatePortHost,
                        onScan = onRunPortScan,
                        onStop = onStopPortScan
                    )

                    SecurityToolType.WHOIS -> WhoisToolPanel(
                        state = whoisState,
                        onDomainChange = onUpdateWhoisDomain,
                        onLookup = onRunWhoisLookup,
                        onCopy = { text -> copyTextWithToast(context, "WHOIS", text) }
                    )

                    SecurityToolType.TLS -> TlsToolPanel(
                        state = tlsState,
                        onHostChange = onUpdateTlsHost,
                        onCheck = onRunTlsCheck
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }
}

@Composable
private fun ToolChip(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
        },
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium
            )
        },
        shape = RoundedCornerShape(12.dp),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
            selectedLabelColor = MaterialTheme.colorScheme.primary,
            selectedLeadingIconColor = MaterialTheme.colorScheme.primary,
            containerColor = MaterialTheme.colorScheme.surface,
            labelColor = MaterialTheme.colorScheme.onSurfaceVariant,
            iconColor = MaterialTheme.colorScheme.onSurfaceVariant
        ),
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            else MaterialTheme.colorScheme.outline
        ),
        modifier = Modifier.testTag(tag)
    )
}
