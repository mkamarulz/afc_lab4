package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.TripOrigin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.Station
import com.example.domain.StationDirectory
import com.example.ui.components.StationCodeBadge
import com.example.ui.theme.MonoFontFamily
import com.example.ui.theme.statusColors

@Composable
fun StationsScreen(
    directory: StationDirectory,
    onSetAsOrigin: (String) -> Unit,
    onSetAsDestination: (String) -> Unit,
    onSetAsGateStation: (String) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var selectedStation by remember { mutableStateOf<Station?>(null) }

    val filteredStations by remember(query, directory) {
        derivedStateOf { directory.search(query) }
    }
    val gapsByAfterCode = remember {
        StationDirectory.RESERVED_GAPS.associateBy { it.afterCode }
    }
    val isSearching = query.isNotBlank()

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 600.dp)
                .padding(horizontal = 16.dp),
        ) {
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("stations_search_input"),
                placeholder = { Text("Search 36 stations (code or name)") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = stringResource(R.string.cd_search),
                    )
                },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search),
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
            )

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = if (isSearching) {
                        "${filteredStations.size} of ${directory.stations.size} stations"
                    } else {
                        "${directory.stations.size} operating stations • PY01 → PY41"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Tap row to use",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            if (filteredStations.isEmpty()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp),
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "No matching operating station",
                            style = MaterialTheme.typography.titleSmall,
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Skipped codes PY02, PY25, PY26, PY30, and PY35 are intentionally excluded from stations.json.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    itemsIndexed(filteredStations, key = { _, s -> s.code }) { index, station ->
                        val listPos = directory.indexOf(station.code) ?: index
                        val isFirst = !isSearching && index == 0
                        val isLast = !isSearching && index == filteredStations.lastIndex
                        val isTerminal = station.code == "PY01" || station.code == "PY41"

                        StationTimelineRow(
                            station = station,
                            listPosition = listPos,
                            isFirst = isFirst,
                            isLast = isLast,
                            isTerminal = isTerminal,
                            showLine = !isSearching,
                            onClick = { selectedStation = station },
                        )

                        // Show clear educational indicator where reserved codes are skipped
                        if (!isSearching) {
                            gapsByAfterCode[station.code]?.let { gap ->
                                StationGapCallout(skippedCodes = gap.skippedCodes)
                            }
                        }
                    }
                }
            }
        }
    }

    selectedStation?.let { station ->
        AlertDialog(
            onDismissRequest = { selectedStation = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    StationCodeBadge(code = station.code, highlighted = true)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = station.name,
                        style = MaterialTheme.typography.titleLarge,
                    )
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val idx = directory.indexOf(station.code) ?: 0
                    Text(
                        text = "List position #${idx + 1} of ${directory.stations.size} (used for integer-sen demo fare calculation).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    OutlinedButton(
                        onClick = {
                            onSetAsOrigin(station.code)
                            selectedStation = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.TripOrigin, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set as Passenger Origin")
                    }
                    OutlinedButton(
                        onClick = {
                            onSetAsDestination(station.code)
                            selectedStation = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.Place, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set as Passenger Destination")
                    }
                    OutlinedButton(
                        onClick = {
                            onSetAsGateStation(station.code)
                            selectedStation = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Icon(Icons.Rounded.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Set as Scanner Gate Station")
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedStation = null }) {
                    Text("Close")
                }
            },
        )
    }
}

@Composable
private fun StationTimelineRow(
    station: Station,
    listPosition: Int,
    isFirst: Boolean,
    isLast: Boolean,
    isTerminal: Boolean,
    showLine: Boolean,
    onClick: () -> Unit,
) {
    val lineColor = MaterialTheme.statusColors.lineGold
    val surfaceColor = MaterialTheme.colorScheme.surface
    val onSurface = MaterialTheme.colorScheme.onSurface

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(60.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp)
            .testTag("station_directory_row_${station.code}"),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (showLine) {
            Canvas(
                modifier = Modifier
                    .width(34.dp)
                    .fillMaxHeight(),
            ) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val startY = if (isFirst) cy else 0f
                val endY = if (isLast) cy else size.height
                drawLine(
                    color = lineColor,
                    start = Offset(cx, startY),
                    end = Offset(cx, endY),
                    strokeWidth = 5.dp.toPx(),
                )
                if (isTerminal) {
                    drawCircle(color = onSurface, radius = 9.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = lineColor, radius = 6.dp.toPx(), center = Offset(cx, cy))
                } else {
                    drawCircle(color = surfaceColor, radius = 7.dp.toPx(), center = Offset(cx, cy))
                    drawCircle(color = lineColor, radius = 4.5.dp.toPx(), center = Offset(cx, cy))
                }
            }
            Spacer(modifier = Modifier.width(6.dp))
        }

        StationCodeBadge(code = station.code, highlighted = isTerminal)
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = station.name,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isTerminal) FontWeight.Bold else FontWeight.Medium,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (isTerminal) {
                Text(
                    text = if (station.code == "PY01") "Northern Terminus" else "Southern Terminus",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            text = "#${listPosition + 1}",
            style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
            modifier = Modifier.padding(end = 6.dp),
        )
    }
}

@Composable
private fun StationGapCallout(skippedCodes: List<String>) {
    val mutedColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Canvas(
            modifier = Modifier
                .width(34.dp)
                .fillMaxHeight(),
        ) {
            val cx = size.width / 2f
            drawLine(
                color = mutedColor,
                start = Offset(cx, 0f),
                end = Offset(cx, size.height),
                strokeWidth = 3.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f)),
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            shape = RoundedCornerShape(8.dp),
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(8.dp))
                .border(
                    width = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = RoundedCornerShape(8.dp),
                ),
        ) {
            Text(
                text = "Skipped: ${skippedCodes.joinToString(", ")} (not operating — excluded from fare)",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = MonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}
