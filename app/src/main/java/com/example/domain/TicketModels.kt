package com.example.domain

enum class GateDirection(val label: String) {
    ENTRY("Entry"),
    EXIT("Exit"),
}

enum class TicketUsageState {
    NONE,
    ENTERED,
    EXITED,
}

enum class ValidationReason(val title: String) {
    VALID_ENTRY("Entry Allowed"),
    VALID_EXIT("Exit Allowed"),
    MISSING_PUBLIC_KEY("Public Key Not Loaded"),
    INVALID_FORMAT("Invalid QR Format"),
    ALTERED_SIGNATURE("Altered Ticket"),
    ALTERED_PAYLOAD("Corrupt Ticket Payload"),
    UNKNOWN_STATION("Unknown Station"),
    INVALID_ROUTE("Invalid Route"),
    ALTERED_FARE("Altered Fare Amount"),
    EXPIRED("Expired Ticket"),
    NOT_YET_VALID("Ticket Not Yet Valid"),
    WRONG_STATION("Wrong Station"),
    NOT_ENTERED_YET("No Entry Scan Recorded"),
    ALREADY_USED("Already Used"),
}

data class TicketPayload(
    val ticketId: String,
    val origin: String,
    val destination: String,
    val fareSen: Int,
    val issuedAt: Long,
    val expiresAt: Long,
) {
    fun toCanonicalJson(): String = TicketJson.encodeCanonical(this)
}

data class SignedTicketEnvelope(
    val payloadBytes: ByteArray,
    val signatureBytes: ByteArray,
    val payloadB64: String,
    val signatureB64: String,
    val rawQrContent: String,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is SignedTicketEnvelope) return false
        return rawQrContent == other.rawQrContent
    }

    override fun hashCode(): Int = rawQrContent.hashCode()
}

data class IssuedTicket(
    val payload: TicketPayload,
    val qrContent: String,
    val algorithm: String = "SHA256withECDSA",
    val curve: String = "P-256",
    val stops: Int = 0,
)

data class ValidationResult(
    val allowed: Boolean,
    val reason: ValidationReason,
    val message: String,
    val payload: TicketPayload? = null,
    val nextUsageState: TicketUsageState? = null,
    val rawQrContent: String = "",
)

/**
 * Deterministic canonical JSON codec for the 6-field ticket payload.
 * Keys are sorted alphabetically to match Python's json.dumps(..., sort_keys=True, separators=(",", ":")).
 */
object TicketJson {
    private val STRING_FIELDS = setOf("ticket_id", "origin", "destination")
    private val INT_FIELDS = setOf("fare_sen", "issued_at", "expires_at")
    private val ALL_FIELDS = STRING_FIELDS + INT_FIELDS

    fun encodeCanonical(payload: TicketPayload): String {
        return buildString {
            append('{')
            append("\"destination\":\"").append(escape(payload.destination)).append("\",")
            append("\"expires_at\":").append(payload.expiresAt).append(',')
            append("\"fare_sen\":").append(payload.fareSen).append(',')
            append("\"issued_at\":").append(payload.issuedAt).append(',')
            append("\"origin\":\"").append(escape(payload.origin)).append("\",")
            append("\"ticket_id\":\"").append(escape(payload.ticketId)).append('"')
            append('}')
        }
    }

    fun parsePayload(jsonBytes: ByteArray): TicketPayload {
        val text = jsonBytes.toString(Charsets.UTF_8).trim()
        if (!text.startsWith("{") || !text.endsWith("}")) {
            throw IllegalArgumentException("Payload must be a JSON object.")
        }

        val values = mutableMapOf<String, String>()
        val pairRegex = Regex(""""([a-z_]+)"\s*:\s*("([^"\\]*)"|-?\d+)""")
        val matches = pairRegex.findAll(text).toList()
        if (matches.size != ALL_FIELDS.size) {
            throw IllegalArgumentException("Payload must contain exact required ticket fields.")
        }

        for (match in matches) {
            val key = match.groupValues[1]
            if (key !in ALL_FIELDS || values.containsKey(key)) {
                throw IllegalArgumentException("Unexpected or duplicate field: $key")
            }
            val rawValue = match.groupValues[2]
            if (key in STRING_FIELDS) {
                if (!rawValue.startsWith("\"") || !rawValue.endsWith("\"")) {
                    throw IllegalArgumentException("Field $key must be a string.")
                }
                values[key] = match.groupValues[3]
            } else {
                if (rawValue.startsWith("\"")) {
                    throw IllegalArgumentException("Field $key must be an integer.")
                }
                values[key] = rawValue
            }
        }

        val ticketId = values["ticket_id"]?.trim().orEmpty()
        val origin = values["origin"]?.trim().orEmpty()
        val destination = values["destination"]?.trim().orEmpty()
        if (ticketId.isEmpty() || origin.isEmpty() || destination.isEmpty()) {
            throw IllegalArgumentException("Ticket ID, origin, and destination must be non-empty.")
        }

        val fareSenLong = values["fare_sen"]?.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid fare_sen.")
        if (fareSenLong < 0 || fareSenLong > Int.MAX_VALUE) {
            throw IllegalArgumentException("fare_sen out of range.")
        }
        val issuedAt = values["issued_at"]?.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid issued_at.")
        val expiresAt = values["expires_at"]?.toLongOrNull()
            ?: throw IllegalArgumentException("Invalid expires_at.")

        // Ensure canonical check didn't hide extra characters outside matched pairs
        val reconstructedLen = matches.sumOf { it.value.length } + (matches.size - 1) + 2
        val compactActual = text.filterNot { it.isWhitespace() }
        if (compactActual.length != reconstructedLen) {
            throw IllegalArgumentException("Unexpected tokens in ticket payload JSON.")
        }

        return TicketPayload(
            ticketId = ticketId,
            origin = origin,
            destination = destination,
            fareSen = fareSenLong.toInt(),
            issuedAt = issuedAt,
            expiresAt = expiresAt,
        )
    }

    private fun escape(value: String): String = buildString(value.length) {
        for (ch in value) {
            when (ch) {
                '\\' -> append("\\\\")
                '"' -> append("\\\"")
                else -> append(ch)
            }
        }
    }
}
