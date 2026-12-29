package com.example.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.ui.ServerStatusKind
import com.example.ui.ServerStatusMessage
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.statusColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ServerSettingsSheet(
    settings: AppSettings,
    serverStatus: ServerStatusMessage,
    keyStatus: ServerStatusMessage,
    onSetDemoMode: (Boolean) -> Unit,
    onRotateDemoKey: () -> Unit,
    onTestServer: (String) -> Unit,
    onSaveUrl: (String) -> Unit,
    onFetchPublicKey: (String) -> Unit,
    onSaveManualKey: (String) -> Unit,
    onClearPublicKey: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var urlInput by remember(settings.serverUrl) { mutableStateOf(settings.serverUrl) }
    var manualKeyInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Server & Public Key",
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    Text(
                        text = "Private key stays on your Flask server only",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cd_close),
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "Signing Mode",
                style = MaterialTheme.typography.titleSmall,
            )
            Spacer(modifier = Modifier.height(8.dp))
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = settings.useDemoMode,
                    onClick = { onSetDemoMode(true) },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Science,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("mode_local_demo_button"),
                ) {
                    Text("Local Demo", maxLines = 1)
                }
                SegmentedButton(
                    selected = !settings.useDemoMode,
                    onClick = { onSetDemoMode(false) },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    icon = {
                        Icon(
                            imageVector = Icons.Rounded.Lan,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                    },
                    modifier = Modifier.testTag("mode_flask_server_button"),
                ) {
                    Text("Flask Server", maxLines = 1)
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (settings.useDemoMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Built-in Demo Simulator Active",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        Text(
                            text = "Works offline with no Flask server required. An ephemeral ECDSA P-256 key is generated inside Android Keystore on this device (no hardcoded private key). All signatures, tampering checks, expiry, and Entry/Exit rules execute for real.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f),
                        )
                        OutlinedButton(
                            onClick = onRotateDemoKey,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("rotate_demo_key_button"),
                            shape = RoundedCornerShape(12.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Rotate Demo Key (Test Signature Fail)")
                        }
                    }
                }
            } else {
                // Flask server URL section
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Rounded.Lan,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Flask Mock Server URL",
                        style = MaterialTheme.typography.titleSmall,
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("server_url_input"),
                    label = { Text("Base URL") },
                    placeholder = { Text("http://10.0.2.2:5000") },
                    supportingText = {
                        Text("Emulator: 10.0.2.2:5000  •  Real phone: http://<PC-LAN-IP>:5000")
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                )

                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = {
                            urlInput = AppSettings.DEFAULT_EMULATOR_URL
                            onSaveUrl(AppSettings.DEFAULT_EMULATOR_URL)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text("Use 10.0.2.2", maxLines = 1)
                    }
                    Button(
                        onClick = { onTestServer(urlInput) },
                        enabled = serverStatus.kind != ServerStatusKind.CHECKING,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_server_button"),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        if (serverStatus.kind == ServerStatusKind.CHECKING) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text("Save & Test", maxLines = 1)
                        }
                    }
                }
            }

            if (serverStatus.message.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                StatusBanner(status = serverStatus)
            }

            Spacer(modifier = Modifier.height(20.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Spacer(modifier = Modifier.height(20.dp))

            // ECDSA Public Key section
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Key,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Scanner Public Key (ECDSA P-256)",
                    style = MaterialTheme.typography.titleSmall,
                )
            }
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                color = if (settings.hasPublicKey) {
                    MaterialTheme.statusColors.allowedContainer
                } else {
                    MaterialTheme.statusColors.warningContainer
                },
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = if (settings.hasPublicKey) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.ErrorOutline
                        },
                        contentDescription = null,
                        tint = if (settings.hasPublicKey) {
                            MaterialTheme.statusColors.allowed
                        } else {
                            MaterialTheme.statusColors.warning
                        },
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (settings.hasPublicKey) "Public Key Loaded" else "No Public Key Loaded",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (settings.hasPublicKey) {
                                "Fingerprint: ${settings.publicKeyFingerprint}"
                            } else {
                                "Fetch from server or paste SPKI/PEM public key below."
                            },
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontFamily = if (settings.hasPublicKey) MonoFontFamily else MaterialTheme.typography.bodySmall.fontFamily,
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (settings.hasPublicKey) {
                        IconButton(onClick = onClearPublicKey) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Remove saved public key",
                                tint = MaterialTheme.colorScheme.error,
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = {
                    if (settings.useDemoMode) {
                        onSetDemoMode(true)
                    } else {
                        onFetchPublicKey(urlInput)
                    }
                },
                enabled = keyStatus.kind != ServerStatusKind.CHECKING,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("fetch_public_key_button"),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary,
                ),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Download,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    if (settings.useDemoMode) "Sync Demo Public Key" else "Fetch Public Key from Server"
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedTextField(
                value = manualKeyInput,
                onValueChange = { manualKeyInput = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("manual_public_key_input"),
                label = { Text("Or paste Public Key (SPKI Base64 or PEM)") },
                placeholder = { Text("MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAE...") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(14.dp),
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
            ) {
                TextButton(
                    onClick = {
                        onSaveManualKey(manualKeyInput)
                        manualKeyInput = ""
                    },
                    enabled = manualKeyInput.isNotBlank(),
                    modifier = Modifier.testTag("save_manual_key_button"),
                ) {
                    Text("Save Pasted Public Key", fontWeight = FontWeight.SemiBold)
                }
            }

            if (keyStatus.message.isNotBlank()) {
                StatusBanner(status = keyStatus)
            }
        }
    }
}

@Composable
private fun StatusBanner(status: ServerStatusMessage) {
    val bgColor = when (status.kind) {
        ServerStatusKind.ONLINE -> MaterialTheme.statusColors.allowedContainer
        ServerStatusKind.ERROR -> MaterialTheme.statusColors.rejectedContainer
        ServerStatusKind.CHECKING -> MaterialTheme.colorScheme.surfaceContainerHigh
        ServerStatusKind.IDLE -> MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val contentColor = when (status.kind) {
        ServerStatusKind.ONLINE -> MaterialTheme.statusColors.allowed
        ServerStatusKind.ERROR -> MaterialTheme.statusColors.rejected
        ServerStatusKind.CHECKING, ServerStatusKind.IDLE -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    Surface(
        color = bgColor,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = status.message,
            style = MaterialTheme.typography.bodySmall,
            color = contentColor,
            modifier = Modifier.padding(12.dp),
        )
    }
}
