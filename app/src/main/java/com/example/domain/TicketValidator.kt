package com.example.domain

/**
 * Pure-Kotlin ticket validator implementing all cryptographic, station, fare,
 * expiry, and Entry/Exit gate state rules.
 */
class TicketValidator(
    private val directory: StationDirectory,
    private val verifier: SignatureVerifier,
    private val clockSkewToleranceSeconds: Long = 60L,
) {
    companion object {
        const val ENVELOPE_PREFIX = "PYT1"
        const val MAX_TTL_SECONDS = 7200L + 60L // 2 hours + slight tolerance

        fun parseEnvelope(rawQr: String): SignedTicketEnvelope {
            val trimmed = rawQr.trim()
            val parts = trimmed.split('.')
            if (parts.size != 3 || parts[0] != ENVELOPE_PREFIX) {
                throw IllegalArgumentException("Expected PYT1.<payload>.<signature> format.")
            }
            if (parts[1].isEmpty() || parts[2].isEmpty()) {
                throw IllegalArgumentException("Payload or signature segment is empty.")
            }
            val payloadBytes = Base64Url.decodeUrl(parts[1])
            val signatureBytes = Base64Url.decodeUrl(parts[2])
            return SignedTicketEnvelope(
                payloadBytes = payloadBytes,
                signatureBytes = signatureBytes,
                payloadB64 = parts[1],
                signatureB64 = parts[2],
                rawQrContent = trimmed,
            )
        }
    }

    fun validate(
        rawQr: String,
        currentStationCode: String,
        gateDirection: GateDirection,
        usageState: TicketUsageState,
        nowEpochSeconds: Long,
    ): ValidationResult {
        val normalizedCurrent = currentStationCode.trim().uppercase()

        if (!verifier.hasPublicKey()) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.MISSING_PUBLIC_KEY,
                message = "Fetch or paste the Flask server's ECDSA public key before scanning.",
                rawQrContent = rawQr,
            )
        }

        // 1. Parse envelope structure
        val envelope = try {
            parseEnvelope(rawQr)
        } catch (e: IllegalArgumentException) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.INVALID_FORMAT,
                message = e.message ?: "QR code is not a valid PY QR Ticket.",
                rawQrContent = rawQr,
            )
        }

        // 2. Cryptographic signature check over the exact decoded payload bytes
        val signatureValid = verifier.verify(envelope.payloadBytes, envelope.signatureBytes)
        if (!signatureValid) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.ALTERED_SIGNATURE,
                message = "ECDSA signature check failed. This ticket was altered or signed by an untrusted key.",
                rawQrContent = rawQr,
            )
        }

        // 3. Parse canonical payload JSON
        val payload = try {
            TicketJson.parsePayload(envelope.payloadBytes)
        } catch (e: IllegalArgumentException) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.ALTERED_PAYLOAD,
                message = e.message ?: "Ticket payload could not be parsed.",
                rawQrContent = rawQr,
            )
        }

        // 4. Verify both stations exist in the exact 36 operating stations list
        val originStation = directory.findByCode(payload.origin)
        if (originStation == null) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.UNKNOWN_STATION,
                message = "Unknown origin station code: ${payload.origin}.",
                payload = payload,
                rawQrContent = rawQr,
            )
        }
        val destStation = directory.findByCode(payload.destination)
        if (destStation == null) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.UNKNOWN_STATION,
                message = "Unknown destination station code: ${payload.destination}.",
                payload = payload,
                rawQrContent = rawQr,
            )
        }

        // 5. Reject identical origin & destination
        if (originStation.code == destStation.code) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.INVALID_ROUTE,
                message = "Origin and destination cannot be the same station (${originStation.code}).",
                payload = payload,
                rawQrContent = rawQr,
            )
        }

        // 6. Recompute demo fare in integer sen by list position and verify it matches
        val expectedQuote = FareCalculator.quote(directory, originStation.code, destStation.code)
        if (expectedQuote == null || payload.fareSen != expectedQuote.fareSen) {
            val expectedText = expectedQuote?.formattedRm ?: "invalid"
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.ALTERED_FARE,
                message = "Ticket fare (${FareCalculator.formatRm(payload.fareSen)}) does not match expected demo fare ($expectedText).",
                payload = payload,
                rawQrContent = rawQr,
            )
        }

        // 7. Time window checks (issue time & 2-hour expiry)
        if (payload.expiresAt <= payload.issuedAt || (payload.expiresAt - payload.issuedAt) > MAX_TTL_SECONDS) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.ALTERED_PAYLOAD,
                message = "Ticket validity window is invalid.",
                payload = payload,
                rawQrContent = rawQr,
            )
        }
        if (nowEpochSeconds < payload.issuedAt - clockSkewToleranceSeconds) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.NOT_YET_VALID,
                message = "Ticket issue time is in the future. Check device clock.",
                payload = payload,
                rawQrContent = rawQr,
            )
        }
        if (nowEpochSeconds > payload.expiresAt) {
            return ValidationResult(
                allowed = false,
                reason = ValidationReason.EXPIRED,
                message = "This ticket passed its 2-hour expiry window.",
                payload = payload,
                rawQrContent = rawQr,
            )
        }

        // 8. Check station & Entry/Exit state rules
        return when (gateDirection) {
            GateDirection.ENTRY -> {
                if (normalizedCurrent != originStation.code) {
                    ValidationResult(
                        allowed = false,
                        reason = ValidationReason.WRONG_STATION,
                        message = "Entry is only allowed at origin ${originStation.code} ${originStation.name}.",
                        payload = payload,
                        rawQrContent = rawQr,
                    )
                } else if (usageState != TicketUsageState.NONE) {
                    ValidationResult(
                        allowed = false,
                        reason = ValidationReason.ALREADY_USED,
                        message = "Ticket ${payload.ticketId} has already been used for entry.",
                        payload = payload,
                        rawQrContent = rawQr,
                    )
                } else {
                    ValidationResult(
                        allowed = true,
                        reason = ValidationReason.VALID_ENTRY,
                        message = "Valid signature. Gate opened for entry to ${destStation.code} ${destStation.name}.",
                        payload = payload,
                        nextUsageState = TicketUsageState.ENTERED,
                        rawQrContent = rawQr,
                    )
                }
            }

            GateDirection.EXIT -> {
                if (normalizedCurrent != destStation.code) {
                    ValidationResult(
                        allowed = false,
                        reason = ValidationReason.WRONG_STATION,
                        message = "Exit is only allowed at destination ${destStation.code} ${destStation.name}.",
                        payload = payload,
                        rawQrContent = rawQr,
                    )
                } else when (usageState) {
                    TicketUsageState.NONE -> ValidationResult(
                        allowed = false,
                        reason = ValidationReason.NOT_ENTERED_YET,
                        message = "Exit denied: no prior Entry scan recorded on this device for ${payload.ticketId}.",
                        payload = payload,
                        rawQrContent = rawQr,
                    )

                    TicketUsageState.EXITED -> ValidationResult(
                        allowed = false,
                        reason = ValidationReason.ALREADY_USED,
                        message = "Ticket ${payload.ticketId} has already been used to exit.",
                        payload = payload,
                        rawQrContent = rawQr,
                    )

                    TicketUsageState.ENTERED -> ValidationResult(
                        allowed = true,
                        reason = ValidationReason.VALID_EXIT,
                        message = "Valid signature and entry record. Gate opened for exit at ${destStation.code} ${destStation.name}.",
                        payload = payload,
                        nextUsageState = TicketUsageState.EXITED,
                        rawQrContent = rawQr,
                    )
                }
            }
        }
    }
}
