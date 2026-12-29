package com.example.data.repository

import com.example.data.demo.LocalDemoSigner
import com.example.data.local.AppSettings
import com.example.data.local.IssuedTicketEntity
import com.example.data.local.ScanLogEntity
import com.example.data.local.SettingsStore
import com.example.data.local.TicketDao
import com.example.data.local.UsedTicketEntity
import com.example.data.remote.ApiResult
import com.example.data.remote.PublicKeyResponse
import com.example.data.remote.ServerHealth
import com.example.data.remote.TicketApiClient
import com.example.domain.EcdsaPublicKeyParser
import com.example.domain.GateDirection
import com.example.domain.IssuedTicket
import com.example.domain.StationDirectory
import com.example.domain.TicketUsageState
import com.example.domain.ValidationResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class TicketRepository(
    private val dao: TicketDao,
    private val settingsStore: SettingsStore,
    private val apiClient: TicketApiClient,
    private val demoSigner: LocalDemoSigner = LocalDemoSigner(),
) {
    val settings: Flow<AppSettings> = settingsStore.settingsFlow
    val scanLogs: Flow<List<ScanLogEntity>> = dao.observeScanLogs()
    val usedTickets: Flow<List<UsedTicketEntity>> = dao.observeUsedTickets()
    val issuedTickets: Flow<List<IssuedTicketEntity>> = dao.observeIssuedTickets()

    suspend fun setUseDemoMode(enabled: Boolean) {
        settingsStore.setUseDemoMode(enabled)
        if (enabled) {
            syncDemoPublicKey()
        }
    }

    suspend fun syncDemoPublicKey(): PublicKeyResponse = withContext(Dispatchers.Default) {
        val info = demoSigner.publicKeyInfo()
        settingsStore.savePublicKey(info.spkiBase64, info.fingerprint)
        PublicKeyResponse(
            algorithm = "SHA256withECDSA",
            curve = "P-256 (Local Demo)",
            spkiBase64 = info.spkiBase64,
            fingerprint = info.fingerprint,
        )
    }

    suspend fun rotateDemoKey(): PublicKeyResponse = withContext(Dispatchers.Default) {
        val info = demoSigner.rotateKey()
        settingsStore.savePublicKey(info.spkiBase64, info.fingerprint)
        PublicKeyResponse(
            algorithm = "SHA256withECDSA",
            curve = "P-256 (Local Demo)",
            spkiBase64 = info.spkiBase64,
            fingerprint = info.fingerprint,
        )
    }

    fun getDemoPublicKeyInfo(): LocalDemoSigner.PublicKeyInfo = demoSigner.publicKeyInfo()

    suspend fun saveServerUrl(url: String) = settingsStore.setServerUrl(url)

    suspend fun setScannerStation(code: String) = settingsStore.setScannerStation(code)

    suspend fun setScannerDirection(direction: GateDirection) = settingsStore.setScannerDirection(direction)

    suspend fun saveManualPublicKey(rawKey: String): ApiResult<PublicKeyResponse> {
        return try {
            val normalized = EcdsaPublicKeyParser.normalizeToSpkiBase64(rawKey)
            val fingerprint = EcdsaPublicKeyParser.fingerprintHex(normalized)
            settingsStore.savePublicKey(normalized, fingerprint)
            ApiResult.Success(
                PublicKeyResponse(
                    algorithm = "SHA256withECDSA",
                    curve = "P-256",
                    spkiBase64 = normalized,
                    fingerprint = fingerprint,
                )
            )
        } catch (e: Exception) {
            ApiResult.Error(e.message ?: "Invalid ECDSA public key.")
        }
    }

    suspend fun clearPublicKey() = settingsStore.clearPublicKey()

    suspend fun checkServerHealth(serverUrl: String): ApiResult<ServerHealth> =
        apiClient.checkHealth(serverUrl)

    suspend fun fetchAndSavePublicKey(serverUrl: String): ApiResult<PublicKeyResponse> {
        val result = apiClient.fetchPublicKey(serverUrl)
        if (result is ApiResult.Success) {
            settingsStore.savePublicKey(result.data.spkiBase64, result.data.fingerprint)
        }
        return result
    }

    suspend fun issueSignedTicket(
        useDemoMode: Boolean,
        directory: StationDirectory,
        serverUrl: String,
        originCode: String,
        destinationCode: String,
        fareSen: Int,
    ): ApiResult<IssuedTicket> {
        val result = if (useDemoMode) {
            withContext(Dispatchers.Default) {
                val info = demoSigner.publicKeyInfo()
                settingsStore.savePublicKey(info.spkiBase64, info.fingerprint)
                demoSigner.issueDemoTicket(
                    directory = directory,
                    originCode = originCode,
                    destinationCode = destinationCode,
                    submittedFareSen = fareSen,
                ).fold(
                    onSuccess = { ApiResult.Success(it) },
                    onFailure = { ApiResult.Error(it.message ?: "Failed to create demo ticket.") },
                )
            }
        } else {
            apiClient.issueTicket(serverUrl, originCode, destinationCode, fareSen)
        }

        if (result is ApiResult.Success) {
            val ticket = result.data
            dao.upsertIssuedTicket(
                IssuedTicketEntity(
                    ticketId = ticket.payload.ticketId,
                    originCode = ticket.payload.origin,
                    destinationCode = ticket.payload.destination,
                    fareSen = ticket.payload.fareSen,
                    issuedAt = ticket.payload.issuedAt,
                    expiresAt = ticket.payload.expiresAt,
                    stops = ticket.stops,
                    algorithm = ticket.algorithm,
                    curve = ticket.curve,
                    qrContent = ticket.qrContent,
                )
            )
        }
        return result
    }

    suspend fun getTicketUsageState(ticketId: String): TicketUsageState {
        val existing = dao.getUsedTicket(ticketId) ?: return TicketUsageState.NONE
        return when (existing.status) {
            "ENTERED" -> TicketUsageState.ENTERED
            "EXITED" -> TicketUsageState.EXITED
            else -> TicketUsageState.NONE
        }
    }

    suspend fun recordScanResult(
        result: ValidationResult,
        stationCode: String,
        direction: GateDirection,
        scannedAtEpochSeconds: Long,
    ) {
        val payload = result.payload
        if (result.allowed && payload != null && result.nextUsageState != null) {
            val existing = dao.getUsedTicket(payload.ticketId)
            val updated = when (result.nextUsageState) {
                TicketUsageState.ENTERED -> UsedTicketEntity(
                    ticketId = payload.ticketId,
                    originCode = payload.origin,
                    destinationCode = payload.destination,
                    status = "ENTERED",
                    enteredAt = scannedAtEpochSeconds,
                    enteredStation = stationCode,
                    exitedAt = existing?.exitedAt,
                    exitedStation = existing?.exitedStation,
                )
                TicketUsageState.EXITED -> UsedTicketEntity(
                    ticketId = payload.ticketId,
                    originCode = payload.origin,
                    destinationCode = payload.destination,
                    status = "EXITED",
                    enteredAt = existing?.enteredAt,
                    enteredStation = existing?.enteredStation,
                    exitedAt = scannedAtEpochSeconds,
                    exitedStation = stationCode,
                )
                TicketUsageState.NONE -> null
            }
            if (updated != null) {
                dao.upsertUsedTicket(updated)
            }
        }

        dao.insertScanLog(
            ScanLogEntity(
                ticketId = payload?.ticketId,
                scannedAt = scannedAtEpochSeconds,
                stationCode = stationCode,
                direction = direction.name,
                allowed = result.allowed,
                reasonCode = result.reason.name,
                reasonTitle = result.reason.title,
                reasonMessage = result.message,
                originCode = payload?.origin,
                destinationCode = payload?.destination,
                fareSen = payload?.fareSen,
            )
        )
    }

    suspend fun clearScanLogsAndUsedTickets() {
        dao.clearScanLogs()
        dao.clearUsedTickets()
    }
}
