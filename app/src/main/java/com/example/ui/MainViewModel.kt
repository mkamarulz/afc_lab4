package com.example.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppSettings
import com.example.data.local.IssuedTicketEntity
import com.example.data.local.ScanLogEntity
import com.example.data.local.UsedTicketEntity
import com.example.data.remote.ApiResult
import com.example.data.repository.StationRepository
import com.example.data.repository.TicketRepository
import com.example.domain.FareCalculator
import com.example.domain.FareQuote
import com.example.domain.GateDirection
import com.example.domain.IssuedTicket
import com.example.domain.JcaEcdsaVerifier
import com.example.domain.StationDirectory
import com.example.domain.TicketJson
import com.example.domain.TicketPayload
import com.example.domain.TicketUsageState
import com.example.domain.TicketValidator
import com.example.domain.ValidationResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ServerStatusKind { IDLE, CHECKING, ONLINE, ERROR }

data class ServerStatusMessage(
    val kind: ServerStatusKind = ServerStatusKind.IDLE,
    val message: String = "",
)

data class PassengerUiState(
    val originCode: String = "PY01",
    val destinationCode: String = "PY23",
    val isIssuing: Boolean = false,
    val issueError: String? = null,
    val activeTicket: IssuedTicket? = null,
) {
    val sameStationSelected: Boolean get() = originCode == destinationCode
}

data class ScannerUiState(
    val lastResult: ValidationResult? = null,
    val isProcessing: Boolean = false,
    val scanPaused: Boolean = false,
    val torchEnabled: Boolean = false,
    val logFilter: ScanLogFilter = ScanLogFilter.ALL,
)

enum class ScanLogFilter(val label: String) {
    ALL("All"),
    ALLOWED("Allowed"),
    REJECTED("Rejected"),
}

