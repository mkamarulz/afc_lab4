package com.example

import com.example.data.demo.LocalDemoSigner
import com.example.domain.GateDirection
import com.example.domain.JcaEcdsaVerifier
import com.example.domain.Station
import com.example.domain.StationDirectory
import com.example.domain.TicketUsageState
import com.example.domain.TicketValidator
import com.example.domain.ValidationReason
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LocalDemoSignerTest {

    private val directory = StationDirectory(
        listOf(
            Station("PY01", "Kwasa Damansara"),
            Station("PY23", "Tun Razak Exchange"),
            Station("PY24", "Chan Sow Lin"),
            Station("PY27", "Kuchai"),
            Station("PY41", "Putrajaya Sentral"),
        )
    )

    @Test
    fun `demo signer issues ticket verified by public key and rejected after key rotation`() {
        val signer = LocalDemoSigner()
        val now = 1_760_000_000L
        val pubBefore = signer.publicKeyInfo()

        val issued = signer.issueDemoTicket(
            directory = directory,
            originCode = "PY24",
            destinationCode = "PY27",
            submittedFareSen = 135,
            nowEpochSeconds = now,
        ).getOrThrow()

        val validatorBefore = TicketValidator(
            directory = directory,
            verifier = JcaEcdsaVerifier.fromSpkiBase64(pubBefore.spkiBase64),
        )
        val entryResult = validatorBefore.validate(
            rawQr = issued.qrContent,
            currentStationCode = "PY24",
            gateDirection = GateDirection.ENTRY,
            usageState = TicketUsageState.NONE,
            nowEpochSeconds = now + 10,
        )
        assertTrue(entryResult.allowed)
        assertEquals(ValidationReason.VALID_ENTRY, entryResult.reason)

        // Rotate demo key -> old ticket must fail ECDSA verification
        val pubAfter = signer.rotateKey()
        val validatorAfter = TicketValidator(
            directory = directory,
            verifier = JcaEcdsaVerifier.fromSpkiBase64(pubAfter.spkiBase64),
        )
        val afterRotate = validatorAfter.validate(
            rawQr = issued.qrContent,
            currentStationCode = "PY24",
            gateDirection = GateDirection.ENTRY,
            usageState = TicketUsageState.NONE,
            nowEpochSeconds = now + 10,
        )
        assertFalse(afterRotate.allowed)
        assertEquals(ValidationReason.ALTERED_SIGNATURE, afterRotate.reason)
    }

    @Test
    fun `demo signer rejects fare mismatch and same station`() {
        val signer = LocalDemoSigner()
        val badFare = signer.issueDemoTicket(directory, "PY24", "PY27", submittedFareSen = 120)
        assertTrue(badFare.isFailure)

        val sameStation = signer.issueDemoTicket(directory, "PY24", "PY24", submittedFareSen = 120)
        assertTrue(sameStation.isFailure)
    }
}
