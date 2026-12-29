package com.example

import com.example.domain.Base64Url
import com.example.domain.EcdsaPublicKeyParser
import com.example.domain.FareCalculator
import com.example.domain.GateDirection
import com.example.domain.JcaEcdsaVerifier
import com.example.domain.Station
import com.example.domain.StationDirectory
import com.example.domain.TicketPayload
import com.example.domain.TicketUsageState
import com.example.domain.TicketValidator
import com.example.domain.ValidationReason
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.spec.ECGenParameterSpec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class TicketValidatorTest {

    private lateinit var directory: StationDirectory
    private lateinit var keyPair: KeyPair
    private lateinit var validator: TicketValidator
    private val baseNow = 1_760_000_000L

    @Before
    fun setUp() {
        directory = StationDirectory(
            listOf(
                Station("PY01", "Kwasa Damansara"),
                Station("PY03", "Kampung Selamat"),
                Station("PY23", "Tun Razak Exchange"),
                Station("PY24", "Chan Sow Lin"),
                Station("PY27", "Kuchai"),
                Station("PY41", "Putrajaya Sentral"),
            )
        )
        val gen = KeyPairGenerator.getInstance("EC")
        gen.initialize(ECGenParameterSpec("secp256r1"))
        keyPair = gen.generateKeyPair()

        val pubSpkiB64 = Base64Url.encodeStandard(keyPair.public.encoded)
        validator = TicketValidator(
            directory = directory,
            verifier = JcaEcdsaVerifier.fromSpkiBase64(pubSpkiB64),
        )
    }

    private fun signTicket(
        payload: TicketPayload,
        signingPair: KeyPair = keyPair,
    ): String {
        val canonicalBytes = payload.toCanonicalJson().toByteArray(Charsets.UTF_8)
        val sig = Signature.getInstance("SHA256withECDSA")
        sig.initSign(signingPair.private)
        sig.update(canonicalBytes)
        val sigBytes = sig.sign()
        return "PYT1.${Base64Url.encodeUrlNoPadding(canonicalBytes)}.${Base64Url.encodeUrlNoPadding(sigBytes)}"
    }

    private fun validPayload(
        origin: String = "PY24",
        destination: String = "PY27",
        fareSen: Int? = null,
        issuedAt: Long = baseNow - 60,
        expiresAt: Long = baseNow + 7140,
        ticketId: String = "PY-TEST000001",
    ): TicketPayload {
        val computedFare = fareSen ?: FareCalculator.quote(directory, origin, destination)!!.fareSen
        return TicketPayload(
            ticketId = ticketId,
            origin = origin,
            destination = destination,
            fareSen = computedFare,
            issuedAt = issuedAt,
            expiresAt = expiresAt,
        )
    }

    @Test
    fun `valid entry at origin is allowed and advances state to ENTERED`() {
        val qr = signTicket(validPayload(origin = "PY24", destination = "PY27"))
        val res = validator.validate(qr, "PY24", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertTrue(res.allowed)
        assertEquals(ValidationReason.VALID_ENTRY, res.reason)
        assertEquals(TicketUsageState.ENTERED, res.nextUsageState)
    }

    @Test
    fun `valid exit at destination after entry is allowed and advances state to EXITED`() {
        val qr = signTicket(validPayload(origin = "PY24", destination = "PY27"))
        val res = validator.validate(qr, "PY27", GateDirection.EXIT, TicketUsageState.ENTERED, baseNow)
        assertTrue(res.allowed)
        assertEquals(ValidationReason.VALID_EXIT, res.reason)
        assertEquals(TicketUsageState.EXITED, res.nextUsageState)
    }

    @Test
    fun `entry at wrong station is rejected`() {
        val qr = signTicket(validPayload(origin = "PY24", destination = "PY27"))
        val res = validator.validate(qr, "PY01", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.WRONG_STATION, res.reason)
    }

    @Test
    fun `exit at wrong station is rejected`() {
        val qr = signTicket(validPayload(origin = "PY24", destination = "PY27"))
        val res = validator.validate(qr, "PY24", GateDirection.EXIT, TicketUsageState.ENTERED, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.WRONG_STATION, res.reason)
    }

    @Test
    fun `exit before entry is rejected`() {
        val qr = signTicket(validPayload(origin = "PY24", destination = "PY27"))
        val res = validator.validate(qr, "PY27", GateDirection.EXIT, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.NOT_ENTERED_YET, res.reason)
    }

    @Test
    fun `already used ticket is rejected on both entry and exit`() {
        val qr = signTicket(validPayload(origin = "PY24", destination = "PY27"))
        val reEntry = validator.validate(qr, "PY24", GateDirection.ENTRY, TicketUsageState.ENTERED, baseNow)
        assertFalse(reEntry.allowed)
        assertEquals(ValidationReason.ALREADY_USED, reEntry.reason)

        val reExit = validator.validate(qr, "PY27", GateDirection.EXIT, TicketUsageState.EXITED, baseNow)
        assertFalse(reExit.allowed)
        assertEquals(ValidationReason.ALREADY_USED, reExit.reason)
    }

    @Test
    fun `altered payload fails ECDSA signature verification`() {
        val original = validPayload(origin = "PY24", destination = "PY27")
        val qr = signTicket(original)
        val parts = qr.split('.')
        val tamperedJson = original.copy(destination = "PY41").toCanonicalJson().toByteArray(Charsets.UTF_8)
        val tamperedQr = "PYT1.${Base64Url.encodeUrlNoPadding(tamperedJson)}.${parts[2]}"

        val res = validator.validate(tamperedQr, "PY24", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.ALTERED_SIGNATURE, res.reason)
    }

    @Test
    fun `ticket signed by untrusted key is rejected`() {
        val attackerGen = KeyPairGenerator.getInstance("EC")
        attackerGen.initialize(ECGenParameterSpec("secp256r1"))
        val attackerPair = attackerGen.generateKeyPair()

        val forgedQr = signTicket(validPayload(), signingPair = attackerPair)
        val res = validator.validate(forgedQr, "PY24", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.ALTERED_SIGNATURE, res.reason)
    }

    @Test
    fun `expired ticket is rejected`() {
        val qr = signTicket(validPayload(issuedAt = baseNow - 7300, expiresAt = baseNow - 100))
        val res = validator.validate(qr, "PY24", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.EXPIRED, res.reason)
    }

    @Test
    fun `unknown or skipped station code is rejected even when properly signed`() {
        val qr = signTicket(
            validPayload(origin = "PY02", destination = "PY27", fareSen = 135)
        )
        val res = validator.validate(qr, "PY02", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.UNKNOWN_STATION, res.reason)
    }

    @Test
    fun `altered fare inside signed ticket is rejected`() {
        val qr = signTicket(
            validPayload(origin = "PY24", destination = "PY27", fareSen = 120) // expected 135
        )
        val res = validator.validate(qr, "PY24", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.ALTERED_FARE, res.reason)
    }

    @Test
    fun `missing public key rejects scans cleanly`() {
        val unkeyed = TicketValidator(directory, JcaEcdsaVerifier(null))
        val qr = signTicket(validPayload())
        val res = unkeyed.validate(qr, "PY24", GateDirection.ENTRY, TicketUsageState.NONE, baseNow)
        assertFalse(res.allowed)
        assertEquals(ValidationReason.MISSING_PUBLIC_KEY, res.reason)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `public key parser refuses PEM private keys`() {
        EcdsaPublicKeyParser.parseSpkiDerBytes(
            "-----BEGIN PRIVATE KEY-----\nMIGHAgEAMBMG\n-----END PRIVATE KEY-----"
        )
    }
}
