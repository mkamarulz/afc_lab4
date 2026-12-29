package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ConfirmationNumber
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lan
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.AppSettings
import com.example.data.local.IssuedTicketEntity
import com.example.domain.FareCalculator
import com.example.domain.IssuedTicket
import com.example.domain.StationDirectory
import com.example.qr.QrCodeGenerator
import com.example.ui.PassengerUiState
import com.example.ui.components.StationCodeBadge
import com.example.ui.components.StationPickerSheet
import com.example.ui.components.TimeFormatting
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.PureWhite
import com.example.ui.theme.statusColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

@Composable
fun PassengerScreen(
    directory: StationDirectory,
    state: PassengerUiState,
    settings: AppSettings,
    recentTickets: List<IssuedTicketEntity>,
    onSelectOrigin: (String) -> Unit,
    onSelectDestination: (String) -> Unit,
    onSwapStations: () -> Unit,
    onIssueTicket: () -> Unit,
    onSelectRecentTicket: (IssuedTicketEntity) -> Unit,
    onClearActiveTicket: () -> Unit,
    onDismissIssueError: () -> Unit,
    onSwitchToDemoMode: () -> Unit,
    onOpenServerSettings: () -> Unit,
) {
    var pickingOrigin by remember { mutableStateOf(false) }
    var pickingDestination by remember { mutableStateOf(false) }

    val originStation = directory.findByCode(state.originCode)
    val destinationStation = directory.findByCode(state.destinationCode)
    val fareQuote = remember(state.originCode, state.destinationCode, directory) {
        FareCalculator.quote(directory, state.originCode, state.destinationCode)
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Compact line & server chip row
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "PY",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                ),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Putrajaya Line • 36 Stations",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .clickable(onClick = onOpenServerSettings)
                            .testTag("server_chip_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lan,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Text(
                                text = if (settings.useDemoMode) {
                                    "Demo Mode"
                                } else {
                                    settings.serverUrl.removePrefix("http://").removePrefix("https://")
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 128.dp),
                            )
                        }
                    }
                }
            }

            // Route picker card with overlapping swap button
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(22.dp),
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant,
                            shape = RoundedCornerShape(22.dp),
                        ),
                ) {
                    Box(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            StationRouteRow(
                                label = "ORIGIN",
                                code = originStation?.code ?: state.originCode,
                                name = originStation?.name ?: "Select origin",
                                isOrigin = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pickingOrigin = true }
                                    .padding(start = 18.dp, end = 68.dp, top = 16.dp, bottom = 14.dp)
                                    .testTag("origin_picker_button"),
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 46.dp, end = 72.dp),
                            ) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                            }
                            StationRouteRow(
                                label = "DESTINATION",
                                code = destinationStation?.code ?: state.destinationCode,
                                name = destinationStation?.name ?: "Select destination",
                                isOrigin = false,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { pickingDestination = true }
                                    .padding(start = 18.dp, end = 68.dp, top = 14.dp, bottom = 16.dp)
                                    .testTag("destination_picker_button"),
                            )
                        }

                        // Vertical connecting rail line drawn behind nodes
                        val lineColor = MaterialTheme.statusColors.lineGold
                        val surfaceBg = MaterialTheme.colorScheme.surface
                        Canvas(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .padding(start = 28.dp)
                                .width(12.dp)
                                .height(68.dp),
                        ) {
                            drawLine(
                                color = lineColor,
                                start = Offset(size.width / 2f, 8f),
                                end = Offset(size.width / 2f, size.height - 8f),
                                strokeWidth = 4.dp.toPx(),
                            )
                            drawCircle(
                                color = surfaceBg,
                                radius = 6.dp.toPx(),
                                center = Offset(size.width / 2f, 8f),
                            )
                            drawCircle(
                                color = lineColor,
                                radius = 4.dp.toPx(),
                                center = Offset(size.width / 2f, 8f),
                            )
                            drawCircle(
                                color = lineColor,
                                radius = 6.dp.toPx(),
                                center = Offset(size.width / 2f, size.height - 8f),
                            )
                        }

                        // Overlapping Swap Stations Button
                        FilledTonalIconButton(
                            onClick = onSwapStations,
                            colors = IconButtonDefaults.filledTonalIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.secondary,
                                contentColor = MaterialTheme.colorScheme.onSecondary,
                            ),
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .padding(end = 14.dp)
                                .testTag("swap_stations_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SwapVert,
                                contentDescription = stringResource(R.string.cd_swap_stations),
                            )
                        }
                    }
                }
            }

            // Fare Summary Strip (always explicitly labeled "Demo fare, not official")
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(18.dp),
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 18.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondary,
                                shape = RoundedCornerShape(6.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.demo_fare_disclaimer).uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            if (fareQuote != null) {
                                val stopLabel = if (fareQuote.stopsTravelled == 1) "stop" else "stops"
                                Text(
                                    text = "${fareQuote.stopsTravelled} $stopLabel by list position" +
                                        if (fareQuote.isCapped) " • Capped" else "",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "120 + (15 × ${fareQuote.stopsTravelled}) → ${fareQuote.fareSen} sen",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MonoFontFamily,
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            } else {
                                Text(
                                    text = "Origin and destination cannot be the same",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    color = MaterialTheme.statusColors.rejected,
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = fareQuote?.formattedRm ?: "—",
                            style = MaterialTheme.typography.displayMedium.copy(
                                fontFamily = MaterialTheme.typography.displayMedium.fontFamily,
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.testTag("fare_amount_text"),
                        )
                    }
                }
            }

            // Issue Signed Ticket Button
            item {
                Button(
                    onClick = onIssueTicket,
                    enabled = fareQuote != null && !state.isIssuing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("issue_ticket_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (state.isIssuing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.5.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            if (settings.useDemoMode) "Signing Demo Ticket..." else "Requesting Server Signature...",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.ConfirmationNumber,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            if (settings.useDemoMode) "Issue Demo QR Ticket" else "Issue Signed QR Ticket",
                            style = MaterialTheme.typography.titleSmall,
                        )
                    }
                }
            }

            // Issue Error Callout
            if (state.issueError != null) {
                item {
                    Surface(
                        color = MaterialTheme.statusColors.rejectedContainer,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("issue_error_banner"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = Icons.Rounded.WarningAmber,
                                        contentDescription = null,
                                        tint = MaterialTheme.statusColors.rejected,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = state.issueError,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                IconButton(
                                    onClick = onDismissIssueError,
                                    modifier = Modifier.offset(y = (-8).dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = stringResource(R.string.cd_close),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (!settings.useDemoMode) {
                                    TextButton(
                                        onClick = onSwitchToDemoMode,
                                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                        modifier = Modifier.testTag("switch_to_demo_error_button"),
                                    ) {
                                        Text("Use Demo Mode", fontWeight = FontWeight.SemiBold)
                                    }
                                }
                                TextButton(
                                    onClick = onOpenServerSettings,
                                    contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                                ) {
                                    Text("Server Settings", fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }

            // Signed QR Boarding Pass Card
            item {
                AnimatedVisibility(
                    visible = state.activeTicket != null,
                    enter = fadeIn() + expandVertically(),
                ) {
                    state.activeTicket?.let { ticket ->
                        SignedTicketPassCard(
                            ticket = ticket,
                            directory = directory,
                            onClose = onClearActiveTicket,
                        )
                    }
                }
            }

            // Recent locally cached issued tickets
            if (recentTickets.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Recent Signed Tickets",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(recentTickets, key = { it.ticketId }) { item ->
                                val isCurrent = state.activeTicket?.payload?.ticketId == item.ticketId
                                Surface(
                                    color = if (isCurrent) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .border(
                                            width = 1.dp,
                                            color = if (isCurrent) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant
                                            },
                                            shape = RoundedCornerShape(14.dp),
                                        )
                                        .clickable { onSelectRecentTicket(item) }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                ) {
                                    Column {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = item.originCode,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .padding(horizontal = 4.dp)
                                                    .size(12.dp),
                                            )
                                            Text(
                                                text = item.destinationCode,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontFamily = MonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                ),
                                            )
                                        }
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = "${FareCalculator.formatRm(item.fareSen)} • ${item.ticketId.takeLast(6)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Friendly placeholder prompt when no ticket is active yet
            if (state.activeTicket == null && state.issueError == null) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Text(
                                text = if (settings.useDemoMode) {
                                    "Local Demo Mode is active — tap Issue Demo QR Ticket to sign an ECDSA P-256 QR pass on-device with no Flask server needed. You can switch to your Python Flask server anytime in Settings."
                                } else {
                                    "Tap Issue Signed QR Ticket to have the Python Flask mock server verify the route and fare, then sign it with its ECDSA private key."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(8.dp)) }
        }
    }

    if (pickingOrigin) {
        StationPickerSheet(
            title = "Select Origin",
            directory = directory,
            selectedCode = state.originCode,
            disabledCode = state.destinationCode,
            onSelect = { onSelectOrigin(it.code) },
            onDismiss = { pickingOrigin = false },
        )
    }

    if (pickingDestination) {
        StationPickerSheet(
            title = "Select Destination",
            directory = directory,
            selectedCode = state.destinationCode,
            disabledCode = state.originCode,
            onSelect = { onSelectDestination(it.code) },
            onDismiss = { pickingDestination = false },
        )
    }
}

@Composable
private fun StationRouteRow(
    label: String,
    code: String,
    name: String,
    isOrigin: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Space reserved for canvas rail line nodes
        Spacer(modifier = Modifier.width(34.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                StationCodeBadge(code = code, highlighted = isOrigin)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = name,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun SignedTicketPassCard(
    ticket: IssuedTicket,
    directory: StationDirectory,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    val origin = directory.findByCode(ticket.payload.origin)
    val destination = directory.findByCode(ticket.payload.destination)

    var showPayload by remember { mutableStateOf(false) }
    var nowEpochSeconds by remember { mutableLongStateOf(System.currentTimeMillis() / 1000L) }

    LaunchedEffect(ticket.payload.ticketId) {
        while (true) {
            nowEpochSeconds = System.currentTimeMillis() / 1000L
            delay(1000L)
        }
    }

    val remaining = (ticket.payload.expiresAt - nowEpochSeconds).coerceAtLeast(0L)
    val isExpired = remaining <= 0L
    val isExpiringSoon = remaining in 1L..600L

    val qrBitmap by produceState<Bitmap?>(initialValue = null, key1 = ticket.qrContent) {
        value = withContext(Dispatchers.Default) {
            runCatching { QrCodeGenerator.generate(ticket.qrContent, sizePx = 720) }.getOrNull()
        }
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(24.dp),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(24.dp),
            )
            .testTag("active_ticket_card"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Top dark boarding-pass header
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.secondary)
                    .padding(horizontal = 18.dp, vertical = 14.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "SIGNED QR TICKET",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "${ticket.algorithm} • ${ticket.curve}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSecondary.copy(alpha = 0.8f),
                            )
                        }
                    }
                    IconButton(onClick = onClose) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close ticket preview",
                            tint = MaterialTheme.colorScheme.onSecondary,
                        )
                    }
                }
            }

            // Route stations row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = ticket.payload.origin,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = origin?.name ?: ticket.payload.origin,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = "to",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(horizontal = 8.dp),
                )
                Column(
                    modifier = Modifier.weight(1f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = ticket.payload.destination,
                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = MonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = destination?.name ?: ticket.payload.destination,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                    )
                }
            }

            // Ticket perforation divider with side notches
            val dividerColor = MaterialTheme.colorScheme.outlineVariant
            val bgCutoutColor = MaterialTheme.colorScheme.background
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(20.dp),
            ) {
                val y = size.height / 2f
                drawLine(
                    color = dividerColor,
                    start = Offset(18.dp.toPx(), y),
                    end = Offset(size.width - 18.dp.toPx(), y),
                    strokeWidth = 1.5.dp.toPx(),
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
                )
                drawCircle(color = bgCutoutColor, radius = 10.dp.toPx(), center = Offset(0f, y))
                drawCircle(color = bgCutoutColor, radius = 10.dp.toPx(), center = Offset(size.width, y))
            }

            // Crisp QR code on pure white surface with quiet zone
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Surface(
                    color = PureWhite,
                    shape = RoundedCornerShape(18.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .size(236.dp)
                        .border(
                            width = 1.dp,
                            color = Color(0xFFE0E4E8),
                            shape = RoundedCornerShape(18.dp),
                        ),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val bmp = qrBitmap
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = stringResource(R.string.cd_ticket_qr),
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .testTag("ticket_qr_image"),
                            )
                        } else {
                            CircularProgressIndicator(modifier = Modifier.size(32.dp))
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live countdown timer pill
                val timerBg = when {
                    isExpired -> MaterialTheme.statusColors.rejectedContainer
                    isExpiringSoon -> MaterialTheme.statusColors.warningContainer
                    else -> MaterialTheme.statusColors.allowedContainer
                }
                val timerFg = when {
                    isExpired -> MaterialTheme.statusColors.rejected
                    isExpiringSoon -> MaterialTheme.statusColors.warning
                    else -> MaterialTheme.statusColors.allowed
                }
                Surface(color = timerBg, shape = RoundedCornerShape(20.dp)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Schedule,
                            contentDescription = null,
                            tint = timerFg,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isExpired) {
                                "EXPIRED"
                            } else {
                                "Valid for ${TimeFormatting.formatCountdown(remaining)}"
                            },
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = MonoFontFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = timerFg,
                            modifier = Modifier.testTag("ticket_countdown_text"),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Fare & Ticket ID summary grid
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Column {
                        Text(
                            text = "DEMO FARE (NOT OFFICIAL)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = "${FareCalculator.formatRm(ticket.payload.fareSen)} (${ticket.payload.fareSen} sen)",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "TICKET ID",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable {
                                    copyToClipboard(context, "Ticket ID", ticket.payload.ticketId)
                                },
                        ) {
                            Text(
                                text = ticket.payload.ticketId,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    fontFamily = MonoFontFamily,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_ticket_id),
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Expandable teaching payload inspector
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showPayload = !showPayload }
                        .padding(vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "Inspect Signed Payload & QR Text",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Icon(
                        imageVector = if (showPayload) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }

                AnimatedVisibility(visible = showPayload) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                text = "Issued: ${TimeFormatting.formatDateTime(ticket.payload.issuedAt)}\n" +
                                    "Expires: ${TimeFormatting.formatDateTime(ticket.payload.expiresAt)}\n\n" +
                                    ticket.payload.toCanonicalJson(),
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = MonoFontFamily),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                        TextButton(
                            onClick = {
                                copyToClipboard(context, "Signed QR Ticket", ticket.qrContent)
                            },
                            modifier = Modifier
                                .align(Alignment.End)
                                .testTag("copy_qr_payload_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy Full PYT1 QR String")
                        }
                    }
                }
            }
        }
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText(label, text))
    Toast.makeText(context, "$label copied", Toast.LENGTH_SHORT).show()
}