class MainViewModel(
    stationRepository: StationRepository,
    private val ticketRepository: TicketRepository,
) : ViewModel() {
    val stationDirectory: StationDirectory = stationRepository.directory

    val settings: StateFlow<AppSettings> = ticketRepository.settings
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppSettings())

    val scanLogs: StateFlow<List<ScanLogEntity>> = ticketRepository.scanLogs
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val usedTickets: StateFlow<List<UsedTicketEntity>> = ticketRepository.usedTickets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val issuedTickets: StateFlow<List<IssuedTicketEntity>> = ticketRepository.issuedTickets
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _passengerState = MutableStateFlow(PassengerUiState())
    val passengerState: StateFlow<PassengerUiState> = _passengerState.asStateFlow()

    private val _scannerState = MutableStateFlow(ScannerUiState())
    val scannerState: StateFlow<ScannerUiState> = _scannerState.asStateFlow()

    private val _serverStatus = MutableStateFlow(ServerStatusMessage())
    val serverStatus: StateFlow<ServerStatusMessage> = _serverStatus.asStateFlow()

    private val _keyStatus = MutableStateFlow(ServerStatusMessage())
    val keyStatus: StateFlow<ServerStatusMessage> = _keyStatus.asStateFlow()

    init {
        viewModelScope.launch {
            val current = ticketRepository.settings.first()
            if (current.useDemoMode && !current.hasPublicKey) {
                ticketRepository.syncDemoPublicKey()
            }
        }
    }

    fun currentFareQuote(originCode: String, destinationCode: String): FareQuote? =
        FareCalculator.quote(stationDirectory, originCode, destinationCode)

    fun selectOrigin(code: String) {
        _passengerState.update { it.copy(originCode = code, issueError = null) }
    }

    fun selectDestination(code: String) {
        _passengerState.update { it.copy(destinationCode = code, issueError = null) }
    }

    fun swapStations() {
        _passengerState.update {
            it.copy(
                originCode = it.destinationCode,
                destinationCode = it.originCode,
                issueError = null,
            )
        }
    }

    fun selectActiveTicket(entity: IssuedTicketEntity) {
        _passengerState.update {
            it.copy(
                activeTicket = IssuedTicket(
                    payload = TicketPayload(
                        ticketId = entity.ticketId,
                        origin = entity.originCode,
                        destination = entity.destinationCode,
                        fareSen = entity.fareSen,
                        issuedAt = entity.issuedAt,
                        expiresAt = entity.expiresAt,
                    ),
                    qrContent = entity.qrContent,
                    algorithm = entity.algorithm,
                    curve = entity.curve,
                    stops = entity.stops,
                ),
                issueError = null,
            )
        }
    }

    fun clearActiveTicket() {
        _passengerState.update { it.copy(activeTicket = null) }
    }

    fun dismissIssueError() {
        _passengerState.update { it.copy(issueError = null) }
    }

    fun issueTicket() {
        val state = _passengerState.value
        if (state.isIssuing) return
        if (state.sameStationSelected) {
            _passengerState.update {
                it.copy(issueError = "Origin and destination must be different stations.")
            }
            return
        }
        val quote = currentFareQuote(state.originCode, state.destinationCode)
        if (quote == null) {
            _passengerState.update {
                it.copy(issueError = "Select two valid operating stations.")
            }
            return
        }

        val currentSettings = settings.value
        viewModelScope.launch {
            _passengerState.update { it.copy(isIssuing = true, issueError = null) }
            when (val result = ticketRepository.issueSignedTicket(
                useDemoMode = currentSettings.useDemoMode,
                directory = stationDirectory,
                serverUrl = currentSettings.serverUrl,
                originCode = quote.origin.code,
                destinationCode = quote.destination.code,
                fareSen = quote.fareSen,
            )) {
                is ApiResult.Success -> {
                    _passengerState.update {
                        it.copy(
                            isIssuing = false,
                            activeTicket = result.data,
                            issueError = null,
                        )
                    }
                    _serverStatus.value = ServerStatusMessage(
                        kind = ServerStatusKind.ONLINE,
                        message = if (currentSettings.useDemoMode) {
                            "Signed locally in Demo Mode (${result.data.algorithm})"
                        } else {
                            "Ticket signed by server (${result.data.algorithm})"
                        },
                    )
                }

                is ApiResult.Error -> {
                    _passengerState.update {
                        it.copy(
                            isIssuing = false,
                            issueError = result.message,
                        )
                    }
                    _serverStatus.value = ServerStatusMessage(
                        kind = ServerStatusKind.ERROR,
                        message = result.message,
                    )
                }
            }
        }
    }

    fun setUseDemoMode(enabled: Boolean) {
        viewModelScope.launch {
            ticketRepository.setUseDemoMode(enabled)
            _passengerState.update { it.copy(issueError = null) }
            if (enabled) {
                val info = ticketRepository.getDemoPublicKeyInfo()
                _serverStatus.value = ServerStatusMessage(
                    ServerStatusKind.ONLINE,
                    "Local Demo Mode active (on-device ECDSA P-256 key)",
                )
                _keyStatus.value = ServerStatusMessage(
                    ServerStatusKind.ONLINE,
                    "Demo public key loaded • FP ${info.fingerprint}",
                )
            } else {
                _serverStatus.value = ServerStatusMessage()
                _keyStatus.value = ServerStatusMessage(
                    ServerStatusKind.IDLE,
                    "Switched to Flask Server mode. Fetch or paste the server public key.",
                )
            }
        }
    }

    fun rotateDemoKey() {
        viewModelScope.launch {
            val rotated = ticketRepository.rotateDemoKey()
            _keyStatus.value = ServerStatusMessage(
                ServerStatusKind.ONLINE,
                "New demo key generated • FP ${rotated.fingerprint}. Older demo tickets will now fail signature verification.",
            )
        }
    }

    fun saveServerUrl(url: String) {
        viewModelScope.launch {
            ticketRepository.saveServerUrl(url)
            _serverStatus.value = ServerStatusMessage()
        }
    }

    fun testServerConnection(urlOverride: String? = null) {
        val targetUrl = urlOverride?.takeIf { it.isNotBlank() } ?: settings.value.serverUrl
        viewModelScope.launch {
            ticketRepository.saveServerUrl(targetUrl)
            _serverStatus.value = ServerStatusMessage(ServerStatusKind.CHECKING, "Checking $targetUrl...")
            when (val res = ticketRepository.checkServerHealth(targetUrl)) {
                is ApiResult.Success -> {
                    _serverStatus.value = ServerStatusMessage(
                        ServerStatusKind.ONLINE,
                        "Connected • ${res.data.stationCount} stations • ${res.data.algorithm}",
                    )
                }

                is ApiResult.Error -> {
                    _serverStatus.value = ServerStatusMessage(ServerStatusKind.ERROR, res.message)
                }
            }
        }
    }

    fun fetchPublicKeyFromServer(urlOverride: String? = null) {
        val targetUrl = urlOverride?.takeIf { it.isNotBlank() } ?: settings.value.serverUrl
        viewModelScope.launch {
            ticketRepository.saveServerUrl(targetUrl)
            _keyStatus.value = ServerStatusMessage(ServerStatusKind.CHECKING, "Fetching public key...")
            when (val res = ticketRepository.fetchAndSavePublicKey(targetUrl)) {
                is ApiResult.Success -> {
                    _keyStatus.value = ServerStatusMessage(
                        ServerStatusKind.ONLINE,
                        "Public key saved • Fingerprint ${res.data.fingerprint}",
                    )
                    _serverStatus.value = ServerStatusMessage(
                        ServerStatusKind.ONLINE,
                        "Connected to $targetUrl",
                    )
                }

                is ApiResult.Error -> {
                    _keyStatus.value = ServerStatusMessage(ServerStatusKind.ERROR, res.message)
                }
            }
        }
    }

    fun saveManualPublicKey(rawKey: String) {
        viewModelScope.launch {
            when (val res = ticketRepository.saveManualPublicKey(rawKey)) {
                is ApiResult.Success -> {
                    _keyStatus.value = ServerStatusMessage(
                        ServerStatusKind.ONLINE,
                        "Public key verified & saved • ${res.data.fingerprint}",
                    )
                }

                is ApiResult.Error -> {
                    _keyStatus.value = ServerStatusMessage(ServerStatusKind.ERROR, res.message)
                }
            }
        }
    }

    fun clearPublicKey() {
        viewModelScope.launch {
            ticketRepository.clearPublicKey()
            _keyStatus.value = ServerStatusMessage(ServerStatusKind.IDLE, "Public key cleared.")
        }
    }

    fun setScannerStation(code: String) {
        viewModelScope.launch { ticketRepository.setScannerStation(code) }
    }

    fun setScannerDirection(direction: GateDirection) {
        viewModelScope.launch { ticketRepository.setScannerDirection(direction) }
    }

    fun toggleTorch() {
        _scannerState.update { it.copy(torchEnabled = !it.torchEnabled) }
    }

    fun setLogFilter(filter: ScanLogFilter) {
        _scannerState.update { it.copy(logFilter = filter) }
    }

    fun resumeScanning() {
        _scannerState.update { it.copy(lastResult = null, scanPaused = false, isProcessing = false) }
    }

    fun processScannedQr(rawQr: String, forceEvenIfPaused: Boolean = false) {
        val currentUi = _scannerState.value
        if (currentUi.isProcessing || (currentUi.scanPaused && !forceEvenIfPaused)) return
        val currentSettings = settings.value

        viewModelScope.launch {
            _scannerState.update { it.copy(isProcessing = true, scanPaused = true) }
            val verifier = JcaEcdsaVerifier.fromSpkiBase64(currentSettings.publicKeySpkiB64)
            val validator = TicketValidator(stationDirectory, verifier)

            // Look up usage state only if envelope parses and signature verifies
            val usageState = runCatching {
                val env = TicketValidator.parseEnvelope(rawQr)
                if (verifier.hasPublicKey() && verifier.verify(env.payloadBytes, env.signatureBytes)) {
                    val payload = TicketJson.parsePayload(env.payloadBytes)
                    ticketRepository.getTicketUsageState(payload.ticketId)
                } else {
                    TicketUsageState.NONE
                }
            }.getOrDefault(TicketUsageState.NONE)

            val nowSeconds = System.currentTimeMillis() / 1000L
            val result = validator.validate(
                rawQr = rawQr,
                currentStationCode = currentSettings.scannerStationCode,
                gateDirection = currentSettings.scannerDirection,
                usageState = usageState,
                nowEpochSeconds = nowSeconds,
            )

            ticketRepository.recordScanResult(
                result = result,
                stationCode = currentSettings.scannerStationCode,
                direction = currentSettings.scannerDirection,
                scannedAtEpochSeconds = nowSeconds,
            )

            _scannerState.update {
                it.copy(
                    lastResult = result,
                    isProcessing = false,
                    scanPaused = true,
                )
            }
        }
    }

    fun clearScanLogsAndUsedTickets() {
        viewModelScope.launch {
            ticketRepository.clearScanLogsAndUsedTickets()
            _scannerState.update { it.copy(lastResult = null, scanPaused = false) }
        }
    }

    companion object {
        fun provideFactory(
            stationRepository: StationRepository,
            ticketRepository: TicketRepository,
        ): ViewModelProvider.Factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return MainViewModel(stationRepository, ticketRepository) as T
            }
        }
    }
}
